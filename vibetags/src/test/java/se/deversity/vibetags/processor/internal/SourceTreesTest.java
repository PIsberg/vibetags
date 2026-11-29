package se.deversity.vibetags.processor.internal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.lang.model.element.Element;
import javax.lang.model.element.Name;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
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
        Path root = PartialRoundDetector.sourceRootOf(ROOT.resolve(file), pkg);
        assertEquals(expected == null ? null : ROOT.resolve(expected), root, shape);
    }

    @Test
    void aFileWithNoDirectoryHasNoSourceRoot() {
        assertNull(PartialRoundDetector.sourceRootOf(Path.of("A.java"), "com.x"));
        assertNull(PartialRoundDetector.sourceRootOf(Path.of("A.java"), ""));
    }

    @Test
    void aPackageElementNamesItself() {
        PackageElement pkg = pkg("com.x");
        assertEquals("com.x", PartialRoundDetector.packageNameOf(null, pkg));
    }

    @Test
    void anotherElementIsAskedOfTheElementUtilities() {
        Element type = mock(TypeElement.class);
        Elements elements = mock(Elements.class);
        PackageElement pkg = pkg("com.x");
        when(elements.getPackageOf(type)).thenReturn(pkg);
        assertEquals("com.x", PartialRoundDetector.packageNameOf(elements, type));
    }

    @Test
    void noUtilitiesNoPackageOrAFailingLookupIsNoAnswer() {
        Element type = mock(TypeElement.class);
        assertNull(PartialRoundDetector.packageNameOf(null, type));

        Elements none = mock(Elements.class);
        when(none.getPackageOf(type)).thenReturn(null);
        assertNull(PartialRoundDetector.packageNameOf(none, type));

        Elements failing = mock(Elements.class);
        when(failing.getPackageOf(type)).thenThrow(new IllegalStateException("not in this round"));
        assertNull(PartialRoundDetector.packageNameOf(failing, type));

        Elements erroring = mock(Elements.class);
        when(erroring.getPackageOf(type)).thenThrow(new AssertionError("a compiler that asserts"));
        assertNull(PartialRoundDetector.packageNameOf(erroring, type));
    }

    private static PackageElement pkg(String name) {
        PackageElement pkg = mock(PackageElement.class);
        Name qualified = mock(Name.class);
        when(qualified.toString()).thenReturn(name);
        when(pkg.getQualifiedName()).thenReturn(qualified);
        return pkg;
    }
}
