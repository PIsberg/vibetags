package se.deversity.vibetags.processor;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A role name or glob from {@code .vibetags-roles} holding {@code "} or {@code \} still yields
 * front matter a YAML parser reads back as the original text (#1251). The values were written
 * between double quotes unescaped, so {@code say "hi"} closed the scalar early and {@code \s} was
 * an escape YAML does not define: the platform could not parse the header and the rule never
 * attached.
 */
@Tag("e2e")
class GranularFrontMatterYamlEscapeEndToEndTest {

    private static final String ROLES =
        "say \"hi\" = **/web/*.java, **/a\"b.java\n"
            + "back\\slash = **/api/*.java, **/c\\d.java\n";

    @AfterEach
    void tearDown() {
        VibeTagsLogger.shutdown();
    }

    private static ProcessorTestHarness build(Path root) throws IOException {
        for (String dir : List.of(".cursor/rules", ".trae/rules", ".continue/rules", ".claude/rules",
                ".clinerules", ".github/instructions")) {
            Files.createDirectories(root.resolve(dir));
        }
        Files.writeString(root.resolve(".vibetags-roles"), ROLES);
        ProcessorTestHarness h = new ProcessorTestHarness(root, false);
        h.addSource("com.example.web.OrderController",
            "package com.example.web;\n@se.deversity.vibetags.annotations.AILocked(reason = \"r\")\npublic class OrderController {}\n");
        h.addSource("com.example.api.Api",
            "package com.example.api;\n@se.deversity.vibetags.annotations.AILocked(reason = \"r\")\npublic class Api {}\n");
        h.compile();
        return h;
    }

    /** The YAML between the file's opening {@code ---} and the next one, parsed. */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> frontMatter(ProcessorTestHarness h, String rule) throws IOException {
        String file = h.readFile(rule);
        assertTrue(file.startsWith("---\n"), rule + " has no front matter:\n" + file);
        int end = file.indexOf("\n---\n", 4);
        return (Map<String, Object>) new Yaml().load(file.substring(4, end + 1));
    }

    /**
     * The {@code description:} line alone, parsed. Cursor's and Trae's {@code globs:} is a bare
     * comma-joined value their readers split without YAML (#699), and a plain scalar starting with
     * {@code *} is an alias to a YAML parser, so the whole header is not YAML by design.
     */
    @SuppressWarnings("unchecked")
    private static Object description(ProcessorTestHarness h, String rule) throws IOException {
        String line = h.readFile(rule).lines().filter(l -> l.startsWith("description: ")).findFirst().orElseThrow();
        return ((Map<String, Object>) new Yaml().load(line)).get("description");
    }

    @Test
    void aQuoteInARoleNameAndGlobSurvivesEveryQuotedValue(@TempDir Path root) throws IOException {
        ProcessorTestHarness h = build(root);
        String description = "AI rules for role say \"hi\"";
        assertEquals(description, description(h, ".cursor/rules/say--hi-.mdc"));
        assertEquals(description, description(h, ".trae/rules/say--hi-.md"));
        Map<String, Object> cont = frontMatter(h, ".continue/rules/say--hi-.md");
        assertEquals(description, cont.get("description"));
        assertEquals(List.of("**/web/*.java", "**/a\"b.java"), cont.get("globs"));
        assertEquals(List.of("**/web/*.java", "**/a\"b.java"), frontMatter(h, ".claude/rules/say--hi-.md").get("paths"));
        assertEquals(List.of("**/web/*.java", "**/a\"b.java"), frontMatter(h, ".clinerules/say--hi-.md").get("paths"));
        assertEquals("**/web/*.java,**/a\"b.java",
            frontMatter(h, ".github/instructions/say--hi-.instructions.md").get("applyTo"));
    }

    @Test
    void aBackslashInARoleNameAndGlobIsReadBackAsItself(@TempDir Path root) throws IOException {
        ProcessorTestHarness h = build(root);
        String description = "AI rules for role back\\slash";
        assertEquals(description, description(h, ".cursor/rules/back-slash.mdc"));
        assertEquals(description, description(h, ".trae/rules/back-slash.md"));
        assertEquals(description, frontMatter(h, ".continue/rules/back-slash.md").get("description"));
        assertEquals(List.of("**/api/*.java", "**/c\\d.java"), frontMatter(h, ".claude/rules/back-slash.md").get("paths"));
        assertEquals("**/api/*.java,**/c\\d.java",
            frontMatter(h, ".github/instructions/back-slash.instructions.md").get("applyTo"));
    }
}
