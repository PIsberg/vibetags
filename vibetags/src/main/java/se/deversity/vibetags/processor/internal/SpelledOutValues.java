package se.deversity.vibetags.processor.internal;

import org.jspecify.annotations.Nullable;
import se.deversity.vibetags.processor.model.GuardrailAnnotations;

import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Elements;
import java.io.IOException;
import java.lang.annotation.Annotation;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The answer to {@link MethodBodyGuardrailScanner#valuesFromOutsideTheRound()} when the compiler
 * exposes no Tree API (ECJ, a build tool's decorator no unwrap sees through, and
 * {@code vibetags-ksp}'s element model): whether each guardrail annotation value is spelled out in
 * the round's source text, since the argument trees that would say where it came from cannot be
 * read (#1062). Split out of the scanner, which owns one per compilation; the text of each file
 * is read once and kept for the build.
 */
final class SpelledOutValues {

    /** The source text read so far, by file, so each file is read once per build. */
    private final Map<Path, String> sourceTexts = new HashMap<>();

    /** The values the current {@link #count} call found not spelled out. */
    private int notSpelledOut;

    /**
     * How many values {@link MethodBodyGuardrailScanner#valuesFromOutsideTheRound()} counts for a round
     * without the Tree API (#1062). Each value a guardrail
     * annotation sets explicitly counts unless the round's source text spells it out: a string as
     * its Java literal, a number or boolean as a token, in the annotated element's own file or
     * another file of the round. Enum constants and class literals are names the source carries, so
     * they never count. A value written any other way (a constant, a concatenation, a text block)
     * counts, and so does one that cannot be checked because a file cannot be read: the rule errs
     * towards a missed exit, never towards a false "unchanged". Defaults are not looked at; they
     * come from the annotation type, not from the round.
     */
    int count(RoundEnvironment roundEnv, RoundSources sources, Elements utils) {
        notSpelledOut = 0;
        try {
            Set<? extends Element> roots = roundEnv.getRootElements();
            for (Class<? extends Annotation> type : GuardrailAnnotations.ALL) {
                TypeElement annotation = utils.getTypeElement(type.getCanonicalName());
                if (annotation == null) {
                    countUseSiteValues(roundEnv, type, roots, sources);
                    continue;
                }
                for (Element element : roundEnv.getElementsAnnotatedWith(annotation)) {
                    countExplicitValues(element, annotation, roots, sources);
                }
            }
        } catch (RuntimeException unanswerable) {
            notSpelledOut++; // a round this cannot read is not one to vouch for
        }
        return notSpelledOut;
    }

    /** Adds each value {@code element}'s {@code annotation} sets that the round's text does not spell. */
    private void countExplicitValues(Element element, TypeElement annotation, Set<? extends Element> roots,
                                     RoundSources sources) {
        for (AnnotationMirror mirror : element.getAnnotationMirrors()) {
            if (!annotation.equals(mirror.getAnnotationType().asElement())) {
                continue;
            }
            for (AnnotationValue value : mirror.getElementValues().values()) {
                if (!spelledOutInTheRound(value.getValue(), element, roots, sources)) {
                    notSpelledOut++;
                }
            }
        }
    }

    /**
     * The same count for an element model whose annotation types cannot be looked up by name and
     * whose elements carry no mirrors ({@code vibetags-ksp}, #1121): the values come from
     * {@link UseSiteAnnotationValues}. An annotated element that offers neither counts once, since
     * nothing says its values were spelled out.
     */
    private void countUseSiteValues(RoundEnvironment roundEnv, Class<? extends Annotation> type,
                                    Set<? extends Element> roots, RoundSources sources) {
        for (Element element : roundEnv.getElementsAnnotatedWith(type)) {
            Map<String, Object> values = element instanceof UseSiteAnnotationValues site
                ? site.useSiteValues(type.getName()) : null;
            if (values == null) {
                notSpelledOut++;
                continue;
            }
            for (Object value : values.values()) {
                if (!spelledOutInTheRound(value, element, roots, sources)) {
                    notSpelledOut++;
                }
            }
        }
    }

    private boolean spelledOutInTheRound(@Nullable Object value, Element element, Set<? extends Element> roots,
                                         RoundSources sources) {
        if (value instanceof VariableElement || value instanceof TypeMirror || value == UseSiteAnnotationValues.NAMED) {
            return true; // an enum constant or a class literal: the source names it
        }
        if (value instanceof List<?> list) {
            return allSpelledOut(list, element, roots, sources);
        }
        if (value instanceof String text) {
            String literal = javaLiteral(text);
            return appearsInTheRound(source -> containsText(source, literal), element, roots, sources);
        }
        if (isTokenPrimitive(value)) {
            String token = String.valueOf(value);
            return appearsInTheRound(source -> containsToken(source, token), element, roots, sources);
        }
        return false;
    }

    private boolean allSpelledOut(List<?> list, Element element, Set<? extends Element> roots,
                                  RoundSources sources) {
        for (Object item : list) {
            Object inner = item instanceof AnnotationValue av ? av.getValue() : item;
            if (!spelledOutInTheRound(inner, element, roots, sources)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isTokenPrimitive(@Nullable Object value) {
        return value instanceof Boolean || value instanceof Integer || value instanceof Long
            || value instanceof Short || value instanceof Byte;
    }

    /**
     * Whether {@code found} accepts the text of the element's own file or of any other file of the
     * round. A file that cannot be read is text nobody can find anything in.
     */
    private boolean appearsInTheRound(Predicate<String> found, Element element, Set<? extends Element> roots,
                                      RoundSources sources) {
        if (readable(textOf(topLevel(element), sources), found)) {
            return true;
        }
        for (Element root : roots) {
            if (readable(textOf(root, sources), found)) {
                return true;
            }
        }
        return false;
    }

    /** The outermost type around {@code element}, which names its source file; itself when top-level. */
    static Element topLevel(Element element) {
        Element current = element;
        while (isNested(current)) {
            current = Objects.requireNonNull(current.getEnclosingElement(), "isNested checked it");
        }
        return current;
    }

    /**
     * Whether {@code element} is declared inside a type, a member or an executable, rather than
     * directly in a package or module: the elements {@link #topLevel} climbs out of.
     */
    private static boolean isNested(Element element) {
        Element enclosing = element.getEnclosingElement();
        if (enclosing == null) {
            return false;
        }
        ElementKind kind = enclosing.getKind();
        return kind.isClass() || kind.isInterface() || kind.isExecutable() || kind.isField();
    }

    /**
     * The text of the file a root element was declared in, or {@code null} for an in-memory source
     * or an unreadable file. Read as ISO-8859-1, which cannot fail on any byte: every token looked
     * for is matched against its own encoding of the same characters only where they are ASCII, and
     * a non-ASCII value that does not match counts, which is the safe direction.
     */
    private @Nullable String textOf(Element element, RoundSources sources) {
        Path file = sources.fileOf(element);
        if (file == null) {
            return null;
        }
        String cached = sourceTexts.get(file);
        if (cached != null) {
            return cached;
        }
        try {
            String text = Files.readString(file, StandardCharsets.ISO_8859_1);
            sourceTexts.put(file, text);
            return text;
        } catch (IOException | RuntimeException unreadable) {
            return null;
        }
    }

    private static boolean readable(@Nullable String text, Predicate<String> found) {
        return text != null && found.test(text);
    }

    /** Whether {@code text} contains {@code token} anywhere: how a string's Java literal is found. */
    static boolean containsText(@Nullable String text, String token) {
        return text != null && !token.isEmpty() && text.contains(token);
    }

    /**
     * Whether {@code text} contains {@code token} where it is not part of a longer identifier or
     * number ({@code 9} is not found in {@code 90}): how a number or boolean is found.
     */
    static boolean containsToken(@Nullable String text, String token) {
        if (text == null || token.isEmpty()) {
            return false;
        }
        int from = 0;
        while (true) {
            int at = text.indexOf(token, from);
            if (at < 0) {
                return false;
            }
            int end = at + token.length();
            boolean before = at == 0 || !Character.isJavaIdentifierPart(text.charAt(at - 1));
            boolean after = end >= text.length() || !Character.isJavaIdentifierPart(text.charAt(end));
            if (before && after) {
                return true;
            }
            from = at + 1;
        }
    }

    /**
     * {@code value} as the Java string literal that spells it most plainly: quotes, with a backslash
     * before a quote or a backslash and the usual escapes for newline, tab and carriage return. A
     * value written another way (a Unicode escape, a text block) does not match, and so counts.
     */
    static String javaLiteral(String value) {
        StringBuilder literal = new StringBuilder(value.length() + 2).append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> literal.append("\\\"");
                case '\\' -> literal.append("\\\\");
                case '\n' -> literal.append("\\n");
                case '\t' -> literal.append("\\t");
                case '\r' -> literal.append("\\r");
                default -> literal.append(c);
            }
        }
        return literal.append('"').toString();
    }
}
