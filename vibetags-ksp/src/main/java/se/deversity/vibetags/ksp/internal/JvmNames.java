package se.deversity.vibetags.ksp.internal;

import com.google.devtools.ksp.processing.Resolver;
import com.google.devtools.ksp.symbol.KSAnnotation;
import com.google.devtools.ksp.symbol.KSDeclaration;
import com.google.devtools.ksp.symbol.KSFile;
import com.google.devtools.ksp.symbol.KSFunctionDeclaration;
import com.google.devtools.ksp.symbol.KSPropertyAccessor;
import com.google.devtools.ksp.symbol.KSPropertyDeclaration;
import com.google.devtools.ksp.symbol.KSValueArgument;

import java.util.Iterator;
import java.util.Locale;

/** The names the compiler gives a file's facade, a function and an accessor on the JVM. */
final class JvmNames {

    static final String EXPOSE_BOXED = "kotlin.jvm.JvmExposeBoxed";

    private final Resolver resolver;

    JvmNames(Resolver resolver) {
        this.resolver = resolver;
    }

    /** The qualified name of the class {@code first}, a top-level declaration of {@code file}, lives on. */
    String facade(KSDeclaration first, KSFile file, KPackageElement pkg) {
        String owner = first instanceof KSFunctionDeclaration function
            ? resolver.getOwnerJvmClassName(function)
            : resolver.getOwnerJvmClassName((KSPropertyDeclaration) first);
        if (owner == null) {
            String fileName = file.getFileName();
            String stem = fileName.endsWith(".kt") ? fileName.substring(0, fileName.length() - 3) : fileName;
            String prefix = pkg.isUnnamed() ? "" : pkg.getQualifiedName() + ".";
            owner = prefix + stem.substring(0, 1).toUpperCase(Locale.ROOT) + stem.substring(1) + "Kt";
        }
        return owner.replace('/', '.');
    }

    String function(KSFunctionDeclaration function) {
        String name = null;
        try {
            name = resolver.getJvmName(function);
        } catch (RuntimeException unresolved) {
            // Fall through to the declared name.
        }
        return unmangled(name == null || name.isEmpty() ? function.getSimpleName().asString() : name);
    }

    String accessor(KSPropertyAccessor accessor, String prefix, String property) {
        String name = null;
        try {
            name = resolver.getJvmName(accessor);
        } catch (RuntimeException unresolved) {
            // Fall through to the conventional name.
        }
        return unmangled(name == null || name.isEmpty()
            ? prefix + property.substring(0, 1).toUpperCase(Locale.ROOT) + property.substring(1) : name);
    }

    /** The name {@code @JvmExposeBoxed} gives its variant: its {@code jvmName}, or the declared name. */
    static String exposed(KSFunctionDeclaration function) {
        Iterator<KSAnnotation> it = function.getAnnotations().iterator();
        while (it.hasNext()) {
            KSAnnotation annotation = it.next();
            if (EXPOSE_BOXED.equals(JvmAnnotations.annotationName(annotation))) {
                for (KSValueArgument argument : annotation.getArguments()) {
                    if (argument.getValue() instanceof String given && !given.isEmpty()) {
                        return unmangled(given);
                    }
                }
            }
        }
        return unmangled(function.getSimpleName().asString());
    }

    /**
     * {@code name} without the {@code -suffix} KSP reports where the compiler writes a plain name:
     * {@code kotlin.Result} is exempt from mangling, and a top-level function returning a value
     * class is not mangled.
     */
    private static String unmangled(String name) {
        int suffix = name.indexOf('-');
        return suffix < 0 ? name : name.substring(0, suffix);
    }
}
