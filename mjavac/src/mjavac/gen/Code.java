package mjavac.gen;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 一个方法的字节码缓冲区。除了存字节，还负责三件事：
 *   - 记录操作数栈的深度，得到 max_stack
 *   - 回填跳转：向前跳时还不知道目标地址，先留空，等 place 时再填
 *   - alive：当前位置执行不到时，发出的指令直接丢掉，所以 return 后面不会留下死代码
 */
final class Code {
    static final class Label {
        private int pos = -1;
        private int depth = -1;
        private final List<int[]> fixups = new ArrayList<>();   // {要填的位置, 指令开头, 宽度}
    }

    private record Handler(int start, int end, int handler, int type) { }

    private byte[] bytes = new byte[256];
    private int pc = 0;
    private int depth = 0;
    private int maxDepth = 0;
    int maxLocals = 0;
    private boolean alive = true;
    private final List<Handler> handlers = new ArrayList<>();
    private final List<int[]> lines = new ArrayList<>();         // {pc, 行号}

    int pc() { return pc; }
    boolean isAlive() { return alive; }

    private void write(int b) {
        if (pc == bytes.length) bytes = Arrays.copyOf(bytes, pc * 2);
        bytes[pc++] = (byte) b;
    }

    private void write(int value, int width) {
        for (int i = width - 1; i >= 0; i--) write(value >> (8 * i));
    }

    /** 发一条指令：delta 是它让操作数栈变深多少，operand 占 width 个字节 */
    void emit(int op, int delta, int operand, int width) {
        if (!alive) return;
        write(op);
        write(operand, width);
        depth += delta;
        if (depth < 0) throw new IllegalStateException("stack underflow at " + pc + ", op " + op);
        maxDepth = Math.max(maxDepth, depth);
        if (op == Op.ATHROW || op >= Op.IRETURN && op <= Op.RETURN) alive = false;
    }

    void emit(int op, int delta) { emit(op, delta, 0, 0); }

    // ---------------------------------------------------------------- 跳转

    void branch(int op, int delta, Label target) {
        if (!alive) return;
        int start = pc;
        emit(op, delta, 0, 0);
        reference(target, start, 2);
        if (op == Op.GOTO) alive = false;
    }

    private void reference(Label target, int start, int width) {
        if (target.depth < 0) target.depth = depth;
        if (target.pos >= 0) {
            int offset = target.pos - start;
            if (width == 2 && offset < Short.MIN_VALUE) throw new IllegalStateException("code too large");
            write(offset, width);
        } else {
            target.fixups.add(new int[] { pc, start, width });
            write(0, width);
        }
    }

    void place(Label label) {
        for (int[] f : label.fixups) {
            int offset = pc - f[1];
            if (f[2] == 2 && offset > Short.MAX_VALUE) throw new IllegalStateException("code too large");
            for (int i = 0; i < f[2]; i++) bytes[f[0] + i] = (byte) (offset >> (8 * (f[2] - 1 - i)));
        }
        if (!alive && !label.fixups.isEmpty()) {
            alive = true;
            depth = label.depth;
        }
        label.pos = pc;
        label.depth = depth;
    }

    /** keys 已排序。取值密集用 tableswitch（按下标直接跳），稀疏用 lookupswitch（二分查找）；取舍公式和 javac 相同。 */
    void switchOn(int[] keys, Label[] targets, Label other) {
        if (!alive) return;
        int n = keys.length, start = pc;
        long range = n == 0 ? 0 : (long) keys[n - 1] - keys[0] + 1;
        boolean table = n > 0 && 4 + range + 3 * 3 <= 3 + 2L * n + 3L * n;
        emit(table ? Op.TABLESWITCH : Op.LOOKUPSWITCH, -1);
        while (pc % 4 != 0) write(0);
        reference(other, start, 4);
        if (table) {
            write(keys[0], 4);
            write(keys[n - 1], 4);
            for (int k = keys[0], i = 0; i < n; k++) reference(k == keys[i] ? targets[i++] : other, start, 4);
        } else {
            write(n, 4);
            for (int i = 0; i < n; i++) {
                write(keys[i], 4);
                reference(targets[i], start, 4);
            }
        }
        alive = false;
    }

    // ---------------------------------------------------------------- 异常表和行号

    /** [start, end) 里抛出的异常由 handler 处的代码处理；type 是常量池里的类，0 表示任何异常 */
    void handler(int start, int end, int handler, int type) { handlers.add(new Handler(start, end, handler, type)); }

    /** 进入异常处理代码时，操作数栈被清空，只剩异常对象 */
    void enterHandler() {
        alive = true;
        depth = 1;
        maxDepth = Math.max(maxDepth, 1);
    }

    void line(int line) {
        if (!alive) return;
        if (!lines.isEmpty()) {
            int[] last = lines.get(lines.size() - 1);
            if (last[1] == line) return;
            if (last[0] == pc) { last[1] = line; return; }
        }
        lines.add(new int[] { pc, line });
    }

    /** Code 属性的内容 */
    byte[] toAttribute(ConstantPool pool) throws IOException {
        if (pc > 65535) throw new IllegalStateException("code too large");
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(body);
        out.writeShort(maxDepth);
        out.writeShort(maxLocals);
        out.writeInt(pc);
        out.write(bytes, 0, pc);
        out.writeShort(handlers.size());
        for (Handler h : handlers) {
            out.writeShort(h.start);
            out.writeShort(h.end);
            out.writeShort(h.handler);
            out.writeShort(h.type);
        }
        out.writeShort(1);
        out.writeShort(pool.utf8("LineNumberTable"));
        out.writeInt(2 + 4 * lines.size());
        out.writeShort(lines.size());
        for (int[] l : lines) {
            out.writeShort(l[0]);
            out.writeShort(l[1]);
        }
        return body.toByteArray();
    }
}
