package se.deversity.vibetags.cli;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What one build file wires, read on its own; {@link BuildWiringTest} covers what doctor makes of a
 * whole build.
 */
class BuildFileTest {

    private static MavenPom pom(String... parts) {
        return new MavenPom("<project>" + String.join("\n", parts) + "</project>");
    }

    private static String dependency(String artifact, String... more) {
        return "<dependency><groupId>se.deversity.vibetags</groupId><artifactId>" + artifact + "</artifactId>"
            + String.join("", more) + "</dependency>";
    }

    private static String managed(String dependency) {
        return "<dependencyManagement><dependencies>" + dependency + "</dependencies></dependencyManagement>";
    }

    @Test
    void onlyPomXmlIsReadAsMaven() {
        assertInstanceOf(MavenPom.class, BuildFile.of("pom.xml", ""));
        assertInstanceOf(GradleBuild.class, BuildFile.of("build.gradle", ""));
        assertInstanceOf(GradleBuild.class, BuildFile.of("build.gradle.kts", ""));
    }

    // Maven.

    @Test
    void aPomWiresTheProcessorAnywhereButInACommentOrManaged() {
        assertTrue(pom(dependency("vibetags-processor")).wiresProcessor());
        assertTrue(pom(dependency("vibetags-ksp")).wiresProcessor());
        assertTrue(pom("<build><annotationProcessorPaths><path><artifactId>vibetags-processor</artifactId></path>"
            + "</annotationProcessorPaths></build>").wiresProcessor());
        assertFalse(pom(dependency("vibetags-annotations")).wiresProcessor());
        assertFalse(pom("<!--\n" + dependency("vibetags-processor") + "\n-->").wiresProcessor());
        assertFalse(pom(managed(dependency("vibetags-processor"))).wiresProcessor());
        assertTrue(pom(managed(dependency("vibetags-processor")), dependency("vibetags-processor")).wiresProcessor());
    }

    @Test
    void aPomCompilesAgainstTheProcessorThroughAMainScopeDependency() {
        assertTrue(pom(dependency("vibetags-processor")).compilesAgainstProcessor());
        assertTrue(pom(dependency("vibetags-processor", "<scope>provided</scope>")).compilesAgainstProcessor());
        assertTrue(pom(dependency("junit"), dependency("vibetags-processor")).compilesAgainstProcessor());
        assertFalse(pom(dependency("vibetags-processor", "<scope>test</scope>")).compilesAgainstProcessor());
        assertFalse(pom(dependency("vibetags-processor", "<scope>runtime</scope>")).compilesAgainstProcessor());
        assertFalse(pom("<build>" + dependency("vibetags-processor") + "</build>").compilesAgainstProcessor());
        assertFalse(pom(managed(dependency("vibetags-processor"))).compilesAgainstProcessor());
        assertFalse(pom("<!--" + dependency("vibetags-processor") + "-->").compilesAgainstProcessor());
        assertFalse(pom(dependency("vibetags-ksp")).compilesAgainstProcessor());
    }

    /** A pom's own sources are given the benefit of the doubt; its modules inherit dependencies only. */
    @Test
    void aPomPassesOnOnlyTheAnnotationsItsModulesInherit() {
        MavenPom declared = pom(dependency("vibetags-annotations"));
        assertTrue(declared.hasAnnotations());
        assertTrue(declared.passesAnnotationsOn());

        MavenPom throughTheProcessor = pom(dependency("vibetags-processor"));
        assertTrue(throughTheProcessor.hasAnnotations());
        assertTrue(throughTheProcessor.passesAnnotationsOn());

        MavenPom inThePlugin = pom("<build>" + dependency("vibetags-annotations") + "</build>");
        assertTrue(inThePlugin.hasAnnotations());
        assertFalse(inThePlugin.passesAnnotationsOn());

        for (MavenPom none : List.of(pom(managed(dependency("vibetags-annotations"))),
                pom("<!--" + dependency("vibetags-annotations") + "-->"), pom(dependency("vibetags-ksp")))) {
            assertFalse(none.hasAnnotations());
            assertFalse(none.passesAnnotationsOn());
        }
    }

    @Test
    void modulesAreListedAsDirectoriesInTheOrderWritten() {
        assertEquals(List.of("b", "a/c", "a/c", "tools", "../x", "q"), pom(
            "<modules><module>b</module><module> a/c\n</module><module>a\\c</module></modules>",
            "<!-- <module>gone</module> -->",
            "<profiles><profile><modules><module>tools/pom.xml</module><module>../x</module></modules></profile></profiles>",
            "<modules><module>q</module><module></module></modules>").modules());
        assertEquals(List.of(), pom().modules());
    }

    @Test
    void aParentIsWhereThePomSaysItIs() {
        String parent = "<parent><artifactId> root </artifactId>%s</parent>";
        assertEquals(Optional.empty(), pom("<artifactId>x</artifactId>").parent());
        assertEquals(Optional.empty(), pom("<!--" + parent.formatted("") + "-->").parent());
        assertEquals(Optional.of(new MavenPom.Parent("root", "../pom.xml")), pom(parent.formatted("")).parent());
        for (String fromARepository : List.of("<relativePath/>", "<relativePath />", "<relativePath> </relativePath>")) {
            assertEquals(Optional.of(new MavenPom.Parent("root", "")),
                pom(parent.formatted(fromARepository)).parent(), fromARepository);
        }
        assertEquals(Optional.of(new MavenPom.Parent("root", "../../base")),
            pom(parent.formatted("<relativePath>\n../../base </relativePath>")).parent());
        assertEquals(Optional.of(new MavenPom.Parent("", "../pom.xml")), pom("<parent></parent>").parent());
    }

    @Test
    void aPomsOwnArtifactIsNotItsParents() {
        String parent = "<parent><artifactId>root</artifactId></parent>";
        assertEquals("app", pom(parent, "<artifactId> app\n</artifactId>", dependency("junit")).artifactId());
        assertEquals("app", pom("<artifactId>app</artifactId>", parent).artifactId());
        assertEquals("", pom(parent).artifactId());
        assertEquals("", pom(parent, "<!-- <artifactId>app</artifactId> -->").artifactId());
    }

    // Gradle.

    private static GradleBuild gradle(String... lines) {
        return new GradleBuild(String.join("\n", lines));
    }

    @Test
    void aGradleBuildWiresTheProcessorOutsideALineComment() {
        assertTrue(gradle("dependencies {", "  annotationProcessor 'se.deversity.vibetags:vibetags-processor:1'", "}")
            .wiresProcessor());
        assertTrue(gradle("ksp(\"se.deversity.vibetags:vibetags-ksp:1\")").wiresProcessor());
        assertFalse(gradle("dependencies {", "  // annotationProcessor 'se.deversity.vibetags:vibetags-processor:1'", "}")
            .wiresProcessor());
    }

    @Test
    void aGradleBuildCompilesAgainstTheProcessorInTheMainConfigurations() {
        for (String main : List.of("compileOnly", "compileOnlyApi", "implementation", "api", "\"implementation\"")) {
            for (String before : List.of("", "  ", "dependencies {", "dependencies { ksp('x'); ")) {
                assertTrue(gradle(before + main + "(\"se.deversity.vibetags:vibetags-processor:1\")")
                    .compilesAgainstProcessor(), before + main);
            }
        }
        for (String other : List.of("annotationProcessor", "testImplementation", "runtimeOnly", "myapi", "kapt")) {
            assertFalse(gradle(other + " 'se.deversity.vibetags:vibetags-processor:1'").compilesAgainstProcessor(), other);
        }
        assertFalse(gradle("// api 'se.deversity.vibetags:vibetags-processor:1'").compilesAgainstProcessor());
        assertFalse(gradle("api 'a:b:1'", "kapt 'se.deversity.vibetags:vibetags-processor:1'").compilesAgainstProcessor());
        assertFalse(gradle("api 'a:b:1'; kapt 'x:vibetags-processor:1'").compilesAgainstProcessor());
    }

    @Test
    void aGradleBuildHasAndPassesOnTheSameAnnotations() {
        for (GradleBuild with : List.of(gradle("compileOnly 'se.deversity.vibetags:vibetags-annotations:1'"),
                gradle("compileOnly 'se.deversity.vibetags:vibetags-processor:1'"))) {
            assertTrue(with.hasAnnotations());
            assertTrue(with.passesAnnotationsOn());
        }
        for (GradleBuild without : List.of(gradle("// compileOnly 'se.deversity.vibetags:vibetags-annotations:1'"),
                gradle("annotationProcessor 'se.deversity.vibetags:vibetags-processor:1'"))) {
            assertFalse(without.hasAnnotations());
            assertFalse(without.passesAnnotationsOn());
        }
    }

    @Test
    void includedProjectsAreDirectoriesEachOnce() {
        assertEquals(List.of("b", "tools/cli", "a"),
            GradleBuild.includedProjects("include ':b', ':tools:cli'\ninclude(\"a\", \"b\")\n"));
        assertEquals(List.of("a", "b", "c"), GradleBuild.includedProjects("include 'a',\r\n  'b', // both\n  ':c'\nrest 'd'\n"));
        assertEquals(List.of("a", "b"), GradleBuild.includedProjects("include(\n  \"a\",\n  \"b\"\n)\n"));
        assertEquals(List.of(), GradleBuild.includedProjects(
            "// include 'a'\nincludeBuild 'b'\nrootProject.name = 'c'\ninclude ':'\nif (x) include 'd'\n"));
    }

    @Test
    void aMovedProjectIsTheDirectoryItWasMovedTo() {
        for (String moved : List.of("project(':a').projectDir = file('x/a')", "project(\":a\").projectDir=file( \"x/a\" )",
                "project(':a').projectDir = new File(settingsDir, 'x/a')",
                "project(\":a\").projectDir = File(rootDir, \"x/a\")", "findProject(':a').projectDir = file('x/a')",
                "findProject(\":a\")?.projectDir = file(\"x/a\")")) {
            assertEquals(List.of("x/a", "b"), GradleBuild.includedProjects("include ':a', ':b'\n" + moved), moved);
        }
        for (String kept : List.of("// project(':a').projectDir = file('x/a')", "project(':c').projectDir = file('x/c')",
                "project(':a').projectDir = file(\"$root/a\")", "project(':a').name = 'x'")) {
            assertEquals(List.of("a", "b"), GradleBuild.includedProjects("include ':a', ':b'\n" + kept), kept);
        }
    }

    @Test
    void blockCommentsAndStringsAreReadAsGradleReadsThem() {
        assertFalse(gradle("/*", "api 'se.deversity.vibetags:vibetags-processor:1'", "*/").wiresProcessor());
        assertTrue(gradle("url 'https://x'; api 'se.deversity.vibetags:vibetags-processor:1'").compilesAgainstProcessor());
        assertTrue(gradle("exclude 'src/*'", "api 'se.deversity.vibetags:vibetags-processor:1'", "x '*/'").wiresProcessor());
        assertEquals(List.of("a"), GradleBuild.includedProjects("/* include 'b' */\n/*\ninclude 'c'\n*/\ninclude 'a'\n"));
    }
}
