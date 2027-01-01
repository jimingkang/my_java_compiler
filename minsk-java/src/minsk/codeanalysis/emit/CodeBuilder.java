package minsk.codeanalysis.emit;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 一个方法的字节码。负责编码指令、回填跳转地址，以及计算 class 文件要求的最大栈高度。 */
final class CodeBuilder {
    private record Fixup(int instructionStart, Object label) {
    }

    private final ConstantPool pool;
    private final ByteArrayOutputStream code = new ByteArrayOutputStream();
    private final Map<Object, Integer> labels = new HashMap<>();
    private final List<Fixup> fixups = new ArrayList<>();
    private int stack;
    private int maxStack;

    CodeBuilder(ConstantPool pool) {
        this.pool = pool;
    }

    int maxStack() {
        return maxStack;
    }

    void adjustStack(int delta) {
        stack += delta;
        maxStack = Math.max(maxStack, stack);
    }

    private void writeOp(Op op) {
        code.write(op.code);
        adjustStack(op.delta);
    }

    private void writeShort(int value) {
        code.write(value >> 8);
        code.write(value);
    }

    void emit(Op op) {
        writeOp(op);
    }

    /** 选最短的指令：iconst_n 占 1 字节，bipush 2 字节，sipush 3 字节，更大的数放进常量池 */
    void emitInt(int value) {
        if (value >= -1 && value <= 5) {
            code.write(Op.Iconst0.code + value);
            adjustStack(+1);
        } else if (value >= Byte.MIN_VALUE && value <= Byte.MAX_VALUE) {
            writeOp(Op.Bipush);
            code.write(value);
        } else if (value >= Short.MIN_VALUE && value <= Short.MAX_VALUE) {
            writeOp(Op.Sipush);
            writeShort(value);
        } else {
            writeOp(Op.LdcW);
            writeShort(pool.integer(value));
        }
    }

    void emitString(String value) {
        writeOp(Op.LdcW);
        writeShort(pool.string(value));
    }

    /** 读写局部变量 */
    void emitLocal(Op op, int slot) {
        if (slot > 255) {
            writeOp(Op.Wide);
            writeOp(op);
            writeShort(slot);
        } else {
            writeOp(op);
            code.write(slot);
        }
    }

    void emitNew(String className) {
        writeOp(Op.New);
        writeShort(pool.classRef(className));
    }

    void emitField(Op op, String owner, String name, String descriptor) {
        writeOp(op);
        writeShort(pool.fieldRef(owner, name, descriptor));
    }

    /** argumentSlots 包含 this */
    void emitInvoke(Op op, String owner, String name, String descriptor, int argumentSlots) {
        writeOp(op);
        writeShort(pool.methodRef(owner, name, descriptor));
        adjustStack(-argumentSlots + (descriptor.endsWith(")V") ? 0 : 1));
    }

    /** 目标地址可能还不知道（往后跳），先写 0，记下来，最后在 toByteArray 里回填 */
    void emitJump(Op op, Object label) {
        fixups.add(new Fixup(code.size(), label));
        writeOp(op);
        writeShort(0);
    }

    void markLabel(Object label) {
        labels.put(label, code.size());
    }

    byte[] toByteArray() {
        var bytes = code.toByteArray();
        if (bytes.length > 65535)
            throw new IllegalStateException("The function is too large: " + bytes.length + " bytes of bytecode (the JVM allows 65535).");

        for (var fixup : fixups) {
            // 跳转距离是相对于跳转指令自己的开头
            var offset = labels.get(fixup.label()) - fixup.instructionStart();
            if (offset != (short) offset)
                throw new IllegalStateException("The function is too large: a jump is longer than 32767 bytes.");
            bytes[fixup.instructionStart() + 1] = (byte) (offset >> 8);
            bytes[fixup.instructionStart() + 2] = (byte) offset;
        }
        return bytes;
    }
}
