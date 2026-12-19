package se.deversity.vibetags.cli;

import java.lang.annotation.ElementType;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Which {@code @AI*} annotations count as a guardrail on each kind of Kotlin declaration. */
final class KotlinGuardrails {

    static final Set<String> FUNCTION =
        Set.copyOf(DoctorCommand.guardrailsTargeting(ElementType.METHOD));
    static final Set<String> PARAMETER =
        Set.copyOf(DoctorCommand.guardrailsTargeting(ElementType.PARAMETER));
    static final Set<String> CONSTRUCTOR =
        Set.copyOf(DoctorCommand.guardrailsTargeting(ElementType.CONSTRUCTOR));
    static final Set<String> TYPE =
        Set.copyOf(DoctorCommand.guardrailsTargeting(ElementType.TYPE));
    static final Set<String> FIELD =
        Set.copyOf(DoctorCommand.guardrailsTargeting(ElementType.FIELD));

    private static final String ANNOTATIONS_PACKAGE = "se.deversity.vibetags.annotations";

    private KotlinGuardrails() {
    }

    /** Whether {@code a} is one of {@code names}: written bare, or qualified with VibeTags' package. */
    static boolean isGuardrail(KotlinDecl.Ann a, Set<String> names) {
        String qualifier = a.qualifier();
        return names.contains(a.simpleName())
            && (qualifier.isEmpty() || ANNOTATIONS_PACKAGE.equals(qualifier));
    }

    /**
     * The guardrails among {@code annotations} written with this use-site target ("" for none), each
     * as {@code @target:Name} followed by {@code suffix}.
     */
    static List<String> written(List<KotlinDecl.Ann> annotations, String target, Set<String> names,
                                String suffix) {
        List<String> found = new ArrayList<>();
        for (KotlinDecl.Ann a : annotations) {
            if (target.equals(a.useSiteTarget()) && isGuardrail(a, names)) {
                found.add("@" + (target.isEmpty() ? "" : target + ":") + a.simpleName() + suffix);
            }
        }
        return found;
    }
}
