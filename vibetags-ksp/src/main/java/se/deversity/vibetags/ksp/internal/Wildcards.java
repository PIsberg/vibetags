package se.deversity.vibetags.ksp.internal;

import com.google.devtools.ksp.symbol.Variance;
import org.jspecify.annotations.Nullable;

/**
 * Where the Kotlin compiler turns a type parameter's declared variance into a Java wildcard. The
 * constants are the settings of its {@code TypeMappingMode} that a signature can be in.
 */
enum Wildcards {

    /** A parameter: where the wildcard lets a Java caller pass more. */
    PARAMETER,
    /** A result, a field, or inside an invariant argument of a parameter: none. */
    RESULT,
    /** Inside a contravariant argument of a {@link #RESULT}: as in a parameter, at every depth. */
    NEEDED,
    /** Under {@code @JvmSuppressWildcards}. */
    NEVER,
    /** Under {@code @JvmSuppressWildcards(false)} or {@code @JvmWildcard}: even where it adds nothing. */
    ALWAYS;

    static Wildcards at(JvmTypes.Position position) {
        return position == JvmTypes.Position.PARAMETER ? PARAMETER : RESULT;
    }

    /** This setting, unless a {@code @JvmSuppressWildcards} with the value {@code suppress} is in force. */
    Wildcards under(@Nullable Boolean suppress) {
        if (suppress == null) {
            return this;
        }
        return suppress ? NEVER : ALWAYS;
    }

    /** The setting inside an argument whose variance, declared or written, is {@code argument}. */
    Wildcards inside(Variance argument) {
        if (this == PARAMETER && argument == Variance.INVARIANT) {
            return RESULT;
        }
        return this == RESULT && argument == Variance.CONTRAVARIANT ? NEEDED : this;
    }

    /** Whether declared variance is left out altogether. */
    boolean omitted() {
        return this == RESULT || this == NEVER;
    }

    /**
     * The wildcard of an argument of {@code type}, written with {@code use} for a parameter declared
     * {@code declared}; invariant for none.
     */
    Variance of(Variance use, Variance declared, KotlinTypes.Expanded type) {
        if (declared == Variance.INVARIANT) {
            return use;
        }
        if (omitted()) {
            return Variance.INVARIANT;
        }
        Variance effective = KotlinTypes.effective(declared, use);
        if (this == ALWAYS || effective != declared) {
            return effective;
        }
        boolean useful = declared == Variance.COVARIANT ? KotlinTypes.hasSubtypes(type) : !KotlinTypes.isAny(type);
        return useful ? declared : Variance.INVARIANT;
    }
}
