package se.deversity.vibetags.ksp.internal;

import com.google.devtools.ksp.processing.Resolver;
import com.google.devtools.ksp.symbol.KSTypeParameter;
import com.google.devtools.ksp.symbol.KSTypeReference;
import org.jspecify.annotations.Nullable;

import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.NestingKind;
import javax.lang.model.type.TypeMirror;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** What building a class, a function and a property of one round share. */
final class StubContext {

    /** The types this round declares, by qualified name. */
    final Map<String, KTypeElement> declared = new LinkedHashMap<>();
    final JvmTypes types = new JvmTypes(declared);
    final AnnotationPlacer annotations;
    final JvmNames names;
    final JavaModifiers modifiers;
    final SourceLines lines = new SourceLines();
    private final boolean defaultImpls;
    private final Map<KTypeElement, KTypeElement> defaultImplsOf = new HashMap<>();

    StubContext(Resolver resolver, AnnotationReader annotations, boolean defaultImpls) {
        this.annotations = new AnnotationPlacer(annotations);
        this.names = new JvmNames(resolver);
        this.modifiers = new JavaModifiers(resolver);
        this.defaultImpls = defaultImpls;
    }

    /** The {@code DefaultImpls} class of {@code iface}, or empty when the build has none. */
    Optional<KTypeElement> defaultImpls(KTypeElement iface) {
        if (!defaultImpls) {
            return Optional.empty();
        }
        return Optional.of(defaultImplsOf.computeIfAbsent(iface, owner -> {
            String qualified = owner.getQualifiedName() + ".DefaultImpls";
            KTypeElement impls = owner.adopt(new KTypeElement(ElementKind.CLASS, "DefaultImpls", qualified,
                NestingKind.MEMBER, EnumSet.of(Modifier.PUBLIC, Modifier.STATIC, Modifier.FINAL), owner.sourceFile()));
            declared.put(qualified, impls);
            return impls;
        }));
    }

    /** One element per type parameter of {@code generic}, by name and in order. */
    static Map<String, KTypeParameterElement> typeParameters(List<KSTypeParameter> parameters, Element generic) {
        Map<String, KTypeParameterElement> elements = new LinkedHashMap<>();
        for (KSTypeParameter parameter : parameters) {
            String name = parameter.getName().asString();
            elements.put(name, new KTypeParameterElement(name, generic));
        }
        return elements;
    }

    /**
     * Adds the parameters a stub has before the declared ones: {@code $this} for a static copy on
     * {@code DefaultImpls}, whose type is {@code self}, and {@code $this$name} for an extension.
     */
    void addReceivers(KExecutableElement method, @Nullable TypeMirror self, @Nullable KSTypeReference receiver,
                      String name, JvmTypes.Scope scope, StubOwner.Spelling spelling) {
        if (self != null) {
            method.addParameter(new KVariableElement(ElementKind.PARAMETER, "$this", Set.of(), self));
        }
        if (receiver != null) {
            method.addParameter(new KVariableElement(ElementKind.PARAMETER, "$this$" + name, Set.of(),
                parameterType(receiver, scope, spelling)));
        }
    }

    TypeMirror parameterType(KSTypeReference type, JvmTypes.Scope scope, StubOwner.Spelling spelling) {
        return types.render(type, JvmTypes.Position.PARAMETER, scope, spelling.suppressWildcards(), spelling.boxed());
    }
}
