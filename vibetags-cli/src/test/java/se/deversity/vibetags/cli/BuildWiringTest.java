package se.deversity.vibetags.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * What doctor says about the build: which modules a reactor lists, which of them need the processor
 * and the annotations, and what is missing where. Only the wiring lines and findings are compared;
 * {@link DoctorCommandTest} covers the healthy shapes measured on real projects.
 */
class BuildWiringTest {

    private static final String PROCESSOR = "<dependency><groupId>se.deversity.vibetags</groupId>"
        + "<artifactId>vibetags-processor</artifactId></dependency>";
    private static final String ANNOTATIONS = "<dependency><groupId>se.deversity.vibetags</groupId>"
        + "<artifactId>vibetags-annotations</artifactId></dependency>";
    private static final String NOTHING_WIRED = " — nothing regenerates the guardrail files (see the README install snippet)";

    @TempDir
    Path dir;

    private List<String> report() {
        ByteArrayOutputStream stdout = new ByteArrayOutputStream();
        PrintStream stream = new PrintStream(stdout, true, StandardCharsets.UTF_8);
        new DoctorCommand(stream, dir, List.of()).run();
        return stdout.toString(StandardCharsets.UTF_8).lines().toList();
    }

    /** The notes doctor prints about modules it did not find, which are no findings. */
    private List<String> notes() {
        return report().stream().filter(l -> l.startsWith("note: module ")).toList();
    }

    /** Doctor's lines about wiring, in order: the summary rows, then each finding without its bullet. */
    private List<String> wiring() {
        return report().stream()
            .filter(l -> l.startsWith("processor wired:") || l.startsWith("annotations dep:") || l.startsWith("reactor:")
                || l.startsWith("modules:") || l.startsWith("  - module ") || l.startsWith("  - root project") || l.contains("vibetags-processor nor")
                || l.startsWith("  - vibetags-annotations") || l.startsWith("  - could not read"))
            .map(l -> l.startsWith("  - ") ? l.substring(4) : l.replaceAll(": +", ": "))
            .toList();
    }

    private void write(String path, String text) throws Exception {
        Path file = dir.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, text);
    }

    private void usesAnnotations(String module) throws Exception {
        write(module + "/src/main/java/A.java", "import se.deversity.vibetags.annotations.AILocked;\nclass A {}\n");
    }

    private static String pom(String... parts) {
        return "<project>" + String.join("\n", parts) + "</project>";
    }

    private static String modules(String... names) {
        return "<modules><module>" + String.join("</module><module>", names) + "</module></modules>";
    }

    // One build file.

    @Test
    void aSingleBuildFileIsReadForBothArtifacts() throws Exception {
        write("pom.xml", pom());
        assertEquals(List.of("processor wired: NO — not found in pom.xml", "annotations dep: NO — not found in pom.xml",
            "neither vibetags-processor nor vibetags-ksp is in pom.xml" + NOTHING_WIRED,
            "vibetags-annotations is not in pom.xml — the @AI* annotations will not compile"), wiring());

        write("pom.xml", pom(PROCESSOR));
        assertEquals(List.of("processor wired: yes",
            "annotations dep: yes (through the vibetags-processor dependency)"), wiring());

        write("pom.xml", pom(PROCESSOR, ANNOTATIONS));
        assertEquals(List.of("processor wired: yes", "annotations dep: yes"), wiring());
    }

    @Test
    void aKspBuildIsWiredThroughVibetagsKsp() throws Exception {
        write("build.gradle.kts", "dependencies { ksp(\"se.deversity.vibetags:vibetags-ksp:1\") }");
        assertEquals(List.of("processor wired: yes (vibetags-ksp)", "annotations dep: NO — not found in build.gradle.kts",
            "vibetags-annotations is not in build.gradle.kts — the @AI* annotations will not compile"), wiring());
    }

    @Test
    void aDependencyOnTheLineOfItsBlockCounts_aCommentedOneDoesNot() throws Exception {
        String processor = "\"se.deversity.vibetags:vibetags-processor:1\"";
        String transitive = "annotations dep: yes (through the vibetags-processor dependency)";
        for (String build : new String[]{
                "dependencies { compileOnly(" + processor + ") }",
                "plugins { java }; dependencies { \"implementation\"(" + processor + ") }",
                "dependencies { api(\"a:b:1\"); compileOnlyApi " + processor + " }"}) {
            write("build.gradle.kts", build);
            assertEquals(List.of("processor wired: yes", transitive), wiring(), build);
        }
        for (String build : new String[]{
                "// dependencies { compileOnly(" + processor + ") }",
                "dependencies { testImplementation(" + processor + ") }",
                "dependencies { implementation(\"a:b:1\"); annotationProcessor(" + processor + ") }"}) {
            write("build.gradle.kts", build);
            assertEquals("annotations dep: NO — not found in build.gradle.kts", wiring().get(1), build);
        }
    }

    @Test
    void anUnreadableBuildFileIsOneFinding() throws Exception {
        Files.write(dir.resolve("pom.xml"), new byte[]{(byte) 0xC3, (byte) 0x28});
        assertEquals(List.of("processor wired: unknown — could not read pom.xml",
            "annotations dep: unknown — could not read pom.xml",
            "could not read pom.xml (permissions? not UTF-8?) — doctor cannot verify the build wiring"), wiring());
    }

    /** What regenerates nothing in a module regenerates nothing in a single build either (#1341). */
    @Test
    void whatAPomOnlyManagesOrCommentsOutIsNotWired() throws Exception {
        for (String unwired : new String[]{"<!--\n" + PROCESSOR + ANNOTATIONS + "\n-->",
                "<dependencyManagement>" + PROCESSOR + ANNOTATIONS + "</dependencyManagement>"}) {
            write("pom.xml", pom(unwired));
            assertEquals(List.of("processor wired: NO — not found in pom.xml", "annotations dep: NO — not found in pom.xml",
                "neither vibetags-processor nor vibetags-ksp is in pom.xml" + NOTHING_WIRED,
                "vibetags-annotations is not in pom.xml — the @AI* annotations will not compile"), wiring(), unwired);
        }
        write("pom.xml", pom(ANNOTATIONS,
            "<build><annotationProcessorPaths>" + PROCESSOR + "</annotationProcessorPaths></build>"));
        assertEquals(List.of("processor wired: yes", "annotations dep: yes"), wiring());
    }

    @Test
    void whatAGradleBuildCommentsOutIsNotWired() throws Exception {
        String both = "annotationProcessor 'se.deversity.vibetags:vibetags-processor:1'; compileOnly 'se.deversity.vibetags:vibetags-annotations:1'";
        for (String unwired : new String[]{"// " + both, "/*\n" + both + "\n*/"}) {
            write("build.gradle", unwired);
            assertEquals(List.of("processor wired: NO — not found in build.gradle",
                "annotations dep: NO — not found in build.gradle"), wiring().subList(0, 2), unwired);
        }
        write("build.gradle", "// vibetags-ksp\n" + both);
        assertEquals(List.of("processor wired: yes", "annotations dep: yes"), wiring());
    }

    // A Maven reactor.

    @Test
    void modulesInheritWhatTheRootWires() throws Exception {
        write("pom.xml", pom(modules("core", "cli"), PROCESSOR));
        write("core/pom.xml", pom());
        usesAnnotations("core");
        usesAnnotations("cli");   // no build file of its own
        assertEquals(List.of("reactor: 2 module(s) listed in pom.xml", "modules: 2 use the annotations, all wired"),
            wiring());
    }

    @Test
    void whatEachModuleMissesIsNamed() throws Exception {
        write("pom.xml", pom(modules("a", "b", "c", "d", "e"),
            "<dependencyManagement>" + PROCESSOR + ANNOTATIONS + "</dependencyManagement>"));
        write("a/pom.xml", pom(PROCESSOR));
        write("b/pom.xml", pom(ANNOTATIONS));
        write("c/pom.xml", pom("<build><annotationProcessorPaths>" + PROCESSOR + "</annotationProcessorPaths></build>"));
        write("d/pom.xml", pom("<!-- " + PROCESSOR + " -->"));
        write("e/pom.xml", pom());
        for (String module : new String[]{"a", "b", "c", "d"}) {
            usesAnnotations(module);
        }
        assertEquals(List.of("reactor: 5 module(s) listed in pom.xml", "modules: 4 use the annotations, 3 not wired",
            "module b: neither vibetags-processor nor vibetags-ksp is in b/pom.xml or the root pom.xml — nothing "
                + "regenerates its guardrails",
            "module c: vibetags-annotations is not in c/pom.xml — its @AI* annotations will not compile",
            "module d: neither vibetags-processor nor vibetags-ksp is in d/pom.xml or the root pom.xml — nothing "
                + "regenerates its guardrails",
            "module d: vibetags-annotations is not in d/pom.xml — its @AI* annotations will not compile"), wiring());
    }

    @Test
    void annotationsInTheRootReachEveryModule() throws Exception {
        write("pom.xml", pom(modules("a"), ANNOTATIONS));
        usesAnnotations("a");
        assertEquals(List.of("reactor: 1 module(s) listed in pom.xml", "modules: 1 use the annotations, 1 not wired",
            "module a: neither vibetags-processor nor vibetags-ksp is in a/pom.xml or the root pom.xml — nothing "
                + "regenerates its guardrails"), wiring());
    }

    @Test
    void aReactorThatUsesNoAnnotationsNeedsOnlyAProcessorSomewhere() throws Exception {
        write("pom.xml", pom(modules("a", "b")));
        write("a/src/main/java/A.java", "class A {}\n");
        assertEquals(List.of("reactor: 2 module(s) listed in pom.xml", "modules: none imports the annotations",
            "neither vibetags-processor nor vibetags-ksp is wired in pom.xml or any module" + NOTHING_WIRED), wiring());

        write("b/pom.xml", pom(PROCESSOR));
        assertEquals(List.of("reactor: 2 module(s) listed in pom.xml", "modules: none imports the annotations"),
            wiring());
    }

    @Test
    void mavenModulesAreFollowedIntoNestedAggregators() throws Exception {
        write("pom.xml", pom(modules(" core ", "tools/pom.xml", "core"), "<!-- " + modules("gone") + " -->",
            "<profiles><profile>" + modules("extra") + "</profile></profiles>", PROCESSOR));
        write("tools/pom.xml", pom(modules("cli", "../core")));
        usesAnnotations("tools/cli");
        usesAnnotations("extra");
        // core, tools, tools/cli, tools/../core and extra; not the commented-out one, nor core twice.
        assertEquals(List.of("reactor: 5 module(s) listed in pom.xml", "modules: 2 use the annotations, all wired"),
            wiring());
    }

    private static String artifact(String name) {
        return "<artifactId>" + name + "</artifactId>";
    }

    private static String parent(String name, String... location) {
        return "<parent>" + artifact(name) + String.join("", location) + "</parent>";
    }

    @Test
    void aModuleInheritsWhatTheParentsBelowTheRootWire() throws Exception {
        write("pom.xml", pom(modules("tools", "lib")));
        write("tools/pom.xml", pom(artifact("tools"), modules("cli", "deep/er"), PROCESSOR));
        write("tools/cli/pom.xml", pom(parent("tools"), artifact("cli")));
        write("tools/deep/er/pom.xml", pom(parent("cli", "<relativePath> ../../cli </relativePath>")));
        write("lib/pom.xml", pom(parent("tools", "<relativePath>../tools/pom.xml</relativePath>")));
        for (String module : new String[]{"tools/cli", "tools/deep/er", "lib"}) {
            usesAnnotations(module);
        }
        assertEquals(List.of("reactor: 4 module(s) listed in pom.xml", "modules: 3 use the annotations, all wired"),
            wiring());
    }

    @Test
    void aPomThatIsNotTheNamedParentWiresNothing() throws Exception {
        write("pom.xml", pom(modules("tools")));
        write("tools/pom.xml", pom(parent("root"), artifact("tools"), modules("cli"), PROCESSOR));
        usesAnnotations("tools/cli");
        String unwired = "modules: 1 use the annotations, 1 not wired";
        for (String written : new String[]{
                "",                                                         // no parent: an aggregator alone
                parent("spring-boot-starter-parent"),                       // the pom above is another one
                parent("tools", "<relativePath/>"), parent("tools", "<relativePath></relativePath>"),
                "<!-- " + parent("tools") + " -->",
                parent("tools", "<relativePath>../gone/pom.xml</relativePath>"),
                parent("tools", "<relativePath>a|b</relativePath>")}) {     // not a path at all on Windows
            write("tools/cli/pom.xml", pom(written, artifact("cli")));
            assertEquals(unwired, wiring().get(1), written);
        }
    }

    @Test
    void aParentThatOnlyManagesTheArtifacts_orNamesItself_wiresNothing() throws Exception {
        write("pom.xml", pom(modules("tools")));
        write("tools/pom.xml", pom(artifact("tools"), modules("cli"),
            "<dependencyManagement>" + PROCESSOR + ANNOTATIONS + "</dependencyManagement>"));
        write("tools/cli/pom.xml", pom(parent("tools")));
        usesAnnotations("tools/cli");
        assertEquals("modules: 1 use the annotations, 1 not wired", wiring().get(1));

        write("tools/cli/pom.xml", pom(parent("cli", "<relativePath>pom.xml</relativePath>"), artifact("cli")));
        assertEquals("modules: 1 use the annotations, 1 not wired", wiring().get(1));
    }

    @Test
    void aModuleThatListsItselfDoesNotLoop() throws Exception {
        write("pom.xml", pom(modules("."), PROCESSOR));
        assertEquals("modules: none imports the annotations", wiring().get(1));
    }

    @Test
    void javaKotlinAndGroovySourcesAnywhereUnderSrcCount() throws Exception {
        String text = "import se.deversity.vibetags.annotations.AILocked\n";
        for (String source : new String[]{"java/src/main/java/A.java", "kotlin/src/test/kotlin/A.kt",
                "groovy/src/main/groovy/A.groovy"}) {
            write("pom.xml", pom(modules(source.substring(0, source.indexOf('/'))), PROCESSOR));
            write(source, text);
            assertEquals("modules: 1 use the annotations, all wired", wiring().get(1), source);
        }
        write("pom.xml", pom(modules("text"), PROCESSOR));
        write("text/src/main/resources/notes.txt", text);
        assertEquals("modules: none imports the annotations", wiring().get(1));
    }

    // A Gradle reactor.

    private static final String COMPILE_ONLY =
        "dependencies {\n    compileOnly(\"se.deversity.vibetags:vibetags-processor:1\")\n}\n";

    @Test
    void gradleProjectPathsAreDirectories_andTheKotlinSettingsFileWins() throws Exception {
        write("settings.gradle.kts", "// include(\":gone\")\ninclude(\":core\", \":tools:cli\", \"core\", \":\")\n"
            + "  include(\":last\") // include(\":gone\")\n");
        write("settings.gradle", "include 'other'\n");
        write("build.gradle.kts", COMPILE_ONLY);
        usesAnnotations("core");
        usesAnnotations("tools/cli");
        usesAnnotations("other");
        assertEquals(List.of("reactor: 3 module(s) listed in the Gradle settings file",
            "modules: 2 use the annotations, all wired"), wiring());
    }

    @Test
    void whatEachGradleModuleMissesIsNamed() throws Exception {
        write("settings.gradle", "include 'a', 'b', 'c'\n");
        write("build.gradle", "// vibetags-processor\n");
        write("a/build.gradle.kts", "// vibetags-processor\n");
        write("b/build.gradle", "dependencies { annotationProcessor 'se.deversity.vibetags:vibetags-processor:1' }\n");
        for (String module : new String[]{"a", "b", "c"}) {
            usesAnnotations(module);
        }
        assertEquals(List.of("reactor: 3 module(s) listed in the Gradle settings file",
            "modules: 3 use the annotations, 3 not wired",
            "module a: neither vibetags-processor nor vibetags-ksp is in a/build.gradle.kts or the root build.gradle — "
                + "nothing regenerates its guardrails",
            "module a: vibetags-annotations is not in a/build.gradle.kts — its @AI* annotations will not compile",
            "module b: vibetags-annotations is not in b/build.gradle — its @AI* annotations will not compile",
            "module c: neither vibetags-processor nor vibetags-ksp is in c/build.gradle or the root build.gradle — "
                + "nothing regenerates its guardrails",
            "module c: vibetags-annotations is not in c/build.gradle — its @AI* annotations will not compile"), wiring());
    }

    @Test
    void aSettingsFileThatIncludesNothingLeavesOneBuildFile() throws Exception {
        write("settings.gradle.kts", "rootProject.name = \"x\"\n");
        write("build.gradle.kts", COMPILE_ONLY);
        assertEquals(List.of("processor wired: yes",
            "annotations dep: yes (through the vibetags-processor dependency)"), wiring());
    }

    @Test
    void aModulesKotlinBuildFileWinsOverItsGroovyOne() throws Exception {
        write("settings.gradle", "include 'a'\n");
        write("build.gradle", "");
        write("a/build.gradle", "api 'se.deversity.vibetags:vibetags-processor:1'\n");
        write("a/build.gradle.kts", "");
        usesAnnotations("a");
        assertEquals(List.of("reactor: 1 module(s) listed in the Gradle settings file",
            "modules: 1 use the annotations, 1 not wired",
            "module a: neither vibetags-processor nor vibetags-ksp is in a/build.gradle.kts or the root build.gradle"
                + " — nothing regenerates its guardrails",
            "module a: vibetags-annotations is not in a/build.gradle.kts — its @AI* annotations will not compile"),
            wiring());
    }

    @Test
    void aggregatorsAreFollowedMoreThanOneLevelDown() throws Exception {
        write("pom.xml", pom(PROCESSOR, modules("a")));
        write("a/pom.xml", pom(modules("b")));
        write("a/b/pom.xml", pom(modules("c")));
        write("a/b/c/pom.xml", pom(modules("d")));
        assertEquals(List.of("reactor: 4 module(s) listed in pom.xml", "modules: none imports the annotations"), wiring());
    }

    /** A plugin's own dependencies reach no module, whatever they do for the root. */
    @Test
    void annotationsInTheRootsBuildSectionReachNoModule() throws Exception {
        write("pom.xml", pom("<build>" + PROCESSOR + ANNOTATIONS + "</build>", modules("a")));
        write("a/pom.xml", pom());
        usesAnnotations("a");
        assertEquals(List.of("reactor: 1 module(s) listed in pom.xml", "modules: 1 use the annotations, 1 not wired",
            "module a: vibetags-annotations is not in a/pom.xml — its @AI* annotations will not compile"), wiring());
    }

    @Test
    void aModulesCommentsAreReadAsGradleReadsThem() throws Exception {
        String both = "dependencies { annotationProcessor 'se.deversity.vibetags:vibetags-processor:1'; compileOnly 'se.deversity.vibetags:vibetags-annotations:1' }";
        write("settings.gradle", "/*\ninclude 'gone'\n*/\ninclude 'a'\n");
        write("build.gradle", "");
        usesAnnotations("a");
        write("a/build.gradle", "/*\n" + both + "\n*/\n");
        assertEquals(List.of("reactor: 1 module(s) listed in the Gradle settings file",
            "modules: 1 use the annotations, 1 not wired"), wiring().subList(0, 2));
        for (String wired : new String[]{"repositories { maven { url 'https://x' } }; " + both,
                "sourceSets { main { java { exclude 'src/*' } } }\n" + both}) {
            write("a/build.gradle", wired);
            assertEquals("modules: 1 use the annotations, all wired", wiring().get(1), wired);
        }
    }

    /** A Gradle root can have sources of its own beside its modules; Maven's has pom packaging (#1342). */
    @Test
    void aGradleRootsOwnSourcesCount() throws Exception {
        write("settings.gradle", "include 'app'\n");
        write("build.gradle", "");
        write("app/build.gradle", "");
        write("src/main/java/A.java", "import se.deversity.vibetags.annotations.AILocked;\nclass A {}\n");
        assertEquals(List.of("reactor: 1 module(s) listed in the Gradle settings file",
            "modules: 1 use the annotations, 1 not wired",
            "root project: neither vibetags-processor nor vibetags-ksp is in build.gradle — nothing regenerates its"
                + " guardrails",
            "root project: vibetags-annotations is not in build.gradle — its @AI* annotations will not compile"), wiring());

        write("build.gradle", COMPILE_ONLY);
        usesAnnotations("app");
        assertEquals(List.of("reactor: 1 module(s) listed in the Gradle settings file",
            "modules: 2 use the annotations, all wired"), wiring());
    }

    @Test
    void aMavenAggregatorsOwnSourcesDoNotCount() throws Exception {
        write("pom.xml", pom(modules("a")));
        write("src/main/java/A.java", "import se.deversity.vibetags.annotations.AILocked;\nclass A {}\n");
        assertEquals("modules: none imports the annotations", wiring().get(1));
    }

    @Test
    void aMovedGradleModuleIsReadWhereItIs() throws Exception {
        write("build.gradle", "");
        write("apps/app/build.gradle", "");
        usesAnnotations("apps/app");
        for (String moved : new String[]{"project(':app').projectDir = file('apps/app')",
                "project(':app').projectDir = new File(settingsDir, 'apps/app')"}) {
            write("settings.gradle", "include ':app'\n" + moved + "\n");
            assertEquals("module apps/app: neither vibetags-processor nor vibetags-ksp is in apps/app/build.gradle or the "
                + "root build.gradle — nothing regenerates its guardrails", wiring().get(2), moved);
            assertEquals(List.of(), notes(), moved);
        }
    }

    /** Not a finding: nothing says it is unwired, only that doctor could not look (#1343). */
    @Test
    void aListedModuleWithoutADirectoryIsSaidToBeUnchecked() throws Exception {
        write("settings.gradle", "include 'here', 'gone'\n");
        write("build.gradle", COMPILE_ONLY);
        write("here/build.gradle", "");
        assertEquals(List.of("note: module gone: no such directory, so it was not checked"), notes());
        Files.delete(dir.resolve("build.gradle"));
        Files.delete(dir.resolve("settings.gradle"));
        write("pom.xml", pom(modules("here", "${name}"), PROCESSOR));
        assertEquals(List.of("note: module ${name}: no such directory, so it was not checked"), notes());
    }

    /** A NUL is refused in a path on every platform (#1345). */
    @Test
    void aModuleNameThatIsNoPathIsOneFinding() throws Exception {
        String finding = "module a\0b: its name is not a valid path, so it was not checked";
        write("pom.xml", pom(modules("a\0b", "c"), PROCESSOR));
        assertEquals(List.of("reactor: 1 module(s) listed in pom.xml", "modules: none imports the annotations", finding),
            wiring());
        Files.delete(dir.resolve("pom.xml"));
        write("build.gradle", COMPILE_ONLY);
        write("settings.gradle", "include 'a\0b', 'c'\n");
        assertEquals(List.of("reactor: 1 module(s) listed in the Gradle settings file",
            "modules: none imports the annotations", finding), wiring());
    }
}
