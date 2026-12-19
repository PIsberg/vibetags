package se.deversity.vibetags.ksp.internal;

import com.google.devtools.ksp.symbol.KSDeclaration;
import com.google.devtools.ksp.symbol.KSFunctionDeclaration;
import com.google.devtools.ksp.symbol.KSName;
import com.google.devtools.ksp.symbol.KSTypeParameter;
import com.google.devtools.ksp.symbol.KSValueParameter;
import org.jspecify.annotations.Nullable;

import javax.lang.model.element.ElementKind;
import javax.lang.model.element.Modifier;
import javax.lang.model.type.TypeMirror;
import java.lang.annotation.ElementType;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Builds the methods and constructors kapt's stubs declare for Kotlin functions. */
final class FunctionStubs {

    private static final String JVM_NAME = "kotlin.jvm.JvmName";
    private static final String JVM_OVERLOADS = "kotlin.jvm.JvmOverloads";
    private static final String JVM_STATIC = "kotlin.jvm.JvmStatic";

    private final StubContext context;
    private final AnnotationPlacer annotations;
    private final Map<KSFunctionDeclaration, List<KExecutableElement>> methods = new HashMap<>();

    FunctionStubs(StubContext context) {
        this.context = context;
        this.annotations = context.annotations;
    }

    /**
     * The constructor {@code function} declares, or null when it has no stub.
     *
     * @param propertyUses for a primary constructor, the annotations of each property it declares
     */
    @Nullable KExecutableElement constructor(KSFunctionDeclaration function, StubOwner owner,
                                             Map<String, List<AnnotationReader.Use>> propertyUses) {
        List<KSValueParameter> parameters = function.getParameters();
        boolean exposed = owner.exposeBoxed() || annotations.has(function, JvmNames.EXPOSE_BOXED);
        if ((owner.valueClass() || ValueClasses.takesValueClass(parameters, null)) && !exposed) {
            annotations.noteDropped(annotations.read(function), "constructor of " + owner.type().getQualifiedName(),
                "a value class compiles its constructors to a synthetic pair, which has no Java stub;"
                    + " @JvmExposeBoxed gives it one");
            return null;
        }
        KExecutableElement constructor = owner.type().adopt(new KExecutableElement(ElementKind.CONSTRUCTOR,
            "<init>", context.modifiers.of(function), endsInVararg(parameters), false));
        constructor.locate(context.lines.locate(function, false));
        annotations.place(function, constructor, ElementType.CONSTRUCTOR);
        addParameters(constructor, parameters, owner.scope(), owner.spelling(function, exposed));
        for (KVariableElement parameter : constructor.parameters()) {
            String name = parameter.getSimpleName().toString();
            annotations.placeParameter(propertyUses.getOrDefault(name, List.of()), parameter);
        }
        overloads(function, constructor, owner.type(), 0);
        return constructor;
    }

    /** A data class's {@code copy}, whose parameters carry the constructor parameters' annotations. */
    void copyMethod(KExecutableElement primary, StubOwner owner) {
        KExecutableElement copy = owner.type().adopt(new KExecutableElement(ElementKind.METHOD, "copy",
            EnumSet.of(Modifier.PUBLIC, Modifier.FINAL), false, false));
        copy.setReturnType(owner.type().asType());
        copy.locate(primary.location());
        primary.parameters().forEach(parameter -> copyParameter(parameter, copy));
    }

    void function(KSFunctionDeclaration function, StubOwner owner) {
        if (isInlineReified(function)) {
            annotations.noteDropped(function, owner,
                "it is inline with a reified type parameter, which has no Java stub");
            return;
        }
        boolean mangled = !annotations.has(function, JVM_NAME) && ValueClasses.manglesName(function, owner);
        boolean exposed = mangled && (owner.exposeBoxed() || annotations.has(function, JvmNames.EXPOSE_BOXED));
        if (mangled && !exposed) {
            // Mangled for a value class: not a Java identifier, so kapt writes no stub.
            annotations.noteDropped(function, owner,
                "a value class in its signature mangles its JVM name, which has no Java stub;"
                    + " give it a @JvmName or @JvmExposeBoxed, or move the guardrail to the class");
            return;
        }
        String name = exposed ? JvmNames.exposed(function) : context.names.function(function);
        StubOwner.Spelling spelling = owner.spelling(function, exposed);
        Set<Modifier> modifiers = context.modifiers.of(function);
        if (owner.kind() == StubOwner.Kind.FACADE) {
            modifiers.add(Modifier.STATIC);
        }
        boolean isDefault = owner.kind() == StubOwner.Kind.INTERFACE && !function.isAbstract();
        KExecutableElement method = method(function, owner, spelling,
            new Shape(owner.type(), name, modifiers, isDefault, null));
        methods.computeIfAbsent(function, key -> new ArrayList<>()).add(method);
        overloads(function, method, owner.type(), function.getExtensionReceiver() == null ? 0 : 1);

        KTypeElement outer = owner.companionOuter();
        if (outer != null && annotations.has(function, JVM_STATIC)) {
            Set<Modifier> statics = context.modifiers.of(function);
            statics.add(Modifier.STATIC);
            method(function, owner, spelling, new Shape(outer, name, statics, false, null));
        }
        if (isDefault) {
            context.defaultImpls(owner.type()).ifPresent(impls -> method(function, owner, spelling, new Shape(impls,
                name, EnumSet.of(Modifier.PUBLIC, Modifier.STATIC), false, owner.type().asType())));
        }
    }

    /**
     * One of the methods a function becomes: on {@code target}, and with {@code self} as the type of
     * its {@code $this} parameter when it is the static copy on {@code DefaultImpls}.
     */
    private record Shape(KTypeElement target, String name, Set<Modifier> modifiers, boolean isDefault,
                         @Nullable TypeMirror self) {
    }

    private KExecutableElement method(KSFunctionDeclaration function, StubOwner owner, StubOwner.Spelling spelling,
                                      Shape shape) {
        boolean suspend = function.getModifiers().contains(com.google.devtools.ksp.symbol.Modifier.SUSPEND);
        KExecutableElement method = shape.target().adopt(new KExecutableElement(ElementKind.METHOD, shape.name(),
            shape.modifiers(), !suspend && endsInVararg(function.getParameters()), shape.isDefault()));
        method.locate(context.lines.locate(function, false));
        Map<String, KTypeParameterElement> typeParameters =
            StubContext.typeParameters(function.getTypeParameters(), method);
        typeParameters.values().forEach(method::addTypeParameter);
        JvmTypes.Scope scope = new JvmTypes.Scope(typeParameters, owner.scope());
        method.setReturnType(suspend
            ? context.types.declared("java.lang.Object", List.of())
            : context.types.render(function.getReturnType(), JvmTypes.Position.RETURN, scope));

        context.addReceivers(method, shape.self(), function.getExtensionReceiver(),
            function.getSimpleName().asString(), scope, spelling);
        addParameters(method, function.getParameters(), scope, spelling);
        if (suspend) {
            TypeMirror result = context.types.render(function.getReturnType(), JvmTypes.Position.ARGUMENT, scope);
            method.addParameter(new KVariableElement(ElementKind.PARAMETER, "$completion", Set.of(),
                context.types.declared("kotlin.coroutines.Continuation",
                    List.of(new KTypeMirror.Wildcard(null, result)))));
        }
        annotations.place(function, method, ElementType.METHOD);
        return method;
    }

    private static boolean endsInVararg(List<KSValueParameter> parameters) {
        return !parameters.isEmpty() && parameters.get(parameters.size() - 1).isVararg();
    }

    private void addParameters(KExecutableElement method, List<KSValueParameter> parameters, JvmTypes.Scope scope,
                               StubOwner.Spelling spelling) {
        for (int i = 0; i < parameters.size(); i++) {
            KSValueParameter parameter = parameters.get(i);
            KSName declared = parameter.getName();
            TypeMirror type = context.parameterType(parameter.getType(), scope, spelling);
            KVariableElement element = method.addParameter(new KVariableElement(ElementKind.PARAMETER,
                declared == null ? "p" + i : declared.asString(), Set.of(),
                parameter.isVararg() ? new KTypeMirror.Arr(type) : type));
            annotations.placeParameter(annotations.read(parameter), element);
        }
    }

    /**
     * {@code @JvmOverloads}: one more copy of {@code full} for each defaulted parameter, dropping
     * them from the last one backwards, each carrying the same annotations.
     */
    private void overloads(KSFunctionDeclaration function, KExecutableElement full, KTypeElement target,
                           int offset) {
        if (!annotations.has(function, JVM_OVERLOADS)) {
            return;
        }
        List<Integer> defaulted = new ArrayList<>();
        List<KSValueParameter> parameters = function.getParameters();
        for (int i = 0; i < parameters.size(); i++) {
            if (parameters.get(i).getHasDefault()) {
                defaulted.add(offset + i);
            }
        }
        for (int from = defaulted.size() - 1; from >= 0; from--) {
            copyWithout(new HashSet<>(defaulted.subList(from, defaulted.size())), full, target);
        }
    }

    private static void copyWithout(Set<Integer> omit, KExecutableElement full, KTypeElement target) {
        KExecutableElement copy = target.adopt(new KExecutableElement(full.getKind(),
            full.getSimpleName().toString(), full.getModifiers(), false, full.isDefault()));
        copy.setReturnType(full.getReturnType());
        copy.locate(full.location());
        List<KVariableElement> kept = full.parameters();
        for (int i = 0; i < kept.size(); i++) {
            if (!omit.contains(i)) {
                copyParameter(kept.get(i), copy);
            }
        }
        full.annotations().forEach(copy::annotate);
    }

    private static void copyParameter(KVariableElement parameter, KExecutableElement onto) {
        KVariableElement element = onto.addParameter(new KVariableElement(ElementKind.PARAMETER,
            parameter.getSimpleName().toString(), Set.of(), parameter.asType()));
        parameter.annotations().forEach(element::annotate);
    }

    private static boolean isInlineReified(KSFunctionDeclaration function) {
        if (!function.getModifiers().contains(com.google.devtools.ksp.symbol.Modifier.INLINE)) {
            return false;
        }
        for (KSTypeParameter parameter : function.getTypeParameters()) {
            if (parameter.isReified()) {
                return true;
            }
        }
        return false;
    }

    /** Resolves overriding while the round is live; the locked-override check reads it later. */
    void linkOverrides() {
        methods.forEach((function, overriding) -> {
            List<KExecutableElement> overridden = methods.getOrDefault(overridee(function), List.of());
            if (!overridden.isEmpty()) {
                overriding.forEach(method -> method.addOverridden(overridden.get(0)));
            }
        });
    }

    private static @Nullable KSDeclaration overridee(KSFunctionDeclaration function) {
        try {
            return function.findOverridee();
        } catch (RuntimeException unresolved) {
            return null;
        }
    }
}
