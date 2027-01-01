package minsk.codeanalysis.emit;

/** 用到的 JVM 指令。delta 是执行后操作数栈高度的变化；调用指令的变化取决于参数，由 CodeBuilder 另算。 */
enum Op {
    Nop(0x00, 0),
    Iconst0(0x03, +1),          // iconst_n 的操作码是 Iconst0 + n
    Bipush(0x10, +1),
    Sipush(0x11, +1),
    LdcW(0x13, +1),
    Iload(0x15, +1),
    Aload(0x19, +1),
    Istore(0x36, -1),
    Astore(0x3A, -1),
    Pop(0x57, -1),
    Dup(0x59, +1),
    Iadd(0x60, -1),
    Isub(0x64, -1),
    Imul(0x68, -1),
    Idiv(0x6C, -1),
    Ineg(0x74, 0),
    Iand(0x7E, -1),
    Ior(0x80, -1),
    Ixor(0x82, -1),
    Ifeq(0x99, -1),
    Ifne(0x9A, -1),
    IfIcmpeq(0x9F, -2),
    IfIcmpne(0xA0, -2),
    IfIcmplt(0xA1, -2),
    IfIcmpge(0xA2, -2),
    IfIcmpgt(0xA3, -2),
    IfIcmple(0xA4, -2),
    Goto(0xA7, 0),
    Ireturn(0xAC, -1),
    Areturn(0xB0, -1),
    Return(0xB1, 0),
    Getstatic(0xB2, +1),
    Putstatic(0xB3, -1),
    Invokevirtual(0xB6, 0),
    Invokespecial(0xB7, 0),
    Invokestatic(0xB8, 0),
    New(0xBB, +1),
    Wide(0xC4, 0);

    final int code;
    final int delta;

    Op(int code, int delta) {
        this.code = code;
        this.delta = delta;
    }
}
