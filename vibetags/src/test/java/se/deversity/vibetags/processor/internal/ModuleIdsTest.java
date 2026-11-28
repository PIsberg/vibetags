package se.deversity.vibetags.processor.internal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pins the module identity rules with exact values. A module id is the sidecar filename suffix and
 * appears in every {@code VIBETAGS-MODULE} marker of committed output, so a changed id rewrites
 * consumers' generated files and orphans their sidecars; an out-of-tree id must also be the same
 * from any checkout location (#436). The hashes below are {@code String.hashCode()} of the
 * forward-slashed relative path, which the language specifies, so they hold on every JVM and OS.
 */
@DisplayName("Module ids, module paths and source-set scoping")
class ModuleIdsTest {

    private static final Path ROOT = Paths.get("/w/project");

    @Nested
    @DisplayName("computeModuleId")
    class ComputeModuleId {

        @Test
        void theRootItselfIsTheRootSentinel() {
            assertEquals("_root_", ModuleSidecar.computeModuleId(ROOT, ROOT));
        }

        @Test
        void aChildIsItsDirectoryName() {
            assertEquals("core", ModuleSidecar.computeModuleId(ROOT.resolve("core"), ROOT));
        }

        @Test
        void aNestedModuleJoinsItsPathWithUnderscores() {
            assertEquals("a_b", ModuleSidecar.computeModuleId(ROOT.resolve("a").resolve("b"), ROOT));
        }

        @Test
        void charactersThatDoNotBelongInAFilenameBecomeUnderscores() {
            assertEquals("my_mod_x", ModuleSidecar.computeModuleId(ROOT.resolve("my mod+x"), ROOT));
        }

        @Test
        void aDirectoryWhoseNameStartsWithTwoDotsIsStillInsideTheRoot() {
            assertEquals("..hidden", ModuleSidecar.computeModuleId(ROOT.resolve("..hidden"), ROOT));
        }

        @Test
        void anOutOfTreeModuleIsItsNameAndTheHashOfItsRelativePath() {
            assertEquals("api_78f58f7e",
                ModuleSidecar.computeModuleId(Paths.get("/w/sibling/api"), ROOT));
        }

        @Test
        void anOutOfTreeIdIsTheSameFromAnyCheckoutLocation() {
            assertEquals(
                ModuleSidecar.computeModuleId(Paths.get("/w/sibling/api"), ROOT),
                ModuleSidecar.computeModuleId(Paths.get("/elsewhere/deep/sibling/api"),
                    Paths.get("/elsewhere/deep/project")));
        }

        @Test
        void aLongOutOfTreeNameIsCutToTwentyFourCharacters() {
            assertEquals("abcdefghijklmnopqrstuvwx_21285d5e",
                ModuleSidecar.computeModuleId(Paths.get("/w/abcdefghijklmnopqrstuvwxyz0123"), ROOT));
        }

        @Test
        void anOutOfTreeNameIsSanitisedBeforeTheHash() {
            assertEquals("___29de78f",
                ModuleSidecar.computeModuleId(Paths.get("/w/\u00a7\u00a7"), ROOT));
        }

        @Test
        void aFilesystemRootHasNoNameSoTheIdIsTheHashAlone() {
            assertEquals("29dd86f", ModuleSidecar.computeModuleId(Paths.get("/"), ROOT));
        }
    }

    @Nested
    @DisplayName("isUnidentifiableModule")
    class IsUnidentifiableModule {

        @Test
        void theRootAndItsChildrenAreIdentifiable() {
            assertFalse(ModuleSidecar.isUnidentifiableModule(ROOT, ROOT));
            assertFalse(ModuleSidecar.isUnidentifiableModule(ROOT.resolve("core"), ROOT));
            assertFalse(ModuleSidecar.isUnidentifiableModule(ROOT.resolve("..hidden"), ROOT));
        }

        @Test
        void aModuleOutsideTheRootIsUnidentifiable() {
            assertTrue(ModuleSidecar.isUnidentifiableModule(Paths.get("/w/sibling/api"), ROOT));
        }
    }

    @Nested
    @DisplayName("sanitizeId")
    class SanitizeId {

        @Test
        void keepsLettersDigitsDotsUnderscoresAndHyphens() {
            assertEquals("aZ9.b_c-d", ModuleSidecar.sanitizeId("aZ9.b_c-d"));
        }

        @Test
        void replacesEveryOtherCharacterOneForOne() {
            assertEquals("__b_c_", ModuleSidecar.sanitizeId("\u00a7 b/c:"));
        }
    }

    @Nested
    @DisplayName("scopedModuleId")
    class ScopedModuleId {

        @Test
        void thePrimarySourceSetKeepsTheModuleId() {
            assertEquals("core", ModuleSidecar.scopedModuleId("core", null));
            assertEquals("core", ModuleSidecar.scopedModuleId("core", ""));
            assertEquals("core", ModuleSidecar.scopedModuleId("core", "  "));
            assertEquals("core", ModuleSidecar.scopedModuleId("core", "main"));
        }

        @Test
        void anotherSourceSetIsSuffixedAndSanitised() {
            assertEquals("core__test", ModuleSidecar.scopedModuleId("core", "test"));
            assertEquals("core__test_fixtures", ModuleSidecar.scopedModuleId("core", "test fixtures"));
        }

        @Test
        void theModuleIdItselfIsTakenAsGiven() {
            assertEquals("a b__test", ModuleSidecar.scopedModuleId("a b", "test"));
        }
    }

    @Nested
    @DisplayName("computeModulePath")
    class ComputeModulePath {

        @Test
        void theRootIsTheEmptyPath() {
            assertEquals("", ModuleSidecar.computeModulePath(ROOT, ROOT));
        }

        @Test
        void aNestedModuleKeepsThePlatformSeparator() {
            assertEquals(Paths.get("a", "b").toString(),
                ModuleSidecar.computeModulePath(ROOT.resolve("a").resolve("b"), ROOT));
        }

        @Test
        void aDirectoryWhoseNameStartsWithTwoDotsIsAPath() {
            assertEquals("..hidden", ModuleSidecar.computeModulePath(ROOT.resolve("..hidden"), ROOT));
        }

        @Test
        void anOutOfTreeModuleIsRootLike() {
            assertEquals("", ModuleSidecar.computeModulePath(Paths.get("/w/sibling/api"), ROOT));
        }
    }
}
