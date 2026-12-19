package se.deversity.vibetags.ksp.internal;

import com.google.devtools.ksp.UtilsKt;
import com.google.devtools.ksp.symbol.ClassKind;
import com.google.devtools.ksp.symbol.KSClassDeclaration;
import com.google.devtools.ksp.symbol.KSType;
import com.google.devtools.ksp.symbol.KSTypeReference;

import javax.lang.model.element.ElementKind;
import javax.lang.model.type.TypeMirror;
import java.util.Iterator;
import java.util.List;

/** Records what a class extends and implements. A supertype that does not resolve is left out. */
final class SupertypeStubs {

    private static final String OBJECT = "java.lang.Object";

    private final JvmTypes types;

    SupertypeStubs(JvmTypes types) {
        this.types = types;
    }

    void record(KSClassDeclaration cls, KTypeElement type, JvmTypes.Scope scope) {
        recordEverySupertype(cls, type);
        boolean isClass = type.getKind() == ElementKind.CLASS || type.getKind() == ElementKind.ENUM;
        boolean hasSuperclass = recordDeclared(cls, type, scope, isClass);
        if (isClass && !hasSuperclass && !type.getQualifiedName().contentEquals(OBJECT)) {
            type.setSuperclass(types.declared(OBJECT, List.of()));
        }
    }

    private static void recordEverySupertype(KSClassDeclaration cls, KTypeElement type) {
        try {
            Iterator<KSType> supertypes = UtilsKt.getAllSuperTypes(cls).iterator();
            while (supertypes.hasNext()) {
                type.addSupertype(JvmTypes.javaName(JvmTypes.qualifiedName(supertypes.next().getDeclaration())));
            }
        } catch (RuntimeException unresolved) {
            // A supertype that does not resolve leaves the set short; only the locked-override
            // check reads it, and a missed override there costs one advisory warning.
        }
    }

    /** Records the supertypes {@code cls} names; true when one of them is its superclass. */
    private boolean recordDeclared(KSClassDeclaration cls, KTypeElement type, JvmTypes.Scope scope, boolean isClass) {
        boolean hasSuperclass = false;
        try {
            for (KSTypeReference supertype : KspGuardrailProcessor.list(cls.getSuperTypes().iterator())) {
                hasSuperclass |= recordDeclared(supertype, type, scope, isClass && !hasSuperclass);
            }
        } catch (RuntimeException unresolved) {
            // Unresolvable supertypes sequence is skipped.
        }
        return hasSuperclass;
    }

    /** Records one named supertype; true when it became the superclass, which {@code mayExtend} allows. */
    private boolean recordDeclared(KSTypeReference supertype, KTypeElement type, JvmTypes.Scope scope,
                                   boolean mayExtend) {
        try {
            if (supertype.resolve().getDeclaration() instanceof KSClassDeclaration declared) {
                TypeMirror rendered = types.render(supertype, JvmTypes.Position.ARGUMENT, scope);
                if (declared.getClassKind() == ClassKind.INTERFACE) {
                    type.addInterface(rendered);
                } else if (mayExtend) {
                    type.setSuperclass(rendered);
                    return true;
                }
            }
        } catch (RuntimeException unresolved) {
            // An unresolvable supertype reference is skipped.
        }
        return false;
    }
}
