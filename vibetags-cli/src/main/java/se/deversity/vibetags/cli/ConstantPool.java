package se.deversity.vibetags.cli;

import java.io.DataInputStream;
import java.io.IOException;

/**
 * The names in one class file's constant pool: its UTF-8 entries and the class constants that point
 * at them. Every other constant is stepped over.
 */
final class ConstantPool {

    private final String[] utf8;
    /** Per class constant, the index of its name; 0 where the constant is of another kind. */
    private final int[] classNames;

    private ConstantPool(int count) {
        this.utf8 = new String[count];
        this.classNames = new int[count];
    }

    /** Reads the pool {@code in} is at, its count included, and leaves {@code in} just after it. */
    static ConstantPool read(DataInputStream in) throws IOException {
        int count = in.readUnsignedShort();
        ConstantPool pool = new ConstantPool(count);
        int i = 1;
        while (i < count) {
            i += pool.readConstant(in, i);
        }
        return pool;
    }

    /** Reads the constant at {@code index} and returns how many slots it takes. */
    private int readConstant(DataInputStream in, int index) throws IOException {
        int tag = in.readUnsignedByte();
        switch (tag) {
            case 1 -> {
                utf8[index] = in.readUTF();
            }
            case 7 -> {
                classNames[index] = in.readUnsignedShort();
            }
            case 8, 16, 19, 20 -> in.skipNBytes(2);
            case 15 -> in.skipNBytes(3);
            case 3, 4, 9, 10, 11, 12, 17, 18 -> in.skipNBytes(4);
            case 5, 6 -> {
                in.skipNBytes(8);
                return 2;   // a long or double takes two constant pool slots
            }
            default -> throw new IOException("unknown constant pool tag " + tag);
        }
        return 1;
    }

    /** The UTF-8 entry at {@code index}. */
    String utf8(int index) throws IOException {
        String value = index > 0 && index < utf8.length ? utf8[index] : null;
        if (value == null) {
            throw new IOException("constant pool index " + index + " is not a UTF-8 entry");
        }
        return value;
    }

    /** The binary name ({@code com/acme/Outer$Id}) of the class constant at {@code index}. */
    String className(int index) throws IOException {
        requireClass(index);
        return utf8(classNames[index]);
    }

    /** Throws unless the constant at {@code index} is a class. */
    void requireClass(int index) throws IOException {
        if (index <= 0 || index >= classNames.length || classNames[index] == 0) {
            throw new IOException("class constant index " + index + " out of range");
        }
    }
}
