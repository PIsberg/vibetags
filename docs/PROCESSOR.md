# Processor options, caching, and check mode

Build-time knobs and the machinery that decides whether the processor does any work at all. Split out
of `CLAUDE.md`.

## Processor options

Passed via `<compilerArg>-A...</compilerArg>` in Maven or `compilerArgs` in Gradle:

| Option | Default | Description |
|---|---|---|
| `vibetags.project` | `"This Project"` | Sets the `# H1` project name in llms.txt and llms-full.txt |
| `vibetags.root` | JVM working directory | Override the output directory for all generated files |
| `vibetags.module` | resolved from the sources | Name this module explicitly in multi-module output. Only needed when the module cannot be read off the compiled sources (no build file above them, or a compiler exposing neither the Tree API nor `Elements.getFileObjectOf`) — the processor warns when it has to fall back to a content hash |
| `vibetags.log.path` | `vibetags.log` in root | Custom log file path (relative to root, or absolute) |
| `vibetags.log.level` | `INFO` | Log level: `TRACE`, `DEBUG`, `INFO`, `WARN`, `ERROR`, `OFF` |
| `vibetags.cache` | `true` | Set to `false` to disable the per-file write cache (`.vibetags-cache`) |
| `vibetags.check` | `false` | Opt-in check mode: verify generated files are in sync with the annotations instead of writing them; drift is reported as a compile **error** (CI enforcement). Writes none of the files VibeTags manages in the project — no output files, no sidecars, no cache. Dependency manifests still go to `CLASS_OUTPUT`; see below |
| `vibetags.enforce` | (off) | Opt-in **enforcing mode**: comma-separated families (`locked`, `contract`, `publicapi`, or `all`) whose guarded elements must match `.vibetags-baseline`. A drift is a compile **error**. See below |
| `vibetags.baseline.update` | `false` | Record the current shapes into `.vibetags-baseline` instead of checking them. The only thing that writes that file. Ignored, with a warning, under `vibetags.check`, which writes nothing; the families `vibetags.enforce` names are then checked against the baseline on disk |
| `vibetags.exclude` | (none) | Comma-separated globs over an element's path; a match is collected but never published. See below |
| `vibetags.manifest.origin` | read from `.vibetags-manifest` | The `group:artifact:version` stamped into published manifests, overriding the marker file's first line |
| `vibetags.manifest.dir` | (off) | Read dependency manifests from a directory of extracted `*.json` files instead of, or in addition to, the compile classpath |
| `vibetags.manifest.packages` | (off) | Comma-separated package names to look up explicitly, for builds where the compiler exposes no Tree API |
| `vibetags.manifest.max` | (no limit) | Cap on inherited **advisory** rules. Safety-tier rules are never dropped, and a cap that drops anything says so as a `NOTE` |

### How option values are read

The boolean options (`vibetags.check`, `vibetags.baseline.update`, `vibetags.cache`) all read the
same way: a bare `-Avibetags.check` is `true`, `true` and `false` are accepted in any case, and any
other value warns with the value named and keeps the default. Before this each option recognised
one literal and everything else was silently the default, so `-Avibetags.check=yes` generated
instead of checking. The path options (`vibetags.root`, `vibetags.log.path`,
`vibetags.manifest.dir`) fall back to their default with a warning when the value is not a path
this filesystem can represent; an illegal character used to throw out of `init()` and fail the
whole compilation, which is the one thing VibeTags promises never to do. (`BooleanOptionTest`,
`PathOptionRobustnessTest`)

## Excluding elements from the output (`-Avibetags.exclude`)

Some annotated elements are not guardrails. The clearest case is an annotation-definition fixture:
one element per `@AI` type with a placeholder reason, written to prove the annotation compiles and
applies to its targets. Published, it tells an agent never to edit a class called
`TestLockedClass`, in a file that agent loads every session.

```xml
<compilerArgs>
  <arg>-Avibetags.exclude=com.example.fixtures.*,com.example.*DefinitionTest*</arg>
</compilerArgs>
```

Comma-separated globs. `*` matches any run of characters including dots, `?` matches exactly one,
everything else is literal, and a pattern with no wildcard is an exact match. `/` is read as `.` and
`**` as `*`, so a path-shaped pattern copied from a build file still means what its author intended.

**Patterns match an element's path**, the same string the generated files print in their own
`path="..."` attributes, so a pattern can be written by copying from the output it is meant to
shrink. The path carries the enclosing type, which is what makes a pattern naming a fixture class
take its annotated methods and nested types with it.

A matched element is **collected and not published**. That distinction is the whole feature, and it
is why this is not a compiler `<exclude>`:

- Leaving the source out of the compilation means the round was not shown every annotated source in
  its module. `PartialRoundDetector` then refuses to write anything at all, which is invariant 17
  working correctly, and the measured result is `round.skip reason=partial-round` and no output.
- An excluded element still reaches the collector, so the source ledger is satisfied and the round
  writes as usual. It is dropped one step later, when the model is handed to the renderers.

It applies to everything the build publishes: the aggregates, the per-element scoped rule files, and
the `.vibetags-locks` positions. The exclusion is part of the fingerprint, so adding or removing a
pattern regenerates rather than short-circuiting on the write cache, and `vibetags.log` records
`exclude.active patterns=[...]` on any build that has one.

**It removes guardrails from the output.** A pattern broader than intended silently drops real
rules, and nothing downstream can tell that from an element nobody annotated. Prefer the narrowest
pattern that covers the fixtures, and read the `exclude.active` line when a rule goes missing.

One known limit: a pattern that stops an element being published does not always delete the scoped
rule file a previous build wrote for it. In a reactor, a module round may not sweep the shared root
directory (issue #383), so an orphaned root rule file survives until the root itself compiles. Check
for leftovers the first time a pattern is added.

## Transitive guardrails (dependency tree propagation)

Package-level `@AI...` annotations can travel from a library into the projects that depend on it.
Both halves are file-presence opt-ins, like every other VibeTags output.

| Marker at the VibeTags root | Effect |
|---|---|
| `.vibetags-manifest` | **Publish.** Each module writes one manifest per annotated package into its own `CLASS_OUTPUT`, at `vibetags/manifests/<package>.json`, which the JAR task packages with no further configuration. The file's first non-blank, non-comment line is the artifact coordinate stamped as `origin` |
| `.vibetags-transitive` | **Consume.** Manifests found on the compile classpath are rendered into the aggregate instruction files under `## Inherited Guardrails (dependencies)` (safety tier) and `## Inherited Context (dependencies)` (advisory tier), after everything the project says about itself |

Only annotations on `package-info.java` propagate. Type-level and method-level guardrails stay
local: propagating them would scale a manifest with the library's whole API surface, and a consumer
cannot act on a rule about a class it never sees. Thirteen annotations accept `ElementType.PACKAGE`
— see the target column in [`ANNOTATIONS.md`](ANNOTATIONS.md).

### Why the resource path is `vibetags/manifests/`, not `META-INF/`

Measured, not chosen. javac's `CLASS_PATH` location skips archive directories whose names are not
valid Java package identifiers, so a resource under `META-INF/` is unreadable from an annotation
processor: `Filer.getResource` throws `FileNotFoundException`, and javac's own file manager lists
zero entries there even with `--add-exports` granted. `TransitiveGuardrailLifecycleE2ETest`
repacks a fixture JAR under `META-INF/` and asserts the rules do **not** arrive, so moving the
manifest to the conventional location fails the build rather than silently disabling the feature.

### How discovery works, and what it costs

There is no supported way for a processor to *enumerate* the compile classpath.
`ClassLoader.getResources` sees the processor path, not the classpath, and returns nothing under the
documented `annotationProcessorPaths` setup. `Filer.getResource` works, but needs the exact name up
front — so manifests are keyed by the package they govern, and the keys come from the packages this
compilation actually imports (read through the Tree API, as `@AIArchitecture` already does).

Three things follow. A package the project never imports is never looked up, so inherited volume is
bounded by what the project uses rather than by the size of the dependency graph. A library cannot
publish a rule under another library's key, because the key is a filename inside its own JAR. And
the cost is one lookup per distinct imported package prefix — `java.*`, `javax.*`, `jdk.*`, `sun.*`
and the JVM languages' runtimes are skipped, and the total is capped at 4096 per compilation, with
the cap logged when reached.

A candidate is a *package*, so the type and member an import names are dropped before the prefix
walk: `import a.b.C` probes `a.b` and `a`-rooted parents but never `a.b.C`, and
`import static a.b.C.m` drops both `C` and `m`. A manifest is keyed by the package it governs, so a
class-name lookup is a guaranteed miss — one per import in the project, which is bounded but
entirely avoidable.

Where the Tree API is absent (kapt, ECJ) or the dependencies live on the module path rather than
the classpath, discovery finds nothing and says so as a `NOTE` — unchecked is reported distinctly
from clean. `-Avibetags.manifest.dir` and `-Avibetags.manifest.packages` are the supported ways
through.

Gradle is **not** one of those cases, though it looks like one. It hands every processor an
`IncrementalProcessingEnvironment` rather than javac's own, and `Trees.instance` rejects anything
that is not javac's — so discovery reported "no Tree API" on every Gradle build and inherited
nothing, with the build green and the section simply absent. Discovery goes through
`SourcePositionResolver.treesFor`, which already unwraps that wrapper for `@AILocked` positions.
`TransitiveGuardrailLifecycleE2ETest.aWrappedProcessingEnvironmentStillDiscoversManifests` compiles
through a Gradle-shaped wrapper and fails if the unwrap is bypassed.

One consequence worth stating: every marker is resolved against the resolved root, so a build that
pins `-Avibetags.root` at a *module* directory (as a Gradle reactor often does per module) needs
`.vibetags-transitive` in that module directory, not only at the reactor root.

### Check mode still publishes

Check mode writes none of the files VibeTags manages in the project, but it does publish manifests
into `CLASS_OUTPUT`. That is the compiler's own output directory, which javac is filling with class
files regardless, and skipping the write would break the check rather than tighten it: in a reactor
that both publishes and consumes, one module's manifest is what the next module reads off the
classpath. Without it every consuming module inherits nothing, compares that against committed files
that correctly carry the inherited rules, and reports drift on a build where nothing is wrong.

### Split packages

Two JARs shipping a manifest for the same package is a split package. `Filer.getResource` returns
the first on the classpath and the processor cannot see the second, so the collision is undetectable
on that path and the documentation says so rather than promising detection. `-Avibetags.manifest.dir`
*can* see both, because the build tool did the resolving.

When both rules do reach the model — combining the directory with classpath discovery, which is
supported and additive — the rendered output groups by package *and* origin, so each rule sits under
its own artifact. Grouping by package alone would print the second under the first one's coordinate
and misattribute a constraint to a dependency that never made it.

## Enforcing mode (`-Avibetags.enforce`)

Guardrails are advisory by design: the enforcement in a consuming project comes from checkstyle/PMD/
SpotBugs, and VibeTags' job is to make the mistake less likely rather than impossible. That default
is unchanged. What this adds, opt-in and per family, is a hard stop for the guardrails whose promise
the processor can actually **prove** from the javac element model (issue #284).

- `locked` (`@AILocked`), `contract` (`@AIContract`), `publicapi` (`@AIPublicAPI`) — the element's
  structural signature must match the committed baseline. `ElementSignature` renders a method as
  name + parameter types + return type + checked exceptions, and a type as its supertypes plus its
  public/protected member signatures, sorted. Bodies, comments, formatting and private members are
  invisible: an enforcement that fires when someone reformats a locked file gets switched off.

  Those signatures are computed **only when this option (or `-Avibetags.baseline.update`) is set**.
  Rendering a type's visible member set and sorting it is the most expensive thing the collector
  does per element, and nothing but enforcement reads the result — on 400 wide classes it is
  36 MB of allocation, about 7 % of the processor's own overhead. It cannot be deferred instead:
  the javac element model is valid only while its round is live, and the model is read after the
  last round closes, so `AnnotationCollector.captureSignatures(boolean)` is set up front from these
  two options. A build that turns enforcement on therefore costs slightly more than one that does
  not, by design.
- **Not enforceable, and said so out loud.** `@AICallersOnly` and `@AIStrictClasspath` need
  call-graph and method-body analysis a processor cannot do portably — the Tree API is unavailable
  under Gradle (see `ModuleRootResolver`) — and `@AIThreadSafe`/`@AITestDriven` are semantic. Naming
  one produces a `[WARNING]` explaining the boundary rather than silent non-enforcement.

A runnable consumer project demonstrating the whole workflow, drift failure included, is
[`examples/enforcing/`](../examples/enforcing/); CI drifts its locked signature and asserts the
build goes red.

The baseline (`.vibetags-baseline`, committed) stores full signatures, sorted, one per line, keyed
by **module id** — so a reactor's modules merge into it instead of overwriting each other, the same
discipline as the sidecars. Full signatures rather than hashes because the point is that a pull
request shows *what* changed.

Two directions are checked, and the second is the one that matters: an element's path already
encodes its parameter types, so changing `charge(String,double)` to `charge(String,long)` abandons
the approved entry rather than editing it. An approved entry with no matching element in the
compilation is therefore a violation too — that covers renames, deletions and removed annotations.

A constructor is recorded under `<init>`: javac renders one under its class's simple name, so
`public Foo(String)` and a method `public void Foo(String)` on the same class produce one identical
element path, and a baseline keyed on that alone held one of the two while the other was silently
unenforceable (issue #552). Only the baseline key moves, and only for constructors — the rendered
path stays byte-identical to javac's own `toString()`, because `action/locked-files` matches it
against a pull request's diff and the granular rule files are named from it.

Recording is safe to run in parallel. Every enforcing module of a reactor rewrites its own lines
in the one root-level file from its own javac invocation, so `update()` re-reads the file and merges
under an exclusive lock on `.vibetags-baseline.lock` (empty, gitignored, never read) and renames a
temp file named unique per writer: pid, a tag drawn once per classloader, and a counter. Merging
the snapshot loaded before a sibling wrote used to erase that sibling's approvals, and a shared
temp name let one writer truncate the other's bytes mid-move — reported as a compile error on a
build that changed nothing (issue #554, `EnforcementBaselineAsyncTest`). The lock is polled with
`tryLock()`, as the generation lock is: a sibling module in the same JVM whose processor another
classloader loaded meets a plain `lock()` as `OverlappingFileLockException`, and recording used to
proceed unlocked on it (#911). Where a filesystem refuses advisory locks, or a wait passes two
minutes, the merge runs unlocked but still re-reads, which is strictly better than the snapshot it
replaced.

Enforcement runs in `process()` before `generateFiles()`, deliberately: the generation path has a
fingerprint short-circuit that would let an unchanged-inputs build skip the check silently.
Switching the option on before a baseline exists warns and checks nothing, rather than failing every
build on day one. A baseline that exists but cannot be read is different: a byte that is not UTF-8
(a Cp1252 save from a Windows editor), a permission error, anything that stops the file from being
parsed is a compile **error** naming the file, never an unrecorded baseline. The gate does not go
quiet on a file it could not read.

## Top-level fingerprint short-circuit

The processor records a fingerprint of the build inputs — the processor version (`ProcessorVersion`),
every collected annotation (element path, element kind and attribute values), plus the resolved
active-services set — into
`.vibetags-cache` under a `# fingerprint: <hex>` header. Folding the version in means upgrading the
processor invalidates the previous fingerprint, so a release that renders different content from
unchanged annotations can never be skipped. The cache file also carries a `# format: <n>` header; a
cache written by a newer (unknown) format is discarded wholesale rather than mis-parsed.
The project name (`-Avibetags.project`) and module override (`-Avibetags.module`) shape rendered
output without being part of the annotation fingerprint, so they are bound separately as a *run
context* (`# context: <hex>` in the same cache file, via `WriteCache.bindContext`); a stored
fingerprint recorded under a different context is treated as absent and the build regenerates.

The fingerprint and the context are recorded **per module** (format 3): each module's headers
follow a `# module: <sidecarId>` line, bound from `process()` once the compiling module is known
(`WriteCache.bindModule`, the same id its sidecar gets). One header for the whole root meant every
module's flush overwrote its sibling's, so a no-op reactor rebuild short-circuited in at most the
module that flushed last (issue #556). A format-2 cache's whole-root headers are adopted by the
first module that binds, so the upgrade costs no extra round for a single-module project and one
per further module in a reactor; a processor older than format 3 discards the file and rebuilds
it. `MultiModuleShortCircuitTest` pins that both modules of a reactor short-circuit on a no-op
rebuild.

In a reactor the short-circuit is also gated on a *sidecar stamp* (`# sidecar-stamp:` in the same
file): a fold over every `.vibetags-mod-*` file's name, mtime, size and content. Content is in there
because filesystem timestamp granularity is 1 s on HFS+ and 2 s on FAT while a reactor writes
several sidecars a second — an mtime-only stamp left two saves inside one tick indistinguishable, so
a sibling's edit stayed out of this module's output until something else moved a timestamp
(issue #556). It costs one pass over files the same build reads again in `ModuleSidecar.readAll`.
The stamp is recorded both root-wide (the sidecar set as the last full round of any module left
it, so deleting a sibling's sidecar to retire an emptied module invalidates every module's cache)
and per-module under `# module: <id>` (the sidecar set when this module last compiled, so a module
does not short-circuit before catching up with a newly added sibling sidecar;
`MultiModuleCaseCollidingStemTest` pins it). Both must match the current sidecars on disk. For the
same reason `ModuleSidecar.save` leaves a sidecar untouched when its bytes are unchanged:
rewriting identical content moved the mtime, which moved the stamp every sibling had recorded, and
each module's full round guaranteed the next module's.

On the next compile, if the fingerprint still matches AND every previously written file is
byte-stable on disk (size + mtime unchanged), the entire generate phase is skipped: no
`GuardrailContentBuilder.build()`, no per-file compares, no writes. The two-part guard means a
manually deleted granular file still triggers regeneration on the next compile (its `size`/`mtime` no
longer matches the cache entry).

A file the writer finds already holding its rendering is recorded with the attributes it had before
the read, and only when a second stat after the read agrees, the bytes compared are that size, and
its mtime is more than 100 ms old (2 s for a whole-second mtime). Two bodies of one size written in
one clock tick have identical attributes on Windows, where there is no file key, so a file that
recent is compared again by the next build instead of trusted (#1145, #1211).

Where that check sits relative to everything else the orchestrator does — the fingerprint test
runs *before* the sidecar write, which runs before the merge, which runs before any file write —
is visible in the parsed call order,
[`diagrams/codekarta/sequence/aiguardrailprocessor-sequence-diagram.svg`](diagrams/codekarta/sequence/aiguardrailprocessor-sequence-diagram.svg)
([why it exists](LOAD-BEARING.md#core-processing-flow)).

Guardrails inherited from dependencies are folded into the fingerprint alongside the annotation
set. They have to be: a dependency upgrade changes what the generated files should say while every
annotation in the consuming project stays byte-identical, so a fingerprint blind to them would
match, the generate phase would be skipped, and the committed files would keep describing the
previous version with nothing anywhere reporting a problem. `TransitiveFingerprintTest` asserts it
directly rather than through the end-to-end path, because that path also rewrites the module
sidecar every run and would pass either way.

### Early exit ahead of the collection walk

The fingerprint above needs the collection walk's result, and on a no-op rebuild the walk is most of
what the round allocates, so skipping only rendering and writes saved almost nothing (#834). The
processor therefore also decides earlier: on the first round that has sources it hashes every source
file the round was given, with everything else output depends on (`SourceDigest`: the processor
version, every `-A` option, the module and source set, which opt-in files exist and as what kind at
the root and the module root, whether `AGENTS.md` carries a marker pair, which decides whether it is
written beside another AI file, the reactor's `.vibetags-mirror` targets, the content of every `.vibetags-*` configuration file there,
and the bytes of each guardrail annotation's class file on the compile class path, or on the
module path for a JPMS consumer that `requires se.deversity.vibetags.annotations`, because an
attribute left at its default renders the default that artifact declares (#1061, #1066)). When
that key matches the one the last clean run of the module recorded (`# source-digest:` under the
module's `# module:` line in `.vibetags-cache`), and the checks the fingerprint short-circuit makes
still hold (sidecar stamp, no stale sidecar, every cached output byte-stable), the walk is skipped
and so is everything after it. The build prints the same "inputs unchanged since last run" note, with
the source digest in place of the fingerprint.

The key is a content hash, not size and mtime: a build tool that preserves timestamps, or an edit in
the same second, would read as unchanged. A round shown a subset of the module's sources hashes a
different set of files, so it can never take the exit and reaches invariant 17's partial-round
handling as before.

It applies only where nothing after the walk needs what the walk collects, so it is off in check
mode, with `-Avibetags.enforce` or `-Avibetags.baseline.update`, and when `.vibetags-transitive` (inherited
rules) or `.vibetags-manifest` (publishing) is present; an in-memory source, or a compiler with no way to map an element
to its file, also leaves it off. A digest is recorded only after a completed generation whose live
rounds saw sources in exactly one round and raised no validation error. Validation's warnings and
notes come from the walk, so they are recorded with the digest (`# source-diagnostic:` lines after
the `# source-digest:` one, each a `ReplayableDiagnostic`) and a skipped build prints them again, in
its first round, anchored to the same element: same text, same file, line and column, same count for
`-Werror` (#856). A build that printed more than 1000 is not recorded, and neither is one whose
method-body scanner warned: those warnings sit on a local declaration no later build can name. Nor
is a build with a guardrail annotation value that the round's own sources do not determine:
`@AILocked(reason = Reasons.LEDGER)` renders the constant's value, and when `Reasons` comes off the
classpath or `-sourcepath`, changing it changes no hashed byte. The same tree pass counts such
values (`MethodBodyGuardrailScanner.valuesFromOutsideTheRound`). A value is accepted when it is
spelled out (literals, class literals, operators over them), sits in an enum-typed attribute, or
names an enum constant or a field that a source file of the round declares with a spelled-out
initializer; anything else leaves the build unrecorded, so the next one walks and the fingerprint,
which hashes the collected values, decides. Without the Tree API (ECJ, a build tool's decorator the
reflective unwrap cannot see through) the arguments cannot be read, so the round's source text is
read instead: a value counts unless it appears spelled out in one of the round's files, a string as
its Java literal, a number or boolean as a token; enum constants and class literals never count.
Before #1062 nothing was counted there, and ECJ 3.46.100 kept a dependency constant's old value.
Under `vibetags-ksp` the annotation types are not in the element model and its elements carry no
annotation mirrors, so the same count reads the values each use wrote through
`UseSiteAnnotationValues`, which the KSP elements implement; an element model that offers neither
counts every annotated element, so it is never vouched for. Before #1121 KSP counted nothing, and a
Kotlin guardrail whose text came from another module's `const val` kept the old text. The
warnings `generateFiles()` raises ahead of its own fingerprint short-circuit (a deprecated opt-in, an
unidentified module) are raised again on the skipped path too (#859), and so are the ones it raises
after the short-circuit about state still on disk: a detached module, an unreadable sidecar, an
opt-in or granular opt-out a sibling has not compiled since, a sibling's missing rule file, an
element claimed by two regions. Those are raised again both after a fingerprint short-circuit and
on the early exit, from the sidecars, which are peeked and never pruned there (#1063). The digest is cleared before every full
generation, so one that fails part-way leaves nothing vouching for half-written files. If another
processor generates sources after a skipped first round, the build leaves every file as it is, clears
the digest, and the next build walks.

Measured with `IncrementalRebuildStressTest` (files on disk, `results/1.3.7-SNAPSHOT/incremental-rebuild.txt`):
at 1000 annotated classes a no-op rebuild allocates 18.4 MB of VibeTags' own, against 64.2 MB before,
and a cold build 55.0 MB against 51.5 MB, the price of hashing on every eligible build.

### Watched inputs

Config files VibeTags *reads* rather than writes can also gate the short-circuit. `.vibetags-mirror`
lives in a sibling module, so it can never reach the compiling module's active-service set; it is
registered with `WriteCache.recordInput` instead, which stores size+mtime under the `input---`
sentinel in the hash column. Such an entry can never satisfy a write-skip comparison, and
`allCachedFilesStable()` prunes it when the file disappears — otherwise a removed opt-in would
suppress the short-circuit forever, since nothing would ever re-record it.

A watched entry only exists for a config that existed at the last build, so creating one, or a
granular directory in a target, left nothing to go unstable. `MirrorConfig.state` (each target's
directory, config hash and opted-in granular directories) is therefore also folded into both the
fingerprint and the source digest, and only when a target exists, so a project that does not
mirror keeps the keys it had.

### Failed writes

A write that fails (a file locked by an editor, a full disk, an existing file that is not UTF-8)
prints one WARNING and the build still counts as clean. `WriteCache.recordFailure` stores a row
with the `failed--` sentinel and a size of `-1`, which matches no file, so the next build's
`allCachedFilesStable()` fails and neither the early exit nor the fingerprint short-circuit skips
the retry. A successful write replaces the row. A removal that fails (an orphaned rule file held
open by an editor on Windows, a read-only directory) is recorded the same way and warned about, so
the next build retries it instead of trusting the stale file (#867). Removing the row would not do: an absent entry
counts as stable, and a file the writer never managed to write has none.

A file the writer *declines* is recorded the same way: a stray `VIBETAGS-START` line with no end
marker, a `greptile.json` that does not parse, a `.pr_agent.toml` it cannot splice into, a
hand-written whole-file output. Each prints a WARNING and leaves the file alone, and without the
row the next build of unchanged sources was skipped: the file never received its guardrails after
it was repaired, and the warning was printed by the cold build only.

### Opted-out outputs

`allCachedFilesStable()` keeps the entry of a missing output, so the build after a deletion
regenerates. That is right for a file something will write again and wrong for one whose opt-in
was deleted, which is how a platform is opted out: nothing writes it again, and its entry kept
every later build from short-circuiting. After a completed generation the processor therefore
drops the entries of opt-in paths that are absent, at the root and in the compiling module's own
directory (`WriteCache.forgetMissingAt`; a deleted granular directory takes the entries of the rule
files that were in it), and the entries under the directory of a module that has left the build
(`ModuleSidecar.staleModulePaths`, asked before the sidecar read retires it). An entry whose file
exists is never dropped, and neither is a missing file under an opt-in that is still there.

## Check mode (CI drift enforcement)

With `-Avibetags.check=true`, `process()` routes to `checkFiles()` instead of `generateFiles()`. It
runs the same service resolution, content build, and multi-module merge, through the same methods
(`resolveRoundTargets`, `assembleSidecar`, `mergeAcrossModules`, `WritePlan`; `WritePlanSharingTest`
fails if either mode stops calling one), and the module's sidecar save is
simulated in memory: `ModuleSidecar.peekAllAfterSaving` puts the in-memory sidecar in place of its
file, with the mtime the save would leave, before superseded regions are dropped, as generation's
save-then-`readAll` does. It writes through a dry-run `GuardrailFileWriter` (`dryRun=true` constructor flag) that
records every would-be write/scrub/delete into `dryRunChanges()` instead of touching disk. Any
recorded path fails the build via `Messager.ERROR`. The fingerprint short-circuit and write cache are
bypassed so the verdict never depends on cache state; internal failures in check mode fail closed
(ERROR, not the usual downgrade-to-WARNING). Outside check mode, a failure in a round before the
final one is that WARNING, and the final round then writes nothing, leaving every file as the build
found it, the same exit as a compilation that raised errors: the model may lack what the failed
round never reached (#1143). A failure in `init()` is the same WARNING, or ERROR in check mode, and
the processor then does nothing for the rest of the compilation (#1147).

**In a reactor, check mode needs a normal build first.** It reads the same `.vibetags-mod-*`
sidecars the merge does, and those are gitignored, so on a fresh clone they do not exist yet. Run as
the *first* command after cloning, check mode sees each module in isolation, judges the committed
root files to be missing every other module's content, and fails at the first module:

```
$ git clone <repo> && cd <reactor> && mvn -B clean compile -Dvibetags.check=true
[ERROR] VibeTags: check failed — 306 guardrail file(s) are out of date with the annotations
[INFO] BUILD FAILURE          (module [2/6])
```

Nothing is wrong with the tree. Build once, then check:

```
mvn -B clean compile && mvn -B compile -Dvibetags.check=true
```

CI does exactly this — the check step runs after the ordinary build, not instead of it. Single-module
projects are unaffected: one module is the whole project, so the first compile already sees everything.

The verdict names exactly the files a real round would write or delete, under the same rules. Two of
those rules matter in a reactor: a module round never sweeps the shared root's granular directory
for orphans (issue #383, so a cold-clone check no longer lists every sibling's committed rule file
on top of the merged aggregates), and a module that has left the reactor has its rule files reported
for removal, because the next real build of any survivor removes them. As with the sweep, only the
generated block goes: a rule file that also holds hand-written text keeps that text and stays
(`CheckModeTest.checkMode_onAColdCloneModuleRound_agreesWithGeneration`,
`checkMode_reportsADepartedModulesRuleFileAsDrift`).

## Test-code guardrails (`TESTING.md`)

`TESTING.md` is an opt-in like any other (`touch TESTING.md` at the VibeTags root), but no tool
reads it by name. Its presence asks for guardrails on test code to be written there instead of
into the always-loaded instruction files. VibeTags never creates it and never deletes it.

**What counts as test code.** The round, not the element: Maven and Gradle compile each source
set in its own javac invocation, and a round is a test round when its source set is `test`, ends
in `Test` or `Tests` (`integrationTest`, `functionalTests`), or is `testFixtures`. `jmh` and
`generated` are not `main` without being tests, and `latest` only contains the letters
(`ModuleIdentityTest`). A round that compiles main and test sources together resolves to `main`
and is not routed, which loses nothing.

**What moves.** In a test round with `TESTING.md` present:

- `TESTING.md` is rendered from the round's guardrails minus the six safety annotations, in the
  `AGENTS.md` layout under a two-line preamble;
- each instruction aggregate (`ServiceRegistry.routesTestGuardrails`: one rendered file, with
  markers, not YAML; pinned per key by `ServiceRoutingContractTest`) is rendered from the safety
  annotations only, and ends with one sentence pointing at `TESTING.md` if anything moved;
- everything else is rendered from the whole model as before: ignore files, JSON, TOML and YAML
  tool configuration, `.vibetags-locks`, `llms.txt`, the `*_safety` files and granular rule files.

`@AILocked`, `@AICore`, `@AIPrivacy`, `@AIIgnore`, `@AIAudit` and `@AISecure` never move.
`TESTING.md` is read on demand, and a safety guardrail an agent meets only after deciding to work
on tests arrives too late (`TestingMdSafetyEndToEndTest`).

**Toggling the file.** The build fingerprint folds in the active-service set, so creating or
deleting `TESTING.md` is noticed by a round whose sources did not change. Creating it moves
nothing until a test round runs. Deleting it and building only the main sources puts the test
guardrails back: a routed round also stores what it would have written without the file, under
the sidecar key `~tfull~<service>`, and the merge reads that once the opt-in is gone
(`TestingMdLifecycleEndToEndTest`, `ModuleSidecarTestingFallbackTest`). Two former limits are
gone: a module whose main sources carry no annotation gets its test guardrails back on a main-only
build too (#782), and removing the last annotation from a test source set empties its region
(#781).

**Log events.** `testing.route`, `testing.skip` and `merge.testing.fallback`; see
[LOGGING.md](LOGGING.md). A project without `TESTING.md` logs none of them.

## Machine-readable lock report (`.vibetags-locks`)

An opt-in pseudo-platform (service key `locks_report`, touch `.vibetags-locks` to enable) that emits
one JSON object per `@AILocked` element: element path, kind, source file, 1-based
`startLine`/`endLine`, and reason. `file` is **relative to the VibeTags root**, because the report is
meant to be committed and an absolute path would make it differ on every machine and every CI runner;
a source the root cannot claim (generated output, another drive, an in-memory JSR 199 unit) is
reported verbatim instead. The first JSON record is `{"type":"format","version":N}` so
consumers can reject reports written in a future, incompatible schema (filter on `type == "locked"`
to skip it). The format is JSON Lines wrapped in `# VIBETAGS` hash markers — deliberately *not* a
`.json` file, so it rides the module-sidecar merge in multi-module builds instead of
last-writer-wins. Positions come from `SourcePositionResolver` (javac Compiler Tree API, resolved in
`process()` while rounds are live) as `model.SourceLocation`. Gradle's incremental-processing
wrapper is reflectively unwrapped so positions survive Gradle-run javac (`treesFor`); under
genuinely non-javac compilers (ECJ) entries omit position fields. That last sentence is
measured rather than asserted: the `ecj-degradation` CI leg
(`tools/ecj-degradation-check.sh`) compiles `examples/basic` under both compilers and
compares — same locked elements, positions under javac only.

The `kind` field is `ElementTag.name()`, which mirrors `javax.lang.model.element.ElementKind`
name-for-name (`CLASS`, `METHOD`, `FIELD`, …), plus `UNKNOWN` when the compiler reports no kind.
Renaming a constant is a breaking change to this format, not a refactor — `ElementTagMappingTest`
pins the two enums together.

Consumed by the locked-files GitHub Action in `action/locked-files/`, which fails PRs whose diffs
touch locked line ranges, strip `@AILocked` annotations, or delete locked files.

## SPI registration

The processor is discovered via `META-INF/services/javax.annotation.processing.Processor`. It
claims `@SupportedAnnotationTypes("se.deversity.vibetags.annotations.*")` — the package wildcard,
not the universal `"*"` this section used to claim — so a new VibeTags annotation is picked up
automatically without touching the processor configuration, and a compilation carrying no VibeTags
annotations never pays for the processor at all.

The flip side: javac only invokes a processor whose claimed types match something in the compiled
sources. Under the package wildcard alone, a source set whose last `@AI*` annotation was just
removed would not run VibeTags: nothing regenerated or cleaned up, and `-Avibetags.check=true`
verifying nothing, so a CI drift gate passing vacuously. That was the behaviour until #781, and it
is why the claim widens to `"*"` whenever a `.vibetags-mod-*` sidecar at the root records elements
(see below). A project with no sidecar, which is every project that has never had an annotation,
still never pays for the processor. What remains out of reach is a source set with no sources left
at all, which no build compiles.
The round universe is also declaration-scoped: an `@AI*` annotation inside a method body, an
initializer block or a lambda (a local class, an anonymous class member) neither triggers the
processor nor reaches it. When the
processor runs for some other reason, `MethodBodyGuardrailScanner` spots those through the Tree
API and warns instead of letting them be a silent no-op; a compilation whose only guardrails sit
inside bodies stays wholly invisible.

Three states widen the claim to `"*"`, so that a compilation with no VibeTags annotation still runs
the processor: a project carrying the `.vibetags-transitive` marker, whose guardrails all come from
dependencies; a project with a sidecar that records elements, so that a source set emptied of its
annotations can retire them (#781); and a project where `TESTING.md` was deleted while a routed test round's sidecar
still holds its unrouted body (#782). The last clears itself at the next test compile, which
rewrites that sidecar unrouted. The cost of the middle one is that every compilation of a project
that has guardrails now reaches the fingerprint check, its unannotated source sets included; an
unannotated round with no sidecar under its own id writes nothing. Without it, a main-only build of unannotated sources would leave
the test guardrails in a sidecar and in no file.

## Gradle incremental annotation processing

The processor is declared as **aggregating** in
`META-INF/gradle/incremental.annotation.processors`, the truthful category: the generated files
(`CLAUDE.md`, `.cursorrules`, `llms.txt`, etc.) aggregate annotations from the entire compilation
unit, and an `isolating` declaration would produce stale output.

Do not read that declaration as a promise of incremental behaviour. Gradle's incremental
annotation processing contract says aggregating processors "can only read `CLASS` or `RUNTIME`
retention annotations", and every VibeTags annotation is deliberately `SOURCE` retention (zero
runtime footprint) — which puts VibeTags outside the documented support envelope. What Gradle
does with a rule-breaking processor is version-dependent; its userguide promises nothing better
than "silent failures". The "re-runs only when annotations change" incrementality this section
previously claimed is not something a consumer should count on.

### The partial round, and what the processor does about it

Gradle's incremental compiler decides which sources to recompile from the annotations it can see
in class files. It can see none of VibeTags', so an edit to one annotated file recompiles that
file alone. The processor is then handed one element where the last build had twelve, and every
element it was not shown looks exactly like an element whose annotation was deleted. Regenerating
from that view deleted 22 committed rule files and cut a whole block out of `CLAUDE.md`, exit code
0, nothing on the console.

`PartialRoundDetector` refuses that round. It calls a compilation partial only when two
independent facts hold: a sidecar describing this compilation's own source tree and source set
(a main round never consults the test source set's sidecar, whose elements it never produces, and a
module round never consults a parent module's, such as a reactor root that compiles sources of its
own, nor another module's sidecar that recorded source roots none of which this round compiles,
which is how modules sharing one directory under `-Avibetags.module` tell their records apart, #1119) names an element the round did not produce, **and** a `.java` file under a source root the round did compile from
was not compiled and names `se.deversity.vibetags.annotations`. When no such file is found there,
the module directory of the compiling module's own sidecar is walked, for the elements that sidecar
recorded, for an uncompiled file that names the package and declares that element's own type: a second source root of the same
source set (`src/main/extra`, added by build-helper or a Gradle `srcDir`) that the round compiled
nothing from is found that way (#1060). A missing package is declared by its `package-info.java`, which is found by the package it declares rather than by its file name (#1261). Another module's sidecar never starts this walk: modules
configured from one root build file share a directory, and the walk would find each other's
sources. For the same reason a module whose directory another module shares walks only the source
roots it recorded, never the shared directory itself (#1119). Build output, generated-source trees and hidden directories are not walked. The same
search then covers the source roots that sidecar recorded: each full round stores the roots it
compiled from (relative to the VibeTags root, under the reserved `~roots` key), which is what
reaches a second root outside the module directory, `../shared/src` from build-helper or a Gradle
`srcDir("../common")` (#1065). The same record identifies a round compiled from such a root
alone: no build file above it names the module, so it used to resolve to the reactor root, or to
nothing, and rewrite the module's region from those files. A round whose files all lie in one
module's directory or in roots that module recorded, at least one outside the directory, is now
filed under that module, unless a build file below it names another module or a second module
recorded the same root. Only a module below the VibeTags root claims, and only roots inside it, so
sources compiled from outside the root keep their content-hash id (`ModuleRootResolver.withRecordedOwner`; a conventional `src/` round never
reads a sidecar for this). A sidecar written before that key existed records none, so such a root
is seen from the first full round after upgrading. Either fact alone is ambiguous —
the first is also what deleting an annotation looks like, the second is also what a source
excluded from compilation looks like — and together they are not. When both hold, nothing is
written, nothing is swept, no fingerprint is recorded, and a `WARNING` names the sources the round
never read. `PartialRoundGuardrailLossTest` pins both the refusal and its opposite: an annotation
genuinely removed from a source the round *did* compile still loses its rule file.

The guard degrades to silence rather than to a false alarm. A compilation whose sources are
in-memory, or run by a compiler that exposes neither the Tree API nor `Elements.getFileObjectOf`
(kapt, ECJ), resolves no source root, so the second condition can never hold and the round is
never called partial — the same behaviour as before this existed. `PartialRoundGuardrailLossTest`
covers the wrapped-`ProcessingEnvironment` case that Gradle actually presents, because a guard
that is inert in exactly the builds it exists for is the failure mode worth pinning.

The cost is that a Gradle incremental build no longer updates the guardrail files at all; it
leaves them as the last full compile wrote them and says so. Run `./gradlew clean compileJava`, or
set `options.incremental = false` on the `JavaCompile` task, to get regeneration back. Stale and
loud beats destroyed and silent, and the ordering is not a preference: a deletion committed
without being read cannot be noticed later.
