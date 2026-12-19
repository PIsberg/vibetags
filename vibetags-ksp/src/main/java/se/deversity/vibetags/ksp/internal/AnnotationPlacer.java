package se.deversity.vibetags.ksp.internal;

import com.google.devtools.ksp.symbol.AnnotationUseSiteTarget;
import com.google.devtools.ksp.symbol.KSAnnotated;
import com.google.devtools.ksp.symbol.KSFunctionDeclaration;
import se.deversity.vibetags.annotations.AILocked;

import java.lang.annotation.ElementType;
import java.util.ArrayList;
import java.util.List;

/**
 * Puts a declaration's annotations on the stub elements they may go on, and keeps a sentence for
 * each VibeTags annotation whose declaration gets no stub element.
 */
final class AnnotationPlacer {

    private final AnnotationReader annotations;
    private final List<String> dropped = new ArrayList<>();

    AnnotationPlacer(AnnotationReader annotations) {
        this.annotations = annotations;
    }

    List<AnnotationReader.Use> read(KSAnnotated annotated) {
        return annotations.read(annotated);
    }

    boolean allows(AnnotationReader.Use use, ElementType kind) {
        return annotations.allows(use.data().type(), kind);
    }

    /** One sentence per annotation that reached no element, in the order they were met. */
    List<String> dropped() {
        return dropped;
    }

    /** Places annotations written with no use-site target, where the annotation may go. */
    void place(KSAnnotated from, KElement element, ElementType kind) {
        for (AnnotationReader.Use use : read(from)) {
            if (use.target() == null && allows(use, kind)) {
                element.annotate(use.data());
            }
        }
    }

    /** Places the uses that land on a parameter: {@code @param:} ones, and untargeted ones that may. */
    void placeParameter(List<AnnotationReader.Use> uses, KElement element) {
        for (AnnotationReader.Use use : uses) {
            if (use.target() == AnnotationUseSiteTarget.PARAM
                    || (use.target() == null && allows(use, ElementType.PARAMETER))) {
                element.annotate(use.data());
            }
        }
    }

    boolean has(KSAnnotated annotated, String type) {
        return read(annotated).stream().anyMatch(use -> use.data().type().equals(type));
    }

    /**
     * Records a VibeTags annotation on a function that gets no stub element. kapt drops these
     * silently; KSP keeps kapt's element set so paths stay the same across front ends, and says so.
     */
    void noteDropped(KSFunctionDeclaration function, StubOwner owner, String why) {
        noteDropped(read(function),
            "fun " + function.getSimpleName().asString() + " in " + owner.type().getQualifiedName(), why);
    }

    void noteDropped(List<AnnotationReader.Use> uses, String what, String why) {
        for (AnnotationReader.Use use : uses) {
            String type = use.data().type();
            if (type.startsWith(AILocked.class.getPackageName() + ".")) {
                dropped.add("@" + type.substring(type.lastIndexOf('.') + 1) + " on " + what
                    + " reaches no guardrail file: " + why + ".");
            }
        }
    }
}
