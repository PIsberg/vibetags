package se.deversity.vibetags.cli;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * The developer-authored files under {@code dir}: outside build output directories, and outside any
 * other checkout below it. A directory holding {@code .git}, as a file (a worktree) or a directory (a
 * nested clone), is a separate copy of some repository. Claude Code keeps full worktrees under
 * {@code .claude/worktrees/}, and scanning them reported one Groovy example 36 times over (#842).
 *
 * <p>The tree is walked once, on first use, and a directory doctor cannot list is reported once and
 * walked past. Walking per extension and stopping at the first such directory turned the Groovy and
 * Kotlin checks off for the whole project, and reported the directory once per extension (#922).
 */
final class ProjectSources {

    private static final Set<String> BUILD_DIRS = Set.of("build", "target", ".gradle", ".git");

    private final Path dir;
    private final List<String> problems;
    private final List<Path> files = new ArrayList<>();
    private boolean walked;

    /** @param problems where a directory that cannot be read is reported, when the tree is walked */
    ProjectSources(Path dir, List<String> problems) {
        this.dir = dir;
        this.problems = problems;
    }

    /** The files whose name ends with {@code ending}, an extension or a whole name, sorted by path. */
    List<Path> endingWith(String ending) {
        if (!walked) {
            walked = true;
            walk();
        }
        return files.stream().filter(file -> String.valueOf(file.getFileName()).endsWith(ending)).toList();
    }

    private void walk() {
        try {
            Files.walkFileTree(dir, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes attrs) {
                    return d.equals(dir) || isOwn(d) ? FileVisitResult.CONTINUE : FileVisitResult.SKIP_SUBTREE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    if (attrs.isRegularFile()) {
                        files.add(file);
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException e) {
                    problems.add("could not read directory " + dir.relativize(file) + " (" + e.getMessage()
                        + "): Groovy and Kotlin sources under it were not checked");
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            problems.add("could not walk " + dir + " for sources: " + e.getMessage());
        }
        files.sort(Comparator.comparing(Path::toString));
    }

    /** Whether {@code d}, a directory below the project's own, is neither build output nor another checkout. */
    private static boolean isOwn(Path d) {
        return !BUILD_DIRS.contains(String.valueOf(d.getFileName())) && !Files.exists(d.resolve(".git"));
    }
}
