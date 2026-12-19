package se.deversity.vibetags.ksp.internal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Where a Kotlin declaration ends, read from its text (#757). Line numbers are 1-based. */
class KotlinExtentTest {

    private static final String SOURCE = String.join("\n",
        "package p",                                                  // 1
        "",                                                           // 2
        "@AILocked(reason = \"a (paren) and a } brace\")",            // 3
        "@get:JvmName(\"x\")",                                        // 4
        "class Vault(",                                               // 5
        "    @AILocked val id: Map<String, Int>,",                    // 6
        "    val name: String = \"}\",",                              // 7
        ") : Base(), Other {",                                        // 8
        "    fun oneLine(): Int = 1",                                 // 9
        "    fun block(x: Int): Int {",                               // 10
        "        val s = \"${x + 1} { \"",                            // 11
        "        /* a } in /* a nested */ comment */",                // 12
        "        return x",                                           // 13
        "    }",                                                      // 14
        "    fun expression() =",                                     // 15
        "        listOf(1)",                                          // 16
        "            .map { it }",                                    // 17
        "    val computed: Int?",                                     // 18
        "        get() = null",                                       // 19
        "    val plain: Int? = null",                                 // 20
        "    val lazy by lazy {",                                     // 21
        "        1",                                                  // 22
        "    }",                                                      // 23
        "    abstract fun area(): Double",                            // 24
        "}",                                                          // 25
        "",                                                           // 26
        "enum class Color(val rgb: Int) {",                           // 27
        "    RED(1),",                                                // 28
        "    GREEN(",                                                 // 29
        "        2",                                                  // 30
        "    );",                                                     // 31
        "}",                                                          // 32
        "val raw = \"\"\"",                                           // 33
        "  { unbalanced",                                             // 34
        "\"\"\"");                                                    // 35

    private final KotlinExtent extent = new KotlinExtent(SOURCE);

    @Test
    void aClassEndsWhereItsBodyCloses() {
        assertEquals(25, extent.end(5, false));
    }

    @Test
    void theStartIncludesTheAnnotationLinesAbove() {
        assertEquals(3, extent.start(5));
        assertEquals(9, extent.start(9), "the line above is code, not an annotation");
    }

    @Test
    void aConstructorPropertyEndsAtItsCommaNotInsideItsGenerics() {
        assertEquals(6, extent.end(6, true));
        assertEquals(7, extent.end(7, true), "a brace inside a string does not count");
    }

    @Test
    void oneLineAndBlockFunctions() {
        assertEquals(9, extent.end(9, false));
        assertEquals(14, extent.end(10, false), "templates and nested comments are skipped");
    }

    @Test
    void anExpressionBodyContinuesAcrossOperatorLines() {
        assertEquals(17, extent.end(15, false));
    }

    @Test
    void aPropertyWithAnAccessorOnTheNextLine() {
        assertEquals(19, extent.end(18, false));
        assertEquals(20, extent.end(20, false), "a nullable type at the end of a line is complete");
    }

    @Test
    void aDelegateBodyIsPartOfTheProperty() {
        assertEquals(23, extent.end(21, false));
    }

    @Test
    void aMemberNeverRunsIntoItsClassesClosingBrace() {
        assertEquals(24, extent.end(24, false));
    }

    @Test
    void enumEntriesEndAtTheirCommaOrSemicolon() {
        assertEquals(28, extent.end(28, true));
        assertEquals(31, extent.end(29, true));
    }

    @Test
    void aRawStringHidesItsBraces() {
        assertEquals(35, extent.end(33, false));
    }

    @Test
    void annotationOnlyLines() {
        assertTrue(KotlinExtent.isAnnotationOnly("@AILocked(reason = \"a ) paren\")"));
        assertTrue(KotlinExtent.isAnnotationOnly("@get:JvmName(\"x\") @Deprecated(\"y\")"));
        assertTrue(KotlinExtent.isAnnotationOnly("@kotlin.jvm.JvmStatic"));
        assertFalse(KotlinExtent.isAnnotationOnly("@AILocked fun f() = 1"));
        assertFalse(KotlinExtent.isAnnotationOnly("fun f()"));
        assertFalse(KotlinExtent.isAnnotationOnly(""));
    }

    @Test
    void outOfRangeLinesAreReturnedAsGiven() {
        assertEquals(99, extent.end(99, false));
        assertEquals(35, extent.start(99));
    }

    /** The last line of the declaration on line 1 of {@code lines}. */
    private static int endOfFirst(boolean listItem, String... lines) {
        return new KotlinExtent(String.join("\n", lines)).end(1, listItem);
    }

    @Test
    void aLineThatEndsUnfinishedContinues() {
        for (String end : new String[]{"=", "->", ".", "(", "[", ":", "&&", "||", "+", "-", "*", "/", "%", "?:"}) {
            // A bracket is closed again so that only the line's end decides.
            String rest = "(".equals(end) ? "b)" : "[".equals(end) ? "b]" : "b";
            assertEquals(2, endOfFirst(false, "val a = x " + end, rest, "val c = 1"), end);
        }
        for (String end : new String[]{"i++", "i--", "i!!", "", "Int?", "a, b", "i ++", "i --"}) {
            assertEquals(1, endOfFirst(false, "val a = " + end + " ok".repeat(end.isEmpty() ? 1 : 0), "b", "val c = 1"), end);
        }
    }

    @Test
    void aNextLineThatStartsWithAContinuationIsIncluded() {
        for (String start : new String[]{".b()", "?.b()", "?: b", "&& b", "|| b", "= b", ": B", "-> b", "+ b", "- b",
                "* b", "/ b", "where T : B", "by b", "get() = 1", "get(", "set(v) = Unit", "private set",
                "internal set", "protected set", "public set"}) {
            String code = "get(".equals(start) ? "get() = 1" : start;
            assertEquals(2, endOfFirst(false, "val a: B", code, "val c = 1"), start);
            assertEquals(4, endOfFirst(false, "val a: B", "", "  ", code, "val c = 1"), "blank lines before " + start);
        }
        for (String start : new String[]{"val b = 1", "whereabouts()", "bypass()", "getter()", "private val b = 1",
                "% b", "@A"}) {
            assertEquals(1, endOfFirst(false, "val a: B", start, "val c = 1"), start);
        }
    }

    @Test
    void theNextLineIsReadWithoutItsTrailingComment() {
        assertEquals(1, endOfFirst(false, "val a = 1 // and =", "// = nothing", "val b = 2"));
        assertEquals(2, endOfFirst(false, "val a = // the value", "    1", "val b = 2"));
        assertEquals(1, endOfFirst(false, "val a = \"// =\"", "val b = 2"), "not a comment inside a string");
        assertEquals(1, endOfFirst(false, "val a = 1", "", ""), "nothing follows");
    }

    @Test
    void aBodyOnTheNextLineBelongsToTheDeclaration() {
        assertEquals(4, endOfFirst(false, "fun f()", "{", "  g()", "}", "val b = 2"));
        assertEquals(2, endOfFirst(false, "class A", "    : Base(1), Other {}", "val b = 2"));
        assertEquals(3, endOfFirst(false, "@A(1)", "@B", "class C", "val b = 2"));
    }

    @Test
    void bracketsKeepADeclarationOpenAndOnlyABraceMakesABody() {
        assertEquals(3, endOfFirst(false, "val a = f(", "  1", ")", "val b = 2"));
        assertEquals(3, endOfFirst(false, "val a = b[", "  1", "]", "val b = 2"));
        assertEquals(5, endOfFirst(false, "fun f(", "  g: () -> Unit = { }", ") {", "  if (a) { b[1] }", "}", "val b = 2"));
        assertEquals(1, endOfFirst(false, "fun f() { g() } val b = {", "}"), "the first body ends it");
        assertEquals(2, endOfFirst(false, "fun f() {", "  g()"), "an unclosed body runs to the end of the text");
    }

    @Test
    void aClosingBracketOfTheEnclosingScopeIsNotPartOfTheDeclaration() {
        for (String close : new String[]{")", "]", "}"}) {
            assertEquals(1, endOfFirst(true, "val a: Int", close + " val b = 2"), close);
            assertEquals(1, endOfFirst(true, "val a: Int" + close, "val b = 2"), close);
            assertEquals(1, endOfFirst(false, "val a =", close), "nothing after the operator, " + close);
        }
    }

    @Test
    void onlyAListItemEndsAtACommaOrSemicolon() {
        for (String end : new String[]{",", ";"}) {
            assertEquals(1, endOfFirst(true, "val a: Int =" + end, "1", "val b"), end);
            assertEquals(2, endOfFirst(false, "val a: Int =" + end + " =", "1", "val b"), end);
            assertEquals(2, endOfFirst(true, "val a: Map<A" + end + " B> =", "    f()" + end, "val b"), end);
            assertEquals(2, endOfFirst(true, "val a: Map<A<B>" + end + " C> =", "    f()" + end, "val b"), end);
            assertEquals(1, endOfFirst(true, "val a: List<A>" + end + " val b =", "    1" + end, "val c"), end);
            assertEquals(2, endOfFirst(true, "val a: A = f(1" + end, "    2)" + end, "val b"), end);
        }
        assertEquals(3, endOfFirst(true, "RED {", "  override val a = 1;", "},", "GREEN,"), "its body hides them");
        assertEquals(1, endOfFirst(true, "val a: A>,", "val b"), "a stray > closes nothing");
    }

    @Test
    void commentsAreSkippedWithEverythingInThem() {
        assertEquals(3, endOfFirst(false, "fun f() { // }", "  /* } /* } */ } */", "}", "val b = 2"));
        assertEquals(4, endOfFirst(false, "fun f() { /*", " } */ g() /**/", " /", "}", "val b = 2"));
        assertEquals(1, endOfFirst(false, "fun f() { /* never closed", "}"));
        assertEquals(2, endOfFirst(false, "fun f() { // at the end of the text", "} // }"));
    }

    @Test
    void charactersAreSkippedWithTheirEscapes() {
        assertEquals(2, endOfFirst(false, "fun f() { g('}', '\\'', '}', '\\\\', '{')", "}", "val b = 2"));
        assertEquals(2, endOfFirst(false, "fun f() { g('", "}", "val b = 2"), "an unclosed one ends with its line");
    }

    @Test
    void plainStringsAreSkippedWithTheirEscapesAndTemplates() {
        assertEquals(2, endOfFirst(false, "fun f() { g(\"}\", \"\\\"}\", \"\\\\\", \"\")", "}", "val b = 2"));
        assertEquals(2, endOfFirst(false, "fun f() { g(\"${h(\"}\") { \"${'}'}\" }} }\", \"$a}\", \"$\")", "}", "val b = 2"));
        assertEquals(4, endOfFirst(false, "fun f() { g(\"${", "  if (a) { /* } */ 1 } else { 2 }", "}}\")", "}", "val b = 2"));
    }

    @Test
    void rawStringsHaveNoEscapesAndMayEndInExtraQuotes() {
        String q = "\"\"\"";
        assertEquals(2, endOfFirst(false, "fun f() { g(" + q + "}\\" + q + ")", "}", "val b = 2"));
        assertEquals(2, endOfFirst(false, "fun f() { g(" + q + "a \"}\" b\"" + q + ")", "}", "val b = 2"));
        assertEquals(2, endOfFirst(false, "fun f() { g(" + q + "${\"}\"}}" + q + ")", "}", "val b = 2"));
        assertEquals(4, endOfFirst(false, "val a = " + q, " }", " ${ b { 1 } }", q, "val b = 2"));
    }

    @Test
    void theStartStopsAtTheFirstLineThatIsNotAnAnnotation() {
        KotlinExtent annotated = new KotlinExtent("@A\n@B(1) @C // why\n@file:D\n\n@E\n@F fun f()\nfun g()");
        assertEquals(1, annotated.start(3));
        assertEquals(1, annotated.start(1));
        assertEquals(1, annotated.start(0));
        assertEquals(5, annotated.start(6), "a blank line separates");
        assertEquals(7, annotated.start(7), "an annotated declaration is not an annotation line");
        assertEquals(7, annotated.lineCount());
        assertEquals(0, annotated.end(0, false));
        assertEquals(8, annotated.end(8, false));
    }

    @Test
    void whatCountsAsAnAnnotationLine() {
        for (String line : new String[]{"@A", " @A\t@B ", "@A()", "@A(b = [1, (2)])", "@A(\"\\\")\")", "@A(\")\")@B", "@A@B"}) {
            assertTrue(KotlinExtent.isAnnotationOnly(line), line);
        }
        for (String line : new String[]{"   ", "@", "@ A", "@A(", "@A(\")", "@A(1) x", "@A)", "@A ()", "a@A", "@A(1))"}) {
            assertFalse(KotlinExtent.isAnnotationOnly(line), line);
        }
    }

    @Test
    void aCommentIsNeverAnOperator() {
        assertEquals(1, endOfFirst(false, "val a: Int = 1", "", "/** Doc. */", "fun other() {", "  x()", "}"));
        assertEquals(1, endOfFirst(false, "abstract fun a(): Int", "", "/**", " * Doc.", " */", "abstract fun b(): Int"));
        assertEquals(1, endOfFirst(false, "val a = 1", "/* note */", "val b = 2"));
        assertEquals(1, endOfFirst(false, "val a = 1 /* note */", "val b = 2"));
        assertEquals(1, endOfFirst(false, "val a = 1 /* two", "lines = */", "val b = 2"));
        assertEquals(1, endOfFirst(true, "RED(1) /* last */", "// the end", "}"));
        assertEquals(2, endOfFirst(false, "val a = b /", "    c", "val d = 1"), "a division still is one");
    }

    @Test
    void aCommentDoesNotHideWhatContinues() {
        assertEquals(2, endOfFirst(false, "val a = /* the value */", "    1", "val b = 2"));
        assertEquals(3, endOfFirst(false, "val a: Int /* why */", "    /** Doc. */", "    get() = 1", "val b = 2"));
        assertEquals(1, new KotlinExtent("@A /* why */\nfun f()").start(2));
    }

    @Test
    void aBacktickedNameHidesItsQuotesAndBraces() {
        assertEquals(3, endOfFirst(false, "fun `it's a { test`() {", "  g()", "}", "val b = 2"));
        assertEquals(1, endOfFirst(false, "val `a \" b` = 1", "/** it's */", "val c = \"x\""));
    }

    @Test
    void anAnnotatedAccessorBelongsToItsProperty() {
        assertEquals(3, endOfFirst(false, "var a: Int", "    @AILocked(reason = \"r\") get() = 1",
            "    @A @b.C(1) set(value) {}", "val b = 2"));
        assertEquals(3, endOfFirst(false, "var a: Int = 1", "    @Inject", "    set", "val b = 2"));
        assertEquals(2, endOfFirst(false, "var a: Int = 1", "    @Inject internal set", "val b = 2"));
        assertEquals(4, endOfFirst(false, "val a: Int", "    @AILocked(", "        reason = \"a ) paren\",",
            "    ) get() = 1", "val b = 2"));
        assertEquals(2, endOfFirst(false, "val a: Int", "    inline get() = 1", "val b = 2"));
    }

    @Test
    void anAccessorAfterABlockBodyStillBelongsToItsProperty() {
        assertEquals(8, endOfFirst(false, "var a: Int", "    get() {", "        return 1", "    }", "",
            "    @A", "    private set(value) {", "    }", "val b = 2"));
        assertEquals(4, endOfFirst(false, "var a: Int = run {", "    1", "}", "    private set", "val b = 2"));
    }

    @Test
    void whatOnlyLooksLikeAnAccessorIsTheNextDeclaration() {
        assertEquals(1, endOfFirst(false, "val a = 1", "@AILocked val b = 2"));
        assertEquals(1, endOfFirst(false, "val a = 1", "@AILocked", "fun get() = 1"));
        assertEquals(1, endOfFirst(false, "val a = 1", "val set = 2"));
        assertEquals(3, endOfFirst(false, "val a by lazy {", "    1", "}", "fun get() = 1"));
        assertEquals(1, endOfFirst(false, "val a = 1", "@Unclosed(", "get() = 1"));
    }

    @Test
    void aSupertypeListMayBreakOnEitherSideOfItsCommas() {
        assertEquals(5, endOfFirst(false, "class L", "    : A", "    , B {", "  val x = 1", "}", "val b = 2"));
        assertEquals(3, endOfFirst(false, "class L : A,", "    B {", "}", "val b = 2"));
        assertEquals(1, endOfFirst(true, "val a: Int", ", val b: Int", ")"), "the comma ends a list item");
    }

    @Test
    void typeArgumentsMayWrap() {
        assertEquals(2, endOfFirst(true, "val g: Map<String,", "    Int>,", "val b: Int)"));
        assertEquals(4, endOfFirst(true, "val g: Map<", "    String,", "    Int", ">,", "val b: Int)"));
        assertEquals(3, endOfFirst(true, "val g: Map<String", "    , Int", "    >,", "val b: Int)"));
        assertEquals(2, endOfFirst(true, "val f: Map<(A) -> B,", "    C>,", "val b: Int)"));
        assertEquals(2, endOfFirst(false, "val g: Map<String,", "    Int> = x", "val b = 2"));
        assertEquals(1, endOfFirst(true, "val a: Boolean = 1 < 2,", "val b: Int,", ")"), "a comparison opens nothing");
    }

    @Test
    void aBracketedAnnotationListIsAnAnnotation() {
        assertTrue(KotlinExtent.isAnnotationOnly("@[AILocked(reason = \"a ] b\") AIAudit]"));
        assertTrue(KotlinExtent.isAnnotationOnly("@get:[A B] @C"));
        assertFalse(KotlinExtent.isAnnotationOnly("@[A B"));
        assertFalse(KotlinExtent.isAnnotationOnly("@[A] fun f()"));
        assertEquals(1, new KotlinExtent("@[A B]\nfun f()").start(2));
        assertEquals(2, endOfFirst(false, "var a: Int", "    @[A B] get() = 1", "val b = 2"));
    }
}
