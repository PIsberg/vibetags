package se.deversity.vibetags.cli;

import se.deversity.vibetags.cli.KotlinDecl.Body;
import se.deversity.vibetags.cli.KotlinDecl.Scope;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Which body the Kotlin scan is in, driven without the scan: {@link KotlinValueClassScanTest} covers
 * what Kotlin can write, and these cases hold the rules that its findings do not tell apart.
 */
class KotlinBodiesTest {

    private static final Scope A = new Scope(Body.CLASS, "A", false, false);

    private static void open(KotlinBodies bodies, Body body, String name) {
        bodies.expect(new Scope(body, name, false, false));
        bodies.punctuation('{', 0);
    }

    private static void close(KotlinBodies bodies) {
        bodies.punctuation('}', 0);
    }

    @Test
    void classesAreNamedOutermostFirst_andNotThroughABodyWithoutAClassName() {
        KotlinBodies bodies = new KotlinBodies("{");
        assertEquals(Optional.empty(), bodies.enclosingClasses());
        open(bodies, Body.CLASS, "A");
        assertEquals(Optional.of("A"), bodies.enclosingClasses());
        open(bodies, Body.INTERFACE, "B");
        assertEquals(Optional.of("A.B"), bodies.enclosingClasses());
        for (Body unnamed : new Body[]{Body.OTHER, Body.LOCAL}) {
            open(bodies, unnamed, "C");
            assertEquals(Optional.empty(), bodies.enclosingClasses(), unnamed.name());
            close(bodies);
        }
        bodies.punctuation('{', 0);   // a function body, or any other brace
        assertEquals(Optional.empty(), bodies.enclosingClasses());
        close(bodies);
        assertEquals(Optional.of("A.B"), bodies.enclosingClasses());
        close(bodies);
        close(bodies);
        assertEquals(Optional.empty(), bodies.enclosingClasses());
    }

    /** Source cut off or pasted wrong can close more bodies than it opens. */
    @Test
    void theFileItselfIsNeverLeft() {
        KotlinBodies bodies = new KotlinBodies("}}");
        close(bodies);
        close(bodies);
        assertEquals(Body.TOP, bodies.current().body());
    }

    /** {@code class A : B(...) by c}: only a {@code by} at the header's own depth delegates the header. */
    @Test
    void aByInsideTheSupertypesArgumentsDoesNotDelegateTheHeader() {
        String code = "( by x ) { } (";
        KotlinBodies inside = new KotlinBodies(code);
        inside.expect(A);
        inside.punctuation('(', 0);
        inside.delegated();
        inside.punctuation(')', code.indexOf(')'));
        inside.punctuation('{', code.indexOf('{'));
        assertSame(A, inside.current());

        KotlinBodies atTheHeader = new KotlinBodies(code);
        atTheHeader.expect(A);
        atTheHeader.delegated();
        atTheHeader.punctuation('{', code.indexOf('{'));
        assertEquals(Body.OTHER, atTheHeader.current().body());   // the delegate's lambda
    }

    /** {@code by object : B { }} is part of the header; an object on its own ends it. */
    @Test
    void onlyAnObjectRightAfterByKeepsTheHeaderOpen() {
        String delegate = "by object { } }";
        KotlinBodies kept = new KotlinBodies(delegate);
        kept.expect(A);
        kept.delegated();
        kept.declaration("object", delegate.indexOf("object"));
        kept.punctuation('{', delegate.indexOf('{'));
        assertSame(A, kept.current());

        String separate = "by b object { } }";
        KotlinBodies ended = new KotlinBodies(separate);
        ended.expect(A);
        ended.delegated();
        ended.declaration("object", separate.indexOf("object"));
        ended.punctuation('{', separate.indexOf('{'));
        assertEquals(Body.OTHER, ended.current().body());
    }
}
