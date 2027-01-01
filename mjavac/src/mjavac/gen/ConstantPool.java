package mjavac.gen;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 常量池：class 文件里所有名字、字符串、大数字都存在这里，别处只写编号。相同的内容只存一份。 */
final class ConstantPool {
    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    private final DataOutputStream out = new DataOutputStream(bytes);
    private final Map<List<Object>, Integer> known = new HashMap<>();
    private int next = 1;

    private interface Body { void write(DataOutputStream out) throws IOException; }

    private int add(int size, Body body, Object... key) {
        Integer i = known.get(List.of(key));
        if (i != null) return i;
        try {
            out.writeByte((Integer) key[0]);
            body.write(out);
        } catch (IOException e) {
            throw new IllegalStateException("constant too long", e);
        }
        int n = next;
        next += size;
        if (next > 65535) throw new IllegalStateException("too many constants");
        known.put(List.of(key), n);
        return n;
    }

    int utf8(String s) { return add(1, o -> o.writeUTF(s), 1, s); }
    int integer(int v) { return add(1, o -> o.writeInt(v), 3, v); }
    int floating(float v) { return add(1, o -> o.writeFloat(v), 4, v); }
    /** long 和 double 占两个编号，这是 class 文件格式的历史遗留 */
    int longValue(long v) { return add(2, o -> o.writeLong(v), 5, v); }
    int doubleValue(double v) { return add(2, o -> o.writeDouble(v), 6, v); }

    int classRef(String internalName) { return pair(7, utf8(internalName), -1); }
    int string(String s) { return pair(8, utf8(s), -1); }
    int field(String owner, String name, String descriptor) { return pair(9, classRef(owner), nameAndType(name, descriptor)); }
    int method(String owner, String name, String descriptor, boolean isInterface) {
        return pair(isInterface ? 11 : 10, classRef(owner), nameAndType(name, descriptor));
    }
    private int nameAndType(String name, String descriptor) { return pair(12, utf8(name), utf8(descriptor)); }

    private int pair(int tag, int a, int b) {
        return add(1, o -> {
            o.writeShort(a);
            if (b >= 0) o.writeShort(b);
        }, tag, a, b);
    }

    void writeTo(DataOutputStream o) throws IOException {
        o.writeShort(next);
        bytes.writeTo(o);
    }
}
