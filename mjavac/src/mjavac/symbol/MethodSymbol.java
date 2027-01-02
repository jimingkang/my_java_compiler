package mjavac.symbol;

import java.lang.reflect.Modifier;
import java.util.List;
import java.util.stream.Collectors;

import mjavac.parser.Tree;

public final class MethodSymbol {
    public final ClassSymbol owner;
    public final String name;            // 构造函数是 <init>
    public final int flags;
    public final List<Type> params;
    public final Type returnType;
    public final List<ClassSymbol> thrown;
    public final Tree.MethodDecl tree;   // JDK 的方法、自动生成的默认构造函数是 null

    public MethodSymbol(ClassSymbol owner, String name, int flags, List<Type> params, Type returnType,
                        List<ClassSymbol> thrown, Tree.MethodDecl tree) {
        this.owner = owner;
        this.name = name;
        this.flags = flags;
        this.params = List.copyOf(params);
        this.returnType = returnType;
        this.thrown = thrown;
        this.tree = tree;
    }

    public boolean isStatic() { return Modifier.isStatic(flags); }
    public boolean isAbstract() { return Modifier.isAbstract(flags); }
    public boolean isPrivate() { return Modifier.isPrivate(flags); }
    public boolean isConstructor() { return name.equals("<init>"); }

    public String descriptor() {
        return params.stream().map(Type::descriptor).collect(Collectors.joining("", "(", ")")) + returnType.descriptor();
    }

    /** 报错和打印用：speak(int) */
    public String signature() {
        return (isConstructor() ? owner.name : name) + params.stream().map(Type::toString).collect(Collectors.joining(",", "(", ")"));
    }

    @Override public String toString() { return owner + "." + signature(); }
}
