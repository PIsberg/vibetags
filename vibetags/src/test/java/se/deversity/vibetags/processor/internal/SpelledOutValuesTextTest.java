package se.deversity.vibetags.processor.internal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The text checks the early exit relies on without the Tree API (#1062). A false match here vouches
 * for a value the sources do not determine, so each case below is the near miss that would.
 */
class SpelledOutValuesTextTest {

    @Test
    void aNumberIsFoundOnlyAsAWholeToken() {
        assertTrue(SpelledOutValues.givenAsToken("coverageGoal = 90)", "90"));
        assertFalse(SpelledOutValues.givenAsToken("coverageGoal = 90)", "9"),
            "9 is part of 90, not a literal 9");
        assertFalse(SpelledOutValues.givenAsToken("boolean trueValue = false;", "true"),
            "true inside an identifier is not the literal");
    }

    @Test
    void aStringIsMatchedAsItsJavaLiteral() {
        assertEquals("\"say \\\"hi\\\" C:\\\\tmp\\n\"", SpelledOutValues.javaLiteral("say \"hi\" C:\\tmp\n"));
        String source = "@AILocked(reason = \"ledger maths is \\\"audited\\\"\")";
        assertTrue(SpelledOutValues.givenAsText(source,
            SpelledOutValues.javaLiteral("ledger maths is \"audited\"")));
        assertFalse(SpelledOutValues.givenAsText(source,
            SpelledOutValues.javaLiteral("ledger maths")),
            "a prefix of a literal is not that literal: the closing quote must match too");
    }

    @Test
    void aLiteralWhoseOpeningQuoteIsEscapedIsInsideAnotherLiteral() {
        // "x\"plain" holds the text "plain" after an escaped quote: not a literal of its own.
        assertFalse(SpelledOutValues.givenAsText("String a = \"x\\\"plain\";", "\"plain\""));
    }

    /** Where a value's text vouches for it (#1257): {@code ^} marks where the value starts. */
    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
        an attribute                         | @AILocked(reason = ^"v")                | true
        an attribute with no spaces          | @AILocked(reason=^"v")                  | true
        an attribute across lines            | @AILocked(reason =NL    ^"v")           | true
        a constant's initializer             | static final String V = ^"v";           | true
        a negative number                    | int GOAL = ^-80;                        | true
        an annotation's only argument        | @AICallersOnly(^"v")                    | true
        a qualified annotation's argument    | @a.b.AICallersOnly( ^"v")               | true
        a brace initializer's first element  | @AICallersOnly({^"v"})                  | true
        a later element                      | @AICallersOnly({"a", ^"v"})             | true
        a later element after a parenthesis  | @AICallersOnly({"a(", ^"v"})            | true
        a later element after a nested call  | String[] a = {f(1, 2), ^"v"};           | true
        an annotation's later argument       | @A(x = 1, ^"v")                         | true
        a Kotlin constant                    | const val V = ^"v"                      | true
        a Kotlin array literal               | @AICallersOnly([^"v"])                  | true
        a Kotlin array literal's later item  | @AICallersOnly(["a", ^"v"])             | true
        Kotlin arrayOf                       | @AICallersOnly(arrayOf("a", ^"v"))      | true
        Kotlin intArrayOf                    | x = intArrayOf(^2)                      | true
        an index (still vouches: a heuristic)| a[^2]                                   | true
        a call named like arrayOf            | arrayOfficial(^"v")                     | false
        an unterminated quote before a list  | {'x, ^"v"                               | false
        returned                             | return ^"v";                            | false
        a call's only argument               | log(^"v");                              | false
        a call's later argument              | put("k", ^"v");                         | false
        a call's argument after a brace char | f(g('{'), ^"v");                        | false
        a call inside an initializer element | String[] a = {f("x", ^"v")};            | false
        compared with ==                     | s == ^"v"                               | false
        compared with !=                     | s != ^"v"                               | false
        compared with <=                     | n <= ^2                                 | false
        compound assignment                  | s += ^"v"                               | false
        concatenated                         | "a" + ^"v"                              | false
        a list after a statement             | a(); b, ^"v"                            | false
        at the very start                    | ^"v"                                    | false
        a lambda body                        | () -> ^"v"                              | false
        """)
    void aValueIsGivenOnlyWhereASourceCouldGiveItToAnAnnotation(String shape, String marked, boolean given) {
        String text = marked.replace("NL", "\n");
        int at = text.indexOf('^');
        assertEquals(given, SpelledOutValues.givenAt(text.replace("^", ""), at), shape);
    }
}
