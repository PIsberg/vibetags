package se.deversity.vibetags.processor.internal;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Set;

/**
 * How {@link GuardrailFileWriter} puts bytes on disk: a temp file beside the target, given the mode
 * the target should end up with, then moved over it.
 *
 * <p>Unlike {@link AtomicFileReplacer}, which the sidecar, cache and baseline writers use, this
 * returns the staged file's attributes for the write cache, carries the file's POSIX mode over
 * (#871), and can refuse to replace a file that appeared after the write found none (#1087).
 */
final class StagedFile {

    private StagedFile() {
    }

    /**
     * Stages {@code finalContent} beside {@code filePath} and moves it into place with {@code move}.
     *
     * @return the staged file's attributes, which are the target's for as long as it holds these bytes
     */
    static BasicFileAttributes stageAndMove(Path filePath, String finalContent, AtomicFileReplacer.FileMover move)
            throws IOException {
        // Create the staging file with a fresh random name in the TARGET directory (so the atomic
        // move stays on the same filesystem). Files.createTempFile creates it atomically with
        // O_EXCL semantics, so it cannot follow or clobber a pre-planted symlink at a predictable
        // temp path — defeating a local symlink/TOCTOU write-redirect. The parent already exists
        // (the caller created it before any write).
        Path parent = filePath.getParent();
        Path tmp = (parent != null)
            ? Files.createTempFile(parent, ".vibetags-", ".tmp")
            : Files.createTempFile(".vibetags-", ".tmp");
        try {
            Files.writeString(tmp, finalContent, StandardCharsets.UTF_8);
            applyPermissions(tmp, filePath);
            // Stat the staging file, not the target after the move: by then another module of a
            // parallel reactor may have replaced the target, and its size and mtime would be
            // recorded against this content (see noteCurrent). A rename keeps both, so these are
            // the attributes the target has for as long as it holds these bytes.
            BasicFileAttributes written = Files.readAttributes(tmp, BasicFileAttributes.class);
            move.move(tmp, filePath);
            return written;
        } finally {
            // A successful move consumes tmp; clean it up only if a failure left it behind.
            Files.deleteIfExists(tmp);
        }
    }

    /**
     * Moves {@code tmp} to {@code target} only if no file is there. Without {@code REPLACE_EXISTING}
     * the JDK renames with Windows' no-replace {@code MoveFileEx}, which refuses a taken name in the
     * same call that would take it. On POSIX it checks the target before {@code rename(2)}, so a file
     * created between the two is still replaced; that window is the JDK's, and the Windows stat that
     * reports a replaced file missing (#1087) does not happen there.
     */
    static void moveIntoAbsent(Path tmp, Path target) throws IOException {
        try {
            Files.move(tmp, target);
        } catch (FileAlreadyExistsException e) {
            throw new AppearedDuringWrite(e);
        }
    }

    /**
     * A file was found where the write had found none, so its merge is stale and has to start over
     * from that file; {@code GuardrailFileWriter.writeFileIfChanged} retries on it.
     */
    static final class AppearedDuringWrite extends IOException {
        private static final long serialVersionUID = 1L;

        AppearedDuringWrite(FileAlreadyExistsException cause) {
            super("another writer created it each time this build was about to, so it was left as it is", cause);
        }
    }

    /**
     * Gives the staging file the mode the target should end up with. {@code Files.createTempFile}
     * creates it {@code rw-------} on POSIX and the move carries that over the target, so a file
     * another user reads ({@code llms.txt} behind a web server) became unreadable to it on its first
     * update, with nothing in a diff (#871). A rewrite keeps the file's own mode; a new file gets
     * what a default umask gives it: owner read/write, and read for group and others where the
     * directory grants it, never write. No-op where the file system has no POSIX permissions, and
     * on any failure to read them.
     */
    private static void applyPermissions(Path tmp, Path target) {
        try {
            Set<PosixFilePermission> mode;
            if (Files.exists(target)) {
                mode = Files.getPosixFilePermissions(target);
            } else {
                Path parent = target.toAbsolutePath().getParent();
                if (parent == null) {
                    return;
                }
                // What a default umask (022) gives: owner read/write, read for group and others
                // only where the directory grants it, never write or execute for them. Copying the
                // directory's write bits made a file in a shared directory writable by other users,
                // who could then put rules into a file every agent session loads.
                String dir = PosixFilePermissions.toString(Files.getPosixFilePermissions(parent));
                mode = PosixFilePermissions.fromString("rw-" + readOnly(dir.charAt(3)) + readOnly(dir.charAt(6)));
            }
            Files.setPosixFilePermissions(tmp, mode);
        } catch (UnsupportedOperationException | IOException notPosix) {
            // Not a POSIX file system, or the mode is unreadable: keep what createTempFile gave.
        }
    }

    /** {@code r--} when a class's read bit is set in a mode string, {@code ---} otherwise. */
    private static String readOnly(char read) {
        return read == 'r' ? "r--" : "---";
    }
}
