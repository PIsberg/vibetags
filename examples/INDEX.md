# Examples coverage index

What each example exercises and how CI verifies it, audited against
`.github/workflows/build.yml` on 2026-08-31, manifest row updated 2026-09-05, YAML-merge row 2026-09-12. [README.md](README.md) is the narrative guide for
picking an example to read; this file is the coverage ledger. When the two disagree, the workflow
file wins: every gate named below is a step that exists there.

## Per-example matrix

Annotation counts are distinct `@AI*` names in the example's sources, counted by grep on the audit
date. "Drift gate" is what CI does to the example's committed generated files after rebuilding it.

| Example | Build | Modules | Distinct `@AI*` | Drift gate in CI | Content assertions in CI |
|---|---|---|---|---|---|
| [`basic/`](basic/) | Maven and Gradle | 1 | 44 | byte for byte, whole directory | log contract on `vibetags.log`; cache-off rebuild byte-identical |
| [`enforcing/`](enforcing/) | Maven | 1 | 3 | byte for byte, whole directory | build red on drifted `@AILocked` signature; violation names the baseline entry |
| [`processor-compat/`](processor-compat/) | Maven | 1 | 2 | byte for byte, whole directory | Lombok and MapStruct ran beside VibeTags under `-Werror`; a VibeTags-only processor path fails with both peers named |
| [`multimodule/`](multimodule/) | Maven | 5 | 44 | byte for byte, plus check mode | recovery, roles, mirror, locks, transitive origin |
| [`multimodule-indexed/`](multimodule-indexed/) | Maven | 2 | 44 | check mode | root collapses to an index; safety buckets stay inline |
| [`all-tiers/`](all-tiers/) | Maven | 2 | 44 | check mode | tier split: buckets inline, Tier-2 isolation, Tier-3 front matter |
| [`gradle-multimodule/`](gradle-multimodule/) | Gradle | 5 | 44 | byte for byte, plus opt-in check mode (`-PvibetagsCheck`) | module regions, scoped rules, locks, roles, transitive origin |
| [`gradle-shared-buildfile/`](gradle-shared-buildfile/) | Gradle | 2 | 2 | `CLAUDE.md` only | both module identities survive |
| [`gradle-flat/`](gradle-flat/) | Gradle | 2 | 2 | `CLAUDE.md` only | module ids are names, not path hashes |
| [`gradle-composite/`](gradle-composite/) | Gradle, `includeBuild` | 2 builds | 2 | `CLAUDE.md` only | both builds land in one root file |
| [`kotlin/`](kotlin/) | Gradle + kapt | 1 | 4 | byte for byte, whole directory | Kotlin elements appear, stub signatures included; inherited rules from a pre-extracted manifest render under their origin, the `manifest.max` cap drops exactly the advisory rule; a `.github/instructions/` rule is scoped to its `.kt` file (#939) |
| [`kotlin-ksp/`](kotlin-ksp/) | Gradle + KSP | 1 | 4 (`kotlin/`'s sources) | byte for byte against `kotlin/`'s committed files, `.github/instructions/` included | the dropped value-class guardrail is warned about |
| [`groovy/`](groovy/) | Gradle | 1 | 3 | byte for byte, whole directory | annotated class and method appear; the `@AIPrivacy` field does NOT (groovyc stubs carry no fields) |
| [`scala/`](scala/) | Gradle | 1 | 2 | byte for byte, whole directory | annotated Java class appears, Scala class does not |

### Which examples carry a YAML merge-shape platform

`multimodule/` and `gradle-multimodule/` are the drift gate for `PlatformRenderer.mergeShape()`,
so every YAML platform that declares one is opted into both: `.coderabbit.yaml`, `.roomodes`,
`.aider.conf.yml` (since 2026-09-12) and `.gitlab/duo/mr-review-instructions.yaml` (since
2027-01-01). A YAML platform added to
`basic/` alone has its shape checked by `YamlMergeShapeContractTest` against a single rendering and
never against a real reactor merge, which is how `.aider.conf.yml` first shipped re-emitting its
entry at column 0 in a reactor and column 2 in a single module.

## Feature map

Which example to read for a given processor feature.

| Feature | Where |
|---|---|
| All 44 annotations in use | `basic`, `multimodule`, `multimodule-indexed`, `all-tiers`, `gradle-multimodule` |
| Every supported platform's output committed | `basic`, enforced by `ExampleOptInCoverageTest` rather than by convention. It had lapsed: `.gemini/rules` shipped in #320 and no example opted into it until the 2026-09 sweep, so Gemini's granular output and the `GEMINI.md` index collapse had no committed fixture for four releases. Cline's `.clinerules/` directory was the one exemption until 1.4 removed the single `.clinerules` file that shared its path (#645); `basic` carries the directory now. |
| Enforcing mode (`-Avibetags.enforce`, `.vibetags-baseline`, `-Avibetags.baseline.update`) | `enforcing` |
| Other annotation processors on the same path (Lombok, MapStruct), and the dropped-processor warning | `processor-compat` |
| Sidecar merge into a root aggregate | every reactor example |
| Granular rules grouped by role (`.vibetags-roles`) | `multimodule`, `multimodule-indexed`, `all-tiers`, `gradle-multimodule` |
| Root aggregate as index (`.vibetags-root-index`) | `multimodule-indexed`, `all-tiers` |
| Test-source mirroring (`.vibetags-mirror`) | `multimodule/tests/`, `gradle-multimodule/tests/` |
| Test-code guardrails routed to `TESTING.md` | `basic` (single module, both halves of the split: `src/test/java/com/example/testing/`), `multimodule` (reactor merge, one region per module with a test round, from `core/src/test/java/`) |
| Locks report (`.vibetags-locks`) | `multimodule`, `gradle-multimodule` |
| Transitive manifests, publish and consume (`.vibetags-manifest`, `.vibetags-transitive`) | `multimodule`, `gradle-multimodule` |
| Check mode | `multimodule` (Maven property), `gradle-multimodule` (`-PvibetagsCheck`), `all-tiers`, `multimodule-indexed` |
| Write cache disabled (`-Avibetags.cache=false`) | `basic` (CI rebuilds with it and asserts byte-identical output) |
| Codex sidecar | `gradle-multimodule` (`.codex/rules/`) |
| `AGENTS.md` fallback | `basic` |
| kapt over Kotlin sources | `kotlin` |
| Granular rules for Kotlin sources (`.kt` globs, #939) | `kotlin` (kapt), `kotlin-ksp` (KSP), compared with each other |
| Groovy joint-compilation stubs, field drop gated | `groovy` |
| scalac's missing JSR 269 support, gated not claimed | `scala` |
| Processor options exercised by a build file | `root`, `module`, `check`, `enforce`, `baseline.update`, `cache`, `log.level`, `log.path`, `project` |
| Manifest fallback options (`manifest.dir`, `manifest.max`) | `kotlin` (kapt reads a pre-extracted manifest from `vibetags-manifests/` and caps advisory rules at 1; CI asserts the origin, the safety rule and the dropped advisory rule). `manifest.packages` is still documented only, in the `.vibetags-transitive` comments |
| The companion CLI, run | CI runs `doctor --dir examples/groovy` (it must name the dropped `contactEmail` field) and `init --list --dir examples/basic` (it must print the platform keys and create nothing) — issue #533 |

## Not covered by any example

Verified absent by grep over `examples/` on 2026-08-31. Each entry says what a reader cannot
currently see demonstrated.

1. **`manifest.packages`.** The explicit-lookup-key variant of the manifest fallbacks needs a
   dependency JAR that carries manifests on the compile classpath, which no example has;
   `manifest.dir` and `manifest.max` are exercised by `kotlin/` since issue #534. It is documented
   where a reader will meet it, in the `.vibetags-transitive` comments, and exercised by library
   tests only.
