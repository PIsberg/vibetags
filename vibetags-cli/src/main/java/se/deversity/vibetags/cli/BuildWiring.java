package se.deversity.vibetags.cli;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Doctor's reading of the build: whether the processor regenerates the guardrail files and whether
 * the annotations are there to compile against, in one build file or module by module in a reactor.
 * Build files are read as text, so wiring that lives elsewhere (a convention plugin) is not seen.
 */
final class BuildWiring {

    private static final String ANNOTATIONS = "vibetags-annotations";
    private static final String POM = "pom.xml";

    /** Poms followed down into modules or up into parents; a cycle between them ends here. */
    private static final int MAX_POM_DEPTH = 8;

    private static final Pattern XML_COMMENT = Pattern.compile("<!--.*?-->", Pattern.DOTALL);

    /** Sections whose {@code <dependency>} entries never reach the compile classpath. */
    private static final Pattern NOT_ON_CLASSPATH = Pattern.compile(
        "<(build|dependencyManagement)>.*?</\\1>", Pattern.DOTALL);

    private static final Pattern MAVEN_DEPENDENCY = Pattern.compile(
        "<dependency>(.*?)</dependency>", Pattern.DOTALL);

    private static final Pattern GRADLE_COMPILE_PROCESSOR = Pattern.compile(
        "(?:^|[{;])\\s*\"?(compileOnly|compileOnlyApi|implementation|api)\"?[\\s(][^\\n;]*vibetags-processor",
        Pattern.MULTILINE);

    private static final Pattern MAVEN_MODULE = Pattern.compile("<module>\\s*([^<]+?)\\s*</module>");

    private static final Pattern MAVEN_PARENT = Pattern.compile("<parent>(.*?)</parent>", Pattern.DOTALL);

    private static final Pattern MAVEN_ARTIFACT_ID = Pattern.compile("<artifactId>\\s*([^<]+?)\\s*</artifactId>");

    /** Group 1 is absent or empty when the parent comes from a repository instead of a directory. */
    private static final Pattern MAVEN_RELATIVE_PATH = Pattern.compile(
        "<relativePath>\\s*([^<]*?)\\s*</relativePath>|<relativePath\\s*/>");

    private static final Pattern DEPENDENCY_MANAGEMENT = Pattern.compile(
        "<dependencyManagement>.*?</dependencyManagement>", Pattern.DOTALL);

    /**
     * An {@code include} and its arguments, which may span lines: everything up to the closing
     * parenthesis, or in the Groovy form without one, every line that ends in a comma and the line
     * after it.
     */
    private static final Pattern GRADLE_INCLUDE = Pattern.compile(
        "^\\s*include\\b\\s*(\\([^)]*\\)|(?:[^\\n]*,[ \\t]*\\r?\\n)*[^\\n]*)", Pattern.MULTILINE);

    private static final Pattern QUOTED = Pattern.compile("[\"']([^\"']+)[\"']");

    private final PrintStream out;
    private final Path dir;
    private final List<String> problems = new ArrayList<>();

    BuildWiring(PrintStream out, Path dir) {
        this.out = out;
        this.dir = dir;
    }

    /** What one module's build file wires by itself; {@code file} is the one read, or the one expected. */
    private record Module(String name, String file, boolean processor, boolean annotations) {
    }

    /** Prints what {@code buildFile}, and each module it lists, wires; returns what needs action. */
    List<String> check(String buildFile) {
        Optional<String> read = DoctorCommand.tryRead(dir.resolve(buildFile));
        if (read.isEmpty()) {
            out.println("processor wired: unknown — could not read " + buildFile);
            out.println("annotations dep: unknown — could not read " + buildFile);
            problems.add("could not read " + buildFile + " (permissions? not UTF-8?) — "
                + "doctor cannot verify the build wiring");
            return List.copyOf(problems);
        }
        String text = read.get();
        List<String> modules = buildFile.equals(POM) ? mavenModules(text) : gradleProjects();
        if (modules.isEmpty()) {
            checkSingleBuild(buildFile, text);
        } else {
            checkReactor(buildFile, text, modules);
        }
        return List.copyOf(problems);
    }

    private void checkSingleBuild(String buildFile, String text) {
        // A KSP build wires vibetags-ksp in the processor's place: it runs the same processor
        // behind a KSP front end, since KSP cannot load a JSR 269 processor (#496).
        boolean ksp = text.contains("vibetags-ksp");
        boolean processor = ksp || text.contains("vibetags-processor");
        boolean declared = text.contains(ANNOTATIONS);
        boolean transitive = !declared && processorOnCompileClasspath(buildFile, text);
        boolean annotations = declared || transitive;
        out.println("processor wired: " + (processor ? (ksp ? "yes (vibetags-ksp)" : "yes")
            : "NO — not found in " + buildFile));
        out.println("annotations dep: " + (declared ? "yes"
            : transitive ? "yes (through the vibetags-processor dependency)"
            : "NO — not found in " + buildFile));
        if (!processor) {
            problems.add("neither vibetags-processor nor vibetags-ksp is in " + buildFile
                + " — nothing regenerates the guardrail files (see the README install snippet)");
        }
        if (!annotations) {
            problems.add("vibetags-annotations is not in " + buildFile
                + " — the @AI* annotations will not compile");
        }
    }

    /** Directories the Maven root lists, relative to {@code dir}, nested aggregators included. */
    private List<String> mavenModules(String text) {
        List<String> found = new ArrayList<>();
        collectMavenModules("", text, found, 0);
        return found;
    }

    /** Maven {@code <modules>}, profile-scoped ones included, followed into nested aggregators. */
    private void collectMavenModules(String base, String pom, List<String> found, int depth) {
        if (depth > MAX_POM_DEPTH) {
            return;
        }
        Matcher module = MAVEN_MODULE.matcher(withoutComments(pom));
        while (module.find()) {
            String path = (base.isEmpty() ? "" : base + "/") + module.group(1).replace('\\', '/')
                .replaceFirst("/pom\\.xml$", "");
            if (found.contains(path)) {
                continue;
            }
            found.add(path);
            DoctorCommand.tryRead(dir.resolve(path).resolve(POM))
                .ifPresent(child -> collectMavenModules(path, child, found, depth + 1));
        }
    }

    /** Directories the first readable Gradle settings file includes, relative to {@code dir}. */
    private List<String> gradleProjects() {
        for (String settings : new String[]{"settings.gradle.kts", "settings.gradle"}) {
            Optional<String> read = DoctorCommand.tryRead(dir.resolve(settings));
            if (read.isPresent()) {
                return includedProjects(stripLineComments(read.get()));
            }
        }
        return List.of();
    }

    private static List<String> includedProjects(String settings) {
        Set<String> found = new LinkedHashSet<>();
        Matcher include = GRADLE_INCLUDE.matcher(settings);
        while (include.find()) {
            Matcher name = QUOTED.matcher(include.group(1));
            while (name.find()) {
                // ":tools:cli" is the directory tools/cli
                String path = String.join("/", Arrays.stream(name.group(1).split(":"))
                    .filter(segment -> !segment.isBlank()).toList());
                if (!path.isBlank()) {
                    found.add(path);
                }
            }
        }
        return List.copyOf(found);
    }

    private static String stripLineComments(String gradle) {
        return gradle.replaceAll("(?m)//.*$", "");
    }

    /**
     * A reactor is wired module by module (#929): the root pom often only manages the processor,
     * and its modules declare it. Each module whose sources import the annotations needs the
     * processor wired, in its own build file or inherited from the root or a parent pom, and the
     * annotations on its compile classpath. A module that imports none needs neither, and a processor that is only
     * managed wires nothing.
     */
    private void checkReactor(String rootFile, String rootText, List<String> modules) {
        boolean maven = rootFile.equals(POM);
        boolean rootProcessor = mentionsProcessor(maven ? effectiveMaven(rootText) : stripLineComments(rootText));
        boolean rootAnnotations = annotationsReachModules(rootFile, rootText);
        out.println("reactor:         " + modules.size() + " module(s) listed in "
            + (maven ? rootFile : "the Gradle settings file"));

        List<Module> all = modules.stream().map(name -> read(name, maven ? POM : "build.gradle")).toList();
        List<Module> using = all.stream().filter(m -> importsAnnotations(dir.resolve(m.name()))).toList();
        if (using.isEmpty()) {
            reportUnusedReactor(rootFile, rootProcessor || all.stream().anyMatch(Module::processor));
            return;
        }
        int unwired = 0;
        for (Module module : using) {
            Module own = withParents(module);
            Module inherited = new Module(own.name(), own.file(), own.processor() || rootProcessor,
                own.annotations() || rootAnnotations);
            if (!reportModule(inherited, rootFile)) {
                unwired++;
            }
        }
        out.println("modules:         " + using.size() + " use the annotations, "
            + (unwired == 0 ? "all wired" : unwired + " not wired"));
    }

    /** {@code module} with what its Maven parents wire, an aggregator below the root included (#1322). */
    private Module withParents(Module module) {
        boolean processor = module.processor();
        boolean annotations = module.annotations();
        Optional<Path> parent = parentPom(dir.resolve(module.file()));
        for (int depth = 0; depth < MAX_POM_DEPTH && parent.isPresent(); depth++) {
            String text = DoctorCommand.tryRead(parent.get()).orElse("");
            processor |= mentionsProcessor(effectiveMaven(text));
            annotations |= annotationsReachModules(POM, text);
            parent = parentPom(parent.get());
        }
        return new Module(module.name(), module.file(), processor, annotations);
    }

    /**
     * The pom that {@code pom} names as its parent, when it is the one at its {@code relativePath}.
     * Maven compares the two the same way: a framework's parent without a {@code relativePath} points
     * at the aggregator above by default, and nothing is inherited from that one.
     */
    private static Optional<Path> parentPom(Path pom) {
        Matcher parent = MAVEN_PARENT.matcher(withoutComments(DoctorCommand.tryRead(pom).orElse("")));
        if (!parent.find()) {
            return Optional.empty();
        }
        Matcher written = MAVEN_RELATIVE_PATH.matcher(parent.group(1));
        String relative = "../" + POM;
        if (written.find()) {
            relative = written.group(1) == null ? "" : written.group(1);
        }
        if (relative.isEmpty()) {
            return Optional.empty();
        }
        try {
            Path named = pom.resolveSibling(relative).normalize();
            Path file = Files.isDirectory(named) ? named.resolve(POM) : named;
            String text = withoutComments(DoctorCommand.tryRead(file).orElse(""));
            Optional<String> artifact = artifactId(MAVEN_PARENT.matcher(text).replaceAll(""));
            return artifact.isPresent() && artifact.equals(artifactId(parent.group(1)))
                ? Optional.of(file) : Optional.empty();
        } catch (InvalidPathException unreadable) {
            return Optional.empty();
        }
    }

    private static Optional<String> artifactId(String pom) {
        Matcher artifact = MAVEN_ARTIFACT_ID.matcher(pom);
        return artifact.find() ? Optional.of(artifact.group(1)) : Optional.empty();
    }

    private static String withoutComments(String pom) {
        return XML_COMMENT.matcher(pom).replaceAll("");
    }

    /** A reactor whose modules use no annotations needs only a processor somewhere. */
    private void reportUnusedReactor(String rootFile, boolean anyProcessor) {
        out.println("modules:         none imports the annotations");
        if (!anyProcessor) {
            problems.add("neither vibetags-processor nor vibetags-ksp is wired in " + rootFile
                + " or any module — nothing regenerates the guardrail files (see the README install snippet)");
        }
    }

    /** Whether the root puts the annotations on the compile classpath its modules inherit. */
    private static boolean annotationsReachModules(String rootFile, String rootText) {
        if (rootFile.equals(POM)) {
            return NOT_ON_CLASSPATH.matcher(effectiveMaven(rootText)).replaceAll("").contains(ANNOTATIONS)
                || processorOnCompileClasspath(rootFile, rootText);
        }
        String effective = stripLineComments(rootText);
        return effective.contains(ANNOTATIONS) || processorOnCompileClasspath(rootFile, effective);
    }

    /** Reads the module's own build file; one without any wires nothing and is shown as {@code expected}. */
    private Module read(String name, String expected) {
        Path moduleDir = dir.resolve(name);
        for (String candidate : new String[]{POM, "build.gradle.kts", "build.gradle"}) {
            if (Files.isRegularFile(moduleDir.resolve(candidate))) {
                String text = DoctorCommand.tryRead(moduleDir.resolve(candidate)).orElse("");
                String effective = candidate.equals(POM) ? effectiveMaven(text) : stripLineComments(text);
                return new Module(name, name + "/" + candidate, mentionsProcessor(effective),
                    effective.contains(ANNOTATIONS) || processorOnCompileClasspath(candidate, text));
            }
        }
        return new Module(name, name + "/" + expected, false, false);
    }

    /** Adds a finding for each artifact a module using the annotations lacks; true when it lacks none. */
    private boolean reportModule(Module module, String rootFile) {
        if (!module.processor()) {
            problems.add("module " + module.name() + ": neither vibetags-processor nor vibetags-ksp is in "
                + module.file() + " or the root " + rootFile + " — nothing regenerates its guardrails");
        }
        if (!module.annotations()) {
            problems.add("module " + module.name() + ": vibetags-annotations is not in " + module.file()
                + " — its @AI* annotations will not compile");
        }
        return module.processor() && module.annotations();
    }

    /** A Maven build file with comments and managed dependencies removed: what actually wires. */
    private static String effectiveMaven(String pom) {
        return DEPENDENCY_MANAGEMENT.matcher(withoutComments(pom)).replaceAll("");
    }

    private static boolean mentionsProcessor(String effective) {
        return effective.contains("vibetags-processor") || effective.contains("vibetags-ksp");
    }

    /** Whether any Java, Kotlin or Groovy source under the module's {@code src} imports the annotations. */
    private static boolean importsAnnotations(Path moduleDir) {
        Path src = moduleDir.resolve("src");
        if (!Files.isDirectory(src)) {
            return false;
        }
        try (Stream<Path> files = Files.walk(src)) {
            return files.filter(Files::isRegularFile)
                .filter(f -> {
                    String name = String.valueOf(f.getFileName());
                    return name.endsWith(".java") || name.endsWith(".kt") || name.endsWith(".groovy");
                })
                .anyMatch(f -> DoctorCommand.tryRead(f).map(t -> t.contains("se.deversity.vibetags.annotations")).orElse(false));
        } catch (IOException | java.io.UncheckedIOException e) {
            return true;
        }
    }

    /**
     * Whether the build puts vibetags-processor on the main compile classpath, which brings
     * vibetags-annotations along: the processor's pom declares it as a compile dependency, kept for
     * builds wired before the two were split. A processor reached only through
     * {@code annotationProcessorPaths} or Gradle's {@code annotationProcessor} brings nothing to
     * compile against, nor does a {@code test} or {@code runtime} scope.
     */
    private static boolean processorOnCompileClasspath(String buildFile, String text) {
        if (!buildFile.equals(POM)) {
            return GRADLE_COMPILE_PROCESSOR.matcher(stripLineComments(text)).find();
        }
        String scanned = NOT_ON_CLASSPATH.matcher(withoutComments(text)).replaceAll("");
        Matcher dependency = MAVEN_DEPENDENCY.matcher(scanned);
        while (dependency.find()) {
            String body = dependency.group(1);
            if (body.contains("<artifactId>vibetags-processor</artifactId>")
                    && !body.contains("<scope>test</scope>")
                    && !body.contains("<scope>runtime</scope>")) {
                return true;
            }
        }
        return false;
    }
}
