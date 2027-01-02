package se.deversity.vibetags.cli;

import se.deversity.vibetags.processor.internal.MarkerLines;
import se.deversity.vibetags.processor.internal.GuardrailFileWriter;
import se.deversity.vibetags.processor.internal.PathStrings;
import se.deversity.vibetags.processor.internal.ServiceRegistry;
import se.deversity.vibetags.processor.internal.validation.YamlOptInRule;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * {@code vibetags doctor} — reports the project's VibeTags health without compiling anything.
 *
 * <p>Checks, in order: which build tool the directory uses, whether the processor and the
 * annotations artifact are wired into it ({@link BuildWiring}), which platforms are active (same file-existence
 * resolution the processor runs, via {@link ServiceRegistry}), and whether every active
 * marker file still carries a balanced {@code VIBETAGS-START} / {@code VIBETAGS-END} pair.
 * Exit code 0 means healthy; 1 means at least one finding needs action.
 *
 * <p>A file doctor cannot read (permissions, not UTF-8) is a finding, never a silent pass:
 * "could not check" reported as "checked, fine" is the one lie a health tool must not tell.
 */
final class DoctorCommand {

    private final PrintStream out;
    private final Path dir;
    private final List<Path> classpath;
    private final List<String> problems = new ArrayList<>();
    private final ProjectSources sources;

    /**
     * @param classpath jars and class directories to read Kotlin value classes from, for value
     *                  classes declared in a dependency or a module outside {@code dir}; may be empty
     */
    DoctorCommand(PrintStream out, Path dir, List<Path> classpath) {
        this.out = out;
        this.dir = dir;
        this.classpath = List.copyOf(classpath);
        this.sources = new ProjectSources(dir, problems);
    }

    int run() {
        out.println("vibetags doctor — " + dir);

        detectBuildFile().ifPresent(buildFile -> problems.addAll(new BuildWiring(out, dir).check(buildFile)));
        Set<String> active = checkActivePlatforms();
        checkMarkers(active);
        checkGroovyFieldGuardrails();
        checkKotlinValueClassGuardrails();

        out.println();
        if (problems.isEmpty()) {
            out.println("result: healthy");
            return 0;
        }
        out.println("result: " + problems.size() + " finding(s) need action:");
        problems.forEach(p -> out.println("  - " + p));
        return 1;
    }

    /** The build file doctor will grep for wiring, or empty when none is recognised. */
    private Optional<String> detectBuildFile() {
        // A Gradle multi-project needs no root build file: the settings file alone lists the projects.
        for (String candidate : new String[]{"pom.xml", "build.gradle", "build.gradle.kts",
                "settings.gradle.kts", "settings.gradle"}) {
            if (Files.isRegularFile(dir.resolve(candidate))) {
                out.println("build tool:      " + candidate);
                return Optional.of(candidate);
            }
        }
        out.println("build tool:      none recognised (no pom.xml or build.gradle[.kts])");
        problems.add("no build file found — doctor can only check opt-in files here");
        return Optional.empty();
    }

    private Set<String> checkActivePlatforms() {
        Map<String, Path> serviceFiles = ServiceRegistry.buildServiceFileMap(dir);
        Set<String> active = new TreeSet<>(ServiceRegistry.resolveActiveServices(serviceFiles));
        explainBlockedYaml(serviceFiles);
        if (active.isEmpty()) {
            out.println("active platforms: none");
            problems.add("no opt-in files present — run `vibetags init --platforms <key,...>` "
                + "(file presence is the opt-in; the processor never creates files itself)");
            return active;
        }
        out.println("active platforms (" + active.size() + "):");
        active.forEach(key -> out.println("  " + key + " -> " + dir.relativize(serviceFiles.get(key))));

        // Mirror of the processor's AGENTS.md sole-file rule, so doctor explains the one case
        // that reliably surprises people: the file exists but is deliberately not managed.
        Path agents = serviceFiles.get("codex");
        if (agents != null && Files.exists(agents) && !active.contains("codex")) {
            out.println("note: AGENTS.md exists but is treated as a hand-authored pointer "
                + "(other AI config files are present); paste a VIBETAGS-START/END pair into it "
                + "to have VibeTags manage it");
        }
        return active;
    }

    /**
     * Names each YAML file that is present and deliberately not written, for the same reason the
     * processor warns about it: presence is the opt-in, so silence would read as a broken install.
     * A note, unless an earlier build's block is still in the file, which is what breaks it, and
     * nothing when the same tool gets the guardrails from another file that is opted in.
     */
    private void explainBlockedYaml(Map<String, Path> serviceFiles) {
        serviceFiles.forEach((key, path) -> {
            YamlOptInRule.Reason reason = ServiceRegistry.blockedBy(key, path);
            if (reason == null) {
                return;
            }
            boolean hasBlock = tryRead(path).map(YamlOptInRule::carriesBlock).orElse(false);
            if (!hasBlock && ServiceRegistry.servedElsewhere(reason, serviceFiles)) {
                return;
            }
            String message = YamlOptInRule.message(reason, PathStrings.relative(dir, path), hasBlock);
            if (hasBlock) {
                problems.add(message);
            } else {
                out.println("note: " + message);
            }
        });
    }

    /**
     * A marker file with a START but no END (or the reverse) is how a half-lost merge or a
     * hand edit silently turns partial regeneration into whole-file confusion — the exact
     * state the writer refuses to touch. Only balanced-or-absent passes, and only a file
     * that could actually be read counts as checked.
     */
    private void checkMarkers(Set<String> active) {
        Map<String, Path> serviceFiles = ServiceRegistry.buildServiceFileMap(dir);
        int broken = 0;
        for (String key : active) {
            // active is resolveActiveServices(serviceFiles), so it can only name keys this map
            // has. ServiceRegistryKeyParityTest pins the wider version of the same invariant.
            Path path = Objects.requireNonNull(serviceFiles.get(key),
                "active service " + key + " has no path in buildServiceFileMap");
            if (!Files.isRegularFile(path)) {
                continue;
            }
            Optional<String> read = tryRead(path);
            if (read.isEmpty()) {
                broken++;
                problems.add("could not read " + dir.relativize(path)
                    + " (permissions? not UTF-8?) — marker state unknown, and the writer must "
                    + "be able to read this file to preserve hand-authored content around the block");
                continue;
            }
            String text = read.get();
            // The writer's own reading of the pair, not whether each literal appears somewhere:
            // an end above the start, or an example pair in a fence, fooled a contains() check (#919).
            boolean brokenMd = MarkerLines.hasBrokenMarkers(text,
                GuardrailFileWriter.MARKER_START_MD, GuardrailFileWriter.MARKER_END_MD);
            boolean brokenHash = MarkerLines.hasBrokenMarkers(text,
                GuardrailFileWriter.MARKER_START_HASH, GuardrailFileWriter.MARKER_END_HASH);
            if (brokenMd || brokenHash) {
                broken++;
                problems.add("unbalanced VIBETAGS markers in " + dir.relativize(path)
                    + " — restore the missing marker (or delete both and recompile) before "
                    + "the next build, or hand-authored content around the block is at risk");
            }
        }
        out.println("markers:         "
            + (broken == 0 ? "all intact" : broken + " file(s) unbalanced or unreadable"));
    }

    /**
     * Field-level guardrails in Groovy sources are silently dropped: groovyc's Java stubs carry
     * the class, its constructors, methods and parameters — and no fields at all — so every
     * {@code ElementType.FIELD} annotation ({@code @AIPrivacy} included, a safety-tier guardrail)
     * generates nothing while the build stays green
     * (<a href="https://github.com/PIsberg/vibetags/issues/494">issue #494</a>). The processor
     * cannot warn: the annotation never reaches it. Doctor can still read the {@code .groovy}
     * source, so this is the tool that names the specific annotations being lost, without adding
     * a diagnostic to anyone's build. {@link GroovyFieldScan} does the reading.
     */
    private void checkGroovyFieldGuardrails() {
        List<Path> files = sources.endingWith(".groovy");
        if (files.isEmpty()) {
            return;
        }
        List<String> dropped = new ArrayList<>();
        for (Path file : files) {
            Optional<String> read = tryRead(file);
            if (read.isEmpty()) {
                problems.add("could not read " + dir.relativize(file)
                    + " (permissions? not UTF-8?) — cannot check it for field-level guardrails");
                continue;
            }
            dropped.addAll(GroovyFieldScan.dropped(dir.relativize(file).toString(), read.get()));
        }
        out.println("groovy sources:  " + files.size() + " file(s); "
            + (dropped.isEmpty()
                ? "no field-level guardrails found"
                : dropped.size() + " field-level guardrail(s) will be dropped by groovyc"));
        problems.addAll(dropped);
    }

    /**
     * Kotlin declarations whose JVM name a value class mangles are left out of kapt's Java stubs, so
     * their guardrails, and their parameters' guardrails, generate nothing while the build stays
     * green (<a href="https://github.com/PIsberg/vibetags/issues/681">#681</a>; the shapes measured
     * in <a href="https://github.com/PIsberg/vibetags/issues/692">#692</a>). The processor cannot
     * warn, for the same reason as the Groovy fields above. {@link KotlinValueClassScan} reads the
     * {@code .kt} sources instead, as a heuristic that prefers a miss to a false finding, and doctor
     * says so on every run so that "none found" is not read as "none lost"
     * (<a href="https://github.com/PIsberg/vibetags/issues/688">#688</a>).
     */
    private void checkKotlinValueClassGuardrails() {
        List<Path> files = sources.endingWith(".kt");
        if (files.isEmpty()) {
            return;
        }
        // -Xjvm-expose-boxed gives value-class functions a boxed, unmangled variant, which kapt's stub
        // carries, so under a build file passing it only what the option does not expose is reported
        // (#692). The option set somewhere doctor does not read, a convention plugin, is not seen.
        List<Path> buildFiles = new ArrayList<>(sources.endingWith("pom.xml"));
        buildFiles.addAll(sources.endingWith("build.gradle"));
        buildFiles.addAll(sources.endingWith("build.gradle.kts"));
        List<Path> exposeBoxedRoots = new ArrayList<>();
        for (Path buildFile : buildFiles) {
            if (tryRead(buildFile).map(text -> text.contains("-Xjvm-expose-boxed")).orElse(false)) {
                exposeBoxedRoots.add(Objects.requireNonNull(buildFile.toAbsolutePath().getParent(),
                    "a build file found under --dir has a parent directory"));
                out.println("kotlin option:   " + dir.relativize(buildFile) + " passes -Xjvm-expose-boxed; "
                    + "under it only suspend, open, abstract and interface members, value-class "
                    + "secondary constructors, and declarations in anonymous objects, enum entry bodies and "
                    + "local classes are reported");
            }
        }
        List<KotlinValueClassScan.Source> readable = new ArrayList<>();
        for (Path file : files) {
            Optional<String> read = tryRead(file);
            if (read.isEmpty()) {
                problems.add("could not read " + dir.relativize(file)
                    + " (permissions? not UTF-8?): cannot check it for guardrails on value-class declarations");
                continue;
            }
            Path absolute = file.toAbsolutePath();
            boolean exposeBoxed = exposeBoxedRoots.stream().anyMatch(absolute::startsWith);
            readable.add(new KotlinValueClassScan.Source(dir.relativize(file).toString(), read.get(), exposeBoxed));
        }
        Set<String> fromClasspath = Set.of();
        if (!classpath.isEmpty()) {
            JvmInlineClasses.Result result = JvmInlineClasses.read(classpath);
            fromClasspath = result.valueClasses();
            problems.addAll(result.problems());
            out.println("kotlin classpath: " + classpath.size() + " entr" + (classpath.size() == 1 ? "y" : "ies")
                + ", " + result.classFiles() + " class file(s) read, " + fromClasspath.size()
                + " value class(es) found");
        }
        KotlinValueClassScan.Report report = KotlinValueClassScan.scan(readable, fromClasspath);
        List<String> lost = report.findings();
        out.println("kotlin sources:  " + files.size() + " file(s), " + report.declaredValueClasses()
            + " value class(es) declared; "
            + (lost.isEmpty()
                ? "no guardrails found on declarations kapt drops"
                : lost.size() + " declaration(s) whose guardrails kapt will drop"));
        out.println("note: the Kotlin value-class check is a heuristic source scan. It sees value "
            + "classes declared under this directory"
            + (classpath.isEmpty() ? "" : " or in the --classpath entries")
            + " plus UByte, UShort, UInt, ULong and kotlin.time.Duration; one declared elsewhere"
            + (classpath.isEmpty()
                ? " (another module or a dependency: pass the compile classpath with --classpath to see those)"
                : "")
            + ", or reached through a typealias, is not seen, so no finding here is not proof that "
            + "nothing is lost");
        problems.addAll(lost);
    }

    /** The file's text, or empty when it cannot be read as UTF-8. */
    static Optional<String> tryRead(Path path) {
        try {
            return Optional.of(Files.readString(path));
        } catch (IOException e) {
            return Optional.empty();
        }
    }
}
