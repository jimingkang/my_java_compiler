package minsk.codeanalysis.emit;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.Map;

/**
 * class 文件的常量池。字节码里不直接写字符串、类名、方法名，而是写它们在常量池里的编号。
 * 相同的常量只存一份。
 */
final class ConstantPool {
    private static final int UTF8 = 1;
    private static final int INTEGER = 3;
    private static final int CLASS = 7;
    private static final int STRING = 8;
    private static final int FIELD_REF = 9;
    private static final int METHOD_REF = 10;
    private static final int NAME_AND_TYPE = 12;

    private interface Payload {
        void write(DataOutputStream out) throws IOException;
    }

    private final Map<String, Integer> indices = new HashMap<>();
    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    private final DataOutputStream out = new DataOutputStream(bytes);
    private int count = 1;    // 编号从 1 开始

    private int add(String key, int tag, Payload payload) {
        var existing = indices.get(key);
        if (existing != null)
            return existing;

        if (count > 65534)
            throw new IllegalStateException("The program is too large: too many constants.");

        try {
            out.writeByte(tag);
            payload.write(out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        indices.put(key, count);
        return count++;
    }

    int utf8(String text) {
        return add("utf8:" + text, UTF8, o -> o.writeUTF(text));
    }

    int integer(int value) {
        return add("int:" + value, INTEGER, o -> o.writeInt(value));
    }

    int string(String text) {
        var index = utf8(text);
        return add("string:" + index, STRING, o -> o.writeShort(index));
    }

    int classRef(String name) {
        var index = utf8(name);
        return add("class:" + index, CLASS, o -> o.writeShort(index));
    }

    int fieldRef(String owner, String name, String descriptor) {
        return memberRef(FIELD_REF, owner, name, descriptor);
    }

    int methodRef(String owner, String name, String descriptor) {
        return memberRef(METHOD_REF, owner, name, descriptor);
    }

    private int memberRef(int tag, String owner, String name, String descriptor) {
        var classIndex = classRef(owner);
        var nameIndex = utf8(name);
        var descriptorIndex = utf8(descriptor);
        var nameAndType = add("nat:" + nameIndex + ":" + descriptorIndex, NAME_AND_TYPE, o -> {
            o.writeShort(nameIndex);
            o.writeShort(descriptorIndex);
        });
        return add("ref:" + tag + ":" + classIndex + ":" + nameAndType, tag, o -> {
            o.writeShort(classIndex);
            o.writeShort(nameAndType);
        });
    }

    void writeTo(DataOutputStream target) throws IOException {
        target.writeShort(count);
        bytes.writeTo(target);
    }
}
