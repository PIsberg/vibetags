package se.deversity.vibetags.processor.internal;

import org.jspecify.annotations.Nullable;
import se.deversity.vibetags.annotations.AICore;
import se.deversity.vibetags.annotations.AILocked;

import javax.lang.model.element.Element;
import javax.lang.model.element.PackageElement;
import javax.lang.model.util.Elements;
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitOption;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Tells a compilation that was shown <em>all</em> of a module's sources from one that was shown
 * some of them.
 *
 * <p>The difference is the whole of a reported data-loss bug. Gradle's incremental
 * Java compilation hands javac only the sources it thinks changed. VibeTags is declared
 * {@code aggregating}, but Gradle can only find the files an aggregating processor cares about
 * through {@code CLASS}/{@code RUNTIME} annotations, and every VibeTags annotation is
 * {@code SOURCE} (invariant 5) — so Gradle recompiles the one edited file and nothing else.
 * The processor then saw one annotated element where the last build had twelve, wrote the
 * module's sidecar from that one, swept every scoped rule file it could not account for, and
 * rewrote {@code CLAUDE.md} with only the survivor. Twenty-two committed files were deleted and
 * twenty-seven lines cut, exit code 0, nothing on the console.
 *
 * <p>The judgement here is deliberately <em>evidence</em>, not arithmetic — the same rule issue
 * #383 settled for a cold reactor, applied inside one module. Two independent facts have to hold
 * before a round is called partial:
 *
 * <ol>
 *   <li><b>Something recorded is missing.</b> A sidecar describing this compilation's own source
 *       tree names elements this round did not produce. On its own this proves nothing: deleting
 *       an annotation looks exactly the same.</li>
 *   <li><b>An unread source explains it.</b> Under a source root this compilation actually
 *       compiled from, there is a {@code .java} file it did <em>not</em> compile which names the
 *       VibeTags annotation package. That file's guardrails cannot be in this round's output for
 *       one reason only: the round never read it. Failing that, for the elements this module's
 *       own sidecar recorded, anywhere under that sidecar's module directory, an uncompiled
 *       {@code .java} file that names the package and declares the very type a missing
 *       element belongs to: a second source root of the same source set ({@code src/main/extra},
 *       added by build-helper or a Gradle {@code srcDir}) that the round compiled nothing from is
 *       otherwise never looked at, and its elements read as deleted (#1060). The same search
 *       runs over the source roots that sidecar recorded, which is what reaches a second root
 *       outside the module directory ({@code ../shared/src}, #1065).</li>
 * </ol>
 *
 * <p>Each condition alone has a false positive the other removes. A source excluded from
 * compilation but carrying annotations satisfies (2) on every build, and would stop VibeTags
 * writing for good — but it contributes no element, so (1) never fires for it. An annotation
 * genuinely deleted, or a whole annotated class deleted, satisfies (1) — but the file was
 * compiled, or is gone from disk, so (2) does not hold and the ordinary sweep still removes its
 * rules. That last case is the one worth protecting: a guard that refused every removal would
 * trade silent deletion for guardrails that can never be retired.
 *
 * <p>(1) reads sidecars that already record element ids, and (2) reads the working tree plus one
 * thing persisted for it: the source roots a full round compiled from, which the processor stores
 * in the sidecar ({@link #sourceRootsRelativeTo(Path)}, a reserved key older readers skip). A build with in-memory sources (a JSR 199 string, most of
 * this repository's own tests) resolves no source root at all and is therefore never partial,
 * which is also what keeps the cost at zero on the healthy path — the walk in (2) only runs once
 * (1) has already found something missing.
 */
@AICore(
    sensitivity = "high",
    note = "Both conditions in unreadAnnotatedSources are load-bearing and neither may be dropped as redundant: without the missing-element check an excluded-but-annotated source stops VibeTags writing for good, and without the unread-source check a genuinely deleted annotation can never have its rule file retired"
)
public final class PartialRoundDetector {

    /**
     * The import every annotated Java source must contain, whether it imports the annotations by
     * name, by wildcard, or writes them fully qualified. There is no fourth spelling: Java has no
     * way to name a type outside the current package without the package name appearing in the
     * file, so this is a decision, not a heuristic.
     */
    static final String ANNOTATION_PACKAGE = AILocked.class.getPackageName();

    /** How many unread sources a report names before it stops looking. */
    private static final int MAX_REPORTED = 8;

    /** Safety bound on the walk, so a source root resolved wrongly cannot walk a whole disk. */
    private static final int MAX_FILES_SCANNED = 50_000;

    /** Safety bound on the walk's depth, for the same reason. */
    private static final int MAX_WALK_DEPTH = 32;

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

    /** The stem of the file that declares a package's annotations. */
    private static final String PACKAGE_INFO = "package-info";

    private final Set<Path> compiledFiles = new LinkedHashSet<>();
    private final Set<Path> sourceRoots = new LinkedHashSet<>();

    /**
     * Records the source files this round compiled, and the source roots they came from.
     *
     * <p>Must be called while the round is live, for the reason every Tree API call in this
     * processor must be: once processing is over an element can no longer be mapped back to its
     * compilation unit.
     */
    public void observe(RoundSources sources) {
        Elements elements = sources.elements();
        for (Element element : sources.roots()) {
            Path file = sources.fileOf(element);
            if (file == null) {
                continue; // in-memory source, or a compiler that exposes neither API
            }
            compiledFiles.add(file);
            Path sourceRoot = sourceRootOf(file, packageNameOf(elements, element));
            if (sourceRoot != null) {
                sourceRoots.add(sourceRoot);
            }
        }
    }

    /**
     * The source roots this round compiled from, relative to {@code root} with forward slashes and
     * sorted, so the sidecar recording them does not churn. Generated-source trees are left out
     * for the reason {@link #isGeneratedTree(Path, Path)} gives, and so is a root that has no path
     * relative to {@code root} (another drive): an absolute path would tie a committed sidecar to
     * one machine.
     */
    public List<String> sourceRootsRelativeTo(Path root) {
        Path base = root.toAbsolutePath().normalize();
        List<String> relative = new ArrayList<>();
        for (Path sourceRoot : sourceRoots) {
            if (isGeneratedTree(root, sourceRoot)) {
                continue;
            }
            try {
                String rel = base.relativize(sourceRoot.toAbsolutePath().normalize()).toString()
                    .replace(java.io.File.separatorChar, '/');
                relative.add(rel.isEmpty() ? "." : rel);
            } catch (IllegalArgumentException noRelativePath) {
                // Another drive or file system: nothing portable to record.
            }
        }
        relative.sort(null);
        return relative;
    }

    /**
     * The annotated sources this compilation never read, or empty when this round saw everything
     * its module has — which includes every build that compiles from memory, and every build whose
     * module has no record to be measured against yet.
     *
     * @param root             the VibeTags root, where the sidecars live
     * @param elementIdsSeen   the element ids this compilation produced
     * @param sourceSet        the source set this compilation compiles ({@code main}, {@code test}, ...)
     * @param moduleRoot       the compiling module's root directory; the VibeTags root for one module
     * @param moduleId         this compilation's own sidecar id; only that sidecar's missing elements
     *                         send the walk past the compiled roots into the module directory
     */
    public List<Path> unreadAnnotatedSources(Path root, Set<String> elementIdsSeen, String sourceSet,
                                             Path moduleRoot, String moduleId) {
        sourceRoots.removeIf(sourceRoot -> isGeneratedTree(root, sourceRoot));
        if (sourceRoots.isEmpty()) {
            return List.of();
        }
        Missing missing = missingRecordedElements(root, elementIdsSeen, sourceSet, moduleRoot, moduleId);
        if (missing.elements().isEmpty()) {
            return List.of(); // condition (1): nothing went missing, so nothing needs explaining
        }
        List<Path> unread = unreadSourcesNamingTheAnnotations();
        return unread.isEmpty() && !missing.own().isEmpty()
            ? unreadSourcesOfMissingElements(root, missing.recordingDirs(), missing.own()) : unread;
    }

    /**
     * Condition (1): does a sidecar describing this compilation's own source tree name an element
     * this round did not produce?
     *
     * <p>"Describing this compilation's own source tree" is containment, not identity. The module
     * id a round computes can drift — a compilation that cannot resolve its module falls back to
     * the working directory and files itself under the root identity — and a guard that only ever
     * compared against its own id would be stepped around by exactly the builds that need it. Any
     * sidecar whose module directory contains one of this round's source roots is describing this
     * code; a reactor sibling's directory contains none of them and is therefore never consulted.
     *
     * <p>Containment says nothing about the source set, though: the test sidecar of a module has
     * the same module directory as its main one, and a main round never produces test elements.
     * Counting them as missing made (1) hold on every main round once the tests had compiled, and
     * an annotated main source excluded from the build then stopped main writing for good. A
     * sidecar of another source set is skipped; the source set is read off the sidecar's own ids,
     * which do not drift the way the module id can.
     *
     * <p>The missing elements of the sidecar filed under {@code moduleId} itself are also collected
     * into {@link Missing#own}, with that sidecar's directory in {@link Missing#recordingDirs}: those
     * alone may send the walk into the whole module directory. Containment is too loose for that walk.
     * Two modules configured from one root build file share a directory, each one's sidecar
     * contains the other's sources, and walking it found the other module's files and refused
     * every round of the second module as partial (examples/gradle-shared-buildfile). The source
     * roots that sidecar recorded join its directory in {@link Missing#recordingDirs}; they are the
     * same module's own, so the same reasoning holds for them (#1065).
     */
    private Missing missingRecordedElements(Path root, Set<String> elementIdsSeen, String sourceSet,
                                            Path moduleRoot, String moduleId) {
        Missing missing = new Missing(new LinkedHashSet<>(), new LinkedHashSet<>(), new LinkedHashSet<>());
        List<ModuleSidecar> sidecars = ModuleSidecar.peekAll(root);
        for (ModuleSidecar sidecar : sidecars) {
            boolean own = ModuleIds.sanitizeId(moduleId).equals(sidecar.getModuleId());
            if (!describesThisCompilation(root, sidecar, moduleRoot, own)
                    || !ModuleIds.sanitizeId(sourceSet).equals(sourceSetOf(sidecar))) {
                continue;
            }
            Set<String> notSeen = new LinkedHashSet<>(sidecar.getElementIds());
            notSeen.removeAll(elementIdsSeen);
            missing.elements().addAll(notSeen);
            if (own && !notSeen.isEmpty()) {
                missing.own().addAll(notSeen);
                Path dir = walkableModuleDir(root, sidecar, sidecars);
                if (dir != null) {
                    missing.recordingDirs().add(dir);
                }
                addRecordedSourceRoots(root, sidecar, missing.recordingDirs());
            }
        }
        return missing;
    }

    /**
     * What condition (1) found.
     *
     * @param elements      every recorded element this round did not produce, in sidecar order
     * @param own           those of them recorded by this compilation's own sidecar
     * @param recordingDirs that sidecar's module directory, then the source roots it recorded: the
     *                      directories the walk for {@code own} covers
     */
    private record Missing(Set<String> elements, Set<String> own, Set<Path> recordingDirs) { }

    /**
     * The module directory the walk for {@code own}'s missing elements may cover, or {@code null}
     * when only the source roots it recorded may be walked: its directory is shared with another
     * module (a Gradle build configured from one root build file, where every module records the
     * root) and it recorded roots to walk instead. Walking the shared directory reached the other
     * module's sources, and a type of the same name there explained a genuinely deleted element,
     * so its rule file could never be retired (#1119).
     */
    private static @Nullable Path walkableModuleDir(Path root, ModuleSidecar own, List<ModuleSidecar> sidecars) {
        Path dir = moduleDirOf(root, own);
        if (dir == null || recordedSourceRoots(root, own).isEmpty()) {
            return dir;
        }
        for (ModuleSidecar other : sidecars) {
            if (!other.getRegionId().equals(own.getRegionId()) && dir.equals(moduleDirOf(root, other))) {
                return null;
            }
        }
        return dir;
    }

    /**
     * Adds the source roots {@code sidecar} recorded to {@code dirs}, resolved against {@code root},
     * less any already inside a directory in {@code dirs} (the walk of that directory covers it).
     * A recorded value that is absolute or is not a path is skipped: the processor never writes one.
     */
    private static void addRecordedSourceRoots(Path root, ModuleSidecar sidecar, Set<Path> dirs) {
        Set<Path> covered = Set.copyOf(dirs);
        for (Path sourceRoot : recordedSourceRoots(root, sidecar)) {
            if (covered.stream().noneMatch(sourceRoot::startsWith) && Files.isDirectory(sourceRoot)) {
                dirs.add(sourceRoot);
            }
        }
    }

    /**
     * The source roots {@code sidecar} recorded, resolved against {@code root}. A recorded value that
     * is absolute or is not a path is skipped: the processor never writes one.
     */
    static List<Path> recordedSourceRoots(Path root, ModuleSidecar sidecar) {
        Path base = root.toAbsolutePath().normalize();
        List<Path> roots = new ArrayList<>();
        for (String recorded : sidecar.getSourceRoots()) {
            try {
                Path relative = Path.of(recorded);
                if (!relative.isAbsolute() && relative.getRoot() == null) {
                    roots.add(base.resolve(relative).normalize());
                }
            } catch (RuntimeException notAPath) {
                // A hand-edited or foreign value: nothing to resolve.
            }
        }
        return roots;
    }

    /**
     * The source set {@code sidecar} records: {@code main} when its id is its region's, otherwise
     * what follows the separator ({@code core__test} in region {@code core} is {@code test}).
     */
    static String sourceSetOf(ModuleSidecar sidecar) {
        String prefix = sidecar.getRegionId() + ModuleIds.SOURCE_SET_SEPARATOR;
        String id = sidecar.getModuleId();
        return id.startsWith(prefix) ? id.substring(prefix.length()) : ModuleIdentity.MAIN;
    }

    /**
     * True when {@code sidecar}'s module directory contains one of this round's source roots and is
     * not a module above this one. The reactor root's directory contains every module's sources, so
     * a root that compiles sources of its own recorded elements no module round produces, and
     * containment alone made (1) hold for every module while that sidecar existed: one annotated
     * source kept out of any module's build then refused all of that module's rounds. A directory
     * strictly above the compiling module's own root is a parent module, not a record of this one.
     * The module's own directory, and any below it, still count, which is what keeps the drifted
     * identity case in the class comment covered. So does a source root the sidecar recorded: a round
     * compiled from a root outside the module directory alone is that module's round too (#1065).
     *
     * <p>Another module's sidecar that recorded source roots, none of which this round compiles,
     * describes that module only, whatever its directory contains. In a directory two modules share
     * (one root build file, {@code -Avibetags.module}) both record the root, so containment matched
     * the sibling's sidecar, its elements read as missing in every round, (1) always held, and an
     * excluded annotated source refused every later round (#1119). This compilation's own sidecar
     * and a sidecar that recorded no roots (written before #1065) still go by containment, which
     * keeps the drifted-identity case covered.
     */
    private boolean describesThisCompilation(Path root, ModuleSidecar sidecar, Path moduleRoot, boolean own) {
        Path moduleDir = moduleDirOf(root, sidecar);
        if (moduleDir == null) {
            return false;
        }
        Path module = moduleRoot.toAbsolutePath().normalize();
        if (module.startsWith(moduleDir) && !module.equals(moduleDir)) {
            return false;
        }
        List<Path> recorded = recordedSourceRoots(root, sidecar);
        for (Path sourceRoot : sourceRoots) {
            if (recorded.stream().anyMatch(sourceRoot::startsWith)) {
                return true;
            }
        }
        if (!own && !recorded.isEmpty()) {
            return false;
        }
        for (Path sourceRoot : sourceRoots) {
            if (sourceRoot.startsWith(moduleDir)) {
                return true;
            }
        }
        return false;
    }

    /** The directory {@code sidecar} records its module at, or {@code null} when that is no path. */
    static @Nullable Path moduleDirOf(Path root, ModuleSidecar sidecar) {
        String modulePath = sidecar.getModulePath();
        try {
            return ("_root_".equals(modulePath) || modulePath.isEmpty())
                ? root.toAbsolutePath().normalize()
                : root.resolve(modulePath).toAbsolutePath().normalize();
        } catch (RuntimeException notAPath) {
            return null;
        }
    }

    /**
     * Condition (2): {@code .java} files under a compiled source root that this round did not
     * compile and that name the VibeTags annotation package.
     */
    private List<Path> unreadSourcesNamingTheAnnotations() {
        Set<Path> unread = new LinkedHashSet<>();
        int scanned = 0;
        for (Path sourceRoot : sourceRoots) {
            scanned = scanSourceRoot(sourceRoot, unread, scanned);
            if (scanned > MAX_FILES_SCANNED || unread.size() >= MAX_REPORTED) {
                break;
            }
        }
        return List.copyOf(unread);
    }

    private int scanSourceRoot(Path sourceRoot, Set<Path> unread, int scannedSoFar) {
        int scanned = scannedSoFar;
        try (Stream<Path> walk = Files.walk(sourceRoot, MAX_WALK_DEPTH)) {
            for (Path candidate : (Iterable<Path>) walk::iterator) {
                if (++scanned > MAX_FILES_SCANNED) {
                    return scanned;
                }
                Path unreadFile = asUnreadAnnotatedSource(candidate);
                if (unreadFile != null) {
                    unread.add(unreadFile);
                    if (unread.size() >= MAX_REPORTED) {
                        return scanned;
                    }
                }
            }
        } catch (IOException | RuntimeException unwalkable) {
            // A source root this build cannot list tells us nothing either way; the other
            // roots still can, and a guard that threw here would fail somebody's compile.
        }
        return scanned;
    }

    private @Nullable Path asUnreadAnnotatedSource(Path candidate) {
        if (!candidate.toString().endsWith(".java")) {
            return null;
        }
        Path file = candidate.toAbsolutePath().normalize();
        return !compiledFiles.contains(file) && namesTheAnnotations(file) ? file : null;
    }

    /**
     * The second half of condition (2): {@code .java} files anywhere under the module directory of
     * a sidecar that recorded a missing element (the record's own module, so not the working
     * directory a build without a build file falls back to) that this round did not compile, that name the annotation package, and that declare a type a missing
     * element belongs to (its id is the type's, or starts with the type's and a dash, for a member
     * or a nested type).
     *
     * <p>Narrower than the walk of the compiled roots on purpose. Any annotated uncompiled file
     * would do there, because those roots are this source set's; here the walk also passes the
     * module's other source sets and excluded files, and only the declaring file of an element
     * this source set recorded is evidence about it. A deleted file is not on disk, and a file whose
     * annotation was removed was compiled, so neither makes a genuine removal partial. Build output,
     * generated-source trees and hidden directories are not walked. A root outside the module
     * directory is reached through the source roots the sidecar recorded (#1065); one a sidecar
     * written before that does not record is still not seen.
     */
    private List<Path> unreadSourcesOfMissingElements(Path root, Set<Path> recordingDirs, Set<String> missing) {
        Set<String> tokens = new HashSet<>();
        for (String id : missing) {
            tokens.addAll(List.of(id.split("-")));
        }
        Set<Path> unread = new LinkedHashSet<>();
        int[] scanned = {0};
        for (Path module : recordingDirs) {
            walkForMissingElements(root, module, tokens, missing, unread, scanned);
            if (unread.size() >= MAX_REPORTED || scanned[0] > MAX_FILES_SCANNED) {
                break;
            }
        }
        return List.copyOf(unread);
    }

    /** One module directory's walk for {@link #unreadSourcesOfMissingElements}, adding to {@code unread}. */
    private void walkForMissingElements(Path root, Path module, Set<String> tokens, Set<String> missing,
                                        Set<Path> unread, int[] scanned) {
        try {
            Files.walkFileTree(module, EnumSet.noneOf(FileVisitOption.class), MAX_WALK_DEPTH, new SimpleFileVisitor<>() {
                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                    return dir.equals(module) || !isSkippedDirectory(root, dir)
                        ? FileVisitResult.CONTINUE : FileVisitResult.SKIP_SUBTREE;
                }

                @Override
                public FileVisitResult visitFile(Path candidate, BasicFileAttributes attrs) {
                    if (++scanned[0] > MAX_FILES_SCANNED) {
                        return FileVisitResult.TERMINATE;
                    }
                    Path file = candidate.toAbsolutePath().normalize();
                    if (!compiledFiles.contains(file) && declaresAMissingElement(file, tokens, missing)) {
                        unread.add(file);
                    }
                    return unread.size() >= MAX_REPORTED ? FileVisitResult.TERMINATE : FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path candidate, IOException unreadable) {
                    return FileVisitResult.CONTINUE; // one unlistable entry says nothing about the rest
                }
            });
        } catch (IOException | RuntimeException unwalkable) {
            // As in the walk of the compiled roots: finding nothing is the answer, never an exception.
        }
    }

    /**
     * Whether {@code file} is a {@code .java} source naming the annotation package whose declared
     * type a missing element id belongs to. The file name is checked against the ids' dash-separated
     * tokens first, so the module's other sources are listed but never read.
     */
    private static boolean declaresAMissingElement(Path file, Set<String> tokens, Set<String> missing) {
        Path name = file.getFileName();
        String fileName = name == null ? "" : name.toString();
        if (!fileName.endsWith(".java")) {
            return false;
        }
        String stem = fileName.substring(0, fileName.length() - ".java".length());
        if (stem.equals(PACKAGE_INFO)) {
            return declaresAMissingPackage(file, missing);
        }
        if (!tokens.containsAll(List.of(ElementNaming.granularQName(stem).split("-")))
                || !namesTheAnnotations(file)) {
            return false;
        }
        String pkg = packageDeclaredIn(file);
        String type = ElementNaming.granularQName(pkg == null || pkg.isEmpty() ? stem : pkg + "." + stem);
        for (String id : missing) {
            if (id.equals(type) || id.startsWith(type + "-")) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether {@code file}, a {@code package-info.java}, names the annotation package and declares a
     * package whose id is missing. A package's id is the package itself ({@code com-extra}), which
     * the file name {@code package-info} never matches, so the walk by name above never found one
     * and the package's rule file was swept although it was still annotated (#1261). Only the
     * package's own id counts: its types are declared in their own files.
     */
    private static boolean declaresAMissingPackage(Path file, Set<String> missing) {
        if (!namesTheAnnotations(file)) {
            return false;
        }
        String pkg = packageDeclaredIn(file);
        return pkg != null && !pkg.isEmpty() && missing.contains(ElementNaming.granularQName(pkg));
    }

    /**
     * The package {@code file} declares: the name on its first {@code package} line, empty when an
     * {@code import} or the end of the file comes first (the default package), {@code null} when it
     * cannot be read. Read as ISO-8859-1 for the reason {@link #namesTheAnnotations(Path)} gives.
     */
    private static @Nullable String packageDeclaredIn(Path file) {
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
    private static boolean isSkippedDirectory(Path root, Path dir) {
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
    private static boolean namesTheAnnotations(Path file) {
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
    private static boolean isGeneratedTree(Path root, Path sourceRoot) {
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
