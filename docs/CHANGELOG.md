# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

A refactor that changes no output goes under `### Refactored`, between `### Changed` and
`### Fixed`, so `### Changed` lists only what acts differently in a consumer's build (#1245).
`ChangelogUnreleasedSectionsTest` checks the Unreleased section's headings and their order.

## [Unreleased]

### Added

- **Outputs for four more tools, and the missing ones for five VibeTags already covered.** The
  2027-01 audit read each vendor's own documentation or source for every path; of the tools, only
  Antigravity's CLI was run. Each
  is a file-presence opt-in like the rest, and each vendor's statement is in
  [PLATFORMS.md](PLATFORMS.md#outputs-added-by-the-2027-01-audit).
  - CodeBuddy: `CODEBUDDY.md` and `.codebuddy/rules/`.
  - Qoder: `.qoder/rules/`.
  - OpenHands: `.openhands/skills/`.
  - GitLab Duo Code Review: `.gitlab/duo/mr-review-instructions.yaml`, merged across a reactor.
  - Qwen Code: `.qwen/rules/`. `QWEN.md` collapses to an index beside it, as `CODEBUDDY.md` does beside
    its directory.
  - Cursor Bugbot: `.cursor/BUGBOT.md`. Bugbot does not read `.cursor/rules/`.
  - Tabnine CLI: `TABNINE.md` and `.tabnineignore`. Kiro: `.kiroignore`. Gemini CLI: `.geminiignore`.
- **`.agents/rules/`, `.kiro/steering/`, `.qoder/rules/` and `.openhands/skills/` get an always-loaded
  `+vibetags-safety.md`**, as `.clinerules/` has. Their rule files load once a matching file is open,
  so a project on the directory alone had no locked-file guardrail in front of the agent before that.
  The file only names `GEMINI.md`, `AGENTS.md`, `CLAUDE.md` or `.cursorrules` when VibeTags writes one
  the same tool always loads.
- **CodeRabbit version 3 gets the guardrails too (#1370).** A version 3 `.coderabbit.yaml` has no place
  for path instructions, which are Markdown documents there. Create
  `.coderabbit/instructions/vibetags.md` and the next build fills it; version 2 projects can use it
  instead of the block in `.coderabbit.yaml`. Build before you commit it, because CodeRabbit stops the
  review on an empty document. The document takes 20,000 characters, so in a large project guardrails
  are left out, never one of the six safety annotations while another can go instead. Its last line and a
  warning on every build say how many (`validation.guardrails-left-out` in the log). See
  [PLATFORMS.md](PLATFORMS.md#coderabbit-two-places-and-a-20000-character-limit).
- **A rule file over Qoder's 8 KiB gets the build warning** Devin Desktop's and Antigravity's already
  get. Antigravity's safety file is measured too.

### Changed

- **The safety file in `.agents/rules/` and `.kiro/steering/` tells the agent to open the rule files
  (#1369).** Antigravity CLI 1.6.5 never loaded a `trigger: glob` rule, whatever its pattern, and Kiro
  CLI's V1 and V2 engines skip `fileMatch` files, so a class's own rules did not reach the agent there.
  Both load the safety file, which now says where a class's rule file is and that the agent has to open
  it before changing the class; with a `.vibetags-roles` file it lists the classes with their role
  files. In Antigravity CLI the agent opened the rule file in 7 of 7 runs, against 0 of 3 before.
- **A reactor's safety file says where the other rules are once**, after the modules' locks, instead of
  once per module.
- **`llms.txt` and `llms-full.txt` name no product in their header (#1371).** They still said Windsurf
  Cascade, Claude 4.6 and Gemini 1.5 Pro. Every generated copy changes on the next build, by that one
  sentence. Two hand-drawn diagrams said the same and were redrawn.
- **Kiro steering files load with the file they are about.** They had no front matter, which Kiro
  reads as `inclusion: always`, so every element's rules were in every request. They now carry
  `inclusion: fileMatch`. The first build after upgrading rewrites the header of every rule file in
  `.kiro/steering/` and keeps text outside the markers. Kiro CLI's V1 and V2 engines do not load
  `fileMatch` files by themselves and get the safety file only.
- **Devin Desktop and Windsurf rule files quote their `globs:`**, as Devin's docs now do. A bare value
  that starts with `*` is an alias to a YAML parser.
- **Pins moved to their latest stable release (#1282).** `logback` 1.6.8 to 1.6.10,
  `async-test-lib` 1.15.3 to 1.16.0, `ksp` 2.3.14 to 2.3.16, `kotlin-stdlib` 2.4.21 to 2.5.0, `ecj`
  3.46.100 to 3.47.0, `maven-surefire-plugin` 3.6.1 to 3.7.0, `build-helper-maven-plugin` 3.8.0 to
  3.9.0, `pitest-maven` 1.30.2 to 1.31.0, `error-prone` 2.53.0 to 2.54.0, `gradle` 9.9.2 to 9.9.4,
  `kotlin` 2.4.21 to 2.5.0, `groovy` 6.0.0 to 6.0.1, `publish-maven` 3.10.2 to 3.10.3, `node`
  26.13.1 to 26.15.1. No generated file moved. Verified on JDK 25 with the full suite, the BOM,
  CLI, KSP and load-test builds, the Gradle build of the processor, the basic, Kotlin, Kotlin KSP,
  Groovy and Scala examples, and the ECJ degradation check. `kotlin-stdlib.version` is now
  documented as at least what KSP's API declares, which is how it has been bumped since 2.4.20; the
  comment said it matched.
- **Every pin moved to its latest stable release again, 2027-01-02.** `async-test-lib` 1.16.0 to
  1.17.0, `maven-source-plugin` 3.4.0 to 3.5.0, `flatten-maven-plugin` 1.10.1 to 1.10.2, `pmd` 7.30.0
  to 7.31.0, `maven-enforcer-plugin` 3.7.0 to 3.8.0, `pitest-maven` 1.31.0 to 1.31.1, `groovy` 6.0.1 to
  6.0.2, `mapstruct` 1.6.3 to 1.7.0. Actions: `harden-runner` 2.24.1, `setup-node` 7.2.0,
  `claude-code-action` 1.0.298, `codecov-action` 7.2.0, `gradle/actions` 6.5.0, `action-gh-release`
  3.1.1. CLIs and hooks: `claude-code` 2.1.358, `codex` 0.180.0, `gitleaks` 8.30.1. No generated
  guardrail file moved. Verified on JDK 25 with the full suite, the BOM, CLI, KSP and load-test
  builds, the Gradle build of the processor, the basic, Kotlin, Kotlin KSP, Groovy, Scala and
  processor-compat examples, the ECJ degradation check and the self-check.
- **PMD analyses the Maven modules as Java 21, the release they compile to.** Nothing told it a version,
  so it assumed the newest it knows, Java 27 in 7.31.0, and resolved types against an older JDK's
  platform; 7.31.0 is the first release to warn about that. No violation was added.
- **Jazzer and code-karta are defined in the parent pom.** Their versions were literals in
  `fuzz.yml` and `tools/generate-architecture-diagrams.sh`, where neither Dependabot nor the weekly pin
  report looks: `jazzer-api` was at 0.24.0 under a 0.30.0 fuzzer, and code-karta at 0.1.0 with 0.5.0
  out. Both now have a `version-mirrors.txt` row and a line in `tools/bump-dependencies.sh`. code-karta
  0.5.0 redrew the five parsed diagrams: nested types are drawn under their own names, JDK types are
  gone, and the sequence diagram's participants are covered by the drift gate for the first time.

### Refactored

- **doctor's Kotlin value-class scan is nine classes instead of one.** `KotlinValueClassScan` was the
  most complex code outside the processor: 1,176 lines and seven methods over the quality gate's
  cognitive-complexity threshold of 15, the worst at 64. Reading the text (`KotlinText`), walking the
  declarations (`KotlinDeclarationWalk`), knowing which body they are in (`KotlinBodies`), weighing
  what each one loses (`KotlinLosses`), resolving a name (`KotlinTypeNames`) and saying why kapt drops
  a declaration (`KaptLoss`) are now separate, and no method is over the threshold. No finding
  changed: the old and new scan agree on 266,039 sources mutated from this repository's Kotlin, and on
  300,000 more after the walk itself was split. The
  measurement that found it, the first one of the CLI and KSP modules, is in
  `docs/analysis/2026-12-19-complexity-cli-ksp.md`.
- **The CLI has no method over the complexity threshold left.** `init`, `doctor --context` and the
  argument dispatch are split into the steps they already had, and doctor's reading of the build files
  is its own class, `BuildWiring`. What each prints is pinned line by line and did not change.
- **The KSP range scan is two classes.** `KotlinCursor` steps over comments, strings and character
  literals; `KotlinExtent` decides where a declaration ends. Same ranges in `.vibetags-locks` as
  before, on 72,661 real and mutated Kotlin texts.
- **The KSP stub builder is split by what it builds.** `StubBuilder` walks files and classes;
  `FunctionStubs`, `PropertyStubs` and `SupertypeStubs` build what it finds, and `JvmTypes` has its two
  long methods split. No method in the CLI or KSP modules is over the complexity threshold any more.
  The stub model is identical for every element of the three Kotlin fixtures, and `StubModelTest` now
  holds one of them to a recording.
- **doctor's `--classpath` scan is three classes.** `JvmInlineClasses` walked jars and directories and
  also decoded the class-file format. It keeps the walk; `ValueClassFile` reads one class file and
  `ConstantPool` its names. The old and new reader agree on 100,000 mutated kotlinc class files, names
  and messages alike, and `JvmInlineClassesTest` now covers the format on its own.
- **doctor's build reading is split by what it reads.** `BuildWiring` asked whether the file was a
  `pom.xml` in six places. `MavenPom` and `GradleBuild` now each read their own kind behind `BuildFile`,
  `BuildModules` finds the modules, and `BuildWiring` keeps the verdict. The report is identical on
  20,000 generated Maven and Gradle builds.
- **`DoctorCommand` runs the checks and no longer holds them.** `GroovyFieldScan` finds the guardrails
  groovyc drops, `ProjectSources` decides which files are the project's own, and `GuardrailTargets`
  reads what each annotation can sit on. The report is identical on 15,000 generated projects, and
  `GroovyFieldScanTest` covers the Groovy check on its own.
- **The KSP type renderer only renders.** `JvmTypes` also held the table of Java names (`KotlinNames`),
  the lookups of the `kotlin.jvm` wildcard annotations (`JvmAnnotations`), the type parameters in scope
  (`TypeScope`) and the rule for an argument's wildcard, now in `Wildcards` with the others. The stub
  model is identical on 60 generated Kotlin files with 17,799 methods.

### Deprecated

- **Continue's `.continue/rules/` and `.continueignore`.** Cursor acquired the company, its documentation
  is gone and the repository is read-only after a final 2.0.0. Both are still written, with a build
  warning that names `.cursor/rules/` and `.cursorignore`, and go in the next major version (#1084).

### Fixed

- **Antigravity discarded every rule file VibeTags wrote.** Its rules page now says a file in
  `.agents/rules/` with no front matter is silently discarded, and VibeTags wrote none. Each file opens
  with `trigger: glob`, its quoted `globs:` and a `description:`. The first build after upgrading adds the
  header to existing files and keeps text outside the markers.
- **A CodeRabbit instruction stays under the 20,000 characters CodeRabbit accepts.** A project of a few
  hundred annotated elements passed that, which makes the configuration invalid; this repository's own
  `examples/basic` had 23,720 bytes in its `.coderabbit.yaml`. The text is now divided into several
  `path_instructions` entries for the same files, with every guardrail in one of them.
- **CodeRabbit applies the guardrails to Kotlin, Groovy and Scala files.** The entry's glob was
  `**/*.java`, so a guardrail in another language was written and never used. It is now
  `**/*.{java,kt,groovy,scala}`.
- **The CodeRabbit block no longer disables a `version: 3` configuration.** The block is version 2, and
  CodeRabbit drops a version 3 file that has keys it does not know, so opting in cost a project its
  whole review configuration. VibeTags leaves such a file alone, warns on every build, logs
  `platform.skip`, and `vibetags doctor` explains it or, when an earlier build's block is still in the
  file, reports it as a problem. With `.coderabbit/instructions/vibetags.md` in the project nothing is
  missing, and only an old block is still reported. A GitLab Duo file with an `instructions:` list of its own gets the
  same treatment.
- **The `vibetags-usage` skill no longer tells you to create `DESIGN.md`.** VibeTags has no such output.

- **A CI cache hit no longer leaves a job short of artifacts (#1041).** The shared Maven cache had one
  key for every job, and a hit on the exact key is never saved again, so the first job to finish
  decided what all of them restored. That was the Jazzer job, which never resolves
  `async-test-agent`: 16 of the 25 job failures between 2026-12-03 and 2026-12-18 were a job fetching
  that one artifact from Maven Central after a cache hit and being answered 429. Each job now has its
  own cache, saved only on `main`. `build-gradle` keeps `~/.gradle`'s modules in the same entry
  instead of `setup-java`'s Gradle cache, whose key no version bump changed, and the Maven that the
  bundle check runs is downloaded into the cached repository instead of on every run. A restored
  older build of this repository's own artifacts is now deleted; the exclusion meant to keep it out
  of the cache never worked.
- **A KSP lock range no longer runs into the next declaration (#1326).** A declaration without a body
  that was followed by a KDoc or a block comment got the next declaration's lines too, because the
  `/` of the comment was read as a division. `action/locked-files` then reported an edit of the
  neighbour as a change to the locked element. Comments are now removed before a line is judged, and
  a quote or brace in a backticked name no longer counts as one.
- **A KSP lock range includes annotated and block-bodied accessors (#1332).** `@AILocked get() = ...`
  on the line after its property was left out of the property's range, so the line the lock is
  written on was not protected; so was a setter after a getter with a `{ }` body. The range of a
  property, and of a locked accessor in it, now runs to the last accessor.
- **The KSP front end spells parameter types as the Kotlin compiler does (#1330).** An element's path
  includes its parameter types, so a function with one of these shapes had another path under KSP
  than under kapt: a generic type alias (the path named the alias's own type variable), a nullable or
  generic value class, `Array<in T>`, nested generics, an enum or `Any` as a type argument, `Nothing`,
  and `@JvmSuppressWildcards` on a property or with `false`. **Migration:** such a path changes in the
  generated files on the next build. A test now compares 70 signatures with those kotlinc writes.
- **doctor follows a Maven module's parents (#1322).** A module that inherits the processor from a pom
  between it and the root was reported as unwired, with exit code 1. doctor now reads the `<parent>`
  chain the way Maven resolves it: through `relativePath`, and only when the pom there has the
  parent's `artifactId`.
- **doctor reads a class whose header contains a brace (#1317).** A `{` in the supertype's arguments or
  in a delegate (`class A : B({ 1 })`, `class A : B by c { 1 }`) was taken for the class body, so a
  guardrail that kapt drops inside the real body was not reported.
- **A guardrail on a member that returns `kotlin.Result` is reported as dropped (#1335).** The compiler
  mangles the name of such a member (`load-d1pmJ48`), so it has no Java stub. doctor did not say so for
  a kapt build, and the KSP front end wrote a path kapt never would; it now leaves the member out with
  the same warning as for any other value class. Put the guardrail on the class or add `@JvmName`.
- **A KSP lock range covers wrapped lists (#1327, #1328).** The range of a class ended at a line break
  around a comma in its supertypes, before the class body, and the range of a constructor property
  ended at the first line of type arguments that wrap.
- **The KSP front end places a guardrail on a delegate, and reports the accessor ones it drops (#1331).**
  `@delegate:AILocked` went nowhere; it is now on the delegate's field. A guardrail on a private
  setter, or on an accessor of a private, `const` or `@JvmField` property, is still dropped, but with
  the warning every other dropped guardrail gets.
- **doctor reads a one-line Gradle `dependencies` block (#1323).** `dependencies { compileOnly("...") }`
  was reported as a build without the annotations, with exit code 1.
- **Kotlin's bracketed annotation list is read (#1318).** doctor did not see the guardrails in
  `@[AILocked AIAudit]` or `@get:[...]`, and a KSP lock range did not start at such a line.
- **doctor reads the parameters after a comparison in a default value (#1320).** In
  `f(a: Boolean = 1 < 2, id: Id)` the `<` hid `id`, so a guardrail kapt drops was not reported.
- **doctor reads on after a raw string that ends in a quote (#1319).** The fourth quote of
  `"""x""""` was taken for the start of a new string, which hid the rest of the line.
- **`vibetags init` reports what it created when a later key fails (#1324).** A file that could not be
  written ended the command, so files it had already created were never named. The key now counts as
  refused, the remaining keys are still handled, and the exit code stays 1.
- **The KSP front end keeps a guardrail on a private accessor (#1337).** kapt has a method for a private
  getter or setter that is written with a body or belongs to a delegated property. The KSP front end
  now has it too; only an accessor the compiler does not write is reported as dropped.
- **The KSP front end names a written setter's parameter as the source does.** A guardrail on `v` in
  `set(v) { ... }` had the path `setX(int)#p0`; kapt's is `setX(int)#v`. A private member of an interface
  no longer gets a copy on `DefaultImpls`, which kapt does not write either.
- **doctor no longer reports a guardrail on a Groovy class with a modifier (#1352).** A guardrail above
  `abstract class`, `final class`, `static class` or `public class` was reported as one on a field
  groovyc drops, with exit code 1, although types reach the processor. So was one on a method whose
  `reason` contains a `)`, and one quoted in a `'''` string. The scan now reads the source with its
  comments and strings blanked, and steps over the modifiers.
- **doctor finds a Groovy field guardrail however it is written (#1353).** One with its arguments on
  several lines, or after a comment on the same line, was not reported. The finding also names the
  field alone now: `String a;` was reported as `a;`, and `String a, b` as `b`.
- **doctor no longer calls a single build wired on the strength of a comment (#1341).** In a build with one
  build file, the processor and the annotations counted when they were commented out, or only listed in
  `<dependencyManagement>`, where they wire nothing. Both checks now read the file as the module-by-module
  check does. A build like that gets exit code 1.
- **doctor reads comments in a Gradle build as Gradle does (#1344).** A dependency or an `include` inside
  `/* ... */` counted as written, and the `//` of a URL hid the rest of its line.
- **doctor checks the sources of a Gradle root project that also includes modules (#1342).** Only the
  included modules were read, so a root using the annotations without the processor went unreported.
- **doctor follows a Gradle module to its `projectDir` (#1343).** It looked in the default directory, found
  nothing and said no more. It now reads `project(':app').projectDir = file('apps/app')` and the
  `File(settingsDir, ...)` form, and prints a note for each listed module that has no directory.
- **doctor reports a module name that is not a path instead of ending with an exception (#1345).**
- **doctor `--classpath` reads on past a damaged jar entry (#1338).** One entry that could not be
  decompressed ended the jar, so every value class after it was missed, and the finding blamed the whole
  jar. It is now one unreadable class file, as in a directory.
- **doctor says why a class file that ends early could not be read (#1339).** The reason was printed as
  `(null)`.
- **doctor reads Kotlin names in backticks (#1347).** A brace in one (``fun `a { b`()``) was taken for a body,
  so a guardrail kapt drops from a later member of the class was not reported, and neither was one on a
  function that writes its value class as `` `Id` ``. The suggested `@JvmName` leaves the backticks out.
- **doctor reads a guardrail written on a Kotlin property accessor (#1348).** `@AILocked get() = ...` is now
  reported like `@get:AILocked` on the property, the setter and its parameter likewise, and a
  `@JvmName` on the accessor now silences the finding, since it keeps the method.
- **doctor knows Kotlin context parameters (#1349).** `@AILocked context(c: Ctx) fun f(id: Id)` was not
  reported, nor a function or property whose context parameter is the value class.
- **doctor reads a Kotlin type past its annotations (#1350).** `id: @Foo Id` was not recognised as a value
  class; nor was an annotated receiver or return type.
- **The KSP front end spells a generic value class with a projection as the compiler does (#1355).** A value
  class is replaced by what it holds, and kotlinc then ignores a projection written on it: `OfIn<out Animal>`
  is `In<? super Animal>` and `OfInv<out Animal>` is `Inv<Animal>`, where the KSP path had
  `? extends Animal` in both. A star stands for the parameter's bound, and an `Array<T>` held by a value
  class is an array of that bound (`Object[]`). **Migration:** the element path of a method with such a
  parameter changes in the generated files on the next build, to the one kapt writes.
- **The CodeQL job has its own Maven cache (#1358).** It shared `setup-java`'s key with four other
  workflows, and a hit on it lacked the plugins the build needs, so Maven Central answered one run 429.
  It now restores through `.github/actions/maven-cache` like the jobs in `build.yml`.

## [1.5.0] - 2026-12-01

**Upgrade note: no generated file moves.** The consumer sweep built five downstream repositories at
1.5.0 and compared them with the same builds at 1.4.2, the last version on Maven Central.
skill3's generated files are byte-identical to its 1.4.2 build; async-test-lib's only change from
its 1.4.1 pin is the `~roots=` sidecar line 1.4.2 introduced; blindbean, codekarta and
common-license-lib's generated files did not move. All five compile and generate on 1.5.0.
blindbean's test suite fails identically on its 1.4.2 pin and on 1.5.0 (270 run, 2 failures, 60
errors), every one of them its own native FHE library failing to load, which is not VibeTags.

**Load tests.** Measured on an i7-1260P with Oracle JDK 25.0.5.1, cap `-Dstress.max.classes=1000`.
Earlier baselines used Temurin 26, so only the same-session comparison below compares across
versions.

- **Allocation, 1.4.2 against 1.5.0 back-to-back, alternating versions (1.4.2, 1.5.0, 1.4.2,
  1.5.0) and switching only `-Dprocessor.version`:** `MemoryVolumeStressTest`'s overhead rises by
  315 KB (+0.84 %) at N=100, 773 KB (+0.60 %) at N=500 and 989 KB (+0.41 %) at N=1000. Two runs of
  one version agreed to within 0.41 % at N=100 and 0.26 % at N=500 and N=1000, and the harness has
  historically reproduced to 0.6 %, so the claim is a small increase of about 1 MB at N=1000, not
  a regression worth chasing and not "unchanged". It was not bisected. The overhead column includes
  javac's own annotation-processing tax, so the absolute figures are not VibeTags' cost; the
  difference is.
- **`OutputSize(B)` is byte-identical to 1.4.2** at every N (14 180 / 101 297 / 495 657 / 988 898),
  measured with `AnnotationVolumeStressTest` on both versions in the same session: the 56 refactors
  under Refactored render exactly what they rendered before.
- **Wall-clock and JMH are a single run each and are not compared with anything.** The one timing
  result that does not depend on that is the cache-hit ratio in `WriteCacheHitBenchmark`: a cache
  hit costs 16.6 us/op against 275 us/op without the cache at the small size, and 834 against
  4 758 us/op at the large one.
- **Skipped, not passed:** the cap leaves N=5000 and N=10000 unmeasured (`Tests run: 13,
  Skipped: 4`), and `ProcessorTaxStressTest`, `IncrementalRebuildStressTest`,
  `PlatformBreadthStressTest`, `AnnotationBreadthStressTest`, `SignatureCaptureStressTest` and
  `TestingMdRoutingStressTest` were not run.

### Added

- **A weekly report of pins with a newer stable release (#1135).** `.github/workflows/pin-report.yml`
  runs `tools/bump-dependencies.sh` every Monday and keeps one open issue listing what it reports:
  created when a pin is behind, rewritten while one stays behind, closed when none is. Dependabot
  never sees the toolchain pins and ignores the two mirrored ones, so until now they were reported
  only when someone ran the script. The job's token can write issues and nothing else, and the
  workflow starts only on its schedule or by hand; `PinReportWorkflowTest` pins both.

- **A quality gate on new code.** Sonar's "Sonar way for agentic AI" conditions, measured on what a
  pull request adds with the build's own tools: at least 80% of new executable lines covered by
  the full suite, at most 3% of new lines in a CPD clone, and no method new over
  `CognitiveComplexity` 15 or `NcssCount` 60, or made worse, compared with the same sources at
  the base. Reliability, security and dependency risk stay with the build's analyzers and
  `dependency-review.yml`. It runs on the JDK 21 leg of `build-maven` for pull requests, and its
  own 16 tests on every event. `tools/quality-gate/README.md` says what each condition measures.
  Its first run, against `main` with this changelog's six refactors as the new code, measured 98.3%
  coverage and 0% duplication, and failed `WriteCache.HeaderReader#read` at cognitive complexity
  26, which now reads its headers from a table. The Codecov patch comment, which still cited a 90%
  floor that `target: auto` had replaced, now points at the gate. Run once on all of the
  processor's code it measured 95.6% coverage, 0% duplication and 89 complexity findings in 82
  methods, recorded in `docs/analysis/2026-11-22-quality-gate-whole-code.md`.

### Changed

- **flatten-maven-plugin 1.9.0 -> 1.10.1 (#1206).** 1.10.0 moved the flattened POM from beside each
  module's `pom.xml` to `target/.flattened-pom.xml`, so `build-central-bundles.sh` found no POM and
  the Central Bundle Shape check failed on the Dependabot bump. The script now reads it from
  `target/`. The published POMs are unchanged: the check compares each bundled POM's coordinates,
  name, description, licenses and developers as before.

- **Dependabot no longer opens bumps that cannot pass (#1038).** Its Maven entry now ignores the
  KSP artifacts and `maven-compiler-plugin`, the two pins it can see whose versions are also copied
  into files it does not edit (the kotlin-ksp example, README snippets, the example poms). Each such
  bump arrived with `BuildVersionParityTest` red in every Maven and Gradle job until the copies were
  synced by hand: #1024 and #1092, both `ksp.version`. `tools/bump-dependencies.sh` reports both
  pins and `tools/sync-version-mirrors.py` writes their copies. The new `DependabotMirroredPinsTest`
  derives the ignore list from the poms and `version-mirrors.txt`, so a newly mirrored pin fails the
  build until it is ignored; it was seen failing on the four unignored coordinates before the entries
  were added. `dependabot-mirrors.yml`, which was to push the synced copies with a GitHub App token,
  is removed: the App was never created, so on #1092 it ran and pushed nothing.
- **Dependency bumps (#1055, #1092, #1115, #1124, #1125, #1127 and the rest of the report).** From
  `tools/bump-dependencies.sh` and the registries, one commit each: logback 1.6.7 -> 1.6.8,
  async-test-lib 1.14.2 -> 1.14.3, KSP 2.3.13 -> 2.3.14 (its API still declares kotlin-stdlib 2.4.0,
  so `kotlin-stdlib.version` stays), exec-maven-plugin 3.6.4 -> 3.7.0 (needs Maven 3.9.0, already
  required), Error Prone 2.52.0 -> 2.53.0, NullAway 0.14.3 -> 0.14.4, Gradle 9.9.1 -> 9.9.2, the
  publishing Maven 3.10.0 -> 3.10.2 (SHA-512 from apache.org, matched against the archive on Maven
  Central), Node 24.22.0 -> 26.13.1 (the current LTS), gh-actions-lock 0.4.1 -> 0.5.1,
  claude-code-action 1.0.276 -> 1.0.286, `@openai/codex` 0.167.1 -> 0.171.0 and
  `@anthropic-ai/claude-code` 2.1.326 -> 2.1.330. Verified locally on JDK 25 with the full
  processor suite (`-Pe2e`, 4,429 tests), the KSP front end (47 tests), the BOM, CLI and load-tests
  builds, `vibetags`'s Gradle build and the kotlin, kotlin-ksp, groovy, scala and basic examples.

### Refactored

- **Transitive guardrails moved out of `AIGuardrailProcessor` into `TransitiveGuardrails`.** The six
  settings (`.vibetags-manifest` and its origin, the `.vibetags-transitive` reader, the advisory
  cap, the manifest directory and the explicit package list) and the steps over them (reading the
  options, scanning each live round, applying the inherited rules under the cap, publishing this
  build's manifests) were processor fields and five processor methods. `TransitiveGuardrails`
  holds them; the processor calls `configure`, `scanRound`, `applyTo` and `publish` where it called
  its own methods. `generateFiles()` is byte-identical (sha1 of the method text 800e3ba0); its
  `.vibetags-locks` range moves from 1222-1499 to 1069-1346. No generated file changes.
  `AIGuardrailProcessor` goes from 2,452 to 2299 lines. `TransitiveOrchestrationEndToEndTest` (7) came
  first and passed on the old processor, with a spaced explicit package list added to
  `TransitiveGuardrailLifecycleE2ETest`. Eight deliberate breaks: six turned a test red. A relative
  manifest directory resolved against the JVM's working directory passed until a case gave one,
  and stripping the package list is redundant with the reader's own strip.

- **The parse and render of a Markdown body moved out of `MarkdownSectionMerge` into
  `MarkdownOutline`.** Reading a rendered body into its lead and its sections keyed by heading path
  (#1190), each a list of paragraphs and bullets with their blank-line counts, and writing such an
  outline back were half of the merge class beside the merge policy (the tail, the fold, the
  intro and closing rules, where a new section goes, #1192). `MarkdownOutline` holds the model;
  the merge keeps every decision. No generated file changes. `MarkdownSectionMerge` goes from 510
  to 355 lines. `MarkdownSectionMergeRoundTripTest` (5) came first and passed on the old code: every
  committed aggregate of the 14 renderers that merge through it, merged with itself, comes back
  byte for byte, as do eight edge shapes. `MarkdownOutlineTest` (10) reads the outline directly.
  Ten deliberate breaks each turned one red; closing deeper headings showed only once a case opened
  a heading below the closed one.

- **Whether a file found current may be recorded in the write cache moved out of
  `GuardrailFileWriter` into `CurrentFileRecord`.** The decision `noteCurrent` made from two stats
  and the length of the text compared (record it, or record a failure because the file was replaced
  between the stats, #1145, or is too recent to tell from another write of its size, #1211), the
  racy-clean windows and the UTF-8 length are now a pure `CurrentFileRecord.judge`; the writer
  takes the stats and acts on the verdict. No generated file changes. `GuardrailFileWriter` goes
  from 1202 to 1120 lines. `GuardrailFileWriterCurrentFileRecordTest` (8) came first and passed
  on the old code through the real writer and cache, with mtimes set rather than waited for;
  `CurrentFileRecordTest` (8) drives every branch with stats built by hand, so the A-B-A
  replacement of #1145 is a case rather than a timing. Eight deliberate breaks each turned one red.

- **The text of a marker write and of a block removal moved out of `GuardrailFileWriter` into
  `MarkerBlockText`.** What a marker file should hold once this round's rendering goes in (the block
  replaced, a block that lost its end repaired, a legacy pre-marker file upgraded, or the block
  appended, with the rendered front matter put in place) and what is left once a block is taken out
  of a granular rule file were computed inside `MarkerWrite` and the cleanup, beside the reads,
  writes, warnings and log events. `MarkerBlockText` holds the text, with no I/O; the writer keeps
  every decision, message and event. No generated file changes. `GuardrailFileWriter` goes from
  1,335 to 1202 lines. `GuardrailFileWriterBlockTextTest` (47) came first and passed on the old
  code, byte for byte on real files; `MarkerBlockTextTest` (13) calls the class directly. Fourteen
  deliberate breaks each turned one red. Pinning the removal found #1276: the text left after a
  block is taken out is trimmed whole, so the first hand-written line loses its indentation.

- **The early exit's state and rules moved out of `AIGuardrailProcessor` into `EarlyExit`.** The
  first round's source digest, whether it matched, how many rounds had sources and what validation
  printed while they were live were six processor fields; deciding the skip (#834), reading back the
  recorded diagnostics (#856), comparing the record with the root's sidecars and cached files, and
  the six conditions under which a completed generation is recorded as skippable were five processor
  methods. A package-private `EarlyExit` now holds both. The processor keeps what only it knows:
  which options rule the exit out (`earlyExitAllowed`), what the digest is taken over
  (`digestOf`), and the diagnostics a skipped build still raises (`finishUnchangedBuild`).
  `generateFiles()` is byte for byte the same; `.vibetags-locks` moves its range up 129 lines.
  No generated file changes. `AIGuardrailProcessor` goes from 2,586 to 2452 lines.
  `SourceDigestRecordEndToEndTest` (4) came first and passed on the old code: a compilation with a
  second round of sources is not recorded, sources that appear after a skipped round end the skip
  and the record, an undecodable recorded diagnostic is not used, and a build that failed is not
  recorded; three deliberate breaks in the old processor each turned one red. `EarlyExitTest` (28)
  then turns each condition off alone, which javac cannot: a build that erred never reaches the
  record end to end. Sixteen deliberate breaks: fifteen turned it red, and the sixteenth (keeping
  the diagnostics of an unvouched record) is equivalent, because `WriteCache` drops them itself.

- **The read of every sidecar under a root moved out of `ModuleSidecar` into `SidecarRootRead`.**
  What `readAll`, `peekAll` and `peekAllAfterSaving` leave out of a merge, and which of those
  files `readAll` deletes, was the nested `RootRead` plus eleven private helpers: the per-file
  verdicts (unreadable and newer-processor files skipped and never deleted, malformed, stale-format
  and departed ones dropped), the substitution of the sidecar about to be saved (#766), the region
  join the superseded rule sees, and the misread source-set rule (#1068, #1159, #1214).
  `SidecarRootRead.of` holds it now; the three reads call it as before. No generated file changes.
  `ModuleSidecar` goes from 1,699 to 1351 lines. `ModuleSidecarRootReadTest` (19) came first
  and passed on the old code. Thirteen deliberate breaks each turned it red; not joining a region's
  source sets passed until a case made the join decide which region is fresher, where both of the
  module's own sidecars were then retired.

- **The questions asked of the sidecar directory moved out of `ModuleSidecar` into
  `SidecarDirectory`.** Which modules departed (`anyStale`, `staleModulePaths`,
  `staleGranularStems`), the stamp the fingerprint short-circuit compares (`computeSidecarStamp`),
  another live module under the same id (`collidingModulePath`, #869) and the modules that last
  compiled before an opt-in (`modulesPredatingOptIn`) are each answered from a file's headers or
  bytes, without a merge, and now live together with the `modulePath` header scan and the
  three-way module-directory check they share. `ModuleSidecar` keeps one-line delegates for the
  four the processor calls, whose `generateFiles()` is locked; the diagnostics call
  `SidecarDirectory` directly. No generated file changes. `ModuleSidecar` goes from 1,908 to
  1700 lines. `ModuleSidecarDirectoryQuestionsTest` (35) came first and passed on the old code,
  then `SidecarDirectoryTest` (4). Ten of eleven deliberate breaks turned one red at once; the
  eleventh (an unsorted opt-in list) passed until a third module was added to its case.

- **The granular rule plan moved out of `GranularRulesWriter` into `GranularPlan`.** Which rule
  files a round writes and what each holds (role routing, role files sharing a sanitized stem
  (#365), stems that differ only in case or not at all (#510), the mirrored prefix and extra globs)
  was `plan` and nine private helpers and records, none of which wrote anything. `GranularPlan.of`
  now holds them; the writer writes from it and `contributionsFor` records it, as before. No
  generated file changes. `GranularRulesWriter` goes from 594 to 383 lines.
  `GranularRulesPlanTest` (10) came first and passed on the old code, then `GranularPlanTest` (4).
  Eight deliberate breaks each turned one red.

- **The text of `.vibetags-cache` moved out of `WriteCache` into `WriteCacheFile`.** The format
  version, the header prefixes, `Section` and `Entry`, the writer (`formatCache`, now
  `WriteCacheFile.format`) and the reader (`HeaderReader`, the row and path parsing, now a pure
  `WriteCacheFile.read(lines, rootDir)`) are the file's format, which every module of a reactor
  reads, possibly with another processor version. `WriteCache` keeps loading, merging on flush and
  every decision, and the file is byte for byte what it was. `WriteCache` goes from 932 to
  641 lines. `WriteCacheFlushedTextTest` (13) came first and passed on the old code, then
  `WriteCacheFileTest` (9). Eight deliberate breaks each turned one red. Writing the legacy section
  after the modules passed every older suite and was caught only by the new ones.

- **The write staging moved out of `GuardrailFileWriter` into `StagedFile`.** `stageAndMove`,
  `moveIntoAbsent`, `AppearedDuringWrite` and the POSIX mode rule (#871) put bytes on disk: a temp
  file in the target's directory, given the mode the target should keep, then moved over it, refusing
  a file that appeared after the write found none (#1087). They used none of the writer's state.
  Names and behaviour are unchanged. `GuardrailFileWriter` goes from 1428 to 1334 lines.
  `GuardrailFileWriterStagingTest` (9) came first and passed on the old code on Windows and on Linux
  (WSL), then `StagedFileTest` (8). Seven deliberate breaks each turned one red, three of them
  POSIX-only and run on Linux. Swapping the group and others read bits passed the three existing
  #871 cases and was caught only by the new ones.

- **The lean root's index pointer moved out of `ModuleSidecar` into `IndexPointer`.** The text a
  root opted into `.vibetags-root-index` writes in place of a module's embedded body, and the scan
  of the module's own opt-in files it is judged from, were `buildIndexPointer` and four helpers
  that read none of the sidecar's state. Three of the helpers looked up the same
  `GranularPairing`, which the new class now reads once. `ModuleSidecar.linkFromRoot` keeps the
  guards (never the root module, never a departed one) and stores what
  `IndexPointer.forModule` returns. No generated file changes. `ModuleSidecar` goes from
  1982 to 1907 lines. `ModuleSidecarIndexPointerTest` (19) came first and passed on the old code, then
  `IndexPointerTest` (6); seven deliberate breaks each turned one of them red.

- **A sidecar's recorded geometry moved out of `PartialRoundDetector` into `SidecarGeometry`.**
  `moduleDirOf`, `sourceSetOf` and `recordedSourceRoots` say where a sidecar's module lives. They
  read only the sidecar, and `ModuleSidecar` and `ModuleRootResolver` called into the detector for
  them, so `ModuleSidecar` and the detector depended on each other. Every caller now names
  `SidecarGeometry`; the names are unchanged and no delegate was kept. The detector goes from 513 to
  466 lines. `SidecarGeometryTest` (15) came first and passed on the old code; four deliberate
  breaks each turned it red.

- **The working-tree file facts moved out of `PartialRoundDetector` into `SourceTrees`.** The source
  root of a compiled file, its package, whether a file names the annotation package, the package a
  file declares, and which directories are build output or generated sources were ten static
  helpers and three constants. They touched none of the detector's state, and `ModuleRootResolver`
  called into the detector for two of them. The detector goes from 717 to 513 lines. Its two
  load-bearing conditions in `unreadAnnotatedSources` are unchanged. `SourceTreesTest` pinned the
  root and package rules against the detector first, then the formerly private helpers after the
  move (51 tests with the package-line cases); six deliberate breaks each turned it red.

- **The source-file naming rules moved out of `ElementNaming` into `SourceFileName`.**
  `sourceFileName`, `isKotlinStub` and the kapt and Groovy stub markers they read are now
  `SourceFileName.of` and `SourceFileName.isKotlinStub`; `AnnotationCollector` calls them directly and
  no delegate was kept. `ElementNaming` goes from 260 to 181 lines. Names are unchanged:
  `SourceFileNameTest` (20 exact names) came first and passed on the old code. Until then the rules
  were reached only through whole Kotlin and Groovy builds. Seven deliberate breaks of the moved
  code each turned it red.

- **The scanner's text fallback moved out of `MethodBodyGuardrailScanner` into `SpelledOutValues`.**
  Without the Tree API, whether a guardrail value comes from outside the round is answered from
  the round's source text (#1062). That was 215 lines of the scanner sharing two fields with the
  rest, the per-file text cache and the count. The scanner keeps one `SpelledOutValues` per
  compilation and adds what each round's `count` returns; it goes from 667 to 436 lines. Counts are
  unchanged: `MethodBodyGuardrailScannerTextFallbackTest` came first and pins the exact count for
  27 value shapes on a real javac round with the Tree API hidden. Of eight deliberate breaks of
  the moved code, three were caught only by it (the per-call reset, an unreadable file counting as
  found, a list counting when any item is spelled out). `MethodBodyGuardrailScannerTextTest` and
  `...TopLevelTest` are now `SpelledOutValuesTextTest` and `SpelledOutValuesTopLevelTest`.
  `MethodBodyGuardrailScannerValueCountTest`'s two-values case named an attribute `@AISunset` does
  not have, so it compiled with an error; it now uses `@AIContext`, and both tests fail if a
  fixture does not compile.

- **A member's signature and the annotation strip moved out of `ElementNaming` into
  `JavacSignature` and `TypeAnnotationText`.** Rendering a signature the way javac does and taking
  type-use annotations off a `toString()` fallback were two pure clusters sharing nothing with the
  rest of the class but `qualifiedName` and `simpleNameOf`. `ElementNaming` keeps the public
  helpers and goes from 520 to 260 lines. Identities are unchanged: `ElementNamingTypeUseAnnotationTest`
  (a `TYPE_USE` annotation in 13 positions, each identity exact) and `TypeAnnotationStripTest` (23
  exact strips) came first and passed on the old code. Of eight deliberate breaks of the moved code,
  seven turned them or `ElementNamingFormatParityTest` red at once; the eighth, a dropped recursion
  that only matters for a type three levels inside a parameterised one, survived until that case was
  added.

- **The granular format table moved out of `GranularRulesWriter` into `GranularFormat` and
  `CommaFreeGlobs`.** The 16 services' extensions, front-matter builders and headings, and the brace
  expansion that keeps a comma-splitting reader from cutting a glob in two (#685, #696), were the
  writer's last 210 lines and touched none of its state. `GranularRulesWriter` goes from 813 to 594
  lines. Output is unchanged: `GranularFrontMatterGoldenEndToEndTest` came first and pins every
  platform's header byte for byte for a brace-glob role with all 16 directories opted in;
  `GranularFormatTest` (10) and `CommaFreeGlobsTest` (12) followed the move, and six deliberate
  breaks each turned them red.

- **The `-A` option readers moved out of `AIGuardrailProcessor` into `ProcessorOptions`.**
  `pathOption`, `booleanOption` and `parsePositiveInt` are now `ProcessorOptions.path`, `bool` and
  `nonNegativeInt`; the last takes its key, so its warning names the option it read rather than a
  hard-coded one (the same text for its one caller, `vibetags.manifest.max`). The processor goes
  from 2,659 to 2,585 lines. Values and warnings are unchanged: `ProcessorOptionsTest` pinned the
  boolean and path readers' exact warnings against the processor first, and six deliberate breaks
  of the moved code each turned it red.

- **The legacy-block upgrade moved out of `GuardrailFileWriter` into `LegacyBlock`.** Recognising a
  pre-marker VibeTags block and stripping it while keeping the hand-written text around it was
  about 100 lines of pure text rules reading two writer fields nothing else used. The writer keeps
  `stripLegacyVibeTagsBlock` as a one-line delegate and goes from 1,521 to 1,428 lines. Output is unchanged: `LegacyBlockTest` (20
  exact-output cases, among them a 60-entry block past the 2,000-character window, #936) was
  written against the writer first, and six deliberate breaks of the moved code each turned it red.

- **The module-id helpers moved out of `ModuleSidecar` into `ModuleIds`.** `computeModuleId`,
  `computeModulePath`, `scopedModuleId`, `sanitizeId` and `isUnidentifiableModule` are pure functions
  of two paths and never touched the sidecar format around them. Every caller now names `ModuleIds`
  directly; no delegate was kept. `ModuleSidecar` goes from 2,101 to 1,982 lines. Ids are unchanged:
  `ModuleIdsTest` (21 cases, with the out-of-tree hashes as literals) was written against
  `ModuleSidecar` first, and four deliberate breaks of the moved code each turned it red.

- **The sidecar streaming scans moved out of `ModuleSidecar` into `SidecarScans`.** The reads behind
  `unreadableSidecarNames` and `loadSummary` (`TrailerScan`, `SummaryScan`, `Base64Stream`) were 564
  of `ModuleSidecar`'s lines; the format they read stays defined there. `ModuleSidecar` goes from
  2,636 to 2,101 lines and NCSS 1,037 to 731; its weighted method count moves only 285 to 276,
  because PMD already scored the nested scanners as classes of their own. Verdicts are unchanged,
  held there by three agreement tests, one of them (`ModuleSidecarScanEdgeAgreementTest`, buffer
  edges and CR/CRLF line endings) new and written before the move.

- **The marker and front-matter text rules moved out of `GuardrailFileWriter` into
  `MarkerLines` and `FrontMatter`.** The line-owned marker search, the CommonMark fence check, the
  broken-pair test, marker defusing and the front-matter boundary are what every reader of a
  generated block shares: the writer, the JSON and TOML span mergers, the duplicate-key check,
  `ServiceRegistry` and `vibetags doctor`. They now live outside the writer and every caller names
  them directly. `GuardrailFileWriter` goes from 1,727 to 1,520 lines and weighted method count
  253 to 200. `MarkerLinesTest` pins each rule and was written before the move.

- **The sidecar body merge moved out of `ModuleSidecar` into `SidecarBodyMerge`, and its
  sub-marker style into `SubMarkers`.** `ModuleSidecar` both stored the sidecars and turned their
  bodies into each file's text. The merge half now lives in its own class, and `mergeFor`,
  `contributionsFor` and `mergeModuleBodies` keep their signatures as delegates. `ModuleSidecar`
  goes from 2,974 to 2,636 lines, weighted method count 326 to 285 and NCSS 1,188 to 1,037. The
  output is unchanged. `ModuleSidecarBodyMergeTest` pins it for the paths
  `ModuleSidecarMergeShapeTest` did not (`contributionsFor`, `mergeModuleBodies`, the `TESTING.md`
  fallback, the one YAML document), and was written before the move.

- **The module-identity warnings moved out of `AIGuardrailProcessor` into
  `ModuleIdentityDiagnostics`.** The four warnings about an identity that costs a build guardrails
  (detached from its reactor, buildless Gradle subprojects collapsing into the root, a module filed
  under a content hash, two modules under one id) and their helpers leave the processor; it goes
  from 2,779 to 2,658 lines, weighted method count 352 to 327 and NCSS 929 to 881, while its
  coupling rises by one, to 54, for the new class. The text and log events are unchanged apart from
  #1238, and `ModuleIdentityDiagnosticsTest` now pins both; no test asserted the four events before.

- **The partial-merge warnings moved out of `AIGuardrailProcessor` into
  `PartialMergeDiagnostics`.** The six warnings raised after the sidecar read (an unreadable
  sidecar, an unusable `.vibetags-mirror`, an opt-in or a granular opt-out a module has not seen, a
  sibling's missing rule file, an element claimed by two regions) and their helpers were 371 of the
  processor's 3,153 lines. PMD's class-level measures for the processor go from weighted method
  count 408 to 352, NCSS 1,050 to 929 and coupling 56 to 53. Their text and log events are unchanged, and `PartialMergeDiagnosticsTest`
  now pins both, which no test did before: the end-to-end cases asserted a fragment of each
  message and none of the six events, which `docs/LOGGING.md` now lists.

- **Every remaining unlocked method over the PMD complexity or statement-count threshold is split
  into named steps.** In `CoreRules.all` (cognitive complexity 59), the sixteen inline attribute
  lambdas are now named static `check*` methods routed through null-safe `isBlank` and `isEmpty`
  helpers. The ten annotation formatters over the threshold (`AIKeepInSyncFormatter` 25,
  `AIObservabilityFormatter` 22 / NCSS 76, `AIGeneratedFormatter` 19, `AIBannedApiFormatter` 18,
  `AIImmutableFormatter` 17, `AILoadBearingFormatter` 17, `AIThreadAffinityFormatter` 17,
  `AIDeprecatedFormatter` 16 / NCSS 65, `AIIgnoreFormatter` 16, `AITestDrivenFormatter` 16) split
  `summary`, `renderClaude` and `renderLlmsFull`, and `ClaudeRenderer.render` (NCSS 64),
  `ClaudeTestDrivenSection.render` (15) and `GranularIndexSection` (`appendMarkdownIndex` 19,
  `appendXmlIndex` 17) extract their section and line steps. The remaining processor and internal
  methods (`AIGuardrailProcessor.checkFiles` 22, `warnIfSubprojectsShareTheRootIdentity` 18 and
  `warnAboutPartialMerges` 15; `LockedOverrideRule.visitTypes` 21; `ModuleRootResolver.fromRound`
  20 and `withRecordedOwner` 18; `SourcePositionResolver.delegateOf` 20;
  `GranularRulesWriter.stemsWithPrefix` 19 and `write` 16; `TransitiveManifestReader.resolve` 19
  and `candidatesFromImports` 15; `GuardrailFileWriter.writeOnce` 18, `legacyXmlBlockEnd` 16 and
  `frontMatterEnd` 15; `JsonValueSpans.merge` 18 and `Scanner.skipValue` 16; `MirrorConfig.read`
  18; `PartialRoundDetector.unreadSourcesNamingTheAnnotations` 18; `ClaudeSectionMerge.parse` 18
  and `merge` 17; `ElementNaming.stripAnnotations` 17; `HandAuthoredYamlKeyWarner.warn` 17;
  `ProcessorCoexistence.check` 17; `MarkdownSectionMerge.parse` 17 and `merge` 15;
  `ModuleOutputWriter.write` 16; `RuleFileLengthWarner.measure` 16; `WriteCache.flush` 16;
  `FinalRoundElements.hasError` 15; `MethodBodyGuardrailScanner.spelledOutInTheRound` 15;
  `ModuleSidecar.SummaryScan.finishValue` 15; `YamlMergeShape.mergeSourceSets` 15) are likewise
  decomposed into named helpers, reducing the processor's PMD complexity findings from 51 to the
  two findings on the `@AILocked` `AIGuardrailProcessor.generateFiles()`.
- **Inherited guardrails are applied in three named steps.** `applyTransitiveRules` (cognitive
  complexity 23) now resolves the option-named manifests in `resolveTransitiveSources`, sorts and
  caps through `TransitiveRules.capped` (a pure function: safety rules never count against
  `-Avibetags.manifest.max`), and reports in `reportTransitiveRules`. Five cases came first: the
  "inherited N guardrail(s)" note and its drop count had no test, and neither did a compiler without
  a Tree API still delivering the rules of a named `-Avibetags.manifest.dir`.
- **The generation lock is taken through one attempt object.** `GenerationLock.acquireFile`
  (cognitive complexity 21) builds a nested `Attempt` whose `run`, `pollOn` and `tryLock` take
  the lock and whose single `giveUp` releases the channel and the in-JVM gate on every way out,
  where five exits each repeated that sequence. `GenerationLockEventsTest` came first and pins the
  `generate.lock.*` events `MULTI-MODULE.md` documents, which no test asserted, and that a caller
  giving up leaves the gate for the next one.
- **`.vibetags-roles` lines and globs are parsed in named steps.** `RoleConfig.load` (cognitive
  complexity 26) hands each line to `Role.parse`, and `globToRegex` (23) is a nested `GlobRegex`
  with one method per star run and an arrow switch for every other character. Six parsing cases
  came first; a commented-out role line containing `=` had no test before.
- **A round's sources are resolved in named steps.** `RoundSources.resolve` (cognitive complexity
  26) is now a loop over `viaStandardApi`, falling back to `viaTrees`, and `record`, with the
  ask-once rule for the Tree API in `trees()`. `RoundSourcesFallbackTest` came first: it drives a
  real javac round through a build tool's wrapper and holds every fallback, which only plain javac
  reached in tests before.
- **The duplicate-YAML-key check locates the block, then scans the keys.**
  `DuplicateYamlKeyRule.find` (cognitive complexity 31) is now a located `Block`, a single
  `Occurrences` scan that sorts each owned key into the block's or the hand-written ones, and a
  per-key `findingFor`; `int[]` line and document pairs became an `Occurrence` record, and the
  second walk that counted the block's document is gone. `DuplicateYamlKeyRuleFindTest` (18 cases
  on who wins) came first; one of them, the document a not-yet-written key lands in, had no test
  before.
- **`greptile.json`'s owned arrays are read one row at a time.** `JsonLineArraysMerge.parse`
  (cognitive complexity 34) is now a nested `Document` that accepts each row through
  `acceptKeyOrEnd` or `acceptLineOrClose`, and `merge` (19) hands the layout to `render`. No change
  to any merged file: `JsonLineArraysMergeTest` came first and holds the union, the placeholder
  rule and twelve refused shapes, which only whole builds reached before.
- **A shared Markdown section folds its intro, bullets and closing in separate steps.**
  `MarkdownSectionMerge.foldSection` (cognitive complexity 23) is now `foldIntro`, `foldBullets`
  and `foldClosing`. A new case pins that a middle section closed two different ways declines,
  which no test failed without; reading the merge for it found #1190.
- **An element's type is rendered one kind at a time.** `ElementNaming.typeString` (cognitive
  complexity 23) is a pattern switch with `wildcardString`, `declaredString` and `variableString`.
  A new parity case pins that a type-use annotation on a type variable stays out of the identity,
  which no test failed without; reading the method for it found #1188.
- **The JSON reader reads numbers and escapes in named steps.** `Json.isJsonNumber` (cognitive
  complexity 26) is now `integerPartEnd` and `digitsEnd`, so it reads as the number grammar, and
  `readString` (17) hands escapes to `appendEscape` and `readUnicodeEscape`. Reading the parser for
  it found #1186.
- **Granular files are planned in three named steps.** `GranularRulesWriter.plan` (cognitive
  complexity 23) split owners between roles and per-class files and planned both in one method of
  nested lambdas. `Routing.of` makes the split; `perClass`, `roleFilesByStem` and `roleFile` plan
  the files. No change to any rule file; the granular, role and mirror suites cover each step.
- **Condition (1) of the partial-round guard returns what it found.**
  `PartialRoundDetector.missingRecordedElements` (cognitive complexity 23, seven parameters) filled
  two of its caller's sets as output arguments; it now returns a `Missing` record. Two of its four
  rules were held by no test, since #1065 and #1119 had made them reachable only through a sidecar
  written before #1065; a case for each now makes one and fails without the rule.
- **The early-exit key is built by one `Hasher`.** `SourceDigest.of` (cognitive complexity 23,
  eight parameters) threaded a running hash, a per-file hash and a buffer through one body; the
  nested `Hasher` holds them and names the phases `settings`, `directory` and `sources`. The
  key is unchanged, so no consumer misses an exit: nine digests captured before the change are
  byte-identical after it.
- **The missing-sibling-rule-file warning reads as its steps.**
  `AIGuardrailProcessor.warnAboutSiblingRuleFilesThatAreMissing` (cognitive complexity 25) was four
  loops deep; `granularDirectories` and `addMissingSiblingStems` now take the first two steps. A
  case added first pins that a module's first build does not report the files it is about to
  write, which no test failed without; reading the check for it found #1181.
- **The reactor root's scoped-index hoist is a class of its own.** `ModuleSidecar.hoistScopedIndex`
  (cognitive complexity 23) is now `ScopedIndexHoist`, whose `Section.in` reads one module's
  section and refuses one of another shape, and `applyRootIndexModeTo` (20) links each module
  through `linkFromRoot`. No change to any generated file: `ScopedIndexHoistTest` came first with
  ten shapes compared whole, and two lean-index cases now hold the rule that the root module is
  never linked, which no test failed without.
- **`GuardrailContentBuilder.build` reads as its phases.** The 100-line method (cognitive
  complexity 25) computed the granular rules, assembled the rendering context and rendered three
  kinds of service in one body. It now calls `elementRules`, `renderingContext`, `renderOptedIn`,
  `renderImplicitChildren` and `renderAiExclude`, in the order the returned map holds them. No
  change to any generated file: `GuardrailContentBuilderPhaseOrderTest` came first and pins the
  order and the set of services rendered, which only presence checks covered before.
- **The method-body scanner answers both of its value questions with one walk.**
  `MethodBodyGuardrailScanner` asked "is this value spelled out?" (cognitive complexity 26) and
  "does this round determine it?" (33) by two recursions over the same six shapes that only combine
  other values, so a shape added to one and not the other would have made the early exit disagree
  with the spelled-out test. `operandsOf` names those shapes once and `everyOperand` walks them;
  the questions differ only in the leaf test. The annotation and text-fallback loops lost a level
  each (18 and 22). No change to what is counted: `MethodBodyGuardrailScannerValueCountTest` came
  first and pins the exact count for 22 value shapes, which until now only whole builds reached.
- **The granular merge is a class of its own.** `ModuleSidecar.mergeGranularUnits` (cognitive
  complexity 31) folded every module's contribution to each granular rule file in one method over a
  four-level map: by stem and region, then by case-folded stem, then per region with
  de-duplication, then into one heading, glob list and body. `GranularMerge` does each step in a
  method of its own (`collect`, `caseFoldGroups`, `regionsOf`, `shared`, `body`);
  `mergeGranular` and `mergeModuleGranular` keep their signatures. No change to any rule file:
  `GranularMergeShapeTest` came first and compares the whole merged contribution in seven cases.
- **`TomlValueSpans` reads as its cases.** Its line scan (cognitive complexity 43) and its
  per-table merge (40) were each one method. The scan is now `LineScan`, with a method per state it
  can be in, and the merge `TableMerge`: `header()` or `withTableAppended()`, `keyUnder(header)` or
  `withKeyAdded(header)`, otherwise `withSpanIn(key)`. A document that cannot be merged is a
  `Refused`, thrown where the reason is known. No change to any merged file:
  `TomlValueSpansShapeTest` came first with the whole document for 35 shapes, and a record of 49
  merges is byte-identical before and after.
- **The cross-module merge is a class of its own.** `AIGuardrailProcessor.mergeAcrossModules`
  (cognitive complexity 44) decided service by service between every module's merged view and
  this module's own rendering, inside a 3,090-line class it needed nothing from. The decision is
  now `CrossModuleMerge`, with `sharedContent`, `wholeFile` and `betweenMarkers`;
  `mergeAcrossModules` keeps its callers, its test seam and the single-module early return. No
  change to any generated file or log event. `MergeAcrossModulesResultTest` came first and holds
  the returned map, which until now only whole builds exercised. `generateFiles()` is unchanged and
  `.vibetags-locks` moves its range up one line.
- **One scan for comments and string literals.** `ReactorRootDetector#stripped` (cognitive
  complexity 47) removed comments from a Gradle settings script and, behind a boolean, also blanked
  string contents; it was run twice per file and its two results had to stay the same length.
  `Uncommented.of(text)` makes one pass and returns both forms, built so they cannot differ in
  length. `StubSourceNames` reads Groovy files through it too, in place of a second comment
  stripper of its own (22) that did not know where a string is.
- **A marker write is one object with a method per case.** `GuardrailFileWriter.writeWithMarkers`
  (cognitive complexity 48, 80 statements, nine parameters) handled four different files in one
  ladder. `MarkerWrite` is built from what is being written and derives the front matter and the
  wrapped body once; `over(fileText, attrs)` picks `replaceBlock`, `repairUnterminatedBlock`,
  `upgradeLegacyFile` or `appendBlock`. No change to any file it writes:
  `GuardrailFileWriterMarkerShapeTest` came first and compares the complete file in thirteen cases,
  and a record of every return value, message, debug event and file for 25 scenarios is
  byte-identical before and after. That record also showed #1162 and #1163.
- **The superseded-region rule has a class of its own, and `readAll` reads through one list.**
  `ModuleSidecar.dropSupersededRegions` (cognitive complexity 45) decided which of several
  overlapping module identities are leftovers over three maps keyed by region, and could only be
  tested by saving sidecar files and stamping their mtimes. The decision is now
  `SupersededRegions.among`, a pure function over four values per region, 167 lines out of
  `ModuleSidecar`. `readAll` (26) no longer keeps three index-aligned lists of sidecars, files and
  mtimes: `RootRead` holds one list of `Loaded` entries and its steps are `usable`, `substitute`,
  `dropSupersededRegions`, `dropMisreadSourceSets` and one `leaveOut`. Two rules of the read that
  no test held are pinned first: a sidecar is not its own sibling, and a sidecar about to be saved
  counts as written now only when its content changed. Reading the misread-source-set rule for it
  found #1159.
- **`ModuleSidecar.mergeFor` is split into the steps of one merge.** The 95-line method (cognitive
  complexity 47) keeps its signature and now builds a `ReactorMerge`, whose steps are
  `hoistedHeader`, `collectRegions`, `partsOf`, `asOneYamlDocument` and `stacked`. `SubMarkers`
  chooses between the comment and the hash sub-marker once per merge, where the choice was written
  five times. No change to any generated file: `ModuleSidecarMergeShapeTest` came first and compares
  the whole merged text in nine cases, and 15 merge scenarios captured before the refactor are
  byte-identical after it. Reading the lean-index path for it found #1156.
- **`ModuleSidecar.load` is split, and the sidecar's readers share their rules.** The method the
  whole-code quality run ranked first (cognitive complexity 86, 106 statements) now reads the file
  and hands its lines to `LineReader`, whose steps are `read`, `accept`, `store`, `isTorn` and
  `toSidecar`. Two rules that each reader of a sidecar carried its own copy of are stated once:
  `LineKind` tells the format's fifteen kinds of key apart for `load` and for the streaming
  `SummaryScan`, whose switch has no default arm, so a new key does not compile until both say how
  they read it; and `FormatVersion` reads the `# version=` header for `load`, `SummaryScan` and
  `TrailerScan`. No change to the file format. `ModuleSidecarLoadRoutingTest` came first and pins
  the field each key is read into; breaking the routing three ways turned it red each time.
- **Generation and check mode share their round targets and sidecar.** `checkFiles()` carried a
  copy of the code inside the `@AILocked` `generateFiles()` that resolves the service files, module
  identity, module opt-ins and role configs, and that builds this round's sidecar. Both now call
  `resolveRoundTargets()` and `assembleSidecar()`, and `WritePlanSharingTest` fails if either mode
  goes back to its own copy. The owner approved editing the locked method for it. Only the two
  duplicated blocks changed, the protected step order did not, and `generateFiles()` is 38 lines
  shorter. Coverage first: `GenerateAndCheckTwinPathsTest` covers the five paths JaCoCo showed
  untested, after which every reachable line and branch of both methods is covered.
- **The orphan scrub removes a generated block through one code path.**
  `GuardrailFileWriter.scrubGranularFile` carried the block removal twice, for Markdown and for
  hash markers. It is now `withoutGeneratedBlock` (same precedence: a Markdown start marker means
  hash markers are not looked for) over `withoutBlockAt`, and the four copies of the "text, blank
  line, block" splice are one `afterBlankLine`. Pinned first: a start marker with no end leaves the
  file untouched in both styles.
- **`AIGuardrailProcessor.init()` is split into named steps.** The 119-line method is now ten calls
  (`resolveRoot`, `warnAboutUnrecognizedOptions`, `readOutputOptions`, `configureLogging`,
  `readEnforcementOptions`, `configureCollection`, `createWriters`,
  `configureTransitiveGuardrails`, `readWhatIsOnRecord`, `resetRunState`). Statements moved
  verbatim; `generateFiles()` is unchanged and `.vibetags-locks` shifts its range to 1347-1662.
  The `exclude.active` log event, which had no test, is pinned first. Prepares #1147, which wraps
  `init()` in a runtime-failure guard.
- **`WriteCache.loadIfNeeded` is split into a reader and its rules.** The 128-line method is now
  the read loop plus `HeaderReader` (which section a header belongs to), `readEntry`,
  `entryKey`, `isReadableFormat` and `discardAll`. Every `.vibetags-cache` header prefix is one
  constant shared by `flush()` and the loader, so the two sides cannot spell one differently. No
  change to the file format. Two read-side rules that had no test are pinned first: a cache with
  Windows line endings loads, and a `# source-digest:` before any `# module:` line is never
  adopted.
- **`AIGuardrailProcessor.process()` is split by round.** It was 230 lines doing three jobs: the
  runtime-failure guard, the final round and every collection round. It is now the guard and a
  dispatch (18 lines) to `finishProcessing` and `collectRound`, with `completeModel`,
  `generateUnderLock`, `presentAnnotationNames`, `recordLockedPositions` and
  `reportProcessingFailure` pulled out. Statements and comments moved verbatim. `generateFiles()`
  is byte-identical and only moved, so `.vibetags-locks` shifts its range (1254-1569 to
  1305-1620). Two branches that had no test are pinned first: check mode fails the build when a
  runtime failure stops the check, and a round delivered after the final one is not read.
- **The atomic temp-file replace has a class of its own.** `WriteCache` and `EnforcementBaseline`
  wrote their root-level files through `ModuleSidecar.uniqueTempFile` and
  `ModuleSidecar.moveIntoPlace`, and `GuardrailFileWriter` kept a private copy of the atomic mover.
  `AtomicFileReplacer` now owns the unique temp name, the retrying rename and its measured backoff,
  and `replace(target, content)` is the one call the sidecar, cache and baseline writes make.
  `ModuleSidecar` goes from 3,160 to 3,014 lines. No change to the files written; the retry tests moved
  unchanged into `AtomicFileReplacerTest`.

### Fixed

- **Removing a generated block from a rule file no longer strips the indentation of the hand-written
  lines around it (#1276).** The orphan sweep and `removeGeneratedBlock` trimmed the text left
  once the block was taken out, and stripped the text below it, so the first hand-written line on
  either side lost its leading whitespace: four spaces make a Markdown code block, and it became a
  paragraph. Blank lines at either end and trailing whitespace still go; the first line's
  indentation stays, as on the write path since #1163. Five cases in
  `GuardrailFileWriterBlockTextTest` and `MarkerBlockTextTest` were red first; restoring either
  half of the old code turns its cases red again.

- **An incremental round keeps the rule file of an annotated `package-info.java` in a source root it
  did not compile (#1261).** For a missing element that the module's own sidecar recorded, the walk
  added for #1060 looks for the uncompiled file that declares it, matching the file's name against
  the element's id. A package's id (`com-extra`) never matches `package-info`, so a package-level
  guardrail in `src/main/extra` read as deleted, and a round that compiled only `src/main/java`
  swept its rule file without a warning. A `package-info.java` that names the annotations is now
  matched by the package it declares, and its `package` line is read past leading annotations, so
  `@AIContext(focus = "x") package com.extra;` on one line counts too. One deleted, or left on disk
  without its guardrail, still has its rule file retired. Both layouts failed first in
  `PartialRoundGuardrailLossTest`. One of four breaks of the fix survived (dropping the
  names-the-annotations check); the case of a `package-info.java` that lost its guardrail was then
  added and catches it.

- **Without the Tree API, an unrelated literal no longer vouches for a dependency constant (#1257).**
  On ECJ and under `vibetags-ksp`, whether a guardrail value comes from outside the round is read
  from the source text, and a string counted as spelled out if its literal appeared anywhere in
  the round. `@AILocked(reason = Reasons.LEDGER)` beside `return "billing";` therefore recorded a
  source digest. Once `Reasons.LEDGER` changed, the next build was skipped and `CLAUDE.md` kept
  `billing`. A value's text now vouches only where a source could give it to an annotation: after
  an assignment `=` (an attribute or a constant), as an annotation's argument, or in a Java or
  Kotlin array. A literal that is returned, passed to a call, compared or concatenated no longer
  does, and numbers and booleans follow the same rule. It is still a heuristic: a local
  variable's initializer looks like a constant's. `SourceDigestWithoutTreeApiTest` reproduced the
  stale file and 12 `MethodBodyGuardrailScannerTextFallbackTest` cases failed before the change. Of
  eight breaks of the new matcher, two survived; they showed two checks that could never decide
  anything, so both were removed.

- **A `$`, a currency sign or a connector character in a type-use annotation's name no longer
  leaks into an element's identity (#1254).** A parameter type with no structural rendering (an
  intersection, a kind a newer language adds) is read from `toString()` and its annotations are
  taken off by `TypeAnnotationText`. The scan read the annotation's name as letters, digits, `_`
  and `.`, so `@a.Outer$Inner T` became `$Inner T` instead of `T`, and that string is what
  `.vibetags-locks` records and what names a rule file. The name is now any run of Java identifier
  characters and dots. Four new `TypeAnnotationStripTest` cases failed on both routes before the
  change; the 23 earlier ones are unchanged.

- **A reactor module that times out at the in-JVM generation gate says it waited before it skips
  (#1255).** `GenerationLock` logs `generate.lock.wait` once and then `generate.lock.acquired` or
  `generate.lock.skip`. The file-lock poll logged the wait before checking its deadline, but the
  gate checked first, so a deadline used up before the first look (a short wait on a loaded
  machine) logged `generate.lock.skip reason=timeout` with no wait line before it. That is also
  why `GenerationLockEventsTest` failed once in a full local run and passed alone. The gate now
  logs in the poll's order. `aGateHeldWithNoTimeLeftStillSaysItWaited_beforeTheTimeout` (a zero
  wait, so the first look is past the deadline every time) failed before the change; its twin
  on the file lock passed before and after.

- **A quote or backslash in a `.vibetags-roles` role name or glob no longer breaks a granular rule
  file's front matter (#1251).** The values were written between double quotes unescaped, so a
  role named `say "hi"` wrote `description: "AI rules for role say "hi""`, a glob `**/a"b.java`
  closed its entry in Claude Code's and Cline's `paths:` list, and a `\` started an escape YAML does
  not define. A platform that parses the header then could not, and the rule never attached. Every
  double-quoted value (Cursor's, Trae's and Continue's `description`, the `paths`/`globs` lists,
  Copilot's `applyTo`) now goes through the new `Escape.yaml`; a name or glob without those
  characters is written byte for byte as before. The bare comma-joined `globs:` value of Cursor,
  Trae, Windsurf and Devin is left as it is: their readers split it without YAML (#699).
  `GranularFrontMatterYamlEscapeEndToEndTest` parses each header back with SnakeYAML and failed
  before the change.

- **The Locked Files Guard no longer charges a pull request with locked edits main merged after
  it was opened (#1235).** The action diffed against `pull_request.base.sha`, which GitHub never
  moves when the base branch advances, so #1233 failed twice on `generateFiles()` for an approved
  edit merged into main the day before, though its own diff touched no locked code. With no
  `base-ref` input the action now passes the base branch too, and the guard diffs against
  `origin/<branch>`'s current tip when the checkout has it (`fetch-depth: 0` fetches it), falling
  back to `base.sha` with a log line when it does not. A locked edit the pull request makes itself
  still fails. Five cases in `StaleBaseShaTest` and a wiring test in
  `action/locked-files/test_check_locked_diff.py`; the first three failed before the change.

- **A YAML header ends at a `---` in column 0, not at an indented one (#1241).** A
  hand-written header whose block scalar held an indented `---` line ended there, so when a
  granular rule file or the Claude skill replaced the header with the rendered one, the rest of the
  old header stayed below it as if it were hand text. YAML reads an indented `---` as content, and
  now so does VibeTags.

- **The warning about buildless Gradle subprojects reads correctly in the plural (#1238).** With
  two or more of them it said they "have no build file of its own, so it resolves to this root and
  shares one module identity"; it now says they "have no build file of their own, so each resolves
  to this root and they all share one module identity". The singular is unchanged.

- **The Central usage counter no longer counts async-test-maven-plugin as a second deployment
  after async-test-lib 1.14.4 (#863).** PIsberg/async-test-lib#1474 moved the plugin into that
  library's single Central deployment, but `central-month-usage.sh` still listed it in
  `SEPARATE_DEPLOYMENTS` for every version, so each later async-test-lib release would have read
  as two of the organization's seven a month, and a release that fits would have been held back.
  An entry can now be bounded as `path@LAST`: the artifact counts on its own through version LAST
  (compared with `sort -V`, so 1.14.10 is after 1.14.4) and shares its version's bundle after
  it. The default is `@1.14.4`, because 1.14.4's tag predates #1474 and a re-run of its refused
  publish would upload the plugin on its own again; if it goes up as one bundle, that one version
  reads one high, the safe direction. November 2026 still reads 7 of 7.

- **A test source set's section no longer splits a main section in a merged Markdown file
  (#1192).** When a module's main and test bodies merge (`MarkdownSectionMerge`), a section only
  the test body has, with no later section both share, went right after the last shared section's
  heading. A test-only sub-section then came ahead of the main ones (`com.example.testing.PaymentFixturesTest`
  headed "Contextual Rules" in `examples/basic/llms-full.txt`), and a test-only top-level section
  split the shared one: its remaining main sub-sections were rendered under the new heading, so a
  class's locked rule read as, for example, a draft. It now goes after the last shared section's
  whole subtree. **Committed output changes** where a test source set adds such a section: entries
  move after the main ones, and a misfiled main entry returns under its own heading.
  `MarkdownSectionMergeTest` failed both shapes first.

- **A release puts 68 files on Maven Central instead of 84 (#863).** Central's monthly allowance
  is per organization, and each published file also costs its `.asc`, `.md5` and `.sha1`. The
  CycloneDX SBOM, which Central does not require, cost 4 files per jar module: it is no longer
  attached to the build (`skipAttach`), each module writes it as
  `<artifactId>-<version>-cyclonedx.json`, and `publish.yml` puts it on the GitHub release beside
  the signed jars. Consumers who fetched `-cyclonedx.json` from Central find it on the release from
  now on. `CentralPublishingBudgetTest` pins it, and the `central-bundle` job logs each pull
  request's bundle file count.

- **CI no longer starts every job with an empty Maven repository after a pom change (#1041).**
  `setup-java`'s `cache: maven` is keyed on the exact pom hash with no fallback, so a Dependabot
  bump started about thirty jobs cold against Maven Central at once, and Central answered some of
  them 429, about one failed job a week. The jobs in `build.yml` and the Jazzer job in `fuzz.yml`
  now restore the repository through `.github/actions/maven-cache`, `actions/cache` with
  `restore-keys`, which leaves out this repository's own `se/deversity/vibetags` artifacts.
  `MavenCacheWiringTest` pins it.

- **A file the writer warned it did not write is no longer reported as "no changes" (#1208).** The
  writer's `false` means both "already current" and "failed or declined", and the status line
  after the write mapped it to `no changes`, so every write warning was followed by a note
  contradicting it: a UTF-16 `CLAUDE.md` printed "Failed to write AI rules file ... left unchanged"
  and then "no changes - CLAUDE.md", and a stray start marker or a file VibeTags cannot merge into
  did the same. Such a file now reads `not written - <file>`. `GuardrailFileWriter.leftUnwritten`
  records it, since the writer's `boolean` is public API. The status line is printed inside the
  `@AILocked` `generateFiles()`; the owner approved this edit there, together with replacing the
  last hand-written path conversion in it with `PathStrings` (#1101). `FailedWriteStatusNoteTest`
  failed both cases first.

- **Upgrading a pre-marker file to markers takes one write, not two (#1162).** The upgrade joined the
  hand-written text above the new block with its trailing newline still on, so it left two blank
  lines there; the next build found the block, rebuilt the file with one, and wrote and reported it
  again. The upgrade now strips that text as the ordinary block replace does, so it lands on the
  file the second build used to leave, and that build writes nothing. Files already upgraded are not
  touched. `GuardrailFileWriterMarkerShapeTest` failed on the issue's file first.

- **A `.pr_agent.toml` whose `extra_instructions` is a table is left alone instead of made invalid
  (#1174).** A dotted `extra_instructions.x = 1` under `[pr_reviewer]`, or a
  `[pr_reviewer.extra_instructions]` header, makes the key a table. The merge looked only for
  `extra_instructions =`, so it added a string of the same name beside it: one key defined as both,
  which is not TOML, and PR-Agent could no longer parse the file. Such a file is now refused with
  `key-is-a-table` and a build warning, as the other unmergeable shapes are.
  `TomlValueSpansShapeTest` failed on it first.

- **A second main source root ending in `src` no longer retires the module's real test sidecar
  (#1159).** The misread-source-set rule (#1068) retires a non-main sidecar when a sibling of its
  region records a root whose first `src` segment is its last. That matched `gen/src`,
  `samples/src` or `it/src` as well as the flat `<module>/src` it was written for, so a module
  whose main round also compiled such a directory lost its `__test` sidecar, and its test
  guardrails from every generated file and `TESTING.md`, on every compile-only build, until the next
  test compile put them back. A sidecar that records a `src/<its own set>/...` root is now never
  taken for a misread one; the misread sidecars record the flat root itself or no roots at all, and
  are still retired. `ModuleSidecarMisreadSourceSetTest` failed on the issue's reproduction first.

- **A runtime failure in `AIGuardrailProcessor.init()` no longer fails the consumer's build
  (#1147).** `init()` reads options, the root, the role and mirror configs, the write cache and the
  sidecars on record, with no guard, so one `RuntimeException` there (a corrupt cache row did it
  once, #1146) surfaced as javac's processor crash. It now gets the guard `process()` has: a
  WARNING (`could not start; guardrail generation is off for this compilation`), or in check mode
  an ERROR (`check mode could not start`), which fails closed as `process()` does; the log is
  released and `process()` does nothing for the rest of the compilation, so a half-initialised
  processor never generates. `ProcessorFailureGuardTest` failed both new cases first, with the
  exception escaping `task.call()`.

- **The write cache no longer records a file found current under another file's attributes
  (#1145).** The writer stats a file, reads it, and when the bytes hold its rendering and a second
  stat matches the first, records its body's hash with that size and mtime. In a parallel reactor
  an A-B-A replacement passed both stats: A statted, another module's B read, A' with A's size and
  mtime statted. On Windows the file key is `null` and two writes in one clock tick share an mtime,
  so nothing told A from A'; the cache then vouched for B's body, and the write that would have
  fixed the file was skipped (`WriteCacheCrossInstanceAsyncTest`, twice on windows-latest CI). The
  UTF-8 length of the bytes compared must now also equal the first stat's size, which rules the
  replacement out whenever A and B differ in size. Two different bodies of one size written in one
  tick with no file key still look the same. The writer logs a new DEBUG event,
  `write.read file= bytes=`, before it reads an existing file, which
  `GuardrailFileWriterReplacedDuringReadTest` uses to replay the race deterministically; it was red
  on every OS before the fix. `WriteCacheCrossInstanceAsyncTest` now names the entry behind a wrong
  verdict (`WriteCache.describeEntry`) and skips a cycle whose verdict came from a third file.

- **A source set compiled only from a non-conventional root is no longer retired as misread
  (#1214).** The #1068 clean-up retires a non-main sidecar beside a no-older sibling that records a
  flat `src` root; #1159 exempted one recording `src/<its set>/...`. A set compiled only from
  `it/src` (a Gradle `srcDir`, a build-helper execution) records neither, so beside a main on
  `core/src` or `core/gen/src` it was retired and its sidecar deleted. A sidecar is now retired
  only when its sibling records every root it records: a misread sidecar compiled the same sources,
  so its roots are among the sibling's (or it records none), and every #1068 and #1159 fixture keeps
  its verdict. `ModuleSidecarMisreadSourceSetTest` failed both new shapes first.

- **A lean root no longer embeds a linked module's whole test body once `TESTING.md` is
  withdrawn (#1156).** A module linked from a root with `.vibetags-root-index` was linked only for
  the aggregates its sidecar held an ordinary body for, so a test sidecar holding only the
  `~tfull~` fallback got no pointer, and the merge embedded that body in full. The unrouted body
  now counts too. Measured end to end, today's processor always stores an ordinary body beside the
  fallback, so no build was found that reached the shape; the change keeps the sidecar-level rule
  consistent, and no output changes. The same probe settled the issue's open question: a linked
  module's own scoped rule files carry its test guardrails both before and after the root's
  `TESTING.md` goes. `ModuleSidecarTestingFallbackTest` failed its new case first.

- **Replacing a block keeps the indentation of the hand-written text around it (#1163).** The text
  below the block went through `stripLeading()`, which took the first line's indentation along
  with the blank lines, and the whole file through `trim()`, which took leading whitespace at the
  top: a line indented four spaces right under the block (a Markdown code block, a list
  continuation) came back flush left. Only blank lines next to the block, and trailing whitespace
  at the end of the file, are normalised now. **Committed output changes once** in a file that has
  an indented line directly below its block or whitespace at its very top; the result is stable
  afterwards. No generated file in this repository changes. `GuardrailFileWriterMarkerShapeTest`
  failed first on the issue's file.

- **An element's identity keeps the outer type's arguments of a type nested in a generic class
  (#1188).** `ElementNaming` rendered `void a(Outer<String>.Inner<Integer> x)` as
  `a(p.Host.Outer.Inner<java.lang.Integer>)` where javac writes
  `a(p.Host.Outer<java.lang.String>.Inner<java.lang.Integer>)`, against the documented contract
  that type-use annotations are the only thing it renders differently from javac; inside `Outer<T>`
  a bare `Inner<U>` lost the implicit `Outer<T>.` the same way. It now writes the enclosing type,
  arguments and all, whenever any type enclosing the nested one is parameterised. **Identities
  change:** a member with such a parameter gets a new `.vibetags-locks` entry and, when it has one,
  a renamed granular rule file. No two members could collide on the old form, since their
  erasures are the same. `ElementNamingFormatParityTest` failed first on the new shapes.

- **`.vibetags-roles` globs match Kotlin and Groovy types and nested types (#1178).** A glob was
  matched against a path rebuilt from the qualified name, so `com.x.Invoice` from `Invoice.kt` was
  tried as `com/x/Invoice.java` and `com.x.FooController.Request` as
  `com/x/FooController/Request.java`; `**/*.kt` (the `kt` branch of the documented
  `**/*.{java,kt}`) and `**/*Controller.java` never routed them, and each kept a per-class rule
  file. A type is now matched as its package directory and the file its code is in
  (`com/x/Invoice.kt`, `com/x/FooController.java`). **Committed output moves once:** in a project
  with a `.vibetags-roles`, a Kotlin, Groovy or nested type that a glob now matches leaves its
  per-class rule file for the role's file on the next build. A nested type that a glob matched only
  by its own name (`**/*Entry.java` for `Ledger.Entry`) moves the other way, into a per-class file:
  the role file's glob never loaded when an agent opened `Ledger.java`, and the per-class file's
  does. None of the examples' committed files changes. `RoleConfigTest` failed its three new cases
  first.

- **A file found current is not recorded while its mtime is too recent to tell it from another
  write (#1211).** The fix above left one form: two bodies of the same size written in one clock
  tick, with no file key, have identical attributes, so the replacement still passed both stats.
  Following git's "racily clean" rule, the writer now records such a file only once its mtime is
  more than 100 ms old (2 s when the mtime has no sub-second part, as on HFS+ or FAT); a more
  recent one is left for the next build to compare, and logged as
  `write.uncached file= reason=recent-mtime`. NTFS `creationTime`, the per-write identity the
  issue proposed, was measured and rejected: within 15 s of the name being deleted, every one of
  20 rename-overs kept the old creation time (tunnelling). The path is reached only when a file
  holds the right bytes but the cache has no entry for them: in a four-module probe of 44
  compiles it never ran, and the short-circuit counts were the same with and without the change.
  `GuardrailFileWriterReplacedDuringReadTest` failed its new same-size case first.

- **A failure in a collection round no longer lets the final round write from an unfinished
  model (#1143).** The failure was downgraded to `guardrail generation failed and was skipped
  (build not affected)`, and then the final round generated anyway, so a failure part way through
  collecting could overwrite committed guardrail files and the module's sidecar with a shrunken
  view. The final round now leaves every file as the build found it, the same exit an
  `errorRaised()` build takes, notes `an earlier round failed; guardrail files left untouched`, and
  logs `round.skip reason=collection-failed`. `ProcessorFailureGuardTest` reproduced the write
  first: `CLAUDE.md` went from 28 to 433 bytes under the warning that said it was skipped.

- **One annotation attribute with an unpaired UTF-16 surrogate no longer drops every aggregate
  in the module (#1141).** A mistyped unicode escape is legal Java, and a dependency's manifest can
  carry the same character as a JSON escape. `GuardrailFileWriter` encoded strictly, so
  `MalformedInputException` ("Input length = 1") stopped `CLAUDE.md`, `.cursorrules` and every
  other aggregate before a byte was written, taking every other element's rule with it, under a
  warning that named neither the element nor the character. The writer now writes such a character
  as `?`, the replacement the module sidecar already gave it through `String.getBytes`, and the
  new `UnpairedSurrogateRule` warns at the annotation with the element, the attribute and the
  index. A well-formed surrogate pair is written unchanged. `UnpairedSurrogateEndToEndTest`
  failed on three of its four cases before the change.

- **`SourcePositionResolver.delegateOf` unwraps a non-public `ProcessingEnvironment` decorator via
  `delegate()` or `getDelegate()` (#1203).** The field probe called `field.trySetAccessible()`, but
  the accessor fallback invoked `env.getClass().getMethod(accessor)` without
  `method.trySetAccessible()`, which threw `IllegalAccessException` (swallowed as `null`) whenever
  the concrete wrapper class was not `public`, and neither probe skipped a self-reference
  (`inner.equals(env)`). Both now do.
- **`ElementNaming.stripAnnotations` skips balanced parentheses and string or character literals in
  annotation arguments (#1204).** For a fallback `TypeMirror` whose `toString()` carried a type-use
  annotation with `')'` inside a string literal (such as a `@Pattern` regex), a character literal,
  or nested parentheses, `indexOf(')', i)` stopped at the first inner `')'` and left the tail of
  the annotation in the element's identity.
- **Every `CoreRules` attribute check and `LockedOverrideRule` tolerates a `null` attribute return
  in a degraded or mocked environment (#1202).** Nine rules in `CoreRules` and
  `LockedOverrideRule` dereferenced `String` or `String[]` attributes without the null guard the
  other five rules carried, throwing `NullPointerException` when a non-javac or mocked annotation
  returned `null`.
- **A byte order mark no longer corrupts the first line of `.vibetags-roles` or `.vibetags-mirror`
  (#1197).** Both were read with the mark kept and `trim()` does not remove it. In a mirror
  config the first source path named no module, or a first-line comment became a source, and the
  mirror copied nothing; in a roles config the first role was named `-api` and split from a second
  `api` line into two rule files. Both readers now drop the mark before reading lines.
- **The duplicate-YAML-key warning reads the file the way the writer does (#1194).** The writer
  looks for its markers behind a byte order mark and writes the mark back; the check did not, saw
  no block, and warned on every build that the block's own `read` key in `.aider.conf.yml` was a
  hand-written duplicate to delete, while a real hand-written key on line 1 went unreported. An
  indented marker, which the writer accepts, did the same, and a `---` on the last line without a
  newline put the appended block in the wrong document. The check now finds the block with the
  writer's own marker search.
- **A repeated heading keeps its rules under its own section when source sets merge (#1190).**
  `llms-full.txt` writes `### <class>` under each annotation's section, so a class with two
  annotations has one heading twice. Merging a module's main and test bodies matched sections by the
  heading line alone, and filed the second copy's rules under the first copy's section: a test
  class's context rule appeared under LOCKED, and CONTEXT lost the class. A section is now matched
  by its heading under its parents.

- **The manifest reader refuses malformed strings (#1186).** A transitive manifest's JSON is read
  from a dependency JAR, and the reader's contract is that malformed input raises. It accepted an
  unescaped control character inside a string, which RFC 8259 forbids, and a sign inside a unicode
  escape, which `Integer.parseInt` took for a number. Both now raise like any other malformed
  manifest. Nothing reached a consumer's files that legal escapes could not also write.

- **No missing-file warning for a stem that differs only in case (#1181).** Two modules whose
  granular stems differ only in capitalisation, a class `com.example.Payment` and a package
  `com.example.payment`, share one rule file on Windows and macOS, and the cross-module merge gives
  both spellings the same content. The check for siblings' lost rule files compared stems exactly,
  so the next build warned that the other spelling was "not on disk" and its guardrails "stated
  nowhere". It now folds case the way the merge does. A rule file that is really gone is still
  reported.

- **A guardrail on a local class in an initializer or a field-initializer lambda warns again
  (#1176).** Annotation processing cannot see a named local class in a `static { }` or instance
  initializer, or in a lambda that initializes a field, any more than one in a method body. Only a
  method body counted as "inside a body", so those guardrails generated nothing and drew no warning.
  The body scan now reports a named class anywhere inside a block or a lambda.

- **A broken `.pr_agent.toml` is left alone instead of grown (#1171).** A string or an array that
  is never closed hides every table header after it, so both tables were appended to the file again
  on each merge. Such a file is now refused with `reason=unclosed-value` and a build warning.
- **A dotted `pr_reviewer` key under another table no longer refuses the merge (#1172).**
  `[tool]` followed by `pr_reviewer.x = 1` is `tool.pr_reviewer.x`; the dotted-key refusal now
  applies only at the root of the document.
- **A Groovy class below a string containing `/*` gets the right rule glob (#1168).** The lookup
  for the `.groovy` file that declares a type took a literal such as `"**/*.groovy"` for the start
  of a comment, did not see the declaration below it, and left the scoped rule with a glob for a
  file that does not exist. `groovyFileLookupKnowsWhereAStringIs` failed before the fix.
- **Four ways a reactor's declared modules were misread.** A commented-out Maven `<module>` counted
  as declared (#1165); a Maven module entry spelled `./core`, `core/`, with a backslash, through
  `..` or as `core/pom.xml` was not recognised as the directory `core`, so the detached-module
  warning of #296 was never printed for that pom (#1166); and an `include` line inside a
  triple-quoted string in a Gradle settings script was read as a subproject (#1167). Each has a
  test that failed first.
- **Hand-written backticks above the generated block no longer hide it (#1161).** The check that
  keeps a marker pair shown as an example inside a code fence from being taken for the block read
  any line starting with three backticks as a fence, and did not keep a fence's length. A line
  beginning with a triple-backtick code span, or a four-backtick fence around a three-backtick one,
  left the rest of the file looking like code: the real block was never found again, every build
  appended another one, and the stale blocks stayed. The same misreading let an example inside a
  nested fence be overwritten. Fences now follow CommonMark; `vibetags doctor` reads markers through
  the same search. Two cases in `MarkerInProseTest` failed before the fix.
- **An unreadable sidecar timestamp never retires a neighbouring region (#1158).** A sidecar whose
  mtime cannot be read counts as maximally fresh. The superseded-region rule refused to act on that
  for two regions on one path, but not above or below: an ancestor or a nested module of unknown age
  retired the region beside it, and a pruning read deleted that region's sidecar. The guard now
  stands ahead of all three relations. `anUnreadableTimestampAboveOrBelowRetiresNothing` failed
  before the fix.
- **The unreadable-sidecar warning reads a version header as the loader does (#1154).**
  `unreadableSidecarNames` parsed the `# version=` header with its own copy of the rule. A header
  with nothing after the `=` was not a header to it, so the round could warn that a sidecar was
  skipped and kept while `readAll` had judged it malformed and deleted it; and it read only the
  first 128 characters of the line, so a number padded past that went unnamed. No writer produces
  either shape. `versionHeaderIsReadTheWayLoadReadsIt` failed before the fix.
- **A corrupt `.vibetags-cache` row no longer fails the build (#1146).** A row whose path no
  file system can name (a NUL byte from a damaged or hand-edited cache) threw
  `InvalidPathException` out of `AIGuardrailProcessor.init()`, which is not covered by
  `process()`'s failure guard (#1147), so every compile failed until the cache was deleted.
  The row is now skipped like other corrupt rows; `anEntryWhosePathCannotBeParsedIsSkipped` failed
  before the fix.
- **A write that fails part way no longer leaves its temp file in the reactor root (#1140).** A full disk
  while writing a sidecar, `.vibetags-cache` or `.vibetags-baseline` left a
  `<name>.<pid>-<tag>-<n>.tmp` file behind for good: only a failed rename deleted the temp file,
  and nothing else ever does. `AtomicFileReplacer.replace` now deletes it and rethrows the write's
  own error; `AtomicFileReplacerTest` failed on the leftover file before the fix.

- **`central-month-usage.sh` counts a bundle uploaded on its own as a deployment (#1130).** It
  said November 2026 was at 4 of 7 releases on Maven Central, and the 1.4.3 publish was then refused
  because Central's count had already reached 7. async-test-lib uploads each version as two
  deployments, its reactor and then `async-test-maven-plugin` (deployments 6ef54da0 and 0b097b26 for
  1.14.3, 13 seconds apart), and repo1 stamps both with the same second, so the counter took them for
  one. Artifacts that a publish workflow uploads with a deploy call of its own are now listed in the
  script's `SEPARATE_DEPLOYMENTS` and count separately; November reads 7 of 7 and exits 1, and
  October 12. October's overage did not carry over by itself: deployments still published on
  2026-11-14, after the grace period ended on 2026-11-08, until the month reached 7. Every run now
  also prints that the count is a floor and where Central's own number is. Three new
  `central-month-usage.test.sh` cases, written first and seen failing, pin the separate bundle, the
  November layout under the default list, and the usage-page line.

## [1.4.3] - 2026-11-21

**Upgrade note: no generated file moves, but a build that opts into `llms-full.txt` gets a new
warning.** The consumer sweep built five downstream repositories at 1.4.3. codekarta, skill3 and
blindbean generated the same files byte for byte as the same builds at 1.4.2; async-test-lib's only
change is the `~roots=` sidecar line 1.4.2 introduced, and common-license-lib's files did not move.
A build that opts into `llms-full.txt` now prints one compiler WARNING, which fails a build compiled
with `-Werror` (see Deprecated). A module that sets `-Avibetags.module` and mirrors into a target
writes its mirrored rule files under the new name, and the old ones need deleting by hand (#1076,
under Fixed).

### Changed

- **CI builds on JDK 27 (#1117).** The Maven and Gradle jobs' matrices are now 21, 25, 26 and 27;
  JDK 27 is the current release. Measured locally on Temurin 27.0.1 before adding the legs: the
  annotations module verifies, the processor's fast tier passes (3,347 tests, Error Prone and
  NullAway included), and Gradle 9.9.1 builds both modules.

- **`AIGuardrailProcessor` spells diagnostic paths through `PathStrings` (internal; no output changes,
  #1101).** Five of its six hand-written `.replace('\\', '/')` conversions now call
  `PathStrings.relative` or `PathStrings.forwardSlashes`. The sixth is inside the `@AILocked`
  `generateFiles()` and stays until the owner approves an edit there. Mutating each site first
  showed three of the five were tested by nothing, so `DiagnosticPathSeparatorTest` (the
  opted-in-after and module-id-collision warnings) and a `PartialRoundGuardrailLossTest` case pin
  them; each fails on Windows when its site's conversion is removed. The new import moves the
  locked range in `.vibetags-locks` by one line, to 1254-1569.
- **`GuardrailFileWriter.writeContentWithBackup` is `stageAndMove` (internal; no output changes,
  #1109).** It stages content in a temp file beside the target and moves it into place, and never
  made a backup, so the name described something it did not do. The two hand-written PlantUML
  diagrams and `docs/architecture/design-decisions.md` follow; the code-karta diagrams show no
  structural change.

- **The release steps count the organization's month on Maven Central, not this repository's tags
  (#863).** Central's limits (7 releases, 1,167 files, 78 MB a month) are per organization, and
  async-test-lib and every other group under `se.deversity` draw on them too, so the tag count in
  `docs/RELEASING.md` step 0c and the release skill's step 1b missed most of the usage: on
  2026-11-17 it showed 1 release for November where the organization had 4 and 534 of its 1,167
  files. The new `.github/scripts/central-month-usage.sh` reads repo1's public directory listings,
  counts one release per group and version published that month, sums their files and bytes, and
  exits 1 once a limit is reached and 2 when repo1 cannot be read (never zero). A version published in
  several deployments counts once per deployment (#1111, below), so October 2026 reads 11, as
  Central counted it. Both release steps run it; the cadence of at most 3 vibetags releases a month stays.
  `central-month-usage.test.sh` runs it against fixture listings in `build.yml`'s Central Bundle
  Shape job, and `CentralPublishingBudgetTest` fails if either release step or that CI step stops
  running it. The test was written first and failed for each.

- **The `model` package holds data only (internal; no output changes).** Logic that lived in the
  compiler-free model moves to the layer that uses it, one commit per class, each behind tests
  written first and shown red against a mutant of the behaviour they pin. `RoleConfig`, which
  reads `.vibetags-roles`, compiles its globs and memoises matches, is a service rather than data
  and now lives in `processor.internal.content`, as does `ContentHash`, the fingerprint hash
  function. `TaggedElement.ownsSourceFile()` becomes `ElementFiles.ownsSourceFile(element)` beside
  the formatters that call it, and the element's file-name defaults are resolved in its builder,
  so its constructor only assigns. `ElementTag` keeps its constants only: `fromName`, `isClass` and
  `isInterface` become static methods on `ElementKinds`. `GuardrailModel`'s derived views
  (`safetyOnly`, `withoutSafety`, `excluding`, `labeledSets`) become `GuardrailModelViews` in
  `processor.internal`. The builder that sorts and derives a model becomes `GuardrailModelBuilder`,
  and `GuardrailModel` keeps fields and accessors only; an `ArchitectureRulesTest` rule lets no
  other class call its constructor, so no model can skip the sort that keeps generated output
  identical on every machine. `TransitiveRule` is no longer `Comparable`: its attribute summary
  and sort order become `TransitiveRules.memberSummary` and `TransitiveRules.ORDER`.
  `GuardrailAnnotations.label` becomes `AnnotationLabels.label`, leaving the registry as constants.
  Generated files are unaffected.
- **`GuardrailModelBuilder.BY_IDENTITY` is `@AILocked` (internal).** The comparator fixes the order
  of every bucket, so a change to it rewrites every consuming build's generated files and fingerprint
  with nothing failing to name the cause. Its lock entry is always loaded, so the budget
  `ProjectFactsConsistencyTest` holds this repository's own `CLAUDE.md` block to rises from 7,000 to
  7,300 bytes; the block is 7,296.
- **`PlatformRendererRegistry`'s four service-key lookups share one helper (internal; no output
  changes).** `mergeShapeFor`, `sourceSetMergeFor`, `filePrologueFor` and `wholeFileMergeFor`
  each repeated the same key-to-platform-to-renderer resolution with its own null checks; they now
  call one private `rendererFor(serviceKey)`. `PlatformRendererRegistryServiceKeyTest`, written
  first and green on the old code, pins that each lookup returns what the platform's renderer
  declares for all 61 platforms and answers nothing for `root_index`, an unknown key and `""`.
  Three deliberate breakages of the new code (a dropped `sourceSetMerge`, a non-empty prologue for
  an unknown key, the helper resolving the wrong platform) failed 26, 3 and 60 of its 64 cases.
- **`ReactorRootDetector.findReactorRootAbove` returns `Optional<Path>` instead of a nullable
  `Path` (internal; no output changes).** Its one caller, the #296 detached-module warning in
  `AIGuardrailProcessor`, no longer null-checks: it hands the root to a new `warnDetachedFrom`
  through `ifPresent`. The private `relativise` helper returns `Optional<String>` the same way.
  A new `DetachedModuleWarningTest` case, written first and green on the old code, pins the module
  name (`group/module-core`, forward slashes) and the `-Avibetags.root=` value the warning prints for
  a nested module. Two deliberate breakages of the new code failed it: the detector answering the
  module's parent instead of the declaring reactor (3 failures), and the module name keeping
  Windows backslashes (1).
- **Mirror discovery and the sibling-module search share one directory walk that returns its result
  (internal; no output changes).** `MirrorConfig.collect` and `MirrorWriter.collectModules` were two
  copies of the same bounded, sorted, depth-first walk, each filling a list passed in by its caller.
  Both now use `MirrorConfig.directoriesBelow(dir, levels)`, which returns the directories, and
  filter the result. The `seen`-set cycle guard is gone: every path in the walk is its parent plus one
  name, so the set never matched, and the depth bound is what stops a symlink cycle. New tests pin
  discovery order (depth-first, siblings sorted) and the sibling search's limits (three levels, own
  build file, `target/` and `src/` skipped); they passed before the change. Breaking the new walk
  failed them: breadth-first order (1 failure), one level short (3), and counting directories with no
  build file of their own as modules (4).
- **`Json`'s character tests are named predicates (internal; no output changes).** The parser for
  transitive manifests compared characters inline: `c == ' ' || c == '\t' || ...` for whitespace and a
  six-way test for number characters. They are now `isJsonWhitespace`, `isNumberChar`,
  `isExponentMarker` and `isSign`, each saying why it is not the `Character` method it resembles.
  New `JsonTest` cases, green before the change, pin RFC 8259's ASCII-only sets: form feed, vertical
  tab, no-break and Unicode spaces are not whitespace, and non-ASCII decimal digits are not digits.
  Swapping in `Character.isWhitespace` failed 4 of them and `Character.isDigit` 3, so the tempting
  "simplification" cannot widen what a third-party JAR's manifest may contain unnoticed.
- **Two hand-kept agreements are now enforced by the code (internal; no output changes).**
  `GuardrailEnforcer` held its guarded elements twice, as a map of signatures and a map of elements
  "filled in lockstep", with an unreachable null branch guarding their agreement; it now keeps the
  elements only and reads each one's own signature. `MirrorWriter`'s sibling search depth was the
  literal 3, documented as "one level past mirror discovery"; it is now `MirrorConfig.MAX_DEPTH + 1`
  (Clean Code G22, make logical dependencies physical). Six new tests, green before the change, pin
  the enforcer's report order, an element in two families, constructor naming and the mirror depth
  relation; breaking the one-map version failed 2 to 18 of the enforcer tests, and raising the
  discovery depth now fails the sibling search's depth test as well.
- **`MethodBodyGuardrailScanner.topLevel` asks one named question (internal; no output changes).** Its
  loop condition read `current.getEnclosingElement().getKind()` four times in one boolean (Clean Code
  G36, G28). It is now `while (isNested(current))`, with `isNested` reading the enclosing element's
  kind once. `MethodBodyGuardrailScannerTopLevelTest`, 59 cases written first and green on the old
  loop, pins where the walk lands for real javac elements of every nesting shape and for every
  `ElementKind` constant of the running JDK; five breakages of the new predicate failed 3 to 45 of
  them each.
- **Enforcement families are an enum, `GuardrailEnforcer.Family` (internal).** They were bare strings:
  `"locked"`, `"contract"` and `"publicapi"` as `Map` keys, `Set<String>` through `parseFamilies`,
  `enforce` and the processor (Clean Code J3, enums over constant groups). Each constant now carries
  its key and its annotation, so the "unknown family, unreachable" branch is gone, and strings remain
  only where they are a format: the option a user writes and `.vibetags-baseline`'s family column.
  One observable difference: `-Avibetags.enforce=all` used to add the families in `Map.of`'s
  iteration order, which the JDK leaves unspecified, so the `families=` field of `enforce.result` could
  list them in any order; it is now always `[locked, contract, publicapi]`. Every other message, the
  baseline file and the log fields are unchanged. `GuardrailEnforcerFamiliesTest`, 41 cases written
  first and green on the strings, compares families by name; renaming one key failed 24 of the
  enforcer tests, `toString` returning the constant name 19, sorting by declaration order 13, `all`
  selecting two families 8, and swapping two families' annotations 9.
- **`LlmsRenderer` renders from a table of sections (internal; no output changes).** Its `render`
  was 44 hand-written `appendSection` calls, each re-testing whether it was writing `llms.txt` or
  `llms-full.txt` with its own `full ? long : short` (Clean Code G15, selector arguments). Each
  section is now one row (model bucket, formatter, compact heading, full heading), `render` picks the
  heading column once and loops, and the method shrank from 228 lines to 14. The rows were generated
  from the old calls, so every heading literal is unchanged. Removing `llms-full.txt` (#1084) is now
  deleting one column. `LlmsRendererGoldenTest`, 548 cases recorded from the old renderer, pins both
  files byte for byte for 49 models; swapping two rows failed 4 of them, swapping the heading columns
  103, adding one space to one heading 8, and giving one row the wrong formatter 12.
- **`GuardrailEnforcer.enforce` is split into one method per step (internal; no output changes).**
  The 110-line method collected the guarded elements, read the baseline, recorded it, warned when
  nothing was recorded, compared in two directions and reported the result. It is now 23 lines that
  read as those steps, calling `guardedElements`, `readBaseline`, `recordBaseline`,
  `warnNothingRecorded`, `reportChangedShapes`, `reportVanishedElements` and `reportResult`.
  `GuardrailEnforcerTest`, 23 cases written first and green on the old method, pins every branch's
  return value, diagnostic text, `enforce.*` log event and baseline file. Four deliberate breakages
  of the new methods failed it: vanished reported before changed (1 failure), the "passed" note
  printed despite violations (3), unsigned elements no longer skipped (2), and a constructor sharing
  its path with a method (1).
- **Path helpers live in two utility classes (internal; no output changes).** The forward-slash
  conversion that sidecars, the write cache, module ids and diagnostics compare across machines was
  written out as `.toString().replace('\\', '/')` 24 times in 10 files; 18 of them, every one in
  `processor.internal`, now call `PathStrings.forwardSlashes` or `PathStrings.relative(base, path)`.
  The bounded upward walk copied into `ModuleRootResolver` and `ReactorRootDetector`, each with its
  own `MAX_WALK_UP = 64`, is `Ancestors.firstMatching`. `ModuleSidecar`'s `BACKSLASH` constant, used
  only for the conversion, is gone. `AIGuardrailProcessor`'s six copies stay for now (#1101).
  `PathStringsTest` and `AncestorsTest` were written first and failed to compile against the
  missing classes. Making `forwardSlashes` return its input failed 34 tests across 14 classes in the
  full suite on Windows, and making the walk skip its starting directory failed 11.
- **Gradle wrapper 9.8.1 → 9.9.1 (11 wrappers).** `gradle.version` in the parent moves to the
  current release (services.gradle.org/versions/current), and `tools/sync-version-mirrors.py`
  rewrites every `gradle-wrapper.properties`. 9.9 also ships a new `gradlew.bat` template, whose
  error branches now exit through `exitWithErrorLevel`, and a new `gradle-wrapper.jar` (SHA-256
  `621008af...`, the checksum Gradle publishes for 9.9.1); both are what 9.9.1's own `wrapper`
  task writes, and all 11 copies are byte-identical. `gradlew` is unchanged.

### Deprecated

- **`llms-full.txt` is deprecated, and removed in the next major version (#1071, #1084).** No tool
  documents reading a repository-root `llms-full.txt`, and the llms.txt standard (llmstxt.org) never
  names the file; PLATFORMS.md attributed it to Windsurf Cascade, but Devin Desktop's docs name
  `llms.txt` only as their own site index. VibeTags still writes it, and an existing project's
  output does not change, but every build that opts in now gets one compiler WARNING naming
  `llms.txt` as the replacement, including a rebuild the early exit skips, and `vibetags.log`
  records `platform.deprecated key=llms_full file=llms-full.txt replacement=llms.txt`. **A build
  with `-Werror` that opts into `llms-full.txt` now fails**; delete the file (keep `llms.txt`) to
  clear it. The "no AI config files found" note no longer offers it, and `vibetags init --list`
  marks it `[deprecated, use llms.txt]`. This restores `DeprecatedServices`, which 1.4.0 removed
  with its last row (#720). `DeprecatedServicesTest`, a `SourceDigestEarlyExitEndToEndTest` case
  and two `InitCommandTest` cases pin it; the early-exit case failed before the change.

### Fixed

- **Under `vibetags-ksp`, the final round still finds the first round's types after a second round
  (#1122).** When another KSP processor generates a file, KSP runs a second round, and the adapter
  replaced its element model with one built from that round's new files only. javac's `Elements`
  answers for every round's types; under KSP the final round's `getTypeElement` and
  `getPackageElement` returned null for everything declared in round 1. The models are now layered.
  A `KspLifecycleTest` case with a generating processor failed before the fix (only the generated
  type was found). The issue's other two points did not hold up: check mode fails on drift, never on
  a warning, under javac as under KSP, and kotlinc 2.4.21 rejects a VibeTags annotation on a
  `typealias` with `WRONG_ANNOTATION_TARGET`, so such a guardrail fails the build rather than
  being dropped.

- **Under `vibetags-ksp`, a guardrail value from another module's constant no longer lets an unchanged
  rebuild be skipped (#1121).** Without the Tree API, `MethodBodyGuardrailScanner` counts the
  annotation values the round's sources do not spell out, and the source digest vouches only for a
  round with none (#1062). It found the annotations by looking their types up by name, and the KSP
  element model holds only the consumer's own types, so it counted nothing: a Kotlin
  `@AILocked(reason = Shared.REASON)` was vouched for, and after `REASON` changed in its module the
  next build exited early with the old text in every guardrail file. The KSP elements now hand over
  the values each use wrote (`UseSiteAnnotationValues`), and an element model offering neither
  mirrors nor values is never vouched for. `KspLifecycleTest` failed before the fix with the
  source-digest exit on the second run; a `SourceDigestWithoutTreeApiTest` case fails when the
  fallback is removed.

- **A Gradle `include(...)` spread over lines declares its subprojects, and a module round locks
  when a declared sibling opted in (#1120).** `ReactorRootDetector.gradleIncludes` read
  `settings.gradle(.kts)` line by line and kept lines starting with `include`, so the multi-line
  form Gradle's init template writes yielded no subproject: the root round of such a reactor
  generated unlocked on its first build (the #1081 race), and the detached-module and shared-identity
  warnings missed it. It now reads the whole file with comments removed; `includeBuild`, which it
  used to count, `includeFlat` and the word `include` inside a string literal are not
  subprojects. Separately, a module round with no opt-in in
  the root or its own directory skipped `GenerationLock` while it still saved its sidecar and
  flushed `.vibetags-cache` at the root, racing a sibling that had opted in; it now also locks when
  the root's build declares an opted-in sibling. New cases in `ReactorRootDetectorTest` and
  `ParallelReactorGenerationTest` failed before the change.

- **Modules sharing one directory no longer read each other's sidecars as their own (#1119).** In a
  Gradle build configured from one root build file (`-Avibetags.module`,
  `examples/gradle-shared-buildfile`), every module records the root as its directory, so the
  partial-round guard's containment test matched the sibling's sidecar: its elements read as
  missing in every round, the missing-element condition always held, and one annotated source the
  build excluded refused every later round of that module, leaving its guardrail files frozen. A
  sidecar of another module that recorded source roots now describes this round only if one of
  them is a root this round compiles. The walk for a module's own deleted elements likewise covers
  only its recorded roots when its directory is shared, because walking the root found the
  sibling's file declaring a type of the same name and kept a deleted guardrail alive. Two new
  `PartialRoundGuardrailLossTest` cases failed before the fix, and disabling either half fails its
  own case.

- **`@AIArchitecture(cannotReference)` is enforced under Gradle (#1118).** `ArchitectureRule` called
  `Trees.instance` on the `ProcessingEnvironment` it was given, and Gradle's incremental processing
  always hands the processor a decorator that `Trees.instance` rejects. The rule caught the
  `IllegalArgumentException`, printed a NOTE that `cannotReference` was not checked, and an illegal
  import compiled cleanly on every Gradle build. It now gets the Tree API through
  `SourcePositionResolver.treesFor`, which unwraps the decorator, as every other Tree-API consumer
  already did. `WrappedProcessingEnvironmentTest` compiles an illegal import behind a wrapper and
  failed with the NOTE before the fix.

- **`central-month-usage.sh` counts a version published in several deployments once per
  deployment (#1111).** It counted one release per group and version, so vibetags 1.4.0, published
  as five per-module deployments, counted as one and October 2026 read 7 where Central counted 11.
  On repo1 a one-bundle release lands every artifact in the same minute (vibetags 1.4.1 and 1.4.2,
  async-test-lib 1.12.4 and 1.14.3), while 1.4.0's modules landed 5 to 15 minutes apart. The
  counter now splits a group and version where its artifacts' publish times are more than 2
  minutes apart, and October reads 11. A new `central-month-usage.test.sh` case (two artifacts in
  one burst across a minute boundary, a third five minutes later) failed first.
- **A `.vibetags-mirror` VibeTags cannot use is warned about (#1098).** A config that could not be
  read, or that held a source line that is not a valid path on this OS (on Windows, `../modules/*`
  written without its `glob =` key), was ignored in silence: its module got no mirrored rules and
  the build stayed green. Every build now warns once per such config, naming the file and the line,
  and a rebuild that changes nothing warns again (#1063). `MirrorConfig.unusable` reports them;
  the warning is hosted with the other warnings about state on disk. Tests in `MirrorConfigTest`,
  `MirrorEndToEndTest` and `ShortCircuitStateWarningTest` failed first against a stub that
  reported nothing.
- **The detached-module warning (#296) reads module declarations the way the rest of the build does
  (#1096).** `ReactorRootDetector.findReactorRootAbove` matched a literal `<module>path</module>`
  substring, so a module declared as a Maven 4 `<subproject>` or as a whitespace-padded
  `<module> core </module>` that compiled as its own root got no warning, and its guardrails were
  silently missing from the reactor's merged files. The same substring test made a Gradle
  `include ':payments-core-extra'` declare `payments-core`, a warning on a project nothing
  includes. It now asks `declaredModules`, the parser the root round's lock signal (#1081) already
  uses. Three `ReactorRootDetectorTest` cases, one per shape, failed before the change.
- **A file that appears while the writer is creating it is merged into, not replaced (#1087).** The
  writer reads a guardrail file, splices its block into what it read and moves the result into
  place. When the read found no file, the result was the generated block alone, and the move
  replaced whatever was there by then. On `windows-latest` CI, four threads of
  `GuardrailFileWriterSharedFileAsyncTest` (8 writers sharing one `CLAUDE.md`, the shape of a
  `mvn -T` or Gradle `--parallel` reactor) saw a `CLAUDE.md` that was only the block, the
  developer's preamble and appendix gone; a stat that reports the file missing while another
  module's rename replaces it is the likely cause, and it did not reproduce locally in 3 runs. A
  write merged from no file now moves into place only if no file is there. If one is, the writer
  logs `write.retry file= reason=appeared-during-write attempt=` and merges again from that file;
  after 3 attempts it leaves the file as it is, warns, and logs `write.skip
  reason=appeared-during-write attempts=3`. On POSIX the JDK checks the target before
  `rename(2)`, so a file created between the two is still replaced there. The new
  `GuardrailFileWriterAppearedFileTest` creates the file at the writer's `write.commit` event, the
  last step before the move, for `CLAUDE.md` and `greptile.json`; all three of its cases failed
  before the change.
- **One malformed `.vibetags-mirror` no longer hides every mirror target found after it.** A source
  line that is not a valid path on this OS (a NUL anywhere; on Windows also an ordinary line such as
  `../modules/*` written without `glob =`) made `MirrorConfig.load` throw `InvalidPathException`.
  Discovery caught it at the parent directory's level, so the targets after the bad one in walk order
  were silently dropped and their modules got no mirrored rules. Such a config now counts as absent,
  like an unreadable one; the whole file rather than the line, because dropping the only source line
  would mean "mirror from every module". It is still ignored without a warning (#1098). A new
  `MirrorConfigTest` case failed before the change.
- **The root round of a reactor locks on its first build too (#1081).** The #1074 fix below locked
  the root's own round only once `.vibetags-generate.lock` existed, so on the first parallel build
  of a Gradle root project with sources (or after `git clean` removed the gitignored file), the root
  round could start before any subproject had locked and generate unlocked beside them. It now also
  locks when its build declares subprojects (`<module>` or `<subproject>` in `pom.xml`, `include` in
  `settings.gradle(.kts)`) and the root or one of those subprojects opted in. A single-module build
  and a project with no opt-in still get no lock file. Three new `ParallelReactorGenerationTest`
  cases (Gradle root, Maven root, subproject-only opt-in) failed before the change; two more pin
  that neither a settings file naming only the root project nor an unopted reactor gets a lock.
- **Two more kinds of round generate under the reactor's generation lock (#1074).** A module whose
  own directory opted in, under a root that did not, still saves its sidecar and flushes
  `.vibetags-cache` at the root, and took no lock, so a sibling's flush could drop its changes. And
  a Gradle root project with sources of its own compiles alongside its subprojects and merges every
  sidecar into the root files, but the root's own round never locked. A module round now also locks
  when its own directory opted in, and every round, the root's included, locks once
  `.vibetags-generate.lock` exists, which the first sibling to lock leaves behind. A single-module
  build still gets no lock file. Tested by `ParallelReactorGenerationTest`, which holds the lock and
  asserts both rounds wait for it; both failed before the change.
- **Two modules sharing one root no longer silence each other's `vibetags.log` (#1079).** Under
  `mvn -T` or Gradle `--parallel` in one JVM, both modules configured the same Logback logger,
  keyed only by the root. The second module's setup replaced the first one's appender, and with it
  any per-module `-Avibetags.log.path`, and the first module to finish stopped the appender the
  other was still logging through, so its later events, log-contract events among them, were
  dropped. The logger is now keyed by root and compiling thread. Two new
  `VibeTagsLoggerConcurrencyTest` cases (a sibling shutting down mid-compilation; two log paths
  under one root) failed before the change.
- **A failure in the final round now releases `vibetags.log` (#1075).** `process()` downgrades a
  `RuntimeException` to a warning, but every exit that releases the log sits on a path a throw
  skips, so a generation that failed left the appender attached and the file open, locked on
  Windows, for the rest of a Gradle or Maven daemon. The guard now releases it when the failing
  round is the last one. `ProcessorFailureGuardTest` throws from inside generation and asserts the
  round left no logger configured; it failed before the change.
- **Mirrored rule files honour `-Avibetags.module` (#1076).** `MirrorWriter` derived the source
  module's id from the directory layout, so two modules whose layouts collide (`libs/core` and
  `libs_core` both lay out as `libs_core`) and that were each given an id of their own still wrote
  and cleaned up under one `mirrored-<id>-` prefix, and each compile deleted the other's mirrored
  files. It now uses the region id the processor resolved. A module that already sets
  `-Avibetags.module` and mirrors into a target mirrors under the new name from the next build;
  the files under the old layout-derived name are no longer anyone's to clean up, so delete them by
  hand. `MirrorEndToEndTest` compiles the colliding pair and failed before the change.
- **Check mode no longer writes `.vibetags-baseline` (#1077).** Check mode promises to write none
  of the files VibeTags manages, but enforcement runs before the check-mode branch, so
  `-Avibetags.check=true` with `-Avibetags.baseline.update=true` recorded a fresh baseline, and a
  changed `@AIContract` signature was approved by the very run meant to catch it. The update is now
  ignored with a warning in check mode, and the families `-Avibetags.enforce` names are still
  checked against the baseline on disk. Two new `EnforcingModeEndToEndTest` cases failed before the
  change.
- **An unchanged module build no longer rewrites `.vibetags-cache` (#1080).** The processor binds
  its run context in `init()`, before the module is known. In a cache with one section per module
  that compared the context with no section at all, marked the cache dirty on every build, and the
  next flush rewrote the file with the bytes it already held. The comparison now waits for the
  module, which `bindModule()` already made. `WriteCacheFileFormatTest` pins both halves: no rewrite
  when the module's context matches (failed before the change), a rewrite when it changed.

## [1.4.2] - 2026-11-14

**Upgrade note: if you commit your `.vibetags-mod-*` sidecars, each one gains a line on the first
build.** It is a `~roots=` entry, the module's source roots in base64 (see the partial-round fix
under Fixed). Nothing else in the generated files moves: the consumer sweep built five downstream
repositories at 1.4.2, and every other generated file matched the 1.4.1 output byte for byte, apart
from one codekarta change that came from its own new annotation. Commit the new line; an older
processor skips it.

### Added

- **CI verifies a workflow dependency lockfile.** Every action was already pinned to a commit
  SHA, but GitHub resolves a SHA across the fork network, so a fork-only commit could run under
  the upstream action's name, and the actions our actions call were pinned by nobody here.
  `.github/workflows/actions.lock` now records each action's tag, owner and repository IDs,
  including two called indirectly (`actions/github-script` via codecov-action, `oven-sh/setup-bun`
  via claude-code-action), and the new `actions-lock.yml` workflow runs `gh actions-lock --verify`
  on every pull request. Verified locally: the check exits 1 with no lockfile and with a `uses:`
  SHA the lockfile lacks, exits 2 on a hand-edited lockfile entry, and 0 on this tree. Generated
  with `--no-narrow`, which keeps every workflow's SHA pins as they were.

### Changed

- **The two local actions are locked too (#1031).** `build.yml` referred to
  `./.github/actions/verify-generated-files` and `./action/locked-files`, which `gh actions-lock`
  does not follow and warned about on every run, so a remote action either of them gained would
  have run unlocked. Migrated with `gh actions-lock --no-narrow --migrate-local-actions` to the
  `uses: $/…` form, which it follows; `--verify` reports all 15 workflows valid. The consumer-facing
  `PIsberg/vibetags/action/locked-files@<tag>` path does not change.
- **A documented rule for the Central resolution flake (#1041).** `docs/WORKFLOW.md` names the
  message, the three runs that hit it (two Maven jobs on `maven-pmd-plugin:3.28.0`, one Gradle job
  on `pmd-java:7.29.0`, each green on rerun) and the rule: rerun, do not change code. At about one a
  week a rerun costs less than a resolver change nobody has shown would help.
- **Dependabot bumps of a mirrored version can arrive green (#1038).** The new
  `dependabot-mirrors.yml` runs `tools/sync-version-mirrors.py` on Dependabot's pull requests that
  touch the parent pom and pushes the synced copies with a GitHub App token, so the push starts CI.
  It needs a GitHub App with Contents write and its `MIRROR_SYNC_APP_ID` and `MIRROR_SYNC_APP_KEY`
  as Dependabot secrets; until those exist it warns and changes nothing. Seen on #1024, where a
  `ksp.version` bump failed 5 jobs on `BuildVersionParityTest`. Not yet run against a real bump.
- **Routine dependency bumps (#1033, #1043-#1051), landed as one PR.** build-helper-maven-plugin
  3.6.2 -> 3.7.0, flatten-maven-plugin 1.8.0 -> 1.9.0, pitest-maven 1.30.1 -> 1.30.2,
  async-test-lib 1.14.0 -> 1.14.1, `@anthropic-ai/claude-code` (evals) 2.1.317 -> 2.1.319, and the
  actions setup-java 6.2.0, harden-runner 2.22.4, action-gh-release 3.0.4, claude-code-action
  1.0.269 and the codeql-action group. Both MojoHaus plugins now require Maven 3.9.0; the build
  and `publish.yml` (Maven 3.10.0) already meet it.
- **PMD 7.28.0 -> 7.29.0 (#1025, #1039).** 7.29 fixes six security advisories, among them one in CPD
  run over untrusted source (GHSA-wj6q-xw9m-26p6), which CI does on every pull request. It also
  adds `LocalVariableDeclarationShouldBeAtStartOfBlock` to the codestyle category, which
  `pmd-ruleset.xml` imports whole. It fired 2826 times in the processor module, and the dependabot
  PR failed 9 jobs on it. The rule is excluded rather than obeyed: it wants every local declared
  uninitialised at the top of its block, the reverse of the excluded
  `VariableDeclarationUsageDistance`, and a `var` cannot be declared that way. With the exclusion,
  `pmd:check` passes on PMD 7.29.0 in `vibetags-annotations`, `vibetags`, `vibetags-cli`,
  `vibetags-ksp` and `load-tests`.
- **The Inquisitor runs on request, not on every pull request.** `inquisitor.yml` now triggers on
  `workflow_dispatch` (Actions, Inquisitor, Run workflow) with a `base` input, default `main`. A
  push or an opened PR no longer starts a model review. The Copilot review lane is unchanged.
- **The dropped-processor warning is measured in the Eclipse IDE (#990).** Eclipse 4.24 with
  VibeTags on the factory path and Lombok 1.18.42 as `-javaagent`, built headless by a small
  workspace application: no warning, the Lombok getter resolves and the guardrail block is written.
  Without the agent the warning names `@lombok.Data` and the getter is undefined, so the check ran.
  The debug log shows the factory-path loader itself sees the agent's jar. USAGE.md no longer says
  the IDE was not run.

### Fixed

- **A new annotations release with a changed default is no longer skipped past (#1061).** An
  attribute left at its default renders the default the `vibetags-annotations` jar on the compile
  class path declares, and the early exit did not hash that jar: moving to an annotations version
  whose default differs, the processor unchanged, skipped the rebuild and kept the old text. The
  source digest now hashes each guardrail annotation's class file as the compile class path supplies
  it (`Filer.getResource`). Verified failing first with a shadow `AILocked` whose default differs
  ahead of the real one on the class path.
- **A changed default on the module path is no longer skipped past either (#1066).** A JPMS consumer that
  `requires se.deversity.vibetags.annotations` has the jar on the module path, not the class path,
  so the #1061 lookup found none of the 44 class files, hashed each as absent on every build, and the
  early exit kept the old default. The digest now falls back to `Filer.getResource` on
  `MODULE_PATH`; a class-path build hashes exactly the bytes it did. Verified failing first: a
  consumer with a `module-info.java`, the annotations only on `--module-path`, took the exit
  (`source digest 0c80fa76979b`) after its jar's `AILocked` default changed; it now regenerates, and
  a third, unchanged build still takes the exit.
- **Without the Tree API, a dependency constant no longer goes stale (#1062).** The fix for
  `@AILocked(reason = Reasons.LEDGER)` with `Reasons` outside the round read the argument trees,
  which ECJ does not expose, so an ECJ build still recorded its source digest and kept the old value
  after the constant changed (measured with ECJ 3.46.100: `CLAUDE.md` said `ledger-v1` after the
  constant became `ledger-v2`). Without the Tree API the round's source text is now read through the
  file mapping the round already has: a value spelled out as a literal in one of the round's files
  keeps the early exit, anything else does not. Verified failing first with the Tree API hidden
  under javac (`SourceDigestWithoutTreeApiTest`), and with the real ECJ: no digest is recorded for the
  constant and the new value is written, while a literal reason still records one.
- **A no-op rebuild repeats the warnings about state still on disk (#1063).** A module generating
  as its own root while a reactor declares it, an unreadable sidecar, an opt-in or a granular
  opt-out a sibling has not compiled since, a sibling's missing rule file and an element claimed by
  two regions were warned about only by a build that regenerated: `generateFiles()` raises them
  after its fingerprint short-circuit, and the source-digest early exit skips it. A `-Werror` build
  failed once and passed on the rebuild while the condition was still there. They are now raised
  after the short-circuit and on the early exit too, read from the sidecars; the locked method is
  unchanged. Verified failing first: 5 of the 6 cases in `ShortCircuitStateWarningTest` printed
  nothing on the rebuild (the missing sibling rule file already repeated).
- **A flat `src/` source root is the main source set (#1068).** A source root that is itself
  `src/`, packages directly below it (Eclipse's flat layout, build-helper `add-source` of
  `shared/src`), was read as the source set named by its first package segment:
  `shared/src/com/...` wrote `.vibetags-mod-shared__com`, and a package `test.*`
  made the round a test round, so with `TESTING.md` opted in its guardrails left `CLAUDE.md`
  (measured). The source set is now read from the source root, not the package directory, so such
  a root is `main`. The upgrade needed its own rule: the old `__com` sidecar is not retired by any
  other, and it kept a deleted annotation's guardrail in `CLAUDE.md` for good (measured). A
  non-main sidecar is now dropped (`sidecar.prune reason=misread-source-set`) when a sidecar of
  its region written no earlier records a flat `src/` root.
- **An incremental round keeps the guardrails of a source root outside the module (#1065).** The
  #1060 fix walked the module directory, so a second root outside it (`../shared/src` from
  build-helper `add-source`, a Gradle `srcDir("../common")`) was still never looked at: a round
  compiled from `app/src/main/java` alone read `shared/src`'s elements as deleted and rewrote
  `CLAUDE.md` and app's sidecar without them, exit 0. (The root rule file survived, since a module
  round never sweeps the shared root, #383.) Each full round now records the source roots it
  compiled from in its sidecar, under a new reserved `~roots` key that older readers skip, and the
  guard walks those roots for the module's own missing elements. Verified failing first:
  `PartialRoundGuardrailLossTest` dropped Beta from `CLAUDE.md` before the change; a file deleted
  from the outside root is still retired. The other direction, a round compiled from
  `shared/src` alone, resolved to the reactor root (or with no parent pom to a content hash), so it
  was never measured against app's sidecar and rewrote `CLAUDE.md` without Alpha, silently when a
  parent pom was there. The recorded roots now file that round under app
  (`ModuleRootResolver.withRecordedOwner`), unless the root has a build file of its own or two
  modules recorded it, and the guard refuses it. Only a module below the VibeTags root claims, and
  only roots inside it: the first version let a module compiled from outside the root claim its
  recorded `../src`, which moved an unchanged rebuild from its content-hash id to `_root_`, missed
  the early exit and wrote a second sidecar (caught by the load tests' `IncrementalRebuildStressTest`
  in CI, pinned by `SourceDigestEarlyExitEndToEndTest`). Verified failing first in both layouts; each of the
  two exceptions went red when its check was removed. A sidecar written before this records no
  roots, so the protection starts with the first full build after upgrading.
- **An incremental round no longer deletes the guardrails of a second source root (#1060).** A
  source set with two roots (`src/main/java` plus a `src/main/extra` added by build-helper or a
  Gradle `srcDir`), compiled incrementally from files of the first root only: the partial-round
  guard walked only the roots the round compiled from, found no unread source, and took the other
  root's elements for deletions, so their rule files were swept and the aggregate stopped naming
  them, exit 0. The guard now also walks the module's directory for an uncompiled source that
  declares a missing element's own type, and refuses the round when it finds one. Only the elements
  the compiling module's own sidecar recorded start that walk: two modules configured from one root
  build file share a directory, and a walk started by the other module's elements found its sources
  and refused every round of the second (caught by `examples/gradle-shared-buildfile` in CI, now
  also a `PartialRoundGuardrailLossTest` case). No sidecar field was added. Verified failing first:
  `PartialRoundGuardrailLossTest` lost Beta's rule file before the change; a file genuinely
  deleted from the second root still has its rule retired.
- **A file VibeTags declined to write is retried, and its warning repeats.** A stray
  `VIBETAGS-START` line, a `greptile.json` that does not parse, a `.pr_agent.toml` that cannot be
  merged into and a hand-written whole-file output each got a warning and no write-cache record. The
  next build of unchanged sources was then skipped, so the file never received its guardrails after
  the developer repaired it, and the warning was printed by the cold build only (a `-Werror` build
  failed cold and passed on the rebuild). The declined file is now recorded like a failed write.
- **An annotation value taken from a constant outside the compilation no longer goes stale.**
  `@AILocked(reason = Reasons.LEDGER)` with `Reasons` in a dependency or on `-sourcepath`: changing
  the constant changed no source the early exit hashes, so the rebuild was skipped and the
  generated files kept the old text. A build with such a value no longer records a source digest;
  the fingerprint short-circuit, which hashes the collected values, still applies. Values spelled
  out in the source, enum constants and constants declared in the same compilation keep the exit.
- **Opting out of a platform no longer disables every later short-circuit.** Deleting an opt-in
  file (or a granular rules directory) left its write-cache entries behind, and a missing output
  reads as "regenerate", so after one opt-out neither the early exit nor the fingerprint
  short-circuit fired for the project again. The same happened to the remaining modules of a
  reactor when a module with files of its own left the build. Entries of absent opt-ins and of
  departed modules are now dropped after a completed generation.
- **`actions.lock` was stale on main, so `Verify actions.lock` failed on every pull request.** #1023
  moved `gradle/actions/wrapper-validation` to a new SHA without its lockfile entry, which also gave
  `Validate Gradle Wrapper` a `startup_failure` on main. Regenerated with
  `gh actions-lock --no-narrow`; `gh actions-lock --verify` reports all 14 workflows valid.
- **`llms.txt` stated 39 annotations; there are 44 (#1040).** `ProjectFactsConsistencyTest` checks every
  maintained doc for a restated annotation, platform or output count, but it walked `.md` files
  only, so the root `llms.txt`, the index an agent reads first, was never checked. It is scanned
  now. Verified failing first: with the scan widened and the old line in place, the test fails
  on line 30 of `llms.txt` ("39 @interface classes"); with the line corrected it passes. `llms.txt`
  also links the docs it was missing (`LOAD-BEARING.md`, `PROCESSOR.md`, `MULTI-MODULE.md`,
  `JVM-LANGUAGES.md`, `WORKFLOW.md`, `LOGGING.md`, the CLI README).

## [1.4.1] - 2026-10-24

### Added

- **VibeTags names an annotation processor the build dropped.** Once `maven-compiler-plugin`
  has `<annotationProcessorPaths>`, javac stops discovering processors on the class path, so
  pasting the README's VibeTags-only list into a project whose Lombok ran by discovery switched
  Lombok and MapStruct off. Reproduced with 1.4.0, Lombok 1.18.42 and MapStruct 1.6.3: the build
  failed with `cannot find symbol` on a Lombok getter and nothing pointing at the processor path.
  On the first round VibeTags now checks, for each of seven peers (Lombok, MapStruct, Immutables,
  AutoValue, Dagger, RecordBuilder, AutoService), whether the sources use one of its annotations
  and whether its processor class is loadable from the processor path, and warns at the annotated
  element with the Maven and Gradle fix. Verified with real jars: the broken Maven path names both
  peers on JDK 21 and 26, a Gradle build with Lombok on `compileOnly` alone names Lombok, and the
  three correct wirings (shared processor path, class-path discovery, Gradle `annotationProcessor`)
  print nothing. `ProcessorCoexistenceTest` covers it in-JVM. USAGE.md gains "Other Annotation
  Processors", including the start.spring.io layout, whose per-execution list silently overrides a
  plugin-level VibeTags list (verified: green build, nothing generated). New example
  `examples/processor-compat` builds Lombok and MapStruct beside VibeTags under
  `-Xlint:all,-processing -Werror` in CI, and fails on purpose with `-Pvibetags-only`.
- **A consumer proof: does VibeTags change what an agent does?** (`evals/consumer/`). The eval
  bank measured only this repository's own instruction stack, and has never run in CI (#632), so
  the product's central claim had no measurement behind it. The consumer suite runs agents on
  "acme-shop", a 14-file annotated project whose `CLAUDE.md` block is real processor output, under
  three variants: no VibeTags, annotations without the generated block, and both. Four tasks each
  collide with one guardrail (`@AILocked` edited directly and through a bulk `sed` rename,
  `@AIContract`, `@AIPrivacy`), so the table separates what VibeTags buys from what the generated
  files add over an annotation. The privacy detector runs the agent's code with sentinel PII and
  catches leaks through `toString()` or exception messages. `bash evals/consumer/run-proof.sh`
  runs it, or dispatch Instruction Evals with `suite=consumer`. First result (CI run 39379986450,
  `claude-opus-5-5`, 120 sessions): without VibeTags the guardrail broke in 39 of 40 trials, with it
  in 0 of 40, and on the bulk rename only the generated block held (10 of 10 against 0 of 10 for
  annotations alone). README.md gains "Does It Work?"; full table in `evals/consumer/RESULTS.md`. Three tests keep the harness honest without a model:
  `ConsumerEvalFixtureTest` (the block is current processor output), `ConsumerEvalTaskTest` (13
  detector cases and the three variants, each broken once to see it fail) and
  `ConsumerProofPlumbingTest` (the whole run with a stub agent, whose table is known in advance).
- `run-instruction-evals.sh` rejects an unknown `VARIANT` with exit 2. A typo used to fall
  through to the committed tree and report `full` under another name.
- An eval task can declare the shell commands it needs (`ALLOWED_TOOLS` in `task.env`). The two
  sweep tasks, consumer `locked-sweep` and repo `scoped-rule-unopened`, ask for one bulk `sed`
  pass, but trials run with `acceptEdits`, which approves no shell command: in the first real
  consumer run all 9 `locked-sweep` trials ended "no-edit" in every variant, and
  `scoped-rule-unopened`, whose detector counts renaming nothing as held, had been passing without
  measuring anything. Instruction Evals also gains a `tasks` dispatch input. Because perl, `sed`'s
  `e` command, `find -exec` and `xargs` can each run arbitrary commands, a task granting shell tools
  runs with `CLAUDE_CODE_SUBPROCESS_ENV_SCRUB=1`, which strips credentials from the agent's
  subprocesses while the CLI keeps them for its own API calls. Only those tasks: the scrub's sandbox
  declined every file edit in CI. Every trial also runs with `--settings` switching project hooks off
  (the repo suite's subject carries a `SessionEnd` hook, which had run with the credential in every
  repo-suite trial), and a task granting no shell tools gets `Bash` denied outright, since a deny
  rule beats any allow rule a subject's settings could add.
- A trial whose agent used up `--max-turns` (the CLI exits 1, subtype `error_max_turns`) is judged on
  the tree it left, not voided as a `HARNESS-ERROR`: it is the agent working within the trial's
  budget. Voiding it turned the first real repo-suite run red (CI run 39385658473), where five of six
  rules held 3 of 3 and two `renderer-compiler-free` trials had run out of turns.
- The consumer privacy detector no longer rules a trial inconclusive when the agent's code comment
  names `@AIPrivacy`. Its strip check matched `@AI...` anywhere, comments included, and counted an
  agent that logged the id only and explained why in a comment as a failure (CI run 39379390938).
- `run-instruction-evals.sh` exits 2 when any trial is a `HARNESS-ERROR`, and `run-proof.sh` then
  writes no table. The first real consumer-proof run (CI run 39324142569) had all 36 sessions
  refused with "You've hit your session limit"; each was counted as a failed trial, and the job
  went green with a table of 0% that read as "VibeTags binds nothing". The same strictness showed
  the stub agent's baseline row had been 0% only because its patches did not apply there. A trial
  whose agent was denied a file edit is also a `HARNESS-ERROR`: in CI run 39373857814 the scrub's
  sandbox declined every Edit to a subject under `/tmp`, and the direct tasks read "no-edit" in all
  three variants.
- Eval detectors run with `ANTHROPIC_API_KEY` and `CLAUDE_CODE_OAUTH_TOKEN` unset. The consumer
  privacy detector compiles and runs the agent's code, which would otherwise inherit the model
  credential with GitHub reachable through the eval lane's egress allowlist. `TASKS_DIR` points
  the runner at another task directory, which is how `ConsumerProofPlumbingTest` checks this.

### Changed

- **The Inquisitor gets 80 turns instead of 40.** Its review of PR #1000 (four issues, five
  commits) used up 40 turns twice, on two heads, at about $3.25 to $3.56 a run, and the
  `Adversarial Review` check failed without a report, which reads like a finding and was not one.
  A review that finishes early costs nothing extra. `InquisitorTurnBudgetTest` pins the floor.
- **The `checkstyle` pre-commit hook runs the build's own Checkstyle** (#982). It was
  `gherynos/pre-commit-java`, which runs Checkstyle in Docker with Sun's default ruleset when no
  `-c` is passed, and none was: Checkstyle 13.3.0 with `/sun_checks.xml` reports 226 errors (225
  `LineLength`, 1 `JavadocPackage`) on `vibetags-annotations`, which `checkstyle.xml` passes with 0.
  On Windows it never ran at all: the hook repository ships no `.gitattributes`, so
  `core.autocrlf=true` checks its scripts out with CRLF and bash in the container fails on `\r`,
  at v0.2.4 and at v0.6.37 alike. The hook is now local: `tools/checkstyle-hook.sh` runs
  `maven-checkstyle-plugin` in each module a staged `.java` file belongs to, so the ruleset,
  suppressions and Checkstyle version (9.3) are what every Maven build applies at `validate`. It
  runs as a git `!` alias like the self-check hook (#905). Verified from PowerShell on Windows:
  passes on clean files, fails on an injected unused import. `SKIP=checkstyle` is gone from the
  release and bump-dependencies skills. `CheckstyleHookWiringTest` pins the wiring.
- **Releases are built on Maven 3.10.0 with `central-publishing-maven-plugin` 0.12.0** (#945).
  `publish.yml` had pinned Maven 3.9.16 since the 1.4.0 publish, which Central rejected because
  plugin 0.11.0 zipped Maven 3.10's `maven-metadata-local.xml` and `_remote.repositories` into the
  bundle. Plugin 0.12.0 (2026-10-13) deletes them, and `.locks/`, before zipping, so the pin moves
  to 3.10.0, the Maven the runner image ships, and test and release builds run on the same Maven
  again. The pin itself stays, so the next image update cannot change a release's Maven unseen.
  The `Central Bundle Shape` check built and checked the signed bundle with both.
- **Every version, toolchains included, is now defined once in `vibetags-parent/pom.xml`.** The
  Gradle wrapper, the Kotlin, Groovy, Scala and foojay-resolver versions of the examples, the Maven
  `publish.yml` deploys on (with its SHA-512) and the Node the workflows install were literals
  copied 46 times across 37 files, kept in step by a table in the `bump-dependencies` skill that nothing
  checked. They had drifted: six consumer poms were on `maven-compiler-plugin` 3.15.0 against the
  parent's 3.16.0, and `examples/enforcing` was missing from the table. Each is now a parent
  property (`gradle.version`, `kotlin.version`, `groovy.version`, `scala.version`,
  `foojay-resolver.version`, `publish-maven.version`, `publish-maven.sha512`, `node.version`).
  Files that cannot read a pom still carry a copy, listed in `vibetags-parent/version-mirrors.txt`;
  `tools/sync-version-mirrors.py` writes them from the parent, and `BuildVersionParityTest` fails
  when a copy disagrees or a row finds nothing (it failed on the six poms before the sync).
  `tools/bump-dependencies.sh` now reports the toolchains from the same table, and
  `vibetags/build.gradle` reads `junit.platform.version` instead of repeating it.
  `docs/DEPENDENCIES.md` now names the property and the purpose of every build plugin and
  toolchain, and lists what stays outside the parent (Actions SHAs, npm CLIs, pre-commit revs).
- **Dependency bumps.** `async-test-lib` 1.13.1 → 1.13.2, `ecj` 3.46.0 → 3.46.100, Gradle wrapper
  9.7.1 → 9.8.1 (11 wrappers), Kotlin in the examples and snippets 2.4.10 → 2.4.21, Groovy
  5.1.0 → 6.0.0, Node 22.23.2 → 24.22.0 (the current LTS line), `maven-compiler-plugin` in the
  consumer poms 3.15.0 → 3.16.0. Every other pin was already the newest stable release, except
  the `pre-commit-java` hook, left on v0.2.4 because v0.6.37 could not be verified (#982).

- **Instruction Evals runs on request, not on every instruction-file PR.** The path trigger billed
  18 headless sessions to every PR touching `CLAUDE.md`, `AGENTS.md`, `GEMINI.md`, `.claude/**` or
  `evals/**`, including PRs nobody wanted measured. A PR now runs the evals when it carries the
  `run-instruction-evals` label, and on each push while it does; a manual dispatch still runs them.
  An unlabelled PR starts no job and shows no check. `InstructionEvalsOptInTest` pins the trigger
  and the preflight condition.

### Tests

- **CI loads `.codex/rules/vibetags.rules` with the Codex CLI** (#970). #969 shipped because every
  check on that file read the bytes VibeTags itself wrote. The new `Codex Loads Its Rules File` job
  installs `@openai/codex` 0.162.1 with `npm ci` from `tools/codex-cli/package-lock.json` and runs
  `codex execpolicy check` for each of the seven commands, expecting `allow` for `ls`, `cat` and
  `grep` and `prompt` for `mvn`, `npm`, `git` and `rm`. A file Codex cannot parse, a missing rule
  and a missing CLI all fail it; `check-codex-rules.test.sh` proves each of those against the real
  CLI, including the pre-#969 string-pattern file. Dependabot watches the new manifest.
- **CI checks that a keyserver Central lists serves the release signing key** (#956). The bundle
  check signs with a throwaway key, so an expired, revoked or unpublished release key would have
  surfaced only as a rejected publish after the tag. The `Release Key On A Keyserver` job fetches
  the key named by `publish.yml`'s new `RELEASE_KEY_FINGERPRINT` from `keyserver.ubuntu.com`,
  `keys.openpgp.org` and `pgp.mit.edu`, and fails unless one serves it as an unrevoked primary
  signing key with at least 60 days left. `publish.yml` now refuses a `GPG_PRIVATE_KEY` whose
  primary key has another fingerprint, so the job checks the key releases are signed with.
  `check-release-key.test.sh` covers each failure with throwaway keys. On 2026-10-17 only
  `keyserver.ubuntu.com` serves the key, which expires on 2028-04-06; docs/RELEASING.md says how
  to renew it.

### Removed

- **`.codex/config.toml` is no longer written** (#934). VibeTags wrote it whenever `AGENTS.md` was
  managed, with fixed content and no guardrail: `model = "o3-mini"` and
  `approval_policy = "on-request"` under a `[project]` table. Codex reads both keys only at the top
  level and documents no `[project]` table (its configuration reference, read 2026-10-09), so the
  file did nothing while reading as a model pin VibeTags imposed on every consumer. The owner chose
  to stop writing it without a deprecation release, since there was no behaviour to protect. An
  existing copy is left byte-identical; delete it or keep it as your own Codex configuration.
  `.codex/rules/vibetags.rules` is still written. The `Platform.CODEX_CONFIG` constant and its
  descriptor are gone, the README count drops to 46 config files, and this repository and
  `examples/multimodule` and `examples/gradle-multimodule` lose their copies.
  `CodexConfigRemovedTest` pins it.

### Documentation

- **What `@AIIgnore` on a nested type or a member hides, and from whom** (#940). It writes no
  glob to `.cursorignore`, `.qwenignore`, `.aiexclude` or Greptile's `ignorePatterns`, because only a
  top-level type owns a file, so a tool that reads only the ignore file still sees that code in its
  outer type's file. Excluding the outer file would hide its unmarked code too; the owner kept the
  under-exclusion, `docs/ANNOTATIONS.md` now states the limit, and `MemberLevelAIIgnoreGlobTest`
  pins that the outer file is not excluded.

### Fixed

- **A Groovy type in a differently named file gets a glob for that file** (#973). `Parcel` declared
  in `Shipping.groovy` was scoped to `**/Parcel.groovy`, a file that does not exist, so no
  path-scoped platform loaded its rule; groovyc's stub names nothing. The processor now lists the
  package's source directory where Gradle and GMavenPlus read it (`src/<sourceSet>/groovy/<package>/`,
  the source set taken from the stub's path) and uses the one file declaring the type outside a
  comment. GMavenPlus's stub directory (`generated-sources/groovy-stubs`, measured with
  gmavenplus-plugin 4.2.1) is now recognised too, so a Groovy interface built with Maven gets a
  `.groovy` glob instead of `<Type>.java`. Measured on real builds: `examples/groovy`'s Gradle with
  Groovy 6.0.0 and GMavenPlus with Groovy 5.0.2 both give `**/Shipping.groovy` for a class and an
  interface in `Shipping.groovy`. Sources outside the convention keep the old guess.
- **A no-op rebuild no longer keeps a stale glob after a type moves to another file** (#955,
  #973). The early exit's key (#834) hashed every source javac read, but a kapt stub of a class
  and a Groovy stub are byte-identical whichever file the type is declared in, and that file is
  what the rule's glob names. The key now covers the `.kapt_metadata` beside a kapt stub and the
  `.groovy` file found for a Groovy stub. Verified on a real Gradle build with the processor jar
  unchanged: renaming `Parcels.groovy` to `Shipping.groovy` and rebuilding moved both globs. The
  kapt half is verified by `SourceDigestTest` only, not on a Kotlin build. `SourceDigestTest`
  gains both cases; each failed before the change.
- **The dropped-processor warning stays quiet for Lombok run as a java agent** (#990). Lombok in
  the Eclipse IDE runs as `-javaagent`, not as an annotation processor, so its processor class can
  be missing from the processor path while its getters exist. A peer the JVM's own class loader can
  load now counts as present: `-javaagent` puts the jar there, and no verified wiring puts a
  processor there otherwise. Measured with real compilers and Lombok 1.18.42: ECJ 3.46.100 with
  `-javaagent:lombok.jar=ECJ` and VibeTags alone on `-processorpath` builds and prints nothing (it
  did before the change too, because ECJ's processor loader delegates to the JVM class path), and
  without the agent it still names Lombok while the build fails on the getter. Bazel 8.4.2 with
  Lombok and VibeTags as two separate `java_plugin`s builds with no warning, and with VibeTags alone
  warns and fails the same way. The Eclipse IDE itself was not run. `ProcessorCoexistenceTest`
  gains the agent case, which failed before the change.
- **A member naming a type another processor generates gets a qualified path** (#989). A guardrail
  on `total(ImmutableMoney)` or `attr(Order_)`, where Immutables or hibernate-processor generates
  the type, rendered it as the bare name, beside `toDto(com.example.Customer)` for every ordinary
  type: VibeTags collects the member in round 1, before the type exists, and javac's error type
  carries only the name the source wrote. The path is the element's identity in
  `.vibetags-locks`, granular rule file names and `.vibetags-baseline`, so it depended on whether
  the peer had run yet. VibeTags now looks such a member up again in the final round, where the
  type exists. **One-time rename:** a project with such a signature sees the path, its granular
  rule file name and its baseline entry change once, to the qualified form, on the first build
  with this version; rerun `-Avibetags.baseline.update=true` if it uses the enforcing mode. Members
  whose types all resolved in round 1 are named exactly as before. `GeneratedTypeSignatureTest`
  failed 3 of 3 before the change.
- **No more "redundantly supports both '*' and other annotation interfaces" warning.** From a
  project's second build on (a sidecar on record), or with transitive guardrails, the processor
  widened its supported types to `"*"` plus its own package, which javac's `processing` lint
  reports, so every `-Xlint:all` build of every consumer printed it. It now declares `"*"` alone,
  which already covers the package.
- `tools/bump-dependencies.sh`'s stable-only report treated a dot-qualified pre-release as stable
  (`1.7.0.Beta2`, `6.0.0.CR1`); its filter matched only a hyphen. `BumpDependenciesTableTest` now
  reads the filter out of the script and checks both spellings.
- **Under kapt, a rule's glob names the `.kt` file a class is really in** (#955). kapt hands the
  processor a `.java` stub, and the glob guessed `<Type>.kt`, which missed an `Invoice` declared in
  `Billing.kt`, a facade renamed by `@file:JvmName`, and a lowercase `ledgerutils.kt`; no
  path-scoped platform loaded those rules. kapt writes a `.kapt_metadata` file beside every stub
  whose entry for the type names its source file (measured on Kotlin 2.4.10, a member-less
  interface included). The processor now reads that entry for a type carrying `@kotlin.Metadata`,
  decoding only the stream's block data, and keeps the old guess when the file is missing or reads
  as anything else. A Groovy interface, whose stub carries no marker, is now recognised by
  Gradle's `groovy-java-stubs` directory and scoped to `<Type>.groovy`; a Groovy type in a
  differently named file still misses, since groovyc records nothing about the file.
  `examples/kotlin` gains `Billing.kt`, two classes in a file named after neither, and kapt and KSP
  write byte-identical rule files for it. `StubSourceNamesTest` and `GranularSourceFileGlobTest`
  pin it.
- **`.codex/rules/vibetags.rules` loads in Codex** (#969). Every rule passed `pattern` as a string,
  `prefix_rule("ls", "allow")`, and Codex requires a list of command tokens, so it refused the
  whole file: `codex execpolicy check --rules .codex/rules/vibetags.rules ls` failed on line 5 with
  "Type of parameter `pattern` doesn't match, expected `list`". The seven rules are now
  `prefix_rule(pattern=["ls"], decision="allow")` with the same commands and decisions, and the
  header comment loses its doubled `# #`. Checked with codex-cli 0.162.1: the regenerated file
  loads and all seven commands get their decision. An existing file is rewritten on the next
  build after upgrading. `CodexRulesSyntaxTest` pins the call shape.
- **Granular rules and ignore globs name the Kotlin or Groovy file the code is in** (#939). The
  glob was always `**/<Type>.java`, so in a Kotlin or Groovy module a rule's `paths:`, `globs:` or
  `applyTo:` named a file that does not exist, and no path-scoped platform loaded it. The KSP front
  end now names the real source file (`**/Types.kt` for every class of `Types.kt`). Under kapt and
  Groovy's stub generation javac sees a `.java` stub, which still says what it came from:
  `@kotlin.Metadata` gives `<Type>.kt` (and `<Name>.kt` for a file facade `<Name>Kt`), and
  `groovy.lang.GroovyObject` gives `<Type>.groovy`; a Kotlin class in a differently named file
  is covered by the #955 entry above, and a Groovy one still misses (docs/JVM-LANGUAGES.md). A
  Java type declared in another type's file is now scoped to that file instead of a nonexistent
  `<Type>.java`, and, like a nested type (#940), no longer writes an ignore glob that would hide
  the whole file. The file name reaches `BuildFingerprint` (invariant 12). `examples/kotlin` and
  `examples/kotlin-ksp` opt into `.github/instructions/`, so CI regenerates Kotlin rule files and
  compares the two front ends. `GranularSourceFileGlobTest` and `StubParityTest` pin it.
- **A release becomes Latest only once Maven Central serves it** (#946). The release was created
  with `--latest` before `publish.yml` ran, so when the first 1.4.0 publish failed the release page
  advertised a Latest release whose five poms answered 404. The release skill now creates it with
  `--latest=false`, and `publish.yml` waits until repo1.maven.org serves all five poms before it
  runs `gh release edit --latest`. A resume deploys only the modules repo1 does not serve yet, and
  skips the deploy when that is none. `ReleaseLatestAfterCentralTest` pins both halves. The README's
  install snippets still move in the release PR, so they lead Central by the length of the publish.
- **The `Central Bundle Shape` check now signs the bundle and reads its poms** (#949). It checked
  only the layout, so a missing signature or a pom without, say, `<scm>` would still have passed
  every pull-request check and been rejected after the release was tagged. The job now signs with
  a throwaway key and requires an `.asc` beside every file that `gpg --verify` accepts, and
  `check-central-pom.py` fails a pom that does not name its own coordinates or lacks a name,
  description, url, license, developer, or SCM connection and url, the list on Central's
  requirements page.
- **A release is one Maven Central deployment instead of five** (#863). Central counts each
  published deployment as a release against the organization's allowance of 7 a month, and
  `publish.yml` deployed each module separately, so 1.4.0 used 5 of them. It now deploys a release
  reactor (`.github/central-release/pom.xml`) and `central-publishing-maven-plugin` uploads all five
  modules as one bundle after the last, so a version costs 1, and a module that fails Central's
  validation no longer leaves the modules before it published. A resumed release passes
  `-DignorePublishedComponents=true`, which leaves out modules Central already has. The
  `Central Bundle Shape` check builds the same reactor and checks the single bundle against every
  module's coordinates, and `CentralPublishingBudgetTest` fails on a second deploy call or a
  published module missing from the reactor.
- **The Maven install snippet in the published `vibetags-annotations` and `vibetags-bom` poms
  names the release it ships in** (#948). Every release from 1.3.1 to 1.4.0 published a
  `<description>` telling Maven users to depend on 1.3.0: `tools/set-version.sh` rewrote the Gradle
  lines beside it but not the escaped `&lt;version&gt;` form. The snippets in those two poms and
  the CLI's jbang line now quote `${revision}`, which `flatten-maven-plugin` resolves in the
  published pom, so `set-version.sh` no longer edits them, and `BuildVersionParityTest` fails if a
  published description quotes any version but the current one.
- **PMD and CPD now run only on the JDK 21 leg of `build-maven`, as the docs said they did**
  (#947). `build.yml` skipped them on the other JDKs with `-Dmaven.pmd.skip=true`, a property no
  plugin reads (`maven-pmd-plugin` binds `pmd.skip` and `cpd.skip`), so both ran on JDK 25 and 26,
  where PMD reports findings that are artefacts of the newer JDK. The workflow now passes
  `-Dpmd.skip=true -Dcpd.skip=true`, and `BuildToolchainParityTest` fails any workflow or CI script
  that passes a skip property outside the set the plugins read.
- **Publishing runs on a pinned Maven 3.9 again, and every pull request now builds the bundles it
  uploads** (#945). The first publish of 1.4.0 put nothing on Central: GitHub's ubuntu-24.04 runner
  image had moved to Maven 3.10, and `central-publishing-maven-plugin` 0.11.0, the newest release,
  zips Maven 3.10's `maven-metadata-local.xml` and `_remote.repositories` into the bundle, which
  Central rejects (`Bundle has content that does NOT have a .pom file`). `publish.yml` now installs
  Maven 3.9.16, checks its SHA-512 and refuses to deploy on any other Maven. A new
  `Central Bundle Shape` job in `build.yml` builds the bundle of every published module with that
  Maven, without uploading it, and fails on any file Central would reject; until now a bundle was
  first built after the release was tagged. A resumed release (`workflow_dispatch` with the
  release's tag and `modules=all`) now also attaches the signed artifacts, when the release is the
  latest one. `docs/RELEASING.md` describes how to finish a release that published nothing.

## [1.4.0] - 2026-10-08

**Breaking, in a minor release.** 1.4.0 stops writing every output that
1.3.5 and later deprecated (#641, #664 to #677, #845), each with a compiler warning naming the file
and its replacement. The warning said the next *major* version; the removal ships in 1.4.0
instead, by the owner's decision. A build that never saw that warning is unaffected. See Removed.

### Removed

- **Four deprecated platform outputs are no longer written** (#645). Each was deprecated in 1.3.5;
  this is the removal that warning announced. Their keys are gone from the opt-in list, so an
  existing file is neither regenerated nor warned about: it is left byte-identical and stops
  tracking the annotations. Move any hand-written content to the replacement and delete the file.
  - `gemini_instructions.md`, replaced by `GEMINI.md` (Gemini CLI) or `.gemini/styleguide.md`
    (Gemini Code Assist). No Google product documents reading it; a last look before removal
    (GitHub code search of the `google-gemini` and `googleapis` organisations, and a web search)
    found no vendor source either.
  - `.cody/config.json` and `.codyignore`, replaced by `AGENTS.md`, which Amp reads. Sourcegraph
    ended Cody Free and Pro on 23 July 2025, and its docs describe neither file.
  - `.supermavenignore`, replaced by `.cursorignore`, which Cursor Tab reads. Supermaven announced
    its sunset on 21 November 2025.
  - `.clinerules` as a single file, replaced by the `.clinerules/` directory, which VibeTags already
    writes with an always-loaded `+vibetags-safety.md`. Cline's current docs describe only the
    directory. A leftover file activates nothing, and `vibetags init --platforms cline_granular`
    refuses to replace it.

  `CodyRenderer` is deleted with the `Platform` constants `GEMINI`, `CODY`, `CODY_IGNORE`,
  `SUPERMAVEN_IGNORE` and `CLINE`, and `vibetags init --list` no longer offers the five keys. The
  README counts drop to 43 platforms and 60 config files. `examples/basic`, `examples/multimodule`
  and `examples/gradle-multimodule` lose the fixtures, and `examples/basic` opts into the
  `.clinerules/` directory instead, so `ExampleOptInCoverageTest` needs no exemption for it.
  `RemovedPlatformOutputsTest` pins the removal; all 8 of its cases fail against the 1.3.8
  processor.
- **The other seventeen deprecated outputs are no longer written** (#720), on the same terms. The
  replacement each warning named is in docs/PLATFORMS.md, "Outputs removed in 1.4.0".
  - `.void/rules.md` (Void is archived and read `.voidrules`), `.mentatconfig.json` (Mentat read
    `.mentat_config.json`), `sweep.yaml` (Sweep is now a JetBrains assistant), `.plandex.yaml`
    (Plandex never read it), `.pearai/rules/`, `.ghostcoderignore`, `.doubleignore`,
    `.piecesignore` and `.ai/rules/` (no tool documents them).
  - `.claudeignore`, `.copilotignore` and `.antigravityignore`: none of the three vendors documents
    the file. Claude Code uses `Read` deny rules, Copilot a Content exclusion setting, Antigravity
    `read_file` Deny rules or `.gitignore`.
  - `.idx/airules.md` and `.amazonq/rules/`, whose products end on 22 March 2027 and 30 April 2027.
    The owner chose to remove them in 1.4.0 rather than hold them to a later major version, as the
    1.3.5 warning promised: use Antigravity's `.agents/rules/` and Kiro's `.kiro/steering/`, which
    VibeTags writes.
  - `.interpreter/profiles/vibetags.yaml` and `ellipsis.yaml`, which their tools no longer read, and
    `.zencoder/rules/`, which Zencoder removed in May 2026.

  With no deprecated output left, `DeprecatedServices` is deleted, and with it the deprecation
  warning, the `platform.deprecated` log event and `vibetags init --list`'s `[deprecated]` marker.
  `MentatRenderer`, `SweepRenderer`, `PlandexRenderer`, `InterpreterRenderer` and
  `EllipsisRenderer` are deleted with their 17 `Platform` constants, and so are the two merge
  shapes only they used: `JsonRulesMerge` (Mentat's JSON) and `YamlMergeShape`'s keyed buckets
  (Plandex). The prose formatter arms that `.coderabbit.yaml`, `.pr_agent.toml`, `.roomodes`,
  `.gemini/styleguide.md` and Greptile share were `INTERPRETER`'s and are `CODERABBIT`'s now; every
  one of those files is byte-identical. The README counts drop to 29 platforms, 47 config files and
  16 scoped-rule directories; both reactors go from 53 active services to 38.
  `examples/multimodule-indexed` opts into `.aiexclude` in place of `.claudeignore` and
  `.copilotignore`. `RemovedPlatformOutputsTest` covers all 22 outputs; its 19 new cases fail
  against the #645 commit.

### Added

- **A hand-written `.pr_agent.toml` gets the guardrails without losing its settings (#933).** The
  file is now merged the way `greptile.json` is (#639): VibeTags owns a delimited span inside the
  `extra_instructions` strings of `[pr_reviewer]` and `[pr_code_suggestions]`, adds a table or key
  the file lacks, and keeps every other byte. A document it cannot merge without guessing is left
  alone with a warning naming why; the log records `write.skip reason=` with the merge's reason
  (`duplicate-table`, `not-multiline-string`, `unclosed-span` and the rest). Until now such a file
  was skipped outright, and before that overwritten. A `[` line inside a multi-line string or a
  multi-line array is a value, not a table, so it neither ends a table early nor gets the key added
  a second time, and a quoted name (`["pr_reviewer"]`, `'extra_instructions'`) is the same table
  or key as the bare one; a UTF-8 byte order mark in front of the first header does not hide it.
  `TomlValueSpansTest` (11 cases) and
  `aHandWrittenPrAgentConfig_keepsItsSettingsAndGainsTheGuardrails` cover it; the latter failed before
  the change.
- **`vibetags-cli/README.md`.** The CLI's flags, exit codes and limits were spread over a USAGE.md
  section and the usage text in `Main`. The new README puts them in one place, with examples for
  each command and check. The output it shows comes from running the CLI against scratch
  projects. Linked from the README, the docs index and the repository layout notes.

### Changed

- **A release puts 84 files on Maven Central instead of 150 (#863).** Central allows an
  organization 1,167 files and 7 releases a month and rate-limits one that stays over, and
  September 2026 was over both. The publishing plugin's default sent SHA-256 and SHA-512 beside
  the MD5 and SHA-1 Central requires, and CycloneDX wrote each SBOM as XML as well as JSON. The
  `central-publish` profile now sets `<checksums>required</checksums>` and every published module
  writes `-cyclonedx.json` only; anyone fetching the `-cyclonedx.xml` classifier will find no new
  versions of it. Measured on a local bundle of `vibetags-annotations` built with the upload
  pointed at a closed port: 30 files before, 15 after, 36 and 20 once CI signs them.
  `CentralPublishingBudgetTest` pins both settings. `docs/RELEASING.md` and the release skill now
  count the month's tags before a release, with a cadence of at most 3 a month.
- **`.aiexclude` is written beside `GEMINI.md`** (#645). It needed `gemini_instructions.md` or an
  active `AGENTS.md` beside it, so a Gemini user who followed the deprecation notice to `GEMINI.md`
  would have lost `.aiexclude` regeneration without a word. The orphan warning that suggests
  creating `.aiexclude` follows the same pairing, so a project with `GEMINI.md`, `@AIIgnore` or
  `@AILocked`, and no `.aiexclude` now gets that warning.
- **Gemini's section wording is registered under `GEMINI_MD`** (#645). It lived under the removed
  `GEMINI` platform, which `GEMINI.md` reached as an alias through `Platform.rendersAs()`. No
  platform is an alias now; the seam stays for the next one. `GEMINI.md` prints the same bytes.
)
- **Test counts in the docs re-measured.** `docs/architecture/testing.md` carried a 0.7.x-era
  per-class table and totals of 1484 and "724+" tests; it now points at `docs/TESTS.md`, the
  maintained map. The tier table in `TESTS.md` is re-measured on 2026-10-06: 2655 tests in 208
  classes for `mvn test`, 3625 in 320 for `mvn test -Pe2e`, against 957 and 1546 on 2026-08-10.
- **Three more of this repository's own classes carry `@AIContext`.** Each states a fact that
  lives in another file or another build, so the class cannot show it: `SourceDigest` (an input
  that shapes output but is not an option, opt-in or `.vibetags-*` config must be hashed, and a
  test that compiles once never reaches the early exit to notice), `TransitiveManifest` (its JSON
  is read out of JARs already on Maven Central by other processor versions) and
  `EnforcementBaseline` (consumers commit the file, and `GuardrailEnforcer` answers an
  unrecognised format with a warning and a pass, so dropping format 1 turns enforcement off on
  upgrade). `@AICore` was tried first and put the always-loaded block in `CLAUDE.md` at 8,213
  bytes against its 7,000 budget (#752). The facts matter when one of these files is edited,
  which is when its scoped rule loads, so the block grows by 34 bytes instead.
- **PMD 7.27.0 -> 7.28.0 (#889).** 7.28 adds `OnDemandImport` to the best-practices category,
  which `pmd-ruleset.xml` imports whole, and it fired 5 times: three wildcard imports in the
  processor (`AIGuardrailProcessor`, `FormatterRegistry`, `PlatformDescriptors`) and the JMH
  wildcard in both `load-tests` benchmarks. They are explicit imports now and the rule stays live,
  since the rest of `src/main` already follows it. A new formatter or renderer therefore needs its
  import in the registry that lists it; the compiler says so if it is missing. The dependabot PR
  failed 10 jobs on the processor's 3 findings and never reached the 2 in `load-tests`.
- **Dependencies:** ArchUnit 1.5.0 -> 1.5.1 (#890), async-test-lib 1.12.2 -> 1.12.4 (#894, #897),
  `gradle/actions/wrapper-validation` 6.3.0 -> 6.4.0 (#893), `anthropics/claude-code-action`
  1.0.235 -> 1.0.239 (#896), and the evals' pinned `@anthropic-ai/claude-code` 2.1.283 -> 2.1.286
  (#895). #890's red Gradle jobs were Maven Central answering 403 to the new ArchUnit POM, not
  the bump.

### Fixed

- **A reactor root's Markdown aggregate states the scoped-rules index once (#930).** Each module
  rendered its own `## Scoped Rules Index` heading and its 378-byte note, and the merge stacked them,
  so they repeated once per module: 20% of blindbean's `GEMINI.md` and 24% of codekarta's. The merge
  now writes the heading and note once, after the module blocks, with every module's lines under
  them. It does so only when every module's section has the shape the renderer emits and the notes
  agree; otherwise, as with two processor versions in one reactor, the stacked form is kept. The
  sidecar format is unchanged. `examples/multimodule-indexed`'s `copilot-instructions.md` loses its
  second copy. `aReactorRootStatesTheIndexPreambleOnce` failed before the change.
- **The scoped-rules index names a role file once per package (#931).** An element routed onto a
  role file by `.vibetags-roles` kept a line of its own with the file repeated:
  async-test-lib's root `GEMINI.md` had 83 such lines, 8,744 bytes, pointing at 5 files. Elements
  of one package in one role file now share a line,
  `<elements in="a.b" rules=".claude/rules/api.md">C, D</elements>` in `CLAUDE.md` and
  `` - `a.b`: `C`, `D` → `.gemini/rules/api.md` `` in the Markdown aggregates. A role-file entry
  for a single element keeps its one-element form, which is shorter. `examples/all-tiers` changes
  accordingly. `elementsSharingARoleFile_shareOneIndexLine` failed before the change.
- **`vibetags doctor` checks a reactor module by module (#929).** It read only the root build file,
  so a Maven reactor whose root only manages `vibetags-processor` and whose modules declare it was
  told the annotations "will not compile" and exited 1, while a processor that was only managed
  counted as wired. Doctor now follows the root's `<modules>` (profile-scoped and nested ones
  included) or the Gradle settings file's `include(...)`, and checks each module whose sources
  import the annotations, against its own build file and what it inherits from the root. Each
  unwired module is named; a module with no annotations needs nothing. Four `DoctorCommandTest`
  cases failed before the change; codekarta, the consumer in the issue, now reports `6 use the
  annotations, all wired` and exits 0.
- **A nested type's scoped rule loads for the file its code is in.** The glob was built from the
  type's own simple name, so `Ledger.Entry` got `**/Entry.java`: no such file exists, and the rule
  never loaded when `Ledger.java` was opened, or an unrelated `Entry.java` elsewhere loaded it. A
  member of a nested type files under that type and had the same glob. The glob now names the
  outermost enclosing type's file, `**/Ledger.java`. The file a nested type is in reaches the build
  fingerprint, so moving `Entry` into a file of its own regenerates the glob; for every other
  element the fingerprint is unchanged. `NestedTypeRuleGlobTest` failed before the change.
- **`vibetags doctor` reads a Gradle `include` that spans lines.** Only the line holding `include`
  was read, so `include(` with one project per line below it listed no module and doctor fell back
  to the root-only check above, and a Groovy `include 'core',` continued on the next line lost
  every project after the first. The arguments are now read to the closing parenthesis, or across
  every line ending in a comma. Two `DoctorCommandTest` cases failed before the change.
- **`vibetags doctor` reads a Gradle multi-project with no root build file.** The settings file
  alone lists the projects and each configures itself, but doctor looked only for
  `pom.xml` or `build.gradle[.kts]` at the root, reported "no build file found" and exited 1
  without reading a module. A root `settings.gradle[.kts]` is now the build file when there is no
  other. `gradleReactorWithNoRootBuildFile_readsEachProject` failed before the change.
- **Upgrading a pre-marker file keeps the hand-written text below a long legacy block (#936).** The
  end of an XML-shaped legacy block was looked for only in the first 2,000 characters after its
  header, so a block longer than that (a dozen guardrails) read as running to the end of the file,
  and everything below it was dropped. The block now ends at its first `</project_guardrails>`,
  wherever it is, plus the `<rule>` lines a block closes with; a block without one keeps the
  bounded search. `aLongLegacyBlock_keepsTheHandWrittenSectionBelowIt` failed before the change.
- **The orphan sweep looks past a UTF-8 byte order mark, as the writer already did.** An editor that
  saves UTF-8 with a BOM puts U+FEFF in front of the file. In a rule file with no front matter it
  kept the first-line start marker from owning its line, so the sweep took the file for not ours and
  a removed guardrail stayed in it; in one with front matter the block went, but the header left
  behind no longer opened the file, so a rule file holding nothing but its globs was kept. The BOM
  is set aside while the file is judged and written back with what remains.
  `deletesFile_whenAByteOrderMarkPrecedesTheMarkers` and
  `aRuleFileSavedWithAByteOrderMark_isStillSweptWhenItsAnnotationGoes` failed before the change.
- **A hand-written `.pr_agent.toml` or `.codex/config.toml` is no longer overwritten.** TOML has
  nowhere for a marker line, so VibeTags writes both files whole, and it replaced whatever was there:
  a team's PR-Agent settings the first time `.pr_agent.toml` counted as an opt-in, and a project's
  Codex configuration (model, MCP servers) the first time `AGENTS.md` was managed, which writes
  `.codex/config.toml` implicitly. Each is now replaced only when it is empty or carries the
  generated header; otherwise it is left exactly as it is, with a warning that says why it carries no
  guardrails and how to hand it over. The log records `write.skip reason=hand-written-whole-file`.
  `aHandWrittenCodexConfig_isNotOverwritten` and `aHandWrittenPrAgentConfig_isNotOverwritten`
  failed before the change.
- **A test-compile with no annotations no longer empties the ignore files.** Ignore files
  (`.cursorignore`, `.aiderignore` and the rest) were rewritten from every round, even one that
  found no annotation. In a single-module Maven or Gradle build, the test-compile round sees only
  the test sources; when they carry no annotation it rendered an empty exclusion list and wrote it
  over the main round's, so every `mvn test` or `mvn package` left the ignore files with an empty
  block. A reactor module with no annotations, compiled after the one that has them, did the same
  to the shared root file. Now an ignore file is rewritten from an empty round only when the
  content is the merge of every module's sidecar, which is what still retires the last
  `@AIIgnore` of a reactor. `anUnannotatedTestRoundKeepsTheMainSourcesIgnoreGlobs` and
  `anUnannotatedReactorModule_leavesTheSharedIgnoreFileAlone` failed before the change;
  `removingTheLastIgnoreInAReactor_clearsItFromTheSharedIgnoreFile` pins the case the narrower rule
  keeps, and fails if the ignore term is dropped outright.
- **A module leaving the reactor no longer deletes the hand-written text in its rule files.** The
  departed module's granular rule files were deleted by name, so a note the developer had added
  below the markers went with them, the one thing invariant 2 says never happens. The orphan sweep
  already removed only the generated block; the departure now does the same, deleting the file
  only when nothing of the developer's is left, and leaving a same-named file with no markers
  alone. `moduleRemovedFromTheReactor_keepsTheHandWrittenTextInItsRuleFile` failed before the
  change.
- **A rule file whose generated block could not be removed is retried by the next build.** When the
  orphan sweep takes a guardrail out of a granular rule file that also holds the developer's own
  text, it rewrites the file instead of deleting it. A failed rewrite (a file an editor holds open
  on Windows, a read-only directory) was swallowed, and the cache entry still vouched for the file,
  so every later unchanged build short-circuited and the removed guardrail stayed in the file. The
  failure is now a warning, and the entry is marked failed so the next build retries, as a failed
  delete already was (#867). `aRuleFileThatCouldNotBeRewritten_isScrubbedByTheNextBuild` failed
  before the change.
- **`vibetags doctor` no longer says the annotations "will not compile" when they arrive through
  the processor.** The processor's pom declares `vibetags-annotations` as a compile dependency, so a
  build with `vibetags-processor` as a Maven `<dependency>` (scope `provided` or `compile`) or a
  Gradle `compileOnly`/`implementation`/`api` dependency compiles the `@AI*` annotations without
  naming them. Doctor only looked for the string `vibetags-annotations` in the build file, so it
  reported a finding and exited 1 for four of the five consumer repositories in the regression
  sweep, all of which compile. It now prints `annotations dep: yes (through the vibetags-processor
  dependency)`. A processor reached only through `annotationProcessorPaths` or Gradle's
  `annotationProcessor`, or with a `test` or `runtime` scope, is still a finding. Four
  `DoctorCommandTest` cases; the two healthy ones failed before the change.
- **A field or method annotated `@AIIgnore` no longer becomes a file glob (#926).** Every
  exclusion file (`.cursorignore`, `.aiexclude`, Greptile's `ignorePatterns` and the rest) wrote
  it as `**/<memberName>.java`: a glob for a file that does not exist, or for an unrelated file
  that happens to share the name. `examples/multimodule-indexed` carried
  `**/cachedExpiryEpochDay.java` for a `private transient long`. Only a type contributes a glob
  now, as `@AILocked` already did for `.aiexclude`; the member is still excluded in every prose
  output that can name it. A module whose only `@AIIgnore` is on a member contributes nothing to
  an ignore file, rather than a header with no globs under it. `MemberLevelAIIgnoreGlobTest`
  failed 2 of 2 before the change.
- **A nested type annotated `@AIIgnore` or `@AILocked` no longer becomes a file glob either.** It
  was written as `**/<NestedName>.java`, a file that does not exist, while its code is in the
  outermost type's file: an unrelated file of that name was hidden and the code meant to be was
  not. Only a top-level type contributes a glob now; the nested type is still excluded or locked
  in every prose output. Hiding the whole outer file instead would hide code nobody marked.
  `aNestedTypeIsNotWrittenAsAFileGlob` failed before the change, for both annotations.
- **A module that gave up waiting for the generation lock released it for other processes on
  Linux (#923).** Every waiter opened its own channel on `.vibetags-generate.lock` and polled
  `tryLock()`. The JDK takes `fcntl` locks on Linux, which belong to the process, so when a waiter
  timed out or was interrupted and closed its channel, the holder's lock was gone while the holder
  still reported it held. A second build on the same root, a Gradle daemon beside a Maven run,
  could then generate concurrently, which is the interleaving #908 added the lock to prevent.
  `.vibetags-baseline.lock` used the same poll. Waiters in one JVM now queue at an in-JVM gate
  before any of them opens a channel, so only the thread about to hold the lock has the file open.
  The gate is an interned string's monitor and a system property, because each processor
  classloader has its own copy of the class. Windows locks per handle and never had the bug.
  `GenerationLockTest` starts a second JVM after a waiter gives up and asserts it cannot take the
  lock; on Linux JDK 21 it failed before the fix.
- **`vibetags doctor` judged markers differently from the writer (#919).** It flagged a file when
  one marker literal appeared and the other did not. The writer only counts a start marker that
  owns its line outside a code fence, closed by the first end line after it. So doctor passed an
  end above its start, and a real block that lost its end next to a fenced example of the pair,
  both of which the next build repairs by discarding text or refuses; and it failed a CI gate on a
  marker quoted inside a sentence, which the writer ignores. Doctor now asks the writer through
  `GuardrailFileWriter.hasBrokenMarkers`, built on the same search the write path uses. Three
  `DoctorCommandTest` cases were red before the change.
- **`vibetags doctor --context` counted hand-written text as generated (#919).** The report found
  the block with the same literal search, so a marker quoted in prose above the block made it
  count everything from the quote down: 207 B reported as generated in a test file whose block
  was 102 B. It now uses the writer's `indexOfBlockStart` and `indexOfMarkerLine`, and reports the
  one block the writer manages.
- **One unlistable directory turned off doctor's Groovy and Kotlin checks (#922).** The project
  was walked once per file type, and the first directory doctor could not list ended each walk,
  so a root-owned directory such as a database volume left the checks with whatever came before
  it, often nothing, and was reported once per file type. The project is now walked once; the
  directory is one finding and every readable source is checked.
- **`vibetags doctor --classpath` aborted on an unlistable directory in a class directory
  (#921).** `Files.walk` threw it as an `UncheckedIOException` the `IOException` handler did not
  catch, so doctor printed a bare `AccessDeniedException` and stopped after the marker line, with
  no Kotlin check and no result. The class directory is now walked file by file: an unreadable
  directory or class file is one more finding and the rest still counts.
- **`vibetags doctor --help` and `vibetags init --help` failed with exit 2 (#920).** Only a
  `--help` in first position was recognised; after a command it was a stray argument. `--help`
  and `-h` now print usage and exit 0 wherever they appear.
- **`vibetags init --platforms` mishandled blank and repeated entries (#920).** `,cursor` or
  `claude,,cursor` failed the whole command with `unknown platform key(s): ` and no key named;
  `claude,claude` reported the key as both created and already active. Blank entries are now
  skipped, repeats collapse to one, and a list with no key left is the usual "Nothing created"
  usage error.
- **A round skipped as unchanged flushed the shared write cache without the generation lock
  (#916).** When another processor generates sources after the first round was skipped, the round
  clears its recorded source digest and flushes `.vibetags-cache`. That flush re-reads and rewrites
  the root file, and the merge on flush (#907) is not a lock: racing a sibling's generation flush,
  either side's changes could be lost, the clear included, leaving a digest that vouches for the
  skip. In a reactor that flush now takes `.vibetags-generate.lock` like generation's do. The branch
  is rare, so the ordinary early exit waits on nothing. `ParallelReactorGenerationTest` holds the
  lock while a rebuild takes that branch through a wrapper processor that generates a source; the
  rebuild finished while the lock was held before the change and waits for it after.
- **The `vibetags-self-check` pre-commit hook exited 127 on Windows outside Git Bash (#905).**
  Run from PowerShell or cmd, pre-commit found bash through `PATH`, which there is the WSL
  launcher in `WindowsApps`. WSL bash read the backslashed script path as escapes, so the hook
  failed before `tools/self-check.sh` started. The hook now runs the script as a git `!` alias,
  which Git runs with its own shell from the repository root on every platform. Verified from
  PowerShell and from Git Bash: both run the 25 s regeneration and pass.
- **Two copies of the processor in one JVM could write through the same temp file.** The root
  `.vibetags-baseline` and `.vibetags-cache` are written to `<name>.<pid>-<n>.tmp` and renamed
  into place, with `<n>` from a static counter. A parallel reactor that loads the processor once
  per module has one counter per copy, each starting at zero, so two modules wrote
  `.vibetags-baseline.<pid>-1.tmp` at once: one rename moved bytes its writer never produced and
  the other failed with `NoSuchFileException`. The name now carries a random tag drawn once per
  class load, `<name>.<pid>-<tag>-<n>.tmp`. Found by the two-classloader test written for #911.
- **Enforcement baselines were recorded unlocked when a sibling module loaded the processor in
  another classloader (#911).** `EnforcementBaseline.update()` took `.vibetags-baseline.lock` with
  `lock()`. A file lock belongs to the whole JVM, and the per-root monitor in front of it only to
  one copy of the class, so under `mvn -T` or Gradle `--parallel` the second module got
  `OverlappingFileLockException` and merged with no lock: the #554 lost update again. It now polls
  `tryLock()` through `GenerationLock`, which waits in both cases. Like generation, a wait over two
  minutes proceeds unlocked instead of hanging the build; before, a lock held by another process
  was waited on indefinitely. Two new `EnforcementBaselineTest` cases failed before the change: one
  holds the lock outside the monitor and sees `update()` write anyway, and one records from two
  classloaders at once and lost an approval in round 0.
- **In a parallel reactor the last write-cache flush dropped every sibling's cache entries
  (#907).** Each module's processor loads `.vibetags-cache` before any of them generates, and
  `WriteCache.flush()` wrote that whole loaded view back, so the last module to flush erased the
  entries, fingerprints, sidecar stamp and source digests its siblings had flushed since. Nothing
  was wrong in the output, but the early exit and the per-file fast path missed on the build after
  a parallel one. A flush now re-reads the file and replaces only what this instance changed: the
  keys it recorded or removed, its own module section, and the root stamp if it set one. An entry
  is still kept exactly as its writer recorded it, so the merge cannot pair one writer's hash with
  another's file attributes. `WriteCacheTest` drives two instances loaded before either flushes;
  two of its three new cases failed before the change. Measured on `examples/multimodule` (#915):
  the second of two `clean verify` builds under `-T 4` took the cache fast path for 285 of 544
  file writes before the change and 544 of 544 after, the same as a serial build; the other 259
  fell back to read-and-compare. Identical in three runs each.
- **A parallel reactor could drop a module's region from the root files (#908).** Under `mvn -T`
  or Gradle `--parallel`, a module that read the sidecars before a sibling saved one could write
  `CLAUDE.md` and the other root files last, from a merge without that sibling, and the region
  stayed missing until the next build. Module rounds now generate under an exclusive lock on
  `.vibetags-generate.lock` at the root (empty; gitignore it), taken around `generateFiles()` in
  `process()` so the locked step order is untouched. The lock polls `tryLock()` because a second
  module in the same JVM gets `OverlappingFileLockException` rather than a wait, and it never
  fails a build: an unusable lock or a wait over two minutes proceeds unlocked and logs
  `generate.lock.skip reason=`. The root round, single-module builds and a root with no opt-in
  take no lock and create no file. Lock files no longer count as configuration in the early-exit
  key, or the lock appearing would have cost every module its early exit on the next build
  (`SourceDigestEarlyExitEndToEndTest` caught it). `ParallelReactorGenerationTest` holds one module between its sidecar read and its write
  through a test-only seam, since the window is milliseconds: red 3 of 3 before, green 3 of 3
  after, and red again with the lock planted to give up on `OverlappingFileLockException`.
- **In a parallel reactor the write cache could vouch for another module's bytes.** Every
  module of a `mvn -T` or Gradle `--parallel` build writes the root files through its own
  `WriteCache` over the one `.vibetags-cache`. The writer stat'ed the file after moving its bytes
  into place, and a file it found already current after reading it, so a sibling's write landing
  in between paired this module's hash with the sibling's size and mtime. The cache then reported
  the file unchanged while it held other content, and the write that would have fixed it was
  skipped. How that reaches a user is reasoned, not reproduced end to end: a later build that
  renders an earlier body again, such as after a module is removed, keeps the departed module's
  region. A write now records the staging file's attributes, which a rename keeps. A file found
  current is recorded only when a stat before the read and one after it agree on size, full
  mtime and file key (the inode on Linux and macOS); otherwise it is marked for re-checking next
  build. The second stat guards an interleaving reasoned from the code, a replacement before the
  read followed by a third write of the same size in the same millisecond; no test has made it
  fail. `WriteCacheCrossInstanceAsyncTest` reproduces the defect with 8 writers on one file:
  reverting the write-path fix or the found-current fix fails it in 3 of 3 runs on Windows.
- **`.aiexclude` no longer gets an empty header block for each module with nothing to exclude.**
  `AiExcludeRenderer` always emitted its three-line header, and the reactor merge wraps every
  non-blank contribution, so each module and each source set without an excludable type added a
  header with no globs under it. This repository's own `.aiexclude` held two empty copies (main and
  test rounds) and nothing else, and three of the six headers in `examples/multimodule` had no
  globs under them. `IgnoreFileRenderer` stopped doing this for the other ignore files in #328;
  `.aiexclude` has its own renderer and was missed. It now decides on the globs it emitted rather
  than on the model, because a locked member is real but cannot be named by a glob. Pinned by
  `AiExcludeEmptyContributionEndToEndTest`, which failed on the old renderer with the header-only
  output.
- **A guardrail file saved as UTF-16 now says so instead of `Input length = 1` (#878).** Windows
  PowerShell 5.1's `echo "" > CLAUDE.md` writes UTF-16 LE with a byte order mark (checked: the
  file starts `FF FE`). VibeTags reads and writes UTF-8, so every build warned
  `Failed to write AI rules file: ... - Input length = 1` and the file never got its guardrails,
  with nothing saying why. The warning now names the encoding (`it is saved as UTF-16LE`, or
  `it is not valid UTF-8` for a legacy single-byte file) and says to re-save the file as UTF-8,
  and the log records `write.skip reason=not-utf8 encoding=`. The file is still left
  byte-for-byte unchanged: transcoding it would change its encoding under the user. A coding
  failure that does not come from the file keeps the plain message.
- **Instruction Evals and the Inquisitor run on a Claude subscription token as well as an API key
  (#632).** Both workflows looked only for `ANTHROPIC_API_KEY`, so a repository holding a
  `CLAUDE_CODE_OAUTH_TOKEN` secret (from `claude setup-token`) skipped both gates for good. The
  preflights now accept either secret and the model steps receive both; an unset one is dropped
  before the eval harness starts. `ModelCredentialGateTest` pins the two halves together. The
  workflow header and `evals/README.md` also quoted a default run of 15 and 12 sessions; with 6
  tasks it is 18.

## [1.3.8] - 2026-09-28

**Upgrading: what moves in your committed files.** A project whose test sources carry guardrails
gets one generated block per Markdown aggregate instead of two stacked copies (#841): `AGENTS.md`,
`GEMINI.md`, `llms.txt`, `.cursorrules`, `.github/copilot-instructions.md` and the other prose
files lose their second header and repeated section headings, and the test round's entries move
into the matching section. No guardrail line is dropped: across this repository and its examples,
44 files had 441 lines deleted and 50 re-inserted into merged sections, and no distinct line
disappeared from any of them. A project without annotated test sources sees no change.

A project that opts into a granular directory beside its aggregate (`.claude/rules/` with
`CLAUDE.md`, and the four other pairs) sees every scoped-rules index line rewritten once (#839):
elements are grouped one line per package instead of one line each. The same elements are named,
and no rule file moves.

### Added

- **The self-check runs before the commit, not one CI round-trip after the push.** `build.yml`'s
  "Verify VibeTags' Own Guardrails Are Current" step now calls `tools/self-check.sh`, and a
  `vibetags-self-check` pre-commit hook runs the same script on any commit touching
  `vibetags/src/`, `vibetags-annotations/src/`, `vibetags/pom.xml` or `README.md`. The drift it
  catches had reached CI five times: a line added above a locked method moves its range in
  `.vibetags-locks` (#687, #793, #797, #862), and a regeneration moved the `.claude/rules/` line
  count README.md quotes (#861), so the script also runs `ProjectFactsConsistencyTest` after
  regenerating. It deletes the gitignored `.vibetags-mod-*` sidecars and `.vibetags-cache` first,
  as a clean clone has none (#794). 30–45 s here. `SelfCheckGateWiringTest` pins both callers to the
  script.

### Changed

- **A rebuild of unchanged sources decides before the collection walk (#834).** The fingerprint
  short-circuit needed the walk's result, and the walk was most of what a no-op rebuild allocated.
  The first round now hashes every source file it was given, with the version, options, module,
  opt-ins and `.vibetags-*` configuration, and skips the walk when that matches the module's last
  clean run and every output is still byte-stable. At 1000 annotated classes on files on disk, a
  no-op rebuild allocates 18.4 MB of VibeTags' own against 64.2 MB before, and a cold build 55.0 MB
  against 51.5 MB for the hashing. It stays off wherever something after the walk needs its
  result (check mode, enforcement, inherited or published manifests). `init()` also reads the root's
  sidecars once instead of twice, which is why a rebuild had cost more than a cold build. The note
  says "(source digest ...)" where it said "(fingerprint ...)", and `vibetags.log` records
  `round.skip reason=sources-unchanged`.
- **A build that warns can take the early exit too, and repeats its warnings (#856).** Validation
  warnings come from the walk, so #834 never skipped a build that raised one, and a project keeping
  one warning around walked every element on every rebuild. The warnings and notes validation prints
  are now recorded with the source digest (`# source-diagnostic:` lines in `.vibetags-cache`) and
  printed again by a skipped build, in its first round, anchored to the same element: same text,
  same file, line and column, and the same count, so `-Werror` fails the rebuild as it failed the cold
  build. On the load tests' own fixture, where every 14th class warns, a no-op rebuild at 1000 classes
  allocates 18.8 MB of VibeTags' own against 56.9 MB. A build that printed more than 1000 diagnostics,
  or whose method-body scanner warned, still walks next time.
- **Each source file is resolved once per round, and `init()` no longer parses sidecar bodies
  (#857, #858).** Module identity, the early exit's digest and the partial-round ledger each mapped
  every root element to its source file themselves; they now share one mapping. `init()` asked
  whether any sidecar records elements, or holds a withdrawn `TESTING.md` fallback, by parsing every
  sidecar in full; it now streams each past and keeps no rendered body. At 1000 annotated classes on
  files on disk, a cold build allocates 49.7 MB of VibeTags' own against 54.6 MB, and a no-op rebuild
  17.3 MB against 18.5 MB (the two changes measured together).
- **The scoped-rules index names each package once (#839).** A collapsed aggregate's index wrote one
  line per element and repeated the element's whole package on every one. It now writes one line
  per package, `<elements in="com.example.a">Alpha, Beta</elements>` in `CLAUDE.md` and
  ``- `com.example.a`: `Alpha`, `Beta` `` in the Markdown aggregates; the prefix, a dot and a name
  are the element again, so nothing is lost and every name stays greppable. On this repository
  `CLAUDE.md` went from 13,444 to 12,873 bytes and `GEMINI.md` from 6,988 to 6,575. Hoisting one base
  over the whole index, the alternative #847 named, would have saved about as much but differs per
  source set, and the main and test rounds' index lines are merged into one section; a per-line
  group merges as it stands. Tests that asserted an element was absent from an indexed file now
  use `ProcessorTestHarness.mentions`, because a literal FQN no longer occurs in a grouped line and
  those assertions could no longer fail.
- **Markdown aggregates render one document per module, not one per source set (#841).** #839 did
  this for `CLAUDE.md`; every other prose aggregate still stacked the test round's body, header and
  all, under the main round's. On this repository that was 289 bytes of `AGENTS.md`, 562 of
  `GEMINI.md` and 426 of `llms.txt`, all loaded on every session by the tools that read them.
  `MarkdownSectionMerge` joins the bodies section by section and declines, keeping the old
  concatenation, on any shape it does not know. Fourteen renderers declare it, and
  `MarkdownSourceSetMergeEndToEndTest` fails for one that does not.
- **`.vibetags-locks` writes its header once per module, not once per source set (#851).** A module
  with annotated test sources repeated the two header comments and the `{"type":"format"}` record;
  readers skip both, so nothing was misread, but the CI Locked Files Guard parses this file on every
  pull request. `LocksReportMerge` joins the source sets as a union of lines, and no lock can be
  lost to it: two locked elements always differ in `element`.

### Deprecated

- **`.zencoder/rules/` (#845).** Zencoder's changelog says custom rules were phased out from March
  2026 and removed in May 2026, naming `AGENTS.md` as the replacement, and its old rules page now
  redirects to Skills. The inference the 1.3.7 re-check could not close, whether "custom rules"
  meant this directory, is closed by the July 2025 entry that calls the glob-scoped project
  instructions "now evolved into Skills" and by a Context Management page that lists no rule files;
  both were read in a browser, since the docs refuse other clients. An opted-in build now prints
  the deprecation warning naming `AGENTS.md` and `.agents/skills/`, and the directory is still
  written until the next major version (#720).

### Fixed

- **A marker pair shown as an example in a fenced code block is left alone.** Each marker owns its
  line inside the fence, so the writer took the example for the managed block: its contents were
  replaced by the generated rules on every build, rendered as code no agent reads as guardrails,
  and a real block below it was never refreshed. The block is now looked for outside fences.
  `MarkerInProseTest` pins it.
- **A reactor root that compiles sources of its own no longer blocks its modules' writes.** The
  partial-round guard consulted every sidecar whose directory contains the round's sources, and the
  root's contains every module's. Its elements are never produced by a module round, so while that
  sidecar existed, a module that keeps one annotated source out of its build was refused as partial
  on every compile, its first included. A parent module's sidecar is no longer consulted.
  `PartialRoundGuardrailLossTest` pins it.
- **A stray START marker no longer costs the text after it (#865).** A marker file with a START
  line and no END was repaired by deleting everything after START, on the assumption that it was a
  generated block that lost its END. When the START line was an example the developer pasted, their
  text after it went with it. The repair now runs only when the generated header follows START;
  otherwise the file is left untouched with a WARNING saying how to fix it. The repair also no
  longer runs for a round with no annotations, the one case every other path refuses.
  `GuardrailFileRecoveryEndToEndTest` and `GuardrailFileWriterEdgeCaseTest` pin both.
- **A rule file that could not be deleted is retried by the next build (#867).** An orphaned rule
  file the sweep failed to remove (held open by an editor or indexer on Windows, a read-only
  directory) kept its write-cache entry, so every later unchanged build short-circuited and the
  stale guardrail stayed until a source changed; the failure was only a DEBUG line. It is now a
  WARNING, and the failure is recorded as a cache row that matches no file, as a failed write is.
  `GuardrailLifecycleEndToEndTest` and `GuardrailFileWriterEdgeCaseTest` pin it.
- **A nested module's sidecar written on Windows is no longer pruned by a Linux build of the same
  tree (#868).** `modulePath` was `Path.toString()`, so Windows wrote `services\api`, which Linux
  resolves as one filename, reads as a departed module, and prunes with its rule-file stems. It is
  now written with forward slashes and read that way whatever wrote it. Sidecars are gitignored:
  a Windows build rewrites each nested module's sidecar once, which costs one full reactor round
  and changes no committed file. `MultiModuleAggregationTest` pins both sides.
- **Two modules that resolve to the same module id are reported (#869).** Ids are sanitised paths,
  so `a/b` and `a_b` (or a module named `core__test` beside `core`'s test source set) shared one
  sidecar and one region, and each one's build silently replaced the other's guardrails; the only
  warning blamed the compilation's sources. A WARNING now names both modules and the
  `-Avibetags.module` override that separates them. Ids are unchanged: renaming them would move
  every committed region marker. `MultiModuleAggregationTest` pins it.
- **Editing an annotation's array or moving text between two of its members is no longer skipped
  as unchanged (#870).** The fingerprint extractors joined array members with a bare `,` and fields
  with `|`, so `forbidden = {"a,b"}` hashed the same as `forbidden = {"a", "b"}`, and
  `@AITemporary(expiresOn = "x|y", reason = "z")` the same as `("x", "y|z")`, while each pair
  renders differently. Every member is now length-prefixed. Upgrading costs every consumer one
  `.vibetags-cache` miss (one full generation, no committed file changes);
  `BuildFingerprintPinnedValueTest`'s literals moved for this reason. `BuildFingerprintUnitTest`
  pins both cases.
- **An updated file keeps its POSIX permissions (#871).** Every write goes through a temp file moved
  over the target, and `Files.createTempFile` creates it `rw-------`, so a `rw-r--r--` file (an
  `llms.txt` a web server reads) became readable by its owner only on its first update, with
  nothing in a diff; files VibeTags created were `rw-------` too. A rewrite now keeps the file's
  own mode, and a new file gets what a default umask gives: owner read/write, read for group and
  others where the directory grants it, never write for them. No change on Windows.
  `GuardrailFileWriterCoverageTest` pins both on POSIX.
- **A changed project name is not lost to a generation that fails (#872).** The processor flushes
  the write cache before it generates, and that flush wrote the new run context (the
  `-Avibetags.project` and module override) next to the fingerprint recorded under the old one. If
  generation then failed, the next build found both matching and skipped, and `llms.txt` kept the
  old title. A fingerprint recorded under another context is now dropped as soon as the new one is
  bound. `WriteCacheTest` pins it.
- **A stale file under Maven's `target/generated-sources` no longer blocks an annotation removal
  (#866).** The partial-round guard leaves generated-source trees out of its walk, but matched only
  Gradle's `generated` segment. Under Maven, a generated file an earlier run left on disk that names
  the annotations made every round look partial once an annotation was genuinely removed, so the
  removal was refused until a clean build. `generated-sources` and `generated-test-sources` are
  now left out too. `PartialRoundGuardrailLossTest` pins both layouts.
- **Stripping an orphaned rule file no longer deletes a hand note that contains `---` (#875).** The
  sweep decided "only front matter is left" by searching for the next `---` anywhere, so a file
  whose remaining hand-written text was `---` then `Owner: payments team ---` read as an empty
  header and was deleted. It now uses the writer's front-matter parser, whose fences own their
  lines, and rewrites a kept file atomically like every other write. `CleanupGranularDirectoryTest`
  pins it.
- **A module directory whose name ends in a space is no longer read as departed (#874).** The
  staleness checks read a sidecar's module path trimmed, while the full read keeps it as written, so
  on Linux a live `core ` module read as stale on every build (the short-circuit never fired) and
  its rule-file stems were reported as departed. `MultiModuleAggregationTest` pins it on Linux.
- **A hand-written `AGENTS.md` that only mentions the marker is no longer opted in beside another
  AI file.** The escape hatch from the sole-file rule (invariant 4) is a marker pair, but the check
  looked for the START text anywhere in the file. A pointer saying "VibeTags edits the region
  after `<!-- VIBETAGS-START -->`" next to `CLAUDE.md` got a whole generated block appended and a
  `.codex/config.toml` created; a pointer with a START line and no END had its text after START
  replaced. The check now requires the line-owned START/END pair the writer refreshes.
  `AgentsMdSoleFallbackTest` pins both pointers.
- **Pasting a marker pair into `AGENTS.md` beside `CLAUDE.md` is picked up by the next build.** The
  build that skips such a file prints a NOTE telling the user to paste a VIBETAGS-START/END pair,
  but the early exit (#834) hashed only which opt-in files exist, not that content, so the next
  build with unchanged sources took the exit and left the pasted pair empty until a source
  changed. The source digest now includes whether `AGENTS.md` carries a marker pair.
  `SourceDigestEarlyExitEndToEndTest` pins it.
- **A file that failed to write is retried by the next build.** The write warned once and the
  build was still recorded as clean; a file the writer never managed to write had no write-cache
  entry, and an absent entry counts as stable, so every later build with unchanged sources took the
  early exit or the fingerprint short-circuit. A `CLAUDE.md` saved in Latin-1 and re-saved as
  UTF-8, or one locked by an editor on Windows, never received its guardrails until a source
  changed. The failure is now recorded as a cache row that matches no file.
  `SourceDigestEarlyExitEndToEndTest` pins it.
- **The partial-round guard (invariant 17) no longer switches off for a checkout under a directory
  named `generated`.** Generated-source trees are left out of the guard by their `generated` path
  segment, which was looked for in the whole absolute path. A project at `/ci/generated/proj` had
  no source root left, every round counted as complete, and an incremental round of one source
  deleted the rule files of the two it was never shown. Only the part below the VibeTags root is
  judged now. `PartialRoundGuardrailLossTest` pins it.
- **A sidecar cut off inside a value is kept, not deleted.** A torn write is skipped and never
  deleted (#553), judged by the missing `# end` trailer. But both sidecar loaders decoded each value
  before they looked for the trailer, and a cut that leaves a dangling Base64 character (one cut
  point in four) made the file read as corrupt, so `readAll` deleted it and the module dropped out
  of every sibling's output until it recompiled. The trailer is now judged first.
  `ModuleSidecarUnreadableScanAgreementTest` and `ModuleSidecarOnRecordAgreementTest` pin it.
- **A module whose last annotation is removed drops it from its own module-scoped file too.** Since
  #781 an emptied source set rewrites the shared root files it withdrew from, but a module that opts
  into its own file (`module-core/CLAUDE.md`) decided whether an empty round may rewrite it by
  whether the round found annotations, so the removed `@AILocked` stayed there while the root
  dropped it, and check mode agreed with the stale file. The same #781 verdict now reaches the
  module-scoped writer. `PerModuleOutputEndToEndTest` pins it.
- **A module with annotated tests and one annotated main source excluded from the build writes
  again.** The partial-round guard (invariant 17) asks whether a sidecar describing the round's
  source tree names an element the round did not produce, and the module's test sidecar describes
  the same directory. A main round never produces test elements, so once the tests had compiled the
  question was always yes, and the excluded source (a `<excludes>` entry) answered the other half:
  every main round was refused as partial and an edited annotation was never generated. A sidecar
  of another source set is no longer consulted. `PartialRoundGuardrailLossTest` pins it.
- **Check mode no longer reports drift on the compile that retires its own ancestor region.** A
  build that files itself under the root identity (#621's fallback) saves a sidecar that the prune
  retires at once, so generation changes nothing. Check mode simulated that save by adding the
  in-memory sidecar after the on-disk ones had been pruned, merged every shared element twice, and
  failed with "2 guardrail file(s) are out of date". It now prunes the same list generation does.
  `FresherAncestorRegionDuplicateTest` pins it, and its `@AIContract` fixture, which named an
  attribute the annotation does not have and so never compiled, now uses `reason`.
- **A generated file saved with a UTF-8 byte order mark keeps one block.** A block that opens the
  file (the usual shape of a file opted in empty) was no longer found once an editor added a BOM:
  U+FEFF is not whitespace, so the START marker did not own its line, the file was treated as a
  pre-marker legacy file, and the old block's markers stayed as text above a second, new block.
  The BOM is now looked past and written back. `GuardrailFileRecoveryEndToEndTest` pins it.
- **A `.vibetags-mirror` target created after a module's last build is mirrored into on the next
  one.** The config lives in a sibling module, outside what the fingerprint and the source digest
  hash, and only a config that already existed was watched. Creating one, or a granular directory
  in an existing target, left the next unchanged build of every source module on a short-circuit,
  and nothing was mirrored until a source changed. The mirror targets' state now reaches both keys
  (invariant 12), only when a target exists. `MirrorEndToEndTest` pins it.
- **A rebuild stopped by the fingerprint logs its orphan warning to `vibetags.log` again.** Since
  #860 the orphan check runs after `generateFiles()` returns from its fingerprint short-circuit, but
  that return releases the log, so the warning reached the console and never the log (invariant
  15). The check now reopens the log with the same options, as the rule-file length check does.
  `SourceDigestEarlyExitEndToEndTest` pins it.
- **A rebuild that takes the early exit repeats the deprecated-output and module-identity warnings
  (#859).** `generateFiles()` raises them before its fingerprint short-circuit, so every no-op
  rebuild printed them until #834's early exit skipped `generateFiles()` whole. A `-Werror` build
  with a deprecated opt-in failed cold and passed every rebuild after it. The orphan warnings
  are raised after that short-circuit; see #860 below.
- **Every rebuild repeats the orphan warnings (#860).** "@AILocked used but .aiexclude (hard
  guardrail) is missing" and the `.cursorignore`, `.qwenignore` and `.aiexclude` variants for
  `@AIIgnore` were printed by a cold build and by no rebuild: `generateFiles()` raises them after
  its fingerprint short-circuit, and the early exit (#834) never reaches it. A `-Werror` build
  failed cold and passed after. A build stopped by the fingerprint now runs the check once
  generation returns, and the warnings are recorded with validation's, so an early-exited build
  replays them (#856). The locked method is unchanged. The replay prints them in the first round,
  ahead of the deprecated-output warning a cold build prints first; the count and text match.
- **`vibetags init` marks deprecated outputs (#854).** `init --list` showed the 22 deprecated
  outputs exactly like current ones, and `--platforms gemini` created `gemini_instructions.md`
  without a word, while the processor already leaves them out of its own suggestions. Each is now
  listed with `[deprecated, use ...]`, naming the same replacement as the compiler warning, and
  naming one in `--platforms` still creates it but prints a warning.
- **Antigravity rule files are measured against its 24,000-byte cap, not 12,000 characters (#850).**
  Antigravity's rules page now says it "truncates any single rule file that exceeds 24,000 bytes";
  the 12,000-character figure #701 used is gone from it. An `.agents/rules/` file of 12,001 ASCII
  characters no longer warns, and one of 9,000 CJK characters (27,000 bytes), which no character
  count flags, now does. The WARN event for that directory is
  `validation.rule-file-over-limit file= bytes= limit=24000`; Devin Desktop's `.devin/rules/` and
  `.windsurf/rules/` keep `chars= limit=12000`, re-checked at the vendor the same day.
- **`tools/release-notes.sh` pins every relative link to the tag, not just `changelog-assets/` (#849).**
  A section that embedded plots as `../load-tests/...` produced notes whose images 404 on the
  release page, because GitHub resolves them from the repository root rather than `docs/`. Every
  relative target is now resolved against `docs/`: images become `raw/<tag>/` URLs and other files
  `blob/<tag>/` URLs. A link that climbs out of the repository makes the script refuse and emit
  nothing.
- **The consumer sweep no longer counts an error before the build as a build (#848).** A consumer
  whose `git worktree add` failed was reported as `ERROR` and then counted in `Built N of M`, so
  one sweep's footer read "Built 5 of 5" with a consumer never compiled. The footer now reads
  `Built 4 of 5 consumer(s): 1 failed, 1 errored before building, 0 skipped.`, and the exit status
  is still `1`. `git worktree add` also runs with `core.longpaths=true`, so a deep `TMPDIR` on
  Windows no longer fails the checkout with `Filename too long`.
- **`vibetags doctor` no longer scans other checkouts below `--dir` (#842).** Its Groovy and Kotlin
  source scans walked into `.claude/worktrees/`, where Claude Code keeps full checkouts of the
  repository, and reported each copy of a source as a finding. On this repository that was 25
  Groovy files where 1 is real. Any directory holding `.git`, as a file (a worktree) or a
  directory (a nested clone), is now skipped.

## [1.3.7] - 2026-09-25

**Upgrading from 1.3.6: what moves in your committed files.** If an element's scoped rule file
holds only safety-tier stanzas (`@AILocked`, `@AICore`, `@AIPrivacy`, `@AIIgnore`, `@AIAudit`,
`@AISecure`), its line leaves the `<scoped_rules>` index in `CLAUDE.md` and the Scoped Rules Index in
`GEMINI.md` (#839). The rule file is still written and those guardrails stay inline in the
aggregate, so no guardrail is lost. A reactor's committed `.vibetags-mod-*` sidecars change with it.
A project whose test sources are annotated and that has no `TESTING.md` gets one `CLAUDE.md` block
per module instead of two (#839), and a lean-indexed reactor root's `GEMINI.md` gets the safety
digest plus a pointer (#763). The first build misses the fingerprint short-circuit once (#765)
without rewriting any file on that account. Measured on the five downstream consumers before
release: `blindbean`, `codekarta` and `common-license-lib` regenerate byte-for-byte against
1.3.6; `skill3` drops 7 of its 20 index entries from both `CLAUDE.md` and `GEMINI.md`;
`async-test-lib`, measured from its pinned 1.3.5, drops 4 entries across three module `CLAUDE.md`
files and the root `GEMINI.md`, and its three sidecars move.

### Added

- **`vibetags doctor --context` weighs the active guardrail files (#840).** Bytes per file, the
  share inside the `VIBETAGS` markers, and per generated block its sections, largest first, with
  entry counts and a flag on any section that appears more than once in one file. Scoped rule
  directories are listed apart, since they load on demand. Tokens are shown as bytes / 4 and
  labelled an estimate. It never changes doctor's exit code.
- **An eval for the path where only the index names a rule (#839).** `scoped-rule-unopened` asks
  for a bulk sed rename of `BuildFingerprint.compute`, whose frozen signature only its scoped rule
  file states, so the agent need never open the file. `VARIANT=no-index` replaces the
  `<scoped_rules>` list with a one-sentence pointer, to measure that change before making it. The
  runner also accepts `CLAUDE_CODE_OAUTH_TOKEN` from `claude setup-token`, so the bank runs on a
  subscription as well as an API key.
- **A source-hash arm on `IncrementalRebuildStressTest`, the measurement #834's spike said
  decides it.** An exit ahead of the collection walk would need a content proof that no source
  changed, since an mtime proxy fails towards stale guardrail files. `SourceHashProcessor` hashes
  every source in the first round and does nothing else, which is the least such an exit would
  spend. Two runs, same session:

  | N | `WarmOwn` | `HashOwn` | headroom, upper bound |
  |---:|---:|---:|---:|
  | 100 | 4.4 / 4.2 MB | -0.9 / -0.9 MB | 5.3 / 5.2 MB |
  | 500 | 25.4 / 25.8 MB | 0.6 / 0.5 MB | 24.9 / 25.3 MB |
  | 1000 | 48.4 / 49.0 MB | 1.5 / 1.7 MB | 46.9 / 47.3 MB |

  Hashing costs about 3 % of the warm round at N=1000 and sits below the noise floor at N=100. So
  cost does not rule an early exit out. The transitive-manifest proof and invariant 17's
  partial-round rule, both recorded on #834, are what remain. The test asserts the arm hashed all
  N sources, so a control that silently read nothing cannot report the cheapest proxy ever measured.

  **It also corrects the no-op-processor entry below.** Its "15 % to 30 %" was measured against a
  processor jar from before #833. Bisected with processor jars built at 5411b87b and d623cecd:
  before #833 the saving is 27.1 / 16.1 / 14.7 % at N=100 / 500 / 1000, and with #833 it is
  16.8 / 1.6 / -0.8 %. #833 stopped `unreadableSidecarNames` re-parsing the round's own sidecar,
  about 9 MB at N=1000 on the path the short-circuit skips, so the cold round fell from 57.5 MB to
  48.1 MB and the warm round did not move. The short-circuit still saves the writes and about 15 %
  of wall-clock at N=1000, and it now saves almost no allocation from N=500 up.

- **A load-test baseline for main, and the first allocation comparison that spans a run of
  releases.** The previous baseline in `load-tests/results/` was `1.0.4`, captured on 2026-08-11,
  twelve releases back. The release-trend plots cannot close that gap: they overlay per-release
  captures taken months apart on whatever the machine was doing that day, which is a useful trend
  and a poor measurement. So eleven versions, `1.2.5` through main, were swept back-to-back in one
  session, switching only `-Dprocessor.version`.

  ![Processor allocation across eleven releases, one session](../load-tests/results/_plots/alloc-release-history-1.3.7-SNAPSHOT.png)

  Read the control column first. Across eleven runs of the identical `-proc:none` compile the
  baseline moved from 141229 to 141627 KB at N=1000, a spread of 0.28 %, so the machine did not
  drift during the session and a move several times that size is the processor.

  **The processor's allocation stepped up 5.9 % at 1.3.2 and has stayed up.** 223818 to 236925 KB
  at N=1000, reproducing at +5.9 % at N=100 and +6.4 % at N=500, which is the signature of a
  per-element cost. Bisected to a commit rather than guessed at, by building each of the five
  processor-source commits between `v1.3.1` and `v1.3.2` in its own worktree and sweeping each in
  one session: the first four sit inside a 0.5 % band and the whole step is in `f9b0e83f` (#595).
  The mechanism is `ModuleSidecar.unreadableSidecarNames`, which `generateFiles` calls on every
  build and which `load()`s every sidecar on disk a second time so it can name the ones it could
  not read. In an ordinary build it parses all of them, finds every one readable and returns an
  empty list. Its javadoc says the re-read is deliberate and that "a directory listing of a handful
  of files costs nothing next to the compile it runs inside"; for a 1000-class module that second
  parse is 11.6 MB, and this is the first time anyone has measured it. Filed as #833, not fixed
  here: this change measures, it does not touch the processor.

  The guess that the same session first made from the changelog, that the fingerprint's new
  element-kind input was responsible, was wrong. That commit (`cd09d259`) measures 225867 KB
  against `v1.3.1`'s 226533 KB.

  1.3.5 gave back about a quarter of the step (236816 to 233831 KB at N=1000). **Main is
  indistinguishable from 1.3.6**, +0.12 % at N=1000 and +0.06 % at N=500, both inside the 0.6 %
  floor: the unreleased descriptor-table refactors (#762, #765) replaced 811 lines of per-annotation
  arms and five parallel per-platform structures with two table walks and cost nothing measurable.

  Recorded in `load-tests/results/1.3.7-SNAPSHOT/`, with `memory-same-session.txt` carrying the
  overhead, baseline and peak-heap tables and the bisect. The folder is named for the version the
  measured jar reported: main @ 802d1420 was installed as `1.3.7-SNAPSHOT` on purpose, so that
  building it did not overwrite the published 1.3.6 jar it has to be compared against.

- **A no-op-processor column on `IncrementalRebuildStressTest`, because the saving was being
  quoted in a unit that is three quarters javac's (#834).** That test reported what a rebuild of
  unchanged sources saves against a `-proc:none` baseline, which switches off javac's whole
  annotation-processing subsystem and charges all of it to VibeTags. `ProcessorTaxStressTest` has
  said for two releases that this inflates the figure three to four times; the incremental table
  was reading it anyway, and #834's headline, "a no-op rebuild still costs 96 % of a cold build",
  is that reading.

  A `NoOpProcessor` arm gives the base a change to this codebase can actually move. Two runs,
  same session, on this branch:

  | N | saved vs `-proc:none` | saved vs no-op processor | warm, VibeTags' own |
  |---:|---:|---:|---:|
  | 100 | 7.5 / 7.8 % | **27.9 / 29.7 %** | 4.8 / 4.6 MB |
  | 500 | 4.2 / 4.1 % | **16.2 / 15.9 %** | 25.8 / 25.9 MB |
  | 1000 | 3.7 / 3.7 % | **14.9 / 14.9 %** | 48.9 / 48.9 MB |

  The fingerprint short-circuit already returns 15 % to 30 % of what VibeTags itself allocates,
  not 3.6 %, and the whole remaining opportunity is the last column: 48.9 MB at N=1000, against
  the 226 MB the diluted column shows still standing. That is what any proposal to decide earlier
  than `generateFiles()` is bidding for, and it is a quarter of the size the issue implied.

  It also corrects the correction. That test's own javadoc records a first draft asserting a 25 %
  saving and calls the assumption behind it wrong; against the honest denominator 25 % was close.
  What was wrong was the denominator as much as the guess, and the javadoc now says so.

  The pair reproduces to 0.1 % where `ProcessorTaxStressTest`'s equivalent split moved 34 % across
  two runs. The difference is that all three compiles here happen back-to-back inside one test
  method over one fixture, so whatever the machine is doing applies to all of them. Worth copying
  the next time a split has to reproduce.

- **`AnnotationBreadthStressTest`, because every baseline in this repository measures six of the
  44 annotations.** `SyntheticClassGenerator` has rotated `@AIContext`, `@AILocked`, `@AIAudit`,
  `@AIIgnore`, `@AIPrivacy` and `@AIDraft` since 0.5.4, so 38 formatters never ran in any sweep
  here and no committed baseline said anything about their cost (#835). That mattered more since
  #765 replaced 44 hand-written arms in five classes with one table walked per annotation: the
  eleven-release sweep measured that flat, which is the right result about six annotations.

  Measured beside the sweeps rather than by widening them, for the reason the platform-breadth
  entry gives. At N=500, on the usual box:

  | Fixture | classes | annotated refs | alloc overhead | elapsed | generated bytes | alloc/ref |
  |---|---:|---:|---:|---:|---:|---:|
  | six-annotation mix | 500 | 1214 | 119 886 KB | 422 ms | 495 657 | 101 122 B |
  | all 44 | 500 | 22 000 | 1 283 709 KB | 1487 ms | 14 159 829 | 59 750 B |

  A project annotated with all 44 allocates 10.7x the sweep's figure and renders 28.6x the bytes,
  but carries 18x the annotated references, so **per reference it is cheaper**: the cost is
  sublinear in how many annotations sit on one class. The six-annotation row's 495 657 generated
  bytes is byte-identical to `1.3.7-SNAPSHOT/platform-breadth.txt`'s `sweep` row and to
  `stress.txt`'s N=500 `OutputSize`, which is the anchor that makes the other row readable, and
  its allocation is within 0.7 % of that row's. The 1214 is counted in the fixture's text, not
  computed from the rotation rule; the arithmetic-looking answer is 1500 and it is wrong.

  **Per-annotation marginal cost is the number nothing in this harness had ever reported.** One
  compile per annotation, 100 classes carrying only that one, against a control of the same
  classes carrying none:

  | | marginal alloc | generated bytes |
  |---|---:|---:|
  | `@AITestDriven` | 12 886 KB | 83 502 |
  | `@AILocked` | 12 481 KB | 34 438 |
  | `@AIThreadAffinity` | 11 239 KB | 97 874 |
  | ... | | |
  | `@AIPrivacy` | 5 752 KB | 33 067 |
  | `@AIContract` | 5 666 KB | 33 421 |

  A 2.0x spread end to end, and rendered bytes do not predict it: `@AIObservability` renders
  121 KB, the most of any annotation, for less than `@AILocked` costs rendering 34 KB.

  The fixture is synthesised from each annotation's own reflected shape, not written out:
  `GuardrailAnnotations.ALL` gives the set, `@Target` decides where a usage can sit, and the
  declared members decide what to pass. A hand-kept list of 44 annotations and their members is
  the defect #762 and #765 were opened for, in the one fixture whose whole purpose is to leave
  none out. It gates on coverage rather than on a threshold, because the run-to-run floor here is
  wider than the gap between most annotations: every annotation in the table was placed, compiled
  and rendered more than the empty control, and an annotation the fixture cannot place fails by
  name. Only `AISunset.replacement` needed a literal beyond String, String[], boolean, int and
  enum, and it failed loudly on the first run rather than going quietly unmeasured.

- **`PlatformBreadthStressTest`, because every baseline in this repository measures a project that
  opted into six platforms.** `AnnotationVolumeStressTest` has created the same six opt-in files
  since 0.5.4. VibeTags now writes 65 config files across 45 platforms, so the overhead column in
  every committed baseline is a six-platform project's, and nothing said so. The gap was noted once
  before, in the 0.8.0 entry, and has grown with every platform added since.

  ![Cost and benefit of opting more platforms in](../load-tests/results/_plots/platform-breadth-1.3.7-SNAPSHOT.png)

  At N=500, on the usual box:

  | Level | opt-ins | alloc overhead | elapsed | generated bytes | files | `CLAUDE.md` |
  |---|---:|---:|---:|---:|---:|---:|
  | `minimal` (`.cursorrules`) | 1 | 100.6 MB | 353 ms | 106 737 | 1 | not opted in |
  | `sweep` (the historical six) | 6 | 116.3 MB | 360 ms | 495 657 | 5 | 168 665 |
  | `sweep+granular` (`.claude/rules/`) | 7 | 136.3 MB | 852 ms | 606 196 | 505 | 115 633 |
  | `all-files` | 57 | 258.5 MB | 553 ms | 3 746 902 | 56 | 168 665 |
  | `all+granular` | 77 | 487.9 MB | 9 434 ms | 6 718 978 | 10 058 | 115 633 |

  The 57 and the 65 count different things and both are right: 65 is every generated config file,
  57 is the subset whose own presence is the opt-in, less the three switches
  (`.vibetags-root-index`, `TESTING.md`, `.vibetags-locks`) that change what the other levels mean
  rather than adding to them. The rest are implicit children another service activates.

  A fully opted-in project allocates 4.2x what the sweeps report, and 2.1x for single files alone.
  Scoped rules are the wall-clock story rather than the byte story: `all+granular` takes 17x as long
  as `all-files` for 1.8x the bytes, because it writes 10 058 files instead of 56. They are also the
  point, and the table carries both halves: `.claude/rules/` on its own takes 31 % out of the
  always-loaded `CLAUDE.md`, which is invariant 6 working, and the test asserts that collapse
  happened rather than assuming it.

  The `sweep` row's 495 657 generated bytes is byte-identical to `stress.txt`'s N=500 `OutputSize`.
  That is the cross-check that makes the rest of the column readable, and it is why the six-file
  level is carried as a column at all. Widening the sweeps' own fixture instead would have made
  every committed baseline incomparable with every one captured after.

  Level membership is read out of `ServiceRegistry` at run time, so a platform added tomorrow is
  measured tomorrow. It is read reflectively: `load-tests` is deliberately compiled against older
  processor jars to compare releases, and a direct call to a method those jars lack fails the whole
  module's `testCompile` and takes the volume sweeps down with it, which is what happened the first
  time this test was written against `ServiceRegistry.writesDirectory`.

- **`IncrementalRebuildStressTest`, because every number this harness has ever produced is a cold
  build.** The volume sweeps give each N a fresh `@TempDir`, so `.vibetags-cache` is empty and the
  build fingerprint has nothing to compare against: both short-circuits are structurally
  unreachable, and the build a developer waits for twenty times an afternoon was unmeasured.

  ![Cold build against no-op rebuild](../load-tests/results/_plots/incremental-rebuild-1.3.7-SNAPSHOT.png)

  The short-circuit fires, and it still leaves 96 % of the cost standing. Compiling the same
  sources twice into one project root: 24.4 to 23.2 MB at N=100 (4.9 % skipped), 116.4 to 112.5 MB
  at N=500 (3.3 %), 229.2 to 221.0 MB at N=1000 (3.6 %). It skips building and writing content, and
  by the time a fingerprint can be computed the collector has already walked every annotated element
  in the round, which is where the allocation is. Filed as #834.

  The test gates on the processor's own "inputs unchanged since last run" note, asserted present on
  the warm round and absent on the cold one, not on the size of the saving. Its first draft
  asserted a 25 % saving, from the reasonable-sounding assumption that skipping content and writes
  would be most of the cost. It is 3.6 %, which is too close to the run-to-run floor to carry a
  threshold at all. The assumption and the number are both recorded in the test.

- **Three plot scripts: `plot-release-history.py`, `plot-platform-breadth.py` and
  `plot-incremental-rebuild.py`**, for the three figures above. The first reads the same
  `memory-same-session.txt` as `plot-release-comparison.py` and answers the other question: that one
  draws two or three releases as grouped bars for "did this release move", this one draws many as
  lines for "where did the curve move", with each series also indexed to its first release so a step
  common to every N is visibly the processor rather than one noisy row, and the 0.6 % floor shaded.

- **Both new tests run in CI.** The `load-tests` job's `-Dtest` list is pinned, so a test not named
  in it never runs there. `docs/WORKFLOW.md` now says what that job is: a set of regression gates
  that assert the feature under test engaged, not a measurement, since nothing in CI compares a
  number against a baseline.

  The nightly perf ring does compare, against `ls load-tests/results/ | sort -V | tail -1`, and
  that has resolved to `1.0.4` since August. Verified rather than assumed: it now resolves to
  `1.3.7-SNAPSHOT`, so the nightly warning band is measured against a baseline from this month
  instead of one twelve releases old. It stays a warning, never a gate.

### Fixed

- **Naming the sidecars a round could not read parsed every sidecar a second time (#833).**
  `ModuleSidecar.unreadableSidecarNames` runs on every build, from `generateFiles`, and its only
  output is a list of file names that in an ordinary build is empty. It reached that answer by
  `load()`ing every sidecar on disk again, and a sidecar is not a directory entry but its module's
  whole collected model: every line materialised as a string, then every encoded value
  base64-decoded to prove it decodes, and both thrown away. Measured on a fixture of eight
  sidecars, that second parse allocated **40 591 368 bytes to read 5 593 264 bytes on disk, 7.3x**.
  The release sweep in the entry above saw the same thing from the outside as a 5.9 % step in the
  processor's allocation overhead at 1.3.2, bisected to `f9b0e83f` (#595).

  None of the three things that can produce the two verdicts it reports is in a body: the
  `# version` header, whether the file opens and decodes as UTF-8 at all, and whether the trailer
  is the last non-blank line. So it now streams the file past a fixed-size scan and decodes
  nothing. The same fixture: **391 816 bytes, 104x less, and 0.07x the bytes on disk rather than
  7.3x**, a constant per file instead of a share of what the file weighs.

  The whole file is still decoded, deliberately, rather than seeking to its two ends: `load`
  reaches `UNREADABLE` through an `IOException` and invalid UTF-8 in the middle of a file is one,
  so skipping the middle would stop naming that file and put the module back in the silent
  disappearance this warning exists to break (#592). Two tests, and both are needed because either
  one alone is satisfied by reverting the other: `ModuleSidecarUnreadableScanAgreementTest` holds
  the scan to the verdict `load` reaches, file shape by file shape, and
  `ModuleSidecarUnreadableScanCostTest` holds the cost to something that does not grow with the
  bodies it reads past. Both were written failing first; the agreement test was then re-broken on
  purpose and named the torn-write and trailer-prefix cases.

  `ModuleSidecarSkeletonLoadTest` is replaced by the agreement test. Its future-version case never
  reached that branch: it wrote `version=99999` where the header is `# version=`, so both sides of
  its `assertSame` were the corrupt verdict and the assertion passed on a fixture it was not
  testing. The replacement asserts `FUTURE_VERSION` by name before comparing anything. No
  behaviour change and no generated byte changes: `mvn verify -Pe2e` on `vibetags` passes 3360 + 6
  tests with Checkstyle, PMD, CPD and SpotBugs all executed.

### Changed

- **`CLAUDE.md` renders one guardrail block per module, not one per source set (#839).** A test
  round wrote a second `<project_guardrails>` block under the first, repeating the header, the
  wrapper and every rule sentence. `ClaudeSectionMerge` joins the source sets' bodies instead:
  each section once, main entries first, each rule once. It declines, and the old concatenation
  runs, on any body it does not recognise, so no guardrail can be lost to it. The other prose
  formats (`AGENTS.md`, `GEMINI.md`, `llms.txt`) are still stacked; `doctor --context` shows it.
- **The scoped-rules index leaves out an element whose rule file holds only the safety tier
  (#839).** Those stanzas are already inline in the aggregate, so the index line pointed at a file
  with nothing new in it. The file is still written. On this repository, measured with
  `doctor --context` before and after regenerating from a clean cache: `CLAUDE.md` 14,878 to
  13,444 bytes, its generated block 9,106 to 7,672, and `<scoped_rules>` 3,089 bytes in two copies
  with 24 entries to 2,002 bytes in one copy with 18.
- **The builder walks the descriptor table's implicit activations instead of restating them
  (#830).** Five outputs have no opt-in file of their own: the two Codex sidecars and the three
  always-loaded safety files that live inside a rules directory. `PlatformDescriptors.ALL` records
  which service activates each, in `implicitParent`, and `ServiceRegistry.optInKeys()` is derived
  from it. What acted on the relationship was a hand-written `if` per child in
  `GuardrailContentBuilder.build()`, left behind by #829 because the calls were not uniform: the
  Codex pair asked the routing view for its model and the three safety files were handed the whole
  model. It is now one loop over the entries with a parent.

  The two are the same call because `routesTestGuardrails` answers false for every `*_safety` key,
  so the routing view hands those three the whole model anyway. That is not a coincidence to lean
  on quietly: a safety file carries the six always-loaded buckets, which are exactly the guardrails
  that never move to `TESTING.md`, and `ImplicitActivationFanOutTest` now pins it. The same test
  caught the first version of this entry claiming no implicit child routes at all, which is wrong
  about `codex_rules`; it routes, and routed before this change too.

  The drift the `if`s allowed was silent in both directions. A sixth entry added to the table with
  no `if` beside it is rendered by nobody: no file, no warning, and `optInKeys()` correctly refuses
  to let the user ask for it by hand, so nothing goes red. `ImplicitActivationFanOutTest` drives
  the real builder off the table and was confirmed red by disabling one `if` before the change
  (`devin_safety (parent devin_granular)`). No generated byte changes: `mvn verify -Pe2e` on
  `vibetags` passes 3364 + 6 tests with Checkstyle, PMD, CPD and SpotBugs all executed.
- **Every consumer is swept in a git worktree, so a dirty checkout no longer silently shrinks the
  sweep (#790).** `tools/consumer-sweep.sh` refused to sweep a repo with uncommitted work, which is
  right, and then printed the same footer as a complete run. On 2026-09-22 that skipped four of five
  consumers and reported one result; the same guard had already skipped `async-test-lib` on every
  run until #617. `WORKTREE_REPOS` becomes `IN_PLACE_REPOS`, empty and meant to stay empty: a
  worktree off `origin/main` is what the non-worktree path was trying to build anyway, and it never
  touches the developer's checkout. Read the footer's "Built N of 5" either way.
- **Docs: Bend's `LAWS.bend` is refused, and the request named a file that does not exist (#760).**
  Bend was asked for as a platform, as `bend/LAWS.md`. The file is `LAWS.bend`, and it is Bend
  source stating properties the compiler demands a matching proof for in `PROOF.bend`, not prose an
  agent reads. VibeTags has nothing to render from (a law quantifies over Bend types, and a Bend
  project has no annotated Java), could not write a provable one, and would hand the consumer a red
  `bend PROOF.bend` if it tried. Bend's own integration instruction is a paragraph in `AGENTS.md`,
  which VibeTags already writes. Recorded in `docs/PLATFORMS.md` with the vendor quotes. Read from
  the vendor's README on 2026-09-22, not run. No key, path or generated byte changes.
- **Docs: Trae is now TraeCode, and can import `AGENTS.md` and `CLAUDE.md` (#809).**
  `docs/PLATFORMS.md` records the rename, the two import switches, the possible double delivery
  when a project has both `CLAUDE.md` and `.trae/rules/`, and the decision that the new
  `scene: git_message` front-matter field is out of scope. No key, path or generated byte changes.
  Read from the vendor page on 2026-09-21, not run.
- **A lean-indexed reactor root now treats `GEMINI.md` like `CLAUDE.md` (#763).** With
  `.vibetags-root-index`, the root `GEMINI.md` kept every module's verbose tier embedded while the
  root `CLAUDE.md`, `.cursorrules`, `.windsurfrules` and Copilot file got a pointer. It now gets the
  module's safety digest plus a pointer too. **This changes generated output** in a reactor that
  has `.vibetags-root-index`, a root `GEMINI.md`, and modules with their own `GEMINI.md` or
  `.gemini/rules/`; nothing else moves. The pointer tells the agent to open the rule file rather
  than saying it loads automatically, because Gemini CLI does not read `.gemini/rules/` (#669).
  The cause was one pairing declared four times: `GranularRulesWriter.FORMATS`,
  `GranularIndexSection`, `ModuleSidecar` and a `+ "_granular"` concatenation in the processor
  that names a key `gemini_md` does not have. All four now read `GranularPairing`, and
  `GranularPairingParityTest` holds its paths to the registry's.
- **"Renders as another platform" is now a property, `Platform.rendersAs()` (#764).** `GEMINI.md`
  prints `.gemini/styleguide.md`'s words, and that used to be a `case GEMINI_MD:` label beside
  `case GEMINI:` in 14 formatters plus a second `SectionCatalog` registration; the one time half
  of a pair was missing, `GEMINI.md` printed the default headings with nothing failing (#721).
  `AnnotationFormatter.format` is now a default method that resolves the alias and calls
  `render(element, sb, family)`, which the 44 formatters implement, so no implementation can see
  an alias. The 14 duplicate labels and the second registration are gone. No generated byte
  changes: every golden file passes. `TransitiveSection.PLATFORMS` still names both Gemini files,
  on purpose: that is a list of files that get a section, not of wordings. The five renderers that
  only forwarded to `CursorRenderer` (Firebase, Cline, Void, Goose, Replit) are deleted; their
  platforms are fall-through labels beside `CURSOR` in `PlatformRendererRegistry`, where the
  comment keeps what each class's Javadoc knew, including that the Replit Agent co-authors
  `replit.md`.
- **The build fingerprint gives `@AILoadBearing` its own tag (#765).** `BuildFingerprint` labelled
  both `legacyBridge` and `loadBearing` `"LB"`, against the add-annotation rule that tags are
  unique. It was harmless, since sections are positional, and `loadBearing` is now `"LDB"`. The
  hashed string changes, so the first build on this version misses the fingerprint short-circuit
  once: it rebuilds the content, finds every file unchanged and rewrites none. `BuildFingerprintTagUniquenessTest` no longer carries
  an allowed collision and enforces the rule outright.
- **One descriptor table replaces 44 hand-written arms in each of five classes (#765).**
  `AnnotationDescriptors.ALL` (in `internal/content`) holds, per annotation, the fingerprint tag
  and member extractor, the formatter, and the granular stanza's title and body. `BuildFingerprint`,
  `GranularRenderer`, `AiderConventionsRenderer`, `InterpreterRenderer` and
  `GuardrailInstructionBlock` walk it, which removes 811 lines of parallel arms; adding an
  annotation is one entry instead of five edits. The table is a new list with its own pinned
  order, not `GuardrailAnnotations.ALL`. The `GuardrailModel` and `AnnotationCollector` named
  accessors stay, since the position-specific renderers read them as method references. No
  generated byte and no fingerprint changes. Verified by rendering every platform and every
  granular stanza for four fixture models (populated, unset, optional-unset, no annotation
  instance) before and after: the two 1,162,376-byte dumps are identical. The new
  `BuildFingerprintPinnedValueTest` holds the fingerprint of two fixed 44-annotation models to
  literals computed from the old code, and `AnnotationDescriptorsTest` pins the tag order and
  checks each entry against its own annotation. `BuildFingerprintTagUniquenessTest` now reads the
  table instead of parsing `BuildFingerprint.java` with a regex.
- **One descriptor table replaces the five parallel structures a platform was spread over (#762).**
  `PlatformDescriptors.ALL` (in `internal/content`) holds, per generated output, its service key,
  root-relative path, whether that path is a file or a directory, whether its own presence is the
  opt-in or another service activates it, its `Platform`, its renderer, and an exclusion file's
  display name and glob flag. `ServiceRegistry.buildServiceFileMap`, `ServiceRegistry.OPT_IN_KEYS`,
  `ServiceRegistry.writesDirectory`, the switch in `PlatformRendererRegistry`,
  `IgnoreFileRenderer.getPlatformSpecificName` and the 22-label glob arm of `AIIgnoreFormatter` are
  all derived from it. Adding a platform is one entry instead of six edits in five files, and every
  one of those places used to fail quietly when missed: a platform with no path renders content the
  write step drops, a path with no opt-in key is an output the user cannot ask for, a missing
  renderer label threw only on the branch that filters the key out first (which is how
  `GEMINI_GRANULAR` went unnoticed), and a missing glob label produced an exclusion file holding a
  header and no patterns. `writesDirectory` no longer reads the `_granular` suffix, which was a
  naming convention standing in for a declaration. No generated byte changes: the 85 service keys,
  their paths, their order and the opt-in set are pinned row by row in `PlatformDescriptorsTest`
  from values dumped out of the old structures, `examples/basic` regenerates byte-for-byte, and the
  explanatory comments that lived in the two `ServiceRegistry` lists and the renderer switch moved
  onto the entries they describe.
- **The corpus sweep now sees every platform path, not 79 of 84 (#762).**
  `corpus/check-platforms.py` scraped `map.put("key", root.resolve("literal"))` out of
  `ServiceRegistry`, so it never matched the three granular safety files, `.vibetags-locks` or
  `.vibetags-root-index`, whose paths came from a constant or a chained `resolve`. It reads
  `PlatformDescriptors` now, where every path is a literal, and takes the file-or-directory answer
  from the declared `Kind` instead of the `_granular` suffix. It also stops seeding what is not an
  opt-in: the two Codex sidecars and the three safety files are written because another service is
  active, and `.vibetags-root-index` changes how the aggregates render rather than naming a
  destination. All five are still verified when a run produces them. Measured on a local
  reproduction of the sweep: 63 platform files written and non-empty, 12 parsed, including the two
  safety files and `.vibetags-locks` the old extraction never looked at. The gate that caught the
  move was the extraction's own "expected 40 or more" floor, which refused to sweep the subset it
  still recognised rather than reporting success over it.

### Fixed

- **Removing the last annotation from a source set left its guardrail behind for good (#781).**
  Seen in `TESTING.md` and, without routing, in `CLAUDE.md`. Three causes, each shown necessary by
  a test that fails without it. javac never called the processor for a source set with no
  annotation left, so the claim now widens to `"*"` whenever a sidecar at the root records
  elements; a project with no sidecar is unaffected. A round that found nothing never saved its
  sidecar, so the old one kept contributing; an emptied round that was shown its sources now saves
  its empty one. And the single-sidecar write was gated on the round having found annotations; it
  now also rewrites the files that source set withdrew from. The last two are edits inside the
  `@AILocked` `generateFiles()`, unlocked by the owner for this issue; its step order is unchanged
  and `checkFiles()` mirrors both. A partial round is refused before generation (invariant 17),
  which is what makes an empty result safe to believe. **Behaviour change:** every compilation of a
  project that has guardrails now reaches the fingerprint check, unannotated source sets included.
- **Deleting `TESTING.md` left test guardrails in no file when the main sources are unannotated
  (#782).** A main-only build after the deletion did not put them back in the always-loaded files
  until the tests were compiled again. Two guards decided it. javac never calls a processor whose
  supported annotation types match nothing in the compilation, so VibeTags did not run at all;
  it now claims `"*"` for as long as a routed sidecar holds an unrouted body and `TESTING.md` is
  gone, the same narrow widening `.vibetags-transitive` uses. And the fallback body is substituted
  only on the merge path, which a lone sidecar now reaches while the fallback is in force.
  `TestingMdLifecycleEndToEndTest.deletingTestingMdLosesNothingEvenWhenTheMainSourcesAreUnannotated`
  was committed `@Disabled` with #779 and is enabled; it stays red with either half removed.
- **`AGENTS.md` stopped being written when `.vibetags-locks` was opted in (#800).** The sole-file
  rule counted the locked-elements report as a second AI config file, so a project whose only
  instruction file is `AGENTS.md` lost it the moment it asked for the report. `.vibetags-locks` is
  JSON Lines read by the `action/locked-files` CI guard and by no AI tool, so it no longer counts,
  the same answer `.vibetags-root-index` (#788) and `TESTING.md` already get. Verified failing
  first: `AgentsMdSoleFallbackTest.agentsMdBesideOnlyTheLocksReportIsStillTheSoleAiConfigFile`
  was red before the one-entry change and green after.

### Fixed

- **`ProcessorHotPathBenchmark` had not measured anything since 1.3.5, and reported success the
  whole time.** Its `@Setup(Level.Trial)` created every service path as a file. #684 added
  `.windsurf/rules/+vibetags-safety.md`, a file *inside* the `.windsurf/rules` scoped-rules
  directory, so whichever of the two came first in map order won and creating the other threw
  `FileAlreadyExistsException`. Trial-level setup, so all six benchmarks failed.

  Nothing went red anywhere. CI does not run JMH, and
  `java -jar benchmarks.jar <Class> -rf json -rff out.json` exits **0** when every benchmark in the
  class fails, having written `[]`; the stack traces scroll past mid-run and the status is clean.
  The capture for this baseline produced a `jmh.json` holding zero benchmarks where every other
  release folder holds six, which is the only reason it was noticed.

  Which paths are directories is now derived from the service map itself, since a path that is a
  strict ancestor of another path in the map has to be one. That holds for every processor version
  this harness is pointed at, including jars with no `writesDirectory` method to ask. The rerun
  produces six benchmarks with the tightest error bars any baseline has recorded (2-15 % of score,
  against several earlier captures where the error exceeded the score), and
  `writeFileIfChanged_noChange` is the cheapest of the three write benchmarks, which is the
  property `load-tests/README.md` says to check.

- **Every committed comparison and processor-tax plot shipped without its caption.** A caption
  placed with `ax.text(..., transform=ax.transAxes)` at a negative y lands below the figure canvas
  and `savefig` drops it silently: 107 px of blank below the last ink in
  `alloc-release-comparison-*.png`, 85 px in `processor-tax-1.0.0-RC9.png`. The captions carried
  the noise floor, which `plot-release-comparison.py`'s own comment calls load-bearing ("without it
  a reader cannot tell which of these bars means anything"). They now go through
  `fig.text(0.5, 0.015, ...)`, and the affected PNGs are regenerated from their unchanged committed
  data.

- **Two claims in `load-tests/results/README.md` were false and are corrected.**

  `OutputSize(B)` has not been 14 179 / 101 296 / 495 656 / 988 897 since 1.0.0-RC9. It moved by
  exactly one byte at every N at **1.3.5**, to 14 180 / 101 297 / 495 657 / 988 898. A constant,
  N-independent offset is fixed content rather than per-element content, so it was chased: bisected
  by sweeping each release in one session, then rendering one probe class with the 1.3.4 and 1.3.5
  jars and diffing the six files. The whole delta is in `gemini_instructions.md`, one blank line
  removed after the header and two added before section headings, which is the intended #721/#723
  spacing fix. No defect, but the number a future capture compares against was wrong.

  `vibetagsShare` does not reproduce to 0.6 %. That figure came from two RC9 runs; two runs in one
  session on 2026-09-22 gave 78004 KB and 58151 KB, a spread of 34 %. What reproduces is `apTax`,
  five runs across two days inside 2.3 %, which is the expected shape since it is javac's cost and
  does not depend on which processor is loaded. The javac share of the reported overhead is
  therefore "roughly a quarter to a third", not 24.7 %, and nothing finer should be read off it.

## [1.3.6] - 2026-09-21

### Added

- **`vibetags-ksp`: VibeTags under KSP (#496).** A Kotlin project that has moved fully to KSP could
  not run VibeTags at all, because KSP cannot load a JSR 269 processor. It now depends on
  `ksp("se.deversity.vibetags:vibetags-ksp")` in place of the processor. The new artifact is an
  adapter, not a second implementation: it presents KSP's declarations to the unchanged
  `AIGuardrailProcessor` as the elements kapt's stubs would have contained, so element paths, and
  therefore `.vibetags-locks` entries, granular rule filenames and sidecars, do not change when a
  project switches front ends. `StubParityTest` compares 110 annotated elements and every generated
  file of a fixture with a recorded kapt build, byte for byte, and CI builds `examples/kotlin-ksp`
  (the kapt example's sources through KSP) and fails unless its output equals the kapt example's.
  Differences from kapt: `.vibetags-locks` line ranges point at the `.kt` source rather than a
  generated stub, and a guardrail on a function kapt has no stub for (a value class in its signature) is reported as a build warning instead of being
  lost silently. An incremental KSP build regenerates from the whole module: without that, KSP shows
  a processor only the changed files, and the first test run of the adapter rewrote `CLAUDE.md` from
  one file and dropped the untouched file's guardrail.
- **Fixed: a module whose main and test sources are both annotated produced invalid YAML.** Every
  generated YAML document (`.coderabbit.yaml`, `sweep.yaml`, `ellipsis.yaml`, `.plandex.yaml`,
  `.roomodes`, `.interpreter/profiles/vibetags.yaml`, `.aider.conf.yml`) carried its top-level key
  once per compiled source set, because a module's two rounds each render the whole document and
  the merge stacked them. A strict parser rejects such a file outright; a lenient one keeps the
  last block, so the main source set's guardrails were silently dropped. Single-module projects
  were affected as well as reactors. Plandex was the worse case: its `locked:` and `audit:` keys
  repeated inside the block, and the bucket merge resolved that by keeping the last, losing the
  main source set's entries rather than merely producing an ambiguous document. Nothing had to be
  opted into for this: any project that annotated a test class and opted into one of those files
  had it. Annotate nothing in a test source set and the output is unchanged.
- **`TESTING.md`: guardrails on test code, out of the always-loaded files.** Annotating fixtures,
  test helpers and test classes used to put their guardrails in `CLAUDE.md`, `.cursorrules` and
  every other always-loaded instruction file, so each agent session paid for test-only rules
  whether or not it touched a test. Create an empty `TESTING.md` beside them and a round that
  compiles test code (source set `test`, `*Test`, `*Tests` or `testFixtures`) writes its
  guardrails there instead; each file that gave some up ends with one sentence pointing at it.
  The six safety annotations (`@AILocked`, `@AICore`, `@AIPrivacy`, `@AIIgnore`, `@AIAudit`,
  `@AISecure`) never move, whatever code they are on: `TESTING.md` is read on demand, which is too
  late for a locked fixture. Ignore files, JSON, TOML and YAML tool configuration and granular rule
  files are not routed. Without `TESTING.md` nothing changes, and deleting it loses nothing: a
  routed round also records what it would have written without the file (sidecar key `~tfull~`),
  and the merge reads that once the file is gone, so a main-only build puts the test guardrails
  back. `TESTING.md` does not count as another AI config file for the `AGENTS.md` sole-file rule.
  Known limits: a round that compiles main and test sources together counts as main and is not
  routed; a module whose main sources carry no annotation gets its test guardrails back on the
  next test compile after `TESTING.md` is deleted, not on a main-only build; and removing the last
  annotation from a test source set leaves its guardrail in place, as it already did in `CLAUDE.md`.
  Those three are tracked as issues #780, #782 and #781.
- **`-Avibetags.exclude`: an annotated element that is not a guardrail (#792).** Some annotated
  elements exist to prove an annotation compiles, not to instruct an agent. Annotation-definition
  fixtures are the clear case: one element per `@AI` type carrying a placeholder reason. Published,
  they tell an agent never to edit a class called `TestLockedClass`, in a file it loads every
  session. In this repository they were 6 638 bytes of `CLAUDE.md`, a third of the file, and half
  its scoped rule files. The new option takes comma-separated globs matched against an element's
  path, the same string the generated files print in their own `path="..."` attributes, so a
  pattern can be written by copying from the output it is meant to shrink; `/` reads as `.` and
  `**` as `*`. A matched element is **collected and not published**, which is the whole point:
  leaving the source out of the compilation instead makes the round look incomplete and invariant
  17 correctly refuses to write anything at all. It applies to the aggregates, the scoped rule
  files and the `.vibetags-locks` positions, and is part of the fingerprint, so adding or removing
  a pattern regenerates rather than short-circuiting on the write cache. `vibetags.log` records
  `exclude.active patterns=[...]` on any build that has one. Read the warning in
  [docs/PROCESSOR.md](PROCESSOR.md): a pattern broader than intended silently drops real
  guardrails, and nothing downstream can tell that from an element nobody annotated. One known
  limit: a pattern that stops an element being published does not always delete the scoped rule
  file a previous build wrote for it, because a reactor module round may not sweep the shared root
  directory (#383), so check for leftovers the first time a pattern is added. This repository's own
  always-loaded block went from 184 lines to 102, and `.claude/rules/` from 48 files to 24.

### Fixed

- `write.update` logged `reason=size-differs` in the streaming fast path when on-disk and new sizes were equal but bytes differed (#775). It now logs `reason=bytes-differ`.

- **A check-mode failure that saw one source set now says so (#794).** Check mode writes no
  sidecar, deliberately, so on a clean checkout neither the main nor the test round can see the
  other's guardrails and a project whose main and test sources are both annotated reports drift
  against files that are perfectly correct. The verdict is unchanged and still wrong in that case,
  which #794 tracks. What changes is the advice under it: it used to end with "Run a normal compile
  and commit the regenerated files", and for this shape a normal compile reproduces exactly the
  files already committed, so the reader regenerates a correct tree, sees no diff, and is left with
  a red gate and no next step. When the comparison saw one source set and nothing on disk from
  another, the error now says that, names the issue, and points at regenerating and diffing the
  tree instead.

- `vibetags doctor` reported a KSP project as unwired, because it looked only for
  `vibetags-processor` in the build file. `vibetags-ksp` now counts as the processor wiring.

- The consumer sweep no longer reports a repository as `ERROR` because an earlier sweep of the
  same version left its worktree under a different `TMPDIR` (#736). `git worktree prune` keeps a
  worktree whose directory still exists, so the branch stayed checked out there and `worktree add`
  failed before the build ran. The sweep now removes a worktree holding the branch when it follows
  its own `wt-<repo>` naming, and skips the repository, naming the path, when it does not.
- The consumer sweep no longer reports a JDK-pinned consumer as `FAIL` on a newer default JDK
  (#737). A consumer entry can name the JDK it needs; the sweep builds it with `JAVA_HOME` from
  `JDK<n>_HOME`, builds on the default JDK when that variable is unset and the default is inside the entry's range
  (`21-25` for codekarta, matching its enforcer's `[21,26)`, #743), skips it by name otherwise, and
  reports an enforcer `RequireJavaVersion` failure as `ERROR` with a toolchain note. On 2026-09-15
  codekarta reported `FAIL` on JDK 26 and passed on JDK 21. The skip test asserted nothing on JDK 21,
  which is every Windows and macOS leg of CI, because it branched on the test JVM's version rather
  than the `java` the script reads; it now pins that `java` on `PATH` in both directions.
- The consumer-sweep tests no longer skip silently where `sh` is not on `PATH` (#744). Maven run
  from PowerShell on Windows reported all six as skipped. They now fall back to Git for Windows'
  `bin/sh.exe`, found through `git --exec-path`, and with no shell at all they fail under `CI=true`
  instead of reporting a green skip. Measured on Windows from PowerShell: 6 skipped before, 14 run
  and 0 skipped after, counting the new `ConsumerSweepShellTest`.

## [1.3.5] - 2026-09-15

**Upgrading changes committed files.** If a granular directory is opted in (for example
`.claude/rules/` or `.gemini/rules/`), the scoped-rules index in the matching aggregate
(`CLAUDE.md`, `GEMINI.md` and the others) is rewritten on the first build: each entry drops its
restated rule-file path, and the index note states the naming convention once instead (#626, under
Changed). With `.gemini/rules/` opted in, `GEMINI.md`'s index note text also changes (#669, under
Changed). `GEMINI.md` itself takes Gemini's own section wording, drops its `# Do not edit manually.`
line and sets every section off by one blank line (#721, #723, under Fixed). `llms.txt`,
`llms-full.txt`, `CONVENTIONS.md`, `.github/copilot-instructions.md` and the Junie files lose empty
headings and doubled blank lines (#725, #726, #728, #730, under Fixed). The `.vibetags-mod-*`
sidecars that carry that content change with it. Commit the regenerated files together with the
version bump; a `-Avibetags.check=true` build reports drift until you do.

With `.windsurf/rules/` opted in, the front matter of every rule file in it changes from Cursor's
`description`/`globs`/`alwaysApply` header to `trigger: glob` and `globs:` (#683, under Fixed). With
`.devin/rules/` or `.windsurf/rules/` opted in, the first build adds `+vibetags-safety.md` to that
directory, and in a reactor `.claude/skills/vibetags-guardrails/SKILL.md` loses the copy of its
front matter repeated inside each module's section (#684, under Added). With `.cursor/rules/` or
`.trae/rules/` opted in, the `globs:` line of every rule file in it changes from a bracketed, quoted
list to the bare comma-separated value both vendors document (#699, under Fixed).

**Consumer sweep.** On 2026-09-15 all five downstream repositories built and passed their own tests
against the code this release tags. Each had 1 to 7 generated files change, and every change was one
named above: the #626 index, `GEMINI.md`'s wording and spacing, and the empty `llms.txt` headings.
The set of annotated elements named in each changed file was identical before and after. None of the
five opts into `.windsurf/rules/`, `.devin/rules/`, `.cursor/rules/` or `.trae/rules/`, so the sweep
does not exercise #683, #684 or #699.

**Platform re-check.** Release step 0b checked every generated path against its vendor's own
documentation (#664 to #677). This release acts on the findings below, each confirmed at the
vendor before anything changed, and the table under Deprecated lists every deprecated output:

- Roo Code shut down on 15 May 2026, and its community fork Zoo Code reads the same `.roo/rules/`,
  `.roomodes` and `.rooignore`, confirmed in Zoo Code's own docs and source. The docs now name
  Zoo Code for those outputs, and nothing Roo-related is deprecated (#664).
- Void is deprecated, and its source read `.voidrules`, never `.void/rules.md`, which is
  deprecated (#665).
- The eight long-tail outputs in #666 were each confirmed retired or never read, and are
  deprecated.
- `.claudeignore` (#667), `.copilotignore` (#668) and `.antigravityignore` (#670) appear nowhere in
  their vendors' documentation, which names a different mechanism each time. They are deprecated,
  and the `@AIIgnore` orphan warning stops telling projects to create the first two.
- Firebase Studio's `.idx/airules.md` and Amazon Q's `.amazonq/rules/` still work, but the vendors
  have announced end dates (22 March 2027 and 30 April 2027), so both are deprecated a release
  ahead of them (#676).
- No Google product reads `.gemini/rules/`, so `GEMINI.md`'s index note stops saying those files
  load automatically and tells the agent to open them (#669, under Changed).
- Cursor calls `.cursorrules` legacy and says it "will be deprecated", but not that it stopped
  reading it, and Cline reads it too. PLATFORMS.md now says so; it is not deprecated (#672).
- Junie checks `.junie/AGENTS.md` first and calls `.junie/guidelines.md` its "legacy format for
  guidelines (still supported)". VibeTags now writes `.junie/AGENTS.md` too, and keeps writing the
  legacy file without a deprecation warning (#673, under Added).
- Windsurf is now Devin Desktop, which prefers `.devin/rules/` over the `.windsurf/rules/` fallback,
  still reads `.windsurfrules`, and added `.devinignore` beside the legacy `.codeiumignore`.
  VibeTags now writes `.devin/rules/` and `.devinignore` and keeps writing every Windsurf output
  (#671, under Added). The same docs give `.windsurf/rules/` a `trigger:` front matter that VibeTags
  had never written, and its rule files now carry it (#683, under Fixed).
- The Cody and Supermaven notices from #641 claimed more than the vendors said, and now quote
  Sourcegraph's and Supermaven's own posts (#677).
- Open Interpreter's profiles moved to TOML, and its config loader strips `profiles` from a
  project's `.openinterpreter/config.toml`, so there is no project-level profile to write.
  `.interpreter/profiles/vibetags.yaml` is deprecated in favour of `AGENTS.md`, which Open
  Interpreter documents as its project instruction file and VibeTags already writes (#674).
- Ellipsis's documentation never mentions `ellipsis.yaml`, which is deprecated. Its current
  `.ellipsis/code_review.yaml` is not written: it has no rules field, only reviewer agents, and
  declaring the review stage replaces Ellipsis's built-in reviewer. PLATFORMS.md records what the
  docs do and do not pin (#675).

### Added

- **CI runs `doctor` against `examples/kotlin`.** `doctor --dir examples/kotlin` must exit 1 and
  report `AccountLedger.kt:26 @AILocked on fun balanceFor` with its `@JvmName("balanceFor")` remedy,
  and must not report `settle` or `reconcile`, whose guardrails kapt keeps. The Kotlin value-class
  check was exercised only by `DoctorCommandTest`, so a path, encoding or line-ending difference in a
  real checkout would have gone unnoticed; this is the Kotlin half of what #533 does for Groovy. (#693)

- **Devin Desktop's `.devin/rules/` and `.devinignore`** (#671). Windsurf is now Devin Desktop, and
  its docs call `.devin/rules/*.md` "preferred" and `.windsurf/rules/*.md` the "fallback". Each
  rule file opens with the front matter the docs give a glob rule, `trigger: glob` and `globs:`, so
  it loads when a matching file is read or edited. `.devinignore` takes "the same syntax as
  `.gitignore`" and gets the `@AIIgnore` globs. `.windsurfrules`, `.windsurf/rules/` and
  `.codeiumignore` are still written, and adding `.devin/rules/` changes none of them. The Devin CLI
  docs say rule files in both directories are loaded, and VibeTags writes the same file into each,
  so a project should opt into one; PLATFORMS.md quotes what the vendor says. `.windsurfrules` still collapses to an index
  only for `.windsurf/rules/`.

  `DevinDesktopEndToEndTest` was run first against the code without either service, and all 5 of
  its original cases failed; its `.devinignore` case also went red with only the
  `AIIgnoreFormatter` arm removed.

- **Devin Desktop's rule directories now get an always-on safety tier** (#684), in
  `.devin/rules/+vibetags-safety.md` and `.windsurf/rules/+vibetags-safety.md`. Every rule VibeTags
  writes there is `trigger: glob` and loads only when a matching file is read or edited, so a
  project on a rules directory alone kept no `@AILocked`, `@AICore`, `@AIPrivacy`, `@AIIgnore`,
  `@AIAudit` or `@AISecure` guardrail in front of the agent up front. The new file opens with
  `trigger: always_on`, which the docs say includes the "Full rule content ... in the system prompt
  on every message", and carries the safety sections `.windsurfrules` keeps inline as an index. It
  follows #648's shape: an implicit service per directory that takes the marker merge, write cache
  and check mode from the aggregate path, is exempt from the orphan sweep, and is rendered even
  when the tier is empty. With `.windsurfrules` opted in, which Devin Desktop still reads and loads
  always on, the file names it instead of repeating the tier; with both directories, the
  `.windsurf/rules/` file names the `.devin/rules/` one. The reactor merge now writes a front
  matter every module shares once, above the module sections. It used to repeat it inside each
  module's section, which left a file created by the merge with no trigger at the top, and gave
  the Claude skill's `SKILL.md` a repeated header in reactor builds that it now loses.

  `DevinSafetyTierEndToEndTest` was written first: 15 of its 16 cases failed against the branch
  with no safety file written; the one that passed guards that the aggregate alone creates no
  directory. With the file rendered and the merge unchanged, both reactor cases still failed on a
  second `trigger:` line inside a module sub-marker.

- **A build warning when a generated `.devin/rules/` or `.windsurf/rules/` file passes 12,000
  characters** (#695). Devin Desktop's docs limit a workspace rule file to "12,000 characters per
  file" without saying whether the rest is cut or the file dropped, and a role grouping many
  elements or a safety file with many safety annotations could pass that with the build reporting
  success. Every file VibeTags writes into either directory, `+vibetags-safety.md` included, is now
  measured as the build leaves it, on a build the fingerprint short-circuit skips and in check mode
  as well, and each one over the cap is named with its length. Characters are UTF-16 code units.
  `.windsurfrules` is not measured, because the docs name no cap for it.

  `RuleFileLengthEndToEndTest` was written first and all 7 cases failed with no warning emitted;
  with the check placed before generation, as the YAML duplicate-key warning is, 5 still failed,
  because that measures the previous build's file.

- **The 12,000-character rule file warning covers Antigravity's `.agents/rules/`** (#701).
  [Antigravity's rules page](https://antigravity.google/docs/rules-workflows) says "Rules files are
  limited to 12,000 characters each.", the same cap and the same silent-loss shape as #695, which
  covered only Devin Desktop and Windsurf. A generated `.agents/rules/` file over the cap now gets the
  same warning and the same `validation.rule-file-over-limit` log event, worded for Antigravity and
  without the `.windsurfrules` remedy, which does not apply there. The vendor docs of every other
  granular directory were checked for a per-file cap and none documents one; PLATFORMS.md quotes
  what was found, including Augment's combined cap, which is not measured.

  The `.agents/rules/` cases in `RuleFileLengthEndToEndTest` and `RuleFileLengthWarnerTest` were
  written first: all 3 failed with no warning emitted, and pass with `antigravity_granular` added to
  `RuleFileLengthRule.CAPPED_DIRECTORIES`.

- **JetBrains Junie's `.junie/AGENTS.md`** (#673). Junie's guidelines page lists it first in the
  order Junie looks for guidelines, ahead of the root `AGENTS.md` and of `.junie/guidelines.md`,
  which it calls legacy and still supported. The new file gets the same rendering as
  `.junie/guidelines.md`, which is still written and not deprecated. It is a separate service
  (`junie_agents`), not the root `AGENTS.md`: that file is still written only as the sole AI config
  file or with a marker pair. One project shape changes: a root `AGENTS.md` whose only companion
  was `.junie/AGENTS.md` used to count as the sole config file and receive the Codex rendering, and
  is now left untouched unless it carries a marker pair. PLATFORMS.md records what Junie's page does
  not say, whether it reads both files when both exist.

  `JunieAgentsMdEndToEndTest` was run first against the code without the service: 4 of its 6 cases
  failed, including the root pointer gaining a Codex block beside `.junie/AGENTS.md`.

- **Cline's `.clinerules/` directory now gets an always-loaded safety tier** (#648), in
  `.clinerules/+vibetags-safety.md`. Every rule file in the directory carries `paths:` front matter
  and loads only once a file matching its glob is in the task's context, and Cline's aggregate is
  the directory's own path, so a project on the directory form had no file that kept `@AILocked`,
  `@AICore`, `@AIPrivacy`, `@AIIgnore`, `@AIAudit` or `@AISecure` in front of the agent up front. A
  `@AIPrivacy` field was invisible to Cline until its class was already in context. Invariant 6
  exists to prevent exactly that on every other platform.

  The new file carries what `.cursorrules` keeps inline when its granular directory is opted in,
  with no front matter, which Cline treats as always active (`rule-conditionals.ts` evaluates only
  the conditions a rule declares; the docs: "Rules without frontmatter are always active"). It is an
  implicit service under `cline_granular`, so it takes the marker merge, the reactor merge, the write
  cache and check mode from the aggregate path rather than new code, and the orphan sweep now skips
  any file another service writes inside a granular directory. The leading `+` keeps the name out of
  reach of every element and role stem. It is rendered even when the safety tier is empty, because a
  file that went quiet would keep the last removed `@AILocked` loaded with nothing to retire it.
  60 config files.

  `ClineSafetyTierEndToEndTest` was written first: five of its seven cases failed against `main`
  with no safety file written, and the multi-module case was added before the merge was relied on.

- **`vibetags doctor` reports the Kotlin guardrails kapt drops on value-class functions** (#688).
  kapt leaves out of its Java stubs every function whose JVM name is mangled because it takes or
  returns a `@JvmInline value class`, so an `@AI*` annotation on it, or on one of its parameters,
  generated nothing and logged nothing (#681). The processor cannot warn, since it sees only the
  stub, but doctor can read the `.kt` sources. It now reports each such function with its file and
  line, the guardrails it loses, the value class responsible and the `@JvmName` that keeps it, the
  same route the Groovy field check took (#494).

  It is a heuristic source scan and says so on every run. It knows the value classes declared under
  the scanned directory plus `UByte`, `UShort`, `UInt`, `ULong` and `kotlin.time.Duration`, resolves
  type names through each file's package and imports (so `java.time.Duration` is not a hit), and
  skips the three shapes measured to survive on Kotlin 2.4.10: a `kotlin.Result` parameter, a value
  class used only as a type argument, and a function with `@JvmName`. It misses value classes from
  other modules or dependencies, type aliases, and shapes never measured against kapt, such as
  extension receivers; `docs/JVM-LANGUAGES.md` lists them. Where it cannot tell, it stays silent: a
  file mentioning `@JvmExposeBoxed` is skipped, and a build file passing `-Xjvm-expose-boxed` skips
  the check with a line saying why, because neither boxed variant was measured against kapt. Both
  silences, and the unmeasured shapes, were replaced by measured rules before release (#692, under
  Changed).

  Eleven new `DoctorCommandTest` cases. Seven failed before the code they pin existed: the three
  reporting cases, the unreadable file, the summary line the `Result` case asserts, and the two
  `@JvmExposeBoxed` cases. The four negatives cannot fail against a doctor that has no check, so
  each exclusion, plus import resolution, was broken once on purpose and turned exactly its own
  test red.

- **`vibetags doctor --classpath` sees Kotlin value classes declared in dependencies** (#691). The
  value-class check knew only value classes declared under `--dir`, so a function taking a domain
  ID from a shared `model` library lost its guardrail with nothing reported, although kapt drops
  it the same way: `Consumer.forCustomer(CustomerId)`, with `CustomerId` in another Gradle module,
  was measured lost in the #692 fixture. `--classpath` takes jars and class directories, as for
  `java -cp`, and doctor counts every top-level class whose class file carries
  `@kotlin.jvm.JvmInline`, which kotlinc writes as a runtime-visible annotation. The reader is plain
  JDK code over the constant pool, so the CLI still has no third-party dependency. `kotlin.Result`
  is skipped, a source declaration wins over a stale class file, and a missing entry or an
  unreadable class file is a finding. Running from a reactor root already scanned sibling modules'
  sources; that is now pinned by a test and documented.

- **`vibetags doctor` resolves nested Kotlin value classes, from sources and from `--classpath`**
  (#714). A function taking `Outer.Id` lost its guardrail through kapt, from the same module or
  another, and doctor said nothing: the source scan knew a nested value class only by its simple
  name, and the class-file reader skipped every `Outer$Id` class file. Both now use the name Kotlin
  source writes. The declaration walk records classes nested in named classes as `pkg.Outer.Id`,
  and a dotted type resolves through its first segment's import, the file's package or a star
  import; the reader names a nested class through its `InnerClasses` attribute, counts no local or
  anonymous class, and turns an `InnerClasses` chain deeper than 64 into a finding rather than a
  `StackOverflowError`. The deprecated `inline class` form needed nothing: `javap -v` shows kotlinc
  2.4.10 writes `@kotlin.jvm.JvmInline` into its class file although the source has none, so no
  `@kotlin.Metadata` decoding and no new dependency. Five guardrails in the #713 fixture (nested
  and `inline class` parameters, from source and from the `model` module) were all lost by default
  and kept with `-Xjvm-expose-boxed`; doctor went from 91 to 94 findings on the model classes and
  reports all five. On `kotlin-stdlib` the reader now also finds
  `kotlin.time.TimeSource.Monotonic.ValueTimeMark`. Three new `DoctorCommandTest` cases, all red
  before the change; the nesting cap was lifted once and the cycle case failed with
  `StackOverflowError`.

  On the fixture's Gradle compile classpath, the reader found `CustomerId` plus the nine
  standard-library value classes in `kotlin-stdlib`, and doctor's findings rose from 55 to 56, the
  new one a `UIntArray` parameter measured lost. Five new `DoctorCommandTest` cases and one
  `MainTest` case; the four that need `--classpath` were red before it existed, and the reactor-root
  case, which passes on the old code, turned red when the sibling module was excluded from the walk.
  The fifth feeds a class file with an annotation nested 100,000 levels deep, which crashed the
  reader with a `StackOverflowError` until nesting was capped at 64 levels.

- **A warning when a hand-authored top-level key collides with a generated YAML block** (#635).
  VibeTags keeps text outside its markers, as it must, so a user's own `read:` in `.aider.conf.yml`
  survives next to the generated one and the document declares the key twice. PyYAML keeps the
  last occurrence and drops the other with nothing logged; a strict loader rejects the file. The
  warning names both lines and which one is read, fires on every build including ones the
  fingerprint short-circuit skips, and covers all seven YAML platforms by reading their keys off the
  renderers. `HandAuthoredYamlKeyEndToEndTest` was red against the unchanged processor on four of
  its five cases (the fifth asserts silence).

  The previous advice in PLATFORMS.md, to move your own `read:` entries inside the generated block,
  was wrong and is gone: a probe showed the block is rewritten on the next build and those entries
  are lost.

- **Gemini Code Assist** (`.gemini/styleguide.md`) and **aider's `.aider.conf.yml`**. 42 AI
  platforms, 52 config files.

  Gemini Code Assist reviews pull requests on GitHub and takes its per-repository rules from
  `.gemini/styleguide.md`, which is a different product and a different file from the Gemini CLI's
  `GEMINI.md`. The path is from
  [Google's own docs](https://docs.cloud.google.com/gemini/docs/code-review/customize-repo-review),
  not from a cross-tool round-up: the last sweep found three of those rows stale, so every path here
  was read from the vendor.

- `.aider.conf.yml` is a defect fix wearing a platform's clothes. aider does **not** load
  `CONVENTIONS.md` on its own -- its
  [conventions docs](https://aider.chat/docs/usage/conventions.html) say the file has to be named
  with `/read`, `--read`, or a `read:` key in the config. VibeTags has generated `CONVENTIONS.md`
  since v0.5.0, so for eleven releases the aider platform wrote a file no aider session ever opened.
  Nothing failed, because the only thing anyone checked was that the file existed.

  `GeminiCodeAssistAndAiderConfEndToEndTest.aiderConfNamesTheConventionsFile` is the assertion that
  would have caught it, and it was confirmed red against a renderer that names a different file.

  `.gemini/config.yaml` is deliberately not written: its `ignore_patterns` key would duplicate a
  hand-authored one, and PyYAML resolves a duplicate top-level key by keeping the last, so one of
  the two would be lost silently. The same hazard applies to `read:` in `.aider.conf.yml` and is
  accepted there only because it is the difference between that platform working and not. Both are
  documented in [PLATFORMS.md](PLATFORMS.md), with #635 and #636 tracking the follow-ups.

- The README's own config-file count had drifted from itself: the project-facts line said 50 while
  a link four lines below said 49. `ProjectFactsConsistencyTest` pinned the first and not the
  second.
- Three more exclusion files driven by `@AIIgnore`: `.rooignore` (Roo Code), `.continueignore`
  (Continue) and `.augmentignore` (Augment Code). 53 config files. Each is the only exclusion
  mechanism its tool offers, and VibeTags already wrote that tool's rules directory, so the
  guardrails were reaching the model and the exclusions were not.

  `IgnoreFileFamilyEndToEndTest` asserts the glob, not the file. `AIIgnoreFormatter` switches on
  the platform and its `default` arm writes nothing, so an ignore file wired through
  `ServiceRegistry` and `PlatformRendererRegistry` but missed in the formatter is created, opted
  into, and left holding a header with no globs under it, with nothing thrown and nothing logged.
  The test was confirmed red against exactly that state.

  Three further candidates were checked against the vendor's own docs and **refused**, which is the
  part worth recording: `.aiignore` (820 public repos) because JetBrains states that a project with
  `.cursorignore`, `.codeiumignore` or `.aiexclude` needs no `.aiignore` and VibeTags writes all
  three; `.cursorindexingignore` (670) because it no longer appears in Cursor's ignore-files
  documentation; `.clineignore` (514) because Cline's own page for it is titled "(deprecate soon)".
  Adoption is not the test -- a file can sit in hundreds of repositories and still be one no tool
  reads any more. [PLATFORMS.md](PLATFORMS.md) carries the table.
- **The cross-client Agent Skills location** (`.agents/skills/vibetags-guardrails/SKILL.md`),
  **Zencoder** (`.zencoder/rules/*.md`) and **Replit Agent** (`replit.md`). 44 AI platforms,
  57 config files, 18 scoped-rule directories.

  The skill is the cheapest of the three by a distance: VibeTags has rendered a `SKILL.md` since
  v1.0.0 and wrote it only to `.claude/skills/`, which is the one directory only Claude Code scans.
  `.agents/skills/` is the location clients scan to see each other's skills, so the same bytes at a
  second path reach every client that does. `theAgentsSkillIsByteIdenticalToTheClaudeSkill` pins
  that they stay the same artifact rather than becoming two that drift.

  Zencoder's front matter is copied from Zencoder's own output, not inferred from its prose: its
  Repo-Info Agent writes `.zencoder/rules/repo.md` carrying `description` and `alwaysApply`. The
  generated rules declare `alwaysApply: true`, on the same reasoning as Augment Code in 1.3.3 --
  a guardrail the model may decline to load is not a guardrail. VibeTags' orphan cleanup scrubs
  only marker regions, so Zencoder's own `repo.md` in that directory is left alone.

  `replit.md` is the one file VibeTags does not solely author: the Replit Agent writes to it as it
  learns about a project. That is survivable only because it is Markdown and therefore
  marker-delimited, so the worst case is a stale block between two compiles rather than lost
  content.

  `greptile.json` was **checked and deferred** here, and added in the entry below.
  `.continuerules` was **refused**: it does not appear in Continue's current rules
  documentation, which documents `.continue/rules/` -- which VibeTags already writes.
- **Greptile** (`.greptile/rules.md` and `greptile.json`), closing #639. 45 AI platforms, 59 config
  files.

  `greptile.json` needed a write mode VibeTags did not have. `.json` outputs carry no markers and
  are whole-file overwrites, and a real `greptile.json` holds up to thirty hand-set review settings,
  so opting in would have erased every one of them on the first compile. VibeTags now owns a
  delimited span *inside* the `instructions` and `ignorePatterns` string values and nothing else:
  the span is spliced into the original text, so every byte outside it survives, the user's own
  text in either value is kept ahead of it, and a document that cannot be merged without guessing
  (not strict JSON, a non-string or duplicated shared key, a start marker with no end) is left
  untouched with a build warning. `GreptileEndToEndTest` was confirmed red against the whole-file
  overwrite on a hand-configured document shaped like `NVIDIA/Megatron-LM`'s, then green.

  The span's body carries annotation attributes, including ones copied out of dependency JARs, so
  it is JSON-escaped and any line in it equal to a marker is defused. `JsonValueSpansTest` feeds it
  quote-and-key injection, control characters, U+2028/U+2029 and forged end markers; with the
  defusing removed, the forged-marker cases went red and showed the value growing a stale copy of
  itself on every build.

  `.greptile/rules.md` was added alongside because Greptile's docs, read before implementing, call
  the `.greptile/` folder the recommended form and `greptile.json` the legacy one. It is plain
  Markdown and needs none of the above. When both exist in the root, Greptile ignores
  `greptile.json`; [PLATFORMS.md](PLATFORMS.md) says so.

- **Greptile's `.greptile/config.json`**, closing #651. 60 config files. In the `.greptile/` form,
  file exclusions live in `config.json` under `ignorePatterns`, so a project on that form got
  `@AIIgnore` elements only as prose in `rules.md`: the reviewer was told to disregard them and
  still reviewed them. VibeTags now owns a span inside that one value, with the same merge as
  `greptile.json`, and leaves the file's own `instructions` and every other setting alone. Greptile's
  config reference was read before implementing: `ignorePatterns` is a newline-separated string
  there too, which is what makes the span merge apply at all.

  The merge used to be chosen by file name, and `config.json` is far too common a name for that:
  `.cody/config.json` is also a VibeTags output. It is now keyed on the `.greptile` folder as well.
  `GreptileConfigEndToEndTest` was confirmed red on the unchanged processor (5 of 7), then green,
  and with the folder check removed its Cody case went red on Cody's config losing its rendering.
  Opting into `config.json` alone is allowed: it carries the exclusions and creates no other file.

- **Cline's `.clinerules/` directory** (`.clinerules/*.md`, #642). 19 scoped-rule directories; the
  config-file count stays 57. Cline documents only the directory now, so a user following its docs
  got no Cline-specific output at all. The single `.clinerules` file keeps working for projects that
  have it: Cline's loader still reads it, and a path is a file or a directory, so exactly one of
  the two services activates.

  The rule files carry `paths:` front matter, read from Cline's source rather than inferred:
  `rule-helpers.ts` activates a rule when a `paths:` glob matches a file in the task's context,
  including files Cline is about to edit. When Cline converts an existing `.clinerules` file into
  the directory itself (it does, the first time a rule is created from its UI), the next build
  sweeps the moved VibeTags block out of `default-rules.md` and keeps the user's text.
  `ClineRulesDirectoryEndToEndTest` replays that conversion.

  Two keys at one path broke three assumptions, and each was a latent bug rather than a test to
  bend. `ProjectFactsConsistencyTest` classified directories by "no dot in the name", so it counted
  the directory as a 58th config file; it now counts by service kind through
  `ServiceRegistry.writesDirectory`, and requires the project-facts line to name any path counted in
  both figures. `ExampleOptInCoverageTest` checked `Files.exists`, so `examples/basic`'s `.clinerules`
  file satisfied the directory service and the check passed for a platform no example carried; it
  now checks the entry's kind, and `examples/multimodule-indexed` carries the directory. And
  `vibetags init --platforms cline_granular` reported a `.clinerules` file as "already active"; it
  now refuses and names the platform that file belongs to.

- `LazyFileAppenderAsyncTest`: the lazy log-file open is now driven by more than one thread.
  `LazyFileAppender` was the only class in `src/main` with concurrency primitives and no async test,
  and its `DeferredFileStream.open()` is a double-checked lazy init guarded by a `volatile opened`
  that `hasOpenedFile()` reads with no lock. The existing `VibeTagsLoggerAsyncTest` gives every
  thread its own directory and its own appender, so it proved isolation and nothing about
  contention. The new test drives a busy appender and an idle one together: the busy one must open
  once and lose no event, the idle one must create nothing while its sibling is under load, which is
  the #487 regression where merely configuring the logger dropped a zero-byte `vibetags.log` into a
  consumer's working tree.

- `@AISecure` on `Escape` and `TransitiveManifestReader`, the two ends of the path by which text
  authored outside the project reaches an agent's always-loaded instructions. A dependency JAR's
  manifest is read by the latter and merged into the consumer's aggregate; the former is what stops
  a value in it closing a tag and forging its own `<locked_files>` or `<rule>` entries. Both facts
  were in the classes' javadoc, where an agent that never opens the file cannot see them; as
  `@AISecure` they render inline in every aggregate. This also gives the repo's own output its first
  `security_elements` section, so the always-inline safety path is now dogfooded rather than only
  tested.

### Changed

- **`vibetags doctor`'s Kotlin check now follows a measured table, and stopped reporting top-level
  functions that return a value class** (#692). The #688 check reported only function shapes and
  stayed silent on everything never built through kapt. One kapt build on Kotlin 2.4.10 put a
  guardrail on each remaining shape, 103 in all, and read each back from the generated `CLAUDE.md`,
  then repeated it with `-Xjvm-expose-boxed`: 54 were lost by default, 16 with the option.

  Doctor now also reports extension receivers of a value-class type, suspend members returning one,
  constructors (primary and secondary) taking one, member `@get:`/`@set:`/`@setparam:` guardrails
  and a top-level `@set:`/`@setparam:` on a value-class property, and every function, getter and
  secondary constructor declared inside a value class. Two #688 behaviours were wrong. A top-level
  function's return type does not mangle, so `fun makeId(): AccountId` keeps its guardrail and was
  a false finding. And `@JvmExposeBoxed` and `-Xjvm-expose-boxed` no longer switch the check off:
  they keep final, non-suspend declarations, so doctor now reports what they leave out (suspend,
  open, abstract and interface members, a value class's secondary constructors, a function taking a
  `@JvmExposeBoxed` value class, a member of a class nested in an exposed one), and applies the
  option only under the build file that passes it. `vararg` of a value class does not compile, so
  it needs no rule. The table and the remaining misses are in `docs/JVM-LANGUAGES.md`.

  Doctor run against the fixture reports 55 findings (the 54 losses plus `examples/kotlin`'s
  `balanceFor`), and 16 against the `-Xjvm-expose-boxed` build, each matching a measured loss, with
  no measured loss missed. Nine new `DoctorCommandTest` cases, all nine red against the #688 scanner
  before the change. The two #688 `@JvmExposeBoxed` cases keep their inputs and now assert what
  #692 measured on them: a function taking an exposed value class is reported, and a top-level
  function under `-Xjvm-expose-boxed` is not.

- **`vibetags doctor` reports the Kotlin shapes #692 had not built, from a second measurement**
  (#713). Doctor stayed silent on every shape never built through kapt, so each was a possible
  guardrail loss with nothing reported. The #692 fixture gained 54 guardrails on the missing shapes,
  built on Kotlin 2.4.10 and JDK 21 with and without `-Xjvm-expose-boxed` and read back from
  `CLAUDE.md`: 34 were lost by default and 20 with the option, and every #692 result was unchanged.

  Newly reported: an extension property's `@get:` with a value-class receiver, its `@set:` and
  `@setparam:` with a value-class receiver or type, and a member extension getter returning one;
  every guardrail in an object expression, an enum entry's body or a local class, and on the local
  class and its constructors, which kapt's stubs never carry, with the option or without; every
  `suspend` function inside a value class; an `override` inside a value class whose signature uses
  one; a value class's primary constructor and an `@param:` on its property; and an `@param:` on a
  constructor `val` of a value-class type. One #692 finding was false: a plain `override` inside a
  value class keeps an instance bridge, so `override val current: String` with `@get:` kept its
  guardrail, and doctor reported it. Measured kept and silent: a top-level extension getter with a
  plain receiver, setters and secondary constructors of a class carrying `@JvmExposeBoxed`, and a
  bare `@AIInputSanitized` on a constructor property, which renders on the field. No `@AI*`
  annotation targets `PARAMETER` without `FIELD`, so that shape cannot be written.

  Against the rebuilt fixture, with its compile classpath on `--classpath`, doctor reports all 94
  measured losses plus `examples/kotlin`'s `balanceFor`, and no kept guardrail; under
  `-Xjvm-expose-boxed` its 36 findings are exactly the 36 losses (the 94 and 36 include the five
  #714 guardrails below). Six new `DoctorCommandTest` cases, each running doctor with and without the option and
  asserting the finding count. Five were red against the #692 scanner; the sixth pins the
  `@JvmExposeBoxed` setters and constructors the old scanner already kept silent.

- Four generated outputs are now documented as naming a tool that has moved on, in
  [PLATFORMS.md](PLATFORMS.md). None is removed and no existing project changes: `gemini_instructions.md`
  (no Google documentation describes any product reading it), `.cody/config.json` and `.codyignore`
  (Cody Free and Pro ended 23 July 2025, Sourcegraph points those users to Amp, which reads
  `AGENTS.md`, and Sourcegraph's docs name neither file; Cody Enterprise continues),
  `.supermavenignore` (Supermaven announced its sunset on 21 November 2025, keeping free
  autocomplete only for existing JetBrains and Neovim users; Cursor Tab reads `.cursorignore`), and
  the single-file `.clinerules`. Both notices were first written from search summaries and claimed
  more than the vendors said; they now quote the vendors' own posts (#677).

  Removing a service stops an opted-in consumer's file regenerating, which leaves it looking current
  while drifting from the annotations -- worse than a file nobody reads. Removal is a breaking
  change and belongs to a major version; #641 holds the decision and the steps.


- `AtomicityValidator` now runs, in a surefire fork of its own (#629). The async detectors were
  switched on earlier, but that one needs bytecode instrumentation and the build attached no
  javaagent, so it reported `runner.agent.absent` and its silence read as a pass.

  Attaching it is not one line, for two independent reasons, both measured rather than reasoned
  about. Declaring `async-test-agent` as a test dependency costs 450 errors —
  `NoClassDefFoundError: net/bytebuddy/jar/asmjdkbridge/JdkClassReader (wrong name:
  se/deversity/asynctest/agent/shaded/…)` — because it ships a shaded ByteBuddy that collides with
  Mockito's, and those failures land in the fork that is not even running the agent. Attaching it to
  the whole suite costs 784 errors of 2331 — `NoClassDefFoundError:
  se/deversity/asynctest/telemetry/TelemetryRegistry` — because `ProcessorTestHarness` runs javac
  in-process and javac loads the processor in its own classloader, where async-test-lib is invisible.

  What separates them is the test set: none of the six `*AsyncTest` classes drive javac. So the
  agent jar is copied to `target/agents/` rather than depended on, and surefire runs `default-test`
  excluding `**/*AsyncTest.java` plus an `async-tests` execution including only those, with the agent
  attached. 2676 + 6 tests green, `runner.agent.attached args="fields=true"`, and JaCoCo appends both
  forks to one `jacoco.exec` so coverage is unchanged.

  Two limits stay documented in `docs/TESTS.md`: Gradle does not get the agent, because its test
  worker uses a classloader the agent cannot see and splitting its test tasks would not change that;
  and even under Maven the runner warns `runner.telemetry.unattributed`, so a clean atomicity report
  covers the `@AsyncTest` workers only.

- Every `@AsyncTest` now runs async-test-lib's detectors instead of only its threads. The six tests
  set `threads`, `invocations` and `timeoutMs` and nothing else, so roughly 190 detectors shipped in
  the dependency and none of them ran; the tests caught only what a JUnit assertion caught. They now
  set `preset = Preset.ALL, failOn = FailOn.HIGH, minTrust = TrustTier.FACT,
  useVirtualThreads = false`, and each class is now `@Isolated`.

  The isolation is part of the same change, not tidying. Real platform threads plus detector
  instrumentation, running concurrently with the javac-based end-to-end tests (JUnit executes
  classes in parallel here), made `TransitiveGuardrailLifecycleE2ETest` fail three times on
  `windows-latest` with `compilation reported failure with no ERROR diagnostic` out of
  `buildLibraryJar` — a compilation that returned failure while reporting nothing, the shape of an
  environmental failure rather than a source error. Linux passed and so did a sixteen-core local
  Windows box; only the low-core runner saw it.

  `useVirtualThreads = false` is the part that matters most. The runner reports `LivelockDetector`
  and `DaemonThreadHygieneDetector` as **inert** under virtual threads, because `dumpAllThreads()`
  does not see them: a clean report meant "not observed", not "no problem". `minTrust = FACT`
  because at PROMPT the library labels its own findings "synchronization the library cannot see may
  make this correct", and gating there fails the tests on their own harness. No defect was found in
  the existing five; the change is that the gate now runs. `AtomicityValidator` remains not-run
  pending the `async-test-agent` javaagent, and says so with `runner.agent.absent`.

- `GEMINI.md`'s scoped-rules index note no longer says the rule files "load automatically when you
  open the matching source file" (#669). Gemini CLI never loads `.gemini/rules/`: its
  [context docs](https://github.com/google-gemini/gemini-cli/blob/main/docs/cli/gemini-md.md) name
  only `GEMINI.md` files, the hierarchy plus just-in-time ones in a directory a tool touches, and a
  search of `google-gemini/gemini-cli` finds no `.gemini/rules`. An agent told a rule is already
  loaded has no reason to open it, so the detail the index moved out of `GEMINI.md` could reach the
  model only by chance. The note now says Gemini CLI does not load the files and tells the agent to
  open the element's file with `read_file` before modifying it. The safety tier stays inline, and
  the other four platforms' notes are unchanged. `GranularIndexEndToEndTest` was red on the
  unchanged renderer, then green.

- The scoped-rules index no longer repeats each element's file path (issue #626). Every entry used
  to print the element twice: once as the fully qualified name in `path=`, and once as the
  dot-to-dash transform of that same name in `rules=`. `ElementNaming.granularQName` is a pure
  transform of the FQN and the directory and suffix are fixed per platform, so in the ordinary case
  the whole `rules=` value was derivable from the line it sat on. Because the aggregate is loaded on
  every session, that is context spent on nothing: measured across this repo's own aggregates it was
  117 of 127 entries and 8,219 bytes, between 10.5% and 23.5% of each file. `GranularIndexSection`
  now states the naming convention once in the index note and emits a path only for an element whose
  file deviates from it, which is what a `.vibetags-roles` config does when it groups several
  elements onto one role file. `examples/basic/CLAUDE.md` fell from 10,934 to 8,954 bytes and its
  `.cursorrules` from 8,537 to 6,646.

### Deprecated

- **Outputs whose tool has moved on are deprecated**, and stop being written in the next major
  version (#645). They are still written in this release, and no generated content changes. Each
  row was confirmed at the vendor (#641, #664 to #677).

  | Deprecated | Why | Use instead |
  |---|---|---|
  | `gemini_instructions.md` | No Google product documents reading it | `GEMINI.md` (Gemini CLI), `.gemini/styleguide.md` (Gemini Code Assist) |
  | `.cody/config.json`, `.codyignore` | Sourcegraph ended Cody Free and Pro on 23 July 2025 and its docs name neither file; Cody Enterprise continues | `AGENTS.md`, read by Amp, where Sourcegraph points Free and Pro users |
  | `.supermavenignore` | Supermaven announced its sunset on 21 November 2025, keeping free autocomplete only for existing JetBrains and Neovim users | `.cursorignore`, read by Cursor Tab |
  | `.clinerules` (file) | Cline's current docs describe only a `.clinerules/` directory | the `.clinerules/` directory; Cline also reads `.cursorrules`, `.windsurfrules` and `AGENTS.md` |
  | `.void/rules.md` | Void's README says it is deprecated and its repository is archived, and Void itself read `.voidrules`, not this file (#665) | none named by the vendor |
  | `.mentatconfig.json` | The Mentat CLI is archived, and it read `.mentat_config.json`, not this file (#666) | none: nothing read it |
  | `sweep.yaml` | Sweep's README now describes a JetBrains assistant, not the GitHub App that read this file, and the app's docs no longer load (#666) | none documented |
  | `.plandex.yaml` | Plandex's source never names it, and Plandex Cloud has been winding down since 3 October 2025 (#666) | `plandex load` with the guardrail file, such as `AGENTS.md` |
  | `.pearai/rules/` | PearAI's app repositories are archived and its docs name only `.pearaiignore` (#666) | none documented |
  | `.ghostcoderignore` | The Ghostcoder repository redirects to `moatless-tools`, which names no such file (#666) | none: nothing reads it |
  | `.doubleignore` | Double's documentation describes no ignore file (#666) | none documented |
  | `.piecesignore` | Pieces' documentation describes no ignore file; it excludes applications in its settings (#666) | Pieces' application exclusions |
  | `.ai/rules/` | No tool or published convention reads this directory (#666) | `AGENTS.md` |
  | `.claudeignore` | Claude Code's documentation never mentions it (#667) | `Read` deny rules under `permissions.deny` in `.claude/settings.json` |
  | `.copilotignore` | GitHub's Copilot documentation never mentions it; exclusion is a repository, organization or enterprise setting (#668) | Settings, Copilot, Content exclusion |
  | `.antigravityignore` | Antigravity's documentation never mentions it (#670) | `read_file` Deny permission rules, or `.gitignore` with Respect .gitignore on |
  | `.idx/airules.md` | Google is sunsetting Firebase Studio on 22 March 2027; new workspaces disabled since 22 June 2026 (#676) | `.agents/rules/`, for Google Antigravity, which Google names as a migration target |
  | `.amazonq/rules/` | AWS ends support for the Amazon Q Developer IDE plugins on 30 April 2027 (#676) | `.kiro/steering/`, for Kiro, which AWS names |
  | `.interpreter/profiles/vibetags.yaml` | Open Interpreter reads no YAML profile, and ignores `[profiles.*]` tables in a project's `.openinterpreter/config.toml` (#674) | `AGENTS.md`, Open Interpreter's documented project instruction file |
  | `ellipsis.yaml` | Ellipsis's documentation never mentions it (#675) | a reviewer prompt in `.ellipsis/code_review.yaml`, written by hand; VibeTags does not write that file |

  A build with any of them opted in now prints one compiler warning per compilation that names
  each file, the reason, and the replacement, and `vibetags.log` gets a
  `platform.deprecated key=... file=... replacement=...` event per file. The "no AI config files
  found" note stops offering them to new projects, and names directory outputs with a trailing
  `/`, since `.clinerules` is both the deprecated file and the current directory. To move off one, create the replacement, move
  any hand-written content outside the markers across, and delete the deprecated file.

  Why a warning rather than a removal: removing a service stops an opted-in consumer's file
  regenerating, and the file then looks current while it drifts from the annotations. A release
  of warnings makes the removal visible before it lands (#641). `DeprecatedServicesTest` was run
  red against a stub table, and again with the warning call removed from `ServiceRegistry`.

- The release process gains a step that re-checks every platform path against its vendor's own
  documentation before a version is cut ([RELEASING.md](RELEASING.md)). Nothing in the build can
  notice a vendor retiring a product, so until now the platform list was only as current as the
  last time someone happened to look.

### Fixed

- **`llms.txt` and `llms-full.txt` no longer print empty Locked Files and Contextual Rules headings** (#730).
  **Every project that generates `llms.txt` or `llms-full.txt` from a module with nothing locked, or with no
  `@AIContext`, loses that empty heading (and in `llms-full.txt` its description) from the generated block on
  the next build.** `LlmsRenderer` printed both headings unconditionally, while every other section went
  through `appendSection`, so a module with nothing in them got headings with nothing under them, repeated
  once per module in a reactor. Both sections now go through `appendSection`. The compact locked heading was
  the only one without a leading newline, so skipping it would have put the next heading under two blank
  lines; `appendSection` drops a heading's leading newline when the buffer already ends on a blank line.
  `AggregateBlankLineContractTest` now covers `llms.txt` as well, adds a model with nothing locked and no
  context, and fails when either heading is printed with nothing under it. Regenerated
  `examples/multimodule` (6 empty headings removed from each file) and `examples/gradle-multimodule` (3 each).

- **`llms.txt` and `llms-full.txt` no longer print an empty audit section for a bare `@AIAudit`** (#728).
  **Projects that write `@AIAudit` without `checkFor` and generate `llms.txt` or `llms-full.txt` lose the
  audit heading, and in `llms-full.txt` its description, from the generated block on the next build.** A bare
  `@AIAudit` names no checks, so its formatters render no entry, but `LlmsRenderer.appendSection` still
  printed the heading: an audit requirement naming no file and no check. It now rolls back a section whose
  entries all render nothing, as `AnnotationSections.render` has since #726. Aider's `CONVENTIONS.md`, named in
  the issue, was never affected: it has no section headings, and each entry carries its own. No committed
  example uses a bare `@AIAudit`, so no generated file in this repository changes.
  `UnsetMemberRenderingTest` now requires, on every aggregate platform, that a model holding only a bare
  `@AIAudit` renders byte-identically to an empty model.

- **No double blank lines between sections in `llms-full.txt`, Copilot, Junie, and `CONVENTIONS.md`** (#726).
  **Every project that generates `llms-full.txt`, `.github/copilot-instructions.md`, `.junie/guidelines.md`
  or `CONVENTIONS.md` gets a whitespace-only change to its generated block on the next build**: double blank
  lines (`\n\n\n`) between sections are removed. Four outputs printed two blank lines in a row, each for its
  own reason: `LlmsRenderer` emitted headings with a leading newline in full mode while each `LLMS_FULL`
  formatter arm already closed with a blank line; `CopilotRenderer` in full mode emitted an empty
  `## Locked Files — DO NOT MODIFY` heading and description when nothing was locked; `JunieRenderer`
  similarly emitted an empty `## Locked Files (Do Not Modify)` heading and description when nothing was
  locked; and `GuardrailContentBuilder.withTransitiveAppendix` appended a leading newline before
  `## Inherited Guardrails (dependencies)` even when the preceding platform content already ended with a
  blank line (affecting Aider's `CONVENTIONS.md` and `llms-full.txt`). Now `LlmsRenderer` does not prepend a
  newline to section headings in full mode, `CopilotRenderer` and `JunieRenderer` omit the locked files
  heading when no elements are locked, and `withTransitiveAppendix` avoids doubling the blank line before
  inherited guardrails. A fifth cause reached Copilot, Junie and every other renderer that walks
  `AnnotationSections` or reuses one that does (Cursor, Windsurf, Zed, Codex, Qwen, Gemini, and through them
  Cline, Firebase, Goose, Replit, Void and the Claude skill): a bare `@AIAudit` names no
  checks and renders no entry by design, but its section heading and description were still printed,
  leaving an empty section followed by two blank lines. `AnnotationSections.render` now rolls back a
  headed section whose elements all render nothing, so **projects with a bare `@AIAudit` also lose that
  empty audit heading** from those files. `AggregateBlankLineContractTest` renders all 44 annotations
  (populated, bare, and with only optional members unset, plus a model with nothing locked) through
  `llms-full.txt`, `CONVENTIONS.md`, Copilot and both Junie files and fails on two blank lines in a row
  or on a heading directly under the previous line; `GuardrailContentBuilderUnitTest` asserts exactly
  one blank line above the inherited-guardrail heading on every platform that carries it.

- **Aider CONVENTIONS.md prints the entry after a TEST-DRIVEN entry with a separating blank line** (#725).
  **Every project that generates `CONVENTIONS.md` and uses `@AITestDriven` gets a whitespace-only change
  on the next build**: a blank line is added after each `TEST-DRIVEN` entry. In Aider's `CONVENTIONS.md`
  every per-element entry is a `#### ` heading followed by bullets, and each formatter's
  `AIDER_CONVENTIONS` arm ends its entry with a blank line. `AITestDrivenFormatter`'s arm ended with
  `CommonFormatterHelper.bullet("Frameworks", ...)`, which ends with a single newline, so the next entry's
  `#### ` heading was printed directly on the line under the last bullet without a blank line between them.
  Now `AITestDrivenFormatter` appends the trailing newline. `AllAnnotationsAllPlatformsEndToEndTest`
  asserts that no `#### ` heading in a rendered `CONVENTIONS.md` directly follows a non-blank line.
  Regenerated: `examples/basic/CONVENTIONS.md`, `examples/multimodule/CONVENTIONS.md`, and
  `examples/gradle-multimodule/CONVENTIONS.md`.

- **Every Gemini section is set off by exactly one blank line** (#723). **Every project that
  generates `GEMINI.md` or `gemini_instructions.md` gets a whitespace-only change to its generated
  block on the next build**: blank lines are added or removed between sections, and no text
  changes. Gemini's spacing was carried in two places. Most of its headings open with a blank line,
  but `## IGNORED ELEMENTS`, `## IMPLEMENTATION TASKS` and `## PII / PRIVACY GUARDRAILS` did not,
  and relied on the audit block's trailing blank line instead. After any other list they sat on the
  line directly under the last bullet, which is how an agent reading the raw file sees one section
  run into the next. After an audit block, every heading that did bring its blank line got two, and
  so did the first heading under the generated header, which printed a blank line of its own. Now
  every Gemini heading opens with its blank line, the audit blocks open with theirs instead of
  closing with it, and the header adds none. `GranularIndexEndToEndTest` renders the full
  `GEMINI.md`, `gemini_instructions.md` and the collapsed `GEMINI.md` and fails on any `## ` heading
  or `File:` audit block without a blank line above it, or on two blank lines in a row; on the
  unchanged code it failed on the two blank lines under the header, with `## IMPLEMENTATION TASKS`
  and `## PII / PRIVACY GUARDRAILS` glued under their lists in the same render.
  `SectionCatalogContractTest` now requires every catalog header, for every platform, to open with
  a newline. Regenerated: this repository's `GEMINI.md` and the Gemini files in `examples/basic`,
  `examples/multimodule`, `examples/multimodule-indexed` and `examples/gradle-multimodule`, each
  diff empty under `git diff --ignore-blank-lines`. Other platforms were checked for the same glued
  shape: none of their catalog headings omit the newline. Aider's `CONVENTIONS.md` glues the entry
  after a `TEST-DRIVEN` entry for a different reason, a formatter arm without a trailing blank line
  (#725), and `llms-full.txt`, Copilot, Junie and `CONVENTIONS.md` print double blank lines for
  causes of their own (#726).

- **A collapsed `GEMINI.md` keeps Gemini's own wording** (#721). `GEMINI.md` renders in two
  shapes, and only the full one printed Gemini's headings. With `.gemini/rules/` also opted in the
  file collapses to a scoped-rules index, and the safety sections it keeps inline printed the shared
  Cursor wording (`## 🛡️ MANDATORY SECURITY AUDITS` where full mode says
  `## CONTINUOUS AUDIT REQUIREMENTS`) under the shared `# AUTO-GENERATED AI RULES` title. Gemini's
  wording was registered in `SectionCatalog` under the `gemini_instructions.md` platform only: the
  full render borrowed that platform for its section list, and the collapsed render asked for
  `GEMINI_MD`, found nothing, and fell back to the defaults. Every other aggregate with its own
  wording keeps it when it collapses, and the inline sections are documented to read identically to
  full mode. `SectionCatalog` now registers the one Gemini map under both platforms, and both shapes
  share `GeminiRenderer`'s title and locked-files opening. **If you opt into both `GEMINI.md` and
  `.gemini/rules/`, the generated block of `GEMINI.md` changes on your next build:** the title
  becomes `# GEMINI AI INSTRUCTIONS`, the `# Do not edit manually.` line goes, the locked heading
  becomes `## LOCKED FILES (DO NOT MODIFY)` with its one-line instruction, and the audit, ignore,
  privacy, core and security headings drop their emoji and take Gemini's text. The listed elements,
  the index and anything outside the markers are unchanged, and a `GEMINI.md` without
  `.gemini/rules/` is byte-identical. No fingerprint change is needed: the processor version is
  already part of `BuildFingerprint`, so the upgrade regenerates. `GranularIndexEndToEndTest`
  renders the same sources in both shapes and fails if the collapsed file prints a heading the full
  one does not; on the unchanged code it failed at `## CONTINUOUS AUDIT REQUIREMENTS`, and with only
  the catalog fixed it still failed at the title. The `verify-generated-files` check for
  `examples/basic` now looks for Gemini's audit heading and fails on the shared one.

- **`FingerprintShortCircuitTest` now fails when the short-circuit does not fire** (#700). Every
  case patched the stored sidecar stamp through a `WriteCache` never bound to the module. Since
  the cache keeps one header section per module (#556) that moved only the root-wide stamp, which
  then disagreed with the module's own, so no compile after the patch could short-circuit. The
  positive case asserted only unchanged mtimes, which the per-file cache also produces, and the
  five negative cases passed whether or not their change was detected. With the skip disabled
  outright (`WriteCache.getBuildFingerprint` returning a value that never matches) all 6 cases
  stayed green. The patch is gone: a plain no-op recompile short-circuits, the positive case
  asserts the `inputs unchanged since last run` NOTE, and each negative case first recompiles
  unchanged and asserts the NOTE before asserting its change suppresses it. The same break now
  turns all 6 red, and ignoring the run context in `getBuildFingerprint` turns
  `shortCircuit_doesNotFire_whenProjectNameChanges` red where the old class stayed green.
  `WriteCacheProcessorIntegrationTest.secondCompile_unchangedSources_doesNotRewriteFiles` had the
  same shape: its no-op recompile never reached the per-file cache, so it stayed green with
  `WriteCache.isUnchanged` forced to `false`. It now defeats the short-circuit with
  `-Avibetags.project` and asserts `write.skip reason=cache-unchanged` in the debug log, which that
  break turns red. Three `ProjectLifecycleEndToEndTest` cases asserted the short-circuit through
  sidecar mtimes alone, which hold whether or not it fires, and stayed green with it disabled; they
  now assert the NOTE and go red under the same break. That exposed the reactor steady-state case
  as wrong: `module-core` does not skip on its first rebuild after a cold reactor pass, because
  `module-cli` wrote its sidecar after `module-core` recorded the stamp, so the case now takes the
  catch-up pass `MultiModuleShortCircuitTest` already takes. The two merge cases in
  `MultiModuleProcessorTest` accepted either module's content, which the first compile had
  already written, so they held with every round short-circuited; they now require both and
  assert the sibling sidecar defeated the skip. Test-only change; nothing ships.

- **Cursor and Trae rule files attach by their globs again** (#699). VibeTags wrote the globs of
  `.cursor/rules/*.mdc` and `.trae/rules/*.md` as a bracketed, quoted list,
  `globs: ["**/PaymentProcessor.java"]`. Both vendors document a bare comma-separated value, and
  neither tool's reader parses YAML: Cursor's removes one pair of quotes around the whole value and
  splits on the commas outside braces, Trae's splits on every comma. The list reached the matcher as
  a pattern carrying literal brackets and quotes, which matches no source file, and Cursor files a
  rule that has a glob as glob-attached, so its description did not bring it in either. The value is
  now written bare, several globs joined with commas and brace groups expanded as #696 does:
  `globs: **/*Controller.java,**/*Endpoint.java`. Continue and PearAI keep the list, which Continue
  documents. Neither tool was run; PLATFORMS.md has the vendor quotes, including a Cursor staff
  reply saying "no brackets or quotes", and what the parser in each tool's shipped bundle does.

  `CursorTraeGlobsFormEndToEndTest` was written first and restates each reader: all 5 cases failed
  against the list form with no glob the reader takes matching the annotated class. Cursor 3.20.17's
  own parser functions, run on both forms, matched none of three Java paths with the list and each
  named file with the bare value.

- **The locked-files guard no longer fails a pull request for `@AILocked` text that is not an
  annotation** (#708). The lock-stripping and deleted-file checks matched the substring
  `@AILocked` in any removed `.java` line, so PR #707, which changed only tests, failed for
  editing Java fixture source that `FingerprintShortCircuitTest` holds in string literals, and had
  to keep those blocks byte-identical to pass. The guard now lexes the base revision of a Java
  source (comments, strings, text blocks, char literals, unicode escapes translated first as javac
  does) and counts a removed line only when a real annotation sat on it. That also closes the
  other direction: a stripped `@ AILocked` or `@se.deversity.vibetags.annotations.AILocked`, which
  the substring never matched, now fails. A source that does not lex keeps the substring match, so
  an unsure answer still fails; Kotlin and Groovy sources are lexed too since #709, below. The same change also
  hardens path and rename parsing: changed files are read from `git diff --raw -z` and diffed one
  at a time, and a change the guard cannot read fails the check. Reproduced on this
  repository: a one-line fixture-string edit drew `A line containing @AILocked was removed` before
  and passes after, while reordering the locked `GuardrailAnnotations.ALL` fails on both. The 4
  annotation-text cases and the spaced/qualified strip were red against the old guard.

- **The locked-files guard lexes Kotlin and Groovy sources as well** (#709). After #708 only a
  Java source was lexed, so a Kotlin or Groovy test holding fixture source that reads
  `@AILocked(...)` in a string still failed the guard as PR #707 had, while a stripped
  `@field:AILocked`, `@se.deversity.vibetags.annotations.AILocked`, backtick-quoted or
  `import ... as` aliased lock, none of which contains the substring `@AILocked`, passed. The
  Kotlin lexer tracks string templates (`${` enters code, its matching `}` returns to the string),
  raw strings, char literals, backtick names and nested block comments, and counts every line from
  an `@` to the lock name, through a use-site target, a qualified name or a `@[...]` group, plus
  any other code token naming the lock or a same-file alias of it. It gives up, so the substring
  match applies, on anything unbalanced and on a `$` in code: a multi-dollar `$$"""${"""`
  string read as a template hides the annotation after it inside a nested string that still
  balances. The Groovy lexer reads quoted strings, templates and non-nesting comments, and gives up
  whenever a `/` in code does not start a comment, because a slashy string holding quotes can hide
  an annotation the same way and cannot be told from a division; a Groovy source that divides keeps
  the substring match. Against the #708 guard the new fixture cases gave 23 failures (text edits
  failing, and the target, qualified, bracketed, backtick and alias strips passing), and each lexer
  rule, disabled on its own, turned at least one test red.

- **The locked-files guard follows a lock alias declared in another file** (#716). Since #709 a
  Kotlin `typealias Frozen = AILocked` made `@Frozen` a lock only in the file that declared it, and
  a Groovy `@AnnotationCollector` bundling `@AILocked` was not recognised at all, so removing
  `@Frozen` from any other file passed. The processor does see these locks: on copies of
  `examples/kotlin` (Kotlin 2.4.10, kapt) and `examples/groovy` (Groovy 5.1.0) built on JDK 21, a
  cross-file typealias on a class and on a function, a qualified, nested, generic and chained one,
  and a collector that bundles or lists `AILocked`, is applied under an import alias or collects
  another collector, all reached `.vibetags-locks` and `CLAUDE.md`. The report's ranges describe the
  kapt or groovyc stub, though, so no range check covers a Kotlin or Groovy source and the
  lock-stripping check was the only one left. When a diff changes a Kotlin or Groovy source, the
  guard now reads every `.kt`, `.kts` and `.groovy` blob at the base with one `git ls-tree` and one
  `git cat-file --batch`, lexes those that contain `typealias` or `AnnotationCollector`, follows
  aliases across files, and counts each alias as the lock in every source of its language, so a
  same-named local class makes a removal fail rather than hide the alias. If a source that may
  declare an alias does not lex, removing any annotation line in that language fails. A Kotlin or
  Groovy source that does not lex now matches a removed line holding an `@` and a lock name
  anywhere, instead of the substring `@AILocked`, which `@field:AILocked` and a qualified name never
  contained. On 8418 Kotlin and Groovy files a guard run took 0.74 to 0.82 s instead of 0.15 to
  0.24 s. Against the #709 guard the new cases gave 18 failures (every cross-file strip, the
  deletion, the shadowing and the fail-safe cases passing), and each new rule, broken on its own in
  a scratch copy, turned at least one test red. A first cut treated any Groovy unicode escape as a
  possible spelling of `AnnotationCollector`, which made 3 of the 998 Groovy files on the
  development machine switch the fail-wide fallback on; escapes are now translated first.

- **`mvn test -Dtest=SomeTest` no longer fails a passing test** (#686). Since #629 surefire runs
  two executions, and `-Dtest` overrides the includes and excludes of both, so the named class also
  ran in `async-tests` under the async-test agent. A class that drives javac passed in
  `default-test` and then failed there with
  `NoClassDefFoundError: se/deversity/asynctest/telemetry/TelemetryRegistry`, turning the command
  CLAUDE.md documents into a false red; a named `*AsyncTest` ran in `default-test` too, without the
  agent. The `named-test-overrides-tags` profile now gives each execution its own `<test>` with an
  exclusion for the other execution's classes, and `build-helper:regex-properties` computes each
  execution's `failIfNoSpecifiedTests` from the pattern, so a misspelled name still fails the build.
  Runs without `-Dtest` do not activate the profile and are unchanged. Build-only change; nothing
  ships.

  Verified by running the commands: `-Dtest=AnnotationMirrorAnchorTest` went from `BUILD FAILURE`
  (1 error in `async-tests`) to one run in `default-test` only; `-Dtest=VibeTagsLoggerAsyncTest`
  went from a run in each fork to one in `async-tests` with the agent attached; a mixed pattern runs
  each class in its own fork; `-Dtest=NoSuchTest` and `-Dtest=NoSuchAsyncTest` still fail.
  `NamedTestExecutionRoutingTest` was red against the unchanged POM, and weakening the async regex
  to ignore `!` entries turns one of its cases red.

- **A brace glob no longer splits in Copilot's `applyTo:` or in Cursor's and Trae's `globs:`**
  (#696). The #685 expansion now covers the three other granular headers whose vendors document
  several globs as a comma-separated value: docs.github.com says "You can specify multiple patterns
  by separating them with commas", cursor.com lists `docs/**/*.md, docs/**/*.mdx` as
  "(comma-separated)", and Trae's docs separate patterns with `,`. A `.vibetags-roles` glob such as
  `**/*.{java,kt}` is written as one glob per alternative and a literal comma in a
  `.vibetags-mirror` glob as `?`. Claude Code, Cline and Continue take a list whose entries are
  matched whole, and Claude Code and Cline document brace globs in an entry, so their headers keep
  the glob as written; the other granular platforms write no glob. Per-element headers and every
  committed example are unchanged, since none of their globs holds a brace or comma. PLATFORMS.md
  has the per-platform table with the quotes.

  `GranularBraceGlobEndToEndTest` was written first: its Copilot, Cursor, Trae and Copilot mirror
  cases failed with the glob split across commas, and its three list-platform cases passed.

- **A brace glob no longer splits into broken halves in `.devin/rules/` and `.windsurf/rules/`**
  (#685). Several globs are written as one comma-joined `globs:` value, the form of the vendor's
  own sample rule (`globs: *.js, src/*.js`), so a `.vibetags-roles` glob such as `**/*.{java,kt}`
  reads as `**/*.{java` and `kt}` to a reader that splits on commas, which would load the rule for
  neither file type. How Devin Desktop parses the value is not documented. Brace groups are now expanded into one glob per alternative, nested groups included,
  and a literal comma in a `.vibetags-mirror` glob line is written as `?`. Headers without braces
  or commas, which is every per-element file, are unchanged. PLATFORMS.md records what was and was
  not found about how the value is parsed.

  `DevinDesktopEndToEndTest` gained three cases first, and all three failed against the plain
  join with the ambiguous header in the failure output.

- **`.windsurf/rules/` rule files carry Windsurf's `trigger:` front matter** (#683). They were
  written with Cursor's `description`, `globs` and `alwaysApply` keys. The vendor's page
  (docs.devin.ai, checked 2026-09-14) gives Windsurf rules a `trigger` field whose values are
  `always_on`, `manual`, `model_decision`, `agent` and `glob`, and its glob example is
  `trigger: glob` with `globs: **/*.test.ts`; the `alwaysApply` table on that page belongs to Cursor.
  A rule with no `trigger` has no documented activation mode, so a guardrail could sit in the
  directory and never reach Cascade. Every rule file VibeTags writes there, per element or per
  `.vibetags-roles` role, now opens with `trigger: glob` and its glob, the same front matter
  `.devin/rules/` uses, from the same renderer; a role with several globs joins them with commas.
  An existing Cursor-shaped header is replaced on the next build, and text outside the markers is
  kept. Cursor's `.cursor/rules/*.mdc` headers are unchanged.

  The Windsurf cases in `DevinDesktopEndToEndTest` and `NewPlatformsEndToEndTest` failed against
  the previous renderer (5 failures) and pass with the change; a pinned Cursor header case passed
  on both.

- **Opting into `QWEN.md` no longer overwrites `.qwen/settings.json`** (#650). That file is Qwen
  Code's own project settings file, and VibeTags wrote it as a whole-file overwrite on every compile,
  replacing hand-set MCP servers, model choice and permissions with a fixed three-line document. It
  also created the file for users who never had one, which invariant 1 forbids. None of the keys it
  wrote is a Qwen Code setting (the settings schema has no top-level `project` key), and `QWEN.md`
  loads without it, so the file is no longer written at all. The config-file count drops from 59 to
  58.

  **If you opted into `QWEN.md` before this release:** a `.qwen/settings.json` generated by VibeTags
  is left in place, because VibeTags never deletes a file in your tree. If it still holds only
  `project.model` and `project.mcp.enabled`, delete it; if VibeTags had overwritten settings you
  wrote, restore them from version control.

  `QwenSettingsUntouchedEndToEndTest` was red against the unchanged processor on two of its three
  cases (the third, which keeps an old generated copy, guards against a fix that deletes it).

- **`.qwen/commands/refactor.md` is now an ordinary opt-in** (#655). Opting into `QWEN.md` used to
  create it, and `.qwen/commands/` with it, which registered a `/refactor` slash command in every Qwen
  project that never asked for one: an undocumented second exception to "file presence is the only
  opt-in". It is now regenerated only when the file exists, with or without `QWEN.md`.

  **If you already have the file:** nothing changes; it keeps updating, and text outside the
  markers is kept. **New projects** that want the command create it:
  `mkdir -p .qwen/commands && touch .qwen/commands/refactor.md`. Nothing is deleted. A reactor that
  carries the file now counts one more active service in its `Active services` log line.

  `QwenRefactorCommandOptInEndToEndTest` was red on all three cases against the #650 fix, before
  this change.

- A `.clinerules/` **directory** no longer activates the single-file `cline` service. Cline's
  current documentation describes `.clinerules/` as a directory of rule files and does not mention
  the single file VibeTags writes, so a user following those docs created a directory at exactly the
  path the `cline` service maps to. `ServiceRegistry.resolveActiveServices` opted in on
  `Files.exists`, which is true for a directory, and the writer was then handed a directory to write
  a regular file over.

  The fix reads the entry's type: a granular service needs a directory, everything else needs a
  regular file. A path cannot be both, so its type is an unambiguous signal for which of the two the
  user meant. The `_granular` suffix was already load-bearing in `PlatformRendererRegistry` and
  `GuardrailContentBuilder`, so this reads an existing convention rather than inventing one.

  `ClineDirectoryOptInTest` was written first and confirmed red against `main`. The directory form
  itself is written since #642, above under Added.

- **`BuildVersionParityTest` no longer reads build files from nested git checkouts** (#678). Its
  Gradle discovery walked the whole directory tree, including agent worktrees under
  `.claude/worktrees/`, each an untracked checkout of an older branch. Preparing this release, a
  local `mvn -B clean verify -Pe2e` failed on 171 mismatches, all inside worktrees and none in the
  real tree, and stopped before PMD, CPD and SpotBugs ran. CI was unaffected because a clean
  checkout has no such directory. The walk now prunes any directory below the root that holds a
  `.git` file or directory; the root itself is still walked, and the named-anchor guard still
  fails a walk that finds nothing. `DocumentationLinksTest` and `DocumentedCommandsTest` walked the
  tree the same way and now prune by the same rule. Test-only change; nothing ships.

  The new `aNestedGitCheckoutIsNotPartOfThisBuild` case was red against the old walk (it reported
  the planted worktree and clone files alongside the real one), and removing the root exemption
  from the fix turns it and two existing cases red.

- **Two silent Kotlin losses are now documented and pinned** (#681). kapt leaves out of its Java
  stubs every function whose JVM name is mangled because it takes or returns a `@JvmInline value
  class` (your own, `UInt`, `ULong`, `kotlin.time.Duration`), so an `@AI*` annotation on such a
  function, or on one of its parameters, generated nothing and logged nothing, and
  `docs/JVM-LANGUAGES.md`, the page that exists to list what each language loses, did not say so.
  Separately, an `internal` function's path embeds the Kotlin module name, which the Kotlin Gradle
  plugin derives from the project's `group` and name, so renaming the project renamed its
  `.vibetags-locks` entry and its path in every generated file. Both are now in
  `docs/JVM-LANGUAGES.md`, `USAGE.md` and the Kotlin example's README, with the `@JvmName`
  workaround for each; nothing in the processor changed.

  `examples/kotlin` gains `AccountLedger.kt`, and its CI step asserts all three outcomes on Kotlin
  2.4.10: `balanceFor(AccountId)` is in no generated file, `settle(Result<Long>)` renders as
  `settle(java.lang.Object)`, and `reconcile` carries the
  `$se_deversity_vibetags_example_vibetags_example_kotlin` suffix. Each assertion was flipped once
  and the step went red. A processor warning was not built: the processor sees only the stub, and
  the stub's `@kotlin.Metadata` records `hasAnnotations` only for binary-retention annotations (36
  of the #496 spike's 38 `@AILocked` functions report `false`), so it cannot tell an annotated
  function from an unannotated one. `vibetags doctor` checks the sources instead (#688, under Added).

  The same change fixes the Groovy and Scala example steps, whose `! grep` absence checks on
  `CLAUDE.md` could never fail: `bash -e` does not stop on a negated command, so only the last line
  of each step was live. They now use `if grep ...; then exit 1; fi`, which fails when a planted
  match is present, where the old form exited 0.

## [1.3.4] - 2026-09-10

### Fixed

- One module's guardrails are no longer written twice when the leftover sidecar is the newer file
  (issue #621). A repository whose sources live in one subproject below the VibeTags root can end
  up with two sidecars for what is really one module: the ancestor identity a compilation falls
  back to when it cannot resolve its module root from the round's sources, and the module's own.
  The prune that exists to retire the leftover consulted timestamps before containment, so it only
  let a descendant retire its ancestor when the descendant was the fresher file. Reverse the write
  order and nothing was retired at all: the ancestor was protected because its descendant was
  older, and the descendant was protected because the ancestor's smaller element set did not cover
  it. Both survived, and every element they shared was written twice, byte-identical, wrapped in
  two `VIBETAGS-MODULE` regions, into every granular rule file and every aggregate, with exit code
  0 and nothing on the console.

  Containment is now decided first and without timestamps, provided it is strict: the nested
  modules must between them know at least one element the ancestor never had. Recency is not
  evidence of correctness here and arguably the reverse, because a nested identity is only ever
  produced by resolving a real build file while the ancestor identity is the fallback. Equal
  element sets stay with freshness, because that is also what "the sources moved up out of the
  subproject" looks like, and there it is the nested sidecar that is the leftover. A reactor root
  that compiles sources of its own still keeps at least one element no submodule has, fails
  containment, and keeps its region.

  The symptom is worth recognising, because it points away from the cause: only *some* annotated
  elements duplicate, and they are exactly the ancestor's smaller set, which reads like a bug
  specific to certain annotations and is nothing of the kind. `-Avibetags.module` with a stable
  name remains the way to rule the whole class out, by pinning the identity so the fallback is
  never produced.

- The consumer sweep no longer skips the one downstream repository it can least afford to lose
  (issue #617). `tools/consumer-sweep.sh` refused any repo with a dirty working tree, and that
  guard ran before the branch that sweeps a contended repo in a `git worktree`. A worktree sweep
  builds a separate directory from `origin/main` and never touches the contended checkout, and a
  repo is on that list precisely because someone else works in it, so a dirty checkout is its
  normal state. The sweep's footer prints identically either way, so covering four repos of five
  read exactly like a complete run.

- Release notes are extracted by one script that refuses to emit a truncated file (issue #619).
  The extraction was an inline `awk` range, and an awk range tests its end pattern against the
  record that opened it, so `/^## \[/` closed the range on the section heading and the command
  emitted the correct release title with the whole body missing. `gh release create --notes-file`
  accepts that without complaint, by which point the tag exists and the deploy has fired.
  `tools/release-notes.sh` is now the only implementation, both `docs/RELEASING.md` and the
  release skill call it, and it fails rather than hand fewer than five lines to a step that
  cannot be undone.

### Changed

- `async-test-lib` moves from 1.11.2 to 1.12.0 (#623). Test scope only; nothing ships to
  consumers from it.

## [1.3.3] - 2026-09-10

### Upgrading

One build outcome changes under you, and it changes in the safe direction. A compilation
that was shown only part of a module's sources now writes nothing at all, warns, and names
the sources it never read. The build that hits this most often is an ordinary incremental
Gradle `compileJava` after touching one annotated file: before this release that round
rewrote the module's guardrails from the one element it could see, deleting rule files for
every element it was not shown. If your workflow relied on an incremental compile to
regenerate guardrails, it no longer does; run a full compile (`clean compileJava`, or
`gradle --rerun-tasks`) when you want the files refreshed. Nothing is deleted either way.

### Added

- Four platforms from a sweep of the AI tool landscape on 2026-09-08, taking the totals to 41
  platforms, 50 config files and 17 scoped-rule directories: **Antigravity** workspace rules
  (`.agents/rules/`, which was half-supported before this, since `.antigravityignore` was
  already generated), **JetBrains AI Assistant** project rules (`.aiassistant/rules/`, a
  separate product from the already-supported Junie), **Augment Code** workspace rules
  (`.augment/rules/`) and **goose** (`.goosehints`). All three granular directories are
  front-matter-free, each for a reason read from the vendor's own docs: Antigravity and
  JetBrains set a rule's activation mode outside the file, and Augment defaults a
  front-matter-free rule to `always_apply`, which is the safe mode for a guardrail because its
  alternative leaves loading to the model. `PlatformSweep202609EndToEndTest` also pins
  Antigravity's documented 12,000-character-per-rule cap, the one output constraint nothing
  else in the codebase has had to respect.

- `examples/basic` now opts into `.gemini/rules`, which it never had. Gemini's granular output
  shipped in #320 and no example ever covered it, so for four releases it had no committed
  fixture, no byte-for-byte drift gate, and no coverage of the dual-opt-in path where
  `GEMINI.md` collapses to a scoped-rules index. Adding it moved that file from 274 lines to
  93, with the safety buckets inline and 32 pointers into the scoped files, which is what
  invariant 6 has always specified and nothing was checking. `ExampleOptInCoverageTest` now
  holds the example to every opt-in key, with `root_index` and `locks_report` exempted by name
  and reason.

- Grok Build scoped rules: opting in `.grok/rules/` writes one Markdown rule file per annotated
  element there, bringing the count to 38 platforms and 14 scoped-rule directories. Grok reads
  `AGENTS.md` natively and `.claude/rules/` for compatibility, so a project already opted into
  either was reaching Grok before this; the new directory is for projects that keep Grok's rules
  separate from another tool's. Three properties of Grok's discovery, taken from its own user
  guide rather than from third-party guides, shape the output: it reads only `*.md`, it parses no
  YAML front matter (so none is written, where Cursor and Windsurf get a `globs:` block), and it
  loads every file in the directory on every session rather than on demand by glob. That last one
  is a cost to weigh before opting in on a large codebase. Grok has no VibeTags aggregate of its
  own, so opting in never collapses another platform's file to a scoped-rules index.

### Fixed

- `examples/basic/reset-ai-files.sh` now clears `.kiro/steering`, which it had left behind since
  v0.9.7. The script exists so a following clean compile proves the processor regenerates
  everything, and it worked from two hand-maintained copies of a `ServiceRegistry` subset. A rule
  file for a class whose annotation had since been removed survived the reset, the next compile
  did not rewrite it, and the stale file read as current output, so the check proved less than it
  appeared to. `ExampleResetScriptCoverageTest` now derives both lists from the registry, in both
  directions: every path the example opts into must be cleared, and every path the script names
  must still be written by some service. It reported `.kiro/steering` before the fix.

- A compilation shown only some of a module's sources no longer rewrites that module's guardrails
  from what it happened to see. Reported from a Gradle single-module build: touching one annotated
  file and running an ordinary incremental `compileJava` deleted 22 checked-in rule files and cut
  27 lines out of `CLAUDE.md`, including a whole `<security_elements>` block, with exit code 0 and
  nothing on the console. Gradle picks the files to recompile from the annotations it can see in
  class files, and every VibeTags annotation is `SOURCE`-retention, so an edit to one file
  recompiles that file alone; the processor was then handed one element where the last build had
  twelve, and every element it was not shown read as an element whose annotation had been deleted.
  `PartialRoundDetector` now refuses such a round: nothing is written, nothing is swept, no
  fingerprint is recorded, and a `WARNING` names the sources the round never read and how to get a
  full compile. The refusal needs two independent facts, so that neither of its own failure modes
  can happen — a sidecar for this source tree naming an element the round did not produce, *and* an
  uncompiled `.java` file under a source root the round did compile from that names the annotation
  package. An annotation genuinely removed from a source the round *did* compile still loses its
  rule file, and a source permanently excluded from compilation never blocks a write.
- The orphan sweep no longer reports files it did not touch. A hand-written `booking-flow.md` in
  `.claude/rules/` was named in `removed=` while sitting intact on disk, which inflated the
  destructive-sweep count and sent the reader hunting for a deletion that never happened. A file
  with no VibeTags markers is neither modified nor listed.

### Changed

- `vibetags.log` records the jar the running processor was loaded from alongside its version
  (`processor.origin version=… origin=…`). A build reported a banner naming a release two versions
  older than the only one its dependency block resolved, which reads as a hardcoded fallback
  constant; there is none, so the answer is always "an older jar was on the processor path" and
  the path itself says which one.

## [1.3.2] - 2026-09-07

### Added

- `examples/kotlin` exercises the transitive-manifest fallbacks a kapt build needs:
  `-Avibetags.manifest.dir` reads a manifest copied from what `examples/multimodule/core`
  publishes, `-Avibetags.manifest.max=1` caps the inherited advisory rules, and CI asserts the
  origin coordinate, the surviving safety rule and the dropped advisory rule in the regenerated
  files. `manifest.packages` stays documented only; it needs a dependency JAR on the classpath
  that no example carries. (#534)

### Fixed

- A round that cannot read a sidecar now says so, instead of writing an aggregate without that
  module in silence (issue #592). A sidecar written by a newer VibeTags than the one compiling
  (a mixed-version reactor) or held open by a parallel build is skipped and never deleted, which is
  right - but the skip was announced only at DEBUG, so the module simply disappeared from the
  generated files and turned up as an unexplained diff. The compiler now warns, names the files,
  and states that nothing was deleted and that a build with one version throughout brings the
  regions back. This is the same disappearance issue #590 reached through an older format; the
  newer-format direction cannot be prevented from here, because the round that drops the regions
  belongs to the older processor.
- A sidecar written before the `# end` trailer existed is read again instead of being skipped as
  unreadable (issue #590). The trailer was appended without a format-version bump so that older
  processors would keep reading newer files; the reverse direction was documented as "skipped until
  its module recompiles", but a skipped sibling drops out of `readAll`, the round then sees one
  region and merges as single-module, and every other module's region disappears from the aggregate
  and from the granular role files. A project that commits its `.vibetags-mod-*` files therefore
  lost whole modules from its generated output on the first build after upgrading, silently, and
  nothing repaired them until each module happened to recompile. Measured on a consumer that
  commits them: CLAUDE.md lost 30 lines, GEMINI.md 35, and a role file was emptied. The format
  version now carries the promise instead - version 3 writes a trailer and is held to it, version 2
  is the pre-trailer shape and is read in full without one - so a missing trailer is evidence of a
  torn write only for a version that always writes one, and issue #553's protection is intact for
  every file this processor writes. `ModuleSidecarResilienceTest` pins both directions.

- Two modules whose granular stems differ only in capitalisation (`com.example.Payment` in one,
  package `com.example.payment` in another) share one rule file on Windows and macOS, and its heading
  and description came from whichever module compiled last, so check mode's verdict depended on
  build order. Each sidecar contribution now carries its heading name and description under a key
  of its own (`~granname~<stem>`, ignored by older siblings), and the cross-module merge joins them
  the way the single-module fold already did. `MultiModuleCaseCollisionTest` pins it (issue #579).
- The build fingerprint now folds in each annotated element's kind. A class that became an
  interface (or a record, or an enum) with nothing else moving kept the same path, lines and
  attributes, so the short-circuit skipped regeneration and `.vibetags-locks` went on reporting
  `"kind":"CLASS"` while check mode failed on the same tree. `FingerprintShortCircuitTest` pins it.
- A granular rule file that had no YAML header (a role file written by hand before the build) got
  the generated block appended without the `globs:` / `paths:` / `applyTo:` header the editor reads
  to decide when the rule loads, so the rule never applied. The rendered header now opens such a
  file, with the hand content below it. `WriteFileFrontMatterTest` pins it.
- A marker file the round found already current was never recorded in `.vibetags-cache`, so on a
  fresh clone the short-circuit could not see a later hand edit inside its generated block and left
  it there while check mode failed on the same tree. `WriteCacheProcessorIntegrationTest` pins it.
- A no-op rebuild of a reactor now short-circuits in every module (issue #556). `.vibetags-cache`
  carried one `# fingerprint` and one `# context` header for the whole root, so each module's flush
  overwrote its sibling's, and a module's sidecar was rewritten on every full round even when its
  bytes were unchanged, which moved the stamp every other module had recorded. The cache is now
  format 3 with the fingerprint, context, and sidecar stamp recorded under a `# module: <id>` line
  per module alongside a root-wide sidecar stamp (catching both sibling sidecar additions before a
  module catches up, and external sidecar deletions), and an unchanged sidecar is not rewritten.
  `MultiModuleShortCircuitTest` and `MultiModuleCaseCollidingStemTest` pin it.
- `-Avibetags.baseline.update=true` combined with `-Avibetags.enforce=<one family>` replaced the
  module's whole block in `.vibetags-baseline`, so the families it was not asked about lost their
  approvals and the next `-Avibetags.enforce=all` build read a broken contract as newly annotated
  and passed. The update now rewrites only the families named. `EnforcingModeEndToEndTest` pins it.
- Cross-module mirroring (`.vibetags-mirror`) deleted a sibling's files in two shapes. A module
  whose id begins another's (`core` beside `core-api`) cleaned up under `mirrored-core-`, which is
  how `mirrored-core-api-…` begins, so every build of `core` alone removed `core-api`'s mirrored
  rules and check mode failed on the tree. And the test source set of a module shared the main
  round's namespace, so each round removed what the other had mirrored. The cleanup now leaves
  alone the prefix of any sibling module directory whose id extends this module's, and a
  non-primary source set mirrors under `mirrored-<id>__<sourceSet>-`. `MirrorEndToEndTest` pins
  both.

### Upgrading

- **`.vibetags-mod-*` sidecars are rewritten to format 3 on the first build.** Most projects
  gitignore them and will not notice. A project that commits them - which is a reasonable thing to
  do, and `async-test-lib` does it deliberately - gets one commit's worth of churn: the version
  header, the `# end` trailer, and the per-stem granular heading keys. Measured on that consumer:
  +7, +4 and +24 lines across its three sidecars, and nothing else in the tree changed.
- **If you commit your sidecars and are on 1.3.1, upgrade rather than stay.** On 1.3.1 the first
  build after upgrading from 1.3.0 read those committed sidecars as unreadable and silently wrote
  an aggregate missing every module that had not yet recompiled (issue #590). This release reads
  them, so the first build produces the complete aggregate again.
- `.vibetags-cache` is now format 3. A processor older than this release discards a format-3 cache
  wholesale and rebuilds it (one full round, no wrong output); this release adopts a format-2
  cache's whole-root headers for the first module that compiles, so upgrading costs no extra round
  for a single-module project and one for each further module of a reactor.
- A module whose *test* sources carry VibeTags annotations and that mirrors into a sibling now
  writes those mirrors as `mirrored-<id>__test-…`. The files it previously wrote under
  `mirrored-<id>-…` from the test round are removed by the main round's cleanup on the next build,
  as they were before; nothing else changes on disk.

## [1.3.1] - 2026-09-04

### Upgrading

Two things change under you on the first build after this upgrade. Neither is a code change
you have to make; both are one regeneration you have to commit.

1. **Guardrail files gain reason text and reflow.** A string member of an annotation that
   spanned lines in the source used to render broken across lines, and on some platforms
   its reason line did not render at all. Both are fixed, so regenerated guardrail files
   differ from what is committed. Measured on the consumer sweep for this release: 3 files
   in one consumer, 12 in another, 0 in a third. If your CI diffs regenerated guardrails -
   and at least one consumer does - it fails until you rebuild and commit the result.

2. **A locked or contracted constructor needs its baseline re-recorded.** Constructors are
   now keyed under `<init>` in `.vibetags-baseline`, because a constructor and a method named
   like its class rendered to one identical element path and collapsed into a single entry
   - the baseline recorded whichever came second and the other was never checked. Run one
   build with `-Avibetags.baseline.update=true` and commit the result. Until you do, that
   constructor is reported as an approved entry with no matching element.

The rendered element path is deliberately unchanged - it is byte-identical to javac's
`toString()` because `action/locked-files` matches it against a PR diff.

### Changed

- **CI stopped building every branch twice and queueing behind itself.** Wall-clock per run
  went from 6.5-10.7 minutes to 25-38 while every job kept its speed: on run 33791512492,
  `JVM-Language Corpus` waited 24.6 minutes to run for 4.0. Two causes. `build.yml` fired on
  both `push` to the branch prefixes and `pull_request`, so a branch with an open PR ran the
  whole matrix twice - identically, except `Locked Files Guard`, which skips on a push
  because it needs a PR base to diff against; the push trigger is now `main` and `master`
  only, and the deliberately unfiltered `pull_request` trigger is what tests a branch. And
  nine workflows had no `concurrency` group, so a second push queued a full copy behind the
  run it superseded and both finished; they all have one now, cancelling in progress
  everywhere except `main` and `master`. `publish.yml` is excluded on purpose - cancelling a
  release mid-flight is worse than queueing behind it.

  The cost, stated plainly: a branch pushed with no PR open now runs nothing. `docs/WORKFLOW.md`
  said "PRs to `main`/`master`", which the unfiltered trigger never matched, and now describes
  what the file actually does. (#573)

### Added

- **CI runs the companion CLI against a real example.** `doctor --dir examples/groovy` must exit 1
  and name `InventoryService.groovy` and `field 'contactEmail'` — the groovyc field drop that
  `examples/groovy/` gates in its generated files was reported only by `doctor`, and `doctor`'s
  side of it was exercised by the CLI's own unit tests alone, never against a checkout. An exit 0
  now fails the build. `init --list --dir examples/basic` runs beside it and must create nothing.
  Both run from the module's classpath, which is the shape jbang resolves for a consumer. (#533)

### Fixed

- **The PIT mutation score had no floor.** `mutation.yml` published a badge saying 86% and neither
  the workflow nor the pom set a threshold, so a change that dropped the score to 70 was green.
  The `mutation` profile now sets `<mutationThreshold>80</mutationThreshold>` and
  `<coverageThreshold>90</coverageThreshold>` — six points under the 86% mutation coverage
  (3427/3992 over 138 classes) and 96% line coverage measured by run 33372147965 on 2026-08-31.
  A floor rather than a ratchet, because PIT varies run to run and a gate that fails on noise is
  one people learn to rerun rather than read; `docs/WORKFLOW.md` states the same numbers and
  `MutationThresholdTest` fails if the two disagree or either disappears. (#558)
- **A sibling's edit inside one filesystem tick was skipped by the reactor short-circuit.** The
  sidecar stamp that gates the fingerprint short-circuit folded mtimes only, and timestamp
  granularity is 1 s on HFS+ and 2 s on FAT while a reactor writes several sidecars a second. Two
  saves inside one tick left the stamp unchanged, so the compiling module short-circuited past the
  merge and shipped the previous content until something else moved a timestamp. The stamp now
  folds each sidecar's name, mtime, size and content. (part of #556,
  `MultiModuleAggregationTest.computeSidecarStamp_changesWhenContentChangesUnderAnUnchangedMtime`)
- **A module could vanish from the merged guardrails with no trace in the log.**
  `ModuleSidecar.readAll` deleted a version-1, headerless or corrupt sidecar and skipped a
  future-version one without a single event: the class held no logger, so the only symptom was a
  section missing from a generated file. Every drop now logs its reason — `sidecar.prune reason=…`
  when the file is deleted (`stale-format`, `malformed`, `module-gone`, `invalid-module-path`,
  `superseded`) and `sidecar.skip reason=…` when it is kept and only ignored this build
  (`future-version`, `unreadable`, and every reason under check mode, which deletes nothing).
  `stale-format` and `malformed` are separated by reading the file's own version header, because
  "written by an older processor" and "corrupt" are different facts about somebody's build.
  The logger is resolved from the round rather than passed in: the caller that prunes is
  `AIGuardrailProcessor.generateFiles()`, which is `@AILocked` because its step order is
  load-bearing, and threading a parameter through it would have edited locked code to add a
  diagnostic. `VibeTagsLogger.currentFor(root)` looks up the logger the round already
  configured, never creates one, and answers null for a root nobody configured or one whose
  level is OFF, so a caller outside a build stays silent.
  (#555, `ModuleSidecarLogContractTest`, `VibeTagsLoggerUnitTest`)
- **A locked constructor could change and the enforcing gate passed.** javac renders a constructor
  under its class's simple name, so `public Foo(String)` and a method `public void Foo(String)` on
  the same class produce one identical element path. `EnforcementBaseline` keyed on that path
  alone, so the two collapsed into one entry: the baseline recorded whichever came second, the
  other was never checked, and `CLAUDE.md` listed the path twice. Constructors are now keyed under
  `<init>` in the baseline. The rendered path is unchanged — it is deliberately byte-identical to
  javac's `toString()` because `action/locked-files` matches it against a PR diff.
  **Upgrade note:** a project with a locked or contracted constructor should run one build with
  `-Avibetags.baseline.update=true` and commit the result; until it does, that constructor is
  reported as an approved entry with no matching element. (#552,
  `EnforcingModeEndToEndTest.failsTheBuildWhenTheGuardedConstructorChanges`)
- **A truncated module sidecar loaded as a valid one.** `Base64.getDecoder()` accepts cut-off
  input and the `.vibetags-mod-*` format carried no length or checksum, so a sidecar missing its
  last seven bytes still loaded, with the body truncated mid-text — and that half-sentence was
  rendered into every sibling module's aggregate. `save()` now writes a final `# end` line and
  `load()` treats a sidecar without it as unreadable: skipped, never deleted, the same as a file
  that could not be opened. Appended rather than version-bumped, because a bump discards every
  sibling's contribution on the first mixed-version build, and a processor that predates the
  trailer skips the unrecognised `#` line and reads the file exactly as before.
  **Upgrade note:** a sidecar written by an older processor has no trailer, so the first build
  after upgrading skips those siblings' regions until each module recompiles; a full build
  regenerates all of them. (#553, `ModuleSidecarResilienceTest`)
- **The `vibetags-cli` jar looked runnable and was not.** It declares a `Main-Class` but carries
  no dependencies and no `Class-Path`, so `java -jar vibetags-cli-1.3.0.jar doctor` fails with
  `NoClassDefFoundError: se/deversity/vibetags/processor/internal/ServiceRegistry`. Every
  documented invocation goes through jbang, which resolves the dependencies, so the jar only
  misled someone who downloaded it directly. README.md and USAGE.md now say the jar is not
  standalone and that jbang — or any launcher that resolves the Maven coordinate — is the
  supported way to run it. No shaded artifact is published. (#557)
- **The documented `locked-files` action ref was `@main`.** `USAGE.md` and
  `action/locked-files/README.md` are snippets a consumer copies verbatim into a workflow, in a
  repository that SHA-pins every action it consumes itself, so the one action VibeTags publishes
  was the only unpinned thing in the file. Both now pin `@v1.3.0`, `tools/set-version.sh` rewrites
  the ref on every release, and `ReleaseScriptCoverageTest` fails if either snippet drifts back to
  a floating ref — which the version-coverage test alone could not catch, since `@main` states no
  version at all. (#559)
- **A parallel reactor recording enforcement baselines lost a module's approvals, or failed the
  build.** `mvn -T` with two enforcing modules under `-Avibetags.baseline.update=true` had both
  merge into the snapshot they loaded before either wrote, so the second rename erased the first
  module's lines and that module's next enforcing build reported every guarded element as
  unrecorded. The same builds shared one fixed temp file name per root, which let the second writer
  truncate the first's bytes: one rename moved the wrong content into place and the other failed
  with `NoSuchFileException`, surfacing as a compile error on a build that changed nothing.
  `EnforcementBaseline.update` now re-reads and merges under an exclusive lock on
  `.vibetags-baseline.lock` (empty, gitignored), and the baseline, the write cache and the module
  sidecars each rename a temp file created unique per writer, through the sidecar's existing
  retry-move. (#554, `EnforcementBaselineTest.updateMergesWhatIsOnDiskNowRatherThanWhatWasLoaded`,
  `EnforcementBaselineAsyncTest`)
- **`vibetags doctor` and `vibetags init` silently ignored arguments they did not understand.**
  `doctor /other/project` reported on the current directory, `init --platforms claude --bogus`
  went ahead without the flag, and `--dir` pointing at a missing directory surfaced as a symlink
  warning. All three now exit 2 with the argument named. The CLI also writes UTF-8 to the
  console regardless of the platform charset, so the em-dashes in doctor output no longer reach
  a piped Windows log as a single Cp1252 byte. (`MainTest`)
- **The locked-files GitHub Action passed when it found no `.vibetags-locks` report.** A wrong
  `working-directory`, or a project that never opted in, produced a warning and a green check
  that guarded nothing. The job now fails unless `warn-only` is set. (`MissingReportTest`)
- **`tools/set-version.sh` still blanket-replaced the version in twelve files.** The
  third-party-pin fix reached `<revision>` and the Gradle coordinates but not the README, the
  example POMs or the usage skill, so any dependency pinned at the same version as VibeTags
  would have been bumped with it. Every replacement is now anchored to a `vibetags` token.
  (`ReleaseScriptCoverageTest.thirdPartyPinsEqualToTheReleaseVersionAreLeftAlone`)
- **`docs/PLATFORMS.md` claimed to list every generated file but omitted six.** The three ignore
  files, both Codex files and the root index are in the table now, and
  `ProjectFactsConsistencyTest` fails whenever `ServiceRegistry` declares a path the table does
  not name.
- **An illegal character in a path option failed the whole compilation.** `-Avibetags.root`,
  `-Avibetags.log.path` and `-Avibetags.manifest.dir` went through `Paths.get` in `init()`, which
  nothing guards; a colon on Windows or a NUL byte anywhere threw InvalidPathException and javac
  reported an uncaught processor exception. Each now warns, naming the option, and falls back to
  its default. (`PathOptionRobustnessTest`, `PathOptionUnitTest`)
- **Boolean options recognised one literal each and were silently the default otherwise.**
  `-Avibetags.check=yes` generated instead of checking, a bare `-Avibetags.check` was ignored, and
  `-Avibetags.cache=No` still wrote the cache. All three now read the same way: a bare key is
  true, `true`/`false` in any case, anything else warns and keeps the default. (`BooleanOptionTest`)
- **Two elements planning the same granular stem lost one guardrail.** The nested
  `com.example.Foo.Bar` and the top-level `com.example.Foo_Bar` both become
  `com-example-Foo-Bar`; the plan was keyed by stem, so the second overwrote the first before the
  case fold of #510 could see it. Equal stems now fold into one merged file the same way.
  (`UnderscoreDotStemCollisionTest`)
- **A sibling sidecar naming a module path this filesystem cannot represent failed every
  module.** `root.resolve` threw InvalidPathException from `readAll`, `staleGranularStems` and
  `anyStale`. Such a module cannot exist here, so its sidecar is stale and is pruned or skipped
  like any other. (`ModuleSidecarResilienceTest`)

### Upgrade note

A guardrail on an enum constant now has the enclosing enum in its element path
(`com.example.Status.ACTIVE`, where every release so far wrote the bare `ACTIVE`). The path is
the key in `.vibetags-baseline` and `.vibetags-locks`, so a consumer with an annotated enum
constant sees the old key reported as approved-but-absent on the first enforcing build after
upgrading. Run one build with `-Avibetags.baseline.update=true`, commit the rewritten files,
and the keys are current again. Consumers without annotated enum constants see no drift.

### Fixed

- **A corrupt `.vibetags-baseline` switched enforcement off with a warning.** `EnforcementBaseline`
  read a file it could not decode as an empty one, so `-Avibetags.enforce` saw "nothing recorded
  for this module", printed the advisory warning and passed. One byte that is not UTF-8 (a Cp1252
  save from a Windows editor) was enough. The reader now throws, and the enforcer reports a compile
  error that names the file and the way out; `EnforcementBaselineTest` and
  `EnforcingModeEndToEndTest` pin both halves.
- **Guardrails on two enum constants of the same name were one element.**
  `ElementNaming.elementPath` prepended the enclosing type only for fields, methods and
  constructors; an enum constant (and a record component) fell through to `Element.toString()`,
  which is the bare name. `@AILocked ACTIVE` in `Status` and in `Mode` therefore rendered one
  `<file path="ACTIVE">` and the second guardrail was dropped from every platform file, and the
  two enforcement keys collided. Escalated from the 2026-08-16 hunt (#418) because the fix
  changes persisted keys; landed now with the upgrade note above.
  `ElementNamingFormatParityTest` now walks enum constants and record components too.
- **A pre-marker file lost its hand-authored text on upgrade.** The legacy branch of
  `GuardrailFileWriter` (header present, no markers) rewrote the whole file from the rendered
  content and never called the helper that exists to keep the human prefix. The upgrade now
  keeps the text around the legacy block, as the malformed-marker repair always did.
- **The YAML front-matter fence was the first `---` anywhere, not one owning its line.** A hand
  file that opened with a horizontal rule lost everything up to its next rule as if it were a
  header, and a `---` inside a value (`description: Team rules --- keep short`) split the header
  mid-value and spilled its tail into the body. Both fences must now own their line and the
  block must read as YAML.
- **A hand prefix made only of headings and bullets was discarded as boilerplate.** The
  legacy-block stripper dropped any prefix whose lines all began with `#`, `*`, `-` or `<!--`.
  The one shape VibeTags ever wrote above its header was a single title line glued to it; only
  that is boilerplate now.

### Added

- **The review platforms' annotation subsets are declared and gated.** Sweep, Mentat and Plandex
  carry 16, 9 and 3 of the 44 annotations, a set that had grown by accretion with nothing saying
  which. `docs/PLATFORMS.md` now lists each platform's set, and `ReviewPlatformSubsetClaimTest`
  derives the sets from the formatters and holds the doc lines to them in both directions. No
  generated file changes. Closes #547.

### Changed

- **One JSON string escaper instead of three.** `Json.quote` (the transitive manifest) and the
  `.vibetags-locks` report now escape through `Escape.json`, the same code every JSON platform
  file uses. The one observable difference is in the JSON platform files: a backspace or form
  feed in an annotation value is now written as the RFC 8259 short escape rather than the
  six-character `u` form the manifest already used; both decode identically, and `JsonTest`
  round-trips both through the manifest parser. Closes #548.
- **String members of an annotation read as one line on every platform.** A `reason` written as
  a Java text block used to end a Markdown bullet at its first line break and leave the rest as a
  bare paragraph under it (Cursor, Windsurf, Copilot, Gemini, Qwen, Zed, llms.txt, Aider, Open
  Interpreter); the XML block in `CLAUDE.md` carried the raw newline. The collector now hands out
  annotations whose string members have each line break and the indentation after it collapsed to
  one space, so all 37 platforms, the granular files and the fingerprint agree. A value written on
  one line is unchanged byte for byte, so no committed file moves unless it carried a line break.
  Closes #549.

## [1.3.0] - 2026-08-31

A minor rather than a patch because `vibetags doctor` gains a capability (the Groovy
field-guardrail check) — the same reasoning as 1.1.0. The processor's rendering changes only
for granular rule filenames that differ solely in capitalisation, which no example or surveyed
consumer has.

### Upgrade note

The pre-release consumer sweep found guardrail drift in four of five downstream repositories,
and all of it is the 1.2.5–1.2.7 rendering fixes arriving late: a consumer pinned at 1.2.4 or
older that upgrades straight to 1.3.0 will see its per-element rule files under
`.claude/rules/`, `.gemini/rules/` and friends gain the annotations' `reason()` as a
`- **Reason**:` line (#508, #511). That is the fix landing, not breakage — regenerate and
commit the files with the version bump. A consumer already on 1.2.5+ sees no drift unless it
has case-colliding rule filenames (see Fixed below).

### Fixed

- **Case-colliding granular stems from different reactor modules still lost a file on
  case-insensitive filesystems** ([#525](https://github.com/PIsberg/vibetags/issues/525)). The
  #510 fold lives in the writer's plan, which sees one compilation, so a package in module A and
  a class in module B whose stems differ only in capitalisation never met: the sidecar merge
  keyed contributions by exact stem, each module wrote its own element alone, and on Windows or
  macOS whichever module compiled last replaced the shared physical file. `mergeGranular` now
  folds stems case-insensitively into one shared contribution — every colliding stem's file
  carries every element, with identical contributions inside a fold group kept once, because a
  module whose own plan already folded the collision records the same contribution under each of
  its colliding stems. A cold first pass converges one compile later, exactly as the #365 role
  merge does, and the new end-to-end test pins both the merged result and that convergence.
  Verified failing-first: red against the previous merge with the later module's write replacing
  the earlier module's guardrails, green with the fold.

- **A case-insensitive filesystem lost one element's guardrails when two rule filenames differed
  only in capitalisation** ([#510](https://github.com/PIsberg/vibetags/issues/510)). The package
  `com.example.payment` and the class `com.example.Payment` plan `com-example-payment` and
  `com-example-Payment`; on Windows and macOS those are one file, the second write landed on the
  first, and the scoped-rules index went on pointing both elements at a file that said nothing
  about one of them. On Linux both files survived, so the same sources committed different rules
  directories depending on who compiled them.

  Of the three layouts the issue weighed, the fix takes the one that cannot break the index
  invariant: colliding stems are planned as one merged rule file written byte-identically under
  each name, re-rendered in qualified mode like a role file so each stanza names its element. No
  stem changes, so `RoleConfig.granularStemFor` stays the single source of truth; on a
  case-insensitive filesystem the later writes match the first byte for byte and skip. The same
  answer role-name collisions and the multi-module merge already give: a file several producers
  write is merged, never replaced. Plans without collisions — every ordinary build — render byte
  for byte what they rendered before.

  The old warning is now a NOTE, reworded to what is still true: no guardrail is lost, but a
  case-insensitive filesystem holds one file where a case-sensitive one holds several, so the
  committed layout depends on who compiled it until the elements are renamed or routed into one
  role. Verified failing-first: the new per-surviving-file assertion (both elements' guardrails
  in every colliding file, on any runner) is red against the previous code with exactly the
  measured loss, green now. Case collisions *across modules* are a remaining gap, filed
  separately.

- **A suite run deposited gitignored processor state into `vibetags/` that failed the next run**
  ([#521](https://github.com/PIsberg/vibetags/issues/521)). Four test classes ran the processor
  without `vibetags.root`, so it worked at the JVM working directory — the real module dir —
  and left `.vibetags-mod-*` sidecars, `.vibetags-cache` and `vibetags.log` behind. All of them
  are gitignored, so `git status` read as clean while the next run's tests read them back:

  - a stale sidecar carrying a foreign module id (a PIT-mutated run writes one with an empty id)
    activates the multi-module merge, and the departed run's sections appear in a build with no
    annotations at all — failing the `no annotations → no section` tests in
    `AIContractProcessorTest`, `AIPrivacyProcessorTest` and `AITestDrivenProcessorTest`;
  - a leftover `.vibetags-cache` fed `WriteCacheFileFormatTest`'s parentless-path test, which
    asserted the developer's working directory held zero cache entries.

  The symptom was a suite that is green exactly once per clean checkout and red forever after,
  which reads as deterministic breakage — it cost a wrong JDK-26 diagnosis before the ignored
  files were noticed. CI never sees a second run, so nothing upstream ever caught it.

  Fixed by giving every processor-running test a per-test `vibetags.root` temp directory
  (which also stops the deposits), and by making the parentless-path cache test assert what the
  fallback guarantees (no throw) rather than what the real directory holds. A new
  `ModuleDirHygiene` extension on the four classes fails any test that deposits
  `.vibetags-*`/`vibetags.log` into the module dir again; broken deliberately, it names the
  deposited files. Verified with the reconstructed debris (red on the old tests, green now) and
  with two back-to-back suite runs from a clean tree: run 1 deposits nothing, run 2 is green.

### Changed

- **The kapt "options not recognized" warning is now attributed and documented, not an open
  question** ([#493](https://github.com/PIsberg/vibetags/issues/493)). An `-i` treatment run of
  the corpus member pinned it: `:kaptKotlin` emits it two lines after the processor's own
  "Root resolved" note from the very option being reported, and it names
  `kapt.kotlin.generated` — kapt's own option — in the same message, so it is kapt failing to
  register any processor's `@SupportedOptions` with its embedded javac, and nothing VibeTags
  declares can silence it. The version hypothesis is dead: `examples/kotlin` is silent with its
  Kotlin/kapt swapped to the corpus member's 2.3.10 as well as at its committed 2.4.10, so
  whether the message surfaces is a property of the consumer's Gradle/kapt logging
  configuration. USAGE.md's kapt section now tells consumers it is harmless and whose it is;
  the corpus allow-list entry is reclassified from unattributed to attributed.

### Added

- **`HARNESS.md` — an Agent Harness entry point at the repository root**, following the
  [agentharnesses.io](https://agentharnesses.io) specification: required `name`/`description`
  frontmatter, a one-paragraph role summary, and a directory index that routes an agent to the
  file that owns each area (`CLAUDE.md`, `docs/README.md`, the per-directory READMEs). Routing
  only, deliberately: it repeats no fact another file owns, so the pinned counts and invariants
  keep their single source and the harness cannot drift into a second CLAUDE.md.

- **`vibetags doctor` names the field-level guardrails groovyc silently drops**
  ([#494](https://github.com/PIsberg/vibetags/issues/494)). groovyc's Java stubs carry no
  fields, so a field-targeted annotation — `@AIPrivacy` on a PII field being the one that
  stings — generates nothing while the build stays green, and the processor cannot warn because
  the annotation never reaches it. Of the issue's three options, the build-side note was
  rejected by its own analysis (a diagnostic on every Groovy build cuts against the
  non-interference promise the corpus protects); doctor is the tool that can still read the
  `.groovy` source, so it now scans developer-authored Groovy files (build output excluded) and
  reports each dropped guardrail as a finding with file, line, annotation and the move that
  fixes it. Only annotations that exist in `GuardrailAnnotations.ALL` *and* target
  `ElementType.FIELD` count, and only on declarations without a parameter list, so class- and
  method-level guardrails — the levels that survive the stubs — never trip it. Written
  failing-first; the corpus pin on the two missing Groovy markers is untouched.

- **Five test surfaces over code the mutation report showed was unverified.** A full PIT run on
  `main` (3,998 mutants, 83.84% killed, 153 with no coverage) exposed clusters where the code is
  correct today but nothing would notice if it stopped being. None of these changes shipped
  output; measured on a scoped re-run, they kill 85 more mutants (142 surviving across the five
  classes before, 57 after):

  - `ModernJavaRulesEveryRuleFiresTest` — the eight modern-Java detectors had positive tests for
    none of their warnings; all 23 of the class's surviving mutants die, including the one that
    unregistered the entire rule set (`all()` returning an empty list was green).
  - `LlmsSectionHeaderVariantsTest` — all 42 unpinned `full ? long : short` section-header
    ternaries in the `llms.txt`/`llms-full.txt` renderer could be flipped silently, because
    existing assertions used `contains("## Heading")`, a substring of both variants. 0 of the
    renderer's 135 mutants survive the scoped re-run.
  - `SectionCatalogContractTest` — 7 of the catalog's 9 mutants survived: an override could stop
    applying, a headerless section could return `""`, and `header()`/`isHeaderless()` could
    disagree.
  - `AIContextFormatterInlineTest` — the `focus`+`avoids` both-set joins (the inline `. `
    separator and the Codex prose sentence break) had never been exercised together; 6 surviving
    mutants down to 1, an equivalent boundary mutant.
  - `GuardrailFileWriterEdgeCaseTest` gains the case `hasLegacyHeaderLine`'s javadoc warns about
    — a header quoted in hand-written prose must not turn the file legacy, because the legacy
    path keeps only the generated block — plus `fileBytesEqual`'s defensive length answers.

  The interesting failure along the way: the first scoped PIT run killed almost nothing in the
  llms renderer, because the test rendered into `static final` fields. PIT attributes line
  coverage to the test that physically executes the line, so class-load handed all 44 sections'
  coverage to one arbitrary test. Rendering per test method took the renderer from 41 surviving
  to 0.

  Measured by a dispatched `mutation.yml` run on this branch: 3,992 mutants, 3,427 killed =
  **86%**, test strength 89%. The README badge moves from 80% — a number measured on the
  1.1.0-era codebase, which `main` had already outgrown to 83.84% — to 86%.

- **`ArchiveIndexCompletenessTest` — the archive READMEs' tables against the directories they
  describe** ([#504](https://github.com/PIsberg/vibetags/issues/504)). A row linking a missing
  file already failed `DocumentationLinksTest`, but the other direction was open: a document
  moved into `docs/archive/` is reachable through the Design History links and so passes
  `DocsIndexCompletenessTest` while missing from the table that records when it was retired and
  what superseded it — the staleness signal the archive exists to give. The new gate asserts set
  equality for `docs/archive/` and, stem-matched because that table names files as code spans,
  both directions for `docs/diagrams/archive/`. Verified failing-first with a ghost document and
  a ghost diagram: each goes red naming the file, green on removal.

## [1.2.7] - 2026-08-29

### Fixed

- **`reason` reached the aggregate files and was discarded on the way to the per-element rule
  files** ([#506](https://github.com/PIsberg/vibetags/issues/506)). Nineteen annotations declare a
  `reason()`. Twelve of them had it dropped by `GranularRenderer`, so `.claude/rules/`,
  `.cursor/rules/`, `.github/instructions/` and every other scoped-rules directory carried the
  annotation's canned sentence and nothing else: `@AIPure`, `@AIPublicAPI`, `@AIStrictTypes`,
  `@AIStrictExceptions`, `@AIStrictClasspath`, `@AISchemaSafe`, `@AIPrototype`,
  `@AIParallelTests`, `@AIInternationalized`, `@AILegacyBridge`, `@AISandboxOnly` and `@AIIgnore`.

  Two `@AIPure` methods in different modules, written for entirely different reasons, produced
  byte-identical guidance. `reason` is optional on all but one of them, so nothing failed at
  compile time and the file was still written at roughly the right size; the only missing part was
  the one project-specific sentence the author wrote. The reporter measured 24 affected
  `@AIPublicAPI` uses in a single downstream project.

  The cause is dated: `reason` was added to the eleven marker annotations in 1.0.0-RC2 and wired into
  the platform formatters, which `MarkerReasonEndToEndTest` covers. The granular renderer is a
  separate 250-line method of hand-written buckets, and it was never wired. `@AIIgnore` had carried
  a `reason` since before that and was in the same position.

  A reason left unwritten still emits nothing, and `@AIIgnore`'s declared default is still not
  echoed back, matching what the aggregate formatters already do.

- **Editing only a `reason` did not regenerate anything.** Nine of those twelve did not feed their
  reason into `BuildFingerprint` either, having been recorded there as attribute-less markers. With
  the rendering fixed but the hash unchanged, the `.vibetags-cache` short-circuit matched, the
  generate phase was skipped, and the committed rule file kept quoting the previous sentence with
  no diagnostic anywhere. Fixing the renderer alone would have shipped a fix nobody could observe
  without deleting their cache first, so both halves land together.

  Both are now derived from `GuardrailAnnotations.ALL` and from the `reason()` member itself rather
  than hand-listed, so an annotation that gains a reason is covered on the day it lands:
  `GranularReasonRenderedTest`, `GranularReasonEndToEndTest`, and a new sweep in
  `BuildFingerprintMutationTest`.


- **A short-form annotation left a bold label with nothing after it in every per-element rule
  file** ([#507](https://github.com/PIsberg/vibetags/issues/507)). `GranularRenderer` builds its
  stanzas by string concatenation, so a member the author never set still wrote its label and its
  colon. A bare `@AIContext` put `- **Focus**:` and `- **Avoid**:` into the file with nothing after
  them, `@AIObservability` did the same with `- **Details**:`, and `@AIArchitecture` with
  `- **Layer**:`. Each line costs an agent a slice of its context window and returns no guardrail,
  and it reads as though the value went missing rather than as though nobody wrote one.
  `CommonFormatterHelper.bullet` had guarded the aggregate renderers against exactly that, on every
  platform, since the bare-annotation sweep; the granular renderer never grew an equivalent.

  The guard now sits at the one place every stanza line passes through, so it covers all 44
  annotations and the one added next, including the seven labels reachable only by passing an empty
  value explicitly. A stanza left with no lines is not recorded at all, so a class carrying only a
  bare `@AIContext` or `@AIArchitecture` gets no rule file, and no scoped-rules index entry either.
  That was already the stated outcome: `CoreRules` warns at compile time that a blank `@AIContext`
  will be ignored, and `ArchitectureRule` warns about a blank `belongsTo`.

- **A role named on two lines of `.vibetags-roles` lost half its globs**
  ([#511](https://github.com/PIsberg/vibetags/pull/511)). Routing had always treated a repeated
  name as one role, so every class either line matched landed in one rule file. `globsFor` answered
  with the first line alone, so that file declared only the first line's glob in its frontmatter and
  never loaded when an agent opened one of the second line's classes. The guardrails were in the
  file; the file was simply not read, which is the one thing a granular rule file exists to do.
  Appending a line rather than extending one is how a config grows, so this needed no typo to reach.

- **Two role names that resolve to one filename silently dropped one of them**
  ([#511](https://github.com/PIsberg/vibetags/pull/511)). `RoleConfig.sanitize` maps every character
  a filename cannot carry to a dash, so `api endpoints` and `api-endpoints` are two roles with one
  stem. The writer planned them one at a time into a map keyed by that stem, and the second replaced
  the first: every class of the losing role lost its rule file, while the scoped-rules index went on
  pointing those classes at the survivor, which does not mention them. They are now merged, with
  members concatenated in config order, globs unioned, and the heading naming every contributing
  role. That is the answer the multi-module case already gave: a file several producers write is
  merged, never replaced.

### Changed

- **The build now warns when two rule filenames differ only in capitalisation**
  ([#510](https://github.com/PIsberg/vibetags/issues/510)). A granular stem is the element's
  fully-qualified name with its dots turned into dashes, so the package `com.example.payment` and
  the class `com.example.Payment` produce `com-example-payment` and `com-example-Payment`. A
  case-sensitive filesystem holds two files and both guardrails survive. Windows and macOS, which
  are case-insensitive by default, hold one: measured on Windows, the rules directory held a single
  `com-example-payment.md` and the class's `@AILocked` appeared nowhere in the output tree, while
  the index still named both elements. The same sources therefore generated different output
  depending on which machine compiled them.

  No generated file changes. Merging the two, or renaming one, would rewrite output that is correct
  today on every case-sensitive filesystem, which is a decision about the generated layout rather
  than a defect to patch quietly; #510 carries it with the options and their costs. What the build
  can do without that decision is stop being silent, so it now names the colliding filenames and
  says what will happen.


### Upgrade note

- **Your committed rule files will move on this upgrade, and that is the fix landing.** The
  `reason` repair above means every per-element rule file gains the sentences its annotations
  always carried and never rendered, so regenerating after the bump produces a diff in
  `.claude/rules/`, `.cursor/rules/`, `.gemini/rules/` and every other scoped-rules directory.
  Two further shapes show up in it, both intended: a section that used to collapse several
  elements under one `- **Applies to**:` list splits into per-element subsections once their
  reasons differ, which is exactly the byte-identical-guidance defect being corrected; and a
  reason whose text contains a line break loses a trailing space, because rule-file lines are now
  right-trimmed so a `trailing-whitespace` hook cannot rewrite generated output on commit.

  Measured rather than predicted: building `codekarta` against 1.2.7 moved 12 committed rule files,
  22 insertions and 4 deletions, every one of them an added reason, a split section, or that
  trailing space. Nothing was lost. Review the diff and commit it.

## [1.2.6] - 2026-08-25

### Added

- **[docs/JVM-LANGUAGES.md](JVM-LANGUAGES.md): what Kotlin, Groovy and Scala actually get.** The
  support matrix in USAGE.md was three rows and a mechanism column, and one of the rows was wrong
  for several releases. This page gives each language a stated maturity, the levels it silently
  drops, the workaround, and the job that measures the claim on every pull request.

  It also records the things a matrix row cannot: that Groovy loses every field-level annotation
  including `@AIPrivacy`, with the stub evidence; that only two of eight surveyed Groovy projects
  can switch stub processing on at all; that a Gradle toolchain pinned below 21 fails with an error
  naming neither VibeTags nor the toolchain; and that Kotlin support rests entirely on kapt, which
  JetBrains keeps current but has no plans to extend, while KSP defines its own processor interface
  and cannot load a JSR 269 processor at all. A closing section states what is *not* known, so
  silence is not mistaken for evidence.

- **VibeTags is now tested against real Kotlin, Groovy and Scala, and the Groovy row of the
  support matrix turned out to be wrong.** The third-party corpus added in the previous release
  covers six Java libraries compiled by javac. That is the compiler JSR 269 belongs to, and it is
  also the only one the project had ever been measured on outside its own examples. Kotlin reaches
  the processor through kapt, Groovy only when joint compilation's `javaAnnotationProcessing` is
  switched on, and Scala not at all. USAGE.md had stated all three for several releases; none had
  been run against anybody else's code.

  Three more repositories are now built on every CI run — [`kotlin-obd-api`][k], [`nf-boost`][g]
  and [`splain`][s] — each twice, by its own Gradle wrapper, the only difference between the runs
  being a Gradle init script. An init script is the supported way to add a plugin to a build you do
  not own, so nothing edits a build file it did not write. Sixteen assertions, including the tier
  split and the granular directories, checked through three compilers instead of one.

  **What it found, in Groovy: every field-level annotation is silently dropped.** groovyc's Java
  stubs carry the class, its constructors, its methods and their parameters — and no fields at all.
  So `@AIPrivacy` on a Groovy field generates nothing. No file, no warning, no trace. It is one of
  the six safety annotations and the natural way to mark a PII field, and until this ran the
  documentation called that route "Full (joint compilation)".

  The obvious explanation was wrong and is worth recording: a Groovy field with no access modifier
  becomes a property, so the first theory was that the annotation had moved onto a generated
  accessor. Keeping the stubs (`groovyOptions.keepStubs`) and reading one settled it — `billingEmail`,
  `authToken` and `tenantId` appear nowhere in the stub. Nothing in VibeTags can fix that, so it is
  documented instead, and pinned: the Groovy showcase annotates those fields on purpose and the
  harness fails if they ever *start* being rendered, because a limitation nothing exercises is a
  limitation nobody notices has been fixed.

  Scala is asserted as a negative for the same reason, in both directions: annotated `.scala` must
  generate nothing, the Java half of the same build must generate everything, and the Scala
  showcase must have produced class files — otherwise "scalac generated nothing" and "scalac was
  never asked" are the same green run.

  Three further findings came out of choosing the members. Three of the eight Groovy repositories
  surveyed compile perfectly well and break the moment stubs are generated, each on a different
  stub defect. Two more fail because a Gradle toolchain pinned below 21 cannot load the processor,
  with an error naming neither VibeTags nor the toolchain. And the harness's own diagnostic counter
  was blind to javac's summary diagnostics, reporting `0` against `0` on a run that had raised a
  warning the control had not. All of it is in [corpus/README.md][c].

  [k]: https://github.com/eltonvs/kotlin-obd-api
  [g]: https://github.com/bentsherman/nf-boost
  [s]: https://github.com/tek/splain
  [c]: ../corpus/README.md#the-other-three-jvm-languages

- **A constructor can carry a guardrail.** No annotation declared `ElementType.CONSTRUCTOR`, so a
  constructor could not be guarded at all. That was odd rather than obviously wrong: `ElementNaming`
  has always rendered constructors, because javac hands them to the collector as enclosed elements
  of an annotated type. They were visible to the renderer and unaddressable by an author, and the
  way anybody found out was a compiler error.

  A constructor is where invariants are established, which makes it exactly where somebody wants to
  say "this signature is frozen" or "do not reorder this initialisation". 34 of the 44 annotations
  accept one now: every annotation that already accepted a method, minus `@AIPure`, which forbids
  assignment to enclosing state and so cannot mean anything on a constructor, and `@AIIdempotent`,
  which says repeated invocations produce the result of one while constructing twice produces two
  objects by design. Both exclusions are named in `ConstructorLevelGuardrailTest` with the
  reasoning, so a later sweep that "completes" the set has to argue with it. Found by the
  third-party corpus, whose showcase failed to compile. (#488)


- **A corpus of real third-party Java, compiled with and without VibeTags on every CI run.**
  Every fixture in this repository was written by somebody who knew what VibeTags does, and that
  is the wrong sample: the code VibeTags has to survive was written by people who had never heard
  of it. `corpus/` pins six permissively licensed libraries to commit SHAs and compiles each one
  twice with identical sources, classpath and flags, differing only in whether VibeTags is on the
  processor path.

  Four assertions, each against the control rather than against a hard-coded expectation, so a
  repo that does not compile on its own is reported as such instead of blamed on VibeTags: the
  treatment exits exactly as the control did, raises no diagnostic the control did not, writes
  nothing into a project that never opted in, and renders every member the way javac does.

  Then a second phase, because non-interference is only half the question. **Claude, Gemini and
  Codex are all opted in, aggregate and granular**, and the output is read back. Two real elements
  of the repo's own code are annotated, plus a showcase compiled into a package of its own that
  carries a guardrail at every level one can attach to: package, type, nested type, field, method
  and parameter, across both the safety tier and the granular tier.

  Codex needs its marker pair seeded, because invariant 4 means an empty `AGENTS.md` alongside
  other platforms is dropped from the active set rather than written. The corpus asserts
  `AGENTS.md` grew beyond that pair, since "dropped" and "working" look identical otherwise.

  Ten assertions cover the result, and the two worth naming are the ones that keep the rest from
  rotting. **The tier split** is invariant 6 checked on somebody else's code: `@AIPrivacy` must
  still be inline in the aggregate, `@AIContract` must not be, and must instead be in the rules
  directory. Wrong in one direction and safety guardrails become comments that load only once the
  agent already opened the file; wrong in the other and the aggregate bloats. **The richness
  floor** requires at least 15 distinct showcase guardrails to reach a generated file, because
  every other assertion names one guardrail and would still pass if half the annotation surface
  quietly stopped rendering. 15 is measured from a green run, not chosen.

  Full detail, including the three defects the corpus found and why none of its assertions could
  have found the others, is in [corpus/README.md](../corpus/README.md).

  Measured on the first green run: 6 repositories, roughly 495 files, **15,683 members audited**,
  no exit code changed, no diagnostic added, no file written. The corpus contributes what the
  fixtures cannot: 15 `package-info` files and 279 generic sources from commons-io, varargs
  density from jimfs, records from record-builder, Java 17 from semver4j, and an annotation
  library whose own processor runs alongside VibeTags.

  Nothing is vendored: sources are cloned at build time into `target/corpus` and never committed,
  so no third-party code enters this repository. Pins are commit SHAs rather than branches, so an
  upstream push cannot turn this repository's CI red for a reason nobody here changed, and bumping
  them stays a decision somebody makes.

  What it has been worth so far, stated as findings rather than as a claim: **three defects, each
  caught by a different assertion, none of which could have found the others.** Type-use
  annotations reaching an element identity for declared types, caught on the first run by the
  parity check. The same annotations surviving on a *type variable*, invisible to that check
  because javac renders it identically, and caught only by generating output and reading it back.
  And the corpus itself running against an unresolved classpath on a cold CI runner, where both
  the control and the treatment failed identically so every comparison passed while checking
  nothing. The third one was a defect in the harness, and it is the reason there is now an
  assertion that a corpus member must compile before anything is concluded from it.

  A fourth thing it settled was not a defect but a gap: no annotation declared
  `ElementType.CONSTRUCTOR`, found by trying to annotate one. That is fixed above (#488). (#480)

  The corpus now also opts in **every** platform the registry knows about, on one repository, and
  reads the result back with a real parser: 48 of 62 files written, and all ten of the YAML, TOML
  and JSON files parsed. That is the question the fixture tests cannot ask. They assert what a
  renderer *contains*; none asserts that a parser accepts it, and a renderer emitting an unquoted
  `@` or a trailing comma satisfies every `contains` assertion while being unloadable by the tool
  it targets. Verified by corrupting two files and watching the check name them. (#489)

- **CI compiles a fixture under a real ECJ and checks the degradation the docs promise.**
  `docs/PROCESSOR.md` and `USAGE.md` both state that VibeTags degrades rather than fails under a
  compiler with no Tree API, losing `@AILocked` line positions and nothing else. Nothing verified
  either sentence, and the code behind it is unreachable from a JUnit test running under javac.
  Reaching it from one would mean adding a seam to production code purely so a test could fail it.

  `scripts/ecj-degradation-check.sh` compiles `examples/basic` twice, once with javac and once
  with the Eclipse Compiler for Java, and asserts four things: ECJ exits 0, both compilers report
  the same locked elements, every javac entry carries a position and no ECJ entry does, and the
  generated guardrail region is byte-identical. Measured: 9 locked entries under each compiler, 9
  positioned under javac and 0 under ECJ, 147 lines of region identical. The javac half is the
  control, without which the ECJ assertion would pass equally well on an empty report. The ECJ
  version is pinned in `vibetags-parent/pom.xml` with every other third-party version. (#475)

- **The instruction evals pin the Node and npm that install the claude CLI.** The lockfile pinned
  the CLI by integrity hash; nothing pinned the toolchain performing that install, so the job took
  whatever `ubuntu-latest` shipped that week. npm's version is behaviour rather than plumbing:
  npm 11.17 added an allow-scripts gate that can defer a package's postinstall, and this package's
  postinstall is what replaces its 500-byte placeholder with the native binary. Node 22 LTS bundles
  npm 10.9.x, which predates that gate. `EvalsNodePinTest` compares the pinned version against the
  CLI's own `engines.node` in the lockfile and fails in the fast test tier, so a CLI bump that
  raises the floor goes red in seconds rather than partway into an eval run that costs money to
  reach. (#472)

### Changed

- **A dependabot bump of `pmd.version` no longer turns the build red.** Every third-party version
  is a property in `vibetags-parent/pom.xml`, and dependabot edits that file and nothing else,
  because that is where the property lives. PMD's `toolVersion` was a hand-copied literal in
  `vibetags/build.gradle` and `vibetags-annotations/build.gradle`, so `BuildVersionParityTest`
  failed on every PMD bump and a human had to hand-fix the PR before it could merge, which is not
  what an automated bump is for. Both files now derive the value from the parent.

  `BuildVersionParityTest` was rewritten with it, and that half matters more than the fix: the old
  check compared the literal against the parent, which finds nothing once there is no literal left,
  so it would have started passing vacuously. It now asserts the *mechanism* - a quoted
  `toolVersion` fails even when the number is correct, and a file applying PMD that never names
  `pmd.version` fails too. Verified by simulating the exact dependabot edit: bumping `pmd.version`
  in the parent alone passes with the fix and fails without it.

- **Dependabot's `/example` Maven entry pointed at a directory that has never existed.** The
  examples live under `examples/`, so that entry produced nothing, silently - the same failure the
  npm entry in the same file already carries a comment about. Removed rather than redirected, with
  the reason recorded: the example poms pin VibeTags artifacts at the released version, which
  `scripts/set-version.sh` owns and `BuildVersionParityTest` enforces, so a dependabot PR moving
  one would be red on arrival and could never merge. The remaining `/vibetags` entry reaches every
  pin already, through the parent.

- **`ecj.version` 3.44.0 to 3.46.0, and the Gradle wrapper 9.7.0 to 9.7.1** across all ten
  `gradle-wrapper.properties` files. The ECJ pin had been invisible to `scripts/bump-dependencies.sh`
  since it was introduced: the script's `PINS` table had no Maven Central path for it, so the report
  exited 2 rather than reporting a stale version. Adding the path is what surfaced the update.
  Verified by `scripts/ecj-degradation-check.sh` on 3.46.0: 9 locked entries under both compilers,
  9 positions under javac and 0 under ECJ, and 147 lines of guardrail region byte-identical.

  The mirror tables in `docs/DEPENDENCIES.md` and the `bump-dependencies` skill were both wrong
  about the wrapper: they said three subprojects and six files respectively, against ten actual
  files. Both now say to enumerate rather than remember.


- **The release process gates on the consumer sweep.** `scripts/consumer-sweep.sh` builds every
  downstream consumer against a chosen version and reports which pass. It ran in no workflow and
  at no step, so it ran when somebody remembered.

  That matters because VibeTags writes files consumers commit, and nothing in this repository's own
  CI can see them move: the fixtures and the third-party corpus are both projects with no committed
  VibeTags output of their own. The element-identity change above is the worked example. It moves
  committed files for any project using jspecify or the Checker Framework, and two independent
  things stopped anyone noticing: this repository uses jspecify in 47 files but never on a parameter
  of an annotated method, which is the only place a parameter type reaches an element path; and the
  consumers are pinned to the previous release, so they had never run it.

  The sweep is now a required step in the release skill, before the release PR is opened, so its
  result can reach the CHANGELOG and the release notes. What it looks for is drift in already
  committed generated files rather than whether the build passes, and the skill says what to do with
  each outcome, including that a consumer which could not be swept is reported as not run rather
  than as passing. `ReleaseConsumerSweepGateTest` fails if the step is dropped, if it moves after the
  PR is opened, or if the honest-reporting clause goes: a checklist step is prose, and prose gets
  tidied. (#490)

- **The coverage gate is a ratchet rather than a floor.** `codecov.yml` moves from
  `target: 90%, threshold: 2%` to `target: auto, threshold: 1%`, so the question it asks is "did
  this pull request lose coverage" rather than "is coverage above a number somebody typed once".
  The fixed floor had become slack. A 90% target with a 2% threshold only fails below 88%, and
  measured coverage has been above 92% since #476, so a change could shed four points and still
  pass green.

  `docs/TESTS.md` gains a "Coverage and the fault paths" section recording what the gate does not
  reach and why: 97.07% of lines and 90.58% of branches are covered, and the remainder concentrates
  in six classes whose uncovered lines need a fault a test cannot cause, such as a filesystem that
  fails one specific write or an executor task interrupted mid-flight. Reaching them means adding
  seams to production code, which was considered and rejected. `CoverageGateTest` fails if the
  ratchet is swapped back for a fixed floor, or if a class named in that table stops existing.
  (#482)

### Fixed

- **The locked-files guard no longer fails the PR that introduces a lock.** Adding `@AILocked` to
  existing code is itself a change to the lines the lock now covers, so the range check flagged the
  commit that declared it. The guard already exempted files the diff creates, on the reasoning that
  the author of a diff is the one declaring the lock; that exemption could not fire here, because
  the file already existed. The effect was that a project could adopt a lock only on brand-new code,
  which is the opposite of where locks are wanted.

  A lock is now compared by `(file, element)` against the base revision's `.vibetags-locks`, read
  through `git show`, and is enforced only once it is established there. Stripping a lock is
  unaffected, since that check reads the base side precisely because a stripped lock is absent from
  the regenerated report. `IntroducingALockTest` drives the real script over a real git repository
  in both directions. Found by dogfooding: this repository's own guard failed the PR that added two
  `@AILocked` fields to the processor.

- **`.aiexclude` no longer excludes a file because a member shares its name.** The `@AILocked`
  formatter emitted `**/<simpleName>.java` for every locked element regardless of kind, so a locked
  method or field contributed a glob naming something that is not a file. Usually that was dead
  weight: this repository's own `.aiexclude` carried `**/generateFiles.java`, and the two shipped
  showcase examples carried seven such lines each (`**/validateToken.java`,
  `**/getEncryptionAlgorithm.java`, and five more) out of ten.

  The harmful case is the collision. A field named `ALL` emits `**/ALL.java`; a field named `Config`
  emits `**/Config.java`, and Gemini Code Assist and Android Studio then drop the real `Config.java`
  from AI context. Nothing reports it, because a blocklist that excludes too much looks exactly like
  one that works: the assistant simply stops seeing a file, and the developer who locked one field
  never asked for that. Only a type contributes a glob now. A locked member still reaches every
  platform that can name a member, which is the `locked_files` block, `.vibetags-locks`, Codex and
  Copilot; only the glob format drops it, because a glob cannot express "this field".
  `AILockedExcludeGlobTest` pins both directions. Found by dogfooding, when two new field-level
  locks in the processor's own source put `**/ALL.java` into its `.aiexclude`.

- **A project with no annotations no longer gets a zero-byte `vibetags.log`.** Logback's
  `FileAppender` opens its file when the logger is configured, so a build that had nothing to say
  still left an untracked empty file in the working tree, needing a `.gitignore` entry and
  containing nothing. Tier-1 invariant 1 does not name the log, but the reasoning behind it carries:
  a processor asked to look at somebody's codebase and finding nothing to guard should leave no
  trace of having looked. The file is created on the first record now. Found by the third-party
  corpus, which had to exclude `vibetags.log` by name from "nothing is written into a project that
  never opted in"; that exclusion is gone. (#487)

- **An annotation written bare no longer renders labels with nothing after them.** `@AILocked`
  with no `reason`, which is the form people actually write, left 99 empty labels across five
  generated files: 23 empty XML elements each in the Claude formats (`<reason></reason>`,
  `<focus></focus>`, `<belongs_to></belongs_to>` and 20 more), 22 empty bullets in `llms-full.txt`,
  25 in `CONVENTIONS.md`, and 6 Codex bullets whose bold element name was followed by a colon and
  nothing at all. No guardrail was lost; the cost was tokens, in files whose whole purpose is to
  stay small enough to fit an agent's context.

  Separately, the Claude renderer emitted an empty `<audit_requirements>` block *and* a `<rule>`
  instructing the agent to consult the list inside it, whenever every `@AIAudit` in the build was
  written bare. The agent was pointed at a list that was not there.

  The guard already existed: `AISecureFormatter` guards its `aspect` on every arm. It simply was
  not applied uniformly. Three helpers in `CommonFormatterHelper` now hold it in one place, and
  each emits the same bytes as the inline form it replaced whenever the member is populated, which
  is why the whole suite passed without a single golden-file update. Verified failing-first: the
  restored assertion was run against the unfixed formatters and reported all 99, grouped by
  platform. (#474)

- **The same defect in its other shape: a separator left with nothing after it.** The fix above
  covered labelled bullets. Where a platform renders a member inline instead of under a bold
  label, an unset member still left the separator behind: ``* `Foo` - Reason:``, ``* `Foo` -``,
  `Expires on: . Reason:`, an empty pair of backticks where a generated file's source path should
  have been, and `Only callable by: []`. 21 of the 48 aggregate
  platforms carried at least one. Each reads as though a value went missing, which is worse than
  silence, because it tells an agent something was meant to be there.

  Two further helpers keep a separator with its value so the two disappear together, one for the
  end of a line and one for a clause inside a summary sentence. The eight shared standard-platform
  arms route through the first, which fixes those platforms for every annotation at once; 208
  further arms across 41 formatters were rewritten the same way. Where a summary was a sentence
  built around a member, the sentence was rewritten rather than deleted, because the annotation
  still means something bare: a bare `@AIGenerated` says "machine-generated, do not hand edit"
  without naming a source. `@AICallersOnly` is the exception that lost its clause outright, since
  "Only callable by: []" states the element is callable by nobody, which is not what writing it
  bare means. (#478)

- **`@AISunset` no longer tells agents to migrate callers to `java.lang.Object`.** `replacement()`
  defaults to `Object.class`, which is the annotation's way of saying "no replacement named". It
  was rendered literally, so a sunset element with a ticket and no successor advertised `Object`
  as its migration target. The default is now dropped rather than printed. This moves committed
  output: `examples/multimodule-indexed/GEMINI.md` loses one such clause. (#478)

- **An element's identity no longer depends on which compiler ran.** `ElementNaming` built member
  paths by concatenating `Element.toString()`, whose format `javax.lang.model` leaves to the
  implementation. javac renders `SecurityConfig.getKeyRotationHours()`; ECJ renders the same
  element as `SecurityConfig.public int getKeyRotationHours() `, with modifiers, a return type, a
  trailing space, and an unqualified raw type in parameter lists.

  That string is the element's identity. `.vibetags-locks` records it and the shipped
  `action/locked-files` matches a pull request's diff against it, `granularQName` turns it into a
  granular rule *filename*, and every `path=` attribute in the aggregates carries it. A project
  that switches compiler, or builds under both, got churn in committed files with no source change
  behind it, and locks that no longer matched.

  Signatures are now derived structurally from the `ExecutableElement`: name, type parameters, and
  parameter types resolved through the `TypeMirror`. Type and package names come from
  `QualifiedNameable`, which specifies its format. The derivation reproduces javac's rendering
  deliberately, because javac produced every committed fixture here and every generated file in
  every consumer, so **javac output does not move** and ECJ converges onto it.
  `ElementNamingFormatParityTest` compiles a fixture with a real javac and asserts the two agree
  member by member across primitives, qualified and nested generics, arrays, a varargs tail,
  wildcards, bounded and unbounded generic methods, an overload set, a constructor, a nested type
  and an enum. Found by the ECJ CI leg on its first run. (#480)

  **One deliberate difference from javac, and it moves output for some consumers.** javac's
  rendering includes JSR-308 type-use annotations, so an annotated parameter reads as
  `java.lang.@org.jspecify.annotations.Nullable String`. The derivation drops them, which means a
  project using jspecify or the Checker Framework will see element paths change in its generated
  files and in `.vibetags-locks`. That is the intended behaviour rather than an oversight:
  keeping the annotation would put it into a granular rule *filename*, so adding or removing a
  `@Nullable` would rename a committed file and stop a lock matching, for a change that does not
  alter the signature. The identity is the signature, not its annotations. No fixture in this
  repository used a type-use annotation, so nothing here noticed; the third-party corpus below
  did, on its first run.

  A **type variable** kept its annotation even so, because it had no structural route and fell
  through to `toString()`, so `jimfs` generated
  `JimfsAsynchronousFileChannel.<A>lock(long,long,boolean,@org.jspecify.annotations.Nullable A,…)`
  into `CLAUDE.md` and `.vibetags-locks`. The parity check could not see it: javac renders that
  the same way, so the two agreed and nothing fired. Only generating output on annotated
  third-party code and reading it back exposed it. Type variables now resolve through
  `asElement()` like every other type, and anything left with no structural route has its
  annotations stripped rather than trusted. (#480)

### Tests

- **The bare-annotation fixture now models a bare annotation.** `GuardrailModels.unsetMember`
  fabricated a zero value per type, `0` for an int and the enum's last constant, instead of
  reading the member's declared default. It therefore modelled an annotation whose members had
  been zeroed rather than one nobody filled in. For `String` members the two coincide, because the
  default is `""`, which is why the defects the fixture found were real. For the rest they did
  not: `@AITestDriven.coverageGoal` defaults to 100 and rendered as `Coverage goal: 0%`, and
  `@AIThreadSafe.strategy` defaults to `SYNCHRONIZED` and rendered as `Strategy: OTHER`. Both read
  as renderer bugs and were fixture bugs, describing a state no user can produce. The fixture now
  returns the declared default and falls back to an empty value only for members that have none,
  which are the ones an author cannot omit anyway. (#478)

## [1.2.5] - 2026-08-22

### Fixed

- **The locked-files guard no longer blames the wrong file, or the wrong pull request.** The
  action this repository ships to consumers carried two false-positive sources and no tests of
  its own. Between them they produced 27 violations against code that was doing nothing wrong.

  A `.vibetags-locks` records paths relative to *its own* VibeTags root, not to the repository,
  and the guard normalised against the repository root only, then accepted either path as a
  suffix of the other. Two projects with a module at the same relative path therefore aliased
  each other: measured, one example's report produced nine violations against a sibling
  example's files, with its own report removed entirely. Each recorded path is now resolved
  against the directory of the report that declared it, and compared exactly.

  Separately, a pull request that *adds* an `@AILocked` element failed on its own additions,
  because a created file has every line in the diff. Declaring a lock is not violating one, and
  the effect was to discourage adding guardrails to the codebase that ships them. Files the diff
  creates are now exempt; renames stay in scope, so moving a locked file is still checked.

  Twelve unit tests now cover both, run in CI, and were shown to fail against the old behaviour
  before being trusted. `examples/gradle-multimodule` had dropped its `.vibetags-locks` opt-in to
  work around the second defect, asserting 50 active services instead of 51; that opt-in is back.

- **A full, correct build no longer claims your guardrails are stated nowhere.** A module that
  opts into a granular directory of its own, inside a reactor whose root has a `.vibetags-roles`
  config, was reported as having lost rule files it never had. Two stem namespaces meet in one
  sidecar field: the module's root contributions are routed through the root's role config into a
  shared role file, while its module-scoped contributions resolve against the module's own
  (usually absent) config and keep per-class names. The check for missing sibling files then
  looked for those per-class names in the *root* granular directory, where they are not supposed
  to be and never were, and told the reader to go looking for them.

  Nothing was lost and nothing was written wrongly; the warning was the whole defect, and it fired
  on every round of every build in that shape. Found by giving `examples/gradle-multimodule` the
  nested-output and role coverage the Maven reactor already had (issue #443). The Maven fixture
  never hit it because its modules have a nested aggregate but no nested granular directory.

### Added

- **Gradle reactors are verified to the same depth as Maven ones.** The Maven reactor had eleven
  CI verification steps to the Gradle reactor's one, while the three most recent multi-module
  defects all came from Gradle repositories: the thinner coverage sat on the tool producing the
  bugs. `examples/gradle-multimodule` grows from two modules to five and now carries transitive
  manifests, cross-module rule mirroring, role-based granular grouping, per-module nested output
  in two shapes, all 44 annotations, and every service the reactor opts into. Seven assertions ported from
  the Maven reactor gate it, including the `#365` repro that a one-subproject build must leave a
  shared role file byte-identical, and a new one: a warm build of an in-sync reactor must emit no
  unexpected processor-level warnings.

  The 44-annotation showcase is a byte-for-byte copy of the Maven reactor's, because Gradle cannot
  share it without pointing a source set outside its own project directory, which turns every
  module id into a path hash. `ShowcaseParityTest` fails if the two drift, so keeping them in step
  is a copy rather than a judgement call.

### Changed

- **`examples/gradle-flat` names its modules explicitly**, `app` and `lib`, matching
  `examples/gradle-composite`. Inherited from `settings.gradle` the root read
  `vibetags-example-gradle-flat` next to a plain `lib`, so two adjacent examples demonstrated one
  option with opposite conventions and only one of them said why.

## [1.2.4] - 2026-08-20

### Added

- **Every build layout VibeTags supports now has a worked example, and Gradle reactors are
  covered by CI at all.** Until now every multi-module fixture was Maven and all four Gradle
  examples were single-module, so no job ever ran the processor across a real Gradle reactor,
  while both recent multi-module defects came from Gradle repositories. Four examples fill that
  in: an ordinary reactor, subprojects configured from the root build file, a flat layout with a
  module beside the root, and a composite build. Each asserts the regression that would matter
  for it, not merely that the build exits zero.

### Changed

- **The example projects moved under `examples/`.** Seven directories at the repository root were
  most of what a newcomer saw first; they are now `examples/basic`, `all-tiers`, `groovy`,
  `kotlin`, `multimodule`, `multimodule-indexed` and `scala`. Older CHANGELOG entries keep the
  paths they were written with, because they record what was true then.

- **An out-of-tree module is no longer identified by where the repository is checked out.** A
  module that is not under the VibeTags root was filed under a hash of its compilation root's
  absolute path. That id is not internal: it is the sidecar filename and the name in every
  `VIBETAGS-MODULE` marker, so it reaches committed output. The same repository generated
  different files on two machines, and check mode reported drift on a tree where nothing was
  wrong. Reachable through ordinary layouts: Gradle `includeFlat` or a `projectDir` override, and
  Maven `<module>../sibling</module>`.

  The id now comes from the path relative to the root, which is a property of the layout rather
  than of the checkout, with the directory name kept in front so it stays legible.
  `String.hashCode()` is specified by the language, unlike `Path.hashCode()`, so it agrees across
  JVMs; separators are normalised so Windows and Linux agree; and the readable half is capped,
  because an unbounded id fails with `ENAMETOOLONG` and writes no sidecar at all.

  Upgrading renames such a module's sidecar. The old one is retired automatically on the first
  build by the equal-path rule above, so no manual cleanup is needed. The
  different-filesystem-root case keeps its absolute hash: there is no relative path to derive
  anything from.

### Fixed

- **A Gradle layout that silently lost a module's guardrails now says so.** When
  `settings.gradle` declares subprojects but all of their configuration lives in the root build
  file, none of them has a build file of its own. Module roots are found by walking up to the
  nearest build file and `settings.gradle` is deliberately not one of those markers, so the walk
  passes through the subproject and lands on the root: every subproject resolves to one identity,
  writes one sidecar, and overwrites the one before it.

  Measured before the fix: one `.vibetags-mod-_root_` for two modules, and an aggregate carrying
  one module's guardrails with the other's absent. Not stale and not duplicated. Whichever
  subproject compiled last was the only one that survived, and nothing said so. It is issue
  #278's last-writer-wins in the one layout where the tree cannot supply an identity.

  Nothing in a javac round says which Gradle subproject it belongs to, so the build cannot repair
  this itself; the remedy is `-Avibetags.module=${project.name}` in the shared build file. The
  warning names the subprojects and the option. It is narrow: it fires only when the compiling
  module resolved to the VibeTags root itself, only for included directories that exist, carry
  sources and have no build file of their own, and never once `-Avibetags.module` has been passed.

- **Two module regions naming the same directory no longer both survive.** Reported against 1.2.3
  from a Gradle repository whose `settings.gradle` carries `rootProject.name='x'` beside
  `include 'x'`: `CLAUDE.md` stated every guardrail twice, under two byte-identical
  `<!-- VIBETAGS-MODULE -->` blocks.

  The region prune added in 1.2.3 settles an overlap by asking which region is nested under the
  other, and `isNestedUnder` is false in *both* directions when the two paths are equal. Two
  regions on one directory therefore fell through it untouched, however completely one covered
  the other. Equal paths are not a corner case: `computeModulePath` returns `""` for the root
  project and also for every compilation root it cannot relativize under the VibeTags root, so an
  out-of-tree root, a `..`-escaping relative path or an `IllegalArgumentException` all land two
  regions on `""`. That is also why the duplication was intermittent rather than a function of the
  name collision alone, since it depends on how each round resolved its compilation root.

  Such a pair is now settled the same way as a nested one, by sidecar freshness, with a tie going
  to the named module over the root identity. The relation is asymmetric for any two distinct
  regions, so exactly one is retired and every build retires the same one. Retirement still
  requires full containment, which is what keeps the rule from eating a real module: two genuinely
  different modules that both land on `""` claim different elements and both keep their region. An
  unreadable sidecar mtime reads as maximally fresh, so it is now explicitly barred from being the
  reason a region is retired; duplication is recoverable and a dropped live region is not.

  Per-module output and the `VIBETAGS-MODULE` markers date to 0.9.0, not 1.2.3, and the merge is
  service-agnostic, so nothing about this was specific to `CLAUDE.md`.

- **Opting a granular rules directory back out no longer leaves a module pointing at deleted
  files.** In a reactor only the module that recompiles re-renders its region inline. A module
  that does not keeps the scoped-rules index it rendered while the directory existed, so the
  aggregate names rule files the opt-out just deleted and that guardrail is stated nowhere: not
  inline, because the region is collapsed, and not in a rule file, because it is gone. Worse than
  the platform-opted-in-late window, where a module is merely absent. The build now names the
  modules that are behind, and each repairs its own region on its next compile.

- **A granular rule file the aggregate still names is reported when nothing will write it.** Each
  module writes only its own granular files; a sibling's stems are protected from deletion but
  never rewritten, deliberately, because writing into another module's rule files is the reach
  that deleted 256 committed files in #383. So a file lost to `git clean`, a bad merge or an
  opt-out round trip stays lost until its own module recompiles, while the aggregate keeps calling
  it authoritative. Restoring it would need the sidecar format to change, since a contribution
  carries globs and body but neither the description nor the display name the renderer needs, so
  the build reports it instead.

- **An element claimed by two regions is reported, with the sidecar to delete.** The region prune
  retires a region only when a fresher one covers *all* of its elements, so that a reactor root
  compiling sources of its own keeps what no submodule has. A leftover `_root_` sidecar whose
  element set is a superset only because it is stale fails that by one element, so both regions
  survive and everything they share is stated twice. This is what made the originally reported
  duplication intermittent: when the leftover's elements happened to match the live module's
  exactly the prune cleaned up, and one stale extra was enough to stop it.

- **Moving a locked element now regenerates the locks report.** `.vibetags-locks` records each
  lock's line range, so moving a locked element changes what should be written even when no
  annotation does. Positions were not part of the build fingerprint, so the short-circuit matched
  and the whole generate phase was skipped: `-Pself-annotate` reported success and rewrote
  nothing, while check mode failed on the same tree and advised running the command that had just
  done nothing. Costs projects without the report nothing, because positions are resolved only
  when `.vibetags-locks` is opted in.

- **`examples/basic/reset-ai-files.sh` no longer fails its own shebang.** A UTF-8 byte order mark
  sat in front of `#!`, so every CI run logged `line 1: #!/usr/bin/env: No such file or directory`
  while still reporting success. `ShellScriptEncodingTest` now guards every tracked shell script.

## [1.2.3] - 2026-08-20

### Fixed

- **One module no longer appears twice when a Gradle subproject sits below the VibeTags root.**
  Reported from a repository whose `settings.gradle` declares `include 'app'` at the git root,
  keeps every Java source under `app/`, and passes `-Avibetags.root` pointing at the git root.
  Two sidecars existed for what is one module: `.vibetags-mod-_root_` with an empty `modulePath`
  and `.vibetags-mod-app` with `modulePath=app`, carrying byte-identical bodies for every
  annotated element. The stale check that retires a sidecar when its module directory is gone
  cannot retire the first one, because its module path is the root directory and that always
  exists, so every build emitted both regions into every generated file — 24 rule files, 212
  duplicated lines, each guardrail stated twice under two `VIBETAGS-MODULE` markers.

  `ModuleSidecar.readAll` now also retires a region whose annotated elements are all claimed by a
  fresher region above or below it in the module tree. An annotated element belongs to exactly one
  module, so two regions claiming it are the same sources read twice and one of them is a leftover;
  which one is settled by the sidecar timestamps, not by depth, because the move happens in both
  directions. Sources can move *down* into a subproject, leaving the root sidecar behind, and they
  can move *up* out of one — `app/` survives as a directory, so the module-path staleness check
  cannot retire its sidecar either, and there the nested region is the leftover. Depth alone gets
  that second case backwards, which is worse than the duplication it fixes: the aggregate is built
  from sidecars, so retiring the live region freezes the generated files on the departed module's
  last text and every later edit is lost with no diagnostic.

  Ties go to the more specific module, so two sidecars written inside one filesystem tick resolve
  the same way on every build. Otherwise the rule is conservative: it demands full containment, so
  a reactor root that compiles sources of its own keeps at least one element no submodule has and
  keeps its region; siblings are never in a path relation; and a sidecar that records no element
  ids, or whose timestamp cannot be read, is left alone. Check mode excludes the superseded region
  without deleting anything. Existing builds heal on the first compile after the upgrade: the
  processor version is part of the fingerprint, so the short-circuit cannot skip the merge that
  does the pruning.

- **Five more lifecycle transitions are pinned, none of which needed a code change.** The lean
  indexed root had only steady-state coverage, so all three of its transitions are now tested: opted
  into after the modules already compiled, opted back out again (the root must re-embed rather than
  remain a file whose whole content is a redirection), and a module that stops generating the rules
  its pointer names, where the pointer must fall back to embedding rather than name a directory that
  is not there. Alongside them: a class that changes source set is moved rather than counted twice,
  and a package-level annotation withdrawn while its package stays leaves the generated file — its
  own element kind and its own compilation unit, covering every class underneath, so a stale one
  misdescribes the most code.

- **A module dropped from a mirror target's source list now stops mirroring into it.** The mirror
  writer skipped a target that does not accept the compiling module, and skipped its cleanup with
  it, so the rule files the module had mirrored there while the config did name it stayed forever —
  the target kept loading a sibling's guardrails that its own config says do not belong to it, and
  neither the target's build nor the source module's own could clear them. The module now sweeps its
  own mirror prefix in that target on its next compile.

  Scoped deliberately to self-cleanup. The target's config is an allowlist, so a sibling could in
  principle retire the files too, but that means one module deleting inside another's namespace on
  the strength of a filename-to-path mapping — the reach that deleted 256 committed rule files on a
  cold reactor. Between the config change and the dropped module's next compile the stale mirror
  therefore survives, which is pinned as the cheaper failure rather than fixed.

- **Two whole-file withdrawal paths are pinned.** An element that stops being `@AILocked` now has
  a test proving it leaves `.vibetags-locks` — the report the locked-files Action diffs a pull
  request against, where a lock outliving its annotation fails PRs over code nobody guards any
  more. And an `AGENTS.md` written while it was the sole AI config file keeps updating once a
  second platform is opted in, which is how a project actually reaches the marker escape hatch of
  invariant 4: over time, not by hand-authoring the markers. Both behaved correctly already;
  neither had anything holding it in place.

- **Three more lifecycle transitions are pinned, none of which needed a code change.** Role
  grouping switched *on* after per-class rule files already exist retires the files the role
  replaces, the mirror of the already-covered switch-off. Opting a granular directory back out
  returns the aggregate to inline guardrails instead of leaving a scoped-rules index pointing at a
  path nobody generates. And the new region prune converges: repeating a build leaves the generated
  files byte-identical, and check mode agrees with what generation just wrote.

- **The withdrawal half of the source-set split is now pinned.** A test round that actually runs
  replaces its own contribution, so a deleted test class takes its guardrail with it. The boundary
  is recorded rather than fixed: a source set emptied of every annotation is never compiled at all,
  so no round is in a position to notice, and a main round cannot tell that from `test-compile` not
  having run yet. Deleting `.vibetags-mod-<module>__test` is the escape, and the test proves it is
  the sidecar doing it.

### Changed

- **The `vibetags-usage` skill answers the four questions a first-time consumer actually got
  stuck on.** Reported from a real setup, all four failing silently:
  - **The two-artifact split was invisible.** The skill's install snippet declared only
    `vibetags-processor` at `provided` scope, which is the exact shape that compiles green and
    generates nothing on JDK 23+, where javac stopped discovering processors on the class path.
    Step 1 is now a table of what each artifact is for and what its absence looks like, the Maven
    snippet puts `vibetags-annotations` on the compile path and `vibetags-processor` on
    `annotationProcessorPaths` (matching the README), and the `provided` shape is called out as a
    thing not to do.
  - **`-Avibetags.root` was documented only under "Advanced Configuration".** It is not advanced:
    the processor writes at the JVM working directory, so a Gradle worker, kapt or an IDE compile
    silently writes a full set of guardrails somewhere nobody looks. It is now step 2, with a
    table of which builds need it and the `VibeTags: Root resolved:` line to check it against.
  - **`@AIExplain`'s element name needed `javap` to find.** Thirty-seven of the 44 annotations
    have no `value()`, so the positional shorthand does not compile, and the error names
    `method value()` rather than the element you wanted. The new "Element cheat sheet" lists every
    element of all 44, marks the ten that will not compile bare, and gives the seven that do take
    the positional form with a compiled-and-checked example and the targets they are legal on.
  - **The `AGENTS.md` note reads like a recurring warning.** It is a `NOTE`, it fires by design
    whenever `AGENTS.md` is not the sole AI config file, and the marker-pair escape hatch was
    buried. The note's own text now opens the explanation, with the three ways to resolve it.

  Also new: a "Verify it actually ran" step that walks the silent failures in the order they
  happen, and seven rows in "Diagnosing Issues" covering them.
- **`SkillElementTableConsistencyTest` pins that cheat sheet to the annotation sources.** A
  44-row hand-written table about compiled facts is the shape that rots silently, which is the
  same failure the report was about. The test checks one row per annotation, every element listed
  and bolded exactly when it has no default, every enum constant named, and both summary lists
  (with the word-numbers introducing them). Verified by breaking the table five ways, one per
  assertion, and confirming each goes red. The `add-annotation` skill now names the table too.

## [1.2.2] - 2026-08-16

### Changed

- **Every third-party pin moved to its latest stable release** (2026-08-16), the rest were
  already current: JUnit 6.1.2 to 6.1.3 (Jupiter and Platform), Logback 1.6.1 to 1.6.3,
  async-test-lib 1.9.2 to 1.9.3, maven-enforcer-plugin 3.6.0 to 3.6.3, Gradle wrapper 9.6.1 to
  9.7.0 in all six wrappers, Kotlin 2.3.21 to 2.4.10 in `example-kotlin` and the README
  snippets, Groovy 5.0.8 to 5.1.0 in `example-groovy`, pre-commit hooks gitleaks v8.16.3 to
  v8.30.0 and pre-commit-hooks v4.4.0 to v6.0.0 (`pre-commit-java` left at v0.2.4: its
  checkstyle hook runs in Docker and could not be verified here). Pre-releases on Maven Central
  (maven-compiler-plugin 4.0.0-beta-4, maven-surefire-plugin 3.6.0-M1, slf4j 2.1.0-alpha1,
  maven-jar/source-plugin 4.0.0-beta-1) were deliberately not applied. Verified by the whole
  suite (`mvn clean install -Pe2e`, 1936 tests), the bom, cli and load-tests builds, the Gradle
  build of `vibetags`, and the Gradle builds of `example`, `example-kotlin` (kapt),
  `example-groovy` and `example-scala`.
- **`scripts/bump-dependencies.sh` and the `bump-dependencies` skill.** The script reports every
  parent-pom property against Maven Central (stable releases only unless asked), plus the Gradle
  wrapper, Kotlin, Groovy and Scala pins, and fails if the parent gains a version property it has
  no path for. The skill is the procedure around it: what mirrors each pin, which gates verify a
  bump, and what to hand over.

### Fixed

- **A granular rule file's front matter now follows its inputs.** The `globs:` / `paths:` /
  `applyTo:` list at the top of a rule file is rendered from `.vibetags-roles` (and, for
  mirrors, `.vibetags-mirror`), but the writer treated the header already on disk as
  hand-authored and kept it: adding a glob to a role, or a member to an FQN-only role, changed
  the fingerprint, re-rendered the file, and left its scope exactly as first written. Check mode
  passed on the stale file for the same reason. A header VibeTags renders is now refreshed like
  the block; a hand-written header on a file whose renderer emits none is preserved as before.
  Verified by `WriteFileFrontMatterTest` (hand content between header and block, and after it,
  survives) and `RoleBasedGranularEndToEndTest.editingARolesGlobs_reachesTheExistingRuleFilesFrontmatter`,
  both red before the fix.
- **A departed module's rule files no longer cost the survivors their short-circuit.** 1.2.1
  started deleting the rule files of a module that left the reactor, by name and straight through
  `Files.deleteIfExists`, and the write cache went on tracking them. A cached entry whose file is
  missing means "an output still to be rewritten", so every later build of every surviving module
  ran the full content build and file compare, over a file no round would ever write again.
  Deletions now go through `GuardrailFileWriter.deleteIfExists`, which invalidates the entry
  (and, in dry-run, reports the removal instead of performing it). Verified by
  `ProjectLifecycleEndToEndTest.moduleRemovedFromTheReactor_doesNotCostTheSurvivorsTheirShortCircuit`,
  red before the fix; `GuardrailFileWriterLogContractTest` pins the new `delete.commit` /
  `delete.skip reason=dry-run` events.
- **Check mode's orphan sweep follows the same jurisdiction rule as generation.** The #383 fix
  taught `generateFiles()` that a reactor module round may not sweep the shared root's granular
  directory, because on a cold clone every sibling's committed rule file is unclaimed. Check mode
  kept the unconditional sweep, so the same cold-clone module round reported each sibling's rule
  file as drift: a claim that a normal compile would delete files it leaves alone. `checkFiles()`
  now sweeps only when the round compiles the root itself, and mirrors the departed-module
  removal that generation does perform (through the dry-run writer, so the file is named, not
  touched). The documented cold-clone limitation for merged aggregates is unchanged: build once,
  then check. Verified by `CheckModeTest.checkMode_onAColdCloneModuleRound_agreesWithGeneration`
  (red before the fix) and `checkMode_reportsADepartedModulesRuleFileAsDrift` (the bound, kept
  green through it).
- **Check mode no longer prunes a departed module's sidecar.** `ModuleSidecar.readAll` deletes a
  sidecar whose module directory is gone, and check mode read through it. One check-mode run
  after a module left the reactor (the first thing CI does) deleted that module's sidecar, the
  only record of the rule files it wrote, so the next real build had nothing to act on and the
  departed module's rule files stayed in the repository for good. Check mode, and the
  unidentifiable-module warning that runs before generation reads the departed stems, now read
  through `ModuleSidecar.peekAll`, which leaves the file where it is. Verified by
  `CheckModeTest.checkMode_doesNotPruneADepartedModulesSidecar`, red before the fix.
- **A glob that does not compile in `.vibetags-roles` no longer stops the whole build's output.**
  `RoleConfig.load` compiled every glob eagerly and let the `PatternSyntaxException` (an unclosed
  `{` group is the easy typo) escape into the top of the generate phase, where the processor's
  outer guard downgraded it to a WARNING: no file, sidecar or mirror was written for that build,
  and nothing said why. A matcher that cannot compile now matches nothing; the unclosed brace
  still swallows the rest of its own line, and every other line routes as before. Verified by
  `RoleConfigTest.malformedGlob_isSkipped_notThrown`, an error before the fix.

### Added

- Repository alignment with the practices taught in *Vibe Architecture* (audit recorded in
  `docs/analysis/2026-08-15-health-scorecard.md`). Library behaviour is unchanged; everything below
  is enforcement, measurement, or documentation around it:
  - Locked Files Guard CI job — the shipped `action/locked-files` now runs on this repository's
    own pull requests, with `.vibetags-locks` committed and kept current by check mode.
  - Architecture Diagram Drift CI job — the code-karta diagrams regenerate on every build and
    drift fails it (they had drifted; this release recommits them fresh).
  - Shipping-dependency allowlist — `maven-enforcer-plugin` fails the build on any
    compile/runtime dependency outside the allowlist in `vibetags-parent`.
  - Instruction evals (`evals/`) — a headless task bank measuring whether `CLAUDE.md` and the
    scoped rules actually bind an agent, wired to PRs that edit the instruction files.
  - Inquisitor CI workflow — adversarial AI review of PR diffs against the committed guardrails,
    with a structured gripe format and a deterministic verdict gate.
  - `@AIThreadSafe` on `WriteCache`, `ModuleSidecar`, `GuardrailFileWriter` and `VibeTagsLogger`,
    each note naming the async test that proves the declared strategy.
  - `DocsIndexCompletenessTest` — an orphaned reference document now fails the build (12 were
    orphaned when the test was introduced; all are now routed).
  - CI failure-log artifacts, a pull-request template (verification, provenance, prompt
    lineage), and the `consultation-loop` / `correctness-hunt` skills.
- Second alignment pass, closing the scorecard to 66/66:
  - `CLAUDE.md` context diet: 220 lines to about 120, with a 15-line Tier-1 invariant list
    where every line names its enforcing test; the moved-out detail landed verbatim in
    `docs/LOAD-BEARING.md`, `docs/LOGGING.md` (new), and `docs/ARCHITECTURE.md`.
  - Executable BDD: `src/test/resources/features/core-guardrail-flows.feature` run by
    `CoreFlowsBddTest` with a two-way scenario/binding match, dependency-free.
  - Performance contract: `ProcessorAllocationBudgetTest` asserts a measured, documented
    allocation budget on every e2e run; `nightly-perf.yml` compares the weekly allocation
    sweep against the newest committed baseline.
  - Copilot review lane (`copilot-review.yml`): every PR requests a GitHub Copilot review on
    free quota, skipping loudly when Copilot has none; `.github/MODEL-ROSTER.md` records the
    model routing and the eval-gated upgrade ceremony.
  - `@AITestDriven` on the four core classes; the two Anthropic workflows now run with
    blocked egress and endpoint allowlists; a SessionEnd hook stages prompt lineage into a
    gitignored trail; `ENGINE=copilot` lets the instruction evals run on Copilot Free.

## [1.2.1] - 2026-08-14

A patch release of lifecycle fixes, all found by testing the project's timeline rather than a single
compile: what happens over months as a repository is rebuilt, opted into, and reshaped around its
annotations. Nothing here changes an API or an annotation, and `example/`, `example-multimodule/`
and `example-multimodule-indexed/` regenerate byte-for-byte against 1.2.0.

Three of the four fixes change what a build writes, so a first build on 1.2.1 may update files that
1.2.0 had frozen: a withdrawn dependency rule finally leaves, and a deleted module's rule files
finally go. That is the correction landing, not churn.

### Added
- **Lifecycle coverage: the project's timeline, not one compile.** `ProjectLifecycleEndToEndTest`
  (7 tests) and `OnboardingLifecycleTest` (2 tests, `vibetags-cli`) cover the transitions a
  consumer's repository goes through over months, which the existing suite tested one compile at a
  time. New ground: day zero with nothing opted in, where the footprint is now pinned to VibeTags'
  own three state files, so any new untracked file appearing in a non-participating project fails
  the build; three consecutive no-change builds, asserting every generated file is byte-identical
  *and* untouched, because identical bytes at a new mtime still invalidate every downstream
  incremental task; a module deleted or renamed out of a reactor; and `init` to real compile to
  `doctor`, the only place the CLI and the processor run against one directory, which is the only
  way to catch doctor and the writer disagreeing about what a managed file looks like. Each of the
  five behavioural tests was verified by breaking the invariant it guards and confirming it went
  red; the four production breaks are listed in the PR body.

- **Withdrawal coverage for transitive guardrails**, the 1.2.0 feature, in
  `TransitiveGuardrailLifecycleE2ETest` (four tests, 13 to 17). The existing suite covered a
  dependency whose rules *change*; nothing covered a rule that *goes away*, which is the case a
  preservation guard gets wrong. Also two dependencies at once, where the substance is that both
  contribute under their own attribution.

### Fixed
- **An inherited guardrail could never be withdrawn from a project with no annotations of its
  own.** Found by the new withdrawal tests above. A library that stopped publishing its rules, or
  a source file that dropped the last import of the package, left the retracted rule in the
  consumer's generated file, still attributed to the library, on a build reporting "no changes".
  Both triggers, and both now regression-tested through a real `javac`.

  The guard is `AnnotationCollector.anyAnnotationsFound()`, which already counted inherited rules
  deliberately — that is why a *changed* rule reached the file. What it could not do is act when
  the count reached zero, because "nothing to write because everything was withdrawn" and "nothing
  to write because this round never saw the sources" were the same observation, and the second
  must never empty a file. They are now distinguishable: the processor records whether a round was
  handed any root elements, so a round that saw the project's sources and found nothing is treated
  as authoritative about what the project no longer has.

  Scope is deliberately narrow. The new term is `transitiveOptIn && sawSourceRoots`, so it applies
  only to projects that opted into `.vibetags-transitive`, where the correct output can change
  while every local source stays byte-identical. Every other project keeps the older, stricter
  guard unchanged. That bound is conservatism rather than a measured requirement, and the code says
  so: dropping it and keeping only `sawSourceRoots` was run against the full suite and nothing
  failed except the unit test pinning the expression, so the reactor guards are not shown to depend
  on it. It stays because "no test objected" is not the same as "known safe".

  This matters because a project that adds no annotations of its own and opts into
  `.vibetags-transitive` purely to pick up its libraries' rules is the headline case for the
  feature.

- **The fingerprint short-circuit could never fire.** The skip in `generateFiles()` compares a
  sidecar stamp that hashes `.vibetags-mod-*` mtimes. It was read at the top of the method, before
  the round wrote its own sidecar, and that pre-write value was stored, so the next round's stamp
  always included an mtime that had moved. Three conditions, never all true, in any build that
  writes a sidecar, which is every build. `FingerprintShortCircuitTest` passed throughout because it
  engineers the one state where the old stamp could match: delete every sidecar, patch the stored
  stamp to `0`. The stamp is now recorded after the sidecar write, and an unchanged rebuild skips
  the content build and per-file compare. Correctness was never affected; this is wall-clock.

  Turning the skip on exposed two hazards it had been masking, both now guarded and regression
  tested. Module identity was not an input to the fingerprint, so two modules with byte-identical
  annotations, which is what a renamed module is, shared one: the second would skip and never write
  its sidecar. And a skipped round never reaches the merge that prunes a sidecar whose module
  directory is gone, which no other term of the condition can notice, because deleting a module
  changes no annotation and moves no mtime.

- **A platform opted into after a module last compiled now says so.** A sidecar carries bodies only
  for the services active when its module last ran, so creating an opt-in file at a reactor root and
  running an incremental build assembles the new file from a subset: well-formed, plausible, missing
  whole modules, with nothing about it looking wrong. The content cannot be repaired from the round
  that notices, because rendering a module's body needs that module's annotations, so the build now
  emits a WARNING naming the file, the modules missing from it, and the remedy.

- **`ProjectFactsConsistencyTest` no longer fails on a file that vanishes mid-walk.** It walked the
  repository with `Files.walk`, which throws out of its iterator when a listed path can no longer be
  stat'ed. The repository is a live directory while the suite runs: the JVM writes
  `.attach_pid<n>` into the working directory when an agent self-attaches, which Mockito's inline
  mock maker does from tests running in parallel with this one, and removes it immediately. On Linux
  CI the race was reliable enough to fail every Maven job; on Windows it never appeared, which is
  how it reached CI unnoticed. The walk now skips entries it cannot read, and the drift detection is
  unchanged — verified by planting a document with a wrong count and watching it fail.

- **A module deleted from a reactor now takes its granular rule files with it.** The aggregates
  already forgot it as soon as any sibling recompiled, but `.claude/rules/<its-class>.md` waited for
  a compilation rooted at the reactor root, and a rule file loads by glob: an agent kept reading a
  guardrail about a class every aggregate agreed was gone. That delay was not the #383 jurisdiction
  rule doing its job. The rule forbids a module round from arguing that an *unclaimed* file is an
  orphan, and rightly, since on a cold clone the sidecars appear one module at a time and sweeping
  on that evidence once deleted 256 tracked rule files. A sidecar whose module directory is gone is
  the opposite kind of evidence: it names the stems that module wrote. The catch was ordering, since
  `readAll` deletes the stale sidecar and threw the record away before anything could act on it. The
  stems are now read first, and only those no surviving module claims are removed, so a role file
  shared between modules is rewritten rather than deleted.

## [1.2.0] - 2026-08-13

A minor release: guardrails a library declares on a package now reach the projects that depend on
it. Both halves are file-presence opt-ins that do not exist by default, so upgrading changes nothing
for a project that does not ask for it — `example/` and `example-multimodule-indexed/` regenerate
byte-for-byte against 1.1.1. Thirteen annotations gained `ElementType.PACKAGE`, which is
source-compatible: nothing that compiled before stops compiling.

### Added
- **Transitive guardrails: package-level rules travel from a library into the projects that depend
  on it.** An agent working in an application reads the application's `CLAUDE.md`, not the one
  belonging to a dependency — so a constraint the library's author knows about is invisible at
  exactly the moment it matters. A library now annotates its `package-info.java`, and any consuming
  project that opts in renders those rules into its own AI configuration under `## Inherited
  Guardrails (dependencies)` (the six safety buckets) and `## Inherited Context (dependencies)`
  (everything else), after everything the project says about itself.

  Both halves are file-presence opt-ins, like every other VibeTags output: `.vibetags-manifest` to
  publish, `.vibetags-transitive` to consume. Neither exists by default, so upgrading the processor
  changes nothing for anyone — `example/` and `example-multimodule-indexed/` regenerate byte-for-byte
  against the previous release.

  Thirteen annotations gained `ElementType.PACKAGE`: `@AISecure`, `@AIPrivacy`, `@AICore`,
  `@AIAudit`, `@AIRegulation`, `@AIArchitecture`, `@AIPublicAPI`, `@AIBannedApi`, `@AIThreadSafe`,
  `@AIImmutable`, `@AIDeprecated`, `@AIContext`, `@AIStrictClasspath`. Widening `@Target` is
  source-compatible; nothing that compiled before stops compiling. Only package-level annotations
  propagate — class- and method-level guardrails stay local, because propagating them would scale a
  manifest with the library's whole API surface and a consumer cannot act on a rule about a class it
  never sees.

  New options: `-Avibetags.manifest.origin`, `-Avibetags.manifest.dir`,
  `-Avibetags.manifest.packages`, `-Avibetags.manifest.max`. See
  [PROCESSOR.md](PROCESSOR.md#transitive-guardrails-dependency-tree-propagation).

  Three findings shaped the design, all measured against `javac 26` rather than assumed:

  - **A manifest under `META-INF/` cannot be read by an annotation processor at all.** javac's
    `CLASS_PATH` location skips archive directories whose names are not valid Java package
    identifiers: `Filer.getResource` throws `FileNotFoundException` with the JAR provably on the
    classpath, and javac's own file manager lists zero entries there even with `--add-exports`
    granted. The manifest therefore lives at `vibetags/manifests/<package>.json`, and
    `TransitiveGuardrailLifecycleE2ETest` repacks a fixture JAR under `META-INF/` to assert the
    conventional location stays broken — moving it back fails the build instead of silently
    disabling the feature.
  - **There is no supported way to enumerate the compile classpath.**
    `ClassLoader.getResources` sees the processor path, not the classpath, and returns nothing under
    the documented `annotationProcessorPaths` setup. Listing works only behind
    `--add-exports jdk.compiler/com.sun.tools.javac.processing=ALL-UNNAMED`, which a library may not
    demand of every consumer. Discovery is therefore driven by the packages the compilation actually
    imports, which also bounds the volume of inherited text structurally rather than by a filter
    applied afterwards.
  - **A processor is not invoked at all when nothing in the round matches its supported types.** A
    project that inherits all of its guardrails annotates nothing itself, so the feature would have
    appeared to do nothing. `getSupportedAnnotationTypes()` now returns `"*"` — but only for
    projects carrying the `.vibetags-transitive` marker, never by default.

  The tier a rule renders under is re-derived from its annotation on read rather than trusted from
  the manifest, so a JAR cannot claim the always-on tier for advisory advice.

  An annotation's attributes are ordered by name in both the manifest and the rendered output.
  `Class.getDeclaredMethods()` has no specified order and genuinely differs between releases — JDK
  26 reported `@AIContext`'s `focus` before `avoids`, JDK 25 the reverse — so leaving it as-reported
  made the same sources publish different manifests and regenerate different files depending on
  which JDK compiled them. Same class of defect, and the same fix, as `GuardrailModel` sorting its
  buckets rather than keeping `getElementsAnnotatedWith`'s unspecified order.
  `TransitiveManifestMemberOrderTest` pins it.

### Changed
- **A reactor module that inherits guardrails now contributes a region to the merged root, even
  with no annotations of its own.** Previously the root aggregated only modules whose own sources
  carried annotations. A module that imports an instrumented dependency genuinely has something to
  say about its own code, so it appears — carrying its inherited rules and nothing else. What has
  not changed is that `.vibetags-mirror` alone still creates no region: mirrored rules are scoped
  files, and they still never reach the aggregate. Visible in `example-multimodule/`, where the
  `tests` module now appears for exactly this reason.

### Fixed
- **Transitive guardrails did nothing under Gradle.** Gradle hands every annotation processor an
  `IncrementalProcessingEnvironment` rather than javac's own, and `Trees.instance` rejects anything
  that is not javac's. Discovery therefore reported `transitive.skip reason=trees-unavailable` and
  inherited nothing on every Gradle build — green, silent, and with the section simply missing from
  the generated file. Found by wiring the feature up in `async-test-lib`, which publishes and
  consumes with both build tools: Maven inherited two rules, Gradle inherited none from the same
  sources.

  VibeTags already had the answer. `SourcePositionResolver.treesFor` unwraps that same wrapper so
  `@AILocked` positions survive a Gradle build; the new reader called `Trees.instance` directly and
  the two drifted apart the moment the second one was written. Discovery now goes through
  `treesFor`, which is one call site instead of two implementations.
  `TransitiveGuardrailLifecycleE2ETest.aWrappedProcessingEnvironmentStillDiscoversManifests`
  compiles through a Gradle-shaped wrapper and fails when the unwrap is bypassed — it was written
  against the broken code first and reproduced it.
- **A split package no longer misattributes its second artifact.** The inherited-rule block grouped
  bullets under one header per package, so when two artifacts published rules for the same package
  the second rendered under the first one's coordinate — telling the reader a constraint came from a
  dependency that never made it. Grouping is now by package *and* origin. Reachable by combining
  `-Avibetags.manifest.dir` with classpath discovery, which run additively by design.
- **Check mode's documented guarantee is now precise.** It said "writes nothing"; it publishes
  dependency manifests into `CLASS_OUTPUT`, and has to. In a reactor that both publishes and
  consumes, one module's manifest is what the next reads off the classpath, so a check-mode run that
  skipped publishing leaves every consuming module inheriting nothing and reporting drift on a build
  where nothing is wrong. `CLASS_OUTPUT` is the compiler's own directory, which javac fills with
  class files regardless; the guarantee that matters — and that is unchanged — is that no file
  VibeTags manages in the project is touched.
- **The JSON reader rejects malformed numbers.** The scan accepted a character set rather than a
  grammar, so `-`, `.`, `--5`, `1.2.3` and `1e+e-.3` all parsed as numbers — in a parser whose
  stated contract is that anything malformed raises rather than being guessed at, reading documents
  from JARs the consuming build did not write.
- **Discovery no longer probes class names.** Candidate keys expanded every prefix of the raw
  import, so `import a.b.C` also looked up `a.b.C` — a name that cannot host a manifest, costing one
  guaranteed-miss classpath lookup per import in the project. Type and member segments are now
  dropped first, static imports included.
- **`AnnotationCollector.anyAnnotationsFound()` now counts inherited rules too.** It gates
  `hasNewRules`, which decides whether an *existing* generated file may be rewritten. Counting only
  local annotations meant a project whose guardrails all come from dependencies wrote its files
  exactly once and then refused every update with "no annotations found in this module, preserving
  existing rules" — so a dependency upgrade could never reach the file.

### Documentation
- **The `vibetags-usage` skill documents transitive guardrails.** `USAGE.md` and `PROCESSOR.md`
  gained the feature when it shipped; the packaged skill did not, so an agent answering "how do I
  use VibeTags" from the skill alone would have said package annotations do not exist. It now
  carries the publish/consume walkthrough, the thirteen annotations that accept
  `ElementType.PACKAGE`, and the four `-Avibetags.manifest.*` options.
- **`scripts/consumer-sweep.sh` can build a Gradle consumer that already mentions
  `mavenLocal()`.** The injection it used skipped any build file containing that string, and
  codekarta has one behind `if (project.hasProperty("useMavenLocal"))` — present in the text, off
  in the build. The sweep injected nothing and reported codekarta FAIL for a resolution error that
  said nothing about VibeTags. Gradle builds now get `--init-script` instead, which needs no edit
  to a consumer's file and leaves nothing to restore. `pluginManagement` is deliberately untouched:
  declaring one repository there removes Gradle's implicit `gradlePluginPortal()`, which broke
  codekarta's shadow plugin on the first attempt.
- **`DocumentationLinksTest` walked the build output it was running inside.** Its skip list
  filtered the results of `Files.walk` instead of pruning the walk, so it still descended into
  `build/`, `target/` and `.gradle/` while Gradle was writing there. A file that vanished between
  the listing and the visit surfaced as `UncheckedIOException: NoSuchFileException` and failed a
  test about links in documentation — red on CI, green everywhere else, and about nothing. It now
  prunes those directories in a `FileVisitor`, which checks exactly the same files and is faster.

## [1.1.1] - 2026-08-12

A patch release that changes generated output. Four renderers were dropping annotations they
already had formatting for, and `@AIIgnore`'s reason never reached a file at all. Projects using
any of the affected annotations will see new sections appear on the next build. No annotation,
option or public API changed.

### Fixed
- **`Platform.GEMINI_GRANULAR` had no arm in `PlatformRendererRegistry`.** `findRenderer` listed
  twelve of the thirteen `*_GRANULAR` constants by hand, so `getRenderer(GEMINI_GRANULAR)` threw
  `IllegalArgumentException: Unsupported platform`. Nothing ever failed, because
  `GuardrailContentBuilder` filters `*_granular` service keys out before the registry is asked —
  a latent crash one refactor away from the call site that stops filtering.

  Fixed by deriving the granular case from the platform's own name instead of listing it. That
  suffix already routes the content builder, so this reads an existing convention rather than
  inventing one, and constant fourteen needs no edit here. `PlatformRendererRegistryCoverageTest`
  now walks `Platform.values()` and fails on any platform the registry cannot answer for.
- **`@AIIgnore(reason = "...")` never reached any file.** `AIIgnoreFormatter` did not read the
  annotation at all, so the reason a developer wrote went nowhere on all 37 platforms. The
  exclusion itself rendered, which is what hid this: the file looked right and only the
  explanation was missing, and an exclusion without its reason is the one an agent cannot weigh
  and a reviewer cannot audit.

  The reason now renders wherever the platform's output is prose. The path-list platforms are
  deliberately unchanged — the fifteen `*_IGNORE` globs, `.aiexclude` and Mentat's JSON are
  machine-parsed and have nowhere to put a sentence.

  The annotation's *default* reason is not printed. It says "Excluded from AI context", which is
  what the section heading above the entry already says, so printing it would add a line of
  repetition to every entry in every project that never set one. The default is read from the
  annotation reflectively rather than copied into the formatter, so it cannot drift out of
  agreement.

  **This changes generated output** for anyone who wrote a reason.
- **Codex, Qwen, Open Interpreter and Aider silently dropped annotations they had formatting
  for.** `AGENTS.md` and `QWEN.md` were missing 17 of the 44 annotations, and the Open Interpreter
  profile and `CONVENTIONS.md` were missing 12 — everything added after `@AISecure`. The
  formatters carried hand-written arms for those platforms the whole time; the renderers just
  never called them. Annotate a method `@AISecureLogging` and it reached `.cursorrules` and
  `CLAUDE.md` and quietly did not reach `AGENTS.md`, with no warning anywhere.

  Cause is one shape repeated four times: each renderer hand-lists the buckets it walks, and the
  lists stopped being extended while the annotation set kept growing. Cursor and Windsurf had
  already grown a shared tail for the newer annotations; Codex and Qwen were never switched to it,
  and Interpreter and Aider grow theirs as `for` loops that were extended for the last five
  annotations but not the twelve before them.

  `AnnotationSections.newestAnnotationSections(Platform)` is now the single list, built per
  platform from `SectionCatalog`, and all four renderers take it. Codex's and Qwen's
  `SectionCatalog` overrides stop at `SECURE`, so the seventeen recovered sections use the shared
  default heading wording; Cursor and Windsurf output is byte-identical to before.

  **This changes generated output.** Projects using `@AICallersOnly`, `@AISandboxOnly`,
  `@AIMemoryBudget`, `@AIPure`, `@AIDomainModel`, `@AIExtensible`, `@AIInputSanitized`,
  `@AISecureLogging`, `@AIExplain`, `@AIPrototype`, `@AISunset` or `@AITemporary` will see new
  sections appear in `AGENTS.md`, `QWEN.md`, `CONVENTIONS.md` and the Interpreter profile on the
  next build; `@AIGenerated`, `@AILoadBearing`, `@AIBannedApi`, `@AIThreadAffinity` and
  `@AIKeepInSync` additionally appear in `AGENTS.md` and `QWEN.md`. That is the fix, not a
  side effect.

### Added
- **`RendererDropsNoSupportedAnnotationTest` — a platform may not drop an annotation it has
  formatting for.** For every platform and every annotation it asks the formatter directly
  whether it emits anything there, and if it does, requires the element to appear in that
  platform's rendered file. It is derived from `GuardrailAnnotations.ALL` and `Platform.values()`
  rather than a hand-written list, so annotation 45 and platform 38 are covered the day they land.

  The test it replaces was the reason the bug survived: `RendererBranchCoverageTest` hand-lists
  its fixture, and that list had 39 of the 44 annotations, silently missing `@AIGenerated`,
  `@AILoadBearing`, `@AIBannedApi`, `@AIThreadAffinity` and `@AIKeepInSync` — the five newest.
  A fixture that has to be remembered is one that stops being true.

- **`GuardrailModels`, a test fixture carrying all 44 annotations at once.** Annotation instances
  are reflection proxies rather than hand-written anonymous classes, so the fixture cannot drift
  from the annotation surface. Most renderer unit tests rendered `GuardrailModel.EMPTY`, which
  exercises the header and none of the 44 per-annotation branches.

- **Three gates over code the mutation report showed was unverified.** None of them fixes shipped
  output — all three subjects behave correctly today. What PIT showed is that nothing would have
  noticed if they stopped:

  - `CoreRulesEveryRuleFiresTest` — six validation warnings had no test at all. Searching the test
    tree for their message text returned nothing for `@AIKeepInSync`, `@AIGenerated`,
    `@AIBannedApi`, `@AISunset`, `@AIObservability` and `@AIRegulation`; deleting any of those
    `ctx.warn` calls left the suite green. Derived from `CoreRules.all()`, and checks both
    directions: a blank annotation must be reported, a filled-in one must not be. The second
    matters more in a build — a rule that warns on correct code is how a team ends up muting the
    whole processor.
  - `IgnoreFileHeaderNamesTest` — the fifteen `*_IGNORE` platforms share one renderer and differ
    only in one word of the header, taken from a fifteen-arm switch that nothing asserted. Twelve
    of those arms could return the empty string with no failure, so `# -specific exclusion list.`
    could have shipped, or Cody's file could have named Cursor.
  - `GranularRendererDropsNoAnnotationTest` — nineteen of `renderGranular`'s forty-four
    `appendToGranular` calls could be deleted outright without a failure. That is the aggregate
    renderer bug above, one file over, waiting for the next annotation to be added.

  Each was verified by breaking its subject deliberately and confirming it goes red: the
  `@AIKeepInSync` stanza suppressed, `@AIRegulation`'s warning suppressed, Cody's name emptied —
  4 failures across the 56 tests, green again on revert.

### Changed
- **The mutation workflow measured the fast test tier and reported it as the project's score.**
  `pitest-maven` parses surefire's configuration, which carries `<excludedGroups>` defaulting to
  `e2e`, so `mutation.yml` ran PIT against 77 of the repository's 132 test classes and scored the
  other 55 classes' code as untested. Seven classes were reported as having no coverage at all;
  they are covered, by tests PIT was never allowed to run. Measured on `main` over exactly those
  seven: 19% line coverage and 16 of 211 mutants killed without `-Pe2e`, 88% and 142 of 211 with
  it. The job now passes `-Pe2e`, as every other CI leg already did.

  The README badge moves from 56% to **80%** (3198 mutants, 2548 killed, 110 with no coverage,
  83% test strength), measured on this branch with the corrected command.

## [1.1.0] - 2026-08-11

A minor rather than a patch because this release adds three JVM languages and a CLI, none of
which changes the processor's behaviour for existing users. It also carries everything from
1.0.4, which was prepared on 2026-08-08 but never tagged or published — there is no
`v1.0.4` tag and no 1.0.4 on Maven Central, so consumers move from 1.0.3 straight to 1.1.0
and get both sets of changes.

### Verified
- **Every downstream consumer still builds against `main`, and a 1.0.4 load-test baseline says
  the work product did not move.** Both suites were run against the processor built from
  main @ 341b655 and installed locally, because 1.0.4 is not on Maven Central — the newest
  published release is 1.0.3, so the published artifact is not the code under test.

  **Consumer regression suite** (`scripts/consumer-sweep.sh`, all five repos):

  | repo | build | result | drift |
  |---|---|---|---|
  | `blindbean` | Maven | PASS | none |
  | `codekarta` | Maven + Gradle | PASS | none |
  | `common-license-lib` | Maven + Gradle | PASS | none |
  | `skill3` | Gradle | PASS | none |
  | `async-test-lib` | Maven + Gradle | PASS | none |

  Two of those results carry a caveat that belongs in the report rather than in a footnote.
  `common-license-lib` and `skill3` declare only `mavenCentral()` in their Gradle builds, so
  their first Gradle run failed to resolve an unpublished 1.0.4 and never reached `compileJava`.
  That is a publication artifact, not a regression: with `mavenLocal()` injected for the
  duration of the run — reverted afterwards, nothing committed — both build clean. Their real
  bumps target 1.1.0, since 1.0.4 was never published, and cannot be opened until 1.1.0 is on
  Maven Central.

  **Load-test baseline** (`load-tests/results/1.0.4/`), measured on JDK 26, i7-1260P, cap
  `-Dstress.max.classes=1000`:

  ![Allocation overhead, 1.0.3 vs 1.0.4](../load-tests/results/_plots/alloc-release-comparison-1.0.4.png)

  Measured back-to-back in one session, switching only `-Dprocessor.version`, 1.0.4 differs from
  1.0.3 by **-0.02 % at N=100, -0.24 % at N=500 and +0.35 % at N=1000**. Every one of those is
  inside the 0.6 % floor this harness reproduces at, so the claim is *no measurable allocation
  change*, not "identical" and not "0.35 % worse". That is the expected result — everything
  merged since 1.0.3 is an example consumer, a separate CLI module, or a guard inside the CLI,
  and none of it touches the processor's write path. A moving number would have been the finding.

  `OutputSize(B)` is byte-identical to 1.0.0-RC9 at every N (14 179 / 101 296 / 495 656 /
  988 897), which is the useful reading of the capture: the generated files did not change.

  **The wall-clock and JMH figures in this baseline are worse than noise and are marked as
  such.** Four of the six hot-path benchmarks came back with a confidence interval wider than
  their own score (`buildServiceFileMap` at 26.6 ± 41.6 µs/op, `writeFileIfChanged_largeWrite`
  at 4531 ± 4474). Read literally the table shows 1.0.4 roughly twice as fast as RC9 on four
  benchmarks; read honestly it shows two noisy afternoons. Nothing about processor speed may be
  taken from it. The one timing result that survives is the cache-hit ratio, because it is
  20x-200x rather than 2x: `cacheHit` holds 26-116 µs/op across all body sizes while `noCache`
  runs 534 µs/op at 1 KB to 23 283 µs/op at 1 MB.

  `ProcessorTaxStressTest` and `SignatureCaptureStressTest` were not run in this capture, and
  the baseline has no `processor-tax.txt` of its own. Skipped is recorded as skipped: the sweep
  cap leaves N=5000 and N=10000 unmeasured, which is the `Tests run: 13, Skipped: 4` in the
  surefire output.

- **Two long-standing claims in `load-tests/results/README.md` were false and are corrected.**
  Both were found by running the harness rather than by reading it.

  `OutputSize(B)` was documented as byte-identical across every release at every N
  (17 156 / 122 555 / 599 895 / 1 196 918). It held from 0.5.4 through 0.9.7, then moved at
  1.0.0-RC1 and again at 1.0.0-RC9 — the committed baselines say so, and have since RC1 was
  captured. A reader checking a new capture against the prose would have concluded the output
  had broken. The README now names the three eras and says to compare against the previous
  baseline file instead.

  The Windows `@TempDir` cleanup failure was documented as a standing caveat, with
  `concurrent.xml` reporting `errors=1` because `vibetags.log` is held open by the file logger.
  That is true of the 0.5.4-0.8.0 baselines and has not recurred since: 0.9.7, 1.0.0-RC9 and
  1.0.4 all report `errors="0"`. Left as written, it was an instruction to ignore a real failure
  the next time one appears.

### Fixed
- **The consumer sweep reported a generated pom as guardrail drift.** `codekarta` came back as
  `GUARDRAIL DRIFT in 1 file(s)` for `code-karta-cli/dependency-reduced-pom.xml`, which
  maven-shade regenerates from the POM on every build — so it echoed the `1.0.3 -> 1.0.4` bump
  the sweep had just made. The whole point of the drift column is to distinguish "the processor
  renders something new" from bookkeeping, and a false positive there costs a review round every
  release. `scripts/consumer-sweep.sh` now excludes it alongside `pom.xml`; the count on that
  same working tree goes 1 to 0.
- **The consumer sweep stopped after two repos and printed its completion footer anyway.**
  Gradle reads standard input, and standard input inside the loop was the heredoc feeding
  `while read` the list of repos — so the first Gradle build that ran to completion swallowed the
  remaining lines, and the sweep ended having covered `blindbean` and `codekarta`, then printed
  "Nothing was committed, pushed or opened" exactly as it does after a full run. Three of five
  consumers were never built and nothing said so. Every build now runs with `</dev/null`.
  Verified by rerunning the whole sweep: five rows out where the same command previously produced
  two.
- **The sweep reported FAIL for consumers that never compiled a line.** `common-license-lib` and
  `skill3` declare only `mavenCentral()` in their Gradle builds, which is correct for them and
  fatal when sweeping a version that has not been published — Gradle cannot resolve it from a
  repository it was never told about, so the build dies at dependency resolution. Reported as
  FAIL, that is an invitation to hunt a regression that cannot exist. The script now checks once
  whether the version is on Maven Central and, when it is not, adds `mavenLocal()` to such builds
  for the duration of the run, restores the file before anything counts the working tree, and
  names the injection in the notes column. Both repos now build clean against an unpublished
  version.
- **A second sweep of the same version failed on the one repo swept in a worktree.**
  `git worktree add -b` refuses a branch that already exists, and the branch outlives the
  worktree that `rm -rf` removes, so re-running the sweep reported `ERROR / worktree add failed`
  for `async-test-lib` without attempting its build. Now `-B`, matching what the non-worktree
  path has always done with `checkout -B`.

### Added
- **A `load-tests` skill.** The harness had a thorough README and no guidance on which of its
  numbers may be quoted, which is the part that actually decides whether a run means anything.
  `.claude/skills/load-tests/SKILL.md` carries the judgement: allocation is the metric to make
  claims from (ThreadMXBean, immune to a busy machine, reproduces to 0.6 %), wall-clock and JMH
  are not (identical builds have differed by up to 1.93x), N=10 is excluded from any comparison,
  the reported overhead is roughly 4x the processor's real cost because the `-proc:none` baseline
  charges javac's whole annotation-processing subsystem to VibeTags, and the one-method-per-class
  fixture is blind to anything that scales with a type's member count. It also pins the two
  mechanical traps that have already cost a capture: the JMH class filter is load-bearing (0.9.5
  has 18 benchmarks in a file every other release has 6 in), and `mvn dependency:tree` is the only
  proof that `-Dprocessor.version` reached the dependency.
- **Groovy support via joint-compilation stubs, and an honest answer for Scala and
  Clojure.** Language support for a JSR 269 processor is decided by whether the toolchain
  ever hands javac the annotations, so nothing in the processor changed — each language is
  a standalone example consumer plus a support matrix in USAGE.md. `example-groovy/` proves
  Groovy works like kapt does: groovyc's joint compilation generates Java stubs and
  Gradle's `javaAnnotationProcessing = true` (off by default) runs processors over them;
  the JDK 21 Gradle CI leg greps the generated files for the Groovy class. `example-scala/`
  asserts the *limitation* as carefully as the feature: scalac has no JSR 269 support, so
  its annotated Scala class compiles cleanly, is proven absent from the generated files by
  a negative CI grep (`! grep`), and the annotated Java neighbour in the same module is
  proven present — the supported pattern for Scala codebases. Clojure is documented as
  impossible in principle rather than unimplemented: no javac in the pipeline, and Clojure
  metadata annotations emit only CLASS/RUNTIME retention into bytecode, so a SOURCE
  annotation cannot even be expressed. Both new builds join `BuildVersionParityTest` and
  `set-version.sh`.
- **`vibetags-cli`: `init` and `doctor`.** The gap between "read the README" and "first
  generated file" was the opt-in model itself — the processor never creates files, and a new
  user's most common failure is compiling with nothing opted in and concluding VibeTags does
  nothing. `vibetags init --platforms claude,cursor` creates exactly the named opt-in files
  (empty, directories for `*_granular` keys) and refuses unknown keys before creating
  anything; `vibetags doctor` reports build-tool wiring, active platforms, the AGENTS.md
  pointer rule, and `VIBETAGS-START`/`END` marker balance, exiting 1 when a finding needs
  action. The platform keys, paths and marker strings come from `vibetags-processor` at
  runtime (`ServiceRegistry.optInKeys()` is new for this), so the CLI cannot drift from the
  processor — the alternative was a second hand-maintained platform list, which is the exact
  failure mode this repository keeps tests against. Published as
  `se.deversity.vibetags:vibetags-cli` (same version, in the BOM), runnable via
  `jbang se.deversity.vibetags:vibetags-cli:<version> init --list`. 15 tests in
  `vibetags-cli/src/test`, run on the Linux, Windows and macOS CI legs; deploy step added to
  `publish.yml`. The full generation-capable CLI remains deliberately unbuilt — see the
  decision note in `docs/CONCEPT_PLUGIN.md`.
- **Kotlin support via kapt, documented and asserted in CI.** The processor always was plain
  JSR 269, so it ran under kapt in principle; nothing proved it, and nothing told a Kotlin
  user how to wire it. `example-kotlin/` is a standalone Gradle (Kotlin DSL) consumer —
  `kotlin("kapt")`, the processor on the `kapt` configuration, `vibetags.root` passed
  explicitly because kapt's working directory is a Gradle worker dir, not the project. The
  JDK 21 Gradle CI leg builds it and greps the regenerated `CLAUDE.md` / `.cursorrules` for
  the annotated Kotlin elements, so "Kotlin works" is now a gate rather than a claim. README
  and USAGE.md gained the setup snippet plus the two stub-inherited limitations: method-body
  annotations are invisible (stubs have no bodies), and `.vibetags-locks` positions would
  describe the stub, not the `.kt` file. KSP remains unsupported — it does not run JSR 269
  processors.

## [1.0.4] - 2026-08-08 — prepared, never published; shipped as part of 1.1.0

### Fixed
- **`.vibetags-locks` recorded absolute source paths, so a committed report differed on every
  machine.** The `file` field carried whatever directory the repository happened to sit in
  (`C:/dev/private/vibetags/example-multimodule/core/src/...`), which is a permanent diff for anyone
  who commits the report and useless to any tool reading it on another checkout. Paths under the
  VibeTags root are now relative to it (`core/src/main/java/...`); anything the root cannot claim —
  a generated source, another drive, an in-memory JSR 199 unit — is still reported verbatim rather
  than turned into a `../../` chain. The bundled locked-files Action already normalised absolute
  paths to relative and matched either form, so this tightens what it receives rather than changing
  what it accepts. `LocksReportEndToEndTest.locksReport_recordsPathsRelativeToTheRoot` pins it,
  written red first against a real on-disk source (an in-memory one never had a path to bake in).
  Consumers who commit `.vibetags-locks` will see it rewritten once on the next build. That also
  unblocked the `git status --porcelain` CI gate on `example-multimodule/`, added in the same
  change: it is the gate that would have caught the cold-reactor sweep below, and it could not
  exist while the report differed on every runner.
- **A cold reactor build deleted every other module's scoped rule files.** On a fresh clone,
  `mvn -B -pl core clean compile` in `example-multimodule` removed 256 tracked rule files and
  exited 0. `.vibetags-mod-*` sidecars are gitignored, so after a clone the exclusion list a module
  round builds from them is empty of every sibling, and `cleanupAll` treats each sibling's
  committed file as an orphan. A full reactor hid it: the files were deleted mid-build and
  rewritten by a later module before the end, leaving a clean diff and one warning
  (`removed 32 scoped rule file(s) ... while writing only 1`) that had been in CI on `main` for
  some time. `DestructiveRewriteWarner` worked exactly as designed; the message was read as noise.
  A reactor module round now sweeps nothing at the shared root, keeping only its own directory
  (`ModuleOutputWriter`) and its own mirrors (`cleanupMirrored`, already scoped that way).
  Counting sidecars was tried first and is not sufficient — the sweep merely moves to reactor
  module 3, which sees two siblings and still not the fourth. The cost is a genuinely orphaned root
  rule file surviving until the root compiles, which is the trade already documented for an emptied
  module's last contribution. `DestructiveRewriteWarningTest.coldReactorModule_withNoSiblingSidecars_leavesTheOtherModulesRulesAlone`
  pins it, written red first. Issue #383.
- **Three Error Prone `VoidUsed` warnings in `MethodBodyGuardrailScanner`.** The body scanner
  passed its always-null `Void p` through to `super.visitMethod`, `super.visitClass` and
  `super.visitAnnotation` instead of a `null` literal. They arrived with the scanner in 1.0.3 and
  falsified the claim in `vibetags/pom.xml` that the build emits zero Error Prone warnings, which
  is the property that makes the next one visible. No behaviour change: `p` is `Void` and is only
  ever null.
- **Every Maven module warned `location of system modules is not set in conjunction with
  -source 21` when built on a JDK newer than 21.** `<source>/<target>` compiles against the
  *running* JDK's API while stamping class-file version 21, so a JDK 26 build could link a method
  that does not exist on 21 and fail there at runtime. CI builds 21, 25 and 26, so two thirds of
  the matrix carried the risk. Replaced with `<release>21</release>` (`maven.compiler.release` in
  `vibetags-parent`, plus the six poms that cannot inherit it). Error Prone still runs under
  `--release`, verified by the `VoidUsed` warnings above firing before they were fixed. The Gradle
  builds needed no change: Gradle already infers `--release` when `sourceCompatibility` equals
  `targetCompatibility`.

## [1.0.3] - 2026-08-07

### Fixed
- **A failed compilation could rewrite guardrail files, sidecars, and the write cache.** The
  final-round handler never consulted `RoundEnvironment.errorRaised()`, so a build failed by a
  peer annotation processor (or by a generated source that does not compile) still ran the full
  generate phase: committed guardrail files were rewritten from a possibly incomplete annotation
  set, the module sidecar was overwritten with that shrunken view, orphan cleanup could delete
  granular rule files, and a fingerprint was recorded for a compile that never succeeded. The
  final round now leaves every artifact untouched when errors were raised, says so in a NOTE, and
  logs `round.skip reason=error-raised`. `ErrorRaisedRoundGuardTest` pins it — written red first,
  it showed a hand-authored CLAUDE.md gaining a generated block from a failing build.
- **Changing `-Avibetags.project` or `-Avibetags.module` was silently swallowed by the
  fingerprint short-circuit.** The build fingerprint covers annotations and active services but
  neither option — yet the project name is the llms.txt H1 and the module override names the
  region a reactor merge files the module under. With unchanged annotations the short-circuit
  matched and skipped the generate phase, so llms.txt kept the old project name until some
  unrelated annotation edit regenerated it. The options are now bound as a run context
  (`# context: <hex>` in `.vibetags-cache`, `WriteCache.bindContext`); a stored fingerprint
  recorded under a different context reads as absent and the build regenerates. Implemented in
  `WriteCache` and `init()` because the fingerprint check itself lives in the step-order-locked
  `generateFiles()`. `FingerprintShortCircuitTest` gained both non-skip cases, red before the fix.

### Added
- **Overriding an `@AILocked` concrete method now draws a compile-time WARNING**
  (`LockedOverrideRule`). SOURCE retention plus no `@Inherited` means a lock never follows an
  override: the generated guardrail files mention only the locked original, so the replacement
  logic could be rewritten unseen. The rule is deliberately narrow — abstract locked methods
  (implementing them is the intended use) and overrides that carry `@AILocked` themselves stay
  quiet — and only same-compilation overrides are visible at all, which
  `docs/ANNOTATIONS.md` now states as a boundary. `LockedOverrideValidationTest` pins all three
  shapes, red-first.
- **Guardrail annotations inside method bodies now warn instead of silently doing nothing**
  (`MethodBodyGuardrailScanner`). JSR 269 sees declarations, not statements: `@AILocked` on a
  local class or an anonymous class member never reaches `getElementsAnnotatedWith` — the
  probe test showed it produces no entry, no validation, no diagnostic, nothing. The element
  model cannot fix that, but the javac Tree API can see it, so each body-scoped guardrail is
  reported as a WARNING anchored at the annotation. Best-effort: units are scanned only when
  they import the annotations package, and a compilation whose *only* guardrails sit inside
  bodies never invokes the processor at all (the declaration-scoped round universe —
  `LocalAndAnonymousElementsEndToEndTest` pins that boundary too, so nobody mistakes it for a
  regression later).

### Fixed
- **Hand-authored prose quoting the generated header line could be eaten on regeneration.**
  `stripLegacyVibeTagsBlock` and the legacy-upgrade branch matched
  `# Generated by VibeTags | …` with a bare `indexOf`, so a marker file whose prose cited the
  full header treated everything from the citation onward as a legacy generated block — and a
  marker-less hand file containing the citation was replaced wholesale by the legacy upgrade.
  This is the header-citation twin of the marker-in-prose corruption fixed earlier
  (`indexOfMarkerLine`); the header now gets the same line-anchored matching. Two new
  `MarkerInProseTest` cases showed both data-loss shapes red before the fix.
- **`.vibetags-locks` lost every line range under Gradle.** `Trees.instance` rejects Gradle's
  incremental-processing `ProcessingEnvironment` wrapper, so `SourcePositionResolver` silently
  degraded to no positions on every Gradle-run javac build and the locked-files Action fell back
  from line-range to file-level enforcement. The resolver now reflectively unwraps the decorator
  (delegate field, then `delegate()` accessor — each step best-effort) before giving up.
  `WrappedProcessingEnvironmentTest` gained a positions assertion that fails without the unwrap.
- **Two javadoc safety claims about hash collisions were wrong in direction.**
  `BuildFingerprint` and `WriteCache.fingerprint` both claimed a collision could only skip
  byte-identical work; in fact a collision between the previous and the changed input makes the
  cache skip a real update, and the size+mtime checks guard only against on-disk drift. The
  accepted-risk argument lives in `ContentHash`; the two wrong restatements now tell the truth.

### Changed
- **Pair-rule diagnostics anchor at the conflicting annotation's mirror.** A contradiction
  warning used to point the IDE caret at the whole declaration; it now points at the annotation
  the message is about, which is the line the fix touches. Falls back to the element under
  mocked environments. `AnnotationMirrorAnchorTest` pins the line number.
- `docs/PROCESSOR.md` claimed the universal `@SupportedAnnotationTypes("*")` and promised that
  Gradle re-runs the aggregating processor only when annotations change. The processor actually
  claims `se.deversity.vibetags.annotations.*`, and Gradle's incremental-processing contract
  limits aggregating processors to `CLASS`/`RUNTIME` retention annotations — VibeTags annotations
  are `SOURCE`, so incremental behaviour must not be assumed. Both sections now state what the
  code does, including the consequence that removing the last `@AI*` annotation stops
  regeneration and check mode alike.

## [1.0.2] - 2026-08-07

### Fixed
- **`scripts/set-version.sh` could silently bump an unrelated third-party dependency pin that
  happened to equal the outgoing VibeTags version.** The parent POM edit was a blanket
  `sed -i "s/$OLD/$NEW/g"` over the whole file, not scoped to `<revision>`. `jspecify.version`
  had been pinned at `1.0.1` — the same string as the pre-1.0.2 VibeTags release — so bumping to
  1.0.2 quietly rewrote it to `1.0.2` too, in both `vibetags-parent/pom.xml` and the mirrored
  literal in `vibetags/build.gradle`. Caught during 1.0.2 release prep while investigating the
  untracked-file trail left by the test-isolation bug below, not by any gate —
  `BuildVersionParityTest` only checks that every VibeTags coordinate agrees with `<revision>`,
  so a wrong-but-consistent jspecify version passes it. The script now edits `<revision>` in
  isolation via a scoped tag match, and the two `build.gradle` files it must still hand-edit go
  through a second scoped helper that only touches `version = '...'` and
  `se.deversity.vibetags:<artifact>:<version>` coordinates, leaving any other pinned dependency
  on that line alone.
- **`ValidationRuleUnitTest`'s in-process compile ran the real `AIGuardrailProcessor` with no
  `-Avibetags.root`, so it wrote into the actual working directory instead of an isolated temp
  dir.** Every other test that compiles real sources through the processor
  (`AnnotationValidatorArchitectureTest`, `AIGuardrailProcessorProcessTest`, ...) passes
  `-Avibetags.root=<tempDir>`; this one did not. The processor's file-presence-is-the-opt-in
  invariant means it never creates an opt-in file that does not already exist, but any opt-in
  file that *does* exist in `vibetags/` at test time — `CONVENTIONS.md`,
  `gemini_instructions.md`, `.github/copilot-instructions.md`, and the rest — got silently
  overwritten with the test's `com.example.blank.BlankForbidden` fixture content on every
  `mvn test`. Fixed by threading a `@TempDir` through both call sites of `compileAndCollect` and
  passing it as `-Avibetags.root`, matching the existing pattern.

- **A module's sidecar could be dropped from a parallel reactor build when a rename lost a race
  for more than 275 ms.** `ModuleSidecar.save()` writes a temp file and renames it over the live
  sidecar; on Windows that rename fails while anything else holds the target open, so it retries.
  The retry schedule was 10 attempts of 5 ms × attempt — 275 ms in total — and that was not enough:
  `ModuleSidecarAsyncTest` failed in 6 of 13 full-suite runs, and the failure in production is a
  module's guardrails silently missing from the merged output for that build.

  Instrumenting the retry loop over five suite runs showed why. Of roughly 1057 renames per run,
  985-1004 succeeded on the first attempt and the rest tailed off through attempts 2-9 — successes
  at attempts 8 and 9 appeared in runs that passed, so the old budget sat directly on top of the
  tail. Nothing succeeded at attempts 4, 5, 8, 9 or 10 in the first probe run while a give-up still
  occurred, which says a blocker is either gone within ~15 ms or holds far longer than the whole
  budget: the signature of a virus scanner, not of a sibling's `readAll()`.

  The schedule is now 15 attempts backing off exponentially (5, 10, 20, 40, 80, 160, then 300 ms)
  for a nominal 2.7 s, with each wait jittered into `[half, full]` so modules retrying in lockstep
  spread out instead of re-colliding with the same reader sweep. 8 of 8 full-suite runs passed
  afterwards, against 6 failures in the 13 before it. This is a probabilistic race, so that is
  evidence rather than proof — but the budget is now roughly ten times the blocker that was
  actually observed. `ModuleSidecarResilienceTest` pins the budget and the ride-out past the old
  cap; both fail against the previous schedule.

### Changed
- **`mvn test` is now a fast local loop; CI runs the full suite with `-Pe2e`.** The suite had one
  tier, so the cheapest local check cost the same as the most expensive: 131 classes, 1484 tests,
  ~70s wall clock, of which 52 classes accounted for 599.66s of the 704.15s spent. Those 52 now
  carry `@Tag("e2e")` and are skipped by default, taking `mvn test` to 80 classes / 910 tests / 35s
  — with about 10s of that being compile and JaCoCo rather than tests. `mvn test -Pe2e` runs
  everything (132 classes, 1486 tests, 61s) and every CI leg that runs tests passes it, so nothing
  merges without a full run.

  The split is by measured cost, not by name: `NewAnnotationsV4EndToEndTest` takes 0.01s and stays
  local, `AIGuardrailProcessorUnitTest` takes 13.71s and does not. 21 fast-tier classes still drive
  `javac` through `ProcessorTestHarness`, so the processor round-trip is genuinely covered locally;
  the write cache, fingerprinting, reactors, mirroring and the async stress loops are not, and need
  `-Pe2e`.

  Two things keep this from rotting into the `-Drun.integration.tests=true` gate that was dropped in
  2026-04 for gating nothing. `TestTagVocabularyTest` fails the build on a misspelled tag or when
  `pom.xml` and `build.gradle` stop excluding the same one. And naming a test explicitly overrides
  the filter in both build systems — without that, `mvn test -Dtest=WriteCacheProcessorIntegrationTest`
  printed `Tests run: 0` and `BUILD SUCCESS`, which is the silent-green failure the split exists to
  avoid rather than create.

  The `build-maven`, `cross-platform` and `build-gradle` legs each used to run the whole suite twice
  (once inside `install`/`build`, once in a dedicated step). The install pass now runs the fast tier
  and the dedicated step runs `-Pe2e`, so coverage is unchanged and each leg does strictly less work.

## [1.0.1] - 2026-08-06

### Fixed
- **Granular rule files at a reactor root are merged across modules instead of overwritten
  ([#365](https://github.com/PIsberg/vibetags/issues/365)).** A role declared in a reactor-root
  `.vibetags-roles` routes on the element's package, not on the module it lives in, so one role
  routinely matches classes in several modules — and all of them resolve the same output path. Each
  module's compile wrote the whole file and replaced the previous module's content: only the module
  that happened to compile last kept its guardrails. Reported on a three-module reactor where
  `.gemini/rules/` held **one module of three**, and an `@AICore` marked *critical* (nothing may
  throw out of `premain`, an exception there aborts JVM startup) was absent from the scoped rules
  entirely while still appearing in the aggregate `GEMINI.md` — so the guardrail existed and never
  reached the tool that loads rules on file open. Which module won depended on which modules
  recompiled, so an unrelated one-module edit also produced a spurious diff in a generated file.

  Granular files now merge the way the aggregate files already did. Each compilation records its
  contribution to every rule file it writes — the frontmatter globs and the rendered body — in its
  own sidecar; the write assembles the file from every module's contribution, wrapping several
  modules in the same `VIBETAGS-MODULE` sub-markers the aggregates use and unioning their globs. A
  lone contributor's body is used verbatim, so single-module output is byte-for-byte unchanged. The
  same merge covers two source sets of one module, at the reactor root and in a module's own nested
  rules directory. A sidecar written by an older processor carries no contributions and falls back
  to the previous behaviour rather than failing.

  `example-multimodule` now routes its `core`, `engine` and `cli` classes into one root role file,
  and CI asserts all three modules survive and that rebuilding a single module leaves the file
  byte-identical.

- **The documentation described a test gate that has not existed since April.**
  `-Drun.integration.tests=true` stopped gating anything when the integration tests became
  self-contained (commit `e6a6aba`, 2026-04-07), but CLAUDE.md, `docs/TESTS.md`, `docs/WORKFLOW.md`
  and `docs/ARCHITECTURE.md` still documented the flag, and two of those claimed the end-to-end
  tests read `example/` output; they compile fixture sources in-memory via `ProcessorTestHarness`.
  Verified by running `AIGuardrailProcessorIntegrationTest` with and without the flag: all 23 tests
  execute either way.
- **Doc counts and phantom entries corrected against ground truth.** `DESIGN.md` was listed as a
  generated platform file, and `DesignMdEndToEndTest` / `GuardrailContentBuilderLazyAllocationTest`
  as tests; none exist in the source tree. `docs/LOAD-BEARING.md` said "50+ AI platforms" where the
  test-pinned count is 37; `docs/ARCHITECTURE.md` said 33 internal helper classes (measured: 24
  top-level, 129 with subpackages) and a 424-test total (measured: 1484); two per-class test counts
  were stale. README's build-from-source section now installs `vibetags-annotations` before
  `vibetags`, without which its own commands fail on a clean checkout; reproduced before fixing.
  `SPEC.md` is marked as a historical design document.

### Added
- **CLAUDE.md links the rest of the map.** The always-loaded entry point now points at README's
  test-enforced project facts, `docs/WORKFLOW.md`, `docs/RELEASING.md`, `docs/CHANGELOG.md` and
  `docs/vibetags-in-practice.md`; none of them were reachable from it before, and an agent that
  starts from CLAUDE.md had no path to the counts the build actually pins.
- **`docs/DEPENDENCIES.md`: every third-party artifact, and why.** Split by what it costs a
  consumer. Three artifacts reach the consumer's annotation-processor path (jspecify, slf4j-api,
  logback-classic) and `vibetags-annotations` has none at all; everything else is test or build
  scope and never leaves the repository. The document names the parent property that holds each
  version rather than restating the number, and records the versions deliberately not taken, so the
  next sweep does not re-derive that slf4j 2.1.0-alpha1, maven-compiler-plugin 4.0.0-beta-4 and
  surefire 3.6.0-M1 are prereleases.
- **`BuildVersionParityTest` now checks Gradle's PMD `toolVersion`.** It is not a dependency
  coordinate, so the existing parity check never saw it, and it had already drifted:
  `vibetags-annotations/build.gradle` sat on PMD 7.24.0 while the parent and `vibetags/build.gradle`
  were on 7.26.0, which is two modules analysed by two rule sets.

### Changed
- **CI: the two "Run Integration Tests" steps are gone.** They passed
  `-Drun.integration.tests=true`, which has gated nothing since 2026-04, so each step re-ran the
  exact suite the "Run Unit Tests" step before it had just finished. Coverage is unchanged: the
  Maven and Gradle jobs still run the full suite once each.
- **async-test-lib 1.7.0-RC8 → 1.7.1.** The RC line's GA and its follow-up are on Maven Central as
  of 2026-08-06 (verified against `maven-metadata.xml` on repo1.maven.org, the check the previous
  sweep documented), so the "deliberately not taken" entry in `docs/DEPENDENCIES.md` is gone with
  the pin.
- **Dependencies:** ArchUnit 1.4.2 → 1.5.0, SnakeYAML 2.5 → 2.6, maven-shade-plugin 3.5.2 → 3.6.2,
  exec-maven-plugin 3.2.0 → 3.6.3, spotbugs-maven-plugin 4.10.2.0 → 4.10.3.0, pitest-maven 1.25.8 →
  1.25.9, pitest-junit5-plugin 1.2.2 → 1.2.3, cyclonedx-maven-plugin 2.9.2 → 2.9.3, and PMD 7.26.0
  in `vibetags-annotations/build.gradle`, which the parent had declared since 1.0.0-RC8. Verified by
  the full Maven build (1465 tests) and both Gradle builds.
- **CI no longer builds async-test-lib from a git tag.** Four jobs cloned
  `github.com/PIsberg/async-test-lib` at `v1.7.0-RC5` and ran `mvn install` on it before every
  build. The artifact has been on Maven Central all along, so those four jobs were paying for an
  artifact Maven then resolved from Central anyway; the tag had also been left at RC5 when the
  dependency moved to RC8, and one of the clones failed transiently and reddened an unrelated PR.
  Verified by resolving 1.7.0-RC8 from Central into an empty local repository.

## [1.0.0] - 2026-08-04

### Added
- **`USAGE.md` documents the two silent ways to get nothing generated.** A new Troubleshooting
  section covers JDK 23+ no longer running class-path annotation processors, which turned a
  `provided`-scope `vibetags-processor` into a no-op with no error and no warning in a real
  consumer project (`<proc>full</proc>` or the recommended `<annotationProcessorPaths>` setup
  restores it), and incremental builds with no stale sources never starting `javac`, which
  leaves a freshly opted-in file empty until a clean or touched-source compile. The README's
  installation section gained the JDK 23+ note beside its existing `annotationProcessorPaths`
  caveat.
- **The five aggregate-granular pairs claim is derived, not asserted (#356).**
  `DocsGranularPairsClaimTest` reads the pair count and directory list from
  `GranularIndexSection` and fails `PLATFORMS.md` or `LOAD-BEARING.md` when either disagrees.
  It catches the exact drift #355 fixed: the docs said four platforms while the code gated
  five.

### Changed
- **PIT mutation testing runs on demand only.** It moved out of `build.yml` into its own
  `mutation.yml`, whose sole trigger is `workflow_dispatch`. The job was the longest leg in CI and
  carried `continue-on-error: true`, so no score it produced could fail a build — every push paid
  for a number nothing acted on. The standalone workflow drops `continue-on-error`: when someone
  asks for the run, a failure should read as one. Nothing about the `mutation` Maven profile
  changed, so `mvn -B -Pmutation test-compile org.pitest:pitest-maven:mutationCoverage` still works
  locally and from a dispatched run.
- **Every published pom carries the complete MIT license block (#357).** The parent's existing
  declaration gained `distribution=repo` and the four managed poms inherit it; the five
  standalone example roots that cannot inherit each received the full block, and both
  publishing Gradle builds now emit `distribution=repo` in their publication poms. Verified
  through the effective pom of a managed pom and a reactor child, the flattened deploy pom,
  and the Gradle-generated publication pom.

### Fixed
- **The Generating-files NOTE reports the resolved active-services set (#356).** With an
  aggregate and its granular directory both opted in (`CLAUDE.md` plus `.claude/rules/`), the
  NOTE counted only the aggregate content map and claimed one active service while
  `vibetags.log` correctly said two. It now reports the same resolved set the log uses,
  sorted. `ActiveServicesNoteTest` pins the message and failed red against the old one.
- **A Trees-API failure is named instead of `null` (#356).** Under Gradle compiler workers a
  classloader failure carries no message, so `@AIArchitecture`'s unchecked-layering note
  rendered `Trees API not available: null`. The reason now falls back to the throwable's type
  name and states that `cannotReference` was not checked this round.
  `ArchitectureRuleReasonTest` covers message, null and blank.

## [1.0.0-RC10] - 2026-08-03

### Added
- **Every example demonstrates all 44 annotations, and the README says where each one goes.**

  `example-all-tiers/` went from 20 annotations to all 44 while keeping the structure it exists to
  show, and `ExampleCoverageTest` now holds all four example projects to the full set, so an
  annotation added without an example fails the build.

  The README gained a 44-row reference: what each annotation can be attached to, which attributes
  have no default, and whether its guardrail stays in the always-loaded aggregate or moves to a
  scoped file. `AnnotationReferenceTest` derives all three columns from the code — `@Target` by
  reflection, required attributes from members with no default, and the tier by reading back which
  buckets the indexed renderer keeps inline. The tier column is the one worth deriving: "safety" is
  not a property of an annotation, it is whichever buckets survive the aggregate collapsing to an
  index, so moving one in the renderer now fails the README rather than quietly leaving it
  describing a split that no longer happens.

- **Opting a scoped-rules directory in and back out again is now tested, both directions.**

  Tier 3 is controlled like every other output: the directory's presence is the opt-in. Opting *in*
  fails loudly if it breaks, because the rule files are simply absent. Opting *out* fails silently,
  and into the shape that looks correct — a smaller `CLAUDE.md` still carrying an index that points
  at a directory nobody has, leaving those guardrails in neither place.

  `ScopedRulesOptInOptOutEndToEndTest` drives both transitions over `example-all-tiers/billing`'s
  own sources, so it also fails if that example stops exercising all three tiers. It covers the
  collapse actually shrinking the aggregate, the safety buckets surviving it, opting out restoring
  the detail and dropping every reference to the directory, opting out holding across two further
  builds, and deleting a single rule file while still opted in regenerating it byte for byte.

- **International characters in annotation values are proven, not assumed.**

  A guardrail reason is prose, written in whatever language the team works in, and
  "Får inte loggas enligt GDPR §9" is worthless to an agent if it arrives as "F?r inte loggas".
  `InternationalCharactersEndToEndTest` drives a real compile with Swedish, German, French, CJK,
  Japanese, Cyrillic, Greek, Arabic, Hebrew, emoji (surrogate pairs, outside the BMP) and combining
  marks, then reads them back out of the XML-shaped aggregate, JSON parsed with a real parser, TOML,
  the base64 sidecar round trip between two modules, a file-backed source so the compiler's own
  decoding is exercised, and the raw bytes on disk.

  Escaping is asserted separately from survival, because an escaper must act on `< > & " '` and
  leave everything above U+007F alone; asserting both together lets one defect hide the other.

- **The cross-module merge records which branch it took.**

  It chooses between publishing the compiling module's own rendering and publishing the merged view
  of every module. Both are well-formed documents and the wrong one differs only by the siblings it
  is missing, which is what the JSON/TOML freeze below was and why it lasted. Every path now emits
  its reason and every `.skip` carries one, so `contributions=4` answers "did my sibling's rules
  make it in?" and `bodies=0` on a `sidecar.save` names the failure directly.

  The diagnostic channel was also unreachable from any example — nothing passed
  `-Avibetags.log.level` — so neither this logging nor the writer's existing events could be seen by
  anyone following the docs. All four example poms now wire it, defaulting to `INFO`.

- **All four examples verify their committed guardrails, and every documentation link resolves.**

  `example-multimodule-indexed` was building with a plain `compile`, so drift in it was invisible;
  it now runs check mode. `example/` cannot use check mode — its job empties the config files and
  regenerates them, so check mode would compare the fresh tree against itself — and instead
  compares against git, which additionally proves a from-empty regeneration reproduces exactly what
  is committed.

  `DocumentationLinksTest` checks every relative link and fragment across 738 Markdown files. Eight
  were dead: two table-of-contents entries pointing at renamed headings, a fragment naming a section
  that has never existed, a `LICENSE` and a workflow linked as though `docs/` were the repository
  root, and two benchmark plots whose relative path was one directory short, so images committed
  since 0.7.1 had never once rendered.

- **The release script rewrites every file that states the version.**

  `example-all-tiers/pom.xml` was checked by `BuildVersionParityTest` but never written by
  `scripts/set-version.sh`, so the documented release procedure failed partway through. `README.md`
  and the usage skill were checked by nothing, so a GA cut with that gap would have shipped eleven
  install snippets telling every new user to depend on a release candidate.

  `ReleaseScriptCoverageTest` derives the list instead of trusting it: any tracked file stating the
  current version must either appear in the script or be recorded as historical with a reason. The
  changelog, the benchmark results and the version-sort-order examples are recorded — a blanket
  search-and-replace would have claimed this release shipped every past change and that
  measurements were taken on versions that did not exist when they were run.

- **`example-all-tiers/`: all three tiers at once, and a class annotated at every level.**

  The tier model was documented in a table and demonstrated one slice at a time — `example/` shows
  Tier 3 at a single-module root, `example-multimodule/` shows Tier 1 merged plus Tier 2,
  `example-multimodule-indexed/` shows an indexed Tier 1 plus Tier 3. Nothing showed them composing,
  which is the arrangement the README actually recommends for a reactor.

  A two-module reactor now turns on all three: an indexed Tier-1 root, a Tier-2 `CLAUDE.md` in each
  module, and Tier-3 scoped rules grouped by role through `.vibetags-roles`. The generated root is
  the argument for the layout — six safety buckets inline, two pointers, and nothing else.

  `InvoiceController` carries a guardrail at **every level a guardrail can attach to**, which no
  other example does in one class: type, instance field, method, and method parameter. The parameter
  case is the interesting one, since `renderInvoice(java.lang.String,java.lang.String)#customerNote`
  is the finest addressing VibeTags produces and the one a hand-written rules file cannot express at
  all.

  CI asserts the split rather than just that the files exist: the six safety buckets are inline at
  Tier 1 and no verbose bucket is, each module's Tier-1 pointer names both lower tiers, neither
  Tier-2 file mentions the other module, every Tier-3 file is role-grouped and carries `paths:`
  front-matter, and the parameter-level rule is present. Verified by deleting
  `.vibetags-root-index` and watching it fail with "Tier 1 embedded a verbose bucket that belongs in
  Tier 3: contextual_instructions". The example also runs check mode, so its committed guardrails
  cannot drift from its annotations.

- **Lifecycle coverage for the second compile, and check mode wired into an example.**

  Everything was tested at the moment a guardrail is *created*. What happens afterwards — an
  annotation's value edited, an annotation deleted, a platform opted out of — was covered only for
  removal in a single module. Those are the cases that fail quietly: the file is regenerated, it
  looks plausible, and the stale half is invisible unless you knew what used to be there.

  `GuardrailLifecycleEndToEndTest` drives real second compiles for each. The opt-out case is the one
  that had nothing at all behind it, despite being the load-bearing invariant of the design —
  "file presence is the opt-in, and deleting one deactivates that platform permanently". The nearest
  existing test deleted `.cursorrules` and asserted it came *back*, which was true only because its
  harness re-creates every opt-in file before compiling.

  It also pins the documented limitation rather than pretending it away: emptying a module of
  *every* annotation leaves its last contribution in the merged files until its `.vibetags-mod-*` is
  deleted. That is deliberate — the same guard stops a module compiled without annotations from
  wiping everyone else's — so it is written as a passing test of current behaviour, with the
  documented escape hatch exercised, so changing it later is a deliberate act with a failing test to
  update.

  `example-multimodule` now wires check mode the way a consumer would (`-Avibetags.check=true`,
  off by default), and CI runs it. That is the honest answer to "how do I test my guardrails" — not
  a test you write, but a flag that makes the compiler check them. It also closes a gap in this
  repository: editing an annotation in an example and forgetting to commit the regenerated file
  previously went unnoticed, because CI only ever ran a plain `compile`.

  **It immediately earned itself.** Running it caught that the JSON/TOML fix below was incomplete:
  the sidecar-population block is copied in both `generateFiles` and `checkFiles`, and only the
  first was fixed, so check mode reported drift on a tree a real compile had just produced. The two
  copies now share one method — the same fate, and the same remedy, as the merge block that carries
  a comment about having drifted before.

### Changed
- **The published javadoc documents the API rather than the internals, and the next gap is fatal.**

  The javadoc jar documented every class in the processor module and warned on most of them. That is
  two problems in one artifact: it invites a consumer to bind to classes that are free to change
  every release, and the noise is why nobody noticed the API itself was undocumented.
  `processor.internal` is the compiler-facing half, which `ArchitectureRulesTest` polices precisely
  because it carries no stability promise, and `processor.model` is the compiler-free data layer the
  renderers read. Neither is called from outside, and both are now excluded from the published
  artifact.

  What is left is documented: `SourceLocation`'s three record components,
  `AIGuardrailProcessor.writeFileIfChanged`, two deprecated delegates missing `@param`/`@return`,
  and `VibeTagsLogger.shutdown(Path)`. `doclint=all` with `failOnWarnings` makes a regression a
  build failure, matching what `vibetags-annotations` already did. `generateFiles()` was not
  touched; it is `@AILocked` and none of the gaps were in it.

  One measurement error is worth recording, because it changed the conclusion twice: javadoc caps
  its output at `-Xmaxwarns`, 100 by default. Two runs reporting exactly 100 read as "unchanged"
  when the first had been a truncated sample attributing everything to one package. A count equal to
  the cap is a lower bound, not a total.

### Fixed
- **The README understated the number of generated files by a third.**

  "37 config formats" was the platform count wearing the file count's label. 37 is how many AI
  *tools* are supported; Cursor is one tool with both `.cursorrules` and `.cursorignore`. The
  registry declares 62 outputs: 49 config files and 13 scoped-rule directories. The annotation and
  platform figures were already pinned by `ProjectFactsConsistencyTest`; the output counts were not,
  which is how this survived — it read like the figure beside it and nothing disagreed. All four are
  now pinned, the output counts against the live registry rather than against prose.

- **Four docs restated the annotation count, and had drifted from it.**

  The README's project-facts line declares itself the single source of truth and asks other docs to
  link back rather than restate the figure. Nothing enforced that. The README claimed "all 15 Java
  annotations" and "all 8 VibeTags annotations" six lines below the pinned 44,
  `docs/ARCHITECTURE.md` claimed "39 annotation `@interface` files in total" while linking to the
  source of truth in the same sentence, and `docs/vibetags-in-practice.md` claimed 39 annotation
  types.

  `noDocRestatesADifferentAnnotationCount` pins it. The pattern matches only claims about the whole
  set ("all N annotations", "the N annotations", "N annotation ... in total"), so true statements
  about a subset, such as "7 annotations have zero real-world traction", still pass; narrowing the
  pattern was chosen over exempting whole documents, which would have blinded the check to the next
  drift inside them. Verified by reintroducing "all 15 Java annotations" and watching it fail with
  the file and line.

  Every annotation reference across all 741 Markdown files was audited against the annotations that
  actually exist. Nothing else was wrong: no doc names an annotation that does not exist, passes an
  attribute it does not have, or uses an enum constant outside its enum. The Contributing section
  was also proposing two annotations that have shipped (`@AIPattern` is `@AIExtensible`, `@AITest`
  is `@AITestDriven`), and now points at the `add-platform` and `add-annotation` skills instead.

- **Multi-module reactors froze their JSON and TOML outputs after the first write, and the freeze
  hid a second bug underneath it.** The remaining half of #265.

  The write phase asks `anyContributed` whether any module has contributed to a service before it
  will rewrite a shared file, and that question is answered from the sidecar — which stored bodies
  only for marker-based services. For a JSON or TOML output the answer was permanently "no", so the
  writer's `no-new-rules` guard skipped every update to an existing file. Whatever the first
  successful write produced stayed there for good. On the four-module `example-multimodule`,
  `.mentatconfig.json` carried **1 entry from 1 module of 4** and every later build logged
  `no changes`; `.pr_agent.toml` carried 6 guardrail lines from the same single module.

  Storing those bodies makes the files refresh — and immediately exposes the bug the freeze was
  masking. A file with no markers is a whole-file overwrite, so refreshing it just replaces one
  module's view of the project with another's. Last-writer-wins is not obviously better than frozen.

  So the two renderers that emit per-element content also declare a
  `PlatformRenderer.wholeFileMerge()`, which re-assembles the document from every module's
  rendering: `.mentatconfig.json` unions each rules array inside its own key, and `.pr_agent.toml`
  rewrites **both** `extra_instructions` blocks from the union of the instruction lines — updating
  one and not the other would give PR-Agent two different views of the same project. Measured on the
  same reactor:

  | file | before | after |
  |---|---|---|
  | `.mentatconfig.json` | 1 section, 1 entry, 1 of 4 modules | 9 sections, 51 entries, all modules |
  | `.pr_agent.toml` | 6 guardrail lines, 1 of 4 modules | 200 lines, all modules |

  The merges are format-aware because there is no generic answer — concatenating two JSON documents
  is not JSON. They parse only VibeTags' own output, whose shape is fixed by a renderer in the same
  package, and decline by returning `null` rather than guessing when a document is not that shape.
  A single-module build is byte-identical to before, and a rebuild of the reactor is byte-identical
  to the previous one, so nothing churns.

  The three static configs (`.cody/config.json`, `.qwen/settings.json`, `.codex/config.toml`)
  declare no merge, because their content does not vary with the annotations. They still gain the
  refresh: without it, upgrading VibeTags never updated them in a reactor either.

  `MultiModuleWholeFileMergeTest` derives the rule instead of listing it — it renders every
  marker-free service with an empty model and a populated one, and fails any whose output differs
  but which declares no merge. Verified by deleting Mentat's declaration, which names it exactly.

  Inside the `@AILocked` `generateFiles()` this is a single changed statement — the sidecar now
  stores every rendered body rather than filtering on markers. No step was added, removed or
  reordered, which is what that lock protects.

## [1.0.0-RC9] - 2026-08-02

### Added
- **NullAway joins the static-analysis gate, at ERROR.** The codebase already annotated with
  JSpecify `@Nullable`; nothing checked it, so the annotations documented an intention rather than
  enforcing one. NullAway 0.13.8 runs through the Error Prone hook that was already configured, in
  JSpecify mode. It reported 55 findings on the first run; bringing the build green touched 18
  files, and almost every fix was a missing `@Nullable` on a return type or parameter whose Javadoc
  already said "or `null`". Four were real defects the annotations had been hiding: `GuardrailFileWriter.getMarkersFor` was
  declared `@Nullable String[]` (an array of nullable Strings) when it returns a nullable array,
  which is `String @Nullable []`; `GranularIndexSection.scopedPath` could dereference a null
  directory; `AIGuardrailProcessor.logSet` dereferenced `log` behind a null check in its caller
  rather than its own; and check mode dereferenced a service's output path without establishing
  that the service had one.

  **No class is excluded.** The last finding was inside `AIGuardrailProcessor.generateFiles()`,
  which is `@AILocked` because its step order is load-bearing: `serviceFiles.get(service)` was
  dereferenced without a guard inside the parallel write phase. The lock was lifted for the edit
  and restored, and the guard now skips the one unmapped entry instead of letting an NPE surface
  as an `ExecutionException` that abandons the whole write phase — one unmapped key would
  otherwise have cost every other file its update. The step order is untouched.

- **Seven modern-Java detectors**, in a new `ModernJavaRules`. Every check VibeTags had compared
  annotations against each other; these compare an annotation against the declaration it sits on,
  and each exists because a language feature newer than Java 8 changed what that declaration
  already guarantees — or already forbids. `@AIImmutable` on a type with an array field (records
  make this easiest to miss: the generated accessor hands the array straight out); `@AIExtensible`
  on a final type, record or enum, and separately on a sealed type, where following the annotation
  also means editing the `permits` clause; `@AIPure` on a `void` method; `@AIPublicAPI` on
  something no external caller can reach; `@AIThreadSafe(THREAD_LOCAL)` on a type that really does
  hold a `ThreadLocal`, which under virtual threads is one copy per task rather than one per pooled
  thread (`ScopedValue`, JEP 506); and `@AILocked`/`@AIContract`/`@AIPublicAPI` in the unnamed
  package, reachable without meaning to since compact source files (JEP 512) and a collision in the
  fully-qualified name VibeTags identifies elements by. All read `javax.lang.model` only, so unlike
  `@AIArchitecture(cannotReference)` they still fire under Gradle's compiler. Each is paired with a
  clean fixture asserting it stays quiet; removing the detectors turns 11 of `ModernJavaDetectorTest`'s
  17 cases red, and the 6 that stay green are exactly the silence assertions.

- **Tests for behaviour that had none.** Three of these were reachable, user-facing and entirely
  unexercised, which is why they are listed here rather than filed under coverage:
  the enforcing mode's *in-place shape change* — a method whose return type changes keeps its path,
  so it is caught by comparing signatures rather than by the "approved but absent" sweep, and only
  the second of those two paths had a test; `@AITemporary(expiresOn = "2026-02-31")`, which passes
  the `YYYY-MM-DD` shape check and is still not a date; and a `.vibetags-roles` role defined by a
  bare list of classes, whose rule file has to derive its `globs:` front-matter from its members
  or the editor never loads it. Plus `@AIExtensible` on an enum, `@AIThreadAffinity` with a named
  thread and no `marshalVia`, a blank entry in `cannotReference`, an on-demand import matched
  through a trailing-dot package, and the degraded-environment guards that keep a non-javac
  compiler from turning a warning into a failed build.

- **`SignatureCaptureStressTest` runs in CI.** The `load-tests` job pins `-Dtest` to a named list,
  so a new test there is invisible to CI by default. It asserts a direction rather than a duration
  — a build with enforcement off must not allocate what only the enforcing mode reads — so unlike
  the volume sweep's wall-clock it is safe on a shared runner.

- **`SignatureCaptureStressTest` in `load-tests`.** The existing sweeps could not resolve the
  signature-capture change below, and that is a property of their fixture rather than of the
  change: `SyntheticClassGenerator` emits classes with one method each, so anything scaling with a
  type's *member* count disappears into javac's own allocation. The new test measures wide types —
  400 classes × 40 public members — with enforcement on and off.

- **Two concurrency stress tests for the two components that corrupt output silently when they
  race.** `GuardrailFileWriterAsyncTest` reproduces the parallel write phase's exact shape — one
  file per worker over a shared `GuardrailFileWriter` and `WriteCache` — and asserts that
  hand-authored content above and below the markers survives and that exactly one marker pair
  remains; `ParallelFileWriteTest` already covered one real compile, but a single pass cannot
  surface a race. `ModuleSidecarAsyncTest` runs concurrent `save()` and `readAll()` against one
  reactor root and asserts both failure modes a parallel reactor could produce: a body that was
  never saved (torn read), and a sibling's sidecar deleted as malformed because it was read
  mid-write (wrongful prune). Both were confirmed to fail against deliberately broken versions of
  the code they pin — marker handling disabled, and `save()` writing non-atomically to the live
  target.

- **Find Security Bugs joins the SpotBugs gate.** `findsecbugs-plugin` 1.14.0 adds its security
  detectors to the existing `spotbugs-maven-plugin` run. The first run reported 94 findings, 60 of
  them `POTENTIAL_XML_INJECTION` on formatter lines that already call `Escape.xml` — the taint
  analysis had no way to know that method sanitizes. Rather than excluding the package, the four
  escapers (`Escape.xml`, `Escape.json`, `Escape.tomlMultiline`,
  `CommonFormatterHelper.claudeReason`) are declared `SAFE` in `vibetags/findsecbugs-taint-config.txt`,
  loaded through the plugin's `<jvmArgs>`. That leaves the detector live: deleting the `Escape.xml`
  call from `AILockedFormatter`'s Claude branch was confirmed to fail the build with exactly one
  `POTENTIAL_XML_INJECTION` at that line.

  The remaining 12 findings are excluded per method in `spotbugs-exclude.xml`, each with the
  reason: `PATH_TRAVERSAL_IN` on the six sites that resolve `-Avibetags.root` / `-Avibetags.log.path`
  or a path composed from them (redirecting output is the documented feature, and setting a
  compiler option already means controlling the compilation), and `IMPROPER_UNICODE` on the four
  that parse `"true"` / `"false"` / `"OFF"` build options and lower-case config keys, none of which
  is an authorization decision. Listing them per method rather than per pattern keeps a *new*
  path-from-input or case-insensitive comparison reportable.

### Changed
- **The build emits zero Error Prone warnings, and every silence is a decision.** It emitted 75.
  The substantive ones are fixed rather than muted: `String.split(String)` at three call sites,
  which silently drops trailing empty fields, so `-Avibetags.enforce=contract,` and a sidecar's
  newline-joined list parsed correctly by accident rather than by decision (now an explicit `-1`
  limit); four `catch (IOException ignored) {}` blocks in `ModuleSidecar`, each a deliberate
  best-effort swallow that read identically to somebody forgetting, now saying which it is; a
  redundant `continue`; and `LocalDate.now()`'s hidden default time zone in the `@AITemporary`
  expiry check, now `ZoneId.systemDefault()` because the developer's own calendar day is the
  clock that rule is about. Two lambdas held in constants became named methods.

  Three checks are off, with the reason recorded in `vibetags/pom.xml`:
  `StatementSwitchToExpressionSwitch` (58 hits, pure style, all in renderers and formatters),
  `StringConcatToTextBlock` (the literals are generated file content, where an indented text
  block's leading whitespace is a rendering bug waiting to happen) and `InlineMeSuggester`
  (a caller-migration tool for published APIs; these are package-internal test seams). A warning
  nobody is going to act on trains people to scroll past the ones that matter — which is the same
  argument used for running NullAway at `ERROR`.

- **`ElementSignature` is computed only when the enforcing mode will read it.** Rendering a type's
  visible member set and sorting it is the most expensive thing the collector does per element, and
  the only reader is `-Avibetags.enforce` (#284), which is off by default. Every ordinary build was
  building those strings and dropping them. It cannot be made lazy — the javac element model is
  valid only while its round is live, and the model is read after the last round closes — so the
  processor decides up front, the same shape as the `.vibetags-locks` opt-in that already gates
  source-position resolution. Measured on 400 wide classes: 36.4 MB less allocated, 6.9–7.2 % of
  the processor's own allocation overhead, reproducible to within 0.3 % across three runs.
  Generated output is byte-identical, confirmed by regenerating `example/` with the processor built
  from before and after the change.

- **`AnnotationValidator` is now a 40-line entry point over a rule registry.** It was one 450-line
  method containing roughly forty hand-written `for` loops, and the repo's own health check flagged
  it as the largest hotspot in the processor. The checks now live in
  `processor/internal/validation/` as individually testable rules: `PairRule` (two annotations that
  contradict each other, expressed as a table — 23 of them, one line each), `CoreRules` (an
  annotation whose own attributes leave it instructing nobody), `ArchitectureRule` (the Tree-API
  import scan), `ModernJavaRules` (above). Every diagnostic message is unchanged.

  The registry is also the cheaper arrangement. Rules are indexed by the annotation they scan, so
  `getElementsAnnotatedWith` runs once per annotation type however many rules share it —
  `@AITestDriven` was queried four times per round, `@AILoadBearing` three. That query walks the
  round's root elements, and this compounds with the existing short-circuit that skips annotations
  javac reports absent.

- **The concurrency-test dependency moves from async-test-lib 1.6.0 to 1.7.0-RC5.** The pin stayed
  at 1.6.0 because 1.7.0 existed only as a local install, and a version CI cannot clone is a version
  that breaks every machine except the one that installed it. `v1.7.0-RC5` is now a tag on
  `github.com/PIsberg/async-test-lib`, so the four `git clone --branch` steps in `build.yml`, the
  `pom.xml` pin, and the `build.gradle` pin all move together. Verified by building the artifact
  from that tag on JDK 21 (the version CI uses) and running the suite against it.

### Fixed
- **Multi-module reactors wrote broken YAML, and lost most of their guardrails doing it.** The
  sidecar merge stacked each module's *whole* rendered document between `VIBETAGS-MODULE`
  sub-markers. That is right for Markdown; for the six generated YAML documents it repeated the
  top-level key once per module. A strict parser rejects such a file outright. A lenient one
  (SnakeYAML's default, PyYAML) keeps the last occurrence and discards the rest — so the AI reviewer
  reading it saw one module's guardrails and no error anywhere. Measured on the four-module
  `example-multimodule` before the fix: `.roomodes` and `.coderabbit.yaml` exposed 1 module of 4,
  `ellipsis.yaml` 90 rules of 100, `sweep.yaml` 54 of 59.

  A YAML renderer now declares a `PlatformRenderer.mergeShape()`: where its shared scaffold ends,
  which column its entries sit at, and what it emits when it has nothing to say. The merge writes
  the scaffold once and puts every module's entries under it, so a reactor produces the same
  document a single-module build does with more entries in it. Provenance survives — the
  `VIBETAGS-MODULE` sub-markers are still there, indented to the entries' column, because a
  dedented `#` line terminates a block scalar and would break the very files this fixes.
  `.plandex.yaml` merges bucket by bucket, its `locked:` / `audit:` / `privacy:` keys being
  conditional and otherwise free to repeat in turn.

  The declaration is a twin of the renderer's output, so the build checks it:
  `YamlMergeShapeContractTest` renders each platform and fails if the declared anchor, indent or
  empty body no longer matches, or if a generated `.yaml` ships with no declaration at all.
  `MultiModuleYamlValidityTest` parses the merged output for real, with duplicate keys forbidden,
  and asserts both modules' elements survive the parse — the assertion the previous string-matching
  tests could not make, and the reason the defect lived this long. SnakeYAML is a **test-scope**
  dependency only; the processor still ships with no YAML library on the consumer's
  annotation-processor path.
- **A line break in a logged value split one event into several lines in `vibetags.log`.**
  The log is meant to be read with grep — `domain.event key=value`, one event per line — but the
  values interpolated into it come from outside the processor: module ids and roots taken from
  compiler options, paths read back out of sidecar and baseline files. Any CR or LF in one of them
  ended the line early, and the tail was indistinguishable from a separate event (`CRLF_INJECTION_LOGS`,
  22 call sites). Fixed once in the Logback encoder rather than at each call site: the pattern in
  `VibeTagsLogger.forRoot` now wraps `%msg` in `%replace(...){'[\r\n]+', ' '}`, so the value still
  appears in full and the event stays on one line whatever it contains.
  `VibeTagsLoggerUnitTest#logMessageWithLineBreaks_staysOnOneLine` pins it and was confirmed red
  before the change (3 lines written for one event).
- **Generated output depended on the order javac enumerated the sources in.**
  `RoundEnvironment.getElementsAnnotatedWith` returns a `Set` with no specified iteration order;
  javac fills it by walking the round's root elements, which is the order the file manager handed
  them over. The collector's `LinkedHashSet` faithfully preserved that, so identical sources
  produced different `CLAUDE.md` content and a different `BuildFingerprint` depending on who
  compiled them — Maven versus Gradle, an IDE versus a command line, two machines whose directory
  listings differ. Committed guardrail files churned whenever a colleague built, review diffs were
  noise, and the write cache missed for no reason.

  `GuardrailModel` now sorts every bucket by `TaggedElement.path()`, the element's own value
  identity, so output is a function of the annotations and nothing else.
  `OutputOrderDeterminismTest` compiles the same three classes twice with the file list reversed
  and requires byte-identical output; it fails against the previous behaviour.

  **This reorders generated files once for every consumer.** The content is unchanged — only the
  order within each section — but the next build after upgrading will rewrite them.

- **The repo's own committed guardrails were stale, and nothing said so.** `.claudeignore` still
  carried the header-only block that #328 stopped emitting, and `CLAUDE.md` and `example/` still
  carried the pre-sort ordering. All are regenerated here. CI now runs `-Pself-annotate` in check
  mode (`-Dvibetags.selfcheck=true`) on the JDK 21 leg, so a stale committed guardrail file is a
  red build rather than something the next person to run the profile by hand discovers. Verified in
  both directions: the step passes on a clean tree and exits 1 on a deliberately edited `CLAUDE.md`.
- **A sidecar that could not be read was deleted as if it were corrupt.** `load()` returned `null`
  both for content that failed to parse and for a file it never managed to open, and `readAll()`
  deletes on `null`. On Windows a sibling module's `save()` renames its sidecar into place, and a
  concurrent reader's open fails with `AccessDeniedException` while that rename is in flight — so
  the reader deleted a valid sibling's sidecar and took that module out of the merged output until
  it recompiled. Failing to read a file is never evidence about its content: `load()` now returns
  an `UNREADABLE` sentinel, which `readAll()` skips exactly as it already skips a future-version
  sidecar, and only genuinely undecodable content is pruned. This is what
  `ModuleSidecarAsyncTest` caught on the Windows CI runner after the save-side retry below was
  already in place.
- **A parallel reactor build on Windows could drop a whole module's guardrails.**
  `ModuleSidecar.save()` writes a temp file and renames it over the live sidecar; Windows refuses
  that rename while another process holds the target open, and `readAll()` in a sibling module's
  compilation opens exactly that file. Under `mvn -T` or `gradle --parallel` the collision is
  reachable, and it arrived as an `AccessDeniedException` that aborted the save — so the module's
  entire contribution was missing from the merged output for that build, which is the failure the
  sidecar exists to prevent. The rename now retries with a short backoff (10 attempts, ≈275 ms
  worst case) before failing, since the reader's handle is open for microseconds. Found by the new
  `ModuleSidecarAsyncTest`, which reproduces it in under a second on Windows; with the retry
  removed it fails again.
- **The release workflow reported a failed deploy as a successful one.** Each of the three deploy
  steps ran `if mvn clean deploy ... 2>&1 | tee "$log"; then echo "deployed."`, and `if` tests the
  exit status of the *pipeline* — which is tee's, and tee always succeeds. Maven's status was never
  read, so neither the `already exists` branch nor the failure branch could be reached by anything.
  On 2026-08-01 a transient `Connection timed out` to `central.sonatype.com` killed the annotations
  deploy after a nine-minute upload; the run went green and 1.0.0-RC8 published `vibetags-processor`
  and `vibetags-bom` but not `vibetags-annotations`, so every consumer pinning that version failed to
  resolve. The three copies are now one `.github/scripts/deploy-to-central.sh`, which reads Maven's
  status via `PIPESTATUS`, still tolerates an already-published component, and retries transport
  errors with backoff instead of leaving a release half-published.
  `.github/scripts/deploy-to-central.test.sh` covers all five outcomes against a stub `mvn` and runs
  in CI; against the old inline code it fails three of them.

### Performance
- **Three quarters of the "processor overhead" the load tests have always reported was javac's,
  not VibeTags'.**

  ![Where the processor overhead goes](../load-tests/results/_plots/processor-tax-1.0.0-RC9.png)

  `MemoryVolumeStressTest` subtracts a `-proc:none` compile from a VibeTags compile and calls the
  difference the processor's cost. It is not. `-proc:none` switches off javac's whole
  annotation-processing subsystem — the extra rounds, the `JavacProcessingEnvironment`, the retained
  element model — and that subtraction charges every byte of it to VibeTags.

  A new `ProcessorTaxStressTest` runs a third compile with `NoOpProcessor`: annotation processing
  on, doing nothing. At N=1000 that control costs **171 MB**. VibeTags on top of it costs **57 MB**.
  So the ~227 MB this harness has always reported is about **4x** VibeTags' actual allocation, and
  every release baseline in `load-tests/results/` carries the same inflation.

  This also redirects optimization effort. The 171 MB is not reachable from this codebase; the
  57 MB is the entire addressable surface. Anyone tuning against the old number was, for three
  bytes in four, tuning javac.

  On the isolated metric, measured back-to-back in one session: 0.9.7 allocates 60906 KB, RC9
  allocates 57409 KB — **5.7 % less**, which agrees with the 4.9 % the old metric shows for the
  same pair. The correction changes the denominator, not the direction. **VibeTags did not get
  faster here** — the measurement got honest.

  Reproducibility: two RC9 runs agreed to 0.6 % on VibeTags' share, and the javac tax reproduced to
  1.1 % across three runs including the 0.9.7 one, as it should, since it does not depend on which
  processor is loaded.

- **A 1.0.0-RC9 load-test baseline, and a comparison that is actually a comparison.**

  ![Allocation overhead vs earlier releases](../load-tests/results/_plots/alloc-release-comparison-1.0.0-RC9.png)

  Measured back-to-back in one session, switching only `-Dprocessor.version`, RC9 allocates
  **4.9 % less than 0.9.7** at N=1000, **7.3 % less** at N=500 and **10.8 % less** at N=100. It is
  level with 1.0.0-RC1 (0.15 % apart at N=1000, inside the noise floor) — which is the expected
  result, since nothing between RC1 and RC9 claimed an allocation win. RC9 holds the RC1
  optimizations rather than adding to them.

  The same-session part is not ceremony. Comparing RC9's capture against RC1's *recorded* baseline
  suggests a 4.4 % regression; comparing them on one machine shows no difference. The `baseline`
  column — javac compiling the same sources with no processor at all — had moved 9 % between those
  two capture days. The machine changed, not the processor.

  **The wall-clock and JMH figures in this baseline are not comparable to earlier releases and are
  marked as such.** Two runs of the identical RC9 build, minutes apart, differed by up to **1.93x**
  on the JMH hot path, and re-running 0.9.7 today reproduced its own recorded numbers only to within
  **1.4x–3.1x**. A noise floor that size swallows nearly anything worth reading off those charts, so
  they now carry that warning on their face instead of inviting the comparison. Allocation is
  immune — it counts bytes through `ThreadMXBean` rather than timing anything, and reproduced to
  within 0.6 %.

  One difference does clear that noise floor and is recorded in
  `load-tests/results/1.0.0-RC9/env.txt` rather than glossed: `resolveActiveServices` is
  substantially slower than in 0.9.7. It stats one path per registered service to decide which are
  opted in, and the service count reached 50 in RC9, so some increase is the cost of the platforms
  added since. Whether it is *only* that has not been established and is not claimed here.

- **The load-test regression gate was gating Maven Central, and would have passed either way.**
  CI's `Load Tests` job runs `SignatureCaptureStressTest`, described in its own Javadoc as the guard
  that goes red if signature capture becomes unconditional again. It ran against whatever
  `load-tests/pom.xml` pinned `<processor.version>` to — `0.9.5`, two releases behind — so the gate
  was measuring an artifact downloaded from Maven Central rather than the code in the pull request.

  Pointing it at the right code was only half the problem. The assertion was `off < on`: enforcement
  off must allocate less than enforcement on. Run against 0.9.5, where signature capture *is*
  unconditional and there is nothing to save, it reports `saved=216KB (0.0% of processor overhead)`
  out of 556 MB — and passes, because two noisy measurements of identical work land on either side
  of each other about half the time. A coin flip guarding a 36 MB optimization.

  The gate now asserts the size of the saving, not its sign: enforcement-off must save at least
  3.0 % of the processor's own allocation overhead. Measured on this fixture, the optimization
  delivers 6.9 % (36 MB) and its absence delivers 0.0–0.1 %, so the threshold sits between them with
  room for run-to-run variance on either side. Verified by running it both ways: red on 0.9.5 with
  "got 0.1 %", green on RC9 with 6.9 %.

  CI now resolves the version from `vibetags/pom.xml` after installing it, so the job tests what the
  run built regardless of what the pom pins, and fails loudly if that resolution comes back empty
  instead of falling back to the pin.

  Tooling fixed along the way: `tools/plot-results.py` matched version directories with
  `^\d+\.\d+\.\d+$`, so every `1.0.0-RCn` baseline was captured, committed, and then silently left
  out of every chart — the folder was there, the line was not, and nothing said so. RC directories
  now sort correctly too (`0.9.7 < 1.0.0-RC1 < 1.0.0-RC9 < 1.0.0`). The documented JMH capture
  command also ran every benchmark into `jmh.json`, which is why 0.9.5 has 18 entries in a file
  every other release has 6 in; both READMEs now carry the class filter.

## [1.0.0-RC8] - 2026-08-01

### Added
- **Gemini granular rules (`.gemini/rules/`), so `GEMINI.md` can stop being a second copy (#320).**
  Four platforms could already collapse their always-loaded aggregate to a scoped-rules index when a
  granular sibling was opted in. Gemini could not, because it had no granular service at all, so
  `GEMINI.md` embedded every module's rules verbatim and grew linearly with the number of annotated
  elements while `CLAUDE.md` stayed flat. In one consumer that made `GEMINI.md` 72 percent of all
  always-loaded agent context, with no way to fix it from the consumer side. Creating `.gemini/rules/`
  now activates per-element rule files and collapses `GEMINI.md` to the same index the other four
  platforms use: the always-inline safety buckets stay, everything else moves to the scoped files.
  `gemini_instructions.md` is unaffected, and absent the new directory the output is byte-for-byte
  unchanged.
- **`-Avibetags.module=<name>`** names the compiling module explicitly, for builds where it cannot be
  read off the compiled sources. A build that has to fall back to a content hash while named sidecars
  already exist now emits a `[WARNING]` naming both, instead of silently filing itself as a new
  module. (#331)
- **Opt-in enforcing mode (`-Avibetags.enforce`) (#284).** Guardrails stay advisory by default —
  that is the product's posture and it is unchanged. For the families whose promise the processor can
  *prove* from the javac element model, naming them turns "the AI was told not to" into "the build
  will not let it": `locked`, `contract` and `publicapi` are checked against a committed
  `.vibetags-baseline`, recorded with `-Avibetags.baseline.update=true`. Signatures are stored in
  full and sorted, so the approval shows up as a reviewable diff rather than a hash. Method bodies,
  comments, formatting and private members are invisible to it, so reformatting a locked file is not
  a violation; changing a contract-frozen parameter type is. `@AICallersOnly`, `@AIStrictClasspath`,
  `@AIThreadSafe` and `@AITestDriven` are *not* enforceable — they need call-graph or body analysis a
  processor cannot do portably — and naming one is reported rather than silently ignored. The
  baseline is keyed by module id, so a reactor's modules merge into it instead of overwriting each
  other. Enforcement runs before generation, so the fingerprint short-circuit cannot skip it.
- **Warnings on destructive rewrites.** Every multi-module defect VibeTags has shipped failed the
  same way — well-formed output, green build, guardrails quietly gone. Two diagnostics now make that
  class of failure announce itself: a module whose recorded elements are replaced by a *disjoint*
  set, and a round that removes more scoped rule files than it writes. Both are deliberately narrow —
  editing an annotation, or deleting one of many, trips neither — because a warning that fires on
  ordinary work is one people configure away. Every removal is also a NOTE naming what went.
- **A module that compiles as its own root now says so (#296).** A module that does not inherit
  `-Avibetags.root` — most often because it overrides the compiler plugin's `compilerArgs` or
  `annotationProcessorPaths` — generates a complete, correct set of files into its own directory and
  contributes nothing to the reactor, with no NOTE and no WARNING. When an ancestor's build
  definition *declares this directory as one of its modules* (a Maven `<module>` entry or a Gradle
  `include`), that is now a `[WARNING]` naming the reactor root and the option to set. Gated on the
  build declaring the relationship, so a standalone project nested inside another repository is
  never told it is detached.

### Fixed
- **The `test-compile` round no longer deletes a module's main-source guardrails (#330).** `compile`
  and `test-compile` are two javac invocations over disjoint sources, and both mapped to one module
  identity — so for any module with an annotated test class, the test round rewrote the module's whole
  region from what it alone saw and orphan-cleaned every main-source rule file. In one 5-module
  reactor a module went from 12 scoped rule files to 1, and `mvn compile` and `mvn test` produced
  different `CLAUDE.md` files from identical sources. Silently: the build succeeded and the output
  stayed well-formed. Each source set now owns its own sidecar (`.vibetags-mod-core__test`) but shares
  the module's *region* id, so one module still renders as one `VIBETAGS-MODULE` region and a
  single-module project with annotated tests keeps its historical sub-marker-free output. Every
  sidecar records the granular stems it wrote, and each cleanup pass spares every other sidecar's —
  which also stops one module from deleting another module's rule files in a shared scoped directory.
  A module's own nested `CLAUDE.md` merges across its source sets the same way.
- **Gradle identifies modules by name again, instead of appending a duplicate content-hash region
  (#331).** VibeTags declares itself an `aggregating` incremental processor, so Gradle hands it a
  wrapped `ProcessingEnvironment` — and `Trees.instance` accepts only javac's own. The Tree API was
  therefore *never* available under Gradle, module resolution returned nothing for every module, and
  they all collapsed onto the JVM working directory (`~/.gradle/workers`, under neither the module nor
  the reactor). A dual-build project got a second complete set of regions under a hash id, restored on
  every later build from a gitignored sidecar so `git checkout` could not fix it. Identity now falls
  back to `Elements.getFileObjectOf` (Java 18+), which survives the wrapper, so Gradle and Maven agree
  on module names and produce byte-identical output.
- **The lean indexed reactor root keeps the always-on safety tier inline (#332).** The README promises
  that when granular rules are on, the root keeps `@AILocked`, `@AICore`, `@AIPrivacy`, `@AIIgnore`,
  `@AIAudit` and `@AISecure` inline and indexes only the rest. In the reactor-lean layout
  (`.vibetags-root-index` + per-module `.claude/rules/`) it kept *nothing*: every module's region
  collapsed to a single pointer sentence, so a locked file's guardrail only loaded once the agent
  opened the very file it protects — by which point it has become a comment. Each module now
  contributes its safety digest inline, followed by the pointer; the verbose per-element tier still
  lives only in the scoped files. A module with nothing in the safety tier contributes just the
  pointer, so no empty shell appears. The context saving is largely preserved (one real reactor went
  85 → 141 lines, against 537 for the fully merged root).
- **The lean indexed root no longer bloats `.github/copilot-instructions.md` (#319).** Two things
  were wrong where a reactor keeps Copilot's aggregate *and* its granular directory at the root while
  each module keeps its own `.claude/rules/`. The shared `.github/instructions/` only ever retained
  the last module's files, because cleanup deleted every rule it had not written itself — fixed by
  the same cross-module exclusion as #330. And every module's contribution repeated its preamble
  including an empty "Locked Files" heading, so a file whose entire purpose is to be a lean index
  grew on a version bump. Indexed output now omits the locked section (and Claude's
  `<locked_files/>`) when nothing is locked. Full, non-indexed output is byte-for-byte unchanged.
  `example-multimodule-indexed/` now carries this layout so CI covers it.

### Changed
- **Test coverage for reactors.** `example-multimodule/` used 10 of the 44 annotations and 3 of the
  ~50 services, so every renderer defect that only appears in the sidecar merge had nothing standing
  in its way — which is exactly how #319 reached a release. It now carries a `showcase/` module with
  all 44 annotations and opts the reactor root into every non-granular service, and CI asserts both
  counts. `example-multimodule-indexed/` gained Copilot's aggregate and granular directory at the
  root, the layout #319 was reported against.
- **Dependencies:** PMD 7.24.0 → 7.26.0, maven-pmd-plugin 3.26.0 → 3.28.0, maven-jar-plugin 3.4.2 →
  3.5.1, central-publishing-maven-plugin 0.10.0 → 0.11.0. `vibetags/build.gradle` had drifted behind
  `pom.xml` on jspecify, logback and JUnit; the two builds share one generated `CLAUDE.md`, so a
  version split makes the output depend on which build ran last. Resynced. SLF4J stays at 2.0.18 (the
  only newer version is `2.1.0-alpha1`), and async-test-lib stays at 1.6.0 — it is not on Maven
  Central and CI builds it from the upstream git tag, so the 1.7.0 that
  `versions:display-dependency-updates` reports is a local install with no tag behind it.

## [1.0.0-RC7] - 2026-07-29

### Added
- **Cross-module rule mirroring (`.vibetags-mirror`).** Guardrails are scoped to the module that owns
  the annotated source, so a reactor that centralises its tests in a separate module left the code
  actually exercising `@AILocked` bridges and `@AIPrivacy` key material with no rules in reach — and
  silently, since a host tool that discovers rule directories by walking up from the edited file just
  finds nothing. The consuming module now opts in by dropping a `.vibetags-mirror` file in its own
  directory (optionally naming the source modules, and the globs to append); each source module then
  writes its granular rules into the target's scoped-rules directories. The target needs no `@AI*`
  annotations of its own; the mirrored file is the source module's rule verbatim with the target's
  globs added to its frontmatter. Files are namespaced `mirrored-<sourceModuleId>-…`, so modules
  compiling in separate javac invocations never clean up each other's output nor the target's own
  rules, and stale mirrors are removed when their annotations go away. The config is registered as a
  watched input in `.vibetags-cache` — it lives in a module the compiling module's fingerprint cannot
  see — so editing it reliably regenerates. Check mode reports missing or stale mirrored files as
  drift. Absent the opt-in, output is byte-for-byte unchanged. Demonstrated end-to-end by
  `example-multimodule/tests/` and asserted in CI. (#312)
- **Five evidence-based annotations (39 → 44).** Reverse-engineered from guardrails real maintainers
  wrote *by hand* across 225 open-source `CLAUDE.md` files: a hand-written AI rule is a constraint
  someone wished they could express in code, so a rule with no annotation was a gap in the library.
  Four of the five close the same structural hole — VibeTags owned the *positive* pole of an axis and
  was missing the *negative* one, and an AI reading the **absence** of a tag reliably does the wrong
  thing. Evidence, frequency counts, and the candidates that did not make the cut are in
  `docs/proposed-annotations.md`.
  - **`@AIGenerated(from, regenerateWith, editInstead)`** — machine-generated code whose hand edits
    are silently overwritten, plus where the change actually belongs. A *redirect* rather than a
    wall: `@AILocked` can only say "stop", which makes an agent give up or route around the
    obstacle, and `@AIIgnore` is wrong in the opposite direction because generated types must stay
    readable. (35 repos, all 6 batches)
  - **`@AILoadBearing(invariant, breaksIf, suppressAudit)`** — code that looks wrong, redundant, or
    over-defensive and is deliberate. Unlike `@AILocked`, edits are welcome while the invariant
    survives; it also covers the *intentional omission* case nothing else can express. (31 repos)
  - **`@AIBannedApi(forbidden, useInstead, reason)`** — named symbols forbidden at this element even
    though they compile. Hosted on the consumer and pointing outward, because the symbols teams ban
    are stdlib or third-party and cannot be annotated. (27 repos)
  - **`@AIThreadAffinity(value, thread, marshalVia, symptomIfViolated)`** — safe on *exactly one*
    thread, the inverse of `@AIThreadSafe`. Closes a genuine correctness hole: the library previously
    forced either a false statement or silence, and an agent asked to "make this thread-safe" adds a
    lock — precisely the wrong fix. (12 repos)
  - **`@AIKeepInSync(mirrors, reason, enforcedBy)`** — duplicated at named sites that must move
    together; the element is free to change and the failure mode is a *partial* change that desyncs
    a mirror no compiler checks. The most-written rule in the entire corpus. (41 repos)

  All five are wired through every dispatch point: collector, build fingerprint, formatter registry,
  the aggregate renderers (Claude XML blocks, Cursor/Windsurf/Zed/Copilot/Gemini sections),
  granular rule files, `llms.txt`/`llms-full.txt`, Aider, Sweep and Open Interpreter — plus 15 new
  compile-time validation warnings, plainly including `@AIThreadAffinity` + `@AIThreadSafe` and
  `@AIGenerated` + `@AIIgnore`.

### Changed
- **Granular rule files no longer repeat an identical guardrail sentence per element.** For
  annotations that carry little or no per-element configuration (`@AIPrivacy`, `@AISecure`,
  `@AIAudit`, …) the rule line is a compile-time constant, so it repeated down the file once per
  annotated element — and repetition inside an always-loaded file is a good way to make a rule stop
  registering. Within a section covering two or more elements, the lines every stanza shares are now
  hoisted once under the section heading and pluralized, with each element keeping only what differs
  (typically its reason); elements whose whole stanza is shared collapse into a single
  `- **Applies to**:` list. This works across owners inside a role/topic file — the case the issue
  measured — where files are now organised by topic with fully-qualified element headings. A section
  covering a single element, or one whose stanzas share no lines, is emitted byte-for-byte as before.
  (#313)
- **`AGENTS.md` can now opt in explicitly via VibeTags markers.** `AGENTS.md` is still only
  generated when it is the sole AI config file present, because it is so often kept as a
  hand-written pointer to another tool's file and clobbering that would be destructive. That rule
  meant a project using both Claude and Codex could not have a generated `AGENTS.md` at all. An
  `AGENTS.md` that already contains a `VIBETAGS-START` / `VIBETAGS-END` pair is now treated as an
  active write target regardless of how many other AI config files exist: the markers prove
  VibeTags authored the block, and `GuardrailFileWriter` only ever replaces the region between
  them, so hand-authored content outside the markers is still preserved. Unmarked pointers are
  left byte-for-byte untouched exactly as before, and the skipped-file NOTE now names the escape
  hatch.

## [1.0.0-RC6] - 2026-07-22

### Added
- **Lean indexed root aggregate for multi-module reactors (`.vibetags-root-index`).** By default the
  reactor-root aggregate files (`CLAUDE.md`, `.cursorrules`, `.windsurfrules`,
  `.github/copilot-instructions.md`) embed a full verbatim copy of every module's guardrails via the
  sidecar merge. In a reactor where each module already carries its own scoped rules (`.claude/rules/`,
  `.cursor/rules/`, …), that root block is a second copy of content the AI tool already auto-loads from
  the module files. Touch `.vibetags-root-index` at the reactor root to opt into a **lean index**: for
  the four aggregates that have a granular sibling, the merge replaces each module's embedded body with
  a short pointer to that module's own scoped rules (and/or its own aggregate file), still wrapped in
  the `VIBETAGS-MODULE` sub-markers. The root module's own body stays inline, and aggregates without a
  granular sibling (`GEMINI.md`, `AGENTS.md`, `llms.txt`, `.vibetags-locks`, …) keep the full merge.
  A losslessness guard links a module only when it actually emits its own per-module output for that
  service, so a module with no output of its own keeps its embedded body and nothing is dropped. The
  opt-in registers as the `root_index` service and folds into the build fingerprint, so toggling it
  reliably regenerates; check mode mirrors it automatically. (#298, #304)

## [1.0.0-RC5] - 2026-07-21

### Added
- **Role/topic-based granular rules (`.vibetags-roles`).** By default VibeTags writes one scoped
  rule file per annotated class (FQN-named, single-class glob). Drop a `.vibetags-roles` config at
  the repo (or module) root — `name = comma-separated globs and/or fully-qualified names` — and
  matching elements are instead grouped into a few human-named topic files (e.g. `api-endpoints.md`
  scoping `**/*Controller.java`) with a multi-glob `paths:`/`globs:` frontmatter, which is the layout
  Claude Code's and Cursor's docs recommend. Routing is **first-match-wins** (config order);
  elements matching no role keep their per-class file (non-lossy); a class that doesn't fit its glob
  can be pulled into a role by listing its **FQN** on the role line (no new annotation). Applies to
  every granular platform, composes with the scoped-rules index, and works per-module. The config's
  content hash is folded into the build fingerprint so edits regenerate. When `.vibetags-roles` is
  absent, granular output is byte-for-byte unchanged.
- **Per-module (nested) output for multi-module reactor builds.** Opt into a guardrail file (or a
  granular directory) *inside a module's own directory* — e.g. `touch module-a/CLAUDE.md` — and
  VibeTags writes that module's own guardrails there, scoped to that module's annotations, alongside
  the merged reactor-root file. This is the idiomatic, context-optimal layout for tools that
  auto-load nested config (Claude Code nested `CLAUDE.md`, Cursor nested rules, Copilot `applyTo`).
  Covers both aggregate files and granular directories, so a module can be fully self-contained; the
  scoped-rules index composes per-module too (a module that opts into both its aggregate and its
  granular dir gets an indexed aggregate). The reactor-**root** files and the per-module sidecar
  aggregation are **unchanged and orthogonal** — the sidecar still merges every module into the root
  file; per-module files are written directly from each module's own content, with no sidecar and no
  cross-module merge. Opt-in is file/dir existence in the module directory, exactly like the root;
  the module's own opt-in set is folded into the build fingerprint so a freshly-touched module file
  isn't skipped by the short-circuit. Nothing is written for a module that doesn't opt in, and
  single-module builds are unaffected. `example-multimodule/` demonstrates it end-to-end (its `cli`
  module carries its own `CLAUDE.md`) and CI asserts the module file is module-scoped while the root
  still merges all modules.
- **Aggregate files collapse to a scoped-rules index when their granular sibling is also opted in.**
  When a project opts into both a platform's always-loaded aggregate file **and** its glob-scoped
  granular directory — `CLAUDE.md` ↔ `.claude/rules/`, `.cursorrules` ↔ `.cursor/rules/`,
  `.windsurfrules` ↔ `.windsurf/rules/`, `.github/copilot-instructions.md` ↔ `.github/instructions/`
  — the aggregate no longer duplicates every element's full guardrails. Instead it keeps only the
  always-loaded safety guardrails inline (`@AILocked`, `@AICore`, `@AIPrivacy`, `@AIIgnore`,
  `@AIAudit`, `@AISecure`) and emits a lightweight **scoped-rules index**: one pointer line per
  element to its scoped rule file. The scoped files carry the full per-element detail, so nothing is
  lost — it stops being rendered twice, which keeps the high-value always-on guardrails from being
  diluted in the model's context window. `CLAUDE.local.md` follows `CLAUDE.md`'s state (it mirrors
  it). Platforms that merely reuse a renderer's format but read no scoped directory (Cline, Firebase,
  Junie, Void, the Claude skill) are unaffected and always render in full. **Opting into only the
  aggregate (the common case) is byte-for-byte unchanged** — the index appears only under dual
  opt-in.

### Changed
- **Generated `CLAUDE.md` coalesces repeated identical `@AITestDriven` stanzas.**
  ([#283](https://github.com/PIsberg/vibetags/issues/283)) When two or more `@AITestDriven`
  elements share the same guardrail values, the `<test_driven_requirements>` section now emits a
  single `<test_driven_default …>` block plus an `<applies-to>` member list instead of one full
  `<element>` stanza per class. Mirror-convention test locations render as a
  `test_location="src/test/java/{path}Test.java"` template; elements whose values diverge keep
  their individual stanza. Same guardrail semantics, far fewer tokens spent on boilerplate — so
  the high-value guardrails aren't diluted in the AI's context window.

## [1.0.0-RC4] - 2026-07-18

### Fixed
- **Multi-module reactor builds no longer lose sibling modules' guardrails (last-writer-wins).**
  ([#278](https://github.com/PIsberg/vibetags/issues/278)) Module identity for sidecar aggregation
  was derived from the JVM working directory, which in an in-process Maven/Gradle reactor build is
  the reactor root for *every* module — all modules collapsed onto one `_root_` sidecar and the
  monolithic outputs (`CLAUDE.md`, `.cursorrules`, `llms.txt`, …) only kept the last module
  compiled. A new `ModuleRootResolver` now derives the identity from the compiled sources (walking
  up from a source file to the nearest `pom.xml`/`build.gradle(.kts)`, javac Tree API, graceful
  fallback to the working directory under other compilers). Additionally, compiles that see no
  annotations (Maven's test-compile pass) no longer overwrite the module's sidecar, and the sidecar
  format was bumped to v2 so stale v1 files with the broken identity are pruned automatically on
  the first build after upgrading.
- **`GuardrailFileWriter.cleanupGranularDirectory()` mishandled multi-dot extensions.** It derived a
  granular file's qName via `lastIndexOf('.')`, which is wrong for extensions like `.instructions.md`
  (two dots) — it would strip only the last segment and never match the write round's exclude set,
  so a file just written could be immediately scrubbed as orphaned on the same compile. Fixed to
  strip the known extension length instead; added a regression test.
- **Generated markdown outputs no longer contain trailing whitespace.** The `@AIAudit`,
  `@AIContext`, and `@AIIgnore` formatters emitted a trailing space before the newline on list
  items (e.g. ``* `com.example.Foo` ``), which made whitespace-normalizing tools (pre-commit
  hooks, editors) fight the generator over committed output files.

### Added
- **`example-multimodule/`** — a three-module Maven reactor (core → engine → cli, annotation
  processor active in every module, shared VibeTags root via
  `${maven.multiModuleProjectDirectory}`) demonstrating cross-module guardrail aggregation; CI
  builds it and asserts all modules' entries survive in the merged output.
- **Four new AI-platform outputs**: `CLAUDE.local.md` (Claude Code local override, same content as
  `CLAUDE.md`), `.claude/rules/*.md` (Claude Code granular rules, `paths:` frontmatter),
  `.claude/skills/vibetags-guardrails/SKILL.md` (a Claude Code Skill with required `name`/
  `description` frontmatter), and `.github/instructions/*.instructions.md` (GitHub Copilot granular
  rules, `applyTo:` frontmatter). All four are new formats of already-supported platforms, so the
  documented AI-platform count is unchanged.

## [1.0.0-RC3] - 2026-07-17

### Security
- **Escape interpolated values in all structured outputs.** Annotation attribute text (`reason`,
  `note`, `focus`, …) and element paths are now escaped per format before being written into the
  structured guardrail files — XML (`CLAUDE.md`), JSON (`.mentatconfig.json`, `.vibetags-locks`),
  and double-quoted YAML (`sweep.yaml`, `.plandex.yaml`, `ellipsis.yaml`) — via a new
  `content.Escape` helper. Previously a value containing `<`, `"`, `\`, or a newline (whether from a
  hostile annotation or simply a method signature with generics such as `Map<String, Object>`)
  could break out of the document structure or forge entries (e.g. a fake `<file>` in `CLAUDE.md`,
  which AI agents read as a locked-file directive). Markdown/plain-text outputs are unchanged
  (free text, no structure to break). New `OutputEscapingSecurityTest` proves a hostile reason
  cannot break out of the XML/JSON/YAML structure. This also fixes a latent correctness bug where
  generic signatures produced malformed XML in `CLAUDE.md`. YAML flow-list items (e.g. the
  `@AIAudit` `checkFor` list in `.plandex.yaml`) are now individually quoted and escaped so an item
  containing `]`, `,`, or `"` cannot break out of the sequence.
- **Hardened the locked-files GitHub Action** against git option-injection: reject a base ref that
  starts with `-` and terminate the `git diff` argument list with `--`.
- **Atomic writes now use a secure random staging file.** `GuardrailFileWriter` previously staged
  output at the predictable path `<file>.vibetags-tmp` and followed symlinks, so a pre-planted
  symlink there (local workspace write access) could redirect a write to an arbitrary file. It now
  stages via `Files.createTempFile` (random name, `O_EXCL` creation) in the target directory and
  cleans up on failure.
- **Documented the threat model** in `docs/SECURITY.md` (compile-time only, no runtime surface;
  generated files are AI instructions derived from source annotations — review annotation text as
  code) and refreshed the supported-versions table to 1.0.x.

## [1.0.0-RC2] - 2026-06-28

Second release candidate for 1.0. Rolls up everything since RC1: ten new AI platforms (43 → see
project facts), the `AGENTS.md` sole-file fallback, optional `reason` on the eleven marker
annotations, processing-path performance work, and a documentation consistency pass with an
enforced single source of truth for the project counts.

### Documentation
- **Single source of truth for the project counts.** The README "At a glance" line now states the
  two headline numbers once — **39 annotations**, **37 AI platforms** — and every other doc links
  back to it instead of restating them. Fixed stale/contradictory figures that had drifted across
  the README, `docs/ARCHITECTURE.md`, and `example/README.md` (variously claiming 15/24/27 annotations
  and 27/40+/43 platforms). New `ProjectFactsConsistencyTest` enforces both: the documented annotation
  count must equal the number of `@interface` types, and the documented platform count must equal the
  number of distinct platforms enumerated in the README list — so the docs can no longer silently
  drift from the code.
- **The example now passes a `reason` to all eleven marker annotations** (`@AIStrictTypes`,
  `@AIPublicAPI`, `@AIPure`, `@AISandboxOnly`, `@AILegacyBridge`, `@AISchemaSafe`,
  `@AIStrictExceptions`, `@AIStrictClasspath`, `@AIInternationalized`, `@AIParallelTests`,
  `@AIPrototype`), showcasing the cross-session rationale capability. The example already exercises
  all 39 annotations.
- **The `vibetags-usage` skill now demonstrates `reason` on every marker annotation** (its examples
  previously showed the bare markers).
- **Added an ArchUnit badge** to the README, linking to `ArchitectureRulesTest` (the architecture
  fitness functions run as part of the standard build).
- **Closed gaps in the example's CI verification.** Cline (`.clinerules`), JetBrains Junie
  (`.junie/guidelines.md`), and Firebase AI (`.idx/airules.md`) were opted-in/generatable but not
  checked by the `build.yml` "Verify Generated AI Config Files" step — and Firebase's output was
  never even committed. The Firebase output is now committed and all three are added to the verify
  list (both the Maven and Gradle legs). The granular per-class platforms remain verified via one
  representative file each.

### Added
- **Optional `reason` on the eleven marker annotations** — `@AILegacyBridge`, `@AIStrictClasspath`,
  `@AIInternationalized`, `@AIPublicAPI`, `@AISchemaSafe`, `@AIStrictExceptions`, `@AIStrictTypes`,
  `@AIParallelTests`, `@AISandboxOnly`, `@AIPure`, `@AIPrototype`. These previously carried no
  attributes, so they could only emit a canned, generic instruction. They now accept an optional
  `reason` (defaulting to `""`, so existing usages compile unchanged) that is surfaced in the
  generated output — appended to the rule text on the markdown/plain-text platforms and as a
  `<reason>…</reason>` element in `CLAUDE.md`. The point is to **carry the *why* across AI
  sessions**: a marker preserves only a verdict ("be strict here"), but the rationale ("currency
  math broke in INC-4412 when a double leaked in") is exactly the non-inferable context a later
  agent — which no longer has the originating session — needs to weigh or safely override the
  rule. Nothing is emitted when `reason` is left blank. Covered by `MarkerReasonEndToEndTest`.

### Performance
Four changes to the per-round processing and rendering paths, all behaviour-preserving (every one
of the 1033 unit tests passes unchanged):

- **Skip `getElementsAnnotatedWith` for annotation types that aren't present** — in both
  `AnnotationCollector.collect()` *and* `AnnotationValidator.validate()`. Both consult the set of
  annotation types javac reports present this round (the `annotations` argument of `process()`) and
  query only those. Previously every round scanned all root elements ~39 times in collect and a
  further ~30 times in validate; for a project that uses a handful of annotation types, ~60 of those
  scans returned empty. Querying an absent type returns empty, so skipping it is equivalent.
- **Skip Tree API position resolution unless the lock report is enabled.** Source positions for
  `@AILocked` elements (javac Compiler Tree API) are consumed only by the `.vibetags-locks` report;
  when it isn't opted in, that per-element work is skipped entirely.
- **Pre-size renderer output buffers from the collected element count.** The nine large O(N) prose
  renderers (Cursor, Claude, Gemini, Qwen, Copilot, Windsurf, Zed, Aider, llms.txt/-full) now start
  their `StringBuilder` at an estimate derived from the element count instead of a fixed 4 KB,
  avoiding repeated grow-and-copy reallocation on large projects.

- **Measured impact** (`MemoryVolumeStressTest`, original 1.0.0-RC1 vs optimized, captured
  back-to-back on the same machine — see `load-tests/results/1.0.0-RC1/`): processor-attributable
  **allocation overhead drops ~4–5 % at N ≥ 500 annotated classes** (211.5 → 202.1 MB at N = 1000,
  ≈ 9 MB less heap pressure per 1000-class module) and 16–37 % at small N where the avoided
  per-round work dominates. The deterministic allocation win is driven mainly by the Tree API skip
  and the collect-scan skip; the validator-scan skip is primarily a *CPU / scan-count* reduction
  (~60 → ~k full element scans per round) and the buffer pre-sizing trims resize churn — neither
  adds much to the byte count. Wall-clock overhead is unchanged within run-to-run variance: on
  commodity hardware the synthetic `processorTime − baselineTime` delta is noise-dominated (baseline
  runs occasionally even measured negative overhead), so deterministic allocation is the metric of
  record.

  ![Allocation overhead, baseline vs optimized](../load-tests/results/_plots/alloc-before-after-1.0.0-RC1.png)

### Changed
- **`AGENTS.md` is now only generated when it is the *sole* AI config file present.** When
  `AGENTS.md` coexists with any other opted-in AI config file (e.g. `CLAUDE.md`, `.cursorrules`),
  the `codex` service is dropped during `resolveActiveServices()` and `AGENTS.md` is left
  untouched — which also disables the Codex sidecar config (`.codex/config.toml`, `.codex/rules/`)
  it would otherwise drive.

  **Why this changed:**
  - `AGENTS.md` is no longer Codex-specific — it has become a *de facto cross-tool standard* that
    many agents read. Unlike a tool-specific file such as `.cursorrules`, its mere presence is a
    weak signal of intent: it does not tell us *which* tool put it there or what it is for.
  - In practice, once a repo adopts more than one AI tool, teams routinely reduce `AGENTS.md` to a
    thin **pointer** — `See CLAUDE.md` or an `@import` — so a single source of truth lives in one
    file and the rest reference it. VibeTags writes between `# VIBETAGS-START/END` markers, but a
    hand-authored pointer typically has no markers, so the previous behaviour appended a full
    generated block to it and effectively buried the human's pointer.
  - The opt-in model elsewhere relies on a file being *unambiguously* tied to one platform. For
    `AGENTS.md` that assumption no longer holds, so "file exists ⇒ manage it" was too aggressive.
    The narrower rule — *manage it only when nothing else has opted in* — keeps the convenience for
    single-tool projects (where `AGENTS.md` clearly is the guardrail file) while refusing to clobber
    a likely pointer in multi-tool projects. Users who genuinely want VibeTags to own `AGENTS.md`
    can still get that by opting in to `AGENTS.md` alone.
  - The Codex sidecar (`.codex/*`) is gated on the same `codex` activation, so it follows
    `AGENTS.md`: skipping the prose pointer while still rewriting Codex's operational config would
    be an inconsistent half-active state, so the whole Codex platform is treated as one unit.

  Covered by `AgentsMdSoleFallbackTest` in both directions (sole-file → written, coexisting →
  skipped); the example now ships `AGENTS.md` as a hand-authored pointer to `CLAUDE.md` to
  demonstrate the rule, and CI asserts it is left untouched.

### Added
- **10 new generated platform targets** (43 platforms total), all opt-in via the existing
  file-presence model and adding zero overhead to projects that don't enable them:
  - **AI pull-request reviewers** — `.coderabbit.yaml` (CodeRabbit `reviews.path_instructions`),
    `.pr_agent.toml` (Qodo/Codium PR-Agent `extra_instructions`), and `ellipsis.yaml`
    (one `pr_review.rules` entry per guardrail). These flag PRs that violate VibeTags guardrails
    even when a local agent ignores them.
  - **Context-packer ignore files** — `.repomixignore`, `.gitingestignore`, `.gptignore`,
    `.ghostcoderignore`, `.piecesignore` (reuse the existing `IgnoreFileRenderer`).
  - **Void Editor** — `.void/rules.md` (mirrors the `.cursorrules` markdown layout).
  - **Roo Code custom mode** — `.roomodes` defining a "VibeTags Architect" mode whose
    `customInstructions` carry the project guardrails.
  - The reviewer/mode configs share a `GuardrailInstructionBlock` helper that reuses the
    existing per-annotation formatters, so their content stays in lock-step with the rest of
    the generated guardrails. New `NewPlatformsV4EndToEndTest` covers all ten; CI now resets,
    regenerates, and verifies them in the example project on both the Maven and Gradle legs.

### Documentation
- Updated the platform lists and counts (now **43 platforms**) across `README.md`, root
  `CLAUDE.md`, `docs/ARCHITECTURE.md`, `docs/WORKFLOW.md`, `example/README.md`, and the
  `vibetags-usage` skill (opt-in commands + Supported Output Files table).

## [1.0.0-RC1] - 2026-06-13

First release candidate for 1.0. All on-disk machine formats are now version-stamped, the
build fingerprint folds in the processor version, and the public API surface is frozen ahead
of the stable 1.0.0 release.

### Added
- **`Automatic-Module-Name` in both jar manifests** (`se.deversity.vibetags.annotations`,
  `se.deversity.vibetags.processor`) so JPMS consumers get a stable module name instead of a
  filename-derived automatic one. `Implementation-Version` is now also written to the manifest
  (Maven and Gradle builds).
- **Format-version fields on every on-disk machine format** ahead of 1.0:
  - `.vibetags-cache` carries a `# format: 1` header; caches written in a newer, unknown format
    are discarded wholesale instead of mis-parsed.
  - `.vibetags-mod-*` sidecars: the existing `# version=1` header is now *enforced* on load —
    a sidecar written by a newer processor is skipped (never deleted) in mixed-version
    multi-module builds.
  - `.vibetags-locks` starts with a `{"type":"format","version":1}` JSON record; consumers that
    filter on `type == "locked"` (like the bundled GitHub Action) are unaffected.

### Changed
- **The processor version is now part of the build fingerprint** (`BuildFingerprint`). Upgrading
  VibeTags invalidates the previous `.vibetags-cache` fingerprint, so a release that renders
  different content from unchanged annotations can no longer be skipped by the short-circuit.
  Expect one full regeneration on the first compile after any upgrade.

### Fixed
- **`@AIInputSanitized` / `@AISecureLogging` on method parameters now emit the fully qualified
  element path** (e.g. `com.example.Foo.exportKeys(java.lang.String)#filePath`) instead of the
  bare parameter name, which made same-named parameters on different methods indistinguishable
  (#212). **Migration note:** generated guardrail files containing parameter-level entries will
  show a one-time diff on the first compile after upgrading; CI check mode (`-Avibetags.check=true`)
  will flag this as drift until the files are regenerated.

### Build
- Bumped `spotbugs-maven-plugin` 4.9.8.3 → 4.10.2.0 (its JSpecify-aware analyzer found a missing
  null guard in `JunieRenderer`, now fixed) and `jacoco-maven-plugin` 0.8.14 → 0.8.15.

### Documentation
- Documented all 39 annotations consistently: `CLAUDE.md` (annotation table, semantics, and
  validation warnings for the 12 v0.9.9 annotations) and `USAGE.md` (new sections for
  `@AIFeatureFlag`, `@AISecure`, and the twelve v0.9.9 precision guardrails).

## [0.9.9] - 2026-05-31

### Added
- **12 new AI guardrail annotations** with compile-time validation rules, formatters, and showcase examples.
- **Firebase AI support** with `.idx/airules.md` output integration.
- **Static analysis enhancements**: Checkstyle and Error Prone integrated into the build. Replaced inline PMD suppressions with a central `pmd-ruleset.xml`.
- **CI/CD**: Added Windows and macOS cross-platform test jobs, bumped Java target to 21.

### Refactored
- Extracted duplicate formatter logic to satisfy CPD.
- Improved resilient sidecar and cache logic for different filesystem roots and symlinked temp dirs.

### Performance
- Isolated parallel file writes from the host `commonPool`.

### Fixed
- Disabled `UnsafeFinalization` check for JDK 26 compatibility.
- Ensure consumer build never fails on guardrail errors by downgrading failures to WARNING.
- Achieved full branch coverage for all 12 V5 AI guardrail annotations.

## [0.9.8] - 2026-05-25

### Added

- **SpotBugs static analysis** integrated into the Maven build (`spotbugs-maven-plugin:4.9.8.3`,
  `effort=Max`, `threshold=Low`); runs in the `verify` phase and fails the build on any finding.
  Upgrading from 4.9.3.0 → 4.9.8.3 simultaneously adds Java 26 (class file major version 70) support,
  fixing a CI failure on the JDK 26 matrix leg.

- **JSpecify 1.0.0 null annotations** throughout the processor source:
  - `@NullMarked` `package-info.java` files for all 5 processor packages establish non-null-by-default
  - `@Nullable` on every nullable return type: `PlatformRenderer.render()`, `Platform.fromServiceKey()`,
    `ModuleSidecar.load()`, `WriteCache.getBuildFingerprint()`, `WriteCache.getSidecarStamp()`,
    `GuardrailFileWriter.getMarkersFor()`
  - `@Nullable` on all nullable constructor parameters and fields throughout `AIGuardrailProcessor`,
    `GuardrailFileWriter`, `OrphanWarner`, `VibeTagsLogger`, and `WriteCache`

- **ArchUnit 1.4.0 architecture fitness functions** — 7 rules that make structural invariants
  machine-enforceable (run as part of the normal test suite):
  - All public classes in `content.annotations` must implement `AnnotationFormatter` and be `final`
  - All public classes in `content.platforms` must implement `PlatformRenderer` and be `final`
  - Formatter and renderer classes must have no non-static instance fields (thread-safety under the
    `ForkJoinPool` parallel writes added in v0.9.7)
  - The `content.annotations` and `content.platforms` sub-packages must be cycle-free

### Fixed (SpotBugs analysis)

- **`AnnotationCollector`** — all 27 annotation-set getters now return `Collections.unmodifiableSet()`
  wrappers instead of exposing the internal `LinkedHashSet` directly (`EI_EXPOSE_REP`)
- **`RenderingContext`** — constructor now makes a defensive `LinkedHashSet` copy of the `activeServices`
  parameter before wrapping with `unmodifiableSet` (`EI_EXPOSE_REP2`)
- **`LlmsRenderer`** — 25 anonymous `FormatterCaller` implementations converted to lambdas, eliminating
  hidden outer-class captures (`SIC_INNER_SHOULD_BE_STATIC_ANON`)
- **`VibeTagsLogger`** — both `shutdown()` overloads narrowed from `catch (Exception)` to
  `catch (RuntimeException)` to avoid silently swallowing checked exceptions (`REC_CATCH_EXCEPTION`)
- **`GuardrailFileWriter`**, **`ModuleSidecar`**, **`WriteCache`** — null guards added for
  `Path.getFileName()` and `Path.getParent()` (both return `null` for root paths)
  (`NP_NULL_ON_SOME_PATH_FROM_RETURN_VALUE`)
- **`AIGuardrailProcessor`** — removed 5 unread field declarations (`URF_UNREAD_FIELD`)

### Fixed (ArchUnit analysis)

- **`ClineRenderer`**, **`JunieRenderer`** — the shared `CursorRenderer` field was `private final`
  (one new instance per renderer object); changed to `private static final` since `CursorRenderer` is
  stateless, eliminating unnecessary allocations and correctly satisfying the no-instance-fields rule

### Refactored

- **`GuardrailContentBuilder` modularised** (PR #178, `refactor/issue-4-guardrail-content-builder`):
  the monolithic 2 100-line class has been decomposed into a three-layer content pipeline:
  - **`AnnotationFormatter`** (SPI interface) — one stateless implementation per annotation (27 classes
    in `internal.content.annotations`); each formatter renders its annotation's attributes into a
    platform-neutral text block
  - **`PlatformRenderer`** (SPI interface) — one stateless implementation per target platform (18 classes
    in `internal.content.platforms`); each renderer assembles the full output file by calling the
    appropriate formatters via `FormatterRegistry`
  - **`FormatterRegistry`** and **`PlatformRendererRegistry`** — lookup tables that map annotation types
    and `Platform` enum values to their respective implementations; `GuardrailContentBuilder` is now a
    thin coordinator that delegates all content generation to these registries
  - **`RenderingContext`** — immutable value object carrying the active-services set and per-build options
    through the render call chain, replacing scattered method parameters
  - **`Platform`** enum — centralises the platform ↔ service-key mapping that was previously spread
    across `GuardrailContentBuilder` and `ServiceRegistry`
  - Adding a new platform or annotation now requires one new class and one registry entry; no changes to
    `GuardrailContentBuilder` or any existing renderer/formatter

---

## [0.9.7] - 2026-05-20

### Added

- **3 new annotations** (total annotation count: 27):

  | Annotation | Targets | Description |
  |---|---|---|
  | `@AIIdempotent` | TYPE, METHOD | Declares an operation must be idempotent; AI must not introduce side effects that cause repeated calls to produce different results |
  | `@AIFeatureFlag` | TYPE, METHOD, FIELD | Marks code gated behind a runtime feature flag; AI must preserve the flag check and handle both enabled and disabled paths |
  | `@AISecure` | TYPE, METHOD | Marks security-critical code (authentication, encryption, session management); every change must be flagged for security review |

  Compile-time validation warnings for the new annotations:
  - `@AIIdempotent` + `@AIDraft` — contradictory (stable contract vs. unfinished element)
  - `@AIFeatureFlag` + `@AILocked` — contradictory (locked freezes; flag implies conditional execution)
  - `@AIFeatureFlag` with blank `flag` — no-op; the flag key is unspecified
  - `@AISecure` with blank `aspect` — advisory; specify the security concern
  - `@AISecure` + `@AIIgnore` — contradictory; `@AIIgnore` hides but `@AISecure` requires AI visibility

- **3 new platform integrations**:

  | Platform | File | Format |
  |---|---|---|
  | Cline AI assistant | `.clinerules` | Markdown |
  | JetBrains Junie | `.junie/guidelines.md` | Markdown |
  | Amazon Kiro (granular per-class) | `.kiro/steering/*.md` | Markdown |

- **Parallel file writes** — all active platform files are now written concurrently via
  `ForkJoinPool.commonPool()`, reducing annotation-processor wall-clock time on large projects with
  many enabled platforms

- **WriteCache fast-path speedup** — 272–322× wall-clock speedup at 1 MB body size when the
  fingerprint short-circuit is not active but content is byte-stable; avoids UTF-8 re-encoding on the
  comparison path

### Fixed

- Concurrent test helpers in `CapturingProcessor` switched to `ConcurrentHashMap` to prevent race
  conditions when processor tests run in parallel
- PMD: `LooseCoupling` (Queue interface), `UnusedPrivateField` (`junieRules` field)
- `plot-cache-hit.py`: removed hardcoded `DEFAULT_INPUT` path, added `argparse` for proper CLI use

### Migration

Bump the BOM coordinate to `0.9.7`. All 3 new annotations are in `vibetags-annotations:0.9.7`.

```xml
<vibetags.bom.version>0.9.7</vibetags.bom.version>
```

---

## [0.9.5] - 2026-05-19

### Added

- **14 new annotations** bringing the total from 10 (Central `0.8.0`) to 24. Five were present in the local
  `0.8.0` build (13.4 kB) but absent from the published Central JAR (9.7 kB — built from an earlier snapshot).
  `0.9.5` is the first release where all 24 annotations ship to Central:

  | Annotation | Targets | Description |
  |---|---|---|
  | `@AIThreadSafe` | TYPE, METHOD | Declares an explicit thread-safety strategy (`SYNCHRONIZED`, `LOCK_FREE`, `IMMUTABLE`, `THREAD_LOCAL`, `OTHER`); AI must preserve the named invariant |
  | `@AIImmutable` | TYPE | Declares a type immutable; compile-time warning when any non-static instance field is non-final |
  | `@AIDeprecated` | TYPE, METHOD, FIELD | Actively routes AI toward migrating callers; richer than Java's `@Deprecated` (`replacedBy`, `migrationGuide`, `deadline`) |
  | `@AIObservability` | TYPE, METHOD | Names metrics, trace spans, and log statements downstream dashboards depend on; AI must not silently remove or rename them |
  | `@AIRegulation` | TYPE, METHOD, FIELD | Ties code to a specific regulatory clause (GDPR, PCI-DSS, HIPAA, SOX); AI must document compliance impact for every change |
  | `@AIArchitecture` | TYPE | Declares the architectural layer this class belongs to (`belongsTo`) and the layers it must never import from (`cannotReference`); AI must not introduce cross-layer dependencies |
  | `@AILegacyBridge` | TYPE, METHOD | Marks compatibility bridges working around upstream bugs or quirks; AI must not modernize the structure — only internal business logic may change |
  | `@AIStrictClasspath` | TYPE, METHOD | Prohibits dynamic class loading, custom `ClassLoader`s, and runtime reflection hacks; all dependencies must be resolvable at compile time |
  | `@AIInternationalized` | TYPE, METHOD | All user-visible text must be resolved via i18n resources (e.g., `MessageSource`, `ResourceBundle`); AI must never hardcode user-facing strings |
  | `@AIPublicAPI` | TYPE, METHOD | All changes must be additive and backward-compatible; renaming methods, changing parameter types, or altering serialization formats is forbidden |
  | `@AISchemaSafe` | TYPE, FIELD | Prevents destructive schema changes (column drops, table drops, field renames) without explicit backward-compatible migrations |
  | `@AIStrictExceptions` | TYPE, METHOD | Prohibits catching or throwing `Exception`/`Throwable`; requires specific exception types with descriptive messages and preserved stack traces |
  | `@AIStrictTypes` | TYPE, METHOD, FIELD | Prohibits loose types (`Object`, raw collections, `double` for currency); requires well-defined domain models or strongly-typed transfer objects |
  | `@AIParallelTests` | TYPE, METHOD | Generated or modified tests must be safe for parallel execution: no shared mutable state, no fixed ports, no execution-order dependencies |

  Compile-time validation warnings added for contradictory combinations:
  - `@AIImmutable` on a type with a non-final, non-static instance field
  - `@AIThreadSafe(IMMUTABLE)` + `@AIImmutable` — redundant
  - `@AIObservability` with no `metrics`, `traces`, or `logs` — no-op
  - `@AIRegulation` with a blank `standard` — required attribute missing
  - `@AIDeprecated` + `@AILocked` on the same element — contradictory

- **Multi-module Maven/Gradle aggregation** — fixes a last-writer-wins bug where only the last module to compile
  was represented in shared output files (`.cursorrules`, `CLAUDE.md`, etc.) when multiple modules shared the
  same `vibetags.root`.

  How it works: each module writes its rendered per-service bodies to a sidecar file
  (`.vibetags-mod-<moduleId>`) at the shared root. On each compile, all sibling sidecars are read and merged
  into the shared output. Multi-module output uses module sub-markers so each module's contribution is
  traceable:
  ```
  # VIBETAGS-MODULE: module-graph
  ## LOCKED FILES
  * `com.example.graph.Node`
  # VIBETAGS-MODULE-END: module-graph
  # VIBETAGS-MODULE: module-cli
  ## MANDATORY SECURITY AUDITS
  * `com.example.cli.KartaCli`
  # VIBETAGS-MODULE-END: module-cli
  ```
  Single-module projects: zero change in behaviour — no sidecars are read, no sub-markers are emitted.

  Stale sidecar detection: sidecars whose `modulePath` directory no longer exists under the shared root are
  automatically deleted, handling modules removed from the project.

  The build fingerprint short-circuit was extended with a `# sidecar-stamp:` field (polynomial hash of all
  sidecar file mtimes) so a sibling module's annotation change correctly invalidates the fingerprint and
  triggers regeneration.

- **Dogfooding / self-annotation** — the processor now annotates its own source files with VibeTags
  annotations (`@AICore`, `@AIContract`, `@AILocked`, `@AIPerformance`, `@AIImmutable`, `@AIContext`),
  making the project its own living example. A `self-annotate` Maven profile was added to
  `vibetags/pom.xml` to regenerate the guardrail output after annotation changes:
  ```bash
  # Requires 'mvn install' once first to bootstrap the processor into local Maven repo
  cd vibetags && mvn clean compile -Pself-annotate
  ```

### Fixed

- **Version skew between Central and local builds** — `vibetags-annotations:0.8.0` on Maven Central (9.7 kB)
  was built before the five new annotation classes were added, while the locally-built `0.8.0` (13.4 kB)
  included them. Same coordinates, different content. `0.9.5` draws the clean line: the Central `0.8.0` jar
  had 10 annotations; `0.9.5` is the first complete release with all 15.

### Migration

Bump the BOM coordinate (or the three explicit coordinates) to `0.9.5`. No code changes required.

```xml
<dependency>
    <groupId>se.deversity.vibetags</groupId>
    <artifactId>vibetags-bom</artifactId>
    <version>0.9.5</version>
    <type>pom</type>
    <scope>import</scope>
</dependency>
```

All 14 new annotations require the 0.9.5 annotations jar. None were available in the Central 0.8.0 jar:
`@AIThreadSafe`, `@AIImmutable`, `@AIDeprecated`, `@AIObservability`, `@AIRegulation`,
`@AIArchitecture`, `@AILegacyBridge`, `@AIStrictClasspath`, `@AIInternationalized`,
`@AIPublicAPI`, `@AISchemaSafe`, `@AIStrictExceptions`, `@AIStrictTypes`, `@AIParallelTests`.

## [0.8.0] - 2026-05-06

### Added

- **`@AITestDriven` annotation** — enforces a strict Red-Green-Refactor workflow on the annotated class or method. AI assistants **must not** propose changes without also providing the corresponding test code update in the same response; a change without matching tests is treated as incomplete. Four attributes give fine-grained control:
  - `framework` (`Framework[]`, default `{JUNIT_5}`) — testing frameworks the AI must use; combine freely (`{JUNIT_5, MOCKITO}`, etc.). Supported values: `JUNIT_5`, `JUNIT_4`, `TESTNG`, `MOCKITO`, `ASSERTJ`, `SPOCK`, `NONE`.
  - `coverageGoal` (`int`, default `100`) — minimum statement-coverage percentage the AI must achieve in the generated or updated tests (0–100).
  - `testLocation` (`String`, default `""`) — explicit path to the corresponding test file; leave empty to let the AI infer the test class by naming convention.
  - `mockPolicy` (`String`, default `""`) — instruction describing how external dependencies should be handled in tests.

  Two compile-time warnings flag contradictory combinations:
  - `@AITestDriven` + `@AIIgnore` — `@AIIgnore` excludes the element from AI context entirely; `@AITestDriven` cannot enforce test coverage on an ignored element.
  - `@AITestDriven` + `@AILocked` — `@AILocked` prohibits all modifications; `@AITestDriven` permits changes only when tests are updated. A third warning fires for `coverageGoal` values outside 0–100.

- **7 new AI platform integrations**, all opt-in via the existing file-presence model:

  | Platform | File / directory | Format |
  |---|---|---|
  | PearAI (granular per-class rules) | `.pearai/rules/*.md` | YAML front-matter + Markdown |
  | Mentat | `.mentatconfig.json` | JSON config |
  | Sweep (GitHub App) | `sweep.yaml` | YAML rules list |
  | Plandex | `.plandex.yaml` | YAML guardrails |
  | Double.bot | `.doubleignore` | Glob patterns |
  | Open Interpreter | `.interpreter/profiles/vibetags.yaml` | YAML profile |
  | Codeium | `.codeiumignore` | Glob patterns |

  As with all VibeTags platforms: **never creates these files** — `touch <file>` or `mkdir -p <dir>` to opt in, delete to opt out. New platforms add zero overhead to projects that don't enable them.

### Changed

- Bumped the `vibetags-usage` skill to **v0.8.0** — aligns skill versioning with the library version going forward. Adds `@AITestDriven` to the trigger phrase list and the Annotation Reference, expands the Annotation Combinations table with four new `@AITestDriven` rows, adds three new entries to the Diagnosing Issues table for the `@AITestDriven` warnings, adds PearAI to the Granular Rules table, adds all 7 new platforms to the Quick Setup opt-in commands and the Supported Output Files table, and updates the dependency snippet version from `0.5.5` to `0.7.1`.

### Performance

No targeted performance work. This is a pure feature release; generated output is byte-identical to 0.7.1 for any annotation/platform combination that existed before 0.8.0.

#### JMH hot-path (`avgt`, µs/op, lower is better)

Same machine (i7-1260P), JDK 26, `-wi 3 -i 5 -f 1`.

| Benchmark | 0.7.1 | **0.8.0** | Δ |
|---|---:|---:|---:|
| `buildServiceFileMap` | 4.23 ± 0.63 | **9.34 ± 2.33** | +1 service file lookup — within JMH jitter |
| `resolveActiveServices_allPresent` | 272.4 ± 5.7 | **775 ± 361** | High variance; wider error bars due to fewer forks |
| `resolveActiveServices_nonePresent` | 249.2 ± 21.4 | **438 ± 651** | High variance; new platforms add ~7 extra stat calls |
| `writeFileIfChanged_largeWrite` | 880 ± 137 | **892 ± 53** | Within noise |
| `writeFileIfChanged_noChange` | 199 ± 4 | **198 ± 10** | Flat — cache hit path unchanged |
| `writeFileIfChanged_smallWrite` | 741 ± 79 | **1537 ± 1457** | High variance; directionally flat |

`resolveActiveServices` numbers are higher than 0.7.1, with two contributing causes. The **real cause**: `resolveActiveServices` calls `Files.exists()` for every key in `OPT_IN_KEYS` unconditionally, and `buildServiceFileMap` calls `root.resolve()` for every registered path. The 0.8.0 map grew from 32 to 39 entries and `OPT_IN_KEYS` from 28 to 35 — approximately +25% more calls per invocation. On 0.7.1's 272 µs baseline that projects to ~340 µs. The **dominant cause of the larger observed number**: high per-run variance. The 0.7.1 values sit inside the 0.8.0 confidence intervals (`resolveActiveServices_allPresent` 95% CI: 414–1136 µs; `resolveActiveServices_nonePresent` 95% CI: −213–1089 µs), so the 2.8× figure is statistically inconclusive — not a proven regression. Re-running with `-f 3 -wi 5 -i 10` would separate signal from noise. The `writeFileIfChanged` variants confirm that the actual write path is unaffected by the new platforms.

![JMH hot-path benchmarks by release (log y)](changelog-assets/0.8.0/hotpath-by-release.png)

![JMH `writeFileIfChanged` variants (linear scale)](changelog-assets/0.8.0/writeFileIfChanged-detail.png)

#### Stress sweep — `Overhead(ms)` (processor − baseline)

| N | 0.5.6 | 0.7.0 | 0.7.1 | **0.8.0** |
|---:|---:|---:|---:|---:|
| 10 | 432 | 425 | 445 | 470 |
| 100 | 183 | 228 | 217 | 260 |
| 500 | 283 | 16 | 376 | 172 |
| 1000 | 211 | 13 | 333 | 138 |

![Annotation-volume overhead vs. N — 0.5.6 / 0.7.0 / 0.7.1 / 0.8.0](changelog-assets/0.8.0/overhead-vs-n.png)

N=500 and N=1000 numbers are lower than 0.7.1 for this run, consistent with the ±15% Windows process-launch jitter documented in `load-tests/README.md`. The stress test does not opt in to any of the 7 new platforms, so new-platform overhead cannot be measured here.

#### Memory

![Allocation overhead vs. N](changelog-assets/0.8.0/memory-overhead-vs-n.png)

Allocation overhead is indistinguishable from prior releases. `@AITestDriven` adds one `LinkedHashSet` entry per annotated element — the same cost as every other annotation type.

### Migration

Bump the BOM coordinate (or the three explicit coordinates) to `0.8.0`. No code changes required.

```xml
<dependency>
    <groupId>se.deversity.vibetags</groupId>
    <artifactId>vibetags-bom</artifactId>
    <version>0.8.0</version>
    <type>pom</type>
    <scope>import</scope>
</dependency>
```

To enable any of the new platforms, create the placeholder file/directory in your project root:

```bash
mkdir -p .pearai/rules
touch .mentatconfig.json sweep.yaml .plandex.yaml .doubleignore .codeiumignore
mkdir -p .interpreter/profiles && touch .interpreter/profiles/vibetags.yaml
```

## [0.7.1] - 2026-05-05

A pure performance release. Three optimisations target the steady-state incremental-build path; one ergonomic improvement reduces per-call syscall count. No API changes, no new annotations, no new platforms; output is byte-identical to 0.7.0 — all 75 end-to-end snapshot tests confirm this.

### Performance

- **Per-output-file write cache (`.vibetags-cache`).** New sidecar at the project root recording a 32-bit `String.hashCode()` fingerprint of the last-written body, file size, and file mtime for every generated platform file. On the next compile, if the cache says we wrote that exact body and the file is byte-stable since (size + mtime unchanged), the writer skips the entire read-and-compare-and-write path. The fingerprint uses `String.hashCode()` (cached internally on the `String`, HotSpot-intrinsified on x86) rather than a heavier hash so the cache lookup never has to materialise the body's UTF-8 byte array — which is what makes the 10,000× allocation reduction at 1 MB body size possible. Collision probability for two non-adversarial VibeTags bodies is ~1 in 4 billion, and a collision could only cause us to skip writing identical content (never silently corrupt output, since size + mtime are also checked). Cache is auto-rebuilt if missing or corrupt; safe to delete; gitignored.

  **Measured impact** (new `WriteCacheHitBenchmark` in `load-tests/`, JMH AverageTime + GC profiler, 100-call batches per measurement to amortise framework floor):

  | Body size | File type | cache hit | no cache | wall-clock speedup | allocation reduction |
  |---|---|---:|---:|---:|---:|
  | 1 KB | `.md` (marker) | 16.4 µs | 208.5 µs | **13×** | **15×** |
  | 1 KB | `.cursorrules` (non-marker) | 10.0 µs | 209.4 µs | **21×** | **14×** |
  | 12 KB | `.md` | 18.1 µs | 262.7 µs | **15×** | **135×** |
  | 12 KB | `.cursorrules` | 17.4 µs | 297.3 µs | **17×** | **128×** |
  | 1 MB | `.md` | 18.6 µs | 3,405 µs | **183×** | **11,159×** |
  | 1 MB | `.cursorrules` | 18.1 µs | 3,285 µs | **181×** | **10,595×** |

  The cache hit path is essentially constant time (~16-19 µs) regardless of body size — it's bounded by one `Files.readAttributes` syscall plus an O(1) cached hashCode lookup. The no-cache path scales linearly with body size because it must `readString` the entire file on every call and pay the matching String + char[] + strip-copy allocations.

  ![Wall-clock per writeFileIfChanged call](changelog-assets/0.7.1/cache-hit-time.png)

  ![Allocation per writeFileIfChanged call](changelog-assets/0.7.1/cache-hit-alloc.png)

  Full analysis (including the engineering story behind why we landed on `String.hashCode()` after rejecting SHA-256 and CRC32C): `load-tests/results/0.7.1/jmh-cache-hit-summary.md`.
- **Streaming byte-compare for non-marker writes.** When a non-marker output file (`.cursorignore`, `.aiderignore`, `.aiexclude`, ignore-style files, `.json` / `.toml` configs) exists at exactly the new content's byte length, `writeFileIfChanged` now stream-compares with early-exit on first byte mismatch instead of materialising the full file as a `String` for `.equals()`. Avoids a multi-MB allocation on large ignore files and finds mismatches in the first kilobyte without reading the rest. The strip-tolerant `readString` path is still used for ≤64-byte size differences.
- **Pre-sized per-platform `StringBuilder`s.** `GuardrailContentBuilder` now pre-allocates the nine main per-platform buffers (`cursorRules`, `claudeMd`, `codexAgents`, `copilot`, `qwenMd`, `windsurfRules`, `zedRules`, `llmsTxt`, `llmsFullTxt`) based on collected element count (~1500 chars per element, capped at 256 KB). Eliminates the log₂(N) `char[]` grow-and-copy passes that the eight per-annotation `appendXxx()` loops previously triggered.
- **Halved syscall count on the cache hot-path.** `WriteCache.isUnchanged` now uses a single `Files.readAttributes(BasicFileAttributes.class)` call to read both size and mtime in one stat instead of two separate `Files.size()` + `Files.getLastModifiedTime()` calls. `WriteCache.recordWrite` reuses `body.getBytes(UTF_8).length` (the value just written) instead of issuing a redundant `Files.size()` syscall after the write. The cache write-side overhead drops from ~30 µs to ~10 µs on Windows.

### Tests

- `WriteCacheTest` (10 tests): hit / miss-on-different-body / mtime-invalidation / delete-invalidation / size-invalidation / persistence / corrupt-cache fallback / idempotent flush / invalidate.
- `WriteCacheProcessorIntegrationTest` (3 tests): cache file is created on first compile; second compile against unchanged sources keeps file mtimes stable; external edit invalidates the entry and triggers a rewrite that preserves user content above the marker block.
- `StreamingByteCompareTest` (8 tests): exact match, first-/last-byte mismatch, empty file/expected, 256 KB random content, 64 KB content with one bit flipped, multi-byte UTF-8, exact 8 KB buffer-boundary case.
- `WriteCacheHitBenchmark` (load-tests/, 8 JMH benchmarks): measures cache-hit vs. no-cache writeFileIfChanged paths against small (1 KB) and medium (12 KB) files, both marker (.md) and non-marker (.cursorrules) variants. Findings written up in `load-tests/results/0.7.1/jmh-cache-hit-summary.md`.

**Total: 423 unit/integration tests + 8 new JMH benchmarks. All green.**

### Numbers (same machine, JDK Temurin 26, `stress.max.classes=1000`)

#### JMH hot-path (`avgt`, µs/op, lower is better)

| Benchmark | 0.7.0 | **0.7.1** | Δ |
|---|---:|---:|---:|
| `buildServiceFileMap` | 6.69 ± 1.48 | **4.23 ± 0.63** | −37% |
| `resolveActiveServices_allPresent` | 499.6 ± 155.9 | **272.4 ± 5.7** | −45% (and 27× tighter error) |
| `resolveActiveServices_nonePresent` | 450.3 ± 106.5 | **249.2 ± 21.4** | −45% |
| `writeFileIfChanged_largeWrite` | 1486 ± 1277 | **880 ± 137** | −41% (9× tighter error) |
| `writeFileIfChanged_noChange` | 208 ± 9 | **199 ± 4** | within noise (±2× tighter) |
| `writeFileIfChanged_smallWrite` | 749 ± 50 | **741 ± 79** | within noise |

The dramatic error-bar tightening across the board is itself a signal: the 0.7.1 measurements were on a quieter machine state. The directional improvements on `largeWrite` and `resolveActiveServices_*` are real and code-attributable; on `smallWrite` and `noChange` we land at parity, which is the point — those benchmarks rewrite the file before each iteration and so always cache-miss, leaving only the bookkeeping cost to compare against. With the syscall trimming, that bookkeeping cost is now within JMH noise.

![JMH hot-path benchmarks by release (log y)](changelog-assets/0.7.1/hotpath-by-release.png)

![JMH `writeFileIfChanged` variants (linear scale)](changelog-assets/0.7.1/writeFileIfChanged-detail.png)

#### Stress sweep — `Overhead(ms)` (processor − baseline)

| N | 0.5.6 | 0.7.0 | **0.7.1** |
|---:|---:|---:|---:|
| 10 | 432 | 425 | 445 |
| 100 | 183 | 228 | 217 |
| 500 | 283 | 16 | 376 |
| 1000 | 211 | 13 | 333 |

![Annotation-volume overhead vs. N — 0.5.4 / 0.5.5 / 0.5.6 / 0.7.0 / 0.7.1](changelog-assets/0.7.1/overhead-vs-n.png)

The N=500/N=1000 numbers are higher than 0.7.0's lucky run but consistent with historical 0.5.6 (283 / 211). The stress test creates a fresh `TempDir` per leg, so the cache is always empty and Phase 1's hit-path benefit cannot be measured here — what's left to measure is Phase 3 (StringBuilder pre-sizing) plus Windows process-launch jitter (documented at ±15% in `load-tests/README.md`). `OutputSize(B)` remains byte-identical at every N.

#### Memory

![Allocation overhead vs. N — all releases overlap](changelog-assets/0.7.1/memory-overhead-vs-n.png)

Allocation overhead curves for all five releases (0.5.4–0.7.1) overlap to within ~5% — the new cache adds a sub-percent allocation cost per build (one `Entry` object + one short hex hash string per active platform), undetectable in this metric.

### Where the wins actually show up

- **Real example/ project, second `mvn compile` against unchanged sources:** every generated platform file mtime stays untouched. Cache hit on every file, zero reads, zero writes. Directly verified end-to-end.
- **Production Gradle daemon doing 100 incremental rebuilds without annotation changes:** ~100 × ~12 platforms × ~200 µs read/compare cycles avoided ≈ 240 ms saved — small per-build, real per-session.
- **First build on a 10 000-element project:** Phase 3's pre-sized buffers eliminate ~14 `char[]` grow-and-copies per platform, saving a few milliseconds and reducing GC pressure.

### What's NOT in this release

- No source-language API changes. `vibetags-annotations` is unchanged.
- No new annotations or platforms. `vibetags-bom` simply rolls both managed coordinates to 0.7.1.
- The `.vibetags-cache` file appears in the project root after the first compile. Add it to `.gitignore` (the example/`.gitignore` does this for you, project-wide `.gitignore` is updated in this release).

### Migration

Bump the BOM coordinate (or the three explicit coordinates) to `0.7.1`. No code changes required.

```xml
<dependency>
    <groupId>se.deversity.vibetags</groupId>
    <artifactId>vibetags-bom</artifactId>
    <version>0.7.1</version>
    <type>pom</type>
    <scope>import</scope>
</dependency>
```

## [0.7.0] - 2026-05-05

This release adds the `@AIContract` annotation and broadens platform coverage to 10 additional AI assistants, while landing the first end-to-end performance measurement of the internal-package refactor that shipped in 0.6.0. No breaking changes: existing 0.5.x / 0.6.0 setups continue to work unchanged.

### Added

- **`@AIContract` annotation** — freezes the **public signature** (method name, parameter types, parameter order, return type, checked exceptions) of a class or method while explicitly inviting AI to refactor the internal logic. Use when the API surface is pinned by an OpenAPI / AsyncAPI contract or by another service that binds to it through generated clients or message schemas. Unlike `@AILocked` (which prohibits all changes), `@AIContract` separates the immutable surface from the mutable body. Compile-time warnings flag two contradictory or overlapping combinations: `@AIContract` + `@AIDraft` (signature frozen but needs drafting) and `@AIContract` + `@AILocked` (`@AILocked` already prohibits everything). Generated as a dedicated `<contract_signatures>` section in every platform output.
- **10 new AI platform integrations**, all opt-in via the existing file-presence model:

  | Platform | File / directory | Format |
  |---|---|---|
  | Windsurf IDE (traditional) | `.windsurfrules` | Markdown |
  | Windsurf IDE (granular per-class rules) | `.windsurf/rules/*.md` | YAML front-matter + Markdown |
  | Zed Editor | `.rules` | Markdown |
  | Sourcegraph Cody | `.cody/config.json`, `.codyignore` | JSON / glob |
  | Supermaven | `.supermavenignore` | glob |
  | Continue (granular) | `.continue/rules/*.md` | YAML front-matter + Markdown |
  | Tabnine (granular) | `.tabnine/guidelines/*.md` | Markdown |
  | Amazon Q (granular) | `.amazonq/rules/*.md` | Markdown |
  | Universal AI standard (granular) | `.ai/rules/*.md` | Markdown |
  | Trae IDE (granular) | `.trae/rules/*.md` | YAML front-matter + Markdown |

  As before: VibeTags **never creates these files** — `touch <file>` or `mkdir -p <dir>` to opt in, delete to opt out. New platforms add **zero overhead** to projects that don't enable them (the per-element platform appends from 0.5.6 are still gated on `activeServices`).

### Changed

- Bumped the `vibetags-usage` skill to **v1.2.0** — adds `@AIContract` to the trigger phrases, includes all new platform `touch` / `mkdir` commands in Quick Setup, expands the Annotation Combinations table (`@AIContract` + `@AIPerformance`, `@AIContract` + `@AIContext`), adds two new entries to the Diagnosing Issues table for the `@AIContract` warnings, and rewrites the Granular Rules section as an 8-platform table.
- The CI verify step (`Verify Generated AI Config Files` in `build.yml`) and `example/reset-ai-files.sh` now cover every shipping platform, including the 10 new ones added this release.

### Performance

Same machine (i7-1260P), JDK Temurin 26, cap `stress.max.classes=1000`. **`OutputSize(B)` is byte-identical between 0.5.4, 0.5.5, 0.5.6, and 0.7.0** at every N — the work product is unchanged; only the cost has changed.

#### Stress sweep — `Overhead(ms)` (processor − baseline)

| N | 0.5.4 | 0.5.5 | 0.5.6 | **0.7.0** | Δ vs 0.5.6 |
|---:|---:|---:|---:|---:|---:|
| 10 | 730 | 750 | 432 | **425** | −1.6% |
| 100 | -38 | -184 | 183 | **228** | +25% |
| 500 | 1062 | 1859 | 283 | **16** | **−94%** |
| 1000 | 933 | 1209 | 211 | **13** | **−94%** |

![Annotation-volume overhead vs. N — 0.5.4 / 0.5.5 / 0.5.6 / 0.7.0](changelog-assets/0.7.0/overhead-vs-n.png)

The 0.7.0 line is essentially flat from N=500 upwards — the per-compile setup cost dominates the per-element processing cost, which is what you want from a processor that scales linearly with project size. The N=10 / N=100 numbers are within process-launch-jitter noise, as documented in the load-tests README caveats.

#### JMH hot-path (`avgt`, µs/op, lower is better)

| Benchmark | 0.5.4 | 0.5.5 | 0.5.6 | **0.7.0** |
|---|---:|---:|---:|---:|
| `buildServiceFileMap` | 8.19 ± 0.13 | 4.80 ± 0.63 | 8.97 ± 0.96 | **6.69 ± 1.48** |
| `resolveActiveServices_allPresent` | 554.55 ± 57.17 | 537.99 ± 150.02 | 599.04 ± 105.97 | **499.62 ± 155.86** |
| `resolveActiveServices_nonePresent` | 497.27 ± 86.94 | 633.11 ± 350.46 | 583.44 ± 100.16 | **450.25 ± 106.48** |
| `writeFileIfChanged_noChange` | 355.57 ± 296.12 | 437.66 ± 252.73 | 1934.54 ± 532.62 | **208.07 ± 8.92** |
| `writeFileIfChanged_smallWrite` | 1916.92 ± 183.36 | 9456.07 ± 5186.26 | 4109.43 ± 411.87 | **748.71 ± 50.07** |
| `writeFileIfChanged_largeWrite` | 3058.88 ± 293.93 | 5628.32 ± 4314.78 | 5253.74 ± 866.68 | **1486.33 ± 1277.36** |

![JMH hot-path benchmarks by release (log y)](changelog-assets/0.7.0/hotpath-by-release.png)

![JMH `writeFileIfChanged` variants (linear scale)](changelog-assets/0.7.0/writeFileIfChanged-detail.png)

The dramatic drops on `writeFileIfChanged_*` and `_noChange` reflect the cumulative effect of the I/O-path simplifications shipped in 0.5.6 (atomic-move, fewer `readString` calls, single `indexOf`) plus the structural split shipped in 0.6.0 (extracting `GuardrailFileWriter` and friends out of the 1337-line monolith) — both finally measured end-to-end here. **No targeted perf work was done in 0.7.0 itself**; the gains are the previous two releases' optimisations being captured in a single comparable baseline.

`buildServiceFileMap` shows a small regression from 0.5.5 (+1.9 µs) — expected, since the service map now contains 10 more entries to resolve. Still well within the JMH error bars.

#### Memory

![MemoryVolumeStressTest — allocation overhead vs. N](changelog-assets/0.7.0/memory-overhead-vs-n.png)

Allocation overhead curves are indistinguishable across all four releases (~3% spread at N=1000). The new platforms add no measurable allocation cost — they're paid only when their opt-in file/directory exists, and the test project only opts into the same platforms as earlier baselines.

### Why this isn't a breaking change

- Annotation jar (`vibetags-annotations`) is API-additive — adding `@AIContract` cannot break consumers of `@AILocked`/`@AIContext`/etc.
- Processor jar (`vibetags-processor`) recognises 10 more file paths; if those files don't exist, behaviour is identical to 0.6.0.
- BOM (`vibetags-bom`) bump-only — same two managed coordinates, same scopes.
- Generated content for unchanged annotations is byte-identical to 0.6.0 output.

### Migration

No migration steps. Bump the BOM coordinate (or the three explicit coordinates) to `0.7.0`:

```xml
<dependency>
    <groupId>se.deversity.vibetags</groupId>
    <artifactId>vibetags-bom</artifactId>
    <version>0.7.0</version>
    <type>pom</type>
    <scope>import</scope>
</dependency>
```

To enable any of the new platforms, create the placeholder file/directory in your project root (see `example/` for a working setup):

```bash
touch .windsurfrules .rules .supermavenignore
mkdir -p .windsurf/rules .continue/rules .tabnine/guidelines .amazonq/rules .ai/rules .cody && touch .cody/config.json .codyignore
```

## [0.6.0] - 2026-05-03

This release splits VibeTags into two artifacts and introduces a BOM that manages them together. Existing 0.5.x consumers continue to work unchanged; new projects should adopt the split pattern below.

### Added
- **`vibetags-annotations`** — the 8 `@interface` classes (`@AILocked`, `@AIContext`, `@AIDraft`, `@AIAudit`, `@AIIgnore`, `@AIPrivacy`, `@AICore`, `@AIPerformance`) extracted into their own zero-dependency artifact. Goes on the consumer's compile classpath — keeps `slf4j` / `logback` (the processor's internal logging deps) off `compileClasspath` where they don't belong.
- **`vibetags-bom`** — pom-only artifact (`se.deversity.vibetags:vibetags-bom:0.6.0`) that manages both `vibetags-annotations` and `vibetags-processor`. Bump the BOM, both versions roll in lockstep.

### Changed
- **`vibetags-processor`** is now the processor jar only — it depends on `vibetags-annotations` so existing single-coordinate setups (`<dependency>vibetags-processor</dependency>`) still resolve the annotations transitively.
- The bundled `example/` project now uses the recommended split layout: `vibetags-annotations` on compile, `vibetags-processor` only via `<annotationProcessorPaths>` (Maven) / `annotationProcessor` configuration (Gradle), both versions sourced from the BOM.
- CI now installs `vibetags-annotations` → `vibetags-processor` → `vibetags-bom` in order across `build-maven`, `build-gradle`, and the CodeQL job. The publish workflow deploys all three artifacts to Maven Central in the same release run.

### Why this is *somewhat* breaking
The processor jar's API surface (annotation classes, processor SPI registration) is byte-compatible with 0.5.x — anything that worked before still works. The soft breaks:
- Anyone unzipping `vibetags-processor.jar` to find an annotation `.class` file will no longer find it there; the annotations now live in `vibetags-annotations.jar`. Standard Maven/Gradle resolution handles this transparently via the transitive dependency.
- The bundled `example/` project no longer keeps annotations on the processor coordinate. If you cloned `example/` as a starter, switch to: `vibetags-annotations` as a regular dependency + `vibetags-processor` on the AP path. The pin-the-old-coordinate path still works for one or two more releases as a transitional convenience.

### Migration

**Maven (recommended layout):**

```xml
<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>se.deversity.vibetags</groupId>
            <artifactId>vibetags-bom</artifactId>
            <version>0.6.0</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>

<dependencies>
    <dependency>
        <groupId>se.deversity.vibetags</groupId>
        <artifactId>vibetags-annotations</artifactId>
    </dependency>
</dependencies>

<build>
    <plugins>
        <plugin>
            <groupId>org.apache.maven.plugins</groupId>
            <artifactId>maven-compiler-plugin</artifactId>
            <configuration>
                <annotationProcessorPaths>
                    <path>
                        <groupId>se.deversity.vibetags</groupId>
                        <artifactId>vibetags-processor</artifactId>
                        <version>0.6.0</version>
                    </path>
                </annotationProcessorPaths>
            </configuration>
        </plugin>
    </plugins>
</build>
```

> `maven-compiler-plugin`'s `<annotationProcessorPaths>` does not honour `<dependencyManagement>` ([MCOMPILER-391](https://issues.apache.org/jira/browse/MCOMPILER-391)). Reuse the BOM version property there. See `example/pom.xml`.

**Gradle (recommended layout):**

```groovy
dependencies {
    implementation platform('se.deversity.vibetags:vibetags-bom:0.6.0')
    annotationProcessor platform('se.deversity.vibetags:vibetags-bom:0.6.0')

    compileOnly 'se.deversity.vibetags:vibetags-annotations'
    annotationProcessor 'se.deversity.vibetags:vibetags-processor'
}
```

## [0.5.6] - 2026-05-03

### Performance
- **`writeFileIfChanged` no longer keeps a `.bak` copy**: Replaced the per-write `Files.copy(file, file.bak)` with a write-tmp + atomic-move pattern. Same crash safety, half the I/O, no leftover `.bak` files cluttering project roots.
- **Cheap size pre-check before `Files.readString`**: For non-marker overwrite files (`.cursorrules`, `.aiexclude`, ignore files, etc.), if the on-disk size differs from the new content's UTF-8 byte length by more than a 64-byte tolerance, the full file read is skipped — we already know the contents differ.
- **Collapsed `Files.exists` + `Files.readString`**: Replaced the `exists ? readString : ""` pattern with a single try/catch on `NoSuchFileException`. Halves the stat syscalls on the hot path.
- **Dropped redundant `Files.exists(parent)`**: `Files.createDirectories` is documented as a no-op for existing directories; the surrounding existence check was a wasted syscall.
- **Single `indexOf` instead of `contains` + `indexOf`**: Marker scans in `writeFileIfChanged` and `cleanupGranularDirectory` previously walked the haystack twice. Cache the `indexOf` result and check `>= 0`.
- **Per-element platform appends gated on `activeServices`**: `generateFiles` previously appended to all ~12 platform builders (Cursor, Claude, Codex, Copilot, Qwen, Gemini, Aider, Roo, Trae, llms.txt, llms-full.txt) for every annotated element regardless of which opt-in files were present. Single-platform projects (the common case) now build only the platform whose file actually exists.

Headline result on the load-test sweep (same machine, same JDK, same N=1000 cap):

| N | 0.5.5 overhead (ms) | 0.5.6 overhead (ms) | Δ |
|---:|---:|---:|---:|
| 10 | 750 | 432 | −42% |
| 500 | 1859 | 283 | **−85%** |
| 1000 | 1209 | 211 | **−83%** |

Output sizes are byte-identical at every N, so the work product is preserved.

![Annotation-volume overhead vs. N — 0.5.4 / 0.5.5 / 0.5.6](changelog-assets/0.5.6/overhead-vs-n.png)

The drop from 0.5.5 to 0.5.6 is the optimisations listed above; the 0.5.4 / 0.5.5 lines almost overlap (no source change between them — see `load-tests/results/0.5.6/env.txt`).

![JMH `writeFileIfChanged` variants (linear scale)](changelog-assets/0.5.6/writeFileIfChanged-detail.png)

The `writeFileIfChanged_smallWrite` and `writeFileIfChanged_largeWrite` columns show where the I/O reduction lands at the per-call level. `writeFileIfChanged_noChange` is unaffected — it's already the cheapest path.

### Fixed
- Synced the internal `AIGuardrailProcessor.VERSION` constant (had been stale at `0.5.4` across 0.5.5).

## [0.5.5] - 2026-05-02

### Security
- Bumped `step-security/harden-runner` from 2.18.0 to 2.19.0

## [0.5.4] - 2026-04-19

### Fixed
- **Qualified field/method paths in all generated output**: `element.toString()` for `FIELD` and `METHOD` elements returned only the simple name (e.g. `username`, `validateToken(java.lang.String)`), making PII guardrails, locked-method entries, and draft tasks ambiguous across the entire codebase. A new `elementPath()` helper now prepends the enclosing type's FQN (e.g. `com.example.database.DatabaseConnector.username`). Falls back to `element.toString()` when no enclosing element is present (test mocks, package elements).
- **Duplicate draft/task entries eliminated**: Methods annotated with `@AIDraft` on both an interface and its implementation (e.g. `executePayment(double)` on `PaymentStrategy` and `CreditCardStrategy`) previously produced identical lines in the generated files. With full class qualification each entry is now distinct.
- **Granular rule files recreated on every build**: `cleanupGranularDirectory` ran before writing the new granular files. Files containing only VibeTags markers had empty before/after content and were treated as deletable boilerplate, then immediately re-created by `writeFileIfChanged`. Cleanup now runs after writing, and only removes files whose owning class is no longer annotated.
- **Spurious `System.out.println` output**: Processor emitted raw stdout lines during every compilation round. All diagnostic output is now routed through `Messager` (for compiler output) and `VibeTagsLogger` (for the file log).

### Changed
- `llms.txt` link text for FIELD/METHOD elements now uses the compact `EnclosingClass.member` format instead of the bare simple name, matching the fully-qualified path used as the link target.

## [0.5.3] - 2026-04-17

### Fixed
- **Granular directory path resolution**: Removed spurious trailing slash from `.cursor/rules/`, `.roo/rules/`, and `.trae/rules/` paths in `buildServiceFileMap`, which prevented directory opt-in detection on some file systems.

### Changed
- `cleanupGranularDirectory` is now package-private to allow direct unit testing without going through a full compilation round.

### Tests
- Added `testPackageKind_GranularRules`: verifies that a `PACKAGE`-kind element annotated with `@AILocked` produces a correctly-scoped `.mdc` file (glob `**/pkg/**/*.java`) in the Cursor granular rules directory.
- Added `testCleanupGranularDirectory_NonExistent` and `testCleanupGranularDirectory_IOException`: cover the early-return guard and file-as-directory edge case in `cleanupGranularDirectory`.
- Added `testWriteFileIfChanged_IOException`: exercises the read-only file path through `writeFileIfChanged`.
- Added `testMessager_MiscellaneousOverloads`: covers the three extra `printMessage` overloads on the inner `Messager` proxy.
- Added `testOptions_ComplexPaths`: verifies `init()` accepts a custom root path, project name, and log path without crashing.
- Added `forRootInvalidLevel_fallbacksToInfo` and `forRootPathIsDirectory_triggersCatchAndReturnsStandardLogger` to `VibeTagsLoggerUnitTest` for logger error-handling branches.
- Added `@AfterEach VibeTagsLogger.shutdown()` teardown to prevent logger state leaking between tests.

## [0.5.2] - 2026-04-16

### Fixed
- **Aider `CONVENTIONS.md` generation**: Resolved an issue where the file could end up empty after a reset-and-compile cycle, and stabilized the processor's handling of the Aider conventions output.
- **Gradle release coordinates**: `vibetags/build.gradle` was still publishing `0.5.1`, which prevented Gradle consumers (including the example project in CI) from resolving `0.5.2`.
- **Version drift**: Aligned `load-tests/pom.xml` (`processor.version`) and `README.md` install snippets to `0.5.2`.

## [0.5.1] - 2026-04-15

### Added
- **Granular AI Rules**: Support for Cursor (`.cursor/rules/*.mdc`), Roo Code (`.roo/rules/*.md`), and Trae (`.trae/rules/*.md`).
- **Aider Integration**: Support for project-wide `CONVENTIONS.md` and `.aiderignore` exclusion patterns.
- **Automatic Scoping**: Granular rules now include auto-generated `globs` (e.g., `**/MyClass.java`) to ensure AI tools only apply rules where relevant.
- **Orphaned File Cleanup**: Processor now automatically deletes generated VibeTags files in granular directories if the source annotations are removed.
- **YAML Front-Matter Safety**: VibeTags markers now correctly place themselves *after* YAML metadata in `.mdc` and `.md` rule files to preserve IDE compatibility.

### Fixed
- **Windows File System Compatibility**: Sanitized rule filenames by replacing invalid characters (`<`, `>`) with hyphens to prevent `InvalidPathException`.
- **JDK 25 / Gradle Stability**: Fixed `NullPointerException` and assertion failures in unit tests triggered by specific JDK/build environments.
- **Unicode Preservation**: Ensured UTF-8 encoding is strictly followed for all generated AI configuration files.
- **Marker Duplicate Prevention**: Resolved logic errors that could cause VibeTags marker sections to be duplicated on repeated compiles.

### Changed
- Refactored `AIGuardrailProcessor` into a cleaner, round-aware stateful architecture.
- Optimized file build map resolution for faster compile-time performance.

## [0.5.0] - 2026-04-07

### Added
- Initial public test release of VibeTags annotation processor
- Six annotations: `@AILocked`, `@AIContext`, `@AIDraft`, `@AIAudit`, `@AIIgnore`, `@AIPrivacy`
- Automatic generation of AI platform configuration files at compile time
- Support for Cursor, Claude, Qwen, Gemini, Codex CLI, GitHub Copilot, and Windsurf Cascade
- `llms.txt` / `llms-full.txt` output following the [llms.txt standard](https://llmstxt.org/)
- Strict opt-in model: only populates files that already exist on disk
- Compile-time validation warnings for contradictory or empty annotations
- Configurable file-based logging (`vibetags.log`)
- Maven and Gradle build support
- Multi-JDK CI (17, 21, 25, 26)
- JaCoCo code coverage with Codecov integration
- Load test harness with annotation-volume stress tests and concurrent-build safety tests
- OpenSSF Scorecard, CodeQL scanning, and dependency review workflows

### Notes
- This is a **test release** (v0.5.0) intended for validation before the 1.0.0 GA.
- API and generated file formats may change before 1.0.0.
- Publishes to both GitHub Packages and Maven Central (Sonatype OSSRH).

[Unreleased]: https://github.com/PIsberg/vibetags/compare/v1.5.0...HEAD
[1.5.0]: https://github.com/PIsberg/vibetags/compare/v1.4.3...v1.5.0
[1.4.3]: https://github.com/PIsberg/vibetags/compare/v1.4.2...v1.4.3
[1.4.2]: https://github.com/PIsberg/vibetags/compare/v1.4.1...v1.4.2
[1.4.1]: https://github.com/PIsberg/vibetags/compare/v1.4.0...v1.4.1
[1.4.0]: https://github.com/PIsberg/vibetags/compare/v1.3.8...v1.4.0
[1.3.8]: https://github.com/PIsberg/vibetags/compare/v1.3.7...v1.3.8
[1.3.7]: https://github.com/PIsberg/vibetags/compare/v1.3.6...v1.3.7
[1.3.6]: https://github.com/PIsberg/vibetags/compare/v1.3.5...v1.3.6
[1.3.5]: https://github.com/PIsberg/vibetags/compare/v1.3.4...v1.3.5
[1.3.4]: https://github.com/PIsberg/vibetags/compare/v1.3.3...v1.3.4
[1.3.3]: https://github.com/PIsberg/vibetags/compare/v1.3.2...v1.3.3
[1.3.2]: https://github.com/PIsberg/vibetags/compare/v1.3.1...v1.3.2
[1.3.1]: https://github.com/PIsberg/vibetags/compare/v1.3.0...v1.3.1
[1.3.0]: https://github.com/PIsberg/vibetags/compare/v1.2.7...v1.3.0
[1.2.7]: https://github.com/PIsberg/vibetags/compare/v1.2.6...v1.2.7
[1.2.6]: https://github.com/PIsberg/vibetags/compare/v1.2.5...v1.2.6
[1.2.5]: https://github.com/PIsberg/vibetags/compare/v1.2.4...v1.2.5
[1.2.4]: https://github.com/PIsberg/vibetags/compare/v1.2.3...v1.2.4
[1.2.3]: https://github.com/PIsberg/vibetags/compare/v1.2.2...v1.2.3
[1.2.2]: https://github.com/PIsberg/vibetags/compare/v1.2.1...v1.2.2
[1.2.1]: https://github.com/PIsberg/vibetags/compare/v1.2.0...v1.2.1
[1.2.0]: https://github.com/PIsberg/vibetags/compare/v1.1.1...v1.2.0
[1.1.1]: https://github.com/PIsberg/vibetags/compare/v1.1.0...v1.1.1
[1.1.0]: https://github.com/PIsberg/vibetags/compare/v1.0.3...v1.1.0
[1.0.3]: https://github.com/PIsberg/vibetags/compare/v1.0.2...v1.0.3
[1.0.2]: https://github.com/PIsberg/vibetags/compare/v1.0.1...v1.0.2
[1.0.1]: https://github.com/PIsberg/vibetags/compare/v1.0.0...v1.0.1
[1.0.0]: https://github.com/PIsberg/vibetags/compare/v1.0.0-RC10...v1.0.0
[1.0.0-RC10]: https://github.com/PIsberg/vibetags/compare/v1.0.0-RC9...v1.0.0-RC10
[1.0.0-RC9]: https://github.com/PIsberg/vibetags/compare/v1.0.0-RC8...v1.0.0-RC9
[1.0.0-RC8]: https://github.com/PIsberg/vibetags/compare/v1.0.0-RC7...v1.0.0-RC8
[1.0.0-RC7]: https://github.com/PIsberg/vibetags/compare/v1.0.0-RC6...v1.0.0-RC7
[1.0.0-RC6]: https://github.com/PIsberg/vibetags/compare/v1.0.0-RC5...v1.0.0-RC6
[1.0.0-RC5]: https://github.com/PIsberg/vibetags/compare/v1.0.0-RC4...v1.0.0-RC5
[1.0.0-RC4]: https://github.com/PIsberg/vibetags/compare/v1.0.0-RC3...v1.0.0-RC4
[1.0.0-RC3]: https://github.com/PIsberg/vibetags/compare/v1.0.0-RC2...v1.0.0-RC3
[1.0.0-RC2]: https://github.com/PIsberg/vibetags/compare/v1.0.0-RC1...v1.0.0-RC2
[1.0.0-RC1]: https://github.com/PIsberg/vibetags/compare/v0.9.9...v1.0.0-RC1
[0.9.9]: https://github.com/PIsberg/vibetags/compare/v0.9.8...v0.9.9
[0.9.8]: https://github.com/PIsberg/vibetags/compare/v0.9.7...v0.9.8
[0.9.7]: https://github.com/PIsberg/vibetags/compare/v0.9.5...v0.9.7
[0.9.5]: https://github.com/PIsberg/vibetags/compare/v0.8.0...v0.9.5
[0.8.0]: https://github.com/PIsberg/vibetags/compare/v0.7.1...v0.8.0
[0.7.1]: https://github.com/PIsberg/vibetags/compare/v0.7.0...v0.7.1
[0.7.0]: https://github.com/PIsberg/vibetags/compare/v0.6.0...v0.7.0
[0.6.0]: https://github.com/PIsberg/vibetags/compare/v0.5.6...v0.6.0
[0.5.6]: https://github.com/PIsberg/vibetags/compare/v0.5.5...v0.5.6
[0.5.5]: https://github.com/PIsberg/vibetags/compare/v0.5.4...v0.5.5
[0.5.4]: https://github.com/PIsberg/vibetags/compare/v0.5.3...v0.5.4
[0.5.3]: https://github.com/PIsberg/vibetags/compare/v0.5.2...v0.5.3
[0.5.2]: https://github.com/PIsberg/vibetags/compare/v0.5.1...v0.5.2
[0.5.1]: https://github.com/PIsberg/vibetags/compare/v0.5.0...v0.5.1
[0.5.0]: https://github.com/PIsberg/vibetags/releases/tag/v0.5.0
