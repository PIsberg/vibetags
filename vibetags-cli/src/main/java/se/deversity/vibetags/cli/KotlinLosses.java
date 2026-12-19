package se.deversity.vibetags.cli;

import se.deversity.vibetags.cli.KotlinDecl.Ann;
import se.deversity.vibetags.cli.KotlinDecl.Body;
import se.deversity.vibetags.cli.KotlinDecl.Param;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * The guardrails one Kotlin file loses. {@link KotlinDeclarationWalk} hands over each declaration it
 * has parsed; this class weighs the guardrails written on it against the value classes its signature
 * uses, and adds a finding when {@link KaptLoss} knows a reason they are dropped.
 */
final class KotlinLosses {

    /** How far past a {@code :} the written type is looked for. */
    private static final int TYPE_WINDOW = 512;

    private final KotlinFile file;
    private final String code;
    private final KotlinTypeNames names;
    private final List<String> findings;

    KotlinLosses(KotlinFile file, KotlinTypeNames names, List<String> findings) {
        this.file = file;
        this.code = file.code();
        this.names = names;
        this.findings = findings;
    }

    /** A class, interface or object declared as {@code what} in a function body: it has no stub. */
    void localType(KotlinDecl decl, String what) {
        List<String> lost = KotlinGuardrails.written(decl.annotations(), "", KotlinGuardrails.TYPE, "");
        if (!lost.isEmpty()) {
            findings.add(decl.finding(lost, what, KaptLoss.LOCAL));
        }
    }

    /**
     * A constructor whose parameter list spans {@code (open, close)}. A class's constructor taking a
     * value class compiles to a private constructor plus a synthetic public one, and kapt's stub
     * carries neither with its guardrails; a value class's secondary constructor compiles to a static
     * {@code constructor-impl}, and so does its primary constructor. A primary constructor's
     * {@code val}/{@code var} parameters are properties, whose accessor guardrails follow the property
     * rules; an {@code @param:} guardrail on one stays on the constructor and is lost with it (#713).
     * A bare guardrail on one that also targets {@code FIELD} (every guardrail targeting
     * {@code PARAMETER} does) rendered on the field and is kept.
     */
    void constructor(KotlinDecl ctor, int open, int close, boolean primary) {
        List<String> lost =
            new ArrayList<>(KotlinGuardrails.written(ctor.annotations(), "", KotlinGuardrails.CONSTRUCTOR, ""));
        Set<String> takes = new TreeSet<>();
        for (Param p : Param.list(file, open, close)) {
            if (p.keyword().isEmpty()) {
                parameter(p, lost, takes);
            } else {
                constructorProperty(ctor, p, primary, lost, takes);
            }
        }
        if (!lost.isEmpty()) {
            KaptLoss.ofConstructor(ctor, primary, takes)
                .ifPresent(why -> findings.add(ctor.finding(lost, "constructor " + ctor.scope().name(), why)));
        }
    }

    /** A {@code val}/{@code var} constructor parameter: a parameter of the constructor and a property. */
    private void constructorProperty(KotlinDecl ctor, Param p, boolean primary, List<String> lost,
                                     Set<String> takes) {
        Optional<String> type = names.valueClassIn(file, p.type());
        type.ifPresent(takes::add);
        lost.addAll(KotlinGuardrails.written(p.annotations(), "param", KotlinGuardrails.PARAMETER,
            " (parameter " + p.name() + ")"));
        if (primary && ctor.scope().body() != Body.VALUE_CLASS) {
            // A value class's underlying property keeps its @get: guardrail (#692).
            KotlinDecl property =
                new KotlinDecl(file, ctor.scope(), p.annotations(), p.modifiers(), List.of(), p.keywordOffset());
            accessors(property, p.name(), names.returnedIn(file, p.type()), List.of());
        }
    }

    /**
     * A function whose parameter list spans {@code (open, close)}; {@code receiver} is the type it
     * extends, empty for none.
     */
    void function(KotlinDecl decl, String name, String receiver, int open, int close) {
        List<String> lost =
            new ArrayList<>(KotlinGuardrails.written(decl.annotations(), "", KotlinGuardrails.FUNCTION, ""));
        Set<String> takes = new TreeSet<>(receiver(receiver));
        for (Param p : decl.context()) {
            parameter(p, lost, takes);
        }
        for (Param p : Param.list(file, open, close)) {
            parameter(p, lost, takes);
        }
        if (!lost.isEmpty()) {
            Set<String> returns = new TreeSet<>(typeAfter(close + 1).stream().toList());
            KaptLoss.ofFunction(decl, KotlinText.unquoted(name), takes, returns)
                .ifPresent(why -> findings.add(decl.finding(lost, "fun " + name, why)));
        }
    }

    /**
     * A property whose header, receiver and name, ends at {@code end}. An extension property's
     * receiver ({@code val AccountId.label}) is a parameter of each accessor, so it counts like the
     * receiver of an extension function (#713), and so does a context parameter (#1349).
     */
    void property(KotlinDecl decl, String name, String receiver, int end) {
        if (decl.scope().body() == Body.LOCAL) {
            localProperty(decl, name);
        } else {
            List<String> parameters = new ArrayList<>(receiver(receiver));
            decl.context().forEach(p -> names.valueClassIn(file, p.type()).ifPresent(parameters::add));
            accessors(decl, name, typeAfter(end), parameters);
        }
    }

    /** One parameter: its guardrails join {@code lost}, and its type may join {@code takes}. */
    private void parameter(Param p, List<String> lost, Set<String> takes) {
        // A vararg of a value class does not compile ("Prohibited vararg parameter type", #692).
        if (!p.modifiers().contains("vararg")) {
            names.valueClassIn(file, p.type()).ifPresent(takes::add);
        }
        for (Ann a : p.annotations()) {
            String target = a.useSiteTarget();
            if ((target.isEmpty() || "param".equals(target))
                    && KotlinGuardrails.isGuardrail(a, KotlinGuardrails.PARAMETER)) {
                lost.add("@" + a.simpleName() + " (parameter " + p.name() + ")");
            }
        }
    }

    /** The value class an extension receiver names, or none; {@code type} is empty without a receiver. */
    private List<String> receiver(String type) {
        return names.valueClassIn(file, type).stream().toList();
    }

    /** The value class the return type written after a {@code :} at {@code from} names, whitespace skipped. */
    private Optional<String> typeAfter(int from) {
        int colon = KotlinText.skipWhitespace(code, from);
        if (!KotlinText.startsWith(code, colon, ':')) {
            return Optional.empty();
        }
        int type = KotlinText.afterAnnotations(code, colon + 1);
        return names.returnedIn(file, code.substring(type, Math.min(code.length(), type + TYPE_WINDOW)));
    }

    /** A property of an anonymous object, an enum entry or a local class: every guardrail on it is lost. */
    private void localProperty(KotlinDecl decl, String name) {
        List<Ann> written = decl.annotations();
        List<String> lost = new ArrayList<>(KotlinGuardrails.written(written, "", KotlinGuardrails.FIELD, ""));
        lost.addAll(KotlinGuardrails.written(written, "field", KotlinGuardrails.FIELD, ""));
        lost.addAll(KotlinGuardrails.written(written, "get", KotlinGuardrails.FUNCTION, ""));
        lost.addAll(KotlinGuardrails.written(written, "set", KotlinGuardrails.FUNCTION, ""));
        lost.addAll(KotlinGuardrails.written(written, "setparam", KotlinGuardrails.PARAMETER, ""));
        if (!lost.isEmpty()) {
            findings.add(decl.finding(lost, "property " + name, KaptLoss.LOCAL));
        }
    }

    /** Reports each {@code @get:}, {@code @set:} and {@code @setparam:} guardrail kapt drops from a property. */
    private void accessors(KotlinDecl decl, String name, Optional<String> type, List<String> receiver) {
        String plain = KotlinText.unquoted(name);
        String capitalized = Character.toUpperCase(plain.charAt(0)) + plain.substring(1);
        for (String target : List.of("get", "set", "setparam")) {
            Set<String> guardrails =
                "setparam".equals(target) ? KotlinGuardrails.PARAMETER : KotlinGuardrails.FUNCTION;
            List<String> lost = KotlinGuardrails.written(decl.annotations(), target, guardrails, "");
            String accessor = "get".equals(target) ? "get" : "set";
            if (!lost.isEmpty() && !decl.annotated(KotlinDecl.JVM_NAME, accessor)) {
                KaptLoss.ofAccessor(decl, accessor, capitalized, type, receiver)
                    .ifPresent(why -> findings.add(decl.finding(lost, "property " + name, why)));
            }
        }
    }
}
