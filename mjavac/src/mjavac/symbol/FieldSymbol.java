package mjavac.symbol;

import java.lang.reflect.Modifier;

import mjavac.parser.Tree;

public final class FieldSymbol {
    public final ClassSymbol owner;
    public final String name;
    public final int flags;
    public final Type type;
    public final Tree.FieldDecl tree;    // JDK 的字段是 null
    public final int index;              // 在类里的声明顺序，用来检查"提前引用"

    /** final 且初始值是常量表达式时的值，由 Attr 第一次用到时计算 */
    public Object constant;
    public boolean constantKnown;

    public FieldSymbol(ClassSymbol owner, String name, int flags, Type type, Tree.FieldDecl tree, int index) {
        this.owner = owner;
        this.name = name;
        this.flags = flags;
        this.type = type;
        this.tree = tree;
        this.index = index;
    }

    public boolean isStatic() { return Modifier.isStatic(flags); }
    public boolean isFinal() { return Modifier.isFinal(flags); }
    /** 声明时没给初值的 final 字段，必须在构造函数（或初始化块）里赋值恰好一次 */
    public boolean isBlankFinal() { return isFinal() && tree != null && tree.init() == null; }
    @Override public String toString() { return owner + "." + name; }
}
