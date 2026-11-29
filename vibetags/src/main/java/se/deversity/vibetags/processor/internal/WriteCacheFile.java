package se.deversity.vibetags.processor.internal;

import org.jspecify.annotations.Nullable;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The text of {@code .vibetags-cache}: what {@link WriteCache#flush} writes and what its load
 * reads back, with no file system access of its own.
 *
 * <p>Every module of a reactor reads and rewrites this one file, possibly with another processor
 * version, so the line shapes here are a format: a header spelled differently on the two sides,
 * or sections in a different order, is read wrong by somebody. {@link #FORMAT_VERSION} is how a
 * version that cannot read a newer file knows to discard it. {@code WriteCacheFlushedTextTest}
 * pins the text whole and {@code WriteCacheFileFormatTest} what a load makes of a damaged file.
 */
final class WriteCacheFile {

    private WriteCacheFile() {
    }

    /**
     * Format version written into the cache header. Bump when the line format changes.
     * A cache written by a newer processor (higher version) is discarded wholesale on load —
     * never mis-parsed — and rebuilt by this run. Caches without a {@code # format:} header
     * (pre-1.0) use the same line format as version 1 and load normally.
     *
     * <p>Version 2 introduced watched-input entries ({@link WriteCache#INPUT_HASH}); the line format is
     * unchanged, but only a version that knows to prune them can be allowed to keep them — an
     * older processor never re-records such an entry, so a deleted input would suppress its
     * short-circuit forever. Bumping the version makes that processor discard the cache instead.
     */
    static final int FORMAT_VERSION = 3;

    /**
     * A module's own run headers. Version 3 keeps one of these per module id: the fingerprint
     * and the run context a module recorded are questions about that module's last round, and
     * one set for the whole root meant every module's flush overwrote its sibling's, so a no-op
     * reactor rebuild short-circuited in at most the module that flushed last (issue #556). The
     * empty id is the pre-version-3 whole-root section, kept so a cache written before the split
     * still answers for the first module that adopts it.
     *
     * <p>The sidecar stamp is recorded both root-wide (reflecting the state when any module last
     * wrote) and per-module (reflecting the state when this specific module last compiled). Both
     * must match:
     * <ul>
     *   <li>A root-wide stamp that differs from disk means a sidecar was deleted or modified
     *       externally (e.g. retiring an emptied module), preventing stale short-circuits.</li>
     *   <li>A module section stamp that differs from the root-wide stamp means a sibling module
     *       compiled and updated the sidecar set since this module last ran, so this module must
     *       regenerate and catch up before it can short-circuit (issue #556, issue #525).</li>
     * </ul>
     */
    static final class Section {
        @Nullable String fingerprint;
        /** Whether {@link #fingerprint} was recorded by this run, under the bound context. */
        boolean fingerprintRecordedNow;
        @Nullable String storedContext;
        @Nullable String sidecarStamp;
        /** The early exit's key (#834): what the last clean run of this module was given. */
        @Nullable String sourceDigest;
        /**
         * What that run's validation printed, encoded by {@code ReplayableDiagnostic}, in order: a
         * build skipped on the digest repeats them (#856). Meaningless without the digest, so it is
         * written only after one and read back only with one.
         */
        final List<String> sourceDiagnostics = new ArrayList<>();
    }

    /** Header of one recorded diagnostic, after a module's {@code # source-digest:} line. */
    private static final String SOURCE_DIAGNOSTIC = "# source-diagnostic: ";
    // The header prefixes, one constant each because format() writes them and read() reads
    // them back: a prefix spelled differently on the two sides would drop that header on every
    // load with nothing failing.
    private static final String FORMAT_HEADER = "# format: ";
    private static final String MODULE_HEADER = "# module: ";
    private static final String FINGERPRINT_HEADER = "# fingerprint: ";
    private static final String SIDECAR_STAMP_HEADER = "# sidecar-stamp: ";
    private static final String SOURCE_DIGEST_HEADER = "# source-digest: ";
    private static final String CONTEXT_HEADER = "# context: ";

    /** The whole-root section a version-2 cache carries, and an unbound instance still uses. */
    static final String LEGACY_SECTION = "";

    /** Cache record. */
    static final class Entry {
        final String hash;
        final long size;
        final long mtime;
        Entry(String hash, long size, long mtime) {
            this.hash = hash;
            this.size = size;
            this.mtime = mtime;
        }
    }

    /** What one read of the file holds: its entry rows, its sections, and the root sidecar stamp. */
    record Contents(Map<String, Entry> entries, Map<String, Section> sections, @Nullable String sidecarStamp) {
    }

    /**
     * The entries, sections and root sidecar stamp {@code lines} hold, or {@code null} when the
     * file must be discarded unread: its format header is a newer version's, or does not parse.
     * Blank lines are ignored and a row that does not parse is skipped.
     *
     * @param rootDir the cache's directory, which a row's absolute path is made relative to
     */
    static @Nullable Contents read(List<String> lines, Path rootDir) {
        Map<String, Entry> entries = new LinkedHashMap<>();
        Map<String, Section> sections = new LinkedHashMap<>();
        HeaderReader headers = new HeaderReader(sections);
        for (String line : lines) {
            if (line.isEmpty()) {
                continue;
            }
            if (line.charAt(0) == '#') {
                if (!headers.read(line)) {
                    return null;
                }
            } else {
                readEntry(line, rootDir, entries);
            }
        }
        return new Contents(entries, sections, headers.legacySidecarStamp());
    }

    /**
     * The whole file for {@code sections}, {@code entries} and the root sidecar stamp: the comment
     * and format lines, the root stamp, the legacy section with no {@code # module:} line, each
     * module's section under its own, then one row per entry.
     *
     * @param boundModule  the module this compilation records under; its section is written with
     *                     {@code boundContext} when that is set, every other with its stored one
     * @param boundContext the run context this compilation renders under, or {@code null} unbound
     */
    static StringBuilder format(Map<String, Section> mergedSections,
                                Map<String, Entry> mergedEntries,
                                @Nullable String mergedStamp,
                                String boundModule,
                                @Nullable String boundContext) {
        StringBuilder sb = new StringBuilder(64 + 128 * mergedEntries.size());
        sb.append("# VibeTags write cache. Auto-generated. Safe to delete.\n")
            .append(FORMAT_HEADER).append(FORMAT_VERSION).append('\n');
        if (mergedStamp != null) {
            sb.append(SIDECAR_STAMP_HEADER).append(mergedStamp).append('\n');
        }
        // One header block per module. The legacy (unbound) section, when present, is written
        // first and without a "# module:" line, which is exactly the shape version 2 read.
        Section legacy = mergedSections.get(LEGACY_SECTION);
        if (legacy != null) {
            appendHeaders(sb, LEGACY_SECTION, legacy, boundModule, boundContext);
        }
        for (Map.Entry<String, Section> section : mergedSections.entrySet()) {
            if (!LEGACY_SECTION.equals(section.getKey())) {
                sb.append(MODULE_HEADER).append(section.getKey()).append('\n');
                appendHeaders(sb, section.getKey(), section.getValue(), boundModule, boundContext);
            }
        }
        for (Map.Entry<String, Entry> e : mergedEntries.entrySet()) {
            sb.append(e.getKey()).append('\t')
              .append(e.getValue().hash).append('\t')
              .append(e.getValue().size).append('\t')
              .append(e.getValue().mtime).append('\n');
        }
        return sb;
    }

    /** The fingerprint, sidecar-stamp, and context lines of one section; the current module's context is the bound one. */
    private static void appendHeaders(StringBuilder sb, String moduleId, Section section,
                                      String boundModule, @Nullable String boundContext) {
        if (section.fingerprint != null) {
            sb.append(FINGERPRINT_HEADER).append(section.fingerprint).append('\n');
        }
        if (!LEGACY_SECTION.equals(moduleId) && section.sidecarStamp != null) {
            sb.append(SIDECAR_STAMP_HEADER).append(section.sidecarStamp).append('\n');
        }
        if (section.sourceDigest != null) {
            sb.append(SOURCE_DIGEST_HEADER).append(section.sourceDigest).append('\n');
            for (String diagnostic : section.sourceDiagnostics) {
                sb.append(SOURCE_DIAGNOSTIC).append(diagnostic).append('\n');
            }
        }
        String effectiveContext = moduleId.equals(boundModule) && boundContext != null
            ? boundContext : section.storedContext;
        if (effectiveContext != null) {
            sb.append(CONTEXT_HEADER).append(effectiveContext).append('\n');
        }
    }

    /**
     * Reads the {@code #} lines of a cache into its sections, tracking which section each belongs
     * to: the whole-root section until the first {@code # module:} line, that module's after it.
     * Touches nothing but the map it is given, so all of its state stays inside one load.
     */
    private static final class HeaderReader {
        private final Map<String, Section> sections;
        // Headers before any "# module:" line belong to the whole-root section; registered only
        // once one is read, so a cache with nothing there leaves no empty section to adopt.
        private final Section legacy = new Section();
        private Section loading = legacy;
        /** The module whose section is being read; null before the first {@code # module:} line. */
        private @Nullable String module;

        HeaderReader(Map<String, Section> sections) {
            this.sections = sections;
        }

        /** The whole-root section's sidecar stamp, which is also the cache's own; null when none. */
        @Nullable String legacySidecarStamp() {
            return legacy.sidecarStamp;
        }

        /**
         * The headers whose value is trimmed and ignored when blank, each with what reading one
         * does. Map.of has no iteration order, which is safe because no prefix is a prefix of
         * another, so at most one ever matches a line.
         */
        private static final Map<String, java.util.function.BiConsumer<HeaderReader, String>> TRIMMED_HEADERS =
            Map.of(
                MODULE_HEADER, HeaderReader::openModule,
                FINGERPRINT_HEADER, HeaderReader::readFingerprint,
                SIDECAR_STAMP_HEADER, (reader, stamp) -> reader.loading.sidecarStamp = stamp,
                SOURCE_DIGEST_HEADER, HeaderReader::readSourceDigest,
                CONTEXT_HEADER, HeaderReader::readContext);

        /** Applies one header line; false when the whole cache must be discarded unread. */
        boolean read(String line) {
            if (line.startsWith(FORMAT_HEADER)) {
                return isReadableFormat(line.substring(FORMAT_HEADER.length()).trim());
            }
            if (line.startsWith(SOURCE_DIAGNOSTIC)) {
                // Kept verbatim, not trimmed: an encoded diagnostic may end in a separator.
                readSourceDiagnostic(line.substring(SOURCE_DIAGNOSTIC.length()));
                return true;
            }
            for (Map.Entry<String, java.util.function.BiConsumer<HeaderReader, String>> header
                    : TRIMMED_HEADERS.entrySet()) {
                if (line.startsWith(header.getKey())) {
                    String value = line.substring(header.getKey().length()).trim();
                    if (!value.isEmpty()) {
                        header.getValue().accept(this, value);
                    }
                    return true;
                }
            }
            return true; // Any other comment is ignored.
        }

        /**
         * A "# module:" line opens that module's section; headers before any such line are the
         * whole-root section a version-2 cache carries.
         */
        private void openModule(String id) {
            loading = sections.computeIfAbsent(id, k -> new Section());
            module = id;
        }

        private void readFingerprint(String fingerprint) {
            loading.fingerprint = fingerprint;
            registerLegacyIfReading();
        }

        /**
         * Written only inside a module section, never before the first "# module:" line, so a
         * digest can never be adopted from the whole-root section.
         */
        private void readSourceDigest(String digest) {
            if (!readingLegacy()) {
                loading.sourceDigest = digest;
            }
        }

        /** Read into module sections only, like the digest it belongs to. */
        private void readSourceDiagnostic(String diagnostic) {
            if (!readingLegacy()) {
                loading.sourceDiagnostics.add(diagnostic);
            }
        }

        private void readContext(String context) {
            loading.storedContext = context;
            registerLegacyIfReading();
        }

        /** Still before the first {@code # module:} line, so a header belongs to the whole-root section. */
        private boolean readingLegacy() {
            return module == null;
        }

        private void registerLegacyIfReading() {
            if (readingLegacy()) {
                sections.putIfAbsent(LEGACY_SECTION, legacy);
            }
        }
    }

    /**
     * Future-format guard: a cache written by a newer processor may use a line format this
     * version cannot parse, and an unparseable format header is no better. Either is discarded
     * wholesale; the cache is a pure optimisation and rebuilds on the next successful write.
     */
    private static boolean isReadableFormat(String version) {
        try {
            return Integer.parseInt(version) <= FORMAT_VERSION;
        } catch (NumberFormatException unparseable) {
            return false;
        }
    }

    /** One entry row, {@code path\thash\tsize\tmtime}. A row that does not parse is skipped. */
    private static void readEntry(String line, Path rootDir, Map<String, Entry> entries) {
        int t1 = line.indexOf('\t');
        if (t1 < 0) return;
        int t2 = line.indexOf('\t', t1 + 1);
        if (t2 < 0) return;
        int t3 = line.indexOf('\t', t2 + 1);
        if (t3 < 0) return;
        String path = entryKey(line.substring(0, t1), rootDir);
        if (path == null) return;
        String hash = line.substring(t1 + 1, t2);
        try {
            long size  = Long.parseLong(line.substring(t2 + 1, t3));
            // trim(): readAllLines has already removed the line terminator, CRLF included; this
            // tolerates whitespace a hand edit leaves after the number.
            long mtime = Long.parseLong(line.substring(t3 + 1).trim());
            entries.put(path, new Entry(hash, size, mtime));
        } catch (NumberFormatException ignored) {
            // Skip corrupt rows — fresh entries replace them on next write.
        }
    }

    /**
     * The key a row's path is stored under: relative to the cache's directory when it was written
     * absolute, as-is otherwise. Null when no {@link Path} can be made of it, which is a corrupt
     * row like any other: an uncaught throw here failed the consumer's build (#1146).
     */
    private static @Nullable String entryKey(String path, Path rootDir) {
        Path p;
        try {
            p = java.nio.file.Paths.get(path);
        } catch (java.nio.file.InvalidPathException unparseable) {
            return null;
        }
        if (!p.isAbsolute()) {
            return path;
        }
        try {
            return PathStrings.relative(rootDir, p.normalize());
        } catch (IllegalArgumentException iae) {
            return PathStrings.forwardSlashes(p.normalize());
        }
    }
}
