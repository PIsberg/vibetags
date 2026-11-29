# Architecture: System Architecture

Part of the [architecture deep dive](../ARCHITECTURE.md), which indexes every part.

## System Architecture

### Component Diagram

![Component Diagram](../diagrams/component-diagram.png)

*Figure 1: High-level system architecture showing component interactions*

**Technical Flow:**
1. Developer annotates Java source code with VibeTags annotations
2. Build system (Maven/Gradle) invokes `javac` compiler
3. `javac` discovers `AIGuardrailProcessor` via SPI (`META-INF/services/`)
4. Processor scans annotations during compilation
5. Processor generates platform-specific config files to project root
6. Compiled bytecode contains zero VibeTags artifacts

### Class Diagram

![Class Diagram](../diagrams/codekarta/class-diagram.svg)

*Figure 2: `se.deversity.vibetags.processor` — parsed from source by code-karta*

The hand-drawn PlantUML class diagram that used to stand here is [archived](../diagrams/archive/):
it drew 8 of the 44 annotations and named 8 internal helper classes, of which `processor/internal/`
now holds 24 at the top level alone (129 files counting its subpackages).
Hand-maintained structure drifts, and that one had. Both halves of what it showed are parsed
from source instead — the processor above, and
[the annotation surface](../ANNOTATIONS.md#the-annotation-surface) in the annotation reference.

### Parsed diagrams (code-karta)

The component, sequence, data-flow and platform-output diagrams in the [architecture deep dive](../ARCHITECTURE.md) are hand-drawn:
they say what the design *intends*, and they show actors — a developer, Maven, javac — that no
parser can see. The SVGs under [`diagrams/codekarta/`](../diagrams/codekarta/) are parsed from the
source by [code-karta](https://github.com/PIsberg/codekarta) and say what the code currently
*is*. Keeping both is deliberate — when they disagree, that gap is real drift, and it is the
kind nothing else in the build reports.

All five are produced by one script,
[`tools/generate-architecture-diagrams.sh`](../../tools/generate-architecture-diagrams.sh), which
is also where the input scope of each is pinned:

| Diagram | Parsed from | Embedded in | What it answers |
|---------|-------------|-------------|-----------------|
| [`class-diagram.svg`](../diagrams/codekarta/class-diagram.svg) | [`processor/`](../../vibetags/src/main/java/se/deversity/vibetags/processor) | this page, above | How the orchestrator, the internals and the model relate |
| [`model/class-diagram.svg`](../diagrams/codekarta/model/class-diagram.svg) | [`processor/model/`](../../vibetags/src/main/java/se/deversity/vibetags/processor/model) | [LOAD-BEARING.md](../LOAD-BEARING.md#the-compiler-boundary-internal--model--content) | The compiler-free data model the rendering layer reads |
| [`content/class-diagram.svg`](../diagrams/codekarta/content/class-diagram.svg) | [`internal/content/`](../../vibetags/src/main/java/se/deversity/vibetags/processor/internal/content) | [PLATFORMS.md](../PLATFORMS.md#the-rendering-layer) | Which renderer, formatter and registry a new platform plugs into |
| [`annotations/class-diagram.svg`](../diagrams/codekarta/annotations/class-diagram.svg) | [`annotations/`](../../vibetags-annotations/src/main/java/se/deversity/vibetags/annotations) | [ANNOTATIONS.md](../ANNOTATIONS.md#the-annotation-surface) | Every `@AI*` type that actually exists, counted by a parser rather than by hand |
| [`sequence/aiguardrailprocessor-sequence-diagram.svg`](../diagrams/codekarta/sequence/aiguardrailprocessor-sequence-diagram.svg) | [`AIGuardrailProcessor.java`](../../vibetags/src/main/java/se/deversity/vibetags/processor/AIGuardrailProcessor.java) | [Build Sequence](processing.md#build-sequence), [LOAD-BEARING.md](../LOAD-BEARING.md#core-processing-flow) | The orchestrator's real call order — the thing `<locked_files>` protects |

Regenerate with:

```bash
sh tools/generate-architecture-diagrams.sh
```

The CLI is resolved from Maven Central, so only the first run needs a network and nothing is
vendored into the repository. The diagrams are committed rather than built in CI: they describe
shape, shape changes rarely, and a diff in one of them is a signal worth reading in a pull
request. Adding a diagram means adding it to the script *and* linking it from the doc whose
question it answers — an unreferenced SVG in a repository is a file nobody regenerates.

**Scope, not settings.** Every diagram is aimed at one package on purpose. A stitched call graph
over `processor.internal` produced 986 nodes across roughly 36000×43700 pixels — technically a
diagram, practically a data dump — and `--max-depth` does not help, because the fan-out is
horizontal rather than deep. Scope the input instead. The script also pins `--layout elk`: the
default engine lays every node of one BFS depth into a single unbounded row, which for this
processor renders about 19500px wide against ELK's 2300px.

**Two of code-karta's modes do not fit this repository**, and the script says so in a comment so
the experiment isn't repeated. `--modules-only` needs `module-info.java`; VibeTags ships no JPMS
descriptors, because the processor has to load on whatever classpath a consumer's javac hands
it, so the parsed graph comes back empty. `--state-machine` reads enum constants as states, and
the two enums here — `content.Platform` and `model.ElementTag` — are catalogues rather than
machines: the generated SVG is sixty-odd boxes with zero transition edges. The tables in
[PLATFORMS.md](../PLATFORMS.md) and [ANNOTATIONS.md](../ANNOTATIONS.md) render that shape better.

**Key Components:**

**Annotations** — package `se.deversity.vibetags.annotations`, jar `vibetags-annotations` (see the [project facts](../../README.md#project-facts) for the count). Full list, targets, attributes, and semantics: [docs/ANNOTATIONS.md](../ANNOTATIONS.md).

**Processor** — package `se.deversity.vibetags.processor`, jar `vibetags-processor`:
- `AIGuardrailProcessor` — extends `AbstractProcessor` (JSR 269); orchestrator that wires the helpers below into the JSR 269 lifecycle and does none of the work itself
- `VibeTagsLogger` — SLF4J/Logback file logger, configurable via `-Avibetags.log.*`
- `LazyFileAppender` — the appender behind that logger; it opens `vibetags.log` on the first event that survives level filtering, so a build that logs nothing leaves no file behind
- `@SupportedAnnotationTypes("*")` — processes all annotations
- Overrides `getSupportedSourceVersion()` to return `SourceVersion.latestSupported()` instead of a fixed `@SupportedSourceVersion` — the library builds/tests against Java 21, but pinning e.g. `RELEASE_17` would make javac emit a "supported source version" warning on every newer JDK a consumer compiles with
- Compile-scope dependency on `vibetags-annotations` so the processor code can reference annotation classes (e.g. `roundEnv.getElementsAnnotatedWith(AILocked.class)`) and so legacy single-coordinate consumers still get the annotations transitively.

**Internal helpers** — package `se.deversity.vibetags.processor.internal` (single-responsibility classes that do the actual work, since 0.6.0):
- `AnnotationCollector` — owns one `LinkedHashSet<Element>` accumulator per annotation type (keyed by annotation class, driven by `model.GuardrailAnnotations.ALL`), aggregating annotated elements across all `javac` rounds; also tracks the `anyAnnotationsFound` flag used for the multi-module preservation check. `model()` snapshots the accumulators into the compiler-free `GuardrailModel` the rendering layer reads — memoized until the next `collect()`/`reset()`. Buckets are created once and only cleared **in place**, because the processor holds three of them as fields
- `AnnotationValidator` — the entry point for compile-time consistency warnings. The checks are individually testable rules in `internal/validation/`: `PairRule` (contradictory annotation pairs, as a table), `CoreRules` (attributes that leave an annotation instructing nobody), `ArchitectureRule` (the Tree-API import scan for `@AIArchitecture(cannotReference)`), `ModernJavaRules` (an annotation that contradicts the declaration it sits on — records, sealed types, virtual threads, the unnamed package), `UnpairedSurrogateRule` (an attribute string holding a lone UTF-16 surrogate, which UTF-8 cannot encode). `ValidationRules` indexes rules by the annotation they scan so the round is queried once per annotation type rather than once per check. Full list in [ANNOTATIONS.md](../ANNOTATIONS.md)
- `OrphanWarner` — emits warnings when annotations are used but the corresponding ignore-file isn't present (e.g. `@AIIgnore` without `.cursorignore`)
- `ProcessorCoexistence` — names a peer annotation processor the build dropped. javac loads every processor on one path through the loader that loaded VibeTags, so a peer whose processor class that loader cannot see did not run; it is reported only when the sources use one of its trigger annotations. Its `PEERS` table was read off each processor jar's service file
- `ServiceRegistry` — maps logical service keys to file paths and resolves which services are "active" via the file-existence opt-in
- `ElementNaming` — pure helpers for `elementPath`, `elementDisplayName`, `owningElement`. Member signatures are derived structurally from `ExecutableElement` rather than taken from `Element.toString()`, whose format `javax.lang.model` leaves to the implementation: ECJ renders `public int getKeyRotationHours() ` where javac renders `getKeyRotationHours()`, and this string is the element's identity in `.vibetags-locks` and in granular rule filenames. The derivation reproduces javac's rendering exactly, since that is what every committed fixture and every consumer's generated files were produced by; `ElementNamingFormatParityTest` pins it and the `ecj-degradation` CI leg checks the two compilers agree
- `JavacSignature`: a member's signature as javac's `toString()` writes it (a field's name; a method's `<T>name(java.util.List<T>,int...)`; a constructor under its class's simple name; a type nested in a parameterised outer type after the outer's arguments, #1188), derived from the element model so ECJ produces the same string. Type-use annotations are left out, so adding a `@Nullable` cannot rename a rule file or break a lock match. Split out of `ElementNaming`, which prepends the owner; `ElementNamingFormatParityTest` and `ElementNamingTypeUseAnnotationTest` pin it against javac
- `TypeAnnotationText`: takes type-use annotations off a type only `toString()` can render (an intersection, a kind a newer language adds), skipping balanced parentheses and string or character literals in their arguments (#1204). A linear scan, not a regular expression, because SpotBugs' ReDOS detector rejects the obvious pattern. An annotation name is any run of Java identifier characters and dots (#1254). `TypeAnnotationStripTest` pins 27 exact results
- `SourceFileName`: which file a top-level type is written in, extension included, which is what a granular rule's glob has to name (#939). A kapt stub carries `@kotlin.Metadata` and is `.kt` (a file facade, kind 2, drops its `Kt`); a Groovy stub implements `GroovyObject` or carries `@groovy.transform.Trait` and is `.groovy`; a name `StubSourceNames` recorded wins when it has the right extension. Split out of `ElementNaming`; `SourceFileNameTest` pins the exact names
- `SpelledOutValues`: `MethodBodyGuardrailScanner`'s answer without the Tree API (ECJ, `vibetags-ksp`) to whether a guardrail value comes from outside the round (#1062): a string counts unless its Java literal is in the annotated element's file or another root's, a number or boolean unless it is there as a whole token, an enum constant or class literal never; and the text must stand where a source could give it to an annotation (after an assignment `=`, as an annotation's argument, in a `{...}`, `[...]` or `arrayOf(...)` array), not returned, passed to a call or compared (#1257). A file nobody can read vouches for nothing. One per compilation, so each file is read once. `MethodBodyGuardrailScannerTextFallbackTest` pins the exact counts
- `GuardrailContentBuilder` — the coordinator that renders every active service by delegating to its `PlatformRenderer`, and returns the service-key → content map with the per-element granular rules. `build()` runs its phases in the order the map holds them: the opted-in file services as given, the implicit children of active parents (the Codex sidecar, the `*_safety` files), then `.aiexclude`; `GuardrailContentBuilderPhaseOrderTest` pins that order. No I/O.
- `AnnotationLabels` — the `@AI...` label an annotation type is known by in the log summary and in a transitive manifest's `annotation` field; one function, so a manifest's writer and reader cannot disagree about the spelling
- `GuardrailModelBuilder` — the only way to make a `GuardrailModel`: sorts every bucket by element identity, deduplicates and sorts inherited rules, and derives the element ids, the reference count and `anyAnnotationsFound`. That sort is what makes generated output identical on every machine, so `ArchitectureRulesTest` lets no other class call the model's constructor
- `GuardrailModelViews` — models derived from a `GuardrailModel`: the always-loaded and `TESTING.md` halves of a test round (`safetyOnly`, `withoutSafety`), the `-Avibetags.exclude` view (`excluding`), and the labelled buckets the log summary walks. Each view is rebuilt through the model's builder, so it is sorted exactly like its source
- `GuardrailFileWriter` — atomic, marker-aware file writes, YAML front-matter preservation, legacy (pre-marker) block migration, and orphan cleanup for granular rule files. Since 0.7.1 also owns the cache-fast-path entry to `writeFileIfChanged` and a streaming byte-compare for non-marker files. Where a block's markers and a file's front matter are is `MarkerLines`' and `FrontMatter`'s to say.
- `MarkerLines`: where a VibeTags marker is in a file's text, by the rules the writer reads it with: a marker counts only on a line of its own (`indexOfMarkerLine`), a block start only outside a CommonMark code fence (`indexOfBlockStart`, #1161), a pair is broken when a start has no end after it or an end no start (`hasBrokenMarkers`), and a marker inside a generated body is defused with a zero-width space (`neutraliseMarkers`). The writer, the JSON and TOML span mergers, the duplicate-key check, `ServiceRegistry` and `vibetags doctor` all read blocks through it, so none of them can find a block another one misses. `MarkerLinesTest` pins each rule
- `FrontMatter`: where a YAML header that opens a file ends (`end`): both fences own their line and start it, so an indented `---` in a block scalar is content (#1241), and every line between reads as YAML. Used by the writer to replace a rendered header whole and by `SidecarBodyMerge` to state a shared header once
- `GranularRulesWriter` — writes per-class `.mdc`/`.md` files for Cursor / Trae / Roo / Windsurf / Continue / Tabnine / Amazon Kiro / Claude Code / GitHub Copilot and the other granular directories, and orchestrates orphan cleanup via the file writer
- `WriteCache` — per-output-file content cache backed by a `.vibetags-cache` sidecar at the project root; lets `GuardrailFileWriter` skip the read+compare path on no-change rebuilds. **Detailed in [Design Decision 5](design-decisions.md#5-write-cache-since-071).** _(since 0.7.1)_
- `AtomicFileReplacer` — replaces the files every module of a parallel reactor shares (the sidecars, `.vibetags-cache`, `.vibetags-baseline`): a temp name no other writer can produce, then a rename that retries with jittered exponential backoff while Windows refuses it because a sibling has the target open. `GuardrailFileWriter` stages its own temp files but renames with the same `ATOMIC_REPLACE` mover
- `ModuleSidecar` — per-module rendered-body store (`.vibetags-mod-<moduleId>` files at the VibeTags root) enabling multi-module aggregation: every module persists its own contribution, and each compile merges all sidecars into the shared marker files using `VIBETAGS-MODULE:` sub-markers. Sidecar format v2; v1 files (written by processors that derived module identity from the working directory — issue #278) are pruned on read. How the stored bodies become one file's text is `SidecarBodyMerge`'s job; `ModuleSidecar.mergeFor`, `contributionsFor` and `mergeModuleBodies` keep their signatures and delegate to it.
- `SupersededRegions` — which of several overlapping module identities are leftovers, decided for `ModuleSidecar.readAll` from four values per region (id, module path, annotated element ids, freshest sidecar time): a region its nested modules know strictly more than goes whatever the times, and equal claims above, below or on one path go to the fresher, with an unreadable time never deciding. A pure function, so `SupersededRegionsTest` states the rule without a sidecar file
- `GranularMerge` — every module's contribution to each granular rule file folded into the one the writer renders, for `ModuleSidecar.mergeGranular` (the reactor-root rules directory, regions wrapped in sub-markers) and `mergeModuleGranular` (one module's own, its source sets joined). Folds by region first, then gives every stem that differs only in capitalisation the same contribution (#525), keeping a region's identical contribution once and joining headings by value (#579). Order follows the sidecars' and is pinned by `GranularMergeShapeTest`
- `ScopedIndexHoist` — the scoped-rules index of a reactor root's Markdown aggregate written once after the module blocks instead of once per module (#930), for `ModuleSidecar.mergeFor`. Only sections of the shape `GranularIndexSection` renders with one shared preamble are hoisted, and only when at least two modules carry one; anything else leaves every block as it was. `ScopedIndexHoistTest` pins each case
- `SidecarBodyMerge`: how the bodies the sidecars carry become one file's text: the shared reactor file (regions grouped so a module's source sets share one sub-marker pair, front matter and prologue hoisted, one YAML document for a platform that declares a `YamlMergeShape`, lean-index digests and pointers), what a `WholeFileMerge` is handed, and a module's own nested output across its source sets. Disk-free: whatever needs the filesystem is stashed on the sidecars by `ModuleSidecar.readAll` first. `ModuleSidecarMergeShapeTest` and `ModuleSidecarBodyMergeTest` pin its output exactly
- `SidecarScans`: the two streaming reads of a sidecar, behind `ModuleSidecar.unreadableSidecarNames` (whether `load` would refuse the file as unreadable or from a newer format, #592) and `ModuleSidecar.loadSummary` (what `onRecord` needs: identity, element ids and whether each unrouted body is blank). Each reads one 8,192-character buffer at a time instead of materialising the file (#833) and must reach exactly `load`'s verdict; the format itself (keys, version header, trailer, `FormatVersion`, `LineKind`) stays defined in `ModuleSidecar`. Three agreement tests hold the two to `load` case by case
- `SubMarkers`: the comment style (`MARKDOWN` or `HASH`) a `VIBETAGS-MODULE` sub-marker is written in, choosing between the `ModuleSidecar.SUB_MARKER_*_FORMAT` constants; shared by `SidecarBodyMerge` and `GranularMerge`
- `CrossModuleMerge` — what a round of a multi-module build publishes for each service: every module's merged view (`ModuleSidecar.mergeFor` for a file with markers, the renderer's `WholeFileMerge` for JSON and TOML) or this module's own rendering, with the reason for the second logged at DEBUG on every path. A pure function of the content, the service files and the sidecars, called through `AIGuardrailProcessor.mergeAcrossModules` by generation and check mode alike
- `PartialMergeDiagnostics`: the warnings raised right after the sidecar read about a merged file that is missing a module's guardrails or points at rule files no build will write: an unreadable sidecar, an unusable `.vibetags-mirror`, a platform opted into or a granular directory opted out after a module last compiled, a sibling's rule file gone from disk, and one element claimed by two regions. Each names the build that fixes it, since only the other module's own compilation can. Called from `AIGuardrailProcessor.warnAboutPartialMerges`, the one call site, on the regenerating build and again on a rebuild that changes nothing (#1063)
- `GranularFormat`: the granular format table `GranularRulesWriter` writes through, one entry per service in the historical write order: its extension (Cursor `.mdc`, Copilot `.instructions.md`, the rest `.md`), its front-matter shape (Cursor's and Trae's bare comma-joined `globs:`, Continue's YAML list, Claude Code's and Cline's `paths:`, Copilot's `applyTo:`, Windsurf's and Devin's `trigger: glob`, or none) and its heading. Each shape is a vendor contract with its evidence in docs/PLATFORMS.md; `GranularFrontMatterGoldenEndToEndTest` pins every platform's header
- `CommaFreeGlobs`: rewrites a glob list for a header whose reader splits on commas: each brace group becomes one glob per alternative, nested groups included, a comma no balanced group explains becomes `?`, and duplicates go, first kept (#685, #696)
- `LegacyBlock`: the pre-marker upgrade's text rules for `GuardrailFileWriter`: whether a file still carries a legacy VibeTags block (the generated header owning its line, bare or HTML-commented; a header quoted in prose does not count), and what survives stripping it: a hand-written prefix (a single title line glued to the header is ours and goes), and for an XML-shaped block the text after `</project_guardrails>` and its trailing `<rule>` lines (#936). A Markdown block ran to the end of the file, so nothing after it is kept. `LegacyBlockTest` pins the exact output
- `ProcessorOptions`: how `init()` reads its `-A` values: `bool` (bare is true, `true`/`false` in any case, anything else warns and keeps the default, so `-Avibetags.check=yes` can no longer silently generate), `path` (an unusable path warns with its reason, control characters removed, and is ignored instead of throwing out of `init`), and `nonNegativeInt` (0 means no limit; nonsense warns). Each falls back rather than throws, because an exception there fails the consumer's build. `ProcessorOptionsTest` pins the values and warnings
- `ModuleIds`: how a compilation root is named. `computeModuleId` gives the sidecar filename suffix and the id in every `VIBETAGS-MODULE` marker (`_root_`, the relative path joined with `_`, or for a module outside the root its name cut to 24 characters plus the `String.hashCode` of the forward-slashed relative path, the same from any checkout, #436); `computeModulePath` the path the staleness check resolves; `scopedModuleId` the per-source-set sidecar id (`<id>__<sourceSet>`, #330); `isUnidentifiableModule` whether only a hash could name it (#331). Pure functions; a changed result renames consumers' sidecars and rewrites their markers, so `ModuleIdsTest` pins each rule with exact values
- `ModuleIdentityDiagnostics`: the warnings about a compilation whose module identity will cost it guardrails: generated as its own root although a reactor declares it (#296), every buildless Gradle subproject resolving to the root's identity, filed under a content hash beside named modules (#331), or filed under another live module's id (#869). A javac round cannot tell which module it belongs to, so each names `-Avibetags.root` or `-Avibetags.module` as the fix. Called through the processor's `warnIfDetachedFromReactor`, `warnIfModuleUnidentifiable` and `warnAboutModuleIdCollision`, on the regenerating build and on the early exit alike
- `Uncommented` — script or source text with its comments taken out, in two forms of the same length: the code as written, and the code with the contents of every string literal blanked. For the two places that find a declaration by pattern rather than by parsing, `ReactorRootDetector` (a Gradle settings script's `include`s) and `StubSourceNames` (the `.groovy` file that declares a type), so that neither reads a commented-out declaration, a word inside a string, or a `/*` inside a string as the start of a comment. Knows single-line and triple-quoted literals
- `ModuleRootResolver` — resolves the compiled module's root directory *and source set* by walking up from a source file of a live round to the nearest `pom.xml`/`build.gradle(.kts)`, returning a `ModuleIdentity`; this is the module identity fed to `ModuleSidecar`. It reaches the source file through the javac Tree API when available and otherwise through `Elements.getFileObjectOf` (Java 18+) — necessary because Gradle wraps the `ProcessingEnvironment` for incremental processing and `Trees.instance` rejects anything but javac's own (issue #331). Falls back to the JVM working directory when neither is available or sources are in-memory.
- `ModuleIdentity` — record of `(module root, source set)`. The source set (`main`, `test`, `integrationTest`, …, read from the `src/<name>/` segment) gives each javac invocation over the same module its own sidecar file, so a `test-compile` round cannot overwrite what `compile` wrote (issue #330).
- `ModuleOutputWriter` — per-module (nested) output: writes a module's own guardrails into that module's own directory (opt-in by file/dir existence there), by re-running the single-module pipeline scoped to the module. It does not merge across *modules*; it does concatenate the sidecar bodies of this module's own source sets, and it spares their granular stems during cleanup. The reactor-root files are unaffected.
- `RoleConfig` — parses a `.vibetags-roles` config (name → globs/FQNs) and routes annotated owners into human-named topic files via `GranularRulesWriter`; first-match wins, unmatched owners keep their per-class file. Glob matching is done against a path built from the model, the package directory and the type's source file name (`com/x/Invoice.kt`; `com/x/FooController.java` for a nested `FooController.Request`), never the real filesystem path, so it works under non-javac/in-memory compilation. Null when the file is absent (per-class behavior); its content hash is folded into the build fingerprint. Lives in `processor.internal.content`: the rendering layer reads it through `RenderingContext.roles()` and may not depend on `internal`, and it is a service (file I/O, glob compilation, a memo), not model data.
- `TransitiveRules` — the text and the order of inherited rules: `memberSummary` (what the renderers print and `BuildFingerprint` hashes for a rule's attributes, one function so the two never disagree) and `ORDER` (package, annotation, origin, attributes), which the model builder, the manifest writer and the advisory cap all sort by. Lives in `processor.internal.content` beside `TransitiveSection`
- `ContentHash` — the 8-hex content hash shared by `BuildFingerprint`, `WriteCache`, `RoleConfig`, and `MirrorConfig` (through `BuildFingerprint`). A function, not data, so it lives in `processor.internal.content` beside `RoleConfig`, where both halves of the processor can reach it.
- `PathStrings` — the forward-slash form of a path (`forwardSlashes`, and `relative(base, path)`) that sidecars, the write cache, module ids and diagnostics compare across machines. Every `internal` class goes through it rather than its own `replace('\\', '/')`; `AIGuardrailProcessor` still has its own copies (#1101).
- `Ancestors` — the bounded upward directory walk (`firstMatching(from, test)`, the starting directory and 63 ancestors) behind `ModuleRootResolver.nearestBuildFileAncestor` and `ReactorRootDetector.findReactorRootAbove`.

**The model** — package `se.deversity.vibetags.processor.model` (the compiler-free seam between the javac-facing half and the rendering half):
- `GuardrailModel` — the immutable snapshot every `PlatformRenderer` reads, data only: one bucket of `TaggedElement` per annotation type, sorted by element identity (path, then kind), plus the `@AILocked` source positions and the `anyAnnotationsFound` flag
- `TaggedElement` — one annotated element as plain data: the five precomputed name forms (`path`, `qualifiedName`, `simpleName`, `displayName`, `granularQName`), its `ElementTag` kind, its owning type/package, and the `@AI*` annotation instances themselves. Equality is by path + kind — a value identity, so a granular-rules map can key on it without pinning javac's object graph past the round that produced it
- `ElementTag` — a name-for-name mirror of `javax.lang.model.element.ElementKind`, plus `UNKNOWN` for "the compiler reported no kind". The names are a published contract (the `kind` field in `.vibetags-locks`, and lower-cased granular headings), pinned by `ElementTagMappingTest`
- `GuardrailAnnotations` — the single ordered registry of collected annotation types; adding a guardrail annotation is one line here
- `SourceLocation` — file + 1-based inclusive line range for `.vibetags-locks`; best-effort, absent under non-javac compilers

Nothing in this package may import `javax.lang.model`, `javax.annotation.processing`, `javax.tools`, or `com.sun.source`, and nothing in it may depend on the processor or its internals. `ArchitectureRulesTest` enforces both directions, along with the matching rule for the content layer. See `docs/LOAD-BEARING.md` for why the seam exists — chiefly that an `Element` is only valid while its round is live, and the parallel write phase runs after the last one closes.

This split keeps each helper around 50–600 lines, well-tested in isolation, and makes the orchestrator's `generateFiles()` method a 50-line read.
