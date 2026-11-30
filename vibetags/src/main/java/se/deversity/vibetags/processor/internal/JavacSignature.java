package se.deversity.vibetags.processor.internal;

import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeParameterElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.type.TypeVariable;
import javax.lang.model.type.WildcardType;

import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;

/**
 * A member's signature in javac's {@code toString()} format, derived from the element model so it
 * does not depend on which compiler ran. This is the part of an element's identity after the
 * enclosing type: {@link ElementNaming#elementPath} and {@link ElementNaming#elementDisplayName}
 * prepend the owner. Split out of {@link ElementNaming}; pure functions, safe from any thread.
 */
final class JavacSignature {

    private JavacSignature() {}

    /**
     * A member's signature: the field's name, or the method/constructor's name with its parameter
     * types in parentheses.
     *
     * <p>This is the part that used to be {@code element.toString()} and could not stay that way.
     * Under javac a method renders as {@code validateOrder(java.util.Map<java.lang.String,java.lang.Object>)};
     * under ECJ the same element renders as
     * {@code public boolean validateOrder(Map<java.lang.String,java.lang.Object>) } — modifiers,
     * return type, a trailing space, and an unqualified raw type. The string is the element's
     * identity: {@code .vibetags-locks} records it and the {@code action/locked-files} guard
     * matches a pull request's diff against it, and {@link ElementNaming#granularQName} turns it into a rule
     * filename. An identity that depends on which compiler ran is a lock that does not match.
     *
     * <p>The format reproduced here is javac's, deliberately: javac is what the committed fixtures
     * and every consumer's generated files were produced by, so converging on it moves ECJ output
     * onto javac's and leaves javac's own output byte-identical. {@code ElementNamingFormatParityTest}
     * pins that by compiling a fixture and asserting this method agrees with {@code toString()} on
     * every member, so the day javac changes its rendering the test says so rather than the
     * generated files quietly moving.
     */
    static String of(Element element) {
        if (ElementNaming.isVariableMember(element.getKind())) {
            return ElementNaming.simpleNameOf(element);
        }
        if (!(element instanceof ExecutableElement executable)) {
            return element.toString();
        }
        // javac prints a constructor under its class's simple name, not under "<init>". A
        // constructor always has an enclosing type, but getEnclosingElement() is @Nullable in
        // general, so the absent case falls back to the element's own simple name rather than
        // throwing inside somebody else's build.
        Element owner = element.getEnclosingElement();
        String name = element.getKind() == ElementKind.CONSTRUCTOR && owner != null
            ? ElementNaming.simpleNameOf(owner)
            : ElementNaming.simpleNameOf(element);

        // A generic method carries its type parameters in front of the name — javac renders
        // <T>typeVariable(T,java.util.List<T>), by their names only, bounds omitted.
        StringBuilder signature = new StringBuilder();
        List<? extends TypeParameterElement> typeParameters = executable.getTypeParameters();
        if (!typeParameters.isEmpty()) {
            StringJoiner declared = new StringJoiner(",", "<", ">");
            for (TypeParameterElement parameter : typeParameters) {
                declared.add(ElementNaming.simpleNameOf(parameter));
            }
            signature.append(declared);
        }
        signature.append(name);

        List<? extends VariableElement> parameters = executable.getParameters();
        StringJoiner joined = new StringJoiner(",", "(", ")");
        for (int i = 0; i < parameters.size(); i++) {
            TypeMirror type = parameters.get(i).asType();
            boolean varargs = executable.isVarArgs() && i == parameters.size() - 1;
            joined.add(varargs ? varargsTypeString(type) : typeString(type));
        }
        return signature.append(joined).toString();
    }

    /**
     * Renders a type the way javac's own {@code toString()} does: qualified names for declared
     * types, type arguments kept and comma-separated with no spaces. The last parameter of a
     * varargs method goes through {@link #varargsTypeString} instead.
     *
     * <p><b>With one deliberate exception: type-use annotations are dropped.</b> javac renders an
     * annotated parameter as {@code java.lang.@org.jspecify.annotations.Nullable String}, and
     * reproducing that would put the annotation into the element's identity. That identity is
     * matched against a pull request's diff by {@code action/locked-files} and turned into a rule
     * filename by {@link ElementNaming#granularQName}, where it becomes
     * {@code ...parse-java-lang--org-jspecify-annotations-Nullable-String-}. Adding or removing a
     * {@code @Nullable} would then rename a committed rule file and stop a lock matching, for a
     * change that does not alter the signature at all.
     *
     * <p>So the identity is the signature, not its annotations. This is checked rather than
     * assumed: the third-party corpus (see {@code corpus/README.md}) compiles jspecify-annotated
     * libraries and asserts that annotations are the <em>only</em> thing this renders differently
     * from javac.
     */
    private static String typeString(TypeMirror type) {
        // In this order: an error type is also a DeclaredType, and is read as one.
        return switch (type) {
            case ArrayType array -> typeString(array.getComponentType()) + "[]";
            case WildcardType wildcard -> wildcardString(wildcard);
            case DeclaredType declared -> declaredString(declared);
            case TypeVariable variable -> variableString(variable);
            default -> type.getKind().isPrimitive() || type.getKind() == TypeKind.VOID
                ? type.getKind().name().toLowerCase(Locale.ROOT)
                // Intersections, and anything a future language version adds. toString() is all
                // that is left, with any annotations taken back off so an exotic type cannot
                // smuggle one into the identity either.
                : TypeAnnotationText.strip(type.toString());
        };
    }

    /** {@code ?}, {@code ? extends B} or {@code ? super B}, as javac writes them. */
    private static String wildcardString(WildcardType wildcard) {
        if (wildcard.getExtendsBound() != null) {
            return "? extends " + typeString(wildcard.getExtendsBound());
        }
        if (wildcard.getSuperBound() != null) {
            return "? super " + typeString(wildcard.getSuperBound());
        }
        return "?";
    }

    /**
     * The qualified name, then the type arguments comma-separated with no spaces. A type nested in a
     * parameterised type is written after its enclosing type, arguments and all, as javac writes
     * it: {@code p.Host.Outer<java.lang.String>.Inner<java.lang.Integer>}, and
     * {@code p.Host.Outer<T>.Inner<U>} where the outer arguments are implicit. The qualified name
     * alone dropped them (#1188).
     */
    private static String declaredString(DeclaredType declared) {
        StringBuilder sb = new StringBuilder(
            declared.getEnclosingType() instanceof DeclaredType outer && isParameterised(outer)
                ? declaredString(outer) + "." + ElementNaming.simpleNameOf(declared.asElement())
                : ElementNaming.qualifiedName(declared.asElement()));
        List<? extends TypeMirror> arguments = declared.getTypeArguments();
        if (!arguments.isEmpty()) {
            StringJoiner joined = new StringJoiner(",", "<", ">");
            for (TypeMirror argument : arguments) {
                joined.add(typeString(argument));
            }
            sb.append(joined);
        }
        return sb.toString();
    }

    /** Whether {@code type} or any type enclosing it carries type arguments. */
    private static boolean isParameterised(DeclaredType type) {
        return !type.getTypeArguments().isEmpty()
            || (type.getEnclosingType() instanceof DeclaredType outer && isParameterised(outer));
    }

    /**
     * The name of the type parameter, read through to the declaring element rather than taken from
     * {@code toString()}. A type variable at an annotated use renders as
     * {@code @org.jspecify.annotations.Nullable A}, and that annotation would then be part of the
     * element's identity, the one thing the whole derivation exists to avoid. The declared
     * parameters get the same treatment in {@link #of}; this is the use site.
     */
    private static String variableString(TypeVariable variable) {
        Element declared = variable.asElement();
        String name = declared == null ? "" : ElementNaming.simpleNameOf(declared);
        return name.isEmpty() ? TypeAnnotationText.strip(variable.toString()) : name;
    }

    /**
     * The last parameter of a varargs method: its array type with a trailing {@code ...} in place of
     * {@code []}, as javac renders it. A varargs parameter is always an array; anything else is
     * rendered as {@link #typeString} would.
     */
    private static String varargsTypeString(TypeMirror type) {
        if (type instanceof ArrayType array) {
            return typeString(array.getComponentType()) + "...";
        }
        return typeString(type);
    }
}
