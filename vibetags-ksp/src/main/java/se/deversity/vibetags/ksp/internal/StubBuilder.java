package se.deversity.vibetags.ksp.internal;

import com.google.devtools.ksp.UtilsKt;
import com.google.devtools.ksp.processing.Resolver;
import com.google.devtools.ksp.symbol.ClassKind;
import com.google.devtools.ksp.symbol.KSClassDeclaration;
import com.google.devtools.ksp.symbol.KSDeclaration;
import com.google.devtools.ksp.symbol.KSFile;
import com.google.devtools.ksp.symbol.KSFunctionDeclaration;
import com.google.devtools.ksp.symbol.KSName;
import com.google.devtools.ksp.symbol.KSPropertyDeclaration;
import com.google.devtools.ksp.symbol.KSValueParameter;
import org.jspecify.annotations.Nullable;

import javax.lang.model.element.ElementKind;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.NestingKind;
import java.lang.annotation.ElementType;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Builds the stub model: what kapt's generated Java stubs would declare for a set of Kotlin files,
 * with each annotation on the stub element kapt would have put it on.
 *
 * <p>Each rule below is one observed kapt behaviour, pinned by {@code StubParityTest} against paths
 * recorded from a real kapt build of the same fixture:
 * <ul>
 *   <li>Top-level functions and properties live on a file facade ({@code FileKt}, or the name
 *       {@code @file:JvmName} gives it).</li>
 *   <li>A companion object's fields live on the outer class; a {@code @JvmStatic} companion member
 *       exists twice, on the companion and statically on the outer class.</li>
 *   <li>{@code @JvmOverloads} produces one copy per omitted trailing default, each annotated.</li>
 *   <li>An interface member with a body has a static copy on {@code DefaultImpls}, taking the
 *       interface as its first parameter, unless {@code -jvm-default} disables compatibility.</li>
 *   <li>A property annotation with no use-site target lands on the backing field when the
 *       annotation may target a field; on a constructor {@code val} it also lands on the
 *       constructor parameter when it may target one, and on a data class's {@code copy()}
 *       parameter (Kotlin 2.2's {@code param-property} default).</li>
 *   <li>{@code @get:}, {@code @set:} and {@code @setparam:} land on the accessor, and on the
 *       setter's parameter, which kapt names {@code p0}.</li>
 *   <li>An {@code inline} function with a {@code reified} type parameter, and a function whose JVM
 *       name is mangled (a value-class parameter), have no stub at all.</li>
 *   <li>{@code @JvmExposeBoxed} (on the function, constructor or property, or on its class) gives a
 *       mangled declaration a stub after all: under its {@code jvmName} or its own name, with the
 *       value class boxed in the signature.</li>
 *   <li>{@code @JvmSuppressWildcards} on a class, function or property applies to every parameter
 *       type beneath it, the nearest one winning ({@link JvmTypes} handles type and argument uses).</li>
 * </ul>
 * This class walks the files and classes; {@link FunctionStubs}, {@link PropertyStubs} and
 * {@link SupertypeStubs} build what it finds in them.
 */
final class StubBuilder {

    private final StubContext context;
    private final FunctionStubs functions;
    private final PropertyStubs properties;
    private final SupertypeStubs supertypes;
    private final Map<String, KPackageElement> packages = new HashMap<>();
    private final List<KTypeElement> roots = new ArrayList<>();

    /**
     * @param defaultImpls whether interfaces get a {@code DefaultImpls} class, which every
     *                     {@code -jvm-default} mode except {@code no-compatibility} (and its old
     *                     name {@code all}) produces
     */
    StubBuilder(Resolver resolver, AnnotationReader annotations, boolean defaultImpls) {
        this(resolver, annotations, defaultImpls, true);
    }

    /**
     * @param paramProperty whether a constructor {@code val}'s annotation with no use-site target
     *                      lands on the field as well as the parameter: Kotlin 2.2's
     *                      {@code param-property} default. {@code false} is {@code first-only}, the
     *                      default before 2.2 and what {@code -Xannotation-default-target=first-only}
     *                      restores: the parameter alone when the annotation may target one.
     */
    StubBuilder(Resolver resolver, AnnotationReader annotations, boolean defaultImpls, boolean paramProperty) {
        this.context = new StubContext(resolver, annotations, defaultImpls);
        this.functions = new FunctionStubs(context);
        this.properties = new PropertyStubs(context, paramProperty);
        this.supertypes = new SupertypeStubs(context.types);
    }

    /** Builds the model for {@code files}, in the order given. */
    StubModel build(Iterable<KSFile> files) {
        for (KSFile file : files) {
            buildFile(file);
        }
        functions.linkOverrides();
        return new StubModel(roots, context.declared, context.annotations.dropped());
    }

    private void buildFile(KSFile file) {
        KPackageElement pkg = packages.computeIfAbsent(file.getPackageName().asString(), KPackageElement::new);
        Path source = Paths.get(file.getFilePath());
        StubOwner facade = null;
        for (KSDeclaration declaration : KspGuardrailProcessor.list(file.getDeclarations().iterator())) {
            if (declaration instanceof KSClassDeclaration cls) {
                roots.add(buildClass(cls, pkg, source, JvmTypes.Scope.empty(), null));
            } else if (declaration instanceof KSFunctionDeclaration || declaration instanceof KSPropertyDeclaration) {
                if (facade == null) {
                    facade = StubOwner.facade(facade(declaration, pkg, file, source));
                }
                if (declaration instanceof KSFunctionDeclaration function) {
                    functions.function(function, facade);
                } else {
                    properties.property((KSPropertyDeclaration) declaration, facade, false);
                }
            }
        }
        if (facade != null) {
            roots.add(facade.type());
        }
    }

    private KTypeElement facade(KSDeclaration first, KPackageElement pkg, KSFile file, Path source) {
        String qualified = context.names.facade(first, file, pkg);
        String simple = qualified.substring(qualified.lastIndexOf('.') + 1);
        KTypeElement facade = pkg.adopt(new KTypeElement(ElementKind.CLASS, simple, qualified,
            NestingKind.TOP_LEVEL, EnumSet.of(Modifier.PUBLIC, Modifier.FINAL), source));
        context.declared.put(qualified, facade);
        return facade;
    }

    private KTypeElement buildClass(KSClassDeclaration cls, KElement parent, Path source, JvmTypes.Scope outerScope,
                                    @Nullable Boolean outerSuppressWildcards) {
        KTypeElement type = declare(cls, parent, source);
        // TYPE covers annotation types too, which is how Java reads it.
        context.annotations.place(cls, type, ElementType.TYPE);
        Map<String, KTypeParameterElement> parameters = StubContext.typeParameters(cls.getTypeParameters(), type);
        parameters.values().forEach(type::addTypeParameter);
        JvmTypes.Scope scope = new JvmTypes.Scope(parameters, outerScope);
        supertypes.record(cls, type, scope);

        Boolean suppressed = JvmTypes.suppression(cls);
        buildMembers(cls, source, new StubOwner(type, scope, ownerKind(cls),
            parent instanceof KTypeElement outer ? outer : null, ValueClasses.isValueClass(cls),
            suppressed != null ? suppressed : outerSuppressWildcards,
            context.annotations.has(cls, JvmNames.EXPOSE_BOXED)));
        return type;
    }

    private KTypeElement declare(KSClassDeclaration cls, KElement parent, Path source) {
        ElementKind kind = switch (cls.getClassKind()) {
            case INTERFACE -> ElementKind.INTERFACE;
            case ENUM_CLASS -> ElementKind.ENUM;
            case ANNOTATION_CLASS -> ElementKind.ANNOTATION_TYPE;
            default -> ElementKind.CLASS;
        };
        String simple = cls.getSimpleName().asString();
        String qualified;
        NestingKind nesting;
        if (parent instanceof KTypeElement outerType) {
            qualified = outerType.getQualifiedName() + "." + simple;
            nesting = NestingKind.MEMBER;
        } else {
            KPackageElement pkg = (KPackageElement) parent;
            qualified = pkg.isUnnamed() ? simple : pkg.getQualifiedName() + "." + simple;
            nesting = NestingKind.TOP_LEVEL;
        }
        KTypeElement type = parent.adopt(
            new KTypeElement(kind, simple, qualified, nesting, context.modifiers.of(cls), source));
        context.declared.put(qualified, type);
        type.locate(context.lines.locate(cls, false));
        return type;
    }

    private static StubOwner.Kind ownerKind(KSClassDeclaration cls) {
        if (cls.isCompanionObject()) {
            return StubOwner.Kind.COMPANION;
        }
        return switch (cls.getClassKind()) {
            case OBJECT -> StubOwner.Kind.OBJECT;
            case INTERFACE -> StubOwner.Kind.INTERFACE;
            default -> StubOwner.Kind.CLASS;
        };
    }

    private void buildMembers(KSClassDeclaration cls, Path source, StubOwner owner) {
        KSFunctionDeclaration primary = cls.getPrimaryConstructor();
        List<KSDeclaration> members = KspGuardrailProcessor.list(cls.getDeclarations().iterator());
        Set<String> constructorProperties = constructorProperties(primary);

        KExecutableElement primaryElement = null;
        ElementKind kind = owner.type().getKind();
        if (primary != null && kind != ElementKind.INTERFACE && kind != ElementKind.ANNOTATION_TYPE) {
            primaryElement = functions.constructor(primary, owner, propertyUses(members, constructorProperties));
        }
        for (KSDeclaration member : members) {
            if (member instanceof KSClassDeclaration nested) {
                buildNested(nested, source, owner);
            } else if (member instanceof KSFunctionDeclaration function) {
                buildFunction(function, primary, owner);
            } else if (member instanceof KSPropertyDeclaration property) {
                properties.property(property, owner, constructorProperties.contains(property.getSimpleName().asString()));
            }
        }
        if (primaryElement != null && cls.getModifiers().contains(com.google.devtools.ksp.symbol.Modifier.DATA)) {
            functions.copyMethod(primaryElement, owner);
        }
    }

    private void buildNested(KSClassDeclaration nested, Path source, StubOwner owner) {
        if (nested.getClassKind() == ClassKind.ENUM_ENTRY) {
            enumConstant(nested, owner.type());
        } else {
            buildClass(nested, owner.type(), source, owner.scope(), owner.suppressWildcards());
        }
    }

    private void buildFunction(KSFunctionDeclaration function, @Nullable KSFunctionDeclaration primary,
                               StubOwner owner) {
        if (UtilsKt.isConstructor(function)) {
            if (!function.equals(primary)) {
                functions.constructor(function, owner, Map.of());
            }
        } else {
            functions.function(function, owner);
        }
    }

    /** The annotations of each property the primary constructor declares, by name. */
    private Map<String, List<AnnotationReader.Use>> propertyUses(List<KSDeclaration> members,
                                                                 Set<String> constructorProperties) {
        Map<String, List<AnnotationReader.Use>> uses = new HashMap<>();
        for (KSDeclaration member : members) {
            String name = member.getSimpleName().asString();
            if (member instanceof KSPropertyDeclaration && constructorProperties.contains(name)) {
                uses.put(name, context.annotations.read(member));
            }
        }
        return uses;
    }

    private static Set<String> constructorProperties(@Nullable KSFunctionDeclaration primary) {
        Set<String> names = new HashSet<>();
        if (primary != null) {
            for (KSValueParameter parameter : primary.getParameters()) {
                KSName name = parameter.getName();
                if ((parameter.isVal() || parameter.isVar()) && name != null) {
                    names.add(name.asString());
                }
            }
        }
        return names;
    }

    private void enumConstant(KSClassDeclaration entry, KTypeElement enumType) {
        KVariableElement constant = enumType.adopt(new KVariableElement(ElementKind.ENUM_CONSTANT,
            entry.getSimpleName().asString(), EnumSet.of(Modifier.PUBLIC, Modifier.STATIC, Modifier.FINAL),
            enumType.asType()));
        constant.locate(context.lines.locate(entry, true));
        context.annotations.place(entry, constant, ElementType.FIELD);
    }
}
