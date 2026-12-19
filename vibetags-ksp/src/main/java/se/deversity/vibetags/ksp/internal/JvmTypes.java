package se.deversity.vibetags.ksp.internal;

import com.google.devtools.ksp.symbol.KSTypeArgument;
import com.google.devtools.ksp.symbol.KSTypeParameter;
import com.google.devtools.ksp.symbol.KSTypeReference;
import com.google.devtools.ksp.symbol.Variance;
import org.jspecify.annotations.Nullable;
import se.deversity.vibetags.ksp.internal.KotlinTypes.Argument;
import se.deversity.vibetags.ksp.internal.KotlinTypes.Expanded;

import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Renders a Kotlin type the way kapt's stub spells it in a JVM signature.
 *
 * <p>Every rule here was read off kapt's own output for the same declaration (the fixture in this
 * module's tests), not off the Kotlin specification, because the stub is what the path is made of:
 * <ul>
 *   <li>A non-null Kotlin primitive is a Java primitive at the top of a parameter, return or field
 *       type, and boxed everywhere else ({@code Int?}, a type argument, an {@code Array<Int>}).</li>
 *   <li>Kotlin's built-in types become their Java counterparts: {@code List} and {@code MutableList}
 *       are both {@code java.util.List}, {@code Any} is {@code Object}, {@code Nothing} is
 *       {@code Void}, {@code Result} at the top of a signature erases to {@code Object}.</li>
 *   <li>Function types become {@code kotlin.jvm.functions.FunctionN}; a suspend function type gains
 *       a {@code Continuation} parameter and returns {@code Object}.</li>
 *   <li>In a parameter, declaration-site variance becomes a wildcard where it lets a Java caller pass
 *       more: {@code in} gives {@code ? super} unless the argument is {@code Any}, and {@code out}
 *       gives {@code ? extends} unless the argument can have no subtype ({@code List<String>} stays
 *       as written, {@code Set<Animal>} becomes {@code Set<? extends Animal>}). Return and field
 *       types get none; {@link Wildcards} has the rest.</li>
 * </ul>
 * {@code kotlinc-signatures.txt} in this module's tests holds the parameter types to what kotlinc
 * itself writes.
 *
 * {@code @JvmSuppressWildcards} (on a class, function, property, type or argument) removes them,
 * and {@code @JvmWildcard} on an argument forces one; see {@link #argument}.
 */
final class JvmTypes {

    /** Where a type sits; it decides primitive-versus-boxed and whether wildcards apply. */
    enum Position {
        /** The type of a method or constructor parameter. */
        PARAMETER,
        /** A method's return type. */
        RETURN,
        /** A field's type. */
        FIELD,
        /** A type argument, or an array's component. Never a primitive. */
        ARGUMENT
    }

    private static final Pattern FUNCTION = Pattern.compile("kotlin\\.Function(\\d+)");
    private static final Pattern SUSPEND_FUNCTION = Pattern.compile("kotlin\\.coroutines\\.SuspendFunction(\\d+)");
    private static final String JVM_FUNCTION = "kotlin.jvm.functions.Function";
    private static final String CONTINUATION = "kotlin.coroutines.Continuation";
    private static final String OBJECT = KotlinNames.OBJECT;

    private final Map<String, KTypeElement> declared;
    private final Map<String, KTypeElement> references = new HashMap<>();

    /**
     * @param declared the types this compilation declares, by qualified name, so a signature that
     *                 names one points at the model's own element
     */
    JvmTypes(Map<String, KTypeElement> declared) {
        this.declared = declared;
    }

    /** Renders {@code reference} at {@code position}, with {@code scope} resolving type parameters. */
    TypeMirror render(@Nullable KSTypeReference reference, Position position, TypeScope scope) {
        return render(reference, position, scope, null, false);
    }

    /**
     * As {@link #render(KSTypeReference, Position, TypeScope)}, inside a declaration where a
     * {@code @JvmSuppressWildcards} with the value {@code suppressed} is in force, if not null. With
     * {@code boxed} a value class at the top of the signature keeps its own type instead of its
     * underlying one, as in the variant {@code @JvmExposeBoxed} exposes ({@code exposed(com.fx.wc.Eid)}).
     */
    TypeMirror render(@Nullable KSTypeReference reference, Position position, TypeScope scope,
                      @Nullable Boolean suppressed, boolean boxed) {
        if (reference == null) {
            return declared(OBJECT, List.of());
        }
        Boolean own = JvmAnnotations.suppression(reference);
        Mode mode = new Mode(Wildcards.at(position).under(own != null ? own : suppressed), boxed);
        return render(KotlinTypes.expand(reference.resolve(), scope), position, mode);
    }

    /** The {@code Continuation} parameter of a suspend function that returns {@code result}. */
    TypeMirror completion(@Nullable KSTypeReference result, TypeScope scope, @Nullable Boolean suppressed) {
        Mode mode = new Mode(Wildcards.PARAMETER.under(suppressed), false);
        Argument argument = new Argument(Variance.INVARIANT, result, null, scope);
        return declared(CONTINUATION, List.of(argument(argument, Variance.CONTRAVARIANT, mode)));
    }

    /** Which wildcards a type gets where it is rendered, and whether a value class stays one there. */
    private record Mode(Wildcards wildcards, boolean boxed) {

        Mode inside(Variance argument) {
            return new Mode(wildcards.inside(argument), boxed);
        }
    }

    /** A reference to a declared type by name, pointing at the model's element when there is one. */
    TypeMirror declared(String qualifiedName, List<TypeMirror> arguments) {
        KTypeElement element = declared.get(qualifiedName);
        if (element == null) {
            element = references.computeIfAbsent(qualifiedName, KTypeElement::reference);
        }
        return new KTypeMirror.Declared(element, arguments);
    }

    private TypeMirror render(Expanded type, Position position, Mode mode) {
        if (type.type().isError()) {
            return declared("error.NonExistentClass", List.of());
        }
        if (type.declaration() instanceof KSTypeParameter parameter) {
            String name = parameter.getName().asString();
            // Still bound here only as the value of a value class whose parameter has no bound.
            return type.scope().binding(name) != null ? declared(OBJECT, List.of()) : type.scope().variable(name);
        }
        TypeMirror special = position == Position.ARGUMENT ? null : atTop(type, position, mode);
        if (special == null) {
            special = arrayOrFunction(type, position, mode);
        }
        if (special != null) {
            return special;
        }
        List<KSTypeParameter> parameters = type.declaration().getTypeParameters();
        return withArguments(KotlinNames.javaName(type.name()), type, mode,
            i -> i < parameters.size() ? parameters.get(i).getVariance() : Variance.INVARIANT);
    }

    /** What only the top of a signature spells differently: void, a primitive, an unwrapped class. */
    private @Nullable TypeMirror atTop(Expanded type, Position position, Mode mode) {
        String name = type.name();
        if ("kotlin.Unit".equals(name) && position == Position.RETURN && !type.nullable()) {
            return KTypeMirror.NoneType.VOID;
        }
        TypeKind primitive = KotlinNames.primitive(name);
        if (primitive != null && !type.nullable()) {
            return new KTypeMirror.Primitive(primitive);
        }
        if ("kotlin.Result".equals(name)) {
            return type.nullable() ? null : declared(OBJECT, List.of());
        }
        Expanded underlying = mode.boxed() ? null : KotlinTypes.underlying(type);
        if (underlying == null) {
            return null;
        }
        // @JvmSuppressWildcards counts only for a type written with arguments, which OfList is not.
        return render(underlying, position,
            type.arguments().isEmpty() ? new Mode(Wildcards.at(position), false) : mode);
    }

    /** The types with a spelling of their own in any position, or null for an ordinary class. */
    private @Nullable TypeMirror arrayOrFunction(Expanded type, Position position, Mode mode) {
        String name = type.name();
        TypeKind primitiveArray = KotlinNames.primitiveArray(name);
        if (primitiveArray != null) {
            return new KTypeMirror.Arr(new KTypeMirror.Primitive(primitiveArray));
        }
        if ("kotlin.Array".equals(name)) {
            return new KTypeMirror.Arr(arrayComponent(type, position, mode));
        }
        Matcher function = FUNCTION.matcher(name);
        if (function.matches()) {
            int result = type.arguments().size() - 1;
            return withArguments(JVM_FUNCTION + function.group(1), type, mode,
                i -> i < result ? Variance.CONTRAVARIANT : Variance.COVARIANT);
        }
        Matcher suspend = SUSPEND_FUNCTION.matcher(name);
        return suspend.matches()
            ? suspendFunction(JVM_FUNCTION + (Integer.parseInt(suspend.group(1)) + 1), type, mode) : null;
    }

    private TypeMirror arrayComponent(Expanded array, Position position, Mode mode) {
        if (array.arguments().isEmpty()) {
            return declared(OBJECT, List.of());
        }
        Expanded erased = position == Position.ARGUMENT ? null
            : Argument.erasedComponent(array.arguments().get(0), array.scope());
        if (erased != null) {
            return render(erased, Position.ARGUMENT, mode.inside(Variance.INVARIANT));
        }
        // The array's own projection leaves no wildcard: Array<out Any> is Object[], and anything can
        // be in an Array<in Dog>.
        Argument component = Argument.of(array.arguments().get(0), array.scope());
        Expanded type = component.expanded();
        return type == null || component.variance() == Variance.CONTRAVARIANT ? declared(OBJECT, List.of())
            // An array of arrays is erased at every depth, anything else only at the top.
            : render(type, "kotlin.Array".equals(type.name()) ? position : Position.ARGUMENT,
                mode.inside(component.variance()));
    }

    /** A suspend function type gains a {@code Continuation<result>} parameter and returns {@code Any?}. */
    private TypeMirror suspendFunction(String javaName, Expanded type, Mode mode) {
        List<TypeMirror> rendered = new ArrayList<>();
        Iterator<KSTypeArgument> arguments = type.arguments().iterator();
        while (arguments.hasNext()) {
            Argument argument = Argument.of(arguments.next(), type.scope());
            if (arguments.hasNext()) {
                rendered.add(argument(argument, Variance.CONTRAVARIANT, mode));
                continue;
            }
            TypeMirror completion = declared(CONTINUATION,
                List.of(argument(argument, Variance.CONTRAVARIANT, mode.inside(Variance.CONTRAVARIANT))));
            TypeMirror object = declared(OBJECT, List.of());
            boolean omitted = mode.wildcards().omitted();
            rendered.add(omitted ? completion : new KTypeMirror.Wildcard(null, completion));
            rendered.add(omitted ? object : new KTypeMirror.Wildcard(object, null));
        }
        return declared(javaName, rendered);
    }

    /** {@code javaName} with the arguments of {@code type}, whose parameters are declared {@code variance}. */
    private TypeMirror withArguments(String javaName, Expanded type, Mode mode, IntFunction<Variance> variance) {
        List<TypeMirror> rendered = new ArrayList<>();
        for (int i = 0; i < type.arguments().size(); i++) {
            Argument argument = Argument.of(type.arguments().get(i), type.scope());
            Variance declared = variance.apply(i);
            if (KotlinTypes.erasesType(argument, declared)) {
                return declared(javaName, List.of()); // Out<Nothing> is written as the raw Out
            }
            rendered.add(argument(argument, declared, mode));
        }
        return declared(javaName, rendered);
    }

    /**
     * One type argument, with the wildcard Kotlin's JVM signature gives it.
     *
     * <p>{@code @JvmSuppressWildcards} on the argument applies to the argument's own wildcard as
     * well as to everything inside it ({@code Map<String, @JvmSuppressWildcards List<Base>>} is
     * {@code Map<String,List<Base>>}); {@code @JvmWildcard} forces the argument's own wildcard, also on
     * a final class and where suppression is in force, and changes nothing inside it.
     */
    private TypeMirror argument(Argument argument, Variance declared, Mode mode) {
        Expanded type = argument.expanded();
        if (type == null || (declared == Variance.CONTRAVARIANT && KotlinTypes.isNothing(type))) {
            return new KTypeMirror.Wildcard(null, null);
        }
        Boolean own = JvmAnnotations.suppression(argument.type());
        if (own == null) {
            own = JvmAnnotations.suppression(argument.written());
        }
        boolean forced = own == null && (JvmAnnotations.forcesWildcard(argument.type()) || JvmAnnotations.forcesWildcard(argument.written()));
        Wildcards wildcards = forced ? Wildcards.ALWAYS : mode.wildcards().under(own);
        Mode inside = forced ? mode
            : new Mode(wildcards, mode.boxed()).inside(KotlinTypes.effective(declared, argument.variance()));
        TypeMirror rendered = render(type, Position.ARGUMENT, inside);
        return switch (wildcards.of(argument.variance(), declared, type)) {
            case CONTRAVARIANT -> new KTypeMirror.Wildcard(null, rendered);
            case COVARIANT -> new KTypeMirror.Wildcard(rendered, null);
            default -> rendered;
        };
    }
}
