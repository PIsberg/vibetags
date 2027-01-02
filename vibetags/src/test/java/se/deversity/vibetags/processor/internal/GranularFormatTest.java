package se.deversity.vibetags.processor.internal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The granular format table: which services write a granular file, under which extension, in which
 * order, and the exact header each writes for a single glob, the per-class case every build has.
 */
@DisplayName("The granular format table")
class GranularFormatTest {

    private static final Map<String, GranularFormat> BY_KEY = GranularFormat.ALL.stream()
        .collect(Collectors.toMap(f -> f.serviceKey, Function.identity()));

    private static String header(String key) {
        return BY_KEY.get(key).render("AI rules for com.example.Svc", "Svc", List.of("**/Svc.java"), "BODY");
    }

    @Test
    @DisplayName("every service, unique, in the historical write order")
    void theServicesAndTheirOrder() {
        assertEquals(List.of("cursor_granular", "trae_granular", "roo_granular", "windsurf_granular",
                "continue_granular", "tabnine_granular", "kiro_granular", "gemini_granular", "claude_granular",
                "copilot_granular", "grok_granular", "antigravity_granular", "aiassistant_granular",
                "augment_granular", "cline_granular", "devin_granular", "qwen_granular", "codebuddy_granular",
                "qoder_granular", "openhands_granular"),
            GranularFormat.ALL.stream().map(f -> f.serviceKey).collect(Collectors.toList()));
        assertEquals(GranularFormat.ALL.size(), BY_KEY.size(), "a service key appears twice");
    }

    @Test
    @DisplayName("Cursor writes .mdc, Copilot .instructions.md, every other service .md")
    void theExtensions() {
        BY_KEY.forEach((key, f) -> {
            String expected = switch (key) {
                case "cursor_granular" -> ".mdc";
                case "copilot_granular" -> ".instructions.md";
                default -> ".md";
            };
            assertEquals(expected, f.extension, key);
        });
    }

    @Test
    void cursorWritesADescriptionABareGlobAndAlwaysApplyFalse() {
        assertEquals("---\ndescription: \"AI rules for com.example.Svc\"\nglobs: **/Svc.java\nalwaysApply: false\n---\n\n"
            + "# Rules for Svc\n\nBODY", header("cursor_granular"));
    }

    @Test
    void traeWritesAlwaysApplyFirstAndTheDescriptionLast() {
        assertEquals("---\nalwaysApply: false\nglobs: **/Svc.java\ndescription: \"AI rules for com.example.Svc\"\n---\n\n"
            + "# Rules for Svc\n\nBODY", header("trae_granular"));
    }

    @Test
    void continueWritesTheGlobsAsAYamlList() {
        assertEquals("---\ndescription: \"AI rules for com.example.Svc\"\nglobs: [\"**/Svc.java\"]\nalwaysApply: false\n---\n\n"
            + "# Rules for Svc\n\nBODY", header("continue_granular"));
    }

    @Test
    void claudeClineQwenAndOpenHandsWritePathsOnly() {
        String expected = "---\npaths: [\"**/Svc.java\"]\n---\n\n# Rules for Svc\n\nBODY";
        for (String key : List.of("claude_granular", "cline_granular", "qwen_granular", "openhands_granular")) {
            assertEquals(expected, header(key), key);
        }
    }

    @Test
    void codeBuddyTurnsAlwaysApplyOffSoThePathsDecide() {
        assertEquals("---\nalwaysApply: false\npaths: [\"**/Svc.java\"]\n---\n\n# Rules for Svc\n\nBODY",
            header("codebuddy_granular"));
    }

    @Test
    void kiroWritesAFileMatchPattern() {
        assertEquals("---\ninclusion: fileMatch\nfileMatchPattern: [\"**/Svc.java\"]\n---\n\n"
            + "# Amazon Kiro Steering: Svc\n\nBODY", header("kiro_granular"));
    }

    @Test
    void antigravityWritesTheGlobTriggerAndADescription() {
        assertEquals("---\ntrigger: glob\nglobs: \"**/Svc.java\"\ndescription: \"AI rules for com.example.Svc\"\n---\n\n"
            + "# Rules for Svc\n\nBODY", header("antigravity_granular"));
    }

    @Test
    void qoderWritesTheSingularGlobKey() {
        assertEquals("---\ntrigger: glob\nglob: **/Svc.java\n---\n\n# Rules for Svc\n\nBODY", header("qoder_granular"));
    }

    @Test
    void windsurfAndDevinWriteTheGlobTrigger() {
        String expected = "---\ntrigger: glob\nglobs: \"**/Svc.java\"\n---\n\n# Rules for Svc\n\nBODY";
        assertEquals(expected, header("windsurf_granular"));
        assertEquals(expected, header("devin_granular"));
    }

    @Test
    void copilotWritesAQuotedApplyToAndItsOwnHeading() {
        assertEquals("---\napplyTo: \"**/Svc.java\"\n---\n\n# Copilot Instructions for Svc\n\nBODY",
            header("copilot_granular"));
    }

    @Test
    void theFrontMatterFreeServicesWriteOnlyTheirHeading() {
        for (String key : List.of("roo_granular", "gemini_granular", "grok_granular",
                "aiassistant_granular", "augment_granular")) {
            assertEquals("# Rules for Svc\n\nBODY", header(key), key);
        }
        assertEquals("# AI Guidelines for Svc\n\nBODY", header("tabnine_granular"));
    }

    @Test
    @DisplayName("a quote or backslash is escaped in every double-quoted value, and nowhere else (#1251)")
    void quotedValuesAreYamlEscaped() {
        List<String> globs = List.of("**/a\"b.java", "**/c\\d.java");
        String desc = "role say \"hi\" back\\slash";
        String escDesc = "role say \\\"hi\\\" back\\\\slash";
        assertEquals("---\ndescription: \"" + escDesc + "\"\nglobs: **/a\"b.java,**/c\\d.java\nalwaysApply: false\n---\n\n# Rules for X\n\n",
            BY_KEY.get("cursor_granular").render(desc, "X", globs, ""));
        assertEquals("---\nalwaysApply: false\nglobs: **/a\"b.java,**/c\\d.java\ndescription: \"" + escDesc + "\"\n---\n\n# Rules for X\n\n",
            BY_KEY.get("trae_granular").render(desc, "X", globs, ""));
        assertEquals("---\ndescription: \"" + escDesc + "\"\nglobs: [\"**/a\\\"b.java\", \"**/c\\\\d.java\"]\nalwaysApply: false\n---\n\n# Rules for X\n\n",
            BY_KEY.get("continue_granular").render(desc, "X", globs, ""));
        assertEquals("---\npaths: [\"**/a\\\"b.java\", \"**/c\\\\d.java\"]\n---\n\n# Rules for X\n\n",
            BY_KEY.get("claude_granular").render(desc, "X", globs, ""));
        assertEquals("---\napplyTo: \"**/a\\\"b.java,**/c\\\\d.java\"\n---\n\n# Copilot Instructions for X\n\n",
            BY_KEY.get("copilot_granular").render(desc, "X", globs, ""));
        assertEquals("---\ntrigger: glob\nglobs: \"**/a\\\"b.java,**/c\\\\d.java\"\n---\n\n# Rules for X\n\n",
            BY_KEY.get("devin_granular").render(desc, "X", globs, ""));
        assertEquals("---\ntrigger: glob\nglobs: \"**/a\\\"b.java,**/c\\\\d.java\"\ndescription: \"" + escDesc
            + "\"\n---\n\n# Rules for X\n\n", BY_KEY.get("antigravity_granular").render(desc, "X", globs, ""));
        assertEquals("---\ninclusion: fileMatch\nfileMatchPattern: [\"**/a\\\"b.java\", \"**/c\\\\d.java\"]\n---\n\n"
            + "# Amazon Kiro Steering: X\n\n", BY_KEY.get("kiro_granular").render(desc, "X", globs, ""));
    }

    @Test
    void severalGlobsAreJoinedWithCommasOrListedPerPlatform() {
        List<String> globs = List.of("**/A.java", "**/{b,c}/*.java");
        assertEquals("---\napplyTo: \"**/A.java,**/b/*.java,**/c/*.java\"\n---\n\n# Copilot Instructions for X\n\n",
            BY_KEY.get("copilot_granular").render("d", "X", globs, ""));
        assertEquals("---\npaths: [\"**/A.java\", \"**/{b,c}/*.java\"]\n---\n\n# Rules for X\n\n",
            BY_KEY.get("claude_granular").render("d", "X", globs, ""));
    }
}
