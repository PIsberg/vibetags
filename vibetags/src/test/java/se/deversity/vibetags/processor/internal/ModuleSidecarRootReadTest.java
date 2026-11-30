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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * What one read of every sidecar under a root leaves out of the merge, and which of those files it
 * deletes: {@code readAll} prunes, {@code peekAll} and {@code peekAllAfterSaving} only leave out.
 *
 * <p>Through the public reads, on real files, so the cases hold whichever class does the reading.
 * The rules that decide between two regions ({@link SupersededRegions}) and the misread source-set
 * rule have suites of their own; pinned here is what the read itself contributes: the verdict per
 * file, the prune-or-keep split per verdict, the result order, how a region's source sets are
 * joined before the superseded rule sees them, and where and with what time
 * {@code peekAllAfterSaving} puts the sidecar it stands in for.
 */
@DisplayName("One read of every sidecar under a root")
class ModuleSidecarRootReadTest {

    private static final long LONG_AGO = 1_000_000_000_000L;

    @Nested
    @DisplayName("Per-file verdicts")
    class Verdicts {

        @Test
        void liveSidecarsComeBackInFilenameOrder(@TempDir Path root) throws IOException {
            for (String id : List.of("zulu", "alpha", "mike")) {
                Files.createDirectories(root.resolve(id));
                new ModuleSidecar(id, id).save(root);
            }

            assertEquals(List.of("alpha", "mike", "zulu"), ids(ModuleSidecar.readAll(root, null)));
            assertEquals(List.of("alpha", "mike", "zulu"), ids(ModuleSidecar.peekAll(root, null)));
        }

        @Test
        void theRootModuleIsReadUnderEitherSpelling(@TempDir Path root) throws IOException {
            new ModuleSidecar("_root_", "").save(root);
            new ModuleSidecar("legacy", "_root_").save(root);

            assertEquals(List.of("_root_", "legacy"), ids(ModuleSidecar.readAll(root, null)));
        }

        @Test
        void aDepartedModuleIsPrunedByReadAllAndOnlyLeftOutByPeekAll(@TempDir Path root) throws IOException {
            new ModuleSidecar("gone", "gone").save(root);
            Path file = sidecarFile(root, "gone");

            assertEquals(List.of(), ids(ModuleSidecar.peekAll(root, null)));
            assertTrue(Files.exists(file), "peekAll deletes nothing");
            assertEquals(List.of(), ids(ModuleSidecar.readAll(root, null)));
            assertFalse(Files.exists(file), "readAll prunes a departed module's sidecar");
        }

        @Test
        void aPathThisFilesystemCannotSpellIsPrunedLikeADepartedOne(@TempDir Path root) throws IOException {
            Path file = raw(root, "api_v2", "# version=3\nmoduleId=api_v2\nmodulePath=api" + (char) 0
                + "v2\nregionId=api_v2\n# end\n");

            assertEquals(List.of(), ids(ModuleSidecar.peekAll(root, null)));
            assertTrue(Files.exists(file));
            assertEquals(List.of(), ids(ModuleSidecar.readAll(root, null)));
            assertFalse(Files.exists(file));
        }

        @Test
        void aMalformedOrStaleFormatFileIsPrunedByReadAllOnly(@TempDir Path root) throws IOException {
            Path noHeader = raw(root, "noise", "not a sidecar\n");
            Path stale = raw(root, "old", "# version=1\nmoduleId=old\nmodulePath=\nregionId=old\n");

            assertEquals(List.of(), ids(ModuleSidecar.peekAll(root, null)));
            assertTrue(Files.exists(noHeader) && Files.exists(stale), "peekAll deletes nothing");
            assertEquals(List.of(), ids(ModuleSidecar.readAll(root, null)));
            assertFalse(Files.exists(noHeader), "a file with no version header is no sidecar");
            assertFalse(Files.exists(stale), "a format older than the oldest readable one is stale");
        }

        @Test
        void anUnreadableFileIsLeftOutAndNeverDeleted(@TempDir Path root) throws IOException {
            Path file = sidecarFile(root, "binary");
            Files.write(file, new byte[] {(byte) 0xFF, (byte) 0xFE, 'x', '\n'});

            assertEquals(List.of(), ids(ModuleSidecar.readAll(root, null)));
            assertTrue(Files.exists(file), "a file that could not be read is no evidence against it");
        }

        @Test
        void aNewerProcessorsFileIsLeftOutAndNeverDeleted(@TempDir Path root) throws IOException {
            Files.createDirectories(root.resolve("next"));
            Path file = raw(root, "next", "# version=99\nmoduleId=next\nmodulePath=next\nregionId=next\n# end\n");

            assertEquals(List.of(), ids(ModuleSidecar.readAll(root, null)));
            assertTrue(Files.exists(file), "a sibling's valid sidecar from a newer processor is kept");
        }

        @Test
        void aRootThatIsNotADirectoryReadsAsNoSidecars(@TempDir Path parent) {
            assertEquals(List.of(), ModuleSidecar.readAll(parent.resolve("absent"), null));
            assertEquals(List.of(), ModuleSidecar.peekAll(parent.resolve("absent"), null));
        }
    }

    @Nested
    @DisplayName("Superseded regions as the read hands them over")
    class Superseded {

        @Test
        void aRegionsSourceSetsAreJoinedBeforeTheRuleSeesThem(@TempDir Path root) throws IOException {
            // The root claims a and b. Neither of core's two source sets covers that alone; together
            // they claim a, b and c, a strict superset, which retires the root region.
            Files.createDirectories(root.resolve("core"));
            withElements(root, new ModuleSidecar("_root_", ""), Set.of("a", "b"));
            withElements(root, new ModuleSidecar("core", "core", "core"), Set.of("a"));
            withElements(root, new ModuleSidecar("core__test", "core", "core"), Set.of("b", "c"));

            assertEquals(List.of("core", "core__test"), ids(ModuleSidecar.peekAll(root, null)));
            assertTrue(Files.exists(sidecarFile(root, "_root_")), "peekAll leaves it out but keeps it");
            assertEquals(List.of("core", "core__test"), ids(ModuleSidecar.readAll(root, null)));
            assertFalse(Files.exists(sidecarFile(root, "_root_")), "readAll retires it");
        }

        @Test
        void aRegionIsAsFreshAsItsFreshestSourceSet(@TempDir Path root) throws IOException {
            // The root and core claim the same elements, so freshness decides which is the leftover.
            // core's main sidecar is older than the root's and its test sidecar newer: joined, core
            // is the fresher region and the root goes; judged file by file, the root would win.
            Files.createDirectories(root.resolve("core"));
            withElements(root, new ModuleSidecar("_root_", ""), Set.of("a", "t"));
            withElements(root, new ModuleSidecar("core", "core", "core"), Set.of("a"));
            withElements(root, new ModuleSidecar("core__test", "core", "core"), Set.of("t"));
            Files.setLastModifiedTime(sidecarFile(root, "core"), FileTime.fromMillis(LONG_AGO));
            Files.setLastModifiedTime(sidecarFile(root, "_root_"), FileTime.fromMillis(LONG_AGO + 2_000));
            Files.setLastModifiedTime(sidecarFile(root, "core__test"), FileTime.fromMillis(LONG_AGO + 4_000));

            assertEquals(List.of("core", "core__test"), ids(ModuleSidecar.peekAll(root, null)));
        }

        @Test
        void theLegacyRootSpellingIsAnAncestorToo(@TempDir Path root) throws IOException {
            Files.createDirectories(root.resolve("core"));
            withElements(root, new ModuleSidecar("legacy", "_root_"), Set.of("a"));
            withElements(root, new ModuleSidecar("core", "core"), Set.of("a", "b"));

            assertEquals(List.of("core"), ids(ModuleSidecar.peekAll(root, null)),
                "_root_ is the root, so core is nested under it and covers it strictly");
        }

        @Test
        void aRegionWithElementsOfItsOwnStays(@TempDir Path root) throws IOException {
            Files.createDirectories(root.resolve("core"));
            withElements(root, new ModuleSidecar("_root_", ""), Set.of("a", "own"));
            withElements(root, new ModuleSidecar("core", "core"), Set.of("a", "b"));

            assertEquals(List.of("_root_", "core"), ids(ModuleSidecar.peekAll(root, null)));
        }
    }

    @Nested
    @DisplayName("Misread source sets")
    class Misread {

        @Test
        void aSourceSetNamedFromAPackageSegmentIsRetiredByItsFresherSibling(@TempDir Path root)
                throws IOException {
            Files.createDirectories(root.resolve("shared"));
            misreadPair(root, LONG_AGO, LONG_AGO + 1_000);

            assertEquals(List.of("shared"), ids(ModuleSidecar.peekAll(root, null)));
            assertTrue(Files.exists(sidecarFile(root, "shared__com")));
            assertEquals(List.of("shared"), ids(ModuleSidecar.readAll(root, null)));
            assertFalse(Files.exists(sidecarFile(root, "shared__com")), "readAll deletes it");
        }

        @Test
        void anOlderSiblingRetiresNothing(@TempDir Path root) throws IOException {
            Files.createDirectories(root.resolve("shared"));
            misreadPair(root, LONG_AGO + 1_000, LONG_AGO);

            assertEquals(List.of("shared", "shared__com"), ids(ModuleSidecar.readAll(root, null)));
        }
    }

    @Nested
    @DisplayName("Reading as generation would right after a save")
    class AfterSaving {

        @Test
        void theSavedSidecarTakesTheOnDiskOnesPlace(@TempDir Path root) throws IOException {
            Files.createDirectories(root.resolve("core"));
            ModuleSidecar onDisk = new ModuleSidecar("core", "core");
            onDisk.putBody("claude", "old");
            onDisk.save(root);
            ModuleSidecar saved = new ModuleSidecar("core", "core");
            saved.putBody("claude", "new");

            List<ModuleSidecar> read = ModuleSidecar.peekAllAfterSaving(root, saved, null);

            assertEquals(1, read.size());
            assertSame(saved, read.get(0), "the sidecar the save would write, not the file");
            assertEquals("old", ModuleSidecar.loadFor(root, "core").getBodies().get("claude"),
                "and the file on disk is not written");
        }

        @Test
        void aSidecarNotYetOnDiskGoesInFilenameOrder(@TempDir Path root) throws IOException {
            for (String id : List.of("alpha", "zulu")) {
                Files.createDirectories(root.resolve(id));
                new ModuleSidecar(id, id).save(root);
            }
            Files.createDirectories(root.resolve("mike"));
            ModuleSidecar saved = new ModuleSidecar("mike", "mike");

            assertEquals(List.of("alpha", "mike", "zulu"), ids(ModuleSidecar.peekAllAfterSaving(root, saved, null)));
            assertFalse(Files.exists(sidecarFile(root, "mike")), "nothing is written");
        }

        @Test
        void aChangedSaveIsAsFreshAsNowAndRetiresWhatItWouldRetire(@TempDir Path root) throws IOException {
            Files.createDirectories(root.resolve("shared"));
            // On disk the sibling is the older file, so the misread sidecar survives a plain read.
            misreadPair(root, LONG_AGO + 1_000, LONG_AGO);
            assertEquals(List.of("shared", "shared__com"), ids(ModuleSidecar.peekAll(root, null)));

            ModuleSidecar resaved = sibling();
            resaved.putBody("claude", "changed");

            assertEquals(List.of("shared"), ids(ModuleSidecar.peekAllAfterSaving(root, resaved, null)),
                "a save that changes the file stamps it now, which is no earlier than the candidate");
            assertTrue(Files.exists(sidecarFile(root, "shared__com")), "and nothing is deleted");
        }

        @Test
        void anUnchangedSaveKeepsTheFilesTime(@TempDir Path root) throws IOException {
            Files.createDirectories(root.resolve("shared"));
            misreadPair(root, LONG_AGO + 1_000, LONG_AGO);

            assertEquals(List.of("shared", "shared__com"), ids(ModuleSidecar.peekAllAfterSaving(root, sibling(), null)),
                "identical content is not rewritten (#556), so the sibling stays the older file");
        }

        @Test
        void aDepartedModuleIsLeftOutButNotDeleted(@TempDir Path root) throws IOException {
            new ModuleSidecar("gone", "gone").save(root);
            Files.createDirectories(root.resolve("core"));

            assertEquals(List.of("core"), ids(ModuleSidecar.peekAllAfterSaving(root, new ModuleSidecar("core", "core"), null)));
            assertTrue(Files.exists(sidecarFile(root, "gone")));
        }
    }

    /**
     * {@code shared__com}: the test-like sidecar a flat {@code src/} root was once misread into
     * (#1068), recording no roots of its own; {@code shared}: its main sibling on that flat root.
     */
    private static void misreadPair(Path root, long candidateAt, long siblingAt) throws IOException {
        ModuleSidecar candidate = new ModuleSidecar("shared__com", "shared", "shared");
        candidate.setElementIds(Set.of("com.example.A"));
        candidate.save(root);
        Files.setLastModifiedTime(sidecarFile(root, "shared__com"), FileTime.fromMillis(candidateAt));
        sibling().save(root);
        Files.setLastModifiedTime(sidecarFile(root, "shared"), FileTime.fromMillis(siblingAt));
    }

    private static ModuleSidecar sibling() {
        ModuleSidecar sibling = new ModuleSidecar("shared", "shared", "shared");
        sibling.setElementIds(Set.of("com.example.A"));
        sibling.setSourceRoots(List.of("shared/src"));
        return sibling;
    }

    private static void withElements(Path root, ModuleSidecar sidecar, Set<String> elements) throws IOException {
        sidecar.setElementIds(elements);
        sidecar.save(root);
    }

    private static List<String> ids(List<ModuleSidecar> sidecars) {
        return sidecars.stream().map(ModuleSidecar::getModuleId).toList();
    }

    private static Path sidecarFile(Path root, String moduleId) {
        return root.resolve(ModuleSidecar.SIDECAR_PREFIX + moduleId);
    }

    private static Path raw(Path root, String moduleId, String content) throws IOException {
        Path file = sidecarFile(root, moduleId);
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file;
    }
}
