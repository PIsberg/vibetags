# Method complexity in the CLI and KSP modules

- **Date:** 2026-12-19.
- **Scope:** `vibetags-cli/src/main/java` and `vibetags-ksp/src/main/java` at commit b86ad680
  (`main`). [The 2026-11-22 run](2026-11-22-quality-gate-whole-code.md) measured the processor only.
- **Status:** point-in-time analysis, not current reference. The gate in
  [`tools/quality-gate`](../../tools/quality-gate/README.md) measures only the processor's source
  root, so nothing in CI holds these two modules to its complexity thresholds.
- **Question:** which methods in the two unmeasured modules are over the gate's thresholds?

## Method

`pmd:check` in each module with [`complexity-ruleset.xml`](../../tools/quality-gate/complexity-ruleset.xml)
in place of `pmd-ruleset.xml`, so the thresholds are the gate's own: CognitiveComplexity 15 and
NcssCount 60. Only complexity was measured. Coverage was not; duplication is already held at zero
clones of 100 tokens by `cpd-check`, which both modules run.

## Result

27 findings in 23 methods: 12 methods in the CLI, 11 in KSP.

| Method | Cognitive complexity | NCSS |
|---|---|---|
| `cli.KotlinValueClassScan#scanDeclarations` | 64 | 86 |
| `ksp.internal.StubBuilder#property` | 51 | 71 |
| `ksp.internal.KotlinExtent#end` | 39 |  |
| `cli.KotlinValueClassScan#classHeader` | 38 |  |
| `ksp.internal.StubBuilder#buildClass` | 38 | 69 |
| `cli.InitCommand#run` | 37 | 68 |
| `cli.ContextWeight#run` | 35 |  |
| `cli.DoctorCommand#checkReactorWiring` | 31 |  |
| `cli.KotlinValueClassScan#constructor` | 23 |  |
| `ksp.internal.JvmTypes#argument` | 21 |  |
| `cli.KotlinValueClassScan#accessorLoss` | 20 |  |
| `cli.Main#run` | 20 |  |
| `cli.KotlinValueClassScan#function` | 19 |  |
| `cli.KotlinValueClassScan#blankCommentsAndStrings` | 19 |  |
| `ksp.internal.KotlinExtent#skipString` | 18 |  |
| `cli.DoctorCommand#modulesOf` | 17 |  |
| `ksp.internal.JvmTypes#render` | 17 |  |
| `ksp.internal.KotlinExtent#isAnnotationOnly` | 17 |  |
| `ksp.internal.KotlinExtent#continuesAfter` | 16 |  |
| `ksp.internal.KotlinExtent#skipNonCode` | 16 |  |
| `ksp.internal.StubBuilder#recordSupertypes` | 16 |  |
| `cli.ContextWeight#sections` | 15 |  |
| `ksp.internal.StubBuilder#constructor` | 15 |  |

The annotations module was not measured: it declares annotation types, which have no method bodies.
