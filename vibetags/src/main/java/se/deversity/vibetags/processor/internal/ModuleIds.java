package se.deversity.vibetags.processor.internal;

import java.nio.file.Path;

/**
 * How a compilation root is named: the module id that becomes a sidecar's filename suffix and the
 * id in every {@code VIBETAGS-MODULE} marker, the module path the staleness check resolves, and
 * the per-source-set sidecar id.
 *
 * <p>Pure functions of two paths. A changed result is a format change: it renames consumers'
 * sidecars and rewrites the markers in their committed output, so {@code ModuleIdsTest} pins
 * every rule with exact values.
 */
public final class ModuleIds {

    /** Separator between a module id and its non-primary source set. */
    static final String SOURCE_SET_SEPARATOR = "__";

    /** Cap on the readable half of an out-of-tree module id; the rest is a hash. */
    private static final int MAX_READABLE_ID = 24;

    private ModuleIds() {
    }

    /**
     * Computes a filename-safe module identifier from the compilation root's path relative to
     * the VibeTags output root. Used as the sidecar filename suffix.
     *
     * <p>Examples:
     * <ul>
     *   <li>roots equal → {@code "_root_"}</li>
     *   <li>compilationRoot = root/module-graph → {@code "module-graph"}</li>
     *   <li>compilationRoot = root/a/b → {@code "a_b"} (path separators → underscore)</li>
     * </ul>
     */
    public static String computeModuleId(Path compilationRoot, Path vibetagsRoot) {
        try {
            Path rel = vibetagsRoot.relativize(compilationRoot);
            String relStr = rel.toString();
            if (relStr.isEmpty() || ".".equals(relStr)) return "_root_";
            // The compilation root is not *under* the VibeTags root, so the relative path escapes
            // upward. Two things are needed at once. The id has to be bounded, because it becomes
            // the sidecar filename and an unbounded one fails with ENAMETOOLONG and writes no
            // sidecar at all (seen on macOS, from an output dir or @TempDir far from the project).
            // And it has to be a property of the *layout* rather than of where the repository is
            // checked out, because it also appears in every VIBETAGS-MODULE marker in committed
            // output: an id derived from the absolute path made the same repository generate
            // different files on two machines, so check mode reported drift on a correct tree
            // (issue #436).
            //
            // The relative path satisfies both. It is short, it is the same from any checkout
            // location, and String.hashCode() is specified by the language rather than left to the
            // implementation the way Path.hashCode() is, so it agrees across JVMs. Separators are
            // normalised so Windows and Linux agree on the same layout. The directory name is kept
            // in front to leave the id legible.
            if (rel.getNameCount() > 0 && "..".equals(rel.getName(0).toString())) {
                String normalised = PathStrings.forwardSlashes(relStr);
                String hash = Integer.toHexString(normalised.hashCode() & 0x7fffffff);
                Path name = compilationRoot.getFileName();
                if (name == null) {
                    return hash;
                }
                String readable = sanitizeId(name.toString());
                if (readable.length() > MAX_READABLE_ID) {
                    readable = readable.substring(0, MAX_READABLE_ID);
                }
                return readable.isEmpty() ? hash : readable + "_" + hash;
            }
            return sanitizeId(relStr.replace(java.io.File.separatorChar, '_'));
        } catch (IllegalArgumentException e) {
            // Different filesystem roots (e.g. Windows drives), where there is no relative path to
            // derive anything from. This id still moves with the checkout, but the layout offers
            // nothing stable to replace it with.
            return Integer.toHexString(compilationRoot.hashCode() & 0x7fffffff);
        }
    }

    /**
     * True when {@code computeModuleId} could only produce a content hash — the compilation root
     * is not under the VibeTags root, so nothing about the module's location identifies it. The
     * caller warns, because an unrecognised id in a file that already carries named regions is far
     * more likely to be a mis-identified module than a genuinely new one (issue #331).
     */
    public static boolean isUnidentifiableModule(Path compilationRoot, Path vibetagsRoot) {
        if (compilationRoot.equals(vibetagsRoot)) return false;
        try {
            Path rel = vibetagsRoot.relativize(compilationRoot);
            return rel.getNameCount() > 0 && "..".equals(rel.getName(0).toString());
        } catch (IllegalArgumentException e) {
            return true;
        }
    }

    /** Strips anything that has no business in a filename. */
    public static String sanitizeId(String raw) {
        return raw.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    /**
     * The sidecar id for one source set of a module: the module id itself for the primary source
     * set, and {@code <moduleId>__<sourceSet>} for any other. Keeping them in separate files is
     * what stops the {@code test-compile} round from overwriting what {@code compile} wrote
     * (issue #330); they are merged back under one region id when the shared files are written.
     */
    public static String scopedModuleId(String moduleId, String sourceSet) {
        if (sourceSet == null || sourceSet.isBlank() || ModuleIdentity.MAIN.equals(sourceSet)) {
            return moduleId;
        }
        return moduleId + SOURCE_SET_SEPARATOR + sanitizeId(sourceSet);
    }

    /**
     * Computes the module path (relative to the VibeTags root) used for staleness detection.
     * Returns {@code ""} when the module IS the root.
     */
    public static String computeModulePath(Path compilationRoot, Path vibetagsRoot) {
        try {
            Path rel = vibetagsRoot.relativize(compilationRoot);
            String relStr = rel.toString();
            if (relStr.isEmpty() || ".".equals(relStr)) return "";
            // Out-of-tree compilation root (relative path escapes upward with ".."): there is no
            // meaningful module path under the root, and resolving the ".."-path for the staleness
            // check in readAll() is unreliable across symlinked temp dirs — notably macOS, where
            // /var -> /private/var adds a level, so the ".." count (derived from the symlink path)
            // over-shoots and lands on a non-existent directory, wrongly pruning the sidecar.
            // Treat it as root-like ("") so readAll() skips the directory-existence check entirely.
            if (rel.getNameCount() > 0 && "..".equals(rel.getName(0).toString())) return "";
            return relStr;
        } catch (IllegalArgumentException e) {
            return "";
        }
    }
}
