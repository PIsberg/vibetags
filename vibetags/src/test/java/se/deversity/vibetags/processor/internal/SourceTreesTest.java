package se.deversity.vibetags.processor.internal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.lang.model.element.Element;
import javax.lang.model.element.Name;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * How a compiled file's source root and package are told, which the partial-round guard and the
 * module-root resolver both build on. A root one directory too high or too low walks somewhere
 * this compilation never read from, or misses the root it did; {@code null} is the honest answer
 * whenever the directory layout does not mirror the package. Every case asserts the exact result.
 */
@DisplayName("A source file's root and package")
class SourceTreesTest {

    private static final Path ROOT = Path.of("r").toAbsolutePath();

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', nullValues = "null", textBlock = """
        a two-segment package             | src/main/java/com/x/A.java | com.x  | src/main/java
        a one-segment package             | src/x/A.java               | x      | src
        the default package               | src/A.java                 | ''     | src
        an unknown package                | src/main/java/com/x/A.java | null   | null
        a directory that does not mirror  | src/main/java/com/y/A.java | com.x  | null
        the right names in the wrong order| src/x/com/A.java           | com.x  | null
        a case that differs               | src/main/java/Com/x/A.java | com.x  | null
        a package deeper than the path    | x/A.java                   | a.b.x  | null
        """)
    void theSourceRootIsTheDirectoryWithThePackagesDirectoriesRemoved(String shape, String file, String pkg,
                                                                      String expected) {
        Path root = SourceTrees.sourceRootOf(ROOT.resolve(file), pkg);
        assertEquals(expected == null ? null : ROOT.resolve(expected), root, shape);
    }

    @Test
    void aFileWithNoDirectoryHasNoSourceRoot() {
        assertNull(SourceTrees.sourceRootOf(Path.of("A.java"), "com.x"));
        assertNull(SourceTrees.sourceRootOf(Path.of("A.java"), ""));
    }

    @Test
    void aPackageElementNamesItself() {
        PackageElement pkg = pkg("com.x");
        assertEquals("com.x", SourceTrees.packageNameOf(null, pkg));
    }

    @Test
    void anotherElementIsAskedOfTheElementUtilities() {
        Element type = mock(TypeElement.class);
        Elements elements = mock(Elements.class);
        PackageElement pkg = pkg("com.x");
        when(elements.getPackageOf(type)).thenReturn(pkg);
        assertEquals("com.x", SourceTrees.packageNameOf(elements, type));
    }

    @Test
    void noUtilitiesNoPackageOrAFailingLookupIsNoAnswer() {
        Element type = mock(TypeElement.class);
        assertNull(SourceTrees.packageNameOf(null, type));

        Elements none = mock(Elements.class);
        when(none.getPackageOf(type)).thenReturn(null);
        assertNull(SourceTrees.packageNameOf(none, type));

        Elements failing = mock(Elements.class);
        when(failing.getPackageOf(type)).thenThrow(new IllegalStateException("not in this round"));
        assertNull(SourceTrees.packageNameOf(failing, type));

        Elements erroring = mock(Elements.class);
        when(erroring.getPackageOf(type)).thenThrow(new AssertionError("a compiler that asserts"));
        assertNull(SourceTrees.packageNameOf(erroring, type));
    }

    @TempDir
    Path dir;

    /** The package a file declares, read from its text (#1261 reads package-info.java this way). */
    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', nullValues = "null", textBlock = """
        a package line                       | package com.x;NLclass A {}                     | com.x
        a package line with spaces           |   package   com.x  ;NL                         | com.x
        no semicolon                         | package com.xNL                                | com.x
        after a comment and a blank          | // headerNLNLpackage com.x;NL                  | com.x
        after an annotation line             | @AIContext(focus = "x")NLpackage com.x;NL      | com.x
        on the annotation's line             | @AIContext(focus = "x") package com.x;NL       | com.x
        an import first is the default       | import java.util.List;NLclass A {}             | ''
        no package line is the default       | class A {}NL                                   | ''
        a comment naming a package           | // package com.y;NLimport a.B;NL               | ''
        """)
    void thePackageAFileDeclares(String shape, String text, String expected) throws IOException {
        Path file = Files.writeString(dir.resolve("A.java"), text.replace("NL", "\n"), StandardCharsets.UTF_8);
        assertEquals(expected, SourceTrees.packageDeclaredIn(file), shape);
    }

    @Test
    void anUnreadableFileDeclaresNoKnownPackageAndNamesNothing() {
        Path missing = dir.resolve("Missing.java");
        assertNull(SourceTrees.packageDeclaredIn(missing));
        assertFalse(SourceTrees.namesTheAnnotations(missing));
    }

    @Test
    void aFileNamesTheAnnotationsWhenThePackageAppearsOnAnyLine() throws IOException {
        Path imported = Files.writeString(dir.resolve("A.java"),
            "package p;\nimport se.deversity.vibetags.annotations.AILocked;\n", StandardCharsets.UTF_8);
        Path qualified = Files.writeString(dir.resolve("B.java"),
            "package p;\n@se.deversity.vibetags.annotations.AILocked(reason = \"r\") class B {}\n", StandardCharsets.UTF_8);
        Path plain = Files.writeString(dir.resolve("C.java"), "package p;\nclass C {}\n", StandardCharsets.UTF_8);
        // Not valid UTF-8: read as ISO-8859-1, it must not throw.
        Path binary = Files.write(dir.resolve("D.java"), new byte[] {(byte) 0xC3, (byte) 0x28, 'x', '\n'});

        assertTrue(SourceTrees.namesTheAnnotations(imported));
        assertTrue(SourceTrees.namesTheAnnotations(qualified));
        assertFalse(SourceTrees.namesTheAnnotations(plain));
        assertFalse(SourceTrees.namesTheAnnotations(binary));
    }

    /** Generated-source trees are judged on the part below the VibeTags root only (#866). */
    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
        Gradle's generated tree            | build/generated/sources/annotationProcessor/java/main | true
        Maven's generated-sources          | target/generated-sources/annotations                  | true
        Maven's generated-test-sources     | target/generated-test-sources/test-annotations        | true
        an ordinary source root            | src/main/java                                         | false
        a segment that only starts alike   | src/generatedish/java                                 | false
        a segment that only ends alike     | src/regenerated/java                                  | false
        """)
    void aGeneratedTreeIsToldByASegmentBelowTheRoot(String shape, String relative, boolean expected) {
        assertEquals(expected, SourceTrees.isGeneratedTree(ROOT, ROOT.resolve(relative)), shape);
    }

    @Test
    void theDirectoriesAboveTheRootSayNothingAboutTheTree() {
        Path checkout = Path.of("ci", "generated", "proj").toAbsolutePath();
        assertFalse(SourceTrees.isGeneratedTree(checkout, checkout.resolve("src/main/java")));
        Path outside = Path.of("elsewhere", "generated", "src").toAbsolutePath();
        assertTrue(SourceTrees.isGeneratedTree(ROOT, outside), "a root outside the VibeTags root is judged whole");
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
        Maven output      | target                    | true
        Gradle output     | build                     | true
        an IDE's output   | out                       | true
        node_modules      | web/node_modules          | true
        a hidden directory| .git                      | true
        a generated tree  | build/generated/sources   | true
        a source package  | src/main/java/com/example | false
        a name like build | src/main/java/builder     | false
        """)
    void theModuleWalkSkipsBuildOutputHiddenAndGeneratedDirectories(String shape, String relative, boolean expected) {
        assertEquals(expected, SourceTrees.isSkippedDirectory(ROOT, ROOT.resolve(relative)), shape);
    }

    private static PackageElement pkg(String name) {
        PackageElement pkg = mock(PackageElement.class);
        Name qualified = mock(Name.class);
        when(qualified.toString()).thenReturn(name);
        when(pkg.getQualifiedName()).thenReturn(qualified);
        return pkg;
    }
}
