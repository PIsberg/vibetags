package se.deversity.vibetags.ksp.internal;

import com.google.devtools.ksp.symbol.KSAnnotated;
import com.google.devtools.ksp.symbol.KSAnnotation;
import com.google.devtools.ksp.symbol.KSName;
import com.google.devtools.ksp.symbol.KSType;
import com.google.devtools.ksp.symbol.KSValueArgument;
import org.jspecify.annotations.Nullable;

import java.util.Iterator;

/** The {@code kotlin.jvm} annotations that change the wildcards in a JVM signature. */
final class JvmAnnotations {

    private static final String SUPPRESS_WILDCARDS = "kotlin.jvm.JvmSuppressWildcards";
    private static final String WILDCARD = "kotlin.jvm.JvmWildcard";

    private JvmAnnotations() {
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
            if (SUPPRESS_WILDCARDS.equals(annotationName(annotation))) {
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

    /** Whether {@code @JvmWildcard} is written on {@code annotated}. */
    static boolean forcesWildcard(@Nullable KSAnnotated annotated) {
        if (annotated == null) {
            return false;
        }
        Iterator<KSAnnotation> it = annotated.getAnnotations().iterator();
        while (it.hasNext()) {
            if (WILDCARD.equals(annotationName(it.next()))) {
                return true;
            }
        }
        return false;
    }

    /** The qualified name of the annotation, or null when its class is missing. */
    static @Nullable String annotationName(KSAnnotation annotation) {
        KSType type = annotation.getAnnotationType().resolve();
        KSName name = type.isError() ? null : type.getDeclaration().getQualifiedName();
        return name == null ? null : name.asString();
    }
}
