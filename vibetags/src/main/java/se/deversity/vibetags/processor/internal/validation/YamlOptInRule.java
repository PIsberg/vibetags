package se.deversity.vibetags.processor.internal.validation;

import org.jspecify.annotations.Nullable;
import se.deversity.vibetags.processor.internal.GuardrailFileWriter;
import se.deversity.vibetags.processor.internal.MarkerLines;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * A hand-written YAML configuration the VibeTags block would break, so the block is not written.
 *
 * <p>File presence is the opt-in, and the writer appends its block to whatever is there. That is
 * harmless in Markdown. In the two files here it takes the user's own configuration down with it:
 *
 * <ul>
 *   <li>{@code .coderabbit.yaml} with {@code version: 3}. CodeRabbit's V3 schema "treats unknown keys
 *       as errors", and every key of the block is a V2 one, so the whole file is dropped for the
 *       review.</li>
 *   <li>{@code .gitlab/duo/mr-review-instructions.yaml} with an {@code instructions:} list of its own.
 *       The block opens with the same key, and a YAML document has one of each.</li>
 * </ul>
 *
 * <p>Like {@link DuplicateYamlKeyRule}, this is not a {@link ValidationRule}: it reads a file on disk.
 * {@code ServiceRegistry} asks it whether an opt-in counts and {@code HandAuthoredYamlKeyWarner}
 * reports it on every build, so the refusal is never silent.
 */
public final class YamlOptInRule {

    private static final String CODERABBIT = "coderabbit";
    private static final String CODERABBIT_INSTRUCTIONS = "coderabbit_instructions";
    private static final String GITLAB_DUO = "gitlab_duo";

    /**
     * A top-level {@code version:} that is the number 3, which is how CodeRabbit selects V3, behind a
     * byte order mark or not. A quoted {@code "3"} is not it: CodeRabbit reports that one as a
     * version error itself.
     */
    private static final Pattern CODERABBIT_V3 = Pattern.compile(
        "^\\x{FEFF}?(?:version|\"version\"|'version')[ \\t]*:[ \\t]+3(?:\\.0+)?[ \\t]*(?:[ \\t]#.*)?$",
        Pattern.MULTILINE);

    private YamlOptInRule() {
    }

    /** Why a file's block is not written. */
    public enum Reason {
        CODERABBIT_V3,
        HAND_AUTHORED_INSTRUCTIONS;

        /** The {@code reason=} value of the log event. */
        public String logValue() {
            return name().toLowerCase(Locale.ROOT).replace('_', '-');
        }
    }

    /** Whether {@code serviceKey}'s file is one this rule reads at all. */
    public static boolean guards(String serviceKey) {
        return CODERABBIT.equals(serviceKey) || GITLAB_DUO.equals(serviceKey);
    }

    /** Why the block must stay out of {@code content}, or {@code null} when it may be written. */
    public static @Nullable Reason blockedBy(String serviceKey, String content) {
        if (CODERABBIT.equals(serviceKey)) {
            return CODERABBIT_V3.matcher(content).find() ? Reason.CODERABBIT_V3 : null;
        }
        // Once the block is there the file is VibeTags' to update, and a second instructions: beside
        // it is DuplicateYamlKeyRule's finding.
        if (GITLAB_DUO.equals(serviceKey) && !carriesBlock(content)
                && !DuplicateYamlKeyRule.find(content, DuplicateYamlKeyRule.ownedKeys(serviceKey),
                    GuardrailFileWriter.MARKER_START_HASH, GuardrailFileWriter.MARKER_END_HASH).isEmpty()) {
            return Reason.HAND_AUTHORED_INSTRUCTIONS;
        }
        return null;
    }

    /**
     * The service whose own file carries the guardrails to the same tool, or {@code null} when none
     * does. With that file there nothing is missing, so the block's absence needs no warning.
     */
    public static @Nullable String insteadOf(Reason reason) {
        return reason == Reason.CODERABBIT_V3 ? CODERABBIT_INSTRUCTIONS : null;
    }

    /** Whether {@code content} holds a VibeTags block. */
    public static boolean carriesBlock(String content) {
        return MarkerLines.indexOfBlockStart(content, GuardrailFileWriter.MARKER_START_HASH) >= 0;
    }

    /**
     * The diagnostic, without the {@code VibeTags: } prefix.
     *
     * @param shownPath the file as shown to the user
     * @param hasBlock  whether an earlier build left a block in it, from {@link #carriesBlock}
     */
    public static String message(Reason reason, String shownPath, boolean hasBlock) {
        return switch (reason) {
            case CODERABBIT_V3 -> shownPath + " sets version: 3, so VibeTags does not write its block there."
                + " The block uses the version 2 schema, and CodeRabbit ignores a version 3 file that has"
                + " keys it does not know. Create an empty .coderabbit/instructions/vibetags.md and the next build"
                + " writes the guardrails there, where version 3 reads them. CodeRabbit also reads CLAUDE.md,"
                + " AGENTS.md, GEMINI.md and .cursorrules with no setup."
                + (hasBlock ? " Delete the VibeTags block an earlier build left in the file, or CodeRabbit"
                    + " keeps ignoring all of it." : "");
            case HAND_AUTHORED_INSTRUCTIONS -> shownPath + " has an instructions: list of its own, so VibeTags"
                + " does not write its block there. The block opens with the same key, and a YAML document"
                + " has only one of each, so one of the two lists would be lost. To have VibeTags manage"
                + " the file, move your own groups out of it.";
        };
    }
}
