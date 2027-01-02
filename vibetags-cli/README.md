# vibetags-cli

The companion command-line tool for the VibeTags annotation processor. It does two jobs the
processor deliberately does not:

- **`vibetags init`** creates the opt-in files that tell the processor which AI tools you use.
  The processor only ever fills in files that already exist; it never creates one. `init` is the
  documented way to say "yes, I want `CLAUDE.md` and `.cursorrules`".
- **`vibetags doctor`** checks a project's VibeTags setup without compiling it: build wiring,
  active platforms, marker integrity, and the guardrails that Groovy and Kotlin builds lose
  without a warning. With `--context` it also measures what the generated files cost an agent's
  context window.

The platform keys, file paths and marker strings come from `vibetags-processor` at runtime, so
the CLI cannot disagree with what the processor actually does.

## Contents

- [Running it](#running-it)
- [Commands at a glance](#commands-at-a-glance)
- [`init`: opt a project in](#init-opt-a-project-in)
- [`doctor`: check a project](#doctor-check-a-project)
- [`doctor --context`: measure the context cost](#doctor---context-measure-the-context-cost)
- [`doctor --classpath`: Kotlin value classes from dependencies](#doctor---classpath-kotlin-value-classes-from-dependencies)
- [Exit codes and CI](#exit-codes-and-ci)
- [Recipes](#recipes)
- [Limits](#limits)
- [Building and testing this module](#building-and-testing-this-module)

## Running it

The CLI is published to Maven Central as `se.deversity.vibetags:vibetags-cli`, with the same
version as the processor. Run it through [jbang](https://www.jbang.dev), which resolves the
coordinate and its dependencies, so there is nothing to install:

```bash
jbang se.deversity.vibetags:vibetags-cli:<version> --help
```

`java -jar vibetags-cli-<version>.jar` does **not** work. The jar declares a `Main-Class` but
carries no dependencies and no `Class-Path`, so it fails with `NoClassDefFoundError` on the
processor classes. Any launcher that resolves the Maven coordinate works; jbang is the one the
docs use.

To type `vibetags` instead of the full coordinate, define a shell function:

```bash
vibetags() { jbang se.deversity.vibetags:vibetags-cli:<version> "$@"; }
```

The examples below assume it.

## Commands at a glance

| Command | What it does |
|---|---|
| `vibetags init --list` | List every opt-in platform key, the file it maps to, and which are active. |
| `vibetags init --platforms <key,...>` | Create the opt-in files for those keys, empty, for the next compile to fill. |
| `vibetags doctor` | Report the project's VibeTags health. Exit 1 if anything needs action. |
| `vibetags doctor --context` | Also weigh the active guardrail files: bytes, generated share, per-section sizes. |
| `vibetags doctor --classpath <entries>` | Also read Kotlin value classes from jars and class directories. |
| `vibetags --version` | Print the CLI version. |
| `vibetags --help` | Print usage. |

`--dir <path>` works with every command and points it at another project root. The default is
the current directory.

## `init`: opt a project in

VibeTags runs on a strict opt-in model: **file presence is the opt-in**. If `CLAUDE.md` exists,
the processor writes Claude guardrails into it; if it does not, nothing is written for Claude.
`init` creates those files for you.

### See what you can opt into

```console
$ vibetags init --list
Opt-in platform keys (file presence = opt-in):
  agents_skill -> .agents/skills/vibetags-guardrails/SKILL.md
  aiassistant_granular -> .aiassistant/rules
  aider_conf -> .aider.conf.yml
  ...
  claude -> CLAUDE.md  [active]
  claude_granular -> .claude/rules
  ...
  continue_granular -> .continue/rules  [deprecated, use .cursor/rules/]
  ...
  cursor -> .cursorrules
  cursor_granular -> .cursor/rules
  ...
  llms_full -> llms-full.txt  [deprecated, use llms.txt]
  ...
  windsurf -> .windsurfrules
  windsurf_granular -> .windsurf/rules
  zed -> .rules
```

The list is sorted by key. `[active]` marks a platform whose opt-in file already exists in this
project. `[deprecated, use ...]` marks an output VibeTags stops writing in the next major version,
with its replacement; `init --platforms` still creates one you name, and warns
([docs/PLATFORMS.md](../docs/PLATFORMS.md#deprecated-outputs)).

### Activate platforms

```console
$ vibetags init --platforms claude,cursor,claude_granular
created:        claude (CLAUDE.md)
created:        cursor (.cursorrules)
created:        claude_granular (.claude/rules)

Now compile (mvn compile / gradle build) and the processor fills them in.
Processor not wired into the build yet? `vibetags doctor` will tell you.
```

Then compile, and the processor fills each file in. What `init` guarantees:

- **It never overwrites anything.** A file that already exists is reported as
  `already active: ...` and left untouched, hand-written content included. Running `init` twice is
  safe.
- **`*_granular` keys create a directory**, everything else creates an empty file (with parent
  directories as needed).
- **The key list is forgiving about its separators.** Spaces around keys, empty entries
  (`claude,,cursor`) and a key named twice are all ignored. A list with no key in it is the same
  usage error as no `--platforms` at all.
- **Unknown keys fail the whole command before anything is created:**

  ```console
  $ vibetags init --platforms claude,bogus
  error: unknown platform key(s): bogus
  valid keys come from `vibetags init --list`
  ```

- **A misspelt flag is an error, not ignored:**

  ```console
  $ vibetags init --platfroms claude
  error: init does not understand: --platfroms claude
  ```

- **It refuses a path that exists as the wrong kind.** `cline_granular` writes `.clinerules` as a
  directory, so asking for it when a `.clinerules` file is there, left over from the single-file
  service 1.4 removed, is refused rather than replacing the file.
- **It refuses to write outside the project root**, for example through a symlinked `.github`.
- **A key removed in 1.4 is rejected as unknown** (#645, #720), like any other key it does not know.

## `doctor`: check a project

`doctor` reads files; it never compiles, writes or changes anything.

### A healthy project

```console
$ vibetags doctor
vibetags doctor — /home/me/shop
build tool:      build.gradle.kts
processor wired: yes
annotations dep: yes
active platforms (1):
  claude -> CLAUDE.md
markers:         all intact

result: healthy
```

Exit code 0.

### A project that needs work

```console
$ vibetags doctor
vibetags doctor — /home/me/shop
build tool:      pom.xml
processor wired: NO — not found in pom.xml
annotations dep: yes
active platforms: none
markers:         all intact

result: 2 finding(s) need action:
  - neither vibetags-processor nor vibetags-ksp is in pom.xml — nothing regenerates the guardrail files (see the README install snippet)
  - no opt-in files present — run `vibetags init --platforms <key,...>` (file presence is the opt-in; the processor never creates files itself)
```

Exit code 1. Every finding says what to do about it.

### What it checks

| Check | Finding when |
|---|---|
| Build file | No `pom.xml`, `build.gradle` or `build.gradle.kts` in the project root, and no Gradle settings file either: a multi-project whose root holds only `settings.gradle[.kts]` is read through it. |
| Processor wiring | Neither `vibetags-processor` nor `vibetags-ksp` is declared in the build file, so nothing regenerates the guardrail files. A dependency in a comment, or only in `<dependencyManagement>`, declares nothing; the same goes for the next check. |
| Annotations dependency | `vibetags-annotations` is not declared in the build file and does not arrive through the processor, so `@AI*` annotations will not compile. The processor's pom brings the annotations along, so a `vibetags-processor` Maven `<dependency>` (not `test` or `runtime` scope) or Gradle `compileOnly`/`implementation`/`api` dependency counts, and doctor prints `annotations dep: yes (through the vibetags-processor dependency)`. A processor only on `annotationProcessorPaths` or Gradle's `annotationProcessor` does not. |
| Reactor modules | The root build file lists modules (Maven `<modules>`, profile-scoped and nested ones included; Gradle `include(...)` in the settings file), and a module whose sources import `se.deversity.vibetags.annotations` lacks the processor or the annotations, in its own build file or inherited from the root. Each such module is named. A Gradle root project with sources of its own is checked too. A module that imports no annotation needs neither, and a processor that is only in `<dependencyManagement>` wires nothing. A listed module without a directory is a note, not a finding; one whose name is not a valid path is a finding. Doctor prints `reactor: N module(s) listed` and `modules: K use the annotations, all wired` in place of the two single-file lines (#929). |
| Active platforms | No opt-in file exists at all. |
| Withheld YAML | `.coderabbit.yaml` sets `version: 3` and still has a VibeTags block from an earlier build, which makes CodeRabbit ignore the whole file. Without the block it is a note: VibeTags does not write there ([why](../docs/PLATFORMS.md#a-yaml-file-the-generated-block-would-break)). With `.coderabbit/instructions/vibetags.md` in the project there is no note either, because CodeRabbit gets the guardrails from that file. A `.gitlab/duo/mr-review-instructions.yaml` with its own `instructions:` list gets the same note. |
| Markers | An active file has a `VIBETAGS-START` line with no `VIBETAGS-END` line after it, or an end line with no start. Markers are read the way the writer reads them: only a marker on a line of its own counts, a pair inside a fenced code example does not, and a marker quoted inside a sentence is ignored. On the next build the writer either repairs a start with no end by replacing everything after it, or, when no generated block follows the start, leaves the file untouched with a warning. Either way, text after the start is at risk. |
| Readability | A file doctor needs cannot be read (permissions, not UTF-8), or a directory under `--dir` or on `--classpath` cannot be listed. "Could not check" is always reported, never passed as "fine", and everything else is still checked. |
| Groovy fields | A `.groovy` source puts a guardrail on a field. groovyc's Java stubs carry no fields, so the processor never sees it. |
| Kotlin value classes | A `.kt` declaration whose JVM name a value class mangles carries a guardrail. kapt leaves it out of its stubs, so the guardrail is dropped. |

It also prints a note when `AGENTS.md` exists but is not managed: VibeTags treats `AGENTS.md` as a
hand-written pointer when other AI config files are present, unless you paste a
`VIBETAGS-START`/`VIBETAGS-END` pair into it.

### Broken markers

```console
$ vibetags doctor
...
markers:         1 file(s) unbalanced or unreadable

result: 1 finding(s) need action:
  - unbalanced VIBETAGS markers in CLAUDE.md — restore the missing marker (or delete both and recompile) before the next build, or hand-authored content around the block is at risk
```

### Guardrails a Groovy build drops

```groovy
class User {
    @AIPrivacy
    String email
}
```

```console
$ vibetags doctor
...
groovy sources:  1 file(s); 1 field-level guardrail(s) will be dropped by groovyc

result: 1 finding(s) need action:
  - src/main/groovy/User.groovy:3 @AIPrivacy on field 'email' — groovyc's Java stubs carry no fields, so this guardrail is dropped before any processor sees it. Move it to the class or an accessor, or see USAGE.md's Groovy section
```

The build itself cannot warn about this, because the annotation never reaches the processor.
This check is the only place it shows up.

### Guardrails a Kotlin build drops

```kotlin
@JvmInline
value class Cents(val value: Long)

class Ledger {
    @AILocked(reason = "partner settlement contract")
    fun settle(amount: Cents) {}
}
```

```console
$ vibetags doctor
...
kotlin sources:  1 file(s), 1 value class(es) declared; 1 declaration(s) whose guardrails kapt will drop
note: the Kotlin value-class check is a heuristic source scan. ...

result: 1 finding(s) need action:
  - src/main/kotlin/Money.kt:8 @AILocked on fun settle: its signature uses value class Cents, so its JVM name is mangled and kapt leaves it out of the Java stubs; the guardrail is dropped before any processor sees it. Add @JvmName("settle") to the function to keep it, or see docs/JVM-LANGUAGES.md, Kotlin
```

If a build file under `--dir` passes `-Xjvm-expose-boxed`, doctor reports only the shapes that
option does not rescue, and says so in a `kotlin option:` line.

## `doctor --context`: measure the context cost

Every file an agent loads at session start spends context before the agent reads any code.
`--context` adds a report of what the active guardrail files weigh:

```console
$ vibetags doctor --context
...
context weight (bytes are exact UTF-8; ~tokens is bytes / 4, an estimate, not a tokenizer):
  .cursorrules                                         0 B  ~      0 tokens  generated n/a (no markers)
  CLAUDE.md                                          197 B  ~     49 tokens  generated 138 B (70%)
  total (2 files)                                    197 B  ~     49 tokens  generated 138 B
  generated sections in CLAUDE.md, largest first:
           94 B     1 entry    <locked_files>
           44 B     0 entries  (header, wrapper, text outside sections)
  scoped rule directories (a tool loads a file here when a matching source is opened):
    .claude/rules/                                     0 B  0 files
```

- Bytes are exact. Tokens are bytes / 4, a rough estimate, not a tokenizer.
- "generated" is the share inside the `VIBETAGS` block the writer manages, the part VibeTags
  controls. The block is found the way the writer finds it, so a marker quoted in a sentence or
  an example pair in a code fence counts as hand-written text.
- Sections are listed largest first, with entry counts. A section marked `(appears N times)` was
  rendered more than once in one file, the signature of a block rendered once per source set.
- Scoped rule directories (`.claude/rules/`, `.cursor/rules/`, ...) are listed apart: tools load
  those files when a matching source is opened, not every session.
- Ignore files (`.aiexclude`, `*ignore`) are left out. They steer what a tool reads; they are not
  instructions to it.

The report is information, never a finding: it does not change the exit code. Run it before and
after a change to see what the change cost or saved.

## `doctor --classpath`: Kotlin value classes from dependencies

The Kotlin check sees value classes declared under `--dir`, plus `UByte`, `UShort`, `UInt`,
`ULong` and `kotlin.time.Duration`. A value class from another module or a library is invisible
to it unless you pass the compile classpath:

```bash
# Maven: write the compile classpath to a file, then pass it
mvn -q dependency:build-classpath -Dmdep.outputFile=cp.txt
vibetags doctor --classpath "$(cat cp.txt)"
```

Entries are separated like `java -cp`: `:` on Linux and macOS, `;` on Windows. Jars and class
directories both work. Doctor then adds a line saying how much it read, in the form
`kotlin classpath: <n> entries, <n> class file(s) read, <n> value class(es) found`.

For Gradle, [docs/JVM-LANGUAGES.md](../docs/JVM-LANGUAGES.md#functions-with-a-value-class-in-their-signature-and-what-vibetags-doctor-finds)
has a task that prints the classpath, and lists what the scan still misses.

## Exit codes and CI

| Code | Meaning |
|---|---|
| `0` | Success. For `doctor`: healthy. |
| `1` | `doctor` found something that needs action; `init` refused at least one key; or a file could not be written. |
| `2` | Usage error: unknown command, unknown flag or key, stray argument, missing value, or a `--dir` that is not a directory. Running `vibetags` with no arguments prints usage and exits 2; `--help` or `-h`, before or after the command (`vibetags doctor --help`), prints it and exits 0. |

That makes `doctor` a cheap CI gate. It compiles nothing, so it runs in seconds. On a runner
with jbang installed:

```yaml
- name: VibeTags health
  run: jbang se.deversity.vibetags:vibetags-cli:<version> doctor
```

## Recipes

**Onboard a new project in two commands:**

```bash
vibetags init --platforms claude,claude_granular,copilot,cursor
mvn compile          # or: gradle build
vibetags doctor      # confirms the wiring and the markers
```

**Check a project you are not in:**

```bash
vibetags --dir ../other-service doctor
```

**Find out why a guardrail file is not being generated:** run `vibetags doctor`. The usual
answers are that the file does not exist (run `init`), the processor is not wired in, or the
markers are broken.

**See what each platform would cost before turning it on:** `init` it, compile, then
`vibetags doctor --context`. Delete the file to opt out again.

## Limits

These come from how the checks work; the code is the authority.

- **Wiring is a text search of the build files.** Doctor looks for the strings
  `vibetags-processor`, `vibetags-ksp` and `vibetags-annotations` in the `pom.xml` or
  `build.gradle[.kts]` at `--dir` and, in a reactor, in each module's and in the Maven parents found
  through `<relativePath>`. A dependency declared through a version-catalog alias, a parent POM from
  a repository or a convention plugin is not seen, and is reported as missing. A Gradle module's
  `projectDir` is followed when the settings file sets it to `file('...')` or
  `File(settingsDir, '...')` with a literal path.
- **The Kotlin check is a heuristic.** It reads sources, not compiled code. A value class reached
  through a `typealias`, or declared somewhere you did not pass with `--classpath`, is missed. A
  clean result is not proof that nothing is lost.
- **Source scans skip build output and other checkouts.** `build/`, `target/`, `.gradle/`, `.git/`
  and any directory holding its own `.git` (a nested clone or a worktree) are not scanned.
- **Paths print with the platform separator**, so on Windows you see `.claude\rules`.

## Building and testing this module

Build `vibetags-annotations` and `vibetags` first; the CLI depends on the processor as a library.
From this directory:

```bash
mvn verify                     # compile, tests, Checkstyle, PMD, Error Prone
mvn test -Dtest=DoctorCommandTest
```

To run your working copy without jbang, put the three class directories on the classpath
(`;` instead of `:` on Windows):

```bash
java -cp target/classes:../vibetags/target/classes:../vibetags-annotations/target/classes \
  se.deversity.vibetags.cli.Main --dir /path/to/project doctor
```

| Class | Role |
|---|---|
| `Main` | Argument parsing, `--dir`, dispatch, exit codes, usage text. |
| `InitCommand` | `init --list` and `init --platforms`. |
| `DoctorCommand` | Runs every `doctor` check and prints the report. |
| `ProjectSources` | The developer-authored files `doctor` reads: no build output, no other checkout. |
| `GroovyFieldScan` | Finds guardrails on Groovy fields, which groovyc drops. |
| `GroovyText` | Reads Groovy source as text: blanks comments and strings, offsets kept. |
| `GuardrailTargets` | Which kinds of element each `@AI*` annotation can sit on. |
| `BuildWiring` | The wiring check: the processor and the annotations in one build file, or module by module in a reactor. |
| `BuildModules` | Finds that reactor's modules, and what each one's build file and Maven parents wire. |
| `BuildFile`, `MavenPom`, `GradleBuild` | Read one build file as text. |
| `ContextWeight` | The `doctor --context` report. |
| `KotlinValueClassScan` | Finds guardrails on declarations a value class mangles; decides which names are value classes. |
| `KotlinDeclarationWalk` | Walks one Kotlin file for that scan and parses each declaration with the annotations written on it. |
| `KotlinBodies` | Which body that walk is in: a class, a local class, an enum entry, or a function. |
| `KotlinLosses` | What a parsed declaration loses, as a finding. |
| `KaptLoss` | Why kapt leaves such a declaration out of its stubs, as the text doctor prints. |
| `KotlinDecl`, `KotlinFile`, `KotlinTypeNames`, `KotlinGuardrails` | What the walk reads: a declaration, a file with its imports, the type names it can resolve, and which annotations count. |
| `KotlinText` | Reads Kotlin as text: blanks comments and strings, matches brackets. |
| `JvmInlineClasses` | Finds the value classes in `--classpath` jars and class directories, and says what could not be read. |
| `ValueClassFile`, `ConstantPool` | Read one class file: whether it is a value class, and what source code calls it. |

Tests live in `src/test/java`: `InitCommandTest`, `DoctorCommandTest` (which also covers
`--context` and the Kotlin scan as doctor prints it), `KotlinValueClassScanTest`,
`KotlinBodiesTest` and `KotlinTextTest` for that scan on its own, `JvmInlineClassesTest` for `--classpath`, `GroovyFieldScanTest` for the Groovy check and which files it reads, `GroovyTextTest` for reading Groovy as text, `BuildWiringTest`, `BuildFileTest`, `ContextWeightTest` and
`InitCommandOutputTest` for the exact lines each prints, `MainTest` for argument parsing and usage errors, and
`OnboardingLifecycleTest`, which runs init, a real compile through the processor, then doctor.

More context: [USAGE.md](../USAGE.md#the-companion-cli-vibetags-init-and-vibetags-doctor) covers
the CLI from a consumer's side, [docs/PLATFORMS.md](../docs/PLATFORMS.md) says what each
generated file is for, and [docs/JVM-LANGUAGES.md](../docs/JVM-LANGUAGES.md) explains the
Groovy and Kotlin losses in depth.
