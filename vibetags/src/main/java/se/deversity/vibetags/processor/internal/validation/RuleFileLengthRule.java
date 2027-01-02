package se.deversity.vibetags.processor.internal.validation;

import se.deversity.vibetags.processor.internal.FrontMatter;
import se.deversity.vibetags.processor.internal.content.InstructionCap;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * A generated rule file longer than the tool that loads it accepts (issues #695, #701).
 *
 * <p>docs.devin.ai, Memories &amp; Rules, gives the workspace rule files in {@code .devin/rules/}
 * and {@code .windsurf/rules/} "Workspace rule files are limited to 12,000 characters each" (re-checked
 * 2026-09-25) and does not say whether a longer file is cut or dropped. antigravity.google/docs/rules
 * says of {@code .agents/rules/} "Antigravity truncates any single rule file that exceeds 24,000
 * bytes", counted after its {@code @} includes are expanded, which VibeTags never writes (#850; the
 * page said 12,000 characters when #701 was built on it). Either way the guardrails past the cap do
 * not reach the agent and the build said nothing, which is worst for a directory's always-on
 * {@code +vibetags-safety.md}, the one file that carries every safety bucket. docs.qoder.com gives
 * {@code .qoder/rules/} "a limit of 8 KiB per file" for what Qoder CLI loads by itself, and points the
 * agent at the file for the rest; its second limit, 16 KiB for every rule loaded together, depends on
 * the session and is not checked. CodeRabbit's document has a cap too, which VibeTags keeps to by
 * leaving guardrails out (see {@link InstructionCap}), so there the finding is either how many, or that
 * text written by hand took the file over it. The legacy {@code .windsurfrules} file and the 6,000-character
 * global rules file are not covered: the docs give the first no cap, and VibeTags never writes the
 * second. No other granular directory VibeTags writes has a per-file cap in its vendor's docs;
 * docs/PLATFORMS.md lists what was checked.
 *
 * <p>Each directory is measured in its vendor's unit. Devin Desktop's characters are counted as
 * {@link String#length()}, UTF-16 code units, which is also what a JavaScript string reports for the
 * same text; the docs do not define a character, and this count is never lower than the code point
 * count, so any disagreement errs toward warning. Antigravity's bytes are the UTF-8 encoding, and the
 * two differ in both directions: 12,001 ASCII characters are well within 24,000 bytes, while 9,000 CJK
 * characters are over it.
 *
 * <p>Like {@link DuplicateYamlKeyRule}, this is not a {@link ValidationRule}: it reads an output file
 * after it is written, not an annotated element during a live round. The class that runs it,
 * {@code RuleFileLengthWarner}, only finds the files and reports.
 */
public final class RuleFileLengthRule {

    /** Devin Desktop's documented per-file cap for {@code .devin/rules/} and {@code .windsurf/rules/}, in characters. */
    public static final int WORKSPACE_RULE_FILE_LIMIT = 12_000;

    /** Antigravity's documented per-file cap for {@code .agents/rules/}, in UTF-8 bytes. */
    public static final int ANTIGRAVITY_RULE_FILE_BYTES = 24_000;

    /** Qoder CLI's documented per-file cap for {@code .qoder/rules/}, 8 KiB, in UTF-8 bytes. */
    public static final int QODER_RULE_FILE_BYTES = 8 * 1024;

    private static final String ANTIGRAVITY = "antigravity_granular";
    private static final String QODER = "qoder_granular";

    /**
     * The service keys of the directories the cap applies to: Devin Desktop's, preferred directory
     * first, then Antigravity's and Qoder's.
     */
    public static final List<String> CAPPED_DIRECTORIES =
        List.of("devin_granular", "windsurf_granular", ANTIGRAVITY, QODER);

    /** CodeRabbit's document, one file and not a directory of them, so not in {@link #CAPPED_DIRECTORIES}. */
    public static final String CODERABBIT_INSTRUCTIONS = "coderabbit_instructions";

    private RuleFileLengthRule() {
    }

    /** Whether {@code serviceKey}'s cap is in bytes rather than characters. */
    public static boolean countsBytes(String serviceKey) {
        return ANTIGRAVITY.equals(serviceKey) || QODER.equals(serviceKey);
    }

    /** The documented cap for {@code serviceKey}'s directory, in its unit. */
    public static int limit(String serviceKey) {
        return switch (serviceKey) {
            case ANTIGRAVITY -> ANTIGRAVITY_RULE_FILE_BYTES;
            case QODER -> QODER_RULE_FILE_BYTES;
            case CODERABBIT_INSTRUCTIONS -> InstructionCap.MAX_CHARS;
            default -> WORKSPACE_RULE_FILE_LIMIT;
        };
    }

    /**
     * The length of {@code content} as {@code serviceKey}'s cap counts it: UTF-8 bytes, or UTF-16 code
     * units. CodeRabbit's cap is on the instruction, which starts after the front matter.
     */
    public static int length(String serviceKey, String content) {
        if (CODERABBIT_INSTRUCTIONS.equals(serviceKey)) {
            int headerEnd = FrontMatter.end(content);
            return headerEnd < 0 ? content.length() : Math.max(0, content.length() - headerEnd - 1);
        }
        return countsBytes(serviceKey) ? content.getBytes(StandardCharsets.UTF_8).length : content.length();
    }

    /** Whether {@code content} is longer than {@code serviceKey}'s cap. A file of exactly the cap is within it. */
    public static boolean exceedsLimit(String serviceKey, String content) {
        return length(serviceKey, content) > limit(serviceKey);
    }

    /**
     * The diagnostic for an oversized file, without the {@code VibeTags: } prefix.
     *
     * @param serviceKey the directory's service key, one of {@link #CAPPED_DIRECTORIES}
     * @param shownPath  the file as shown to the user, a {@code /}-separated path
     * @param length     its length in the directory's unit, from {@link #length}
     * @param safetyFile whether it is the directory's always-on safety file, which no role split
     *                   shrinks, so the remedy is the other file that can carry the tier
     */
    public static String message(String serviceKey, String shownPath, int length, boolean safetyFile) {
        if (CODERABBIT_INSTRUCTIONS.equals(serviceKey)) {
            return shownPath + " is " + length + " characters after its front matter, over the " + limit(serviceKey)
                + " CodeRabbit accepts for one instruction, and CodeRabbit stops the review on a document it"
                + " rejects. Move the text outside the VibeTags block to a document of its own beside it.";
        }
        String remedy = safetyFile
            ? safetyRemedy(serviceKey)
            : "Split the role that groups these elements in .vibetags-roles, or shorten the annotation text.";
        String size = shownPath + " is " + length + (countsBytes(serviceKey) ? " bytes" : " characters")
            + ", over the " + limit(serviceKey);
        return size + switch (serviceKey) {
            case ANTIGRAVITY -> " bytes Antigravity reads from a rules file. It truncates the rest, so guardrails"
                + " past that point do not reach the agent. ";
            case QODER -> " bytes Qoder CLI loads from a rule file. It truncates the rest and leaves the agent to"
                + " open the file for it, so guardrails past that point may not reach the agent. ";
            default -> " Devin Desktop and Windsurf accept for a workspace rule file. Their docs do not"
                + " say whether the rest is cut or the file is dropped; either way guardrails in it may not reach"
                + " the agent. ";
        } + remedy;
    }

    /**
     * The diagnostic for a CodeRabbit document that was kept under its cap, without the
     * {@code VibeTags: } prefix.
     *
     * @param count how many guardrails are not in it, from {@link InstructionCap#leftOut}
     */
    public static String leftOutMessage(String shownPath, int count) {
        return shownPath + " leaves out " + count + (count == 1 ? " guardrail" : " guardrails")
            + ", because CodeRabbit accepts " + InstructionCap.MAX_CHARS + " characters for one instruction. The"
            + " safety annotations were placed first. Shorten the annotation text, or see every guardrail in the"
            + " other files CodeRabbit reads, such as CLAUDE.md.";
    }

    /** The other always-loaded file each tool reads, which the safety file points at once it carries the tier. */
    private static String safetyRemedy(String serviceKey) {
        return switch (serviceKey) {
            case ANTIGRAVITY -> "Opting into GEMINI.md moves the safety guardrails there and leaves this file a"
                + " pointer to it.";
            case QODER -> "Pasting a VIBETAGS-START / VIBETAGS-END pair into AGENTS.md moves the safety guardrails"
                + " there and leaves this file a pointer to it.";
            default -> "Opting into .windsurfrules moves the safety guardrails there and leaves this file a"
                + " pointer to it.";
        };
    }
}
