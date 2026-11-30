package se.deversity.vibetags.processor.internal;

import org.jspecify.annotations.Nullable;

import java.nio.file.attribute.BasicFileAttributes;

/**
 * Whether a file {@link GuardrailFileWriter} found already current may be recorded in the write
 * cache, from two stats of it and the length of the text compared: the cache then vouches for the
 * file, so a wrong yes leaves the next build skipping a write it needed (#1145, #1211). No I/O; the
 * writer takes the stats and acts on the verdict.
 */
final class CurrentFileRecord {

    /** What {@link #judge} decides. */
    enum Verdict {
        /** The file is the one compared and old enough to vouch for: record it. */
        RECORD,
        /** The stats differ, one is missing, or the text compared is not the file statted: record a failure. */
        REPLACED,
        /** The file is the one compared, but too recent to tell from another write of its size: record a failure. */
        RECENT
    }

    private CurrentFileRecord() {
    }

    /**
     * Whether the file whose stats are {@code before} and {@code now} may be recorded as holding
     * the text compared.
     *
     * <p>{@code before} are the file's attributes from before it was read. The entry is made only
     * when a stat taken now matches them, so the bytes compared are the bytes those attributes
     * describe. In a parallel reactor another module can replace the file at any point, and either
     * stat alone could pair this body's hash with that module's file: a stat taken only now, after
     * a replacement following the read; a stat taken only before, after a replacement before the
     * read whose size and millisecond mtime a third write then repeats. The cache then vouched for
     * content the file did not hold, and the write that would have fixed it was skipped. The file
     * key, an inode where the file system has one, tells two writes of one size in one millisecond
     * apart, since every write here is a new file moved into place. When the stats differ the entry
     * is recorded as failed, not dropped: a missing entry counts as stable to the early exit, and
     * the next build must look at this file again. {@code WriteCacheCrossInstanceAsyncTest} pins the
     * stat-only-now case.
     *
     * <p>Matching stats are not enough on their own. On Windows the file key is {@code null} and
     * two writes in one clock tick share an mtime, so an A-B-A replacement (A statted, another
     * module's B read, A' with A's size and mtime statted) passed both, and B's body was recorded
     * with A's attributes (#1145, twice on windows-latest CI). {@code bytesCompared}, the UTF-8
     * length of the text compared, must also equal the first stat's size, which rules that out
     * whenever A and B differ in size; {@code GuardrailFileWriterReplacedDuringReadTest} drives it.
     * Two different bodies of one size written within one tick, with no file key, still look the
     * same, so a file whose mtime is that recent is not recorded at all ({@link #settled}).
     * The second stat failing is
     * the same answer as the stats differing, not a write failure: Windows refuses a stat with
     * {@code AccessDeniedException} while another process's rename is replacing the file (it hit
     * this class's concurrency test on windows-latest CI), and the file was current when it was
     * compared.
     *
     * @param before        the file's attributes from before it was read, {@code null} when it was absent
     * @param now           the file's attributes taken after the compare, {@code null} when the stat failed
     * @param bytesCompared the UTF-8 length of the text compared ({@link #utf8Length})
     * @param nowMillis     the clock, for {@link #settled}
     */
    static Verdict judge(@Nullable BasicFileAttributes before, @Nullable BasicFileAttributes now,
                         long bytesCompared, long nowMillis) {
        if (before == null || now == null || !sameFile(before, now) || before.size() != bytesCompared) {
            return Verdict.REPLACED;
        }
        return settled(before, nowMillis) ? Verdict.RECORD : Verdict.RECENT;
    }

    /**
     * How long after a write another write can still be stamped with the same mtime, on a
     * filesystem with fine timestamps. Measured on NTFS (Windows 11), back-to-back writes got mtimes
     * about a millisecond apart, and 47 of 200 shared one with the write before; an ext4 tick is a
     * few milliseconds. Kept this narrow because a file not recorded costs the next build its
     * short-circuit, and modules of a sequential reactor write the root files further apart.
     */
    static final long RACY_WINDOW_MILLIS = 100L;

    /**
     * The window for an mtime with no sub-second part, which is what a filesystem with one- or
     * two-second timestamps (HFS+, FAT, some network filesystems) gives every file. A fine mtime
     * that happens to fall on a whole second takes this window too, which costs only a compare.
     */
    static final long COARSE_RACY_WINDOW_MILLIS = 2_000L;

    /**
     * Whether a file's mtime is old enough that no other write can still be given it, git's
     * "racily clean" rule. Two different bodies of one size written in one tick, on a filesystem
     * with no file key (Windows), have identical attributes; while the tick is that recent, a
     * replacement may have landed between the two stats unseen (#1211), so the file is not
     * recorded and the next build compares its bytes instead. NTFS {@code creationTime} cannot
     * stand in for the missing key: measured on Windows 11, a rename-over within 15 s of the name
     * being deleted keeps the old creation time (tunnelling), on every one of 20 writes. A mtime
     * ahead of the clock counts as recent, which only costs a compare.
     */
    static boolean settled(BasicFileAttributes attrs, long nowMillis) {
        long mtime = attrs.lastModifiedTime().toMillis();
        long window = mtime % 1_000L == 0 ? COARSE_RACY_WINDOW_MILLIS : RACY_WINDOW_MILLIS;
        return mtime < nowMillis - window;
    }

    /**
     * The number of bytes {@code s} takes in UTF-8, without encoding it. {@code s} is text decoded
     * strictly from a file, so every surrogate in it is paired.
     */
    static long utf8Length(CharSequence s) {
        long bytes = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < 0x80) {
                bytes += 1;
            } else if (c < 0x800) {
                bytes += 2;
            } else if (Character.isSurrogate(c)) {
                bytes += 2; // a pair is one 4-byte code point
            } else {
                bytes += 3;
            }
        }
        return bytes;
    }

    /** Whether two stats describe one unchanged file: size, full-precision mtime, and file key. */
    private static boolean sameFile(BasicFileAttributes a, BasicFileAttributes b) {
        return a.size() == b.size()
            && a.lastModifiedTime().equals(b.lastModifiedTime())
            && java.util.Objects.equals(a.fileKey(), b.fileKey());
    }
}
