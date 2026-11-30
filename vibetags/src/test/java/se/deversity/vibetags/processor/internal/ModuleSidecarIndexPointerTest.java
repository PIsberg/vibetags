package se.deversity.vibetags.processor.internal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The exact pointer a lean reactor root writes in place of a module's embedded aggregate body.
 *
 * <p>{@code LeanIndexedRootEndToEndTest} and {@code IndexedRootGeminiEndToEndTest} show that a
 * pointer lands in the root file. They build one or two module layouts. This pins the text for
 * every aggregate with a granular sibling, for each combination of the module's own opt-in files,
 * and for every module that gets no pointer at all, through the sidecar's own entry points on real
 * module directories.
 */
class ModuleSidecarIndexPointerTest {

    private static final String LEAD = "Guardrails for module `mod` are maintained in that module's own files";
    private static final String TAIL = ". Consult those for this module's full guardrails.";
    private static final String LOADED = " (loaded automatically when you open a matching source file)";
    private static final String NOT_LOADED =
        " (not loaded by themselves: open the matching rule file before you edit a source file)";

    @TempDir
    Path root;

    private Path optedInRoot() throws IOException {
        Files.createFile(root.resolve(ServiceRegistry.ROOT_INDEX_FILE));
        return root;
    }

    private Path module(String path) throws IOException {
        return Files.createDirectories(root.resolve(path));
    }

    private static void file(Path dir, String relative) throws IOException {
        Path f = dir.resolve(relative);
        Files.createDirectories(f.getParent());
        Files.writeString(f, "hand\n");
    }

    private static void dir(Path dir, String relative) throws IOException {
        Files.createDirectories(dir.resolve(relative));
    }

    private static ModuleSidecar contributing(String moduleId, String modulePath, String... services) {
        ModuleSidecar s = new ModuleSidecar(moduleId, modulePath);
        for (String service : services) {
            s.putBody(service, "rule for " + service + "\n");
        }
        return s;
    }

    private @org.jspecify.annotations.Nullable String pointer(ModuleSidecar s, String service) {
        ModuleSidecar.applyRootIndexModeTo(root, List.of(s));
        return s.indexPointer(service);
    }

    @Test
    @DisplayName("scoped rules only: names the rules directory and says the agent loads it on open")
    void claudeGranularOnly() throws IOException {
        optedInRoot();
        dir(module("mod"), ".claude/rules");

        assertEquals(LEAD + ", in the scoped rules under `mod/.claude/rules/`" + LOADED + TAIL,
            pointer(contributing("mod", "mod", "claude"), "claude"));
    }

    @Test
    @DisplayName("aggregate file only: names the module's own aggregate file")
    void claudeAggregateOnly() throws IOException {
        optedInRoot();
        file(module("mod"), "CLAUDE.md");

        assertEquals(LEAD + ", in `mod/CLAUDE.md`" + TAIL, pointer(contributing("mod", "mod", "claude"), "claude"));
    }

    @Test
    @DisplayName("both: the rules directory first, then the aggregate joined by 'and'")
    void claudeBoth() throws IOException {
        optedInRoot();
        Path mod = module("mod");
        dir(mod, ".claude/rules");
        file(mod, "CLAUDE.md");

        assertEquals(LEAD + ", in the scoped rules under `mod/.claude/rules/`" + LOADED + " and `mod/CLAUDE.md`" + TAIL,
            pointer(contributing("mod", "mod", "claude"), "claude"));
    }

    @Test
    @DisplayName("a module with neither of its own files keeps its body embedded: no pointer")
    void neitherFileMeansNoPointer() throws IOException {
        optedInRoot();
        module("mod");

        assertNull(pointer(contributing("mod", "mod", "claude"), "claude"));
    }

    @Test
    @DisplayName("Gemini's rules directory is not loaded by itself, so the pointer sends the agent to the file (#669)")
    void geminiRulesAreNotLoadedOnOpen() throws IOException {
        optedInRoot();
        dir(module("mod"), ".gemini/rules");

        assertEquals(LEAD + ", in the scoped rules under `mod/.gemini/rules/`" + NOT_LOADED + TAIL,
            pointer(contributing("mod", "mod", "gemini_md"), "gemini_md"));
    }

    @Test
    @DisplayName("Gemini with both files")
    void geminiBoth() throws IOException {
        optedInRoot();
        Path mod = module("mod");
        dir(mod, ".gemini/rules");
        file(mod, "GEMINI.md");

        assertEquals(LEAD + ", in the scoped rules under `mod/.gemini/rules/`" + NOT_LOADED + " and `mod/GEMINI.md`" + TAIL,
            pointer(contributing("mod", "mod", "gemini_md"), "gemini_md"));
    }

    @Test
    @DisplayName("Copilot: a nested aggregate path and a nested rules directory")
    void copilotBoth() throws IOException {
        optedInRoot();
        Path mod = module("mod");
        dir(mod, ".github/instructions");
        file(mod, ".github/copilot-instructions.md");

        assertEquals(LEAD + ", in the scoped rules under `mod/.github/instructions/`" + LOADED
                + " and `mod/.github/copilot-instructions.md`" + TAIL,
            pointer(contributing("mod", "mod", "copilot"), "copilot"));
    }

    @Test
    @DisplayName("Cursor and Windsurf: rules directory only, and aggregate only")
    void cursorAndWindsurf() throws IOException {
        optedInRoot();
        Path mod = module("mod");
        dir(mod, ".cursor/rules");
        file(mod, ".windsurfrules");
        ModuleSidecar s = contributing("mod", "mod", "cursor", "windsurf");
        ModuleSidecar.applyRootIndexModeTo(root, List.of(s));

        assertEquals(LEAD + ", in the scoped rules under `mod/.cursor/rules/`" + LOADED + TAIL, s.indexPointer("cursor"));
        assertEquals(LEAD + ", in `mod/.windsurfrules`" + TAIL, s.indexPointer("windsurf"));
    }

    @Test
    @DisplayName("each aggregate is judged on its own files: Claude's rules do not make a Cursor pointer")
    void filesDoNotCrossPlatforms() throws IOException {
        optedInRoot();
        dir(module("mod"), ".claude/rules");
        ModuleSidecar s = contributing("mod", "mod", "claude", "cursor");
        ModuleSidecar.applyRootIndexModeTo(root, List.of(s));

        assertEquals(LEAD + ", in the scoped rules under `mod/.claude/rules/`" + LOADED + TAIL, s.indexPointer("claude"));
        assertNull(s.indexPointer("cursor"));
    }

    @Test
    @DisplayName("no pointer for an aggregate the module contributes nothing to, even when its files exist")
    void onlyContributedAggregatesGetAPointer() throws IOException {
        optedInRoot();
        Path mod = module("mod");
        dir(mod, ".claude/rules");
        dir(mod, ".cursor/rules");
        ModuleSidecar s = contributing("mod", "mod", "claude");
        ModuleSidecar.applyRootIndexModeTo(root, List.of(s));

        assertNotNull(s.indexPointer("claude"));
        assertNull(s.indexPointer("cursor"));
    }

    @Test
    @DisplayName("an unrouted body alone counts as contributing (#1156)")
    void anUnroutedBodyCounts() throws IOException {
        optedInRoot();
        dir(module("mod"), ".claude/rules");
        ModuleSidecar s = new ModuleSidecar("mod", "mod");
        s.putUnroutedBody("claude", "tests only\n");

        assertEquals(LEAD + ", in the scoped rules under `mod/.claude/rules/`" + LOADED + TAIL, pointer(s, "claude"));
    }

    @Test
    @DisplayName("a service with no granular sibling never gets a pointer")
    void aServiceWithoutAGranularSiblingIsNotIndexed() throws IOException {
        optedInRoot();
        Path mod = module("mod");
        file(mod, "AGENTS.md");
        ModuleSidecar s = contributing("mod", "mod", "agents", "claude");
        ModuleSidecar.applyRootIndexModeTo(root, List.of(s));

        assertNull(s.indexPointer("agents"));
        assertNull(s.indexPointer("claude"));
    }

    @Test
    @DisplayName("the root module stays inline, and so does a module with an empty path")
    void theRootModuleStaysInline() throws IOException {
        optedInRoot();
        dir(root, ".claude/rules");
        file(root, "CLAUDE.md");

        assertNull(pointer(contributing("_root_", "", "claude"), "claude"));
        assertNull(pointer(contributing("_root_", "mod", "claude"), "claude"));
        assertNull(pointer(contributing("other", "", "claude"), "claude"));
    }

    @Test
    @DisplayName("a module whose directory is gone gets no pointer")
    void aMissingModuleDirectoryGetsNoPointer() throws IOException {
        optedInRoot();

        assertNull(pointer(contributing("gone", "gone", "claude"), "claude"));
    }

    @Test
    @DisplayName("a nested module path is named with forward slashes, also when it was given with backslashes")
    void nestedModulePathsUseForwardSlashes() throws IOException {
        optedInRoot();
        file(module("parent/child"), "CLAUDE.md");
        String expected = "Guardrails for module `parent/child` are maintained in that module's own files"
            + ", in `parent/child/CLAUDE.md`" + TAIL;

        assertEquals(expected, pointer(contributing("child", "parent/child", "claude"), "claude"));
        assertEquals(expected, pointer(contributing("child", "parent\\child", "claude"), "claude"));
    }

    @Test
    @DisplayName("a directory named CLAUDE.md is no aggregate opt-in, and a file named rules is no rules directory")
    void theOptInIsTheRightKindOfPath() throws IOException {
        optedInRoot();
        Path mod = module("mod");
        dir(mod, "CLAUDE.md");
        file(mod, ".claude/rules");

        assertNull(pointer(contributing("mod", "mod", "claude"), "claude"));
    }

    @Test
    @DisplayName("without the root's opt-in nothing is flagged and no pointer is made")
    void withoutTheRootIndexFileNothingHappens() throws IOException {
        dir(module("mod"), ".claude/rules");
        ModuleSidecar s = contributing("mod", "mod", "claude");
        ModuleSidecar.applyRootIndexModeTo(root, List.of(s));

        assertNull(s.indexPointer("claude"));
        assertFalse(ModuleSidecar.isRootIndexMode(List.of(s)));
    }

    @Test
    @DisplayName("with the opt-in every sidecar is flagged, including one that gets no pointer")
    void theOptInFlagsEverySidecar() throws IOException {
        optedInRoot();
        ModuleSidecar rootModule = contributing("_root_", "", "claude");

        ModuleSidecar.applyRootIndexModeTo(root, List.of(rootModule));

        assertTrue(ModuleSidecar.isRootIndexMode(List.of(rootModule)));
        assertNull(rootModule.indexPointer("claude"));
        assertFalse(ModuleSidecar.isRootIndexMode(List.of(contributing("mod", "mod", "claude"))));
    }

    @Test
    @DisplayName("two modules each get the pointer for their own path and their own files")
    void twoModulesEachGetTheirOwn() throws IOException {
        optedInRoot();
        dir(module("a"), ".claude/rules");
        file(module("b"), "CLAUDE.md");
        ModuleSidecar a = contributing("a", "a", "claude");
        ModuleSidecar b = contributing("b", "b", "claude");

        ModuleSidecar.applyRootIndexModeTo(root, List.of(a, b));

        assertEquals("Guardrails for module `a` are maintained in that module's own files"
            + ", in the scoped rules under `a/.claude/rules/`" + LOADED + TAIL, a.indexPointer("claude"));
        assertEquals("Guardrails for module `b` are maintained in that module's own files"
            + ", in `b/CLAUDE.md`" + TAIL, b.indexPointer("claude"));
    }
}
