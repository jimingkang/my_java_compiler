package mjavac.symbol;

/** 类型只有三种：基本类型、类（ClassSymbol 自己就是类型，因为没有泛型）、数组。 */
public sealed interface Type permits Type.Prim, Type.Array, ClassSymbol {
    /** class 文件里的写法：int → I，String → Ljava/lang/String;，int[] → [I */
    String descriptor();

    default boolean isPrimitive() { return this instanceof Prim p && p.ordinal() <= Prim.DOUBLE.ordinal(); }
    default boolean isNumeric() { return isPrimitive() && this != Prim.BOOLEAN; }
    default boolean isIntegral() { return isNumeric() && this != Prim.FLOAT && this != Prim.DOUBLE; }
    default boolean isReference() { return this instanceof ClassSymbol || this instanceof Array || this == Prim.NULL; }
    /** 在局部变量和操作数栈里占几格：long 和 double 占 2 格 */
    default int size() { return this == Prim.VOID ? 0 : this == Prim.LONG || this == Prim.DOUBLE ? 2 : 1; }

    /** NULL 是 null 的类型；ERROR 表示"这里已经报过错"，它和任何类型都相容，避免一个错误引出一串 */
    enum Prim implements Type {
        BOOLEAN("Z"), BYTE("B"), CHAR("C"), SHORT("S"), INT("I"), LONG("J"), FLOAT("F"), DOUBLE("D"),
        VOID("V"), NULL("?"), ERROR("?");

        private final String descriptor;
        Prim(String descriptor) { this.descriptor = descriptor; }
        public String descriptor() { return descriptor; }
        @Override public String toString() { return this == NULL ? "<null>" : name().toLowerCase(); }
    }

    record Array(Type element) implements Type {
        public String descriptor() { return "[" + element.descriptor(); }
        @Override public String toString() { return element + "[]"; }
    }

    static Type array(Type element, int dims) {
        for (int i = 0; i < dims; i++) element = new Array(element);
        return element;
    }
}
