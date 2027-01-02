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
     * @param dir         the rules directory
     * @param loadedWhen  when the tool loads the other files there, completing "each loaded "
     * @param notAlways   whether some version of the tool never loads them, so the agent has to
     * @param carriers    the aggregates the tool also loads every time, in the order to name them
     */
    private record Tier(String frontMatter, String dir, String loadedWhen, boolean notAlways,
                        List<Platform> carriers) {}

    private static final Map<Platform, Tier> TIERS = Map.of(
        Platform.CLINE_SAFETY, new Tier("", ".clinerules",
            "when a file its paths: globs match is in the task's context", false, List.of()),
        Platform.ANTIGRAVITY_SAFETY, new Tier(
            "---\ntrigger: always_on\ndescription: \"Safety guardrails that apply to every task\"\n---\n\n",
            ".agents/rules", "when a file its globs: pattern matches is in play", true,
            List.of(Platform.GEMINI_MD, Platform.CODEX)),
        Platform.KIRO_SAFETY, new Tier("---\ninclusion: always\n---\n\n", ".kiro/steering",
            "when a file its fileMatchPattern pattern matches is in play", true, List.of(Platform.CODEX)),
        Platform.QODER_SAFETY, new Tier("---\ntrigger: always_on\n---\n\n", ".qoder/rules",
            "after a file its glob: pattern matches is read", false, List.of(Platform.CODEX)),
        // No front matter: OpenHands keeps a skill file with no paths: or triggers: always active.
        Platform.OPENHANDS_SAFETY, new Tier("", ".openhands/skills",
            "when a file its paths: globs match is touched", false,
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
        sb.append("\n## SCOPED RULES\n");
        appendWhereTheRestIs(sb, tier, context);
        return sb.toString();
    }

    /**
     * What the other files in the directory are, and for a tool that may not load them, how to find
     * the one that matters. Antigravity CLI 1.6.5 loaded none of its {@code trigger: glob} rules, and
     * Kiro CLI's V1 and V2 engines skip {@code fileMatch} files. Told only that the files load by
     * themselves, the agent did not open one in 3 of 3 runs; told to open them it did in 4 of 4 (#1369).
     *
     * <p>Without roles the name follows from the class, so one sentence covers every class. A role file
     * is named after its role, so there the classes are listed.
     */
    private static void appendWhereTheRestIs(StringBuilder sb, Tier tier, RenderingContext context) {
        String dir = tier.dir() + "/";
        if (!tier.notAlways()) {
            sb.append("Every other guardrail lives in the other rule files in ").append(dir)
              .append(", each loaded ").append(tier.loadedWhen()).append(".\n");
            return;
        }
        boolean named = context.roles() == null;
        sb.append("Every other guardrail lives in a rule file ").append(named ? "of its own " : "").append("in ")
          .append(dir).append(", meant to load ").append(tier.loadedWhen())
          .append(". Not every version loads them. Before you change or review a class")
          .append(named ? "" : " listed below")
          .append(", open its rule file unless its text is already in front of you.");
        if (named) {
            sb.append(" The name is the class name with every character that is not a letter or digit replaced by")
              .append(" \"-\": com.example.Foo has ").append(dir)
              .append("com-example-Foo.md. No such file means no further rules for that class.\n");
        } else {
            GranularIndexSection.appendMarkdownLines(sb, tier.dir(), context);
        }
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
