package se.deversity.vibetags.processor.internal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * {@link StagedFile} on its own, including the failures a writer test cannot reach: a move that
 * throws, and a file that appears between the write finding none and the move (#1087).
 */
class StagedFileTest {

    @TempDir
    Path dir;

    private List<String> names() throws IOException {
        try (Stream<Path> s = Files.list(dir)) {
            return s.map(p -> p.getFileName().toString()).sorted().toList();
        }
    }

    @Test
    @DisplayName("returns the staged file's attributes: its size is the UTF-8 length written")
    void returnsTheStagedAttributes() throws IOException {
        Path target = dir.resolve("CLAUDE.md");
        String content = "r\u00e9gle\n";

        BasicFileAttributes written = StagedFile.stageAndMove(target, content, AtomicFileReplacer.ATOMIC_REPLACE);

        assertEquals(content.getBytes(StandardCharsets.UTF_8).length, written.size());
        assertEquals(content, Files.readString(target, StandardCharsets.UTF_8));
        assertEquals(List.of("CLAUDE.md"), names());
    }

    @Test
    @DisplayName("stages in the target's own directory, under a .vibetags- name ending .tmp, holding the content")
    void stagesBesideTheTarget() throws IOException {
        Path target = dir.resolve("rules.md");
        List<Path> staged = new ArrayList<>();
        List<String> stagedContent = new ArrayList<>();

        StagedFile.stageAndMove(target, "body\n", (tmp, t) -> {
            staged.add(tmp);
            stagedContent.add(Files.readString(tmp));
            assertSame(target, t);
            AtomicFileReplacer.ATOMIC_REPLACE.move(tmp, t);
        });

        assertEquals(dir, staged.get(0).getParent());
        String name = staged.get(0).getFileName().toString();
        assertTrue(name.startsWith(".vibetags-") && name.endsWith(".tmp"), name);
        assertEquals(List.of("body\n"), stagedContent);
    }

    @Test
    @DisplayName("a move that throws: the failure reaches the caller, the target is untouched and no staging file stays")
    void aFailedMoveLeavesNothing() throws IOException {
        Path target = dir.resolve("CLAUDE.md");
        Files.writeString(target, "hand\n");
        IOException boom = new IOException("boom");

        IOException thrown = assertThrows(IOException.class,
            () -> StagedFile.stageAndMove(target, "new\n", (tmp, t) -> {
                throw boom;
            }));

        assertSame(boom, thrown);
        assertEquals("hand\n", Files.readString(target));
        assertEquals(List.of("CLAUDE.md"), names());
    }

    @Test
    @DisplayName("moveIntoAbsent onto a file that is there: AppearedDuringWrite, the file untouched, the staged file kept for the caller")
    void moveIntoAbsentRefusesATakenName() throws IOException {
        Path target = dir.resolve("CLAUDE.md");
        Files.writeString(target, "theirs\n");
        Path tmp = Files.writeString(dir.resolve("staged.tmp"), "ours\n");

        IOException thrown = assertThrows(StagedFile.AppearedDuringWrite.class,
            () -> StagedFile.moveIntoAbsent(tmp, target));

        assertInstanceOf(FileAlreadyExistsException.class, thrown.getCause());
        assertEquals("theirs\n", Files.readString(target));
        assertTrue(Files.exists(tmp));
    }

    @Test
    @DisplayName("moveIntoAbsent onto a free name moves the staged file there")
    void moveIntoAbsentTakesAFreeName() throws IOException {
        Path target = dir.resolve("CLAUDE.md");
        Path tmp = Files.writeString(dir.resolve("staged.tmp"), "ours\n");

        StagedFile.moveIntoAbsent(tmp, target);

        assertEquals("ours\n", Files.readString(target));
        assertFalse(Files.exists(tmp));
    }

    @Test
    @DisplayName("staging onto a file that appeared: AppearedDuringWrite, the file untouched, no staging file stays")
    void stagingOntoAnAppearedFile() throws IOException {
        Path target = dir.resolve("CLAUDE.md");
        Files.writeString(target, "theirs\n");

        assertThrows(StagedFile.AppearedDuringWrite.class,
            () -> StagedFile.stageAndMove(target, "ours\n", StagedFile::moveIntoAbsent));

        assertEquals("theirs\n", Files.readString(target));
        assertEquals(List.of("CLAUDE.md"), names());
    }

    @Test
    @DisplayName("an atomic replace overwrites what is there")
    void anAtomicReplaceOverwrites() throws IOException {
        Path target = dir.resolve("CLAUDE.md");
        Files.writeString(target, "old\n");

        StagedFile.stageAndMove(target, "new\n", AtomicFileReplacer.ATOMIC_REPLACE);

        assertEquals("new\n", Files.readString(target));
        assertEquals(List.of("CLAUDE.md"), names());
    }

    @Test
    @DisplayName("POSIX: a replaced file keeps its mode, a new one gets the directory's read bits only (#871)")
    void posixModes() throws IOException {
        assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));
        Files.setPosixFilePermissions(dir, PosixFilePermissions.fromString("rwxrwx---"));
        Path existing = dir.resolve("old.md");
        Files.writeString(existing, "old\n");
        Files.setPosixFilePermissions(existing, PosixFilePermissions.fromString("rw-rw-rw-"));

        StagedFile.stageAndMove(existing, "new\n", AtomicFileReplacer.ATOMIC_REPLACE);
        StagedFile.stageAndMove(dir.resolve("new.md"), "new\n", StagedFile::moveIntoAbsent);

        assertEquals("rw-rw-rw-", PosixFilePermissions.toString(Files.getPosixFilePermissions(existing)));
        assertEquals("rw-r-----", PosixFilePermissions.toString(Files.getPosixFilePermissions(dir.resolve("new.md"))));
    }
}
