package se.deversity.vibetags.processor.internal.content;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link InstructionCap} at its edges. {@code CodeRabbitInstructionsEndToEndTest} holds what a build
 * writes; the boundaries are counted in characters, which is easier to do on a string.
 */
class InstructionCapTest {

    private static final String HEADING = "# rules\n\n";

    private static String bullet(String name, String tag, int length) {
        String start = "- `" + name + "` (" + tag + "): ";
        return start + "x".repeat(length - start.length());
    }

    @Test
    void aDocumentOfExactlyTheBudgetIsTheSameString() {
        String exact = HEADING + bullet("a.B", "context", InstructionCap.BUDGET - HEADING.length());

        assertEquals(InstructionCap.BUDGET, exact.length());
        assertSame(exact, InstructionCap.fitted(exact));
        assertEquals(OptionalInt.of(1), InstructionCap.leftOut(InstructionCap.fitted(exact + "x")));
    }

    /** A bullet too long to place does not keep the ones after it out. */
    @Test
    void whatDoesNotFitIsSkippedAndTheRestKeepsItsOrder() {
        String huge = bullet("a.Huge", "locked", 19_000);
        String context = bullet("a.Context", "context", 300);
        String lock = bullet("a.Lock", "locked", 300);
        String secure = bullet("a.Secure", "security-critical", 300);

        String fitted = InstructionCap.fitted(HEADING + String.join("\n", context, lock, huge, secure) + "\n");

        assertTrue(fitted.startsWith(HEADING + String.join("\n", context, lock, secure) + "\n\n1 more guardrail is not listed: "),
            fitted);
    }

    @Test
    void textWithNoBulletToLeaveOutIsNotTouched() {
        String prose = "x".repeat(InstructionCap.BUDGET + 1);

        assertSame(prose, InstructionCap.fitted(prose));
    }

    @Test
    void leftOutReadsItsOwnLineAndNothingElse() {
        assertEquals(OptionalInt.empty(), InstructionCap.leftOut(HEADING + "- `a.B` (locked): 3 more guardrails are not listed: no\n"));
        assertEquals(OptionalInt.of(12), InstructionCap.leftOut(HEADING + "12 more guardrails are not listed: yes\n"));
    }

    @Test
    void piecesAreDividedBetweenLinesAndOnlyWhenTheNextOneDoesNotFit() {
        assertEquals(List.of("aaaa\nbbbbb", "ccc\n\nd"), InstructionCap.pieces("aaaa\nbbbbb\nccc\n\nd", 10));
        assertEquals(List.of("aaaa\nbbbbb"), InstructionCap.pieces("aaaa\nbbbbb", 10));
        assertEquals(List.of("aaaa", "bbbbb"), InstructionCap.pieces("aaaa\nbbbbb", 9));
    }

    @Test
    void aLineOverTheBudgetIsCutBetweenCharacters() {
        assertEquals(List.of("aaaaaaaa [cut to fit]", "b"), InstructionCap.pieces("a".repeat(22) + "\nb", 21));
        assertEquals(List.of("😀😀😀😀 [cut to fit]"), InstructionCap.pieces("😀".repeat(20), 21));
        assertEquals(List.of("😀😀😀😀 [cut to fit]"), InstructionCap.pieces("😀".repeat(20), 22));
    }
}
