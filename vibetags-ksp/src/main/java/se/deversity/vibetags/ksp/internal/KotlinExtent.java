package se.deversity.vibetags.ksp.internal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * The line range of a Kotlin declaration, from its source text. KSP reports where a declaration
 * starts ({@code FileLocation.lineNumber}) but not where it ends, and {@code .vibetags-locks} needs
 * both: {@code action/locked-files} maps a pull request's changed lines onto locked elements by range.
 *
 * <p>This reads the text the way the Kotlin grammar nests it, not the way it parses it: brackets are
 * matched, and comments, strings (templates included), character literals and backticked names are
 * skipped so a brace or an operator inside them does not count. A declaration ends
 * <ul>
 *   <li>where the body it opened closes ({@code class ... { }}, {@code fun ... { }}, {@code by lazy { }}),
 *       unless an accessor follows;</li>
 *   <li>otherwise at the end of the first line that does not continue onto the next: a line that is
 *       annotations only, that ends in an operator, or whose next line starts with one, a
 *       {@code get}/{@code set} accessor (annotated or not), {@code where}, {@code by} or a {@code {}, continues;</li>
 *   <li>for a constructor property or an enum entry, also at a {@code ,} or {@code ;} at its own
 *       level (generic arguments included, so {@code Map<A, B>} does not end it);</li>
 *   <li>before a closing bracket that belongs to an enclosing scope.</li>
 * </ul>
 * The start is extended upward over annotation-only lines, since javac's ranges include a
 * declaration's annotations and modifiers.
 */
final class KotlinExtent {

    private static final String[] CONTINUES_AT_END = {
        // Not "?" or "!": a line ending in a nullable type (Int?) or in !! is complete.
        "=", "->", ".", "(", "[", ":", "&&", "||", "+", "-", "*", "/", "%", "?:",
    };
    private static final String[] CONTINUES_AT_START = {
        ".", "?.", "?:", "&&", "||", "=", ":", "{", "->", "+", "-", "*", "/", "where ", "by ",
    };
    /** A property accessor without the annotations on it: {@code get() = 1}, {@code private set}. */
    private static final Pattern ACCESSOR = Pattern.compile(
        "(?:(?:public|protected|internal|private|inline|external)\\s+)*(?:get|set)[ \\t\\r]*(?:[(;}\\n]|\\z)");

    /** The source with its comments blanked, so that whatever is left on a line is code. */
    private final String text;
    private final List<Integer> lineStarts = new ArrayList<>();

    KotlinExtent(String source) {
        this.text = withoutComments(source);
        lineStarts.add(0);
        for (int i = 0; i < source.length(); i++) {
            if (source.charAt(i) == '\n') {
                lineStarts.add(i + 1);
            }
        }
    }

    /** {@code source} with a space for every character of a comment, so offsets and lines stay the same. */
    private static String withoutComments(String source) {
        StringBuilder blanked = new StringBuilder(source);
        KotlinCursor cursor = new KotlinCursor(source, 0, 1);
        while (!cursor.atEnd()) {
            int from = cursor.position();
            if (cursor.skipComment()) {
                for (int i = from; i < Math.min(cursor.position(), source.length()); i++) {
                    if (source.charAt(i) != '\n') {
                        blanked.setCharAt(i, ' ');
                    }
                }
            } else if (!cursor.skipLiteral()) {
                cursor.advance();
            }
        }
        return blanked.toString();
    }

    int lineCount() {
        return lineStarts.size();
    }

    /** {@code line}, moved up over the annotation-only lines directly above it. */
    int start(int line) {
        int start = Math.max(1, Math.min(line, lineCount()));
        while (start > 1 && isAnnotationOnly(code(start - 1))) {
            start--;
        }
        return start;
    }

    /**
     * The last line of the declaration that starts on {@code line}.
     *
     * @param listItem whether the declaration is an item of a comma-separated list (a constructor
     *                 property, an enum entry), which a {@code ,} at its own level ends
     */
    int end(int line, boolean listItem) {
        if (line < 1 || line > lineCount()) {
            return line;
        }
        return new EndScan(line, listItem).end();
    }

    /** One walk from a declaration's first line to its last, matching brackets on the way. */
    private final class EndScan {
        private final KotlinCursor cursor;
        private final boolean listItem;
        private int depth;
        private int angles;
        /** Whether a brace opened at the declaration's own level, which makes it the body. */
        private boolean body;
        private int lastCode;

        EndScan(int line, boolean listItem) {
            this.cursor = new KotlinCursor(text, lineStarts.get(line - 1), line);
            this.listItem = listItem;
            this.lastCode = line;
        }

        int end() {
            while (!cursor.atEnd()) {
                char ch = cursor.current();
                if (ch == '\n' && depth == 0 && !body && !continuesAfter(cursor.line())) {
                    return lastCode;
                }
                if (cursor.skipNonCode()) {
                    lastCode = cursor.line();
                } else if (Character.isWhitespace(ch)) {
                    cursor.advance();
                } else if (closesEnclosingScope(ch)) {
                    return lastCode;
                } else {
                    lastCode = cursor.line();
                    if (endsDeclaration(ch)) {
                        return lastCode;
                    }
                    cursor.advance();
                }
            }
            return lastCode;
        }

        /** Counts a closing bracket; true when it matches none the declaration opened. */
        private boolean closesEnclosingScope(char ch) {
            return ")]}".indexOf(ch) >= 0 && --depth < 0;
        }

        /** Counts any other bracket; true when {@code ch} is the declaration's last character. */
        private boolean endsDeclaration(char ch) {
            switch (ch) {
                case '(', '[' -> depth++;
                case '{' -> {
                    body |= depth == 0;
                    depth++;
                }
                case '<' -> angles++;
                case '>' -> {
                    angles = Math.max(0, angles - 1);
                }
                default -> { }
            }
            if (depth > 0) {
                return false;
            }
            if (body && ch == '}' && accessorFollows(cursor.line())) {
                body = false; // the body was an initializer's or the getter's, not the property's end
            }
            return body ? ch == '}' : listItem && angles == 0 && (ch == ',' || ch == ';');
        }
    }

    /** Whether the declaration carries on past the end of {@code line}. */
    private boolean continuesAfter(int line) {
        String code = code(line);
        if (code.isEmpty() || isAnnotationOnly(code) || endsUnfinished(code)) {
            return true;
        }
        if (accessorFollows(line)) {
            return true;
        }
        for (int next = line + 1; next <= lineCount(); next++) {
            String following = code(next);
            if (!following.isEmpty()) {
                return Arrays.stream(CONTINUES_AT_START).anyMatch(following::startsWith);
            }
        }
        return false;
    }

    /** Whether the first code after {@code line} is a property accessor, annotated or not. */
    private boolean accessorFollows(int line) {
        if (line >= lineCount()) {
            return false;
        }
        int i = skipWhitespace(text, lineStarts.get(line));
        while (i < text.length() && text.charAt(i) == '@') {
            int end = annotationEnd(text, i + 1);
            if (end < 0) {
                return false;
            }
            i = skipWhitespace(text, end);
        }
        return ACCESSOR.matcher(text).region(i, text.length()).lookingAt();
    }

    private static boolean endsUnfinished(String code) {
        return !code.endsWith("++") && !code.endsWith("--")
            && Arrays.stream(CONTINUES_AT_END).anyMatch(code::endsWith);
    }

    /** The trimmed text of {@code line} without its comments. */
    private String code(int line) {
        int start = lineStarts.get(line - 1);
        int end = line < lineCount() ? lineStarts.get(line) - 1 : text.length();
        return text.substring(start, Math.max(start, end)).strip();
    }

    /**
     * Whether {@code code} is annotations and nothing else: {@code @Name}, {@code @target:Name},
     * {@code @a.b.Name}, each optionally with a balanced argument list.
     */
    static boolean isAnnotationOnly(String code) {
        int i = skipWhitespace(code, 0);
        if (i == code.length()) {
            return false;
        }
        while (i < code.length()) {
            int end = code.charAt(i) == '@' ? annotationEnd(code, i + 1) : -1;
            if (end < 0) {
                return false;
            }
            i = skipWhitespace(code, end);
        }
        return true;
    }

    private static int skipWhitespace(String code, int from) {
        int i = from;
        while (i < code.length() && Character.isWhitespace(code.charAt(i))) {
            i++;
        }
        return i;
    }

    /** The index after the annotation whose name starts at {@code from}, or -1 when it is not one. */
    private static int annotationEnd(String code, int from) {
        int i = from;
        while (i < code.length() && (Character.isJavaIdentifierPart(code.charAt(i))
                || code.charAt(i) == '.' || code.charAt(i) == ':')) {
            i++;
        }
        if (i == from) {
            return -1;
        }
        return i < code.length() && code.charAt(i) == '(' ? closingParen(code, i) : i;
    }

    /** The index after the {@code )} matching the {@code (} at {@code open}, or -1. */
    private static int closingParen(String code, int open) {
        int depth = 0;
        boolean string = false;
        boolean escaped = false;
        for (int i = open; i < code.length(); i++) {
            char ch = code.charAt(i);
            if (string) {
                if (escaped) {
                    escaped = false;
                } else if (ch == '\\') {
                    escaped = true;
                } else if (ch == '"') {
                    string = false;
                }
            } else if (ch == '"') {
                string = true;
            } else if (ch == '(') {
                depth++;
            } else if (ch == ')' && --depth == 0) {
                return i + 1;
            }
        }
        return -1;
    }
}
