package se.deversity.vibetags.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What {@code vibetags init} prints, line for line, and the exit code beside it. {@link
 * InitCommandTest} covers which files it creates and refuses; this class pins the report, including
 * a request that creates one key, finds another active and refuses a third.
 */
class InitCommandOutputTest {

    private static final List<String> NEXT_STEPS = List.of("",
        "Now compile (mvn compile / gradle build) and the processor fills them in.",
        "Processor not wired into the build yet? `vibetags doctor` will tell you.");

    @TempDir
    Path dir;

    private final ByteArrayOutputStream stdout = new ByteArrayOutputStream();
    private final ByteArrayOutputStream stderr = new ByteArrayOutputStream();

    private int init(String... args) {
        stdout.reset();
        stderr.reset();
        return new InitCommand(new PrintStream(stdout, true, StandardCharsets.UTF_8),
            new PrintStream(stderr, true, StandardCharsets.UTF_8), dir).run(List.of(args));
    }

    private static List<String> lines(ByteArrayOutputStream stream) {
        return stream.toString(StandardCharsets.UTF_8).lines().map(l -> l.replace('\\', '/')).toList();
    }

    private static List<String> join(List<String> first, List<String> second) {
        return java.util.stream.Stream.concat(first.stream(), second.stream()).toList();
    }

    @Test
    void createdKeysAreListedInTheOrderAsked() {
        assertEquals(0, init("--platforms", " cursor , claude,claude_granular"));
        assertEquals(join(List.of(
            "created:        cursor (.cursorrules)",
            "created:        claude (CLAUDE.md)",
            "created:        claude_granular (.claude/rules)"), NEXT_STEPS), lines(stdout));
        assertEquals(List.of(), lines(stderr));
    }

    @Test
    void createdThenActive_withEachRefusalOnStderr() throws Exception {
        Files.writeString(dir.resolve("CLAUDE.md"), "mine\n");
        Files.writeString(dir.resolve(".clinerules"), "left over\n");

        assertEquals(1, init("--platforms", "claude,cline_granular,cursor"));
        assertEquals(join(List.of(
            "created:        cursor (.cursorrules)",
            "already active: claude (CLAUDE.md)"), NEXT_STEPS), lines(stdout));
        assertEquals(List.of("error: refusing cline_granular — .clinerules already exists as a file, but "
            + "cline_granular writes a directory; nothing was changed"), lines(stderr));
        assertEquals("left over\n", Files.readString(dir.resolve(".clinerules")));
    }

    @Test
    void aDirectoryWhereAFileIsWrittenIsRefusedToo() throws Exception {
        Files.createDirectories(dir.resolve("CLAUDE.md"));

        assertEquals(1, init("--platforms", "claude"));
        assertEquals(List.of(), lines(stdout));
        assertEquals(List.of("error: refusing claude — CLAUDE.md already exists as a directory, but claude writes a "
            + "file; nothing was changed"), lines(stderr));
    }

    @Test
    void nothingNewPrintsNoNextSteps() throws Exception {
        Files.writeString(dir.resolve("CLAUDE.md"), "");

        assertEquals(0, init("--platforms", "claude"));
        assertEquals(List.of("already active: claude (CLAUDE.md)"), lines(stdout));
    }

    @Test
    void aDeprecatedKeyIsCreatedWithAWarning() {
        assertEquals(0, init("--platforms", "llms_full"));
        assertEquals(join(List.of("created:        llms_full (llms-full.txt)"), NEXT_STEPS), lines(stdout));
        assertEquals(List.of("warning: llms_full is deprecated: VibeTags stops writing llms-full.txt in the next "
            + "major version, use llms.txt; see docs/PLATFORMS.md"), lines(stderr));
        assertTrue(Files.isRegularFile(dir.resolve("llms-full.txt")));
    }

    @Test
    void oneUnknownKeyStopsTheWholeRequest() {
        assertEquals(2, init("--platforms", "claude,nope,nada"));
        assertEquals(List.of(), lines(stdout));
        assertEquals(List.of("error: unknown platform key(s): nope, nada",
            "valid keys come from `vibetags init --list`"), lines(stderr));
        assertFalse(Files.exists(dir.resolve("CLAUDE.md")));
    }

    @Test
    void withoutPlatformsItListsThemAndSaysWhatToType() {
        for (String[] args : new String[][]{{}, {"--platforms"}, {"--platforms", ","}}) {
            assertEquals(2, init(args));
            List<String> out = lines(stdout);
            assertEquals(List.of("Nothing created. Pick platforms first:", "",
                "Opt-in platform keys (file presence = opt-in):"), out.subList(0, 3));
            assertEquals(List.of("", "then: vibetags init --platforms <key,key,...>"),
                out.subList(out.size() - 2, out.size()));
            assertEquals(List.of(), lines(stderr));
        }
    }

    @Test
    void listIsSortedAndMarksActiveAndDeprecatedKeys() throws Exception {
        Files.writeString(dir.resolve("llms-full.txt"), "");

        assertEquals(0, init("--list", "--platforms", "claude"));   // --list wins: nothing is created
        assertFalse(Files.exists(dir.resolve("CLAUDE.md")));
        List<String> out = lines(stdout);
        assertEquals("Opt-in platform keys (file presence = opt-in):", out.get(0));
        assertTrue(out.contains("  claude -> CLAUDE.md"), out.toString());
        assertTrue(out.contains("  llms_full -> llms-full.txt  [active]  [deprecated, use llms.txt]"), out.toString());
        List<String> keys = out.subList(1, out.size()).stream().map(l -> l.substring(2, l.indexOf(" -> "))).toList();
        assertEquals(keys.stream().sorted().toList(), keys);
    }

    @Test
    void whatItDoesNotUnderstandIsNamedAndNothingRuns() {
        assertEquals(2, init("--platform", "claude"));
        assertEquals(List.of("error: init does not understand: --platform claude"), lines(stderr));
        assertEquals(2, init("--list", "--platforms", "claude", "extra", "--list"));
        assertEquals(List.of("error: init does not understand: extra --list"), lines(stderr));
        assertEquals(List.of(), lines(stdout));
    }

    @Test
    void aKeyThatCannotBeWrittenIsRefusedAndTheRestIsReported() throws Exception {
        Files.writeString(dir.resolve(".github"), "a file where a directory goes");

        assertEquals(1, init("--platforms", "claude,copilot,cursor"));
        assertEquals(join(List.of(
            "created:        claude (CLAUDE.md)",
            "created:        cursor (.cursorrules)"), NEXT_STEPS), lines(stdout));
        assertEquals(1, lines(stderr).size(), stderr::toString);
        assertTrue(lines(stderr).get(0).startsWith("error: could not create .github/copilot-instructions.md: "),
            stderr::toString);
    }
}
