package se.deversity.vibetags.processor.internal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link WriteCacheFile} as a pure function between text and sections: no cache file, no
 * {@link WriteCache}. The whole-file shapes a flush produces are pinned by
 * {@code WriteCacheFlushedTextTest}; this pins the codec's own contract, most of all that what it
 * writes it reads back to the same text.
 */
class WriteCacheFileTest {

    private static final String PREAMBLE = "# VibeTags write cache. Auto-generated. Safe to delete.\n# format: 3\n";
    private static final Path ROOT = Path.of("").toAbsolutePath();

    private static WriteCacheFile.Contents read(String text) {
        WriteCacheFile.Contents contents = WriteCacheFile.read(List.of(text.split("\n", -1)), ROOT);
        assertNotNull(contents, "the text must be readable");
        return contents;
    }

    private static String format(WriteCacheFile.Contents c, String boundModule, String boundContext) {
        return WriteCacheFile.format(c.sections(), c.entries(), c.sidecarStamp(), boundModule, boundContext).toString();
    }

    @Test
    @DisplayName("nothing reads as nothing, and formats as the two preamble lines")
    void empty() {
        WriteCacheFile.Contents c = read("");

        assertTrue(c.entries().isEmpty());
        assertTrue(c.sections().isEmpty());
        assertNull(c.sidecarStamp());
        assertEquals(PREAMBLE, WriteCacheFile.format(new LinkedHashMap<>(), new LinkedHashMap<>(), null, "", null).toString());
    }

    @Test
    @DisplayName("a newer or unparseable format header discards the file, wherever it stands")
    void unreadableFormats() {
        assertNull(WriteCacheFile.read(List.of("# format: 4"), ROOT));
        assertNull(WriteCacheFile.read(List.of("# format: three"), ROOT));
        assertNull(WriteCacheFile.read(List.of("# format: "), ROOT));
        assertNull(WriteCacheFile.read(List.of("# module: a", "A.md\tfailed--\t-1\t-1", "# format: 9"), ROOT));
        assertNotNull(WriteCacheFile.read(List.of("# format: 3"), ROOT));
        assertNotNull(WriteCacheFile.read(List.of("# format:  1 "), ROOT));
    }

    @Test
    @DisplayName("what it writes it reads back to the same text, every kind of line included")
    void roundTripIsExact() {
        String text = PREAMBLE
            + "# sidecar-stamp: rootstmp\n"
            + "# fingerprint: legacyfp\n"
            + "# context: legacyctx\n"
            + "# module: a\n"
            + "# fingerprint: fpaaaaaa\n"
            + "# sidecar-stamp: stampaaa\n"
            + "# source-digest: digesta1\n"
            + "# source-diagnostic: one\n"
            + "# source-diagnostic:  two, verbatim \n"
            + "# context: ctx-a\n"
            + "# module: b\n"
            + "# context: ctx-b\n"
            + "A.md\t0f0f0f0f\t12\t1000\n"
            + "sub/B.md\tinput---\t5\t2000\n"
            + "C.md\tfailed--\t-1\t-1\n";

        assertEquals(text, format(read(text), "", null));
    }

    @Test
    @DisplayName("the legacy section's stamp is the root stamp: written once at the top, never inside the section")
    void theLegacyStampIsTheRootStamp() {
        WriteCacheFile.Contents c = read("# sidecar-stamp: rootstmp\n# fingerprint: legacyfp\n");

        assertEquals("rootstmp", c.sidecarStamp());
        assertEquals(PREAMBLE + "# sidecar-stamp: rootstmp\n# fingerprint: legacyfp\n", format(c, "", null));
    }

    @Test
    @DisplayName("the legacy section is written first even when it was read after a module's")
    void legacyFirst() {
        Map<String, WriteCacheFile.Section> sections = new LinkedHashMap<>();
        WriteCacheFile.Section module = new WriteCacheFile.Section();
        module.fingerprint = "fpmodule";
        sections.put("m", module);
        WriteCacheFile.Section legacy = new WriteCacheFile.Section();
        legacy.fingerprint = "legacyfp";
        sections.put(WriteCacheFile.LEGACY_SECTION, legacy);

        assertEquals(PREAMBLE + "# fingerprint: legacyfp\n# module: m\n# fingerprint: fpmodule\n",
            WriteCacheFile.format(sections, new LinkedHashMap<>(), null, "", null).toString());
    }

    @Test
    @DisplayName("the bound context replaces the bound module's stored one only; unbound, every section keeps its own")
    void boundContext() {
        String text = "# module: a\n# context: old-a\n# module: b\n# context: old-b\n";
        WriteCacheFile.Contents c = read(text);

        assertEquals(PREAMBLE + "# module: a\n# context: new-a\n# module: b\n# context: old-b\n", format(c, "a", "new-a"));
        assertEquals(PREAMBLE + text, format(c, "a", null));
        assertEquals(PREAMBLE + text, format(c, "c", "new-c"));
    }

    @Test
    @DisplayName("diagnostics are written only after a digest, and read only into a module section")
    void diagnosticsNeedADigest() {
        Map<String, WriteCacheFile.Section> sections = new LinkedHashMap<>();
        WriteCacheFile.Section noDigest = new WriteCacheFile.Section();
        noDigest.sourceDiagnostics.add("orphan");
        sections.put("m", noDigest);

        assertEquals(PREAMBLE + "# module: m\n", WriteCacheFile.format(sections, new LinkedHashMap<>(), null, "", null).toString());
        assertTrue(read("# source-digest: d\n# source-diagnostic: x\n").sections().isEmpty(),
            "a digest and its diagnostics before any module line belong to no section");
    }

    @Test
    @DisplayName("rows: an absolute path inside the root is keyed relative to it; short or non-numeric rows are skipped")
    void rows() {
        String absolute = ROOT.resolve("sub").resolve("X.md").toString();
        WriteCacheFile.Contents c = read(absolute + "\t0f0f0f0f\t3\t4\n"
            + "too\tshort\n"
            + "N.md\t0f0f0f0f\tbig\t4\n"
            + "M.md\t0f0f0f0f\t3\t4  \n");

        assertEquals(List.of("sub/X.md", "M.md"), List.copyOf(c.entries().keySet()));
        assertEquals(4L, c.entries().get("M.md").mtime);
        assertEquals(3L, c.entries().get("sub/X.md").size);
    }

    @Test
    @DisplayName("a header the format does not know is ignored, and so is a blank value")
    void unknownAndBlankHeaders() {
        WriteCacheFile.Contents c = read("# a comment\n# module: a\n# fingerprint:   \n# future-header: x\n");

        assertNull(c.sections().get("a").fingerprint);
        assertEquals(PREAMBLE + "# module: a\n", format(c, "", null));
    }
}
