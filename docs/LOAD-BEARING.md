# Load-bearing behaviors

> Moved out of `CLAUDE.md` so the always-loaded context stays small. The invariants that must
> not be broken are summarised there; this file is the reasoning behind each one.

Full technical deep dive (system diagram, data flow, design decisions, limitations): `docs/ARCHITECTURE.md`.

### Core processing flow

`AIGuardrailProcessor.process()` runs during `javac` compilation of the **consumer** project (not the library itself — the library disables annotation processing with `-proc:none`, apart from the `self-annotate` profile):

1. Collects all annotation elements across **all compilation rounds** into `LinkedHashSet`s (one per annotation type)
2. Returns `false` from `process()` so other processors can still see the annotations
3. On `processingOver() == true`, calls `resolveActiveServices()` — only files that already exist on disk are regenerated (file presence = opt-in)
4. Writes to `Paths.get("").toAbsolutePath()` (project root of the consumer), or to `vibetags.root` if set

That is the summary. The literal call order — every method the orchestrator invokes, numbered
in the order it invokes it — is parsed straight out of `AIGuardrailProcessor.java` into
[`diagrams/codekarta/sequence/aiguardrailprocessor-sequence-diagram.svg`](diagrams/codekarta/sequence/aiguardrailprocessor-sequence-diagram.svg).
Read it when the question is *what actually runs, and when*, rather than *why*: this file
answers the second, the diagram answers the first, and neither is a substitute for the other.

It is worth having because `generateFiles()` is under `<locked_files>` for exactly this reason —
its step order (fingerprint check → sidecar write → sidecar read → merge → file write → cache
flush) is load-bearing, and reordering two steps produces no error, just silently skipped
regeneration or corrupted multi-module output. A hand-drawn sequence diagram of that order would
be a second thing to keep in sync with the code; a parsed one cannot drift, only diff.
Regenerate with
[`tools/generate-architecture-diagrams.sh`](../tools/generate-architecture-diagrams.sh); the
whole parsed set is described in
[architecture/components.md](architecture/components.md#parsed-diagrams-code-karta).

### File-existence opt-in

The processor never creates new files. To activate a platform, create the file first, then compile:

```bash
touch CLAUDE.md .cursorrules   # in the consumer project root
mvn compile
```

To deactivate, delete the file — it will never come back.

**AGENTS.md sole-file fallback.** `AGENTS.md` (the `codex` service) doubles as a near-universal agent-instructions file and is frequently kept only as a thin pointer to another tool's file, so `resolveActiveServices()` treats it as a write target **only when it is the sole AI config file present** — otherwise `codex` is dropped, which also disables the Codex rules sidecar (`.codex/rules/`). Escape hatch: a file that already contains a `VIBETAGS-START`/`VIBETAGS-END` pair was written by VibeTags in the first place, so it stays an active write target alongside other config files.

### Marker-based updates

Generated content is written between markers so a file can hold hand-authored content alongside generated guardrails:

- **HTML comments** (CLAUDE.md, llms.txt, llms-full.txt): `<!-- VIBETAGS-START -->` / `<!-- VIBETAGS-END -->`
- **Hash comments** (.cursorrules, .aiexclude, ignore files): `# VIBETAGS-START` / `# VIBETAGS-END`
- **No markers** (`.pr_agent.toml`): complete overwrite, but only of a file
  that is empty or carries the generated header. A hand-written `.pr_agent.toml` gets a delimited
  span inside its two `extra_instructions` strings instead, every other byte kept (`TomlValueSpans`,
  #933); any other hand-written configuration is left untouched, with a build warning
  (`GuardrailFileRecoveryEndToEndTest`)

A marker inside a fenced code block (```` ``` ```` or `~~~`) is an example, not a delimiter: a
file that documents VibeTags can show the pair in a fence, and the block is looked for outside it
(`MarkerInProseTest`). What counts as a fence is CommonMark's rule, not "a line starting with three
backticks": a fence closes only on a line of the same character at least as long as the one that
opened it, and a backtick line whose remainder contains a backtick is an inline code span. Read
more loosely, ordinary hand-written Markdown above the block left it looking like code for the
rest of the file, and every build appended another block (#1161).

A START marker with no END is repaired only when the generated header follows it, so the text after it is a generated block that lost its END; otherwise the START line is stray, the text after it is hand-written, and the file is left untouched with a WARNING (`GuardrailFileRecoveryEndToEndTest`, #865). A round with no annotations does not repair it either.

Every write replaces the file atomically through a temp file, and keeps the file's POSIX
permissions (a new file gets owner read/write and, where the directory grants it, read for group
and others, never write for them, #871).

A UTF-8 byte order mark an editor saved at the start of a marker file is looked past when the
markers are searched for and written back in place (`GuardrailFileRecoveryEndToEndTest`). A file
that is not UTF-8 at all (UTF-16, or a legacy single-byte encoding) is never transcoded: it is
left byte-for-byte as it is, and the warning names the encoding and says to re-save it as UTF-8
(#878, `GuardrailFileWriterEncodingTest`).
- **Markers inside string values** (`greptile.json` only): the file is the user's, and VibeTags owns a delimited span inside its `instructions` and `ignorePatterns` strings. The span is spliced into the original text, so every byte outside it survives; a document that cannot be merged without guessing is left untouched with a warning (`JsonValueSpans`, `JsonValueSpansTest`, `GreptileEndToEndTest`)

YAML front-matter in `.mdc`/`.md` files sits before the markers. A header is recognised only when both `---` fences own their line and every line between them reads as YAML (a mapping entry, list item, comment or indented continuation): a hand file that opens with a horizontal rule has no header, and a `---` inside a value is not a fence (`GuardrailFileWriterEdgeCaseTest`). A hand-written header on a file whose renderer emits none (`CLAUDE.md`, a Junie or Void rules file) is preserved untouched. A header VibeTags renders itself (the `globs:` / `paths:` / `applyTo:` list of a granular rule file, the Claude skill's `name`/`description`) is generated content and is refreshed on every update like the block, so a role that gains a glob or an FQN-only role that gains a member reaches the file's scope (`WriteFileFrontMatterTest`, `RoleBasedGranularEndToEndTest`). Files written by an older VibeTags (without markers) are migrated on the next compile; the hand-written text around the old block is kept, and only the single title line the pre-marker writer glued above its header counts as boilerplate.

### Output files

Every supported AI platform (Cursor, Claude, Gemini, Codex, Copilot, Windsurf, granular per-class rules, AI PR reviewers, context packers, …) and every generated config file is counted on the [README project-facts line](../README.md#project-facts), pinned by `ProjectFactsConsistencyTest`. Full file/platform/format table: `docs/PLATFORMS.md`.

### Aggregate ↔ granular de-duplication (scoped-rules index)

Seven platforms have both an always-loaded aggregate file and a glob-scoped granular directory: `CLAUDE.md`↔`.claude/rules/`, `.cursorrules`↔`.cursor/rules/`, `.windsurfrules`↔`.windsurf/rules/`, `.github/copilot-instructions.md`↔`.github/instructions/`, `GEMINI.md`↔`.gemini/rules/`, `QWEN.md`↔`.qwen/rules/`, `CODEBUDDY.md`↔`.codebuddy/rules/`. When **both** are opted in, the aggregate renderer collapses to a **scoped-rules index**: only the always-loaded safety buckets stay inline (`@AILocked`, `@AICore`, `@AIPrivacy`, `@AIIgnore`, `@AIAudit`, `@AISecure`), plus an index naming each element once, grouped one line per package so the package is not repeated per element (`<elements in="a.b">C, D</elements>` is `a.b.C` and `a.b.D`, #839; `GranularIndexSection`); every other bucket moves to the granular files. An element whose scoped file holds only safety-tier stanzas gets no line, because everything in that file is already inline (#839); its file is still written. The scoped file's name is derived from the element path (every non-alphanumeric character becomes `-`), stated once in the index note rather than repeated per entry; only an element a `.vibetags-roles` config routes onto a shared role file carries an explicit path, written once for every element of one package in that file (`<elements in="a.b" rules=".claude/rules/api.md">C, D</elements>`, #931). In a reactor root's Markdown aggregate the index heading and its note are written once, after the module blocks, with every module's lines under them, rather than once per module (#930). The index note for `GEMINI.md` does not say the scoped files load on their own, because Gemini CLI never reads `.gemini/rules/`; it tells the agent to open the file with `read_file` (#669).

Gating is per platform via `GranularIndexSection.governingGranularKey` — `CLAUDE_LOCAL` maps to `claude_granular` (so `CLAUDE.local.md` mirrors `CLAUDE.md`), while renderers that reuse the Cursor/Claude format but read no scoped directory (goose, Replit, Junie, the Claude skill) map to `null` and always render in full. Single-opt-in output is unchanged. The owner set is computed once in `GuardrailContentBuilder.build()` and passed on `RenderingContext.granularOwners()`.

Cline's directory form has no aggregate beside it: `.clinerules` is the directory itself, and the single file VibeTags wrote at that path until 1.4 is gone (#645). It keeps invariant 6 through a file inside the directory instead: `cline_safety` (`.clinerules/+vibetags-safety.md`, no front matter, always loaded by Cline) is implicitly rendered whenever `cline_granular` is active, by `ScopedSafetyRenderer`, from the same indexed preamble and inline safety sections `.cursorrules` uses. It is an aggregate-path service, so the marker merge and the reactor merge apply unchanged; `GranularRulesWriter.cleanupAll` excludes every file another service writes inside a granular directory, which is what stops the orphan sweep scrubbing it (#648). Antigravity, Kiro, Qoder and OpenHands are in the same position and get the same file from the same renderer (`antigravity_safety`, `kiro_safety`, `qoder_safety`, `openhands_safety`), each with whatever makes that tool load a file every time; when VibeTags also writes an aggregate the tool always loads, the file only names it.

Devin Desktop's two rules directories get the same kind of file for a different reason: every rule VibeTags writes there is `trigger: glob`. `windsurf_safety` and `devin_safety` (`+vibetags-safety.md` inside `.windsurf/rules/` and `.devin/rules/`, `trigger: always_on`) are implicitly rendered whenever their directory is active, by `WindsurfRenderer`, from the Windsurf-worded indexed preamble and inline safety sections. When `.windsurfrules` is active, or for `.windsurf/rules/` when `.devin/rules/` is, the file only names that carrier, so the tier is not loaded twice. Because these files open with front matter, `ModuleSidecar.mergeFor` writes a front matter every module's body shares once, above the module sub-markers; before that the reactor merge buried each header inside a sub-marker (#684).

**This repo dogfoods it**: the block at the bottom of this file is a scoped-rules index; the per-element detail lives in `.claude/rules/`, which your tooling loads on demand by glob.

### Annotations

44 `@AI*` annotations, all `RetentionPolicy.SOURCE`. Full table, semantics, and validation-warning list: `docs/ANNOTATIONS.md`.

### The compiler boundary: `internal` → `model` ← `content`

The processor has two halves and one seam between them.

**Above the seam (`processor/internal/`)** is everything that talks to javac: `AnnotationCollector`
drains `RoundEnvironment`, `ElementNaming` walks the `Element` hierarchy, `SourcePositionResolver`
and `MethodBodyGuardrailScanner` read the Compiler Tree API, `AnnotationValidator` reports through
the `Messager`.

**The seam (`processor/model/`)** is plain data: `GuardrailModel` (the buckets), `TaggedElement`
(one annotated element, with its name forms precomputed and its `@AI*` annotation instances carried
as-is), `ElementTag`, `SourceLocation`, `GuardrailAnnotations.ALL`.

**Below the seam (`processor/internal/content/`)** is rendering, and it never sees a compiler.
`AnnotationFormatter.format(TaggedElement, …)` and `PlatformRenderer.render(GuardrailModel, …)` are
the only two entry points, so all ~90 formatter and renderer files can be exercised without invoking
javac.

![The compiler-free model](diagrams/codekarta/model/class-diagram.svg)

*`processor/model/` — the seam itself, parsed from source. Its two useful properties are things
the picture shows by omission: nothing here imports a compiler type, and nothing here points
back up at `internal`.* The layer below it,
[`content/`](diagrams/codekarta/content/class-diagram.svg), is drawn the same way in
[PLATFORMS.md](PLATFORMS.md#the-rendering-layer); the whole processor, seam included, is in
[architecture/components.md](architecture/components.md#class-diagram). `ArchitectureRulesTest` is what keeps the
omissions true — the diagrams only make them visible.

Three things make this load-bearing rather than tidy:

- **An `Element` is only valid while its round is live.** The parallel write phase runs after the
  last round has closed. Snapshotting once, in `AnnotationCollector.model()`, is what makes reading
  it afterwards safe; a renderer holding an `Element` is a latent use-after-round.
- **`AISunset.replacement()` is `Class`-valued**, so reading it during processing throws
  `MirroredTypeException`. It is resolved to a type name at snapshot time — the one point where the
  compiler is still in scope — and read back with `TaggedElement.typeMember`. No renderer can
  resolve it, and none should try.
- **The dependency runs one way.** `content` used to take `AnnotationCollector` as a parameter,
  which made `internal ↔ content` a cycle that `ArchitectureRulesTest` had to carve an exception
  for. It now enforces the boundary instead: `CONTENT_IS_COMPILER_FREE`,
  `CONTENT_DOES_NOT_DEPEND_ON_INTERNAL`, `MODEL_IS_COMPILER_FREE`,
  `MODEL_DOES_NOT_DEPEND_ON_THE_PROCESSOR`.

`ElementTag` mirrors `javax.lang.model.element.ElementKind` **by name**, and that is a published
contract: the `kind` field in `.vibetags-locks` is parsed by the bundled GitHub Action, and granular
rule-file headings lower-case it. `ElementTagMappingTest` pins the two enums together.
`ElementTag.UNKNOWN` is VibeTags' own value for "the compiler reported no kind" and renders as the
word "element", preserving what a null `ElementKind` produced before the enum existed.

### Internal class responsibilities

Beyond what the generated section below describes:

- `AnnotationCollector` — accumulates elements across rounds into one bucket per annotation type,
  keyed by annotation class and driven by `GuardrailAnnotations.ALL`; `model()` snapshots them.
  Buckets are created once in the constructor and only ever cleared **in place**, because
  `AIGuardrailProcessor` holds three of them as fields initialised before the first round
- `AnnotationValidator` — the entry point for all compile-time consistency checks. The checks
  themselves are individually testable rules in `internal/validation/`: `PairRule` (two annotations
  that contradict each other, as a table), `CoreRules` (an annotation whose own attributes leave it
  instructing nobody), `ArchitectureRule` (the Tree-API import scan), `LockedOverrideRule` (an
  unlocked override of a locked concrete method), `ModernJavaRules` (an annotation that contradicts
  the declaration it sits on — records, sealed types, virtual threads, the unnamed package),
  `UnpairedSurrogateRule` (an attribute string UTF-8 cannot encode, #1141). Add new warnings
  there, not in the entry point.

  `ValidationRules` indexes rules by the annotation each one scans and runs
  `getElementsAnnotatedWith` **once per annotation type**, however many rules share it. That is
  load-bearing for build time on a large compilation unit: the query walks the round's root
  elements, and the pre-registry validator issued one per check — four for `@AITestDriven` alone
- `MethodBodyGuardrailScanner` — Tree-API scan for `@AI*` annotations on local and anonymous
  declarations, which JSR 269 processing cannot reach at all; each one draws a WARNING instead of
  being a silent no-op. Best-effort by design: javac only (the Gradle wrapper is unwrapped via
  `SourcePositionResolver.treesFor`), and a unit is scanned only when it imports the annotations
  package. The same pass counts guardrail annotation values the round's sources do not determine
  (a constant off the classpath or `-sourcepath`); a build that has one records no source digest,
  because the early exit would vouch for a value it never read. Without the Tree API (ECJ,
  `vibetags-ksp`) the count comes from `SpelledOutValues`, which reads the round's source text: a
  string counts unless its Java literal is in the round, a number or boolean unless it is there as
  a whole token (#1062), and only where a source could give it to an annotation: after an
  assignment, as an annotation's argument, or in an array. A literal returned, passed to a call or
  compared does not vouch for a dependency constant of the same value (#1257)
- `GuardrailModel` — sorts every bucket by `TaggedElement.path()` when it snapshots. Load-bearing:
  `getElementsAnnotatedWith` returns a `Set` with no specified iteration order, so preserving the
  order the collector received makes generated output and the `BuildFingerprint` depend on which
  machine ran the build. `OutputOrderDeterminismTest` pins it
- `ElementNaming` — fully-qualified element paths (`com.example.Foo.bar`) for generated output; handles TYPE, METHOD, CONSTRUCTOR, FIELD, ENUM_CONSTANT, RECORD_COMPONENT, PARAMETER, PACKAGE. Called at snapshot time only
- `FinalRoundElements` — at snapshot time, looks a member up again in the final round when its signature held an error type, so a type another processor generates (Immutables' `ImmutableMoney`, hibernate-processor's `Order_`) renders qualified in the path and the baseline signature rather than as the bare name of round 1 (#989). Elements with no error type are named from the collected object, unchanged
- `OrphanWarner` — warns when an annotation is present but its platform opt-in file is absent (e.g. `@AIIgnore` with no `.cursorignore`)
- `ProcessorCoexistence` — on the first round, warns when the sources use a peer processor's annotation (Lombok, MapStruct and five more) that the processor path dropped, which a VibeTags-only Maven `<annotationProcessorPaths>` does to anything that ran by class-path discovery

### Content rendering subsystem (`internal/content/`)

`GuardrailContentBuilder` snapshots the collector once and delegates all content generation here:

- `Platform` (enum) + `PlatformRendererRegistry` — one entry per output file; the registry answers which `PlatformRenderer` in `content/platforms/` (~30 renderers) renders it, by reading the table below
- `PlatformDescriptor` + `PlatformDescriptors.ALL` — one entry per generated output holding its service key, root-relative path, file-or-directory kind, opt-in parent, `Platform`, renderer, and an exclusion file's label and glob flag. `ServiceRegistry`'s service map, opt-in set and `writesDirectory`, the renderer registry, `IgnoreFileRenderer` and `AIIgnoreFormatter`'s glob arm are all derived from it (#762), and so is the rendering of the five implicit children themselves: `GuardrailContentBuilder` walks `implicitParent` rather than carrying one hand-written `if` per child (#830), so an entry added with a parent is rendered instead of being written by nobody and unaskable for by hand
- `AnnotationFormatter` + `FormatterRegistry` — one `AI*Formatter` per annotation in `content/annotations/`; renderers pull per-annotation text from here rather than formatting inline
- `AnnotationDescriptor` + `AnnotationDescriptors.ALL` — one entry per annotation holding its fingerprint tag and member extractor, its formatter, and its granular stanza's title and body; `BuildFingerprint`, `GranularRenderer`, `AiderConventionsRenderer`, `InterpreterRenderer` and `GuardrailInstructionBlock` walk it instead of each spelling out 44 arms (#765)
- `SectionCatalog` / `AnnotationSections` — shared driver that walks annotation buckets into titled sections
- `GranularBody` / `GranularSections` — structured stanzas for granular rule files, so a file hoists the constant rule sentence a section shares instead of repeating it per element
- `GranularContribution` — one compilation's share of one granular rule file (its globs and body), recorded in the module sidecar so a file several modules write is merged rather than replaced (#365)

Adding a platform touches `Platform` + one `PlatformDescriptors.ALL` entry + a renderer. Adding
an annotation touches `GuardrailAnnotations.ALL` + a formatter + `FormatterRegistry` + one
`AnnotationDescriptors.ALL` entry + any bespoke renderers. Step-by-step
checklists: the `add-platform` and `add-annotation` skills in `.claude/skills/`.

`GuardrailAnnotations.ALL` is the single registry of collected annotation types. It fixes the order
buckets are populated in and therefore the insertion order of every `LinkedHashSet` downstream —
appending is safe, reordering changes generated files. It is deliberately **not** the order
`BuildFingerprint` hashes in; that one is pinned separately, as the order of
`AnnotationDescriptors.ALL` (`internal/content`), because changing it invalidates every consumer's
cached fingerprint. That table is also what `GranularRenderer`, `AiderConventionsRenderer` and
`GuardrailInstructionBlock` walk, so it is append only for two reasons:
`AnnotationDescriptorsTest` pins its tag order and `BuildFingerprintPinnedValueTest` the hash.

## The invariants, stated in full

`CLAUDE.md` carries these as a one-line-per-invariant Tier-1 list, each line naming its
enforcing test. This section is the full statement each of those lines compresses; when a line
and this section seem to disagree, the enforcing test decides.

- **File presence is the opt-in.** The processor regenerates only files that already exist, and
  deleting one deactivates that platform permanently. Never "helpfully" create an output file.
  Two documented exceptions. Activating `codex` also writes the Codex sidecar
  (`.codex/rules/vibetags.rules`), creating `.codex/rules/` if absent; `.codex/config.toml` went with
  it until #934. And an opted-in granular directory is
  filled as needed: the per-element rule files, plus the always-loaded `+vibetags-safety.md` in
  Cline's `.clinerules/` (#648), because that directory has no aggregate beside it to carry the
  safety buckets, in Antigravity's `.agents/rules/`, Kiro's `.kiro/steering/`, Qoder's
  `.qoder/rules/` and OpenHands' `.openhands/skills/` for the same reason, and in Devin Desktop's `.devin/rules/` and `.windsurf/rules/` (#684), whose rule
  files all load on a glob match. The directory is the opt-in; the files in it are VibeTags' to create. There is no other
  exception: `QWEN.md` used to imply `.qwen/settings.json` and `.qwen/commands/refactor.md`, and
  neither is implied any more (#650, #655).
  In the other direction there is one exception too: two YAML files can be present and still not be
  written, because the block would cost the user their own settings (`.coderabbit.yaml` with
  `version: 3`, `.gitlab/duo/mr-review-instructions.yaml` with its own `instructions:` list). Every
  build warns about it and `platform.skip` records it (`YamlOptInRule`, `YamlOptInGuardEndToEndTest`).
  The warning names `.coderabbit/instructions/vibetags.md` as the file to create for a version 3
  project and stops once it exists. VibeTags never creates it.
- **`process()` returns `false`** so other processors still see the annotations; all writing happens
  on `processingOver()`.
- **Hand-authored content outside the markers must never be lost.** Generated content is written
  strictly between `VIBETAGS-START` / `VIBETAGS-END` (HTML or hash form per file type). TOML
  configs VibeTags owns outright are whole-file overwrites, of a file that is empty or carries the
  generated header and never of a hand-written one, and a hand-written `.pr_agent.toml` gets a span
  inside its `extra_instructions` strings (#933); `greptile.json` and
  `.greptile/config.json`, which users configure by hand, get a delimited span inside their shared
  string values instead and every other byte is kept (#639, #651).
- **`AGENTS.md` is a write target only when it is the sole AI config file present,** or when it
  already carries a marker pair. Otherwise `codex` is dropped, and so is the Codex rules sidecar.
  Three opt-ins do not count as company, because no AI tool reads them as instructions:
  `.vibetags-root-index` (a marker, #788), `TESTING.md` (a routing target) and `.vibetags-locks`
  (a JSON Lines report for the CI guard, #800).
  Worth knowing what this now costs: `AGENTS.md` has become the default rules file for 20+ tools,
  so in the common case, a project that also uses Claude or Cursor, VibeTags writes none. Most of
  those tools also read a file VibeTags does write (Amp, OpenCode, Factory Droid, Devin and Pi fall
  back to `CLAUDE.md`, checked at each vendor 2027-01-01), but Jules, Mistral Vibe and Ona read no
  other one. The rule still stands, because overwriting a
  hand-authored `AGENTS.md` is the most destructive thing this processor could do; the marker-pair
  escape hatch is the answer, and `USAGE.md` documents how to use it. Issue #610 holds the
  reasoning and the options that were rejected.
- **All 44 `@AI*` annotations are `RetentionPolicy.SOURCE`.** They must not leak into runtime.
- **When a platform has both an aggregate and a granular directory opted in, the aggregate collapses
  to a scoped-rules index:** only the safety buckets (`@AILocked`, `@AICore`, `@AIPrivacy`,
  `@AIIgnore`, `@AIAudit`, `@AISecure`) stay inline. Gating is `GranularIndexSection.governingGranularKey`.
- **The rendering layer must stay compiler-free.** `processor/internal/` talks to javac;
  `processor/model/` is plain data (`GuardrailModel`, `TaggedElement`); `processor/internal/content/`
  renders and must never import `javax.lang.model`, `javax.annotation.processing` or
  `com.sun.source`. An `Element` is only valid while its round is live, and the parallel write phase
  runs after the last one closes — `AnnotationCollector.model()` snapshots once, which is what makes
  reading it afterwards safe. `ArchitectureRulesTest` enforces the direction.
- **Adding a validation check** is a line in `ValidationRules.PAIRS` or an entry in `CoreRules` /
  `ModernJavaRules` under `processor/internal/validation/` — never a new loop in
  `AnnotationValidator`, which is now a thin entry point. A rule declares the annotation it
  `scans()`, and the registry runs one round query per annotation type however many rules share it.
  A check over an output file's existing content rather than over annotated elements follows the
  same split: the logic is a class in `processor/internal/validation/` (`DuplicateYamlKeyRule`,
  `RuleFileLengthRule`, `YamlOptInRule`), and the class that runs it (`HandAuthoredYamlKeyWarner`,
  `RuleFileLengthWarner`) only finds the files and reports.
- **Adding a platform** touches `Platform` + `PlatformRendererRegistry` + a renderer; **adding an
  annotation** touches `GuardrailAnnotations.ALL` + a formatter + `FormatterRegistry`. Use the
  `add-platform` / `add-annotation` skills rather than improvising.
- **A renderer that emits a YAML document must declare `PlatformRenderer.mergeShape()`.** The
  multi-module merge otherwise stacks whole renderings and repeats the document's top-level key once
  per module — invalid to a strict parser, silently truncated to the last module by a lenient one.
  `YamlMergeShapeContractTest` fails a missing or drifted declaration.
- **A tool's hard limit is kept to after the merge, in `PlatformRenderer.fitted()`.** CodeRabbit rejects
  an instruction over 20,000 characters, and with it the configuration. Each module can be under that and
  the reactor's file over it, so cutting a module's own rendering would be both too early and too
  late. `WritePlan` and `ModuleOutputWriter` apply it to the finished text, which also keeps the sidecars
  whole and check mode in agreement with a build. Where something has to be left out, the safety buckets
  go last, the file says how many are missing and every build warns (`InstructionCap`,
  `CodeRabbitInstructionsEndToEndTest`).
- **A renderer whose marker-free file varies with the annotations must declare
  `PlatformRenderer.wholeFileMerge()`.** A file with no markers is a whole-file overwrite, so
  without one it publishes whichever module compiled last. `MultiModuleWholeFileMergeTest` derives
  the rule — it renders each such service empty and populated, and fails any that differ without a
  merge. Note the coupling that made this invisible: sidecar bodies are also what
  `anyContributed` reads, so a service missing from the sidecar never refreshes at all.
- **A dependency manifest must live under a valid Java package path, never `META-INF/`.** javac's
  `CLASS_PATH` location skips archive directories whose names are not valid package identifiers, so
  a resource under `META-INF/` is unreadable from an annotation processor — `Filer.getResource`
  throws and javac's own file manager lists zero entries. `vibetags/manifests/<package>.json` works;
  the conventional location does not. `TransitiveGuardrailLifecycleE2ETest` pins both directions.
- **Anything that becomes generated content must reach `BuildFingerprint`.** Guardrails inherited
  from dependencies are an input the annotation set cannot speak for: a dependency upgrade changes
  the correct output while every local annotation is byte-identical. Left out of the fingerprint,
  `generateFiles()` short-circuits and the files silently stop tracking reality.
  `TransitiveFingerprintTest` asserts it directly — the end-to-end path passes either way, because
  it also rewrites the sidecar whose mtime feeds the other half of the same check.
- **A granular rule file can have more than one author, so its content goes in the sidecar too.**
  A role in a reactor-root `.vibetags-roles` routes on the package, not the module, so one file is
  written by every module it matches — and each write replaced the last (issue #365). Anything that
  renders a granular file must record its share via `GranularRulesWriter.contributionsFor` and write
  through `ModuleSidecar.mergeGranular`; the stem alone only answers "may this be deleted?".
  `MultiModuleGranularRoleMergeTest` fails a path that writes without merging.
- **Never write a version literal into a managed pom.** `vibetags-annotations`, `vibetags`,
  `vibetags-bom` and `load-tests` inherit every version; a literal there is one the next release
  will miss. The Gradle builds and the standalone example poms cannot inherit, so they hold
  literals — `BuildVersionParityTest` fails the build when any of them disagrees with the parent.
  To bump: `tools/set-version.sh <version>`, then that test. Third-party and toolchain versions
  follow the same rule: the parent defines each one, `vibetags-parent/version-mirrors.txt` lists
  every copy a file that cannot read the pom has to carry, and `tools/sync-version-mirrors.py`
  writes them. Edit the parent, never the copy.
