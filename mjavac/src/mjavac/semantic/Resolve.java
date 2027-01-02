package mjavac.semantic;

import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import mjavac.Log;
import mjavac.symbol.ClassSymbol;
import mjavac.symbol.ClassTable;
import mjavac.symbol.FieldSymbol;
import mjavac.symbol.MethodSymbol;
import mjavac.symbol.Type;

/**
 * 在类里查名字。字段和方法的规则不同：
 *   字段：名字唯一，沿父类链找到第一个就是它。
 *   方法：可以重载，所以先收集所有同名方法，再按实参类型挑一个。
 */
final class Resolve {
    private final ClassTable classes;
    private final Types types;
    private final Log log;
    private final Trace trace;

    Resolve(ClassTable classes, Types types, Log log, Trace trace) {
        this.classes = classes;
        this.types = types;
        this.log = log;
        this.trace = trace;
    }

    // ---------------------------------------------------------------- 字段

    /** 从 site 开始找字段，找不到返回 null，不报错 */
    FieldSymbol findField(ClassSymbol site, String name) {
        for (ClassSymbol c : site.memberLookupOrder()) {
            FieldSymbol f = c.fields().get(name);
            if (f != null) return f;
        }
        return null;
    }

    /** 只用于 --trace：查找时经过了哪些类 */
    String fieldPath(ClassSymbol site, String name) {
        List<String> path = new ArrayList<>();
        for (ClassSymbol c : site.memberLookupOrder()) {
            boolean found = c.fields().get(name) != null;
            path.add(c + (found ? " ✓" : " ✗"));
            if (found) break;
        }
        return String.join(" → ", path);
    }

    // ---------------------------------------------------------------- 方法

    /**
     * 从 site 开始找方法 name，实参类型是 args。三步：
     *   1. 收集同名方法：自己、父类、接口；被重写掉的不算
     *   2. 留下实参能传进去的
     *   3. 还剩多个时选最具体的：每个参数都不比别人宽
     * 找不到或有歧义时报错并返回 null。
     */
    MethodSymbol findMethod(Env env, int pos, ClassSymbol site, String name, List<Typed.Expr> args, boolean viaSuper, Type receiverType) {
        List<MethodSymbol> candidates = new ArrayList<>();
        for (ClassSymbol c : name.equals("<init>") ? List.of(site) : site.memberLookupOrder()) {
            for (MethodSymbol m : c.methods()) {
                if (!m.name.equals(name)) continue;
                if (c.isInterface() && m.isStatic() && c != site) continue;              // 接口的静态方法不继承
                if (candidates.stream().noneMatch(s -> s.params.equals(m.params) && hides(s, m))) candidates.add(m);
            }
        }
        List<MethodSymbol> applicable = candidates.stream().filter(m -> isApplicable(m, args)).toList();
        List<MethodSymbol> accessible = applicable.stream()
                .filter(m -> isAccessible(env, m.owner, m.flags, site, receiverType, viaSuper, m.isConstructor())).toList();
        List<MethodSymbol> best = mostSpecific(accessible);

        String what = (name.equals("<init>") ? "构造函数 " + site : "方法 " + name) + argTypes(args);
        if (trace.on()) {
            trace.say(env.clazz.source, pos, what + "：从 " + site + " 开始找，同名的有 "
                    + (candidates.isEmpty() ? "0 个" : brief(candidates)));
            if (candidates.size() > 1) trace.say(env.clazz.source, pos, "    实参能传进去的：" + (applicable.isEmpty() ? "没有" : brief(applicable))
                    + (applicable.size() > 1 && best.size() == 1 ? "；最具体的：" + best.get(0) : ""));
        }
        if (best.size() == 1) return best.get(0);

        String described = name.equals("<init>") ? "constructor " + site : "method " + name;
        if (best.size() > 1) {
            log.error(env.clazz.source, pos, "reference to " + name + " is ambiguous: both " + best.get(0) + " and " + best.get(1) + " match");
        } else if (!applicable.isEmpty()) {
            MethodSymbol m = applicable.get(0);
            log.error(env.clazz.source, pos, m.signature() + " has " + accessName(m.flags) + " access in " + m.owner);
        } else if (candidates.isEmpty()) {
            log.error(env.clazz.source, pos, "cannot find symbol: " + described + argTypes(args) + ", location: " + site.kindName() + " " + site);
        } else if (candidates.size() == 1) {
            log.error(env.clazz.source, pos, described + " in " + candidates.get(0).owner.kindName() + " " + candidates.get(0).owner
                    + " cannot be applied to given types: required " + paramTypes(candidates.get(0)) + ", found " + argTypes(args) + hint(candidates, args));
        } else {
            log.error(env.clazz.source, pos, "no suitable " + described.split(" ")[0] + " found for " + (name.equals("<init>") ? site.name : name) + argTypes(args)
                    + ", candidates: " + brief(candidates) + hint(candidates, args));
        }
        return null;
    }

    /** 真 javac 能接受、只是 mjavac 不支持的情况，在报错里说明 */
    private String hint(List<MethodSymbol> candidates, List<Typed.Expr> args) {
        final int varargs = 0x80;
        for (MethodSymbol m : candidates) {
            if ((m.flags & varargs) != 0) return " (varargs calls are not supported by mjavac)";
            boolean ok = m.params.size() == args.size();
            for (int i = 0; ok && i < args.size(); i++)
                ok = accepts(m.params.get(i), args.get(i)) || types.needsBoxing(args.get(i).type(), m.params.get(i));
            if (ok) return " (boxing is not supported by mjavac)";
        }
        return "";
    }

    /** 已经收集到的 sub 是否让后来找到的 m 不再是候选 */
    private static boolean hides(MethodSymbol sub, MethodSymbol m) {
        return sub.owner.isSubclassOf(m.owner) || !sub.isAbstract() || m.isAbstract();
    }

    private boolean isApplicable(MethodSymbol m, List<Typed.Expr> args) {
        if (m.params.size() != args.size()) return false;
        for (int i = 0; i < args.size(); i++) if (!accepts(m.params.get(i), args.get(i))) return false;
        return true;
    }

    /** 传参只允许放宽，不允许 byte b = 10 那种"常量放得下就行"的收窄 */
    private boolean accepts(Type param, Typed.Expr arg) {
        if (arg instanceof Typed.Conditional c && c.type().isReference() && param.isReference())
            return accepts(param, c.then()) && accepts(param, c.otherwise());
        return types.isAssignable(arg.type(), param);
    }

    /** 正常情况下返回一个；返回多个表示有歧义 */
    private List<MethodSymbol> mostSpecific(List<MethodSymbol> methods) {
        List<MethodSymbol> best = methods.stream().filter(m -> methods.stream().allMatch(o -> isMoreSpecific(m, o))).toList();
        if (best.isEmpty()) return methods;
        // 参数类型完全相同的两个，来自两个不相干的接口：调用哪个都一样
        return best.subList(0, 1);
    }

    private boolean isMoreSpecific(MethodSymbol a, MethodSymbol b) {
        for (int i = 0; i < a.params.size(); i++) if (!types.isAssignable(a.params.get(i), b.params.get(i))) return false;
        return true;
    }

    // ---------------------------------------------------------------- 访问权限

    /**
     * 我们的类都在同一个（默认）包里，所以 protected 和不写修饰符对它们没有限制，只需要检查 private。
     * JDK 的成员在别的包里：public 可以用，protected 只有子类能用，而且必须通过自己（或自己的子类）的对象。
     */
    boolean isAccessible(Env env, ClassSymbol owner, int flags, ClassSymbol site, Type receiverType, boolean viaSuper, boolean isConstructor) {
        if (Modifier.isPrivate(flags)) return owner == env.clazz && site == owner;
        if (owner.isSource() || Modifier.isPublic(flags)) return true;
        if (isConstructor) return viaSuper;
        return env.clazz.isSubclassOf(owner)
                && (viaSuper || Modifier.isStatic(flags) || receiverType instanceof ClassSymbol r && r.isSubclassOf(env.clazz));
    }

    static String accessName(int flags) { return Modifier.isPrivate(flags) ? "private" : "protected"; }

    // ---------------------------------------------------------------- 打印

    private static String argTypes(List<Typed.Expr> args) {
        return args.stream().map(a -> a.type().toString()).collect(Collectors.joining(",", "(", ")"));
    }

    private static String paramTypes(MethodSymbol m) {
        return m.params.isEmpty() ? "no arguments" : m.params.stream().map(Type::toString).collect(Collectors.joining(",", "(", ")"));
    }

    private static String brief(List<MethodSymbol> methods) {
        String s = methods.stream().limit(4).map(MethodSymbol::toString).collect(Collectors.joining("、"));
        return methods.size() > 4 ? s + " 等 " + methods.size() + " 个" : s;
    }
}
