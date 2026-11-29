package se.deversity.vibetags.processor.internal;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.annotation.processing.SupportedAnnotationTypes;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.TypeElement;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.io.IOException;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A type-use annotation, wherever javac lets one stand in a member's signature, stays out of the
 * element's identity.
 *
 * <p>{@code ElementNamingFormatParityTest} pins the unannotated shapes against javac's own
 * rendering and checks one annotated declared type and one annotated type variable. This covers
 * the rest of the positions: an array's component and its dimension, a varargs tail, a nested
 * type's simple name, a wildcard bound, a type argument, a primitive, a type nested in a
 * parameterised outer type, and an annotation whose argument holds a {@code )} and a quote. The
 * identity is what {@code .vibetags-locks} records and what {@code granularQName} turns into a
 * rule filename, so adding a {@code @Nullable} in any of these places must not move it. Every
 * expected value is written out, and for each the test also checks that javac's own rendering
 * does carry the annotation, so a case cannot pass because the fixture lost it.
 *
 * <p>Written before the signature rendering moved out of {@code ElementNaming} into
 * {@code JavacSignature}, and green on both sides of the move.
 */
@DisplayName("Type-use annotations stay out of an element's identity in every position")
class ElementNamingTypeUseAnnotationTest {

    private static final String FIXTURE = """
        package fixture;

        import java.lang.annotation.ElementType;
        import java.lang.annotation.Target;
        import java.util.List;
        import java.util.Map;

        public class Typed {
            @Target(ElementType.TYPE_USE)
            public @interface Tag {
                String value() default "";
            }

            public Typed(@Tag String s) {}

            public void arrayComponent(@Tag String[] a) {}
            public void arrayDimension(String @Tag [] a, int @Tag [] @Tag [] b) {}
            public void varargsComponent(@Tag String... rest) {}
            public void varargsDimension(int first, String @Tag ... rest) {}
            public void nestedName(Typed.@Tag Inner inner) {}
            public void qualifiedName(java.lang.@Tag String s) {}
            public void wildcardBounds(List<? extends @Tag Number> a, List<? super @Tag Integer> b) {}
            public void unboundedWildcard(List<@Tag ?> a) {}
            public void typeArguments(Map<@Tag String, @Tag("x)y\\"z") List<@Tag Integer>> m) {}
            public void primitive(@Tag int a, @Tag("(") long b) {}
            public <@Tag T> void declaredTypeParameter(@Tag T t, List<@Tag T> ts) {}
            public void outerArguments(Outer<@Tag String>.@Tag Inner<@Tag Integer> x) {}
            public void grandOuter(Outer<String>.Middle.Leaf.Tip x) {}

            public static class Inner {}

            public static class Outer<T> {
                public class Inner<U> {}
                public class Middle {
                    public class Leaf {
                        public class Tip {}
                    }
                }
            }
        }
        """;

    /** Each method's (and the constructor's) javac rendering and derived identity, by simple name. */
    private static final Map<String, String[]> RENDERINGS = new LinkedHashMap<>();

    @BeforeAll
    static void compileFixture() throws IOException {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        assertNotNull(compiler, "no system java compiler; this test compares against javac");
        try (StandardJavaFileManager files = compiler.getStandardFileManager(null, null, null)) {
            JavaFileObject source = new SimpleJavaFileObject(
                URI.create("string:///fixture/Typed.java"), JavaFileObject.Kind.SOURCE) {
                @Override
                public CharSequence getCharContent(boolean ignoreEncodingErrors) {
                    return FIXTURE;
                }
            };
            JavaCompiler.CompilationTask task = compiler.getTask(
                null, files, null, List.of("-proc:only"), null, List.of(source));
            task.setProcessors(List.of(new Collector()));
            assertTrue(task.call(), "the fixture failed to compile");
        }
        assertTrue(RENDERINGS.size() >= 14, "the fixture lost members: " + RENDERINGS.keySet());
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
        Typed                 | fixture.Typed.Typed(java.lang.String)
        arrayComponent        | fixture.Typed.arrayComponent(java.lang.String[])
        arrayDimension        | fixture.Typed.arrayDimension(java.lang.String[],int[][])
        varargsComponent      | fixture.Typed.varargsComponent(java.lang.String...)
        varargsDimension      | fixture.Typed.varargsDimension(int,java.lang.String...)
        nestedName            | fixture.Typed.nestedName(fixture.Typed.Inner)
        qualifiedName         | fixture.Typed.qualifiedName(java.lang.String)
        wildcardBounds        | fixture.Typed.wildcardBounds(java.util.List<? extends java.lang.Number>,java.util.List<? super java.lang.Integer>)
        unboundedWildcard     | fixture.Typed.unboundedWildcard(java.util.List<?>)
        typeArguments         | fixture.Typed.typeArguments(java.util.Map<java.lang.String,java.util.List<java.lang.Integer>>)
        primitive             | fixture.Typed.primitive(int,long)
        declaredTypeParameter | fixture.Typed.<T>declaredTypeParameter(T,java.util.List<T>)
        outerArguments        | fixture.Typed.outerArguments(fixture.Typed.Outer<java.lang.String>.Inner<java.lang.Integer>)
        """)
    @DisplayName("the identity is the signature with every annotation left out")
    void theIdentityLeavesTheAnnotationOut(String member, String expected) {
        String[] rendering = RENDERINGS.get(member);
        assertNotNull(rendering, "no member " + member + " in " + RENDERINGS.keySet());
        assertTrue(rendering[0].contains("@fixture.Typed.Tag"),
            "javac no longer renders the annotation on " + member + ", so this case checks nothing: "
                + rendering[0]);
        assertEquals(expected, rendering[1]);
    }

    /**
     * Not an annotation case: a type three levels inside a parameterised one, where neither level
     * between has arguments of its own. javac still writes the outer arguments, so the derivation
     * has to look past every level in between, not only the nearest. Compared with javac's
     * rendering itself.
     */
    @Test
    @DisplayName("a type three levels inside a parameterised type keeps the outer arguments, as javac does")
    void aTypeThreeLevelsInsideAParameterisedOneKeepsTheOuterArguments() {
        String[] rendering = RENDERINGS.get("grandOuter");
        assertEquals("fixture.Typed.grandOuter(fixture.Typed.Outer<java.lang.String>.Middle.Leaf.Tip)", rendering[0]);
        assertEquals(rendering[0], rendering[1]);
    }

    @Test
    @DisplayName("the rule filename stem of an annotated member is the unannotated one's")
    void theGranularStemIgnoresTheAnnotation() {
        assertEquals("fixture-Typed-typeArguments-java-util-Map-java-lang-String-java-util-List-java-lang-Integer---",
            ElementNaming.granularQName(RENDERINGS.get("typeArguments")[1]));
    }

    @Test
    @DisplayName("the path is the enclosing type and the signature, for every member")
    void thePathIsTheOwnerAndTheSignature() {
        RENDERINGS.forEach((member, rendering) ->
            assertEquals("fixture.Typed." + rendering[3], rendering[1], member));
    }

    @Test
    @DisplayName("the display name drops the annotation the same way")
    void theDisplayNameIgnoresTheAnnotation() {
        assertEquals("Typed.varargsDimension(int,java.lang.String...)", RENDERINGS.get("varargsDimension")[2]);
        assertEquals("Typed.<T>declaredTypeParameter(T,java.util.List<T>)",
            RENDERINGS.get("declaredTypeParameter")[2]);
    }

    /** Records javac's rendering, the derived path, the display name and the signature of every executable member. */
    @SupportedAnnotationTypes("*")
    private static final class Collector extends AbstractProcessor {
        @Override
        public SourceVersion getSupportedSourceVersion() {
            return SourceVersion.latestSupported();
        }

        @Override
        public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment round) {
            for (Element root : round.getRootElements()) {
                for (Element member : root.getEnclosedElements()) {
                    ElementKind kind = member.getKind();
                    if (kind == ElementKind.METHOD || kind == ElementKind.CONSTRUCTOR) {
                        String key = kind == ElementKind.CONSTRUCTOR ? "Typed" : member.getSimpleName().toString();
                        RENDERINGS.put(key, new String[] {
                            root + "." + member, ElementNaming.elementPath(member),
                            ElementNaming.elementDisplayName(member), JavacSignature.of(member)});
                    }
                }
            }
            return false;
        }
    }
}
