# VibeTags — Usage & Annotation Reference

> The complete guide to configuring VibeTags and using every annotation. New here? Start with the [README](README.md) for the 60-second quickstart and installation, then come back for the deep dive.

## Contents

- [Logging Configuration](#logging-configuration)
- [Kotlin (kapt) Configuration](#kotlin-kapt-configuration)
- [Kotlin (KSP) Configuration](#kotlin-ksp-configuration)
- [Other JVM Languages: Groovy, Scala, Clojure](#other-jvm-languages-groovy-scala-clojure)
- [Transitive Guardrails: Rules That Travel With a Dependency](#transitive-guardrails-rules-that-travel-with-a-dependency)
- [The Companion CLI: init and doctor](#the-companion-cli-vibetags-init-and-vibetags-doctor)
- [Choosing Which AI Services to Support (Opt-in Model)](#choosing-which-ai-services-to-support-opt-in-model)
- [Other Annotation Processors](#other-annotation-processors)
- [Troubleshooting: Nothing Was Generated](#troubleshooting-nothing-was-generated)
- [Granular Rules (Cursor, Trae, Zoo Code)](#-granular-rules-cursor-trae-zoo-code)
- [Qwen Configuration](#-qwen-configuration)
- [llms.txt Standard](#-llmstxt-standard)
- [Orphaned Annotation Warnings](#️-orphaned-annotation-warnings)
- [@AIAudit — Continuous Security Auditing](#️-aiaudit---continuous-security-auditing)
- [@AIDraft — Requesting AI Implementations](#️-aidraft---requesting-ai-implementations)
- [Smart Validation Warnings](#️-smart-validation-warnings)
- [@AIContract — Freezing Public API Signatures](#-aicontract---freezing-public-api-signatures)
- [@AITestDriven — Test-Driven AI Requirements](#-aitestdriven---test-driven-ai-requirements)
- [Design-Intent Annotations (v0.9.8)](#-new-in-v098-five-design-intent-annotations)
- [Platform Guardrail Annotations (v0.9.8)](#️-new-in-v098-continued-nine-platform-guardrail-annotations)
- [Precision Guardrail Annotations (v0.9.9)](#-new-in-v099-twelve-precision-guardrail-annotations)
- [Evidence-Based Annotations (v1.0.0)](#-new-in-v100-five-evidence-based-annotations)

For the full annotation table, processor options, and output-file formats, see also [CLAUDE.md](CLAUDE.md) and [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## 🔧 Advanced Features

- **Selective service generation** — opt out of specific AI platforms with no config required
- **Mixed annotation usage** for fine-grained control
- **Platform-specific configurations** generated automatically
- **Version Stamping** — every generated file includes a VibeTags version header for easy traceability
- **Compile-time Validation** — proactive warnings for contradictory or empty annotations
- **Configurable Logging** — full control over log file path and level, including turning it off
- **Granular Rules Support** — automatic generation of `.mdc` and `.md` files with YAML front-matter for precise AI scoping
- **Expanded Tool Support** — built-in support for Aider, Roo Code (now its fork Zoo Code), and Trae

### Logging Configuration

VibeTags uses a dedicated file-based logger to record its operations during compilation. By default, it writes to `vibetags.log` in the project root at `INFO` level.

You can customize the log path and level using annotation processor options:

| Option | Default | Description |
|---|---|---|
| `vibetags.log.path` | `vibetags.log` | Path to the log file. Relative paths are resolved against the project root. Absolute paths are used as-is. |
| `vibetags.log.level` | `INFO` | Logback level: `TRACE`, `DEBUG`, `INFO`, `WARN`, `ERROR`, or `OFF`. Set to `OFF` to disable file logging entirely. |

#### Maven Configuration

```xml
<plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-compiler-plugin</artifactId>
    <configuration>
        <compilerArgs>
            <arg>-Avibetags.log.path=logs/vibetags.log</arg>
            <arg>-Avibetags.log.level=DEBUG</arg>
        </compilerArgs>
    </configuration>
</plugin>
```

#### Gradle Configuration

```groovy
tasks.withType(JavaCompile) {
    options.compilerArgs += [
        '-Avibetags.log.path=logs/vibetags.log',
        '-Avibetags.log.level=DEBUG'
    ]
}
```

### Kotlin (kapt) Configuration

Every `@AI*` annotation is a plain Java annotation with `SOURCE` retention, so it applies to
Kotlin classes and functions unchanged. VibeTags is a JSR 269 processor, which means Kotlin
projects run it under [kapt](https://kotlinlang.org/docs/kapt.html), or under KSP through
`vibetags-ksp` ([below](#kotlin-ksp-configuration)).

```kotlin
plugins {
    kotlin("jvm")
    kotlin("kapt")
}

dependencies {
    compileOnly("se.deversity.vibetags:vibetags-annotations")
    kapt("se.deversity.vibetags:vibetags-processor")
}

kapt {
    arguments {
        // kapt's working directory is not the project directory — pass the root explicitly.
        arg("vibetags.root", projectDir.absolutePath)
    }
}
```

Processor options (`vibetags.log.path`, `vibetags.check`, …) are passed through the same
`kapt { arguments { ... } }` block, without the `-A` prefix.

Five kapt-specific caveats, the first four consequences of kapt processing generated Java stubs
rather than the Kotlin sources:

- **Method-body-scoped annotations are invisible.** Stubs carry no method bodies, so an
  annotation on a local declaration inside a function body is never seen. Class-level and
  function-level annotations — the normal usage — work fully.
- **Source positions describe the stub.** The `.vibetags-locks` report's line ranges would
  point into the generated stub, not the `.kt` file, so don't opt a pure-Kotlin module into
  the locks report.
- **A function with a value class in its JVM signature loses its guardrails.** kapt leaves out of
  the stub every function that takes a `@JvmInline value class` (your own, `UInt`, `ULong`,
  `kotlin.time.Duration`) and every member function that returns one, or a `kotlin.Result`, so an `@AI*` annotation on
  it or its parameters generates nothing and logs nothing. Constructors taking one, member property
  accessors (`@get:`, `@set:`) and everything declared inside a value class go the same way.
  `kotlin.Result` parameters, `List<SomeValueClass>`, a top-level function's return type and a bare
  or `@field:` guardrail on a property are not affected. Add an explicit `@JvmName` and kapt emits
  the function. Measured on Kotlin 2.4.10 (#681, #692; the full table is in
  [docs/JVM-LANGUAGES.md](docs/JVM-LANGUAGES.md#functions-with-a-value-class-in-their-signature-and-what-vibetags-doctor-finds)).
- **An `internal` function's path contains the Kotlin module name**, which Gradle derives from the
  project's `group` and name: `reconcile$com_acme_ledger(java.lang.String)`. Renaming the project
  renames the path in every generated file and in `.vibetags-locks`. An explicit `@JvmName`, or a
  pinned `compilerOptions.moduleName`, keeps it stable.
- **Some builds print `warning: The following options were not recognized by any processor:
  '[vibetags.root, kapt.kotlin.generated]'`. It is harmless and it is kapt's, not yours.** kapt
  forwards its option map to its embedded javac without registering any processor's
  `@SupportedOptions`, so javac's unmatched-options bookkeeping flags everything — including
  `kapt.kotlin.generated`, kapt's own option, in the same breath, which is how you can tell no
  amount of VibeTags configuration will silence it. The warning appears during the `kaptKotlin`
  task immediately after the processor has already printed its resolved root from the very
  option being reported: the value arrives and is used. Whether the message surfaces at all
  depends on the consumer's Gradle/kapt logging configuration, not on the Kotlin version — the
  same option block is silent in `examples/kotlin` on both 2.3.10 and 2.4.10.

A complete working consumer is in [`examples/kotlin/`](examples/kotlin/README.md), built in CI
on the JDK 21 Gradle leg.

### Kotlin (KSP) Configuration

KSP defines its own processor interface and cannot load a JSR 269 processor. `vibetags-ksp` bridges
the two: a KSP `SymbolProcessorProvider` that presents each Kotlin declaration as the element kapt's
Java stub would have contained, and runs the same `AIGuardrailProcessor` over them. Use it in place
of `vibetags-processor`, not beside it.

```kotlin
plugins {
    kotlin("jvm") version "2.5.0"
    id("com.google.devtools.ksp") version "2.3.16"
}

dependencies {
    implementation(platform("se.deversity.vibetags:vibetags-bom:1.5.0"))
    ksp(platform("se.deversity.vibetags:vibetags-bom:1.5.0"))

    compileOnly("se.deversity.vibetags:vibetags-annotations")
    ksp("se.deversity.vibetags:vibetags-ksp")
}

ksp {
    // KSP runs inside the Gradle daemon, whose working directory is not the project.
    arg("vibetags.root", projectDir.absolutePath)
}
```

Processor options (`vibetags.check`, `vibetags.enforce`, `vibetags.log.path`, ...) are passed as
`ksp { arg(...) }`, without the `-A` prefix.

**The same paths as kapt, by construction.** Element paths are identities: they key
`.vibetags-locks`, granular rule filenames and the reactor sidecars, so a project moving from kapt to
KSP must see none of them change. The front end reproduces what kapt's stubs contain (file facades,
companion fields on the outer class, `@JvmStatic` and `@JvmOverloads` copies, `DefaultImpls`, erased
signatures with `@JvmSuppressWildcards` and `@JvmWildcard` applied, `@JvmExposeBoxed` variants, the
value-class rules below), and two checks hold it there: `StubParityTest` compares 110
annotated elements and every generated file of a fixture with a recorded kapt build, and CI builds
[`examples/kotlin-ksp/`](examples/kotlin-ksp/README.md) and fails unless its files equal
`examples/kotlin`'s byte for byte.

What differs from kapt:

- **A lost guardrail is reported, not silent.** A function kapt has no stub for (a value class in its
  signature, an inline function with a reified type parameter) has no element under KSP either, which
  keeps the paths identical, but the build now says so:
  `w: [ksp] VibeTags: @AILocked on fun balanceFor in com.example.AccountLedger reaches no guardrail file`.
  Give the function a `@JvmName` or `@JvmExposeBoxed`, or move the guardrail to the class.
- **`.vibetags-locks` line ranges point at the `.kt` source.** Under kapt they pointed into the
  generated stub, which is no use to `action/locked-files`. KSP reports where a declaration starts;
  the front end reads the end from the source text by matching brackets, and starts the range at the
  first annotation above the declaration, as javac does. A synthetic copy (`@JvmOverloads`,
  `@JvmStatic`, `DefaultImpls`) points at the declaration it copies.
- **Incremental builds see the whole module.** A KSP incremental run shows a processor only the
  changed files. `vibetags-ksp` registers every source as an input of one aggregating output, so any
  change puts every file back in front of it and the guardrails are regenerated from the whole module.
- **Inherited guardrails need `vibetags.manifest.dir`**, as under kapt: KSP gives a processor no view
  of the classpath's resources.
- **Property annotations follow `-Xannotation-default-target`.** An annotation on a constructor
  `val` with no use-site target lands on the parameter and the field under `param-property` (Kotlin
  2.2's default), and on the parameter alone under `first-only` (the default before 2.2). KSP does not
  pass compiler arguments to a processor, so the front end follows the language version's default, and
  a project that sets the flag mirrors it with
  `ksp { arg("vibetags.ksp.annotationDefaultTarget", "first-only") }`. Options under `vibetags.ksp.`
  belong to the front end and are not passed on to the processor.

The same caveats as kapt otherwise apply: no method-body-scoped annotations, no package level, and an
`internal` function's path contains the Kotlin module name.

### Other JVM Languages: Groovy, Scala, Clojure

VibeTags is a JSR 269 processor, so language support is decided by one question: does the
language's toolchain ever hand javac something carrying the annotations? Nothing in VibeTags
itself is language-specific — each language below is a standalone example consumer plus this
matrix, and adding one never touches the processor.

> **Before adopting VibeTags in a Kotlin, Groovy or Scala project, read
> [docs/JVM-LANGUAGES.md](docs/JVM-LANGUAGES.md).** It states the maturity of each route, what
> each one silently drops, and how every claim is measured against third-party code on each pull
> request. The summary below is the quick version; that page is where the limitations live.

| Language | Support | Mechanism |
|---|---|---|
| Java | Full | javac runs the processor directly |
| Kotlin | Full (kapt) | kapt generates Java stubs and runs JSR 269 processors over them |
| Groovy | Types and methods only (joint compilation) | groovyc generates Java stubs; `javaAnnotationProcessing = true` runs processors over them. The stubs carry no fields, so **field-level annotations are dropped** — see below |
| Scala | Java sources only | scalac has no JSR 269 support; annotated Scala classes compile but are never seen |
| Clojure | Not possible | no javac in the pipeline, and Clojure metadata annotations emit only CLASS/RUNTIME retention into bytecode — `SOURCE` annotations cannot be expressed at all |

**Groovy** is the kapt of the Groovy world — one switch, off by default in Gradle:

```groovy
plugins { id 'groovy' }

dependencies {
    compileOnly 'se.deversity.vibetags:vibetags-annotations'
    annotationProcessor 'se.deversity.vibetags:vibetags-processor'
}

tasks.withType(GroovyCompile).configureEach {
    groovyOptions.javaAnnotationProcessing = true
    options.annotationProcessorPath = configurations.annotationProcessor
    options.compilerArgs << "-Avibetags.root=${projectDir.absolutePath}"
}
```

The stub caveats are the same as kapt's — no method bodies, so body-scoped annotations are
invisible, and stub-relative source positions — plus two that are Groovy's alone. Both were
found by running VibeTags over third-party Groovy rather than over this repository's own
example ([corpus/README.md](corpus/README.md)).

- **Field-level annotations are dropped.** groovyc's stub carries the class, its constructors,
  its methods and their parameters, and no fields at all. Not renamed, not moved onto a
  generated accessor: absent. So `@AIPrivacy`, `@AISecureLogging`, `@AIPerformance` on a field,
  and anything else targeting `ElementType.FIELD`, never reach the processor and generate
  nothing. There is no warning, because nothing in the compilation ever sees the annotation.

  `@AIPrivacy` is the one that stings: it is a safety-tier guardrail, it is the natural way to
  mark a PII field, and in Groovy it silently does nothing. Declaring the field `private` does
  not help — that only stops Groovy turning it into a property, and the stub omits it either
  way. Put the guardrail on the accessor or the enclosing type instead, or keep the rule in the
  hand-authored region outside the markers.

  `corpus/run-corpus-jvm.sh` pins this: the Groovy showcase annotates fields on purpose, the
  harness expects those two markers to be missing, and it fails if they ever start appearing —
  so the day groovyc emits fields, this section gets rewritten instead of quietly aging.

  The build cannot warn, but [`vibetags doctor`](#the-companion-cli-vibetags-init-and-vibetags-doctor) can: it reads the `.groovy`
  sources directly and reports each field-level guardrail with its file, line and annotation as
  a finding — the check exists because the drop is otherwise completely silent
  ([#494](https://github.com/PIsberg/vibetags/issues/494)).

- **The compiling JDK must be 21 or newer, and a Gradle toolchain overrides the JDK you
  launched with.** `java { toolchain { languageVersion = JavaLanguageVersion.of(17) } }` runs
  javac from a JDK 17, which cannot load the processor: `class file version 65.0, this version
  of the Java Runtime only recognizes class file versions up to 61.0`. The error names no
  VibeTags file and does not mention the toolchain, so it reads like a corrupt jar. Two of the
  Groovy projects the corpus surveyed fail this way. It applies to every language, but Groovy
  and Kotlin Gradle plugins pin an older toolchain far more often than Java projects do.

Working consumer: [`examples/groovy/`](examples/groovy/README.md).

**Scala**: put guardrails on thin annotated Java types next to the Scala code they protect —
javac compiles `src/main/java` normally in a mixed module. An `@AI*` annotation directly on
a Scala class compiles without warning and silently does nothing, which is why CI asserts
the negative: [`examples/scala/`](examples/scala/README.md) contains an annotated Scala class
and the build fails if it ever *appears* in the generated files. In a Scala codebase the
hand-authored region outside the `VIBETAGS-START`/`END` markers is the right home for
Scala-specific rules.

**Clojure**: same fallback as Scala (annotated Java types, or hand-authored rules outside
the markers), but with no path to direct support even in principle — this is a
compile-model incompatibility, not a missing feature.

### Check Mode — CI Drift Enforcement (Opt-in)

By default VibeTags *generates* guardrail files and never fails your build. **Check mode** flips that for CI: it verifies that every generated file is in sync with the annotations and **fails the compile** if anything has drifted — without writing a single byte to disk.

| Option | Default | Description |
|---|---|---|
| `vibetags.check` | `false` | When `true`, verify instead of generate: run the full content build and multi-module merge, compare against the files on disk, and report every file a normal compile would change as a compile **error**. Nothing is written — no output files, no sidecars, no cache. |

Drift is detected for all of it: changed annotations not yet regenerated, hand-edited generated blocks, stale granular rule files, and orphaned granular files a normal compile would clean up. The write cache and fingerprint short-circuit are bypassed, so the verdict never depends on local cache state — a fresh CI checkout works.

Javac `-A` options can't be passed as a Maven user property, so opt in through a profile.

**Maven profile** (CI opts in with `mvn compile -P vibetags-check`; the default build is untouched):

```xml
<profile>
    <id>vibetags-check</id>
    <build>
        <plugins>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-compiler-plugin</artifactId>
                <configuration>
                    <compilerArgs>
                        <arg>-Avibetags.check=true</arg>
                    </compilerArgs>
                </configuration>
            </plugin>
        </plugins>
    </build>
</profile>
```

**Gradle:**

```groovy
// Opt in via a project property: ./gradlew build -PvibetagsCheck
tasks.withType(JavaCompile).configureEach {
    if (project.hasProperty('vibetagsCheck')) {
        options.compilerArgs += ['-Avibetags.check=true']
        // Load-bearing. Check mode runs inside the annotation processor, so it runs only if
        // javac runs, and Gradle skips an UP-TO-DATE compileJava. Without this line the check
        // passes on an unchanged tree having verified nothing. Measured on
        // examples/gradle-multimodule: with the committed CLAUDE.md deliberately drifted, the
        // snippet minus this line reported `compileJava UP-TO-DATE` and exited 0; with it, the
        // same tree failed the build. Maven has no equivalent hazard: its check profile binds
        // to a lifecycle phase that always recompiles.
        outputs.upToDateWhen { false }
    }
}
```

Worked example: [`examples/gradle-multimodule/build.gradle`](examples/gradle-multimodule/build.gradle),
gated in CI both ways (in sync must pass, drifted must fail).

**GitHub Actions:**

```yaml
- name: Verify AI guardrails are in sync
  run: mvn -B compile -P vibetags-check
```

When the check fails, the error lists every out-of-date file:

```text
[ERROR] VibeTags: check failed — 3 guardrail file(s) are out of date with the annotations:
  - CLAUDE.md
  - .cursorrules
  - .cursor/rules/com-example-PaymentProcessor.mdc
Run a normal compile (without -Avibetags.check=true) and commit the regenerated files.
```

To fix: run a normal compile locally and commit the regenerated files.

### Locked-Code PR Guard (GitHub Action)

Guardrail files *ask* AI tools to keep out of `@AILocked` code — the locked-files guard *verifies* nothing slipped through. It fails a pull request whose diff touches locked code.

**1. Opt in to the machine-readable lock report** (same file-existence model as every platform):

```bash
touch .vibetags-locks
mvn compile
```

The compile writes `.vibetags-locks` — JSON Lines between `# VIBETAGS` hash markers, one entry per `@AILocked` element with its source file and 1-based line range:

```text
# VIBETAGS-START
{"type":"locked","element":"com.example.PaymentProcessor","kind":"CLASS","file":"src/main/java/com/example/PaymentProcessor.java","startLine":12,"endLine":240,"reason":"Core payment logic"}
# VIBETAGS-END
```

Line positions come from the javac Compiler Tree API; under other compilers (ECJ) entries omit positions and tools fall back to file-level matching. CI compiles a fixture under a real ECJ on every run and checks exactly that — the guardrails survive, the positions do not. In Maven multi-module builds the report aggregates every module's locks via module sub-markers.

**2. Add the action to your PR workflow:**

```yaml
jobs:
  locked-files:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v6
        with:
          fetch-depth: 0
      - uses: actions/setup-java@v5
        with:
          distribution: temurin
          java-version: 21
      - uses: PIsberg/vibetags/action/locked-files@v1.5.0
```

The action touches `.vibetags-locks` itself, rebuilds the PR head (so the report is never stale), and flags three things as inline PR annotations: edits inside a locked line range, removal of an `@AILocked` annotation line, and deletion of a file that contained `@AILocked`. In a Java, Kotlin or Groovy source only a real annotation counts for the last two: `@AILocked` text inside a string literal, text block or comment, such as test fixture source, does not. A source the guard cannot lex keeps a plain text match, which errs toward failing; that includes any Groovy source with a `/` outside a comment, since a slashy string cannot be told from a division. A Kotlin `typealias` or a Groovy `@AnnotationCollector` that aliases the lock counts wherever in the repository it is declared; while a source that may declare one cannot be lexed, removing any annotation line in that language fails. Set `warn-only: true` to report without failing. See [action/locked-files/README.md](action/locked-files/README.md) for all inputs.

### Transitive Guardrails: Rules That Travel With a Dependency

An agent working in your application reads your `CLAUDE.md`, not the one belonging to the library
you depend on. So a constraint the library's author knows about — "never construct a raw `Cipher`,
go through the factory" — is invisible at exactly the moment it matters. Transitive guardrails
close that gap: a library declares guardrails on a **package**, and every project that imports that
package renders them into its own AI configuration.

Both halves are opt-in, and both are just a file at your project root.

**Publishing (the library).** Annotate `package-info.java` and add `.vibetags-manifest`:

```java
// src/main/java/com/acme/crypto/api/package-info.java
@AISecure(aspect = "Never construct a raw Cipher; go through CryptoManagerFactory.")
@AIThreadSafe(strategy = AIThreadSafe.Strategy.IMMUTABLE,
    note = "Every product of the factory is safe to share between threads.")
package com.acme.crypto.api;

import se.deversity.vibetags.annotations.AISecure;
import se.deversity.vibetags.annotations.AIThreadSafe;
```

```bash
# .vibetags-manifest — the first non-comment line is the coordinate consumers will see
echo "com.acme:crypto-core:2.4.0" > .vibetags-manifest
```

The build writes `vibetags/manifests/com.acme.crypto.api.json` into your class output, and the
normal `jar` task packages it. Nothing else to configure, and nothing is published without the
marker.

**Consuming (the application).** Add `.vibetags-transitive` and rebuild:

```bash
touch .vibetags-transitive
```

```markdown
<!-- appended to your CLAUDE.md, after everything your own code declares -->
## Inherited Guardrails (dependencies)

- `com.acme.crypto.api` (from com.acme:crypto-core:2.4.0)
  - @AISecure: aspect=Never construct a raw Cipher; go through CryptoManagerFactory.

## Inherited Context (dependencies)

- `com.acme.crypto.api` (from com.acme:crypto-core:2.4.0)
  - @AIThreadSafe: strategy=IMMUTABLE; note=Every product of the factory is safe to share between threads.
```

Worth knowing before you turn it on:

- **Your own rules come first, always.** The inherited block is appended after everything your
  project says about itself. That ordering is the whole precedence model — the output is prose an
  agent reads, not a ruleset a compiler applies, so a library cannot outrank you.
- **Every rule names its artifact.** A dependency is contributing text to instructions an agent
  will act on, and you should always be able to see whose text it is.
- **Only packages you import are looked up.** The lookup key is derived from your imports, so a
  hundred instrumented dependencies do not become a hundred pages of prompt. Cap the advisory tier
  further with `-Avibetags.manifest.max=<n>` if you need to; safety-tier rules are never dropped,
  and a cap that drops anything says so in the build output.
- **Only package-level annotations travel.** Class- and method-level guardrails stay local.
  Thirteen annotations accept `ElementType.PACKAGE` — see the target column in the
  [annotation reference](README.md#annotation-reference).
- **kapt, ECJ and JPMS need a hand.** Classpath discovery needs the compiler's Tree API and the
  classpath. Where either is missing, VibeTags says so as a `NOTE` rather than pretending it found
  nothing, and you supply the manifests with `-Avibetags.manifest.dir=<dir>` or
  `-Avibetags.manifest.packages=a.b,c.d`. Plain Gradle needs nothing: its environment wrapper is
  unwrapped for you.
- **The markers live at whatever `-Avibetags.root` resolves to.** If your build pins that at a
  module directory, `.vibetags-transitive` belongs there too, not only at the reactor root.

A working demonstration lives in [`examples/multimodule/`](examples/multimodule), where `core`
publishes and `engine`, `cli` and `tests` inherit. Full details in
[docs/PROCESSOR.md](docs/PROCESSOR.md#transitive-guardrails-dependency-tree-propagation).

### The Companion CLI: `vibetags init` and `vibetags doctor`

Two commands, runnable without installing anything (any Maven-resolving launcher works;
[jbang](https://www.jbang.dev) shown here — the artifact is `se.deversity.vibetags:vibetags-cli`,
same version as the processor):

```bash
jbang se.deversity.vibetags:vibetags-cli:<version> init --list
jbang se.deversity.vibetags:vibetags-cli:<version> init --platforms claude,cursor,claude_granular
jbang se.deversity.vibetags:vibetags-cli:<version> doctor
```

The launcher is not a convenience: the published `vibetags-cli` jar declares a `Main-Class` but
carries no dependencies and no `Class-Path`, so `java -jar vibetags-cli-<version>.jar doctor` fails
with a `NoClassDefFoundError` on the processor classes. Run it through jbang, or any other launcher
that resolves the Maven coordinate.

- **`init --list`** prints every opt-in platform key with the file it maps to, marking the
  ones already active in the current directory, and marking each deprecated one with what to use
  instead. `--platforms` still creates a deprecated key when named, and warns (#854).
- **`init --platforms <key,...>`** creates the named opt-in files empty (directories for
  `*_granular` keys), for the next compile to fill. It refuses unknown keys before creating
  anything, and never touches a file that already exists. This is the documented way to state
  the opt-in the processor honours — the processor itself never creates output files.
- **`doctor`** reports project health without compiling: which build file it found, whether
  `vibetags-processor` / `vibetags-annotations` are wired into it, which platforms are active
  (the same file-existence resolution the processor runs), the AGENTS.md pointer rule when it
  applies, whether every active marker file still carries a balanced
  `VIBETAGS-START` / `VIBETAGS-END` pair, and — when the project has `.groovy` sources — which
  field-level guardrails groovyc will silently drop, by file, line and annotation (the build
  itself cannot warn; see the Groovy section above), and, when the project has `.kt` sources,
  which Kotlin declarations kapt will leave out of its stubs because a value class mangles their
  JVM name (functions, constructors, property accessors, members of a value class), with the
  guardrails each one loses and the remedy that keeps it. The Kotlin check is
  a heuristic source scan: it sees value classes declared under `--dir`, and ones in a dependency
  only when their jars are passed with `--classpath`, so a clean run is not proof that nothing is
  lost
  ([docs/JVM-LANGUAGES.md](docs/JVM-LANGUAGES.md#functions-with-a-value-class-in-their-signature-and-what-vibetags-doctor-finds)
  lists what it misses). Exit code 0 means healthy, 1 means at
  least one finding needs action — usable as a cheap CI step. Either command exits 2 on a
  usage error: an argument it does not understand, or a `--dir` that is not a directory.
- **`--dir <path>`** points either command at another project root.
- **`doctor --context`** also weighs the active guardrail files, to show what a session loads
  before the agent reads any code: bytes per file, the share inside the `VIBETAGS` markers, and
  for each generated block its sections, largest first, with entry counts. A section that
  appears more than once in one file is flagged, the signature of a block rendered once per
  source set. Scoped rule directories are listed apart, as file counts and bytes, since they
  load when a matching source file is opened rather than on every session. Tokens are shown as
  bytes / 4, an estimate and not a tokenizer. The report is information: it never changes the
  exit code. Run it before and after a change to measure what the change cost or saved.
- **`doctor --classpath <entries>`** also reads Kotlin value classes from the given jars and class
  directories, separated by `:` (`;` on Windows) as for `java -cp`, so a function taking a value
  class from a dependency is reported too. Pass the compile classpath, for example from
  `mvn -q dependency:build-classpath -Dmdep.outputFile=cp.txt` and `--classpath "$(cat cp.txt)"`;
  [docs/JVM-LANGUAGES.md](docs/JVM-LANGUAGES.md#functions-with-a-value-class-in-their-signature-and-what-vibetags-doctor-finds)
  has a Gradle task that prints it.

The platform keys, file paths and marker strings are read from `vibetags-processor` at
runtime, so the CLI cannot drift from the processor's actual behaviour.

### Choosing Which AI Services to Support (Opt-in Model)

VibeTags operates on a **Strict Opt-in Model**. It **never** creates new configuration files on its own. Instead, it only populates or updates files that **already exist** in your project root.

> [!IMPORTANT]
> **File Presence = Opt-in**. The existence of a specific file (like `CLAUDE.md`) is the signal VibeTags uses to determine which AI service you are using. If the file doesn't exist, VibeTags will not generate content for that service.

**How to enable a service:**
Create an empty placeholder file for the service you want to support, then compile your project.

**Getting started:** create empty placeholder files for the services you use, then compile:

```bash
# --- Cursor ---
touch .cursorrules .cursorignore             # Traditional + ignore
mkdir -p .cursor/rules                       # Granular rules (per-class .mdc)

# --- Devin Desktop (formerly Windsurf) ---
touch .windsurfrules                         # Traditional .windsurfrules (legacy, still read)
mkdir -p .devin/rules                        # Granular rules, preferred directory (per-class .md, trigger: glob)
# mkdir -p .windsurf/rules                   # Granular rules, fallback directory. Devin CLI loads both: pick one
touch .devinignore                           # Indexing exclusion list (.codeiumignore is the legacy name)

# --- Zed ---
touch .rules                                 # Zed Editor

# --- Tabnine ---
mkdir -p .tabnine/guidelines                 # Tabnine guidelines (IDE agent and CLI)
touch TABNINE.md .tabnineignore              # Tabnine CLI project context and exclusion list

# --- Trae, Zoo Code ---
mkdir -p .trae/rules                         # TraeCode (formerly Trae IDE)
mkdir -p .roo/rules                          # Zoo Code (fork of the retired Roo Code; reads the same paths)

# --- Amazon Kiro ---
mkdir -p .kiro/steering                      # Amazon Kiro steering files (per-class .md, inclusion: fileMatch)
touch .kiroignore                            # Amazon Kiro exclusion list (the IDE must list it in kiroAgent.agentIgnoreFiles)

# --- CodeBuddy, Qoder, OpenHands ---
touch CODEBUDDY.md                           # CodeBuddy
mkdir -p .codebuddy/rules                    # CodeBuddy scoped rules (per-class .md)
mkdir -p .qoder/rules                        # Qoder scoped rules (per-class .md, trigger: glob)
mkdir -p .openhands/skills                   # OpenHands path-triggered rules (per-class .md)

# --- Grok Build ---
mkdir -p .grok/rules                         # Grok Build scoped rules (per-class .md)

# --- Antigravity, JetBrains AI Assistant, Augment Code, goose ---
mkdir -p .agents/rules                       # Antigravity workspace rules (per-class .md, trigger: glob)
mkdir -p .aiassistant/rules                  # JetBrains AI Assistant project rules (per-class .md)
mkdir -p .augment/rules                      # Augment Code workspace rules (per-class .md)
touch .goosehints                            # goose project hints

# --- Codeium ---
touch .codeiumignore                         # Codeium exclusion list

# --- Cline, JetBrains Junie ---
mkdir -p .clinerules                         # Cline (granular per-class rules, plus an always-loaded safety file)
#                                            # (Cline itself converts the file to the directory)
touch .rooignore .augmentignore              # Zoo Code / Augment exclusion lists
touch replit.md                              # Replit Agent
touch TESTING.md                             # not a tool's file: test-code guardrails go here, out of the always-loaded files (safety annotations stay)
mkdir -p .agents/skills/vibetags-guardrails && touch .agents/skills/vibetags-guardrails/SKILL.md  # cross-client Agent Skills
mkdir -p .junie && touch .junie/AGENTS.md    # JetBrains Junie (current; legacy .junie/guidelines.md also written)

# --- Other platforms ---
touch CONVENTIONS.md .aider.conf.yml .aiderignore  # Aider (.aider.conf.yml is what makes aider read CONVENTIONS.md)
touch CLAUDE.md                              # Claude
touch QWEN.md .qwenignore                   # Qwen
mkdir -p .qwen/rules                         # Qwen Code scoped rules (per-class .md); QWEN.md becomes an index
mkdir -p .qwen/commands && touch .qwen/commands/refactor.md  # Qwen /refactor command (its own opt-in)
touch .aiexclude GEMINI.md .geminiignore     # Gemini (.aiexclude is Code Assist's, .geminiignore Gemini CLI's)
mkdir -p .gemini && touch .gemini/styleguide.md    # Gemini Code Assist (GitHub PR reviewer)
mkdir -p .greptile && touch .greptile/rules.md     # Greptile (AI PR reviewer, recommended form)
touch .greptile/config.json                        # Greptile (@AIIgnore paths; only a span inside ignorePatterns is VibeTags')
touch greptile.json                                # Greptile (legacy form; only a span inside two values is VibeTags')
touch .coderabbit.yaml                             # CodeRabbit (AI PR reviewer; a version: 3 file is left alone)
# mkdir -p .coderabbit/instructions && touch .coderabbit/instructions/vibetags.md  # CodeRabbit with version: 3, instead of the line above. Build before you commit it
mkdir -p .cursor && touch .cursor/BUGBOT.md        # Cursor Bugbot (AI PR reviewer)
mkdir -p .gitlab/duo && touch .gitlab/duo/mr-review-instructions.yaml  # GitLab Duo Code Review
mkdir -p .github && touch .github/copilot-instructions.md  # GitHub Copilot
touch AGENTS.md                              # Codex CLI, and 20+ other agents (see note below)
touch llms.txt                               # llms.txt standard (llms-full.txt is deprecated)

mvn compile                                  # VibeTags populates all opted-in files
```

**Removing a service:** delete its file — it will never come back.

```bash
rm GEMINI.md   # permanently opt out of the Gemini CLI file
```

**If no files are present**, VibeTags logs a NOTE during compilation listing exactly which files you can create:

```
[NOTE] VibeTags: No AI config files found — nothing will be generated.
Create one or more of the following files in your project root to opt in:
  .cursorrules
  CLAUDE.md
  .github/copilot-instructions.md
  .cursorignore
  .qwenignore
```

**Teams:** Only commit the config files for the AI tools your team actually uses.

### Other Annotation Processors

VibeTags shares the compiler with Lombok, MapStruct and any other annotation processor. It
returns `false` from `process()`, so it claims nothing another processor needs, and its position
on the processor path does not matter. The one way adding it breaks a build is Maven's processor
path.

**Once `maven-compiler-plugin` has `<annotationProcessorPaths>`, javac runs only what is on that
list.** Processors on the class path stop running. A project whose Lombok runs by discovery
(Lombok as a `provided` dependency and no processor path, the usual setup on JDK 21) loses Lombok
the moment the VibeTags-only snippet from the README is added, and javac reports `cannot find
symbol` on a getter Lombok never wrote. MapStruct fails later and more quietly: its mapper
implementation is never generated. Both were reproduced against Lombok 1.18.42 and MapStruct
1.6.3.

Match what the build already does:

- **The pom already has `<annotationProcessorPaths>`:** add `vibetags-processor` to that list,
  where it is. start.spring.io's Lombok pom declares one list per execution, `default-compile` and
  `default-testCompile`. A list pasted at plugin level beside them is overridden by each
  execution's own, and VibeTags then generates nothing, with the build still green. Add it to
  both executions' lists; the `default-testCompile` one is where test-code guardrails come from.
- **It has none, and its processors run by discovery:** list every processor the sources use
  beside VibeTags. For Lombok and MapStruct, with `lombok-mapstruct-binding` so MapStruct sees
  Lombok's accessors:

```xml
<annotationProcessorPaths>
    <path>
        <groupId>org.projectlombok</groupId>
        <artifactId>lombok</artifactId>
        <version>${lombok.version}</version>
    </path>
    <path>
        <groupId>org.projectlombok</groupId>
        <artifactId>lombok-mapstruct-binding</artifactId>
        <version>${lombok-mapstruct-binding.version}</version>
    </path>
    <path>
        <groupId>org.mapstruct</groupId>
        <artifactId>mapstruct-processor</artifactId>
        <version>${mapstruct.version}</version>
    </path>
    <path>
        <groupId>se.deversity.vibetags</groupId>
        <artifactId>vibetags-processor</artifactId>
        <version>${vibetags.bom.version}</version>
    </path>
</annotationProcessorPaths>
```

- **Or keep discovery:** add `vibetags-processor` as a `provided` dependency instead of a
  processor path. On JDK 23 and later that needs `<proc>full</proc>`, which a project whose Lombok
  runs by discovery on those JDKs already has. Its logging dependencies (SLF4J, Logback) then sit
  on the compile class path too.
- **A parent pom declares the list:** a child's `<annotationProcessorPaths>` replaces the
  inherited one, Lombok included. Write `<annotationProcessorPaths combine.children="append">` in
  the child to add VibeTags to the parent's list.

**Gradle** has no discovery to lose: every processor already sits in the `annotationProcessor`
configuration, and VibeTags goes there too. A processor on `compileOnly` alone does not run, with
or without VibeTags.

**When a processor was dropped, VibeTags says so.** If the sources use a peer's annotation and
that peer's processor is not on the compilation's processor path, the build prints, at the
annotated element:

```
warning: VibeTags: @lombok.Data needs the Lombok annotation processor, which this compilation
did not run. Once maven-compiler-plugin has <annotationProcessorPaths>, javac ignores processors
on the class path: add org.projectlombok:lombok to that list beside vibetags-processor. On Gradle,
add it to the annotationProcessor configuration.
```

Seven processors are recognised: Lombok, MapStruct, Immutables, AutoValue, Dagger, RecordBuilder
and AutoService. A peer the sources do not use is never reported, and neither is one the JVM
itself loaded, which is how Lombok runs as a java agent in the Eclipse IDE. Checked against Maven,
Gradle, ECJ with Lombok's agent, Bazel `java_plugin`s and the Eclipse IDE (4.24, VibeTags on the
factory path, Lombok 1.18.42 as `-javaagent`): silent with the agent, reported without it.

**Strict builds** (`-Xlint:all -Werror`): VibeTags adds no warning of its own. javac's
`processing` lint reports every annotation no processor claims, MapStruct's `@Mapper` and VibeTags'
own annotations alike, so a strict build that runs any processor uses `-Xlint:all,-processing`.

**Tested together.** On 2026-10-19, on JDK 26, one processor path carried VibeTags beside Lombok
1.18.42, MapStruct 1.6.3 with `lombok-mapstruct-binding` 0.2.0, Immutables 2.11.6, AutoValue
1.11.0, Dagger 2.57.2, RecordBuilder 47, AutoService 1.1.1, Hibernate's `hibernate-processor`
7.1.4.Final and Spring Boot's configuration processor 3.5.6, under
`-Xlint:all,-processing,-classfile -Werror`. Every processor generated its output and VibeTags
wrote its files. CI builds the Lombok and MapStruct case on every push:
[`examples/processor-compat/`](examples/processor-compat/).

### Troubleshooting: Nothing Was Generated

The build says `BUILD SUCCESS`, an opted-in file exists, and it is still empty. The first two
known causes are silent, and both turned up in real consumer projects, so check them first.

**1. JDK 23+ only runs annotation processors that are explicitly configured.**

Since JDK 23, `javac` no longer picks up annotation processors found on the class path. A pom
that declares `vibetags-processor` as an ordinary (or `provided`) dependency compiles cleanly
on JDK 23+ and generates nothing: no error, no warning, no files.

The recommended setup is explicit and therefore unaffected: `<annotationProcessorPaths>` on
Maven (as shown in the [README](README.md)), the `annotationProcessor` configuration on
Gradle. If the processor must stay on the class path, restore processing with:

```xml
<plugin>
    <groupId>org.apache.maven.plugins</groupId>
    <artifactId>maven-compiler-plugin</artifactId>
    <configuration>
        <proc>full</proc>
    </configuration>
</plugin>
```

**2. A build with nothing to compile never starts `javac`.**

VibeTags runs inside the compiler. An incremental `mvn compile` with no changed sources skips
`javac` entirely, so a platform file you just opted in stays empty even though the build is
green. The same applies to opting out and to verifying a regeneration: the change only shows
once `javac` actually runs.

Force one real compile after changing the opt-in set:

```bash
mvn clean compile      # or touch any source file, then compile
```

**3. The file was created as UTF-16.**

Windows PowerShell 5.1's `echo "" > CLAUDE.md` writes UTF-16 with a byte order mark, and VibeTags
reads and writes UTF-8. The file is left exactly as it is, and every build warns
`Failed to write AI rules file: ... - it is saved as UTF-16LE, and VibeTags reads and writes
UTF-8. Re-save it as UTF-8 and rebuild`. Re-save it as UTF-8 in your editor, or create opt-in
files with `New-Item CLAUDE.md` or PowerShell 7, which write UTF-8. A file in another legacy
encoding gets the same warning with `it is not valid UTF-8`.

**4. The processor path sits inside an `<execution>`.**

A pom generated by start.spring.io declares `<annotationProcessorPaths>` inside the
`default-compile` and `default-testCompile` executions. A VibeTags list added at plugin level is
overridden by those, so VibeTags never runs and the build stays green. Add `vibetags-processor`
to each execution's list instead: [Other Annotation Processors](#other-annotation-processors).

**Still empty?** Read `vibetags.log`. Every skipped write is a `write.skip` event carrying a
`reason=`, and compiling with `-Avibetags.log.level=DEBUG` records the full decision path
(see [Logging Configuration](#logging-configuration)).

### 🧩 Granular Rules (Cursor, Trae, Zoo Code)

For modern AI IDEs like **Cursor** and **Trae**, VibeTags supports a granular rule system. Instead of one giant configuration file, VibeTags generates specific files for each annotated element.

- **Scoping**: Each rule is automatically scoped via `globs`. A rule for `OrderService` will only apply when the AI is working on `OrderService.java`.
- **Triggers**: Uses YAML front-matter (`.mdc` for Cursor, `.md` for Trae) to help the AI understand exactly when to apply each rule.
- **Cleanup**: VibeTags automatically cleans up "orphaned" rule files in these directories if you remove the corresponding annotations from your source code.

**Enable this mode** by creating the target directories:
```bash
mkdir -p .cursor/rules
mkdir -p .trae/rules
mkdir -p .roo/rules
```

### 🤖 Qwen Configuration

VibeTags generates comprehensive Qwen configuration files:

**QWEN.md** - Main project context file:
```markdown
# PROJECT CONTEXT
## LOCKED FILES (DO NOT EDIT)
* `com.example.PaymentProcessor` — Reason here

## CONTEXTUAL RULES
* `com.example.StringParser`
  * Focus: Optimize for memory usage
  * Avoid: java.util.regex, String.split()

## 🛡️ MANDATORY SECURITY AUDITS
* `com.example.DatabaseConnector`
  - Required Checks: SQL Injection, Thread Safety

## IGNORED ELEMENTS
* `com.example.GeneratedMetadata`
```

**.qwen/commands/refactor.md** - Custom `/refactor` command for code refactoring. Written only when
the file already exists: `QWEN.md` alone no longer creates it (#655). Text outside the VibeTags
markers, such as your own YAML front matter, is kept.

**.qwen/rules/*.md** - One rule file per annotated class, loaded when a matching file is read or edited.
With the directory present, `QWEN.md` keeps the safety guardrails and an index of the rest. Qwen Code
loads the directory only in a workspace you have trusted.

**.qwenignore** - Glob patterns for files to exclude from Qwen's context

VibeTags does not write `.qwen/settings.json`. It is Qwen Code's own project settings file (MCP
servers, model, permissions), and `QWEN.md` loads without it. Earlier versions overwrote it
whenever `QWEN.md` was opted in (#650); a copy left behind by one of those versions is not deleted
and is safe to remove, since none of its keys is a setting Qwen Code reads.

### 🌐 llms.txt Standard

VibeTags generates two files following the [llms.txt standard](https://llmstxt.org/) — a format that lets AI agents quickly discover and consume project rules without parsing messy HTML or bloating the context window.

| File | Role | Best for |
|---|---|---|
| `llms.txt` | **The Map** — concise directory, one bullet per rule | Agents you point at it by hand; the standard names it as a website index |
| `llms-full.txt` | **The Book** — fully expanded reference with all details | **Deprecated** (#1071): no tool documents reading it, and the standard never names it; VibeTags stops writing it in the next major version |

Both files follow the standard hierarchy: `# ProjectName` (H1), `> summary blockquote`, informational text, and `## Section` resource groups.

**Opt in** by creating the files:

```bash
touch llms.txt
mvn compile
```

`llms-full.txt` still works as an opt-in, but every build that has it prints a deprecation warning
naming `llms.txt` as the replacement ([PLATFORMS.md](docs/PLATFORMS.md#deprecated-outputs)).

**Sample `llms.txt` output:**

```markdown
# My Project

> AI guardrail rules generated from source annotations by VibeTags.

AI tools reading this file should respect the guardrails defined below.

## Locked Files
- [PaymentProcessor](com.example.payment.PaymentProcessor): Tied to legacy database schema v2.3

## Contextual Rules
- [StringParser](com.example.utils.StringParser): Focus — Optimize for memory usage. Avoid — java.util.regex, String.split()

## Security Audit Requirements
- [DatabaseConnector](com.example.database.DatabaseConnector): check for SQL Injection, Thread Safety issues

## Ignored Elements
- [GeneratedMetadata](com.example.internal.GeneratedMetadata): excluded from AI context
```

**Setting the project name:** Pass `-Avibetags.project=MyProjectName` to the compiler (Maven: `<compilerArg>`, Gradle: `annotationProcessorArgs`) to set the `# H1` title in both files. Defaults to `"This Project"`.

### ⚠️ Orphaned Annotation Warnings

If you use a VibeTags annotation (like `@AIIgnore`) but haven't created the recommended standalone file for an active service, the compiler will issue a **WARNING** to guide you:

`[WARNING] VibeTags: @AIIgnore used but .cursorignore is missing for Cursor support. Consider creating it.`

`[WARNING] VibeTags: @AIIgnore used but .qwenignore is missing for Qwen support. Consider creating it.`

`[WARNING] VibeTags: @AILocked used but .qwenignore is missing for Qwen support. Consider creating it.`

This helps you ensure your guardrails are correctly positioned without VibeTags forcing files into your project.

### 🛡️ @AIAudit - Continuous Security Auditing

The `@AIAudit` annotation enables continuous security auditing for critical infrastructure. When you tag a class or method with `@AIAudit`, AI assistants will automatically perform security reviews whenever they propose modifications to that code.

#### How It Works

1. **Annotate Critical Code**: Add `@AIAudit` with specific vulnerability checks
2. **Compile**: The annotation processor generates audit requirements
3. **AI Self-Audits**: When AI assistants modify tagged code, they must check for listed vulnerabilities

#### Example Usage

```java
@AIAudit(checkFor = {"SQL Injection", "Thread Safety issues"})
public class DatabaseConnector {
    // Database connection and query handling code
}
```

#### Generated Output by Platform

**Cursor (.cursorrules):**
```markdown
## 🛡️ MANDATORY SECURITY AUDITS
* `com.example.database.DatabaseConnector`
  - Required Checks: SQL Injection, Thread Safety issues
```

**Claude (CLAUDE.md):**
```xml
<audit_requirements>
  <file path="com.example.database.DatabaseConnector">
    <vulnerability_check>SQL Injection</vulnerability_check>
    <vulnerability_check>Thread Safety issues</vulnerability_check>
  </file>
</audit_requirements>
```

**Gemini (GEMINI.md):**
```markdown
# CONTINUOUS AUDIT REQUIREMENTS
File: `com.example.database.DatabaseConnector`
Critical Vulnerabilities to Prevent:
- SQL Injection
- Thread Safety issues
```

**Codex CLI (AGENTS.md):**

> **`AGENTS.md` is generated only when it is the sole AI config file in the project.** It is
> the most widely read agent-instructions file there is (Codex, Amp, OpenCode, Jules, Factory
> Droid, Devin, Ona, Mistral Vibe and Pi read it, and so do Cursor, Windsurf, Gemini CLI, Qwen,
> Zoo Code, Zed, Kilo, Warp and Copilot's coding agent alongside their own files), and it is also
> the file people most often hand-write. VibeTags will not overwrite your prose, so if any
> other AI config file exists it leaves `AGENTS.md` alone entirely.
>
> **To have VibeTags maintain it anyway, mark the region once by hand:**
>
> ```markdown
> # Our project
> Whatever you have already written stays here, untouched.
>
> <!-- VIBETAGS-START -->
> <!-- VIBETAGS-END -->
> ```
>
> From the next compile on, VibeTags owns what is between those two markers and nothing else
> in the file. This is the only way to get generated guardrails into `AGENTS.md` in a project
> that also uses Claude, Cursor or any other platform, and it matters most for the agents in
> the first group above, which read no other file VibeTags writes.

```markdown
## 🛡️ MANDATORY SECURITY AUDITS
* `com.example.database.DatabaseConnector`
  - Required Checks: SQL Injection, Thread Safety issues
```

**Qwen (QWEN.md):**
```markdown
## 🛡️ MANDATORY SECURITY AUDITS
When proposing edits or writing code for the following files, you MUST perform a security review. Explicitly state that you have audited the changes for the listed vulnerabilities.

* `com.example.database.DatabaseConnector`
  - Required Checks: SQL Injection, Thread Safety issues
```

#### Common Vulnerability Checks

- SQL Injection
- Thread Safety issues
- XSS (Cross-Site Scripting)
- CSRF (Cross-Site Request Forgery)
- Command Injection
- Path Traversal
- Insecure Deserialization
- Authentication Bypass

### ✏️ @AIDraft - Requesting AI Implementations

The `@AIDraft` annotation allows you to mark specific classes or methods as drafts that require implementation. This surfaces actionable instructions directly to AI assistants in their respective configuration formats.

#### Example Usage

```java
@AIDraft(instructions = "Implement email sending via SMTP and push notifications via FCM. Ensure retry logic and rate limiting are applied.")
public class NotificationService {
    public void sendNotification(String userId, String message) {
        // AI will implement this based on instructions above
    }
}
```

#### Generated Output (Cursor .cursorrules)
```markdown
## 📝 IMPLEMENTATION TASKS (TODO)
* `com.example.NotificationService` - Task: Implement email sending via SMTP and push notifications via FCM. Ensure retry logic and rate limiting are applied.
```

### ⚠️ Smart Validation Warnings

VibeTags performs smart validation during compilation to ensure your guardrails are consistent. If it detects a contradiction or a missing configuration, it will issue a `WARNING` but will not break your build.

#### Contradictory Annotations
If you use both `@AIDraft` (implement this) and `@AILocked` (do not touch this) on the same element, VibeTags will warn you:
`[WARNING] VibeTags: com.example.MyClass is annotated with both @AIDraft and @AILocked. This is contradictory.`

#### Empty Audits
If you use `@AIAudit` without providing any items to check for, VibeTags will warn you:
`[WARNING] VibeTags: @AIAudit on com.example.MyClass has no 'checkFor' items list. It will be ignored.`

#### Redundant Privacy Annotations
If you use `@AIPrivacy` on an element that is already annotated with `@AIIgnore`, VibeTags will warn you — `@AIIgnore` already excludes the element from AI context entirely, making `@AIPrivacy` redundant:
`[WARNING] VibeTags: com.example.MyField is annotated with both @AIPrivacy and @AIIgnore. @AIIgnore already excludes the element from AI context; @AIPrivacy is redundant.`

#### Contradictory Contract Annotations
If you use `@AIContract` (signature frozen but logic can change) alongside `@AIDraft` (please implement this), VibeTags will warn you:
`[WARNING] VibeTags: com.example.PaymentGateway.charge is annotated with both @AIContract and @AIDraft. @AIContract freezes the signature, but @AIDraft implies the element is not yet implemented. Remove one of the two annotations.`

If you use `@AIContract` alongside `@AILocked` (no changes at all), VibeTags will warn about the overlapping intent:
`[WARNING] VibeTags: com.example.LegacyApi.process is annotated with both @AIContract and @AILocked. @AILocked prohibits all modifications; @AIContract permits internal-logic changes. Consider using only @AILocked if no changes at all are intended.`

#### Contradictory Test-Driven Annotations
If you use `@AITestDriven` on an element that is also annotated with `@AIIgnore`, VibeTags will warn you — an ignored element is excluded from AI context entirely, so test enforcement cannot apply:
`[WARNING] VibeTags: com.example.OrderService.processPayment is annotated with both @AITestDriven and @AIIgnore. @AIIgnore excludes the element from AI context entirely; @AITestDriven cannot enforce test coverage on an ignored element. Remove one of the two annotations.`

If you use `@AITestDriven` on an element that is also annotated with `@AILocked`, VibeTags will warn about the conflicting intent — `@AILocked` prohibits all changes while `@AITestDriven` permits changes when tests are provided:
`[WARNING] VibeTags: com.example.LegacyService.compute is annotated with both @AITestDriven and @AILocked. @AILocked prohibits all modifications; @AITestDriven permits changes only when tests are updated. Consider using only @AILocked if no changes at all are intended.`

#### Invalid Coverage Goal
If you use `@AITestDriven` with a `coverageGoal` outside the valid 0-100 range, VibeTags will warn you:
`[WARNING] VibeTags: @AITestDriven on com.example.Service.method has an invalid coverageGoal (150). Value must be between 0 and 100 (inclusive).`

#### @AILegacyBridge and @AIDraft Contradiction
Compatibility bridges should not be actively drafted or structurally modified:
`[WARNING] VibeTags: com.example.OldBridge is annotated with both @AILegacyBridge and @AIDraft; compatibility bridges should not be actively drafted or structurally modified.`

#### @AIPublicAPI and @AILocked Redundancy
Since `@AILocked` completely prohibits changes, public API checks are redundant:
`[WARNING] VibeTags: com.example.PublicController is annotated with both @AIPublicAPI and @AILocked; @AILocked already completely prohibits modifications, making public API rules redundant.`

#### @AIParallelTests and @AILocked Redundancy
Since `@AILocked` completely prohibits changes, parallel test rules are redundant:
`[WARNING] VibeTags: com.example.MyTest is annotated with both @AIParallelTests and @AILocked; @AILocked already completely prohibits modifications, making test-driven specifications redundant.`

#### @AISchemaSafe and @AIIgnore Redundancy
Since `@AIIgnore` completely excludes the class, DB schema rules are redundant:
`[WARNING] VibeTags: com.example.UserEntity is annotated with both @AISchemaSafe and @AIIgnore; ignore already completely excludes this element from AI context.`

#### @AIStrictClasspath and @AILocked Redundancy
Since `@AILocked` completely prohibits changes, classpath restriction checks are redundant:
`[WARNING] VibeTags: com.example.Utils is annotated with both @AIStrictClasspath and @AILocked; locked elements already completely prohibit changes.`

#### @AIArchitecture Configuration Check
Using `@AIArchitecture` with no configured layers is a no-op:
`[WARNING] VibeTags: com.example.DomainEntity is annotated with @AIArchitecture but has no configured 'belongsTo' or 'cannotReference' attributes.`

### 📜 @AIContract - Freezing Public API Signatures

The `@AIContract` annotation draws a hard line between **interface** and **implementation**. It tells AI assistants: *"You're welcome to change what happens inside this method — replace the algorithm, swap the data source, optimize the logic — but you must leave the method name, parameter types, parameter order, return type, and checked exceptions exactly as they are."*

#### Why it's needed

AI assistants often try to be helpful in ways that introduce breaking changes. When asked to optimize `calculateTax(double amount, String zipCode)`, an AI might decide `BigDecimal` is more appropriate than `double` and change the signature. For isolated private methods that's fine. For a method that's part of a public API contract shared with three other microservices, it's a deployment incident.

#### Rules of Engagement

When an element is annotated with `@AIContract`, the AI is instructed to respect:

1. **Signature Freeze** — method name, parameter types, parameter order, and return type are off-limits
2. **Exception Integrity** — no new checked exceptions that weren't already declared
3. **Behavioral Consistency** — if the contract says "returns a sorted list", the AI can change the sorting algorithm but cannot return an unsorted `Set`

#### Example Usage

```java
public class PricingService {

    /**
     * Signature pinned by OpenAPI v2 contract shared with checkout-service and mobile-app.
     * Internal pricing algorithm can be freely replaced (rule engine, ML model, lookup table).
     */
    @AIContract(reason = "Signature locked by OpenAPI v2 contract. checkout-service and mobile-app bind to this exact signature.")
    @AIPerformance(constraint = "Must complete in <5ms p99. Called on every cart update.")
    public double calculatePrice(String productId, int quantity, String customerId) {
        return 0.0; // AI can implement/optimize this freely
    }
}
```

**What the AI is ALLOWED to do:**
```java
// ✅ Internal logic replaced entirely — signature identical
public double calculatePrice(String productId, int quantity, String customerId) {
    PriceRule rule = ruleEngine.evaluate(productId, customerId);
    return rule.apply(quantity);
}
```

**What the AI is FORBIDDEN from doing:**
```java
// ❌ Changed double → BigDecimal and String → ProductId
public BigDecimal calculatePrice(ProductId productId, int quantity, CustomerId customerId) { ... }
```

#### Generated Output by Platform

**Cursor (.cursorrules):**
```markdown
## 🔐 CONTRACT-FROZEN SIGNATURES
The following elements have contract-frozen public signatures. You MAY change internal implementation logic, but MUST NOT modify method names, parameter types, parameter order, return types, or checked exceptions.

* `com.example.PricingService.calculatePrice` - Signature locked by OpenAPI v2 contract.
```

**Claude (CLAUDE.md):**
```xml
<contract_signatures>
  <element path="com.example.PricingService.calculatePrice">
    <reason>Signature locked by OpenAPI v2 contract.</reason>
  </element>
</contract_signatures>
<rule>You may refactor the internal logic of elements listed in <contract_signatures>, but you MUST NOT change their public signatures: method names, parameter types, parameter order, return types, or checked exceptions.</rule>
```

#### Best Use Cases

- **Public APIs / SDKs** — where external users depend on your method signatures
- **Microservice contracts** — where signatures are shared via OpenAPI specs or Protobuf definitions
- **Legacy bridges** — where modern code talks to older systems that expect exact data shapes
- **Framework-wired methods** — where Spring, Dagger, or another framework locates methods by exact signature

### 🧪 @AITestDriven - Test-Driven AI Requirements

The `@AITestDriven` annotation is the **accountability officer** of the VibeTags suite. It transforms the AI from a simple code generator into a disciplined engineer that follows a strict Red-Green-Refactor workflow.

When an AI tool scans a project and encounters this tag, it must treat the test suite as an immutable part of the "Definition of Done." Changes without tests are considered incomplete and must not be proposed.

#### How It Works: The Enforcement Loop

1. **Context Mapping** — The AI identifies the associated test class (via naming convention or explicit `testLocation`).
2. **Requirement Analysis** — Before implementing, the AI reads the existing tests to understand expected behavior.
3. **Synchronous Update** — New logic and new test cases are generated in a single pass. If the logic changes, the tests must reflect the new expected behavior.
4. **Regression Check** — The AI verifies its changes do not break existing tests; if they do, it must fix the logic or explain why the test contract needs to evolve.

#### Annotation Attributes

| Attribute | Type | Default | Description |
|---|---|---|---|
| `testLocation` | `String` | `""` | Explicit path to the test file when it doesn't follow standard naming (e.g. `src/test/integration/ProcTest.java`). Leave empty for convention-based resolution. |
| `coverageGoal` | `int` | `100` | Minimum statement-coverage percentage the AI must achieve in generated or updated tests. |
| `framework` | `Framework[]` | `{JUNIT_5}` | Testing frameworks the AI must use. Multiple values may be combined (e.g. `{JUNIT_5, MOCKITO}`). |
| `mockPolicy` | `String` | `""` | Instruction describing how external dependencies should be handled (e.g. `"Always mock external APIs"`, `"Use H2 for database tests"`). |

**Available frameworks:** `JUNIT_5`, `JUNIT_4`, `TESTNG`, `MOCKITO`, `ASSERTJ`, `SPOCK`, `NONE`

#### Example Usage

```java
public class OrderService {

    /**
     * Discount engine — the logic here evolves frequently as business rules change.
     * Every change MUST be accompanied by a full test update.
     */
    @AIDraft(instructions = "Implement discount calculation: percentage, fixed amount, BOGO, tiered.")
    @AITestDriven(
        coverageGoal = 100,
        framework = {AITestDriven.Framework.JUNIT_5, AITestDriven.Framework.ASSERTJ},
        mockPolicy = "Use fixed prices — no external pricing calls in unit tests"
    )
    public double calculateDiscount(String orderId, String discountCode) {
        return 0.0; // AI implements this, but must also provide the tests
    }

    /**
     * Order status state machine — complex workflow that must stay fully tested.
     */
    @AITestDriven(
        coverageGoal = 95,
        framework = {AITestDriven.Framework.JUNIT_5, AITestDriven.Framework.MOCKITO},
        testLocation = "src/test/java/com/example/service/OrderServiceTest.java",
        mockPolicy = "Mock OrderRepository and EventPublisher; use real state machine logic"
    )
    public String updateOrderStatus(String orderId, String newStatus) {
        return "CREATED";
    }
}
```

#### Generated Output by Platform

**Cursor (.cursorrules):**
```markdown
## 🧪 TEST-DRIVEN REQUIREMENTS
The following elements require a corresponding test update whenever their logic is modified.
AI MUST NOT propose changes to these elements without also providing the matching test code.

* `com.example.service.OrderService.calculateDiscount` - Coverage goal: 100%. Framework: JUNIT_5, ASSERTJ. Mock policy: Use fixed prices — no external pricing calls in unit tests.
* `com.example.service.OrderService.updateOrderStatus` - Coverage goal: 95%. Framework: JUNIT_5, MOCKITO. Test file: src/test/java/com/example/service/OrderServiceTest.java.
```

**Claude (CLAUDE.md):**
```xml
<test_driven_requirements>
  <element path="com.example.service.OrderService.calculateDiscount">
    <coverage_goal>100</coverage_goal>
    <frameworks>JUNIT_5, ASSERTJ</frameworks>
    <mock_policy>Use fixed prices — no external pricing calls in unit tests</mock_policy>
  </element>
  <element path="com.example.service.OrderService.updateOrderStatus">
    <coverage_goal>95</coverage_goal>
    <frameworks>JUNIT_5, MOCKITO</frameworks>
    <test_location>src/test/java/com/example/service/OrderServiceTest.java</test_location>
    <mock_policy>Mock OrderRepository and EventPublisher; use real state machine logic</mock_policy>
  </element>
</test_driven_requirements>
<rule>For any element listed in <test_driven_requirements>, you MUST provide both the implementation change AND the corresponding test code update in a single response. Changes without tests are incomplete and must not be proposed.</rule>
```

#### Compile-time Validation

`@AITestDriven` has three dedicated compile-time checks:

- **`@AITestDriven` + `@AIIgnore`** — contradictory. The element is excluded from AI context, so enforcing test coverage on it is impossible. Remove one of the two.
  `[WARNING] VibeTags: com.example.OrderService.processPayment is annotated with both @AITestDriven and @AIIgnore. @AIIgnore excludes the element from AI context entirely; @AITestDriven cannot enforce test coverage on an ignored element. Remove one of the two annotations.`

- **`@AITestDriven` + `@AILocked`** — contradictory. `@AILocked` prohibits all changes; `@AITestDriven` permits changes when tests are provided. Use only `@AILocked` if no changes are intended.
  `[WARNING] VibeTags: com.example.LegacyService.compute is annotated with both @AITestDriven and @AILocked. @AILocked prohibits all modifications; @AITestDriven permits changes only when tests are updated. Consider using only @AILocked if no changes at all are intended.`

- **`@AITestDriven` with invalid `coverageGoal`** — `coverageGoal` must be between 0 and 100 inclusive.
  `[WARNING] VibeTags: @AITestDriven on com.example.Service.method has an invalid coverageGoal (150). Value must be between 0 and 100 (inclusive).`

#### Best Use Cases

- **Business logic** — discount engines, pricing algorithms, order state machines that change often
- **Security-sensitive operations** — payment processing, authentication flows where regressions are costly
- **Draft implementations** — combine with `@AIDraft` to ensure the AI writes both the implementation and its tests in one shot
- **Core algorithms** — pair with `@AICore` when well-tested stability is critical
- **API surface evolution** — ensure any behavioral change is validated by tests before it reaches production

### 🆕 New in v0.9.8: Five Design-Intent Annotations

VibeTags v0.9.8 adds five annotations that capture *design intent* rather than process rules — they tell the AI what an element **is** so it cannot accidentally undo a property the team relies on.

#### 🧵 `@AIThreadSafe(strategy)`

Declares that the annotated class or method is explicitly designed to be thread-safe and names the strategy. Different from `@AIAudit` (which says "check for bugs") — this preserves a design invariant.

```java
@AIThreadSafe(strategy = AIThreadSafe.Strategy.LOCK_FREE,
              note = "Backed by ConcurrentHashMap; do not introduce a synchronized block on the cache map.")
public class SessionCache { ... }
```

Strategies: `SYNCHRONIZED`, `LOCK_FREE`, `IMMUTABLE`, `THREAD_LOCAL`, `OTHER`. Generated guidance: *"This class is explicitly designed as thread-safe via [strategy]. Any modification must preserve that guarantee and document its synchronization reasoning."*

#### ❄️ `@AIImmutable`

Declares a class immutable. Stronger than `@AIContext(avoids = "mutable state")` because it is a first-class intent. The processor warns at compile time when an `@AIImmutable` class declares a non-final, non-static instance field.

```java
@AIImmutable(note = "Used by every test runner; safe to share across threads.")
public final class AsyncTestConfig {
    private final int timeoutMs;
    public AsyncTestConfig(int timeoutMs) { this.timeoutMs = timeoutMs; }
}
```

#### ⚠️ `@AIDeprecated(replacedBy, migrationGuide, deadline)`

Richer than Java's `@Deprecated`. Where `@AILocked` preserves an element, `@AIDeprecated` actively routes AI toward killing it — the AI is told to suggest migrating callers to `replacedBy` rather than extending the deprecated element.

```java
@AIDeprecated(
    replacedBy = "com.example.payment.PaymentProcessor",
    migrationGuide = "Switch callers to PaymentProcessor.charge(); the new API uses Money instead of double.",
    deadline = "v2.0 (2026-Q4)")
public class OldPaymentApi { ... }
```

Generated guidance: *"Do not extend this element. Suggest migration to [replacedBy] for any caller. Scheduled for removal in [deadline]."*

#### 📡 `@AIObservability(metrics, traces, logs)`

Marks code with instrumentation that downstream dashboards/alerts depend on. AI assistants often delete metric counters or trace spans when refactoring surrounding code; this annotation makes the cost explicit.

```java
@AIObservability(
    metrics = {"orders.placed.total", "orders.placed.failed"},
    traces  = {"order.place"},
    logs    = {"OrderPlaced", "OrderPlacementFailed"},
    note    = "Watched by the Orders SLO dashboard.")
public void recordOrderPlaced(String orderId, boolean success) { ... }
```

#### 📜 `@AIRegulation(standard, clause, description)`

Ties code to a specific compliance requirement. Stronger than `@AIAudit` because it names the exact article. Generated guidance: *"This element implements [standard] [clause]. Any change must document its compliance impact and must not weaken the requirement."*

```java
@AIRegulation(standard = "GDPR", clause = "Art. 17",
              description = "Right to erasure — deletes all PII for the given user.")
public void deleteAllUserData(String userId) { ... }
```

#### Validation warnings for the v0.9.8 annotations

- `@AIImmutable` on a type with a non-final, non-static instance field — violates the immutability declaration
- `@AIDeprecated` + `@AILocked` — contradictory (locked preserves; deprecated routes callers away)
- `@AIThreadSafe(IMMUTABLE)` + `@AIImmutable` — redundant; `@AIImmutable` already implies thread-safety
- `@AIObservability` with no metrics, traces, or logs — no-op; nothing to preserve
- `@AIRegulation` with a blank `standard` — required attribute missing

### 🛡️ New in v0.9.8 (continued): Nine Platform Guardrail Annotations

In addition to design-intent specifications, v0.9.8 introduces nine platform-wide guardrails to prevent AI tools from breaking test isolation, refactoring compatibility bridges, or violating architectural boundaries.

#### 🧪 `@AIParallelTests`

Mandates strict test isolation in test generation and execution. AI assistants must avoid shared mutable state, specific execution orders, or static/resource contention (ports, DB rows).

```java
@AIParallelTests
public class ParallelTestSettings {
    public static final int THREAD_COUNT = 4;
}
```

Generated guidance: *"AI-generated or modified tests for this element must remain strictly isolated. Shared mutable state, execution order dependencies, or resource conflicts are strictly prohibited."*

#### 🌉 `@AILegacyBridge`

Protects legacy compatibility/helper bridges from unnecessary modernization or refactoring. Instructs AI assistants that the class works around a quirk or bug in upstream dependencies and its structural patterns must be left as-is, modifying only internal business logic.

```java
@AILegacyBridge
public class LegacyBridgeService {
    public String adaptLegacyCall(String key, String value) {
        return "KEY=" + key + ";VAL=" + value;
    }
}
```

Generated guidance: *"This class is a legacy compatibility bridge. Do not modernize or refactor its structural pattern. Modify internal business logic only if explicitly requested."*

#### 🧱 `@AIArchitecture(belongsTo, cannotReference)`

Defines architectural boundaries and package layering rules. The processor checks and warns at compile time if an architectural boundary is crossed.

```java
@AIArchitecture(belongsTo = "domain", cannotReference = {"infrastructure", "ui"})
public class LayeredDomainService {
    public void processCoreDomainLogic() { }
}
```

Generated guidance: *"This class belongs to the '[belongsTo]' layer. Any modification or implementation MUST NOT import, reference, or depend on classes in forbidden layers: [cannotReference]."*

#### 🌐 `@AIPublicAPI`

Exposes a public API surface and demands complete backwards-compatibility.

```java
@AIPublicAPI
public class PublicPaymentController {
    public String executeExternalPayment(String paymentToken, double amount) {
        return "SUCCESS";
    }
}
```

Generated guidance: *"This element is a public API. Any change must be strictly additive. Do not remove, rename, or modify signatures, checked exceptions, or serialization formats."*

#### 🛡️ `@AIStrictExceptions`

Enforces precise, robust exception handling. AI assistants must not catch or throw generic exceptions like `Exception`, `Throwable`, or `RuntimeException`.

```java
@AIStrictExceptions
public class TransactionalPaymentService {
    public void processTransaction(String accountId, double amount) throws IllegalArgumentException {
        if (accountId == null) throw new IllegalArgumentException("Account ID required");
    }
}
```

Generated guidance: *"Exceptions thrown or caught must be highly specific. Swallow-all catch blocks, throwing generic Exceptions/Throwables, or losing root cause stack traces are strictly prohibited."*

#### 📐 `@AIStrictTypes`

Prohibits loose typing (like `Object`, generic maps, or raw types) where well-defined, strongly-typed domain entities should be used.

```java
@AIStrictTypes
public class PaymentDetails {
    private final String accountHolder;
    private final BigDecimal amount;

    public PaymentDetails(String accountHolder, BigDecimal amount) {
        this.accountHolder = accountHolder;
        this.amount = amount;
    }
}
```

Generated guidance: *"Avoid loose typing (e.g. Object, raw types, or generic Map<String, Object>). Use well-defined, strongly-typed domain models and high-precision types."*

#### 🗣️ `@AIInternationalized`

Prohibits hardcoding of user-facing strings or messages, mandating i18n bundle message keys.

```java
@AIInternationalized
public class I18nMessageHelper {
    private final ResourceBundle messages;
    public I18nMessageHelper(Locale locale) {
        this.messages = ResourceBundle.getBundle("messages", locale);
    }
}
```

Generated guidance: *"All user-visible strings, messages, labels, or errors must be resolved via localization resource bundles. Hardcoding strings is strictly prohibited."*

#### 📦 `@AIStrictClasspath`

Prevents dependency bloat by restricting imports to standard JDK and existing classpath libraries. Prohibits dynamic class loading or runtime reflection hacks.

```java
@AIStrictClasspath
public class StrictUtility {
    public static String computeSecureHash(String input) {
        return String.valueOf(input.hashCode());
    }
}
```

Generated guidance: *"Dependencies are strictly constrained. Do not introduce new third-party imports, dynamic class loading, custom classloaders, or reflection hacks."*

#### 🗄️ `@AISchemaSafe`

Protects database entities and persistent schemas. Forbids destructive changes, dropping tables/columns, or breaking serialization/DTO backward compatibility.

```java
@AISchemaSafe
public class UserEntity {
    private final String userId;
    private final String emailAddress;

    public UserEntity(String userId, String emailAddress) {
        this.userId = userId;
        this.emailAddress = emailAddress;
    }
}
```

Generated guidance: *"Guarantees schema and serialization safety. Destructive modifications (dropping columns/tables, changing field names, or breaking serialization schemas) are strictly prohibited."*

#### ♻️ `@AIIdempotent`

Declares that the annotated method or type guarantees idempotency — calling it multiple times must produce the same result as calling it once. AI assistants must never introduce side effects (such as unconditional inserts or non-idempotent state mutations) that would break this guarantee.

```java
public class GdprService {
    @AIIdempotent(reason = "Deleting a user's data multiple times must produce the same result — must not throw on second invocation.")
    public void deleteAllUserData(String userId) {
        // idempotent delete — safe to re-call
    }
}
```

Generated guidance: *"Idempotency guaranteed. Multiple invocations must produce the same result as one. Never introduce side effects that cause repeated invocations to produce different results."*

#### 🚩 `@AIFeatureFlag(flag, defaultValue)`

Marks code gated behind a feature flag. AI assistants must preserve the flag check and never assume the flag is always active when refactoring.

```java
@AIFeatureFlag(flag = "checkout.new-payment-flow", defaultValue = false)
public void processWithNewFlow(Order order) { ... }
```

Generated guidance: *"This element is gated behind a feature flag. Do not assume the flag is always active. Preserve the flag check."*

#### 🔐 `@AISecure(aspect)`

Marks security-critical code. AI must never weaken security properties (authentication, encryption, input validation, …) and must flag every change for security review.

```java
@AISecure(aspect = "authentication")
public boolean verifyToken(String jwt) { ... }
```

Generated guidance: *"Security-critical. AI must not weaken security properties. Any change must be reviewed for security impact."*

### 🆕 New in v0.9.9: Twelve Precision Guardrail Annotations

v0.9.9 extends the set to 39 annotations with element-precise guardrails — including the first two annotations that target **method parameters** (`@AIInputSanitized`, `@AISecureLogging`).

#### 🚫 `@AICallersOnly(value)`

Restricts who may invoke the element. AI must not introduce calls from outside the allowed callers.

```java
@AICallersOnly({"com.example.billing.InvoiceService", "com.example.billing.RefundService"})
public void postLedgerEntry(LedgerEntry entry) { ... }
```

#### 🛡️ `@AISandboxOnly`

Marks sandbox/test-harness code. Production classes must never import or reference it.

#### ⚡ `@AIMemoryBudget(value)`

Declares a strict allocation budget (`ZERO_ALLOCATION`, `NO_AUTOBOXING`, …) on hot-path code. AI must optimize allocations and never introduce per-call garbage.

```java
@AIMemoryBudget(AIMemoryBudget.AllocationPolicy.ZERO_ALLOCATION)
public long checksum(byte[] frame) { ... }
```

#### 🧠 `@AIPure`

The method must remain a pure function: no side effects, no state mutation, deterministic for the same inputs.

#### 🧱 `@AIDomainModel(allow)`

A framework-free domain entity. AI must not import Spring, JPA/Hibernate, Jackson, or other framework packages; explicit exceptions go in `allow`.

#### ❄️ `@AIExtensible(value)`

The type is extended via the declared polymorphic pattern (`STRATEGY_PATTERN`, `VISITOR_PATTERN`, …). AI must implement extensions polymorphically, never by appending branch conditionals.

#### 🚨 `@AIInputSanitized(value)` — *parameter/field*

The annotated parameter or field must pass approved sanitizers (`SQL_INJECTION`, `XSS`, `PATH_TRAVERSAL`, …) before reaching queries or renderers.

```java
public void exportKeys(
        @AIInputSanitized({AIInputSanitized.SanitizerType.PATH_TRAVERSAL}) String filePath) { ... }
```

Parameter entries are rendered with their full element path, e.g. `com.example.KeyStore.exportKeys(java.lang.String)#filePath`.

#### 🔒 `@AISecureLogging(value)` — *field/parameter*

A sensitive value that must never reach logs or stdout unprotected. AI must enforce the masking policy (`OMIT`, `HASH`, `MASK_CREDIT_CARD`, …) in any logging it writes.

```java
public void registerUserSession(
        @AISecureLogging(AISecureLogging.MaskingPolicy.HASH) String passwordRaw) { ... }
```

#### 📋 `@AIExplain(value)`

Any change requires a step-by-step proof of correctness in the PR/walkthrough, scaled to the declared complexity level (`HIGH`, `MEDIUM`, …).

#### 🛠️ `@AIPrototype`

An experimental stub: QA and test constraints are relaxed, but production classes must never import it.

#### 🌅 `@AISunset(jira, replacement)`

Strict deprecation tied to a JIRA ticket. Introducing *new* references is forbidden; AI routes callers to `replacement`.

```java
@AISunset(jira = "PAY-1234", replacement = PaymentProcessorV2.class)
public class LegacyPaymentProcessor { ... }
```

#### 🚧 `@AITemporary(expiresOn, reason)`

A hotfix or stub with an expiration date. The processor warns at compile time when `expiresOn` (`YYYY-MM-DD`) has passed.

```java
@AITemporary(expiresOn = "2026-09-01", reason = "Stub until the upstream rate-limit fix ships.")
public Response retryWithBackoffHack(Request req) { ... }
```

#### Validation warnings for the v0.9.9 annotations

- `@AISunset` + `@AIDraft` — contradictory (sunset elements must not be actively drafted or expanded)
- `@AISunset` with a blank `jira` — required attribute missing
- `@AITemporary` with a blank or unparseable `expiresOn` date — invalid value
- `@AITemporary` whose `expiresOn` date has passed — expired workaround still in the codebase

### 🆕 New in v1.0.0: Five Evidence-Based Annotations

These five were reverse-engineered from guardrails real maintainers wrote **by hand** in 225
open-source `CLAUDE.md` files — a hand-written AI rule is a constraint someone wished they could
express in code, so where one had no annotation, that was a gap in the library. Full evidence,
frequency counts, and the candidates that did *not* make the cut: [`docs/proposals/proposed-annotations.md`](docs/proposals/proposed-annotations.md).

Four of the five close the same structural gap: VibeTags owned the *positive* pole of an axis and
was missing the *negative* one — and an AI reading the **absence** of a tag reliably does the wrong
thing.

#### 🤖 `@AIGenerated(from, regenerateWith, editInstead)`

Machine-generated code whose hand edits are silently overwritten — and, crucially, **where the change
belongs instead**. `@AILocked` can only say "stop", which makes an agent give up or route around the
obstacle; this says "stop, and here is the route". `@AIIgnore` is wrong here in the opposite
direction: an agent must still *read* generated types to understand behaviour, it must only never
*write* them.

```java
@AIGenerated(from = "src/main/resources/openapi/orders.yaml",
             regenerateWith = "mvn generate-sources",
             editInstead = "src/main/resources/openapi/orders.yaml")
public class OrdersApiStub { ... }
```

#### 🧩 `@AILoadBearing(invariant, breaksIf, suppressAudit)`

Code that *looks* wrong, redundant, or over-defensive and is deliberate. Unlike `@AILocked`, edits
are welcome — as long as the stated invariant survives. Naming the concrete failure in `breaksIf` is
what actually stops the tidy-up; `suppressAudit = true` tells scanners the oddity is not a defect.

```java
@AILoadBearing(invariant = "Sessions are never deallocated while the dispatch source is live",
               breaksIf = "Freeing here reintroduces a use-after-free crash under load (#412)",
               suppressAudit = true)
private final List<Session> retained = new ArrayList<>();
```

#### ⛔ `@AIBannedApi(forbidden, useInstead, reason)`

Named APIs that compile at this element but are prohibited there. The constraint is hosted on the
**consumer** and points outward, because the symbols teams actually ban — `java.util.Date`,
`System.out`, a framework's `@Scheduled` — are stdlib or third-party and cannot be annotated at all.

```java
@AIBannedApi(forbidden = {"java.lang.System.out", "java.lang.System.err"},
             useInstead = "the injected org.slf4j.Logger",
             reason = "Console output bypasses structured logging")
public class OrderService { ... }
```

#### 🧵 `@AIThreadAffinity(value, thread, marshalVia, symptomIfViolated)`

Safe on **exactly one** thread — the inverse of `@AIThreadSafe`, which promises safety from any. The
gap between them is a correctness hole, not a documentation nicety: tagging an EDT-pinned method
`@AIThreadSafe` states something false, and leaving it untagged invites "let's move this off the main
thread". An agent asked to make it thread-safe adds a lock, which is precisely the wrong fix.

```java
@AIThreadAffinity(value = AIThreadAffinity.Affinity.NAMED,
                  thread = "Swing EDT",
                  marshalVia = "SwingUtilities.invokeLater",
                  symptomIfViolated = "Silent repaint corruption; no exception on most JDKs")
public void refreshTable() { ... }
```

#### 🔗 `@AIKeepInSync(mirrors, reason, enforcedBy)`

The most-written rule in the whole corpus. This element is duplicated at named sites that must move
together; it is free to change, and the failure mode is a *partial* change that desyncs a mirror no
compiler checks. `enforcedBy` names the parity test if one exists — and its absence tells an agent
the drift will **not** be caught.

```java
@AIKeepInSync(mirrors = {"pom.xml:<version>", "README.md badge", "docs/CHANGELOG.md"},
              reason = "The release version is asserted in three places and drifts silently",
              enforcedBy = "ProjectFactsConsistencyTest")
public static final String VERSION = "1.0.0";
```

Mirrors routinely point outside the compilation unit, so VibeTags can only *name* them — it cannot
verify them the way `@AIImmutable` is checked against final fields.

#### Validation warnings for the v1.0.0 annotations

- `@AIGenerated` + `@AIIgnore` — contradictory; generated code must stay readable
- `@AIGenerated` + `@AIDraft` — contradictory; drafting output that gets overwritten is pointless
- `@AIGenerated` with neither `regenerateWith` nor `editInstead` — a dead end rather than a redirect
- `@AILoadBearing` with a blank `breaksIf` — advisory; the failure mode is what makes the rule stick
- `@AILoadBearing(suppressAudit = true)` + `@AIAudit` — contradictory instructions to the same reviewer
- `@AIBannedApi` with an empty `forbidden[]` — no-op; nothing is banned
- `@AIBannedApi` with a blank `useInstead` — advisory; a ban with no route invites a worse substitute
- `@AIThreadAffinity` + `@AIThreadSafe` — contradictory; opposite claims, so one of them is false
- `@AIThreadAffinity(NAMED)` with a blank `thread` — the required thread is unidentifiable
- `@AIThreadAffinity` with a blank `marshalVia` — advisory; the caller is told "no" with no way to comply
- `@AIKeepInSync` with an empty `mirrors[]` — no-op; nothing is kept in sync
