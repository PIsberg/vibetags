package se.deversity.vibetags.cli;

import se.deversity.vibetags.cli.KotlinDecl.Ann;
import se.deversity.vibetags.cli.KotlinDecl.Body;
import se.deversity.vibetags.cli.KotlinDecl.Param;
import se.deversity.vibetags.cli.KotlinDecl.Scope;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Walks the file collecting annotations and modifiers until a declaration keyword binds them,
 * keeping a stack of the bodies it is in. Anything else discards what was collected, so an
 * annotation never travels past the declaration it belongs to. A class header arms the scope its
 * opening brace pushes; any other brace opens a body whose declarations are not reported. Each
 * class declared inside named classes is recorded in {@code nested} by its qualified name.
 *
 * <p>One walk reads one file. What it knows about types comes from {@code names}, and why a
 * declaration loses its guardrails is {@link KaptLoss}'s to say.
 */
final class KotlinDeclarationWalk {

    /** Classes declared inside named classes, by qualified name ({@code pkg.Outer.Id}), split by kind. */
    record Nested(Set<String> valueClasses, Set<String> otherTypes) {

        Nested() {
            this(new HashSet<>(), new HashSet<>());
        }
    }

    private static final Set<String> VISIBILITY = Set.of("public", "private", "protected", "internal");
    /** How far past a {@code :} the written type is looked for. */
    private static final int TYPE_WINDOW = 512;
    /** What can follow the lambda of {@code class A : B by c { 1 }}, and never a class body. */
    private static final String AFTER_LAMBDA = "{,.([?!";
    private static final Scope OTHER_SCOPE = new Scope(Body.OTHER, "", false, false);
    private static final Scope ENUM_ENTRY_SCOPE = new Scope(Body.LOCAL, "", false, false);

    private final KotlinFile file;
    private final String code;
    private final KotlinTypeNames names;
    private final List<String> findings;
    private final Nested nested;

    /** The bodies the walk is in, innermost first. */
    private final Deque<Scope> scopes = new ArrayDeque<>();
    /** Per open body: whether it is an enum class body still in its entry list, before the ';'. */
    private final Deque<Boolean> entryLists = new ArrayDeque<>();
    private final List<Ann> pending = new ArrayList<>();
    private final Set<String> modifiers = new HashSet<>();
    private int parens;

    /** The class headers whose body has not opened yet, innermost first. */
    private final Deque<Header> headers = new ArrayDeque<>();

    /**
     * A class header on its way to its body: the scope that body opens, the parentheses and the bodies
     * open around the header, and whether a {@code by} was read in it. A brace in its supertype's
     * arguments is deeper than the header, so it neither opens the body nor ends the header (#1317).
     */
    private record Header(Scope opens, int parens, int bodies, boolean delegated) {
    }

    private KotlinDeclarationWalk(KotlinFile file, KotlinTypeNames names, List<String> findings, Nested nested) {
        this.file = file;
        this.code = file.code();
        this.names = names;
        this.findings = findings;
        this.nested = nested;
        scopes.push(new Scope(Body.TOP, "", false, false));
        entryLists.push(false);
    }

    /** Adds a finding for each declaration in {@code file} that loses guardrails. */
    static void report(KotlinFile file, KotlinTypeNames names, List<String> findings) {
        new KotlinDeclarationWalk(file, names, findings, new Nested()).run();
    }

    /** Adds the classes {@code file} declares inside named classes to {@code nested}. */
    static void collectNested(KotlinFile file, Nested nested) {
        new KotlinDeclarationWalk(file, new KotlinTypeNames(Set.of(), Set.of()), new ArrayList<>(), nested).run();
    }

    private void run() {
        int i = 0;
        while (i < code.length()) {
            char c = code.charAt(i);
            if (c == '@') {
                pending.add(Ann.at(code, i));
                i = KotlinText.annotationEnd(code, i + 1);
            } else if (Character.isJavaIdentifierStart(c)) {
                i = word(i);
            } else {
                punctuation(c, i);
                i++;
            }
        }
    }

    /** Drops what was collected: the code just read binds no annotation or modifier before it. */
    private void forget() {
        pending.clear();
        modifiers.clear();
    }

    /** Reads the word at {@code start} and returns where scanning resumes. */
    private int word(int start) {
        int end = KotlinText.identifierEnd(code, start);
        String word = code.substring(start, end);
        boolean qualified = start > 0 && ".:".indexOf(code.charAt(start - 1)) >= 0;
        boolean funInterface = "fun".equals(word) && "interface".equals(KotlinText.wordAt(code, end));
        if (!qualified && !funInterface && isDeclarationKeyword(word)) {
            return declaration(word, start, end);
        }
        if ("by".equals(word) && inHeader()) {
            Header header = headers.pop();
            headers.push(new Header(header.opens(), header.parens(), header.bodies(), true));
        }
        if (funInterface || KotlinDecl.MODIFIERS.contains(word)) {
            modifiers.add(word);
        } else {
            forget();
        }
        return end;
    }

    private static boolean isDeclarationKeyword(String word) {
        return switch (word) {
            case "fun", "val", "var", "constructor", "class", "interface", "object" -> true;
            default -> false;
        };
    }

    private int declaration(String keyword, int start, int end) {
        if (!isDelegateObject(keyword, start)) {
            endHeaders(parens);   // the last class header had no body
        }
        KotlinDecl decl =
            new KotlinDecl(file, scopes.element(), List.copyOf(pending), Set.copyOf(modifiers), start);
        forget();
        return switch (keyword) {
            case "fun" -> function(decl, end);
            case "val", "var" -> property(decl, end);
            case "constructor" -> secondaryConstructor(decl, end);
            default -> type(decl, keyword, end);
        };
    }

    /** Whether the next brace at this depth belongs to a class header. */
    private boolean inHeader() {
        return !headers.isEmpty() && headers.element().bodies() == scopes.size()
            && headers.element().parens() == parens;
    }

    /** Whether {@code keyword} is the object of {@code class A : B by object : B { } { }}. */
    private boolean isDelegateObject(String keyword, int start) {
        return "object".equals(keyword) && inHeader() && headers.element().delegated()
            && code.substring(0, start).stripTrailing().endsWith("by");
    }

    /** Drops the headers of the current body that were written inside {@code depth} or more parentheses. */
    private void endHeaders(int depth) {
        while (!headers.isEmpty() && headers.element().bodies() == scopes.size()
                && headers.element().parens() >= depth) {
            headers.pop();
        }
    }

    private void punctuation(char c, int at) {
        switch (c) {
            case '{' -> openBody(at);
            case '}' -> closeBody();
            case ';' -> {
                entryLists.pop();   // an enum's entries end here; any other body has none to end
                entryLists.push(false);
            }
            case '(' -> parens++;
            case ')' -> {
                parens--;
                endHeaders(parens + 1);
            }
            default -> { }
        }
        if (!Character.isWhitespace(c)) {
            forget();
        }
    }

    private void openBody(int at) {
        Scope opened;
        if (inHeader() && !isDelegateLambda(at)) {
            opened = headers.pop().opens();
        } else if (scopes.element().enumClass() && entryLists.element()) {
            opened = ENUM_ENTRY_SCOPE;   // FIRST { ... }: an anonymous class
        } else {
            opened = OTHER_SCOPE;
        }
        scopes.push(opened);
        entryLists.push(opened.enumClass());
    }

    /** Whether the brace at {@code at} opens the lambda of a delegate, so the class body is still to come. */
    private boolean isDelegateLambda(int at) {
        if (!headers.element().delegated()) {
            return false;
        }
        int next = KotlinText.skipWhitespace(code, KotlinText.closing(code, at, '{', '}') + 1);
        return next < code.length() && AFTER_LAMBDA.indexOf(code.charAt(next)) >= 0;
    }

    private void closeBody() {
        endHeaders(Integer.MIN_VALUE);
        if (scopes.size() > 1) {
            scopes.pop();
            entryLists.pop();
        }
    }

    /**
     * Parses the class, interface or object whose keyword ends at {@code from}: records it when it is
     * nested, reports it when it is local, arms the scope its body would open, and returns where
     * scanning resumes.
     */
    private int type(KotlinDecl decl, String keyword, int from) {
        int nameAt = KotlinText.skipWhitespace(code, from);
        String name = KotlinText.wordAt(code, nameAt);
        Body body = bodyOf(decl, keyword, name);
        Scope opens =
            new Scope(body, name, decl.annotated(KotlinDecl.EXPOSE_BOXED, ""), decl.modifiers().contains("enum"));
        headers.push(new Header(opens, parens, scopes.size(), false));
        if (name.isEmpty()) {
            return from;
        }
        enclosingClasses().ifPresent(outer ->
            (body == Body.VALUE_CLASS ? nested.valueClasses() : nested.otherTypes())
                .add(file.qualify(outer + "." + name)));
        if (body == Body.LOCAL) {
            List<String> lost = KotlinGuardrails.written(decl.annotations(), "", KotlinGuardrails.TYPE, "");
            if (!lost.isEmpty()) {
                findings.add(decl.finding(lost, keyword + " " + name, KaptLoss.LOCAL));
            }
        }
        return primaryConstructor(opens, "class".equals(keyword), nameAt);
    }

    /** The kind of body a type declared as {@code decl} opens; {@code name} is empty for an anonymous object. */
    private static Body bodyOf(KotlinDecl decl, String keyword, String name) {
        Body around = decl.scope().body();
        if (around == Body.LOCAL) {
            return Body.OTHER;   // nested inside a local declaration: not measured
        }
        if (around == Body.OTHER) {
            return Body.LOCAL;   // a local class, or an object expression in a function body
        }
        Set<String> written = decl.modifiers();
        return switch (keyword) {
            case "interface" -> Body.INTERFACE;
            case "object" -> !name.isEmpty() || written.contains("companion") ? Body.CLASS : Body.LOCAL;
            default -> written.contains("value") || written.contains("inline") ? Body.VALUE_CLASS : Body.CLASS;
        };
    }

    /**
     * The dotted names of the classes around the current position, outermost first
     * ({@code Outer.Mid}), or empty at top level and inside any body without a class name: a
     * companion, an object expression, a function body.
     */
    private Optional<String> enclosingClasses() {
        List<String> names = new ArrayList<>();
        for (Scope scope : scopes) {   // innermost first
            if (scope.body() == Body.TOP) {
                break;
            }
            if (scope.name().isEmpty() || scope.body() == Body.LOCAL || scope.body() == Body.OTHER) {
                return Optional.empty();
            }
            names.add(0, scope.name());
        }
        return names.isEmpty() ? Optional.empty() : Optional.of(String.join(".", names));
    }

    /**
     * Reads what follows the class name at {@code nameAt}: type parameters, then an optional primary
     * constructor, reported when the class can have one. Returns where scanning resumes.
     */
    private int primaryConstructor(Scope scope, boolean isClass, int nameAt) {
        int resume = KotlinText.afterTypeParameters(code, KotlinText.identifierEnd(code, nameAt));
        List<Ann> annotations = new ArrayList<>();
        Set<String> visibility = new HashSet<>();
        int constructorAt = nameAt;
        int p = resume;
        while (p < code.length()) {
            if (code.charAt(p) == '@') {
                annotations.add(Ann.at(code, p));
                p = KotlinText.skipWhitespace(code, KotlinText.annotationEnd(code, p + 1));
                continue;
            }
            String word = KotlinText.wordAt(code, p);
            if ("constructor".equals(word)) {
                constructorAt = p;
                p = KotlinText.skipWhitespace(code, p + word.length());
                break;
            }
            if (!VISIBILITY.contains(word)) {
                break;
            }
            visibility.add(word);
            p = KotlinText.skipWhitespace(code, p + word.length());
        }
        int close = KotlinText.startsWith(code, p, '(') ? KotlinText.closing(code, p, '(', ')') : code.length();
        if (close >= code.length()) {
            return resume;   // no primary constructor: resume before any annotation seen
        }
        if (isClass && scope.constructs()) {
            constructor(new KotlinDecl(file, scope, List.copyOf(annotations), Set.copyOf(visibility), constructorAt),
                p, close, true);
        }
        return close + 1;
    }

    /** A secondary constructor whose keyword ends at {@code from}; returns where scanning resumes. */
    private int secondaryConstructor(KotlinDecl decl, int from) {
        int open = KotlinText.skipWhitespace(code, from);
        int close = KotlinText.startsWith(code, open, '(') ? KotlinText.closing(code, open, '(', ')') : code.length();
        if (close >= code.length()) {
            return from;
        }
        if (decl.scope().constructs()) {
            constructor(decl, open, close, false);
        }
        return close + 1;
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
    private void constructor(KotlinDecl ctor, int open, int close, boolean primary) {
        List<String> lost =
            new ArrayList<>(KotlinGuardrails.written(ctor.annotations(), "", KotlinGuardrails.CONSTRUCTOR, ""));
        Set<String> takes = new TreeSet<>();
        for (Param p : Param.list(code, open, close)) {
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
                new KotlinDecl(file, ctor.scope(), p.annotations(), p.modifiers(), p.keywordOffset());
            accessors(property, p.name(), names.returnedIn(file, p.type()), List.of());
        }
    }

    /**
     * Parses the function whose {@code fun} keyword ends at {@code from}, records a finding when it
     * loses guardrails, and returns where scanning resumes.
     */
    private int function(KotlinDecl decl, int from) {
        int headerAt = KotlinText.afterTypeParameters(code, from);
        int open = KotlinText.headerParen(code, headerAt);
        if (open < 0) {
            return from;
        }
        String header = code.substring(headerAt, open).strip();
        int dot = KotlinText.lastTopLevelDot(header);
        String name = header.substring(dot + 1).strip();
        int close = KotlinText.closing(code, open, '(', ')');
        if (name.isEmpty() || close >= code.length()) {
            return from;
        }
        Body body = decl.scope().body();
        if (body == Body.OTHER || (body != Body.LOCAL && decl.keepsItsFunction())) {
            return close + 1;
        }
        List<String> lost =
            new ArrayList<>(KotlinGuardrails.written(decl.annotations(), "", KotlinGuardrails.FUNCTION, ""));
        Set<String> takes = new TreeSet<>(receiver(header, dot));
        for (Param p : Param.list(code, open, close)) {
            parameter(p, lost, takes);
        }
        if (!lost.isEmpty()) {
            Set<String> returns = new TreeSet<>(typeAfter(close + 1).stream().toList());
            KaptLoss.ofFunction(decl, name, takes, returns)
                .ifPresent(why -> findings.add(decl.finding(lost, "fun " + name, why)));
        }
        return close + 1;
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

    /** The value class an extension receiver names: the header up to {@code dot}, or none without one. */
    private List<String> receiver(String header, int dot) {
        return dot < 0 ? List.of() : names.valueClassIn(file, header.substring(0, dot)).stream().toList();
    }

    /** The value class the return type written after a {@code :} at {@code from} names, whitespace skipped. */
    private Optional<String> typeAfter(int from) {
        int colon = KotlinText.skipWhitespace(code, from);
        if (!KotlinText.startsWith(code, colon, ':')) {
            return Optional.empty();
        }
        return names.returnedIn(file,
            code.substring(colon + 1, Math.min(code.length(), colon + 1 + TYPE_WINDOW)));
    }

    /**
     * Parses the property whose {@code val}/{@code var} keyword ends at {@code from}, reports the
     * accessor guardrails kapt drops, and returns where scanning resumes. An extension property's
     * receiver ({@code val AccountId.label}) is a parameter of each accessor, so it counts like the
     * receiver of an extension function (#713).
     */
    private int property(KotlinDecl decl, int from) {
        int headerAt = KotlinText.afterTypeParameters(code, from);
        if (decl.scope().body() == Body.OTHER || !KotlinText.startsIdentifier(code, headerAt)) {
            return from;
        }
        int end = propertyHeaderEnd(code, headerAt);
        String header = code.substring(headerAt, end);
        int dot = KotlinText.lastTopLevelDot(header);
        String name = header.substring(dot + 1);
        if (!KotlinText.startsIdentifier(name, 0) || KotlinText.identifierEnd(name, 0) != name.length()) {
            return from;
        }
        if (decl.scope().body() == Body.LOCAL) {
            localProperty(decl, name);
        } else {
            accessors(decl, name, typeAfter(end), receiver(header, dot));
        }
        return end;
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

    /**
     * End of a property header starting at {@code from}: a name, or a receiver type, a dot and a
     * name, with type arguments and {@code ?} allowed in the receiver.
     */
    private static int propertyHeaderEnd(String code, int from) {
        int i = from;
        while (i < code.length()) {
            char c = code.charAt(i);
            if (c == '<') {
                i = KotlinText.closing(code, i, '<', '>') + 1;
            } else if (Character.isJavaIdentifierPart(c) || c == '.' || c == '?') {
                i++;
            } else {
                break;
            }
        }
        return Math.min(i, code.length());
    }

    /** Reports each {@code @get:}, {@code @set:} and {@code @setparam:} guardrail kapt drops from a property. */
    private void accessors(KotlinDecl decl, String name, Optional<String> type, List<String> receiver) {
        String capitalized = Character.toUpperCase(name.charAt(0)) + name.substring(1);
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
