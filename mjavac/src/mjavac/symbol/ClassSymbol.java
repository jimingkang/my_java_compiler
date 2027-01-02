package mjavac.symbol;

import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import mjavac.Source;
import mjavac.parser.Tree;

/**
 * 一个类（或接口）的符号：它叫什么、继承谁、有哪些成员。
 * 源码里的类由 Enter 分几遍填好；JDK 里的类第一次被查看成员时才由 ClassTable 用反射填好。
 * 两种来源填出来的东西一样，后面的分析不用区分。
 */
public final class ClassSymbol implements Type {
    public final String name;            // 报错时显示的名字：Dog、String
    public final String internalName;    // class 文件里的名字：Dog、java/lang/String
    public int flags;

    /** 以下几项只有源码里的类才有 */
    public Source source;
    public List<Tree.Import> imports = List.of();
    public Tree.ClassDecl tree;

    private ClassSymbol superclass;                                     // 只有 Object 是 null（接口也指向 Object）
    private final List<ClassSymbol> interfaces = new ArrayList<>();
    private final Map<String, FieldSymbol> fields = new LinkedHashMap<>();
    private final List<MethodSymbol> methods = new ArrayList<>();       // 包括构造函数，名字是 <init>
    private Runnable completer;

    public ClassSymbol(String name, String internalName, int flags, Runnable completer) {
        this.name = name;
        this.internalName = internalName;
        this.flags = flags;
        this.completer = completer;
    }

    /** 懒加载：JDK 的类互相引用，全部展开会拉进几千个类 */
    private void complete() {
        Runnable c = completer;
        completer = null;
        if (c != null) c.run();
    }

    public void setCompleter(Runnable c) { completer = c; }
    public void setSuperclass(ClassSymbol c) { superclass = c; }
    public ClassSymbol superclass() { complete(); return superclass; }
    public List<ClassSymbol> interfaces() { complete(); return interfaces; }
    public Map<String, FieldSymbol> fields() { complete(); return fields; }
    public List<MethodSymbol> methods() { complete(); return methods; }

    public boolean isSource() { return source != null; }
    public boolean isInterface() { return Modifier.isInterface(flags); }
    public boolean isAbstract() { return Modifier.isAbstract(flags); }
    public boolean isFinal() { return Modifier.isFinal(flags); }
    public String kindName() { return isInterface() ? "interface" : "class"; }

    /** 自己 → 父类 → … → Object */
    public List<ClassSymbol> superclassChain() {
        List<ClassSymbol> chain = new ArrayList<>();
        for (ClassSymbol c = this; c != null; c = c.superclass()) chain.add(c);
        return chain;
    }

    /** 查找成员的顺序：先沿父类链，再看沿途实现的所有接口（包括接口继承的接口） */
    public Set<ClassSymbol> memberLookupOrder() {
        Set<ClassSymbol> order = new LinkedHashSet<>(superclassChain());
        for (ClassSymbol c : superclassChain()) c.addInterfaces(order);
        return order;
    }

    private void addInterfaces(Set<ClassSymbol> out) {
        for (ClassSymbol i : interfaces()) if (out.add(i)) i.addInterfaces(out);
    }

    public boolean isSubclassOf(ClassSymbol other) {
        return this == other || memberLookupOrder().contains(other);
    }

    /** 本类自己声明的、名字和参数类型都相同的方法 */
    public MethodSymbol declaredMethod(String name, List<Type> params) {
        for (MethodSymbol m : methods()) if (m.name.equals(name) && m.params.equals(params)) return m;
        return null;
    }

    @Override public String descriptor() { return "L" + internalName + ";"; }
    @Override public String toString() { return name; }
}
