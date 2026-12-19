package se.deversity.vibetags.cli;

import se.deversity.vibetags.cli.KotlinDecl.Body;
import se.deversity.vibetags.cli.KotlinDecl.Scope;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

/**
 * The bodies a walk over one Kotlin file is in. A class header arms the scope its opening brace
 * pushes; any other brace opens a body whose declarations are not reported.
 */
final class KotlinBodies {

    /** What can follow the lambda of {@code class A : B by c { 1 }}, and never a class body. */
    private static final String AFTER_LAMBDA = "{,.([?!";
    private static final Scope OTHER_SCOPE = new Scope(Body.OTHER, "", false, false);
    private static final Scope ENUM_ENTRY_SCOPE = new Scope(Body.LOCAL, "", false, false);

    private final String code;

    /** The open bodies, innermost first. */
    private final Deque<Scope> scopes = new ArrayDeque<>();
    /** Per open body: whether it is an enum class body still in its entry list, before the ';'. */
    private final Deque<Boolean> entryLists = new ArrayDeque<>();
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

    KotlinBodies(String code) {
        this.code = code;
        scopes.push(new Scope(Body.TOP, "", false, false));
        entryLists.push(false);
    }

    /** The body the walk is in. */
    Scope current() {
        return scopes.element();
    }

    /** How many bodies the walk is inside, the file itself included. */
    int depth() {
        return scopes.size();
    }

    /** A class header was read: the next brace at this depth opens {@code opens}. */
    void expect(Scope opens) {
        headers.push(new Header(opens, parens, scopes.size(), false));
    }

    /** The word {@code by} was read: a header it stands in is delegated. */
    void delegated() {
        if (inHeader()) {
            Header header = headers.pop();
            headers.push(new Header(header.opens(), header.parens(), header.bodies(), true));
        }
    }

    /** A declaration starts with {@code keyword} at {@code start}, so the last class header had no body. */
    void declaration(String keyword, int start) {
        if (!isDelegateObject(keyword, start)) {
            endHeaders(parens);
        }
    }

    /** The character {@code c} at {@code at}, when it is none a word or an annotation starts with. */
    void punctuation(char c, int at) {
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
     * The dotted names of the classes around the current position, outermost first
     * ({@code Outer.Mid}), or empty at top level and inside any body without a class name: a
     * companion, an object expression, a function body.
     */
    Optional<String> enclosingClasses() {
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
}
