package se.deversity.vibetags.processor;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.TypeElement;
import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * When a compilation's source digest is recorded as one the next build may be skipped on, and when
 * a recorded digest stops vouching (#834, #856).
 *
 * <p>{@code SourceDigestEarlyExitEndToEndTest} holds what the digest covers. These are the rules
 * around it that it leaves open: a compilation with a second round of sources is not recorded, a
 * skip that another processor's sources then contradict is undone and forgotten, a record whose
 * diagnostics cannot be read back is not used, and a build that failed is not recorded. Each is a
 * way a rebuild could be skipped while the files or the warnings it would have produced differ.
 */
@Tag("e2e")
class SourceDigestRecordEndToEndTest {

    private static final String EARLY_EXIT = "(source digest ";
    private static final String APPEARED = "another processor generated sources after the first round was skipped";

    private static final String LEDGER = """
        package com.example;

        import se.deversity.vibetags.annotations.AILocked;

        @AILocked(reason = "ledger maths is audited")
        public class Ledger {
        }
        """;

    /** Warns twice: an {@code @AIPure} method and an {@code @AIContext} with nothing in it. */
    private static final String WARNS = """
        package com.example;

        import se.deversity.vibetags.annotations.AIContext;
        import se.deversity.vibetags.annotations.AILocked;
        import se.deversity.vibetags.annotations.AIPure;

        @AILocked(reason = "ledger maths is audited")
        @AIContext
        public class Ledger {
            @AIPure
            public void tick() {
            }
        }
        """;

    @TempDir
    Path root;

    @AfterEach
    void releaseLogHandle() {
        VibeTagsLogger.shutdown();
    }

    @Test
    void aCompilationWithASecondRoundOfSourcesIsNotRecorded() throws IOException {
        // The digest is of the first round's sources. A round after it brought sources the digest
        // never saw, so the build cannot vouch for a rebuild that would skip them.
        ProcessorTestHarness h = project(LEDGER);
        h.compileAlongsideReturningDiagnostics(new GeneratingPeer());

        String second = notes(h.compileAlongsideReturningDiagnostics(new GeneratingPeer()));

        assertFalse(second.contains(EARLY_EXIT), "nothing was recorded, so the rebuild walks:\n" + second);
        assertFalse(second.contains(APPEARED),
            "and it never skips its first round only to find the generated sources after it:\n" + second);
    }

    @Test
    void sourcesThatAppearAfterASkippedRoundEndTheSkipAndTheRecord() throws IOException {
        ProcessorTestHarness h = project(LEDGER);
        h.compileReturningDiagnostics();
        String claude = read("CLAUDE.md");

        String withPeer = notes(h.compileAlongsideReturningDiagnostics(new GeneratingPeer()));
        String after = notes(h.compileReturningDiagnostics());
        String settled = notes(h.compileReturningDiagnostics());

        assertTrue(withPeer.contains(APPEARED), "the skip is said to no longer hold:\n" + withPeer);
        assertFalse(withPeer.contains(EARLY_EXIT), "and the build does not claim inputs unchanged:\n" + withPeer);
        assertEquals(claude, read("CLAUDE.md"), "the files are left as they were");
        assertFalse(after.contains(EARLY_EXIT), "the record was forgotten, so the next build walks:\n" + after);
        assertTrue(settled.contains(EARLY_EXIT), "which records again, and the one after is skipped:\n" + settled);
    }

    @Test
    void aRecordWhoseDiagnosticsCannotBeReadBackIsNotUsed() throws IOException {
        ProcessorTestHarness h = project(WARNS);
        List<String> first = vibeTagsWarnings(h.compileReturningDiagnostics());
        assertTrue(first.size() >= 2, "the fixture must warn, or this proves nothing: " + first);
        Path cache = root.resolve(".vibetags-cache");
        String recorded = Files.readString(cache, StandardCharsets.UTF_8);
        assertTrue(recorded.contains("# source-diagnostic: WARNING "), "the warnings are on record:\n" + recorded);
        Files.writeString(cache, recorded.replaceFirst("# source-diagnostic: WARNING ", "# source-diagnostic: BOGUS "),
            StandardCharsets.UTF_8);

        List<Diagnostic<? extends JavaFileObject>> second = h.compileReturningDiagnostics();

        assertFalse(notes(second).contains(EARLY_EXIT),
            "a build that cannot repeat every warning exactly must walk:\n" + notes(second));
        assertEquals(first, vibeTagsWarnings(second), "and warns for itself, as the first build did");
    }

    @Test
    void aBuildThatFailedIsNotRecorded() throws IOException {
        // @AIArchitecture's forbidden import is an ERROR: the build failed, and its rebuild must fail
        // the same way rather than be skipped past.
        ProcessorTestHarness h = project("""
            package com.example;

            import java.util.List;
            import se.deversity.vibetags.annotations.AIArchitecture;

            @AIArchitecture(cannotReference = "java.util")
            public class Ledger {
                List<String> entries;
            }
            """);
        List<Diagnostic<? extends JavaFileObject>> first = h.compileReturningDiagnostics();
        assertTrue(first.stream().anyMatch(d -> d.getKind() == Diagnostic.Kind.ERROR),
            "the fixture must fail the build, or this proves nothing:\n" + notes(first));

        List<Diagnostic<? extends JavaFileObject>> second = h.compileReturningDiagnostics();

        assertFalse(notes(second).contains(EARLY_EXIT), notes(second));
        assertTrue(second.stream().anyMatch(d -> d.getKind() == Diagnostic.Kind.ERROR),
            "the rebuild fails as the build did:\n" + notes(second));
    }

    /** Generates one plain type in its first round, as Immutables and MapStruct do. */
    @SupportedAnnotationTypes("*")
    static final class GeneratingPeer extends AbstractProcessor {
        private boolean generated;

        @Override
        public SourceVersion getSupportedSourceVersion() {
            return SourceVersion.latestSupported();
        }

        @Override
        public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
            if (generated || roundEnv.processingOver()) {
                return false;
            }
            generated = true;
            try (Writer out = processingEnv.getFiler().createSourceFile("com.example.gen.LedgerView").openWriter()) {
                out.write("package com.example.gen; public class LedgerView {}");
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            return false;
        }
    }

    private ProcessorTestHarness project(String ledger) throws IOException {
        Files.writeString(root.resolve("CLAUDE.md"), "", StandardCharsets.UTF_8);
        ProcessorTestHarness h = new ProcessorTestHarness(root, false);
        h.writeSourceFile("src/main/java/com/example/Ledger.java", ledger);
        return h;
    }

    private String read(String relative) throws IOException {
        return Files.readString(root.resolve(relative), StandardCharsets.UTF_8);
    }

    private static String notes(List<Diagnostic<? extends JavaFileObject>> diagnostics) {
        StringBuilder sb = new StringBuilder();
        for (Diagnostic<? extends JavaFileObject> d : diagnostics) {
            sb.append(d.getKind()).append(": ").append(d.getMessage(Locale.ROOT)).append('\n');
        }
        return sb.toString();
    }

    private static List<String> vibeTagsWarnings(List<Diagnostic<? extends JavaFileObject>> diagnostics) {
        return diagnostics.stream()
            .filter(d -> d.getKind() == Diagnostic.Kind.WARNING || d.getKind() == Diagnostic.Kind.MANDATORY_WARNING)
            .map(d -> (d.getSource() == null ? "-" : d.getSource().getName())
                + ":" + d.getLineNumber() + ":" + d.getColumnNumber() + " " + d.getMessage(Locale.ROOT))
            .toList();
    }
}
