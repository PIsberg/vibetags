package se.deversity.vibetags.processor.internal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@link SidecarDirectory#moduleDir}, the three-way answer behind every staleness question: the
 * departed-module questions only ask whether it is {@code EXISTS}, and the sidecar read's prune
 * event names which of the other two it was, so the split between them is pinned here.
 */
class SidecarDirectoryTest {

    @Test
    void anExistingDirectoryExists(@TempDir Path root) throws IOException {
        Files.createDirectories(root.resolve("core/api"));

        assertEquals(SidecarDirectory.ModuleDir.EXISTS, SidecarDirectory.moduleDir(root, "core/api"));
    }

    @Test
    void anAbsentDirectoryIsMissing(@TempDir Path root) {
        assertEquals(SidecarDirectory.ModuleDir.MISSING, SidecarDirectory.moduleDir(root, "gone"));
    }

    @Test
    void aFileWhereTheModuleWasIsMissing(@TempDir Path root) throws IOException {
        Files.writeString(root.resolve("core"), "not a module");

        assertEquals(SidecarDirectory.ModuleDir.MISSING, SidecarDirectory.moduleDir(root, "core"),
            "only a directory is a module");
    }

    @Test
    void aPathThisFilesystemCannotSpellIsUnrepresentable(@TempDir Path root) {
        assertEquals(SidecarDirectory.ModuleDir.UNREPRESENTABLE,
            SidecarDirectory.moduleDir(root, "api" + (char) 0 + "v2"),
            "an InvalidPathException is answered, not thrown");
    }
}
