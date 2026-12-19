package se.deversity.vibetags.ksp.internal;

import com.google.devtools.ksp.UtilsKt;
import com.google.devtools.ksp.symbol.AnnotationUseSiteTarget;
import com.google.devtools.ksp.symbol.KSName;
import com.google.devtools.ksp.symbol.KSPropertyAccessor;
import com.google.devtools.ksp.symbol.KSPropertyDeclaration;
import com.google.devtools.ksp.symbol.KSPropertyGetter;
import com.google.devtools.ksp.symbol.KSPropertySetter;
import com.google.devtools.ksp.symbol.Origin;
import org.jspecify.annotations.Nullable;
import se.deversity.vibetags.processor.model.SourceLocation;

import javax.lang.model.element.ElementKind;
import javax.lang.model.element.Modifier;
import javax.lang.model.type.TypeMirror;
import java.lang.annotation.ElementType;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Builds the field and the accessors kapt's stubs declare for a Kotlin property. */
final class PropertyStubs {

    private static final String JVM_FIELD = "kotlin.jvm.JvmField";
    private static final String JVM_STATIC = "kotlin.jvm.JvmStatic";
    private static final String MANGLED =
        "a value class in its signature mangles its JVM name, which has no Java stub";
    private static final String NO_ACCESSOR =
        "the compiler writes no such accessor, the property is read and written directly; move the guardrail to the"
            + " property";

    private final StubContext context;
    private final AnnotationPlacer annotations;
    private final boolean paramProperty;

    /** @param paramProperty see {@link StubBuilder#StubBuilder} */
    PropertyStubs(StubContext context, boolean paramProperty) {
        this.context = context;
        this.annotations = context.annotations;
        this.paramProperty = paramProperty;
    }

    /** Where a property is, and its annotations by the stub element they land on. */
    private record Uses(@Nullable SourceLocation where, List<AnnotationReader.Use> field, List<AnnotationReader.Use> getter,
                        List<AnnotationReader.Use> setter, List<AnnotationReader.Use> setterParameter) {
    }

    void property(KSPropertyDeclaration property, StubOwner owner, boolean constructorProperty) {
        Uses uses = uses(property, constructorProperty);
        boolean isConst = has(property, com.google.devtools.ksp.symbol.Modifier.CONST);
        boolean isPublicField = isConst || annotations.has(property, JVM_FIELD);
        if ((property.getHasBackingField() || property.isDelegated()) && owner.kind() != StubOwner.Kind.INTERFACE) {
            KVariableElement field = field(property, owner, isConst, isPublicField);
            field.locate(uses.where());
            uses.field().forEach(use -> field.annotate(use.data()));
        }
        if (isPublicField) {
            noteDropped(uses.getter(), "getter", property, owner, NO_ACCESSOR);
            noteSetterDropped(uses, property, owner, NO_ACCESSOR);
            return;
        }
        boolean exposed = owner.exposeBoxed() || annotations.has(property, JvmNames.EXPOSE_BOXED);
        StubOwner.Spelling spelling = owner.accessorSpelling(exposed);
        getter(property, owner, spelling, uses);
        setter(property, owner, spelling, uses);
    }

    private static boolean has(KSPropertyDeclaration property, com.google.devtools.ksp.symbol.Modifier modifier) {
        return property.getModifiers().contains(modifier);
    }

    private Uses uses(KSPropertyDeclaration property, boolean constructorProperty) {
        Uses uses = new Uses(context.lines.locate(property, constructorProperty), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>());
        for (AnnotationReader.Use use : annotations.read(property)) {
            AnnotationUseSiteTarget target = use.target();
            if (target == null) {
                if (landsOnField(use, constructorProperty)) {
                    uses.field().add(use);
                }
                continue;
            }
            switch (target) {
                case FIELD, DELEGATE -> uses.field().add(use); // a delegated property's field is its delegate
                case GET -> uses.getter().add(use);
                case SET -> uses.setter().add(use);
                case SETPARAM -> uses.setterParameter().add(use);
                default -> { } // PROPERTY is Kotlin-only; PARAM is placed by the constructor
            }
        }
        KSPropertyGetter getter = property.getGetter();
        if (getter != null) {
            uses.getter().addAll(annotations.read(getter));
        }
        KSPropertySetter setter = property.getSetter();
        if (setter != null) {
            uses.setter().addAll(annotations.read(setter));
            uses.setterParameter().addAll(annotations.read(setter.getParameter()));
        }
        return uses;
    }

    private boolean landsOnField(AnnotationReader.Use use, boolean constructorProperty) {
        // first-only: the constructor parameter already took it (the constructor places it).
        boolean parameterTookIt = constructorProperty && !paramProperty
            && annotations.allows(use, ElementType.PARAMETER);
        return !parameterTookIt && annotations.allows(use, ElementType.FIELD);
    }

    private KVariableElement field(KSPropertyDeclaration property, StubOwner owner, boolean isConst,
                                   boolean isPublicField) {
        KTypeElement outer = owner.companionOuter();
        // A companion's fields live on its class; on an interface only the public ones may.
        boolean hoisted = outer != null && (outer.getKind() != ElementKind.INTERFACE || isPublicField);
        Set<Modifier> modifiers = EnumSet.of(isPublicField ? Modifier.PUBLIC : Modifier.PRIVATE);
        if (hoisted || owner.isStaticContext() || isConst) {
            modifiers.add(Modifier.STATIC);
        }
        if (!property.isMutable()) {
            modifiers.add(Modifier.FINAL);
        }
        String name = property.getSimpleName().asString();
        return (hoisted && outer != null ? outer : owner.type()).adopt(new KVariableElement(ElementKind.FIELD,
            property.isDelegated() ? name + "$delegate" : name, modifiers,
            context.types.render(property.getType(), JvmTypes.Position.FIELD, owner.scope())));
    }

    private void getter(KSPropertyDeclaration property, StubOwner owner, StubOwner.Spelling spelling, Uses uses) {
        KSPropertyGetter getter = property.getGetter();
        if (getter == null) {
            return;
        }
        if (!hasMethod(property, getter, isWritten(getter.getOrigin()))) {
            noteDropped(uses.getter(), "getter", property, owner, NO_ACCESSOR);
            return;
        }
        // Only a member's name is mangled for what it returns, a top-level getter's is not.
        if (mangled(property, owner, spelling,
                owner.kind() != StubOwner.Kind.FACADE && ValueClasses.manglesAsResult(property.getType()))) {
            noteDropped(uses.getter(), "getter", property, owner, MANGLED);
            return;
        }
        String name = context.names.accessor(getter, "get", property.getSimpleName().asString());
        accessor(new Accessor(property, uses.where(), name, isPrivate(property, getter), null, spelling,
            uses.getter()), owner);
    }

    private void setter(KSPropertyDeclaration property, StubOwner owner, StubOwner.Spelling spelling, Uses uses) {
        KSPropertySetter setter = property.getSetter();
        if (!property.isMutable() || setter == null) {
            return;
        }
        // A bare "private set" is written but has no body; only one with a body writes its parameter.
        if (!hasMethod(property, setter, isWritten(setter.getParameter().getOrigin()))) {
            noteSetterDropped(uses, property, owner, NO_ACCESSOR);
            return;
        }
        if (mangled(property, owner, spelling, ValueClasses.isValueClass(property.getType()))) {
            noteSetterDropped(uses, property, owner, MANGLED);
            return;
        }
        String name = context.names.accessor(setter, "set", property.getSimpleName().asString());
        KSName written = isWritten(setter.getParameter().getOrigin()) ? setter.getParameter().getName() : null;
        Value value = new Value(written == null ? "p0" : written.asString(),
            context.parameterType(property.getType(), owner.scope(), spelling), uses.setterParameter());
        accessor(new Accessor(property, uses.where(), name, isPrivate(property, setter), value, spelling,
            uses.setter()), owner);
    }

    /**
     * Whether the compiler writes a method for {@code accessor}: a private one only when the source has
     * its body, which {@code written} tells, or when a delegate is behind it (#1337).
     */
    private static boolean hasMethod(KSPropertyDeclaration property, KSPropertyAccessor accessor, boolean written) {
        return !isPrivate(property, accessor) || property.isDelegated() || written;
    }

    /** KSP gives what the source does not contain, a default accessor or its parameter, a synthetic origin. */
    private static boolean isWritten(Origin origin) {
        return origin != Origin.SYNTHETIC;
    }

    private static boolean isPrivate(KSPropertyDeclaration property, KSPropertyAccessor accessor) {
        return has(property, com.google.devtools.ksp.symbol.Modifier.PRIVATE)
            || accessor.getModifiers().contains(com.google.devtools.ksp.symbol.Modifier.PRIVATE);
    }

    private static boolean mangled(KSPropertyDeclaration property, StubOwner owner, StubOwner.Spelling spelling,
                                   boolean byItsType) {
        return !spelling.boxed() && (owner.valueClass() || byItsType
            || ValueClasses.isValueClass(property.getExtensionReceiver()));
    }

    private void noteSetterDropped(Uses uses, KSPropertyDeclaration property, StubOwner owner, String reason) {
        noteDropped(uses.setter(), "setter", property, owner, reason);
        noteDropped(uses.setterParameter(), "setter parameter", property, owner, reason);
    }

    private void noteDropped(List<AnnotationReader.Use> uses, String what, KSPropertyDeclaration property,
                             StubOwner owner, String reason) {
        annotations.noteDropped(uses, "the " + what + " of property " + property.getSimpleName().asString() + " in "
            + owner.type().getQualifiedName(), reason);
    }

    /** What a setter takes: named as in the source, or {@code p0} when the source does not write the setter. */
    private record Value(String name, TypeMirror type, List<AnnotationReader.Use> uses) {
    }

    /** A getter (when {@code value} is null) or a setter taking {@code value}. */
    private record Accessor(KSPropertyDeclaration property, @Nullable SourceLocation where, String name,
                            boolean isPrivate, @Nullable Value value, StubOwner.Spelling spelling,
                            List<AnnotationReader.Use> uses) {
    }

    /** Adds the accessor to the property's owner, plus its {@code @JvmStatic} and {@code DefaultImpls} copies. */
    private void accessor(Accessor accessor, StubOwner owner) {
        boolean isAbstract = UtilsKt.isAbstract(accessor.property());
        Modifier visibility = accessor.isPrivate() ? Modifier.PRIVATE : Modifier.PUBLIC;
        Set<Modifier> modifiers = EnumSet.of(visibility);
        if (owner.kind() == StubOwner.Kind.FACADE) {
            modifiers.add(Modifier.STATIC);
        }
        if (isAbstract) {
            modifiers.add(Modifier.ABSTRACT);
        }
        boolean isDefault = owner.kind() == StubOwner.Kind.INTERFACE && !isAbstract && !accessor.isPrivate();
        accessorOn(owner.type(), accessor, modifiers, isDefault, null, owner.scope());
        Set<Modifier> statics = EnumSet.of(visibility, Modifier.STATIC);
        KTypeElement outer = owner.companionOuter();
        if (outer != null && annotations.has(accessor.property(), JVM_STATIC)) {
            accessorOn(outer, accessor, statics, false, null, owner.scope());
        }
        if (isDefault) {
            context.defaultImpls(owner.type()).ifPresent(impls ->
                accessorOn(impls, accessor, statics, false, owner.type().asType(), owner.scope()));
        }
    }

    private void accessorOn(KTypeElement target, Accessor accessor, Set<Modifier> modifiers, boolean isDefault,
                            @Nullable TypeMirror self, JvmTypes.Scope scope) {
        KSPropertyDeclaration property = accessor.property();
        KExecutableElement method = target.adopt(new KExecutableElement(ElementKind.METHOD, accessor.name(),
            modifiers, false, isDefault));
        method.locate(accessor.where());
        Value value = accessor.value();
        method.setReturnType(value == null
            ? context.types.render(property.getType(), JvmTypes.Position.RETURN, scope)
            : KTypeMirror.NoneType.VOID);
        context.addReceivers(method, self, property.getExtensionReceiver(), property.getSimpleName().asString(),
            scope, accessor.spelling());
        if (value != null) {
            KVariableElement parameter = method.addParameter(
                new KVariableElement(ElementKind.PARAMETER, value.name(), Set.of(), value.type()));
            value.uses().forEach(use -> parameter.annotate(use.data()));
        }
        accessor.uses().forEach(use -> method.annotate(use.data()));
    }
}
