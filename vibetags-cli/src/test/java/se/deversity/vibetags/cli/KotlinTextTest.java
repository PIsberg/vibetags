package se.deversity.vibetags.cli;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@link KotlinText}: offsets stay true to the file, and text that stops early ends at its own end. */
class KotlinTextTest {

    private static void blanked(String expected, String source) {
        assertEquals(expected, KotlinText.blankCommentsAndStrings(source));
        assertEquals(source.length(), expected.length(), "blanking must keep every offset");
    }

    @Test
    void commentsAreBlankedWithTheirNewlinesKept() {
        blanked("a      \nb", "a // x{\nb");
        blanked("a       ", "a // end");
        blanked("a    \n    b", "a /*{\n} */b");
        // Kotlin block comments nest.
        blanked("           b", "/*a/*b*/c*/b");
        blanked("      ", "/* a b");
        blanked("       ", "/*/* */");
    }

    @Test
    void stringsKeepTheirQuotesAndLoseTheirInside() {
        blanked("f(\"   \")", "f(\"a{b\")");
        blanked("'  ' ' '", "'\\'' '{'");
        blanked("\"    \"x", "\"a\\\"b\"x");
        blanked("\"\"\"   \n \"\"\"x", "\"\"\"a\"b\n}\"\"\"x");
        blanked("\"\" x", "\"\" x");
        blanked("\"\"\"  \"\"\"y", "\"\"\"x\"\"\"\"y");   // a raw string ends at the last three quotes
        blanked("\"\"\"   \"\"\"y", "\"\"\"x\"\"\"\"\"y");
        blanked("\"\"\"\"\"\"y", "\"\"\"\"\"\"y");
    }

    @Test
    void anUnterminatedLiteralEndsAtTheLineOrTheText() {
        blanked("\"  \nfun", "\"ab\nfun");
        blanked("\" \nfun", "\"\\\nfun");   // a backslash does not escape the line break
        blanked("\"  ", "\"ab");
        blanked("\"  ", "\"a\\");
        blanked("\"\"\"  \n ", "\"\"\"ab\nc");
    }

    @Test
    void wordsAndAnnotationNames() {
        assertEquals("fun", KotlinText.wordAt("  fun f", 0));
        assertEquals("", KotlinText.wordAt("  (", 0));
        assertEquals("", KotlinText.wordAt("  ", 0));
        assertEquals(3, KotlinText.identifierEnd("ab1-c", 0));
        assertEquals(9, KotlinText.nameEnd("get:a.b_1(x)", 0));
        assertEquals(12, KotlinText.annotationEnd("get:a.b_1(x) y", 0));
        assertEquals(1, KotlinText.annotationEnd("A (x)", 0));
        assertEquals(1, KotlinText.annotationEnd("A", 0));
        assertTrue(KotlinText.startsIdentifier("(a", 1));
        assertFalse(KotlinText.startsIdentifier("(a", 0));
        assertFalse(KotlinText.startsIdentifier("(a", 2));
        assertTrue(KotlinText.startsWith("ab", 1, 'b'));
        assertFalse(KotlinText.startsWith("ab", 2, 'b'));
    }

    @Test
    void closingMatchesNestedBracketsAndIgnoresArrows() {
        assertEquals(5, KotlinText.closing("(a(b))c", 0, '(', ')'));
        assertEquals(12, KotlinText.closing("<(A) -> B, C>", 0, '<', '>'));
        assertEquals(3, KotlinText.closing("(a(", 0, '(', ')'));
    }

    @Test
    void afterTypeParameters() {
        assertEquals(12, KotlinText.afterTypeParameters(" <T : L<A>> f", 0));
        assertEquals(2, KotlinText.afterTypeParameters("  f<T>", 0));
        assertTrue(KotlinText.afterTypeParameters("<T", 0) >= 2, "an unclosed list runs to the end");
    }

    @Test
    void headerParenIsTheParameterListsOwn() {
        assertEquals(13, KotlinText.headerParen("Map<(K), V>.f(x)", 0));
        assertEquals(-1, KotlinText.headerParen("f", 0));
        for (char stop : "{};=@".toCharArray()) {
            assertEquals(-1, KotlinText.headerParen("f" + stop + "()", 0), "stopped by " + stop);
        }
    }

    @Test
    void lastTopLevelDotIsNotOneInsideTypeArguments() {
        assertEquals(6, KotlinText.lastTopLevelDot("A<b.C>.f"));
        assertEquals(3, KotlinText.lastTopLevelDot("a.b.f"));
        assertEquals(-1, KotlinText.lastTopLevelDot("f<a.b>"));
    }

    @Test
    void splitTopLevelCutsOnlyAtCommasOutsideBrackets() {
        String code = "(a: M<K, V>, b: (X, Y) -> Z, c: T = f[1, 2] { 3, 4 }, d)";
        List<String> parts = KotlinText.splitTopLevel(code, 1, code.length() - 1).stream()
            .map(span -> code.substring(span[0], span[1])).toList();
        assertEquals(List.of("a: M<K, V>", " b: (X, Y) -> Z", " c: T = f[1, 2] { 3, 4 }", " d"), parts);
        assertEquals(1, KotlinText.splitTopLevel("()", 1, 1).size());
    }

    @Test
    void splitTopLevelReadsAnAngleBracketInADefaultAsAComparison() {
        String code = "a: B = 1 < 2, b: M<K, V> = x >= (y > z), c: C";
        List<String> parts = KotlinText.splitTopLevel(code, 0, code.length()).stream()
            .map(span -> code.substring(span[0], span[1])).toList();
        assertEquals(List.of("a: B = 1 < 2", " b: M<K, V> = x >= (y > z)", " c: C"), parts);
    }

    @Test
    void linesAreCountedFromOne() {
        assertEquals(1, KotlinText.lineOf("a\nb\n", 0));
        assertEquals(1, KotlinText.lineOf("a\nb\n", 1));
        assertEquals(2, KotlinText.lineOf("a\nb\n", 2));
        assertEquals(3, KotlinText.lineOf("a\nb\n", 4));
    }

    /** A name in backticks stays one identifier, whatever is written in it (#1347). */
    @Test
    void aNameInBackticksIsOneIdentifier() {
        assertEquals("fun `a___b`() {}", KotlinText.blankCommentsAndStrings("fun `a { b`() {}"));
        assertEquals("`_____` x", KotlinText.blankCommentsAndStrings("`\"//'(` x"));
        assertEquals("a  b\nc `d`", KotlinText.blankCommentsAndStrings("a `b\nc `d`"));   // no name spans lines
        assertEquals(8, KotlinText.identifierEnd("f `a_b_`.c", 2));
        assertEquals("`a_b`", KotlinText.wordAt(" `a_b` c", 0));
        assertTrue(KotlinText.startsIdentifier("`a`", 0));
    }
}
