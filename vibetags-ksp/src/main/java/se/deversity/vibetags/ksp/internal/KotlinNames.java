package se.deversity.vibetags.ksp.internal;

import com.google.devtools.ksp.symbol.KSDeclaration;
import com.google.devtools.ksp.symbol.KSName;
import org.jspecify.annotations.Nullable;

import javax.lang.model.type.TypeKind;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What Kotlin's built-in types are called in Java, by qualified name. */
final class KotlinNames {

    static final String OBJECT = "java.lang.Object";

    private static final Map<String, TypeKind> PRIMITIVES = Map.of(
        "kotlin.Int", TypeKind.INT, "kotlin.Long", TypeKind.LONG, "kotlin.Short", TypeKind.SHORT,
        "kotlin.Byte", TypeKind.BYTE, "kotlin.Char", TypeKind.CHAR, "kotlin.Boolean", TypeKind.BOOLEAN,
        "kotlin.Float", TypeKind.FLOAT, "kotlin.Double", TypeKind.DOUBLE);

    private static final Map<String, TypeKind> PRIMITIVE_ARRAYS = Map.of(
        "kotlin.IntArray", TypeKind.INT, "kotlin.LongArray", TypeKind.LONG,
        "kotlin.ShortArray", TypeKind.SHORT, "kotlin.ByteArray", TypeKind.BYTE,
        "kotlin.CharArray", TypeKind.CHAR, "kotlin.BooleanArray", TypeKind.BOOLEAN,
        "kotlin.FloatArray", TypeKind.FLOAT, "kotlin.DoubleArray", TypeKind.DOUBLE);

    private static final Map<String, String> JAVA_NAMES = javaNames();

    private KotlinNames() {
    }

    private static Map<String, String> javaNames() {
        Map<String, String> names = new HashMap<>();
        names.put("kotlin.Any", OBJECT);
        names.put("kotlin.String", "java.lang.String");
        names.put("kotlin.CharSequence", "java.lang.CharSequence");
        names.put("kotlin.Number", "java.lang.Number");
        names.put("kotlin.Throwable", "java.lang.Throwable");
        names.put("kotlin.Comparable", "java.lang.Comparable");
        names.put("kotlin.Enum", "java.lang.Enum");
        names.put("kotlin.Annotation", "java.lang.annotation.Annotation");
        names.put("kotlin.Cloneable", "java.lang.Cloneable");
        names.put("kotlin.Nothing", "java.lang.Void");
        names.put("kotlin.Int", "java.lang.Integer");
        names.put("kotlin.Long", "java.lang.Long");
        names.put("kotlin.Short", "java.lang.Short");
        names.put("kotlin.Byte", "java.lang.Byte");
        names.put("kotlin.Char", "java.lang.Character");
        names.put("kotlin.Boolean", "java.lang.Boolean");
        names.put("kotlin.Float", "java.lang.Float");
        names.put("kotlin.Double", "java.lang.Double");
        for (String mutable : List.of("", "Mutable")) {
            names.put("kotlin.collections." + mutable + "Iterable", "java.lang.Iterable");
            names.put("kotlin.collections." + mutable + "Iterator", "java.util.Iterator");
            names.put("kotlin.collections." + mutable + "Collection", "java.util.Collection");
            names.put("kotlin.collections." + mutable + "List", "java.util.List");
            names.put("kotlin.collections." + mutable + "Set", "java.util.Set");
            names.put("kotlin.collections." + mutable + "Map", "java.util.Map");
            names.put("kotlin.collections." + mutable + "ListIterator", "java.util.ListIterator");
        }
        names.put("kotlin.collections.Map.Entry", "java.util.Map.Entry");
        names.put("kotlin.collections.MutableMap.MutableEntry", "java.util.Map.Entry");
        return Map.copyOf(names);
    }

    /** The Java name kapt uses for a Kotlin class: its mapped Java type, or the name unchanged. */
    static String javaName(String kotlinQualifiedName) {
        return JAVA_NAMES.getOrDefault(kotlinQualifiedName, kotlinQualifiedName);
    }

    /** The qualified name of a declaration, or its simple name when it has none. */
    static String qualifiedName(KSDeclaration declaration) {
        KSName name = declaration.getQualifiedName();
        return name != null ? name.asString() : declaration.getSimpleName().asString();
    }

    /** The Java primitive a non-null use of this Kotlin class becomes, or null for any other class. */
    static @Nullable TypeKind primitive(String kotlinQualifiedName) {
        return PRIMITIVES.get(kotlinQualifiedName);
    }

    /** The component of the Java array this Kotlin class becomes, or null when it is no primitive array. */
    static @Nullable TypeKind primitiveArray(String kotlinQualifiedName) {
        return PRIMITIVE_ARRAYS.get(kotlinQualifiedName);
    }
}
