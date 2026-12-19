package se.deversity.vibetags.cli;

import java.util.ArrayList;
import java.util.List;

/**
 * Reads Kotlin source as text: blanks what is not code and finds where identifiers, annotations and
 * bracketed spans end. It knows nothing about declarations or guardrails; {@link
 * KotlinDeclarationWalk} builds those out of it. Every position is an offset into the text it was
 * given, and an unbalanced bracket ends at the text's end rather than failing.
 */
final class KotlinText {

    private static final String RAW_QUOTE = "\"\"\"";

    private KotlinText() {
    }

    /**
     * The source with every comment and the inside of every string and character literal replaced
     * by spaces, newlines kept, so offsets and line numbers still match the file and nothing a
     * comment or a {@code reason = "..."} says can look like a declaration. A name in backticks keeps
     * its quotes, and what is no identifier character in it becomes a {@code _}, so a brace in a
     * name opens no body (#1347).
     */
    static String blankCommentsAndStrings(String text) {
        StringBuilder sb = new StringBuilder(text.length());
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (text.startsWith("//", i)) {
                int end = text.indexOf('\n', i);
                i = blank(text, i, end < 0 ? text.length() : end, sb);
            } else if (text.startsWith("/*", i)) {
                i = blankBlockComment(text, i, sb);
            } else if (text.startsWith(RAW_QUOTE, i)) {
                i = blankRawString(text, i, sb);
            } else if (c == '"' || c == '\'') {
                i = blankQuoted(text, i, c, sb);
            } else if (c == '`') {
                i = joinBackticked(text, i, sb);
            } else {
                sb.append(c);
                i++;
            }
        }
        return sb.toString();
    }

    /** Kotlin block comments nest, so an inner comment's end does not end the outer one. */
    private static int blankBlockComment(String text, int start, StringBuilder sb) {
        int depth = 0;
        int i = start;
        while (i < text.length()) {
            if (text.startsWith("/*", i) || text.startsWith("*/", i)) {
                depth += text.charAt(i) == '/' ? 1 : -1;
                sb.append("  ");
                i += 2;
                if (depth == 0) {
                    return i;
                }
            } else {
                i = blank(text, i, i + 1, sb);
            }
        }
        return i;
    }

    /** A raw string, which ends at the last three quotes of a run; an unterminated one runs to the end of the text. */
    private static int blankRawString(String text, int start, StringBuilder sb) {
        int from = start + RAW_QUOTE.length();
        int end = text.indexOf(RAW_QUOTE, from);
        sb.append(RAW_QUOTE);
        if (end < 0) {
            return blank(text, from, text.length(), sb);
        }
        while (startsWith(text, end + RAW_QUOTE.length(), '"')) {
            end++; // the string ends with a quote of its own
        }
        blank(text, from, end, sb);
        sb.append(RAW_QUOTE);
        return end + RAW_QUOTE.length();
    }

    /** A one-line string or character literal; an unterminated one ends at the line break. */
    private static int blankQuoted(String text, int start, char quote, StringBuilder sb) {
        sb.append(quote);
        int i = start + 1;
        int n = text.length();
        while (i < n && text.charAt(i) != quote && text.charAt(i) != '\n') {
            boolean escape = text.charAt(i) == '\\' && i + 1 < n && text.charAt(i + 1) != '\n';
            i = blank(text, i, escape ? i + 2 : i + 1, sb);
        }
        if (i < n && text.charAt(i) == quote) {
            sb.append(quote);
            i++;
        }
        return i;
    }

    /** A name in backticks as one identifier between them; a backtick without another on its line is blanked. */
    private static int joinBackticked(String text, int start, StringBuilder sb) {
        int end = start + 1;
        while (end < text.length() && text.charAt(end) != '`' && text.charAt(end) != '\n') {
            end++;
        }
        if (!startsWith(text, end, '`')) {
            return blank(text, start, start + 1, sb);
        }
        sb.append('`');
        for (int i = start + 1; i < end; i++) {
            char c = text.charAt(i);
            sb.append(Character.isJavaIdentifierPart(c) ? c : '_');
        }
        sb.append('`');
        return end + 1;
    }

    /** Appends {@code [from, to)} as spaces, newlines kept; returns {@code to}. */
    private static int blank(String text, int from, int to, StringBuilder sb) {
        for (int i = from; i < to; i++) {
            sb.append(text.charAt(i) == '\n' ? '\n' : ' ');
        }
        return to;
    }

    /** End of the identifier starting at {@code from}, its backticks included. */
    static int identifierEnd(String code, int from) {
        if (startsWith(code, from, '`')) {
            return code.indexOf('`', from + 1) + 1;   // blanking left only pairs
        }
        int i = from;
        while (i < code.length() && Character.isJavaIdentifierPart(code.charAt(i))) {
            i++;
        }
        return i;
    }

    /** The identifier starting at {@code from}, after any whitespace, or empty. */
    static String wordAt(String code, int from) {
        int i = skipWhitespace(code, from);
        return startsIdentifier(code, i) ? code.substring(i, identifierEnd(code, i)) : "";
    }

    /** {@code name}, one or more identifiers, without the backticks it may be written in. */
    static String unquoted(String name) {
        return name.replace("`", "");
    }

    /** End of an annotation name: identifier characters, dots, and a use-site target's colon. */
    static int nameEnd(String code, int from) {
        int i = from;
        while (i < code.length()) {
            char c = code.charAt(i);
            if (!Character.isJavaIdentifierPart(c) && c != '.' && c != ':') {
                break;
            }
            i++;
        }
        return i;
    }

    /** End of an annotation, including an argument list written directly after its name. */
    static int annotationEnd(String code, int from) {
        int i = nameEnd(code, from);
        if (i < code.length() && code.charAt(i) == '(') {
            return closing(code, i, '(', ')') + 1;
        }
        return i;
    }

    /** Where code continues after the annotations, if any, written at {@code from}, whitespace skipped. */
    static int afterAnnotations(String code, int from) {
        int i = skipWhitespace(code, from);
        while (startsWith(code, i, '@')) {
            int list = nameEnd(code, i + 1);
            i = skipWhitespace(code, startsWith(code, list, '[')
                ? closing(code, list, '[', ']') + 1 : annotationEnd(code, i + 1));
        }
        return Math.min(i, code.length());
    }

    /**
     * The {@code (} opening a function's parameter list, outside angle brackets so a generic
     * receiver such as {@code Map<K, V>.name} is skipped; -1 when a character that cannot be part
     * of a function header comes first.
     */
    static int headerParen(String code, int from) {
        int depth = 0;
        for (int i = from; i < code.length(); i++) {
            char c = code.charAt(i);
            if (c == '<') {
                depth++;
            } else if (c == '>') {
                depth--;
            } else if (c == '(' && depth == 0) {
                return i;
            } else if ("{};=@".indexOf(c) >= 0) {
                return -1;
            }
        }
        return -1;
    }

    /** The last {@code .} outside angle brackets: where an extension receiver ends, or -1. */
    static int lastTopLevelDot(String header) {
        int depth = 0;
        int dot = -1;
        for (int i = 0; i < header.length(); i++) {
            char c = header.charAt(i);
            if (c == '<') {
                depth++;
            } else if (c == '>') {
                depth--;
            } else if (c == '.' && depth == 0) {
                dot = i;
            }
        }
        return dot;
    }

    /** Index of the bracket closing the one at {@code open}, or the text length when unbalanced. */
    static int closing(String code, int open, char opener, char closer) {
        int depth = 0;
        for (int i = open; i < code.length(); i++) {
            char c = code.charAt(i);
            if (c == opener) {
                depth++;
            } else if (c == closer && !isArrowHead(code, i)) {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return code.length();
    }

    /**
     * Splits {@code [from, to)} of {@code code}, a parameter list, at the commas that are not inside
     * brackets. After a parameter's {@code =} an angle bracket counts as a comparison: splitting type
     * arguments there yields a part that is no parameter, where not splitting would hide the next one.
     */
    static List<int[]> splitTopLevel(String code, int from, int to) {
        List<int[]> parts = new ArrayList<>();
        int depth = 0;
        int start = from;
        boolean inDefault = false;
        for (int i = from; i < to; i++) {
            char c = code.charAt(i);
            if ((inDefault ? "([{" : "(<[{").indexOf(c) >= 0) {
                depth++;
            } else if ((inDefault ? ")]}" : ")>]}").indexOf(c) >= 0 && !isArrowHead(code, i)) {
                depth = Math.max(0, depth - 1); // the > of type arguments split in a default value
            } else if (c == '=' && depth == 0) {
                inDefault = true;
            } else if (c == ',' && depth == 0) {
                parts.add(new int[]{start, i});
                start = i + 1;
                inDefault = false;
            }
        }
        parts.add(new int[]{start, to});
        return parts;
    }

    /** The {@code >} of a function type's {@code ->}, which closes no bracket. */
    private static boolean isArrowHead(String code, int i) {
        return code.charAt(i) == '>' && i > 0 && code.charAt(i - 1) == '-';
    }

    static int skipWhitespace(String code, int from) {
        int i = from;
        while (i < code.length() && Character.isWhitespace(code.charAt(i))) {
            i++;
        }
        return i;
    }

    /** Where code continues after an optional {@code <...>} list, whitespace on both sides skipped. */
    static int afterTypeParameters(String code, int from) {
        int i = skipWhitespace(code, from);
        return startsWith(code, i, '<') ? skipWhitespace(code, closing(code, i, '<', '>') + 1) : i;
    }

    /** Whether {@code code} has {@code expected} at {@code at}; false past the end. */
    static boolean startsWith(String code, int at, char expected) {
        return at < code.length() && code.charAt(at) == expected;
    }

    /** Whether an identifier, in backticks or not, starts at {@code at}; false past the end. */
    static boolean startsIdentifier(String code, int at) {
        return startsWith(code, at, '`')
            || (at < code.length() && Character.isJavaIdentifierStart(code.charAt(at)));
    }

    /** The 1-based line {@code offset} is on. */
    static int lineOf(String code, int offset) {
        int line = 1;
        for (int i = 0; i < offset; i++) {
            if (code.charAt(i) == '\n') {
                line++;
            }
        }
        return line;
    }
}
