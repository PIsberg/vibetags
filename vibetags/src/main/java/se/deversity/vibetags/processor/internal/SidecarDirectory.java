package se.deversity.vibetags.processor.internal;

import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The questions asked of the sidecar files under a root without merging them: which modules have
 * departed, what stamp the set of sidecars carries, whether another live module writes under the
 * same id, and which modules last compiled before an opt-in.
 *
 * <p>Each answer comes from a file's headers or its bytes rather than a full
 * {@link ModuleSidecar#readAll(Path)}, and most of them must be asked before that read, which
 * deletes the departed modules' sidecars and with them the only record of what those modules
 * wrote. What counts as a sidecar file is {@link ModuleSidecar#listPaths}'s rule, shared with the
 * read so the two cannot disagree about a {@code .tmp} file. The format itself, the headers'
 * names and order included, stays in {@link ModuleSidecar}.
 */
final class SidecarDirectory {

    private SidecarDirectory() {
    }

    /**
     * The granular stems recorded by sidecars whose module directory no longer exists.
     *
     * <p>Must be called <em>before</em> {@link ModuleSidecar#readAll(Path)}, which deletes those sidecars: they
     * are the only record of which rule files the departed module wrote, and once they are gone
     * nothing can name the files for removal. That is why an orphaned rule file used to wait for
     * the root to compile — not because the evidence was weak, but because it had already been
     * thrown away by the time anyone could act on it.
     *
     * <p>A stale sidecar is positive evidence, unlike the absence a module round cannot argue from
     * (issue #383): the file existed, it named its stems, and its module's directory is gone.
     *
     * <p>Through {@link ModuleSidecar#listPaths}, which is where the "a sidecar is a non-{@code .tmp} file whose
     * name starts with the prefix" rule is kept, so this cannot drift from {@link #anyStale} and
     * {@link ModuleSidecar#readAll} about what counts as one. It also fixes an order that used to be the
     * filesystem's: the returned set is consumed in iteration order by
     * {@code GranularRulesWriter.removeStems}, whose result is logged as
     * {@code granular.departed.removed stems=}, so the same reactor printed the stems in a
     * different order on a different filesystem. Sorted by sidecar filename, it does not.
     */
    static Set<String> staleGranularStems(Path root) {
        Set<String> stems = new LinkedHashSet<>();
        for (Path p : ModuleSidecar.listPaths(root)) {
            String modulePath = readModulePathHeader(p);
            if (modulePath == null || modulePath.isEmpty() || "_root_".equals(modulePath)) {
                continue;
            }
            if (moduleDirExists(root, modulePath)) continue;
            ModuleSidecar stale = ModuleSidecar.load(p);
            if (stale != null && stale != ModuleSidecar.UNREADABLE && stale != ModuleSidecar.FUTURE_VERSION) {
                stems.addAll(stale.getGranularStems());
            }
        }
        return stems;
    }

    /**
     * The region ids of modules that carry guardrails but nothing for {@code service}, and whose
     * sidecar was last written before {@code optedInAt} — that is, modules that last compiled
     * before this platform was opted into.
     *
     * <p>A sidecar records a body for every service active when its module ran, so a module that
     * has bodies but not this one has simply not been rebuilt since the opt-in file appeared. Its
     * guardrails are therefore missing from the merged file, which is well-formed and looks
     * complete. The mtime comparison is what keeps this from firing on a healthy build: absence
     * alone would also match a module that legitimately renders nothing for the service.
     *
     * <p>Returned rather than warned about here so the diagnostic stays in the processor, which
     * owns the messager and the user-facing wording.
     */
    static List<String> modulesPredatingOptIn(Path root, String service, long optedInAt,
                                                     List<ModuleSidecar> sidecars) {
        List<String> behind = new ArrayList<>();
        for (ModuleSidecar sidecar : sidecars) {
            if (sidecar.getBodies().isEmpty() || sidecar.getBodies().containsKey(service)) {
                continue;
            }
            try {
                Path file = root.resolve(ModuleSidecar.SIDECAR_PREFIX + sidecar.getModuleId());
                if (Files.getLastModifiedTime(file).toMillis() < optedInAt) {
                    behind.add(sidecar.getRegionId());
                }
            } catch (IOException ignored) {
                // Cannot date it, so cannot claim it is behind. Silence beats a wrong warning.
            }
        }
        Collections.sort(behind);
        return behind;
    }

    /**
     * True when any sidecar under {@code root} names a module directory that no longer exists, i.e.
     * when {@link ModuleSidecar#readAll(Path)} would prune something.
     *
     * <p>Exists for the fingerprint short-circuit, which returns before the merge that does the
     * pruning. Deleting a module from a reactor changes no annotation and moves no sidecar mtime,
     * so it is invisible to every other term of that condition: without this the merged files would
     * keep a deleted module's guardrails until some unrelated edit happened to change the
     * fingerprint.
     *
     * <p>Deliberately cheaper than {@code readAll}: it reads only far enough into each file to find
     * the {@code modulePath} header and decodes no bodies. An unreadable or headerless file counts
     * as not stale — the conservative answer, since the only cost of a false negative is one more
     * full round, while a false positive would delete a sibling's work.
     */
    static boolean anyStale(Path root) {
        for (Path p : ModuleSidecar.listPaths(root)) {
            String modulePath = readModulePathHeader(p);
            if (modulePath == null || modulePath.isEmpty() || "_root_".equals(modulePath)) {
                continue;
            }
            if (!moduleDirExists(root, modulePath)) return true;
        }
        return false;
    }

    /**
     * The module paths, relative to {@code root}, of sidecars whose module directory no longer
     * exists: the modules {@link ModuleSidecar#readAll(Path)} is about to retire. Like
     * {@link #staleGranularStems(Path)} it must be asked before that read, which deletes the only
     * record of them. The write cache needs the answer, because a departed module's nested output
     * went with its directory and nothing will ever write it again.
     */
    static Set<String> staleModulePaths(Path root) {
        Set<String> paths = new LinkedHashSet<>();
        for (Path p : ModuleSidecar.listPaths(root)) {
            String modulePath = readModulePathHeader(p);
            if (modulePath == null || modulePath.isEmpty() || "_root_".equals(modulePath)) {
                continue;
            }
            if (!moduleDirExists(root, modulePath)) {
                paths.add(modulePath);
            }
        }
        return paths;
    }

    /** Whether a sidecar's module directory is still there, and if not, why not. */
    enum ModuleDir {
        EXISTS,
        /** The directory is gone: the module was removed from the build. */
        MISSING,
        /**
         * This filesystem cannot even spell the path — a module called {@code api:v2} written on
         * Linux and read in a Windows checkout. Retired like a missing one, but a different fact
         * about the world, and the log says which.
         */
        UNREPRESENTABLE
    }

    /**
     * Whether the module directory a sidecar names still exists under {@code root}, and if not,
     * whether this filesystem could even represent the path.
     *
     * <p>A path this filesystem cannot represent counts as gone. A sidecar written on Linux for a
     * module directory called {@code api:v2} or {@code core } and synced into a Windows checkout
     * makes {@code root.resolve} throw InvalidPathException, a RuntimeException that escaped
     * readAll, staleGranularStems and anyStale and failed every module of the reactor with an
     * uncaught-exception diagnostic. The module cannot exist on this filesystem, so the answer
     * that keeps the build alive is also the true one: it is stale. The two cases are told apart
     * only so the prune event can name which one happened (issue #555).
     */
    static ModuleDir moduleDir(Path root, String modulePath) {
        try {
            return Files.isDirectory(root.resolve(modulePath)) ? ModuleDir.EXISTS : ModuleDir.MISSING;
        } catch (java.nio.file.InvalidPathException unrepresentable) {
            return ModuleDir.UNREPRESENTABLE;
        }
    }

    /**
     * The module path of another live module whose sidecar sits under {@code moduleId}, or
     * {@code null} when there is none.
     *
     * <p>Module ids are sanitised paths, so {@code a/b} and {@code a_b} share one, and so do a
     * module directory named {@code core__test} and module {@code core}'s test source set. Two
     * modules with one id share one sidecar file and one region, and each build of one replaces
     * the other's guardrails in the shared files (#869). The sidecar on disk names the module that
     * last wrote it; a different path whose directory still exists is the other module. A path
     * that is gone is a renamed or removed module, which is no collision.
     */
    static @Nullable String collidingModulePath(Path root, String moduleId, String modulePath) {
        ModuleSidecar existing = ModuleSidecar.loadFor(root, moduleId);
        if (existing == null) {
            return null;
        }
        String theirs = ModuleSidecar.normalizeModulePath(existing.getModulePath());
        if (theirs.isEmpty() || theirs.equals(ModuleSidecar.normalizeModulePath(modulePath)) || !moduleDirExists(root, theirs)) {
            return null;
        }
        return theirs;
    }

    /** {@link #moduleDir} as the yes/no question the callers that do not log ask. */
    private static boolean moduleDirExists(Path root, String modulePath) {
        return moduleDir(root, modulePath) == ModuleDir.EXISTS;
    }

    /** The {@code modulePath} header of one sidecar, or {@code null} if absent or unreadable. */
    private static @Nullable String readModulePathHeader(Path sidecar) {
        try (java.io.BufferedReader reader = Files.newBufferedReader(sidecar, StandardCharsets.UTF_8)) {
            for (String line = reader.readLine(); line != null; line = reader.readLine()) {
                if (line.startsWith(ModuleSidecar.KEY_MODULE_PATH + "=")) {
                    // As load() reads it: readLine already drops the line ending, and a trim here
                    // turned a live module directory "core " into a missing "core" (#874).
                    return ModuleSidecar.portable(line.substring(ModuleSidecar.KEY_MODULE_PATH.length() + 1));
                }
                // The headers are written first; once a body line appears there is no header left.
                if (line.indexOf('=') > 0 && !line.startsWith("#") && !line.startsWith(ModuleSidecar.KEY_MODULE_ID)
                        && !line.startsWith(ModuleSidecar.KEY_REGION_ID)) {
                    return null;
                }
            }
        } catch (IOException | RuntimeException ignored) {
            // Unreadable, mid-rename, or not UTF-8: not evidence of staleness. See the javadoc.
        }
        return null;
    }

    /**
     * A stamp over every sidecar in {@code root}: its name, mtime, size and content. A change in
     * any sibling changes the stamp, which invalidates the fingerprint short-circuit so this module
     * regenerates against the new merge.
     *
     * <p>Content is folded in, not just the mtime. Filesystem timestamp granularity is 1 s on
     * HFS+ and 2 s on FAT, and a reactor writes several sidecars per second: two saves inside one
     * tick left the stamp unchanged, so the sibling's edit stayed out of this module's output until
     * something else happened to move a timestamp (issue #556). The name is folded in for the same
     * reason — a module renamed with no edit is a different set of sidecars, and mtimes alone
     * cannot see that.
     *
     * <p>The read this costs is one pass over files the same build reads again in
     * {@link ModuleSidecar#readAll(Path)}, and a sidecar is the compressed form of one module's guardrails, not
     * a source tree.
     */
    static long computeSidecarStamp(Path root) {
        long stamp = 0L;
        for (Path p : ModuleSidecar.listPaths(root)) {
            try {
                stamp = 31L * stamp + GuardrailFileWriter.fileName(p).hashCode();
                java.nio.file.attribute.BasicFileAttributes attrs =
                    Files.readAttributes(p, java.nio.file.attribute.BasicFileAttributes.class);
                stamp = 31L * stamp + attrs.lastModifiedTime().toMillis();
                stamp = 31L * stamp + attrs.size();
                stamp = 31L * stamp + contentStamp(p);
            } catch (IOException ignored) {
                // A file that vanished between listing and stat contributes nothing to the stamp.
                // That is correct: it is not there, so it is not part of this round of state.
            }
        }
        return stamp;
    }

    /** 64-bit FNV-1a over a sidecar's bytes. Not cryptographic; it only has to notice an edit. */
    private static long contentStamp(Path sidecar) throws IOException {
        long hash = 0xcbf29ce484222325L;
        for (byte b : Files.readAllBytes(sidecar)) {
            hash = (hash ^ (b & 0xffL)) * 0x100000001b3L;
        }
        return hash;
    }
}
