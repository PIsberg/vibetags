package se.deversity.vibetags.ksp.internal;

/**
 * A position in Kotlin source text and the 1-based line it is on, which can step over what is not
 * code: comments, strings with their templates, and character literals. {@link KotlinExtent} walks a
 * declaration with it, so a brace inside any of those never counts as one of the declaration's.
 */
final class KotlinCursor {

    private static final String RAW_QUOTE = "\"\"\"";

    private final String source;
    private int pos;
    private int line;

    KotlinCursor(String source, int pos, int line) {
        this.source = source;
        this.pos = pos;
        this.line = line;
    }

    int line() {
        return line;
    }

    /** The offset in the source, which an unclosed literal can leave past its end. */
    int position() {
        return pos;
    }

    boolean atEnd() {
        return pos >= source.length();
    }

    /** The character at the cursor, which must not be at the end. */
    char current() {
        return source.charAt(pos);
    }

    void advance() {
        if (current() == '\n') {
            line++;
        }
        pos++;
    }

    /** Skips a comment, literal or backticked name at the cursor; false when there is none. */
    boolean skipNonCode() {
        return skipComment() || skipLiteral();
    }

    boolean skipComment() {
        if (at("//")) {
            while (!atEnd() && current() != '\n') {
                pos++;
            }
        } else if (at("/*")) {
            skipBlockComment();
        } else {
            return false;
        }
        return true;
    }

    /** Skips a string, a character literal or a backticked name, which may hold any of the others' quotes. */
    boolean skipLiteral() {
        if (at(RAW_QUOTE)) {
            skipRawString();
        } else if (at("\"")) {
            skipString();
        } else if (at("'")) {
            skipCharacter();
        } else if (at("`")) {
            skipBacktickedName();
        } else {
            return false;
        }
        return true;
    }

    private boolean at(String text) {
        return source.startsWith(text, pos);
    }

    /** Kotlin block comments nest. */
    private void skipBlockComment() {
        int nesting = 0;
        while (!atEnd()) {
            if (at("/*")) {
                nesting++;
                pos += 2;
            } else if (at("*/")) {
                nesting--;
                pos += 2;
                if (nesting == 0) {
                    return;
                }
            } else {
                advance();
            }
        }
    }

    private void skipCharacter() {
        pos++;
        while (!atEnd() && current() != '\'' && current() != '\n') {
            pos += current() == '\\' ? 2 : 1;
        }
        pos++;
    }

    private void skipBacktickedName() {
        pos++;
        while (!atEnd() && current() != '`' && current() != '\n') {
            pos++;
        }
        if (at("`")) {
            pos++;
        }
    }

    /** A plain string, with {@code ${...}} templates, whose braces may nest strings again. */
    private void skipString() {
        pos++;
        while (!atEnd()) {
            if (at("\"")) {
                pos++;
                return;
            }
            if (at("\\")) {
                pos += 2;
            } else {
                skipStringPart();
            }
        }
    }

    /** A raw string: no escapes, and it may end in more quotes than three. */
    private void skipRawString() {
        pos += RAW_QUOTE.length();
        while (!atEnd()) {
            if (at(RAW_QUOTE)) {
                pos += RAW_QUOTE.length();
                while (at("\"")) {
                    pos++;
                }
                return;
            }
            skipStringPart();
        }
    }

    /** One template or one character of a string's text. */
    private void skipStringPart() {
        if (at("${")) {
            pos += 2;
            skipTemplate();
        } else {
            advance();
        }
    }

    private void skipTemplate() {
        int depth = 1;
        while (!atEnd() && depth > 0) {
            if (skipNonCode()) {
                continue;
            }
            if (at("{")) {
                depth++;
            } else if (at("}")) {
                depth--;
            }
            advance();
        }
    }
}
