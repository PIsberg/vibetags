package se.deversity.vibetags.cli;

import se.deversity.vibetags.cli.KotlinDecl.Body;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Why kapt leaves a guardrailed declaration out of its Java stubs, each as the rest of doctor's
 * finding, or empty when the declaration is kept. The rules are the ones {@link KotlinValueClassScan}
 * lists, measured on real kapt builds; nothing here reads source text.
 */
final class KaptLoss {

    private static final String DROPPED = "; the guardrail is dropped before any processor sees it. ";
    private static final String ENCLOSING_TYPE = "Put the guardrail on the enclosing type";
    private static final String ON_VALUE_CLASS = "Put the guardrail on the value class itself";

    /** Why every guardrail on a local declaration is lost, whatever the declaration. */
    static final String LOCAL = "declarations in an anonymous object, an enum entry's body or a "
        + "local class are not in kapt's Java stubs, whatever their signature" + DROPPED
        + "Put the guardrail on a named class or a top-level declaration";

    private KaptLoss() {
    }

    /** Why a guardrailed function is lost, as the rest of its finding, or empty when it is kept. */
    static Optional<String> ofFunction(KotlinDecl decl, String name, Set<String> takes, Set<String> returns) {
        Body body = decl.scope().body();
        if (body == Body.LOCAL) {
            return Optional.of(LOCAL);
        }
        Set<String> mangledBy = new TreeSet<>(takes);
        if (body != Body.TOP) {
            mangledBy.addAll(returns);   // a top-level return type does not mangle (#692)
        }
        if (body == Body.VALUE_CLASS) {
            return valueClassMemberLoss(decl, name + "-impl", mangledBy);
        }
        if (mangledBy.isEmpty()) {
            return Optional.empty();
        }
        String uses = "its signature uses value class " + String.join(", ", mangledBy);
        if (decl.exposedByContext()) {
            return unexposed(decl, uses);
        }
        String remedy = decl.overridable()
            ? ENCLOSING_TYPE
            : "Add @JvmName(\"" + name + "\") to the function to keep it";
        return Optional.of(uses + ", so its JVM name is mangled and kapt leaves it out of the Java stubs"
            + DROPPED + remedy);
    }

    /**
     * Why a function or getter declared directly inside a value class is lost, or empty. Members
     * compile to static functions with mangled names ({@code describe-impl}), and kapt left every one
     * out, suspend ones even under {@code -Xjvm-expose-boxed}. An override keeps an instance bridge
     * as well ({@code label()}, {@code toString()} and {@code getCurrent()} were kept), which is itself
     * mangled, and left out, only when the override's signature uses a value class (#713).
     */
    private static Optional<String> valueClassMemberLoss(KotlinDecl decl, String implName, Set<String> mangledBy) {
        if (decl.modifiers().contains("override")) {
            if (mangledBy.isEmpty() || decl.exposedByContext()) {
                return Optional.empty();
            }
            return Optional.of("it overrides from inside a value class and its signature uses value class "
                + String.join(", ", mangledBy) + ", so both the static " + implName + " and its instance "
                + "bridge are mangled and kapt leaves them out of the Java stubs" + DROPPED + ENCLOSING_TYPE);
        }
        if (decl.modifiers().contains("suspend")) {
            return Optional.of("it is a suspend function inside a value class, which compiles to a static "
                + implName + " that -Xjvm-expose-boxed and @JvmExposeBoxed do not expose, so kapt leaves it "
                + "out of the Java stubs" + DROPPED + ON_VALUE_CLASS);
        }
        return decl.exposedByContext() ? Optional.empty() : Optional.of("a value class's members compile to "
            + "static functions with mangled names (" + implName + "), and kapt leaves them out of the Java "
            + "stubs" + DROPPED + ON_VALUE_CLASS);
    }

    /** The finding for a declaration a boxed variant would have kept, had it been exposable. */
    private static Optional<String> unexposed(KotlinDecl decl, String uses) {
        String unexposable = decl.unexposable();
        return unexposable.isEmpty() ? Optional.empty() : Optional.of(uses + " and it is " + unexposable
            + ", which -Xjvm-expose-boxed and @JvmExposeBoxed do not expose, so kapt leaves it out of the "
            + "Java stubs" + DROPPED + ENCLOSING_TYPE);
    }

    /**
     * Why a guardrailed constructor is lost, or empty when it is kept. {@code takes} holds the value
     * classes its parameters use, which decide only for an ordinary class: a value class's
     * constructors compile to static functions whatever they take.
     */
    static Optional<String> ofConstructor(KotlinDecl ctor, boolean primary, Set<String> takes) {
        Body body = ctor.scope().body();
        if (body == Body.LOCAL) {
            return Optional.of(LOCAL);
        }
        if (ctor.annotated(KotlinDecl.EXPOSE_BOXED, "")) {
            return Optional.empty();
        }
        if (body == Body.VALUE_CLASS) {
            return primary ? valueClassPrimaryLoss(ctor) : valueClassSecondaryLoss(ctor);
        }
        if (takes.isEmpty() || ctor.exposedByContext()) {
            return Optional.empty();
        }
        return Optional.of("its parameters use value class " + String.join(", ", takes)
            + ", so it compiles to a private constructor plus a synthetic one and kapt's stub carries "
            + "neither with its guardrails" + DROPPED
            + "Put the guardrail on the class, or add @JvmExposeBoxed to the constructor to keep it");
    }

    private static Optional<String> valueClassPrimaryLoss(KotlinDecl ctor) {
        return ctor.exposedByContext() ? Optional.empty()
            : Optional.of("a value class's primary constructor compiles to a "
                + "private constructor plus a static constructor-impl, and kapt leaves both out of the Java "
                + "stubs" + DROPPED + ON_VALUE_CLASS + ", or add @JvmExposeBoxed to the value class");
    }

    /** The module option does not expose a secondary constructor; only the annotated class does. */
    private static Optional<String> valueClassSecondaryLoss(KotlinDecl ctor) {
        return ctor.scope().exposed() ? Optional.empty()
            : Optional.of("a value class's secondary constructors compile to "
                + "static constructor-impl functions, and kapt leaves them out of the Java stubs"
                + DROPPED + ON_VALUE_CLASS);
    }

    /**
     * Why an accessor guardrail is lost, or empty when it is kept. {@code accessor} is {@code get} or
     * {@code set}; {@code type} and {@code receiver} are the value classes the property's type and
     * extension receiver name, if any; a {@code kotlin.Result} mangles the getter only.
     */
    static Optional<String> ofAccessor(KotlinDecl decl, String accessor, String capitalized,
                                       Optional<String> type, List<String> receiver) {
        Body body = decl.scope().body();
        boolean getter = "get".equals(accessor);
        Set<String> mangledBy = new TreeSet<>(receiver);
        // A top-level getter's return type does not mangle it (getTopIdGet() in #692,
        // getAsId(String) in #713); a receiver does, and every setter is mangled by its value.
        if (body != Body.TOP || !getter) {
            type.filter(name -> getter || !KotlinTypeNames.RESULT.equals(name)).ifPresent(mangledBy::add);
        }
        return switch (body) {
            case VALUE_CLASS -> getter ? valueClassGetterLoss(decl, capitalized, mangledBy) : Optional.empty();
            case LOCAL, OTHER -> Optional.empty();   // a local class's constructor properties were not measured
            case TOP, CLASS, INTERFACE -> mangledBy.isEmpty() ? Optional.empty()
                : mangledAccessorLoss(decl, accessor, capitalized, mangledBy, getter && receiver.isEmpty());
        };
    }

    private static Optional<String> valueClassGetterLoss(KotlinDecl decl, String capitalized,
                                                         Set<String> mangledBy) {
        if (decl.modifiers().contains("override")) {
            return valueClassMemberLoss(decl, "get" + capitalized + "-impl", mangledBy);
        }
        return decl.exposedByContext() ? Optional.empty()
            : Optional.of("a value class's properties compile to static getters with mangled names (get"
                + capitalized + "-impl), and kapt leaves them out of the Java stubs" + DROPPED + ON_VALUE_CLASS);
    }

    private static Optional<String> mangledAccessorLoss(KotlinDecl decl, String accessor, String capitalized,
                                                        Set<String> mangledBy, boolean fieldWouldDo) {
        String uses = "its " + accessor + "ter uses value class " + String.join(", ", mangledBy);
        if (decl.exposedByContext()) {
            return decl.scope().body() == Body.TOP ? Optional.empty() : unexposed(decl, uses);
        }
        String remedy = decl.overridable()
            ? ENCLOSING_TYPE
            : "Add @" + accessor + ":JvmName(\"" + accessor + capitalized + "\") to keep it"
                + (fieldWouldDo ? ", or use @field: when the property has a backing field" : "");
        return Optional.of(uses + ", so its JVM name is mangled and kapt leaves it out of the Java stubs"
            + DROPPED + remedy);
    }
}
