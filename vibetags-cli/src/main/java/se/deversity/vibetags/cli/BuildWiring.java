package se.deversity.vibetags.cli;

import se.deversity.vibetags.cli.BuildModules.Module;

import java.io.PrintStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Doctor's reading of the build: whether the processor regenerates the guardrail files and whether
 * the annotations are there to compile against, in one build file or module by module in a reactor.
 * {@link BuildModules} finds the modules and {@link BuildFile} reads a build file; this class says what
 * is missing where.
 */
final class BuildWiring {

    private final PrintStream out;
    private final Path dir;
    private final BuildModules modules;
    private final List<String> problems = new ArrayList<>();

    BuildWiring(PrintStream out, Path dir) {
        this.out = out;
        this.dir = dir;
        this.modules = new BuildModules(dir, problems);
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
        List<String> listed = modules.listedIn(buildFile, text);
        if (listed.isEmpty()) {
            checkSingleBuild(buildFile, text);
        } else {
            checkReactor(buildFile, text, listed);
        }
        return List.copyOf(problems);
    }

    private void checkSingleBuild(String buildFile, String text) {
        // A KSP build wires vibetags-ksp in the processor's place: it runs the same processor
        // behind a KSP front end, since KSP cannot load a JSR 269 processor (#496).
        BuildFile build = BuildFile.of(buildFile, text);
        boolean processor = build.wiresProcessor();
        boolean annotations = build.hasAnnotations();
        out.println("processor wired: " + (processor
            ? build.names(BuildFile.KSP) ? "yes (vibetags-ksp)" : "yes"
            : "NO — not found in " + buildFile));
        out.println("annotations dep: " + (annotations
            ? build.names(BuildFile.ANNOTATIONS) ? "yes" : "yes (through the vibetags-processor dependency)"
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

    /**
     * A reactor is wired module by module (#929): the root pom often only manages the processor,
     * and its modules declare it. Each module whose sources import the annotations needs the
     * processor wired, in its own build file or inherited from the root or a parent pom, and the
     * annotations on its compile classpath. A module that imports none needs neither, and a processor
     * that is only managed wires nothing. A Gradle root can have sources of its own and is then one of
     * the modules (#1342); a Maven root that lists modules has {@code pom} packaging and none.
     */
    private void checkReactor(String rootFile, String rootText, List<String> listed) {
        BuildFile root = BuildFile.of(rootFile, rootText);
        boolean maven = root instanceof MavenPom;
        out.println("reactor:         " + listed.size() + " module(s) listed in "
            + (maven ? rootFile : "the Gradle settings file"));

        listed.stream().filter(name -> !modules.exists(name)).forEach(name ->
            out.println("note: module " + name + ": no such directory, so it was not checked"));

        List<Module> all = new ArrayList<>();
        if (!maven) {
            all.add(new Module(BuildModules.ROOT, rootFile, root.wiresProcessor(), root.hasAnnotations()));
        }
        listed.forEach(name -> all.add(modules.read(name, maven ? MavenPom.FILE_NAME : "build.gradle")));
        List<Module> using = all.stream().filter(modules::usesAnnotations).toList();
        if (using.isEmpty()) {
            reportUnusedReactor(rootFile, root.wiresProcessor() || all.stream().anyMatch(Module::processor));
            return;
        }
        int unwired = 0;
        for (Module module : using) {
            Module inherited =
                modules.withParents(module).inheriting(root.wiresProcessor(), root.passesAnnotationsOn());
            if (!reportModule(inherited, rootFile)) {
                unwired++;
            }
        }
        out.println("modules:         " + using.size() + " use the annotations, "
            + (unwired == 0 ? "all wired" : unwired + " not wired"));
    }

    /** A reactor whose modules use no annotations needs only a processor somewhere. */
    private void reportUnusedReactor(String rootFile, boolean anyProcessor) {
        out.println("modules:         none imports the annotations");
        if (!anyProcessor) {
            problems.add("neither vibetags-processor nor vibetags-ksp is wired in " + rootFile
                + " or any module — nothing regenerates the guardrail files (see the README install snippet)");
        }
    }

    /** Adds a finding for each artifact a module using the annotations lacks; true when it lacks none. */
    private boolean reportModule(Module module, String rootFile) {
        boolean isRoot = module.name().equals(BuildModules.ROOT);
        String name = isRoot ? "root project" : "module " + module.name();
        if (!module.processor()) {
            problems.add(name + ": neither vibetags-processor nor vibetags-ksp is in " + module.file()
                + (isRoot ? "" : " or the root " + rootFile) + " — nothing regenerates its guardrails");
        }
        if (!module.annotations()) {
            problems.add(name + ": vibetags-annotations is not in " + module.file()
                + " — its @AI* annotations will not compile");
        }
        return module.processor() && module.annotations();
    }
}
