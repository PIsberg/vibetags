package se.deversity.vibetags.cli;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * What {@link GroovyText} takes for a comment and for a string. A {@code #} stands for each blanked
 * character below, so that an offset that moved shows up as a wrong count.
 */
class GroovyTextTest {

    private static String code(String text) {
        return marked(text, GroovyText.withoutCommentsAndStrings(text));
    }

    private static String uncommented(String text) {
        return marked(text, GroovyText.withoutComments(text));
    }

    /** {@code blanked} with a # wherever it has a space that {@code text} does not. */
    private static String marked(String text, String blanked) {
        assertEquals(text.length(), blanked.length(), text);
        StringBuilder sb = new StringBuilder(blanked);
        for (int i = 0; i < sb.length(); i++) {
            if (sb.charAt(i) != text.charAt(i)) {
                assertEquals(' ', sb.charAt(i), text);
                sb.setCharAt(i, '#');
            }
        }
        return sb.toString();
    }

    @Test
    void bothKindsOfCommentAreBlanked() {
        for (String text : List.of("a //bc\nd", "a /*b*/d", "a /*b\nc*/d", "a /*/ b */d")) {
            assertEquals(code(text), uncommented(text), text);
        }
        assertEquals("a ####\nd", code("a //bc\nd"));
        assertEquals("a #####d", code("a /*b*/d"));
        assertEquals("a ###\n###d", code("a /*b\nc*/d"));
        assertEquals("a ### # ##d", code("a /*/ b */d"));
        assertEquals("a ###", code("a /*b"));
        assertEquals("a ##", code("a //"));
    }

    /** Groovy ends a block comment at the first close, unlike Kotlin. */
    @Test
    void blockCommentsDoNotNest() {
        assertEquals("## ## # ## c */", code("/* /* b */ c */"));
    }

    @Test
    void aStringKeepsItsQuotes_andWhatLooksLikeACommentInIt() {
        assertEquals("f '######' x", code("f 'a//b/*' x"));
        assertEquals("f 'a//b/*' x", uncommented("f 'a//b/*' x"));
        assertEquals("f \"####\" x", code("f \"'/*'\" x"));
        assertEquals("f '#####' x", code("f 'it\\'s' x"));
        assertEquals("f '' x ''", code("f '' x ''"));
        assertEquals("f '##\n b", code("f 'ab\n b"));
    }

    @Test
    void aTripleQuotedStringSpansLines() {
        for (String quotes : List.of("'''", "\"\"\"")) {
            assertEquals(quotes + "#\n####" + quotes + " x", code(quotes + "a\nit's" + quotes + " x"), quotes);
            assertEquals(quotes + "#\n#", code(quotes + "a\nb"), quotes);
        }
    }

    @Test
    void aSlashOpensAStringOnlyWhereAValueCanStart() {
        assertEquals("a = /#####/ ## #", code("a = /x\\/*'/ // b"));
        assertEquals("a =~ /##/; b", code("a =~ /'\"/; b"));
        assertEquals("a / b / '#'", code("a / b / 'c'"));
        assertEquals("(a) / b", code("(a) / b"));
        assertEquals("a = / b", code("a = / b"));
        assertEquals("$/####\n#/$ x", code("$/'\"/*\nb/$ x"));
    }
}
