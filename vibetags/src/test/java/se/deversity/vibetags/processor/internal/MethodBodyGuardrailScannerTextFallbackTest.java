package se.deversity.vibetags.processor.internal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.TypeElement;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * {@link MethodBodyGuardrailScanner#valuesFromOutsideTheRound()} without the Tree API (#1062), on a
 * real javac round whose sources are files on disk, with the Tree API hidden behind a proxy no
 * unwrap sees through, as under ECJ.
 *
 * <p>The count decides whether the next build may take the early exit, and without the trees it is
 * answered from the round's source text: a string counts unless its Java literal is in the
 * annotated element's file or another root's, a number or boolean unless it is there as a whole
 * token. {@code MethodBodyGuardrailScannerValueCountTest} pins the same 22 annotation shapes
 * through the Tree API; this pins what the text answers for each, where the two differ on purpose
 * (a value the source computes, such as {@code "a" + "b"} or {@code -Consts.GOAL}, is not spelled
 * out as text, so it counts: a missed exit, never a false "unchanged").
 *
 * <p>Written as the characterization for moving the text fallback out of the scanner: every count
 * here is today's, including one that is wrong (#1257).
 */
@DisplayName("Values from outside the round, answered from the source text")
class MethodBodyGuardrailScannerTextFallbackTest {

    private static final String CONSTS = """
        package p;
        public class Consts {
            public static final String PLAIN = "plain";
            public static final String DERIVED = PLAIN + "-derived";
            public static final int GOAL = 80;
            public static final long LONG_GOAL = 80L;
            public static final boolean FLAG = true;
            public static final int CAST = (int) 80L;
            public static class Inner {
                public static final String NESTED = "nested";
            }
        }
        """;

    @TempDir
    Path dir;

    static Stream<Arguments> values() {
        return Stream.of(
            Arguments.of("a literal", "@AILocked(reason = \"plain\")", 0),
            Arguments.of("literals combined: the sum is not in the text", "@AILocked(reason = \"a\" + \"b\")", 1),
            Arguments.of("a round constant with a literal initializer", "@AILocked(reason = Consts.PLAIN)", 0),
            Arguments.of("a round constant whose initializer names another", "@AILocked(reason = Consts.DERIVED)", 1),
            Arguments.of("a dependency constant", "@AILocked(reason = JarFile.MANIFEST_NAME)", 1),
            Arguments.of("a literal plus a round constant", "@AILocked(reason = \"a\" + Consts.PLAIN)", 1),
            Arguments.of("a literal plus a dependency constant", "@AILocked(reason = \"a\" + JarFile.MANIFEST_NAME)", 1),
            Arguments.of("a parenthesized round constant", "@AILocked(reason = (Consts.PLAIN))", 0),
            Arguments.of("a negated round constant: -80 is not a token in the text", "@AITestDriven(coverageGoal = -Consts.GOAL)", 1),
            Arguments.of("a cast round constant", "@AITestDriven(coverageGoal = (int) Consts.LONG_GOAL)", 0),
            Arguments.of("a round constant with a cast literal initializer", "@AITestDriven(coverageGoal = Consts.CAST)", 0),
            Arguments.of("a conditional over round constants", "@AITestDriven(coverageGoal = Consts.FLAG ? 80 : Consts.GOAL)", 0),
            Arguments.of("a conditional whose taken branch is spelled", "@AITestDriven(coverageGoal = Consts.FLAG ? 80 : Short.BYTES)", 0),
            Arguments.of("an array of round values", "@AIAudit(checkFor = {\"a\", Consts.PLAIN})", 0),
            Arguments.of("an array with a dependency value", "@AIAudit(checkFor = {\"a\", JarFile.MANIFEST_NAME})", 1),
            Arguments.of("a single value for an array attribute", "@AIAudit(checkFor = JarFile.MANIFEST_NAME)", 1),
            Arguments.of("two dependency values in one annotation",
                "@AIContext(focus = JarFile.MANIFEST_NAME, avoids = JarFile.MANIFEST_NAME)", 2),
            Arguments.of("a constant of a type nested in a round type", "@AILocked(reason = Consts.Inner.NESTED)", 0),
            Arguments.of("a constant of the annotated class, by simple name", "@AILocked(reason = OWN)", 0),
            Arguments.of("an enum constant", "@AIThreadSafe(strategy = AIThreadSafe.Strategy.IMMUTABLE)", 0),
            Arguments.of("a class literal", "@AISunset(jira = \"J-1\", replacement = String.class)", 0),
            Arguments.of("a fully qualified annotation", "@se.deversity.vibetags.annotations.AILocked(reason = JarFile.MANIFEST_NAME)", 1),
            Arguments.of("a dependency number not in the text", "@AITestDriven(coverageGoal = Short.BYTES)", 1),
            Arguments.of("a number only inside a longer number", "@AITestDriven(coverageGoal = Short.SIZE)", 1),
            Arguments.of("a string with a quote and a backslash", "@AILocked(reason = \"say \\\"hi\\\" C:\\\\tmp\")", 0),
            Arguments.of("a text block: its value is not its own literal", "@AILocked(reason = \"\"\"\n        block\n        \"\"\")", 1),
            Arguments.of("a dependency constant whose value is an unrelated literal elsewhere (#1257)",
                "@AILocked(reason = q.Lib.ECHO)", 1),
            Arguments.of("a single value for an array attribute, as the annotation's argument",
                "@AICallersOnly(\"com.example.Billing\")", 0),
            Arguments.of("an array of literals as the annotation's argument",
                "@AICallersOnly({\"com.example.Billing\", \"com.example.Audit(x)\"})", 0),
            Arguments.of("an attribute written across lines, with no spaces round the =",
                "@AILocked(reason=\n        \"plain\")", 0));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void values(String shape, String annotation, int expected) throws IOException {
        Probe probe = compile("""
            package p;
            import java.util.jar.JarFile;
            import se.deversity.vibetags.annotations.*;
            public class Host {
                static final String OWN = "own";
                static final int SIXTEEN_HUNDRED = 1600;
                String note() { return "echo"; }
                %s
                public void guarded() { }
            }
            """.formatted(annotation));

        assertNull(probe.trees, "the Tree API must be hidden, or this tests the other path");
        assertEquals(expected, probe.outside, shape);
        assertEquals(0, probe.warnings, "the text fallback never warns: " + shape);
    }

    /**
     * Where a literal with the dependency constant's value may appear without vouching for it, and
     * where it still does (#1257). Before the change every one of these vouched.
     */
    static Stream<Arguments> coincidences() {
        String reason = "@AILocked(reason = q.Lib.ECHO)";
        String goal = "@AITestDriven(coverageGoal = q.Lib.TWO)";
        String flag = "@AIFeatureFlag(flag = \"billing\", defaultValue = q.Lib.ON)";
        return Stream.of(
            Arguments.of("returned", "String a() { return \"echo\"; }", reason, 1),
            Arguments.of("a method call's only argument", "void a() { System.out.println(\"echo\"); }", reason, 1),
            Arguments.of("a method call's second argument", "void a() { String.join(\"-\", \"echo\"); }", reason, 1),
            Arguments.of("a method call's argument after one holding a brace",
                "void a() { String.join(String.valueOf('{'), \"echo\"); }", reason, 1),
            Arguments.of("compared with ==", "boolean a(String s) { return s == \"echo\"; }", reason, 1),
            Arguments.of("compared with !=", "boolean a(String s) { return s != \"echo\"; }", reason, 1),
            Arguments.of("appended with +=", "void a(String s) { s += \"echo\"; }", reason, 1),
            Arguments.of("concatenated", "String a = \"x\" + \"echo\";", reason, 1),
            Arguments.of("a number returned", "int a() { return 2; }", goal, 1),
            Arguments.of("a number as a call argument", "void a() { Math.abs(2); }", goal, 1),
            // false, because Consts.FLAG = true gives true in this round.
            Arguments.of("a boolean returned", "boolean a() { return false; }", flag, 1),
            // Still vouched for: an assignment or an initializer looks exactly like a constant's.
            Arguments.of("assigned to a local (still vouches: a heuristic)", "void a() { String s = \"echo\"; }", reason, 0),
            Arguments.of("an element of an array initializer (still vouches)", "String[] a = {\"x\", \"echo\"};", reason, 0),
            Arguments.of("a number assigned (still vouches)", "int a = 2;", goal, 0),
            Arguments.of("a boolean assigned (still vouches)", "boolean a = false;", flag, 0));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void coincidences(String shape, String member, String annotation, int expected) throws IOException {
        Probe probe = compile("""
            package p;
            import se.deversity.vibetags.annotations.*;
            public class Host {
                %s
                %s
                public void guarded() { }
            }
            """.formatted(member, annotation));

        assertEquals(expected, probe.outside, shape);
    }

    /** A local class is invisible to processing, so the fallback, which walks processing's elements, never sees it. */
    @Test
    void aValueInsideAMethodBodyIsNotSeen() throws IOException {
        Probe probe = compile("""
            package p;
            import java.util.jar.JarFile;
            import se.deversity.vibetags.annotations.*;
            public class Host {
                void host() { class Local { @AILocked(reason = JarFile.MANIFEST_NAME) void m() { } } }
            }
            """);

        assertEquals(0, probe.outside);
        assertEquals(0, probe.warnings);
    }

    /** An in-memory source has no file to read, so nothing in it is spelled out. */
    @Test
    void aSourceWithNoFileVouchesForNothing() {
        Probe probe = compileInMemory("""
            package p;
            import se.deversity.vibetags.annotations.*;
            public class Host {
                @AILocked(reason = "plain")
                public void guarded() { }
            }
            """);

        assertEquals(1, probe.outside, "a literal in a file nobody can read cannot vouch for anything");
    }

    /** Each round adds its own count; the scanner is one per compilation. */
    @Test
    void theCountAddsUpOverTheValuesOfEveryAnnotatedElement() throws IOException {
        Probe probe = compile("""
            package p;
            import java.util.jar.JarFile;
            import se.deversity.vibetags.annotations.*;
            @AILocked(reason = JarFile.MANIFEST_NAME)
            public class Host {
                @AILocked(reason = JarFile.MANIFEST_NAME)
                public void one() { }
                @AILocked(reason = "plain")
                public void two() { }
                @AIAudit(checkFor = {JarFile.MANIFEST_NAME, "plain"})
                public void three() { }
            }
            """);

        assertEquals(3, probe.outside);
    }

    /**
     * The processor keeps one scanner for the whole compilation and calls it once per round, so a
     * second scan adds that round's count once: the total is a sum of rounds, not of running totals.
     */
    @Test
    void aScannerCalledTwiceAddsEachScanOnce() throws IOException {
        Probe probe = compile("""
            package p;
            import java.util.jar.JarFile;
            import se.deversity.vibetags.annotations.*;
            public class Host {
                @AILocked(reason = JarFile.MANIFEST_NAME)
                public void guarded() { }
            }
            """, 2);

        assertEquals(2, probe.outside);
    }

    // ---------------------------------------------------------------- helpers

    /** Runs the scanner the way the processor does, behind an environment that hides the Tree API. */
    @SupportedAnnotationTypes("*")
    static final class Probe extends AbstractProcessor {
        int outside;
        int warnings;
        boolean ran;
        Object trees = "unset";
        int scans = 1;

        @Override
        public SourceVersion getSupportedSourceVersion() {
            return SourceVersion.latestSupported();
        }

        @Override
        public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
            if (round.processingOver()) {
                return false;
            }
            ProcessingEnvironment hidden = hide(processingEnv);
            trees = SourcePositionResolver.treesFor(hidden);
            MethodBodyGuardrailScanner scanner = MethodBodyGuardrailScanner.forEnv(hidden);
            for (int i = 0; i < scans; i++) {
                scanner.scanAndWarn(round, RoundSources.of(hidden, round));
            }
            outside += scanner.valuesFromOutsideTheRound();
            warnings += scanner.warningsReported();
            ran = true;
            return false;
        }

        private static ProcessingEnvironment hide(ProcessingEnvironment real) {
            return (ProcessingEnvironment) Proxy.newProxyInstance(ProcessingEnvironment.class.getClassLoader(),
                new Class<?>[] {ProcessingEnvironment.class}, (proxy, method, args) -> {
                    try {
                        return method.invoke(real, args);
                    } catch (InvocationTargetException e) {
                        throw e.getCause();
                    }
                });
        }
    }

    private Probe compile(String host) throws IOException {
        return compile(host, 1);
    }

    private Probe compile(String host, int scans) throws IOException {
        Path hostFile = write("p/Host.java", host);
        Path constsFile = write("p/Consts.java", CONSTS);
        Path libFile = write("lib/q/Lib.java", "package q;\npublic class Lib { public static final String ECHO = \"echo\"; public static final int TWO = 2; public static final boolean ON = false; }\n");
        Path libOut = Files.createDirectories(dir.resolve("lib-classes"));
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        assertEquals(0, javac.run(null, null, null, "-d", libOut.toString(), libFile.toString()));
        try (StandardJavaFileManager files = javac.getStandardFileManager(null, null, StandardCharsets.UTF_8)) {
            return run(javac, files.getJavaFileObjects(hostFile, constsFile),
                System.getProperty("java.class.path") + java.io.File.pathSeparator + libOut,
                List.of(), scans);
        }
    }

    private static Probe compileInMemory(String host) {
        JavaFileObject source = new SimpleJavaFileObject(URI.create("string:///p/Host.java"), JavaFileObject.Kind.SOURCE) {
            @Override
            public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                return host;
            }
        };
        return run(ToolProvider.getSystemJavaCompiler(), List.of(source), System.getProperty("java.class.path"), List.of(), 1);
    }

    private static Probe run(JavaCompiler javac, Iterable<? extends JavaFileObject> sources, String classpath,
                             List<String> extra, int scans) {
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        Probe probe = new Probe();
        probe.scans = scans;
        List<String> options = new ArrayList<>(List.of("-proc:only", "-implicit:none", "-classpath", classpath));
        options.addAll(extra);
        JavaCompiler.CompilationTask task = javac.getTask(null, null, diagnostics, options, null, sources);
        task.setProcessors(List.of(probe));
        task.call();
        assertTrue(probe.ran, "the probe never ran: " + diagnostics.getDiagnostics());
        assertEquals(List.of(), errors(diagnostics), "the fixture must compile, or a value is missing from the model");
        return probe;
    }

    private static List<String> errors(DiagnosticCollector<JavaFileObject> diagnostics) {
        return diagnostics.getDiagnostics().stream()
            .filter(d -> d.getKind() == javax.tools.Diagnostic.Kind.ERROR)
            .map(d -> d.getMessage(null))
            .toList();
    }

    private Path write(String relative, String text) throws IOException {
        Path file = dir.resolve(relative);
        Files.createDirectories(file.getParent());
        return Files.writeString(file, text, StandardCharsets.UTF_8);
    }
}
