package se.deversity.vibetags.processor;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The 2027-01 audit of every context file against its vendor's documentation: the headers that had
 * gone stale, and the outputs added for tools VibeTags did not reach. docs/PLATFORMS.md holds the
 * evidence behind each shape; these tests hold the shapes.
 *
 * <p>Front matter is parsed with a real YAML parser wherever the vendor calls it YAML, because the
 * defect that started the audit, a rule file Antigravity discards, looks fine to a substring check.
 */
@Tag("e2e")
@DisplayName("The 2027-01 platform audit")
class PlatformAudit202701EndToEndTest {

    private static final String LOCKED = "com.example.billing.Ledger";
    private static final String LOCKED_SOURCE = """
        package com.example.billing;
        import se.deversity.vibetags.annotations.AILocked;
        @AILocked(reason = "Posting order is a contract with the auditor")
        public class Ledger {}
        """;
    private static final String CONTEXT_SOURCE = """
        package com.example.search;
        import se.deversity.vibetags.annotations.AIContext;
        @AIContext(focus = "Ranking weights tuned by hand", avoids = "Reordering the scorers")
        public class Ranker {}
        """;
    private static final String IGNORED_SOURCE = """
        package com.example.gen;
        import se.deversity.vibetags.annotations.AIIgnore;
        @AIIgnore(reason = "generated")
        public class Stubs {}
        """;

    @AfterEach
    void tearDown() {
        VibeTagsLogger.shutdown();
    }

    private static ProcessorTestHarness compiled(Path root, String... optIns) throws IOException {
        ProcessorTestHarness h = new ProcessorTestHarness(root, false);
        for (String optIn : optIns) {
            if (optIn.endsWith("/")) {
                Files.createDirectories(root.resolve(optIn));
            } else {
                h.touchOptIn(optIn);
            }
        }
        h.addSource(LOCKED, LOCKED_SOURCE);
        h.addSource("com.example.search.Ranker", CONTEXT_SOURCE);
        h.addSource("com.example.gen.Stubs", IGNORED_SOURCE);
        h.compile();
        return h;
    }

    private static Map<String, Object> frontMatter(String content) {
        assertTrue(content.startsWith("---\n"), "must open with front matter, was:\n" + content);
        return new Yaml().load(content.substring(4, content.indexOf("\n---\n")));
    }

    // ---- headers that had gone stale ----

    /**
     * antigravity.google/docs/rules: "If a file in .agents/rules/*.md omits frontmatter or uses an
     * unrecognized trigger value, Antigravity silently discards the rule." VibeTags wrote none.
     */
    @Test
    void antigravityRulesCarryTheTriggerWithoutWhichTheyAreDiscarded(@TempDir Path root) throws IOException {
        ProcessorTestHarness h = compiled(root, ".agents/rules/");

        Map<String, Object> header = frontMatter(h.readFile(".agents/rules/com-example-billing-Ledger.md"));
        assertEquals("glob", header.get("trigger"));
        assertEquals("**/Ledger.java", header.get("globs"));
        assertEquals("AI rules for " + LOCKED, header.get("description"),
            "recommended for all rules, and what Antigravity shows when it demotes one");
    }

    /** The upgrade every existing consumer makes: the committed file has no header, only a block. */
    @Test
    void anAntigravityFileFromBeforeTheHeaderGainsItAndKeepsHandWrittenText(@TempDir Path root) throws IOException {
        Files.createDirectories(root.resolve(".agents/rules"));
        Files.writeString(root.resolve(".agents/rules/com-example-billing-Ledger.md"),
            "<!-- VIBETAGS-START -->\n# Rules for Ledger\n\nold\n<!-- VIBETAGS-END -->\n\nAsk finance first.\n",
            StandardCharsets.UTF_8);

        ProcessorTestHarness h = compiled(root);

        String content = h.readFile(".agents/rules/com-example-billing-Ledger.md");
        assertEquals("glob", frontMatter(content).get("trigger"));
        assertTrue(content.contains("Ask finance first."), "invariant 2. Was:\n" + content);
        assertFalse(content.contains("\nold\n"), "the stale block is replaced. Was:\n" + content);
    }

    /** docs.devin.ai quotes the pattern now; a bare leading * is an alias to a YAML parser. */
    @ParameterizedTest
    @ValueSource(strings = {".devin/rules", ".windsurf/rules"})
    void devinGlobsAreAQuotedYamlString(String dir, @TempDir Path root) throws IOException {
        ProcessorTestHarness h = compiled(root, dir + "/");

        Map<String, Object> header = frontMatter(h.readFile(dir + "/com-example-billing-Ledger.md"));
        assertEquals("glob", header.get("trigger"));
        assertEquals("**/Ledger.java", header.get("globs"));
    }

    /** kiro.dev: a steering file with no front matter is loaded into every interaction. */
    @Test
    void kiroRulesLoadOnAMatchingFile(@TempDir Path root) throws IOException {
        ProcessorTestHarness h = compiled(root, ".kiro/steering/");

        Map<String, Object> header = frontMatter(h.readFile(".kiro/steering/com-example-billing-Ledger.md"));
        assertEquals("fileMatch", header.get("inclusion"));
        assertEquals(List.of("**/Ledger.java"), header.get("fileMatchPattern"));
    }

    // ---- the safety tier of a directory whose rules are scoped ----

    /** A rule that waits for a match is no lock: the safety buckets stay loaded (invariant 6). */
    @ParameterizedTest
    @CsvSource({
        ".agents/rules, trigger, always_on",
        ".kiro/steering, inclusion, always",
        ".qoder/rules, trigger, always_on"})
    void aScopedDirectoryGetsAnAlwaysLoadedSafetyFile(String dir, String key, String value, @TempDir Path root)
            throws IOException {
        ProcessorTestHarness h = compiled(root, dir + "/");

        String safety = h.readFile(dir + "/+vibetags-safety.md");
        assertEquals(value, frontMatter(safety).get(key));
        assertTrue(safety.contains("Posting order is a contract with the auditor"), safety);
        assertFalse(safety.contains("Ranking weights tuned by hand"),
            "only the six safety buckets are always loaded; the rest stays scoped. Was:\n" + safety);
        assertTrue(safety.contains(dir + "/"), "says where the rest is. Was:\n" + safety);
    }

    /**
     * Antigravity CLI 1.6.5 never loaded a {@code trigger: glob} rule when the audit ran it, whatever
     * the pattern, and always loaded the safety file. So the safety file sends the agent to the rule
     * file: with the text before this, 0 of 3 runs opened it; with this text, 4 of 4 did (#1369).
     */
    @ParameterizedTest
    @CsvSource({".agents/rules, globs:", ".kiro/steering, fileMatchPattern"})
    void theSafetyFileSendsTheAgentToARuleFileTheToolMayNotLoad(String dir, String key, @TempDir Path root)
            throws IOException {
        String safety = compiled(root, dir + "/").readFile(dir + "/+vibetags-safety.md");

        assertTrue(safety.endsWith("## SCOPED RULES\n"
            + "Every other guardrail lives in a rule file of its own in " + dir + "/, meant to load when a file its "
            + key + " pattern matches is in play. Not every version loads them. Before you change or review a class,"
            + " open its rule file unless its text is already in front of you. The name is the class name with every"
            + " character that is not a letter or digit replaced by \"-\": com.example.Foo has " + dir
            + "/com-example-Foo.md. No such file means no further rules for that class.\n"
            + "<!-- VIBETAGS-END -->\n"), safety);
        assertTrue(Files.exists(root.resolve(dir + "/com-example-search-Ranker.md")), "the name it gives is the real one");
    }

    /** A role file is not named after the class, so the sentence above would send the agent nowhere. */
    @ParameterizedTest
    @ValueSource(strings = {".agents/rules", ".kiro/steering"})
    void withRolesTheSafetyFileNamesTheRoleFiles(String dir, @TempDir Path root) throws IOException {
        Files.writeString(root.resolve(".vibetags-roles"), "search=**/search/**\n");

        ProcessorTestHarness h = compiled(root, dir + "/");

        String safety = h.readFile(dir + "/+vibetags-safety.md");
        String line = safety.lines().filter(l -> l.startsWith("- `com.example.search.Ranker`")).findFirst().orElse("");
        String file = line.substring(line.lastIndexOf(' ') + 1).replace("`", "");
        assertTrue(file.startsWith(dir + "/") && Files.exists(root.resolve(file)), "names a file that exists:\n" + safety);
        assertTrue(safety.contains("Before you change or review a class listed below, open its rule file"), safety);
        assertFalse(safety.contains("No such file means"), safety);
    }

    /** One file for the whole reactor, loaded on every request: the paragraph belongs in it once. */
    @ParameterizedTest
    @ValueSource(strings = {".agents/rules", ".kiro/steering", ".qoder/rules"})
    void aReactorsSafetyFileSaysItOnce(String dir, @TempDir Path root) throws IOException {
        Files.createDirectories(root.resolve(dir));
        for (String module : List.of("billing", "payments")) {
            Path moduleDir = Files.createDirectories(root.resolve(module));
            Files.writeString(moduleDir.resolve("pom.xml"), "<project><artifactId>" + module + "</artifactId></project>");
            ProcessorTestHarness h = new ProcessorTestHarness(root, false);
            h.writeSourceFile(module + "/src/main/java/com/example/" + module + "/Ledger.java",
                "package com.example." + module + ";\n"
                    + "@se.deversity.vibetags.annotations.AILocked(reason = \"locked by " + module + "\")\n"
                    + "@se.deversity.vibetags.annotations.AIContext(focus = \"" + module + "\", avoids = \"none\")\n"
                    + "public class Ledger {}\n");
            h.compile();
            VibeTagsLogger.shutdown();
        }

        String safety = Files.readString(root.resolve(dir).resolve("+vibetags-safety.md"));
        assertEquals(1, safety.lines().filter("## SCOPED RULES"::equals).count(), safety);
        assertTrue(safety.indexOf("## SCOPED RULES") > safety.lastIndexOf("VIBETAGS-MODULE-END"),
            "after the modules, whose locks it is not part of:\n" + safety);
        assertTrue(safety.contains("locked by billing") && safety.contains("locked by payments"), safety);
    }

    /**
     * OpenHands' skill.py: a flat file with {@code paths:} is a path-triggered rule, and one with no
     * front matter is "always active". A header on the safety file would therefore be a mistake.
     */
    @Test
    void openHandsGetsPathRulesAndASafetyFileWithNoFrontMatter(@TempDir Path root) throws IOException {
        ProcessorTestHarness h = compiled(root, ".openhands/skills/");

        assertEquals(List.of("**/Ranker.java"),
            frontMatter(h.readFile(".openhands/skills/com-example-search-Ranker.md")).get("paths"));
        String safety = h.readFile(".openhands/skills/+vibetags-safety.md");
        assertTrue(safety.startsWith("<!-- VIBETAGS-START -->"), safety);
        assertTrue(safety.contains("Posting order is a contract with the auditor"), safety);
        assertFalse(safety.contains("Ranking weights tuned by hand"), safety);
    }

    /** OpenHands loads CLAUDE.md, GEMINI.md and .cursorrules from the repository root every time. */
    @ParameterizedTest
    @ValueSource(strings = {"CLAUDE.md", "GEMINI.md", ".cursorrules"})
    void theOpenHandsSafetyFileNamesTheRootFileItAlsoLoads(String aggregate, @TempDir Path root) throws IOException {
        String safety = compiled(root, ".openhands/skills/", aggregate).readFile(".openhands/skills/+vibetags-safety.md");

        assertTrue(safety.contains(" are in " + aggregate + ","), safety);
        assertFalse(safety.contains("Posting order is a contract with the auditor"), safety);
    }

    /**
     * A reactor with the directory at its shared root: every module writes the safety file from its
     * own compile, so the front matter has to end up once, first, with both modules' locks under it.
     */
    @ParameterizedTest
    @ValueSource(strings = {".agents/rules", ".kiro/steering", ".qoder/rules", ".openhands/skills"})
    void everyModuleKeepsItsLocksInTheSharedSafetyFile(String dir, @TempDir Path root) throws IOException {
        Files.createDirectories(root.resolve(dir));
        for (String module : List.of("billing", "payments", "billing")) {
            Path moduleDir = Files.createDirectories(root.resolve(module));
            Files.writeString(moduleDir.resolve("pom.xml"), "<project><artifactId>" + module + "</artifactId></project>");
            ProcessorTestHarness h = new ProcessorTestHarness(root, false);
            h.writeSourceFile(module + "/src/main/java/com/example/" + module + "/Ledger.java",
                "package com.example." + module + ";\n"
                    + "@se.deversity.vibetags.annotations.AILocked(reason = \"locked by " + module + "\")\n"
                    + "public class Ledger {}\n");
            h.compile();
            VibeTagsLogger.shutdown();
        }

        String safety = Files.readString(root.resolve(dir).resolve("+vibetags-safety.md"));
        assertTrue(safety.contains("locked by billing") && safety.contains("locked by payments"), safety);
        boolean header = !dir.equals(".openhands/skills");
        assertEquals(header, safety.startsWith("---\n"), safety);
        assertEquals(header ? 2 : 0, safety.lines().filter("---"::equals).count(), "one front matter block:\n" + safety);
    }

    /** Antigravity loads GEMINI.md on every turn, so a second copy would only cost context. */
    @Test
    void theAntigravitySafetyFileNamesGeminiMdInsteadOfRepeatingIt(@TempDir Path root) throws IOException {
        ProcessorTestHarness h = compiled(root, ".agents/rules/", "GEMINI.md");

        assertTrue(h.readFile("GEMINI.md").contains("Posting order is a contract with the auditor"));
        String safety = h.readFile(".agents/rules/+vibetags-safety.md");
        assertFalse(safety.contains("Posting order is a contract with the auditor"), safety);
        assertTrue(safety.contains("GEMINI.md"), safety);
    }

    /** All three read AGENTS.md on every turn, and a marked one is VibeTags' own (invariant 4). */
    @ParameterizedTest
    @ValueSource(strings = {".agents/rules", ".kiro/steering", ".qoder/rules"})
    void aSafetyFileNamesAManagedAgentsMdInsteadOfRepeatingIt(String dir, @TempDir Path root) throws IOException {
        Files.writeString(root.resolve("AGENTS.md"), "<!-- VIBETAGS-START -->\n<!-- VIBETAGS-END -->\n");

        ProcessorTestHarness h = compiled(root, dir + "/");

        assertTrue(h.readFile("AGENTS.md").contains("Posting order is a contract with the auditor"));
        String safety = h.readFile(dir + "/+vibetags-safety.md");
        assertFalse(safety.contains("Posting order is a contract with the auditor"), safety);
        assertTrue(safety.contains("AGENTS.md"), safety);
    }

    // ---- outputs for tools VibeTags did not reach ----

    /** Qwen Code and CodeBuddy: an aggregate that collapses to an index beside its rules directory. */
    @ParameterizedTest
    @CsvSource({"QWEN.md, .qwen/rules", "CODEBUDDY.md, .codebuddy/rules"})
    void theAggregateCollapsesBesideItsScopedRules(String aggregate, String dir, @TempDir Path parent)
            throws IOException {
        Path alone = Files.createDirectories(parent.resolve("alone"));
        String full = compiled(alone, aggregate).readFile(aggregate);
        assertTrue(full.contains("Ranking weights tuned by hand"), "alone, it carries everything:\n" + full);

        Path both = Files.createDirectories(parent.resolve("both"));
        ProcessorTestHarness h = compiled(both, aggregate, dir + "/");
        String indexed = h.readFile(aggregate);
        assertTrue(indexed.contains("Posting order is a contract with the auditor"), "safety stays inline:\n" + indexed);
        assertFalse(indexed.contains("Ranking weights tuned by hand"), "the rest moves out:\n" + indexed);
        assertTrue(indexed.contains(dir + "/"), "and the index says where:\n" + indexed);

        String rule = h.readFile(dir + "/com-example-search-Ranker.md");
        assertEquals(List.of("**/Ranker.java"), frontMatter(rule).get("paths"));
        assertTrue(rule.contains("Ranking weights tuned by hand"), rule);
    }

    /** codebuddy.ai: alwaysApply defaults to true, which makes paths: inert. */
    @Test
    void codeBuddyRulesTurnAlwaysApplyOff(@TempDir Path root) throws IOException {
        ProcessorTestHarness h = compiled(root, ".codebuddy/rules/");

        assertEquals(false, frontMatter(h.readFile(".codebuddy/rules/com-example-search-Ranker.md")).get("alwaysApply"));
    }

    /** docs.qoder.com: {@code trigger: glob} needs {@code glob}, in the bare form Qoder itself writes. */
    @Test
    void qoderRulesUseTheSingularGlobKey(@TempDir Path root) throws IOException {
        ProcessorTestHarness h = compiled(root, ".qoder/rules/");

        String rule = h.readFile(".qoder/rules/com-example-search-Ranker.md");
        assertTrue(rule.startsWith("---\ntrigger: glob\nglob: **/Ranker.java\n---\n"), rule);
    }

    @ParameterizedTest
    @CsvSource({".kiroignore, Kiro", ".tabnineignore, Tabnine CLI", ".geminiignore, Gemini CLI"})
    void theNewIgnoreFilesNameTheirToolAndExcludeTheIgnoredClass(String file, String tool, @TempDir Path root)
            throws IOException {
        String content = compiled(root, file).readFile(file);

        assertTrue(content.contains(tool), content);
        assertTrue(content.lines().anyMatch("**/Stubs.java"::equals), "a glob on its own line, was:\n" + content);
        assertTrue(content.contains("# VIBETAGS-START"), content);
    }

    @ParameterizedTest
    @ValueSource(strings = {"TABNINE.md", "CODEBUDDY.md", ".cursor/BUGBOT.md"})
    void theNewInstructionFilesCarryEveryGuardrailInsideMarkers(String file, @TempDir Path root) throws IOException {
        String content = compiled(root, file).readFile(file);

        assertTrue(content.contains("<!-- VIBETAGS-START -->"), content);
        assertTrue(content.contains("Posting order is a contract with the auditor"), content);
        assertTrue(content.contains("Ranking weights tuned by hand"), content);
    }

    @Test
    void bugbotIsToldItIsReviewingAPullRequest(@TempDir Path root) throws IOException {
        String content = compiled(root, ".cursor/BUGBOT.md").readFile(".cursor/BUGBOT.md");

        assertTrue(content.contains("Cursor Bugbot reads this file when reviewing a pull request"), content);
    }

    /** The shape docs.gitlab.com gives: a list of named groups, each with filters and a block scalar. */
    @Test
    void gitlabDuoGetsOneInstructionGroupItsParserAccepts(@TempDir Path root) throws IOException {
        String file = ".gitlab/duo/mr-review-instructions.yaml";
        Map<String, Object> document = new Yaml().load(compiled(root, file).readFile(file));

        List<?> groups = assertInstanceOf(List.class, document.get("instructions"));
        assertEquals(1, groups.size());
        Map<?, ?> group = assertInstanceOf(Map.class, groups.get(0));
        assertEquals("VibeTags guardrails", group.get("name"));
        assertEquals(List.of("**/*.java", "**/*.kt", "**/*.groovy", "**/*.scala"), group.get("fileFilters"),
            "listed one by one: {java,kt} unions need GitLab 19.1");
        String text = assertInstanceOf(String.class, group.get("instructions"));
        assertTrue(text.contains("Posting order is a contract with the auditor"), text);
        assertTrue(text.contains("Ranking weights tuned by hand"), text);
    }
}
