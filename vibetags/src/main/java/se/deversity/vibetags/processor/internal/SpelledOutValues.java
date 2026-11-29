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
            return appearsInTheRound(source -> givenAsText(source, literal), element, roots, sources);
        }
        if (isTokenPrimitive(value)) {
            String token = String.valueOf(value);
            return appearsInTheRound(source -> givenAsToken(source, token), element, roots, sources);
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

    /**
     * Whether {@code text} gives {@code literal}, a string's Java literal, as a value somewhere: an
     * occurrence at a place {@link #givenAt} accepts. An occurrence that starts at an escaped quote,
     * inside a longer literal, follows a backslash, which no accepted place does. How a string value
     * is found.
     */
    static boolean givenAsText(@Nullable String text, String literal) {
        if (text == null || literal.isEmpty()) {
            return false;
        }
        for (int at = text.indexOf(literal); at >= 0; at = text.indexOf(literal, at + 1)) {
            if (givenAt(text, at)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether {@code text} gives {@code token} as a value somewhere: where it is not part of a longer
     * identifier or number ({@code 9} is not found in {@code 90}), at a place {@link #givenAt}
     * accepts. How a number or boolean is found.
     */
    static boolean givenAsToken(@Nullable String text, String token) {
        if (text == null || token.isEmpty()) {
            return false;
        }
        for (int at = text.indexOf(token); at >= 0; at = text.indexOf(token, at + 1)) {
            int end = at + token.length();
            boolean before = at == 0 || !Character.isJavaIdentifierPart(text.charAt(at - 1));
            boolean after = end >= text.length() || !Character.isJavaIdentifierPart(text.charAt(end));
            if (before && after && givenAt(text, at)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether a value starting at {@code at} sits where a source could give it to an annotation:
     * after an assignment's {@code =} (an attribute, or a constant's initializer), as an
     * annotation's argument ({@code @Name(...)}), or as an element of an array: a Java brace
     * initializer, or Kotlin's {@code [...]} and {@code arrayOf(...)}, since {@code vibetags-ksp}
     * reads Kotlin sources through here too. Anywhere
     * else, a return, a method call's argument, a comparison or a concatenation, the same text is a
     * coincidence, and it used to vouch for a dependency constant whose value it happened to equal
     * (#1257). Still a heuristic over text: a local variable's initializer looks exactly like a
     * constant's, an index {@code a[2]} looks like a Kotlin array, and a quote inside a comment can
     * mislead the scan back over a list.
     */
    static boolean givenAt(String text, int at) {
        int i = skipSpaceBack(text, at - 1);
        if (i < 0) {
            return false;
        }
        return switch (text.charAt(i)) {
            case '=' -> i == 0 || "=!<>+-*/%&|^".indexOf(text.charAt(i - 1)) < 0;
            case '{', '[', '(' -> opensAList(text, i);
            case ',' -> inAnInitializerOrAnnotation(text, i);
            default -> false;
        };
    }

    /** Whether the {@code (} at {@code open} opens an annotation's arguments: {@code @} and a name before it. */
    private static boolean isAnnotationArgumentList(String text, int open) {
        int end = skipSpaceBack(text, open - 1);
        int i = end;
        while (i >= 0 && (Character.isJavaIdentifierPart(text.charAt(i)) || text.charAt(i) == '.')) {
            i--;
        }
        if (i == end) {
            return false;
        }
        i = skipSpaceBack(text, i);
        return i >= 0 && text.charAt(i) == '@';
    }

    /**
     * Whether the {@code (} at {@code open} follows Kotlin's {@code arrayOf} or a typed variant
     * ({@code intArrayOf}), the other way a Kotlin annotation argument writes an array.
     */
    private static boolean isArrayOf(String text, int open) {
        int end = skipSpaceBack(text, open - 1);
        int start = end;
        while (start >= 0 && Character.isJavaIdentifierPart(text.charAt(start))) {
            start--;
        }
        String name = text.substring(start + 1, end + 1);
        return name.equals("arrayOf") || name.endsWith("ArrayOf");
    }

    /**
     * Whether the {@code ,} at {@code comma} separates the elements of a brace initializer or of an
     * annotation's arguments: the nearest unclosed bracket before it, skipping quoted literals, is a
     * {@code {}, a {@code [}, an annotation's {@code (} or an {@code arrayOf(}. A method call's {@code (} says no.
     */
    private static boolean inAnInitializerOrAnnotation(String text, int comma) {
        int depth = 0;
        int i = comma - 1;
        while (i >= 0) {
            char c = text.charAt(i);
            if ((c == '"' || c == '\'') && !escaped(text, i)) {
                i = openingQuote(text, i, c) - 1; // an unterminated literal ends the scan: -2
                continue;
            }
            if (c == '(' || c == '[' || c == '{') {
                if (depth == 0) {
                    return opensAList(text, i);
                }
                depth--;
            } else if (c == ')' || c == ']' || c == '}') {
                depth++;
            }
            i--;
        }
        return false;
    }

    /** Whether the bracket at {@code open} opens an array or an annotation's arguments, not a call's. */
    private static boolean opensAList(String text, int open) {
        char c = text.charAt(open);
        return c == '{' || c == '['
            || c == '(' && (isAnnotationArgumentList(text, open) || isArrayOf(text, open));
    }

    /** The index of the unescaped {@code quote} that opens the literal closed at {@code close}, or -1. */
    private static int openingQuote(String text, int close, char quote) {
        for (int i = close - 1; i >= 0; i--) {
            if (text.charAt(i) == quote && !escaped(text, i)) {
                return i;
            }
        }
        return -1;
    }

    /** Whether the character at {@code at} follows an odd run of backslashes. */
    private static boolean escaped(String text, int at) {
        int run = 0;
        for (int i = at - 1; i >= 0 && text.charAt(i) == '\\'; i--) {
            run++;
        }
        return run % 2 != 0;
    }

    private static int skipSpaceBack(String text, int from) {
        int i = from;
        while (i >= 0 && Character.isWhitespace(text.charAt(i))) {
            i--;
        }
        return i;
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
