package se.deversity.vibetags.cli;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Argument handling in {@link Main}: exit code 2 is the documented usage error, and it has to
 * fire for every argument the CLI does not understand. Each case here was a silent success
 * before: a stray argument after {@code doctor} reported on the wrong directory, a misspelt
 * flag after {@code init} was ignored, and a missing {@code --dir} target surfaced as a
 * symlink warning.
 */
class MainTest {

    @TempDir
    Path dir;

    private final ByteArrayOutputStream stdout = new ByteArrayOutputStream();
    private final ByteArrayOutputStream stderr = new ByteArrayOutputStream();

    private int run(String... args) {
        return Main.run(args, new PrintStream(stdout, true, StandardCharsets.UTF_8),
            new PrintStream(stderr, true, StandardCharsets.UTF_8), dir);
    }

    private String err() {
        return stderr.toString(StandardCharsets.UTF_8);
    }

    @Test
    void doctorRejectsAStrayArgumentInsteadOfReportingOnTheWrongDirectory() {
        assertEquals(2, run("doctor", "/some/other/project"));
        assertTrue(err().contains("doctor takes no arguments"), err());
        assertTrue(err().contains("--dir"), "the error names the option the user wanted: " + err());
        assertTrue(stdout.toString(StandardCharsets.UTF_8).isEmpty(), "no report was produced");
    }

    @Test
    void doctorClasspathNeedsAValue() {
        assertEquals(2, run("doctor", "--classpath"));
        assertTrue(err().contains("--classpath needs"), err());
        assertTrue(stdout.toString(StandardCharsets.UTF_8).isEmpty(), "no report was produced");
    }

    @Test
    void initRejectsAFlagItDoesNotUnderstand() throws Exception {
        assertEquals(2, run("init", "--platforms", "claude", "--bogus"));
        assertTrue(err().contains("--bogus"), err());
        try (Stream<Path> created = Files.list(dir)) {
            assertEquals(0, created.count(), "nothing is created on a usage error");
        }
    }

    @Test
    void initStillAcceptsItsOwnFlags() {
        assertEquals(0, run("init", "--list"));
        assertEquals(0, run("init", "--platforms", "claude"));
    }

    /**
     * {@code vibetags doctor --help} is how most people ask a command what it takes. It was read
     * as a stray argument and failed with exit 2, so the question got an error instead of usage.
     */
    @Test
    void helpAfterACommandPrintsUsageAndSucceeds() throws Exception {
        for (String command : new String[] {"doctor", "init"}) {
            for (String flag : new String[] {"--help", "-h"}) {
                stdout.reset();
                stderr.reset();
                assertEquals(0, run(command, flag), command + " " + flag + ": " + err());
                assertTrue(stdout.toString(StandardCharsets.UTF_8).contains("Usage:"),
                    command + " " + flag + " prints usage: " + stdout);
                assertTrue(err().isEmpty(), command + " " + flag + ": " + err());
            }
        }
        try (Stream<Path> created = Files.list(dir)) {
            assertEquals(0, created.count(), "asking for help creates nothing");
        }
    }

    @Test
    void dirMustBeAnExistingDirectory() {
        Path missing = dir.resolve("does-not-exist");
        assertEquals(2, run("doctor", "--dir", missing.toString()));
        assertTrue(err().contains("not a directory"), err());
        assertTrue(err().contains(missing.getFileName().toString()), err());
    }

    @Test
    void consoleStreamsWriteUtf8RegardlessOfPlatformCharset() {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        Main.utf8(raw).print("—");
        assertArrayEquals(new byte[] {(byte) 0xE2, (byte) 0x80, (byte) 0x94}, raw.toByteArray(),
            "an em-dash must leave as three UTF-8 bytes, not one Cp1252 byte");
    }

    private String stdout() {
        return stdout.toString(StandardCharsets.UTF_8);
    }

    @Test
    void dirNeedsAUsablePath() {
        assertEquals(2, run("doctor", "--dir"));
        assertEquals("error: --dir needs a path", err().strip());
        stderr.reset();
        assertEquals(2, run("--dir", "a\0b", "doctor"));
        assertTrue(err().startsWith("error: --dir is not a valid path: "), err());
        assertEquals("", stdout(), "no report was produced");
    }

    @Test
    void dirIsTakenFromAnywhereOnTheLine() throws Exception {
        Path other = Files.createDirectories(dir.resolve("other"));
        assertEquals(0, run("init", "--dir", other.toString(), "--platforms", "claude"), err());
        assertEquals(0, run("--dir", other.toString(), "init", "--platforms", "cursor"), err());
        assertTrue(Files.exists(other.resolve("CLAUDE.md")) && Files.exists(other.resolve(".cursorrules")));
    }

    @Test
    void noCommandAndAnUnknownOnePrintUsageAndFail() {
        assertEquals(2, run());
        assertTrue(stdout().contains("Usage:"), stdout());
        assertEquals("", err());
        stdout.reset();
        assertEquals(2, run("doktor"));
        assertTrue(err().startsWith("error: unknown command 'doktor'") && err().contains("Usage:"), err());
        assertEquals("", stdout());
    }

    @Test
    void versionIsPrintedByEitherSpelling() {
        assertEquals(0, run("--version"));
        assertEquals(0, run("version"));
        assertEquals(2, stdout().lines().filter(l -> l.startsWith("vibetags-cli ")).count(), stdout());
    }

    @Test
    void doctorClasspathTakesSeparatedEntriesAndRejectsAnInvalidOne() {
        assertEquals(2, run("doctor", "--classpath", "a\0b"));
        assertTrue(err().startsWith("error: --classpath entry is not a valid path: "), err());
        stderr.reset();
        // Blank entries are skipped, so this is an empty classpath and an ordinary report.
        assertEquals(1, run("doctor", "--classpath", java.io.File.pathSeparator + " "), err());
        assertTrue(stdout().contains("result: "), stdout());
        assertEquals("", err());
    }

    @Test
    void contextIsAddedAfterTheReportAndLeavesTheExitCode() {
        assertEquals(1, run("doctor", "--context"));
        assertTrue(stdout().indexOf("context weight") > stdout().indexOf("result: "), stdout());
    }

    @Test
    void aFailedWriteIsAnErrorLineNotAStackTrace() throws Exception {
        Files.writeString(dir.resolve(".github"), "a file where a directory goes");
        assertEquals(1, run("init", "--platforms", "copilot"));
        assertTrue(err().startsWith("error: could not create "), err());
    }
}
