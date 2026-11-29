package se.deversity.vibetags.processor.internal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Globs rewritten so that every comma in a header separates two whole globs (#685, #696): a brace
 * group becomes one glob per alternative, and a comma no balanced group explains becomes {@code ?}.
 */
@DisplayName("Comma-free glob lists")
class CommaFreeGlobsTest {

    @Test
    void anEmptyListStaysEmpty() {
        assertEquals(List.of(), CommaFreeGlobs.of(List.of()));
    }

    @Test
    void globsWithoutBracesOrCommasComeBackUnchangedAndInOrder() {
        assertEquals(List.of("**/B.java", "**/A.java"), CommaFreeGlobs.of(List.of("**/B.java", "**/A.java")));
    }

    @Test
    void oneGroupBecomesOneGlobPerAlternative() {
        assertEquals(List.of("**/*.java", "**/*.kt"), CommaFreeGlobs.of(List.of("**/*.{java,kt}")));
    }

    @Test
    void severalGroupsExpandLeftToRight() {
        assertEquals(List.of("**/api/*.java", "**/api/*.kt", "**/web/*.java", "**/web/*.kt"),
            CommaFreeGlobs.of(List.of("**/{api,web}/*.{java,kt}")));
    }

    @Test
    void aNestedGroupExpandsInsideItsAlternative() {
        assertEquals(List.of("a/b", "a/cd", "a/ce"), CommaFreeGlobs.of(List.of("a/{b,c{d,e}}")));
    }

    @Test
    void anEmptyAlternativeIsKept() {
        assertEquals(List.of("*.", "*.bak"), CommaFreeGlobs.of(List.of("*.{,bak}")));
    }

    @Test
    void aGroupOfOneLosesItsBraces() {
        assertEquals(List.of("a"), CommaFreeGlobs.of(List.of("{a}")));
    }

    @Test
    void aCommaOutsideAnyGroupBecomesAQuestionMark() {
        assertEquals(List.of("**/app?tests/**"), CommaFreeGlobs.of(List.of("**/app,tests/**")));
    }

    @Test
    void anUnclosedGroupIsNotExpandedAndItsCommaBecomesAQuestionMark() {
        assertEquals(List.of("a{b?c"), CommaFreeGlobs.of(List.of("a{b,c")));
    }

    @Test
    void aStrayClosingBraceIsLeftAndItsCommaReplaced() {
        assertEquals(List.of("a}b?c"), CommaFreeGlobs.of(List.of("a}b,c")));
    }

    @Test
    void duplicatesAcrossGlobsAreDroppedKeepingTheFirst() {
        assertEquals(List.of("**/*.java", "**/*.kt"),
            CommaFreeGlobs.of(List.of("**/*.java", "**/*.{java,kt}", "**/*.kt")));
    }

    @Test
    void theResultCannotBeModified() {
        List<String> out = CommaFreeGlobs.of(List.of("a"));
        assertThrows(UnsupportedOperationException.class, () -> out.add("b"));
    }
}
