package se.deversity.vibetags.processor.internal.content.platforms;

import se.deversity.vibetags.processor.internal.content.InstructionCap;
import se.deversity.vibetags.processor.internal.content.MarkdownSectionMerge;
import se.deversity.vibetags.processor.internal.content.Platform;
import se.deversity.vibetags.processor.internal.content.PlatformRenderer;
import se.deversity.vibetags.processor.internal.content.RenderingContext;
import se.deversity.vibetags.processor.internal.content.SourceSetMerge;
import se.deversity.vibetags.processor.model.GuardrailModel;

/**
 * PlatformRenderer for CodeRabbit's {@code .coderabbit/instructions/vibetags.md} (#1370).
 *
 * <p>A version 3 {@code .coderabbit.yaml} has no {@code reviews.path_instructions}, so
 * {@link CodeRabbitRenderer}'s block cannot go there. Review instructions are documents in this
 * directory instead, and version 2 projects may use them too. Unknown front matter fields are errors,
 * so the header holds the documented ones only, and {@code paths:} is a list of plain globs, one per
 * JVM language an annotation can sit in.
 *
 * <p>The document itself is built by {@link GuardrailInstructionBlock#reviewDocument}, shared with the
 * other reviewers that read a whole Markdown file.
 */
public final class CodeRabbitInstructionsRenderer implements PlatformRenderer {

    private static final String FRONT_MATTER = """
        ---
        id: vibetags
        name: VibeTags guardrails
        paths:
          - "**/*.java"
          - "**/*.kt"
          - "**/*.groovy"
          - "**/*.scala"
        ---

        """;

    @Override
    public SourceSetMerge sourceSetMerge() {
        return MarkdownSectionMerge::merge;
    }

    @Override
    public String render(GuardrailModel model, Platform platform, RenderingContext context) {
        return FRONT_MATTER + GuardrailInstructionBlock.reviewDocument(model, context, "review rules", "CodeRabbit");
    }

    @Override
    public String fitted(String document) {
        return InstructionCap.fitted(document);
    }
}
