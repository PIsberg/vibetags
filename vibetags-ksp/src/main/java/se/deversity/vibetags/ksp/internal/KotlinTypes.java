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
    record Expanded(KSType type, TypeScope scope, boolean nullable) {

        KSDeclaration declaration() {
            return type.getDeclaration();
        }

        String name() {
            return KotlinNames.qualifiedName(declaration());
        }

        List<KSTypeArgument> arguments() {
            return type.getArguments();
        }
    }

    /**
     * A type argument as it is used. The parameter of a type alias or of a value class is replaced by
     * what it stands for there, in the scope that was written in. For a value class that is the type
     * alone: kotlinc drops the projection written on it, so {@code OfIn<out Animal>} is
     * {@code In<? super Animal>}, and takes a star for the parameter's bound (#1355).
     */
    record Argument(Variance variance, @Nullable KSTypeReference type, @Nullable KSTypeArgument written,
                    TypeScope scope) {

        static Argument of(KSTypeArgument written, TypeScope scope) {
            Argument argument = new Argument(written.getVariance(), written.getType(), written, scope);
            Argument ofValue = null;   // the value class's parameter passed last on the way
            TypeScope.Binding binding = argument.binding();
            while (binding != null) {
                KSTypeArgument actual = binding.argument();
                if (binding.unwrapped()) {
                    ofValue = argument;
                }
                if (ofValue != null && actual.getVariance() == Variance.STAR) {
                    return ofValue.bound();
                }
                Variance variance = ofValue != null ? argument.variance()
                    : effective(argument.variance(), actual.getVariance());
                argument = new Argument(variance, actual.getType(), actual, binding.scope());
                binding = argument.binding();
            }
            return argument;
        }

        /**
         * The component of an array a value class holds. The compiler erases it like the value's own
         * type: with {@code OfArr<T>(val n: Array<T>)}, an {@code OfArr<Dog>} is an {@code Object[]},
         * and an array of the bound when {@code T} has one. Null when it is no parameter of a value class.
         */
        static @Nullable Expanded erasedComponent(KSTypeArgument written, TypeScope scope) {
            Argument argument = new Argument(written.getVariance(), written.getType(), written, scope);
            TypeScope.Binding binding = argument.binding();
            while (binding != null && !binding.unwrapped()) {
                KSTypeArgument actual = binding.argument();
                argument = new Argument(actual.getVariance(), actual.getType(), actual, binding.scope());
                binding = argument.binding();
            }
            Expanded type = binding == null ? null : argument.expanded();
            return type == null ? null : erased(type);
        }

        /**
         * The bound of the type parameter this argument names, or the argument as it is when the
         * parameter has none. A parameter the bound itself names stays free, as kotlinc leaves it:
         * {@code OfSelf<*>} is {@code Inv<Comparable<T>>}.
         */
        private Argument bound() {
            if (type != null && type.resolve().getDeclaration() instanceof KSTypeParameter parameter) {
                Iterator<KSTypeReference> bounds = parameter.getBounds().iterator();
                if (bounds.hasNext()) {
                    return new Argument(variance, bounds.next(), null, TypeScope.empty());
                }
            }
            return this;
        }

        private TypeScope.@Nullable Binding binding() {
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
    static Expanded expand(KSType original, TypeScope scope) {
        KSType type = original;
        TypeScope readIn = scope;
        boolean nullable = type.isMarkedNullable();
        for (int step = 0; step < MAX_STEPS && type.getDeclaration() instanceof KSTypeAlias alias; step++) {
            readIn = TypeScope.ofAlias(alias.getTypeParameters(), type.getArguments(), readIn);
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
        return use == Variance.STAR ? Variance.STAR : declared;   // a conflicting In<out T> does not compile
    }

    /** Whether {@code type} is {@code Any}, also as the parameter of a value class with nothing else to stand for. */
    static boolean isAny(Expanded type) {
        return "kotlin.Any".equals(type.name()) || (type.declaration() instanceof KSTypeParameter parameter
            && type.scope().binding(parameter.getName().asString()) != null);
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
        TypeScope scope = TypeScope.ofValue(cls.getTypeParameters(), type.arguments(), type.scope());
        Expanded value = erased(expand(constructor.getParameters().get(0).getType().resolve(), scope));
        Expanded deeper = underlying(value);
        if (deeper != null) {
            value = deeper;
        }
        if (type.nullable() && (value.nullable() || KotlinNames.primitive(value.name()) != null)) {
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
