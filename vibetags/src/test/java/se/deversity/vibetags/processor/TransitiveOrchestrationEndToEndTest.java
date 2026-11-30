package se.deversity.vibetags.processor;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What the processor says when it publishes this build's package guardrails for consumers, and
 * what it logs when the advisory cap drops inherited rules. {@code TransitiveOptionDiagnosticsTest}
 * holds the options and the inherited note; these are the two ends it leaves: the published note
 * (with an origin from {@code .vibetags-manifest}, from the option, or none) and the cap's log
 * events, which docs/LOGGING.md makes a contract.
 */
@Tag("e2e")
class TransitiveOrchestrationEndToEndTest {

    private static final String PACKAGE_INFO = """
        @AIContext(focus = "the wire format is frozen for v1 clients")
        package com.acme.api;

        import se.deversity.vibetags.annotations.AIContext;
        """;

    private static final String LEDGER = """
        package com.example;

        import se.deversity.vibetags.annotations.AILocked;

        @AILocked(reason = "settlement maths is regulator-audited")
        public class Ledger {
        }
        """;

    @TempDir
    Path root;

    @AfterEach
    void tearDown() {
        VibeTagsLogger.shutdown();
    }

    @Test
    void thePublishedNoteNamesThePackagesAndTheOriginFromTheMarkerFile() throws IOException {
        Files.writeString(root.resolve(".vibetags-manifest"), "# coordinates\ncom.acme:api:1.0\n", StandardCharsets.UTF_8);

        List<String> notes = publishedNotes(library().compileReturningDiagnostics());

        assertEquals(List.of("VibeTags: published 1 dependency manifest(s) for com.acme.api as com.acme:api:1.0"), notes);
    }

    @Test
    void theOriginOptionWinsOverTheMarkerFile() throws IOException {
        Files.writeString(root.resolve(".vibetags-manifest"), "com.acme:api:1.0\n", StandardCharsets.UTF_8);

        List<String> notes = publishedNotes(library().compileReturningDiagnostics("-Avibetags.manifest.origin= com.acme:api:2.0 "));

        assertEquals(List.of("VibeTags: published 1 dependency manifest(s) for com.acme.api as com.acme:api:2.0"), notes);
    }

    @Test
    void aMarkerFileWithNoCoordinateSaysTheRulesGoUnattributed() throws IOException {
        Files.writeString(root.resolve(".vibetags-manifest"), "", StandardCharsets.UTF_8);

        List<String> notes = publishedNotes(library().compileReturningDiagnostics());

        assertEquals(List.of("VibeTags: published 1 dependency manifest(s) for com.acme.api"
            + " (no origin coordinate set; consumers will see the rules unattributed)"), notes);
    }

    @Test
    void nothingIsPublishedWithoutTheMarkerFile() throws IOException {
        assertEquals(List.of(), publishedNotes(library().compileReturningDiagnostics()));
    }

    @Test
    void theAdvisoryCapIsLoggedWithWhatItDropped() throws IOException {
        Files.createFile(root.resolve(".vibetags-transitive"));
        Files.createFile(root.resolve("CLAUDE.md"));
        Path manifests = Files.createDirectories(root.resolve("manifests"));
        Files.writeString(manifests.resolve("com.acme.api.json"), """
            {"manifestVersion": 1, "origin": "com.acme:api:1.0", "package": "com.acme.api",
             "rules": [
               {"annotation": "@AISecure", "members": {"aspect": "keys never leave the HSM"}},
               {"annotation": "@AIContext", "members": {"focus": "the wire format"}},
               {"annotation": "@AIPerformance", "members": {"constraint": "no allocation per call"}},
               {"annotation": "@AIThreadSafe", "members": {"strategy": "immutable"}}
             ]}""", StandardCharsets.UTF_8);
        ProcessorTestHarness h = new ProcessorTestHarness(root, false);
        h.writeSourceFile("src/main/java/com/example/Ledger.java", LEDGER);

        h.compileReturningDiagnostics("-Avibetags.manifest.dir=" + manifests.toAbsolutePath(),
            "-Avibetags.manifest.max=1", "-Avibetags.log.level=DEBUG");
        VibeTagsLogger.shutdown();
        String log = Files.readString(root.resolve("vibetags.log"), StandardCharsets.UTF_8);

        assertTrue(log.contains("transitive.skip reason=advisory-cap cap=1 dropped=2"), log);
        assertTrue(log.contains("Transitive guardrails: 2 kept, 2 dropped, "), log);
    }

    @Test
    void anUncappedInheritanceLogsNoSkip() throws IOException {
        Files.createFile(root.resolve(".vibetags-transitive"));
        Files.createFile(root.resolve("CLAUDE.md"));
        Path manifests = Files.createDirectories(root.resolve("manifests"));
        Files.writeString(manifests.resolve("com.acme.api.json"), """
            {"manifestVersion": 1, "origin": "com.acme:api:1.0", "package": "com.acme.api",
             "rules": [{"annotation": "@AIContext", "members": {"focus": "the wire format"}}]}""",
            StandardCharsets.UTF_8);
        ProcessorTestHarness h = new ProcessorTestHarness(root, false);
        h.writeSourceFile("src/main/java/com/example/Ledger.java", LEDGER);

        h.compileReturningDiagnostics("-Avibetags.manifest.dir=" + manifests.toAbsolutePath(), "-Avibetags.log.level=DEBUG");
        VibeTagsLogger.shutdown();
        String log = Files.readString(root.resolve("vibetags.log"), StandardCharsets.UTF_8);

        assertTrue(log.contains("Transitive guardrails: 1 kept, 0 dropped, "), log);
        assertTrue(!log.contains("transitive.skip"), log);
    }

    @Test
    void aRelativeManifestDirectoryIsReadFromTheVibeTagsRoot() throws IOException {
        // Relative to -Avibetags.root, where the opt-in files are, not to the JVM's working
        // directory, which in a reactor build is wherever the build tool was started.
        Files.createFile(root.resolve(".vibetags-transitive"));
        Files.createFile(root.resolve("CLAUDE.md"));
        Path manifests = Files.createDirectories(root.resolve("deps/manifests"));
        Files.writeString(manifests.resolve("com.acme.api.json"), """
            {"manifestVersion": 1, "origin": "com.acme:api:1.0", "package": "com.acme.api",
             "rules": [{"annotation": "@AIContext", "members": {"focus": "the wire format"}}]}""",
            StandardCharsets.UTF_8);
        ProcessorTestHarness h = new ProcessorTestHarness(root, false);
        h.writeSourceFile("src/main/java/com/example/Ledger.java", LEDGER);

        List<String> inherited = h.compileReturningDiagnostics("-Avibetags.manifest.dir=deps/manifests").stream()
            .filter(d -> d.getKind() == Diagnostic.Kind.NOTE)
            .map(d -> d.getMessage(null))
            .filter(m -> m.contains("inherited"))
            .toList();

        assertEquals(1, inherited.size(), "the relative directory was found: " + inherited);
        assertTrue(inherited.get(0).startsWith("VibeTags: inherited 1 guardrail(s) from dependencies"), inherited.get(0));
    }

    private ProcessorTestHarness library() throws IOException {
        Files.createFile(root.resolve("CLAUDE.md"));
        ProcessorTestHarness h = new ProcessorTestHarness(root, false);
        h.writeSourceFile("src/main/java/com/acme/api/package-info.java", PACKAGE_INFO);
        return h;
    }

    private static List<String> publishedNotes(List<Diagnostic<? extends JavaFileObject>> diagnostics) {
        return diagnostics.stream()
            .filter(d -> d.getKind() == Diagnostic.Kind.NOTE)
            .map(d -> d.getMessage(null))
            .filter(m -> m.contains("published"))
            .toList();
    }
}
