package se.deversity.vibetags.cli;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds {@code @AI*} guardrails on Kotlin declarations that kapt leaves out of its Java stubs.
 *
 * <p>A function that takes a value class gets a mangled JVM name ({@code balanceFor-oKSF6Yo}), and
 * kapt omits every such declaration from the stub it hands to annotation processors, so a guardrail
 * on it or on one of its parameters generates nothing and logs nothing
 * (<a href="https://github.com/PIsberg/vibetags/issues/681">#681</a>). The processor cannot warn:
 * the declaration is not in what it sees, and the stub's {@code @kotlin.Metadata} does not record
 * {@code SOURCE}-retention annotations. Doctor can read the {@code .kt} files, so it reports them
 * instead (<a href="https://github.com/PIsberg/vibetags/issues/688">#688</a>).
 *
 * <p>Every rule below reports a shape that a real kapt build on Kotlin 2.4.10 showed to be lost, and
 * every shape that build showed to be kept, or never built, stays silent
 * (<a href="https://github.com/PIsberg/vibetags/issues/692">#692</a>; the table is in
 * {@code docs/JVM-LANGUAGES.md}):
 * <ul>
 *   <li>Top level: a function with a value class as a parameter or extension receiver, and a
 *       property's {@code @set:} or {@code @setparam:} guardrail, or its {@code @get:} when the
 *       property's extension receiver is a value class. A top-level return type does not mangle, so
 *       {@code fun makeId(): AccountId} and {@code @get:} on {@code val String.asId: AccountId}
 *       are kept.</li>
 *   <li>Members of a class, object, companion or interface: a value class as a parameter, receiver
 *       or return type, suspend included; a property's {@code @get:}, {@code @set:} or
 *       {@code @setparam:}, extension properties included; a constructor (primary or secondary)
 *       taking one, and an {@code @param:} guardrail on such a constructor's {@code val}.</li>
 *   <li>Directly inside a value class: every function and {@code @get:} property that is not an
 *       override, and every constructor, primary or secondary, whatever its signature, because they
 *       compile to static {@code -impl} functions; every suspend function; and an override only when
 *       its own signature uses a value class, since an override keeps an instance bridge
 *       ({@code toString()} was kept).</li>
 *   <li>Every guardrail in an anonymous object, an enum entry's body or a local class, and on the
 *       local class itself: kapt's stubs carry none of them, whatever their signature
 *       (<a href="https://github.com/PIsberg/vibetags/issues/713">#713</a>).</li>
 *   <li>A context parameter counts like any other parameter
 *       (<a href="https://github.com/PIsberg/vibetags/issues/1349">#1349</a>), and an annotation on an
 *       accessor like one on the property with that use-site target
 *       (<a href="https://github.com/PIsberg/vibetags/issues/1348">#1348</a>).</li>
 *   <li>{@code @JvmName} (or {@code @get:}/{@code @set:JvmName}) and {@code @JvmExposeBoxed} on the
 *       declaration keep it. {@code @JvmExposeBoxed} on a class, or {@code -Xjvm-expose-boxed} on
 *       the module ({@link Source#exposeBoxedModule()}), keeps what they expose; what they do not
 *       expose is still reported: suspend functions, open, abstract and interface members, a value
 *       class's secondary constructors, members of a class nested inside the annotated one, and
 *       every local declaration above.</li>
 * </ul>
 *
 * <p>This is a heuristic over source text, not a compiler, so a doubt produces a miss rather than a
 * false finding. A type counts only when it resolves, through the file's package and imports, to a
 * value class declared in the scanned sources (a nested one by its qualified name, {@code Outer.Id},
 * <a href="https://github.com/PIsberg/vibetags/issues/714">#714</a>), found in a class file on doctor's
 * {@code --classpath} ({@link JvmInlineClasses}), or one of {@link #STDLIB_VALUE_CLASSES}. Only the
 * head of a type counts ({@code List<AccountId>} is not mangled), {@code kotlin.Result} is never a
 * hit, and a declaration nested inside an anonymous object or a local class, one level further in,
 * is not reported.
 *
 * <p>This class decides which names are value classes. {@link KotlinDeclarationWalk} finds the
 * declarations, {@link KotlinLosses} what each one loses, {@link KaptLoss} holds the rules above, and
 * {@link KotlinText} reads the source.
 */
final class KotlinValueClassScan {

    /**
     * Standard-library value classes. The unsigned types: "Unsigned numbers are implemented as
     * inline classes" (kotlinlang.org/docs/unsigned-integer-types.html). {@code Duration} is
     * declared {@code @JvmInline value class Duration}
     * (kotlinlang.org/api/core/kotlin-stdlib/kotlin.time/-duration/), and a member function returning
     * it was measured absent from kapt's stub in #689 and #692. {@code kotlin.Result} is a value class
     * too and is left out on purpose: it is not mangled.
     */
    static final Set<String> STDLIB_VALUE_CLASSES = Set.of(
        "kotlin.UByte", "kotlin.UShort", "kotlin.UInt", "kotlin.ULong", "kotlin.time.Duration");

    private static final Pattern DECLARATION = Pattern.compile(
        "(?<![:.\\w])(?:(value|inline)\\s+)?(?:class|interface|object|typealias)\\s+(\\w+)");

    /**
     * A Kotlin source file as doctor read it: the name to print, its text, and whether a build file
     * above it passes {@code -Xjvm-expose-boxed}.
     */
    record Source(String name, String text, boolean exposeBoxedModule) {
    }

    /** What the scan found: one finding per declaration that loses guardrails. */
    record Report(List<String> findings, int declaredValueClasses) {
    }

    private KotlinValueClassScan() {
    }

    /**
     * Scans {@code sources}, resolving types against the value classes they declare, the standard
     * library's, and {@code classpathValueClasses} read from compiled dependencies (#691). A name the
     * sources declare as an ordinary type wins over a class file saying otherwise.
     */
    static Report scan(List<Source> sources, Set<String> classpathValueClasses) {
        List<KotlinFile> files = sources.stream().map(KotlinFile::parse).toList();
        Set<String> valueClasses = new HashSet<>();
        Set<String> otherTypes = new HashSet<>();
        // A class nested in named classes is also known by its qualified name, which is how another
        // file refers to it (Outer.Id, or imported as Outer.Id). The declaration walk tracks the
        // enclosing classes, so a first pass with nothing known collects them (#714).
        KotlinDeclarationWalk.Nested nested = new KotlinDeclarationWalk.Nested();
        for (KotlinFile file : files) {
            Matcher m = DECLARATION.matcher(KotlinText.unquoted(file.code()));
            while (m.find()) {
                (m.group(1) == null ? otherTypes : valueClasses).add(file.qualify(m.group(2)));
            }
            KotlinDeclarationWalk.collectNested(file, nested);
        }
        // A name declared both ways (a nested value class next to a same-named top-level class)
        // cannot be told apart by text, so it is dropped rather than guessed.
        valueClasses.removeAll(otherTypes);
        int declared = valueClasses.size();
        otherTypes.addAll(nested.otherTypes());
        nested.valueClasses().stream().filter(name -> !otherTypes.contains(name)).forEach(valueClasses::add);
        Set<String> fromClasspath = new HashSet<>(classpathValueClasses);
        fromClasspath.removeAll(otherTypes);
        fromClasspath.remove("kotlin.Result");
        valueClasses.addAll(fromClasspath);
        Set<String> declaredTypes = new HashSet<>(otherTypes);
        declaredTypes.addAll(valueClasses);
        valueClasses.addAll(STDLIB_VALUE_CLASSES);
        KotlinTypeNames names = new KotlinTypeNames(valueClasses, declaredTypes);

        List<String> findings = new ArrayList<>();
        for (KotlinFile file : files) {
            KotlinDeclarationWalk.report(file, names, findings);
        }
        return new Report(findings, declared);
    }
}
