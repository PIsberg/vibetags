package se.deversity.vibetags.processor;

import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.StandardLocation;
import javax.tools.ToolProvider;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Self-contained test harness that compiles annotated Java sources directly via
 * {@link JavaCompiler}, writing processor output to a {@code @TempDir}. Tests
 * using this harness have no dependency on the example project being compiled.
 *
 * <p>Usage pattern (compile once per test class):
 * <pre>{@code
 *   @TempDir static Path tempDir;
 *   private static ProcessorTestHarness harness;
 *
 *   @BeforeAll
 *   static void setUp() throws IOException {
 *       harness = ProcessorTestHarness.withExampleSources(tempDir);
 *   }
 * }</pre>
 */
class ProcessorTestHarness {

    /**
     * Whether {@code text} names {@code qualifiedName}: literally, or as a member of a grouped
     * scoped-rules index line, {@code <elements in="a.b">C</elements>} or {@code - `a.b`: `C`}
     * (issue #839). Use it for a negative assertion on an aggregate that may be indexed; a plain
     * {@code contains} there is false either way and the assertion cannot fail.
     */
    static boolean mentions(String text, String qualifiedName) {
        if (text.contains(qualifiedName)) {
            return true;
        }
        int dot = qualifiedName.lastIndexOf('.');
        if (dot <= 0) {
            return false;
        }
        String prefix = Pattern.quote(qualifiedName.substring(0, dot));
        String name = qualifiedName.substring(dot + 1);
        // An entry may also name its role file: rules="..." in XML, a trailing → `file` in markdown (#931).
        Matcher xml = Pattern.compile("<elements in=\"" + prefix + "\"(?: rules=\"[^\"]*\")?>([^<]*)</elements>").matcher(text);
        while (xml.find()) {
            if (Arrays.asList(xml.group(1).split(", ")).contains(name)) {
                return true;
            }
        }
        Matcher md = Pattern.compile("(?m)^- `" + prefix + "`: (.*?)(?: → `[^`]*`)?$").matcher(text);
        while (md.find()) {
            if (Arrays.asList(md.group(1).replace("`", "").split(", ")).contains(name)) {
                return true;
            }
        }
        return false;
    }

    /**
     * One file manager per test thread, reused across every compilation that thread runs.
     *
     * <p>A {@code StandardJavaFileManager} caches its view of the classpath and of the JDK image:
     * building a fresh one per compile made javac re-open and re-index all 26 classpath entries
     * and rebuild its {@code jrt:} index for each of the 278 compilations the suite performs.
     * Measured on the {@code e2e} tier, reuse cut compile time from 931 s to 643 s of thread time.
     *
     * <p>That is CPU, not wall clock, and the distinction matters: at the default thread count the
     * tier takes the same time either way (48.2 s against 48.4 s, three alternating runs each),
     * and CI's e2e step is unchanged too (26 s and 28 s, against a 20 s to 31 s spread over eight
     * runs of {@code main}). Neither a 16-core desktop nor a GitHub runner is CPU-bound here;
     * instrumenting the harness put the wall clock on filesystem contention instead. Keep this for
     * the CPU it saves, and do not cite a wall-clock figure for it without measuring again.
     *
     * <p>Per-thread rather than global because {@code JavacFileManager} is not thread-safe and the
     * suite runs test classes and methods concurrently. Everything a compilation varies —
     * {@code CLASS_OUTPUT}, the options, the compilation units — is set per call, so nothing
     * leaks between tests on the same thread; the 1537 tests of the {@code e2e} tier are the
     * regression check on that. Never closed: the instance lives for the lifetime of the fork.
     */
    private static final ThreadLocal<StandardJavaFileManager> SHARED_FILE_MANAGER =
        ThreadLocal.withInitial(
            () -> ToolProvider.getSystemJavaCompiler().getStandardFileManager(null, null, null));

    /**
     * This thread's shared file manager. Test classes that drive javac themselves should use this
     * instead of {@code getStandardFileManager}; see {@link #SHARED_FILE_MANAGER} for the
     * measurement that motivates it.
     *
     * <p>Never put the result in a try-with-resources, and never wrap it in a forwarding manager
     * to absorb the {@code close()}. javac wraps any file manager that is not its own
     * {@code JavacFileManager} in {@code ClientCodeWrapper$WrappedJavaFileManager}, and CodeQL's
     * Java extractor reflects into that wrapper's {@code clientJavaFileManager} field — which
     * {@code jdk.compiler} does not open, so the whole suite fails under CodeQL with
     * {@code InaccessibleObjectException}. Handing javac its own class back keeps the compilation
     * indistinguishable from one that built a fresh manager.
     */
    static StandardJavaFileManager sharedFileManager() {
        return SHARED_FILE_MANAGER.get();
    }

    private final Path root;
    private final List<JavaFileObject> sources = new ArrayList<>();
    private final List<Path> fileSources = new ArrayList<>();
    private javax.annotation.processing.Processor processorOverride;
    private List<javax.annotation.processing.Processor> peers = List.of();

    ProcessorTestHarness(Path tempDir) throws IOException {
        this(tempDir, true);
    }

    /**
     * @param createDefaults when {@code true}, all opt-in signal files are created so every
     *                       service activates; when {@code false}, no opt-in files are created —
     *                       the caller opts in explicitly via {@link #touchOptIn(String)}.
     */
    ProcessorTestHarness(Path tempDir, boolean createDefaults) throws IOException {
        this.root = tempDir;
        if (createDefaults) {
            createOptInFiles();
        }
    }

    /** Creates a single empty opt-in signal file (relative to the temp root). */
    void touchOptIn(String relative) throws IOException {
        touch(relative);
    }

    /** Creates empty opt-in signal files so the processor activates all services. */
    private void createOptInFiles() throws IOException {
        touch(".cursorrules");
        touch("CLAUDE.md");
        touch(".aiexclude");
        touch("AGENTS.md");
        touch("QWEN.md");
        touch(".github/copilot-instructions.md");
        touch("llms.txt");
        touch("llms-full.txt");
        touch(".cursorignore");
        touch(".qwenignore");
        touch(".codex/rules/vibetags.rules");
        touch(".qwen/commands/refactor.md");
        touch("CONVENTIONS.md");
        touch(".aiderignore");
        touch(".trae/rules/.vibetags");
        touch(".roo/rules/.vibetags");
        // New platforms
        touch(".windsurfrules");
        touch(".rules");
        touch(".continue/rules/.vibetags");
        touch(".tabnine/guidelines/.vibetags");
        // v0.8.0 platforms
        touch(".codeiumignore");
        // v0.9.6 platforms
        touch("GEMINI.md");
        // v0.9.7 platforms
        touch(".junie/guidelines.md");
        touch(".junie/AGENTS.md");
        touch(".kiro/steering/.vibetags");
        // Grok Build scoped rules: granular with no aggregate sibling, so opting it in by
        // default cannot collapse another platform's aggregate to an index.
        touch(".grok/rules/.vibetags");
        // 2026-09 platform sweep: none of these has an aggregate sibling, so opting them in
        // by default cannot collapse another platform's file to a scoped-rules index.
        touch(".agents/rules/.vibetags");
        touch(".aiassistant/rules/.vibetags");
        touch(".augment/rules/.vibetags");
        touch(".goosehints");
        // Gemini Code Assist's review style guide, and aider's config, which is the file that
        // makes aider load the CONVENTIONS.md this harness already opts into.
        touch(".gemini/styleguide.md");
        touch(".aider.conf.yml");
        // Greptile's PR reviewer: the legacy root greptile.json and the recommended rules.md
        touch("greptile.json");
        touch(".greptile/rules.md");
        touch(".greptile/config.json");
        // Ignore files for three platforms whose rules directory is already opted in above
        touch(".rooignore");
        touch(".continueignore");
        touch(".augmentignore");
        // Cross-client Agent Skills location and Replit Agent context file. Neither has an
        // aggregate sibling, so opting them in by default collapses nothing.
        touch(".agents/skills/vibetags-guardrails/SKILL.md");
        touch("replit.md");
        // Devin Desktop (formerly Windsurf): .devin/rules/ has no VibeTags aggregate sibling, so
        // opting it in by default collapses nothing; .devinignore is its ignore file (#671)
        touch(".devin/rules/.vibetags");
        touch(".devinignore");
        // The 2027-01 audit's outputs. .qwen/rules and .codebuddy/rules are left out with the other
        // directories that collapse an aggregate; see the note at the end.
        touch("CODEBUDDY.md");
        touch(".qoder/rules/.vibetags");
        touch(".openhands/skills/.vibetags");
        touch("TABNINE.md");
        touch(".tabnineignore");
        touch(".kiroignore");
        touch(".geminiignore");
        touch(".cursor/BUGBOT.md");
        touch(".gitlab/duo/mr-review-instructions.yaml");
        // Context-packer ignore files
        touch(".repomixignore");
        touch(".gitingestignore");
        touch(".gptignore");
        // AI pull-request reviewers
        touch(".coderabbit.yaml");
        touch(".coderabbit/instructions/vibetags.md");
        touch(".pr_agent.toml");
        // Modes
        touch(".roomodes");
        // Machine-readable @AILocked report
        touch(".vibetags-locks");
        // Claude Code local override, Skill, and granular rules; Copilot granular instructions
        touch("CLAUDE.local.md");
        touch(".claude/skills/vibetags-guardrails/SKILL.md");
        // NOTE: the granular directories whose platform ALSO has an aggregate file (GranularPairing
        // lists them: .claude/rules ↔ CLAUDE.md, .cursor/rules ↔ .cursorrules, .qwen/rules ↔ QWEN.md
        // and so on) are intentionally NOT opted in by default.
        // Co-activating both would collapse the aggregate to a scoped-rules index; the default harness
        // represents the common single-opt-in case (full aggregate output). Tests that want the index
        // behavior opt into the granular sibling explicitly via withExampleSources(dir, extraOptIns…).
    }

    private void touch(String relative) throws IOException {
        Path p = root.resolve(relative);
        Files.createDirectories(p.getParent());
        if (!Files.exists(p)) {
            Files.createFile(p);
        }
    }

    /**
     * Blocks until the filesystem clock has advanced far enough that a file written after this
     * call is guaranteed a strictly-greater last-modified timestamp than one written before it.
     *
     * <p>The write cache and fingerprint short-circuit compare millisecond mtimes, so mtime-based
     * tests must let the on-disk timestamp move on between two compiles. This adapts to the
     * filesystem's actual mtime granularity (~1 ms on ext4/NTFS/APFS, up to ~2 s on FAT) by
     * probing it directly, instead of always paying a fixed 1.5 s worst-case wait. Capped at 2 s
     * so a coarse or quirky filesystem can never hang the suite.
     */
    static void awaitFilesystemTick(Path dir) throws IOException, InterruptedException {
        Path probe = Files.createTempFile(dir, ".tick", ".tmp");
        try {
            long start = Files.getLastModifiedTime(probe).toMillis();
            long deadlineNanos = System.nanoTime() + 2_000_000_000L; // 2 s safety cap
            while (true) {
                Files.write(probe, new byte[]{1});
                if (Files.getLastModifiedTime(probe).toMillis() > start) {
                    return;
                }
                if (System.nanoTime() >= deadlineNanos) {
                    return;
                }
                Thread.sleep(1);
            }
        } finally {
            Files.deleteIfExists(probe);
        }
    }

    /** Queues an in-memory Java source file (fully qualified class name + source content). */
    void addSource(String qualifiedClassName, String content) {
        String path = qualifiedClassName.replace('.', '/') + ".java";
        sources.add(new StringSource(path, content));
    }

    /**
     * Queues a Java source file that exists on disk. Unlike {@link #addSource}, the compiled
     * source has a real {@code file:} URI, so {@code ModuleRootResolver} can walk up from it to
     * a build file — required for multi-module identity tests. The file is compiled as-is; the
     * caller is responsible for writing it (see {@link #writeSourceFile}).
     */
    void addSourceFile(Path file) {
        fileSources.add(file);
    }

    /**
     * Writes {@code content} to {@code relativePath} under the temp root (creating parent
     * directories) and queues it for compilation as a file-backed source.
     */
    Path writeSourceFile(String relativePath, String content) throws IOException {
        Path p = root.resolve(relativePath);
        Files.createDirectories(p.getParent());
        Files.writeString(p, content, StandardCharsets.UTF_8);
        addSourceFile(p);
        return p;
    }

    /** Clears all queued sources so the harness can run a second, different compilation. */
    void clearSources() {
        sources.clear();
        fileSources.clear();
    }

    /**
     * Runs {@link AIGuardrailProcessor} via the Java compiler against the queued sources.
     * The processor option {@code -Avibetags.root} is set to {@link #root} so that all
     * generated AI config files land in the temp directory.
     *
     * @param extraOptions additional compiler options (e.g. {@code "-Avibetags.check=true"})
     */
    void compile(String... extraOptions) {
        compileReturningDiagnostics(extraOptions);
    }

    /**
     * Compiles with a caller-supplied processor instance instead of a plain
     * {@link AIGuardrailProcessor}. Lets a test reproduce a build that wraps the
     * {@code ProcessingEnvironment} the way Gradle's incremental processing does.
     */
    void compileWith(javax.annotation.processing.Processor processor, String... extraOptions) {
        compileWithReturningDiagnostics(processor, extraOptions);
    }

    /** As {@link #compileWith}, returning what javac reported. */
    List<javax.tools.Diagnostic<? extends JavaFileObject>> compileWithReturningDiagnostics(
            javax.annotation.processing.Processor processor, String... extraOptions) {
        this.processorOverride = processor;
        try {
            return compileReturningDiagnostics(extraOptions);
        } finally {
            this.processorOverride = null;
        }
    }

    /**
     * Compiles with {@link AIGuardrailProcessor} and {@code peer} in the same javac invocation, the
     * way a build runs VibeTags beside Immutables, MapStruct or hibernate-processor. VibeTags is
     * handed to javac first, so the peer's generated sources reach it only in a later round.
     */
    void compileAlongside(javax.annotation.processing.Processor peer, String... extraOptions) {
        compileAlongsideReturningDiagnostics(peer, extraOptions);
    }

    /** As {@link #compileAlongside}, returning what javac reported. */
    List<javax.tools.Diagnostic<? extends JavaFileObject>> compileAlongsideReturningDiagnostics(
            javax.annotation.processing.Processor peer, String... extraOptions) {
        this.peers = List.of(peer);
        try {
            return compileReturningDiagnostics(extraOptions);
        } finally {
            this.peers = List.of();
        }
    }

    List<javax.tools.Diagnostic<? extends JavaFileObject>> compileReturningDiagnostics(String... extraOptions) {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) {
            throw new IllegalStateException("JavaCompiler unavailable — run tests with a JDK, not a JRE");
        }
        DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
        StandardJavaFileManager fm = sharedFileManager();
        try {
            Path classOut = root.resolve("classes");
            Files.createDirectories(classOut);
            fm.setLocation(StandardLocation.CLASS_OUTPUT, List.of(classOut.toFile()));

            List<String> options = new ArrayList<>(List.of(
                "-classpath", System.getProperty("java.class.path"),
                "-proc:only",
                "-Avibetags.root=" + root.toAbsolutePath()
            ));
            options.addAll(List.of(extraOptions));

            List<JavaFileObject> units = new ArrayList<>(sources);
            if (!fileSources.isEmpty()) {
                fm.getJavaFileObjectsFromPaths(fileSources).forEach(units::add);
            }
            JavaCompiler.CompilationTask task = compiler.getTask(
                null, fm, diagnostics, options, null, units
            );
            List<javax.annotation.processing.Processor> processors = new ArrayList<>();
            processors.add(processorOverride != null ? processorOverride : new AIGuardrailProcessor());
            processors.addAll(peers);
            task.setProcessors(processors);
            task.call();
            return diagnostics.getDiagnostics();
        } catch (IOException e) {
            throw new RuntimeException("Compilation setup failed", e);
        }
    }

    /** Returns the temp directory that receives all processor output. */
    Path root() {
        return root;
    }

    /** Reads a file relative to the temp root, returning empty string if absent. */
    String readFile(String relative) throws IOException {
        Path p = root.resolve(relative);
        return Files.exists(p) ? Files.readString(p, StandardCharsets.UTF_8) : "";
    }

    /** Returns {@code true} if the file exists in the temp root. */
    boolean fileExists(String relative) {
        return Files.exists(root.resolve(relative));
    }

    // -----------------------------------------------------------------------
    // Shared example source set
    // -----------------------------------------------------------------------

    /**
     * Returns a harness pre-loaded with annotated sources that mirror the example project.
     * The annotation mix covers every annotation type so all assertion-level tests pass.
     */
    static ProcessorTestHarness withExampleSources(Path tempDir) throws IOException {
        ProcessorTestHarness h = new ProcessorTestHarness(tempDir);
        addExampleSources(h);
        h.compile();
        return h;
    }

    /**
     * Same as {@link #withExampleSources(Path)} but also opts into {@code extraOptIns} before
     * compiling — used by granular tests to activate a granular directory whose aggregate sibling
     * is on by default, so the aggregate collapses to a scoped-rules index and the scoped files are
     * produced. The single-arg overload is unaffected (non-varargs wins for a lone {@code Path}).
     */
    static ProcessorTestHarness withExampleSources(Path tempDir, String... extraOptIns) throws IOException {
        ProcessorTestHarness h = new ProcessorTestHarness(tempDir);
        for (String optIn : extraOptIns) {
            h.touchOptIn(optIn);
        }
        addExampleSources(h);
        h.compile();
        return h;
    }

    /**
     * Same annotated sources as {@link #withExampleSources(Path)} but opting in to only the given
     * signal files (no others). Used to exercise the AGENTS.md "sole-file fallback" rule, where
     * AGENTS.md is only managed when it is the only AI config file present.
     */
    static ProcessorTestHarness withExampleSourcesSoleOptIn(Path tempDir, String optInFile) throws IOException {
        ProcessorTestHarness h = new ProcessorTestHarness(tempDir, false);
        h.touchOptIn(optInFile);
        addExampleSources(h);
        h.compile();
        return h;
    }

    static void addExampleSources(ProcessorTestHarness h) {
        h.addSource("com.example.payment.PaymentProcessor",
            "package com.example.payment;\n" +
            "import se.deversity.vibetags.annotations.AILocked;\n" +
            "@AILocked(reason = \"Core payment logic - do not refactor\")\n" +
            "public class PaymentProcessor {}\n");

        h.addSource("com.example.security.SecurityConfig",
            "package com.example.security;\n" +
            "import se.deversity.vibetags.annotations.*;\n" +
            "@AILocked(reason = \"Security configuration - auth rules must not change without security review\")\n" +
            "@AIContext(focus = \"authentication flow\", avoids = \"reflection-based access\")\n" +
            "public class SecurityConfig {}\n");

        h.addSource("com.example.database.DatabaseConnector",
            "package com.example.database;\n" +
            "import se.deversity.vibetags.annotations.AIAudit;\n" +
            "@AIAudit(checkFor = {\"SQL Injection\", \"Thread Safety issues\"})\n" +
            "public class DatabaseConnector {}\n");

        h.addSource("com.example.internal.GeneratedMetadata",
            "package com.example.internal;\n" +
            "import se.deversity.vibetags.annotations.AIIgnore;\n" +
            "@AIIgnore(reason = \"Auto-generated file - treat as non-existent\")\n" +
            "public class GeneratedMetadata {}\n");

        h.addSource("com.example.utils.StringParser",
            "package com.example.utils;\n" +
            "import se.deversity.vibetags.annotations.AIContext;\n" +
            "@AIContext(focus = \"memory usage\", avoids = \"java.util.regex\")\n" +
            "public class StringParser {}\n");

        h.addSource("com.example.service.NotificationService",
            "package com.example.service;\n" +
            "import se.deversity.vibetags.annotations.AIDraft;\n" +
            "@AIDraft(instructions = \"Implement email sending via SMTP and SMS via Twilio\")\n" +
            "public class NotificationService {}\n");

        h.addSource("com.example.UserProfile",
            "package com.example;\n" +
            "import se.deversity.vibetags.annotations.AIPrivacy;\n" +
            "public class UserProfile {\n" +
            "    @AIPrivacy(reason = \"Contains PII - GDPR protected\")\n" +
            "    private String email;\n" +
            "}\n");

        h.addSource("com.example.core.CriticalService",
            "package com.example.core;\n" +
            "import se.deversity.vibetags.annotations.AICore;\n" +
            "@AICore(sensitivity = \"high\", note = \"payment processing core — battle-tested\")\n" +
            "public class CriticalService {}\n");

        h.addSource("com.example.perf.HotPathRouter",
            "package com.example.perf;\n" +
            "import se.deversity.vibetags.annotations.AIPerformance;\n" +
            "@AIPerformance(constraint = \"O(1) per invocation — no allocations on the hot path\")\n" +
            "public class HotPathRouter {}\n");

        h.addSource("com.example.api.PaymentGateway",
            "package com.example.api;\n" +
            "import se.deversity.vibetags.annotations.AIContract;\n" +
            "public interface PaymentGateway {\n" +
            "    @AIContract(reason = \"External payment gateway API — breaking changes will violate SLA\")\n" +
            "    double charge(String customerId, double amount);\n" +
            "}\n");
    }

    // -----------------------------------------------------------------------
    // Internal: in-memory Java source file
    // -----------------------------------------------------------------------

    private static final class StringSource extends SimpleJavaFileObject {
        private final String content;

        StringSource(String path, String content) {
            super(URI.create("string:///" + path), Kind.SOURCE);
            this.content = content;
        }

        @Override
        public CharSequence getCharContent(boolean ignoreEncodingErrors) {
            return content;
        }
    }
}
