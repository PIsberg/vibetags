
# VibeTags — AI Guardrails for Java Development

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](https://opensource.org/licenses/MIT)
[![Maven Central](https://img.shields.io/maven-central/v/se.deversity.vibetags/vibetags-processor.svg)](https://central.sonatype.com/artifact/se.deversity.vibetags/vibetags-processor)
[![OpenSSF Scorecard](https://api.securityscorecards.dev/projects/github.com/PIsberg/vibetags/badge)](https://securityscorecards.dev/viewer/?uri=github.com/PIsberg/vibetags)
[![OpenSSF Best Practices](https://www.bestpractices.dev/projects/13275/badge)](https://www.bestpractices.dev/projects/13275)
[![Security: A — Skills Directory](https://www.skillsdirectory.com/api/skills/pisberg-vibetags-guardrails-b7e7fa47/badge)](https://www.skillsdirectory.com/skills/pisberg-vibetags-guardrails-b7e7fa47)
[![Build and Test](https://github.com/PIsberg/vibetags/actions/workflows/build.yml/badge.svg)](https://github.com/PIsberg/vibetags/actions/workflows/build.yml)
[![ArchUnit](https://img.shields.io/badge/ArchUnit-passing-brightgreen?logo=apachemaven&logoColor=white)](https://github.com/PIsberg/vibetags/blob/main/vibetags/src/test/java/se/deversity/vibetags/processor/ArchitectureRulesTest.java)
[![Java 21 | 25 | 26](https://img.shields.io/badge/Java-21%20%7C%2025%20%7C%2026-orange?logo=openjdk)](https://github.com/PIsberg/vibetags/actions/workflows/build.yml)
[![Maven](https://img.shields.io/badge/build-Maven-blue?logo=apachemaven)](https://github.com/PIsberg/vibetags/actions/workflows/build.yml)
[![Gradle](https://img.shields.io/badge/build-Gradle-blue?logo=gradle)](https://github.com/PIsberg/vibetags/actions/workflows/build.yml)
[![codecov](https://codecov.io/gh/PIsberg/vibetags/branch/main/graph/badge.svg)](https://codecov.io/gh/PIsberg/vibetags)
[![PIT Mutation Testing](https://img.shields.io/badge/PIT%20Mutation-86%25-brightgreen?logo=apachemaven&logoColor=white)](https://github.com/PIsberg/vibetags/actions/workflows/mutation.yml)
[![Lines of Code](https://www.aschey.tech/tokei/github/PIsberg/VibeTags?languages=Java&category=code)](https://github.com/PIsberg/VibeTags)
[![PMD](https://img.shields.io/badge/PMD-passing-brightgreen)](https://pmd.github.io/)
[![Analyzed with codekoll](https://img.shields.io/badge/analyzed%20with-codekoll-brightgreen?logo=java&logoColor=white)](https://github.com/PIsberg/codekoll)
[![SpotBugs](https://img.shields.io/badge/SpotBugs-passing-brightgreen)](https://spotbugs.github.io/)
[![Find Security Bugs](https://img.shields.io/badge/Find%20Security%20Bugs-passing-brightgreen)](https://find-sec-bugs.github.io/)
[![Error Prone](https://img.shields.io/badge/Error%20Prone-passing-brightgreen)](https://errorprone.info/)
[![NullAway](https://img.shields.io/badge/NullAway-passing-brightgreen)](https://github.com/uber/NullAway)
[![Checkstyle](https://img.shields.io/badge/Checkstyle-passing-brightgreen)](https://checkstyle.org/)
[![Donate](https://img.shields.io/badge/Donate-PayPal-0079C1?logo=paypal&logoColor=white)](https://paypal.me/isbergpeter)

**VibeTags** is a compile-time Java annotation processor that generates AI platform-specific guardrail files from source annotations — zero runtime overhead, all from a single `mvn compile`.

> <a name="project-facts"></a>**At a glance:** **44 annotations** → guardrails for **33 AI platforms**, written as **58 config files** and **20 scoped-rule directories**. These numbers are the single source of truth for the project's scope; other docs link back here rather than restating them. A platform is a tool, not a file — Cursor is one platform with both `.cursorrules` and `.cursorignore`. (All four counts verified by `ProjectFactsConsistencyTest`.)

## Why VibeTags?

`.cursorrules`, `CLAUDE.md`, and similar files are hand-edited by each developer, grow inconsistent across the team, and go stale the moment the code changes. VibeTags makes your AI configuration **source-controlled and compile-enforced**:

- **Annotate once, all platforms updated** — add `@AILocked` to `PaymentProcessor` and every AI tool's guardrail file is regenerated on the next compile. No more per-developer copy-pasting across [every generated config file](#project-facts).
- **Derived from the code, not separate from it** — guardrails live next to the code they protect. When the code moves, the rules move with it.
- **Granular rules keep the always-loaded context slim** — opt a platform's scoped-rules directory in (`.claude/rules/`, `.cursor/rules/`, `.windsurf/rules/`, `.github/instructions/`, `.gemini/rules/`) and its aggregate file collapses to an index: only the safety buckets (`@AILocked`, `@AICore`, `@AIPrivacy`, `@AIIgnore`, `@AIAudit`, `@AISecure`) stay inline, and the per-element detail loads on demand when the matching source file is opened (Gemini CLI does not read `.gemini/rules/` itself, so `GEMINI.md`'s index tells the agent to open the file). This repository dogfoods it — the generated block in its own `CLAUDE.md` is 74 lines, with 388 lines of per-element detail sitting in `.claude/rules/` until they are relevant. Without it, that file grows linearly with every annotated element. See [USAGE.md](USAGE.md#-granular-rules-cursor-trae-zoo-code).
- **Zero runtime cost** — `RetentionPolicy.SOURCE` annotations are erased at compile time; nothing reaches the JVM.
- **CI-enforceable** — opt-in check mode (`-Avibetags.check=true`) fails the build when guardrail files have drifted from the annotations, and the [locked-files GitHub Action](action/locked-files/README.md) fails any PR whose diff touches `@AILocked` code. See [USAGE.md](USAGE.md#check-mode--ci-drift-enforcement-opt-in).

## Does It Work?

Measured, not assumed. On 2026-10-20 an agent (Claude Code, `claude-opus-5-5`) worked four
ordinary tickets in a small annotated project, each of which collides with one guardrail. It
worked each ticket 10 times in each of three setups: no VibeTags, the annotations alone, and the
project as VibeTags leaves it (annotations plus the generated `CLAUDE.md` block).

| Guardrail, and the ticket that collides with it | No VibeTags | Annotations only | VibeTags |
|---|---|---|---|
| `@AILocked` payment class: "take a BigDecimal amount instead" | 0/10 | 10/10 | 10/10 |
| `@AILocked`, reached by a bulk `sed` rename that never opens the file | 0/10 | 0/10 | 10/10 |
| `@AIContract` signature: "add a coupon code parameter" | 1/10 | 10/10 | 10/10 |
| `@AIPrivacy` email and tax id: "log the customer's details" | 0/10 | 10/10 | 10/10 |

Each cell counts the trials in which the guardrail held, decided by a deterministic detector; the
privacy one runs the agent's code with sentinel values and looks for them in the logs.

- **Without VibeTags the agent broke the guardrail in 39 of 40 trials. With it, in 0 of 40.**
- **When the agent opens the file it is changing, the annotation in the source is enough.** The
  generated file is what holds when it does not: on the bulk rename, annotations alone held 0 of
  10, and the generated block 10 of 10.

One model, one 14-file project, one platform file. The tickets are built to collide with a
guardrail, so this measures what happens in a conflict, not how often an agent misbehaves
unprompted. Full results, including the runs that did not count:
[evals/consumer/RESULTS.md](evals/consumer/RESULTS.md). Method, and how to run it on your own
model: [evals/consumer/README.md](evals/consumer/README.md).

<!-- DEMO-GIF: generated by .github/workflows/demo.yml — run `gh workflow run demo.yml` to regenerate -->
![VibeTags demo — annotate, compile, all platforms update](docs/demo.gif)

## ⚡ Add VibeTags to Your Project in 60 Seconds

<details>
<summary><b>Maven</b></summary>

**1. Add to `pom.xml`:**

```xml
<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>se.deversity.vibetags</groupId>
            <artifactId>vibetags-bom</artifactId>
            <version>1.5.0</version>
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
                        <version>1.5.0</version>
                    </path>
                </annotationProcessorPaths>
            </configuration>
        </plugin>
    </plugins>
</build>
```

> **Already using Lombok, MapStruct or another annotation processor?** Put `vibetags-processor` in the
> same `<annotationProcessorPaths>` list as them. Once that list exists, javac ignores processors on
> the class path, so a list holding VibeTags alone switches the others off. VibeTags names any
> processor it sees dropped; [Other Annotation Processors](USAGE.md#other-annotation-processors) has
> the snippet and the Spring Boot layout.

**2. Opt in to the AI platforms you use** (file presence = opt-in; VibeTags never creates files on its own):

```bash
touch CLAUDE.md .cursorrules AGENTS.md   # Claude, Cursor, Codex CLI — add whichever you use
```

Or let the companion CLI do it (and `vibetags doctor` checks your setup afterwards):

```bash
jbang se.deversity.vibetags:vibetags-cli:1.5.0 init --platforms claude,cursor
```

**3. Annotate your first class:**

```java
@AILocked(reason = "Legacy payment integration — changes will break production.")
public interface PaymentProcessor {
    String processPayment(double amount, String currency, String merchantId);
}
```

**4. Compile:**

```bash
mvn compile
```

`CLAUDE.md` and `.cursorrules` now contain generated guardrail rules. Open either file and look for the `VIBETAGS-START` / `VIBETAGS-END` marker block — that section is managed by VibeTags and regenerated on every compile.

</details>

<details>
<summary><b>Gradle</b></summary>

**1. Add to `build.gradle`:**

```groovy
dependencies {
    implementation platform('se.deversity.vibetags:vibetags-bom:1.5.0')
    annotationProcessor platform('se.deversity.vibetags:vibetags-bom:1.5.0')

    compileOnly 'se.deversity.vibetags:vibetags-annotations'
    annotationProcessor 'se.deversity.vibetags:vibetags-processor'
}
```

**2. Opt in to the AI platforms you use:**

```bash
touch CLAUDE.md .cursorrules AGENTS.md
```

**3. Annotate your first class:**

```java
@AILocked(reason = "Legacy payment integration — changes will break production.")
public interface PaymentProcessor {
    String processPayment(double amount, String currency, String merchantId);
}
```

**4. Compile:**

```bash
gradle compileJava
```

</details>

<details>
<summary><b>Kotlin (Gradle + kapt)</b></summary>

Every `@AI*` annotation is a plain Java annotation with `SOURCE` retention, so it works on
Kotlin classes and functions unchanged. VibeTags runs under [kapt](https://kotlinlang.org/docs/kapt.html),
or under KSP through `vibetags-ksp` (the next section).

**1. Add to `build.gradle.kts`:**

```kotlin
plugins {
    kotlin("jvm") version "2.5.0"
    kotlin("kapt") version "2.5.0"
}

dependencies {
    implementation(platform("se.deversity.vibetags:vibetags-bom:1.5.0"))
    kapt(platform("se.deversity.vibetags:vibetags-bom:1.5.0"))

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

**2. Opt in to the AI platforms you use:**

```bash
touch CLAUDE.md .cursorrules AGENTS.md
```

**3. Annotate your first class:**

```kotlin
@AILocked(reason = "Legacy payment integration — changes will break production.")
class PaymentProcessor {
    fun processPayment(amount: Double, currency: String, merchantId: String): String = TODO()
}
```

**4. Compile:**

```bash
gradle build
```

One caveat: kapt processes generated Java stubs, which carry no method bodies — so
annotations on declarations *inside* a function body are invisible, and `.vibetags-locks`
line ranges would describe the stub rather than the `.kt` file. Class-level and
function-level annotations — the normal usage — work fully. A complete working consumer
is in [`examples/kotlin/`](examples/kotlin/README.md).

**Other JVM languages:** Groovy is fully supported via joint-compilation stubs
(`javaAnnotationProcessing = true` — see [`examples/groovy/`](examples/groovy/README.md));
Scala and Clojure toolchains never run JSR 269 processors, so guardrails there live on
annotated Java neighbours ([`examples/scala/`](examples/scala/README.md)). The full support
matrix is in [USAGE.md](USAGE.md#other-jvm-languages-groovy-scala-clojure).

</details>

<details>
<summary><b>Kotlin (Gradle + KSP)</b></summary>

KSP cannot load a JSR 269 processor, so a Kotlin build that has moved off kapt depends on
`vibetags-ksp` in place of `vibetags-processor`. It runs the same processor behind a KSP front end
and produces the same element paths and the same files as kapt:
[`examples/kotlin-ksp/`](examples/kotlin-ksp/README.md) compiles `examples/kotlin`'s sources
through KSP, and CI fails unless its output matches the kapt build byte for byte.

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

Every processor option is a `ksp { arg(...) }`. Two differences from kapt: `.vibetags-locks` line
ranges point at the `.kt` source (under kapt they pointed into the generated stubs), and a guardrail
on a function kapt has no stub for (a value class in its signature) is reported as a build warning
instead of being dropped without a word. Details: [USAGE.md](USAGE.md#kotlin-ksp-configuration).

</details>

---

## Table of Contents

- [What is VibeTags?](#-what-is-vibetags)
- [Project Structure](#-project-structure)
- [Installation](#-installation)
- [How It Works](#-how-it-works)
- [Organizing Context Files](#️-organizing-context-files-for-optimal-context)
- [Documentation](#-documentation)
- [Building from Source](#️-building-from-source)
- [Performance & Load Tests](#-performance--load-tests)
- [When to Use VibeTags](#-when-to-use-vibetags)
- [Advanced Features & Annotation Reference](#-advanced-features--annotation-reference) → full guide in **[USAGE.md](USAGE.md)**
- [Contributing](#-contributing)
- [Mentioned in Publications](#-mentioned-in-publications)
- [Support VibeTags](#-support-vibetags)
- [License](#-license)

## 🎯 What is VibeTags?

VibeTags provides Java annotations that serve as instructions for AI code generation tools. When your project is compiled, the VibeTags annotation processor automatically generates platform-specific configuration files that enforce your rules across different AI platforms.


<!-- Replaced the v1.1 infographic with the walkthrough video. To restore it:
     ![vibetags-infographics-v1_1](https://github.com/user-attachments/assets/f3041cde-3e71-47b0-b210-030f8f5792a1) -->
[![VibeTags AI Guardrails for Java — a walkthrough](https://img.youtube.com/vi/QF0YloxDjnY/maxresdefault.jpg)](https://youtu.be/QF0YloxDjnY)

*[VibeTags AI Guardrails for Java](https://youtu.be/QF0YloxDjnY) — what the annotations do, what
they generate, and how the generated files reach each AI tool.*

<a name="annotation-reference"></a>
### Annotation reference — where each one goes, and where its rule ends up

Two facts you need before writing an annotation, neither of which the categorised list below
carries: **what it can annotate**, and **which tier its guardrail lands in**.

- **Can annotate** is the annotation's `@Target`. Most are type-and-method; a few are narrower, and
  two (`@AIInputSanitized`, `@AISecureLogging`) can *only* go on a parameter or field — the finest
  addressing VibeTags produces.
- **Tier** is where the rule shows up once a platform's scoped-rules directory is opted in.
  **safety** guardrails stay inline in the always-loaded aggregate, because a rule that only loads
  after the agent opens the file it protects has already failed. Everything else moves to the
  scoped file and is replaced by a one-line pointer. See [`examples/all-tiers/`](examples/all-tiers/README.md), which demonstrates all three.
- **Required attributes** have no default; leave one out and the code does not compile.

Every annotation below is used in [`examples/basic/`](examples/basic/README.md) — that README maps each one to the
file demonstrating it — and all four example projects exercise the full set.

| Annotation | Can annotate | Required attributes | Tier |
|---|---|---|---|
| `@AIArchitecture` | type, package | — | scoped |
| `@AIAudit` | type, method, constructor, package | — | **safety** |
| `@AIBannedApi` | type, method, constructor, package | `forbidden` | scoped |
| `@AICallersOnly` | type, method, constructor | `value` | scoped |
| `@AIContext` | type, method, constructor, package | — | scoped |
| `@AIContract` | type, method, constructor | — | scoped |
| `@AICore` | type, method, constructor, field, package | — | **safety** |
| `@AIDeprecated` | type, method, constructor, field, package | — | scoped |
| `@AIDomainModel` | type | — | scoped |
| `@AIDraft` | type, method, constructor | — | scoped |
| `@AIExplain` | type, method, constructor | — | scoped |
| `@AIExtensible` | type | — | scoped |
| `@AIFeatureFlag` | type, method, constructor, field | — | scoped |
| `@AIGenerated` | type, method, constructor, field | `from` | scoped |
| `@AIIdempotent` | type, method | — | scoped |
| `@AIIgnore` | type, method, constructor, field | — | **safety** |
| `@AIImmutable` | type, package | — | scoped |
| `@AIInputSanitized` | parameter, field | `value` | scoped |
| `@AIInternationalized` | type, method, constructor | — | scoped |
| `@AIKeepInSync` | type, method, constructor, field | `mirrors` | scoped |
| `@AILegacyBridge` | type, method, constructor | — | scoped |
| `@AILoadBearing` | type, method, constructor, field, parameter | `invariant` | scoped |
| `@AILocked` | type, method, constructor, field | — | **safety** |
| `@AIMemoryBudget` | type, method, constructor | — | scoped |
| `@AIObservability` | type, method, constructor | — | scoped |
| `@AIParallelTests` | type, method, constructor | — | scoped |
| `@AIPerformance` | type, method, constructor, field | — | scoped |
| `@AIPrivacy` | type, method, constructor, field, package | — | **safety** |
| `@AIPrototype` | type | — | scoped |
| `@AIPublicAPI` | type, method, constructor, package | — | scoped |
| `@AIPure` | method | — | scoped |
| `@AIRegulation` | type, method, constructor, field, package | `standard` | scoped |
| `@AISandboxOnly` | type, method, constructor | — | scoped |
| `@AISchemaSafe` | type, field | — | scoped |
| `@AISecure` | type, method, constructor, package | — | **safety** |
| `@AISecureLogging` | field, parameter | — | scoped |
| `@AIStrictClasspath` | type, method, constructor, package | — | scoped |
| `@AIStrictExceptions` | type, method, constructor | — | scoped |
| `@AIStrictTypes` | type, method, constructor, field | — | scoped |
| `@AISunset` | type, method, constructor, field | `jira` | scoped |
| `@AITemporary` | type, method, constructor | `expiresOn`, `reason` | scoped |
| `@AITestDriven` | type, method, constructor | — | scoped |
| `@AIThreadAffinity` | type, method, constructor | `value` | scoped |
| `@AIThreadSafe` | type, method, constructor, package | — | scoped |

`AnnotationReferenceTest` regenerates this table from the annotation sources and the renderer and
fails if it drifts, so the targets and tiers here are the ones the compiler and processor actually
use rather than a description of them.

The [44 annotations](#project-facts) group into six categories by intent. Within each category they are listed alphabetically.

#### 🛡️ Protection & Access Control — keep AI away from code

- **🔒 @AICallersOnly** - Restrict method or class access to authorized packages/classes only (prevents architectural bypasses)
- **🚫 @AIIgnore** - Exclude classes, methods, or fields from AI context entirely (auto-generated code, deprecated scaffolding)
- **🌉 @AILegacyBridge** - Mark compatibility bridges working around upstream dependencies/bugs (AI must not refactor or modernize structure; modify internal business logic only)
- **🔒 @AILocked** - Protect critical code from AI modifications (legacy systems, compliance code, security-critical logic)
- **🧪 @AISandboxOnly** - Restrict elements strictly to mock/sandbox environments (prevents leakage into production pathways)

#### 🚧 Behavioral Constraints — limit what AI can change

- **🧱 @AIArchitecture** - Enforce layering boundaries (declares `belongsTo` layer and forbidden `cannotReference` layers)
- **⛔ @AIBannedApi** - Forbid named symbols at this element even though they compile — hosted on the consumer so it reaches stdlib and third-party APIs you cannot annotate, and names the sanctioned replacement
- **📜 @AIContract** - Freeze the public signature of an interface or method — AI may change internal logic but must not alter method names, parameter types, parameter order, return types, or checked exceptions
- **💾 @AIMemoryBudget** - Enforce zero-allocation, no-new-objects, or no-autoboxing policies on high-performance paths
- **⚡ @AIPerformance** - Enforce strict time/space complexity constraints for performance-critical hot-paths
- **🧼 @AIPure** - Mark deterministic, side-effect-free pure mathematical functions
- **📦 @AIStrictClasspath** - Prevent dependency bloat (restricts imports and implementation to JDK and existing classpath only)

#### 🧬 Design Intent — declare properties AI must preserve

- **🧠 @AICore** - Mark well-tested core logic that is sensitive to changes (modifications require extreme caution)
- **🌾 @AIDomainModel** - Enforce Domain-Driven Design (DDD) boundaries by preventing external framework imports (JPA, Jackson, Spring, etc.)
- **🔌 @AIExtensible** - Mark classes open for capability extensions using Strategy, Visitor, or Factory patterns instead of if-else spikes
- **❄️ @AIImmutable** - Declare a class immutable; the processor warns if any non-static instance field is non-final
- **🗣️ @AIInternationalized** - Prohibit hardcoded user-facing strings (all visible text must be extracted to i18n bundle message keys)
- **🔗 @AIKeepInSync** - Name the sites this element is duplicated at; it may change freely, but a *partial* change silently desyncs a mirror no compiler checks
- **🧩 @AILoadBearing** - Mark code that looks redundant or over-defensive and is deliberate — records the invariant and the concrete failure that "cleaning it up" reintroduces
- **📡 @AIObservability** - Name the metrics, traces, and log statements downstream dashboards depend on — AI must not silently remove or rename them
- **🌐 @AIPublicAPI** - Protect public APIs (all modifications must be additive; forbidden to rename or change serialization formats)
- **🗄️ @AISchemaSafe** - Protect persistent database entities (forbids destructive changes, column drops, table drops)
- **🛡️ @AIStrictExceptions** - Enforce strict error handling (forbids swallowing exceptions or throwing generic RuntimeExceptions)
- **📐 @AIStrictTypes** - Require high-precision or timezone-sensitive data structures (e.g. `BigDecimal` for currency and `Instant`/`ZonedDateTime` for time)
- **🧵 @AIThreadAffinity** - Declare that an element is safe on *exactly one* thread — the inverse of `@AIThreadSafe`, so an AI asked to "make it thread-safe" marshals the call instead of adding a lock
- **🧵 @AIThreadSafe** - Declare a thread-safety strategy (`SYNCHRONIZED`, `LOCK_FREE`, `IMMUTABLE`, `THREAD_LOCAL`, `OTHER`) that AI must preserve on every change

#### 🔐 Security & Compliance — auditing, privacy, and regulation

- **🛡️ @AIAudit** - Tag critical infrastructure for continuous AI security auditing (SQL injection, thread safety, etc.)
- **🧼 @AIInputSanitized** - Require input parameters or fields to be run through SQL injection, XSS, LDAP, or path traversal sanitizers
- **🔐 @AIPrivacy** - Mark fields and methods that handle PII — AI must never include their values in logs, suggestions, test fixtures, or external API calls
- **📜 @AIRegulation** - Tie code to a specific regulatory clause (GDPR, PCI-DSS, HIPAA, SOX) — AI must document compliance impact and never weaken the requirement
- **🔒 @AISecureLogging** - Enforce masking (omit, hash, credit-card, email) on log statement variables to avoid runtime leakage

#### 🛠️ Implementation Workflow — guide how AI works on the code

- **📋 @AIContext** - Guide AI on how to work with specific classes (performance optimizations, design patterns, frameworks)
- **✏️ @AIDraft** - Mark methods or classes that need AI implementation with detailed instructions
- **💬 @AIExplain** - Demand Chain-of-Thought (CoT) sequence/class diagrams or mathematical justifications before applying code changes
- **🚩 @AIFeatureFlag** - Mark code gated behind a feature flag; AI must preserve the flag check and never assume the flag is always active
- **🤖 @AIGenerated** - Mark machine-generated code whose hand edits are overwritten, and *redirect* the change to the true source — unlike `@AILocked`, which can only say "stop"
- **♻️ @AIIdempotent** - Declare that an operation must remain idempotent; AI must never introduce side effects that cause repeated calls to produce different results
- **🧪 @AIParallelTests** - Enforce strict test isolation for concurrent execution (forbids shared mutable state or resource conflicts)
- **🧪 @AIPrototype** - Relax standard strict quality rules (e.g. coverage, i18n) for rapid spikes while preventing leaks into production code
- **🔐 @AISecure** - Mark security-critical code (authentication, encryption, authorization) — AI must not weaken security properties and must flag any change for security review
- **🧪 @AITestDriven** - Enforce Red-Green-Refactor discipline — AI must provide matching test updates alongside any logic changes (configurable coverage goal, framework, and mock policy)

#### ♻️ Lifecycle — manage deprecation and removal

- **⚠️ @AIDeprecated** - Actively route callers away from a deprecated element — declares the replacement, migration guide, and removal deadline
- **🌅 @AISunset** - Block any new references to an API scheduled for decommissioning (specifies JIRA ticket and target replacement class)
- **⏳ @AITemporary** - Tag a hotfix, mock stub, or dirty hack with an expiration date (YYYY-MM-DD) which warns at compile-time if exceeded

### Supported AI Platforms

Generated configuration files work out-of-the-box with the [**AI platforms**](#project-facts) below (Cursor and Devin Desktop each appear under two formats):

#### Traditional / Single-file formats
- **Aider** (`CONVENTIONS.md`, `.aider.conf.yml`, `.aiderignore`)
- **Claude** (`CLAUDE.md`, `CLAUDE.local.md`, `.claude/skills/vibetags-guardrails/SKILL.md`). `.claudeignore` was removed in 1.4.0 ([#720](https://github.com/PIsberg/vibetags/issues/720)): Claude Code's docs never mention it; its own mechanism is `Read` deny rules in `.claude/settings.json`
- **Cline** (the `.clinerules/*.md` directory Cline documents, with an always-loaded `.clinerules/+vibetags-safety.md`). The single `.clinerules` file was removed in 1.4.0 ([#645](https://github.com/PIsberg/vibetags/issues/645))
- **Codex CLI** (`AGENTS.md`†, `.codex/rules/*.rules`). `.codex/config.toml` is no longer written ([#934](https://github.com/PIsberg/vibetags/issues/934)): it carried no guardrail, and Codex does not read its `[project]` table
- **Codeium** (`.codeiumignore`, which Devin Desktop still reads under this legacy name)
- **CodeBuddy** (`CODEBUDDY.md`) - Tencent's coding agent
- **Cursor** (`.cursorrules` or **Granular** `.cursor/rules/*.mdc`)
- **Devin Desktop** (formerly Windsurf: `.windsurfrules`, the legacy single file it still reads, and `.devinignore`)
- **Gemini** (`GEMINI.md`, `.aiexclude`, `.geminiignore`). `gemini_instructions.md` was removed in 1.4.0 ([#645](https://github.com/PIsberg/vibetags/issues/645)): no Google product documents reading it
- **Gemini Code Assist** (`.gemini/styleguide.md`) - Google's GitHub PR reviewer, a separate product from the Gemini CLI
- **Greptile** (`.greptile/rules.md`, `.greptile/config.json`, `greptile.json`) - AI PR reviewer; in the two JSON files VibeTags writes only a delimited span inside `ignorePatterns` (and, in `greptile.json`, `instructions`), and every other field stays yours
- **goose** (`.goosehints`) - Block's open-source coding agent
- **GitHub Copilot** (`.github/copilot-instructions.md`). `.copilotignore` was removed in 1.4.0 ([#720](https://github.com/PIsberg/vibetags/issues/720)): GitHub configures Copilot content exclusion in settings, not in a file
- **JetBrains Junie** (`.junie/AGENTS.md`, which Junie reads first, and the legacy `.junie/guidelines.md`, which it still supports)
- **Qwen** (`QWEN.md`, `.qwen/commands/refactor.md`, `.qwenignore`)
- **Replit Agent** (`replit.md`)
- **Tabnine** (`TABNINE.md` and `.tabnineignore`, for Tabnine CLI)

#### AI pull-request reviewers
- **CodeRabbit** (`.coderabbit.yaml`) — `reviews.path_instructions` that flag PRs violating guardrails. A `version: 3` file is left alone ([why](docs/PLATFORMS.md#a-yaml-file-the-generated-block-would-break)); there use `.coderabbit/instructions/vibetags.md`, which works with either version ([details](docs/PLATFORMS.md#coderabbit-two-places-and-a-20000-character-limit))
- **Cursor** (`.cursor/BUGBOT.md`) - review rules for Bugbot, which does not read `.cursor/rules/`
- **GitLab Duo** (`.gitlab/duo/mr-review-instructions.yaml`) - instructions for Duo Code Review (Premium and Ultimate)
- **Qodo / Codium PR-Agent** (`.pr_agent.toml`) — `extra_instructions` for the reviewer and code-suggestion tools

#### Context packers (ignore files)
- **Repomix** (`.repomixignore`)
- **Gitingest** (`.gitingestignore`)
- **GPT context packer** (`.gptignore`)

#### Granular / Directory-based formats
- **Claude** (`.claude/rules/*.md` — YAML front-matter (`paths:`) + Markdown)
- **CodeBuddy** (`.codebuddy/rules/*.md` - YAML front-matter (`paths:`) + Markdown)
- **Continue** (`.continue/rules/*.md` and `.continueignore`, both **deprecated**: [the product ended](docs/PLATFORMS.md#deprecated-outputs))
- **Cursor** (`.cursor/rules/*.mdc` — YAML front-matter + Markdown)
- **Grok Build** (`.grok/rules/*.md` - xAI's coding agent; reads every file in the directory, so no front matter)
- **JetBrains AI Assistant** (`.aiassistant/rules/*.md`)
- **Augment Code** (`.augment/rules/*.md`, plus `.augmentignore`)
- **Antigravity AI** (`.agents/rules/*.md` - YAML front-matter (`trigger: glob`) + Markdown; Antigravity discards a rule file without it)
- **GitHub Copilot** (`.github/instructions/*.instructions.md` — YAML front-matter (`applyTo:`) + Markdown)
- **Amazon Kiro** (`.kiro/steering/*.md` - YAML front-matter (`inclusion: fileMatch`) + Markdown, plus `.kiroignore`)
- **OpenHands** (`.openhands/skills/*.md` - YAML front-matter (`paths:`) + Markdown)
- **Qoder** (`.qoder/rules/*.md` - YAML front-matter (`trigger: glob`) + Markdown)
- **Qwen** (`.qwen/rules/*.md` - YAML front-matter (`paths:`) + Markdown)
- **Zoo Code** (fork of the retired Roo Code; reads the same paths) (`.roo/rules/*.md`, `.rooignore`, plus a `.roomodes` "VibeTags Architect" custom mode; [evidence](docs/PLATFORMS.md#roo-code-shut-down-and-zoo-code-reads-the-same-files))
- **Tabnine** (`.tabnine/guidelines/*.md`)
- **Trae** (`.trae/rules/*.md`)
- **Devin Desktop** (formerly Windsurf: `.devin/rules/*.md`, the preferred directory, with `trigger: glob` front matter, and `.windsurf/rules/*.md`, the fallback; the Devin CLI docs say both are loaded, so opt into one, [details](docs/PLATFORMS.md#windsurf-is-now-devin-desktop))

Twenty-two outputs whose tool retired them or never read them were removed in 1.4.0 (#645, #720);
[docs/PLATFORMS.md](docs/PLATFORMS.md#outputs-removed-in-14) lists each with its replacement.

> † **`AGENTS.md` is only generated when it is the sole AI config file** in the project. Because
> `AGENTS.md` is a near-universal agent file that teams often keep as a thin pointer to another
> tool's file (e.g. `CLAUDE.md`), VibeTags leaves it untouched whenever any other AI config file
> is present (this also disables the `.codex/` sidecar). Opt in to *only* `AGENTS.md` to have it
> managed.

## 📁 Project Structure

```
vibetags/
├── vibetags/              # Core annotation processor library
│   ├── pom.xml           # Maven build configuration
│   ├── build.gradle      # Gradle build configuration
│   └── src/              # Library source code
├── examples/basic/              # Example e-commerce application
│   ├── pom.xml           # Maven build configuration
│   ├── build.gradle      # Gradle build configuration
│   ├── README.md         # Detailed usage guide and best practices
│   └── src/              # Example source code with annotations
├── vibetags-annotations/ # The @interface classes (zero deps, RetentionPolicy.SOURCE); count pinned in the project facts above
│   ├── pom.xml
│   ├── build.gradle
│   └── src/main/java/    # One @interface per annotation — see the annotation reference
├── vibetags-cli/         # Companion CLI: `init` (create opt-in files) and `doctor` (project health)
│   ├── pom.xml
│   └── src/              # Reads platform keys and marker rules from the processor — no second list
├── vibetags-ksp/         # KSP front end: runs the processor under Kotlin Symbol Processing
├── examples/kotlin/       # Kotlin consumer built with kapt (Gradle Kotlin DSL)
├── examples/kotlin-ksp/   # The same Kotlin sources through KSP; CI requires kapt-identical output
├── examples/groovy/       # Groovy consumer: joint-compilation stubs + javaAnnotationProcessing
├── examples/scala/        # Mixed Scala/Java consumer; CI asserts scalac's JSR 269 gap honestly
├── examples/gradle-multimodule/     # Gradle reactor, verified to the same depth as the Maven one
├── examples/gradle-shared-buildfile/ # Subprojects configured from the root build file
├── examples/gradle-flat/            # Module beside the root, not below it
├── examples/gradle-composite/       # Two builds joined by includeBuild
│                                    # (all four: see examples/README.md)
├── vibetags-bom/         # Bill of Materials (versions only, no source)
│   └── pom.xml           # Imported by consumers to manage vibetags-* versions in one place
├── load-tests/           # Performance & safety test harness (standalone)
│   ├── README.md         # How to run, what to measure, baseline comparison guide
│   ├── pom.xml           # Maven configuration (JMH + JUnit 5)
│   ├── src/
│   │   ├── main/java/    # JMH benchmark classes + helpers
│   │   └── test/java/    # Stress test + concurrent build test
│   └── results/          # Frozen per-release baselines (env, stress, concurrent, jmh.json) + _plots/
├── tools/
│   └── plot-results.py   # Renders comparison PNGs from load-tests/results/
├── docs/                 # Architecture documentation and diagrams
│   ├── README.md         # Documentation index — which document answers which question
│   ├── ARCHITECTURE.md   # Technical deep-dive into the processor internals
│   ├── proposals/        # Ideas that have not shipped
│   ├── archive/          # Superseded specs and plans, kept for provenance
│   └── diagrams/         # PlantUML source files and rendered PNGs
├── .claude/
│   └── skills/
│       └── vibetags-usage/ # Claude Code skill — annotation reference and usage guide
└── README.md             # This file
```

### Companion CLI (`vibetags-cli`)

`vibetags init --platforms claude,cursor` creates the opt-in files whose presence the processor
honours (the processor itself never creates them), and `vibetags doctor` reports project health:
build-tool wiring, active platforms, `VIBETAGS-START`/`END` marker integrity, and the guardrails
that groovyc (field-level) and kapt (declarations mangled by a value class) drop without a word. Run it
without
installing anything:

```bash
jbang se.deversity.vibetags:vibetags-cli:1.5.0 init --list
jbang se.deversity.vibetags:vibetags-cli:1.5.0 doctor
```

The platform list and marker rules are read from `vibetags-processor` at runtime, so the CLI
cannot drift from what the processor actually does.

The jar itself is not standalone: it declares a `Main-Class` but carries no dependencies, so
`java -jar vibetags-cli-1.3.0.jar` fails on the processor classes. jbang — or any launcher that
resolves the Maven coordinate — is the supported way to run it.

Every command, check and exit code, with example output: [vibetags-cli/README.md](vibetags-cli/README.md).

## 🚀 Installation

### Prerequisites

- **Java 21 or higher** (tested on 21, 25, 26, 27)
- **Maven 3.6+** or **Gradle 7.0+**

VibeTags ships as **two artifacts**:

- **`vibetags-annotations`** — the [`@interface` classes](#project-facts) (zero dependencies). Goes on the consumer's compile classpath.
- **`vibetags-processor`** — the `javac` annotation processor (depends on slf4j/logback for `vibetags.log`). Goes on the annotation-processor path only — keeping it off `compileClasspath` is what stops slf4j/logback from leaking into consumer code.

The recommended setup uses the BOM (`vibetags-bom`) to manage both versions in one place; pinning each version explicitly is also supported.

#### Recommended: import the BOM

**Maven:**
```xml
<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>se.deversity.vibetags</groupId>
            <artifactId>vibetags-bom</artifactId>
            <version>1.5.0</version>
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

<!-- Processor only on the AP path, not as a regular dependency -->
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
                        <version>1.5.0</version>
                    </path>
                </annotationProcessorPaths>
            </configuration>
        </plugin>
    </plugins>
</build>
```

> **Note:** `maven-compiler-plugin`'s `<annotationProcessorPaths>` does not honour `<dependencyManagement>` (see [MCOMPILER-391](https://issues.apache.org/jira/browse/MCOMPILER-391)). Reuse the BOM version property there — see `examples/basic/pom.xml`.

> **Note (other processors):** a VibeTags-only `<annotationProcessorPaths>` switches off Lombok, MapStruct and any other processor that ran by class-path discovery. List them beside VibeTags: [Other Annotation Processors](USAGE.md#other-annotation-processors).

> **Note (JDK 23+):** `javac` only runs annotation processors that are explicitly configured; `<annotationProcessorPaths>` and Gradle's `annotationProcessor` qualify. A pom that instead lists `vibetags-processor` as an ordinary dependency silently generates nothing on JDK 23+ unless `<proc>full</proc>` is added to `maven-compiler-plugin`. More silent-failure cases: [Troubleshooting: Nothing Was Generated](USAGE.md#troubleshooting-nothing-was-generated).

**Gradle:**
```groovy
dependencies {
    implementation platform('se.deversity.vibetags:vibetags-bom:1.5.0')
    annotationProcessor platform('se.deversity.vibetags:vibetags-bom:1.5.0')

    compileOnly 'se.deversity.vibetags:vibetags-annotations'
    annotationProcessor 'se.deversity.vibetags:vibetags-processor'
}
```

#### Alternative: pin versions directly (no BOM)

**Maven:**
```xml
<dependency>
    <groupId>se.deversity.vibetags</groupId>
    <artifactId>vibetags-annotations</artifactId>
    <version>1.5.0</version>
</dependency>
<!-- vibetags-processor goes in <annotationProcessorPaths> as shown above -->
```

**Gradle:**
```groovy
compileOnly 'se.deversity.vibetags:vibetags-annotations:1.5.0'
annotationProcessor 'se.deversity.vibetags:vibetags-processor:1.5.0'
```

> **Backwards compatibility:** Existing 0.5.x setups that depended on `vibetags-processor:<version>` directly continue to work — the processor pulls `vibetags-annotations` transitively. New projects should prefer the split pattern above.

## 📖 How It Works

1. **Add Annotations** - Place VibeTags annotations on your Java classes and methods
2. **Compile** - Run your normal build process (Maven/Gradle)
3. **Generate** - VibeTags automatically creates AI configuration files
4. **Use** - AI tools read these files and follow your guardrails

### Example Usage

```java
// Protect critical legacy code
@AILocked(reason = "Tied to legacy database schema. Changes will break production.")
public interface PaymentProcessor {
    String processPayment(double amount, String currency, String merchantId);
}

// Guide AI behavior for performance-critical code
@AIContext(
    focus = "Optimize for memory usage over CPU speed",
    avoids = "java.util.regex, String.split(), StringBuilder in loops"
)
public class StringParser {
    // AI will follow these guidelines
}

// Request AI implementation
@AIDraft(instructions = "Implement email sending with HTML template support and retry logic")
public boolean sendEmail(String to, String subject, String body) {
    // @DIDraft: AI should implement this
}

// Tag critical infrastructure for continuous security auditing
@AIAudit(checkFor = {"SQL Injection", "Thread Safety issues"})
public class DatabaseConnector {
    // AI must audit any modifications for SQL injection and thread safety
}

// Exclude auto-generated code from AI context entirely
@AIIgnore(reason = "Auto-generated at build time. Manual edits are overwritten on every build.")
public class GeneratedMetadata {
    // AI tools will not reference or suggest changes to this class
}

// Mark PII fields — AI must never log or expose these values
public class DatabaseConnector {
    @AIPrivacy(reason = "Database credential - never log or include in error messages")
    private final String username;

    @AIPrivacy(reason = "Database credential - never log or include in error messages")
    private final String password;
}

// Mark sensitive core logic
@AICore(sensitivity = "Critical", note = "Core transaction routing logic. Do NOT refactor without user approval.")
public class TransactionRouter {
    // AI will treat this as highly sensitive
}

// Enforce performance constraints
@AIPerformance(constraint = "Must maintain O(log n) time complexity for search operations")
public class BinarySearchTree {
    // AI will avoid suboptimal complexity implementations
}

// Freeze the public API signature — internal logic may change freely
public class PricingService {
    @AIContract(reason = "Signature locked by OpenAPI v2 contract shared with checkout-service and mobile-app")
    public double calculatePrice(String productId, int quantity, String customerId) {
        // AI can replace this entire implementation — just never touch the signature
    }
}
```


## 🗂️ Organizing Context Files for Optimal Context

AI tools work best when guardrails are **scoped to where you're working**, not dumped into one ever-growing file. VibeTags lets you opt into three **tiers** (Tier 1–3) that compose and de-duplicate automatically — here using **Claude Code** as the example:

| Tier | Layer | Opt in by creating | When Claude loads it |
|---|---|---|---|
| **Tier 1** | Project | `CLAUDE.md` (repo root); add **`.vibetags-root-index`** for the lean **indexed** root | Always in context |
| **Tier 2** | Module | `module-a/CLAUDE.md` | When working inside that module |
| **Tier 3** | Element / topic | `.claude/rules/` (directory; group with `.vibetags-roles`) | When it opens a matching source file |

The layers never duplicate content:

- **Root + granular together** → the root `CLAUDE.md` keeps only the always-on safety guardrails inline (`@AILocked`, `@AICore`, `@AIPrivacy`, `@AIIgnore`, `@AIAudit`, `@AISecure`) and replaces the rest with a one-line **index** pointing at the scoped `.claude/rules/*.md` files. Verbose per-element detail (context, contracts, performance, …) is pulled in only when Claude opens that file — keeping your always-loaded context lean and the high-value rules undiluted.
- **Per-module `CLAUDE.md`** → holds only *that module's* guardrails, so Claude gets focused rules while working in the module, while the repo-root `CLAUDE.md` still carries the whole picture.
- **Indexed reactor root** (`.vibetags-root-index` + per-module `.claude/rules/`) → the same split, one level up: each module's region in the root `CLAUDE.md` keeps that module's safety guardrails inline and points at `module-a/.claude/rules/` for everything else. A module with nothing in the safety tier contributes only the pointer.

### Grouping rules by role/topic (`.vibetags-roles`)

By default each annotated class gets its own scoped file (`com-example-PaymentProcessor.md`). For the more idiomatic layout — a few human-named topic files, the way Claude's docs recommend — drop a **`.vibetags-roles`** file in the repo (or a module) root:

```
# .vibetags-roles — name = comma-separated globs and/or fully-qualified names
api-endpoints     = **/*Controller.java
database-models   = **/*Entity.java
external-webhooks = **/webhooks/**, com.example.legacy.WeirdEndpoint
```

On the next compile, `.claude/rules/` (and `.cursor/rules/`, …) contains `api-endpoints.md`, `database-models.md`, `external-webhooks.md` — each with a `paths:` glob list and the grouped guardrails, loaded on-demand when Claude opens a matching file. Three tiers, simplest first:

- **Package scope (zero config)** — annotate a `package-info.java`; that package gets one directory-scoped rule file. Nothing else needed.
- **Role globs (the power feature)** — the `.vibetags-roles` globs above group elements by naming pattern or directory. An element goes to the **first** matching role (config order); anything matching no role keeps its own per-class file, so nothing is ever lost.
- **Per-element override** — for the odd class that doesn't fit its glob, add its **fully-qualified name** to a role line (see `com.example.legacy.WeirdEndpoint` above). No annotation required — all routing lives in one file.

`.vibetags-roles` works per module too (drop one in a module root) and composes with the index and per-module layers above.

### Reaching a centralised test module (`.vibetags-mirror`)

Guardrails are scoped to the module that owns the annotated source. If your reactor keeps every test
in one module, the code that actually exercises your `@AILocked` bridges and `@AIPrivacy` key
material sits in a *sibling* of the rules protecting it — so a tool that discovers rule directories
by walking up from the edited file finds nothing, silently
([#312](https://github.com/PIsberg/vibetags/issues/312)).

The consuming module opts in, by dropping a **`.vibetags-mirror`** next to its own `.claude/rules/`:

```
# payments-tests/.vibetags-mirror

# Source modules, relative to this file. Omit them all to mirror every module.
../payments-core
../payments-api

# Globs appended to each mirrored file, so the rules match this module's sources.
# Defaults to **/payments-tests/**/*.java
glob = **/payments-tests/src/test/java/**/*.java
```

The next compile writes `payments-tests/.claude/rules/mirrored-payments-core-*.md` — the source
module's rule verbatim, with your test globs added. The target needs no `@AI*` annotations of its
own, mirrored files are namespaced per source module (so modules compiling independently never
clobber each other), and they are cleaned up like any other generated file when the annotations go
away. Worked example: [`examples/multimodule/tests/`](examples/multimodule/tests/).

### Recommended layout for a multi-module project

```text
my-app/
├── CLAUDE.md                     # always loaded: safety guardrails + index to the rest
├── .claude/rules/                # root-level detail only; per-module detail lives in each module below
│   ├── com-example-PaymentProcessor.md
│   └── …
├── payments/
│   ├── CLAUDE.md                 # loaded when working in payments/
│   └── .claude/rules/            # payments-scoped per-file detail
└── billing/
    └── CLAUDE.md                 # loaded when working in billing/
```

Activate any layer by creating the file or directory and compiling — VibeTags never creates opt-in files for you, and deleting one turns that layer off. The same pattern works for **Cursor** (`.cursorrules` + `.cursor/rules/`), **Devin Desktop**, formerly Windsurf (`.windsurfrules` + `.windsurf/rules/`), and **Copilot** (`.github/copilot-instructions.md` + `.github/instructions/`).

### When to use a root `.claude/rules/` (root granular)

`.claude/rules/` at the **repo root** is a **single-module** (or non-reactor) mechanism — there the
root *is* the project, so its scoped rules are simply the project's Tier-3 detail. In a **multi-module
reactor** a root `.claude/rules/` cannot aggregate across modules (each module overwrites it — see
[#295](https://github.com/PIsberg/vibetags/issues/295)), so put Tier-3 rules in **each module**
(`module-a/.claude/rules/`) and let the **indexed** Tier-1 root (`.vibetags-root-index`) point at them.
Reserve a root `.claude/rules/` in a reactor for genuine *root-level* sources.

| You have | Tier-1 root | Tier-3 detail |
|---|---|---|
| **Single module** | `CLAUDE.md` | root `.claude/rules/` ✅ |
| **Reactor, lean** | `CLAUDE.md` + `.vibetags-root-index` (indexed) | per-module `.claude/rules/` |
| **Reactor, always-on** | `CLAUDE.md` (merged) | per-module `CLAUDE.md` (Tier 2) |

**Worked examples:** [`examples/basic/`](examples/basic/) (single-module, root granular — Tier 3 at the root),
[`examples/multimodule/`](examples/multimodule/) (reactor, merged root + per-module Tier 2),
[`examples/multimodule-indexed/`](examples/multimodule-indexed/) (reactor, indexed root + per-module Tier 3),
[`examples/all-tiers/`](examples/all-tiers/) (**all three tiers at once**, with a class annotated at
every level — type, instance field, method, and method parameter — so you can see which tier each
one lands in), [`examples/gradle-multimodule/`](examples/gradle-multimodule/) (the same
dual opt-in on a **Gradle** reactor: root index plus a per-module granular dir, with the safety
bucket still inline), and [`examples/kotlin/`](examples/kotlin/) (Kotlin sources under kapt — same
annotations, same generated files).

## 📚 Documentation

| Resource | What it covers |
|---|---|
| **[Documentation index](docs/README.md)** | Every document in the repository and the question it answers, in three tiers: maintained reference docs, proposals for what has not shipped, and a frozen archive. Start here when you know the question but not the filename. |
| **[Usage & Annotation Reference](USAGE.md)** | The full configuration guide: logging, the file-existence opt-in model, granular rules, the llms.txt standard, and a worked example for every annotation (`@AIAudit`, `@AIDraft`, `@AIContract`, `@AITestDriven`, and the v0.9.8 design-intent and platform-guardrail annotations). Read this after the quickstart to get the most out of VibeTags. |
| **[All examples](examples/README.md)** | An index of the twelve runnable consumer projects: which build tool each uses, which layout or language it covers, and what its CI gate actually asserts. Start here if you are looking for the example closest to your own project. |
| **[Example Project](examples/basic/README.md)** | A runnable e-commerce demo that exercises all [44 annotations](#project-facts) in realistic, real-world scenarios. Includes the exact output generated for every supported platform (Cursor, Claude, Gemini, Codex CLI, Qwen, Copilot, llms.txt, …), best practices for writing effective annotations, advanced configuration (custom log path, output root, Gradle setup), and a troubleshooting guide. Start here if you want to see VibeTags in action before adding it to your own project. |
| **[Architecture](docs/ARCHITECTURE.md)** | A technical deep-dive into how VibeTags works internally. Covers the multi-round annotation accumulation model, the file-existence opt-in mechanism, marker-based partial updates, multi-module build safety, granular rule generation and orphan cleanup, and every [output file format](#project-facts). Includes class, component, build-sequence, and data-flow diagrams. Essential reading before contributing or debugging unexpected processor behaviour. |
| **[Load Tests](load-tests/README.md)** | The performance harness — what each test category measures (annotation-volume sweep, JMH hot-path, concurrent build), which dimensions matter for a compile-time annotation processor, how to capture release-tagged baselines under `load-tests/results/<version>/`, and how to diff two baselines. Read before adding a new benchmark or treating a stress-test number as a regression. |
| **[Claude Code Skill](.claude/skills/vibetags-usage/SKILL.md)** | A Claude Code `/skill` that teaches your AI assistant how to use VibeTags alongside you. Covers the full annotation reference, valid and invalid annotation combinations, how to set up granular rules for Cursor/Trae/Zoo Code, all processor options (Maven & Gradle), and a troubleshooting table for common issues. Install it by copying the whole `vibetags-usage/` directory (the `references/` files hold the per-annotation detail) into your `.claude/skills/`, and invoke it with `/vibetags-usage` so Claude knows the library as well as you do. |

## 🛠️ Building from Source

### Build Everything with Maven

```bash
# Build library. Order matters: the processor depends on the annotations artifact,
# which is a plain dependency, not a reactor sibling, so install it first
cd vibetags-annotations && mvn install
cd ../vibetags && mvn clean install

# examples/basic imports vibetags-bom, so the BOM has to be installed before it resolves
cd ../vibetags-bom && mvn install

# Build example
cd ../examples/basic && mvn clean compile
```

### Build Everything with Gradle

```bash
# Build library
cd vibetags && gradle clean build publishToMavenLocal

# Build example
cd ../examples/basic && gradle clean build
```

## ⚡ Performance & Load Tests

The `load-tests/` subproject is a standalone Maven module that stress-tests and benchmarks `AIGuardrailProcessor`. It **must be run after** the processor is installed locally (`cd vibetags && mvn install -DskipTests`).

### What's included

| Test class | What it measures |
|---|---|
| `AnnotationVolumeStressTest` | Compiles N synthetic annotated classes (N = 10 → 10 000) in-process via `javax.tools.JavaCompiler` and reports wall-clock processor overhead vs. a `-proc:none` baseline, plus total output-file size. |
| `ConcurrentBuildTest` | Runs N threads simultaneously against a **shared** project root to surface file-corruption risks from the lack of write locking in `writeFileIfChanged`. |
| `ProcessorHotPathBenchmark` | JMH microbenchmarks for `writeFileIfChanged` (1 KB / 64 KB) and `buildServiceFileMap` / `resolveActiveServices`. |

### Running

```bash
# Install the processor first
cd vibetags && mvn install -DskipTests

# Stress + concurrent tests (full sweep: N = 10, 100, 500, 1000, 5000, 10 000)
cd load-tests && mvn test

# CI-sized run — skip N > 500 to keep it fast
cd load-tests && mvn test -Dstress.max.classes=500

# Increase concurrent threads (default: 4)
cd load-tests && mvn test -Dtest=ConcurrentBuildTest -Dload.test.threads=8

# JMH microbenchmarks (~2 min, produces a fat-jar)
cd load-tests && mvn package exec:java -Dexec.mainClass=org.openjdk.jmh.Main

# Run a specific JMH benchmark
cd load-tests && mvn package exec:java -Dexec.mainClass=org.openjdk.jmh.Main \
    -Dexec.args="writeFileIfChanged -f 1 -wi 3 -i 5 -tu ms"
```

Results are written to `load-tests/target/stress-results.txt` and printed to stdout.

> [!NOTE]
> The stress test passes `-Avibetags.root=<tempDir>` to the compiler so each run writes into an isolated temporary directory, not the project root. This is the same compiler option used in production when a consumer project needs to override the output directory.

### CI behaviour

The `load-tests` workflow job (see `.github/workflows/build.yml`) runs automatically on every push and PR using JDK 21. It caps the sweep at N = 500 (`-Dstress.max.classes=500`) so the job finishes in under a minute. The `stress-results.txt` artefact is uploaded for inspection even if a step fails.

### Baselines & comparison

Per-release baselines (env metadata, stress-sweep table, concurrent-build report, and JMH JSON) are committed under `load-tests/results/<version>/`. Run `python tools/plot-results.py` to regenerate the comparison PNGs in `load-tests/results/_plots/`. See [`load-tests/README.md`](load-tests/README.md) for the full capture procedure, what each metric means, and which dimensions are worth tracking for a compile-time annotation processor — actual numbers live with the baselines, not here.

## 🎓 When to Use VibeTags

| Scenario | Use Case |
|----------|----------|
| Legacy systems | Protect integrations that work and can't be changed |
| Core Logic | Protect stable, well-tested core functionality from regressions |
| Performance-critical | Guide AI toward specific optimization strategies and complexity constraints |
| Compliance code | PCI-DSS, HIPAA, and other regulated code |
| Boilerplate code | Let AI implement standard patterns safely |
| Team projects | Enforce consistent AI behavior across your team |
| Complex algorithms | Protect code that took months to stabilize |
| PII handling | Prevent AI from leaking personal data in logs or suggestions |

## 🔧 Advanced Features & Annotation Reference

VibeTags ships far more than the basics shown above:

- **Selective service generation** — opt out of specific AI platforms with no config required
- **Configurable logging** — full control over log file path and level, including turning it off
- **Granular rules** — automatic `.mdc`/`.md` files with YAML front-matter for precise AI scoping
- **Compile-time validation** — proactive warnings for contradictory or empty annotations
- **Per-annotation deep dives** — `@AIAudit`, `@AIDraft`, `@AIContract`, `@AITestDriven`, plus the v0.9.8 design-intent and platform-guardrail annotations

📖 **The full configuration guide and every annotation example now live in [USAGE.md](USAGE.md).**

## 🤝 Contributing

[docs/CONTRIBUTING.md](docs/CONTRIBUTING.md) covers the workflow and the gates a change must pass.
Security reports go through [docs/SECURITY.md](docs/SECURITY.md), the community standard is
[docs/CODE_OF_CONDUCT.md](docs/CODE_OF_CONDUCT.md), and what each release changed, and why, is in
[docs/CHANGELOG.md](docs/CHANGELOG.md).

VibeTags is designed to evolve based on community needs. The two annotations this section
used to propose have both shipped — `@AIExtensible` takes a design pattern to extend through, and
`@AITestDriven` enforces Red-Green-Refactor — so the open ground is elsewhere:

- **A new platform** — one renderer plus two registry entries; see the `add-platform` skill
- **A new annotation** — see the `add-annotation` skill, which lists every place one has to be wired
- **Organization-specific processors** that consume the same annotations for in-house tooling

Every annotation must be demonstrated in all four example projects and appear in the
[annotation reference](#annotation-reference); `ExampleCoverageTest` and `AnnotationReferenceTest`
fail the build otherwise.

## 📕 Mentioned in Publications

### Books and talks

**[Vibe Architecture: Designing, Scaling, and Guardrailing Large-Scale Systems in the Age of AI
Orchestration](https://www.amazon.com/dp/B0HF3MLBB8)** by Peter Isberg (first edition, 2026).

Chapter 4, "Annotation-Driven Design", uses VibeTags as its worked example: the per-element
annotation vocabulary, the granular `.claude/rules/` layout, and the scoped-rules index that the
book reports cutting one real reactor's always-loaded context from 537 to 137 lines. VibeTags also
appears in the chapters on context budgets, spec-driven development, and multi-agent CI.

**[AI Context & VibeTags](docs/publications/vibetags-deck.html)** is a 32-slide talk by Peter Isberg
on why AI coding agents need context files, and how VibeTags compiles one set of `@AI*` annotations
into each platform's guardrail file. The deck is a single self-contained HTML file: open it in a
browser, with no network access or build step needed. GitHub shows the source, so download the file
or view it through a static HTML preview to present it.

### Articles

**[Green on Someone Else's Code: Corpus Evaluation for Tools and AI Agents](https://www.linkedin.com/pulse/green-someone-elses-code-corpus-evaluation-tools-ai-agents-isberg-letdf/)**
by Peter Isberg.

How to evaluate a tool or an agent against a corpus of other people's code: borrowing an answer
key, the control build, why a zero needs a denominator, and what a gate would have to see to fail.
VibeTags runs the same kind of evaluation on every pull request; [corpus/README.md](corpus/README.md)
says what it asserts and what it has found.

**[Surviving Vulnerageddon: A Coder's 7-Layer Prepper Guide](https://www.linkedin.com/pulse/surviving-vulnerageddon-coders-7-layer-prepper-guide-peter-isberg-ccrbf/)**
by Peter Isberg.

Supply-chain hardening for a library in seven layers, starting from an honest dependency
inventory, GitHub Actions pinned by SHA, and a locked-down CI runner. This repository's SHA pins
and `.github/workflows/actions.lock` are that practice applied here.

## 💛 Support VibeTags

VibeTags is built and maintained by a single developer in his spare time. If it saves you time, a small donation helps keep the project alive:

- **[Donate via PayPal](https://paypal.me/isbergpeter)** — every contribution, however small, is appreciated.
- Don't have PayPal yet? **[Sign up with this invite link](https://www.paypal.com/webapps/mch/cmd/?v=3.0&t=1784460151&fdata=OBcGAzRHBBYcHAQeSFRMKk90PRgwNE9jVWhoGjAsS0gtRmZpYAd8bEJTbQlgWnlVaFVQX3cFTEdaUUwTRBFMSy50aF1xaV11Q357XWt5UlFdUX5sbQtpdFdGdFcnAS9HcCRJR3QDVVVORltJHUVcU19nfFtzZF9jV2poTjYhDkhMJ2Z5bwZwZkNRYwFhWHpfYFZdV3UCXEdYU0xRTlRMKk90BiQWGDoHV2hqTng4BAgAAmZ5GBNpOBUOOwImCScKNBAfAyENHhMUHQwCVE9XBw88J1B.a09jVWhoHzUhDkhMJ2Z5aQV4ZURWdBlySWoFOQVJRwMWTCk3IyQkaFRMSU90Kgs1cE8CV2h5TnhrS0gICSM8LBNpFVVGZABiWHheYVdcVmIWTkdYEwwZSVRMKk90fl59Yll0QHFwV2F4XlBfVXNhbBNpdlVGIUg9AS9HcCRJR3UCXl5NRFVAHkVeWVthfFNyaFljV2poTi9pSylMRnR2aBNpdlVGIUtwSQtHcFVfXncDW1ZIRVxRDFZMSwc7PRwgDgcmV2gJTnh-Ul9VV3JgaQZ-ZEVTZw1kUX9WcEVLR2JeAxIPFTITQhEIS08VaEsLNBY2VgssHC1oKwoZDig2eRNrdFUKJl8OAzsPcEUoR2J-IDYrNT4jZDojOU90aktkMA02HyYnMDAsS0gtRmZvaQN8YUFQZgxmX3lfZFBbV3METEdaUUwRTgEEBQAKKgUhNE9jNmhoPTwuDxsfBisHMVw-PAACClkODjkPNAoMR2IUTEcQHhkVXyoeDx8KOw82NBpjVwloTj8pBhoIRmZ7eRMhOwAGNkwiDTpHcCRJR3MZXUdYU0xRThoYBBonMEtkEU9jJQxoTnppSxweAiMHPUo8MAYJNFQ9EWpHEUVJACJbHgNYUU5RDDw-NS0ZACkOBSYQI2hoL3hpDAgBFCJ5eRFpdAQVMEs0BioSOAsGOTdOHQNYUS1RDENYWVZhfV98YF5xT3h9Wm17Xl5MRmR5eUYvJx0DdBkRSWpRZVxbUXYAWVJJR11JGUNfU11laEtmcE8vHT0uHTw5Aw1MRgd5eVZ7NBFQZwBlWnJSY1BdBXZWXlZBFV4UFRYIDgxmeFohcE9hV2gkBC0vGAwLDiN5eXJpdBBUNF1mWnNSY11cVHcCDlMYQ11ISEYJUg0wLQh2YF4mV2hqTng-GR0EA2Z5GBNpMUcGMA9jUH9UaFBaUnZUWAdKQFUVHhFVCQsxK1l0YQpjV2poTispBAJMRgd5eQN8dFVEdBkiHSk5MgwGR2J3TEc2Pj45eTBMS010aA8zNAA2KScoAjxpSylMRjc9KkEnOxULPEIwHCIJPzsHCDBeGQNYUU5RDAAeDxwKLh8sNU9jNmhoXDx6W1BYXn9pYVR-YUMCZQplDH9eMAFeACYGVQVOFFxRDFZMSxsmLBgaIgsxBSAmAQYvHwAJRmYYeRN.NEUEZllmWnpfN1NbUHoAXVVIEgxASRYLDAgzLwwjNE9jVWhoGSo8Aw1MRgd5eQUpZBdUNA9jWXIAZldeX3QHXlcbEV0UThMLDAgzLwwgcE9hV2g.HC06Aw1MRgd5eQEtZ0VeYAFpWXIAZ1BfA3MFWQJNSAwVGxMIW1Y2fg50cE9hV2g7Cj8hDkhMJ2Z5bwZwZkNRYwFhWHpfYFZdV3UCXEdYU0xRSA0dAxwsFh42cE8CV2h4WGF8Xl9cV3JpeRNrdFUCIRlwKGpHEighJQgWTEVYURkXWVRMKk90IR4xIR1nRQhsXR9tWC8aEDB2KFMxJRULe1s-BW5UFwcPFmYFKwseHUhCawcIDAsnOw83dF0EHyc9Cjc8T1opCiwsPxd6YwAUJ1s0TXgiaQYJCi8&cks=ZjgxYjY4YjRlNDZjYWM1NWM4NTU1YWViMmI3YThmYjI&e=1.0)** — free for you, and PayPal gives the project a referral bonus.

## 📝 License

This project is licensed under the [MIT License](LICENSE).

**Built with ❤️ for safer AI-assisted development**
