package se.deversity.vibetags.processor.internal;

import org.jspecify.annotations.Nullable;

import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.Name;
import javax.lang.model.element.QualifiedNameable;
import javax.lang.model.element.TypeElement;

/**
 * Helpers for deriving display strings from {@link Element} instances.
 * Pure functions — no mutable state, safe to call from any thread.
 *
 * <p>A member's signature, the part of its identity after the enclosing type, is rendered by
 * {@link JavacSignature}, a type only {@code toString()} can render has its annotations taken
 * off by {@link TypeAnnotationText}, and a top-level type's source file is named by
 * {@link SourceFileName}.
 */
public final class ElementNaming {

    private ElementNaming() {}

    /**
     * Walks up the element hierarchy to find the nearest {@link TypeElement} (class/interface)
     * or package element. Used to consolidate granular rules at file or package level.
     */
    public static Element owningElement(Element e) {
        Element current = e;
        while (current != null) {
            ElementKind kind = current.getKind();
            if (current instanceof TypeElement || (kind != null && kind == ElementKind.PACKAGE)) {
                return current;
            }
            current = current.getEnclosingElement();
        }
        return e;
    }

    /**
     * For a nested type, the simple name of the outermost type enclosing it, which names the source
     * file that declares it; {@code ""} for a top-level type and for anything that is not a type.
     * A local class counts as nested in the type whose method declares it.
     */
    public static String fileStem(Element e) {
        if (!(e instanceof TypeElement)) {
            return "";
        }
        Element outermost = e;
        for (Element at = e.getEnclosingElement(); at != null && at.getKind() != ElementKind.PACKAGE
                && at.getKind() != ElementKind.MODULE; at = at.getEnclosingElement()) {
            if (at instanceof TypeElement) {
                outermost = at;
            }
        }
        return outermost.equals(e) ? "" : outermost.getSimpleName().toString();
    }

    /** The outermost type enclosing {@code e}, {@code e} itself for a top-level type, or {@code null} for a package. */
    public static @Nullable TypeElement outermostType(Element e) {
        TypeElement outermost = null;
        for (Element at = e; at != null && at.getKind() != ElementKind.PACKAGE
                && at.getKind() != ElementKind.MODULE; at = at.getEnclosingElement()) {
            if (at instanceof TypeElement type) {
                outermost = type;
            }
        }
        return outermost;
    }

    /**
     * Derives the granular rule filename stem (minus extension) for an element: its FQN with every
     * character outside {@code [A-Za-z0-9-]} replaced by {@code -} (dots included). This is the
     * single source of truth shared by {@link GranularRulesWriter} (which names the scoped files)
     * and the aggregate scoped-rules index (which must point at exactly those filenames) — keeping
     * both in lock-step so a pointer can never drift from the file it references.
     */
    public static String granularQName(Element element) {
        return granularQName(qualifiedName(element));
    }

    /**
     * As {@link #granularQName(Element)}, for a qualified name read from somewhere other than the
     * element model, such as a source file's package declaration and file name.
     */
    public static String granularQName(String qualifiedName) {
        return qualifiedName.replace('.', '-').replaceAll("[^a-zA-Z0-9-]", "-");
    }

    /**
     * The fully-qualified name of a type or package, without going through
     * {@link Object#toString()}.
     *
     * <p>{@code Element.toString()} is specified as "a string representation of this element" and
     * the format is left to the implementation. javac and ECJ agree for types and packages, but
     * relying on that agreement is relying on a coincidence, so the qualified name is read from
     * the API that promises it. Falls back to {@code toString()} for the element kinds that are
     * not {@link QualifiedNameable} — the same behaviour as before for those.
     */
    static String qualifiedName(Element element) {
        if (element instanceof QualifiedNameable nameable) {
            Name qualified = nameable.getQualifiedName();
            if (qualified != null) {
                return qualified.toString();
            }
        }
        return element.toString();
    }

    /**
     * Returns a fully-qualified path for an element. For a member (see {@link #isMember}) the enclosing
     * type's FQN is prepended; for PARAMETER the enclosing executable's path is prepended with a
     * {@code #} separator (e.g. {@code com.example.Foo.export(java.lang.String)#filePath});
     * otherwise the element's own toString is used.
     *
     * <p>Enum constants and record components count as members for the same reason fields do:
     * their {@code toString()} is the bare name, so without the enclosing type the locked
     * {@code ACTIVE} of two different enums collapsed into one element and one guardrail was
     * silently dropped.
     */
    public static String elementPath(Element element) {
        ElementKind kind = element.getKind();
        if (kind == ElementKind.PARAMETER) {
            Element executable = element.getEnclosingElement();
            if (executable != null) {
                return elementPath(executable) + "#" + element.getSimpleName();
            }
        }
        if (isMember(kind)) {
            Element enclosing = element.getEnclosingElement();
            if (enclosing != null) {
                return qualifiedName(enclosing) + "." + JavacSignature.of(element);
            }
        }
        return qualifiedName(element);
    }

    /**
     * Short display name suitable for llms.txt link text. For a member (see {@link #isMember}) returns
     * "EnclosingSimpleName.memberSig"; for PARAMETER the enclosing executable's display name is
     * prepended with a {@code #} separator; for types just the simple name.
     */
    public static String elementDisplayName(Element element) {
        ElementKind kind = element.getKind();
        if (kind == ElementKind.PARAMETER) {
            Element executable = element.getEnclosingElement();
            if (executable != null) {
                return elementDisplayName(executable) + "#" + simpleNameOf(element);
            }
        }
        if (isMember(kind)) {
            Element enclosing = element.getEnclosingElement();
            if (enclosing != null) {
                return simpleNameOf(enclosing) + "." + JavacSignature.of(element);
            }
        }
        return simpleNameOf(element);
    }

    /**
     * The element's simple name as a String, or {@code ""} when the compiler does not supply one.
     * The empty case is real: unnamed packages have no simple name, and mocked elements in unit
     * tests return none — neither is worth an NPE inside somebody else's build.
     */
    public static String simpleNameOf(Element element) {
        Name name = element.getSimpleName();
        return name != null ? name.toString() : "";
    }

    /** A member whose signature is just its name: a field, an enum constant, a record component. */
    static boolean isVariableMember(ElementKind kind) {
        return kind == ElementKind.FIELD
            || kind == ElementKind.ENUM_CONSTANT
            || kind == ElementKind.RECORD_COMPONENT;
    }

    /** A member of a type, whose path is the enclosing type FQN plus its signature. */
    private static boolean isMember(ElementKind kind) {
        return isVariableMember(kind) || kind == ElementKind.METHOD || kind == ElementKind.CONSTRUCTOR;
    }
}
