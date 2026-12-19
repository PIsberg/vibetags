package se.deversity.vibetags.cli;

import se.deversity.vibetags.cli.KotlinDecl.Ann;
import se.deversity.vibetags.cli.KotlinDecl.Body;
import se.deversity.vibetags.cli.KotlinDecl.Param;
import se.deversity.vibetags.cli.KotlinDecl.Scope;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Walks the file collecting annotations and modifiers until a declaration keyword binds them.
 * Anything else discards what was collected, so an annotation never travels past the declaration it
 * belongs to. Each class declared inside named classes is recorded in {@code nested} by its
 * qualified name.
 *
 * <p>One walk reads one file. {@link KotlinBodies} knows which body it is in, and
 * {@link KotlinLosses} says what a declaration it parsed loses.
 */
final class KotlinDeclarationWalk {

    /** Classes declared inside named classes, by qualified name ({@code pkg.Outer.Id}), split by kind. */
    record Nested(Set<String> valueClasses, Set<String> otherTypes) {

        Nested() {
            this(new HashSet<>(), new HashSet<>());
        }
    }

    private static final Set<String> VISIBILITY = Set.of("public", "private", "protected", "internal");

    private final KotlinFile file;
    private final String code;
    private final KotlinBodies bodies;
    private final KotlinLosses losses;
    private final Nested nested;

    private final List<Ann> pending = new ArrayList<>();
    private final Set<String> modifiers = new HashSet<>();
    private List<Param> context = List.of();

    /** By depth, the offset of the property an accessor read there belongs to. */
    private final Map<Integer, Integer> properties = new HashMap<>();
    /** By that offset, the annotations read on the property's accessors, each with the target it stands for. */
    private final Map<Integer, List<Ann>> onAccessors = new HashMap<>();
    /** The same from an earlier walk, since an accessor comes after the property it is reported with. */
    private final Map<Integer, List<Ann>> knownOnAccessors;

    private KotlinDeclarationWalk(KotlinFile file, KotlinTypeNames names, List<String> findings, Nested nested,
                                  Map<Integer, List<Ann>> knownOnAccessors) {
        this.file = file;
        this.code = file.code();
        this.bodies = new KotlinBodies(code);
        this.losses = new KotlinLosses(file, names, findings);
        this.nested = nested;
        this.knownOnAccessors = knownOnAccessors;
    }

    /** Adds a finding for each declaration in {@code file} that loses guardrails. */
    static void report(KotlinFile file, KotlinTypeNames names, List<String> findings) {
        KotlinDeclarationWalk accessors =
            new KotlinDeclarationWalk(file, names, new ArrayList<>(), new Nested(), Map.of());
        accessors.run();
        new KotlinDeclarationWalk(file, names, findings, new Nested(), accessors.onAccessors).run();
    }

    /** Adds the classes {@code file} declares inside named classes to {@code nested}. */
    static void collectNested(KotlinFile file, Nested nested) {
        new KotlinDeclarationWalk(file, new KotlinTypeNames(Set.of(), Set.of()), new ArrayList<>(), nested, Map.of()).run();
    }

    private void run() {
        int i = 0;
        while (i < code.length()) {
            char c = code.charAt(i);
            if (c == '@') {
                i = Ann.read(code, i, pending);
            } else if (c == '`') {
                i = KotlinText.identifierEnd(code, i);   // a name, whatever keyword it spells
                forget();
            } else if (Character.isJavaIdentifierStart(c)) {
                i = word(i);
            } else {
                bodies.punctuation(c, i);
                if (!Character.isWhitespace(c)) {
                    forget();
                }
                i++;
            }
        }
    }

    /** Drops what was collected: the code just read binds no annotation or modifier before it. */
    private void forget() {
        pending.clear();
        modifiers.clear();
        context = List.of();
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
        if (!qualified && "context".equals(word)) {
            int after = contextParameters(end);
            if (after > end) {
                return after;
            }
        }
        if (!qualified && ("get".equals(word) || "set".equals(word))) {
            accessor(word, end);
        }
        if ("by".equals(word)) {
            bodies.delegated();
        }
        if (funInterface || KotlinDecl.MODIFIERS.contains(word)) {
            modifiers.add(word);
        } else {
            forget();
        }
        return end;
    }

    /**
     * Reads {@code context(a: A, b: B)}, whose keyword ends at {@code from}, when a declaration goes on
     * after it (#1349), and returns where that is; {@code from} for a call of something named context.
     */
    private int contextParameters(int from) {
        int open = KotlinText.skipWhitespace(code, from);
        int close = KotlinText.startsWith(code, open, '(') ? KotlinText.closing(code, open, '(', ')') : code.length();
        int next = KotlinText.skipWhitespace(code, close + 1);
        String word = KotlinText.wordAt(code, next);
        if (!KotlinText.startsWith(code, next, '@') && !isDeclarationKeyword(word)
                && !KotlinDecl.MODIFIERS.contains(word)) {
            return from;
        }
        context = Param.list(file, open, close);
        return close + 1;
    }

    /**
     * Keeps the annotations read before the {@code get} or {@code set} that ends at {@code from}, and
     * those on the setter's parameter, for the property above it (#1348): on an accessor they mean what
     * {@code @get:}, {@code @set:} and {@code @setparam:} mean on the property.
     */
    private void accessor(String word, int from) {
        Integer property = properties.get(bodies.depth());
        if (property == null) {
            return;
        }
        List<Ann> written = onAccessors.computeIfAbsent(property, offset -> new ArrayList<>());
        pending.forEach(a -> written.add(a.on(word)));
        int open = KotlinText.skipWhitespace(code, from);
        if ("set".equals(word) && KotlinText.startsWith(code, open, '(')) {
            List<Ann> onParameter = new ArrayList<>();
            int i = KotlinText.skipWhitespace(code, open + 1);
            while (KotlinText.startsWith(code, i, '@')) {
                i = KotlinText.skipWhitespace(code, Ann.read(code, i, onParameter));
            }
            onParameter.forEach(a -> written.add(a.on("setparam")));
        }
    }

    private static boolean isDeclarationKeyword(String word) {
        return switch (word) {
            case "fun", "val", "var", "constructor", "class", "interface", "object" -> true;
            default -> false;
        };
    }

    private int declaration(String keyword, int start, int end) {
        bodies.declaration(keyword, start);
        properties.keySet().removeIf(depth -> depth >= bodies.depth());
        KotlinDecl decl =
            new KotlinDecl(file, bodies.current(), List.copyOf(pending), Set.copyOf(modifiers), context, start);
        forget();
        return switch (keyword) {
            case "fun" -> function(decl, end);
            case "val", "var" -> property(decl, end);
            case "constructor" -> secondaryConstructor(decl, end);
            default -> type(decl, keyword, end);
        };
    }

    /**
     * Parses the class, interface or object whose keyword ends at {@code from}: records it when it is
     * nested, reports it when it is local, arms the scope its body would open, and returns where
     * scanning resumes.
     */
    private int type(KotlinDecl decl, String keyword, int from) {
        int nameAt = KotlinText.skipWhitespace(code, from);
        String written = KotlinText.wordAt(code, nameAt);
        String name = KotlinText.unquoted(written);
        Body body = bodyOf(decl, keyword, name);
        Scope opens =
            new Scope(body, name, decl.annotated(KotlinDecl.EXPOSE_BOXED, ""), decl.modifiers().contains("enum"));
        bodies.expect(opens);
        if (name.isEmpty()) {
            return from;
        }
        bodies.enclosingClasses().ifPresent(outer ->
            (body == Body.VALUE_CLASS ? nested.valueClasses() : nested.otherTypes())
                .add(file.qualify(outer + "." + name)));
        if (body == Body.LOCAL) {
            losses.localType(decl, keyword + " " + file.written(nameAt, written));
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
                p = KotlinText.skipWhitespace(code, Ann.read(code, p, annotations));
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
            losses.constructor(new KotlinDecl(file, scope, List.copyOf(annotations), Set.copyOf(visibility), List.of(), constructorAt),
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
            losses.constructor(decl, open, close, false);
        }
        return close + 1;
    }

    /**
     * Parses the function whose {@code fun} keyword ends at {@code from}, records a finding when it
     * loses guardrails, and returns where scanning resumes.
     */
    private int function(KotlinDecl decl, int from) {
        int headerAt = KotlinText.afterAnnotations(code, KotlinText.afterTypeParameters(code, from));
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
        int nameAt = KotlinText.skipWhitespace(code, headerAt + dot + 1);
        losses.function(decl, file.written(nameAt, name), receiver(header, dot), open, close);
        return close + 1;
    }

    /** The type an extension names before its last dot at {@code dot}, or empty without one. */
    private static String receiver(String header, int dot) {
        return dot < 0 ? "" : header.substring(0, dot);
    }

    /**
     * Parses the property whose {@code val}/{@code var} keyword ends at {@code from}, reports the
     * accessor guardrails kapt drops, and returns where scanning resumes.
     */
    private int property(KotlinDecl decl, int from) {
        int headerAt = KotlinText.afterAnnotations(code, KotlinText.afterTypeParameters(code, from));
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
        properties.put(bodies.depth(), decl.offset());
        losses.property(decl.with(knownOnAccessors.getOrDefault(decl.offset(), List.of())),
            file.written(end - name.length(), name), receiver(header, dot), end);
        return end;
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
            } else if (Character.isJavaIdentifierPart(c) || ".?`".indexOf(c) >= 0) {
                i++;
            } else {
                break;
            }
        }
        return Math.min(i, code.length());
    }
}
