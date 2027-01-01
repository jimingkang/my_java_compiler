package mjavac.semantic;

import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import mjavac.Log;
import mjavac.parser.Tree;
import mjavac.symbol.ClassSymbol;
import mjavac.symbol.ClassTable;
import mjavac.symbol.FieldSymbol;
import mjavac.symbol.MethodSymbol;
import mjavac.symbol.Type;
import mjavac.symbol.Type.Prim;

/**
 * 语义分析第一步：登记。不看方法体，只把每个类"有什么"填进符号表。
 *
 *   第 1 遍 enterClasses    登记所有类名
 *   第 2 遍 enterHeaders    解析 extends / implements
 *   第 3 遍 enterMembers    登记字段和方法的签名
 *
 * 为什么要分三遍：每一遍都用到上一遍的全部结果。
 * class A extends B、class B { A next; } 互相引用，只看一遍总有一个名字还没登记。
 */
public final class Enter {
    private final ClassTable classes;
    private final Log log;

    public Enter(ClassTable classes, Log log) {
        this.classes = classes;
        this.log = log;
    }

    public void run(List<Tree.Unit> units) {
        for (Tree.Unit u : units) enterClasses(u);
        List<ClassSymbol> all = List.copyOf(classes.sourceClasses());
        for (ClassSymbol c : all) enterHeader(c);
        for (ClassSymbol c : all) breakCycle(c);
        for (ClassSymbol c : all) enterMembers(c);
    }

    // ---------------------------------------------------------------- 第 1 遍：类名

    private void enterClasses(Tree.Unit unit) {
        for (Tree.Import i : unit.imports())
            if (!i.wildcard() && classes.find(i.name(), List.of()) == null)
                log.error(unit.source(), i.pos(), "cannot find symbol: class " + i.name());
        for (Tree.ClassDecl d : unit.classes()) {
            int flags = d.mods().flags();
            ClassSymbol c = new ClassSymbol(d.name(), d.name(), flags, null);
            c.source = unit.source();
            c.imports = unit.imports();
            c.tree = d;
            if (classes.declare(c) != null) {
                log.error(c.source, d.pos(), "duplicate class: " + d.name());
                continue;
            }
            allow(c, d.pos(), flags, Modifier.PUBLIC | Modifier.ABSTRACT | Modifier.FINAL | Modifier.INTERFACE);
            if (c.isAbstract() && c.isFinal()) log.error(c.source, d.pos(), "illegal combination of modifiers: abstract and final");
            if (Modifier.isPublic(flags) && !unit.source().fileName().equals(d.name() + ".java"))
                log.error(c.source, d.pos(), "class " + d.name() + " is public, should be declared in a file named " + d.name() + ".java");
        }
    }

    // ---------------------------------------------------------------- 第 2 遍：继承关系

    private void enterHeader(ClassSymbol c) {
        c.setSuperclass(classes.object);
        Tree.TypeName ext = c.tree.superclass();
        if (ext != null && resolve(c, ext) instanceof ClassSymbol s) {
            if (s.isInterface()) log.error(c.source, ext.pos(), "no interface expected here");
            else if (s.isFinal()) log.error(c.source, ext.pos(), "cannot inherit from final " + s);
            else c.setSuperclass(s);
        }
        for (Tree.TypeName t : c.tree.interfaces()) {
            if (!(resolve(c, t) instanceof ClassSymbol i)) continue;
            if (!i.isInterface()) log.error(c.source, t.pos(), "interface expected here");
            else if (c.interfaces().contains(i)) log.error(c.source, t.pos(), "repeated interface");
            else c.interfaces().add(i);
        }
    }

    /** class A extends B 且 class B extends A：不拆开的话，后面每次沿父类链查找都是死循环 */
    private void breakCycle(ClassSymbol c) {
        if (!reaches(c, c, new HashSet<>())) return;
        log.error(c.source, c.tree.pos(), "cyclic inheritance involving " + c);
        c.setSuperclass(classes.object);
        c.interfaces().clear();
    }

    private static boolean reaches(ClassSymbol from, ClassSymbol target, Set<ClassSymbol> seen) {
        List<ClassSymbol> parents = new ArrayList<>(from.interfaces());
        if (from.superclass() != null) parents.add(from.superclass());
        for (ClassSymbol p : parents) if (p == target || seen.add(p) && reaches(p, target, seen)) return true;
        return false;
    }

    // ---------------------------------------------------------------- 第 3 遍：成员签名

    private static final int ACCESS = Modifier.PUBLIC | Modifier.PROTECTED | Modifier.PRIVATE;

    private void enterMembers(ClassSymbol c) {
        boolean hasConstructor = false;
        for (Tree.Member member : c.tree.members()) {
            if (member instanceof Tree.FieldDecl f) {
                enterField(c, f);
            } else if (member instanceof Tree.MethodDecl m) {
                enterMethod(c, m);
                hasConstructor |= m.returnType() == null;
            } else if (c.isInterface()) {
                log.error(c.source, member.pos(), "initializers not allowed in interfaces");
            }
        }
        // 一个构造函数都没写：自动补一个无参的，访问权限和类相同
        if (!hasConstructor && !c.isInterface())
            c.methods().add(new MethodSymbol(c, "<init>", c.flags & Modifier.PUBLIC, List.of(), Prim.VOID, List.of(), null));
    }

    private void enterField(ClassSymbol c, Tree.FieldDecl f) {
        int flags = f.mods().flags();
        if (c.isInterface()) {
            allow(c, f.pos(), flags, Modifier.PUBLIC | Modifier.STATIC | Modifier.FINAL);
            flags |= Modifier.PUBLIC | Modifier.STATIC | Modifier.FINAL;      // 接口里的字段都是常量
            if (f.init() == null) log.error(c.source, f.pos(), "= expected");
        } else {
            allow(c, f.pos(), flags, ACCESS | Modifier.STATIC | Modifier.FINAL | Modifier.VOLATILE);
        }
        if (Modifier.isFinal(flags) && Modifier.isVolatile(flags))
            log.error(c.source, f.pos(), "illegal combination of modifiers: final and volatile");
        Type type = resolve(c, f.type());
        FieldSymbol sym = new FieldSymbol(c, f.name(), flags, type, f, c.fields().size());
        if (c.fields().putIfAbsent(f.name(), sym) != null)
            log.error(c.source, f.pos(), "variable " + f.name() + " is already defined in " + c.kindName() + " " + c);
    }

    private void enterMethod(ClassSymbol c, Tree.MethodDecl m) {
        int flags = m.mods().flags();
        boolean constructor = m.returnType() == null;
        if (c.isInterface()) {
            allow(c, m.pos(), flags, Modifier.PUBLIC | Modifier.ABSTRACT);
            flags |= Modifier.PUBLIC | Modifier.ABSTRACT;                     // 接口里的方法都是 public abstract
            if (m.body() != null) log.error(c.source, m.pos(), "interface abstract methods cannot have body");
        } else if (constructor) {
            allow(c, m.pos(), flags, ACCESS);
        } else {
            allow(c, m.pos(), flags, ACCESS | Modifier.STATIC | Modifier.FINAL | Modifier.ABSTRACT | Modifier.SYNCHRONIZED);
            boolean isAbstract = Modifier.isAbstract(flags);
            if (isAbstract && (flags & (Modifier.STATIC | Modifier.FINAL | Modifier.PRIVATE | Modifier.SYNCHRONIZED)) != 0)
                log.error(c.source, m.pos(), "illegal combination of modifiers: abstract and "
                        + Modifier.toString(flags & (Modifier.STATIC | Modifier.FINAL | Modifier.PRIVATE | Modifier.SYNCHRONIZED)));
            else if (isAbstract && m.body() != null) log.error(c.source, m.pos(), "abstract methods cannot have a body");
            else if (!isAbstract && m.body() == null) log.error(c.source, m.pos(), "missing method body, or declare abstract");
        }
        List<Type> params = new ArrayList<>();
        for (Tree.Param p : m.params()) params.add(resolve(c, p.type()));
        List<ClassSymbol> thrown = new ArrayList<>();
        for (Tree.TypeName t : m.thrown()) {
            if (!(resolve(c, t) instanceof ClassSymbol e)) continue;
            if (e.isSubclassOf(classes.throwable)) thrown.add(e);
            else log.error(c.source, t.pos(), "incompatible types: " + e + " cannot be converted to Throwable");
        }
        Type returnType = constructor ? Prim.VOID : resolve(c, m.returnType());
        MethodSymbol sym = new MethodSymbol(c, m.name(), flags, params, returnType, thrown, m);
        // 重载看的是"名字 + 参数类型"，返回类型不算
        if (c.declaredMethod(m.name(), sym.params) != null)
            log.error(c.source, m.pos(), (constructor ? "constructor " : "method ") + sym.signature() + " is already defined in " + c.kindName() + " " + c);
        else
            c.methods().add(sym);
    }

    private void allow(ClassSymbol c, int pos, int flags, int allowed) {
        int bad = flags & ~allowed;
        if (bad != 0) log.error(c.source, pos, "modifier " + Modifier.toString(bad).replace(" ", ",") + " not allowed here");
        if (Integer.bitCount(flags & ACCESS) > 1)
            log.error(c.source, pos, "illegal combination of modifiers: " + Modifier.toString(flags & ACCESS).replace(" ", " and "));
    }

    /** 把类型的写法变成类型。Attr 分析局部变量、new、强制转换时也用它。 */
    public Type resolve(ClassSymbol where, Tree.TypeName t) {
        Type base;
        switch (t.name()) {
            case "void": return Prim.VOID;
            case "int": case "long": case "double": case "float": case "boolean": case "char": case "byte": case "short":
                base = Prim.valueOf(t.name().toUpperCase());
                break;
            default:
                base = classes.find(t.name(), where.imports);
                if (base == null) {
                    log.error(where.source, t.pos(), "cannot find symbol: class " + t.name());
                    return Prim.ERROR;
                }
        }
        return Type.array(base, t.dims());
    }
}
