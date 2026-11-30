package se.deversity.vibetags.processor.internal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * {@link IndexPointer} on its own: the text for a given opt-in set, without a sidecar or a
 * reactor root, and which aggregates {@code forModule} answers for. The full texts per platform
 * are pinned through the sidecar by {@code ModuleSidecarIndexPointerTest}.
 */
class IndexPointerTest {

    private static final String TAIL = ". Consult those for this module's full guardrails.";

    @TempDir
    Path moduleDir;

    @Test
    @DisplayName("the text depends only on the opt-in set, not on the disk")
    void textReadsTheGivenOptInSet() {
        assertEquals("Guardrails for module `m` are maintained in that module's own files, in `m/.cursorrules`" + TAIL,
            IndexPointer.text("cursor", "m", Set.of("cursor")));
        assertEquals("Guardrails for module `m` are maintained in that module's own files, in the scoped rules"
                + " under `m/.cursor/rules/` (loaded automatically when you open a matching source file)" + TAIL,
            IndexPointer.text("cursor", "m", Set.of("cursor_granular")));
    }

    @Test
    @DisplayName("another aggregate's keys in the set do not make a pointer")
    void anotherAggregatesKeysDoNotCount() {
        assertNull(IndexPointer.text("cursor", "m", Set.of("claude", "claude_granular", "windsurf_granular")));
        assertNull(IndexPointer.text("claude", "m", Set.of()));
    }

    @Test
    @DisplayName("a service with no granular sibling has no pointer whatever is opted in")
    void unpairedServicesHaveNoPointer() {
        assertNull(IndexPointer.text("agents", "m", Set.of("agents")));
        assertNull(IndexPointer.text("claude_granular", "m", Set.of("claude_granular", "claude")));
        assertNull(IndexPointer.text("", "m", Set.of("")));
    }

    @Test
    @DisplayName("a backslashed path is named with forward slashes")
    void backslashesBecomeForwardSlashes() {
        assertEquals("Guardrails for module `a/b` are maintained in that module's own files, in `a/b/GEMINI.md`" + TAIL,
            IndexPointer.text("gemini_md", "a\\b", Set.of("gemini_md")));
    }

    @Test
    @DisplayName("forModule answers in the order the aggregates were given, and only for the ones given")
    void forModuleKeepsTheGivenOrder() throws IOException {
        Files.createDirectories(moduleDir.resolve(".claude/rules"));
        Files.writeString(moduleDir.resolve(".windsurfrules"), "hand\n");
        Files.writeString(moduleDir.resolve(".cursorrules"), "hand\n");

        Map<String, String> pointers = IndexPointer.forModule(moduleDir, "m", List.of("windsurf", "agents", "claude"));

        assertEquals(List.of("windsurf", "claude"), List.copyOf(pointers.keySet()));
    }

    @Test
    @DisplayName("forModule with nothing contributed, or nothing opted in, is empty")
    void forModuleCanBeEmpty() {
        assertEquals(Map.of(), IndexPointer.forModule(moduleDir, "m", List.of()));
        assertEquals(Map.of(), IndexPointer.forModule(moduleDir, "m", List.of("claude", "cursor", "copilot")));
    }
}
