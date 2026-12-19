package se.deversity.vibetags.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Which value classes doctor sees on {@code --classpath}, and what it says about an entry or a class
 * file it cannot read. The class files are written by hand, so a case can hold what no compiler
 * writes; {@link DoctorCommandTest} covers compiled ones.
 */
class JvmInlineClassesTest {

    private static final String JVM_INLINE = "Lkotlin/jvm/JvmInline;";
    private static final String CANNOT_BE_SEEN = "): a value class declared in it cannot be seen";

    @TempDir
    Path dir;

    // ---- The class file: which class it names.

    @Test
    void aTopLevelValueClassIsNamedAsSourceWritesIt() throws Exception {
        assertEquals(Set.of("com.acme.Id"), valueClasses(new ClassBytes("com/acme/Id").inline()));
        assertEquals(Set.of("Id"), valueClasses(new ClassBytes("Id").inline()));
        // Without an InnerClasses entry the dollar is part of the name, not a nesting.
        assertEquals(Set.of("com.acme.Outer$Id"), valueClasses(new ClassBytes("com/acme/Outer$Id").inline()));
    }

    @Test
    void aClassWithoutTheRuntimeVisibleAnnotationIsNone() throws Exception {
        assertEquals(Set.of(), valueClasses(new ClassBytes("com/acme/Plain")));

        ClassBytes other = new ClassBytes("com/acme/Other");
        other.utf8(JVM_INLINE);
        other.attribute("RuntimeVisibleAnnotations", shorts(1, other.utf8("Lcom/acme/JvmInline;"), 0));
        assertEquals(Set.of(), valueClasses(other));

        ClassBytes invisible = new ClassBytes("com/acme/Invisible");
        invisible.attribute("RuntimeInvisibleAnnotations", shorts(1, invisible.utf8(JVM_INLINE), 0));
        assertEquals(Set.of(), valueClasses(invisible));
    }

    @Test
    void kotlinResultIsLeftOut() throws Exception {
        assertEquals(Set.of(), valueClasses(new ClassBytes("kotlin/Result").inline()));
        assertEquals(Set.of("kotlin.Results"), valueClasses(new ClassBytes("kotlin/Results").inline()));
    }

    @Test
    void theAnnotationIsFoundAnywhereInTheList() throws Exception {
        for (int at = 0; at < 3; at++) {
            ClassBytes c = new ClassBytes("com/acme/Id");
            int[] types = {c.utf8("La/A;"), c.utf8("La/B;"), c.utf8("La/C;")};
            types[at] = c.utf8(JVM_INLINE);
            c.attribute("RuntimeVisibleAnnotations", shorts(3, types[0], 0, types[1], 0, types[2], 0));
            assertEquals(Set.of("com.acme.Id"), valueClasses(c), "annotation number " + at);
        }
    }

    /** An annotation in another's value is not on the class. */
    @Test
    void anAnnotationInsideAnotherOnesValueDoesNotCount() throws Exception {
        ClassBytes c = new ClassBytes("com/acme/Plain");
        int inline = c.utf8(JVM_INLINE);
        int holder = c.utf8("La/Holder;");
        c.attribute("RuntimeVisibleAnnotations",
            join(shorts(1, holder, 1, holder), u1('@'), shorts(inline, 0)));
        assertEquals(Set.of(), valueClasses(c));
    }

    /** Each kind of element value has its own length; a wrong one misreads the annotation after it. */
    @Test
    void everyKindOfElementValueIsSteppedOver() throws Exception {
        for (char tag : "BCDFIJSZsc".toCharArray()) {
            assertEquals(Set.of("com.acme.Id"), valueClasses(afterValue(join(u1(tag), shorts(1)))), "tag " + tag);
        }
        assertEquals(Set.of("com.acme.Id"), valueClasses(afterValue(join(u1('e'), shorts(1, 1)))));
        assertEquals(Set.of("com.acme.Id"), valueClasses(afterValue(join(u1('['), shorts(0)))));
        assertEquals(Set.of("com.acme.Id"),
            valueClasses(afterValue(join(u1('['), shorts(2), u1('I'), shorts(1), u1('e'), shorts(1, 1)))));
        assertEquals(Set.of("com.acme.Id"),
            valueClasses(afterValue(join(u1('@'), shorts(1, 1, 1), u1('Z'), shorts(1)))));
    }

    /** A class whose first annotation holds {@code value} and whose second is the value-class one. */
    private static ClassBytes afterValue(byte[] value) throws IOException {
        ClassBytes c = new ClassBytes("com/acme/Id");   // index 1 is the class's own name: any UTF-8 entry will do
        c.attribute("RuntimeVisibleAnnotations",
            join(shorts(2, 1, 1, 1), value, shorts(c.utf8(JVM_INLINE), 0)));
        return c;
    }

    /** A constant of the wrong length, or a long counted as one slot, shifts every index after it. */
    @Test
    void everyKindOfConstantIsSteppedOver() throws Exception {
        int[][] tagLengthSlots = {{3, 4, 1}, {4, 4, 1}, {5, 8, 2}, {6, 8, 2}, {8, 2, 1}, {9, 4, 1}, {10, 4, 1},
            {11, 4, 1}, {12, 4, 1}, {15, 3, 1}, {16, 2, 1}, {17, 4, 1}, {18, 4, 1}, {19, 2, 1}, {20, 2, 1}};
        for (int[] constant : tagLengthSlots) {
            ClassBytes c = new ClassBytes("com/acme/Id");
            c.constant(constant[0], new byte[constant[1]], constant[2]);
            assertEquals(Set.of("com.acme.Id"), valueClasses(c.inline()), "constant pool tag " + constant[0]);
        }
    }

    @Test
    void interfacesMembersAndOtherAttributesAreSteppedOver() throws Exception {
        ClassBytes c = new ClassBytes("com/acme/Id");
        byte[] member = join(shorts(1, 1, 1, 2, 1), ints(3), new byte[3], shorts(1), ints(0));
        c.interfaces = shorts(2, 1, 1);
        c.fields = join(shorts(2), member, member);
        c.methods = join(shorts(1), member);
        c.attribute("SourceFile", shorts(1));
        assertEquals(Set.of("com.acme.Id"), valueClasses(c.inline()));
    }

    // ---- Nesting.

    @Test
    void aMemberClassIsNamedThroughItsOuterClasses() throws Exception {
        ClassBytes c = new ClassBytes("com/acme/Outer$Mid$Id").inline();
        int mid = c.type("com/acme/Outer$Mid");
        int outer = c.type("com/acme/Outer");
        c.attribute("InnerClasses", shorts(2, mid, outer, c.utf8("Mid"), 0, c.thisClass, mid, c.utf8("Id"), 0));
        assertEquals(Set.of("com.acme.Outer.Mid.Id"), valueClasses(c));
    }

    /** The order of the two attributes is the compiler's choice. */
    @Test
    void theInnerClassesMayComeBeforeTheAnnotations() throws Exception {
        ClassBytes c = new ClassBytes("com/acme/Outer$Id");
        c.attribute("InnerClasses", shorts(1, c.thisClass, c.type("com/acme/Outer"), c.utf8("Id"), 0));
        assertEquals(Set.of("com.acme.Outer.Id"), valueClasses(c.inline()));
    }

    /** A local class names no outer class, an anonymous one no simple name, and so does all in them. */
    @Test
    void aLocalOrAnonymousClassHasNoNameInSource() throws Exception {
        ClassBytes local = new ClassBytes("com/acme/Outer$1Id").inline();
        local.attribute("InnerClasses", shorts(1, local.thisClass, 0, local.utf8("Id"), 0));
        assertEquals(Set.of(), valueClasses(local));

        ClassBytes anonymous = new ClassBytes("com/acme/Outer$1").inline();
        anonymous.attribute("InnerClasses", shorts(1, anonymous.thisClass, anonymous.type("com/acme/Outer"), 0, 0));
        assertEquals(Set.of(), valueClasses(anonymous));

        ClassBytes inside = new ClassBytes("com/acme/Outer$1Local$Id").inline();
        int enclosing = inside.type("com/acme/Outer$1Local");
        inside.attribute("InnerClasses", shorts(2, inside.thisClass, enclosing, inside.utf8("Id"), 0,
            enclosing, 0, inside.utf8("Local"), 0));
        assertEquals(Set.of(), valueClasses(inside));
    }

    @Test
    void nestingIsFollowedSixtyFourLevelsAndNoFurther() throws Exception {
        assertEquals(1, read(chain(64)).valueClasses().size());
        assertEquals(List.of(broken("class nested deeper than 64")), read(chain(65)).problems());
        // Not a value class: its names are never resolved, so a bad one is no problem.
        ClassBytes plain = new ClassBytes("com/acme/Plain");
        plain.utf8(JVM_INLINE);
        plain.attribute("InnerClasses", shorts(1, plain.thisClass, plain.thisClass, plain.utf8("Plain"), 0));
        assertEquals(List.of(), read(plain).problems());
    }

    /** A value class that is {@code depth} member classes deep. */
    private static ClassBytes chain(int depth) throws IOException {
        ClassBytes c = new ClassBytes("C0").inline();
        int simpleName = c.utf8("C");
        ByteArrayOutputStream entries = new ByteArrayOutputStream();
        entries.writeBytes(shorts(depth));
        int inner = c.thisClass;
        for (int i = 1; i <= depth; i++) {
            int outer = c.type("C" + i);
            entries.writeBytes(shorts(inner, outer, simpleName, 0));
            inner = outer;
        }
        c.attribute("InnerClasses", entries.toByteArray());
        return c;
    }

    @Test
    void annotationsNestedPastTheLimitAreRefused() throws Exception {
        // One level of annotation is two levels of reading: the annotation, then the value it holds.
        assertEquals(Set.of("com.acme.Id"), valueClasses(afterValue(nestedAnnotations(31))));
        assertEquals(List.of(broken("annotation nested deeper than 64")),
            read(afterValue(nestedAnnotations(32))).problems());
        assertEquals(Set.of("com.acme.Id"), valueClasses(afterValue(nestedArrays(63))));
        assertEquals(List.of(broken("annotation nested deeper than 64")),
            read(afterValue(nestedArrays(64))).problems());
    }

    private static byte[] nestedAnnotations(int depth) {
        byte[] value = join(u1('I'), shorts(1));
        for (int i = 0; i < depth; i++) {
            value = join(u1('@'), shorts(1, 1, 1), value);
        }
        return value;
    }

    private static byte[] nestedArrays(int depth) {
        byte[] value = join(u1('I'), shorts(1));
        for (int i = 0; i < depth; i++) {
            value = join(u1('['), shorts(1), value);
        }
        return value;
    }

    // ---- A class file that cannot be read.

    @Test
    void aMalformedClassFileSaysWhatIsWrongWithIt() throws Exception {
        byte[] noMagic = new ClassBytes("com/acme/Id").inline().toBytes();
        noMagic[0] = 0;
        assertEquals(List.of(broken("not a class file")), read(noMagic).problems());

        ClassBytes constant = new ClassBytes("com/acme/Id").inline();
        constant.constant(2, new byte[2], 1);
        assertEquals(List.of(broken("unknown constant pool tag 2")), read(constant).problems());

        assertEquals(List.of(broken("unknown element value tag 120")),
            read(afterValue(join(u1('x'), shorts(1)))).problems());

        ClassBytes attribute = new ClassBytes("com/acme/Id").inline();
        attribute.attributes.writeShort(1);
        attribute.attributes.writeInt(-1);
        attribute.attributeCount++;
        assertEquals(List.of(broken("attribute length out of range")), read(attribute).problems());

        ClassBytes member = new ClassBytes("com/acme/Id").inline();
        member.methods = join(shorts(1, 1, 1, 1, 1, 1), ints(-1));
        assertEquals(List.of(broken("attribute length out of range")), read(member).problems());
    }

    @Test
    void anIndexThatNamesNothingIsRefused() throws Exception {
        for (int index : new int[]{0, 2, 999}) {   // index 2 is the class constant, not a UTF-8 one
            ClassBytes c = new ClassBytes("com/acme/Id");
            c.utf8(JVM_INLINE);
            c.attribute("RuntimeVisibleAnnotations", shorts(1, index, 0));
            assertEquals(List.of(broken("constant pool index " + index + " is not a UTF-8 entry")),
                read(c).problems());
        }
        ClassBytes afterThePool = new ClassBytes("com/acme/Id");
        afterThePool.utf8(JVM_INLINE);
        int count = afterThePool.next + 1;   // attribute() adds one more constant, the attribute's name
        afterThePool.attribute("RuntimeVisibleAnnotations", shorts(1, count, 0));
        assertEquals(List.of(broken("constant pool index " + count + " is not a UTF-8 entry")),
            read(afterThePool).problems());
    }

    @Test
    void aClassThatIsNoClassConstantIsRefused() throws Exception {
        for (int index : new int[]{0, 1, 999}) {   // index 1 is the UTF-8 name, not a class constant
            ClassBytes c = new ClassBytes("com/acme/Id").inline();
            c.thisClass = index;
            assertEquals(List.of(broken("class constant index " + index + " out of range")), read(c).problems());
        }
        ClassBytes pastTheEnd = new ClassBytes("com/acme/Id").inline();
        pastTheEnd.thisClass = pastTheEnd.next;   // one past the last constant
        assertEquals(List.of(broken("class constant index " + pastTheEnd.next + " out of range")),
            read(pastTheEnd).problems());

        // An InnerClasses entry for it does not make it one.
        ClassBytes nested = new ClassBytes("com/acme/Outer$Id").inline();
        nested.attribute("InnerClasses", shorts(1, 1, nested.type("com/acme/Outer"), nested.utf8("Id"), 0));
        nested.thisClass = 1;
        assertEquals(List.of(broken("class constant index 1 out of range")), read(nested).problems());
    }

    /** Wherever the file ends early, doctor says that file could not be read and names no class. */
    @Test
    void aTruncatedClassFileIsOneProblemWhereverItEnds() throws Exception {
        ClassBytes c = new ClassBytes("com/acme/Outer$Id").inline();
        c.attribute("InnerClasses", shorts(1, c.thisClass, c.type("com/acme/Outer"), c.utf8("Id"), 0));
        byte[] whole = c.toBytes();
        assertEquals(Set.of("com.acme.Outer.Id"), read(whole).valueClasses());
        int mention = new String(whole, StandardCharsets.ISO_8859_1).indexOf(JVM_INLINE) + JVM_INLINE.length() - 1;
        for (int length = 0; length < whole.length; length++) {
            JvmInlineClasses.Result result = read(Arrays.copyOf(whole, length));
            assertEquals(Set.of(), result.valueClasses(), "cut to " + length);
            assertEquals(1, result.classFiles(), "cut to " + length);
            // Before the annotation is mentioned the file cannot hold one, and is not parsed.
            assertEquals(length < mention ? List.of() : List.of(broken("the file ends early")), result.problems(),
                "cut to " + length);
        }
    }

    // ---- The classpath: what is read, and what is said about the rest.

    @Test
    void aDirectoryIsReadAtEveryDepthAndOnlyForClassFiles() throws Exception {
        Path classes = dir.resolve("classes");
        put(classes, "Top.class", "Top");
        put(classes, "com/acme/Id.class", "com/acme/Id");
        for (String skipped : List.of("META-INF/versions/9/com/acme/Versioned.class", "module-info.class",
                "com/acme/package-info.class", "com/acme/Id.class.bak", "com/acme/Id.kt")) {
            put(classes, skipped, "com/acme/Skipped");
        }
        Files.createDirectories(classes.resolve("Directory.class"));
        JvmInlineClasses.Result result = JvmInlineClasses.read(List.of(classes));
        assertEquals(List.of("Top", "com.acme.Id"), List.copyOf(result.valueClasses()));
        assertEquals(List.of(), result.problems());
        assertEquals(2, result.classFiles());
    }

    @Test
    void aJarIsReadByTheSameRules() throws Exception {
        Path jar = dir.resolve("lib.jar");
        byte[] plain = new ClassBytes("com/acme/Plain").toBytes();
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(jar))) {
            zip.putNextEntry(new ZipEntry("com/acme/Directory.class/"));
            entry(zip, "com/acme/Id.class", new ClassBytes("com/acme/Id").inline().toBytes());
            entry(zip, "com/acme/Plain.class", plain);
            for (String skipped : List.of("META-INF/versions/9/com/acme/Id.class", "module-info.class",
                    "com/acme/package-info.class", "com/acme/Id.class.bak")) {
                entry(zip, skipped, new ClassBytes("com/acme/Skipped").inline().toBytes());
            }
            entry(zip, "com/acme/Broken.class", Arrays.copyOf(
                new ClassBytes("com/acme/Broken").inline().toBytes(), 4 + JVM_INLINE.length() + 40));
            entry(zip, "zz/Last.class", new ClassBytes("zz/Last").inline().toBytes());
        }
        JvmInlineClasses.Result result = JvmInlineClasses.read(List.of(jar));
        assertEquals(List.of("com.acme.Id", "zz.Last"), List.copyOf(result.valueClasses()));
        assertEquals(4, result.classFiles());
        assertEquals(1, result.problems().size());
        assertTrue(result.problems().get(0).startsWith("could not read class file " + jar + "!/com/acme/Broken.class ("),
            result.problems().get(0));
    }

    /** One entry that cannot be decompressed is one unreadable class file, not an unreadable jar (#1338). */
    @Test
    void aDamagedEntryDoesNotHideTheRestOfTheJar() throws Exception {
        Path jar = dir.resolve("lib.jar");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(jar))) {
            for (String name : List.of("a/A", "b/B", "c/C")) {
                entry(zip, name + ".class", new ClassBytes(name).inline().toBytes());
            }
        }
        byte[] bytes = Files.readAllBytes(jar);
        int data = 30 + bytes[26] + bytes[28];   // past the first local header, its name and its extra field
        Arrays.fill(bytes, data, data + 4, (byte) 0xff);
        Files.write(jar, bytes);
        JvmInlineClasses.Result result = JvmInlineClasses.read(List.of(jar));
        assertEquals(List.of("b.B", "c.C"), List.copyOf(result.valueClasses()));
        assertEquals(3, result.classFiles());
        assertEquals(1, result.problems().size(), result.problems().toString());
        String problem = result.problems().get(0);
        assertTrue(problem.startsWith("could not read class file " + jar + "!/a/A.class (")
            && problem.endsWith(CANNOT_BE_SEEN), problem);
    }

    @Test
    void entriesAreReadInOrderAndTheirResultsAdded() throws Exception {
        Path one = dir.resolve("one");
        Path two = dir.resolve("two");
        put(one, "b/B.class", "b/B");
        put(two, "a/A.class", "a/A");
        put(two, "b/B.class", "b/B");
        Path missing = dir.resolve("missing");
        Path notAJar = Files.writeString(dir.resolve("notes.txt"), "not a jar");
        JvmInlineClasses.Result result = JvmInlineClasses.read(List.of(missing, one, notAJar, two));
        assertEquals(List.of("a.A", "b.B"), List.copyOf(result.valueClasses()));
        assertEquals(3, result.classFiles());
        assertEquals(2, result.problems().size());
        assertEquals("classpath entry " + missing + " does not exist: value classes declared in it cannot be seen",
            result.problems().get(0));
        assertTrue(result.problems().get(1).startsWith(
            "could not read classpath entry " + notAJar + " (not a jar or a directory?): "), result.problems().get(1));
    }

    @Test
    void noEntriesReadNothing() {
        assertEquals(new JvmInlineClasses.Result(Set.of(), List.of(), 0), JvmInlineClasses.read(List.of()));
    }

    // ---- Writing and reading the cases.

    private static void put(Path root, String file, String binaryName) throws IOException {
        Path target = root.resolve(file);
        Files.createDirectories(target.getParent());
        Files.write(target, new ClassBytes(binaryName).inline().toBytes());
    }

    private static void entry(ZipOutputStream zip, String name, byte[] bytes) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(bytes);
    }

    private Set<String> valueClasses(ClassBytes file) throws IOException {
        JvmInlineClasses.Result result = read(file);
        assertEquals(List.of(), result.problems());
        return result.valueClasses();
    }

    private JvmInlineClasses.Result read(ClassBytes file) throws IOException {
        return read(file.toBytes());
    }

    private JvmInlineClasses.Result read(byte[] file) throws IOException {
        Files.write(dir.resolve("Case.class"), file);
        return JvmInlineClasses.read(List.of(dir));
    }

    private String broken(String why) {
        return "could not read class file " + dir + ": Case.class (" + why + CANNOT_BE_SEEN;
    }

    private static byte[] u1(int value) {
        return new byte[]{(byte) value};
    }

    private static byte[] shorts(int... values) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int value : values) {
            out.write(value >> 8);
            out.write(value);
        }
        return out.toByteArray();
    }

    private static byte[] ints(int value) {
        return shorts(value >> 16, value);
    }

    private static byte[] join(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) {
            out.writeBytes(part);
        }
        return out.toByteArray();
    }

    /** A class file in the making: constant 1 is the class's name, constant 2 the class. */
    private static final class ClassBytes {

        private final ByteArrayOutputStream poolBytes = new ByteArrayOutputStream();
        private final DataOutputStream pool = new DataOutputStream(poolBytes);
        private final ByteArrayOutputStream attributeBytes = new ByteArrayOutputStream();
        private final DataOutputStream attributes = new DataOutputStream(attributeBytes);
        private int attributeCount;
        private int next = 1;
        private int thisClass;
        private byte[] interfaces = shorts(0);
        private byte[] fields = shorts(0);
        private byte[] methods = shorts(0);

        ClassBytes(String binaryName) throws IOException {
            thisClass = type(binaryName);
        }

        int utf8(String text) throws IOException {
            pool.writeByte(1);
            pool.writeUTF(text);
            return next++;
        }

        int type(String binaryName) throws IOException {
            return constant(7, shorts(utf8(binaryName)), 1);
        }

        int constant(int tag, byte[] body, int slots) throws IOException {
            pool.writeByte(tag);
            pool.write(body);
            int index = next;
            next += slots;
            return index;
        }

        void attribute(String name, byte[] body) throws IOException {
            attributes.writeShort(utf8(name));
            attributes.writeInt(body.length);
            attributes.write(body);
            attributeCount++;
        }

        ClassBytes inline() throws IOException {
            attribute("RuntimeVisibleAnnotations", shorts(1, utf8(JVM_INLINE), 0));
            return this;
        }

        byte[] toBytes() {
            return join(ints(0xCAFEBABE), shorts(0, 61, next), poolBytes.toByteArray(),
                shorts(0x21, thisClass, 0), interfaces, fields, methods,
                shorts(attributeCount), attributeBytes.toByteArray());
        }
    }
}
