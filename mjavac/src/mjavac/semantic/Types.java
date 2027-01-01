package mjavac.semantic;

import mjavac.symbol.ClassSymbol;
import mjavac.symbol.ClassTable;
import mjavac.symbol.Type;
import mjavac.symbol.Type.Prim;

/** 类型之间的关系：谁能赋值给谁，谁能强制转换成谁。 */
public final class Types {
    private final ClassTable classes;

    public Types(ClassTable classes) { this.classes = classes; }

    /** from 的值能不能直接放进 to 的变量：Dog → Animal 可以，反过来不行；int → long 可以，反过来不行 */
    public boolean isAssignable(Type from, Type to) {
        if (from.equals(to) || from == Prim.ERROR || to == Prim.ERROR) return true;
        if (from == Prim.VOID || to == Prim.VOID) return false;
        if (from.isPrimitive() || to.isPrimitive()) return from.isNumeric() && to.isNumeric() && widens((Prim) from, (Prim) to);
        if (from == Prim.NULL) return true;
        if (to == Prim.NULL) return false;
        if (from instanceof ClassSymbol f) return to instanceof ClassSymbol t && f.isSubclassOf(t);
        Type.Array a = (Type.Array) from;
        if (to instanceof Type.Array b) return a.element().equals(b.element())
                || a.element().isReference() && b.element().isReference() && isAssignable(a.element(), b.element());
        ClassSymbol t = (ClassSymbol) to;
        return t == classes.object || t == classes.library("java.lang.Cloneable") || t == classes.library("java.io.Serializable");
    }

    /** 真 Java 会自动装箱、拆箱（int ↔ Integer）；mjavac 不支持，只用来把报错说清楚 */
    public boolean needsBoxing(Type from, Type to) {
        if (from.isPrimitive() && to instanceof ClassSymbol t) return wrapper((Prim) from).isSubclassOf(t);
        if (to.isPrimitive() && from instanceof ClassSymbol f) {
            for (Prim p : Prim.values()) if (p.isPrimitive() && (wrapper(p) == f || f == classes.object && p == to) && isAssignable(p, to)) return true;
        }
        return false;
    }

    public boolean isWrapper(Type t) {
        for (Prim p : Prim.values()) if (p.isPrimitive() && wrapper(p) == t) return true;
        return false;
    }

    private ClassSymbol wrapper(Prim p) {
        String name = p == Prim.INT ? "Integer" : p == Prim.CHAR ? "Character" : p.name().charAt(0) + p.toString().substring(1);
        return classes.library("java.lang." + name);
    }

    /** byte → short → int → long → float → double，以及 char → int */
    private static boolean widens(Prim from, Prim to) {
        if (to == Prim.CHAR) return false;
        if (from == Prim.CHAR) return to.ordinal() >= Prim.INT.ordinal();
        return from.ordinal() <= to.ordinal();
    }

    public boolean isCastable(Type from, Type to) {
        if (isAssignable(from, to)) return true;
        if (from.isPrimitive() || to.isPrimitive()) return from.isNumeric() && to.isNumeric();
        if (from == Prim.VOID || to == Prim.VOID || to == Prim.NULL) return false;
        if (isAssignable(to, from)) return true;
        if (from instanceof Type.Array a && to instanceof Type.Array b)
            return a.element().isReference() && b.element().isReference() && isCastable(a.element(), b.element());
        // 两个互不继承的类：不可能有对象同时属于它们。有一边是接口就说不准，除非另一边是 final 类。
        if (from instanceof ClassSymbol f && to instanceof ClassSymbol t)
            return f.isInterface() && !t.isFinal() || t.isInterface() && !f.isFinal();
        return false;
    }

    /** 二元运算的共同类型：有 double 用 double，……，否则至少是 int（byte + byte 也是 int） */
    public static Prim promote(Type a, Type b) {
        for (Prim p : new Prim[] { Prim.DOUBLE, Prim.FLOAT, Prim.LONG }) if (a == p || b == p) return p;
        return Prim.INT;
    }

    public static Prim promote(Type a) { return promote(a, Prim.INT); }

    /** 两个引用类型最近的共同父类 */
    public Type common(Type a, Type b) {
        if (isAssignable(a, b)) return b;
        if (isAssignable(b, a)) return a;
        if (a instanceof ClassSymbol ca && b instanceof ClassSymbol cb)
            for (ClassSymbol c : ca.superclassChain()) if (cb.isSubclassOf(c)) return c;
        return classes.object;
    }

    public boolean isUnchecked(ClassSymbol exception) {
        return exception.isSubclassOf(classes.library("java.lang.RuntimeException")) || exception.isSubclassOf(classes.library("java.lang.Error"));
    }
}
