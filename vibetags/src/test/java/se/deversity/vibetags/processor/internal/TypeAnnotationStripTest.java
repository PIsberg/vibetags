package se.deversity.vibetags.processor.internal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Name;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The last resort of an element's identity: a parameter type with no structural route (an
 * intersection, a kind a newer language adds) is rendered with {@code toString()} and its
 * annotations are taken back off by a hand-written scan. A character too many leaks an annotation
 * into {@code .vibetags-locks} and a rule filename; a character too few drops part of the type.
 * Every case asserts the exact result, through the public {@code elementPath} (written before the
 * scan moved to {@code TypeAnnotationText}) and directly.
 */
@DisplayName("Stripping annotations from a type rendered by toString()")
class TypeAnnotationStripTest {

    static Stream<Arguments> renderings() {
        return Stream.of(
            Arguments.of("no annotation", "java.lang.String", "java.lang.String"),
            Arguments.of("a leading annotation", "@a.B java.lang.String", "java.lang.String"),
            Arguments.of("an annotation after the package", "java.lang.@a.B String", "java.lang.String"),
            Arguments.of("an annotated type argument", "java.util.List<@a.B java.lang.String>", "java.util.List<java.lang.String>"),
            Arguments.of("two annotations", "@a.B @c.D java.lang.String", "java.lang.String"),
            Arguments.of("an argument list", "@a.B(1) T", "T"),
            Arguments.of("nested parentheses", "@a.B(x = (1 + (2))) T", "T"),
            Arguments.of("a ) in a string", "@a.B(\")\") T", "T"),
            Arguments.of("an escaped quote before a ) in a string", "@a.B(\"\\\")\") T", "T"),
            Arguments.of("a ) in a char", "@a.B(')') T", "T"),
            Arguments.of("an escaped quote in a char", "@a.B('\\'') T", "T"),
            Arguments.of("an @ in a string", "@a.B(value = \"@c.D \") T", "T"),
            Arguments.of("a nested annotation", "@a.B({@c.D(\"x)y\"), @c.D}) T", "T"),
            Arguments.of("several whitespace characters after it", "@a.B\t\n T", "T"),
            Arguments.of("no whitespace after the arguments", "@a.B(1)T", "T"),
            Arguments.of("digits and underscores in the name", "@a.b_2.C_3 T", "T"),
            Arguments.of("an intersection", "java.lang.Object&@a.B java.io.Serializable", "java.lang.Object&java.io.Serializable"),
            Arguments.of("the space before an annotation is kept", "java.lang.String @a.B []", "java.lang.String []"),
            Arguments.of("a bare @", "@ T", "T"),
            Arguments.of("a trailing @", "T@", "T"),
            Arguments.of("an unterminated argument list runs to the end", "T @a.B(x", "T "),
            Arguments.of("an unterminated string runs to the end", "T @a.B(\"x) U", "T "),
            Arguments.of("an escape as the last character", "T @a.B(\"\\", "T "),
            // #1254: every Java identifier character belongs to the name, not only letters and digits.
            Arguments.of("a $ in the name", "@a.Outer$Inner T", "T"),
            Arguments.of("a currency sign in the name", "@a.Pound" + (char) 0xA3 + " T", "T"),
            Arguments.of("a connector character in the name", "@a.Tie" + (char) 0x203F + "Up T", "T"),
            Arguments.of("a $ in the name before the arguments", "@a.Outer$Inner(1) java.lang.String", "java.lang.String"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("renderings")
    @DisplayName("through elementPath")
    void throughElementPath(String description, String rendered, String expected) {
        assertEquals("com.example.Host.validate(" + expected + ")", ElementNaming.elementPath(methodTaking(rendered)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("renderings")
    @DisplayName("directly")
    void directly(String description, String rendered, String expected) {
        assertEquals(expected, TypeAnnotationText.strip(rendered));
    }

    /** {@code com.example.Host.validate(X)}, with X a type that only {@code toString()} can render. */
    private static ExecutableElement methodTaking(String rendered) {
        Element host = mock(Element.class);
        when(host.toString()).thenReturn("com.example.Host");
        Name name = mock(Name.class);
        when(name.toString()).thenReturn("validate");
        TypeMirror type = mock(TypeMirror.class);
        when(type.getKind()).thenReturn(TypeKind.OTHER);
        when(type.toString()).thenReturn(rendered);
        VariableElement parameter = mock(VariableElement.class);
        when(parameter.asType()).thenReturn(type);
        ExecutableElement method = mock(ExecutableElement.class);
        when(method.getKind()).thenReturn(ElementKind.METHOD);
        when(method.getSimpleName()).thenReturn(name);
        when(method.getEnclosingElement()).thenReturn(host);
        doReturn(List.of()).when(method).getTypeParameters();
        doReturn(List.of(parameter)).when(method).getParameters();
        when(method.isVarArgs()).thenReturn(false);
        return method;
    }
}
