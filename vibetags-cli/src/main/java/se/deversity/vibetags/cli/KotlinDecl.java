package se.deversity.vibetags.cli;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * A declaration: its file, the body it sits in, what was written before it, its context parameters
 * included, and where it starts.
 */
record KotlinDecl(KotlinFile file, Scope scope, List<Ann> annotations, Set<String> modifiers,
                  List<Param> context, int offset) {

    static final String EXPOSE_BOXED = "JvmExposeBoxed";
    static final String JVM_NAME = "JvmName";

    /** Words that may sit between a declaration's annotations and its keyword. */
    static final Set<String> MODIFIERS = Set.of(
        "public", "private", "protected", "internal", "override", "open", "final", "abstract",
        "suspend", "inline", "operator", "infix", "tailrec", "external", "actual", "expect",
        "value", "data", "enum", "sealed", "annotation", "companion", "inner", "const", "lateinit",
        "noinline", "crossinline", "vararg");

    private static final String DOCS = "docs/JVM-LANGUAGES.md, Kotlin";

    /** An annotation as written: optional use-site target, optional qualifier, simple name. */
    record Ann(String written) {

        /**
         * Adds what is written at the {@code @} at {@code at} to {@code into}: one annotation, or each of
         * a bracketed list ({@code @get:[A B(1)]}) with the list's target. Returns where it ends.
         */
        static int read(String code, int at, List<Ann> into) {
            int open = KotlinText.nameEnd(code, at + 1);
            String written = code.substring(at + 1, open);
            if (!KotlinText.startsWith(code, open, '[')) {
                into.add(new Ann(written));
                return KotlinText.annotationEnd(code, at + 1);
            }
            int close = KotlinText.closing(code, open, '[', ']');
            int i = KotlinText.skipWhitespace(code, open + 1);
            while (i < close && KotlinText.startsIdentifier(code, i)) {
                into.add(new Ann(written + code.substring(i, KotlinText.nameEnd(code, i))));
                i = KotlinText.skipWhitespace(code, KotlinText.annotationEnd(code, i));
            }
            return Math.min(code.length(), close + 1);
        }

        /** This annotation with the use-site target {@code target}. */
        Ann on(String target) {
            return new Ann(target + ":" + withoutTarget());
        }

        private String withoutTarget() {
            return written.substring(written.indexOf(':') + 1);
        }

        String simpleName() {
            String name = withoutTarget();
            return name.substring(name.lastIndexOf('.') + 1);
        }

        String qualifier() {
            String name = withoutTarget();
            int dot = name.lastIndexOf('.');
            return dot < 0 ? "" : name.substring(0, dot);
        }

        String useSiteTarget() {
            int colon = written.indexOf(':');
            return colon < 0 ? "" : written.substring(0, colon);
        }
    }

    /**
     * The kind of body a declaration sits directly in. {@code LOCAL} is an anonymous object, an enum
     * entry's body or a local class; {@code OTHER} is a function body, a lambda or anything else whose
     * declarations are not reported.
     */
    enum Body { TOP, CLASS, INTERFACE, VALUE_CLASS, LOCAL, OTHER }

    /**
     * One body on the scope stack: its kind, the name of the class that opened it, whether that
     * class carries {@code @JvmExposeBoxed}, and whether it is an enum.
     */
    record Scope(Body body, String name, boolean exposed, boolean enumClass) {

        /** Whether the body is a class that can declare constructors of its own. */
        boolean constructs() {
            return !enumClass && (body == Body.CLASS || body == Body.VALUE_CLASS || body == Body.LOCAL);
        }
    }

    /** This declaration with {@code more} annotations. */
    KotlinDecl with(List<Ann> more) {
        List<Ann> all = new ArrayList<>(annotations);
        all.addAll(more);
        return new KotlinDecl(file, scope, List.copyOf(all), modifiers, context, offset);
    }

    /** Whether an annotation with this simple name and use-site target ("" for none) is present. */
    boolean annotated(String simpleName, String target) {
        return annotations.stream()
            .anyMatch(a -> simpleName.equals(a.simpleName()) && target.equals(a.useSiteTarget()));
    }

    /** {@code -Xjvm-expose-boxed} on the module, or {@code @JvmExposeBoxed} on the enclosing class. */
    boolean exposedByContext() {
        return file.source().exposeBoxedModule() || scope.exposed();
    }

    /**
     * What keeps this member out of a boxed variant, or empty. The compiler: "'@JvmExposeBoxed'
     * cannot expose functions which are open or abstract, or member of an interface"; suspend
     * functions were measured unexposed too (#692).
     */
    String unexposable() {
        if (modifiers.contains("suspend")) {
            return "a suspend function";
        }
        if (scope.body() == Body.INTERFACE) {
            return "an interface member";
        }
        if (modifiers.contains("open")) {
            return "open";
        }
        return modifiers.contains("abstract") ? "abstract" : "";
    }

    /** Open, abstract, override and interface members cannot take {@code @JvmName}. */
    boolean overridable() {
        return scope.body() == Body.INTERFACE || modifiers.contains("open")
            || modifiers.contains("abstract") || modifiers.contains("override");
    }

    /** {@code @JvmName} or {@code @JvmExposeBoxed} on the function itself, which keeps it in the stub. */
    boolean keepsItsFunction() {
        return annotated(EXPOSE_BOXED, "") || annotations.stream()
            .anyMatch(a -> JVM_NAME.equals(a.simpleName()) && !"file".equals(a.useSiteTarget()));
    }

    /** The line doctor prints: where the declaration is, which guardrails it loses, and why. */
    String finding(List<String> lost, String what, String why) {
        return file.source().name() + ":" + KotlinText.lineOf(file.code(), offset) + " "
            + String.join(", ", lost) + " on " + what + ": " + why + ", or see " + DOCS;
    }

    /** A parameter as written: annotations, modifiers, {@code val}/{@code var} or empty, name and type. */
    record Param(List<Ann> annotations, Set<String> modifiers, String keyword, String name,
                         String type, int keywordOffset) {

        /** The parameters written between the parentheses at {@code open} and {@code close}. */
        static List<Param> list(KotlinFile file, int open, int close) {
            return KotlinText.splitTopLevel(file.code(), open + 1, close).stream()
                .flatMap(span -> parse(file, span).stream())
                .toList();
        }

        /**
         * The parameter within {@code span} of the file's code: its annotations, modifiers, optional
         * {@code val}/{@code var}, name and type text, or empty when it has no {@code name: Type}.
         */
        private static Optional<Param> parse(KotlinFile file, int[] span) {
            String code = file.code();
            List<Ann> annotations = new ArrayList<>();
            Set<String> modifiers = new HashSet<>();
            int i = KotlinText.skipWhitespace(code, span[0]);
            String word = "";
            while (i < span[1]) {
                if (code.charAt(i) == '@') {
                    i = KotlinText.skipWhitespace(code, Ann.read(code, i, annotations));
                    continue;
                }
                word = KotlinText.wordAt(code, i);
                if (!MODIFIERS.contains(word)) {
                    break;
                }
                modifiers.add(word);
                i = KotlinText.skipWhitespace(code, i + word.length());
            }
            String keyword = "val".equals(word) || "var".equals(word) ? word : "";
            int keywordOffset = i;
            if (!keyword.isEmpty()) {
                i = KotlinText.skipWhitespace(code, i + keyword.length());
                word = KotlinText.wordAt(code, i);
            }
            int colon = KotlinText.skipWhitespace(code, i + word.length());
            if (word.isEmpty() || colon >= span[1] || code.charAt(colon) != ':') {
                return Optional.empty();
            }
            int typeAt = Math.min(KotlinText.afterAnnotations(code, colon + 1), span[1]);
            String type = code.substring(typeAt, span[1]).split("=", 2)[0];
            return Optional.of(new Param(List.copyOf(annotations), Set.copyOf(modifiers), keyword,
                file.written(i, word), type, keywordOffset));
        }
    }
}
