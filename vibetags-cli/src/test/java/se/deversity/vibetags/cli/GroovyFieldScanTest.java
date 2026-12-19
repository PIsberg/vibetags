package se.deversity.vibetags.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Which guardrails doctor says groovyc drops, one declaration at a time, and which files it looks in.
 * {@link DoctorCommandTest} covers the same check as part of a whole report.
 */
class GroovyFieldScanTest {

    @TempDir
    Path dir;

    /** Doctor's lines about Groovy: the summary row, then each finding on a field without its bullet. */
    private List<String> report() {
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        new DoctorCommand(new PrintStream(stdout, true, StandardCharsets.UTF_8), dir, List.of()).run();
        return stdout.toString(StandardCharsets.UTF_8).lines()
            .filter(l -> l.startsWith("groovy sources:") || l.contains(" on field '"))
            .map(l -> l.startsWith("  - ") ? l.substring(4).replace('\\', '/') : l)
            .toList();
    }

    private void write(String path, String... lines) throws IOException {
        Path file = dir.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, String.join("\n", lines));
    }

    /** Each finding in {@code lines}, the whole of A.groovy, as "line @Annotation field". */
    private List<String> fields(String... lines) throws IOException {
        write("A.groovy", lines);
        return report().stream().skip(1)
            .map(l -> l.replaceFirst("^A\\.groovy:(\\d+) (@\\w+) on field '(.*?)' — .*", "$1 $2 $3"))
            .toList();
    }

    @Test
    void theFindingNamesTheFileTheLineAndTheField() throws Exception {
        write("src/Customer.groovy", "class Customer {", "  @AIPrivacy(reason = 'pii')", "  String email", "}");
        assertEquals(List.of("groovy sources:  1 file(s); 1 field-level guardrail(s) will be dropped by groovyc",
            "src/Customer.groovy:2 @AIPrivacy on field 'email' — groovyc's Java stubs carry no fields, so this "
                + "guardrail is dropped before any processor sees it. Move it to the class or an accessor, or see "
                + "USAGE.md's Groovy section"), report());
    }

    // What is a field.

    @Test
    void aDeclarationWithoutAParameterListIsAField() throws Exception {
        assertEquals(List.of("1 @AIPrivacy a"), fields("@AIPrivacy String a"));
        assertEquals(List.of("1 @AIPrivacy K"), fields("@AIPrivacy private static final String K = 'x'"));
        assertEquals(List.of("1 @AIPrivacy t"), fields("@AIPrivacy def t = make(1)"));
        assertEquals(List.of("1 @AIPrivacy t"), fields("@AIPrivacy def t=1"));
        assertEquals(List.of("1 @AIPrivacy m"), fields("@AIPrivacy Map<String, List<Integer>> m"));
    }

    @Test
    void methodsConstructorsAndPlainTypesAreNot() throws Exception {
        for (String kept : List.of("def f(a) {}", "def f(a = 1) {}", "Customer(String a) {}", "class B {}",
                "interface B {}", "enum B { X }", "trait B {}", "record B(int a) {}", "import a.B", "package a")) {
            assertEquals(List.of(), fields("@AILocked(reason = 'x')", kept), kept);
            assertEquals(List.of(), fields("@AILocked(reason = 'x') " + kept), kept);
        }
    }

    // Which annotation counts.

    @Test
    void onlyAGuardrailThatTargetsFieldsCounts() throws Exception {
        assertEquals(List.of("1 @AIPrivacy a"), fields("@se.deversity.vibetags.annotations.AIPrivacy String a"));
        for (String other : List.of("@Autowired", "@AIPrivacyPolicy", "@com.acme.AIPrivacy", "@AIAudit")) {
            assertEquals(List.of(), fields(other + " String a"), other);
        }
    }

    @Test
    void anAnnotationInACommentBindsNothing() throws Exception {
        for (String comment : List.of("// @AIPrivacy", "/* @AIPrivacy */", "/*\n * @AIPrivacy\n */", "  //@AIPrivacy",
                "int b // @AIPrivacy")) {
            assertEquals(List.of(), fields(comment, "String a"), comment);
        }
    }

    @Test
    void anAnnotationInAStringBindsNothing() throws Exception {
        for (String string : List.of("def s = '''", "def s = \"\"\"")) {
            String quotes = string.substring(string.length() - 3);
            assertEquals(List.of(), fields(string, "@AIPrivacy String a", quotes), string);
            assertEquals(List.of("4 @AIPrivacy b"), fields(string, "it's", quotes, "@AIPrivacy String b"), string);
        }
    }

    // Which declaration it binds.

    @Test
    void blankLinesCommentsAndAnnotationsAreSkippedOnTheWayToTheDeclaration() throws Exception {
        assertEquals(List.of("1 @AIPrivacy a"),
            fields("@AIPrivacy(reason = 'x')", "", "  // c", "/* c", " * c */", "@Autowired", "String a", "String b"));
        assertEquals(List.of("1 @AIPrivacy a", "2 @AILocked a"), fields("@AIPrivacy", "@AILocked(reason = 'x')", "String a"));
        assertEquals(List.of(), fields("@AIPrivacy"));
        assertEquals(List.of(), fields("@AIPrivacy", "", "// the end"));
    }

    /** Types survive into the stubs, whatever modifiers they carry (#1352). */
    @Test
    void aTypeWithModifiersIsNotAField() throws Exception {
        for (String type : List.of("abstract class B {}", "final class B { }", "public class B {", "static class B {}",
                "private static final class B {}", "public interface B {}", "sealed interface B permits C {}",
                "non-sealed class B {}", "static enum B { X }", "public @Canonical class B {}", "@interface B {}",
                "public @interface B {}")) {
            assertEquals(List.of(), fields("@AILocked(reason = 'x')", type), type);
            assertEquals(List.of(), fields("@AILocked(reason = 'x') " + type), type);
        }
    }

    /** The keywords that start a type are names elsewhere: `record` and `trait` are ordinary identifiers. */
    @Test
    void aFieldNamedLikeATypeKeywordIsAField() throws Exception {
        assertEquals(List.of("1 @AIPrivacy record"), fields("@AIPrivacy def record = 1"));
        assertEquals(List.of("1 @AIPrivacy record"), fields("@AIPrivacy final record", "String b"));
        assertEquals(List.of("1 @AIPrivacy trait"), fields("@AIPrivacy String trait"));
    }

    /** What an argument says is not code (#1352). */
    @Test
    void theArgumentsEndAtTheirOwnParenthesis() throws Exception {
        for (String reason : List.of("'see f() = x'", "\"see f() = x\"", "'it\\'s ) here'", "('a' + 'b')")) {
            assertEquals(List.of(), fields("@AILocked(reason = " + reason + ") def f(a) {}"), reason);
            assertEquals(List.of("1 @AILocked a"), fields("@AILocked(reason = " + reason + ") String a"), reason);
        }
    }

    @Test
    void argumentsMaySpanLines() throws Exception {
        assertEquals(List.of("1 @AIPrivacy a"), fields("@AIPrivacy(", "  reason = 'x'", ")", "String a"));
        assertEquals(List.of(), fields("@AILocked(", "  reason = 'x'", ")", "def f() {}"));
        assertEquals(List.of("1 @AIPrivacy a"), fields("@AIPrivacy @Other(", "  x = 1", ")", "String a"));
    }

    @Test
    void aCommentOnTheLineOfTheAnnotationHidesNothing() throws Exception {
        assertEquals(List.of("1 @AIPrivacy a"), fields("/* c */ @AIPrivacy String a"));
        assertEquals(List.of("1 @AIPrivacy a"), fields("@AIPrivacy // pii", "String a"));
        assertEquals(List.of("1 @AIPrivacy a"), fields("@AIPrivacy String a // = f(x)"));
    }

    @Test
    void everyAnnotationOnOneLineBindsTheSameDeclaration() throws Exception {
        assertEquals(List.of("1 @AIPrivacy a", "1 @AILocked a"), fields("@AIPrivacy @AILocked String a", "}"));
        assertEquals(List.of(), fields("@AILocked @AICore def f() {", "  x", "}"));
    }

    /** The finding names the first field a declaration makes, without what follows it. */
    @Test
    void theNameEndsWhereTheDeclarationGoesOn() throws Exception {
        assertEquals(List.of("1 @AIPrivacy a"), fields("@AIPrivacy String a;"));
        assertEquals(List.of("1 @AIPrivacy a"), fields("@AIPrivacy String a, b"));
        assertEquals(List.of("1 @AIPrivacy m"), fields("@AIPrivacy Map<String,", "    Integer> m"));
        assertEquals(List.of("1 @AIPrivacy a"), fields("class C { @AIPrivacy String a }"));
    }

    // Which files are read.

    private static final String FIELD = "class C { \n @AIPrivacy String a \n }";

    private List<String> filesWithFindings() {
        return report().stream().skip(1).map(l -> l.substring(0, l.indexOf(':'))).toList();
    }

    @Test
    void everyOwnGroovyFileIsReadInPathOrder() throws Exception {
        for (String own : List.of("z.groovy", "src/b/B.groovy", "src/a/A.groovy", "builder/C.groovy", ".github/D.groovy")) {
            write(own, FIELD);
        }
        write("src/a/A.groovy.bak", FIELD);
        write("src/a/A.gradle", FIELD);
        Files.createDirectories(dir.resolve("src/directory.groovy"));
        assertEquals(List.of(".github/D.groovy", "builder/C.groovy", "src/a/A.groovy", "src/b/B.groovy", "z.groovy"),
            filesWithFindings());
    }

    @Test
    void buildOutputAndOtherCheckoutsAreNotRead() throws Exception {
        for (String skipped : List.of("build", "target", ".gradle", ".git", "sub/build", "sub/target")) {
            write(skipped + "/x/A.groovy", FIELD);
        }
        write("worktree/.git", "gitdir: elsewhere");
        write("worktree/src/A.groovy", FIELD);
        write("clone/.git/HEAD", "ref");
        write("clone/A.groovy", FIELD);
        write("sub/Own.groovy", FIELD);
        // .git in the project's own directory, written above, does not make it another checkout.
        assertEquals(List.of("sub/Own.groovy"), filesWithFindings());
    }

    /** One walk serves every extension (#922): a second one would list each file again. */
    @Test
    void theTreeIsWalkedOnceForAllExtensions() throws Exception {
        write("A.groovy", FIELD);
        write("B.kt", "class B");
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        new DoctorCommand(new PrintStream(stdout, true, StandardCharsets.UTF_8), dir, List.of()).run();
        assertEquals(List.of("groovy sources:  1 file(s)", "kotlin sources:  1 file(s)"),
            stdout.toString(StandardCharsets.UTF_8).lines().filter(l -> l.contains(" sources:  "))
                .map(l -> l.substring(0, l.indexOf("(s)") + 3)).toList());
    }

    @Test
    void aProjectInADirectoryNamedLikeBuildOutputIsStillRead() throws Exception {
        dir = Files.createDirectories(dir.resolve("build"));
        write("A.groovy", FIELD);
        assertEquals(List.of("A.groovy"), filesWithFindings());
    }
}
