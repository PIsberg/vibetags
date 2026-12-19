package se.deversity.vibetags.cli;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * The modules of the build at {@code dir}: which ones the root lists, what each one's build file and
 * its Maven parents wire, and whether its sources use the annotations.
 */
final class BuildModules {

    /** Poms followed down into modules or up into parents; a cycle between them ends here. */
    private static final int MAX_POM_DEPTH = 8;

    /** The name of a Gradle build's root project, as the directory it is relative to the root. */
    static final String ROOT = "";

    private final Path dir;
    private final List<String> problems;

    /** @param problems where a listed module whose name is not a path is reported */
    BuildModules(Path dir, List<String> problems) {
        this.dir = dir;
        this.problems = problems;
    }

    /** What one module wires; {@code file} is the build file read, or the one expected. */
    record Module(String name, String file, boolean processor, boolean annotations) {

        /** This module with what it inherits. */
        Module inheriting(boolean inheritedProcessor, boolean inheritedAnnotations) {
            return new Module(name, file, processor || inheritedProcessor, annotations || inheritedAnnotations);
        }
    }

    /**
     * The module directories, relative to {@code dir}, that the build whose root file is
     * {@code buildFile} lists: nested Maven aggregators included, and for Gradle what the settings
     * file includes. Empty for a build of one module.
     */
    List<String> listedIn(String buildFile, String text) {
        if (!buildFile.equals(MavenPom.FILE_NAME)) {
            return gradleProjects();
        }
        List<String> found = new ArrayList<>();
        collectMavenModules("", text, found, 0);
        return found;
    }

    /** Maven {@code <modules>}, profile-scoped ones included, followed into nested aggregators. */
    private void collectMavenModules(String base, String pom, List<String> found, int depth) {
        if (depth > MAX_POM_DEPTH) {
            return;
        }
        for (String module : new MavenPom(pom).modules()) {
            String path = base.isEmpty() ? module : base + "/" + module;
            if (found.contains(path) || !isPath(path)) {
                continue;
            }
            found.add(path);
            DoctorCommand.tryRead(dir.resolve(path).resolve(MavenPom.FILE_NAME))
                .ifPresent(child -> collectMavenModules(path, child, found, depth + 1));
        }
    }

    /** Directories the first readable Gradle settings file includes, relative to {@code dir}. */
    private List<String> gradleProjects() {
        for (String settings : new String[]{"settings.gradle.kts", "settings.gradle"}) {
            Optional<String> read = DoctorCommand.tryRead(dir.resolve(settings));
            if (read.isPresent()) {
                return GradleBuild.includedProjects(read.get()).stream().filter(this::isPath).toList();
            }
        }
        return List.of();
    }

    /** Whether the platform accepts the listed {@code module} as a path; one it refuses is a finding (#1345). */
    private boolean isPath(String module) {
        boolean path = directory(module).isPresent();
        if (!path) {
            problems.add("module " + module + ": its name is not a valid path, so it was not checked");
        }
        return path;
    }

    private Optional<Path> directory(String module) {
        try {
            return Optional.of(dir.resolve(module));
        } catch (InvalidPathException refused) {
            return Optional.empty();
        }
    }

    /** Whether the listed module {@code name} has a directory to look in. */
    boolean exists(String name) {
        return Files.isDirectory(dir.resolve(name));
    }

    /** Reads the module's own build file; one without any wires nothing and is shown as {@code expected}. */
    Module read(String name, String expected) {
        Path moduleDir = dir.resolve(name);
        for (String candidate : new String[]{MavenPom.FILE_NAME, "build.gradle.kts", "build.gradle"}) {
            if (Files.isRegularFile(moduleDir.resolve(candidate))) {
                BuildFile own =
                    BuildFile.of(candidate, DoctorCommand.tryRead(moduleDir.resolve(candidate)).orElse(""));
                return new Module(name, name + "/" + candidate, own.wiresProcessor(), own.hasAnnotations());
            }
        }
        return new Module(name, name + "/" + expected, false, false);
    }

    /** {@code module} with what its Maven parents wire, an aggregator below the root included (#1322). */
    Module withParents(Module module) {
        Module wired = module;
        Optional<Path> parent = parentPom(dir.resolve(module.file()));
        for (int depth = 0; depth < MAX_POM_DEPTH && parent.isPresent(); depth++) {
            MavenPom pom = readPom(parent.get());
            wired = wired.inheriting(pom.wiresProcessor(), pom.passesAnnotationsOn());
            parent = parentPom(parent.get());
        }
        return wired;
    }

    /**
     * The pom that {@code pom} names as its parent, when it is the one at its {@code relativePath}.
     * Maven compares the two the same way: a framework's parent without a {@code relativePath} points
     * at the aggregator above by default, and nothing is inherited from that one.
     */
    private static Optional<Path> parentPom(Path pom) {
        Optional<MavenPom.Parent> parent = readPom(pom).parent();
        if (parent.isEmpty() || parent.get().relativePath().isEmpty()) {
            return Optional.empty();
        }
        try {
            Path named = pom.resolveSibling(parent.get().relativePath()).normalize();
            Path file = Files.isDirectory(named) ? named.resolve(MavenPom.FILE_NAME) : named;
            String artifact = readPom(file).artifactId();
            return !artifact.isEmpty() && artifact.equals(parent.get().artifactId())
                ? Optional.of(file) : Optional.empty();
        } catch (InvalidPathException unreadable) {
            return Optional.empty();
        }
    }

    /** The pom at {@code file}, or an empty one when it cannot be read. */
    private static MavenPom readPom(Path file) {
        return new MavenPom(DoctorCommand.tryRead(file).orElse(""));
    }

    /**
     * Whether any Java, Kotlin or Groovy source under the module's {@code src} imports the
     * annotations; true when the sources cannot be listed, so that its wiring is still checked.
     */
    boolean usesAnnotations(Module module) {
        Path src = dir.resolve(module.name()).resolve("src");
        if (!Files.isDirectory(src)) {
            return false;
        }
        try (Stream<Path> files = Files.walk(src)) {
            return files.filter(Files::isRegularFile).filter(BuildModules::isSource)
                .anyMatch(f -> DoctorCommand.tryRead(f).map(t -> t.contains("se.deversity.vibetags.annotations")).orElse(false));
        } catch (IOException | UncheckedIOException e) {
            return true;
        }
    }

    private static boolean isSource(Path file) {
        String name = String.valueOf(file.getFileName());
        return name.endsWith(".java") || name.endsWith(".kt") || name.endsWith(".groovy");
    }
}
