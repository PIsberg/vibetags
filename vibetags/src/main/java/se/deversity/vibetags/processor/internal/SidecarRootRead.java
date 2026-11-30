package se.deversity.vibetags.processor.internal;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * One read of every sidecar under a root: load each file and leave out what this merge cannot
 * use, then retire the leftovers that only show once the rest is known. Every sidecar left out
 * says why in the log, and is deleted only when the read prunes.
 *
 * <p>Behind every {@link ModuleSidecar#readAll(Path)}, {@link ModuleSidecar#peekAll(Path)} and
 * {@link ModuleSidecar#peekAllAfterSaving}, and the summary read {@code onRecord} makes. The
 * format of one file, and what {@code load} makes of it, stays in {@link ModuleSidecar}; the rules
 * between two regions are {@link SupersededRegions}'.
 */
final class SidecarRootRead {

    /**
     * How {@link ModuleSidecar#readAll} turns one file into a sidecar: in full, or as a
     * {@link ModuleSidecar#loadSummary}.
     */
    @FunctionalInterface
    interface Loader {
        @Nullable ModuleSidecar load(Path path);
    }

    /**
     * A sidecar this merge can use, with the file it was read from and that file's mtime in millis
     * ({@link Long#MAX_VALUE} when it cannot be read). The file is kept so that a sidecar retired
     * after every other one is known can still be named in the log and deleted.
     */
    private record Loaded(ModuleSidecar sidecar, Path file, long writtenAt) { }

    private final Path root;
    /** Whether a sidecar dropped for good is also deleted. Check mode and the questions asked before a round do not. */
    private final boolean prune;
    private final @Nullable Logger log;
    /** What is still in the merge, in filename order. */
    private final List<Loaded> loaded = new ArrayList<>();

    private SidecarRootRead(Path root, boolean prune, @Nullable Logger log) {
        this.root = root;
        this.prune = prune;
        this.log = log;
    }

    private List<ModuleSidecar> read(Loader loader, @Nullable ModuleSidecar saved) {
        // listPaths is best-effort: a root we cannot read contributes no sidecars, which is the
        // same outcome as a root with none. Failing here would fail a compile over a directory
        // the build does not need.
        for (Path file : ModuleSidecar.listPaths(root)) {
            ModuleSidecar sidecar = usable(file, loader.load(file));
            if (sidecar != null) {
                loaded.add(new Loaded(sidecar, file, lastModified(file)));
            }
        }
        if (saved != null) {
            substitute(saved);
        }
        dropSupersededRegions();
        dropMisreadSourceSets();
        List<ModuleSidecar> sidecars = new ArrayList<>(loaded.size());
        for (Loaded entry : loaded) {
            sidecars.add(entry.sidecar());
        }
        return sidecars;
    }

    /** What {@code file} was loaded as when this merge can use it; otherwise {@code null}, having said why not. */
    private @Nullable ModuleSidecar usable(Path file, @Nullable ModuleSidecar sidecar) {
        if (sidecar == ModuleSidecar.UNREADABLE) {
            // Locked, vanished, or being renamed over by the module that owns it —
            // a sibling save in a parallel reactor does exactly that on Windows.
            // Skip this round (readAll already tolerates a missing sibling) and,
            // above all, do not delete a file we never managed to look at.
            logSkipped(log, file, "unreadable");
            return null;
        }
        if (sidecar == null) {
            drop(file, formatReason(file));
            return null;
        }
        if (sidecar == ModuleSidecar.FUTURE_VERSION) {
            // Written by a newer processor in a mixed-version build: skip it (its
            // module's content is missing from OUR merge, the newer module merges
            // everything correctly) but never delete a sibling's valid sidecar.
            logSkipped(log, file, "future-version");
            return null;
        }
        // Stale check: if the module path (relative to root) no longer exists, prune.
        if (!sidecar.getModulePath().isEmpty() && !"_root_".equals(sidecar.getModulePath())) {
            SidecarDirectory.ModuleDir dir = SidecarDirectory.moduleDir(root, sidecar.getModulePath());
            if (dir != SidecarDirectory.ModuleDir.EXISTS) {
                drop(file, dir == SidecarDirectory.ModuleDir.UNREPRESENTABLE
                    ? "invalid-module-path" : "module-gone");
                return null;
            }
        }
        return sidecar;
    }

    /** Says why {@code file} is out of the merge for good, and deletes it when this read prunes. */
    private void drop(Path file, String reason) {
        logDropped(log, prune, file, reason);
        if (prune) {
            tryDelete(file);
        }
    }

    /** Takes every loaded sidecar {@code retired} matches out of the merge, last file first. */
    private void leaveOut(Predicate<Loaded> retired, String reason) {
        for (int i = loaded.size() - 1; i >= 0; i--) {
            if (retired.test(loaded.get(i))) {
                drop(loaded.get(i).file(), reason);
                loaded.remove(i);
            }
        }
    }

    /**
     * Puts {@code saved} where {@link ModuleSidecar#save} would put it: in place of its own entry, or at its
     * place in filename order when it has none. The time is what the save leaves: unchanged
     * content is not rewritten (#556), so the file keeps its mtime; anything else is written
     * now.
     */
    private void substitute(ModuleSidecar saved) {
        Path target = root.resolve(ModuleSidecar.SIDECAR_PREFIX + saved.getModuleId());
        long stamp = ModuleSidecar.sameAsOnDisk(target, saved.serialized()) ? lastModified(target) : System.currentTimeMillis();
        for (int i = 0; i < loaded.size(); i++) {
            if (loaded.get(i).sidecar().getModuleId().equals(saved.getModuleId())) {
                loaded.set(i, new Loaded(saved, loaded.get(i).file(), stamp));
                return;
            }
        }
        int at = 0;
        while (at < loaded.size() && loaded.get(at).sidecar().getModuleId().compareTo(saved.getModuleId()) < 0) {
            at++;
        }
        loaded.add(at, new Loaded(saved, target, stamp));
    }

    /**
     * Leaves out every region {@link SupersededRegions} names as a leftover identity for
     * sources another region now speaks for.
     */
    private void dropSupersededRegions() {
        if (loaded.size() < ModuleSidecar.MULTI_MODULE_THRESHOLD) {
            return;
        }
        Map<String, SupersededRegions.Region> regions = new LinkedHashMap<>();
        for (Loaded entry : loaded) {
            ModuleSidecar s = entry.sidecar();
            // A region spans one sidecar per source set: joined, it keeps the first one's
            // path, claims what any of them claims, and is as fresh as its freshest.
            regions.merge(s.getRegionId(),
                new SupersededRegions.Region(s.getRegionId(), ModuleSidecar.normalizeModulePath(s.getModulePath()),
                    s.getElementIds(), entry.writtenAt()),
                SupersededRegions.Region::joinedWith);
        }
        Set<String> superseded = SupersededRegions.among(regions.values());
        leaveOut(entry -> superseded.contains(entry.sidecar().getRegionId()), "superseded");
    }

    /**
     * Leaves out a source-set sidecar written under a misread name.
     *
     * <p>Before #1068 a source root that is itself {@code src/}, packages directly below it, had its
     * source set read from the first package segment: {@code shared/src/com/...} was filed as
     * {@code shared__com}, {@code shared/src/test/...} as {@code shared__test}. A build after the fix
     * files the same sources as {@code shared}, and the old sidecar is not retired by any other rule:
     * its module directory exists, its region is the module's own. Left in place it renders its
     * guardrails a second time, and, because an emptied source set keeps its last contribution, it
     * keeps an annotation that was deleted from the source in every generated file for good.
     *
     * <p>Such a sidecar is recognised by its sibling, not by its name: a non-main sidecar is retired
     * when another sidecar of the same module and region, written no earlier, records a source root
     * whose first {@code src} segment below the module directory is its last. A source root that
     * is a flat {@code src/} cannot hold a {@code src/<set>/java} tree of a real second source set,
     * so the pair is only ever the misread one. Freshness decides the direction: a sibling written
     * earlier, or whose time cannot be read, retires nothing.
     *
     * <p>A root "whose first {@code src} segment is its last" is not only {@code <module>/src}: a
     * main round that also compiles {@code gen/src} records one too, and the module's real
     * {@code __test} sidecar was then retired on every compile-only build (#1159). So a candidate
     * that records a {@code src/<its own set>/...} root of its own is never misread: the misread
     * sidecars record the flat root itself, or no roots at all (they predate {@code ~roots}).
     * Nor is one that records a root its sibling does not: a misread sidecar compiled the same
     * sources, so its roots are among the sibling's, while a set compiled from {@code it/src}
     * alone records no {@code src/it/...} root and was retired (#1214).
     */
    private void dropMisreadSourceSets() {
        List<Loaded> misread = new ArrayList<>();
        for (Loaded candidate : loaded) {
            String set = SidecarGeometry.sourceSetOf(candidate.sidecar());
            if (!ModuleIdentity.MAIN.equals(set)
                    && !recordsItsOwnSetRoot(root, candidate.sidecar(), set)
                    && hasANoOlderSiblingOnAFlatSrcRoot(candidate)) {
                misread.add(candidate);
            }
        }
        leaveOut(misread::contains, "misread-source-set");
    }

    private boolean hasANoOlderSiblingOnAFlatSrcRoot(Loaded candidate) {
        for (Loaded sibling : loaded) {
            if (!sibling.equals(candidate)
                    && sibling.sidecar().getRegionId().equals(candidate.sidecar().getRegionId())
                    && sibling.writtenAt() != Long.MAX_VALUE
                    && sibling.writtenAt() >= candidate.writtenAt()
                    && recordsAFlatSrcRoot(root, sibling.sidecar())
                    && recordsEveryRootOf(root, sibling.sidecar(), candidate.sidecar())) {
                return true;
            }
        }
        return false;
    }

    /**
     * The sidecars at {@code root} as {@code loader} reads them, less every one a merge would leave
     * out, with {@code saved}, when given, in place of its own file. A root that is not a directory
     * holds none.
     */
    static List<ModuleSidecar> of(Path root, boolean prune, @Nullable Logger log, Loader loader,
                                  @Nullable ModuleSidecar saved) {
        if (!Files.isDirectory(root)) return new ArrayList<>();
        return new SidecarRootRead(root, prune, log).read(loader, saved);
    }

    /**
     * True when {@code sibling} records every source root {@code candidate} records, which holds
     * vacuously for a candidate that records none. A misread sidecar compiled the same sources as
     * its sibling, so its roots are among the sibling's; a source set compiled from a root of its
     * own, such as {@code it/src}, records one the sibling does not and is never the misread one
     * (#1214).
     */
    private static boolean recordsEveryRootOf(Path root, ModuleSidecar sibling, ModuleSidecar candidate) {
        return SidecarGeometry.recordedSourceRoots(root, sibling)
            .containsAll(SidecarGeometry.recordedSourceRoots(root, candidate));
    }

    /**
     * True when {@code sidecar} records a source root below its module that passes through
     * {@code src/<set>}, the conventional tree of the source set the sidecar is named after.
     */
    private static boolean recordsItsOwnSetRoot(Path root, ModuleSidecar sidecar, String set) {
        Path dir = SidecarGeometry.moduleDirOf(root, sidecar);
        if (dir == null) return false;
        for (Path sourceRoot : SidecarGeometry.recordedSourceRoots(root, sidecar)) {
            if (sourceRoot.startsWith(dir) && hasSegmentPair(dir.relativize(sourceRoot), "src", set)) {
                return true;
            }
        }
        return false;
    }

    /** True when {@code first} is immediately followed by {@code second} somewhere in {@code path}. */
    private static boolean hasSegmentPair(Path path, String first, String second) {
        for (int k = 0; k + 1 < path.getNameCount(); k++) {
            if (first.equals(path.getName(k).toString()) && second.equals(path.getName(k + 1).toString())) {
                return true;
            }
        }
        return false;
    }

    /** True when {@code sidecar} records a source root below its module whose first {@code src} segment is its last. */
    private static boolean recordsAFlatSrcRoot(Path root, ModuleSidecar sidecar) {
        Path dir = SidecarGeometry.moduleDirOf(root, sidecar);
        if (dir == null) return false;
        for (Path sourceRoot : SidecarGeometry.recordedSourceRoots(root, sidecar)) {
            if (!sourceRoot.startsWith(dir) || sourceRoot.equals(dir)) continue;
            Path rel = dir.relativize(sourceRoot);
            for (int k = 0; k < rel.getNameCount(); k++) {
                if ("src".equals(rel.getName(k).toString())) {
                    if (k == rel.getNameCount() - 1) return true;
                    break;
                }
            }
        }
        return false;
    }

    /** Sidecar mtime in millis, or {@link Long#MAX_VALUE} when it cannot be read. */
    private static long lastModified(Path sidecar) {
        try {
            return Files.getLastModifiedTime(sidecar).toMillis();
        } catch (IOException | RuntimeException unreadable) {
            return Long.MAX_VALUE;
        }
    }

    /**
     * Why {@link ModuleSidecar#load} refused a file, read back from its header. Cheap and only on the path where
     * a sidecar is already being dropped: {@code load} answers "not usable" with one {@code null},
     * and "written by an older processor" and "corrupt" are different facts about somebody's build.
     */
    private static String formatReason(Path sidecar) {
        Integer version = readFormatVersionHeader(sidecar);
        if (version == null) {
            return "no-version-header";
        }
        // MIN_READABLE_VERSION, not FORMAT_VERSION: a readable older format that failed to
        // parse is corrupt, and saying "stale-format" would blame the version for it.
        return version < ModuleSidecar.MIN_READABLE_VERSION ? "stale-format" : "malformed";
    }

    /** The {@code # version} header of one sidecar, or {@code null} when absent or unparseable. */
    private static @Nullable Integer readFormatVersionHeader(Path sidecar) {
        try (java.io.BufferedReader reader = Files.newBufferedReader(sidecar, StandardCharsets.UTF_8)) {
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                if (line.startsWith(ModuleSidecar.VERSION_HEADER)) {
                    try {
                        return Integer.valueOf(line.substring(ModuleSidecar.VERSION_HEADER.length()).trim());
                    } catch (NumberFormatException unparseable) {
                        return null;
                    }
                }
                if (!line.startsWith("#")) {
                    return null; // the version header is written first; past it there is none
                }
            }
        } catch (IOException | RuntimeException unreadable) {
            return null;
        }
        return null;
    }

    /**
     * A sidecar left out of this merge but kept on disk. DEBUG: in a parallel reactor this is
     * ordinary and self-correcting — the sibling's next build brings it back.
     */
    private static void logSkipped(@Nullable Logger log, Path sidecar, String reason) {
        if (log != null && log.isDebugEnabled()) {
            log.debug("sidecar.skip reason={} path={}", reason, GuardrailFileWriter.fileName(sidecar));
        }
    }

    /**
     * A sidecar dropped from this merge, deleted when {@code prune} is set. INFO rather than DEBUG,
     * because a module disappearing from every generated file is an outcome of the run and the
     * question people arrive with; when nothing is deleted it is a plain skip, and says so.
     */
    private static void logDropped(@Nullable Logger log, boolean prune, Path sidecar, String reason) {
        if (log == null) {
            return;
        }
        if (prune) {
            log.info("sidecar.prune reason={} path={}", reason, GuardrailFileWriter.fileName(sidecar));
        } else if (log.isDebugEnabled()) {
            log.debug("sidecar.skip reason={} path={}", reason, GuardrailFileWriter.fileName(sidecar));
        }
    }

    private static void tryDelete(Path p) {
        try {

            Files.deleteIfExists(p);

        } catch (IOException ignored) {

            // Deleting a stale sidecar is housekeeping. If the file is locked or already gone,

            // the next run tries again; taking the build down for it would be the larger bug.

        }
    }
}
