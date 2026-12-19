package se.deversity.vibetags.cli;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Finds the Kotlin value classes on a classpath, so that doctor can resolve a value class declared
 * in a dependency or in a module outside {@code --dir}
 * (<a href="https://github.com/PIsberg/vibetags/issues/691">#691</a>). This class finds the class
 * files in directories and jars and says what could not be read; {@link ValueClassFile} reads one.
 */
final class JvmInlineClasses {

    /** Larger than any class file a compiler emits; a bigger entry is not read. */
    private static final int MAX_CLASS_BYTES = 16 << 20;

    /** Value classes found, entries or class files that could not be read, and how many classes were read. */
    record Result(Set<String> valueClasses, List<String> problems, int classFiles) {
    }

    private final Set<String> found = new TreeSet<>();
    private final List<String> problems = new ArrayList<>();
    private int classFiles;

    private JvmInlineClasses() {
    }

    static Result read(List<Path> entries) {
        JvmInlineClasses scan = new JvmInlineClasses();
        for (Path entry : entries) {
            scan.readEntry(entry);
        }
        return new Result(scan.found, scan.problems, scan.classFiles);
    }

    private void readEntry(Path entry) {
        if (Files.isDirectory(entry)) {
            readDirectory(entry);
        } else if (Files.exists(entry)) {
            readArchive(entry);
        } else {
            problems.add("classpath entry " + entry + " does not exist: value classes declared in it cannot be seen");
        }
    }

    /**
     * Every class file under {@code root}. A directory or file that cannot be read is one more problem
     * and the walk goes on: {@code Files.walk} threw an unlistable directory as an unchecked exception
     * that ended the whole doctor report, and one unreadable file skipped every file after it (#921).
     */
    private void readDirectory(Path root) {
        try {
            Files.walkFileTree(root, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    String name = root.relativize(file).toString().replace('\\', '/');
                    if (attrs.isRegularFile() && isCandidate(name)) {
                        classFiles++;
                        try {
                            classify(root + ": " + name, Files.readAllBytes(file));
                        } catch (IOException e) {
                            unreadableClass(root + ": " + name, e);
                        }
                    }
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException e) {
                    problems.add("could not read classpath directory " + file + " (" + reason(e)
                        + "): value classes declared under it cannot be seen");
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException e) {
            problems.add("could not read classpath directory " + root + ": " + reason(e));
        }
    }

    private void readArchive(Path archive) {
        try (ZipFile zip = new ZipFile(archive.toFile())) {
            Enumeration<? extends ZipEntry> zipEntries = zip.entries();
            while (zipEntries.hasMoreElements()) {
                ZipEntry entry = zipEntries.nextElement();
                if (entry.isDirectory() || !isCandidate(entry.getName())) {
                    continue;
                }
                classFiles++;
                try (InputStream in = zip.getInputStream(entry)) {
                    classify(archive + "!/" + entry.getName(), in.readNBytes(MAX_CLASS_BYTES));
                } catch (IOException e) {
                    unreadableClass(archive + "!/" + entry.getName(), e);   // the entries after it are read (#1338)
                }
            }
        } catch (IOException e) {
            problems.add("could not read classpath entry " + archive + " (not a jar or a directory?): "
                + reason(e));
        }
    }

    /** A class file outside META-INF; nested ones included, since a value class can be nested (#714). */
    private static boolean isCandidate(String name) {
        return name.endsWith(".class") && !name.startsWith("META-INF/")
            && !name.endsWith("module-info.class") && !name.endsWith("package-info.class");
    }

    private void classify(String where, byte[] bytes) {
        try {
            ValueClassFile.sourceName(bytes).filter(name -> !"kotlin.Result".equals(name)).ifPresent(found::add);
        } catch (IOException e) {
            unreadableClass(where, e);
        }
    }

    private void unreadableClass(String where, IOException e) {
        problems.add("could not read class file " + where + " (" + reason(e)
            + "): a value class declared in it cannot be seen");
    }

    /** What went wrong, in words: {@code DataInputStream} says nothing when the bytes run out (#1339). */
    private static String reason(IOException e) {
        String message = e.getMessage();
        if (message != null) {
            return message;
        }
        return e instanceof EOFException ? "the file ends early" : e.getClass().getSimpleName();
    }
}
