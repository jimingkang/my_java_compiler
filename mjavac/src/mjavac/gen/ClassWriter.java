package mjavac.gen;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import mjavac.semantic.Check;
import mjavac.semantic.Typed;
import mjavac.symbol.ClassSymbol;
import mjavac.symbol.FieldSymbol;
import mjavac.symbol.MethodSymbol;

/**
 * 写出 class 文件。符号表里的字段、方法几乎原样变成 class 文件里的表，方法体交给 Gen。
 * 版本是 49（Java 5）：从 50 起要附带 StackMapTable，和语义分析无关，所以避开；新的 JVM 仍然能运行 49。
 */
public final class ClassWriter {
    private static final int VERSION = 49, ACC_SUPER = 0x20, ACC_BRIDGE = 0x40, ACC_SYNTHETIC = 0x1000;

    private final Typed.ClassBody body;
    private final ClassSymbol clazz;
    private final ConstantPool pool = new ConstantPool();

    public ClassWriter(Typed.ClassBody body) {
        this.body = body;
        this.clazz = body.symbol();
    }

    public byte[] toBytes() {
        try {
            return write();
        } catch (IOException e) {
            throw new AssertionError(e);                         // 写内存不会失败
        }
    }

    private byte[] write() throws IOException {
        // 常量池在文件开头，但要等其余部分都写完才知道内容，所以先写到 rest
        ByteArrayOutputStream restBytes = new ByteArrayOutputStream();
        DataOutputStream rest = new DataOutputStream(restBytes);
        rest.writeShort(clazz.flags & ~Modifier.SYNCHRONIZED | (clazz.isInterface() ? 0 : ACC_SUPER));
        rest.writeShort(pool.classRef(clazz.internalName));
        rest.writeShort(pool.classRef(clazz.superclass().internalName));
        rest.writeShort(clazz.interfaces().size());
        for (ClassSymbol i : clazz.interfaces()) rest.writeShort(pool.classRef(i.internalName));

        rest.writeShort(clazz.fields().size());
        for (FieldSymbol f : clazz.fields().values()) {
            rest.writeShort(f.flags);
            rest.writeShort(pool.utf8(f.name));
            rest.writeShort(pool.utf8(f.type.descriptor()));
            rest.writeShort(0);
        }
        writeMethods(rest);

        rest.writeShort(1);
        rest.writeShort(pool.utf8("SourceFile"));
        rest.writeInt(2);
        rest.writeShort(pool.utf8(clazz.source.fileName()));

        ByteArrayOutputStream file = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(file);
        out.writeInt(0xCAFEBABE);
        out.writeShort(0);
        out.writeShort(VERSION);
        pool.writeTo(out);
        restBytes.writeTo(out);
        return file.toByteArray();
    }

    private void writeMethods(DataOutputStream out) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream methods = new DataOutputStream(bytes);
        int count = 0;
        for (Typed.MethodBody m : body.methods()) {
            Gen gen = new Gen(clazz, pool);
            gen.method(m, body.initializers());
            writeMethod(methods, m.symbol().flags, m.symbol(), gen.code());
            count++;
        }
        for (MethodSymbol m : clazz.methods()) {
            if (!m.isAbstract()) continue;
            writeMethod(methods, m.flags, m, null);
            count++;
        }
        for (MethodSymbol[] b : bridges()) {
            Gen gen = new Gen(clazz, pool);
            gen.bridge(b[0], b[1]);
            int access = b[1].flags & (Modifier.PUBLIC | Modifier.PROTECTED);
            writeMethod(methods, access | ACC_BRIDGE | ACC_SYNTHETIC, b[0], gen.code());
            count++;
        }
        if (body.initializers().stream().anyMatch(Typed.Initializer::isStatic)) {
            Gen gen = new Gen(clazz, pool);
            gen.staticInitializer(body.initializers());
            writeMethod(methods, Modifier.STATIC, "<clinit>", "()V", List.of(), gen.code());
            count++;
        }
        out.writeShort(count);
        bytes.writeTo(out);
    }

    private void writeMethod(DataOutputStream out, int flags, MethodSymbol m, Code code) throws IOException {
        writeMethod(out, flags, m.name, m.descriptor(), m.thrown, code);
    }

    private void writeMethod(DataOutputStream out, int flags, String name, String descriptor, List<ClassSymbol> thrown, Code code) throws IOException {
        out.writeShort(flags);
        out.writeShort(pool.utf8(name));
        out.writeShort(pool.utf8(descriptor));
        out.writeShort((code == null ? 0 : 1) + (thrown.isEmpty() ? 0 : 1));
        if (code != null) {
            byte[] attribute = code.toAttribute(pool);
            out.writeShort(pool.utf8("Code"));
            out.writeInt(attribute.length);
            out.write(attribute);
        }
        if (!thrown.isEmpty()) {
            out.writeShort(pool.utf8("Exceptions"));
            out.writeInt(2 + 2 * thrown.size());
            out.writeShort(thrown.size());
            for (ClassSymbol e : thrown) out.writeShort(pool.classRef(e.internalName));
        }
    }

    /**
     * 哪些方法需要桥接：父类或接口的方法 o 由 m 实现，但返回类型不同。
     * 父类已经处理过的（父类也实现了 o 所在的接口，且 m 是继承来的）不用重复。
     */
    private List<MethodSymbol[]> bridges() {
        List<MethodSymbol[]> list = new ArrayList<>();
        if (clazz.isInterface()) return list;
        Set<String> done = new HashSet<>();
        for (MethodSymbol m : clazz.methods()) done.add(m.name + m.descriptor());
        for (ClassSymbol s : clazz.memberLookupOrder()) {
            if (s == clazz) continue;
            for (MethodSymbol o : s.methods()) {
                if (o.isStatic() || o.isPrivate() || o.isConstructor()) continue;
                MethodSymbol m = Check.implementation(clazz, o);
                if (m == null || m.owner.isInterface() || m.returnType.equals(o.returnType)) continue;
                if (m.owner != clazz && (clazz.superclass().isSubclassOf(s) || !m.owner.isSource())) continue;
                if (done.add(o.name + o.descriptor())) list.add(new MethodSymbol[] { o, m });
            }
        }
        return list;
    }
}
