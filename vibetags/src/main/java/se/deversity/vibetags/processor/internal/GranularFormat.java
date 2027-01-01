package se.deversity.vibetags.processor.internal;

import se.deversity.vibetags.processor.internal.content.Escape;
import se.deversity.vibetags.processor.internal.content.GranularPairing;

import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Per-platform granular file format: the service it belongs to, its extension, its front-matter
 * builder (from description and glob list) and its heading. A file is
 * {@code frontmatter + heading + body}; the single-glob case reproduces the historical per-class
 * output byte for byte.
 *
 * <p>Each front-matter shape is a vendor contract, documented with its evidence in
 * docs/PLATFORMS.md: a byte off and the platform stops attaching the rule.
 * {@code GranularFrontMatterGoldenEndToEndTest} pins every platform's header.
 */
final class GranularFormat {

    // Order = historical per-class write order.
    // The directories that govern an aggregate take their extension from GranularPairing, so
    // the index that points at a rule file and the writer that names it cannot disagree (#763).
    static final List<GranularFormat> ALL = List.of(
        new GranularFormat("cursor_granular", GranularPairing.CURSOR.extension(), GranularFormat::fmCursor, n -> "# Rules for " + n + "\n\n"),
        new GranularFormat("trae_granular", ".md", GranularFormat::fmTrae, n -> "# Rules for " + n + "\n\n"),
        new GranularFormat("roo_granular", ".md", GranularFormat::fmNone, n -> "# Rules for " + n + "\n\n"),
        // Windsurf (now Devin Desktop) reads the trigger schema, not Cursor's (#683): see fmTriggerGlob.
        new GranularFormat("windsurf_granular", GranularPairing.WINDSURF.extension(), GranularFormat::fmTriggerGlob, n -> "# Rules for " + n + "\n\n"),
        new GranularFormat("continue_granular", ".md", GranularFormat::fmDescGlobsApply, n -> "# Rules for " + n + "\n\n"),
        new GranularFormat("tabnine_granular", ".md", GranularFormat::fmNone, n -> "# AI Guidelines for " + n + "\n\n"),
        new GranularFormat("kiro_granular", ".md", GranularFormat::fmFileMatch, n -> "# Amazon Kiro Steering: " + n + "\n\n"),
        new GranularFormat("gemini_granular", GranularPairing.GEMINI_MD.extension(), GranularFormat::fmNone, n -> "# Rules for " + n + "\n\n"),
        new GranularFormat("claude_granular", GranularPairing.CLAUDE.extension(), GranularFormat::fmPaths, n -> "# Rules for " + n + "\n\n"),
        new GranularFormat("copilot_granular", GranularPairing.COPILOT.extension(), GranularFormat::fmApplyTo,
            n -> "# Copilot Instructions for " + n + "\n\n"),
        // Grok Build loads every *.md in .grok/rules/ unconditionally and alphabetically and
        // parses no front matter, so a globs block would land in the model's context as literal
        // text at the top of every rule. fmNone is the correct shape here, not a shortcut.
        new GranularFormat("grok_granular", ".md", GranularFormat::fmNone, n -> "# Rules for " + n + "\n\n"),
        // Antigravity discards a rule file with no front matter, which is what VibeTags wrote until
        // the 2027-01 audit: see fmAntigravity.
        new GranularFormat("antigravity_granular", ".md", GranularFormat::fmAntigravity, n -> "# Rules for " + n + "\n\n"),
        // These two take fmNone, each for its own documented reason: JetBrains AI Assistant chooses
        // the mode in IDE settings; and Augment defaults a front-matter-free rule to always_apply,
        // which is the safe mode for a guardrail. Its other mode, agent_requested, leaves loading to
        // the model's discretion, and a locked-file guardrail that might not load is worse than one
        // that always does.
        new GranularFormat("aiassistant_granular", ".md", GranularFormat::fmNone, n -> "# Rules for " + n + "\n\n"),
        new GranularFormat("augment_granular", ".md", GranularFormat::fmNone, n -> "# Rules for " + n + "\n\n"),
        // Cline's .clinerules/ directory (issue #642). Its loader (rule-helpers.ts) parses YAML front
        // matter and activates a rule when a paths: glob matches a file in the task's context, and
        // that context includes files Cline is about to edit, so a locked class's rule arrives before
        // the edit. Loading is decided by the glob, not left to the model.
        new GranularFormat("cline_granular", ".md", GranularFormat::fmPaths, n -> "# Rules for " + n + "\n\n"),
        // Devin Desktop, formerly Windsurf (#671): the preferred directory, with the same front matter
        // as the .windsurf/rules/ fallback above.
        new GranularFormat("devin_granular", ".md", GranularFormat::fmTriggerGlob, n -> "# Rules for " + n + "\n\n"),
        // The 2027-01 audit's four directories. Qwen Code and OpenHands evaluate the same paths: list
        // as Claude Code; CodeBuddy does once alwaysApply is off; Qoder has a trigger of its own.
        new GranularFormat("qwen_granular", GranularPairing.QWEN.extension(), GranularFormat::fmPaths, n -> "# Rules for " + n + "\n\n"),
        new GranularFormat("codebuddy_granular", GranularPairing.CODEBUDDY.extension(), GranularFormat::fmScopedPaths,
            n -> "# Rules for " + n + "\n\n"),
        new GranularFormat("qoder_granular", ".md", GranularFormat::fmQoder, n -> "# Rules for " + n + "\n\n"),
        new GranularFormat("openhands_granular", ".md", GranularFormat::fmPaths, n -> "# Rules for " + n + "\n\n")
    );

    final String serviceKey;
    final String extension;
    private final BiFunction<String, List<String>, String> frontmatter;
    private final Function<String, String> heading;

    GranularFormat(String serviceKey, String extension,
                   BiFunction<String, List<String>, String> frontmatter,
                   Function<String, String> heading) {
        this.serviceKey = serviceKey;
        this.extension = extension;
        this.frontmatter = frontmatter;
        this.heading = heading;
    }

    String render(String description, String displayName, List<String> globs, String body) {
        return frontmatter.apply(description, globs) + heading.apply(displayName) + body;
    }

    /**
     * A YAML flow list of double-quoted globs, each escaped (#1251): a glob from
     * {@code .vibetags-roles} may hold {@code "} or {@code \}.
     */
    private static String arr(List<String> globs) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < globs.size(); i++) {
            sb.append(i == 0 ? "\"" : ", \"").append(Escape.yaml(globs.get(i))).append('"');
        }
        return sb.append(']').toString();
    }

    // YAML-frontmatter builders, keyed by the shape each platform uses. Methods rather than lambdas
    // in constants: the method reference reads the same at the use site and the body gets a name.
    private static String fmDescGlobsApply(String desc, List<String> globs) {
        return "---\ndescription: \"" + Escape.yaml(desc) + "\"\nglobs: " + arr(globs) + "\nalwaysApply: false\n---\n\n";
    }

    /**
     * Cursor's header (#699). cursor.com/docs/rules writes {@code globs:} as a bare value, several
     * globs comma-separated ({@code docs/**}{@code /*.md, docs/**}{@code /*.mdx}). The {@code .mdc}
     * reader Cursor ships does not parse YAML: it strips one pair of surrounding quotes and splits the
     * rest on the commas outside a brace group, so a bracketed list reached the matcher as patterns
     * carrying literal brackets and quotes that match no file, and no rule auto-attached. The globs
     * are joined with bare commas through {@link CommaFreeGlobs#of}, so every comma separates two whole
     * globs (#696). The evidence is in docs/PLATFORMS.md, Cursor.
     */
    private static String fmCursor(String desc, List<String> globs) {
        return "---\ndescription: \"" + Escape.yaml(desc) + "\"\nglobs: " + String.join(",", CommaFreeGlobs.of(globs))
            + "\nalwaysApply: false\n---\n\n";
    }

    /**
     * Trae's header (#699). docs.trae.ai/ide/rules separates several patterns with {@code ,} and syncs
     * them to {@code globs}, and the reader Trae ships splits the raw value on every comma, with no
     * quote or bracket handling, so the value is written as Cursor's is, through
     * {@link CommaFreeGlobs#of} (#696). The evidence is in docs/PLATFORMS.md, Trae.
     */
    private static String fmTrae(String desc, List<String> globs) {
        return "---\nalwaysApply: false\nglobs: " + String.join(",", CommaFreeGlobs.of(globs))
            + "\ndescription: \"" + Escape.yaml(desc) + "\"\n---\n\n";
    }

    /**
     * Copilot's {@code applyTo:} (#696). docs.github.com: "You can specify multiple patterns by
     * separating them with commas", {@code applyTo: "**}{@code /*.ts,**}{@code /*.tsx"}. VS Code's
     * reader skips commas inside braces, but the docs do not promise that and the GitHub.com reader
     * is not public, so the globs are made comma-free and every comma separates two whole globs.
     */
    private static String fmApplyTo(String desc, List<String> globs) {
        return "---\napplyTo: " + commaJoined(globs) + "\n---\n\n";
    }

    /** No front matter at all — the platform reads the file by path, not by a globs declaration. */
    private static String fmNone(String desc, List<String> globs) {
        return "";
    }

    /**
     * A {@code paths:} glob list and nothing else: the shape Claude Code, Cline, Qwen Code and
     * OpenHands all evaluate.
     */
    private static String fmPaths(String desc, List<String> globs) {
        return "---\npaths: " + arr(globs) + "\n---\n\n";
    }

    /**
     * {@code trigger: glob} and a quoted {@code globs:} pattern: the front matter docs.devin.ai gives a
     * glob rule in both {@code .devin/rules/} and {@code .windsurf/rules/} (#671, #683), so loading
     * follows the file being read or edited rather than the model's judgement. Its trigger values
     * are {@code always_on}, {@code manual}, {@code model_decision}, {@code agent} and {@code glob};
     * the {@code description}/{@code alwaysApply} table on the same page is Cursor's. The docs show
     * one pattern per rule; the vendor's own sample repository writes several as one comma-separated
     * value, so a file with several globs joins them with commas, through {@link CommaFreeGlobs#of} so
     * that every comma separates two whole globs (#685). Quoted, as the docs' example is now: a bare
     * value starting with {@code *} is an alias to a YAML parser, and a strict one rejects the whole
     * block. No {@code description}: the vendor's glob example has none, and only a
     * {@code model_decision} rule is documented as reading one.
     */
    private static String fmTriggerGlob(String desc, List<String> globs) {
        return "---\ntrigger: glob\nglobs: " + commaJoined(globs) + "\n---\n\n";
    }

    /**
     * Antigravity's header. antigravity.google/docs/rules: a rule file that "omits frontmatter or uses
     * an unrecognized trigger value" is silently discarded, and {@code globs:} is one comma-separated
     * string. The {@code description} is recommended for every rule there, and is what stays in
     * context when the rules go over budget.
     */
    private static String fmAntigravity(String desc, List<String> globs) {
        return "---\ntrigger: glob\nglobs: " + commaJoined(globs)
            + "\ndescription: \"" + Escape.yaml(desc) + "\"\n---\n\n";
    }

    /**
     * Kiro's header. kiro.dev/docs/steering: {@code inclusion: fileMatch} loads the file when
     * {@code fileMatchPattern}, one pattern or an array, matches a file being worked on. A steering
     * file with no front matter is {@code inclusion: always}, so every rule was in every request.
     */
    private static String fmFileMatch(String desc, List<String> globs) {
        return "---\ninclusion: fileMatch\nfileMatchPattern: " + arr(globs) + "\n---\n\n";
    }

    /**
     * CodeBuddy's header. {@code alwaysApply} defaults to true there, which loads the file whatever
     * {@code paths:} says, so it has to be turned off for the globs to decide.
     */
    private static String fmScopedPaths(String desc, List<String> globs) {
        return "---\nalwaysApply: false\npaths: " + arr(globs) + "\n---\n\n";
    }

    /**
     * Qoder's header. docs.qoder.com wants {@code trigger: glob} with a {@code glob} key, singular. The
     * value is bare and comma-separated because that is what Qoder Desktop writes itself, and the CLI
     * docs say a file from Desktop keeps working; the YAML list those docs show is documented for the
     * CLI alone.
     */
    private static String fmQoder(String desc, List<String> globs) {
        return "---\ntrigger: glob\nglob: " + String.join(",", CommaFreeGlobs.of(globs)) + "\n---\n\n";
    }

    /** One double-quoted YAML string holding every glob, comma-free and joined with bare commas. */
    private static String commaJoined(List<String> globs) {
        return '"' + Escape.yaml(String.join(",", CommaFreeGlobs.of(globs))) + '"';
    }
}
