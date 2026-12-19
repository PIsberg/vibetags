package se.deversity.vibetags.cli;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * What {@link KotlinValueClassScan} says about one Kotlin declaration at a time. {@link
 * DoctorCommandTest} holds the shapes a real kapt build was measured on, printed by {@code doctor};
 * this class pins the parts those cases leave open: the exact text of each finding, how far an
 * annotation reaches, which body a declaration is in, and which class a written name resolves to.
 */
class KotlinValueClassScanTest {

    private static final String DROPPED = "; the guardrail is dropped before any processor sees it. ";
    private static final String DOCS = ", or see docs/JVM-LANGUAGES.md, Kotlin";
    private static final String NOT_IN_STUBS = "so its JVM name is mangled and kapt leaves it out of the Java stubs";

    private static KotlinValueClassScan.Source file(String name, String... lines) {
        return new KotlinValueClassScan.Source(name, String.join("\n", lines), false);
    }

    /** Scans {@code lines} as A.kt, after a first line that declares the package and value class Id. */
    private static List<String> findings(boolean exposeBoxedModule, String... lines) {
        String text = "package p; @JvmInline value class Id(val raw: String)\n" + String.join("\n", lines);
        return KotlinValueClassScan.scan(
            List.of(new KotlinValueClassScan.Source("A.kt", text, exposeBoxedModule)), Set.of()).findings();
    }

    private static List<String> findings(String... lines) {
        return findings(false, lines);
    }

    /** Each finding as "line guardrails on what", without the reason; line 2 is the first of {@code lines}. */
    private static List<String> lost(String... lines) {
        return brief(findings(lines));
    }

    private static List<String> brief(List<String> findings) {
        return findings.stream().map(f -> f.substring(f.indexOf(':') + 1, f.indexOf(": "))).toList();
    }

    private static void assertOnly(String expected, List<String> findings) {
        assertEquals(List.of(expected), findings);
    }

    // The text of each finding.

    @Test
    void functionFinding_offersJvmName() {
        assertOnly("A.kt:2 @AILocked on fun f: its signature uses value class p.Id, " + NOT_IN_STUBS + DROPPED
            + "Add @JvmName(\"f\") to the function to keep it" + DOCS,
            findings("@AILocked fun f(id: Id) {}"));
    }

    @Test
    void overridableFunctionFinding_pointsAtTheEnclosingType() {
        for (String modifier : new String[]{"open", "abstract", "override"}) {
            assertOnly("A.kt:3 @AILocked on fun f: its signature uses value class p.Id, " + NOT_IN_STUBS + DROPPED
                + "Put the guardrail on the enclosing type" + DOCS,
                findings("abstract class A {", "@AILocked " + modifier + " fun f(id: Id)", "}"));
        }
        assertOnly("A.kt:2 @AILocked on fun f: its signature uses value class p.Id, " + NOT_IN_STUBS + DROPPED
            + "Put the guardrail on the enclosing type" + DOCS,
            findings("interface A { @AILocked fun f(id: Id) }"));
    }

    @Test
    void functionFinding_namesEveryValueClassOnceInOrder() {
        assertOnly("A.kt:2 @AILocked on fun f: its signature uses value class kotlin.UInt, p.Id, " + NOT_IN_STUBS
            + DROPPED + "Add @JvmName(\"f\") to the function to keep it" + DOCS,
            findings("class A { @AILocked fun Id.f(a: Id, n: UInt): Id = a }"));
    }

    @Test
    void functionTheOptionDoesNotExpose_saysWhichKindItIs() {
        String tail = ", which -Xjvm-expose-boxed and @JvmExposeBoxed do not expose, so kapt leaves it out of the "
            + "Java stubs" + DROPPED + "Put the guardrail on the enclosing type" + DOCS;
        String head = "A.kt:2 @AILocked on fun f: its signature uses value class p.Id and it is ";
        assertOnly(head + "a suspend function" + tail, findings(true, "@AILocked suspend fun f(id: Id) {}"));
        assertOnly(head + "an interface member" + tail, findings(true, "interface A { @AILocked fun f(id: Id) }"));
        assertOnly(head + "open" + tail, findings(true, "open class A { @AILocked open fun f(id: Id) {} }"));
        assertOnly(head + "abstract" + tail,
            findings(true, "abstract class A { @AILocked abstract fun f(id: Id) }"));
        assertEquals(List.of(), findings(true, "class A { @AILocked override fun f(id: Id) {} }"));
    }

    @Test
    void valueClassMemberFindings_nameTheStaticFunction() {
        assertOnly("A.kt:2 @AILocked on fun f: a value class's members compile to static functions with mangled names "
            + "(f-impl), and kapt leaves them out of the Java stubs" + DROPPED
            + "Put the guardrail on the value class itself" + DOCS,
            findings("value class V(val s: String) { @AILocked fun f() = s }"));
        assertOnly("A.kt:2 @AILocked on fun f: it is a suspend function inside a value class, which compiles to a "
            + "static f-impl that -Xjvm-expose-boxed and @JvmExposeBoxed do not expose, so kapt leaves it out of the "
            + "Java stubs" + DROPPED + "Put the guardrail on the value class itself" + DOCS,
            findings(true, "value class V(val s: String) { @AILocked suspend fun f() = s }"));
        assertOnly("A.kt:2 @AILocked on fun f: it overrides from inside a value class and its signature uses value "
            + "class p.Id, so both the static f-impl and its instance bridge are mangled and kapt leaves them out of "
            + "the Java stubs" + DROPPED + "Put the guardrail on the enclosing type" + DOCS,
            findings("value class V(val s: String) : I { @AILocked override fun f(id: Id) = s }"));
        assertOnly("A.kt:2 @get:AILocked on property size: a value class's properties compile to static getters with "
            + "mangled names (getSize-impl), and kapt leaves them out of the Java stubs" + DROPPED
            + "Put the guardrail on the value class itself" + DOCS,
            findings("value class V(val s: String) { @get:AILocked val size: Int get() = 1 }"));
        assertOnly("A.kt:2 @get:AILocked on property id: it overrides from inside a value class and its signature "
            + "uses value class p.Id, so both the static getId-impl and its instance bridge are mangled and kapt "
            + "leaves them out of the Java stubs" + DROPPED + "Put the guardrail on the enclosing type" + DOCS,
            findings("value class V(val s: String) : I { @get:AILocked override val id: Id get() = Id(s) }"));
    }

    @Test
    void valueClassMembers_keptShapes() {
        assertEquals(List.of(), findings("value class V(val s: String) { @AILocked override fun toString() = s }"));
        assertEquals(List.of(),
            findings("value class V(val s: String) { @get:AILocked override val length: Int get() = 1 }"));
        assertEquals(List.of(), findings(true, "value class V(val s: String) { @AILocked fun f(id: Id) = s }"));
        assertEquals(List.of(), findings(true, "value class V(val s: String) { @AILocked override fun f(id: Id) = s }"));
        assertEquals(List.of(),
            findings(true, "value class V(val s: String) { @get:AILocked val size: Int get() = 1 }"));
        assertEquals(List.of(), findings("value class V(val s: String) { @set:AILocked var id: Id }"));
    }

    @Test
    void constructorFindings() {
        assertOnly("A.kt:2 @AILocked on constructor A: its parameters use value class p.Id, so it compiles to a "
            + "private constructor plus a synthetic one and kapt's stub carries neither with its guardrails" + DROPPED
            + "Put the guardrail on the class, or add @JvmExposeBoxed to the constructor to keep it" + DOCS,
            findings("class A @AILocked constructor(id: Id)"));
        assertOnly("A.kt:2 @AILocked on constructor V: a value class's primary constructor compiles to a private "
            + "constructor plus a static constructor-impl, and kapt leaves both out of the Java stubs" + DROPPED
            + "Put the guardrail on the value class itself, or add @JvmExposeBoxed to the value class" + DOCS,
            findings("value class V @AILocked constructor(val s: String)"));
        assertOnly("A.kt:3 @AILocked on constructor V: a value class's secondary constructors compile to static "
            + "constructor-impl functions, and kapt leaves them out of the Java stubs" + DROPPED
            + "Put the guardrail on the value class itself" + DOCS,
            findings("value class V(val s: String) {", "@AILocked constructor(n: Int) : this(\"\") }"));
    }

    @Test
    void constructorsThatAreKept() {
        assertEquals(List.of(), findings("class A @AILocked constructor(n: Int)"));
        assertEquals(List.of(), findings("class A @AILocked @JvmExposeBoxed constructor(id: Id)"));
        assertEquals(List.of(), findings("@JvmExposeBoxed class A @AILocked constructor(id: Id)"));
        assertEquals(List.of(), findings(true, "class A @AILocked constructor(id: Id)"));
        assertEquals(List.of(), findings(true, "value class V @AILocked constructor(val s: String)"));
        // The module option leaves a value class's secondary constructor unexposed; the annotation does not.
        assertEquals(List.of("2 @AILocked on constructor V"), brief(findings(true,
            "value class V(val s: String) { @AILocked constructor(n: Int) : this(\"\") }")));
        assertEquals(List.of(), findings(
            "@JvmExposeBoxed value class V(val s: String) { @AILocked constructor(n: Int) : this(\"\") }"));
    }

    @Test
    void accessorFindings() {
        assertOnly("A.kt:2 @get:AILocked on property id: its getter uses value class p.Id, " + NOT_IN_STUBS + DROPPED
            + "Add @get:JvmName(\"getId\") to keep it, or use @field: when the property has a backing field" + DOCS,
            findings("class A { @get:AILocked val id: Id = x }"));
        assertOnly("A.kt:2 @get:AILocked on property label: its getter uses value class p.Id, " + NOT_IN_STUBS
            + DROPPED + "Add @get:JvmName(\"getLabel\") to keep it" + DOCS,
            findings("@get:AILocked val Id.label: String get() = raw"));
        assertOnly("A.kt:2 @set:AILocked on property id: its setter uses value class p.Id, " + NOT_IN_STUBS + DROPPED
            + "Add @set:JvmName(\"setId\") to keep it" + DOCS,
            findings("@set:AILocked var id: Id = x"));
        assertOnly("A.kt:2 @setparam:AILoadBearing on property id: its setter uses value class p.Id, " + NOT_IN_STUBS
            + DROPPED + "Put the guardrail on the enclosing type" + DOCS,
            findings("open class A { @setparam:AILoadBearing open var id: Id = x }"));
        assertOnly("A.kt:2 @get:AILocked on property id: its getter uses value class p.Id and it is an interface "
            + "member, which -Xjvm-expose-boxed and @JvmExposeBoxed do not expose, so kapt leaves it out of the Java "
            + "stubs" + DROPPED + "Put the guardrail on the enclosing type" + DOCS,
            findings(true, "interface A { @get:AILocked val id: Id }"));
    }

    @Test
    void accessorsThatAreKept() {
        assertEquals(List.of(), findings("@get:AILocked val id: Id = x"));   // a top-level getter's type
        assertEquals(List.of(), findings("class A { @get:AILocked val n: Int = 1 }"));
        assertEquals(List.of(), findings("class A { @get:AILocked @get:JvmName(\"x\") val id: Id = x }"));
        assertEquals(List.of("2 @set:AILocked on property id"),
            lost("class A { @get:AILocked @set:AILocked @get:JvmName(\"x\") var id: Id = x }"));
        assertEquals(List.of(), findings(true, "@set:AILocked var id: Id = x"));
        assertEquals(List.of(), findings("class A { @AILocked @field:AILocked val id: Id = x }"));
    }

    @Test
    void localDeclarationFindings_sayWhyWhateverTheSignature() {
        String local = ": declarations in an anonymous object, an enum entry's body or a local class are not in kapt's "
            + "Java stubs, whatever their signature" + DROPPED
            + "Put the guardrail on a named class or a top-level declaration" + DOCS;
        assertEquals(List.of(
                "A.kt:3 @AILocked on class L" + local,
                "A.kt:3 @AILocked on constructor L" + local,
                "A.kt:4 @AILocked, @AILoadBearing (parameter n) on fun f" + local,
                "A.kt:5 @AILocked, @field:AILocked, @get:AILocked, @set:AILocked, @setparam:AILoadBearing on property v"
                    + local),
            findings("fun outer() {",
                "@AILocked class L @AILocked constructor(n: Int) {",
                "@AILocked fun f(@AILoadBearing n: Int) {}",
                "@setparam:AILoadBearing @set:AILocked @get:AILocked @field:AILocked @AILocked var v: Int = 1",
                "}", "}"));
    }

    // How far an annotation reaches.

    @Test
    void annotationsAndModifiersMayBeSpreadOverLines() {
        assertEquals(List.of("5 @AILocked, @AIAudit on fun f"),
            lost("@AILocked(reason = \"fun g(id: Id)\")", "@AIAudit // fun h(id: Id) {}", "  internal", "  inline fun <reified T : Id> f(id: Id) {}"));
    }

    @Test
    void annotationNeverTravelsPastTheDeclarationItBinds() {
        assertEquals(List.of(), lost("@AILocked", "val n = 1", "fun f(id: Id) {}"));
        assertEquals(List.of(), lost("@AILocked", "typealias N = Int", "fun f(id: Id) {}"));
        assertEquals(List.of(), lost("@AILocked; fun f(id: Id) {}"));
        assertEquals(List.of(), lost("@AILocked x fun f(id: Id) {}"));
        assertEquals(List.of(), lost("class A { @AILocked }", "fun f(id: Id) {}"));
        assertEquals(List.of(), lost("@AILocked open class A", "open fun f(id: Id) {}"));
    }

    @Test
    void onlyAGuardrailOfVibeTagsCounts() {
        assertEquals(List.of("2 @AILocked on fun f"),
            lost("@se.deversity.vibetags.annotations.AILocked fun f(id: Id) {}"));
        assertEquals(List.of(), lost("@com.other.AILocked fun f(id: Id) {}"));
        assertEquals(List.of(), lost("@Deprecated fun f(id: Id) {}"));
        // AIImmutable does not target METHOD, and AILoadBearing is the one here that targets PARAMETER.
        assertEquals(List.of(), lost("@AIImmutable fun f(id: Id) {}"));
        assertEquals(List.of("2 @AILoadBearing (parameter b) on fun f"),
            lost("fun f(@AILocked a: Id, @param:AILoadBearing b: Int, @get:AILoadBearing c: Int) {}"));
    }

    @Test
    void jvmNameKeepsAFunction_exceptForTheFileTargetAndLocalDeclarations() {
        assertEquals(List.of(), lost("@JvmName(\"x\") @AILocked fun f(id: Id) {}"));
        assertEquals(List.of(), lost("@JvmExposeBoxed @AILocked fun f(id: Id) {}"));
        assertEquals(List.of("3 @AILocked on fun f"), lost("@file:JvmName(\"x\")", "@AILocked fun f(id: Id) {}"));
        assertEquals(List.of("2 @AILocked on fun f"), lost("val o = object : I { @JvmName(\"x\") @AILocked fun f() {} }"));
    }

    @Test
    void functionNameIsReadPastTypeParametersAndAGenericReceiver() {
        assertEquals(List.of("2 @AILocked on fun f"), lost("@AILocked fun <K, V : Map<K, Id>> Map<K, V>.f(id: Id) {}"));
        assertEquals(List.of("2 @AILocked on fun `a b`"), lost("@AILocked fun `a b`(id: Id) {}"));
        // An anonymous function has no name to report.
        assertEquals(List.of(), lost("val g = @AILocked fun(id: Id) {}"));
        // Only the head of a type counts, and a function type is no value class.
        assertEquals(List.of(), lost("@AILocked fun List<Id>.f(a: Set<Id>, b: (Id) -> Unit, c: Id.() -> Unit) {}"));
        assertEquals(List.of("2 @AILocked on fun f"), lost("@AILocked fun f(g: (Int, Int) -> Map<Int, Int>, id: Id?) {}"));
    }

    @Test
    void varargOfAValueClassDoesNotCompile_soItDoesNotCount() {
        assertEquals(List.of(), lost("@AILocked fun f(vararg ids: Id) {}"));
    }

    // Which body a declaration is in.

    @Test
    void returnTypeCountsInAMemberButNotAtTopLevel() {
        assertEquals(List.of(), lost("@AILocked fun f(): Id = x"));
        assertEquals(List.of("2 @AILocked on fun f"), lost("object O { @AILocked fun f()  :  Id = x }"));
        // The class body closed, so this is top level again.
        assertEquals(List.of(), lost("class A { fun g() { if (x) { } } }", "@AILocked fun f(): Id = x"));
        // A supertype's arguments sit between the header and the body it opens.
        assertEquals(List.of("2 @AILocked on fun f"), lost("class A : B(1, (2)) { @AILocked fun f(): Id = x }"));
        // A class without a body does not lend its scope to what follows.
        assertEquals(List.of(), lost("class A", "@AILocked fun f(): Id = x"));
    }

    @Test
    void bodyAfterAClassWithoutOne_isNotThatClasss() {
        assertEquals(List.of(), lost("class A(val n: Int)", "fun g() { @AILocked fun f(id: Id) {} }"));
        assertEquals(List.of(), lost("class A { init { @AILocked fun f(id: Id) {} } }"));
        assertEquals(List.of("4 @AILocked on fun f"), lost("class A {", "val v by lazy { 1 }", "@AILocked fun f(id: Id) {} }"));
    }

    @Test
    void companionAndNamedObjectAreClassBodies_anAnonymousObjectIsLocal() {
        assertEquals(List.of("2 @AILocked on fun f"), lost("class A { companion object { @AILocked fun f(id: Id) {} } }"));
        assertEquals(List.of(), lost("class A { companion object { @AILocked fun f() {} } }"));
        assertEquals(List.of("2 @AILocked on fun f"), lost("val a = object { @AILocked fun f() {} }"));
        // One level further in is not measured, so it is silent.
        assertEquals(List.of(), lost("val a = object { class B { @AILocked fun f(id: Id) {} } }"));
        assertEquals(List.of(), lost("val a = object { fun g() { @AILocked fun f(id: Id) {} } }"));
    }

    @Test
    void enumEntryBodiesAreLocal_untilTheSemicolonEndsTheEntries() {
        assertEquals(List.of("3 @AILocked on fun f", "6 @AILocked on fun h"),
            lost("enum class E(val n: Int) {",
                "A(1) { @AILocked override fun f() {} },",
                "B(2);",
                "init { @AILocked fun g() {} }",
                "@AILocked fun h(id: Id) {}",
                "@AILocked fun k() {}",
                "}"));
        // An enum's constructor is private already; its guardrails are not reported.
        assertEquals(List.of(), lost("enum class E @AILocked constructor(id: Id) { A(x); @AILocked constructor(n: Id, m: Int) : this(n) }"));
    }

    @Test
    void funInterfaceIsAnInterface() {
        assertEquals(List.of("2 @AILocked on fun f"), lost("fun interface A { @AILocked fun f(id: Id) }"));
        assertEquals(List.of(), findings(true, "interface A", "class B { @AILocked fun f(id: Id) {} }"));
        // An interface has no constructor: a parenthesis after its name is not one.
        assertEquals(List.of(), lost("interface A @AILocked constructor(id: Id)"));
    }

    @Test
    void qualifiedKeywordIsNotADeclaration() {
        assertEquals(List.of("3 @AILocked on fun f"), lost("val k = Id::class", "@AILocked fun f(id: Id) {}"));
        assertEquals(List.of(), lost("@AILocked x.fun f(id: Id)"));
    }

    @Test
    void primaryConstructorPropertiesAreParametersAndProperties() {
        assertEquals(List.of("3 @get:AILocked on property id", "2 @param:AILoadBearing (parameter id), @AILoadBearing (parameter n) on constructor A"),
            lost("class A<T : Any> private constructor(",
                "@get:AILocked @param:AILoadBearing private val id: Id,",
                "@AILoadBearing n: Int = f(1, 2))"));
        // A bare guardrail on a val parameter lands on the field, which is kept.
        assertEquals(List.of(), lost("class A(@AILoadBearing val id: Id)"));
        // A secondary constructor declares no properties.
        assertEquals(List.of(), lost("class A { constructor(@get:AILocked val id: Id) }"));
    }

    // Which class a written name is.

    private static final KotlinValueClassScan.Source OTHER_PACKAGE = file("B.kt",
        "package q.r", "class Outer { @JvmInline value class Key(val s: String)", " class Plain }",
        "@JvmInline value class Far(val s: String)", "class Ordinary");

    private static List<String> lostAcross(Set<String> classpath, String... lines) {
        return brief(KotlinValueClassScan.scan(List.of(OTHER_PACKAGE, file("A.kt", lines)), classpath).findings());
    }

    @Test
    void aNameResolvesThroughTheFilesImports() {
        List<String> f = List.of("3 @AILocked on fun f");
        assertEquals(f, lostAcross(Set.of(), "package p", "import q.r.Far", "@AILocked fun f(id: Far) {}"));
        assertEquals(f, lostAcross(Set.of(), "package p", "import q.r.Far as F", "@AILocked fun f(id: F) {}"));
        assertEquals(f, lostAcross(Set.of(), "package p", "import q.r.*", "@AILocked fun f(id: Far) {}"));
        assertEquals(f, lostAcross(Set.of(), "package q.r", "", "@AILocked fun f(id: Far) {}"));
        assertEquals(f, lostAcross(Set.of(), "package p", "", "@AILocked fun f(id: q.r.Far) {}"));
        assertEquals(List.of(), lostAcross(Set.of(), "package p", "", "@AILocked fun f(id: Far) {}"));
        assertEquals(List.of(), lostAcross(Set.of(), "package p", "import q.r.Far as F", "@AILocked fun f(id: Far) {}"));
    }

    @Test
    void aNestedNameResolvesThroughItsOuterClass() {
        List<String> f = List.of("3 @AILocked on fun f");
        assertEquals(f, lostAcross(Set.of(), "package p", "import q.r.Outer", "@AILocked fun f(id: Outer.Key) {}"));
        assertEquals(f, lostAcross(Set.of(), "package p", "import q.r.Outer as O", "@AILocked fun f(id: O.Key) {}"));
        assertEquals(f, lostAcross(Set.of(), "package p", "import q.r.Outer.Key", "@AILocked fun f(id: Key) {}"));
        assertEquals(f, lostAcross(Set.of(), "package p", "import q.r.*", "@AILocked fun f(id: Outer.Key) {}"));
        assertEquals(f, lostAcross(Set.of(), "package q.r", "", "@AILocked fun f(id: Outer.Key) {}"));
        assertEquals(List.of(), lostAcross(Set.of(), "package p", "import q.r.Outer", "@AILocked fun f(id: Outer.Plain) {}"));
    }

    @Test
    void aClasspathValueClassIsKnown_unlessTheSourcesDeclareItOrdinary() {
        List<String> f = List.of("3 @AILocked on fun f");
        Set<String> classpath = Set.of("lib.Money", "lib.Box.Tag", "q.r.Ordinary", "q.r.Outer.Plain", "kotlin.Result");
        assertEquals(f, lostAcross(classpath, "package p", "import lib.Money", "@AILocked fun f(m: Money) {}"));
        assertEquals(f, lostAcross(classpath, "package p", "import lib.*", "@AILocked fun f(m: Box.Tag) {}"));
        assertEquals(f, lostAcross(classpath, "package lib", "", "@AILocked fun f(m: Box.Tag) {}"));
        assertEquals(List.of(), lostAcross(classpath, "package q.r", "", "@AILocked fun f(m: Ordinary) {}"));
        assertEquals(List.of(), lostAcross(classpath, "package q.r", "", "@AILocked fun f(m: Outer.Plain) {}"));
        assertEquals(List.of(), lostAcross(classpath, "package p", "", "@AILocked fun f(m: Result<Int>) {}"));
        assertEquals(List.of(), lostAcross(classpath, "package p", "import kotlin.Result", "@AILocked fun f(m: Result<Int>) {}"));
    }

    @Test
    void aStandardLibraryNameIsAnImportOrADefaultOne_unlessTheFileDeclaresItsOwn() {
        assertEquals(List.of("2 @AILocked on fun f"), lost("@AILocked fun f(n: UInt) {}"));
        assertEquals(List.of(), lost("@AILocked fun f(d: Duration) {}"));   // kotlin.time is no default import
        assertEquals(List.of("3 @AILocked on fun f"),
            lostAcross(Set.of(), "package p", "import kotlin.time.*", "@AILocked fun f(d: Duration) {}"));
        assertEquals(List.of(), lost("class UInt", "@AILocked fun f(n: UInt) {}"));
        // A star import that does not declare the name leaves the default import to answer.
        assertEquals(List.of("3 @AILocked on fun f"),
            lostAcross(Set.of(), "package p", "import q.r.*", "@AILocked fun f(n: UInt) {}"));
    }

    @Test
    void aNameDeclaredBothWaysIsDroppedRatherThanGuessed() {
        assertEquals(List.of(), lost("class A { class Id }", "@AILocked fun f(id: Id) {}"));
        assertEquals(List.of(), lostAcross(Set.of(), "package q.r; class Outer { class Key }", "",
            "@AILocked fun f(id: Outer.Key) {}"));
    }

    @Test
    void theReportCountsTheValueClassesTheSourcesDeclare() {
        assertEquals(2, KotlinValueClassScan.scan(List.of(OTHER_PACKAGE), Set.of("lib.Money")).declaredValueClasses());
        assertEquals(1, KotlinValueClassScan.scan(
            List.of(file("A.kt", "inline class Old(val s: String)", "interface I", "object O")), Set.of())
            .declaredValueClasses());
        assertEquals(0, KotlinValueClassScan.scan(List.of(), Set.of()).declaredValueClasses());
    }

    // Text that is not a whole file.

    @Test
    void sourceCutOffAnywhereIsScannedWithoutFailing() {
        String source = String.join("\n",
            "package p; import q.*; import q.r.Far as F",
            "@JvmInline value class Id @AILocked constructor(@get:AILocked val raw: String) {",
            "  @AILocked fun <T : Any> Map<T, Id>.f(@AILoadBearing id: Id, g: (Int) -> Unit = { '{' }): Id = \"\"\"}\"\"\"",
            "}",
            "enum class E { A { @AILocked fun f() {} }; /* { /* ( */ */ @set:AILocked var id: Id = \"\\\"${x}\" }",
            "val o = object { @AILocked val List<Id>.x: Id get() = y }");
        for (int end = 0; end <= source.length(); end++) {
            String cut = source.substring(0, end);
            assertDoesNotThrow(() -> KotlinValueClassScan.scan(List.of(file("A.kt", cut)), Set.of()),
                () -> "cut at " + cut.length() + ": " + cut);
        }
        assertEquals(Arrays.asList(
                "2 @AILocked on constructor Id",
                "3 @AILocked, @AILoadBearing (parameter id) on fun f",
                "5 @AILocked on fun f",
                "5 @set:AILocked on property id",
                "6 @AILocked on property x"),
            brief(KotlinValueClassScan.scan(List.of(file("A.kt", source)), Set.of()).findings()));
    }

    @Test
    void aBraceInTheSupertypesArgumentsIsNotTheClassBody() {
        for (String header : new String[]{
                "class A : B({ 1 })", "class A : B(1, { x -> { x } }, { })", "class A : B(object : D {})",
                "class A : B(object : D { class L { val v = 1 } })", "class A : B(object : D)",
                "class A : B({ class L })", "class A : B({ val v = 1; fun g() {} })",
                "class A(val n: Int) : B({ n }), C"}) {
            assertEquals(List.of("2 @AILocked on fun f"), lost(header + " { @AILocked fun f(id: Id) {} }"), header);
        }
    }

    @Test
    void aDelegatesLambdaOrObjectIsNotTheClassBody() {
        for (String header : new String[]{
                "class A : B by c { 1 }", "class A : B by c { val v = 1; v }", "class A : B by c { 1 }, D",
                "class A : B by c { 1 }, D by e { 2 }", "class A : B by c { 1 }.d", "class A : B by c(1)",
                "class A : B by object : B {}", "class A : B by object : B { fun g() {} }, D"}) {
            assertEquals(List.of("2 @AILocked on fun f"), lost(header + " { @AILocked fun f(id: Id) {} }"), header);
        }
    }

    @Test
    void whatFollowsAClassWithBracesInItsHeaderIsOutsideIt() {
        // A member's return type counts, a top-level function's does not: it tells where f is.
        assertEquals(List.of(), lost("class A : B({ 1 })", "@AILocked fun f(): Id = x"));
        assertEquals(List.of(), lost("class A : B({ 1 }) { }", "@AILocked fun f(): Id = x"));
        assertEquals(List.of(), lost("class A : B(object : D {})", "@AILocked fun f(): Id = x"));
        assertEquals(List.of("3 @AILocked on fun f"), lost("class X { class A : B({ 1 })", "@AILocked fun f(): Id = x }"));
        assertEquals(List.of("3 @AILocked on fun f"), lost("class X { class A }", "class Y { @AILocked fun f(): Id = x }"));
    }

    @Test
    void aMemberThatReturnsKotlinsResultIsLost_aFunctionThatTakesItIsNot() {
        for (String type : new String[]{"Result<Int>", "Result<Int>?", "kotlin.Result<Int>"}) {
            assertEquals(List.of("2 @AILocked on fun f"), lost("class A { @AILocked fun f(): " + type + " = x }"), type);
        }
        assertEquals(List.of("2 @get:AILocked on property r"),
            lost("class A { @get:AILocked @set:AILocked var r: Result<Int> = x }"));
        assertEquals(List.of("2 @get:AILocked on property r"), lost("class A(@get:AILocked val r: Result<Int>)"));
        assertEquals(List.of(), lost("@AILocked fun f(): Result<Int> = x"));
        assertEquals(List.of(), lost("class A { @AILocked fun f(r: Result<Int>) {} }"));
        assertEquals(List.of(), lost("class A @AILocked constructor(val r: Result<Int>)"));
        assertEquals(List.of(), lost("class A { @AILocked fun f(): List<Result<Int>> = x }"));
    }

    @Test
    void anotherLibrarysResultIsNotKotlins() {
        String member = "class A { @AILocked fun f(): Result<Int> = x }";
        assertEquals(List.of(), lostAcross(Set.of(), "package p", "import lib.Result", member));
        assertEquals(List.of(), lostAcross(Set.of(), "package p", "import lib.*", member));
        assertEquals(List.of(), lostAcross(Set.of(), "package p", "class Result<T>", member));
        assertEquals(List.of("3 @AILocked on fun f"), lostAcross(Set.of(), "package p", "import kotlin.Result", member));
        assertEquals(List.of("3 @AILocked on fun f"), lostAcross(Set.of(), "package p", "import kotlin.*", member));
    }

    @Test
    void aBracketedListIsOneAnnotationPerEntry() {
        assertEquals(List.of("2 @AILocked, @AIAudit on fun f"), lost("@[AILocked AIAudit] fun f(id: Id) {}"));
        assertEquals(List.of("2 @AILocked, @AIAudit on fun f"),
            lost("@[ AILocked(reason = \"a ] b\")", "Other(x[1]) AIAudit ] private fun f(id: Id) {}").stream()
                .map(f -> f.replaceFirst("^3", "2")).toList());
        assertEquals(List.of("2 @get:AILocked, @get:AIAudit on property id"),
            lost("class A { @get:[AILocked AIAudit] val id: Id = x }"));
        assertEquals(List.of("2 @AILoadBearing (parameter id) on fun f"), lost("fun f(@[AILoadBearing] id: Id) {}"));
        assertEquals(List.of("2 @AILocked on constructor A"), lost("class A @[AILocked] constructor(id: Id)"));
        assertEquals(List.of(), lost("@[JvmName(\"f\") AILocked] fun f(id: Id) {}"));
        assertEquals(List.of(), lost("@[AILocked"));
    }

    @Test
    void aComparisonInADefaultValueDoesNotHideTheNextParameter() {
        assertEquals(List.of("2 @AILocked on fun f"), lost("@AILocked fun f(a: Boolean = 1 < 2, id: Id) {}"));
        assertEquals(List.of("2 @AILocked on fun f"), lost("@AILocked fun f(a: Any = g<A, B>(1), id: Id) {}"));
        assertEquals(List.of(), lost("@AILocked fun f(a: Any = g<A, Id>(1), b: Boolean = 2 > 1) {}"));
    }

    @Test
    void aRawStringThatEndsInAQuoteHidesNothingAfterIt() {
        assertEquals(List.of("2 @AILocked on fun f"),
            lost("@AILocked fun f(s: String = \"\"\"x\"\"\"\", id: Id) {}"));
    }

    @Test
    void aReceiverCountsLikeAParameter() {
        assertEquals(List.of("2 @AILocked on fun g"), lost("@AILocked fun Id.g() {}"));
        assertEquals(List.of(), lost("@AILocked fun String.g() {}"));
    }

    @Test
    void aClassNestedTwoDeepIsNamedFromTheOutside() {
        KotlinValueClassScan.Source nested = file("O.kt", "package q",
            "class Outer { class Mid { @JvmInline value class Key(val s: String) } }");
        assertEquals(List.of("3 @AILocked on fun f"), brief(KotlinValueClassScan.scan(List.of(nested,
            file("A.kt", "package p", "import q.Outer", "@AILocked fun f(k: Outer.Mid.Key) {}")), Set.of()).findings()));
    }

    /** Only a class has a constructor, whatever the text after another type's name looks like. */
    @Test
    void anInterfaceOrObjectHasNoConstructorToLose() {
        assertEquals(List.of("2 @AILocked on constructor C"), lost("class C @AILocked constructor(id: Id)"));
        assertEquals(List.of(), lost("interface C @AILocked constructor(id: Id)"));
        assertEquals(List.of(), lost("object C @AILocked constructor(id: Id)"));
    }

    // Names in backticks (#1347).

    @Test
    void aBraceInABacktickedNameOpensNoBody() {
        assertEquals(List.of("4 @AILocked on fun g"),
            lost("class C {", "@AILocked fun `a { b`(x: Int) {}", "@AILocked fun g(id: Id) {} }"));
        assertEquals(List.of(), lost("class C { fun `a } b`() {} }", "@AILocked fun f(): Id = x"));
        assertEquals(List.of("3 @AILocked on fun f"),
            lost("class C { val `fun class` = 1; val `class` = 2", "@AILocked fun f(): Id = x }"));
    }

    @Test
    void aBacktickedNameIsTheNameInsideIt() {
        assertEquals(List.of("2 @AILocked on fun f"), lost("@AILocked fun f(id: `Id`) {}"));
        assertEquals(List.of("2 @AILocked on fun f"), lost("@AILocked fun `Id`.f() {}"));
        assertEquals(List.of("3 @AILocked on fun f"),
            lost("@JvmInline value class `My Id`(val raw: String)", "@AILocked fun f(id: `My Id`) {}"));
        assertEquals(List.of("3 @AILocked on fun f"),
            lostAcross(Set.of(), "package p", "import `q`.r.`Far`", "@AILocked fun f(id: Far) {}"));
    }

    @Test
    void aFindingPrintsABacktickedNameAsWritten_andOffersItWithout() {
        assertOnly("A.kt:2 @AILocked on fun `a { b`: its signature uses value class p.Id, " + NOT_IN_STUBS + DROPPED
            + "Add @JvmName(\"a { b\") to the function to keep it" + DOCS, findings("@AILocked fun `a { b`(id: Id) {}"));
        assertOnly("A.kt:2 @set:AILocked on property `a b`: its setter uses value class p.Id, " + NOT_IN_STUBS + DROPPED
            + "Add @set:JvmName(\"setA b\") to keep it" + DOCS, findings("@set:AILocked var `a b`: Id = x"));
        assertEquals(List.of("2 @AILoadBearing (parameter `my id`) on fun f"),
            lost("fun f(@AILoadBearing `my id`: Id) {}"));
        assertEquals(List.of("2 @AILocked on class `L 1`"), lost("fun f() { @AILocked class `L 1` }"));
    }

    // A guardrail on the accessor itself (#1348).

    @Test
    void anAccessorsOwnGuardrailCountsAsIfWrittenOnTheProperty() {
        assertEquals(List.of("3 @get:AILocked on property x"),
            lost("class C {", "val x: Id", "@AILocked get() = y", "}"));
        assertEquals(List.of("3 @get:AILocked on property x", "3 @set:AIAudit on property x"),
            lost("class C {", "var x: Id = y", "@AILocked get() { val n = 1; return y }", "@AIAudit private set(v) {}", "}"));
        assertEquals(List.of("2 @set:AILocked on property x"), lost("var x: Id = y", "@AILocked set"));
        assertEquals(List.of("2 @setparam:AILoadBearing on property x"),
            lost("var x: Id = y", "set(@AILoadBearing v) { field = v }"));
        assertEquals(List.of("2 @get:AILocked, @get:AIAudit on property x"),
            lost("@get:AILocked val Id.x: Int @AIAudit get() = 1"));
        assertEquals(List.of("2 @get:AILocked on property x"),
            lost("val o = object : I { override val x: Int", "@AILocked get() = 1 }"));
    }

    @Test
    void anAccessorThatIsKeptIsNotReported() {
        assertEquals(List.of(), lost("val x: Id", "@AILocked get() = y"));   // a top-level getter's type
        assertEquals(List.of(), lost("class C { val x: Id = y; val n: Int", "@AILocked get() = 1 }"));
        assertEquals(List.of(), lost("class C { val x: Id", "@AILocked @JvmName(\"x\") get() = y }"));
        assertEquals(List.of(), lost("class C { @get:AILocked val x: Id", "@JvmName(\"x\") get() = y }"));
    }

    @Test
    void aCallNamedLikeAnAccessorIsNone() {
        assertEquals(List.of(), lost("class C { val x: Id = y", "fun g() { @AILocked get(1) } }"));
        assertEquals(List.of(), lost("class C { val x: Id = y", "fun g() {}", "@AILocked get() }"));
        assertEquals(List.of(), lost("class C { val x: Id = @AILocked y.get() }"));
    }

    // Context parameters (#1349).

    @Test
    void contextParametersCountLikeTheFunctionsOwn() {
        for (String f : new String[]{"context(c: Ctx) @AILocked fun g(id: Id) {}", "@AILocked context(c: Ctx) fun g(id: Id) {}",
                "context(c: Id) @AILocked fun g() {}", "@AILocked context(a: Ctx, _: Id) private fun g() {}"}) {
            assertEquals(List.of("2 @AILocked on fun g"), lost(f), f);
        }
        assertEquals(List.of(), lost("@AILocked context(c: Ctx) fun g(n: Int) {}"));
        assertEquals(List.of("2 @get:AILocked on property n"), lost("context(c: Id) @get:AILocked val n: Int get() = 1"));
        assertEquals(List.of("2 @get:AILocked on property n"), lost("context(c: Id) val n: Int @AILocked get() = 1"));
        assertEquals(List.of(), lost("context(c: Ctx) @get:AILocked val n: Int get() = 1"));
    }

    /** kotlinc 2.5.0 writes an unmangled variant of these under the option, except where it says it cannot. */
    @Test
    void theOptionExposesContextParametersLikeAnyOther() {
        assertEquals(List.of(), findings(true, "context(c: Id) @AILocked fun g() {}"));
        assertEquals(List.of(), findings(true, "class C { context(c: Id) @AILocked fun g() {} }"));
        assertEquals(List.of(), findings(true, "class C { context(c: Id) @get:AILocked val n: Int get() = 1 }"));
        assertEquals(List.of("2 @AILocked on fun g"),
            brief(findings(true, "context(c: Id) @AILocked suspend fun g() {}")));
        assertEquals(List.of("2 @AILocked on fun g"),
            brief(findings(true, "open class C { context(c: Id) @AILocked open fun g() {} }")));
    }

    @Test
    void contextParametersReachOneDeclaration_andACallNamedContextIsNone() {
        assertEquals(List.of(), lost("context(c: Id) fun f() {}", "@AILocked fun g() {}"));
        assertEquals(List.of(), lost("class C { val v = context(x: Id)", "val w = 1; @AILocked fun g() {} }"));
        assertEquals(List.of(), lost("@AILocked context(x) { }", "fun g(id: Id) {}"));
    }

    @Test
    void theseShapesCutOffAnywhereAreScannedWithoutFailing() {
        String source = "package p; class `A {` { @AILocked context(c: `Id`) fun `f(`(id: @Foo(\"a\") `Id`) {}\n"
            + "var `x y`: @[Foo Bar] Id @AILocked get() = 1\n@AILocked private set(@AILoadBearing v) {} }";
        for (int end = 0; end <= source.length(); end++) {
            String cut = source.substring(0, end);
            assertDoesNotThrow(() -> KotlinValueClassScan.scan(List.of(file("A.kt", cut)), Set.of("p.Id")), cut);
        }
        assertEquals(List.of("1 @AILocked on fun `f(`",
                "2 @get:AILocked on property `x y`", "2 @set:AILocked on property `x y`",
                "2 @setparam:AILoadBearing on property `x y`"),
            brief(KotlinValueClassScan.scan(List.of(file("A.kt", source)), Set.of("p.Id")).findings()));
    }

    // Annotations on a type (#1350).

    @Test
    void aTypeIsReadPastItsAnnotations() {
        for (String f : new String[]{"@AILocked fun f(id: @Foo Id) {}", "@AILocked fun f(id: @Foo(x = 1) @p.Bar Id = y) {}",
                "@AILocked fun f(id: @[Foo Bar(1)] Id) {}", "@AILocked fun @Foo Id.f(n: Int) {}",
                "class C { @AILocked fun f(): @Foo Id = x }"}) {
            assertEquals(List.of("2 @AILocked on fun f"), lost(f), f);
        }
        assertEquals(List.of("2 @get:AILocked on property n"), lost("@get:AILocked val @Foo Id.n: Int get() = 1"));
        assertEquals(List.of("2 @get:AILocked on property v"), lost("class C(@get:AILocked val v: @Foo Id)"));
        assertEquals(List.of(), lost("@AILocked fun f(n: @Foo Int, g: @Foo (Id) -> Unit) {}"));
    }
}
