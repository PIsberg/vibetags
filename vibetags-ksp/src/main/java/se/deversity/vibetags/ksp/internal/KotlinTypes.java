package se.deversity.vibetags.ksp.internal;

import com.google.devtools.ksp.UtilsKt;
import com.google.devtools.ksp.symbol.ClassKind;
import com.google.devtools.ksp.symbol.KSClassDeclaration;
import com.google.devtools.ksp.symbol.KSDeclaration;
import com.google.devtools.ksp.symbol.KSType;
import com.google.devtools.ksp.symbol.KSTypeAlias;
import com.google.devtools.ksp.symbol.KSTypeArgument;
import com.google.devtools.ksp.symbol.KSTypeParameter;
import com.google.devtools.ksp.symbol.KSTypeReference;
import com.google.devtools.ksp.symbol.Modifier;
import com.google.devtools.ksp.symbol.Variance;
import org.jspecify.annotations.Nullable;

import java.util.Iterator;
import java.util.List;

/** What {@link JvmTypes} asks about a Kotlin type before it spells it. */
final class KotlinTypes {

    /** More steps than any chain of aliases or bounds a project declares, against a malformed input. */
    private static final int MAX_STEPS = 32;

    private KotlinTypes() {
    }

    /** A type that is no alias, the scope its arguments are read in, and whether any step was nullable. */
    record Expanded(KSType type, JvmTypes.Scope scope, boolean nullable) {

        KSDeclaration declaration() {
            return type.getDeclaration();
        }

        String name() {
            return JvmTypes.qualifiedName(declaration());
        }

        List<KSTypeArgument> arguments() {
            return type.getArguments();
        }
    }

    /**
     * A type argument as it is used. The parameter of a type alias or of a value class is replaced by
     * what it stands for there, in the scope that was written in.
     */
    record Argument(Variance variance, @Nullable KSTypeReference type, @Nullable KSTypeArgument written,
                    JvmTypes.Scope scope) {

        static Argument of(KSTypeArgument written, JvmTypes.Scope scope) {
            Argument argument = new Argument(written.getVariance(), written.getType(), written, scope);
            JvmTypes.Binding binding = argument.binding();
            while (binding != null) {
                KSTypeArgument actual = binding.argument();
                Variance variance = actual.getVariance() == Variance.STAR ? Variance.STAR
                    : effective(argument.variance(), actual.getVariance());
                argument = new Argument(variance, actual.getType(), actual, binding.scope());
                binding = argument.binding();
            }
            return argument;
        }

        private JvmTypes.@Nullable Binding binding() {
            if (type == null || variance == Variance.STAR) {
                return null;
            }
            return type.resolve().getDeclaration() instanceof KSTypeParameter parameter
                ? scope.binding(parameter.getName().asString()) : null;
        }

        /** The type, or null for a star projection. */
        @Nullable Expanded expanded() {
            return type == null || variance == Variance.STAR ? null : expand(type.resolve(), scope);
        }
    }

    /** {@code original} with every type alias replaced by what it names. */
    static Expanded expand(KSType original, JvmTypes.Scope scope) {
        KSType type = original;
        JvmTypes.Scope readIn = scope;
        boolean nullable = type.isMarkedNullable();
        for (int step = 0; step < MAX_STEPS && type.getDeclaration() instanceof KSTypeAlias alias; step++) {
            readIn = JvmTypes.Scope.binding(alias.getTypeParameters(), type.getArguments(), readIn);
            type = alias.getType().resolve();
            nullable |= type.isMarkedNullable();
        }
        return new Expanded(type, readIn, nullable);
    }

    /** The variance of an argument written with {@code use} for a parameter declared {@code declared}. */
    static Variance effective(Variance declared, Variance use) {
        if (declared == Variance.INVARIANT) {
            return use;
        }
        // Kotlin reads a conflicting projection, In<out T>, as covariant.
        return use == Variance.INVARIANT || use == declared ? declared : Variance.COVARIANT;
    }

    static boolean isAny(Expanded type) {
        return "kotlin.Any".equals(type.name());
    }

    /** Whether {@code argument}, for a parameter declared {@code declared}, makes the whole type raw. */
    static boolean erasesType(Argument argument, Variance declared) {
        Expanded type = argument.expanded();
        return type != null && isNothing(type) && (type.nullable() || declared != Variance.CONTRAVARIANT);
    }

    static boolean isNothing(Expanded type) {
        return "kotlin.Nothing".equals(type.name());
    }

    /**
     * Whether another type can be a subtype of {@code type}, so that {@code ? extends} adds something:
     * its class is not final (an enum is not, its entries may have bodies), or one of its arguments
     * can vary.
     */
    static boolean hasSubtypes(Expanded type) {
        if (!(type.declaration() instanceof KSClassDeclaration cls) || isAny(type) || UtilsKt.isOpen(cls)
                || cls.getClassKind() == ClassKind.INTERFACE || cls.getClassKind() == ClassKind.ENUM_CLASS) {
            return true;
        }
        List<KSTypeParameter> parameters = cls.getTypeParameters();
        List<KSTypeArgument> arguments = type.arguments();
        for (int i = 0; i < Math.min(parameters.size(), arguments.size()); i++) {
            if (canVary(Argument.of(arguments.get(i), type.scope()), parameters.get(i).getVariance())) {
                return true;
            }
        }
        return false;
    }

    private static boolean canVary(Argument argument, Variance declared) {
        Expanded type = argument.expanded();
        if (type == null) {
            return true;
        }
        return switch (effective(declared, argument.variance())) {
            case COVARIANT -> hasSubtypes(type);
            case CONTRAVARIANT -> !isAny(type);
            default -> false;
        };
    }

    /**
     * What a value class compiles to where it stands on its own, or null when {@code type} is none or
     * stays a class: a nullable one whose value is itself nullable or a primitive has to be boxed to
     * tell the two nulls apart.
     */
    static @Nullable Expanded underlying(Expanded type) {
        if (!(type.declaration() instanceof KSClassDeclaration cls) || !isValueClass(cls)) {
            return null;
        }
        var constructor = cls.getPrimaryConstructor();
        if (constructor == null || constructor.getParameters().size() != 1) {
            return null;
        }
        JvmTypes.Scope scope = JvmTypes.Scope.binding(cls.getTypeParameters(), type.arguments(), type.scope());
        Expanded value = erased(expand(constructor.getParameters().get(0).getType().resolve(), scope));
        Expanded deeper = underlying(value);
        if (deeper != null) {
            value = deeper;
        }
        if (type.nullable() && (value.nullable() || JvmTypes.isPrimitive(value.name()))) {
            return null;
        }
        return new Expanded(value.type(), value.scope(), value.nullable() || type.nullable());
    }

    private static boolean isValueClass(KSClassDeclaration cls) {
        return cls.getModifiers().contains(Modifier.VALUE) || cls.getModifiers().contains(Modifier.INLINE);
    }

    /** A value of a value class's own type parameter is held as the parameter's bound. */
    private static Expanded erased(Expanded value) {
        Expanded current = value;
        for (int step = 0; step < MAX_STEPS && current.declaration() instanceof KSTypeParameter parameter; step++) {
            Iterator<KSTypeReference> bounds = parameter.getBounds().iterator();
            if (!bounds.hasNext()) {
                return new Expanded(current.type(), current.scope(), true); // the bound is Any?
            }
            Expanded bound = expand(bounds.next().resolve(), current.scope());
            current = new Expanded(bound.type(), bound.scope(), current.nullable() || bound.nullable());
        }
        return current;
    }
}
