package se.deversity.vibetags.cli;

import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The type names a scan can resolve, all qualified: the value classes (declared in the sources, read
 * from class files, and the standard library's) and every type the sources declare.
 */
record KotlinTypeNames(Set<String> valueClasses, Set<String> declaredTypes) {

    private static final Pattern TYPE_HEAD = Pattern.compile("^[\\w.]+");

    /** The value class a written type names in {@code file}, or empty when it names none known. */
    Optional<String> valueClassIn(KotlinFile file, String type) {
        return typeHead(type).flatMap(head -> resolve(file, head));
    }

    /**
     * The name a type starts with, or empty for a parenthesised type such as a function type, which
     * is not a value class. A function type with a receiver ({@code AccountId.() -> Unit}) yields a
     * head ending in a dot, which resolves to nothing.
     */
    private static Optional<String> typeHead(String type) {
        String t = type.strip();
        if (t.startsWith("(")) {
            return Optional.empty();
        }
        Matcher m = TYPE_HEAD.matcher(t);
        return m.find() ? Optional.of(m.group()) : Optional.empty();
    }

    /**
     * Resolves a written type name to a known value class, in Kotlin's order: an explicit import of
     * its first segment, the file's own package, then, for a dotted name, the name as written or
     * completed by the package or a star import, and for a simple name a star import or the default
     * {@code kotlin.*} import. {@code Outer.Id} resolves through {@code Outer} (#714). A name that
     * resolves to anything else, or does not resolve, is empty.
     */
    private Optional<String> resolve(KotlinFile file, String head) {
        Optional<String> resolved;
        int dot = head.indexOf('.');
        String first = dot < 0 ? head : head.substring(0, dot);
        String imported = file.explicitImports().get(first);
        String samePackage = file.qualify(head);
        if (imported != null) {
            resolved = Optional.of(imported + head.substring(first.length()));
        } else if (declaredTypes.contains(file.qualify(first))) {
            resolved = Optional.of(samePackage);
        } else if (dot >= 0) {
            // As written (com.acme.Outer.Id), or an outer class the sources do not declare: one read
            // from --classpath in the same package or under a star import.
            resolved = Stream.concat(Stream.of(head, samePackage), file.starImports().stream().map(star -> star + "." + head))
                .filter(valueClasses::contains)
                .findFirst();
        } else {
            resolved = file.starImports().stream()
                .map(star -> star + "." + head)
                .filter(c -> declaredTypes.contains(c) || KotlinValueClassScan.STDLIB_VALUE_CLASSES.contains(c))
                .findFirst()
                .or(() -> Optional.of("kotlin." + head));
        }
        return resolved.filter(valueClasses::contains);
    }
}
