package se.deversity.vibetags.cli;

/**
 * Reads Groovy source, build scripts included, as text: blanks what is not code and leaves every
 * offset and line number where it was. {@link KotlinText} does the same for Kotlin, whose block
 * comments nest and which has no slashy strings. An unterminated comment or multi-line string runs to
 * the end of the text.
 */
final class GroovyText {

    private static final String DOLLAR_SLASHY = "$/";

    private static final String SLASHY = "/";

    /** The character before a {@code /} that starts a string; after a name or a bracket it divides. */
    private static final String BEFORE_A_VALUE = "(,=~:[!?{;&|<>+-*%";

    private GroovyText() {
    }

    /** {@code text} with every comment replaced by spaces, newlines kept. */
    static String withoutComments(String text) {
        return blanked(text, false);
    }

    /** {@code text} with every comment and the inside of every string replaced by spaces, newlines kept. */
    static String withoutCommentsAndStrings(String text) {
        return blanked(text, true);
    }

    private static String blanked(String text, boolean strings) {
        StringBuilder code = new StringBuilder(text);
        int i = 0;
        while (i < text.length()) {
            String quote = quoteAt(text, i);
            if (text.startsWith("//", i) || text.startsWith("/*", i)) {
                int end = commentEnd(text, i);
                blank(code, i, end);
                i = end;
            } else if (quote.isEmpty()) {
                i++;
            } else {
                int from = i + quote.length();
                int end = stringEnd(text, from, quote);
                if (strings) {
                    blank(code, from, end);
                }
                i = Math.min(end + quote.length(), text.length());
            }
        }
        return code.toString();
    }

    private static int commentEnd(String text, int start) {
        boolean line = text.startsWith("//", start);
        int end = text.indexOf(line ? "\n" : "*/", start + 2);
        if (end < 0) {
            return text.length();
        }
        return line ? end : end + 2;
    }

    /** The quote that opens a string at {@code at}, or empty. */
    private static String quoteAt(String text, int at) {
        for (String quote : new String[]{"'''", "\"\"\"", DOLLAR_SLASHY, "'", "\""}) {
            if (text.startsWith(quote, at)) {
                return quote;
            }
        }
        return text.charAt(at) == '/' && opensSlashyString(text, at) ? SLASHY : "";
    }

    /** Whether the {@code /} at {@code at} comes where a value can start and is closed on its own line. */
    private static boolean opensSlashyString(String text, int at) {
        int before = at - 1;
        while (before >= 0 && (text.charAt(before) == ' ' || text.charAt(before) == '\t')) {
            before--;
        }
        return before >= 0 && BEFORE_A_VALUE.indexOf(text.charAt(before)) >= 0
            && KotlinText.startsWith(text, stringEnd(text, at + 1, SLASHY), '/');
    }

    /** Where the string opened by {@code quote} closes; a one-character quote also ends at the line break. */
    private static int stringEnd(String text, int from, String quote) {
        if (quote.equals(DOLLAR_SLASHY)) {
            int end = text.indexOf("/$", from);
            return end < 0 ? text.length() : end;
        }
        int i = from;
        while (i < text.length() && !text.startsWith(quote, i)
                && (quote.length() > 1 || text.charAt(i) != '\n')) {
            i += text.charAt(i) == '\\' ? 2 : 1;
        }
        return Math.min(i, text.length());
    }

    private static void blank(StringBuilder code, int from, int to) {
        for (int i = from; i < to; i++) {
            if (code.charAt(i) != '\n') {
                code.setCharAt(i, ' ');
            }
        }
    }
}
