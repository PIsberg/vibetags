package se.deversity.vibetags.processor;

import org.jspecify.annotations.Nullable;
import se.deversity.vibetags.processor.internal.ModuleSidecar;
import se.deversity.vibetags.processor.internal.ReplayableDiagnostic;
import se.deversity.vibetags.processor.internal.WriteCache;

import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.Element;
import javax.tools.Diagnostic;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The early exit (#834): a compilation whose first round of sources matches what the last clean
 * run of its module recorded skips the collection walk and every write, and repeats the
 * diagnostics that run printed (#856).
 *
 * <p>One per compilation, holding what the rounds learn: the first round's source digest, whether
 * it matched, how many rounds had sources, and what validation printed while the rounds were live.
 * It decides the skip, and after a completed generation it records the digest only when the next
 * build may be skipped on its strength. What the digest is taken over, which options rule the exit
 * out, and the diagnostics a skipped build still raises are the processor's.
 */
final class EarlyExit {

    /**
     * Past this many diagnostics a build is not recorded as skippable: the record is repeated on
     * every rebuild, and a project raising more than this has a problem a skipped walk would not help.
     */
    static final int MAX_REPLAYED_DIAGNOSTICS = 1000;

    private final @Nullable WriteCache cache;
    private final Path root;
    /** The module the record is kept under; resolved by the first round, so asked late. */
    private final Supplier<String> moduleId;

    /**
     * The key for this compilation, taken on the first round that has sources, or {@code null}
     * when this compilation may not be skipped.
     */
    private volatile @Nullable String digest;

    /** Set when {@link #digest} matched the last clean run: the walk and every write are skipped. */
    private final AtomicBoolean unchanged = new AtomicBoolean();

    /** Set when a round after the skipped one brought sources, so the skip no longer holds. */
    private final AtomicBoolean appearedAfterSkip = new AtomicBoolean();

    /** Rounds that had root elements. A recorded digest vouches for a compilation with exactly one. */
    private final AtomicInteger roundsWithSources = new AtomicInteger();

    /** Validation errors the live rounds raised. A build that erred is never recorded as skippable. */
    private final AtomicInteger liveErrors = new AtomicInteger();

    /**
     * Every warning and note validation printed in the live rounds, in order. Recorded beside the
     * digest so a build skipped on it repeats them (#856); see {@link ReplayableDiagnostic}.
     */
    private final List<ReplayableDiagnostic> liveDiagnostics = Collections.synchronizedList(new ArrayList<>());

    /**
     * @param cache    where the record is kept; {@code null} when caching is off, which also turns the
     *                 exit off
     * @param root     the VibeTags root, whose sidecars a recorded digest must still match
     * @param moduleId the compiling module's id, asked each time the record is read or written
     */
    EarlyExit(@Nullable WriteCache cache, Path root, Supplier<String> moduleId) {
        this.cache = cache;
        this.root = root;
        this.moduleId = moduleId;
    }

    /**
     * Counts what validation printed in a live round. An error is counted; a warning, a mandatory
     * warning or a note is kept to be recorded and replayed. Anything else is not validation's.
     */
    void witness(Diagnostic.Kind kind, CharSequence msg, @Nullable Element e, @Nullable AnnotationMirror a) {
        if (kind == Diagnostic.Kind.ERROR) {
            liveErrors.incrementAndGet();
        } else if (kind == Diagnostic.Kind.WARNING || kind == Diagnostic.Kind.MANDATORY_WARNING
                || kind == Diagnostic.Kind.NOTE) {
            liveDiagnostics.add(ReplayableDiagnostic.of(kind, msg, e, a));
        }
    }

    /**
     * Whether this live round is skipped because the first round with sources matched the last
     * clean run. Decides on that first round and remembers the answer for the rest.
     *
     * @param hasSources    whether the round has root elements; a round without any decides nothing
     * @param allowed       whether this compilation may take the exit at all
     * @param digestOfRound the first round's digest, or {@code null} when it cannot be vouched for;
     *                      asked only on that round, and only when allowed
     * @param replay        given the recorded diagnostics when the round is skipped, to print them
     *                      while the round is still live
     */
    boolean skipRound(boolean hasSources, boolean allowed, Supplier<@Nullable String> digestOfRound,
                      Consumer<List<ReplayableDiagnostic>> replay) {
        if (!hasSources) {
            return unchanged.get();
        }
        int round = roundsWithSources.incrementAndGet();
        if (unchanged.get()) {
            // Another processor generated sources after the first round was skipped. The recorded
            // run never had them, so the skip can no longer be vouched for.
            appearedAfterSkip.set(true);
            return true;
        }
        if (round == 1 && allowed) {
            String taken = digestOfRound.get();
            digest = taken;
            List<ReplayableDiagnostic> recorded = taken != null && inputsUnchangedSince(taken)
                ? recordedDiagnostics() : null;
            unchanged.set(recorded != null);
            if (recorded != null) {
                replay.accept(recorded);
            }
        }
        return unchanged.get();
    }

    /** Whether this compilation's first round matched the last clean run, so nothing was collected. */
    boolean unchanged() {
        return unchanged.get();
    }

    /** Whether a round after the skipped one brought sources the recorded run never had. */
    boolean appearedAfterSkip() {
        return appearedAfterSkip.get();
    }

    /** The first twelve characters of the digest, for the log and the NOTE; empty when there is none. */
    String shortDigest() {
        String taken = digest;
        return taken == null ? "" : taken.substring(0, 12);
    }

    /** How many rounds had sources so far. */
    int roundsWithSources() {
        return roundsWithSources.get();
    }

    /**
     * What the last clean run's validation printed, decoded, or {@code null} when a line of the
     * record cannot be read: a build that cannot repeat its warnings exactly must walk (#856).
     */
    private @Nullable List<ReplayableDiagnostic> recordedDiagnostics() {
        WriteCache c = cache;
        if (c == null) {
            return null;
        }
        List<ReplayableDiagnostic> decoded = new ArrayList<>();
        for (String line : c.getSourceDiagnostics()) {
            ReplayableDiagnostic d = ReplayableDiagnostic.decode(line);
            if (d == null) {
                return null;
            }
            decoded.add(d);
        }
        return decoded;
    }

    /**
     * Whether {@code taken} is what the last clean run of this module recorded, and nothing the
     * digest cannot see has moved since: the same checks the fingerprint short-circuit in
     * {@code generateFiles()} makes, taken here because a skipped walk leaves nothing to regenerate
     * from if one of them fails later.
     */
    private boolean inputsUnchangedSince(String taken) {
        WriteCache c = cache;
        if (c == null) {
            return false;
        }
        c.bindModule(moduleId.get());
        String recorded = c.getSourceDigest();
        // Not a secret, but isEqual says what is meant, byte for byte, with no special case.
        return recorded != null
            && MessageDigest.isEqual(taken.getBytes(StandardCharsets.UTF_8), recorded.getBytes(StandardCharsets.UTF_8))
            && Long.toHexString(ModuleSidecar.computeSidecarStamp(root)).equals(c.getSidecarStamp())
            && !ModuleSidecar.anyStale(root)
            && c.allCachedFilesStable();
    }

    /** Clears this module's recorded digest, so nothing vouches for the next build yet. */
    void forget() {
        WriteCache c = cache;
        if (c != null) {
            c.bindModule(moduleId.get());
            c.setSourceDigest(null);
            c.flush();
        }
    }

    /**
     * Records this compilation's digest after a completed generation, when the next build may be
     * skipped on its strength: the round was digestible, it was the only round with sources, and
     * everything it printed during the walk can be printed again. Validation's warnings and notes
     * are recorded with the digest and replayed (#856). The method-body scanner's are not: they are
     * anchored to a local declaration that has no {@code Element} to name, so a build that raised
     * one still walks next time. Neither is a build with an annotation value that the round's
     * sources do not determine, a constant off the classpath: the digest is of those sources, and
     * would vouch for a value it never read. Otherwise the digest stays cleared, and the next build
     * walks.
     *
     * @param scannerWarnings   warnings the method-body scanner raised this compilation
     * @param valuesFromOutside annotation values this compilation read from outside its round
     */
    void record(int scannerWarnings, int valuesFromOutside) {
        WriteCache c = cache;
        if (c == null) {
            return;
        }
        String taken = digest;
        List<String> diagnostics;
        synchronized (liveDiagnostics) {
            diagnostics = liveDiagnostics.stream().map(ReplayableDiagnostic::encode).toList();
        }
        boolean vouched = taken != null && roundsWithSources.get() == 1
            && liveErrors.get() == 0 && scannerWarnings == 0 && valuesFromOutside == 0
            && diagnostics.size() <= MAX_REPLAYED_DIAGNOSTICS;
        c.bindModule(moduleId.get());
        c.setSourceDigest(vouched ? taken : null, vouched ? diagnostics : List.of());
        c.flush();
    }
}
