package se.deversity.vibetags.processor;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import javax.tools.Diagnostic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * CodeRabbit's two places for review instructions, and the 20,000 characters it takes in either.
 *
 * <p>docs.coderabbit.ai: {@code reviews.path_instructions} is version 2 only, a version 3 project
 * keeps instructions in {@code .coderabbit/instructions/*.md}, and "one invalid document rejects the
 * whole set" and stops the review. An instruction over the cap is invalid in both, so a large project
 * that opted in could lose its review configuration to VibeTags.
 */
@Tag("e2e")
@DisplayName("CodeRabbit review instructions")
class CodeRabbitInstructionsEndToEndTest {

    private static final String DOCUMENT = ".coderabbit/instructions/vibetags.md";
    private static final String CONFIG = ".coderabbit.yaml";
    private static final int CAP = 20_000;
    private static final int MANY = 260;

    @AfterEach
    void tearDown() {
        VibeTagsLogger.shutdown();
    }

    private static List<String> compile(ProcessorTestHarness h) throws IOException {
        List<String> warnings = h.compileReturningDiagnostics().stream()
            .filter(d -> d.getKind() == Diagnostic.Kind.WARNING || d.getKind() == Diagnostic.Kind.MANDATORY_WARNING)
            .map(d -> d.getMessage(null))
            .filter(m -> m.contains("coderabbit"))
            .collect(Collectors.toList());
        VibeTagsLogger.shutdown();
        return warnings;
    }

    private static ProcessorTestHarness small(Path root, String... optIns) throws IOException {
        ProcessorTestHarness h = new ProcessorTestHarness(root, false);
        for (String optIn : optIns) {
            h.touchOptIn(optIn);
        }
        h.addSource("com.example.billing.Ledger", """
            package com.example.billing;
            import se.deversity.vibetags.annotations.AILocked;
            @AILocked(reason = "Posting order is a contract with the auditor")
            public class Ledger {}
            """);
        h.addSource("com.example.search.Ranker", """
            package com.example.search;
            import se.deversity.vibetags.annotations.AIContext;
            @AIContext(focus = "Ranking weights tuned by hand", avoids = "Reordering the scorers")
            public class Ranker {}
            """);
        return h;
    }

    /** {@value #MANY} classes, every tenth one locked, each with a line of about 150 characters. */
    private static ProcessorTestHarness large(Path root, String... optIns) throws IOException {
        ProcessorTestHarness h = new ProcessorTestHarness(root, false);
        for (String optIn : optIns) {
            h.touchOptIn(optIn);
        }
        for (int i = 0; i < MANY; i++) {
            String name = name(i);
            String note = "note " + name + " " + "x".repeat(90);
            h.addSource("com.example.big." + name, "package com.example.big;\n" + (locked(i)
                ? "@se.deversity.vibetags.annotations.AILocked(reason = \"" + note + "\")\n"
                : "@se.deversity.vibetags.annotations.AIContext(focus = \"" + note + "\", avoids = \"none\")\n")
                + "public class " + name + " {}\n");
        }
        return h;
    }

    private static String name(int i) {
        return String.format("C%03d", i);
    }

    private static boolean locked(int i) {
        return i % 10 == 9;
    }

    private static Map<String, Object> frontMatter(String content) {
        assertTrue(content.startsWith("---\n"), "must open with front matter, was:\n" + content);
        return new Yaml().load(content.substring(4, content.indexOf("\n---\n")));
    }

    private static String body(String content) {
        return content.substring(content.indexOf("\n---\n") + 5);
    }

    private static List<Map<String, Object>> entries(Path root) throws IOException {
        Map<String, Map<String, List<Map<String, Object>>>> config =
            new Yaml().load(Files.readString(root.resolve(CONFIG), StandardCharsets.UTF_8));
        return config.get("reviews").get("path_instructions");
    }

    // ---- the version 3 document ----

    /** The documented fields and no others: "Unknown fields and duplicate YAML keys are errors." */
    @Test
    void theDocumentHasTheFieldsCodeRabbitRequires(@TempDir Path root) throws IOException {
        ProcessorTestHarness h = small(root, DOCUMENT);

        List<String> warnings = compile(h);

        String content = h.readFile(DOCUMENT);
        assertEquals(Map.of("id", "vibetags", "name", "VibeTags guardrails",
            "paths", List.of("**/*.java", "**/*.kt", "**/*.groovy", "**/*.scala")), frontMatter(content));
        assertTrue(body(content).contains("Posting order is a contract with the auditor"), content);
        assertTrue(body(content).contains("Ranking weights tuned by hand"), content);
        assertFalse(content.contains("not listed"), content);
        assertEquals(List.of(), warnings);
    }

    /** Over the cap, CodeRabbit stops the review. What goes first is what a lock does not depend on. */
    @Test
    void aLargeProjectsDocumentStaysUnderTheCapAndKeepsEveryLock(@TempDir Path root) throws IOException {
        ProcessorTestHarness h = large(root, DOCUMENT);

        List<String> warnings = compile(h);

        String body = body(h.readFile(DOCUMENT));
        assertTrue(body.length() <= CAP, "was " + body.length());
        assertTrue(body.length() > CAP * 9 / 10, "and uses the room there is, was " + body.length());
        long kept = IntStream.range(0, MANY).filter(i -> body.contains("note " + name(i) + " ")).count();
        for (int i = 0; i < MANY; i++) {
            assertTrue(!locked(i) || body.contains("note " + name(i) + " "), name(i) + " is locked and missing");
        }
        assertTrue(body.contains((MANY - kept) + " more guardrails are not listed"), "says how many. Was:\n" + body);
        assertEquals(1, warnings.size(), warnings.toString());
        assertTrue(warnings.get(0).contains(DOCUMENT) && warnings.get(0).contains(String.valueOf(MANY - kept)),
            warnings.toString());
    }

    /** Text of the user's own counts too, and VibeTags may not drop it. */
    @Test
    void handWrittenTextThatPushesTheDocumentOverIsWarnedAbout(@TempDir Path root) throws IOException {
        compile(small(root, DOCUMENT));
        Path file = root.resolve(DOCUMENT);
        Files.writeString(file, Files.readString(file) + "\n" + "y".repeat(CAP) + "\n");

        List<String> warnings = compile(small(root));

        assertTrue(Files.readString(file).contains("y".repeat(CAP)), "invariant 2");
        assertEquals(1, warnings.size(), warnings.toString());
        assertTrue(warnings.get(0).contains("stops the review"), warnings.toString());
    }

    @Test
    void everyModuleOfAReactorIsInTheOneDocument(@TempDir Path root) throws IOException {
        Files.createDirectories(root.resolve(DOCUMENT).getParent());
        Files.createFile(root.resolve(DOCUMENT));
        reactor(root, 3);

        String content = Files.readString(root.resolve(DOCUMENT), StandardCharsets.UTF_8);
        assertEquals("vibetags", frontMatter(content).get("id"));
        assertEquals(2, content.lines().filter("---"::equals).count(), "one front matter block:\n" + content);
        assertTrue(content.contains("locked by billing") && content.contains("locked by payments"), content);
    }

    /** Two modules, the first compiled again at the end, each with {@code classes} locked classes. */
    private static void reactor(Path root, int classes) throws IOException {
        for (String module : List.of("billing", "payments", "billing")) {
            Path dir = Files.createDirectories(root.resolve(module));
            Files.writeString(dir.resolve("pom.xml"), "<project><artifactId>" + module + "</artifactId></project>");
            ProcessorTestHarness h = new ProcessorTestHarness(root, false);
            for (int i = 0; i < classes; i++) {
                h.writeSourceFile(module + "/src/main/java/com/example/" + module + "/" + name(i) + ".java",
                    "package com.example." + module + ";\n"
                        + "@se.deversity.vibetags.annotations.AILocked(reason = \"locked by " + module + " "
                        + name(i) + " " + "z".repeat(90) + "\")\npublic class " + name(i) + " {}\n");
            }
            h.compile();
            VibeTagsLogger.shutdown();
        }
    }

    // ---- version 3 beside the document ----

    /** Nothing is wrong and nothing is missing, so a warning on every build would only be noise. */
    @Test
    void aV3ConfigurationBesideTheDocumentIsNotWarnedAbout(@TempDir Path root) throws IOException {
        ProcessorTestHarness h = small(root, CONFIG, DOCUMENT);
        Files.writeString(root.resolve(CONFIG), "version: 3\n");

        List<String> warnings = compile(h);

        assertEquals("version: 3\n", h.readFile(CONFIG));
        assertTrue(h.readFile(DOCUMENT).contains("Posting order is a contract with the auditor"));
        assertEquals(List.of(), warnings);
    }

    @Test
    void aV3ConfigurationAloneIsToldWhichFileToCreate(@TempDir Path root) throws IOException {
        ProcessorTestHarness h = small(root, CONFIG);
        Files.writeString(root.resolve(CONFIG), "version: 3\n");

        List<String> warnings = compile(h);

        assertEquals(1, warnings.size(), warnings.toString());
        assertTrue(warnings.get(0).contains(DOCUMENT), warnings.toString());
        assertFalse(Files.exists(root.resolve(DOCUMENT)), "invariant 1: VibeTags never creates an output file");
    }

    // ---- the version 2 block ----

    /** One entry, as before, and a glob that also matches the Kotlin, Groovy and Scala it describes. */
    @Test
    void aSmallProjectHasOneEntryForEverySourceLanguage(@TempDir Path root) throws IOException {
        compile(small(root, CONFIG));

        List<Map<String, Object>> entries = entries(root);
        assertEquals(1, entries.size());
        assertEquals("**/*.{java,kt,groovy,scala}", entries.get(0).get("path"));
    }

    /** CodeRabbit applies every entry whose glob matches, so more entries lose nothing. */
    @Test
    void aLargeProjectIsSplitIntoEntriesUnderTheCap(@TempDir Path root) throws IOException {
        List<String> warnings = compile(large(root, CONFIG));

        List<Map<String, Object>> entries = entries(root);
        List<String> texts = new ArrayList<>();
        for (Map<String, Object> entry : entries) {
            assertEquals("**/*.{java,kt,groovy,scala}", entry.get("path"));
            texts.add((String) entry.get("instructions"));
        }
        assertTrue(entries.size() > 1, "was one entry of " + texts.get(0).length());
        for (String text : texts) {
            assertTrue(text.length() <= CAP, "was " + text.length());
            assertTrue(text.startsWith("Enforce the following VibeTags guardrails during review."), text);
        }
        String all = String.join("\n", texts);
        for (int i = 0; i < MANY; i++) {
            assertTrue(all.contains("note " + name(i) + " "), name(i) + " is missing");
        }
        assertEquals(List.of(), warnings);
    }

    /** One guardrail alone can be over the cap. It is cut, because the whole file is dropped otherwise. */
    @ParameterizedTest
    @ValueSource(strings = {"w", "😀"})
    void oneGuardrailOverTheCapIsCutToFit(String unit, @TempDir Path root) throws IOException {
        ProcessorTestHarness h = small(root, CONFIG);
        h.addSource("com.example.billing.Novel", "package com.example.billing;\n"
            + "@se.deversity.vibetags.annotations.AILocked(reason = \"" + unit.repeat(CAP) + "\")\n"
            + "public class Novel {}\n");

        compile(h);

        for (Map<String, Object> entry : entries(root)) {
            String text = (String) entry.get("instructions");
            assertTrue(text.length() <= CAP, "was " + text.length());
            assertEquals(text, new String(text.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8),
                "cut between characters, not inside one");
        }
        assertTrue(entries(root).toString().contains("Posting order is a contract with the auditor"));
    }

    @Test
    void aLargeReactorIsStillOneDocumentWithEveryModulesLocks(@TempDir Path root) throws IOException {
        Files.createFile(root.resolve(CONFIG));
        reactor(root, MANY / 2);

        String all = entries(root).stream().map(e -> (String) e.get("instructions")).collect(Collectors.joining("\n"));
        for (int i = 0; i < MANY / 2; i++) {
            assertTrue(all.contains("locked by billing " + name(i)) && all.contains("locked by payments " + name(i)), name(i));
        }
        assertTrue(entries(root).stream().allMatch(e -> ((String) e.get("instructions")).length() <= CAP));
    }

    /** Check mode plans its writes the same way, or it would call every split file out of date. */
    @ParameterizedTest
    @ValueSource(strings = {CONFIG, DOCUMENT})
    void checkModeAgreesWithWhatABuildWrote(String file, @TempDir Path root) throws IOException {
        compile(large(root, file));
        String written = Files.readString(root.resolve(file), StandardCharsets.UTF_8);

        List<String> errors = large(root).compileReturningDiagnostics("-Avibetags.check=true").stream()
            .filter(d -> d.getKind() == Diagnostic.Kind.ERROR).map(d -> d.getMessage(null)).toList();

        assertEquals(List.of(), errors);
        assertEquals(written, Files.readString(root.resolve(file), StandardCharsets.UTF_8));
    }
}
