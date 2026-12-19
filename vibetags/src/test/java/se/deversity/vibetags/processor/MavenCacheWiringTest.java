package se.deversity.vibetags.processor;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The CI jobs that resolve from Maven Central restore their local repository through one shared
 * action (#1041), and a cache hit holds what the job that gets it needs.
 *
 * <p>{@code setup-java}'s {@code cache: maven} has no fallback, so every pom change started about
 * thirty jobs with an empty repository and Central answered some of them 429. The shared action
 * fixed the fallback and kept one key for every job. A hit on the exact key is never saved again, so
 * the first job to finish decided what all of them got: the Jazzer job, which never reaches
 * {@code process-test-classes}, left {@code async-test-agent} out, and every other job fetched it
 * from Central after a "cache hit". 16 of the 25 job failures between 2026-12-03 and 2026-12-18 were
 * that one artifact.
 */
@DisplayName("CI restores the Maven repository through the shared cache action")
class MavenCacheWiringTest {

    /** {@code vibetags/} is the surefire working directory; its parent is the repo root. */
    private static final Path REPO_ROOT = Paths.get("").toAbsolutePath().getParent();
    private static final String ACTION = ".github/actions/maven-cache/action.yml";
    private static final String USES = "$/.github/actions/maven-cache";
    private static final String BUILD = ".github/workflows/build.yml";
    private static final String FUZZ = ".github/workflows/fuzz.yml";
    private static final String CODEQL = ".github/workflows/codeql.yml";
    /** The workflows that run on every pull request and resolve from Central. */
    private static final List<String> WORKFLOWS = List.of(BUILD, FUZZ, CODEQL);
    private static final String ONE_LEG = "${{ matrix.java == '21' }}";

    @Test
    @DisplayName("the key names the job's scope, and the fallback starts with the job's own scope")
    void theKeyIsScopedToTheJob() throws IOException {
        for (Map<String, Object> step : cacheSteps()) {
            Map<String, Object> with = map(step.get("with"));
            String key = String.valueOf(with.get("key"));
            assertEquals("maven-${{ runner.os }}-${{ inputs.scope }}.${{ hashFiles('**/pom.xml', '**/*.gradle', "
                    + "'**/*.gradle.kts', '**/gradle-wrapper.properties', inputs.key-file, '!**/target/**') }}", key,
                "one key for every job lets the first to finish decide what all of them restore, and a file that "
                    + "changes what a job resolves but not its key leaves an exact hit short of artifacts");
            assertEquals(List.of("maven-${{ runner.os }}-${{ inputs.scope }}.",
                    "maven-${{ runner.os }}-build-maven.", "maven-${{ runner.os }}-"),
                String.valueOf(with.get("restore-keys")).lines().toList(),
                "without restore-keys a pom change starts every job cold against Central again (#1041)");
        }
    }

    @Test
    @DisplayName("the action deletes this repository's own artifacts after every restore")
    void theActionDropsOurOwnArtifacts() throws IOException {
        List<Map<String, Object>> steps = steps(load(ACTION).get("runs"));
        Map<String, Object> last = steps.get(steps.size() - 1);
        assertEquals("rm -rf ~/.m2/repository/se/deversity/vibetags", last.get("run"),
            "a restored older build of our own artifacts lets a job pass on a module it forgot to install. A ! path "
                + "does not prevent it: the cache archives ~/.m2/repository whole (actions/toolkit#713)");
        assertFalse(last.containsKey("if"), "both the saving and the restoring step restore them");
    }

    @Test
    @DisplayName("a job that resolves a version no build file names keys its cache on the file that does")
    void versionsOutsideTheBuildFilesAreKeyed() throws IOException {
        Map<String, String> keyFiles = new LinkedHashMap<>();
        for (String workflow : WORKFLOWS) {
            for (Map.Entry<String, Object> job : map(load(workflow).get("jobs")).entrySet()) {
                for (Map<String, Object> step : steps(job.getValue())) {
                    if (USES.equals(step.get("uses")) && map(step.get("with")).containsKey("key-file")) {
                        keyFiles.put(job.getKey(), String.valueOf(map(step.get("with")).get("key-file")));
                    }
                }
            }
        }
        assertEquals(Map.of("corpus", "corpus/repos.tsv", "diagrams", "tools/generate-architecture-diagrams.sh",
                "jazzer-smoke", FUZZ), keyFiles,
            "bumping a version the key does not see leaves the job fetching it after every exact hit");
        for (String keyFile : keyFiles.values()) {
            assertTrue(Files.isRegularFile(REPO_ROOT.resolve(keyFile)), keyFile + " is missing, so it hashes to nothing");
        }
    }

    @Test
    @DisplayName("a caller that says nothing saves, and adds nothing to the key")
    void theDefaultsSaveAndAddNoKeyFile() throws IOException {
        Map<String, Object> inputs = map(load(ACTION).get("inputs"));
        assertEquals("true", map(inputs.get("save")).get("default"), "most callers rely on it, and none would save");
        assertEquals("**/pom.xml", map(inputs.get("key-file")).get("default"), "a pattern the key already has");
    }

    @Test
    @DisplayName("a caller's extra paths are part of the entry")
    void extraPathsAreCached() throws IOException {
        for (Map<String, Object> step : cacheSteps()) {
            assertTrue(String.valueOf(map(step.get("with")).get("path")).lines()
                .anyMatch("${{ inputs.extra-path }}"::equals), "the Gradle job passes ~/.gradle's directories this way");
        }
    }

    @Test
    @DisplayName("only a run on main saves; every other run restores")
    void onlyMainSaves() throws IOException {
        List<Map<String, Object>> steps = cacheSteps();
        assertEquals(2, steps.size(), "one step that saves, one that only restores");
        String saves = "inputs.save == 'true' && github.ref == 'refs/heads/main'";
        assertTrue(String.valueOf(steps.get(0).get("uses")).startsWith("actions/cache@"), "the saving step");
        assertEquals(saves, steps.get(0).get("if"),
            "a pull request's cache is readable by that pull request only, and ten scopes of them evict main's");
        assertTrue(String.valueOf(steps.get(1).get("uses")).startsWith("actions/cache/restore@"), "the restoring step");
        assertEquals("!(" + saves + ")", steps.get(1).get("if"), "every run takes exactly one of the two steps");
        assertEquals(steps.get(0).get("with"), steps.get(1).get("with"),
            "a cache is found by its key and its path list, so the two steps must not differ in either");
    }

    @Test
    @DisplayName("no two jobs that save share a scope, and a matrix saves from its JDK 21 leg only")
    void everySavingJobHasItsOwnScope() throws IOException {
        Map<String, String> scopeOwners = new LinkedHashMap<>();
        List<String> borrowed = new ArrayList<>();
        int uses = 0;
        for (String workflow : WORKFLOWS) {
            for (Map.Entry<String, Object> job : map(load(workflow).get("jobs")).entrySet()) {
                String before = "";
                for (Map<String, Object> step : steps(job.getValue())) {
                    String previousUses = before;
                    before = String.valueOf(step.get("uses"));
                    if (!USES.equals(step.get("uses"))) {
                        continue;
                    }
                    uses++;
                    assertTrue(previousUses.startsWith("actions/setup-java@"), job.getKey()
                        + ": the action deletes our own artifacts, so it runs right after setup-java, before any install");
                    Map<String, Object> with = map(step.get("with"));
                    String scope = String.valueOf(with.get("scope"));
                    if ("false".equals(String.valueOf(with.get("save")))) {
                        borrowed.add(scope);
                        continue;
                    }
                    assertEquals(job.getKey(), scope, workflow + " " + job.getKey() + " saves under its own name");
                    String previous = scopeOwners.put(scope, job.getKey());
                    assertEquals(null, previous, "two jobs save under scope " + scope);
                    if (String.valueOf(map(job.getValue()).get("name")).contains("matrix.java")) {
                        Object legs = map(map(map(job.getValue()).get("strategy")).get("matrix")).get("java");
                        assertTrue(legs instanceof List<?> l && l.contains("21"),
                            job.getKey() + " has no JDK 21 leg, so none of its legs saves: " + legs);
                        assertEquals(ONE_LEG, with.get("save"),
                            job.getKey() + ": the JDK 21 leg runs every step the others run and more, so it must be the one that saves");
                    }
                }
            }
        }
        assertTrue(scopeOwners.keySet().containsAll(borrowed),
            "a job with save: 'false' restores a scope that no job saves: " + borrowed);
        assertEquals(12, uses, "the jobs that resolve from Central: build.yml's ten, fuzz.yml's one and codeql.yml's one");
    }

    @Test
    @DisplayName("no job in build.yml, fuzz.yml or codeql.yml uses setup-java's own cache")
    void noJobUsesSetupJavasCache() throws IOException {
        for (String workflow : WORKFLOWS) {
            for (Map.Entry<String, Object> job : map(load(workflow).get("jobs")).entrySet()) {
                for (Map<String, Object> step : steps(job.getValue())) {
                    assertFalse(String.valueOf(step.get("uses")).startsWith("actions/setup-java@")
                            && map(step.get("with")).containsKey("cache"),
                        job.getKey() + " uses setup-java's cache: maven has no restore-keys (#1041), and gradle hashes the "
                            + "Gradle files only, while the versions are in vibetags-parent/pom.xml");
                }
            }
        }
    }

    @Test
    @DisplayName("the Gradle job keeps both repositories in one entry")
    void theGradleJobCachesBothRepositoriesTogether() throws IOException {
        Map<String, Object> job = map(map(load(BUILD).get("jobs")).get("build-gradle"));
        Map<String, Object> cache = steps(job).stream().filter(s -> USES.equals(s.get("uses"))).findFirst().orElseThrow();
        assertEquals(List.of("~/.gradle/caches/modules-2", "~/.gradle/wrapper"),
            String.valueOf(map(cache.get("with")).get("extra-path")).lines().toList(),
            "the builds resolve through mavenLocal(), so each repository holds only what the other lacked when it was "
                + "filled; cached apart, one can be restored without the other");
    }

    @Test
    @DisplayName("the pinned Maven of the bundle check is downloaded into the cached repository")
    void thePinnedMavenIsCached() throws IOException {
        Map<String, Object> job = map(map(load(BUILD).get("jobs")).get("central-bundle"));
        String run = steps(job).stream().filter(s -> "Install the pinned Maven".equals(s.get("name")))
            .map(s -> String.valueOf(s.get("run"))).findFirst().orElseThrow();
        assertTrue(run.contains("$HOME/.m2/repository/org/apache/maven/apache-maven/${MAVEN_VERSION}"),
            "fetched to a temporary directory, it was downloaded from Central on every run and answered 429");
        assertTrue(run.contains("sha512sum --check --strict"), "a restored archive is checked like a downloaded one");
    }

    private static List<Map<String, Object>> cacheSteps() throws IOException {
        return steps(load(ACTION).get("runs")).stream()
            .filter(step -> String.valueOf(step.get("uses")).startsWith("actions/cache")).toList();
    }

    private static List<Map<String, Object>> steps(Object parent) {
        List<Map<String, Object>> steps = new ArrayList<>();
        if (map(parent).get("steps") instanceof List<?> list) {
            list.forEach(step -> steps.add(map(step)));
        }
        return steps;
    }

    /** The mapping at a YAML node, or an empty one where the node is absent. */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object node) {
        return node instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
    }

    private static Map<String, Object> load(String relative) throws IOException {
        return map(new Yaml().load(read(relative)));
    }

    private static String read(String relative) throws IOException {
        Path file = REPO_ROOT.resolve(relative);
        assertTrue(Files.isRegularFile(file), relative + " is missing");
        return Files.readString(file, StandardCharsets.UTF_8);
    }
}
