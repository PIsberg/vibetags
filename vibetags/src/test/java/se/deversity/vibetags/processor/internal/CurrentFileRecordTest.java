package se.deversity.vibetags.processor.internal;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static se.deversity.vibetags.processor.internal.CurrentFileRecord.Verdict.RECENT;
import static se.deversity.vibetags.processor.internal.CurrentFileRecord.Verdict.RECORD;
import static se.deversity.vibetags.processor.internal.CurrentFileRecord.Verdict.REPLACED;

/**
 * {@link CurrentFileRecord#judge} on stats built by hand, so the races it guards against are cases
 * here rather than timings: a replacement between the two stats (#1145's A-B-A among them, which
 * only the byte count tells apart on a filesystem with no file key) and a write too recent to tell
 * from another of its size (#1211).
 */
class CurrentFileRecordTest {

    private static final long NOW = 1_700_000_000_123L;
    /** Fine-grained, well outside both windows. */
    private static final long OLD = NOW - 60_000 + 7;

    @Test
    void theSameSettledFileComparedWholeIsRecorded() {
        assertEquals(RECORD, CurrentFileRecord.judge(stat(10, OLD, "k"), stat(10, OLD, "k"), 10, NOW));
        assertEquals(RECORD, CurrentFileRecord.judge(stat(10, OLD, null), stat(10, OLD, null), 10, NOW),
            "no file key on either stat (Windows) is still a match");
    }

    @Test
    void aMissingStatIsAReplacement() {
        assertEquals(REPLACED, CurrentFileRecord.judge(null, stat(10, OLD, "k"), 10, NOW), "absent when read");
        assertEquals(REPLACED, CurrentFileRecord.judge(stat(10, OLD, "k"), null, 10, NOW), "gone, or refused, after");
    }

    @Test
    void anyDifferenceBetweenTheStatsIsAReplacement() {
        assertEquals(REPLACED, CurrentFileRecord.judge(stat(10, OLD, "k"), stat(11, OLD, "k"), 10, NOW), "size");
        assertEquals(REPLACED, CurrentFileRecord.judge(stat(10, OLD, "k"), stat(10, OLD + 1, "k"), 10, NOW), "mtime");
        assertEquals(REPLACED, CurrentFileRecord.judge(stat(10, OLD, "k"), stat(10, OLD, "j"), 10, NOW), "file key");
        assertEquals(REPLACED, CurrentFileRecord.judge(stat(10, OLD, "k"), stat(10, OLD, null), 10, NOW), "key lost");
    }

    @Test
    void matchingStatsOverTextOfAnotherLengthAreAReplacement() {
        // #1145: A statted, another module's B read, A' with A's size and mtime statted.
        assertEquals(REPLACED, CurrentFileRecord.judge(stat(10, OLD, null), stat(10, OLD, null), 12, NOW));
    }

    @Test
    void aFineMtimeIsSettledOnlyPastTheNarrowWindow() {
        long window = CurrentFileRecord.RACY_WINDOW_MILLIS;
        assertEquals(RECORD, judgeAt(NOW - window - 1));
        assertEquals(RECENT, judgeAt(NOW - window));
        assertEquals(RECENT, judgeAt(NOW - 3));
    }

    @Test
    void aWholeSecondMtimeTakesTheCoarseWindow() {
        long wholeSecond = (NOW / 1_000) * 1_000 - 1_000;
        assertEquals(RECENT, judgeAt(wholeSecond), "a second ago is inside two");
        assertEquals(RECORD, judgeAt(wholeSecond - CurrentFileRecord.COARSE_RACY_WINDOW_MILLIS));
    }

    @Test
    void anMtimeAheadOfTheClockIsRecent() {
        assertEquals(RECENT, judgeAt(NOW + 60_007));
    }

    @Test
    void theUtf8LengthCountsEveryWidth() {
        assertEquals(0, CurrentFileRecord.utf8Length(""));
        assertEquals(3, CurrentFileRecord.utf8Length("abc"));
        assertEquals(2, CurrentFileRecord.utf8Length("é"));
        assertEquals(3, CurrentFileRecord.utf8Length("日"));
        assertEquals(4, CurrentFileRecord.utf8Length("🚀"), "a surrogate pair is one four-byte code point");
        assertEquals(1 + 2 + 3 + 4, CurrentFileRecord.utf8Length("aé日🚀"));
    }

    private static CurrentFileRecord.Verdict judgeAt(long mtime) {
        return CurrentFileRecord.judge(stat(5, mtime, "k"), stat(5, mtime, "k"), 5, NOW);
    }

    private static BasicFileAttributes stat(long size, long mtimeMillis, @Nullable Object key) {
        return new Stat(size, FileTime.fromMillis(mtimeMillis), key);
    }

    private record Stat(long size, FileTime lastModifiedTime, @Nullable Object fileKey) implements BasicFileAttributes {
        @Override public FileTime lastAccessTime() { return lastModifiedTime; }
        @Override public FileTime creationTime() { return lastModifiedTime; }
        @Override public boolean isRegularFile() { return true; }
        @Override public boolean isDirectory() { return false; }
        @Override public boolean isSymbolicLink() { return false; }
        @Override public boolean isOther() { return false; }
    }
}
