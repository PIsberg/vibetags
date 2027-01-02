package se.deversity.vibetags.processor;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The exact header, front matter plus heading, every granular platform writes for one role file,
 * with every granular directory opted in at once. Each shape is a vendor contract documented in
 * docs/PLATFORMS.md; a byte off and a platform stops attaching the rule.
 *
 * <p>The role's globs carry a brace group and an alternative that expands to a duplicate, so the
 * comma-free platforms (Cursor, Trae, Copilot, Windsurf, Devin, Antigravity, Qoder) show the
 * expansion, its order and the de-duplication, while the list platforms (Claude Code, Cline, Continue,
 * Kiro, Qwen, CodeBuddy, OpenHands) show the globs as written. Written before the format table moved out of {@code GranularRulesWriter}.
 */
@Tag("e2e")
class GranularFrontMatterGoldenEndToEndTest {

    private static final String ROLES = "web = **/{api,web}/*.{java,kt}, **/*Endpoint.java, **/{api,web}/*.java\n";
    private static final String EXPANDED =
        "**/api/*.java,**/api/*.kt,**/web/*.java,**/web/*.kt,**/*Endpoint.java";
    private static final String LIST =
        "[\"**/{api,web}/*.{java,kt}\", \"**/*Endpoint.java\", \"**/{api,web}/*.java\"]";
    private static final String DESCRIPTION = "description: \"AI rules for role web\"";

    private static final List<String> DIRS = List.of(
        ".cursor/rules", ".trae/rules", ".roo/rules", ".windsurf/rules", ".continue/rules",
        ".tabnine/guidelines", ".kiro/steering", ".gemini/rules", ".claude/rules", ".github/instructions",
        ".grok/rules", ".agents/rules", ".aiassistant/rules", ".augment/rules", ".clinerules", ".devin/rules",
        ".qwen/rules", ".codebuddy/rules", ".qoder/rules", ".openhands/skills");

    @AfterEach
    void tearDown() {
        VibeTagsLogger.shutdown();
    }

    static Stream<Arguments> headers() {
        String rules = "# Rules for web\n\n";
        String trigger = "---\ntrigger: glob\nglobs: \"" + EXPANDED + "\"\n---\n\n";
        String paths = "---\npaths: " + LIST + "\n---\n\n";
        return Stream.of(
            Arguments.of(".cursor/rules/web.mdc",
                "---\n" + DESCRIPTION + "\nglobs: " + EXPANDED + "\nalwaysApply: false\n---\n\n", rules),
            Arguments.of(".trae/rules/web.md",
                "---\nalwaysApply: false\nglobs: " + EXPANDED + "\n" + DESCRIPTION + "\n---\n\n", rules),
            Arguments.of(".roo/rules/web.md", "", rules),
            Arguments.of(".windsurf/rules/web.md", trigger, rules),
            Arguments.of(".continue/rules/web.md",
                "---\n" + DESCRIPTION + "\nglobs: " + LIST + "\nalwaysApply: false\n---\n\n", rules),
            Arguments.of(".tabnine/guidelines/web.md", "", "# AI Guidelines for web\n\n"),
            Arguments.of(".kiro/steering/web.md",
                "---\ninclusion: fileMatch\nfileMatchPattern: " + LIST + "\n---\n\n", "# Amazon Kiro Steering: web\n\n"),
            Arguments.of(".gemini/rules/web.md", "", rules),
            Arguments.of(".claude/rules/web.md", paths, rules),
            Arguments.of(".github/instructions/web.instructions.md",
                "---\napplyTo: \"" + EXPANDED + "\"\n---\n\n", "# Copilot Instructions for web\n\n"),
            Arguments.of(".grok/rules/web.md", "", rules),
            Arguments.of(".agents/rules/web.md",
                "---\ntrigger: glob\nglobs: \"" + EXPANDED + "\"\n" + DESCRIPTION + "\n---\n\n", rules),
            Arguments.of(".aiassistant/rules/web.md", "", rules),
            Arguments.of(".augment/rules/web.md", "", rules),
            Arguments.of(".clinerules/web.md", paths, rules),
            Arguments.of(".devin/rules/web.md", trigger, rules),
            Arguments.of(".qwen/rules/web.md", paths, rules),
            Arguments.of(".codebuddy/rules/web.md",
                "---\nalwaysApply: false\npaths: " + LIST + "\n---\n\n", rules),
            Arguments.of(".qoder/rules/web.md", "---\ntrigger: glob\nglob: " + EXPANDED + "\n---\n\n", rules),
            Arguments.of(".openhands/skills/web.md", paths, rules));
    }

    /** The front matter, then the generated block's start marker, then the platform's heading. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("headers")
    void eachPlatformWritesItsDocumentedHeader(String rule, String frontMatter, String heading, @TempDir Path root)
            throws IOException {
        String header = frontMatter + "<!-- VIBETAGS-START -->\n" + heading;
        for (String dir : DIRS) {
            Files.createDirectories(root.resolve(dir));
        }
        Files.writeString(root.resolve(".vibetags-roles"), ROLES);
        ProcessorTestHarness h = new ProcessorTestHarness(root, false);
        h.addSource("com.example.web.OrderController",
            "package com.example.web;\n@se.deversity.vibetags.annotations.AILocked(reason = \"r\")\npublic class OrderController {}\n");
        h.compile();
        String file = h.readFile(rule);
        assertEquals(header, file.substring(0, Math.min(header.length(), file.length())),
            "the header of " + rule + " is not the documented shape:\n" + file);
    }
}
