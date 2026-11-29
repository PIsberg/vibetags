package se.deversity.vibetags.processor.internal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import se.deversity.vibetags.processor.TaggedElements;
import se.deversity.vibetags.processor.internal.content.GranularBody;
import se.deversity.vibetags.processor.internal.content.RoleConfig;
import se.deversity.vibetags.processor.model.TaggedElement;

import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.Name;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * {@link GranularPlan#of} with the two arguments {@code contributionsFor} never passes: the
 * mirrored file prefix and extra globs. The plan's shape without them is pinned by
 * {@code GranularRulesPlanTest}.
 */
class GranularPlanTest {

    @TempDir
    Path root;

    private static TaggedElement type(String fqn) {
        Element e = mock(Element.class);
        when(e.toString()).thenReturn(fqn);
        when(e.getKind()).thenReturn(ElementKind.CLASS);
        Name name = mock(Name.class);
        when(name.toString()).thenReturn(fqn.substring(fqn.lastIndexOf('.') + 1));
        when(e.getSimpleName()).thenReturn(name);
        return TaggedElements.tagged(e);
    }

    private static GranularBody body(TaggedElement owner) {
        GranularBody body = new GranularBody();
        body.add(new GranularBody.Entry(owner, owner, "Locked", List.of("- reason: x")));
        return body;
    }

    @Test
    @DisplayName("no owners plan no files")
    void nothing() {
        assertTrue(GranularPlan.of(Map.of(), null, "p-", List.of("a/**")).isEmpty());
    }

    @Test
    @DisplayName("the prefix goes on per-class and role stems alike; the heading and description do not carry it")
    void prefixOnEveryStem() throws IOException {
        TaggedElement plain = type("com.example.Plain");
        TaggedElement member = type("com.example.Member");
        Map<TaggedElement, GranularBody> rules = new LinkedHashMap<>();
        rules.put(plain, body(plain));
        rules.put(member, body(member));
        Files.writeString(root.resolve(RoleConfig.FILE_NAME), "team = com.example.Member\n");

        Map<String, GranularPlan.Unit> plan = GranularPlan.of(rules, RoleConfig.load(root), "mirrored-x-", List.of());

        assertEquals(List.of("mirrored-x-" + plain.granularQName(), "mirrored-x-team"), List.copyOf(plan.keySet()));
        assertEquals("Plain", plan.get("mirrored-x-" + plain.granularQName()).displayName());
        assertEquals("AI rules for role team", plan.get("mirrored-x-team").description());
    }

    @Test
    @DisplayName("extra globs follow each file's own, in order, a repeat of an own glob dropped")
    void extraGlobsFollowTheOwn() throws IOException {
        TaggedElement foo = type("com.example.Foo");
        TaggedElement member = type("com.example.Member");
        Map<TaggedElement, GranularBody> rules = new LinkedHashMap<>();
        rules.put(foo, body(foo));
        rules.put(member, body(member));
        Files.writeString(root.resolve(RoleConfig.FILE_NAME), "team = **/Member.java, **/team/**\n");
        List<String> extra = List.of("app/**", "**/team/**", "**/" + foo.sourceFile(), "lib/**");

        Map<String, GranularPlan.Unit> plan = GranularPlan.of(rules, RoleConfig.load(root), "", extra);

        assertEquals(List.of("**/" + foo.sourceFile(), "app/**", "**/team/**", "lib/**"),
            plan.get(foo.granularQName()).content().globs());
        assertEquals(List.of("**/Member.java", "**/team/**", "app/**", "**/" + foo.sourceFile(), "lib/**"),
            plan.get("team").content().globs());
    }

    @Test
    @DisplayName("a case collision under a prefix still folds, and keeps every member's globs and the extra ones once")
    void prefixedCaseCollision() {
        TaggedElement upper = type("com.example.Foo");
        TaggedElement lower = type("com.example.foo");
        Map<TaggedElement, GranularBody> rules = new LinkedHashMap<>();
        rules.put(upper, body(upper));
        rules.put(lower, body(lower));

        Map<String, GranularPlan.Unit> plan = GranularPlan.of(rules, null, "m-", List.of("app/**"));

        GranularPlan.Unit merged = plan.get("m-" + upper.granularQName());
        assertEquals(merged, plan.get("m-" + lower.granularQName()));
        assertEquals(List.of("**/" + upper.sourceFile(), "app/**", "**/" + lower.sourceFile()), merged.content().globs());
    }
}
