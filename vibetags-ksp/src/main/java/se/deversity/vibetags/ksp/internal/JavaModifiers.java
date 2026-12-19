package se.deversity.vibetags.ksp.internal;

import com.google.devtools.ksp.processing.Resolver;
import com.google.devtools.ksp.symbol.KSDeclaration;

import javax.lang.model.element.Modifier;
import java.util.EnumSet;
import java.util.Set;

/** The Java modifiers of a Kotlin declaration's stub. */
final class JavaModifiers {

    private final Resolver resolver;

    JavaModifiers(Resolver resolver) {
        this.resolver = resolver;
    }

    /** The JVM modifiers KSP computes for {@code declaration}, as a mutable javax set. */
    Set<Modifier> of(KSDeclaration declaration) {
        Set<Modifier> result = EnumSet.noneOf(Modifier.class);
        Set<com.google.devtools.ksp.symbol.Modifier> modifiers;
        try {
            modifiers = resolver.effectiveJavaModifiers(declaration);
        } catch (RuntimeException unresolved) {
            modifiers = declaration.getModifiers();
        }
        for (com.google.devtools.ksp.symbol.Modifier modifier : modifiers) {
            switch (modifier) {
                case PUBLIC, INTERNAL -> result.add(Modifier.PUBLIC);
                case PRIVATE -> result.add(Modifier.PRIVATE);
                case PROTECTED -> result.add(Modifier.PROTECTED);
                case ABSTRACT -> result.add(Modifier.ABSTRACT);
                case FINAL -> result.add(Modifier.FINAL);
                case SEALED -> result.add(Modifier.SEALED);
                case JAVA_STATIC -> result.add(Modifier.STATIC);
                case JAVA_DEFAULT -> result.add(Modifier.DEFAULT);
                case JAVA_SYNCHRONIZED -> result.add(Modifier.SYNCHRONIZED);
                case JAVA_TRANSIENT -> result.add(Modifier.TRANSIENT);
                case JAVA_VOLATILE -> result.add(Modifier.VOLATILE);
                case JAVA_NATIVE -> result.add(Modifier.NATIVE);
                case JAVA_STRICT -> result.add(Modifier.STRICTFP);
                default -> { } // Kotlin-only (open, data, inline, ...): no JVM counterpart
            }
        }
        return result;
    }
}
