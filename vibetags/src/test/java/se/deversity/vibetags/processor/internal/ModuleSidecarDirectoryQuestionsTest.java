package se.deversity.vibetags.processor.internal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The questions {@link ModuleSidecar} answers about the sidecar files under a root without merging
 * them: which modules departed ({@code anyStale}, {@code staleModulePaths},
 * {@code staleGranularStems}), the stamp the fingerprint short-circuit compares
 * ({@code computeSidecarStamp}), whether another live module shares an id
 * ({@code collidingModulePath}), and which modules last compiled before an opt-in
 * ({@code modulesPredatingOptIn}).
 *
 * <p>Pinned through the public entry points the processor and the diagnostics call, so the same
 * cases hold whichever class does the work. Each answer is read from a file header, not a full
 * load, so most cases write the header by hand: what is pinned is how much of a damaged, foreign
 * or half-written file still counts, which is where a header scan and a full read could disagree.
 */
@DisplayName("Questions asked of the sidecar directory without merging it")
class ModuleSidecarDirectoryQuestionsTest {

    @Nested
    @DisplayName("Departed modules")
    class Departed {

        @Test
        void aLiveModuleIsNotStale(@TempDir Path root) throws IOException {
            Files.createDirectories(root.resolve("core"));
            saved(root, "core", "core", Set.of("com.example.Core"));

            assertFalse(ModuleSidecar.anyStale(root));
            assertEquals(Set.of(), ModuleSidecar.staleModulePaths(root));
            assertEquals(Set.of(), ModuleSidecar.staleGranularStems(root));
        }

        @Test
        void aModuleWhoseDirectoryIsGoneIsStaleWithItsStems(@TempDir Path root) throws IOException {
            saved(root, "gone", "gone", Set.of("com.example.Gone"));

            assertTrue(ModuleSidecar.anyStale(root));
            assertEquals(Set.of("gone"), ModuleSidecar.staleModulePaths(root));
            assertEquals(Set.of("com.example.Gone"), ModuleSidecar.staleGranularStems(root));
        }

        @Test
        void theRootModuleIsNeverStaleUnderEitherSpelling(@TempDir Path root) throws IOException {
            saved(root, "_root_", "", Set.of("com.example.Root"));
            saved(root, "legacy", "_root_", Set.of("com.example.Legacy"));

            assertFalse(ModuleSidecar.anyStale(root), "an empty path and _root_ both mean the root");
            assertEquals(Set.of(), ModuleSidecar.staleModulePaths(root));
            assertEquals(Set.of(), ModuleSidecar.staleGranularStems(root));
        }

        @Test
        void aNestedPathIsLiveWhenItsDirectoryExists(@TempDir Path root) throws IOException {
            Files.createDirectories(root.resolve("services/api"));
            saved(root, "services_api", "services/api", Set.of("com.example.Api"));

            assertFalse(ModuleSidecar.anyStale(root));
        }

        @Test
        void aBackslashedPathIsReadWithForwardSlashes(@TempDir Path root) throws IOException {
            // Written by a Windows build of the same checkout (#868): on Linux a backslash is a
            // filename character, so read verbatim the path would name a module that is not there.
            Files.createDirectories(root.resolve("a/b"));
            raw(root, "a_b", "# version=3\nmoduleId=a_b\nmodulePath=a\\b\nregionId=a_b\n# end\n");

            assertFalse(ModuleSidecar.anyStale(root), "a\\b is a/b, which exists");
            assertEquals(Set.of(), ModuleSidecar.staleModulePaths(root));
        }

        @Test
        void theModulePathHeaderMayFollowTheOtherHeaders(@TempDir Path root) throws IOException {
            raw(root, "gone", "# version=3\n# a comment\nmoduleId=gone\nregionId=gone\nmodulePath=gone\n# end\n");

            assertTrue(ModuleSidecar.anyStale(root), "comments and the id headers are skipped");
            assertEquals(Set.of("gone"), ModuleSidecar.staleModulePaths(root));
        }

        @Test
        void aModulePathAfterTheFirstBodyLineIsNotAHeader(@TempDir Path root) throws IOException {
            raw(root, "gone", "# version=3\nmoduleId=gone\nclaude=Ym9keQ==\nmodulePath=gone\n# end\n");

            assertFalse(ModuleSidecar.anyStale(root),
                "the headers are written first, so a modulePath below a body line is body data");
            assertEquals(Set.of(), ModuleSidecar.staleModulePaths(root));
            assertEquals(Set.of(), ModuleSidecar.staleGranularStems(root));
        }

        @Test
        void aFileWithNoModulePathHeaderIsNotStale(@TempDir Path root) throws IOException {
            raw(root, "headless", "# version=3\nmoduleId=headless\n# end\n");
            raw(root, "noise", "not a sidecar at all\n");

            assertFalse(ModuleSidecar.anyStale(root), "no evidence of a departure is not a departure");
            assertEquals(Set.of(), ModuleSidecar.staleModulePaths(root));
        }

        @Test
        void aFileThatIsNotUtf8IsNotStale(@TempDir Path root) throws IOException {
            byte[] header = "modulePath=gone\n".getBytes(StandardCharsets.UTF_8);
            byte[] bytes = new byte[header.length + 2];
            bytes[0] = (byte) 0xFF;
            bytes[1] = (byte) 0xFE;
            System.arraycopy(header, 0, bytes, 2, header.length);
            Files.write(root.resolve(ModuleSidecar.SIDECAR_PREFIX + "binary"), bytes);

            assertFalse(ModuleSidecar.anyStale(root), "an unreadable file is not evidence of staleness");
            assertEquals(Set.of(), ModuleSidecar.staleModulePaths(root));
            assertEquals(Set.of(), ModuleSidecar.staleGranularStems(root));
        }

        @Test
        void aPathThisFilesystemCannotSpellIsStaleAndNeverThrows(@TempDir Path root) throws IOException {
            String unspellable = "api" + (char) 0 + "v2";
            raw(root, "api_v2", "# version=3\nmoduleId=api_v2\nmodulePath=" + unspellable
                + "\nregionId=api_v2\n# end\n");

            assertTrue(ModuleSidecar.anyStale(root), "a module that cannot exist here has departed");
            assertEquals(Set.of(unspellable), ModuleSidecar.staleModulePaths(root));
            assertEquals(Set.of(), ModuleSidecar.staleGranularStems(root), "it recorded no stems");
        }

        @Test
        void aDepartedSidecarThatDoesNotLoadIsDepartedButNamesNoStems(@TempDir Path root) throws IOException {
            // No trailer on a version-3 file: torn, so a full load refuses it.
            raw(root, "torn", "# version=3\nmoduleId=torn\nmodulePath=torn\nregionId=torn\n"
                + "~granularStems=" + base64("com.example.Torn") + "\n");
            // A newer processor's file: skipped by a full load, never trusted for stems.
            raw(root, "future", "# version=99\nmoduleId=future\nmodulePath=future\nregionId=future\n"
                + "~granularStems=" + base64("com.example.Future") + "\n# end\n");

            assertTrue(ModuleSidecar.anyStale(root));
            assertEquals(Set.of("future", "torn"), ModuleSidecar.staleModulePaths(root),
                "the header alone says the module departed");
            assertEquals(Set.of(), ModuleSidecar.staleGranularStems(root),
                "but stems are only taken from a sidecar that loads");
        }

        @Test
        void departedModulesComeBackInSidecarFilenameOrder(@TempDir Path root) throws IOException {
            saved(root, "zulu", "zulu", Set.of("com.example.Zulu"));
            saved(root, "mike", "mike", Set.of("com.example.Mike"));
            saved(root, "alpha", "alpha", Set.of("com.example.Alpha"));

            assertEquals(List.of("alpha", "mike", "zulu"), List.copyOf(ModuleSidecar.staleModulePaths(root)));
            assertEquals(List.of("com.example.Alpha", "com.example.Mike", "com.example.Zulu"),
                List.copyOf(ModuleSidecar.staleGranularStems(root)));
        }

        @Test
        void liveAndDepartedModulesAreToldApart(@TempDir Path root) throws IOException {
            Files.createDirectories(root.resolve("live"));
            saved(root, "live", "live", Set.of("com.example.Live"));
            saved(root, "gone", "gone", Set.of("com.example.Gone"));

            assertEquals(Set.of("gone"), ModuleSidecar.staleModulePaths(root));
            assertEquals(Set.of("com.example.Gone"), ModuleSidecar.staleGranularStems(root));
        }

        @Test
        void aTmpFileAndAForeignFileAreNotSidecars(@TempDir Path root) throws IOException {
            raw(root, "gone.tmp", "# version=3\nmoduleId=gone\nmodulePath=gone\nregionId=gone\n# end\n");
            Files.writeString(root.resolve("vibetags-mod-gone"), "modulePath=gone\n");

            assertFalse(ModuleSidecar.anyStale(root));
            assertEquals(Set.of(), ModuleSidecar.staleModulePaths(root));
            assertEquals(Set.of(), ModuleSidecar.staleGranularStems(root));
        }

        @Test
        void anAbsentRootHasNoDepartedModules(@TempDir Path parent) {
            Path absent = parent.resolve("absent");

            assertFalse(ModuleSidecar.anyStale(absent));
            assertEquals(Set.of(), ModuleSidecar.staleModulePaths(absent));
            assertEquals(Set.of(), ModuleSidecar.staleGranularStems(absent));
        }
    }

    @Nested
    @DisplayName("The sidecar stamp")
    class Stamp {

        @Test
        void anEmptyOrAbsentRootStampsZero(@TempDir Path root) {
            assertEquals(0L, ModuleSidecar.computeSidecarStamp(root));
            assertEquals(0L, ModuleSidecar.computeSidecarStamp(root.resolve("absent")));
        }

        @Test
        void theStampIsStableWhileNothingMoves(@TempDir Path root) throws IOException {
            saved(root, "core", "core", Set.of());
            saved(root, "api", "api", Set.of());

            assertEquals(ModuleSidecar.computeSidecarStamp(root), ModuleSidecar.computeSidecarStamp(root));
        }

        @Test
        void addingASidecarMovesTheStamp(@TempDir Path root) throws IOException {
            saved(root, "core", "core", Set.of());
            long before = ModuleSidecar.computeSidecarStamp(root);

            saved(root, "api", "api", Set.of());

            assertNotEquals(before, ModuleSidecar.computeSidecarStamp(root));
        }

        @Test
        void renamingASidecarMovesTheStamp(@TempDir Path root) throws IOException {
            Path file = raw(root, "core", "# version=3\nmoduleId=core\nmodulePath=core\nregionId=core\n# end\n");
            FileTime mtime = Files.getLastModifiedTime(file);
            long before = ModuleSidecar.computeSidecarStamp(root);

            Path renamed = Files.move(file, root.resolve(ModuleSidecar.SIDECAR_PREFIX + "cora"));
            Files.setLastModifiedTime(renamed, mtime);

            assertNotEquals(before, ModuleSidecar.computeSidecarStamp(root),
                "same bytes and mtime under another name is another set of sidecars");
        }

        @Test
        void anEditOfTheSameSizeAndMtimeMovesTheStamp(@TempDir Path root) throws IOException {
            Path file = raw(root, "core", "# version=3\nmoduleId=core\nmodulePath=aaaa\nregionId=core\n# end\n");
            FileTime mtime = Files.getLastModifiedTime(file);
            long before = ModuleSidecar.computeSidecarStamp(root);

            Files.writeString(file, "# version=3\nmoduleId=core\nmodulePath=bbbb\nregionId=core\n# end\n");
            Files.setLastModifiedTime(file, mtime);

            assertNotEquals(before, ModuleSidecar.computeSidecarStamp(root));
        }

        @Test
        void onlyAnMtimeChangeMovesTheStamp(@TempDir Path root) throws IOException {
            Path file = raw(root, "core", "# version=3\nmoduleId=core\nmodulePath=core\nregionId=core\n# end\n");
            Files.setLastModifiedTime(file, FileTime.fromMillis(1_000_000_000_000L));
            long before = ModuleSidecar.computeSidecarStamp(root);

            Files.setLastModifiedTime(file, FileTime.fromMillis(1_000_000_005_000L));

            assertNotEquals(before, ModuleSidecar.computeSidecarStamp(root));
        }

        @Test
        void tmpAndForeignFilesDoNotMoveTheStamp(@TempDir Path root) throws IOException {
            saved(root, "core", "core", Set.of());
            long before = ModuleSidecar.computeSidecarStamp(root);

            raw(root, "core.tmp", "half a save");
            Files.writeString(root.resolve("unrelated.txt"), "x");

            assertEquals(before, ModuleSidecar.computeSidecarStamp(root));
        }

        @Test
        void theStampDoesNotDependOnCreationOrder(@TempDir Path one, @TempDir Path two) throws IOException {
            FileTime mtime = FileTime.fromMillis(1_000_000_000_000L);
            String a = "# version=3\nmoduleId=a\nmodulePath=a\nregionId=a\n# end\n";
            String b = "# version=3\nmoduleId=b\nmodulePath=b\nregionId=b\n# end\n";
            Files.setLastModifiedTime(raw(one, "a", a), mtime);
            Files.setLastModifiedTime(raw(one, "b", b), mtime);
            Files.setLastModifiedTime(raw(two, "b", b), mtime);
            Files.setLastModifiedTime(raw(two, "a", a), mtime);

            assertEquals(ModuleSidecar.computeSidecarStamp(one), ModuleSidecar.computeSidecarStamp(two),
                "the files are folded in filename order, not listing order");
        }
    }

    @Nested
    @DisplayName("Module id collisions")
    class Collisions {

        @Test
        void noSidecarUnderTheIdIsNoCollision(@TempDir Path root) {
            assertNull(SidecarDirectory.collidingModulePath(root, "a_b", "a/b"));
        }

        @Test
        void theSameModuleIsNoCollision(@TempDir Path root) throws IOException {
            Files.createDirectories(root.resolve("a/b"));
            saved(root, "a_b", "a/b", Set.of());

            assertNull(SidecarDirectory.collidingModulePath(root, "a_b", "a/b"));
            assertNull(SidecarDirectory.collidingModulePath(root, "a_b", "a/b/"), "a trailing slash is the same path");
            assertNull(SidecarDirectory.collidingModulePath(root, "a_b", "a\\b"), "so is a backslash");
        }

        @Test
        void anotherLiveModuleUnderTheSameIdCollides(@TempDir Path root) throws IOException {
            Files.createDirectories(root.resolve("a/b"));
            Files.createDirectories(root.resolve("a_b"));
            saved(root, "a_b", "a/b/", Set.of());

            assertEquals("a/b", SidecarDirectory.collidingModulePath(root, "a_b", "a_b"),
                "named in comparable form: no trailing separator");
        }

        @Test
        void aDepartedModuleUnderTheSameIdIsARenameNotACollision(@TempDir Path root) throws IOException {
            Files.createDirectories(root.resolve("a_b"));
            saved(root, "a_b", "a/b", Set.of());

            assertNull(SidecarDirectory.collidingModulePath(root, "a_b", "a_b"));
        }

        @Test
        void aRootSidecarCollidesWithNothing(@TempDir Path root) throws IOException {
            Files.createDirectories(root.resolve("core"));
            saved(root, "core", "", Set.of());
            saved(root, "legacy", "_root_", Set.of());

            assertNull(SidecarDirectory.collidingModulePath(root, "core", "core"));
            assertNull(SidecarDirectory.collidingModulePath(root, "legacy", "core"));
        }

        @Test
        void anUnloadableSidecarCollidesWithNothing(@TempDir Path root) throws IOException {
            Files.createDirectories(root.resolve("other"));
            raw(root, "core", "# version=99\nmoduleId=core\nmodulePath=other\nregionId=core\n# end\n");

            assertNull(SidecarDirectory.collidingModulePath(root, "core", "core"),
                "a file this processor cannot read says nothing about who owns the id");
        }
    }

    @Nested
    @DisplayName("Modules that predate an opt-in")
    class PredatingOptIn {

        private static final long OPTED_IN_AT = 1_000_000_000_000L;

        @Test
        void aModuleWithBodiesButNoneForTheServiceWrittenBeforeTheOptInIsBehind(@TempDir Path root)
                throws IOException {
            ModuleSidecar mike = withBody(root, "mike", "cursor", OPTED_IN_AT - 1);
            ModuleSidecar zulu = withBody(root, "zulu", "cursor", OPTED_IN_AT - 1);
            ModuleSidecar alpha = withBody(root, "alpha", "cursor", OPTED_IN_AT - 5_000);

            // Neither the input order nor its reverse: only a sort gives alpha, mike, zulu.
            assertEquals(List.of("alpha", "mike", "zulu"),
                SidecarDirectory.modulesPredatingOptIn(root, "claude", OPTED_IN_AT, List.of(mike, zulu, alpha)),
                "sorted by region id, whatever order the sidecars came in");
        }

        @Test
        void aModuleWrittenAtOrAfterTheOptInIsNotBehind(@TempDir Path root) throws IOException {
            ModuleSidecar same = withBody(root, "same", "cursor", OPTED_IN_AT);
            ModuleSidecar later = withBody(root, "later", "cursor", OPTED_IN_AT + 1);

            assertEquals(List.of(),
                SidecarDirectory.modulesPredatingOptIn(root, "claude", OPTED_IN_AT, List.of(same, later)));
        }

        @Test
        void aModuleThatRendersTheServiceIsNotBehind(@TempDir Path root) throws IOException {
            ModuleSidecar current = withBody(root, "current", "claude", OPTED_IN_AT - 1);

            assertEquals(List.of(),
                SidecarDirectory.modulesPredatingOptIn(root, "claude", OPTED_IN_AT, List.of(current)));
        }

        @Test
        void aModuleWithNoBodiesAtAllIsNotBehind(@TempDir Path root) throws IOException {
            ModuleSidecar empty = new ModuleSidecar("empty", "empty");
            empty.save(root);
            Files.setLastModifiedTime(root.resolve(ModuleSidecar.SIDECAR_PREFIX + "empty"),
                FileTime.fromMillis(OPTED_IN_AT - 1));

            assertEquals(List.of(),
                SidecarDirectory.modulesPredatingOptIn(root, "claude", OPTED_IN_AT, List.of(empty)),
                "it renders nothing anywhere, so its absence from one file is not a lag");
        }

        @Test
        void aSidecarWithNoFileCannotBeDatedAndIsNotBehind(@TempDir Path root) {
            ModuleSidecar unsaved = new ModuleSidecar("unsaved", "unsaved");
            unsaved.putBody("cursor", "rules");

            assertEquals(List.of(),
                SidecarDirectory.modulesPredatingOptIn(root, "claude", OPTED_IN_AT, List.of(unsaved)));
        }

        @Test
        void theRegionIsNamedNotTheModuleId(@TempDir Path root) throws IOException {
            ModuleSidecar test = new ModuleSidecar("core__test", "core", "core");
            test.putBody("cursor", "rules");
            test.save(root);
            Files.setLastModifiedTime(root.resolve(ModuleSidecar.SIDECAR_PREFIX + "core__test"),
                FileTime.fromMillis(OPTED_IN_AT - 1));

            assertEquals(List.of("core"),
                SidecarDirectory.modulesPredatingOptIn(root, "claude", OPTED_IN_AT, List.of(test)));
        }

        private ModuleSidecar withBody(Path root, String id, String service, long writtenAt) throws IOException {
            ModuleSidecar sidecar = new ModuleSidecar(id, id);
            sidecar.putBody(service, "rules for " + id);
            sidecar.save(root);
            Files.setLastModifiedTime(root.resolve(ModuleSidecar.SIDECAR_PREFIX + id), FileTime.fromMillis(writtenAt));
            return sidecar;
        }
    }

    /** Saves a real sidecar through the format's own writer. */
    private static void saved(Path root, String moduleId, String modulePath, Set<String> stems) throws IOException {
        ModuleSidecar sidecar = new ModuleSidecar(moduleId, modulePath);
        sidecar.setGranularStems(stems);
        sidecar.save(root);
    }

    /** Writes {@code content} as the sidecar file for {@code suffix}, byte for byte. */
    private static Path raw(Path root, String suffix, String content) throws IOException {
        Path file = root.resolve(ModuleSidecar.SIDECAR_PREFIX + suffix);
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file;
    }

    private static String base64(String value) {
        return java.util.Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }
}
