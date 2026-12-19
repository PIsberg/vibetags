package se.deversity.vibetags.cli;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Reads out of one class file whether it is a Kotlin value class, and what source code calls it.
 *
 * <p>kotlinc writes {@code @kotlin.jvm.JvmInline} into a value class's class-level
 * {@code RuntimeVisibleAnnotations} attribute ({@code javap -v} on a Kotlin 2.4.10 value class), so
 * the constant pool and the class attributes are all this needs: no Kotlin metadata decoder and no
 * dependency. A deprecated {@code inline class}, written without {@code @JvmInline}, carries the
 * annotation all the same when kotlinc 2.4.10 compiles it ({@code javap -v}), so it needs nothing
 * more. A nested value class ({@code Outer$Id}) is named as the source writes it,
 * {@code Outer.Id}, through the class file's {@code InnerClasses} attribute
 * (<a href="https://github.com/PIsberg/vibetags/issues/714">#714</a>); a local or anonymous class
 * has no such name.
 */
final class ValueClassFile {

    private static final String JVM_INLINE = "Lkotlin/jvm/JvmInline;";
    private static final byte[] JVM_INLINE_BYTES = "kotlin/jvm/JvmInline".getBytes(StandardCharsets.US_ASCII);

    /** Deeper than any annotation a compiler writes; a crafted class file cannot exhaust the stack. */
    private static final int MAX_NESTING = 64;

    private final ConstantPool pool;
    private final int thisClass;
    private boolean inline;
    /** The {@code InnerClasses} entries, by the class constant of the inner class. */
    private final Map<Integer, Inner> nesting = new HashMap<>();

    /** One {@code InnerClasses} entry: the outer class's constant and the simple name's, 0 for neither. */
    private record Inner(int outerClass, int simpleName) {
    }

    private ValueClassFile(ConstantPool pool, int thisClass) {
        this.pool = pool;
        this.thisClass = thisClass;
    }

    /**
     * The name of the class in {@code bytes}, as source refers to it ({@code com.acme.Outer.Id} for the
     * binary {@code com/acme/Outer$Id}), when its class-level {@code RuntimeVisibleAnnotations} include
     * {@code @kotlin.jvm.JvmInline}; empty otherwise, and for a local or anonymous class.
     *
     * @throws IOException when the bytes mention the annotation but are not a well-formed class file
     */
    static Optional<String> sourceName(byte[] bytes) throws IOException {
        if (!contains(bytes, JVM_INLINE_BYTES)) {
            return Optional.empty();   // cannot carry the annotation: not worth parsing
        }
        ValueClassFile file = read(reader(bytes));
        return file.inline ? file.sourceName(file.thisClass, 0) : Optional.empty();
    }

    private static ValueClassFile read(DataInputStream in) throws IOException {
        if (in.readInt() != 0xCAFEBABE) {
            throw new IOException("not a class file");
        }
        in.skipNBytes(4);   // minor and major version
        ConstantPool pool = ConstantPool.read(in);
        in.skipNBytes(2);   // access flags
        ValueClassFile file = new ValueClassFile(pool, in.readUnsignedShort());
        in.skipNBytes(2);   // super class
        in.skipNBytes(2L * in.readUnsignedShort());   // interfaces
        skipMembers(in);    // fields
        skipMembers(in);    // methods
        int attributes = in.readUnsignedShort();
        for (int a = 0; a < attributes; a++) {
            file.readAttribute(in);
        }
        return file;
    }

    private void readAttribute(DataInputStream in) throws IOException {
        String name = pool.utf8(in.readUnsignedShort());
        int length = attributeLength(in);
        switch (name) {
            case "RuntimeVisibleAnnotations" -> readAnnotations(reader(in.readNBytes(length)));
            case "InnerClasses" -> readInnerClasses(reader(in.readNBytes(length)));
            default -> in.skipNBytes(length);
        }
    }

    private static int attributeLength(DataInputStream in) throws IOException {
        int length = in.readInt();
        if (length < 0) {
            throw new IOException("attribute length out of range");
        }
        return length;
    }

    private static void skipMembers(DataInputStream in) throws IOException {
        int members = in.readUnsignedShort();
        for (int m = 0; m < members; m++) {
            in.skipNBytes(6);   // access flags, name, descriptor
            int attributes = in.readUnsignedShort();
            for (int a = 0; a < attributes; a++) {
                in.skipNBytes(2);
                in.skipNBytes(attributeLength(in));
            }
        }
    }

    private void readInnerClasses(DataInputStream in) throws IOException {
        int classes = in.readUnsignedShort();
        for (int i = 0; i < classes; i++) {
            int inner = in.readUnsignedShort();
            nesting.put(inner, new Inner(in.readUnsignedShort(), in.readUnsignedShort()));
            in.skipNBytes(2);   // access flags
        }
    }

    /**
     * The name source code uses for the class constant at {@code index}: the binary name for a
     * top-level class, the enclosing class's source name plus the simple name for a member class, and
     * empty for a local or anonymous class, whose entry names no outer class.
     */
    private Optional<String> sourceName(int index, int depth) throws IOException {
        if (depth > MAX_NESTING) {
            throw new IOException("class nested deeper than " + MAX_NESTING);
        }
        pool.requireClass(index);
        Inner entry = nesting.get(index);
        if (entry == null) {
            return Optional.of(pool.className(index).replace('/', '.'));
        }
        if (entry.outerClass() == 0 || entry.simpleName() == 0) {
            return Optional.empty();
        }
        String simpleName = pool.utf8(entry.simpleName());
        return sourceName(entry.outerClass(), depth + 1).map(outer -> outer + "." + simpleName);
    }

    /** Notes whether the top-level annotations of a RuntimeVisibleAnnotations body include {@code @JvmInline}. */
    private void readAnnotations(DataInputStream in) throws IOException {
        int annotations = in.readUnsignedShort();
        for (int i = 0; i < annotations; i++) {
            inline |= JVM_INLINE.equals(annotation(in, 0));
        }
    }

    /** Reads one annotation structure and returns its type descriptor. */
    private String annotation(DataInputStream in, int depth) throws IOException {
        requireShallow(depth);
        String type = pool.utf8(in.readUnsignedShort());
        int pairs = in.readUnsignedShort();
        for (int p = 0; p < pairs; p++) {
            in.skipNBytes(2);   // element name
            skipElementValue(in, depth + 1);
        }
        return type;
    }

    private void skipElementValue(DataInputStream in, int depth) throws IOException {
        requireShallow(depth);
        int tag = in.readUnsignedByte();
        switch (tag) {
            case 'B', 'C', 'D', 'F', 'I', 'J', 'S', 'Z', 's', 'c' -> in.skipNBytes(2);
            case 'e' -> in.skipNBytes(4);
            case '@' -> annotation(in, depth + 1);
            case '[' -> {
                int values = in.readUnsignedShort();
                for (int v = 0; v < values; v++) {
                    skipElementValue(in, depth + 1);
                }
            }
            default -> throw new IOException("unknown element value tag " + tag);
        }
    }

    private static void requireShallow(int depth) throws IOException {
        if (depth > MAX_NESTING) {
            throw new IOException("annotation nested deeper than " + MAX_NESTING);
        }
    }

    private static DataInputStream reader(byte[] bytes) {
        return new DataInputStream(new ByteArrayInputStream(bytes));
    }

    private static boolean contains(byte[] haystack, byte[] needle) {
        for (int i = 0; i <= haystack.length - needle.length; i++) {
            if (Arrays.equals(haystack, i, i + needle.length, needle, 0, needle.length)) {
                return true;
            }
        }
        return false;
    }
}
