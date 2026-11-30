package se.deversity.vibetags.processor.internal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.AnnotationValue;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Name;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeMirror;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The source file a top-level type is said to be written in, extension included, which is what a
 * glob for its code has to name (#939). Under kapt and Groovy's stub generation javac reads a
 * generated {@code .java} stub, so the stub's markers decide the language: kapt's
 * {@code @kotlin.Metadata} (its {@code k} says a file facade), Groovy's {@code GroovyObject} or
 * {@code @groovy.transform.Trait}. Until this test the rules were reached only through whole
 * Kotlin and Groovy builds; each case here asserts the exact name. Written against
 * {@code ElementNaming.sourceFileName} before the rules moved to {@link SourceFileName}.
 */
@DisplayName("The source file name of a top-level type")
class SourceFileNameTest {

    static Stream<Arguments> names() {
        return Stream.of(
            Arguments.of("a Java type, nothing recorded", java("Ledger"), null, "Ledger.java"),
            Arguments.of("a Java type in a file of another name", java("Ledger"), "Books.java", "Books.java"),
            Arguments.of("a Java type with an unrelated interface", type("Ledger", List.of(), List.of("java.io.Serializable")),
                null, "Ledger.java"),
            Arguments.of("a Java type with an unrelated annotation", type("Ledger", List.of(mirror("java.lang.Deprecated", null)),
                List.of()), null, "Ledger.java"),
            Arguments.of("a Kotlin class, its .kt file recorded", kotlin("Ledger", 1), "Billing.kt", "Billing.kt"),
            Arguments.of("a Kotlin class, only its stub recorded", kotlin("Ledger", 1), "Ledger.java", "Ledger.kt"),
            Arguments.of("a Kotlin class, nothing recorded", kotlin("Ledger", 1), null, "Ledger.kt"),
            Arguments.of("Kotlin metadata with no kind", kotlin("Ledger", null), null, "Ledger.kt"),
            Arguments.of("Kotlin metadata whose kind is not a number", type("Ledger",
                List.of(mirror("kotlin.Metadata", "two")), List.of()), null, "Ledger.kt"),
            Arguments.of("a file facade drops its Kt", kotlin("BillingKt", 2), null, "Billing.kt"),
            Arguments.of("a file facade renamed by @file:JvmName", kotlin("Billing", 2), null, "Billing.kt"),
            Arguments.of("a file facade named only Kt", kotlin("Kt", 2), null, "Kt.kt"),
            Arguments.of("a file facade, its .kt file recorded", kotlin("BillingKt", 2), "billing-utils.kt", "billing-utils.kt"),
            Arguments.of("a class named like a facade keeps its Kt", kotlin("BillingKt", 1), null, "BillingKt.kt"),
            Arguments.of("a multi-file class facade", kotlin("Utils", 4), null, "Utils.kt"),
            Arguments.of("a Groovy class, nothing recorded", groovyClass("Ledger"), null, "Ledger.groovy"),
            Arguments.of("a Groovy class, only its stub recorded", groovyClass("Ledger"), "Ledger.java", "Ledger.groovy"),
            Arguments.of("a Groovy class, its .groovy file recorded", groovyClass("Ledger"), "books.groovy", "books.groovy"),
            Arguments.of("a Groovy trait", type("Auditable", List.of(mirror("groovy.transform.Trait", null)), List.of()),
                null, "Auditable.groovy"),
            Arguments.of("Kotlin metadata wins over a Groovy marker", type("Odd", List.of(mirror("kotlin.Metadata", 1)),
                List.of("groovy.lang.GroovyObject")), null, "Odd.kt"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void names(String shape, TypeElement type, String recorded, String expected) {
        assertEquals(expected, SourceFileName.of(type, recorded), shape);
    }

    @Test
    void onlyKotlinMetadataMarksAKaptStub() {
        assertTrue(SourceFileName.isKotlinStub(kotlin("Ledger", 1)));
        assertTrue(SourceFileName.isKotlinStub(kotlin("BillingKt", 2)));
        assertTrue(SourceFileName.isKotlinStub(kotlin("Ledger", null)));
        assertFalse(SourceFileName.isKotlinStub(java("Ledger")));
        assertFalse(SourceFileName.isKotlinStub(groovyClass("Ledger")));
    }

    // ---------------------------------------------------------------- fixtures

    /** A {@link Name} that answers {@code contentEquals} and {@code toString} like its text. */
    private record TextName(String text) implements Name {
        @Override public boolean contentEquals(CharSequence cs) { return text.contentEquals(cs); }
        @Override public int length() { return text.length(); }
        @Override public char charAt(int index) { return text.charAt(index); }
        @Override public CharSequence subSequence(int start, int end) { return text.subSequence(start, end); }
        @Override public String toString() { return text; }
    }

    private static TypeElement java(String name) {
        return type(name, List.of(), List.of());
    }

    private static TypeElement kotlin(String name, Object kind) {
        return type(name, List.of(mirror("kotlin.Metadata", kind)), List.of());
    }

    private static TypeElement groovyClass(String name) {
        return type(name, List.of(), List.of("groovy.lang.GroovyObject"));
    }

    private static TypeElement type(String simpleName, List<AnnotationMirror> mirrors, List<String> interfaces) {
        TypeElement type = named(simpleName);
        List<TypeMirror> declared = new ArrayList<>();
        for (String iface : interfaces) {
            DeclaredType t = mock(DeclaredType.class);
            TypeElement e = named(iface);
            doReturn(e).when(t).asElement();
            declared.add(t);
        }
        doReturn(mirrors).when(type).getAnnotationMirrors();
        doReturn(declared).when(type).getInterfaces();
        return type;
    }

    private static TypeElement named(String qualifiedName) {
        TypeElement type = mock(TypeElement.class);
        String simple = qualifiedName.substring(qualifiedName.lastIndexOf('.') + 1);
        when(type.getSimpleName()).thenReturn(new TextName(simple));
        when(type.getQualifiedName()).thenReturn(new TextName(qualifiedName));
        return type;
    }

    /** An annotation of type {@code annotation}, with {@code k = kind} when kind is not null. */
    private static AnnotationMirror mirror(String annotation, Object kind) {
        AnnotationMirror mirror = mock(AnnotationMirror.class);
        DeclaredType type = mock(DeclaredType.class);
        doReturn(named(annotation)).when(type).asElement();
        when(mirror.getAnnotationType()).thenReturn(type);
        Map<ExecutableElement, AnnotationValue> values = new LinkedHashMap<>();
        // An attribute before k, so the loop has to look past it.
        ExecutableElement mv = mock(ExecutableElement.class);
        when(mv.getSimpleName()).thenReturn(new TextName("mv"));
        AnnotationValue mvValue = mock(AnnotationValue.class);
        when(mvValue.getValue()).thenReturn(List.of());
        values.put(mv, mvValue);
        if (kind != null) {
            ExecutableElement k = mock(ExecutableElement.class);
            when(k.getSimpleName()).thenReturn(new TextName("k"));
            AnnotationValue value = mock(AnnotationValue.class);
            when(value.getValue()).thenReturn(kind);
            values.put(k, value);
        }
        doReturn(values).when(mirror).getElementValues();
        return mirror;
    }
}
