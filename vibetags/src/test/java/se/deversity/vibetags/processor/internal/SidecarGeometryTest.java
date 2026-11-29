package se.deversity.vibetags.processor.internal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Where a sidecar says its module lives: the module directory, the source set and the source
 * roots it recorded, resolved against the VibeTags root. The partial-round guard decides which
 * sidecars describe this compilation from these, and {@code ModuleSidecar} and
 * {@code ModuleRootResolver} use the same answers. A directory resolved one level off, or a source
 * set read from the wrong id, makes a sibling's record count as this module's, which is how
 * #1119 refused every round. Every case asserts the exact result.
 */
@DisplayName("A sidecar's recorded module directory, source set and source roots")
class SidecarGeometryTest {

    private static final Path ROOT = Path.of("r").toAbsolutePath().normalize();

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
        the root sentinel      | _root_         | ''
        an empty module path   | ''             | ''
        a child module         | modules/core   | modules/core
        a path to normalise    | a/./b/../core  | a/core
        """)
    void theModuleDirectoryIsTheModulePathResolvedAgainstTheRoot(String shape, String modulePath, String expected) {
        ModuleSidecar sidecar = new ModuleSidecar("core", modulePath, "core");
        assertEquals(ROOT.resolve(expected).normalize(), SidecarGeometry.moduleDirOf(ROOT, sidecar), shape);
    }

    @Test
    void aModuleOutsideTheRootIsResolvedThere() {
        ModuleSidecar sidecar = new ModuleSidecar("sibling", "../sibling", "sibling");
        assertEquals(ROOT.getParent().resolve("sibling"), SidecarGeometry.moduleDirOf(ROOT, sidecar));
    }

    @Test
    void aModulePathThatIsNotAPathHasNoDirectory() {
        ModuleSidecar sidecar = new ModuleSidecar("core", "a" + (char) 0 + "b", "core");
        assertNull(SidecarGeometry.moduleDirOf(ROOT, sidecar));
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
        the main sidecar is its region's        | core                  | core  | main
        a test sidecar                          | core__test            | core  | test
        a Gradle source set of its own          | core__integrationTest | core  | integrationTest
        a region that only starts alike         | corex__test           | core  | main
        an id with a separator in another place | lib__core__test       | lib   | core__test
        """)
    void theSourceSetIsWhatFollowsTheRegionAndTheSeparator(String shape, String moduleId, String region, String expected) {
        assertEquals(expected, SidecarGeometry.sourceSetOf(new ModuleSidecar(moduleId, "", region)), shape);
    }

    @Test
    void aSidecarBuiltWithoutARegionIsItsOwnRegion() {
        assertEquals("main", SidecarGeometry.sourceSetOf(new ModuleSidecar("core__test", "")));
    }

    @Test
    void recordedSourceRootsAreResolvedAgainstTheRootAndNormalised() {
        ModuleSidecar sidecar = new ModuleSidecar("core", "core", "core");
        sidecar.setSourceRoots(List.of("core/src/main/java", "core/src/main/../extra", "../shared/src"));

        assertEquals(Set.of(ROOT.resolve("core/src/main/java"), ROOT.resolve("core/src/extra"),
                ROOT.getParent().resolve("shared/src")),
            Set.copyOf(SidecarGeometry.recordedSourceRoots(ROOT, sidecar)));
        assertEquals(3, SidecarGeometry.recordedSourceRoots(ROOT, sidecar).size());
    }

    @Test
    void anAbsoluteOrUnreadableRecordedRootIsSkipped() {
        ModuleSidecar sidecar = new ModuleSidecar("core", "core", "core");
        sidecar.setSourceRoots(List.of("/abs/src", ROOT.resolve("elsewhere").toString(), "bad" + (char) 0 + "path",
            "core/src/main/java"));

        assertEquals(List.of(ROOT.resolve("core/src/main/java")), SidecarGeometry.recordedSourceRoots(ROOT, sidecar));
    }

    @Test
    void aSidecarThatRecordedNoRootsHasNone() {
        assertEquals(List.of(), SidecarGeometry.recordedSourceRoots(ROOT, new ModuleSidecar("core", "core", "core")));
    }
}
