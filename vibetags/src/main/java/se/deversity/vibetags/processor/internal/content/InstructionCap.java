package se.deversity.vibetags.processor.internal.content;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.OptionalInt;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * CodeRabbit's limit on one review instruction, and the two ways a longer one is made to fit (#1370).
 *
 * <p>docs.coderabbit.ai gives 20,000 characters for an entry of {@code reviews.path_instructions} and
 * for the body of a document in {@code .coderabbit/instructions/}, whitespace included. Over it the
 * configuration is invalid, and one invalid document stops the whole review, so a project that grew
 * past the limit would lose its reviews to a file VibeTags wrote.
 *
 * <p>A YAML list can hold more than one entry, so there the text is {@linkplain #pieces divided} and
 * nothing is lost. The document is one instruction, so there bullets are {@linkplain #fitted left
 * out}, and its last line says how many.
 */
public final class InstructionCap {

    /** What CodeRabbit accepts, counted as {@link String#length()} counts it. */
    public static final int MAX_CHARS = 20_000;

    /** What VibeTags fills: room is left for the marker lines and a few lines written by hand. */
    public static final int BUDGET = 19_500;

    private static final String CUT = " [cut to fit]";

    /** How {@code GuardrailInstructionBlock} opens the line of one annotated element. */
    private static final String BULLET = "- `";

    /** The bullets of the six safety annotations, by the tag each of their formatters writes. */
    private static final Pattern SAFETY_BULLET = Pattern.compile(
        "^- `[^`]*` \\((?:locked|excluded|audit|privacy|core|security-critical)\\b");

    private static final Pattern LEFT_OUT = Pattern.compile("^(\\d+) more guardrails? (?:is|are) not listed:",
        Pattern.MULTILINE);

    private InstructionCap() {
    }

    /** {@code text} in parts of at most {@code budget} characters, divided between lines. */
    public static List<String> pieces(String text, int budget) {
        List<String> pieces = new ArrayList<>();
        StringBuilder piece = new StringBuilder(Math.min(budget, text.length()));
        for (String line : text.split("\n", -1)) {
            String fitting = cut(line, budget);
            if (!piece.isEmpty() && piece.length() + 1 + fitting.length() > budget) {
                pieces.add(piece.toString());
                piece.setLength(0);
            }
            piece.append(piece.isEmpty() ? "" : "\n").append(fitting);
        }
        pieces.add(piece.toString());
        return pieces;
    }

    /** One line is one guardrail, and a guardrail longer than a whole instruction can only be cut. */
    private static String cut(String line, int budget) {
        if (line.length() <= budget) {
            return line;
        }
        int end = budget - CUT.length();
        return line.substring(0, Character.isHighSurrogate(line.charAt(end - 1)) ? end - 1 : end) + CUT;
    }

    /**
     * {@code document} as it is when it fits, otherwise with as many of its bullets as do: the safety
     * ones are placed first, then the rest, each in document order, and everything that is not a
     * bullet stays.
     */
    public static String fitted(String document) {
        if (document.length() <= BUDGET) {
            return document;
        }
        String[] lines = document.split("\n", -1);
        BitSet out = new BitSet(lines.length);
        int room = BUDGET - leftOutLine(lines.length).length() - 2;
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].startsWith(BULLET)) {
                out.set(i);
            } else {
                room -= lines[i].length() + 1;
            }
        }
        room = place(lines, out, true, room);
        place(lines, out, false, room);
        if (out.isEmpty()) {
            return document;
        }
        StringBuilder sb = new StringBuilder(BUDGET);
        for (int i = out.nextClearBit(0); i < lines.length; i = out.nextClearBit(i + 1)) {
            sb.append(lines[i]).append('\n');
        }
        return sb.toString().stripTrailing() + "\n\n" + leftOutLine(out.cardinality()) + "\n";
    }

    /** Takes every bullet that is (or is not) a safety one and fits off {@code out}; returns the room left. */
    private static int place(String[] lines, BitSet out, boolean safety, int room) {
        int left = room;
        for (int i = out.nextSetBit(0); i >= 0; i = out.nextSetBit(i + 1)) {
            if (isSafetyBullet(lines[i]) == safety && lines[i].length() < left) {
                out.clear(i);
                left -= lines[i].length() + 1;
            }
        }
        return left;
    }

    /** Whether {@code line} is the bullet of a locked, ignored, audited, private, core or secure element. */
    public static boolean isSafetyBullet(String line) {
        return SAFETY_BULLET.matcher(line).find();
    }

    private static String leftOutLine(int count) {
        return count + (count == 1 ? " more guardrail is" : " more guardrails are") + " not listed: CodeRabbit takes"
            + " at most 20,000 characters here. Each one is an @AI annotation in the source file it protects, so read"
            + " the annotations in the changed files as well.";
    }

    /** How many guardrails {@link #fitted} left out of {@code content}, or empty when it left out none. */
    public static OptionalInt leftOut(String content) {
        Matcher matcher = LEFT_OUT.matcher(content);
        return matcher.find() ? OptionalInt.of(Integer.parseInt(matcher.group(1))) : OptionalInt.empty();
    }
}
