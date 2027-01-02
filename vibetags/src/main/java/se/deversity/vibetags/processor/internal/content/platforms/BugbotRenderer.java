package se.deversity.vibetags.processor.internal.content.platforms;

import se.deversity.vibetags.processor.model.GuardrailModel;
import se.deversity.vibetags.processor.internal.content.MarkdownSectionMerge;
import se.deversity.vibetags.processor.internal.content.Platform;
import se.deversity.vibetags.processor.internal.content.PlatformRenderer;
import se.deversity.vibetags.processor.internal.content.RenderingContext;
import se.deversity.vibetags.processor.internal.content.SourceSetMerge;

/**
 * PlatformRenderer for Cursor Bugbot's {@code .cursor/BUGBOT.md}.
 *
 * <p>Bugbot reviews pull requests and does not read {@code .cursor/rules/}, so a project on Cursor's
 * own files still reviewed without its guardrails. The root file is included in every review.
 *
 * <p>The document itself is built by {@link GuardrailInstructionBlock#reviewDocument}, shared with
 * {@link GreptileRulesRenderer} and {@link GeminiStyleguideRenderer}.
 */
public final class BugbotRenderer implements PlatformRenderer {
    @Override
    public SourceSetMerge sourceSetMerge() {
        return MarkdownSectionMerge::merge;
    }

    @Override
    public String render(GuardrailModel model, Platform platform, RenderingContext context) {
        return GuardrailInstructionBlock.reviewDocument(
                model, context, "review rules", "Cursor Bugbot");
    }
}
