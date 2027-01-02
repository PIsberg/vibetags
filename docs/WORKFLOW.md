# GitHub Actions Workflows

This document describes what happens during CI builds in `.github/workflows/`. Fourteen workflows: eight run on push, pull request, schedule, or release; mutation testing runs only when someone asks for it; the weekly perf ring runs on its own schedule; the demo recording runs when the code it demonstrates changes; the Copilot review lane requests an advisory reviewer on every PR and skips loudly when Copilot has no quota; the Inquisitor runs only when someone asks for it (`workflow_dispatch`), and the two Anthropic-backed workflows (Inquisitor, Instruction Evals) skip themselves, loudly, when neither the `ANTHROPIC_API_KEY` nor the `CLAUDE_CODE_OAUTH_TOKEN` secret is set.

## Overview

| Workflow | File | Trigger |
|---|---|---|
| Build and Test | `build.yml` | Push to `main`/`master`; every pull request, whichever branch it targets |
| CodeQL | `codeql.yml` | Push/PR to `main`, weekly cron (Mondays 00:00 UTC) |
| Dependency Review | `dependency-review.yml` | Pull requests |
| Scorecard | `scorecards.yml` | Push to `main`, branch-protection-rule, weekly cron (Tuesdays 07:20 UTC) |
| Publish to Maven Central | `publish.yml` | GitHub Release `created`; manual (`workflow_dispatch`) to resume a release |
| Fuzz Smoke (Jazzer) | `fuzz.yml` | Push/PR to `main` |
| Mutation Testing (PIT) | `mutation.yml` | Manual only (`workflow_dispatch`) |
| Demo GIF | `demo.yml` | Push to `main` touching the processor or the demo, manual |
| Gradle Wrapper Validation | `gradle-wrapper-validation.yml` | Push to `main`; PRs touching a wrapper |
| Inquisitor (adversarial AI review) | `inquisitor.yml` | Manual only (`workflow_dispatch`, with a base branch); needs `ANTHROPIC_API_KEY` or `CLAUDE_CODE_OAUTH_TOKEN` |
| Instruction Evals | `instruction-evals.yml` | PRs carrying the `run-instruction-evals` label, manual |
| Copilot Review | `copilot-review.yml` | PR opened/reopened/ready-for-review |
| Nightly Perf Ring | `nightly-perf.yml` | Weekly cron (Mondays 03:17 UTC), manual |
| Pin Report | `pin-report.yml` | Weekly cron (Mondays 05:41 UTC), manual |
| Actions Lockfile | `actions-lock.yml` | Push to `main`; every pull request |

All jobs run on `ubuntu-latest` and start with the StepSecurity `harden-runner` action in `audit` mode, which records every outbound network call. The default token permission for every workflow except Scorecard is `contents: read`; Scorecard declares `read-all`, as its action requires. Jobs that need more (e.g. CodeQL writes `security-events`, publish writes `contents` to attach release assets, the pin report writes `issues`) escalate explicitly.

All third-party actions are pinned by full commit SHA with the version as a trailing comment — required by the OpenSSF Scorecard `Pinned-Dependencies` check. `.github/workflows/actions.lock` records where each of those commits comes from; see [14. Actions Lockfile](#14-actions-lockfile-actions-lockyml).

---

## 1. Build and Test (`build.yml`)

The main CI workflow. Jobs run in parallel except `load-tests`, which waits on `build-maven`.

''It runs once per change, not twice.'' The `push` trigger is `main` and `master` only; every
branch is tested through the `pull_request` trigger, which is deliberately unfiltered so a
stacked PR - one targeting the branch it was built on - is tested too. Until #573 the push
trigger also listed the branch prefixes, so a branch with an open PR ran the whole matrix
twice, identically except `Locked Files Guard`, which skips on a push because it needs a PR
base to diff against. The cost of the narrowing, stated plainly: a branch pushed with no PR
open runs nothing.

''A superseded run is cancelled.'' Every workflow except `publish.yml` and `dependency-review.yml`
now declares a `concurrency` group keyed on the ref, cancelling in progress everywhere except
`main` and `master` - a run there is the record of that branch's health and must finish.
`inquisitor.yml` and `instruction-evals.yml` key theirs on the ref (Inquisitor) or the pull request
number (Instruction Evals) and always cancel, which is the same thing for workflows that never run
on a push.
`publish.yml` is excluded on purpose: cancelling a release mid-flight is worse than queueing
behind it.

### Job: `build-maven`

Matrix over **JDK 21, 25, 26, 27** (Temurin distribution, Maven dependency cache). JDK 21 is the minimum supported version; the rest are forward-compatibility checks. Steps, in `build.yml` order:

1. **Harden runner** — egress audit.
2. **Checkout** — `fetch-depth: 2`, so on a pull request the merge commit's first parent (the base branch) is there for the quality gate in step 27.
3. **Set up JDK** — installs Temurin; the next step restores `~/.m2/repository` through the shared `.github/actions/maven-cache` action (see [Known flake](#known-flake-an-artifact-central-has-is-reported-missing)).
4. **Install VibeTags Annotations** — `cd vibetags-annotations && mvn install -B`. Installs the zero-dependency annotations jar into the local Maven repo first, because `vibetags/pom.xml` declares it as a regular `<dependency>`. Runs the same static-analysis stack as the library (Checkstyle, PMD, CPD, SpotBugs with Find Security Bugs, Error Prone with NullAway) under the same JDK-21-only split for the source and bytecode tools.
5. **Build VibeTags Library** — `cd vibetags && mvn clean install -B`. Compiles the annotation processor, runs the fast test tier, and installs the artifact into the local Maven repo so the examples can resolve it. PMD, SpotBugs (with the Find Security Bugs detectors attached) and CPD are JDK-independent, so they run only on the JDK 21 leg (`-Dpmd.skip=true -Dcpd.skip=true -Dspotbugs.skip=true` is passed on the other JDKs; PMD and CPD have separate skip properties, and `BuildToolchainParityTest` fails a workflow that passes one no plugin reads) to avoid repeating identical analysis on every leg. Error Prone still runs on every JDK because it is a compiler plugin and is JDK-sensitive, and it
carries NullAway with it — nullability is checked at `ERROR` on every matrix JDK, so a
`@Nullable` that stops being honoured fails the build rather than producing a warning nobody reads.
6. **Install VibeTags BOM** — `cd vibetags-bom && mvn install -B`. Installs `se.deversity.vibetags:vibetags-bom` (pom-only) into the local Maven repo. Required because `examples/basic/pom.xml` imports the BOM via `<dependencyManagement>` to resolve `vibetags-annotations` and `vibetags-processor` versions, and the BOM has to be resolvable before step 14 runs.
7. **Build VibeTags CLI** — `cd vibetags-cli && mvn clean install -B`. Runs after the processor install because the CLI consumes `vibetags-processor` as a library (`ServiceRegistry`, marker constants); its `InitCommandTest`/`DoctorCommandTest` are the gate on `init`/`doctor` behaviour. The `cross-platform` job repeats this build, which is the only place the CLI's filesystem behaviour runs on Windows and macOS path separators.
8. **Build VibeTags KSP Front End** — `cd vibetags-ksp && mvn clean install -B` (analysis on JDK 21 only, as for the library). Runs after the processor install because it drives `AIGuardrailProcessor` as a library. Its tests run real KSP2 in-process, including `StubParityTest`, which fails on any element path or generated byte that differs from a recorded kapt build.
9. **Run vibetags doctor Against The Groovy Example** (JDK 21 only) — runs the freshly built CLI's `doctor --dir examples/groovy` and asserts it exits **1** and names `InventoryService.groovy` and `field 'contactEmail'`. `doctor` is the only thing that reports the groovyc field drop that `examples/groovy/` gates, and until #533 that detection was exercised by the CLI's own unit tests alone, never against a real checkout. It runs from the module's classpath rather than `java -jar`: the published jar declares a `Main-Class` but carries no dependencies (#557), so this is the shape jbang resolves for a consumer. An exit 0 fails the step — it would mean `doctor` stopped seeing the drop.
10. **Run vibetags doctor Against The Kotlin Example** (JDK 21 only). The same shape as step 9, reusing its classpath file, against `examples/kotlin`. Asserts exit **1**, `kotlin sources:`, `AccountLedger.kt:26 @AILocked on fun balanceFor` and the `@JvmName("balanceFor")` remedy, and fails if the output names `fun settle` or `fun reconcile`: `balanceFor` takes a value class, so kapt drops its guardrail, while `settle` (takes `kotlin.Result`, not mangled) and `reconcile` (internal) keep theirs, so a finding for either is a false positive. Until #693 the value-class check (#688) ran only in `DoctorCommandTest`. The negative checks use `if grep ...; then exit 1; fi`, because a bare `! grep` does not fail a step under `bash -e` (#689).
11. **Run vibetags init --list Against The Basic Example** (JDK 21 only) — asserts the opt-in platform keys are printed and that `git status` for `examples/basic/` is still clean afterwards. `--list` prints; it must create nothing.
12. **Verify VibeTags' Own Guardrails Are Current (self-check)** — `bash tools/self-check.sh`, then a check
that the tree is clean, JDK 21 only. The script deletes the gitignored `.vibetags-mod-*` sidecars
and `.vibetags-cache`, runs `mvn clean test -Pself-annotate -Dtest=ProjectFactsConsistencyTest`
from `vibetags/`, and fails if that changed the working tree. The repo dogfoods its own
guardrails, and until this step nothing checked that the committed `CLAUDE.md` / `GEMINI.md` /
`.claude/rules` / `.vibetags-locks` matched what the processor writes. They had drifted.
Regenerating and diffing makes that a red build rather than something the next person to run the
profile by hand discovers. `ProjectFactsConsistencyTest` runs after the regeneration because it
pins README.md's line counts for the regenerated files. JDK 21 only because it compares file
content, which is JDK-independent. The same script is the `vibetags-self-check` pre-commit hook,
so this drift fails locally first; `SelfCheckGateWiringTest` pins both callers to it. The hook
runs the script as a git `!` alias because a `PATH` lookup for bash from PowerShell finds WSL's
launcher, which cannot read the Windows path (#905).

    It regenerates and diffs rather than using `-Dvibetags.selfcheck=true`, and the reason is worth
    keeping: check mode reports per compile round, and this project has two of them. Maven runs
    `default-compile` before `default-testCompile`, so on a clean clone the main round compares
    main-only output against committed files that also carry the test round's guardrails and fails
    before the test round runs. It passes on a machine that has built before, because a gitignored
    `.vibetags-mod-*` sidecar is still on disk — green everywhere except CI, which is the wrong way
    round for a gate. Issue #794 tracks the check-mode behaviour itself.

    Locally the script compares against the tree it started from rather than against `HEAD`, so
    uncommitted work is not reported as drift; under pre-commit the unstaged half is stashed, so it
    judges exactly what is being committed. Gitignored files, `vibetags/CLAUDE.md` among them, never
    show in that comparison.
13. **Reset AI Config Files** — `cd examples/basic && bash reset-ai-files.sh`. Truncates every generated AI config file in `examples/basic/` to zero bytes, deletes the write cache and any `*.bak` files, and removes the generated `.md`/`.mdc` files from each granular rule directory. The files themselves are kept (their existence is the opt-in signal for the processor), but their content is cleared so the next compile must regenerate everything from scratch.
14. **Build Example Project** — `cd examples/basic && mvn clean test-compile -B -Dvibetags.log.path=../../vibetags.log`. `test-compile`, not `compile`: the example's `src/test/java` is what gives VibeTags a test round and makes it write `TESTING.md`. The processor runs during `javac` of the example, sees the existing (now-empty) AI config files, and writes generated content back into them. The processor log goes to the repo root.
15. **Verify The Example's Committed Guardrails Match Its Annotations** — fails if `git status --porcelain -- examples/basic/` is non-empty after the rebuild, so an annotation edited without committing the regenerated files is red.
16. **Rebuild basic With The Write Cache Disabled** — `mvn clean test-compile -B -Dvibetags.cache=false` in `examples/basic`, then the same clean-tree check. The cache-off path otherwise ran only inside library tests.
17. **Multi-module example (`examples/multimodule`, Maven reactor)** — `mvn clean verify -B`, then ten verification steps: the committed files match a regeneration; the transitive manifest lands at `core/target/classes/vibetags/manifests/` and `engine/` and `cli/` inherit it; every module appears in the merged `CLAUDE.md` and `.cursorrules`; all 44 annotation families survive the merge (element sections counted against the annotation sources); exactly **38** active services, with a spot check that each marker-based file carries a VibeTags block and that `SKILL.md` has its front matter once (#684); the committed files pass check mode (`-Dvibetags.check=true`); the reactor's YAML files (`.coderabbit.yaml`, `.roomodes`) parse with duplicate top-level keys forbidden and a witness from every module surviving; `cli/CLAUDE.md` carries only `cli`'s guardrails; `.vibetags-mirror` copies each module's scoped rules into `tests/` without giving it a root region of its own (#312); and the `.vibetags-roles` file `reactor-spine.md` merges all three modules in five granular directories and survives a one-module `mvn -pl core` rebuild byte-identical (#365).
18. **All-tiers example (`examples/all-tiers`)** — `mvn clean compile -B`, then asserts the tier split: the six safety buckets inline in the root `CLAUDE.md` and none of the verbose ones, a Tier-1 region and pointers per module, no cross-module leakage between `billing/CLAUDE.md` and `shipping/CLAUDE.md`, role-grouped Tier-3 files with `paths:` front matter, and a parameter-level guardrail. A second step compares the directory against git, then runs check mode on it. Git comes first because the build has already rewritten the files, so check mode alone would compare them with themselves.
19. **Indexed multi-module example (`examples/multimodule-indexed`, #295, #319, #332)** — builds it, compares the directory against git, runs check mode, then asserts the indexed root: one pointer per module with the safety tier still inline, no verbose buckets, `GEMINI.md` still carrying the full merged block, `.github/copilot-instructions.md` collapsed to a scoped-rules index with every module's `.github/instructions/` file intact, the `.clinerules/` directory's per-element files and its always-loaded `+vibetags-safety.md` (#642, #648), and one `## Locked Files` heading rather than one per module.
20. **Enforcing-mode example (`examples/enforcing`, #284)** — builds with `-Avibetags.enforce=locked,contract,publicapi` against the committed `.vibetags-baseline`, checks the committed files match, then drifts the `@AILocked` method's parameter type and requires the build to fail with an `@AILocked violation` naming `computeTariff(java.lang.String,long)`. A green build there would mean enforcement never ran.
21. **Processor-coexistence example (`examples/processor-compat`)** — builds Lombok, MapStruct and VibeTags on one `<annotationProcessorPaths>` under `-Xlint:all,-processing -Werror`, checks the committed files match, then rebuilds with `-Pvibetags-only` (VibeTags alone on the list, as the README's snippet) and requires the build to fail with VibeTags naming both dropped processors. A green build there would mean the warning stopped firing.
22. **Run Full Test Suite (VibeTags Library, incl. e2e)** — `cd vibetags && mvn test -B -Pe2e`. This is not the redundant second pass it looks like. Step 5's `mvn install` runs the fast tier only, because plain `mvn test` skips the classes tagged `@Tag("e2e")` (111 of the 307 test classes on 2026-09-26); `-Pe2e` adds them back, so this step is the only place the whole suite runs and the only one that can call the branch green. See `docs/TESTS.md` for what is tagged and why.
23. **Verify Generated AI Config Files** — the local composite action `.github/actions/verify-generated-files` (`working-directory: examples/basic`), two steps in one. The first checks that every expected file exists and is non-empty: the root aggregates (`.cursorrules`, `CLAUDE.md`, `GEMINI.md`, `QWEN.md`, `CONVENTIONS.md`, `TESTING.md`, `llms.txt`, `llms-full.txt`, `.github/copilot-instructions.md` and more), the ignore files, the PR-reviewer and context-packer configs, the skill files, and the granular `PaymentProcessor` rule file in each scoped-rules directory (plus `DatabaseConnector` under `.cursor/rules/` and the `+vibetags-safety.md` files for Cline, Devin and Windsurf). Failure means the processor skipped a platform or wrote nothing. The second greps for the platform-specific `@AIAudit` phrasing (e.g. `MANDATORY SECURITY AUDITS` in `.cursorrules`, `audit_requirements` in `CLAUDE.md`, `CONTINUOUS AUDIT REQUIREMENTS` in the collapsed `GEMINI.md`), which catches a file that is non-empty while its audit rendering has broken. It also asserts that the hand-authored root `AGENTS.md` was **not** generated into (the sole-file fallback, invariant 4), while `.junie/AGENTS.md` was.
24. **Verify the Central deploy script reports failures** (JDK 21 only) — `bash .github/scripts/deploy-to-central.test.sh`, the regression test for `deploy-to-central.sh` reading Maven's exit status rather than `tee`'s.
25. **Upload coverage to Codecov** — only on the JDK 21 matrix leg, to avoid duplicate uploads. Reads `vibetags/target/site/jacoco/jacoco.xml`. Passes `fail_ci_if_error: false`, so a Codecov outage doesn't fail the build.
26. **Test the Quality Gate** (JDK 21 only) — `python3 -m unittest discover -s tools/quality-gate -v`, on every event, so a gate broken on `main` is caught before it can pass every pull request.
27. **Quality Gate On New Code** (JDK 21, pull requests only) — `tools/quality-gate/run.sh HEAD^1`: Sonar's "Sonar way for agentic AI" conditions measured on what the pull request adds, with this build's own tools. Fails when the new or edited executable lines in `vibetags/src/main/java` are under 80% covered by step 22's suite, when more than 3% of the new lines sit in a CPD clone, or when a method is new over `CognitiveComplexity` 15 or `NcssCount` 60, or got worse, compared with the same sources at the base. Reliability, security and dependency risk stay with the build's analyzers and `dependency-review.yml`; the gate's report names them. See [tools/quality-gate/README.md](../tools/quality-gate/README.md).
28. **Upload failure logs** — `if: failure()` only. Keeps `vibetags.log` (the processor's diagnostic channel) and the surefire reports of the library, CLI and KSP modules as artifacts, because a CI-only failure whose log died with the runner has to be reproduced instead of read.

The generated-file and `@AIAudit` verification logic used to be duplicated inline in both `build-maven` and `build-gradle`; it now lives once in `.github/actions/verify-generated-files/action.yml` (a local composite action, `working-directory` input defaulting to `example`) and is invoked by both jobs — plus `cross-platform` (see below) — so the three call sites can never drift out of sync.

### Job: `cross-platform`

Matrix over **`windows-latest`, `macos-latest`** (`fail-fast: false`), JDK 21, `shell: bash`. The main matrix only runs on Linux, but the processor's file handling is OS-sensitive — path separators, CRLF line endings, the marker-aware `GuardrailFileWriter`, and `root.relativize()`. This job installs the annotations jar, builds the library, installs the BOM, builds the CLI, resets and rebuilds the example project the same way `build-maven` does, builds the Maven multi-module example (`mvn clean verify -B`), and runs the whole library suite including e2e (`cd vibetags && mvn test -B -Pe2e`) on Windows and macOS. It then calls the same `.github/actions/verify-generated-files` composite action used by `build-maven`/`build-gradle`, so a Windows- or macOS-only regression in the generated output is caught here too — previously this job only ran unit tests and did not build or verify the example project. It uses the default `JAVA_HOME` (the Linux-only `JAVA_HOME_21_X64` does not exist on Windows or arm64 macOS) and omits the `harden-runner` step, which only supports Linux runners. On failure it uploads `vibetags.log` and the surefire reports, same rationale as `build-maven` step 26 — the OS-specific file-handling paths are exactly why this job exists, so their evidence must survive it.

### Job: `load-tests`

Single JDK 21 leg, `needs: build-maven`. Steps:

1. **Harden runner**, **checkout**, **set up JDK 21** (Maven cache).
2. **Install VibeTags annotations** — `cd vibetags-annotations && mvn install -B`.
3. **Install VibeTags processor** — `cd vibetags && mvn install -DskipTests -B`.
4. **Run the load-test regression gates** — resolves the version this run just built with `mvn help:evaluate`, fails loudly unless it looks like `N.N.N` (an empty value would silently fall back to the pom's pin), then `cd load-tests && mvn verify -B -Dprocessor.version="$VT_VERSION" -Dtest="AnnotationVolumeStressTest,ConcurrentBuildTest,SignatureCaptureStressTest,TestingMdRoutingStressTest,PlatformBreadthStressTest,IncrementalRebuildStressTest" -Dstress.max.classes=500`, against the processor this run built rather than the pom's `<processor.version>` pin. `verify`, not `test`, because PMD, CPD and SpotBugs bind to that phase. These are gates, not measurements: each asserts that the feature it covers engaged (routing routes, scoped rules collapse the aggregate, the fingerprint short-circuit fires, enforcement-off still saves), and nothing here compares a timing against a baseline. Measurement lives in `load-tests/results/`, captured by hand.
5. **Upload stress-test results** — `if: always()`, so artifacts upload even on failure. Globs `load-tests/target/{stress-results,testing-md-routing,platform-breadth,incremental-rebuild}-*.txt`, retained as `stress-results-${{ github.run_id }}`.

### Job: `build-gradle`

Mirror of `build-maven` but with Gradle. Matrix over **JDK 21, 25, 26, 27**. Differences:

- Uses Gradle dependency cache.
- Gradle wrappers (`gradlew`/`gradlew.bat`, Gradle 8.8) are committed in `vibetags-annotations/`, `vibetags/`, and `examples/basic/` — copied from `vibetags/`'s pre-existing wrapper. CI invokes `./gradlew` in every subproject; there is no on-the-fly `gradle wrapper` generation step.
- Annotations build: `cd vibetags-annotations && ./gradlew clean build publishToMavenLocal --no-daemon`. Runs first because the processor depends on it.
- Library build: `cd vibetags && ./gradlew clean build publishToMavenLocal --no-daemon`.
- BOM install: `cd vibetags-bom && mvn install -B`. The BOM is Maven-only; Gradle reads it from `mavenLocal()` when resolving `platform('se.deversity.vibetags:vibetags-bom:...')` in `examples/basic/build.gradle`. This step runs after the library build and before the example build.
- Example build: `cd examples/basic && ./gradlew clean build -PcompilerArgs="-Avibetags.log.path=../vibetags.log" --no-daemon`.
- Kotlin example build (JDK 21 leg only): `cd examples/kotlin && ./gradlew clean build --no-daemon`, then greps the regenerated `CLAUDE.md` / `.cursorrules` for the annotated Kotlin elements — the proof that kapt actually ran the processor. Gated to 21 because the Kotlin Gradle plugin trails new JDK releases and the example pins a 21 toolchain anyway.
- Kotlin KSP example build (JDK 21 leg only, #496): installs `vibetags-ksp` from Maven against the processor this leg published, builds `examples/kotlin-ksp` (the same sources through KSP), and fails unless its `CLAUDE.md` and `.cursorrules` equal `examples/kotlin`'s byte for byte, unless the build warns about the `balanceFor` guardrail kapt drops silently, or if the build changed any committed file. The Gradle exit code is read from `PIPESTATUS`, not from the `tee` it is piped into.
- Groovy example build (JDK 21 leg only, same shape): joint-compilation stubs with `javaAnnotationProcessing = true`; greps prove the processor saw the Groovy class.
- Scala example build (JDK 21 leg only): asserts the feature *and* the limitation — the annotated Java class must appear in the generated files, and the annotated Scala class must **not** (`! grep`), because scalac has no JSR 269 support. If the negative assertion ever fails, the docs' support matrix is wrong, not the build.
- **Gradle layout examples** (JDK 21 leg only), one step each, undocumented here until now although
  they have been running for several releases. Each builds a layout that Maven cannot express and
  asserts the specific failure it prevents: `gradle-multimodule` (reactor, one sidecar per module,
  never one collapsed onto the root), `gradle-shared-buildfile` (subprojects with no build file of
  their own; without `-Avibetags.module` they share one identity and the last to compile wins),
  `gradle-flat` (module beside the root; a hash-named sidecar means the module resolved out of tree,
  which the step greps for explicitly), `gradle-composite` (`includeBuild`, two builds writing into
  one root). All four compare the committed `CLAUDE.md` against what the build just produced.
- **Gradle granular assertions** (JDK 21 leg, inside the `gradle-multimodule` step). Dual opt-in
  collapses each module region to a scoped-rules index while the safety buckets stay inline. `core/`
  has its own granular directory, `app/` opts into nothing and must therefore have no `.claude`
  directory at all. Before this, no Gradle build in the repository exercised the granular path, so
  invariants 6 and 13 were verified on one of the two supported build tools. The same step now also
  asserts the reactor emits **no warnings at all** on a clean build of an in-sync tree, which is
  what caught a spurious "guardrails stated nowhere" report on builds that had written every file
  correctly.
- **Gradle reactor depth**, seven steps, JDK 21 leg (issue #443). The Maven reactor had eleven
  verification steps to Gradle's one while the three most recent multi-module defects all came from
  Gradle repositories, so these port the Maven assertions across: transitive manifests published to
  Gradle's `build/classes/java/main/` and actually read by the consuming module, with the origin
  coordinate asserted rather than just the key; all 38 services active, with Codex correctly
  dropped because `AGENTS.md` is not the sole config; the generated YAML documents parsed with
  duplicate top-level keys forbidden and a per-module witness required to survive the parse;
  per-module nested output in both shapes (indexed and plain) with no sibling leakage; cross-module
  rule mirroring into a module with no annotations of its own, which must create no region in the
  root; role-based granular grouping across modules, including the issue #365 repro that building
  one subproject must leave the shared role file byte-identical; and every declared annotation
  having an element section in `annotations-showcase/CLAUDE.md`, which is the one full inline aggregate in a
  reactor whose root is indexed by design.
- **Gradle check mode**, two steps, JDK 21 leg. The first runs `./gradlew build -PvibetagsCheck`
  twice and fails if the second run reports `compileJava UP-TO-DATE`: check mode lives inside the
  annotation processor, so a skipped compile means the gate verified nothing. Measured with the
  example's `outputs.upToDateWhen { false }` removed and the committed `CLAUDE.md` drifted, the
  check reported `UP-TO-DATE` and exited 0. The second step drifts `CLAUDE.md` deliberately and
  requires a non-zero exit, then asserts the drift is still there, since check mode must never
  write. Every other check-mode gate in the pipeline is Maven.
- Tests: the library build above runs the fast tier, and a later step runs the whole suite with
  `cd vibetags && ./gradlew test -Pe2e --no-daemon`. That step is followed by an `if: failure()`
  upload of `vibetags/build/reports/tests/test` and `vibetags/build/test-results/test`. Before
  that upload existed, a failing Gradle test left only an exception class and a line number in
  the console, and the report carrying the assertion message died with the runner;
  `build.gradle` now also sets `exceptionFormat = "full"`. See `docs/TESTS.md` for why the
  Gradle worker's heap is pinned rather than left at Gradle's 512m default.
- Codecov reads `vibetags/build/reports/jacoco/test/jacocoTestReport.xml`, uploads under flag `unittests-gradle`, and passes `fail_ci_if_error: false`.

The same `.github/actions/verify-generated-files` composite action runs after the Gradle build, so any divergence between Maven and Gradle output paths is caught.

Mutation testing used to be a job here. It now lives in its own manually triggered workflow — see section 7.

### Job: `corpus`

Real third-party Java, compiled twice. `corpus/run-corpus.sh` clones six permissively licensed
libraries at pinned commit SHAs and compiles each one with and without VibeTags on the processor
path, with identical sources, classpath and flags.

It exists because every fixture in this repository was written by somebody who knew what VibeTags
does, and that is the wrong sample. The code VibeTags actually has to survive was written by
people who had never heard of it: deeper nesting, generic signatures nobody would invent for a
test, `package-info` files, records, and a module whose own annotation processor is already
running.

Four assertions, each **against the control** rather than a hard-coded expectation, so a repo
that does not compile on its own is reported as such instead of being blamed on VibeTags:

1. **The treatment exits exactly as the control did.** Adding VibeTags to a build must not fail it.
2. **No diagnostic the control did not raise.** A processor that turns a clean build noisy has
   broken the same promise more quietly.
3. **Nothing written to the VibeTags root.** File presence is the only opt-in and none of these
   repos opted in. `vibetags.log` is the documented exception.
4. **`ElementNaming` renders every member the way javac does.**
   `ElementNamingFormatParityTest` checks that against a 48-member fixture; this checks it
   against roughly 15,700 members nobody chose.

Assertion 0 comes before all of them: the control has to compile. Otherwise a repo that cannot
compile passes 1 and 2 trivially, both sides failing identically, while 3 and 4 run against a
model of error types.

A second phase then opts **Claude, Gemini and Codex** in, aggregate and granular, annotates two
real elements plus a showcase covering every level a guardrail attaches to (package, type, nested
type, field, method, parameter) in both tiers, and reads the output back. Ten more assertions,
including the tier split (invariant 6 on somebody else's code) and a richness floor that fails if
fewer than 17 distinct showcase guardrails reach a generated file (`SHOWCASE_FLOOR` in
`corpus/run-corpus.sh`).

A third phase opts in **every** service file the registry knows about, on one repo, and reads the
result back: each written non-empty, and every YAML, TOML and JSON file parsed with a real parser.
That last check is the one the fixture tests cannot make. They assert what a renderer *contains*;
none asserts that a parser accepts it, and a renderer emitting an unquoted `@` or a trailing comma
satisfies every `contains` assertion while being unloadable by the tool it targets. On commons-cli,
main run 36225192209 (2026-09-26) logged 63 of 84 files written, 12 parsed.

The checkouts are cached on `corpus/repos.tsv`'s hash, so most runs do no network at all, and
pins are SHAs so an upstream push cannot turn this repository red. Nothing is vendored.

Assertion 4 found a real divergence the first time it ran: javac includes JSR-308 type-use
annotations in its rendering and VibeTags deliberately does not, which moves output for any
consumer using jspecify or the Checker Framework. [corpus/README.md](../corpus/README.md) has
the reasoning and the full repo table.

### Job: `corpus-jvm`

The same question in Kotlin, Groovy and Scala. `corpus/run-corpus-jvm.sh` clones three
permissively licensed repositories at pinned SHAs and builds each **twice with its own Gradle
wrapper**, the only difference being `corpus/inject-vibetags.init.gradle` — an init script,
because that is the supported way to add a plugin to a build you do not own, and it means nothing
here edits a build file it did not write.

It is a separate job from `corpus` because none of these languages reaches the processor the way
Java does: Kotlin only through kapt, Groovy only when joint compilation's `javaAnnotationProcessing`
is switched on, Scala not at all. `--rerun-tasks` is passed on every invocation, because otherwise
Gradle's up-to-date checks let the treatment skip compilation entirely and the whole comparison
becomes a green run that compiled nothing.

The Scala member asserts a negative and its own anti-vacuity guard: annotated `.scala` must
generate nothing, the Java half of the same build must generate everything, and the Scala showcase
must have produced class files — otherwise "scalac generated nothing" and "scalac was never asked"
are the same result.

It found that **Groovy silently drops every field-level annotation**: groovyc's stubs carry types,
constructors, methods and parameters and no fields, so `@AIPrivacy` on a Groovy field generates
nothing at all. USAGE.md called that route "Full (joint compilation)" until this job ran.
[corpus/README.md](../corpus/README.md#the-other-three-jvm-languages) has the stub evidence, the
other findings, and the eight-repository survey behind the choice of Groovy member.

Two caches: the checkouts on the manifest and harness hashes, and `~/.gradle` on the manifest,
because six Gradle builds otherwise re-download a distribution each and that is most of the job's
wall clock.

### Job: `ecj-degradation`

The one leg that does not run javac. `tools/ecj-degradation-check.sh` compiles
`examples/basic` twice over — once with javac, once with the Eclipse Compiler for Java pinned by
`<ecj.version>` in `vibetags-parent/pom.xml` — and compares the results.

It exists because [docs/PROCESSOR.md](PROCESSOR.md) and [USAGE.md](../USAGE.md) both promise
that VibeTags *degrades* under a compiler with no Tree API, losing `@AILocked` line positions and
nothing else, and nothing verified either sentence. The code behind that promise —
`SourcePositionResolver`'s whole no-Tree-API branch and the `Trees.instance` guards around it — is
unreachable from a JUnit test running under javac, and reaching it from one would mean adding a
seam to production code purely so a test could fail it (issue #475). A real compiler needs no
seam.

Four assertions, in order of what they protect:

1. **ECJ compiles the fixture and exits 0.** The promise the whole design rests on is that
   VibeTags never fails somebody's build. A compiler it cannot fully serve must still compile.
2. **Both compilers report the same `@AILocked` elements** (9 at the time of writing). Degrading
   costs positions, not guardrails — a lock that vanishes under ECJ is a lock nobody enforces.
3. **Every javac entry carries a position and no ECJ entry does.** The javac half is the control:
   without it, assertion 3 passes just as well on a report that contains nothing at all.
4. **Every guardrail's prose and every type-level element path is identical** between the two.

Assertion 4 is deliberately not a byte-for-byte diff of the marker region, and the script says
why at the assertion: member element paths *do* differ between the compilers, because
`ElementNaming` leans on `Element.toString()`, whose format `javax.lang.model` leaves to the
implementation. This job is what found that.

### Job: `locked-files`

Pull requests only. Dogfood of the shipped `action/locked-files`: installs the annotations and
processor, then invokes the action with `build-command: mvn -B -q -f vibetags/pom.xml clean
test-compile -Pself-annotate`, which regenerates `.vibetags-locks` at the PR head (the action touches
the file first; file presence is the opt-in). The action then intersects the PR diff with the
locked line ranges and fails when a diff touches an `@AILocked` element, naming the element and
its recorded reason. The diff is taken against `origin/main`'s tip at checkout, not the PR's
`base.sha`, which GitHub never advances: a PR opened before main merged an approved locked edit
used to fail on that edit for the rest of its life (#1235). The same guard consumers get, applied to the repository that ships it.

### Job: `diagrams`

Regenerates the code-karta architecture diagrams (`sh tools/generate-architecture-diagrams.sh`)
and fails when their structure drifts from the committed SVGs under `docs/diagrams/codekarta/`.
A generated diagram that only regenerates when someone remembers is documentation, not
telemetry; this job makes "the picture matches the code" a property of every commit. The
comparison is structural (`tools/diagram-structure.sh`: the sorted set of node titles per
file), not byte-level, because code-karta 0.5.0 still places the nodes of the two largest
diagrams differently on ext4 than on the NTFS machine that commits them; the other three were
byte-identical on both (2027-01-02). A new nested type counts as drift, as does a new participant
in the sequence diagram. Edges and member labels are outside the
fingerprint; the script's header states that limitation. On failure the fresh SVGs upload as
the `regenerated-diagrams` artifact so the committer can take them without reproducing the
toolchain.

### Job: `central-bundle`

Builds the Maven Central bundle of every module `publish.yml` deploys, without uploading it, and
checks its layout. Central validates a bundle only once `publish.yml` uploads it, after the release
is tagged, and nothing built a bundle any earlier. That is how the runner image's move to Maven
3.10 surfaced: Central rejected the first module of a tagged release
(`Bundle has content that does NOT have a .pom file`), because `central-publishing-maven-plugin`
0.11.0 had zipped Maven 3.10's `maven-metadata-local.xml` and `_remote.repositories` beside the
artifacts (#945).

1. Harden runner, checkout, JDK 21.
2. **Read the Maven version publish.yml pins**: `MAVEN_VERSION` and `MAVEN_SHA512` from
   `publish.yml`, so this job tests the Maven a release runs on and has no pin of its own to drift.
3. **Install the pinned Maven**: the same `run:` block as `publish.yml`'s step of that name, which
   `PublishMavenPinWiringTest` checks. It downloads the distribution from Maven Central into
   `~/.m2/repository` unless the restored cache holds it, verifies its SHA-512 either way and puts it
   first on `PATH`.
4. **Check the bundle checker against known layouts**: `.github/scripts/check-central-bundle.test.sh`
   runs `check-central-bundle.sh` against zips built to a known shape, including the layout Maven
   3.10 produced, poms missing each element Central requires, and signatures that are missing or
   do not verify, all of which it must reject.
5. **Check the Central usage counter against fixture listings**:
   `.github/scripts/central-month-usage.test.sh` runs `central-month-usage.sh`, the count the
   release steps take of the organization's month on Central (#863), against directory listings
   written in repo1's format: one release per deployment (a group and version, split where its
   artifacts were published minutes apart or an artifact goes up as a bundle of its own, up to
   the version its entry is bounded at), other
   months left out, exit 1 at a limit, and exit 2 rather than zero when a listing cannot be read. It never reads repo1, so a
   month at the limit cannot redden a pull request.
6. **Create a throwaway signing key**: a passphrase-less key that expires in a day, so the bundle
   can be signed the way `publish.yml` signs it without the release key (#949).
7. **Build each published module's Central bundle and check it**:
   `.github/scripts/build-central-bundles.sh` runs `mvn clean deploy -P central-publish` on the
   release reactor `publish.yml` deploys (`.github/central-release`), with the upload pointed at
   `http://127.0.0.1:9` and throwaway credentials. The plugin stages every module into one bundle,
   zips it after the last module and then fails to upload it; the script requires that failure and
   exactly one `central-bundle.zip`, then checks it against every module's coordinates: every file
   directly in a listed `<group>/<artifact>/<version>/` and named for that component, each
   component's `.pom` present (and for a jar the main, `-sources` and `-javadoc` jars), and an
   `.md5` and `.sha1` beside every file. With `SIGN=true` it also activates `sign-artifacts` and
   requires an `.asc` beside every file that `gpg --verify` accepts, and every component's pom must
   name its own coordinates and carry the elements Central requires: name, description, url, a
   license, a developer, and the SCM connection and url (`check-central-pom.py`, #949). It skips
   tests and static analysis, which add no file to a bundle. Whether Central can find the release
   key's public half is the `release-key` job's question.

### Job: `codex-rules`

Loads the committed `.codex/rules/vibetags.rules` with the Codex CLI and checks the decision Codex
gives each command VibeTags writes a rule for (#970). Every other check on that file reads the bytes
VibeTags itself wrote, which is how #969 shipped: the tests agreed with the generator while Codex
refused the whole file (`prefix_rule("ls", "allow")` passed `pattern` as a string where Codex wants
a list). The committed file is the regenerated one, because `build-maven`'s self-check fails on any
drift, so the job needs no build of its own.

1. Harden runner, checkout, Node 22 (`actions/setup-node`, the same pin as `instruction-evals.yml`).
2. **Install the Codex CLI**: `npm ci` in `tools/codex-cli/`, whose lockfile pins `@openai/codex` by
   integrity hash. Dependabot raises the pin (`directory: /tools/codex-cli`).
3. **Check the checker against known rules files**: `.github/scripts/check-codex-rules.test.sh` runs
   the checker on seven cases with the real CLI: the generated shape passes; the pre-#969 string
   pattern, a wrong decision, a missing rule, a missing file and a missing CLI each fail it.
4. **Load the committed rules file with Codex**: `.github/scripts/check-codex-rules.sh` runs
   `codex execpolicy check --rules <file> <command>` for `ls`, `cat` and `grep` (expects `allow`) and
   `mvn`, `npm`, `git` and `rm` (expects `prompt`). A file Codex cannot parse makes the CLI exit
   non-zero; a command no rule matches gets no decision; both fail the job, and so does a CLI that is
   not installed, so the check cannot skip and report green.

### Job: `release-key`

Looks the release signing key up on the keyservers Central lists (#956). `central-bundle` signs with a
throwaway key, because pull requests have no access to the release key, so a release key that
expired, was revoked or never reached a keyserver passed every pull-request check and would have
been rejected only by the real publish, after the tag.

1. Harden runner, checkout.
2. **Check the key checker against keys made for this run**: `.github/scripts/check-release-key.test.sh`
   makes throwaway keys in a private gpg homedir, serves them from `file://` URLs and requires the
   checker to pass a usable key and fail, each for its named `reason=`, a key expiring within 60
   days, an expired one, a revoked one, a signing subkey, a key no server serves, and a malformed
   fingerprint.
3. **Look up the release key on the keyservers Central lists**: `.github/scripts/check-release-key.sh`
   reads `RELEASE_KEY_FINGERPRINT` from `publish.yml` and fetches that key from `keyserver.ubuntu.com`,
   `keys.openpgp.org` and `pgp.mit.edu`. It passes when at least one serves it as an unrevoked
   primary key that can sign and does not expire within 60 days, and prints every server's answer.
   So every pull request goes red 60 days before the key expires; renewing it is in
   [RELEASING.md](RELEASING.md#renew-the-release-signing-key). It depends on the keyservers being
   up: if all three are down at once, the job fails.

---

## 2. CodeQL (`codeql.yml`)

Static-analysis security scanning over Java sources.

- Triggers: push/PR to `main`, weekly cron `0 0 * * 1` (Mondays midnight UTC).
- Job permissions: `actions: read`, `contents: read`, `security-events: write`.
- Steps: harden runner → checkout → `codeql-action/init` (language `java`) → set up JDK 21 → restore the Maven repository (`maven-cache` action, scope `analyze`) → `cd vibetags-annotations && mvn install -B -q` (the library declares it as a plain dependency) → `cd vibetags && mvn clean install -B -q` → `cd vibetags-bom && mvn install -B -q` (the example imports the BOM, so it must be resolvable before the next step) → `cd examples/basic && mvn clean compile -B -q` (so CodeQL traces both library and consumer code) → `codeql-action/analyze` with category `/language:java`.
- Findings appear under the repository's Security → Code scanning tab.

---

## 3. Dependency Review (`dependency-review.yml`)

Runs on every pull request. Steps: harden runner → checkout → `actions/dependency-review-action`. Compares the PR's dependency manifests against the base branch and surfaces any newly introduced vulnerable versions. If configured as a required check, blocks the merge.

---

## 4. Scorecard (`scorecards.yml`)

OpenSSF Scorecard supply-chain analysis.

- Triggers: push to `main`, `branch_protection_rule`, weekly cron `20 7 * * 2` (Tuesdays 07:20 UTC).
- Permissions: `read-all` workflow default; the analysis job adds `security-events: write`, `id-token: write`, plus read scopes for issues/PRs/checks needed for scorecard's GraphQL probes.
- Steps: harden runner → checkout (`persist-credentials: false` so the token doesn't leak to subsequent steps) → `ossf/scorecard-action` writing `results.sarif` → upload SARIF as a 5-day-retention artifact → `codeql-action/upload-sarif` to publish into GitHub's code-scanning dashboard.
- `publish_results: true` lets the project carry the OpenSSF Scorecard badge.

---

## 5. Publish to Maven Central (`publish.yml`)

Triggered when a GitHub Release is created, and by hand (`workflow_dispatch`) to resume a release
that published some modules and not others. A deploy can fail after its bundle is already
uploaded, because Central's validation is sometimes slow rather than stuck; before the manual
trigger existed, the only way to finish such a release was to cut another tag. The dispatch
takes `ref` (the tag being resumed) and `modules` (`all`, or a comma-separated subset of
`annotations,processor,ksp,bom,cli`). It runs this workflow as it is on the branch it is dispatched
from and builds the source of `ref`, so a fix to the workflow merged to `main` also finishes a
release whose tag predates the fix: `gh workflow run publish.yml --ref main -f ref=v<version>`.

- Job: `publish-maven-central`, JDK 21, `permissions: contents: write` (to attach release assets).
  Job-level `env` pins the Maven every deploy runs on: `MAVEN_VERSION` and `MAVEN_SHA512` (of
  `apache-maven-<version>-bin.tar.gz`), so a runner image update cannot change the Maven a release
  is built with. Both are copies of `publish-maven.version` and `publish-maven.sha512` in
  `vibetags-parent/pom.xml`, written by `tools/sync-version-mirrors.py` and compared by
  `BuildVersionParityTest`. It was 3.9.16 while `central-publishing-maven-plugin` 0.11.0
  bundled Maven 3.10's local-repository files and Central rejected the result; 0.12.0 removes them
  (#945). The `central-bundle` job in `build.yml` reads both values from here. A third,
  `RELEASE_KEY_FINGERPRINT`, names the release key's primary key; **Import GPG key** fails unless
  `GPG_PRIVATE_KEY` holds it, and the `release-key` job in `build.yml` looks it up on the
  keyservers (#956).
- **Resolve which modules to deploy** — validates `modules` against `[a-z,]`, reads the version from
  `<revision>`, leaves out every selected module whose pom repo1.maven.org already serves, and turns
  what is left into a Maven `-pl` list of artifactIds (none when it is all five). When nothing is
  left the deploy step is skipped, so finishing a release that published but was never marked
  Latest does not build an empty bundle. The input reaches the script through `env`, never through `${{ }}` inside
  `run:`, because an interpolated expression becomes script text in the one job that holds the GPG
  key and the Central token.
- Sets up Maven with `server-id: central` and exports `CENTRAL_TOKEN_USERNAME` / `CENTRAL_TOKEN_PASSWORD` for the deploy steps.
- **Install the pinned Maven**: downloads `apache-maven-${MAVEN_VERSION}-bin.tar.gz` from Maven
  Central into `~/.m2/repository` unless it is already there, checks it against `MAVEN_SHA512`
  either way and puts its `bin/` first on `PATH`. Inline rather than a
  script, because a resume checks out a tag that can predate any script; `PublishMavenPinWiringTest`
  checks that the `central-bundle` job runs the same block.
- **Refuse to deploy on any Maven but the pinned one**: fails unless `mvn --version` reports
  `MAVEN_VERSION`, before anything is signed or uploaded.
- **Import GPG key** — pipes `secrets.GPG_PRIVATE_KEY` into `gpg --batch --import`, then prints key fingerprints.
- **Sign and deploy every module to Maven Central as one deployment** — one call,
  `.github/scripts/deploy-to-central.sh .github/central-release vibetags -DskipTests
  -DignorePublishedComponents=true [-pl <subset>]`. The release reactor builds annotations,
  processor, KSP, BOM and CLI in one Maven invocation, and `central-publishing-maven-plugin` uploads
  all of them as a single Portal deployment after the last module. Central counts each published
  deployment as a release against the organization's 7 a month, so this makes a version cost 1
  instead of 5, and a validation failure publishes nothing rather than the modules ahead of it
  (#863). The reactor's module order keeps the BOM ahead of the CLI. `ignorePublishedComponents`
  leaves out of the bundle any module Central already has, so a resume does not fail on it. Tests
  are skipped; they ran on every push that led to the tagged commit. The script runs
  `mvn clean deploy -P central-publish,sign-artifacts`, reads Maven's exit status from `PIPESTATUS`
  rather than from the `tee` it pipes through, treats "already exists" on Central as success, and
  retries a transport failure up to 3 times with backoff. `build-maven` step 24 tests the failure
  reporting. `CentralPublishingBudgetTest` fails on a second deploy call, and on a published module
  missing from the reactor.
- **Wait until Maven Central serves every module** — polls repo1.maven.org every 30 seconds, for
  up to an hour, until all five poms of the version in `<revision>` answer 200. The plugin returns
  when the Portal says PUBLISHED, which is minutes before repo1 serves the files.
- **Mark the release Latest** — `gh release edit <tag> --latest`. The release skill creates the
  release with `--latest=false`, so a publish that fails never leaves the release page advertising a
  version nobody can resolve (#946). A resume marks its release only when it is the newest one, and
  a prerelease is never marked. `ReleaseLatestAfterCentralTest` pins the order: deploy, wait, mark,
  attach.
- **Find the release to attach the signed artifacts to**, then **Attach signed artifacts to the
  GitHub release**: uploads each module's jars and `.asc` signatures (the BOM's `.pom.asc`) so
  Scorecard's `Signed-Releases` check can verify them. A release event attaches to its own release.
  A resume attaches only with `modules=all`, so every module's `target/` was built, and only when
  `ref` is the tag of the latest release: `softprops/action-gh-release` updates the release it
  attaches to without passing `make_latest`, which GitHub's update defaults to true, and it creates a
  release for a tag that has none. Otherwise the step says so and the assets go up by hand with
  `gh release upload`.

Required repository secrets: `GPG_PRIVATE_KEY`, `GPG_PASSPHRASE`, `CENTRAL_TOKEN_USERNAME`, `CENTRAL_TOKEN_PASSWORD`. CI also references `CODECOV_TOKEN` from `build.yml`.

---

## 6. Fuzz Smoke (`fuzz.yml`)

A 10,000-iteration Jazzer run against the OSS-Fuzz harness in `oss-fuzz/`, on every push and pull request to `main`. Single JDK 21 leg, `contents: read`, 15-minute timeout.

It exists to catch two failure classes:

- **Harness rot.** The harness compiles against the live processor classes (`vibetags/target/classes`), so a processor API change that breaks `oss-fuzz/VibeTagsFuzzer.java` is a red build here instead of a surprise at OSS-Fuzz submission time. Not hypothetical: the harness sat unused from 2026-04 and had to be re-synced to the 0.7.1 API by hand.
- **Real findings.** The run is a genuine coverage-guided fuzz of `AIGuardrailProcessor.writeFileIfChanged` (marker parsing, front-matter detection, content merge). 10,000 iterations is a smoke, not a campaign, but Jazzer's CMP instrumentation discovers the `VIBETAGS-START` marker strings on its own within a few thousand executions, so the interesting parse paths are reached. An uncaught exception or hang fails the job and uploads the triggering input as the `fuzz-findings-<run_id>` artifact.

- Steps: harden runner → checkout → set up JDK 21 (Maven cache) → `cd vibetags-annotations && mvn install -B -q -DskipTests` → `cd vibetags && mvn clean compile -B -q` → download Jazzer v0.30.0 and verify it against a SHA-256 recorded in the workflow (a moved release tag cannot substitute a different binary) → fetch `com.code-intelligence:jazzer-api` from Maven Central for the compile classpath → `javac` the harness → build the runtime classpath with `dependency:build-classpath` (the processor jar is not shaded, so slf4j/logback must be on the fuzzer's `--cp`) → run with `-runs=10000` (measured: 120 s for 10,000 runs on a Windows laptop; Linux runners are faster).
- There is no `continue-on-error`: a failure here is either a real finding or real rot, never noise.

---

## 7. Mutation Testing (`mutation.yml`)

PIT mutation coverage over `se.deversity.vibetags.*`. **On demand only** — the sole trigger is `workflow_dispatch`, so nothing starts it on push or pull request. Run it from Actions → Mutation Testing (PIT) → Run workflow, picking the branch to analyse.

It was a job in `build.yml` until it was split out. A full PIT run costs more wall-clock than the rest of CI put together, its score moves slowly, and `continue-on-error: true` meant no result it produced could ever fail a build — so every push paid for a number nobody read. The split also drops `continue-on-error`: when the run is deliberate, a red run should read as red.

- Single JDK 21 leg, `ubuntu-latest`, `contents: read`.
- Steps: harden runner → checkout → set up JDK 21 (Maven cache) → `cd vibetags-annotations && mvn install -B` → `cd vibetags && mvn -B -Pmutation -Pe2e test-compile org.pitest:pitest-maven:mutationCoverage`.
- **`-Pe2e` is load-bearing, not optional.** `pitest-maven` parses surefire's configuration, and surefire carries `<excludedGroups>${vibetags.test.excludedGroups}</excludedGroups>`, which defaults to `e2e`. Without `-Pe2e`, PIT runs the fast tier and scores the project as if 55 test classes did not exist (the count when this was measured; 111
classes carry the tag on 2026-09-26). Measured on `main` over the seven classes PIT reported as entirely uncovered: 19% line coverage and 16 of 211 mutants killed without it, 88% and 142 of 211 with it. The code was never untested, only unmeasured. Cost is roughly +57% wall-clock on that scope, which is affordable for a `workflow_dispatch`-only job.
- The `mutation` Maven profile (in `vibetags/pom.xml`) pulls in `pitest-maven` and `pitest-junit5-plugin` and is otherwise inactive — it only applies when `-Pmutation` is passed explicitly, so normal `mvn install` / `mvn test` runs are unaffected.
- **The score has a floor: `<mutationThreshold>80</mutationThreshold>` and `<coverageThreshold>90</coverageThreshold>`.** Until #558 there was neither, so the badge could say 86% while a change that dropped it to 70 stayed green. Run [33372147965](https://github.com/PIsberg/vibetags/actions/runs/33372147965) (2026-08-31) measured **86% mutation coverage, 3427/3992 mutants over 138 classes**, with 96% line coverage and 89% test strength; both thresholds sit six points under those. Deliberately a floor rather than a ratchet — PIT varies a little run to run, and a gate that fails on noise is one people learn to rerun rather than read. When the score rises, raise the floor and change the number here in the same commit; `MutationThresholdTest` fails if the thresholds disappear from the pom.
- **Upload PIT mutation report** — `if: always()`. Uploads `vibetags/target/pit-reports/**` as `pitest-report-${{ github.run_id }}`, `if-no-files-found: warn`.
- The PIT badge in `README.md` is a hand-maintained static badge; update it from a dispatched run rather than expecting CI to move it.

---

## 8. Demo GIF (`demo.yml`)

Regenerates `docs/demo.gif` when the processor, the annotations, or the demo script change
(push to `main` with path filters, or manual dispatch). Builds the library, records a scripted
session with asciinema against `tools/demo/` (placeholder files reset to empty first, so the
recording shows real generation), converts the cast to GIF with agg, and opens a PR with the
updated GIF rather than pushing to `main` directly. A demo that shows a previous version's
output is a claim the README makes and nothing checks; regenerating it on the trigger that
invalidates it keeps the claim honest.

---

## 9. Gradle Wrapper Validation (`gradle-wrapper-validation.yml`)

Verifies every checked-in `gradle-wrapper.jar` against known-good Gradle release checksums. The
push trigger deliberately carries no path filter: OpenSSF Scorecard's Binary-Artifacts check
requires a successful run at the head SHA of the default branch, so filtering to wrapper paths
would leave the wrappers permanently reported as unverified. PRs keep the filter.

---

## 10. Inquisitor (`inquisitor.yml`)

An adversarial AI reviewer with the opposite objective function from whoever produced the diff.
It runs on request, never on a pull request event: a maintainer starts it from the Actions tab
(`Inquisitor`, Run workflow) on the branch to review, with the base branch to diff against (default
`main`). A run therefore costs model time only when someone wants a verdict; a push or an opened PR
starts nothing. Until this workflow is on `main`, GitHub does not offer the Run workflow button.
it is rewarded for finding violations of committed rules, not for shipping. Three separations
make it adversarial by construction — its own objective, its own context (the raw diff plus the
committed law only, never the conversation that produced the change), its own runtime (a CI
job). The reviewer prompt is versioned at `.github/INQUISITOR.md`; its authority is limited to
committed artifacts (`CLAUDE.md` guardrails, `.claude/rules/`, `docs/LOAD-BEARING.md`, the
stated conventions), and its output contract is a structured gripe — target, violated rule,
file:line evidence, explanation, executable remediation — or a one-line ALL CLEAR. The verdict
gate is deliberately dumb bash over files the reviewer writes: the model never decides its own
exit code. Runs only when the `ANTHROPIC_API_KEY` or the `CLAUDE_CODE_OAUTH_TOKEN` secret exists
(the second is a Claude subscription token from `claude setup-token`, passed to the action as
`claude_code_oauth_token`). A small preflight job ("Check for the review key") turns the secrets'
presence into a job output, because a job-level `if:`
cannot read `secrets`; without the key the `Adversarial Review` job is skipped, so the check reads
Skipped in the PR and the preflight summary says SKIPPED. Until #697 the job gated each step
instead, which skipped every step and still reported the job as a green pass. Branch protection
treats a skipped job as satisfying a required check, so promoting this one to required also means
making a missing key fail rather than skip. The model is pinned by exact ID in the workflow;
changing it is a reviewed commit like any other change to an enforcer. Its turn budget is
`--max-turns 80`: at 40 the review of a four-issue pull request (#1000) ran out of turns before
writing a report, twice, and the job failed with no finding; `InquisitorTurnBudgetTest` pins the
floor. A run that hits the limit still fails, so read its log before treating the red as a gripe.
Not yet in the
required-checks set — it blocks nothing until its verdict record earns that promotion.

---

## 11. Instruction Evals (`instruction-evals.yml`)

An opt-in measurement of the instruction layer. A PR runs the task bank under `evals/` when it
carries the `run-instruction-evals` label (added, or pushed to while labelled), and a manual
dispatch runs it too. Nothing runs on a path match: each run is 18 paid headless sessions, and the
label is the decision to spend them. The trials run in disposable worktrees with deterministic
detectors, and the job fails if a measured rule drops below its floor. It is not a required check,
so an unlabelled PR runs nothing and shows no check. `InstructionEvalsOptInTest` pins the trigger
and the preflight condition.
Method, floors, and honest limits: `evals/README.md`. Requires `ANTHROPIC_API_KEY` or
`CLAUDE_CODE_OAUTH_TOKEN`; skips loudly without both. Trial logs upload as the `instruction-eval-results` artifact.

A `model` dispatch input sets `EVAL_MODEL` for the trials; left empty, the harness default applies.
The job installs bubblewrap and socat (and lifts Ubuntu 24.04's unprivileged-user-namespace restriction on the
disposable runner) because a task that grants shell tools runs the CLI with
`CLAUDE_CODE_SUBPROCESS_ENV_SCRUB=1`, which on Linux refuses to start without it; the Ubuntu package mirrors are on the egress allowlist for that.
Dispatched with `suite=consumer`, the job runs the consumer proof instead (`evals/consumer/run-proof.sh`):
the four consumer tasks under all three variants, with the proof table written to the job summary.
That run fails only when the harness cannot run a variant; a variant below its floors is a finding
for the table. The consumer detectors compile the agent's code, so this path puts the runner
image's preinstalled JDK 21 on `PATH` rather than downloading one through the blocked egress.
Method and limits: `evals/consumer/README.md`.

---

## 12. Copilot Review (`copilot-review.yml`)

The always-available adversarial review lane: on every opened, reopened, or
ready-for-review PR, the job requests a GitHub Copilot code review via the reviewer API.
Copilot needs no repository secret and spends the maintainer's Copilot Free quota, so this
lane works when the Inquisitor's does not. The Inquisitor is not a per-PR lane any more, so the
Copilot request is the only automatic machine reviewer. The job requests and then VERIFIES: the
request API returns success even when GitHub silently drops the reviewer (observed live on
this repo's PR #417 - a 2xx and then no review-request event at all, from the Actions token
and from the maintainer's own token alike, with the equivalent ruleset parameter silently
stripped too), so only a recorded pending request counts as requested. Anything else - quota
exhausted, code review not available on the account or plan, rollout - skips loudly and stays
green: an advisory reviewer must never block a merge, but the summary says SKIPPED, because
skipped is not passed. `synchronize` is deliberately not a trigger, so work-in-progress
pushes do not drain the quota; re-request from the PR page when a revised diff deserves
fresh eyes. The lane's
model is GitHub-managed and unpinnable, which `.github/MODEL-ROSTER.md` records as a known
property, acceptable exactly because the lane is advisory.

---

## 13. Nightly Perf Ring (`nightly-perf.yml`)

The scheduled half of the performance contract (the inner-loop half is
`ProcessorAllocationBudgetTest`, which asserts an allocation budget on every e2e run). Weekly,
it runs the load-tests allocation sweep and compares `ProcessorAlloc(KB)` at N=100 and N=500
against the newest committed baseline under `load-tests/results/`, warning at more than 35%
deviation. It compares allocation and not wall-clock because allocation is the only metric
the harness's own documentation certifies as stable (0.6% between runs; wall-clock has
varied 1.93x). Deviations warn rather than fail: the committed baselines were captured on a
different machine and JDK, so a hard gate would fail on environment rather than regression;
a warning that repeats weekly is the signal to capture a fresh baseline and investigate.
Sweep output uploads as an artifact either way.

---

## 14. Actions Lockfile (`actions-lock.yml`)

Checks `.github/workflows/actions.lock`, GitHub's workflow dependency lockfile, with the
`github/gh-actions-lock` gh extension at `gh-actions-lock.version` from the parent pom.

A SHA pin fixes the bytes an action runs but not their origin: GitHub resolves
`owner/action@<sha>` across the whole fork network, so a commit that exists only in a fork runs
under the upstream name. The lockfile records each action's tag, commit, owner ID and repository
ID, plus the actions our actions call, which no `uses:` line here names
(`actions/github-script` inside `codecov/codecov-action`, `oven-sh/setup-bun` inside
`anthropics/claude-code-action`). `gh actions-lock --verify` fails when a workflow uses an action
the lockfile does not cover, when an entry is no longer used, or when an entry was edited by hand.

- Triggers: push to `main`, every pull request.
- Steps: harden runner → checkout → `gh extension install github/gh-actions-lock --pin v<version>`
  → `gh actions-lock --verify`.
- To fix a red run, run `gh actions-lock --no-narrow` and commit the lockfile. **Never omit
  `--no-narrow`.** Without it the tool rewrites every `@<sha> # vX.Y.Z` line in all workflows
  to `@vX.Y.Z`, which Scorecard counts as unpinned.
- Dependabot regenerates the matching lockfile entry in its own action-bump PRs.
- The `actions-lock-coverage` pre-commit hook runs the offline `gh actions-lock --verify-local`
  when a commit touches `.github/workflows/` or `.github/actions/`. It checks coverage only, not
  provenance, and it needs the extension installed (`gh extension install github/gh-actions-lock`).
- The two same-repository actions are referenced as `uses: $/.github/actions/verify-generated-files`
  and `uses: $/action/locked-files`, the form `gh actions-lock --migrate-local-actions` writes
  (#1031). The tool follows that form and treats it as pinned to the calling commit, so a `uses:`
  step either action gains is locked like any other; under `./` it was not followed at all. The
  published path consumers use, `PIsberg/vibetags/action/locked-files@<tag>`, is unchanged.
- Known gap: `ossf/scorecard-action` runs a container image pinned by tag, not by digest, which
  the lockfile cannot cover (#1030, blocked upstream).
- Blocking at run time is a separate repository policy, **Require lockfile** (Settings → Actions →
  Policies). This workflow does not depend on it.

## 15. Pin Report (`pin-report.yml`)

Dependabot proposes bumps for the Maven and npm pins it can see. It never sees the toolchain
properties (Gradle, Kotlin, Groovy, Scala, Node, the publishing Maven, `gh-actions-lock`,
`foojay-resolver`, Lombok, MapStruct), and it ignores the two mirrored pins it could see
(`ksp.version`, `maven-compiler-plugin.version`). `tools/bump-dependencies.sh` reports all of
them, but only when someone runs it, so this workflow runs it every Monday and keeps one open issue,
`[P4] Pins with a newer stable release (weekly report)`, listing every `<- update` line: created
when a pin is behind, rewritten while one stays behind, closed with a comment when none is. A pin
whose release feed did not answer is listed as not checked. The script exits 2 when the parent gains
a property its table lacks, and that fails the job rather than reporting nothing.

The job token can write issues and nothing else, and the workflow starts only on its schedule or by
hand, never from a pull request, so no branch code runs with that token. `PinReportWorkflowTest`
pins both, and that the workflow still reads the marker the script prints (#1135).

---

## Known flake: an artifact Central has is reported missing

A job occasionally fails resolving a plugin or library that is on Maven Central: Maven says
`Could not find artifact <coordinates> in central` or `status code: 429`, Gradle `Could not find
<coordinates>` with `repo.maven.apache.org` in the searched locations (#1041). Central answers 429
when about thirty jobs ask it for the same files at once, so the cure is asking less.

Every job in `build.yml` that resolves from Central, the Jazzer job in `fuzz.yml` and the CodeQL job
restore the repository through `.github/actions/maven-cache`:

- **One cache per job.** The key is `maven-<os>-<job id>.<hash>`, over the poms and Gradle build files
  outside `target/`, plus the `key-file` of a job that resolves a version no build file names
  (`corpus`, `diagrams`, `jazzer-smoke`). A hit on the exact key is never saved again, so with one
  key for every job the first to finish decided what all of them restored. The Jazzer job never
  reaches `process-test-classes`, so its cache lacked `async-test-agent`, and 16 of the 25 job
  failures between 2026-12-03 and 2026-12-18 were a job fetching that one artifact right after a
  cache hit.
- **Fallback on a miss:** the job's own newest cache, then `build-maven`'s, then any for the OS, so a
  pom change downloads only what changed. A cache is found by its path list as well as its key, so
  `build-gradle`, which caches more paths, falls back to its own only, and starts cold until `main`
  has saved one. Any edit to the path list starts every job cold once.
- **Only `main` saves**, from the JDK 21 leg where there is a matrix, and only when the job succeeds.
  A pull request's cache is readable by that pull request alone, and a set of them per bump would
  push `main`'s out of the 10 GB quota. A pull request that changes a pin therefore downloads the
  changed artifacts on every push until it merges.
- **`build-gradle` keeps `~/.gradle`'s modules and wrapper in the same entry.** Its builds resolve
  through `mavenLocal()`, so each repository holds only what the other lacked, and one restored
  without the other is incomplete. `setup-java`'s `cache: gradle` also hashed only the Gradle files,
  while the versions are in `vibetags-parent/pom.xml`.
- **`se/deversity/vibetags` is deleted after each restore:** every job installs it from the checkout.
  Until 2026-12-18 a `!` path was meant to keep it out of the cache and did not (actions/toolkit#713).
  A job that forgets to install a module fails only while the version in `vibetags-parent/pom.xml` is
  unpublished; after a release it resolves the published jar from Central instead.

`MavenCacheWiringTest` pins the wiring. `demo.yml`, `mutation.yml`, `nightly-perf.yml` and
`publish.yml` keep `cache: maven` and share its one key. Any of them can be the one that saves it,
`nightly-perf` on its Monday schedule included; they are left alone because none of them runs on a
pull request or failed a run between 2026-11-28 and 2026-12-18. `codeql.yml` was the fifth until it
was answered 429 for `maven-clean-plugin` right after a hit on that key, on 2026-12-19 (#1358).

- **Rule:** when a failed job's only error is that message for an artifact Central serves (open
  `https://repo.maven.apache.org/maven2/<group path>/<artifact>/<version>/` to check), rerun the job.
- If it still happens more than about once a week with the shared cache in place, reopen #1041 with
  the run ids.

---

## How the build verifies the annotation processor

The non-obvious part of `build.yml` is that the example project is the test fixture for the processor:

1. Some of the library's own tests are pure JUnit and never invoke `javac` — they assert classes, methods, and parsing logic in isolation. Most are not: 132 of the 307 test classes drive a compiler round-trip (counted 2026-09-26 as the classes using `ProcessorTestHarness` or a `JavaCompiler`), which is why they dominate the suite's runtime and why the fast/e2e split (below) is drawn on cost.
2. The integration and end-to-end tests compile annotated fixture sources in-memory via `ProcessorTestHarness`; they do not read `examples/basic/` (the `-Drun.integration.tests=true` gate that once tied them to it was dropped in 2026-04). Most of them are tagged `@Tag("e2e")`, so they run under `mvn test -Pe2e` — which CI does on every leg — rather than under a plain local `mvn test`. See `docs/TESTS.md`.
3. `reset-ai-files.sh` is what makes step 14 a meaningful test: without it, the verification steps would pass even if the processor wrote nothing, because the files would still hold content from a previous run.
4. The `@AIAudit` grep step exists because "file is non-empty" is too weak — a partially broken processor can still emit headers and frontmatter.

Maven, Gradle, and the Windows/macOS `cross-platform` job all call the same `.github/actions/verify-generated-files` composite action, so any platform-specific or OS-specific output difference (e.g. a Gradle-only file path bug, or a Windows CRLF regression) is caught.
