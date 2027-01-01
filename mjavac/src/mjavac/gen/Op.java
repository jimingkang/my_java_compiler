package mjavac.gen;

/**
 * 用到的 JVM 指令。很多指令按类型排成一组：int、long、float、double、引用 依次加 1，
 * 例如 iadd=96 ladd=97 fadd=98 dadd=99，所以只写每组的第一个，其余用 kind 算出来。
 */
final class Op {
    static final int ACONST_NULL = 1, ICONST_0 = 3, LCONST_0 = 9, FCONST_0 = 11, DCONST_0 = 14;
    static final int BIPUSH = 16, SIPUSH = 17, LDC = 18, LDC_W = 19, LDC2_W = 20;
    static final int ILOAD = 21, ILOAD_0 = 26, IALOAD = 46, ISTORE = 54, ISTORE_0 = 59, IASTORE = 79;
    static final int POP = 87, POP2 = 88, DUP = 89, DUP2 = 92;
    static final int IADD = 96, ISUB = 100, IMUL = 104, IDIV = 108, IREM = 112, INEG = 116;
    static final int ISHL = 120, ISHR = 122, IUSHR = 124, IAND = 126, IOR = 128, IXOR = 130, IINC = 132;
    static final int I2L = 133, I2B = 145, I2C = 146, I2S = 147, LCMP = 148, FCMPL = 149, FCMPG = 150, DCMPL = 151, DCMPG = 152;
    static final int IFEQ = 153, IF_ICMPEQ = 159, IF_ACMPEQ = 165, GOTO = 167, TABLESWITCH = 170, LOOKUPSWITCH = 171;
    static final int IRETURN = 172, RETURN = 177;
    static final int GETSTATIC = 178, PUTSTATIC = 179, GETFIELD = 180, PUTFIELD = 181;
    static final int INVOKEVIRTUAL = 182, INVOKESPECIAL = 183, INVOKESTATIC = 184, INVOKEINTERFACE = 185;
    static final int NEW = 187, NEWARRAY = 188, ANEWARRAY = 189, ARRAYLENGTH = 190, ATHROW = 191;
    static final int CHECKCAST = 192, INSTANCEOF = 193, MONITORENTER = 194, MONITOREXIT = 195, WIDE = 196;
    static final int MULTIANEWARRAY = 197, IFNULL = 198, IFNONNULL = 199;
}
