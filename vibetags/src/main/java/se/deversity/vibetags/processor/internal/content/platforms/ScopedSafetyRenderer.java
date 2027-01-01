package se.deversity.vibetags.processor.internal.content.platforms;

import org.jspecify.annotations.Nullable;
import se.deversity.vibetags.processor.internal.content.MarkdownSectionMerge;
import se.deversity.vibetags.processor.internal.content.Platform;
import se.deversity.vibetags.processor.internal.content.PlatformDescriptor;
import se.deversity.vibetags.processor.internal.content.PlatformDescriptors;
import se.deversity.vibetags.processor.internal.content.PlatformRenderer;
import se.deversity.vibetags.processor.internal.content.RenderingContext;
import se.deversity.vibetags.processor.internal.content.SourceSetMerge;
import se.deversity.vibetags.processor.model.GuardrailModel;

import java.util.List;
import java.util.Map;

/**
 * PlatformRenderer for the always-loaded safety file in a rules directory whose per-element files
 * load only on a glob match, where the tool has no aggregate VibeTags pairs with that directory:
 * Cline (issue #648), Antigravity, Kiro, Qoder and OpenHands. Devin Desktop's two directories have
 * theirs in {@link WindsurfRenderer}, beside the aggregate whose wording they share.
 *
 * <p>The six safety buckets must not wait for a matching file to be opened (invariant 6). This file
 * is what an aggregate's indexed variant would be: the Cursor-format locked section and the inline
 * safety buckets, under whatever front matter makes the tool load it on every request.
 *
 * <p>When another file the tool also loads every time already carries the tier, this one names it
 * instead of repeating it, because both would be in context. It is still written then, and when the
 * tier is empty: a renderer that went quiet once the last {@code @AILocked} was removed would leave
 * its rule in a file the tool keeps loading.
 */
public final class ScopedSafetyRenderer implements PlatformRenderer {

    /**
     * What differs per tool.
     *
     * @param frontMatter the header that makes the tool always load the file, empty when none does
     * @param dir         the rules directory, with its trailing slash
     * @param loadedWhen  when the tool loads the other files there, completing "each loaded "
     * @param carriers    the aggregates the tool also loads every time, in the order to name them
     */
    private record Tier(String frontMatter, String dir, String loadedWhen, List<Platform> carriers) {}

    private static final Map<Platform, Tier> TIERS = Map.of(
        Platform.CLINE_SAFETY, new Tier("", ".clinerules/",
            "when a file its paths: globs match is in the task's context", List.of()),
        Platform.ANTIGRAVITY_SAFETY, new Tier(
            "---\ntrigger: always_on\ndescription: \"Safety guardrails that apply to every task\"\n---\n\n",
            ".agents/rules/", "when a file its globs: pattern matches is in play",
            List.of(Platform.GEMINI_MD, Platform.CODEX)),
        Platform.KIRO_SAFETY, new Tier("---\ninclusion: always\n---\n\n", ".kiro/steering/",
            "when a file its fileMatchPattern matches is in play", List.of(Platform.CODEX)),
        Platform.QODER_SAFETY, new Tier("---\ntrigger: always_on\n---\n\n", ".qoder/rules/",
            "after a file its glob: pattern matches is read", List.of(Platform.CODEX)),
        // No front matter: OpenHands keeps a skill file with no paths: or triggers: always active.
        Platform.OPENHANDS_SAFETY, new Tier("", ".openhands/skills/",
            "when a file its paths: globs match is touched",
            List.of(Platform.CODEX, Platform.CLAUDE, Platform.GEMINI_MD, Platform.CURSOR)));

    @Override
    public SourceSetMerge sourceSetMerge() {
        return MarkdownSectionMerge::merge;
    }

    @Override
    public String render(GuardrailModel model, Platform platform, RenderingContext context) {
        Tier tier = TIERS.get(platform);
        if (tier == null) {
            throw new IllegalArgumentException("no safety tier for " + platform);
        }
        StringBuilder sb = new StringBuilder(context.estimatedContentSize());
        sb.append(tier.frontMatter());
        String carrier = carrier(tier, context);
        if (carrier == null) {
            AnnotationSections.renderIndexedPreamble(sb, model, Platform.CURSOR, context.getGeneratedHeader());
            AnnotationSections.renderInlineSafetySections(sb, model, Platform.CURSOR);
        } else {
            AnnotationSections.renderSafetyPointer(sb, context.getGeneratedHeader(), carrier);
        }
        sb.append("\n## SCOPED RULES\n")
          .append("Every other guardrail lives in the other rule files in ").append(tier.dir())
          .append(", each loaded ").append(tier.loadedWhen()).append(".\n");
        return sb.toString();
    }

    /** The other always-loaded file that carries the safety tier, or {@code null} when none does. */
    private static @Nullable String carrier(Tier tier, RenderingContext context) {
        for (Platform aggregate : tier.carriers()) {
            PlatformDescriptor descriptor = PlatformDescriptors.byPlatform(aggregate);
            if (descriptor != null && context.getActiveServices().contains(descriptor.serviceKey())) {
                return descriptor.relativePath();
            }
        }
        return null;
    }
}
