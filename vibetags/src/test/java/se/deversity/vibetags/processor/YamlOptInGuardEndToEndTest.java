package se.deversity.vibetags.processor;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import javax.tools.Diagnostic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A YAML file the VibeTags block would break is left alone, and the build says so.
 *
 * <p>File presence is the opt-in, so a file somebody wrote by hand for the tool is opted in the day
 * VibeTags learns its path. Markdown takes an extra block without harm. These two do not:
 * {@code .coderabbit.yaml} with {@code version: 3}, where CodeRabbit "treats unknown keys as errors"
 * and drops the whole file for the review, and a GitLab Duo file with its own {@code instructions:},
 * where a second top-level key replaces the first.
 */
@Tag("e2e")
@DisplayName("A YAML file the generated block would break is not written")
class YamlOptInGuardEndToEndTest {

    private static final String CODERABBIT = ".coderabbit.yaml";
    private static final String GITLAB = ".gitlab/duo/mr-review-instructions.yaml";

    @AfterEach
    void tearDown() {
        VibeTagsLogger.shutdown();
    }

    private static List<String> compileWith(Path root, String file, String content, String... options)
            throws IOException {
        Path target = root.resolve(file);
        Files.createDirectories(target.getParent());
        Files.writeString(target, content, StandardCharsets.UTF_8);
        return compile(root, options);
    }

    private static List<String> compile(Path root, String... options) throws IOException {
        ProcessorTestHarness h = new ProcessorTestHarness(root, false);
        h.touchOptIn("CLAUDE.md");
        h.addSource("com.example.billing.Ledger", """
            package com.example.billing;
            import se.deversity.vibetags.annotations.AILocked;
            @AILocked(reason = "Posting order is a contract with the auditor")
            public class Ledger {}
            """);
        List<String> warnings = h.compileReturningDiagnostics(options).stream()
            .filter(d -> d.getKind() == Diagnostic.Kind.WARNING || d.getKind() == Diagnostic.Kind.MANDATORY_WARNING
                || d.getKind() == Diagnostic.Kind.ERROR)
            .map(d -> d.getMessage(null))
            .filter(m -> m.contains(CODERABBIT) || m.contains(GITLAB))
            .collect(Collectors.toList());
        VibeTagsLogger.shutdown();
        return warnings;
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "version: 3\nlanguage: en-US\n",
        "# team config\nversion:   3   # schema\nreviews:\n  behavior:\n    profile: chill\n",
        "\"version\": 3\n",
        "version: 3.0\r\nlanguage: en-US\r\n"})
    void aCodeRabbitV3FileIsLeftByteForByteAndWarnedAbout(String v3, @TempDir Path root) throws IOException {
        List<String> first = compileWith(root, CODERABBIT, v3);
        List<String> second = compile(root);

        assertEquals(v3, Files.readString(root.resolve(CODERABBIT), StandardCharsets.UTF_8));
        assertEquals(1, first.size(), "one warning, and no duplicate-key warning beside it: " + first);
        assertTrue(first.get(0).contains("version: 3") && first.get(0).contains("CLAUDE.md"),
            "says why, and that CodeRabbit reads the instruction files anyway: " + first);
        assertEquals(first, second, "a build that changed nothing says it again, or nobody sees it");
    }

    /** V2 is the default and {@code version: "3"} is an error CodeRabbit reports itself. */
    @ParameterizedTest
    @ValueSource(strings = {"", "language: en-US\n", "version: 2\n", "version: 30\n",
        "chat:\n  version: 3\n", "# version: 3\n"})
    void everyOtherCodeRabbitFileIsStillWritten(String content, @TempDir Path root) throws IOException {
        List<String> warnings = compileWith(root, CODERABBIT, content);

        String written = Files.readString(root.resolve(CODERABBIT), StandardCharsets.UTF_8);
        assertTrue(written.contains("path_instructions:"), written);
        assertTrue(written.startsWith(content), "invariant 2. Was:\n" + written);
        assertEquals(List.of(), warnings);
    }

    /** The user migrated after VibeTags wrote its block: the block is what now fails the file. */
    @Test
    void aBlockLeftInAFileMovedToV3IsPointedOut(@TempDir Path root) throws IOException {
        compileWith(root, CODERABBIT, "");
        String migrated = "version: 3\n" + Files.readString(root.resolve(CODERABBIT), StandardCharsets.UTF_8);

        List<String> warnings = compileWith(root, CODERABBIT, migrated);

        assertEquals(migrated, Files.readString(root.resolve(CODERABBIT), StandardCharsets.UTF_8));
        assertEquals(1, warnings.size(), warnings.toString());
        assertTrue(warnings.get(0).contains("Delete the VibeTags block"), warnings.toString());
    }

    @Test
    void aHandWrittenGitlabDuoFileIsLeftByteForByteAndWarnedAbout(@TempDir Path root) throws IOException {
        String own = "instructions:\n  - name: Ruby\n    instructions: |\n      Follow the style guide\n";

        List<String> warnings = compileWith(root, GITLAB, own);

        assertEquals(own, Files.readString(root.resolve(GITLAB), StandardCharsets.UTF_8));
        assertEquals(1, warnings.size(), warnings.toString());
        assertTrue(warnings.get(0).contains("instructions:"), warnings.toString());
    }

    /** The file VibeTags wrote itself has the key too, inside the markers, and must keep updating. */
    @Test
    void aGeneratedGitlabDuoFileKeepsBeingRegenerated(@TempDir Path root) throws IOException {
        compileWith(root, GITLAB, "# ours\n");
        Path file = root.resolve(GITLAB);
        String generated = Files.readString(file, StandardCharsets.UTF_8);
        assertTrue(generated.contains("Posting order is a contract with the auditor"), generated);

        List<String> warnings = compileWith(root, GITLAB,
            generated.replace("Posting order is a contract with the auditor", "stale"));

        assertEquals(generated, Files.readString(file, StandardCharsets.UTF_8));
        assertEquals(List.of(), warnings);
    }

    /**
     * The fix for the warning is an edit to this file and to no source, so a build that skipped work
     * because its sources had not changed would never write the block the user just made room for.
     */
    @ParameterizedTest
    @CsvSource({
        ".coderabbit.yaml, version: 3, version: 2",
        ".gitlab/duo/mr-review-instructions.yaml, instructions: [], # ours"})
    void fixingTheFileIsEnoughToGetItsBlock(String file, String blocked, String fixed, @TempDir Path root)
            throws IOException {
        ProcessorTestHarness h = new ProcessorTestHarness(root, false);
        h.touchOptIn("CLAUDE.md");
        h.touchOptIn(file);
        h.writeSourceFile("src/main/java/com/example/Ledger.java", "package com.example;\n"
            + "@se.deversity.vibetags.annotations.AILocked(reason = \"audited\")\npublic class Ledger {}\n");
        Files.writeString(root.resolve(file), blocked + "\n");
        h.compile();
        assertEquals(blocked + "\n", Files.readString(root.resolve(file)), "precondition: left alone");
        VibeTagsLogger.shutdown();

        Files.writeString(root.resolve(file), fixed + "\n");
        h.compile();

        assertTrue(Files.readString(root.resolve(file)).contains("audited"), Files.readString(root.resolve(file)));
    }

    /** VibeTags does not write it, but it is still a second tool's file beside AGENTS.md (invariant 4). */
    @Test
    void aGuardedFileStillKeepsAHandWrittenAgentsMdFromBeingManaged(@TempDir Path root) throws IOException {
        Files.writeString(root.resolve(CODERABBIT), "version: 3\n");
        Files.writeString(root.resolve("AGENTS.md"), "Read the wiki.\n");
        ProcessorTestHarness h = new ProcessorTestHarness(root, false);
        h.addSource("com.example.Ledger", "package com.example;\n"
            + "@se.deversity.vibetags.annotations.AILocked(reason = \"audited\")\npublic class Ledger {}\n");

        h.compile();

        assertEquals("Read the wiki.\n", Files.readString(root.resolve("AGENTS.md")));
    }

    @Test
    void checkModeDoesNotReportAGuardedFileAsDrift(@TempDir Path root) throws IOException {
        compileWith(root, CODERABBIT, "version: 3\n");

        List<String> findings = compile(root, "-Avibetags.check=true");

        assertEquals(1, findings.size(), "the V3 warning and no drift error: " + findings);
        assertTrue(findings.get(0).contains("version: 3"), findings.toString());
    }
}
