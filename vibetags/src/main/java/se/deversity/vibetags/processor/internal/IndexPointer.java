package se.deversity.vibetags.processor.internal;

import org.jspecify.annotations.Nullable;
import se.deversity.vibetags.processor.internal.content.GranularPairing;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The text a lean reactor root ({@code .vibetags-root-index}) writes in place of a module's
 * embedded aggregate body: where that module keeps its own guardrails, judged from the module
 * directory's own opt-in files.
 *
 * <p>A pointer is made only when the module keeps output of its own for the aggregate, its rules
 * directory or its aggregate file. Otherwise there is none and the body stays embedded, so no
 * guardrail is dropped from the root.
 */
final class IndexPointer {

    private IndexPointer() {
    }

    /**
     * The pointer for each aggregate in {@code contributed} that the module at {@code moduleDir}
     * keeps output of its own for, keyed by aggregate service key, in {@code contributed}'s order.
     *
     * @param moduleDir   the module's directory, which must exist
     * @param modulePath  the module's path relative to the reactor root, as the pointer names it
     * @param contributed the aggregates this module contributes a body to
     */
    static Map<String, String> forModule(Path moduleDir, String modulePath, List<String> contributed) {
        // Only the keys text() consults, and only for aggregates this module actually contributes
        // to. resolveActiveServices would stat every opt-in path instead: measured at 85 per call,
        // 4 calls per build of the indexed example, 340 of that build's 850 opt-in stats, to read
        // 8 answers. Its one post-filter drops codex, which is not among them, so narrowing changes
        // no verdict.
        Map<String, Path> moduleFiles = ServiceRegistry.buildServiceFileMap(moduleDir);
        Set<String> moduleActive = new LinkedHashSet<>();
        for (String agg : contributed) {
            GranularPairing pairing = GranularPairing.forAggregate(agg);
            if (pairing != null) {
                addIfOptedIn(moduleActive, moduleFiles, agg);
                addIfOptedIn(moduleActive, moduleFiles, pairing.granularKey());
            }
        }
        Map<String, String> pointers = new LinkedHashMap<>();
        for (String agg : contributed) {
            String pointer = text(agg, modulePath, moduleActive);
            if (pointer != null) {
                pointers.put(agg, pointer);
            }
        }
        return pointers;
    }

    /**
     * The pointer that replaces a module's embedded body for {@code service}, or {@code null} when
     * the service has no granular sibling or the module keeps neither of its files.
     *
     * @param moduleActive the service keys opted in under the module's own directory; the pointer
     *                     names only the files the module actually generates
     */
    static @Nullable String text(String service, String modulePath, Set<String> moduleActive) {
        GranularPairing pairing = GranularPairing.forAggregate(service);
        if (pairing == null) {
            return null;
        }
        boolean hasGranular = moduleActive.contains(pairing.granularKey());
        boolean hasAggregate = moduleActive.contains(service);
        if (!hasGranular && !hasAggregate) {
            return null; // the module keeps nothing of its own: its body stays embedded
        }

        String mp = PathStrings.forwardSlashes(modulePath);
        StringBuilder p = new StringBuilder();
        p.append("Guardrails for module `").append(mp).append("` are maintained in that module's own files");
        if (hasGranular) {
            p.append(", in the scoped rules under `").append(mp).append('/').append(pairing.scopedDir())
             .append("/` (")
             .append(pairing.loadsScopedFilesOnOpen()
                 ? "loaded automatically when you open a matching source file"
                 : "not loaded by themselves: open the matching rule file before you edit a source file")
             .append(')');
        }
        if (hasAggregate) {
            p.append(hasGranular ? " and `" : ", in `").append(mp).append('/').append(pairing.aggregateFile()).append('`');
        }
        p.append(". Consult those for this module's full guardrails.");
        return p.toString();
    }

    /** Adds {@code key} to {@code into} when its file or directory is present under the module. */
    private static void addIfOptedIn(Set<String> into, Map<String, Path> moduleFiles, String key) {
        Path file = moduleFiles.get(key);
        if (file != null && ServiceRegistry.isOptedIn(key, file)) {
            into.add(key);
        }
    }
}
