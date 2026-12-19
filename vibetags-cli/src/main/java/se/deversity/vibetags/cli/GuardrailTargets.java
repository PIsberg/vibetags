package se.deversity.vibetags.cli;

import se.deversity.vibetags.processor.model.GuardrailAnnotations;

import java.lang.annotation.Annotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Which kinds of element the {@code @AI*} annotations can sit on, read off the annotations themselves. */
final class GuardrailTargets {

    private GuardrailTargets() {
    }

    /** Simple names of every guardrail annotation that can sit on the given kind of element. */
    static List<String> namesFor(ElementType elementType) {
        List<String> names = new ArrayList<>();
        for (Class<? extends Annotation> type : GuardrailAnnotations.ALL) {
            Target target = type.getAnnotation(Target.class);
            if (target != null && Arrays.asList(target.value()).contains(elementType)) {
                names.add(type.getSimpleName());
            }
        }
        return names;
    }
}
