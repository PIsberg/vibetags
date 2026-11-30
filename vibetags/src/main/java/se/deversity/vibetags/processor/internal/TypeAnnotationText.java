package se.deversity.vibetags.processor.internal;

/**
 * Takes type-use annotations off a type that only {@code toString()} could render, so that an
 * element's identity carries its signature and not its annotations. Split out of
 * {@link ElementNaming}, whose {@link JavacSignature} is the only caller. A pure function over a
 * string, safe from any thread.
 */
final class TypeAnnotationText {

    private TypeAnnotationText() {}

    /**
     * Takes type-use annotations back off a rendering that came from {@code toString()}: an
     * {@code @}, the qualified annotation name, any parenthesised arguments, and the space javac
     * writes after it.
     *
     * <p>Only reached for the types with no structural route: an error type under an incomplete
     * classpath, an intersection, a language feature newer than this code. Those are exactly the
     * cases where nobody is watching, which is why they are stripped rather than trusted, and the
     * third-party corpus generates real output for jspecify-annotated libraries to check it.
     *
     * <p>Scanned by hand rather than with a regular expression. The obvious pattern here nests a
     * quantifier inside an optional group, which SpotBugs' ReDOS detector rejects, and a linear
     * scan over a type name is both faster and easier to read than the possessive-quantifier
     * version that would satisfy it.
     */
    static String strip(String rendered) {
        if (rendered.indexOf('@') < 0) {
            return rendered;
        }
        StringBuilder out = new StringBuilder(rendered.length());
        int i = 0;
        while (i < rendered.length()) {
            char c = rendered.charAt(i);
            if (c == '@') {
                i = skipAnnotation(rendered, i + 1);
            } else {
                out.append(c);
                i++;
            }
        }
        return out.toString();
    }

    /** Advances from the first character after {@code '@'} to the first character after the annotation. */
    private static int skipAnnotation(String rendered, int from) {
        int i = from;
        while (i < rendered.length() && isAnnotationNameChar(rendered.charAt(i))) {
            i++;
        }
        if (i < rendered.length() && rendered.charAt(i) == '(') {
            i = skipParenthesisedArgs(rendered, i);
        }
        while (i < rendered.length() && Character.isWhitespace(rendered.charAt(i))) {
            i++;
        }
        return i;
    }

    /**
     * A character of a qualified annotation name: any Java identifier character, or the dot between
     * the parts. Letters and digits alone stopped the scan at a {@code $}, a currency sign or a
     * connector, and the rest of the name stayed in the identity (#1254).
     */
    private static boolean isAnnotationNameChar(char c) {
        return Character.isJavaIdentifierPart(c) || c == '.';
    }

    /**
     * Advances past a balanced {@code (...)} annotation argument list, skipping string and
     * character literals so a {@code ')'} inside one does not end the scan early (#1204).
     */
    private static int skipParenthesisedArgs(String rendered, int open) {
        int depth = 0;
        int i = open;
        while (i < rendered.length()) {
            char c = rendered.charAt(i);
            if (c == '"' || c == '\'') {
                i = skipQuotedLiteral(rendered, i, c);
                continue;
            }
            if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
                if (depth == 0) {
                    return i + 1;
                }
            }
            i++;
        }
        return rendered.length();
    }

    private static int skipQuotedLiteral(String rendered, int openQuote, char quote) {
        int i = openQuote + 1;
        while (i < rendered.length()) {
            char c = rendered.charAt(i);
            if (c == '\\') {
                i += 2;
                continue;
            }
            if (c == quote) {
                return i + 1;
            }
            i++;
        }
        return rendered.length();
    }
}
