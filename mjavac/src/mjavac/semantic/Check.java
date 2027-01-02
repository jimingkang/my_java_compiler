package mjavac.semantic;

import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

import mjavac.Log;
import mjavac.symbol.ClassSymbol;
import mjavac.symbol.ClassTable;
import mjavac.symbol.MethodSymbol;
import mjavac.symbol.Type;

/**
 * 语义分析第二步：类和父类、接口之间的规则。这时所有签名都已登记，还没有看任何方法体。
 *   - 重写是否合法：返回类型、访问权限、static / final、throws
 *   - 非抽象类是否实现了所有抽象方法
 *   - @Override 是否真的重写了什么
 */
public final class Check {
    private final ClassTable classes;
    private final Types types;
    private final Log log;

    public Check(ClassTable classes, Types types, Log log) {
        this.classes = classes;
        this.types = types;
        this.log = log;
    }

    public void run() {
        for (ClassSymbol c : classes.sourceClasses()) {
            for (MethodSymbol m : c.methods()) if (!m.isConstructor()) checkMethod(c, m);
            checkInherited(c);
            if (!c.isAbstract()) checkImplemented(c);
        }
    }

    /** m 重写了哪些方法：父类和接口里，名字和参数类型都相同、且不是 private 的 */
    public static List<MethodSymbol> overridden(ClassSymbol c, MethodSymbol m) {
        List<MethodSymbol> list = new ArrayList<>();
        if (m.isPrivate() || m.isConstructor()) return list;
        for (ClassSymbol s : c.memberLookupOrder()) {
            if (s == c) continue;
            MethodSymbol o = s.declaredMethod(m.name, m.params);
            if (o != null && !o.isPrivate()) list.add(o);
        }
        return list;
    }

    private void checkMethod(ClassSymbol c, MethodSymbol m) {
        List<MethodSymbol> overridden = overridden(c, m);
        for (MethodSymbol o : overridden) checkOverride(c, m, o, m.tree.pos());
        if (m.tree.mods().override() && (m.isStatic() || overridden.isEmpty()))
            log.error(c.source, m.tree.mods().pos(), m.isStatic() ? "static methods cannot be annotated with @Override"
                    : "method does not override or implement a method from a supertype");
    }

    private void checkOverride(ClassSymbol c, MethodSymbol m, MethodSymbol o, int pos) {
        if (o.owner.isInterface() && o.isStatic()) return;
        String verb = o.owner.isInterface() && !m.owner.isInterface() ? "implement" : m.isStatic() && o.isStatic() ? "hide" : "override";
        String head = m + " cannot " + verb + " " + o + "; ";
        if (m.isStatic() && !o.isStatic()) log.error(c.source, pos, head + "overriding method is static");
        else if (!m.isStatic() && o.isStatic()) log.error(c.source, pos, head + "overridden method is static");
        else if (Modifier.isFinal(o.flags)) log.error(c.source, pos, head + "overridden method is final");
        else if (access(m.flags) < access(o.flags)) log.error(c.source, pos, head + "attempting to assign weaker access privileges; was "
                + (Modifier.isPublic(o.flags) ? "public" : Modifier.isProtected(o.flags) ? "protected" : "package"));
        else if (!returnTypeOk(m.returnType, o.returnType))
            log.error(c.source, pos, head + "return type " + m.returnType + " is not compatible with " + o.returnType);
        else for (ClassSymbol e : m.thrown)
            if (!types.isUnchecked(e) && o.thrown.stream().noneMatch(e::isSubclassOf))
                log.error(c.source, pos, head + "overridden method does not throw " + e);
    }

    /** 重写时返回类型可以更具体（Animal copy() → Dog copy()），基本类型必须完全相同 */
    private boolean returnTypeOk(Type sub, Type base) {
        return sub.equals(base) || sub.isReference() && base.isReference() && types.isAssignable(sub, base)
                || sub == Type.Prim.ERROR || base == Type.Prim.ERROR;
    }

    private static int access(int flags) {
        return Modifier.isPublic(flags) ? 3 : Modifier.isProtected(flags) ? 2 : Modifier.isPrivate(flags) ? 0 : 1;
    }

    /** class C extends B implements I {}：I 的方法由从 B 继承来的方法实现，C 自己没写，也要检查 */
    private void checkInherited(ClassSymbol c) {
        if (c.isInterface()) return;
        for (ClassSymbol i : c.memberLookupOrder()) {
            if (!i.isInterface() || c.superclass().isSubclassOf(i)) continue;
            for (MethodSymbol o : i.methods()) {
                MethodSymbol m = implementation(c, o);
                if (m != null && m.owner != c && !m.owner.isInterface() && !m.isPrivate()) checkOverride(c, m, o, c.tree.pos());
            }
        }
    }

    private void checkImplemented(ClassSymbol c) {
        for (ClassSymbol s : c.memberLookupOrder()) {
            for (MethodSymbol o : s.methods()) {
                if (!o.isAbstract()) continue;
                MethodSymbol m = implementation(c, o);
                if (m == null || m.isAbstract() || !returnTypeOk(m.returnType, o.returnType)) {
                    log.error(c.source, c.tree.pos(), c + " is not abstract and does not override abstract method " + o.signature() + " in " + o.owner);
                    return;
                }
            }
        }
    }

    /**
     * 在 c 的对象上调用 o，实际执行哪个方法：沿父类链从下往上找第一个，都没有再看接口。
     * JVM 运行时为虚方法调用选择目标，用的是同一条规则。
     */
    public static MethodSymbol implementation(ClassSymbol c, MethodSymbol o) {
        MethodSymbol found = null;
        for (ClassSymbol s : c.memberLookupOrder()) {
            MethodSymbol m = s.declaredMethod(o.name, o.params);
            if (m == null || m.isPrivate() && m != o) continue;
            if (!s.isInterface()) return m;
            // 接口之间：有方法体的优先于抽象的，子接口的优先于父接口的
            if (found == null || found.isAbstract() && !m.isAbstract() && !found.owner.isSubclassOf(s) || s.isSubclassOf(found.owner)) found = m;
        }
        return found;
    }
}
