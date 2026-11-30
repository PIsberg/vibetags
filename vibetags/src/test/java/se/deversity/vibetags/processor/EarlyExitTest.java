package se.deversity.vibetags.processor;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import se.deversity.vibetags.processor.internal.ModuleSidecar;
import se.deversity.vibetags.processor.internal.ReplayableDiagnostic;
import se.deversity.vibetags.processor.internal.WriteCache;

import javax.tools.Diagnostic;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link EarlyExit} on a real {@code .vibetags-cache}: when a round is skipped, and when a
 * completed generation is recorded as one the next build may be skipped on.
 *
 * <p>The end-to-end suites reach these rules through javac, where some of them cannot be told
 * apart: a build whose validation erred never reaches the record at all. Here each of the six
 * conditions of the record is turned off alone, and the skip is asked of a record that differs
 * from a matching one in exactly one way.
 */
@DisplayName("The early exit's skip and record")
class EarlyExitTest {

    private static final String DIGEST = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    private static final String MODULE = "core";

    @TempDir
    Path root;

    private Path cacheFile;

    @BeforeEach
    void cacheFile() {
        cacheFile = root.resolve(WriteCache.DEFAULT_FILE_NAME);
    }

    @Nested
    @DisplayName("The record a completed generation leaves")
    class Record {

        @Test
        void aOneRoundBuildThatPrintedNothingIsRecorded() {
            EarlyExit exit = oneRound(DIGEST);

            exit.record(0, 0);

            assertEquals(DIGEST, recordedDigest());
            assertEquals(List.of(), recordedDiagnostics());
        }

        @Test
        void warningsMandatoryWarningsAndNotesAreRecordedInOrderAndNothingElse() {
            EarlyExit exit = oneRound(DIGEST);
            exit.witness(Diagnostic.Kind.WARNING, "first", null, null);
            exit.witness(Diagnostic.Kind.OTHER, "not validation's", null, null);
            exit.witness(Diagnostic.Kind.NOTE, "second", null, null);
            exit.witness(Diagnostic.Kind.MANDATORY_WARNING, "third", null, null);

            exit.record(0, 0);

            assertEquals(DIGEST, recordedDigest());
            assertEquals(List.of(
                    encoded(Diagnostic.Kind.WARNING, "first"),
                    encoded(Diagnostic.Kind.NOTE, "second"),
                    encoded(Diagnostic.Kind.MANDATORY_WARNING, "third")),
                recordedDiagnostics());
        }

        @Test
        void aBuildThatErredIsNotRecorded() {
            EarlyExit exit = oneRound(DIGEST);
            exit.witness(Diagnostic.Kind.ERROR, "broken", null, null);

            exit.record(0, 0);

            assertNull(recordedDigest());
            assertEquals(List.of(), recordedDiagnostics());
        }

        @Test
        void aBuildWithASecondRoundOfSourcesIsNotRecorded() {
            EarlyExit exit = oneRound(DIGEST);
            exit.skipRound(true, true, () -> DIGEST, recorded -> { });

            exit.record(0, 0);

            assertEquals(2, exit.roundsWithSources());
            assertNull(recordedDigest());
        }

        @Test
        void aBuildWhoseScannerWarnedIsNotRecorded() {
            oneRound(DIGEST).record(1, 0);

            assertNull(recordedDigest());
        }

        @Test
        void aBuildThatReadAValueFromOutsideItsRoundIsNotRecorded() {
            oneRound(DIGEST).record(0, 1);

            assertNull(recordedDigest());
        }

        @Test
        void aRoundThatCouldNotBeDigestedIsNotRecorded() {
            oneRound(null).record(0, 0);

            assertNull(recordedDigest());
        }

        @Test
        void aRoundTheExitWasNotAllowedForIsNotRecorded() {
            EarlyExit exit = exit();
            exit.skipRound(true, false, () -> DIGEST, recorded -> { });

            exit.record(0, 0);

            assertNull(recordedDigest());
        }

        @Test
        void exactlyTheCapOfDiagnosticsIsRecordedAndOneMoreIsNot() {
            EarlyExit atCap = oneRound(DIGEST);
            for (int i = 0; i < EarlyExit.MAX_REPLAYED_DIAGNOSTICS; i++) {
                atCap.witness(Diagnostic.Kind.WARNING, "w" + i, null, null);
            }
            atCap.record(0, 0);
            assertEquals(DIGEST, recordedDigest(), "the cap itself is still replayable");
            assertEquals(EarlyExit.MAX_REPLAYED_DIAGNOSTICS, recordedDiagnostics().size());

            EarlyExit overCap = oneRound(DIGEST);
            for (int i = 0; i <= EarlyExit.MAX_REPLAYED_DIAGNOSTICS; i++) {
                overCap.witness(Diagnostic.Kind.WARNING, "w" + i, null, null);
            }
            overCap.record(0, 0);
            assertNull(recordedDigest(), "past the cap the next build walks");
            assertEquals(List.of(), recordedDiagnostics(), "and no diagnostics are kept for it");
        }

        @Test
        void anUnrecordedBuildClearsTheRecordItFound() {
            onRecord(DIGEST, List.of(encoded(Diagnostic.Kind.WARNING, "old")));

            // The sources changed, so the round walked; its scanner then warned.
            oneRound(DIGEST.replace('0', 'f')).record(1, 0);

            assertNull(recordedDigest());
            assertEquals(List.of(), recordedDiagnostics());
        }

        @Test
        void theRecordIsKeptUnderTheModuleAskedForWhenItIsWritten() {
            String[] module = {"early"};
            EarlyExit exit = new EarlyExit(new WriteCache(cacheFile), root, () -> module[0]);
            exit.skipRound(true, true, () -> DIGEST, recorded -> { });
            module[0] = MODULE;

            exit.record(0, 0);

            assertEquals(DIGEST, recordedDigest(), "the module resolved after the first round decides");
        }

        @Test
        void forgetClearsTheRecord() {
            onRecord(DIGEST, List.of());

            exit().forget();

            assertNull(recordedDigest());
        }

        @Test
        void withoutACacheNothingIsRecordedOrSkippedAndNothingThrows() {
            EarlyExit exit = new EarlyExit(null, root, () -> MODULE);

            assertFalse(exit.skipRound(true, true, () -> DIGEST, recorded -> { }));
            exit.record(0, 0);
            exit.forget();

            assertFalse(Files.exists(cacheFile));
        }
    }

    @Nested
    @DisplayName("The skip")
    class Skip {

        @Test
        void aMatchingRecordSkipsTheRoundAndReplaysItsDiagnostics() {
            onRecord(DIGEST, List.of(encoded(Diagnostic.Kind.WARNING, "kept"), encoded(Diagnostic.Kind.NOTE, "noted")));
            List<ReplayableDiagnostic> replayed = new ArrayList<>();

            boolean skipped = exit().skipRound(true, true, () -> DIGEST, replayed::addAll);

            assertTrue(skipped);
            assertEquals(List.of(encoded(Diagnostic.Kind.WARNING, "kept"), encoded(Diagnostic.Kind.NOTE, "noted")),
                replayed.stream().map(ReplayableDiagnostic::encode).toList());
        }

        @Test
        void theAnswerHoldsForTheRestOfTheCompilation() {
            onRecord(DIGEST, List.of());
            EarlyExit exit = exit();
            exit.skipRound(true, true, () -> DIGEST, recorded -> { });

            assertTrue(exit.skipRound(false, true, () -> DIGEST, recorded -> { }), "a round with no sources");
            assertTrue(exit.unchanged());
            assertFalse(exit.appearedAfterSkip());
        }

        @Test
        void sourcesInALaterRoundAreSaidToHaveAppearedAfterTheSkip() {
            onRecord(DIGEST, List.of());
            EarlyExit exit = exit();
            exit.skipRound(true, true, () -> DIGEST, recorded -> { });

            assertTrue(exit.skipRound(true, true, () -> DIGEST, recorded -> { }),
                "the round is still skipped: there is no model to add its sources to");
            assertTrue(exit.appearedAfterSkip());
            assertEquals(2, exit.roundsWithSources());
        }

        @Test
        void aRoundWithoutSourcesDecidesNothing() {
            onRecord(DIGEST, List.of());
            EarlyExit exit = exit();
            AtomicInteger asked = new AtomicInteger();

            assertFalse(exit.skipRound(false, true, () -> {
                asked.incrementAndGet();
                return DIGEST;
            }, recorded -> { }));

            assertEquals(0, asked.get(), "no digest is taken");
            assertEquals(0, exit.roundsWithSources());
            assertTrue(exit.skipRound(true, true, () -> DIGEST, recorded -> { }),
                "the first round that has sources still decides");
        }

        @Test
        void onlyTheFirstRoundWithSourcesTakesADigest() {
            EarlyExit exit = exit();
            AtomicInteger asked = new AtomicInteger();

            exit.skipRound(true, true, () -> {
                asked.incrementAndGet();
                return DIGEST;
            }, recorded -> { });
            onRecord(DIGEST, List.of());
            boolean second = exit.skipRound(true, true, () -> {
                asked.incrementAndGet();
                return DIGEST;
            }, recorded -> { });

            assertEquals(1, asked.get());
            assertFalse(second, "a later round never turns a walk into a skip");
        }

        @Test
        void aCompilationTheExitIsNotAllowedForTakesNoDigest() {
            onRecord(DIGEST, List.of());
            AtomicInteger asked = new AtomicInteger();

            assertFalse(exit().skipRound(true, false, () -> {
                asked.incrementAndGet();
                return DIGEST;
            }, recorded -> { }));
            assertEquals(0, asked.get());
        }

        @Test
        void aRoundThatCannotBeDigestedWalks() {
            onRecord(DIGEST, List.of());

            assertFalse(exit().skipRound(true, true, () -> null, recorded -> { }));
        }

        @Test
        void aDifferentDigestWalks() {
            onRecord(DIGEST, List.of());

            assertFalse(exit().skipRound(true, true, () -> DIGEST.replace('0', 'f'), recorded -> { }));
        }

        @Test
        void noRecordWalks() {
            assertFalse(exit().skipRound(true, true, () -> DIGEST, recorded -> { }));
        }

        @Test
        void anotherModulesRecordDoesNotVouch() {
            onRecord(DIGEST, List.of());

            assertFalse(new EarlyExit(new WriteCache(cacheFile), root, () -> "other")
                .skipRound(true, true, () -> DIGEST, recorded -> { }));
        }

        @Test
        void aDiagnosticThatCannotBeReadBackWalksAndReplaysNothing() {
            onRecord(DIGEST, List.of(encoded(Diagnostic.Kind.WARNING, "fine"), "BOGUS line"));
            List<ReplayableDiagnostic> replayed = new ArrayList<>();

            assertFalse(exit().skipRound(true, true, () -> DIGEST, replayed::addAll));
            assertEquals(List.of(), replayed);
        }

        @Test
        void aSiblingSidecarThatMovedWalks() throws IOException {
            onRecord(DIGEST, List.of());
            Files.createDirectories(root.resolve("api"));
            new ModuleSidecar("api", "api").save(root);

            assertFalse(exit().skipRound(true, true, () -> DIGEST, recorded -> { }),
                "the sidecar stamp on record no longer matches the root");
        }

        @Test
        void aDepartedModuleWalksEvenWithTheStampOnRecord() throws IOException {
            new ModuleSidecar("gone", "gone").save(root);
            onRecord(DIGEST, List.of());

            assertFalse(exit().skipRound(true, true, () -> DIGEST, recorded -> { }),
                "the merge that would retire it has to run");
        }

        @Test
        void anOutputThatChangedSinceItWasWrittenWalks() throws IOException {
            Path output = root.resolve("CLAUDE.md");
            Files.writeString(output, "as written");
            WriteCache c = new WriteCache(cacheFile);
            c.bindModule(MODULE);
            c.recordWrite(output, "as written");
            c.setSidecarStamp(Long.toHexString(ModuleSidecar.computeSidecarStamp(root)));
            c.setSourceDigest(DIGEST, List.of());
            c.flush();
            Files.writeString(output, "edited by hand, at another length");

            assertFalse(exit().skipRound(true, true, () -> DIGEST, recorded -> { }));
        }

        @Test
        void theShortDigestIsTwelveCharactersOrEmpty() {
            EarlyExit exit = exit();
            assertEquals("", exit.shortDigest());

            exit.skipRound(true, true, () -> DIGEST, recorded -> { });

            assertEquals(DIGEST.substring(0, 12), exit.shortDigest());
        }
    }

    private EarlyExit exit() {
        return new EarlyExit(new WriteCache(cacheFile), root, () -> MODULE);
    }

    /** An exit that has seen one round of sources, digested as {@code digest}, with nothing on record. */
    private EarlyExit oneRound(String digest) {
        EarlyExit exit = exit();
        assertFalse(exit.skipRound(true, true, () -> digest, recorded -> { }), "nothing is on record yet");
        return exit;
    }

    /** What a clean run of {@link #MODULE} left: the digest, its diagnostics and the root's sidecar stamp. */
    private void onRecord(String digest, List<String> diagnostics) {
        WriteCache c = new WriteCache(cacheFile);
        c.bindModule(MODULE);
        c.setSidecarStamp(Long.toHexString(ModuleSidecar.computeSidecarStamp(root)));
        c.setSourceDigest(digest, diagnostics);
        c.flush();
    }

    private String recordedDigest() {
        WriteCache c = new WriteCache(cacheFile);
        c.bindModule(MODULE);
        return c.getSourceDigest();
    }

    private List<String> recordedDiagnostics() {
        WriteCache c = new WriteCache(cacheFile);
        c.bindModule(MODULE);
        return c.getSourceDiagnostics();
    }

    private static String encoded(Diagnostic.Kind kind, String message) {
        return ReplayableDiagnostic.of(kind, message, null, null).encode();
    }
}
