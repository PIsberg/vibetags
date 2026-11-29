package se.deversity.vibetags.processor.internal;

import org.jspecify.annotations.Nullable;
import se.deversity.vibetags.annotations.AIContext;
import se.deversity.vibetags.processor.internal.content.GranularBody;
import se.deversity.vibetags.processor.internal.content.GranularContribution;
import se.deversity.vibetags.processor.internal.content.RoleConfig;
import se.deversity.vibetags.processor.model.TaggedElement;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Writes granular rule files for Cursor (.mdc), Claude, Windsurf, Copilot, Trae, Roo, and similar
 * platforms. By default each annotated class/package becomes one file in the platform's rules
 * directory. When a {@link RoleConfig} is supplied (a {@code .vibetags-roles} config is present),
 * elements matching a role are instead grouped into one human-named file per role (e.g.
 * {@code api-endpoints.md}); elements matching no role keep their per-class file.
 *
 * <p>Returns the set of qNames/role-stems written so the caller can pass them to
 * {@link GuardrailFileWriter#cleanupGranularDirectory(Path, String, Set)} as the exclude list,
 * preventing a delete-then-recreate cycle on each compile.
 */
@AIContext(
    focus = "Writes granular rule files (per-class, or role-grouped when .vibetags-roles is present) for Cursor, Windsurf, Trae, Roo, and similar platforms; cleanup runs AFTER write to avoid delete-then-recreate cycles",
    avoids = "Running cleanup before write — would delete files that are about to be recreated, causing spurious filesystem events and empty windows for incremental build tools"
)
public final class GranularRulesWriter {

    private final GuardrailFileWriter fileWriter;

    public GranularRulesWriter(GuardrailFileWriter fileWriter) {
        this.fileWriter = fileWriter;
    }

    /** Per-class granular writing (no role routing). */
    public Set<String> writeAll(Map<TaggedElement, GranularBody> elementRules,
                                Map<String, Path> serviceFiles,
                                Set<String> activeServices) {
        return writeAll(elementRules, serviceFiles, activeServices, null);
    }

    /**
     * Writes granular rule files for all active platforms.
     *
     * @param elementRules    map of owning class/package element → accumulated rules markdown
     * @param serviceFiles    service-key → directory path map
     * @param activeServices  currently-active services (controls which platforms get files)
     * @param roles           role routing config, or {@code null}/empty for per-class behavior
     * @return qNames (per-class) and role stems (filename minus extension) of files just written
     */
    public Set<String> writeAll(Map<TaggedElement, GranularBody> elementRules,
                                Map<String, Path> serviceFiles,
                                Set<String> activeServices,
                                @Nullable RoleConfig roles) {
        return writeAll(elementRules, serviceFiles, activeServices, roles, Map.of());
    }

    /**
     * As above, but publishing every module's contribution to a file rather than only this
     * compilation's (<a href="https://github.com/PIsberg/vibetags/issues/365">issue #365</a>).
     *
     * <p>A role declared in a reactor-root {@code .vibetags-roles} can match classes in several
     * modules, and all of them resolve the same output path — so each module's compile replaced the
     * file with its own classes alone and the siblings' guardrails vanished, silently and
     * nondeterministically (whichever module compiled last won). Two source sets of one module
     * collide the same way. {@code mergedByStem} carries what every sidecar recorded for that stem,
     * merged; a stem it does not mention keeps this compilation's own rendering, which is what makes
     * the single-module output byte-for-byte unchanged.
     *
     * @param mergedByStem stem → merged contribution, from {@code ModuleSidecar.mergeGranular}
     */
    public Set<String> writeAll(Map<TaggedElement, GranularBody> elementRules,
                                Map<String, Path> serviceFiles,
                                Set<String> activeServices,
                                @Nullable RoleConfig roles,
                                Map<String, GranularContribution> mergedByStem) {
        return write(elementRules, serviceFiles, activeServices, roles, "", List.of(), mergedByStem);
    }

    /**
     * Writes {@code elementRules} into <em>another</em> module's granular directories (issue #312).
     * Identical to {@link #writeAll} except that every filename carries {@code filePrefix} — which
     * namespaces the source module so two producers mirroring into the same target never collide or
     * clean up each other's files — and {@code extraGlobs} are appended to each file's frontmatter
     * so the mirrored rules actually match the target module's own sources.
     *
     * <p>No cross-module merge applies: the prefix already makes every mirrored stem unique to its
     * source module, so there is no shared file for two compilations to overwrite.
     *
     * @param filePrefix reserved filename prefix, e.g. {@code mirrored-payments-core-}
     * @param extraGlobs globs appended after the rule's own glob(s)
     * @return the prefixed stems written, for {@link #cleanupMirrored}
     */
    public Set<String> writeMirrored(Map<TaggedElement, GranularBody> elementRules,
                                     Map<String, Path> serviceFiles,
                                     Set<String> activeServices,
                                     @Nullable RoleConfig roles,
                                     String filePrefix,
                                     List<String> extraGlobs) {
        return write(elementRules, serviceFiles, activeServices, roles, filePrefix, extraGlobs, Map.of());
    }

    /**
     * What this compilation contributes to each granular rule file, keyed by stem — the globs its
     * frontmatter needs and the rendered body — without touching the filesystem.
     *
     * <p>Recorded in the module sidecar, where it does two jobs. Its <em>keys</em> are the filenames
     * this round will write, which sibling compilations read as cleanup exclusions — without them a
     * round deletes every rule file it did not itself write, which is every main-source rule file
     * when the round is {@code test-compile}
     * (<a href="https://github.com/PIsberg/vibetags/issues/330">issue #330</a>). Its <em>values</em>
     * are what those files should contain, so a file several modules write is merged rather than
     * replaced (issue #365).
     *
     * <p>Both come from {@link GranularPlan#of}, the same plan {@link #write} writes from, so a recorded
     * contribution can never name or describe a file that would have been written differently.
     */
    public static Map<String, GranularContribution> contributionsFor(
            Map<TaggedElement, GranularBody> elementRules, @Nullable RoleConfig roles) {
        Map<String, GranularContribution> contributions = new LinkedHashMap<>();
        GranularPlan.of(elementRules, roles, "", List.of())
            .forEach((stem, unit) -> contributions.put(stem,
                unit.content().named(unit.displayName(), unit.description())));
        return contributions;
    }

    private Set<String> write(Map<TaggedElement, GranularBody> elementRules,
                              Map<String, Path> serviceFiles,
                              Set<String> activeServices,
                              @Nullable RoleConfig roles,
                              String filePrefix,
                              List<String> extraGlobs,
                              Map<String, GranularContribution> mergedByStem) {
        List<GranularFormat> formats = activeFormats(activeServices);
        if (formats.isEmpty()) {
            return new LinkedHashSet<>();
        }

        Map<String, GranularPlan.Unit> units = GranularPlan.of(elementRules, roles, filePrefix, extraGlobs);
        noteStemsDifferingOnlyInCase(units.keySet());

        Set<String> writtenQNames = new LinkedHashSet<>();
        for (Map.Entry<String, GranularPlan.Unit> planned : units.entrySet()) {
            String stem = planned.getKey();
            writtenQNames.add(stem);
            writeUnit(stem, effectiveUnit(planned.getValue(), mergedByStem.get(stem)), formats, serviceFiles);
        }
        return writtenQNames;
    }

    private static List<GranularFormat> activeFormats(Set<String> activeServices) {
        List<GranularFormat> formats = new ArrayList<>();
        for (GranularFormat f : GranularFormat.ALL) {
            if (activeServices.contains(f.serviceKey)) {
                formats.add(f);
            }
        }
        return formats;
    }

    /**
     * The merged view wins when there is one, because it already contains this module's own
     * contribution — the sidecar was written before it was read. Its globs are taken whole rather
     * than unioned with the local ones so that every module writing this file writes the same
     * bytes; a per-module union would order them per module and churn the diff.
     */
    private static GranularPlan.Unit effectiveUnit(GranularPlan.Unit local, @Nullable GranularContribution merged) {
        if (merged == null || merged.isEmpty() || merged.globs().isEmpty()) {
            return local;
        }
        // The heading follows the merged view too, or a file two modules write under
        // two spellings of one name is headed by whichever compiled last (issue #579).
        // A merge assembled from sidecars that carry no naming (an older sibling's)
        // keeps this module's own heading, as before.
        String displayName = merged.isNamed() ? merged.displayName() : local.displayName();
        String description = merged.isNamed() ? merged.description() : local.description();
        return new GranularPlan.Unit(displayName, description, merged);
    }

    private void writeUnit(String stem, GranularPlan.Unit unit, List<GranularFormat> formats, Map<String, Path> serviceFiles) {
        List<String> globs = unit.content().globs();
        String body = unit.content().body();
        for (GranularFormat f : formats) {
            Path serviceDir = serviceFiles.get(f.serviceKey);
            if (serviceDir != null) {
                fileWriter.writeFileIfChanged(
                    serviceDir.resolve(stem + f.extension).toString(),
                    f.render(unit.description(), unit.displayName(), globs, body), true);
            }
        }
    }

    /**
     * Notes, informationally, that planned rule files differ only in capitalisation.
     *
     * <p>{@code GranularPlan.foldCaseCollisions} already made the collision lossless: every colliding stem
     * carries the same merged content, so whichever names a filesystem collapses, the surviving
     * file holds every element's guardrails. What remains true — and worth a NOTE rather than
     * silence — is that a case-insensitive filesystem holds one file where a case-sensitive one
     * holds several, so the same sources leave a different file <em>count</em> on different
     * machines, and the committed rules directory depends on who compiled it. A NOTE and not a
     * warning, because the build has handled it; a warning on handled behaviour is how a team
     * ends up muting the processor.
     */
    private void noteStemsDifferingOnlyInCase(Set<String> stems) {
        Map<String, List<String>> byFoldedCase = new LinkedHashMap<>();
        for (String stem : stems) {
            byFoldedCase.computeIfAbsent(stem.toLowerCase(Locale.ROOT), k -> new ArrayList<>()).add(stem);
        }
        byFoldedCase.forEach((folded, colliding) -> {
            if (colliding.size() > 1) {
                fileWriter.note("VibeTags: granular rule files " + colliding + " differ only in "
                    + "capitalisation, so they are planned as one merged rule file written under "
                    + "each name - no guardrail is lost either way. A case-insensitive filesystem "
                    + "(the default on Windows and macOS) still holds one file where a "
                    + "case-sensitive one holds " + colliding.size() + ", so the committed rules "
                    + "directory depends on who compiled it. Rename one of the annotated elements, "
                    + "or route them into one role file, to make the layout identical everywhere.");
            }
        });
    }

    /**
     * Removes the generated block of the rule files for {@code stems} from every active granular
     * directory, whatever the round's jurisdiction over that directory otherwise is. A file left with
     * nothing of the developer's in it is deleted, exactly as by the sweep.
     *
     * <p>Named stems only, and that is the whole difference from {@link #cleanupAll}. The sweep
     * cannot run from a reactor module round because it argues from absence — a file nothing has
     * claimed might belong to a sibling whose sidecar this round has not been shown, which is how a
     * cold clone lost 256 tracked rule files (issue #383). These stems are the opposite kind of
     * evidence: they were read out of a sidecar that named them, whose module directory is now
     * gone. That is a positive statement that the module which wrote them has left the build, and
     * it does not get stronger by waiting for the root to compile.
     *
     * <p>The caller is responsible for excluding stems a surviving module still claims, so a role
     * file shared by several modules is never deleted here — it is rewritten without the departed
     * module's share by the ordinary merge.
     *
     * @return the stems whose files were actually removed, sorted, for the destructive-sweep report
     */
    public Set<String> removeStems(Map<String, Path> serviceFiles, Set<String> activeServices,
                                   Set<String> stems) {
        Set<String> removed = new LinkedHashSet<>();
        if (stems.isEmpty()) {
            return removed;
        }
        for (GranularFormat f : GranularFormat.ALL) {
            Path dir = serviceFiles.get(f.serviceKey);
            if (dir == null || !activeServices.contains(f.serviceKey)) {
                continue;
            }
            for (String stem : stems) {
                // Through the writer, never Files.deleteIfExists: the writer invalidates the
                // cache entry (a recorded file that is missing pins the short-circuit off) and,
                // in dry-run, reports the removal instead of performing it. Only the generated
                // block goes, as in the sweep: text the developer added to the file is theirs
                // (invariant 2), and deleting the file by name took it too.
                if (fileWriter.removeGeneratedBlock(dir.resolve(stem + f.extension))) {
                    removed.add(stem);
                }
            }
        }
        return removed;
    }

    /**
     * Removes orphaned granular files for the active platforms, skipping {@code excludeQNames}
     * (the per-class qNames and role stems just written this round).
     */
    public Set<String> cleanupAll(Map<String, Path> serviceFiles, Set<String> activeServices, Set<String> excludeQNames) {
        Set<String> removed = new LinkedHashSet<>();
        for (GranularFormat f : GranularFormat.ALL) {
            Path dir = serviceFiles.get(f.serviceKey);
            if (dir != null && activeServices.contains(f.serviceKey)) {
                removed.addAll(fileWriter.cleanupGranularDirectory(dir, f.extension,
                    withFilesOtherServicesWriteIn(dir, f.extension, serviceFiles, excludeQNames)));
            }
        }
        return removed;
    }

    /**
     * {@code excludeQNames} plus the stem of every file another service writes directly inside
     * {@code dir}.
     *
     * <p>Such a file is not a per-element rule, so it can never be an orphan of the directory. Cline's
     * always-loaded safety file (issue #648) is the case: it sits among the rule files in
     * {@code .clinerules/}, is written by its own service in the aggregate phase, and without this
     * the sweep that runs afterwards read it as a rule file nothing had claimed and scrubbed it in
     * the same round. Derived from the service map rather than naming the file, so the sweep and the
     * registry cannot disagree about it. Every other directory has no such file and gets
     * {@code excludeQNames} back unchanged.
     */
    static Set<String> withFilesOtherServicesWriteIn(Path dir, String extension,
                                                    Map<String, Path> serviceFiles,
                                                    Set<String> excludeQNames) {
        Set<String> exclude = new LinkedHashSet<>();
        for (Path file : serviceFiles.values()) {
            Path name = file.getFileName();
            if (name == null || !dir.equals(file.getParent()) || !name.toString().endsWith(extension)) {
                continue;
            }
            String fileName = name.toString();
            exclude.add(fileName.substring(0, fileName.length() - extension.length()));
        }
        if (exclude.isEmpty()) {
            return excludeQNames;
        }
        exclude.addAll(excludeQNames);
        return exclude;
    }

    /**
     * Removes orphaned <em>mirrored</em> files for one source module, leaving the target module's
     * own rules and every other source module's mirrors alone. Scoped by {@code filePrefix}, which
     * is what lets modules of a reactor compile independently without deleting each other's output.
     */
    public void cleanupMirrored(Map<String, Path> serviceFiles, Set<String> activeServices,
                                String filePrefix, Set<String> excludeQNames) {
        for (GranularFormat f : GranularFormat.ALL) {
            Path dir = serviceFiles.get(f.serviceKey);
            if (dir != null && activeServices.contains(f.serviceKey)) {
                fileWriter.cleanupGranularDirectory(dir, f.extension, excludeQNames, filePrefix);
            }
        }
    }

    /**
     * Stems of the files in the active granular directories whose name begins with one of
     * {@code prefixes}, in the form {@link #cleanupMirrored} takes as its exclusion set.
     *
     * <p>For a module whose mirror namespace is a prefix of a sibling's: {@code mirrored-core-}
     * is how {@code mirrored-core-api-...} begins, so without this core's cleanup read every one
     * of core-api's mirrored files as an orphan of its own. The extension is stripped per format
     * here because only this class knows which of {@code .md} and {@code .instructions.md} a
     * directory uses.
     */
    public Set<String> stemsWithPrefix(Map<String, Path> serviceFiles, Set<String> activeServices,
                                       java.util.Collection<String> prefixes) {
        Set<String> stems = new LinkedHashSet<>();
        if (prefixes.isEmpty()) {
            return stems;
        }
        for (GranularFormat f : GranularFormat.ALL) {
            Path dir = serviceFiles.get(f.serviceKey);
            if (dir != null && activeServices.contains(f.serviceKey) && java.nio.file.Files.isDirectory(dir)) {
                collectPrefixedStems(dir, f.extension, prefixes, stems);
            }
        }
        return stems;
    }

    private static void collectPrefixedStems(Path dir, String extension,
                                             java.util.Collection<String> prefixes, Set<String> stems) {
        try (java.util.stream.Stream<Path> files = java.nio.file.Files.list(dir)) {
            for (Path file : files.toList()) {
                String name = String.valueOf(file.getFileName());
                if (name.endsWith(extension) && startsWithAny(name, prefixes)) {
                    stems.add(name.substring(0, name.length() - extension.length()));
                }
            }
        } catch (java.io.IOException ignored) {
            // A directory this build cannot list has nothing in it to protect; the cleanup
            // that follows cannot list it either.
        }
    }

    private static boolean startsWithAny(String name, java.util.Collection<String> prefixes) {
        for (String prefix : prefixes) {
            if (name.startsWith(prefix)) {
                return true;
            }
        }
        return false;
    }
}
