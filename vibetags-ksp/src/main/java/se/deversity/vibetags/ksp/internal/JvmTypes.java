package se.deversity.vibetags.ksp.internal;

import com.google.devtools.ksp.symbol.KSAnnotated;
import com.google.devtools.ksp.symbol.KSAnnotation;
import com.google.devtools.ksp.symbol.KSDeclaration;
import com.google.devtools.ksp.symbol.KSName;
import com.google.devtools.ksp.symbol.KSType;
import com.google.devtools.ksp.symbol.KSTypeArgument;
import com.google.devtools.ksp.symbol.KSTypeParameter;
import com.google.devtools.ksp.symbol.KSTypeReference;
import com.google.devtools.ksp.symbol.KSValueArgument;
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
    private static final String OBJECT = "java.lang.Object";
    private static final String JVM_SUPPRESS_WILDCARDS = "kotlin.jvm.JvmSuppressWildcards";
    private static final String JVM_WILDCARD = "kotlin.jvm.JvmWildcard";

    private static final Map<String, TypeKind> PRIMITIVES = Map.of(
        "kotlin.Int", TypeKind.INT, "kotlin.Long", TypeKind.LONG, "kotlin.Short", TypeKind.SHORT,
        "kotlin.Byte", TypeKind.BYTE, "kotlin.Char", TypeKind.CHAR, "kotlin.Boolean", TypeKind.BOOLEAN,
        "kotlin.Float", TypeKind.FLOAT, "kotlin.Double", TypeKind.DOUBLE);

    private static final Map<String, TypeKind> PRIMITIVE_ARRAYS = Map.of(
        "kotlin.IntArray", TypeKind.INT, "kotlin.LongArray", TypeKind.LONG,
        "kotlin.ShortArray", TypeKind.SHORT, "kotlin.ByteArray", TypeKind.BYTE,
        "kotlin.CharArray", TypeKind.CHAR, "kotlin.BooleanArray", TypeKind.BOOLEAN,
        "kotlin.FloatArray", TypeKind.FLOAT, "kotlin.DoubleArray", TypeKind.DOUBLE);

    private static final Map<String, String> JAVA_NAMES = javaNames();

    private final Map<String, KTypeElement> declared;
    private final Map<String, KTypeElement> references = new HashMap<>();

    /**
     * @param declared the types this compilation declares, by qualified name, so a signature that
     *                 names one points at the model's own element
     */
    JvmTypes(Map<String, KTypeElement> declared) {
        this.declared = declared;
    }

    private static Map<String, String> javaNames() {
        Map<String, String> names = new HashMap<>();
        names.put("kotlin.Any", OBJECT);
        names.put("kotlin.String", "java.lang.String");
        names.put("kotlin.CharSequence", "java.lang.CharSequence");
        names.put("kotlin.Number", "java.lang.Number");
        names.put("kotlin.Throwable", "java.lang.Throwable");
        names.put("kotlin.Comparable", "java.lang.Comparable");
        names.put("kotlin.Enum", "java.lang.Enum");
        names.put("kotlin.Annotation", "java.lang.annotation.Annotation");
        names.put("kotlin.Cloneable", "java.lang.Cloneable");
        names.put("kotlin.Nothing", "java.lang.Void");
        names.put("kotlin.Int", "java.lang.Integer");
        names.put("kotlin.Long", "java.lang.Long");
        names.put("kotlin.Short", "java.lang.Short");
        names.put("kotlin.Byte", "java.lang.Byte");
        names.put("kotlin.Char", "java.lang.Character");
        names.put("kotlin.Boolean", "java.lang.Boolean");
        names.put("kotlin.Float", "java.lang.Float");
        names.put("kotlin.Double", "java.lang.Double");
        for (String mutable : List.of("", "Mutable")) {
            names.put("kotlin.collections." + mutable + "Iterable", "java.lang.Iterable");
            names.put("kotlin.collections." + mutable + "Iterator", "java.util.Iterator");
            names.put("kotlin.collections." + mutable + "Collection", "java.util.Collection");
            names.put("kotlin.collections." + mutable + "List", "java.util.List");
            names.put("kotlin.collections." + mutable + "Set", "java.util.Set");
            names.put("kotlin.collections." + mutable + "Map", "java.util.Map");
            names.put("kotlin.collections." + mutable + "ListIterator", "java.util.ListIterator");
        }
        names.put("kotlin.collections.Map.Entry", "java.util.Map.Entry");
        names.put("kotlin.collections.MutableMap.MutableEntry", "java.util.Map.Entry");
        return Map.copyOf(names);
    }

    /** The Java name kapt uses for a Kotlin class: its mapped Java type, or the name unchanged. */
    static String javaName(String kotlinQualifiedName) {
        return JAVA_NAMES.getOrDefault(kotlinQualifiedName, kotlinQualifiedName);
    }

    /** The qualified name of a declaration, or its simple name when it has none. */
    static String qualifiedName(KSDeclaration declaration) {
        KSName name = declaration.getQualifiedName();
        return name != null ? name.asString() : declaration.getSimpleName().asString();
    }

    /** Renders {@code reference} at {@code position}, with {@code scope} resolving type parameters. */
    TypeMirror render(@Nullable KSTypeReference reference, Position position, Scope scope) {
        return render(reference, position, scope, null, false);
    }

    /**
     * As {@link #render(KSTypeReference, Position, Scope)}, inside a declaration where a
     * {@code @JvmSuppressWildcards} with the value {@code suppressed} is in force, if not null. With
     * {@code boxed} a value class at the top of the signature keeps its own type instead of its
     * underlying one, as in the variant {@code @JvmExposeBoxed} exposes ({@code exposed(com.fx.wc.Eid)}).
     */
    TypeMirror render(@Nullable KSTypeReference reference, Position position, Scope scope,
                      @Nullable Boolean suppressed, boolean boxed) {
        if (reference == null) {
            return declared(OBJECT, List.of());
        }
        Boolean own = suppression(reference);
        Mode mode = new Mode(Wildcards.at(position).under(own != null ? own : suppressed), boxed);
        return render(KotlinTypes.expand(reference.resolve(), scope), position, mode);
    }

    /** The {@code Continuation} parameter of a suspend function that returns {@code result}. */
    TypeMirror completion(@Nullable KSTypeReference result, Scope scope, @Nullable Boolean suppressed) {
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

    /**
     * The {@code @JvmSuppressWildcards} written on {@code annotated}: its {@code suppress} value,
     * or {@code null} when there is none, so the enclosing declaration's setting applies.
     */
    static @Nullable Boolean suppression(@Nullable KSAnnotated annotated) {
        if (annotated == null) {
            return null;
        }
        Iterator<KSAnnotation> it = annotated.getAnnotations().iterator();
        while (it.hasNext()) {
            KSAnnotation annotation = it.next();
            if (JVM_SUPPRESS_WILDCARDS.equals(annotationName(annotation))) {
                for (KSValueArgument argument : annotation.getArguments()) {
                    if (argument.getValue() instanceof Boolean value) {
                        return value;
                    }
                }
                return Boolean.TRUE;
            }
        }
        return null;
    }

    private static boolean forcesWildcard(@Nullable KSAnnotated annotated) {
        if (annotated == null) {
            return false;
        }
        Iterator<KSAnnotation> it = annotated.getAnnotations().iterator();
        while (it.hasNext()) {
            if (JVM_WILDCARD.equals(annotationName(it.next()))) {
                return true;
            }
        }
        return false;
    }

    static @Nullable String annotationName(KSAnnotation annotation) {
        KSType type = annotation.getAnnotationType().resolve();
        KSName name = type.isError() ? null : type.getDeclaration().getQualifiedName();
        return name == null ? null : name.asString();
    }

    /** A reference to a declared type by name, pointing at the model's element when there is one. */
    TypeMirror declared(String qualifiedName, List<TypeMirror> arguments) {
        KTypeElement element = declared.get(qualifiedName);
        if (element == null) {
            element = references.computeIfAbsent(qualifiedName, KTypeElement::reference);
        }
        return new KTypeMirror.Declared(element, arguments);
    }

    static boolean isPrimitive(String kotlinQualifiedName) {
        return PRIMITIVES.containsKey(kotlinQualifiedName);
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
            special = arrayOrFunction(type, mode);
        }
        if (special != null) {
            return special;
        }
        List<KSTypeParameter> parameters = type.declaration().getTypeParameters();
        return withArguments(javaName(type.name()), type, mode,
            i -> i < parameters.size() ? parameters.get(i).getVariance() : Variance.INVARIANT);
    }

    /** What only the top of a signature spells differently: void, a primitive, an unwrapped class. */
    private @Nullable TypeMirror atTop(Expanded type, Position position, Mode mode) {
        String name = type.name();
        if ("kotlin.Unit".equals(name) && position == Position.RETURN && !type.nullable()) {
            return KTypeMirror.NoneType.VOID;
        }
        TypeKind primitive = PRIMITIVES.get(name);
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
    private @Nullable TypeMirror arrayOrFunction(Expanded type, Mode mode) {
        String name = type.name();
        TypeKind primitiveArray = PRIMITIVE_ARRAYS.get(name);
        if (primitiveArray != null) {
            return new KTypeMirror.Arr(new KTypeMirror.Primitive(primitiveArray));
        }
        if ("kotlin.Array".equals(name)) {
            return new KTypeMirror.Arr(arrayComponent(type, mode));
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

    private TypeMirror arrayComponent(Expanded array, Mode mode) {
        if (array.arguments().isEmpty()) {
            return declared(OBJECT, List.of());
        }
        // The array's own projection leaves no wildcard: Array<out Any> is Object[], and anything can
        // be in an Array<in Dog>.
        Argument component = Argument.of(array.arguments().get(0), array.scope());
        Expanded type = component.expanded();
        return type == null || component.variance() == Variance.CONTRAVARIANT ? declared(OBJECT, List.of())
            : render(type, Position.ARGUMENT, mode.inside(component.variance()));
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
        Boolean own = suppression(argument.type());
        if (own == null) {
            own = suppression(argument.written());
        }
        boolean forced = own == null && (forcesWildcard(argument.type()) || forcesWildcard(argument.written()));
        Wildcards wildcards = forced ? Wildcards.ALWAYS : mode.wildcards().under(own);
        Mode inside = forced ? mode
            : new Mode(wildcards, mode.boxed()).inside(KotlinTypes.effective(declared, argument.variance()));
        TypeMirror rendered = render(type, Position.ARGUMENT, inside);
        return switch (wildcard(argument.variance(), declared, type, wildcards)) {
            case CONTRAVARIANT -> new KTypeMirror.Wildcard(null, rendered);
            case COVARIANT -> new KTypeMirror.Wildcard(rendered, null);
            default -> rendered;
        };
    }

    /** The wildcard of an argument written with {@code use}; invariant for none. */
    private static Variance wildcard(Variance use, Variance declared, Expanded type, Wildcards wildcards) {
        if (declared == Variance.INVARIANT) {
            return use;
        }
        if (wildcards.omitted()) {
            return Variance.INVARIANT;
        }
        Variance effective = KotlinTypes.effective(declared, use);
        if (wildcards == Wildcards.ALWAYS || effective != declared) {
            return effective;
        }
        boolean useful = declared == Variance.COVARIANT ? KotlinTypes.hasSubtypes(type) : !KotlinTypes.isAny(type);
        return useful ? declared : Variance.INVARIANT;
    }

    /** What a parameter of a type alias or a value class stands for, and the scope that was written in. */
    record Binding(KSTypeArgument argument, Scope scope) {
    }

    /** Type parameters in scope for a declaration: its own, then its enclosing class's. */
    static final class Scope {
        private final Map<String, KTypeParameterElement> parameters;
        private final Map<String, KSTypeArgument> bound;
        private final @Nullable Scope outer;

        Scope(Map<String, KTypeParameterElement> parameters, @Nullable Scope outer) {
            this(parameters, Map.of(), outer);
        }

        private Scope(Map<String, KTypeParameterElement> parameters, Map<String, KSTypeArgument> bound,
                      @Nullable Scope outer) {
            this.parameters = parameters;
            this.bound = bound;
            this.outer = outer;
        }

        /** Inside a type alias or a value class used in {@code outer} with {@code arguments}. */
        static Scope binding(List<KSTypeParameter> parameters, List<KSTypeArgument> arguments, Scope outer) {
            Map<String, KSTypeArgument> bound = new HashMap<>();
            for (int i = 0; i < Math.min(parameters.size(), arguments.size()); i++) {
                bound.put(parameters.get(i).getName().asString(), arguments.get(i));
            }
            return new Scope(Map.of(), bound, outer);
        }

        /** What {@code name} stands for when this is the scope of an alias or a value class, or null. */
        @Nullable Binding binding(String name) {
            KSTypeArgument argument = bound.get(name);
            return argument == null || outer == null ? null : new Binding(argument, outer);
        }

        static Scope empty() {
            return new Scope(Map.of(), null);
        }

        TypeMirror variable(String name) {
            for (Scope scope = this; scope != null; scope = scope.outer) {
                KTypeParameterElement parameter = scope.parameters.get(name);
                if (parameter != null) {
                    return parameter.asType();
                }
            }
            // A parameter this model did not declare (a local generic); render it by name.
            KTypeParameterElement free = new KTypeParameterElement(name, KTypeElement.reference(OBJECT));
            return free.asType();
        }
    }
}
