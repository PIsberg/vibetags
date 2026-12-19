package se.deversity.vibetags.ksp.internal;

import com.google.devtools.ksp.symbol.KSTypeArgument;
import com.google.devtools.ksp.symbol.KSTypeParameter;
import org.jspecify.annotations.Nullable;

import javax.lang.model.type.TypeMirror;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Type parameters in scope for a declaration: its own, then its enclosing class's. */
final class TypeScope {

    /**
     * What a parameter of a type alias or a value class stands for, and the scope that was written in.
     * With {@code unwrapped} it is a value class replaced by its value, where the projection written on
     * the argument counts for nothing (#1355).
     */
    record Binding(KSTypeArgument argument, TypeScope scope, boolean unwrapped) {
    }

    private final Map<String, KTypeParameterElement> parameters;
    private final Map<String, KSTypeArgument> bound;
    private final boolean unwrapped;
    private final @Nullable TypeScope outer;

    TypeScope(Map<String, KTypeParameterElement> parameters, @Nullable TypeScope outer) {
        this(parameters, Map.of(), false, outer);
    }

    private TypeScope(Map<String, KTypeParameterElement> parameters, Map<String, KSTypeArgument> bound,
                      boolean unwrapped, @Nullable TypeScope outer) {
        this.parameters = parameters;
        this.bound = bound;
        this.unwrapped = unwrapped;
        this.outer = outer;
    }

    /** Inside a type alias used in {@code outer} with {@code arguments}. */
    static TypeScope ofAlias(List<KSTypeParameter> parameters, List<KSTypeArgument> arguments, TypeScope outer) {
        return binding(parameters, arguments, false, outer);
    }

    /** Inside a value class that is replaced by its value, used in {@code outer} with {@code arguments}. */
    static TypeScope ofValue(List<KSTypeParameter> parameters, List<KSTypeArgument> arguments, TypeScope outer) {
        return binding(parameters, arguments, true, outer);
    }

    private static TypeScope binding(List<KSTypeParameter> parameters, List<KSTypeArgument> arguments,
                                     boolean unwrapped, TypeScope outer) {
        Map<String, KSTypeArgument> bound = new HashMap<>();
        for (int i = 0; i < Math.min(parameters.size(), arguments.size()); i++) {
            bound.put(parameters.get(i).getName().asString(), arguments.get(i));
        }
        return new TypeScope(Map.of(), bound, unwrapped, outer);
    }

    /** What {@code name} stands for when this is the scope of an alias or a value class, or null. */
    @Nullable Binding binding(String name) {
        KSTypeArgument argument = bound.get(name);
        return argument == null || outer == null ? null : new Binding(argument, outer, unwrapped);
    }

    static TypeScope empty() {
        return new TypeScope(Map.of(), null);
    }

    TypeMirror variable(String name) {
        for (TypeScope scope = this; scope != null; scope = scope.outer) {
            KTypeParameterElement parameter = scope.parameters.get(name);
            if (parameter != null) {
                return parameter.asType();
            }
        }
        // A parameter this model did not declare (a local generic); render it by name.
        KTypeParameterElement free = new KTypeParameterElement(name, KTypeElement.reference(KotlinNames.OBJECT));
        return free.asType();
    }
}
