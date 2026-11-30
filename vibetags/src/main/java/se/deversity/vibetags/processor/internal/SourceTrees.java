package se.deversity.vibetags.processor.internal;

import org.jspecify.annotations.Nullable;
import se.deversity.vibetags.annotations.AILocked;

import javax.lang.model.element.Element;
import javax.lang.model.element.PackageElement;
import javax.lang.model.util.Elements;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Facts about one source file or directory that the partial-round guard reads from the working
 * tree: the source root a compiled file sits in, its package, whether it names the annotation
 * package, and which directories are build output or generated sources and never walked.
 * {@link ModuleRootResolver} places a module with the first two. Split out of
 * {@link PartialRoundDetector}; static, and never throws: a file nobody can read is evidence of
 * nothing.
 */
final class SourceTrees {

    /**
     * The import every annotated Java source must contain, whether it imports the annotations by
     * name, by wildcard, or writes them fully qualified. There is no fourth spelling: Java has no
     * way to name a type outside the current package without the package name appearing in the
     * file, so this is a decision, not a heuristic.
     */
    private static final String ANNOTATION_PACKAGE = AILocked.class.getPackageName();

    /**
     * Path segment naming a build's own generated-source trees: Gradle's {@code build/generated/...}
     * is this exactly, Maven's {@code target/generated-sources} and {@code generated-test-sources}
     * begin with it and a dash. Never walked: those files are outputs, they are not committed, and
     * another processor's leftovers from an earlier run are not evidence about what this one was
     * shown. Matching Gradle's name alone left Maven's walked, and a stale generated file there
     * refused every round after a real annotation removal until a clean build (#866).
     */
    private static final String GENERATED_SEGMENT = "generated";

    /** Build-output and tooling directories the module walk of condition (2) never enters. */
    private static final Set<String> SKIPPED_DIRECTORIES = Set.of("target", "build", "out", "node_modules");

    /** The keyword a package declaration starts with, trailing space included. */
    private static final String PACKAGE_KEYWORD = "package ";

    private SourceTrees() {}

    /**
     * The package {@code file} declares: the name on its first {@code package} line, empty when an
     * {@code import} or the end of the file comes first (the default package), {@code null} when it
     * cannot be read. Read as ISO-8859-1 for the reason {@link #namesTheAnnotations(Path)} gives.
     */
    static @Nullable String packageDeclaredIn(Path file) {
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.ISO_8859_1)) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = afterLeadingAnnotations(line.trim());
                if (trimmed.startsWith(PACKAGE_KEYWORD)) {
                    int end = trimmed.indexOf(';');
                    String declared = end < 0 ? trimmed.substring(PACKAGE_KEYWORD.length())
                        : trimmed.substring(PACKAGE_KEYWORD.length(), end);
                    return declared.trim();
                }
                if (trimmed.startsWith("import ")) {
                    return "";
                }
            }
        } catch (IOException | RuntimeException unreadable) {
            return null;
        }
        return "";
    }

    /**
     * {@code line} past any annotations it starts with, so {@code @AIContext(focus = "x") package p;}
     * in a {@code package-info.java} reads as the {@code package} line it is (#1261). Only a line that
     * starts with {@code @} is touched, and the scan stops at the first token that is not an
     * annotation: a {@code package} word in a comment or a string is never reached.
     */
    static String afterLeadingAnnotations(String line) {
        int i = 0;
        while (i < line.length() && line.charAt(i) == '@') {
            i++;
            while (i < line.length() && (Character.isJavaIdentifierPart(line.charAt(i)) || line.charAt(i) == '.')) {
                i++;
            }
            i = skipSpaces(line, i);
            if (i < line.length() && line.charAt(i) == '(') {
                i = skipArguments(line, i);
            }
            i = skipSpaces(line, i);
        }
        return line.substring(i);
    }

    /** The index after the balanced parentheses opening at {@code open}, skipping string and char literals. */
    private static int skipArguments(String line, int open) {
        int depth = 0;
        int i = open;
        while (i < line.length()) {
            char c = line.charAt(i);
            if (c == '"' || c == '\'') {
                int close = line.indexOf(c, i + 1);
                while (close > 0 && line.charAt(close - 1) == '\\') {
                    close = line.indexOf(c, close + 1);
                }
                if (close < 0) {
                    return line.length();
                }
                i = close;
            } else if (c == '(') {
                depth++;
            } else if (c == ')' && --depth == 0) {
                return i + 1;
            }
            i++;
        }
        return line.length();
    }

    private static int skipSpaces(String line, int from) {
        int i = from;
        while (i < line.length() && Character.isWhitespace(line.charAt(i))) {
            i++;
        }
        return i;
    }

    /**
     * Directories the module walk does not enter: build output ({@code target}, {@code build},
     * {@code out}), hidden directories ({@code .git}, {@code .gradle}, {@code .claude}),
     * {@code node_modules}, and generated-source trees by the rule {@link #isGeneratedTree(Path, Path)}
     * applies.
     */
    static boolean isSkippedDirectory(Path root, Path dir) {
        Path name = dir.getFileName();
        String segment = name == null ? "" : name.toString();
        return segment.startsWith(".") || SKIPPED_DIRECTORIES.contains(segment) || isGeneratedTree(root, dir);
    }

    /**
     * Whether {@code file} mentions the annotation package.
     *
     * <p>Read as ISO-8859-1 rather than UTF-8 on purpose: the marker is ASCII, that decoding
     * cannot throw on any byte sequence, and a source file in an encoding this JVM's default
     * charset rejects must not turn into an exception inside a consumer's compilation.
     */
    static boolean namesTheAnnotations(Path file) {
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.ISO_8859_1)) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.contains(ANNOTATION_PACKAGE)) {
                    return true;
                }
            }
        } catch (IOException | RuntimeException unreadable) {
            return false; // a file we cannot read is not evidence of anything
        }
        return false;
    }

    /**
     * The source root {@code file} sits in: its directory with the package's directories removed.
     * {@code null} when the layout does not mirror the package, which is the one case where
     * walking would look somewhere this compilation never read from.
     */
    static @Nullable Path sourceRootOf(Path file, @Nullable String packageName) {
        Path dir = file.getParent();
        if (dir == null || packageName == null) {
            return null;
        }
        if (packageName.isEmpty()) {
            return dir;
        }
        Path current = dir;
        List<String> segments = new ArrayList<>(List.of(packageName.split("\\.")));
        for (int i = segments.size() - 1; i >= 0; i--) {
            Path name = current.getFileName();
            if (name == null || !name.toString().equals(segments.get(i))) {
                return null; // directory layout does not mirror the package
            }
            current = current.getParent();
            if (current == null) {
                return null;
            }
        }
        return current;
    }

    /** {@code element}'s package name, or {@code null} when the compiler will not say. */
    static @Nullable String packageNameOf(@Nullable Elements elements, Element element) {
        if (element instanceof PackageElement pkg) {
            return pkg.getQualifiedName().toString();
        }
        if (elements == null) {
            return null;
        }
        try {
            PackageElement pkg = elements.getPackageOf(element);
            return pkg != null ? pkg.getQualifiedName().toString() : null;
        } catch (RuntimeException | Error unavailable) {
            return null;
        }
    }

    /**
     * True when {@code sourceRoot} is a generated-source tree. Only the part below the VibeTags root
     * is looked at: the directories a checkout happens to sit in ({@code /ci/generated/proj}) say
     * nothing about the tree, and matching them left a whole project with no source root, which
     * reads as a complete round and let an incremental one delete the rule files it was never
     * shown. A root outside the VibeTags root has no such part and is judged on its whole path.
     */
    static boolean isGeneratedTree(Path root, Path sourceRoot) {
        Path base = root.toAbsolutePath().normalize();
        Path tree = sourceRoot.toAbsolutePath().normalize();
        return containsGeneratedSegment(tree.startsWith(base) ? base.relativize(tree) : tree);
    }

    /** True when a segment of {@code path} is {@link #GENERATED_SEGMENT}, alone or before a dash. */
    private static boolean containsGeneratedSegment(Path path) {
        for (Path name : path) {
            String segment = name.toString();
            if (segment.equals(GENERATED_SEGMENT) || segment.startsWith(GENERATED_SEGMENT + "-")) {
                return true;
            }
        }
        return false;
    }
}
