package se.deversity.vibetags.processor.internal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import se.deversity.vibetags.processor.internal.content.ContentHash;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * The exact text {@code WriteCache.flush} writes to {@code .vibetags-cache}, and how a file of that
 * shape reads back.
 *
 * <p>{@code WriteCacheFileFormatTest} asks what a load makes of a damaged or foreign file, one
 * header at a time. This compares whole files: the order of the header lines, the legacy section
 * written first with no {@code # module:} line, the root stamp above every section, diagnostics
 * after their digest, a sibling's section kept as it was, and entry rows after every header. Other
 * processor versions read this file in a reactor, so a reordered or renamed line is a format
 * change even when this version's own round trip still works.
 */
class WriteCacheFlushedTextTest {

    private static final String PREAMBLE = "# VibeTags write cache. Auto-generated. Safe to delete.\n# format: 3\n";

    @TempDir
    Path dir;

    private Path cacheFile() {
        return dir.resolve(".vibetags-cache");
    }

    private String flushed() throws IOException {
        return Files.readString(cacheFile(), StandardCharsets.UTF_8);
    }

    private void handWritten(String... lines) throws IOException {
        Files.writeString(cacheFile(), String.join("\n", lines) + "\n", StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("an unbound instance writes the root stamp, then the legacy headers with no module line, then the rows")
    void anUnboundInstance() throws IOException {
        WriteCache cache = new WriteCache(cacheFile());
        cache.bindContext("ctx");
        cache.setBuildFingerprint("fp000001");
        cache.setSidecarStamp("stamp001");
        cache.recordFailure(dir.resolve("CLAUDE.md"));
        cache.flush();

        assertEquals(PREAMBLE
            + "# sidecar-stamp: stamp001\n"
            + "# fingerprint: fp000001\n"
            + "# context: ctx\n"
            + "CLAUDE.md\tfailed--\t-1\t-1\n", flushed());
    }

    @Test
    @DisplayName("a module section: module line, fingerprint, its own stamp, digest, each diagnostic, context")
    void aModuleSection() throws IOException {
        WriteCache cache = new WriteCache(cacheFile());
        cache.bindContext("ctx");
        cache.bindModule("core");
        cache.setBuildFingerprint("fp000001");
        cache.setSidecarStamp("stamp001");
        cache.setSourceDigest("digest01", List.of("first", "second\twith a tab "));
        cache.flush();

        assertEquals(PREAMBLE
            + "# sidecar-stamp: stamp001\n"
            + "# module: core\n"
            + "# fingerprint: fp000001\n"
            + "# sidecar-stamp: stamp001\n"
            + "# source-digest: digest01\n"
            + "# source-diagnostic: first\n"
            + "# source-diagnostic: second\twith a tab \n"
            + "# context: ctx\n", flushed());
    }

    @Test
    @DisplayName("a written entry row is path, content hash, size and mtime, tab-separated, keyed relative to the cache")
    void aWrittenEntryRow() throws IOException {
        Path generated = Files.createDirectories(dir.resolve("sub")).resolve("rules.md");
        Files.writeString(generated, "body", StandardCharsets.UTF_8);
        long size = Files.size(generated);
        long mtime = Files.getLastModifiedTime(generated).toMillis();
        WriteCache cache = new WriteCache(cacheFile());
        cache.recordWrite(generated, "body");
        cache.flush();

        assertEquals(PREAMBLE + "sub/rules.md\t" + ContentHash.of("body") + "\t" + size + "\t" + mtime + "\n", flushed());
    }

    @Test
    @DisplayName("two modules flushing in turn: the second keeps the first's section and appends its own")
    void twoModulesInTurn() throws IOException {
        WriteCache a = new WriteCache(cacheFile());
        a.bindContext("ctx-a");
        a.bindModule("a");
        a.setBuildFingerprint("fpaaaaaa");
        a.recordFailure(dir.resolve("A.md"));
        a.flush();
        WriteCache b = new WriteCache(cacheFile());
        b.bindContext("ctx-b");
        b.bindModule("b");
        b.setBuildFingerprint("fpbbbbbb");
        b.recordFailure(dir.resolve("B.md"));
        b.flush();

        assertEquals(PREAMBLE
            + "# module: a\n"
            + "# fingerprint: fpaaaaaa\n"
            + "# context: ctx-a\n"
            + "# module: b\n"
            + "# fingerprint: fpbbbbbb\n"
            + "# context: ctx-b\n"
            + "A.md\tfailed--\t-1\t-1\n"
            + "B.md\tfailed--\t-1\t-1\n", flushed());
    }

    @Test
    @DisplayName("a sibling's section, the legacy section and every row survive a flush that changes one module")
    void aFlushKeepsWhatItDidNotChange() throws IOException {
        handWritten(
            "# format: 3",
            "# sidecar-stamp: rootstmp",
            "# fingerprint: legacyfp",
            "# context: legacyctx",
            "# module: a",
            "# fingerprint: fpaaaaaa",
            "# sidecar-stamp: rootstmp",
            "# source-digest: digesta1",
            "# source-diagnostic: warn a",
            "# context: ctx-a",
            "A.md\t0f0f0f0f\t12\t1000",
            "# module: b",
            "# fingerprint: fpbbbbbb",
            "# context: ctx-b",
            "B.md\tinput---\t5\t2000");
        WriteCache b = new WriteCache(cacheFile());
        b.bindModule("b");
        b.setBuildFingerprint("fpbbbbb2");
        b.flush();

        assertEquals(PREAMBLE
            + "# sidecar-stamp: rootstmp\n"
            + "# fingerprint: legacyfp\n"
            + "# context: legacyctx\n"
            + "# module: a\n"
            + "# fingerprint: fpaaaaaa\n"
            + "# sidecar-stamp: rootstmp\n"
            + "# source-digest: digesta1\n"
            + "# source-diagnostic: warn a\n"
            + "# context: ctx-a\n"
            + "# module: b\n"
            + "# fingerprint: fpbbbbb2\n"
            + "# context: ctx-b\n"
            + "A.md\t0f0f0f0f\t12\t1000\n"
            + "B.md\tinput---\t5\t2000\n", flushed());
    }

    @Test
    @DisplayName("a module adopting the legacy section writes it under its own module line, root stamp included, and the legacy section is gone")
    void adoptingTheLegacySection() throws IOException {
        handWritten(
            "# format: 2",
            "# fingerprint: legacyfp",
            "# sidecar-stamp: rootstmp",
            "# context: ctx");
        WriteCache core = new WriteCache(cacheFile());
        core.bindContext("ctx");
        core.bindModule("core");
        core.flush();

        assertEquals(PREAMBLE
            + "# sidecar-stamp: rootstmp\n"
            + "# module: core\n"
            + "# fingerprint: legacyfp\n"
            // The adopted section carries the root stamp as its own, so the module's stamp matches
            // the root's and a single-module project still short-circuits after the upgrade.
            + "# sidecar-stamp: rootstmp\n"
            + "# context: ctx\n", flushed());
    }

    @Test
    @DisplayName("a module's section is written under the bound context; a sibling's keeps the one it stored")
    void theBoundContextIsTheOwnSectionsOnly() throws IOException {
        handWritten(
            "# format: 3",
            "# module: a",
            "# fingerprint: fpaaaaaa",
            "# context: old-a",
            "# module: b",
            "# context: old-b");
        WriteCache a = new WriteCache(cacheFile());
        a.bindContext("new-a");
        a.bindModule("a");
        a.setBuildFingerprint("fpaaaaa2");
        a.flush();

        assertEquals(PREAMBLE
            + "# module: a\n"
            + "# fingerprint: fpaaaaa2\n"
            + "# context: new-a\n"
            + "# module: b\n"
            + "# context: old-b\n", flushed());
    }

    @Test
    @DisplayName("a cleared digest takes its diagnostics with it, and an emptied section keeps only its module line")
    void aClearedDigest() throws IOException {
        handWritten(
            "# format: 3",
            "# module: core",
            "# source-digest: digest01",
            "# source-diagnostic: warn");
        WriteCache core = new WriteCache(cacheFile());
        core.bindModule("core");
        core.setSourceDigest(null);
        core.flush();

        assertEquals(PREAMBLE + "# module: core\n", flushed());
    }

    @Test
    @DisplayName("diagnostics round-trip verbatim, trailing whitespace included")
    void diagnosticsRoundTrip() throws IOException {
        WriteCache first = new WriteCache(cacheFile());
        first.bindModule("core");
        first.setSourceDigest("digest01", List.of("  leading", "trailing  ", "a\tb"));
        first.flush();

        WriteCache reread = new WriteCache(cacheFile());
        reread.bindModule("core");

        assertEquals("digest01", reread.getSourceDigest());
        assertEquals(List.of("  leading", "trailing  ", "a\tb"), reread.getSourceDiagnostics());
    }

    @Test
    @DisplayName("reading: a module named twice is one section, headers trimmed, rows between headers all kept in file order")
    void aModuleNamedTwiceIsOneSection() throws IOException {
        handWritten(
            "# format: 3",
            "# module: core",
            "# fingerprint:   fp000001   ",
            "Z.md\tfailed--\t-1\t-1",
            "# module: other",
            "# context: ctx-other",
            "A.md\tfailed--\t-1\t-1",
            "# module: core",
            "# context: ctx-core");
        WriteCache core = new WriteCache(cacheFile());
        core.bindContext("ctx-core");
        core.bindModule("core");

        assertEquals("fp000001", core.getBuildFingerprint());
        assertEquals(2, core.size());

        core.setSourceDigest("digest01");
        core.flush();
        assertEquals(PREAMBLE
            + "# module: core\n"
            + "# fingerprint: fp000001\n"
            + "# source-digest: digest01\n"
            + "# context: ctx-core\n"
            + "# module: other\n"
            + "# context: ctx-other\n"
            + "Z.md\tfailed--\t-1\t-1\n"
            + "A.md\tfailed--\t-1\t-1\n", flushed());
    }

    @Test
    @DisplayName("reading: a diagnostic before any module line belongs to no section and is dropped")
    void aDiagnosticOutsideAModuleIsDropped() throws IOException {
        handWritten(
            "# format: 3",
            "# source-diagnostic: stray",
            "# fingerprint: legacyfp",
            "# module: core",
            "# source-digest: digest01",
            "# source-diagnostic: kept");
        WriteCache core = new WriteCache(cacheFile());
        core.bindModule("core");

        assertEquals(List.of("kept"), core.getSourceDiagnostics());
        WriteCache unbound = new WriteCache(cacheFile());
        assertEquals("legacyfp", unbound.getBuildFingerprint());
        assertNull(unbound.getSourceDigest());
    }

    @Test
    @DisplayName("reading: a blank module line opens no section, so what follows stays in the section before it")
    void aBlankModuleLineOpensNoSection() throws IOException {
        handWritten(
            "# format: 3",
            "# module: core",
            "# module:   ",
            "# fingerprint: fp000001");
        WriteCache core = new WriteCache(cacheFile());
        core.bindModule("core");

        assertEquals("fp000001", core.getBuildFingerprint());
    }

    @Test
    @DisplayName("reading: the root stamp is the one before the first module line, a module's own is separate")
    void theRootStampIsTheLegacyOne() throws IOException {
        handWritten(
            "# format: 3",
            "# sidecar-stamp: rootstmp",
            "# module: core",
            "# sidecar-stamp: corestmp");
        WriteCache unbound = new WriteCache(cacheFile());
        WriteCache core = new WriteCache(cacheFile());
        core.bindModule("core");

        assertEquals("rootstmp", unbound.getSidecarStamp());
        assertNull(core.getSidecarStamp(), "a module whose stamp differs from the root's has a sibling to catch up on");
    }
}
