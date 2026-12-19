package se.deversity.vibetags.ksp.internal;

import com.google.devtools.ksp.symbol.KSClassDeclaration;
import com.google.devtools.ksp.symbol.KSDeclaration;
import com.google.devtools.ksp.symbol.KSFunctionDeclaration;
import com.google.devtools.ksp.symbol.KSTypeReference;
import com.google.devtools.ksp.symbol.KSValueParameter;
import com.google.devtools.ksp.symbol.Modifier;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** Which signatures name a value class, for which the compiler mangles the JVM name. */
final class ValueClasses {

    private ValueClasses() {
    }

    /**
     * Whether the compiler mangles {@code function}'s JVM name for a value class, the case kapt
     * writes no stub for. Measured against kapt on Kotlin 2.4.10 ({@code StubParityTest}): a
     * member of a value class; a function whose receiver or any parameter, nullable or not, is a
     * value class; and a member (not a top-level function) that returns one. {@code kotlin.Result}
     * is exempt as a parameter only, and a type argument ({@code List<Uid>}) never counts.
     */
    static boolean manglesName(KSFunctionDeclaration function, StubOwner owner) {
        if (owner.valueClass() || takesValueClass(function.getParameters(), function.getExtensionReceiver())) {
            return true;
        }
        return owner.kind() != StubOwner.Kind.FACADE && manglesAsResult(function.getReturnType());
    }

    /** Whether a member that returns {@code type} is mangled: for {@code kotlin.Result} as well (#1335). */
    static boolean manglesAsResult(@Nullable KSTypeReference type) {
        return isValueClass(type) || (type != null
            && "kotlin.Result".equals(KotlinTypes.expand(type.resolve(), JvmTypes.Scope.empty()).name()));
    }

    static boolean takesValueClass(List<KSValueParameter> parameters, @Nullable KSTypeReference receiver) {
        if (isValueClass(receiver)) {
            return true;
        }
        for (KSValueParameter parameter : parameters) {
            if (isValueClass(parameter.getType())) { // a vararg of one is a compile error
                return true;
            }
        }
        return false;
    }

    static boolean isValueClass(@Nullable KSTypeReference reference) {
        return reference != null && isValueClass(KotlinTypes.expand(reference.resolve(), JvmTypes.Scope.empty()).declaration());
    }

    /** A value class other than {@code kotlin.Result}, which the compiler does not mangle for as a parameter. */
    static boolean isValueClass(KSDeclaration declaration) {
        return declaration instanceof KSClassDeclaration cls
            && !"kotlin.Result".equals(JvmTypes.qualifiedName(cls))
            && (cls.getModifiers().contains(Modifier.VALUE)
                || cls.getModifiers().contains(Modifier.INLINE));
    }
}
