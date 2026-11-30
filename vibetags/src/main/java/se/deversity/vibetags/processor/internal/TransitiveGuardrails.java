package se.deversity.vibetags.processor.internal;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import se.deversity.vibetags.processor.internal.content.TransitiveRules;
import se.deversity.vibetags.processor.model.GuardrailModel;

import javax.annotation.processing.Messager;
import javax.annotation.processing.ProcessingEnvironment;
import javax.annotation.processing.RoundEnvironment;
import javax.tools.Diagnostic;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Transitive guardrails for one compilation: what this build inherits from the manifests its
 * dependencies publish ({@code .vibetags-transitive}), and what it publishes for its own consumers
 * ({@code .vibetags-manifest}). Both halves are file-presence opt-ins, matching every other
 * VibeTags output, and both are advisory: neither can fail the build.
 *
 * <p>Holds the settings the options give ({@code -Avibetags.manifest.max}, {@code .dir},
 * {@code .packages}, {@code .origin}) and runs the three steps the processor used to: scanning each
 * live round's imports, folding the inherited rules into the collector under the advisory cap, and
 * publishing this build's package rules. The manifests read are third-party input, and
 * {@link TransitiveManifestReader} is the trust boundary for them; this class only decides when it
 * runs, and keeps the cap, which never drops a safety-tier rule ({@link TransitiveRules#capped}).
 */
public final class TransitiveGuardrails {

    private static final TransitiveGuardrails NONE =
        new TransitiveGuardrails(false, "", null, 0, null, List.of());

    /**
     * Whether this build publishes its package-level guardrails for downstream consumers
     * ({@code .vibetags-manifest} present at the root). Opt-in, like every other VibeTags output:
     * upgrading the processor must never start putting a library's internals into its JAR.
     */
    private final boolean publishes;

    /** Artifact coordinate stamped into emitted manifests; {@code ""} when the build did not name itself. */
    private final String origin;

    /**
     * Reads dependency manifests off the compile classpath; {@code null} unless the project opted
     * in with {@code .vibetags-transitive}. Held across rounds because discovery needs the live
     * Tree API and the result is consumed once, at the end.
     */
    private final @Nullable TransitiveManifestReader reader;

    /**
     * Cap on inherited advisory rules ({@code -Avibetags.manifest.max}); non-positive means no
     * limit. Safety-tier rules are never dropped, and a cap that drops anything says so as a NOTE.
     */
    private final int maxAdvisory;

    /** {@code -Avibetags.manifest.dir}: a directory of pre-extracted manifests, or {@code null}. */
    private final @Nullable Path manifestDir;

    /** {@code -Avibetags.manifest.packages}: explicit lookup keys for builds with no Tree API. */
    private final List<String> manifestPackages;

    private TransitiveGuardrails(boolean publishes, String origin, @Nullable TransitiveManifestReader reader,
                                 int maxAdvisory, @Nullable Path manifestDir, List<String> manifestPackages) {
        this.publishes = publishes;
        this.origin = origin;
        this.reader = reader;
        this.maxAdvisory = maxAdvisory;
        this.manifestDir = manifestDir;
        this.manifestPackages = manifestPackages;
    }

    /** Neither half opted in: what a processor holds before {@code init()} has read anything. */
    public static TransitiveGuardrails none() {
        return NONE;
    }

    /**
     * The settings the opt-in files under {@code root} and the options give. A malformed option is
     * reported on {@code messager} and read as its default.
     */
    public static TransitiveGuardrails configure(Map<String, String> options, Path root, Messager messager,
                                                 @Nullable Logger log) {
        boolean publishes = TransitiveManifestWriter.optedIn(root);
        String origin = "";
        if (publishes) {
            String originOption = options.get("vibetags.manifest.origin");
            origin = (originOption != null && !originOption.isBlank())
                ? originOption.strip() : TransitiveManifestWriter.originFrom(root);
        }
        TransitiveManifestReader reader = TransitiveManifestReader.optedIn(root) ? new TransitiveManifestReader(log) : null;
        int maxAdvisory = ProcessorOptions.nonNegativeInt(options, "vibetags.manifest.max", messager);
        Path dirOption = ProcessorOptions.path(options, "vibetags.manifest.dir", messager);
        Path manifestDir = dirOption != null ? root.resolve(dirOption).normalize() : null;
        String packagesOption = options.get("vibetags.manifest.packages");
        List<String> manifestPackages = (packagesOption == null || packagesOption.isBlank())
            ? List.of()
            : java.util.Arrays.stream(packagesOption.split(",")).map(String::strip)
                .filter(s -> !s.isEmpty()).toList();
        return new TransitiveGuardrails(publishes, origin, reader, maxAdvisory, manifestDir, manifestPackages);
    }

    /** Whether this build inherits from its dependencies' manifests ({@code .vibetags-transitive}). */
    public boolean inherits() {
        return reader != null;
    }

    /** Whether this build publishes manifests for its consumers ({@code .vibetags-manifest}). */
    public boolean publishes() {
        return publishes;
    }

    /** Looks up the manifests this live round's imports name; nothing unless the build inherits. */
    public void scanRound(ProcessingEnvironment env, RoundEnvironment roundEnv) {
        TransitiveManifestReader r = reader;
        if (r != null) {
            r.scanRound(env, roundEnv);
        }
    }

    /**
     * Folds the guardrails discovered on the compile classpath into {@code collector}, so they reach
     * the model every renderer and the build fingerprint read from.
     *
     * <p>Run before {@code generateFiles()} for a reason worth stating: that method's first act is a
     * fingerprint short-circuit, and inherited rules are the one input the annotation set cannot
     * speak for. A dependency upgrade changes what the files should say while every annotation in
     * this project is byte-identical, so rules arriving after the fingerprint would simply never be
     * written, with nothing anywhere reporting a problem.
     */
    public void applyTo(AnnotationCollector collector, ProcessingEnvironment env, @Nullable Logger log) {
        TransitiveManifestReader r = reader;
        if (r == null || !resolveSources(r, env, log)) {
            return;
        }
        TransitiveRules.Capped capped = TransitiveRules.capped(r.rules(), maxAdvisory);
        collector.addTransitiveRules(capped.kept());
        report(capped, r.lookupCount(), env.getMessager(), log);
    }

    /**
     * Resolves the manifests named by option, then says whether discovery can answer here at all.
     * When it cannot, a note says so: reporting nothing would read exactly like "no dependency
     * publishes guardrails", which is the answer a reader would act on.
     */
    private boolean resolveSources(TransitiveManifestReader r, ProcessingEnvironment env, @Nullable Logger log) {
        // A build tool that resolved the dependency graph itself, or a compiler with no Tree API,
        // supplies its keys explicitly. Both run in addition to import discovery, never instead:
        // a project may legitimately use one for the module path and the other for the classpath.
        Path dir = manifestDir;
        if (dir != null) {
            for (String bad : r.resolveDirectory(dir)) {
                env.getMessager().printMessage(Diagnostic.Kind.WARNING,
                    "VibeTags: could not read dependency manifest " + bad);
            }
        }
        if (!manifestPackages.isEmpty()) {
            r.resolveExplicit(env.getFiler(), manifestPackages);
        }
        if (!r.treesUnavailable() || dir != null || !manifestPackages.isEmpty()) {
            return true;
        }
        env.getMessager().printMessage(Diagnostic.Kind.NOTE,
            "VibeTags: transitive guardrails opted in, but this compiler exposes no Tree API ("
                + r.treesUnavailableReason() + "); dependency manifests were not discovered. "
                + "Use -Avibetags.manifest.dir or -Avibetags.manifest.packages.");
        if (log != null) {
            log.info("Transitive discovery skipped: no Tree API ({}).", r.treesUnavailableReason());
        }
        return false;
    }

    /** Says how many inherited rules were kept, and what the advisory cap dropped. */
    private void report(TransitiveRules.Capped capped, int lookups, Messager messager, @Nullable Logger log) {
        int kept = capped.kept().size();
        int dropped = capped.dropped();
        if (kept + dropped > 0) {
            messager.printMessage(Diagnostic.Kind.NOTE,
                "VibeTags: inherited " + kept + " guardrail(s) from dependencies"
                    + (dropped > 0 ? " (" + dropped + " advisory rule(s) dropped by -Avibetags.manifest.max="
                        + maxAdvisory + ")" : "")
                    + " after " + lookups + " classpath lookup(s).");
        }
        if (log != null) {
            log.info("Transitive guardrails: {} kept, {} dropped, {} lookups.", kept, dropped, lookups);
            if (dropped > 0) {
                // A cap that reports nothing is indistinguishable from full coverage.
                log.warn("transitive.skip reason=advisory-cap cap={} dropped={}", maxAdvisory, dropped);
            }
        }
    }

    /**
     * Publishes this build's package-level guardrails into its own class output, where the JAR task
     * picks them up. No-op unless {@code .vibetags-manifest} opted the build in; {@code model} is
     * asked only then.
     */
    public void publish(Supplier<GuardrailModel> model, String processorVersion, ProcessingEnvironment env,
                        @Nullable Logger log) {
        if (!publishes) {
            return;
        }
        try {
            List<String> written = TransitiveManifestWriter.emit(
                env.getFiler(), model.get(), origin, processorVersion, log);
            if (!written.isEmpty()) {
                env.getMessager().printMessage(Diagnostic.Kind.NOTE,
                    "VibeTags: published " + written.size() + " dependency manifest(s) for "
                        + String.join(", ", written)
                        + (origin.isEmpty()
                            ? " (no origin coordinate set; consumers will see the rules unattributed)"
                            : " as " + origin));
            }
            if (log != null) {
                log.info("Published {} transitive manifest(s).", written.size());
            }
        } catch (IOException | RuntimeException e) {
            // Publishing is advisory. A Filer that refuses the write (a second annotation-processing
            // pass over the same output, a read-only build directory) must not fail the library's
            // build over a file only its consumers read.
            env.getMessager().printMessage(Diagnostic.Kind.WARNING,
                "VibeTags: could not publish dependency manifests (build not affected): " + e);
            if (log != null) {
                log.warn("manifest.skip reason=write-failed detail={}", e.toString());
            }
        }
    }
}
