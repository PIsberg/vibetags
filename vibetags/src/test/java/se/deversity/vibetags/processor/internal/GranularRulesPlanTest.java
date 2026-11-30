package se.deversity.vibetags.processor.internal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import se.deversity.vibetags.processor.TaggedElements;
import se.deversity.vibetags.processor.internal.content.GranularBody;
import se.deversity.vibetags.processor.internal.content.GranularContribution;
import se.deversity.vibetags.processor.internal.content.GranularSections;
import se.deversity.vibetags.processor.internal.content.RoleConfig;
import se.deversity.vibetags.processor.model.TaggedElement;

import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.Name;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Which granular rule files a round plans and what each holds, through
 * {@code GranularRulesWriter.contributionsFor}: the stem, the heading name, the description, the
 * globs and the body, compared whole per file.
 *
 * <p>Per-class files, role files (two roles sharing one sanitized stem, a role named only by FQN),
 * stems that differ only in capitalisation (#510) or not at all, and the order of everything. The
 * mirrored prefix and extra globs only reach a file, so one case writes and reads it.
 */
class GranularRulesPlanTest {

    @TempDir
    Path root;

    private static TaggedElement element(String fqn, ElementKind kind) {
        Element e = mock(Element.class);
        when(e.toString()).thenReturn(fqn);
        when(e.getKind()).thenReturn(kind);
        Name name = mock(Name.class);
        when(name.toString()).thenReturn(fqn.substring(fqn.lastIndexOf('.') + 1));
        when(e.getSimpleName()).thenReturn(name);
        return TaggedElements.tagged(e);
    }

    private static TaggedElement type(String fqn) {
        return element(fqn, ElementKind.CLASS);
    }

    private static GranularBody body(TaggedElement owner, String title, String line) {
        GranularBody body = new GranularBody();
        body.add(new GranularBody.Entry(owner, owner, title, List.of(line)));
        return body;
    }

    private RoleConfig roles(String config) throws IOException {
        Files.writeString(root.resolve(RoleConfig.FILE_NAME), config);
        RoleConfig roles = RoleConfig.load(root);
        assertNotNull(roles);
        return roles;
    }

    private static void assertContribution(GranularContribution c, String displayName, String description,
                                           List<String> globs, String body) {
        assertEquals(displayName, c.displayName(), "heading name");
        assertEquals(description, c.description(), "description");
        assertEquals(globs, c.globs(), "globs");
        assertEquals(body, c.body(), "body");
    }

    private static String topic(GranularBody... bodies) {
        List<GranularBody.Entry> entries = new ArrayList<>();
        for (GranularBody b : bodies) {
            entries.addAll(b.entries());
        }
        return GranularSections.renderTopic(entries).trim();
    }

    @Test
    @DisplayName("per class: one file per owner, stem = granular qName, named and globbed after its source file")
    void perClass() {
        TaggedElement foo = type("com.example.Foo");
        TaggedElement bar = type("com.example.Bar");
        Map<TaggedElement, GranularBody> rules = new LinkedHashMap<>();
        rules.put(foo, body(foo, "Locked", "- reason: a"));
        rules.put(bar, body(bar, "Audit", "- reason: b"));

        Map<String, GranularContribution> plan = GranularRulesWriter.contributionsFor(rules, null);

        assertEquals(List.of(foo.granularQName(), bar.granularQName()), List.copyOf(plan.keySet()));
        assertContribution(plan.get(foo.granularQName()), "Foo", "AI rules for " + foo,
            List.of("**/" + foo.sourceFile()), rules.get(foo).toString().trim());
        assertContribution(plan.get(bar.granularQName()), "Bar", "AI rules for " + bar,
            List.of("**/" + bar.sourceFile()), rules.get(bar).toString().trim());
    }

    @Test
    @DisplayName("a package owner's glob covers the package directory's Java files")
    void packageGlob() {
        TaggedElement pkg = element("com.example.api", ElementKind.PACKAGE);
        Map<TaggedElement, GranularBody> rules = Map.of(pkg, body(pkg, "Locked", "- reason: p"));

        GranularContribution c = GranularRulesWriter.contributionsFor(rules, null).get(pkg.granularQName());

        assertEquals(List.of("**/" + pkg.simpleName() + "/**/*.java"), c.globs());
    }

    @Test
    @DisplayName("empty roles behave as no roles")
    void emptyRolesAreNoRoles() throws IOException {
        TaggedElement foo = type("com.example.Foo");
        Map<TaggedElement, GranularBody> rules = Map.of(foo, body(foo, "Locked", "- reason: a"));

        assertEquals(GranularRulesWriter.contributionsFor(rules, null).keySet(),
            GranularRulesWriter.contributionsFor(rules, roles("# nothing but a comment\n")).keySet());
    }

    @Test
    @DisplayName("roles: matched owners share the role's file, globbed by the role, in config order; the rest keep per-class files, listed first")
    void roleFiles() throws IOException {
        TaggedElement web = type("com.example.WebController");
        TaggedElement api = type("com.example.ApiController");
        TaggedElement plain = type("com.example.Plain");
        Map<TaggedElement, GranularBody> rules = new LinkedHashMap<>();
        rules.put(web, body(web, "Locked", "- reason: w"));
        rules.put(plain, body(plain, "Audit", "- reason: p"));
        rules.put(api, body(api, "Locked", "- reason: a"));
        RoleConfig roles = roles("controllers = **/*Controller.java, **/web/**\n");

        Map<String, GranularContribution> plan = GranularRulesWriter.contributionsFor(rules, roles);

        assertEquals(List.of(plain.granularQName(), "controllers"), List.copyOf(plan.keySet()));
        assertContribution(plan.get("controllers"), "controllers", "AI rules for role controllers",
            List.of("**/*Controller.java", "**/web/**"), topic(rules.get(web), rules.get(api)));
    }

    @Test
    @DisplayName("a role named only by FQN is globbed by its members' own files")
    void fqnOnlyRole() throws IOException {
        TaggedElement a = type("com.example.A");
        TaggedElement b = type("com.example.B");
        Map<TaggedElement, GranularBody> rules = new LinkedHashMap<>();
        rules.put(a, body(a, "Locked", "- reason: a"));
        rules.put(b, body(b, "Locked", "- reason: b"));

        GranularContribution c = GranularRulesWriter.contributionsFor(rules,
            roles("pair = com.example.A, com.example.B\n")).get("pair");

        assertContribution(c, "pair", "AI rules for role pair",
            List.of("**/" + a.sourceFile(), "**/" + b.sourceFile()), topic(rules.get(a), rules.get(b)));
    }

    @Test
    @DisplayName("two roles one filename apart in spelling share one file naming both, each role's globs kept (#365)")
    void rolesSharingAStem() throws IOException {
        TaggedElement a = type("com.example.A");
        TaggedElement b = type("com.example.B");
        Map<TaggedElement, GranularBody> rules = new LinkedHashMap<>();
        rules.put(a, body(a, "Locked", "- reason: a"));
        rules.put(b, body(b, "Audit", "- reason: b"));

        Map<String, GranularContribution> plan = GranularRulesWriter.contributionsFor(rules,
            roles("api endpoints = com.example.A\napi-endpoints = **/B.java\n"));

        assertEquals(List.of("api-endpoints"), List.copyOf(plan.keySet()));
        assertContribution(plan.get("api-endpoints"), "api endpoints, api-endpoints",
            "AI rules for role api endpoints, api-endpoints",
            List.of("**/" + a.sourceFile(), "**/B.java"), topic(rules.get(a), rules.get(b)));
    }

    @Test
    @DisplayName("stems differing only in case: one merged file written under each name, byte for byte the same (#510)")
    void caseCollision() {
        TaggedElement upper = type("com.example.Foo");
        TaggedElement lower = type("com.example.foo");
        TaggedElement other = type("com.example.Other");
        Map<TaggedElement, GranularBody> rules = new LinkedHashMap<>();
        rules.put(upper, body(upper, "Locked", "- reason: upper"));
        rules.put(other, body(other, "Locked", "- reason: other"));
        rules.put(lower, body(lower, "Audit", "- reason: lower"));

        Map<String, GranularContribution> plan = GranularRulesWriter.contributionsFor(rules, null);

        assertEquals(List.of(upper.granularQName(), lower.granularQName(), other.granularQName()),
            List.copyOf(plan.keySet()), "the collision group takes the place of its first member");
        GranularContribution merged = plan.get(upper.granularQName());
        assertContribution(merged, "Foo, foo", "AI rules for " + upper + ", " + lower,
            List.of("**/" + upper.sourceFile(), "**/" + lower.sourceFile()), topic(rules.get(upper), rules.get(lower)));
        assertEquals(merged, plan.get(lower.granularQName()));
        assertContribution(plan.get(other.granularQName()), "Other", "AI rules for " + other,
            List.of("**/" + other.sourceFile()), rules.get(other).toString().trim());
    }

    @Test
    @DisplayName("two owners with the very same stem fold into one file under it, neither lost")
    void equalStems() {
        TaggedElement underscore = type("com.example.A_B");
        TaggedElement dollar = type("com.example.A$B");
        Map<TaggedElement, GranularBody> rules = new LinkedHashMap<>();
        rules.put(underscore, body(underscore, "Locked", "- reason: one"));
        rules.put(dollar, body(dollar, "Locked", "- reason: two"));
        assertEquals(underscore.granularQName(), dollar.granularQName(), "precondition: one stem");

        Map<String, GranularContribution> plan = GranularRulesWriter.contributionsFor(rules, null);

        assertEquals(List.of(underscore.granularQName()), List.copyOf(plan.keySet()));
        assertEquals(topic(rules.get(underscore), rules.get(dollar)), plan.get(underscore.granularQName()).body());
    }

    @Test
    @DisplayName("a role file and a per-class file that differ only in case fold too")
    void roleAndClassCaseCollision() throws IOException {
        TaggedElement inRole = type("com.example.Member");
        TaggedElement named = type("Payments");
        Map<TaggedElement, GranularBody> rules = new LinkedHashMap<>();
        rules.put(inRole, body(inRole, "Locked", "- reason: m"));
        rules.put(named, body(named, "Audit", "- reason: p"));

        Map<String, GranularContribution> plan = GranularRulesWriter.contributionsFor(rules,
            roles("payments = com.example.Member\n"));

        assertEquals(Set.of("Payments", "payments"), plan.keySet());
        GranularContribution merged = plan.get("payments");
        assertEquals(merged, plan.get("Payments"));
        assertEquals("Payments, payments", merged.displayName());
        assertEquals("AI rules for " + named + ", role payments", merged.description());
    }

    @Test
    @DisplayName("mirrored: every stem carries the prefix and every file the extra globs after its own, without repeats")
    void mirroredPrefixAndExtraGlobs() throws IOException {
        TaggedElement foo = type("com.example.Foo");
        Map<TaggedElement, GranularBody> rules = Map.of(foo, body(foo, "Locked", "- reason: a"));
        Path dir = Files.createDirectories(root.resolve(".claude/rules"));
        GranularRulesWriter writer = new GranularRulesWriter(new GuardrailFileWriter("# Generated by VibeTags | x\n", null, null, null));

        Set<String> stems = writer.writeMirrored(rules, Map.of("claude_granular", dir), Set.of("claude_granular"), null,
            "mirrored-core-", List.of("app/src/**", "**/" + foo.sourceFile(), "app/test/**"));

        String stem = "mirrored-core-" + foo.granularQName();
        assertEquals(Set.of(stem), stems);
        String text = Files.readString(dir.resolve(stem + ".md"));
        int own = text.indexOf("**/" + foo.sourceFile());
        int src = text.indexOf("app/src/**");
        int test = text.indexOf("app/test/**");
        assertTrue(own >= 0 && own < src && src < test, text);
        assertEquals(own, text.lastIndexOf("**/" + foo.sourceFile()), "the own glob is listed once: " + text);
    }
}
