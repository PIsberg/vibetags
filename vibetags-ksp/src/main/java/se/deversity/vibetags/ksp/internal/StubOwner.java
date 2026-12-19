package se.deversity.vibetags.ksp.internal;

import com.google.devtools.ksp.symbol.KSDeclaration;
import org.jspecify.annotations.Nullable;

/**
 * The type whose members are being built, and where the members kapt relocates end up.
 *
 * @param suppressWildcards the value of the nearest enclosing class's {@code @JvmSuppressWildcards}, or
 *                          null without one; false is not the same, it asks for every wildcard
 */
record StubOwner(KTypeElement type, JvmTypes.Scope scope, Kind kind, @Nullable KTypeElement outer,
                 boolean valueClass, @Nullable Boolean suppressWildcards, boolean exposeBoxed) {

    enum Kind { FACADE, CLASS, INTERFACE, OBJECT, COMPANION }

    /** A file facade, whose members all belong to no class and so have nothing in force. */
    static StubOwner facade(KTypeElement type) {
        return new StubOwner(type, JvmTypes.Scope.empty(), Kind.FACADE, null, false, null, false);
    }

    boolean isStaticContext() {
        return kind == Kind.FACADE || kind == Kind.OBJECT;
    }

    /** The outer class of a companion, where its {@code @JvmStatic} members get a static copy. */
    @Nullable KTypeElement companionOuter() {
        return kind == Kind.COMPANION ? outer : null;
    }

    /** How the parameter types of {@code member} are spelled, {@code boxed} for an exposed variant. */
    Spelling spelling(KSDeclaration member, boolean boxed) {
        Boolean own = JvmTypes.suppression(member);
        return new Spelling(own != null ? own : suppressWildcards, boxed);
    }

    /** How the parameter types of a property's accessors are spelled: the property's own annotation is not read. */
    Spelling accessorSpelling(boolean boxed) {
        return new Spelling(suppressWildcards, boxed);
    }

    /**
     * What decides how a declaration's parameter types are spelled: the {@code @JvmSuppressWildcards}
     * in force (its own, or the nearest enclosing class's; null for neither), and whether it is the
     * boxed variant {@code @JvmExposeBoxed} exposes.
     */
    record Spelling(@Nullable Boolean suppressWildcards, boolean boxed) {
    }
}
