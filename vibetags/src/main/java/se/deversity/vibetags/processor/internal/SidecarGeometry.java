package se.deversity.vibetags.processor.internal;

import org.jspecify.annotations.Nullable;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Where a sidecar says its module lives: the module directory, the source set and the source
 * roots it recorded, resolved against the VibeTags root. {@link PartialRoundDetector} decides from
 * these which sidecars describe this compilation, and {@link ModuleSidecar} and
 * {@link ModuleRootResolver} use the same answers. Split out of the detector, which also broke
 * the cycle of {@code ModuleSidecar} calling back into it. Static, and never throws: a recorded
 * value that is not a path resolves to nothing.
 */
final class SidecarGeometry {

    private SidecarGeometry() {}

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
}
