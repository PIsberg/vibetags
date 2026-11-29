package se.deversity.vibetags.processor.internal;

import org.jspecify.annotations.Nullable;
import se.deversity.vibetags.processor.internal.content.GranularBody;
import se.deversity.vibetags.processor.internal.content.GranularContribution;
import se.deversity.vibetags.processor.internal.content.GranularSections;
import se.deversity.vibetags.processor.internal.content.RoleConfig;
import se.deversity.vibetags.processor.model.ElementTag;
import se.deversity.vibetags.processor.model.TaggedElement;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Which granular rule files a round writes and what each one holds, decided without touching the
 * file system: one file per annotated class or package, or one per role when a
 * {@code .vibetags-roles} config routes owners into human-named files, with names that would be one
 * file on some file system folded into one merged file written under each name.
 *
 * <p>{@link GranularRulesWriter} writes from this plan and records the same plan in the module
 * sidecar through {@code contributionsFor}, so a recorded contribution can never describe a file
 * that would have been written differently. {@code GranularRulesPlanTest} pins it per file.
 */
final class GranularPlan {

    private GranularPlan() {
    }

    /**
     * Everything {@code GranularRulesWriter.write} would write, as stem → file, with nothing
     * rendered to disk. Apart from the write so the same plan can be recorded in the sidecar (see
     * {@code GranularRulesWriter.contributionsFor}) and so the merge has one definition of what a
     * stem's content is.
     *
     * @param filePrefix prefix on every stem, {@code ""} except when mirroring into another module
     * @param extraGlobs globs appended after each file's own, de-duplicated
     */
    static Map<String, Unit> of(Map<TaggedElement, GranularBody> elementRules,
                                          @Nullable RoleConfig roles,
                                          String filePrefix,
                                          List<String> extraGlobs) {
        // One name for "roles are on", non-null when they are: a separate boolean flag says the
        // same thing to a reader but nothing to the compiler.
        final RoleConfig activeRoles = (roles != null && !roles.isEmpty()) ? roles : null;
        Routing routing = Routing.of(elementRules, activeRoles);

        // A list, not a map keyed by stem: two elements can plan the same stem outright (the
        // nested com.example.Foo.Bar and the top-level com.example.Foo_Bar both become
        // com-example-Foo-Bar, since every non-alphanumeric character is a dash). Keyed by stem,
        // the second put replaced the first before foldCaseCollisions ever saw it, and one
        // element had no guardrail in any output while the index still pointed at the file.
        List<Map.Entry<String, Planned>> planned = new ArrayList<>();
        routing.unmatched().forEach((owner, body) ->
            planned.add(Map.entry(filePrefix + owner.granularQName(), perClass(owner, body, extraGlobs))));
        roleFilesByStem(routing.roleMembers(), filePrefix).forEach((stem, rolesInFile) ->
            planned.add(Map.entry(stem, roleFile(rolesInFile, elementRules, activeRoles, extraGlobs))));
        return foldCaseCollisions(planned);
    }

    /**
     * Owners split into role members (first match, config order) and the unmatched. Insertion order
     * is preserved so output stays deterministic ({@code elementRules} is a {@code LinkedHashMap}).
     *
     * @param roleMembers role name to its members, in the order roles were first matched
     * @param unmatched   the owners no role claims, each with its body
     */
    private record Routing(Map<String, List<TaggedElement>> roleMembers,
                           Map<TaggedElement, GranularBody> unmatched) {

        static Routing of(Map<TaggedElement, GranularBody> elementRules, @Nullable RoleConfig activeRoles) {
            Routing routing = new Routing(new LinkedHashMap<>(), new LinkedHashMap<>());
            elementRules.forEach((owner, body) -> {
                String role = activeRoles != null ? activeRoles.roleFor(owner).orElse(null) : null;
                if (role != null) {
                    routing.roleMembers().computeIfAbsent(role, k -> new ArrayList<>()).add(owner);
                } else {
                    routing.unmatched().put(owner, body);
                }
            });
            return routing;
        }
    }

    /** One file for one class or package, named after it: the output before roles existed. */
    private static Planned perClass(TaggedElement owner, GranularBody body, List<String> extraGlobs) {
        List<String> globs = withExtra(List.of(defaultGlob(owner)), extraGlobs);
        return new Planned(owner.simpleName(), String.valueOf(owner), globs, body.entries(),
            new Unit(owner.simpleName(), "AI rules for " + owner,
                new GranularContribution(globs, body.toString().trim())));
    }

    /**
     * The roles grouped by the file they are written to. Grouped by the stem first, because the
     * stem is what a file is: {@link RoleConfig#sanitize} maps everything a filename cannot carry to
     * a dash, so "api endpoints" and "api-endpoints" are two roles with one filename. Planning them
     * one at a time let the second overwrite the first and the first role's classes lost their rule
     * file with nothing said, while the scoped-rules index went on pointing them at the survivor. A
     * file several producers write is merged, never replaced, the same answer the multi-module case
     * gives (issue #365).
     */
    private static Map<String, Map<String, List<TaggedElement>>> roleFilesByStem(
            Map<String, List<TaggedElement>> roleMembers, String filePrefix) {
        Map<String, Map<String, List<TaggedElement>>> byStem = new LinkedHashMap<>();
        roleMembers.forEach((roleName, members) ->
            byStem.computeIfAbsent(filePrefix + RoleConfig.sanitize(roleName), k -> new LinkedHashMap<>())
                  .put(roleName, members));
        return byStem;
    }

    /** One human-named file for every role written under one stem, its members' stanzas together. */
    private static Planned roleFile(Map<String, List<TaggedElement>> rolesInFile,
                                    Map<TaggedElement, GranularBody> elementRules,
                                    @Nullable RoleConfig activeRoles, List<String> extraGlobs) {
        List<TaggedElement> members = new ArrayList<>();
        Set<String> globs = new LinkedHashSet<>();
        rolesInFile.forEach((roleName, ofRole) -> {
            members.addAll(ofRole);
            List<String> declared = activeRoles == null ? List.of() : activeRoles.globsFor(roleName);
            if (declared.isEmpty()) {
                // Role defined only by FQNs: derive globs from its own members' class/package
                // globs. Per role rather than per stem: a role with no globs sharing a filename
                // with one that has them still needs its members reachable.
                for (TaggedElement m : ofRole) {
                    globs.add(defaultGlob(m));
                }
            } else {
                globs.addAll(declared);
            }
        });
        List<String> fileGlobs = withExtra(new ArrayList<>(globs), extraGlobs);
        // A role file spans several owners, so its stanzas are re-rendered together in qualified
        // mode: organised by topic (section) with fully-qualified element headings, and with each
        // section's shared rule sentence hoisted once instead of repeated per element (issue #313).
        List<GranularBody.Entry> stanzas = new ArrayList<>();
        for (TaggedElement m : members) {
            GranularBody memberBody = elementRules.get(m);
            if (memberBody != null) {
                stanzas.addAll(memberBody.entries());
            }
        }
        // One name is the name; several are all named, so the heading says which config lines feed
        // the file rather than picking one and looking like the others were dropped.
        String displayName = String.join(", ", rolesInFile.keySet());
        return new Planned(displayName, "role " + displayName, fileGlobs, stanzas,
            new Unit(displayName, "AI rules for role " + displayName,
                new GranularContribution(fileGlobs, GranularSections.renderTopic(stanzas).trim())));
    }

    /**
     * Plans whose stems differ only in capitalisation become one merged rule file written under
     * <em>each</em> of the colliding names (<a
     * href="https://github.com/PIsberg/vibetags/issues/510">issue #510</a>).
     *
     * <p>On a case-insensitive filesystem — the default on Windows and macOS — the colliding names
     * are one physical file, and before this fold the second write landed on the first: one
     * element's guardrails were gone while the scoped-rules index still pointed at them. Writing
     * the merged content under every colliding name is the one layout that loses nothing anywhere
     * and changes no stem, so {@code RoleConfig.granularStemFor} stays the single source of truth
     * and the index cannot drift. The colliding files are byte-identical on purpose: on a
     * case-insensitive filesystem the later writes then match the first byte for byte and skip,
     * and the file every index entry reaches carries every element that resolves to it. The same
     * answer the role-name collision above and the multi-module merge (issue #365) already give:
     * a file several producers write is merged, never replaced.
     *
     * <p>A plan with no case collisions — every ordinary build — takes the singleton branch for
     * every stem and produces byte-for-byte what it produced before the fold existed.
     */
    private static Map<String, Unit> foldCaseCollisions(List<Map.Entry<String, Planned>> planned) {
        // Equal stems fold here too, the same way: they are the limiting case of a case
        // collision, one physical file on every filesystem, and the merged unit written under
        // the one name carries every element that resolves to it.
        Map<String, List<Map.Entry<String, Planned>>> byFoldedCase = new LinkedHashMap<>();
        for (Map.Entry<String, Planned> entry : planned) {
            byFoldedCase.computeIfAbsent(entry.getKey().toLowerCase(Locale.ROOT), k -> new ArrayList<>())
                .add(entry);
        }

        Map<String, Unit> units = new LinkedHashMap<>();
        for (List<Map.Entry<String, Planned>> colliding : byFoldedCase.values()) {
            if (colliding.size() == 1) {
                units.put(colliding.get(0).getKey(), colliding.get(0).getValue().rendered());
                continue;
            }
            List<String> displayNames = new ArrayList<>();
            List<String> subjects = new ArrayList<>();
            Set<String> globs = new LinkedHashSet<>();
            List<GranularBody.Entry> stanzas = new ArrayList<>();
            for (Map.Entry<String, Planned> entry : colliding) {
                Planned p = entry.getValue();
                displayNames.add(p.displayName());
                subjects.add(p.subject());
                globs.addAll(p.globs());
                stanzas.addAll(p.stanzas());
            }
            // Qualified rendering, like a role file: the file now covers several elements, so each
            // stanza's heading must say which fully-qualified element it binds.
            Unit merged = new Unit(String.join(", ", displayNames),
                "AI rules for " + String.join(", ", subjects),
                new GranularContribution(new ArrayList<>(globs),
                    GranularSections.renderTopic(stanzas).trim()));
            for (Map.Entry<String, Planned> entry : colliding) {
                units.put(entry.getKey(), merged);
            }
        }
        return units;
    }

    /** One planned granular file: its frontmatter description, its heading name, and its content. */
    record Unit(String displayName, String description, GranularContribution content) {}

    /**
     * A planned file before case-collision folding: the {@link Unit} exactly as the pre-fold code
     * rendered it (what singletons emit, byte for byte), plus the raw ingredients — stanzas, globs,
     * naming — a merged unit is rebuilt from when stems collide case-insensitively.
     */
    private record Planned(String displayName, String subject, List<String> globs,
                           List<GranularBody.Entry> stanzas, Unit rendered) {}

    /**
     * The rule's own globs followed by any mirror globs, de-duplicated and order-preserving. Returns
     * {@code globs} untouched when there is nothing to add, so the ordinary single-glob per-class
     * frontmatter stays byte-for-byte identical.
     */
    private static List<String> withExtra(List<String> globs, List<String> extraGlobs) {
        if (extraGlobs.isEmpty()) {
            return globs;
        }
        Set<String> merged = new LinkedHashSet<>(globs);
        merged.addAll(extraGlobs);
        return new ArrayList<>(merged);
    }

    private static String defaultGlob(TaggedElement owner) {
        // The file the owner's code is in, in its own language: a nested type's outermost type's
        // file, Invoice.kt for a Kotlin class seen through a kapt stub, the real .kt file under KSP
        // (#939). A glob for any other name never loaded the rule.
        return owner.kind() == ElementTag.PACKAGE
            ? "**/" + owner.simpleName() + "/**/*.java"
            : "**/" + owner.sourceFile();
    }
}
