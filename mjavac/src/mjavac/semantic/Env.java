package mjavac.semantic;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import mjavac.symbol.ClassSymbol;
import mjavac.symbol.LocalSymbol;
import mjavac.symbol.MethodSymbol;

/**
 * 分析方法体时"我在哪里"：在哪个类、哪个方法、是不是静态的，以及当前能看见哪些局部变量。
 * scopes 是作用域栈，每进一层 { } 压一张表，离开时弹出，和第 3E 讲的符号表相同。
 */
final class Env {
    final ClassSymbol clazz;
    final MethodSymbol method;           // 字段初值和初始化块里是 null
    final boolean isStatic;
    /** 分析字段初值时，从第几个字段开始还没有初始化，不能读。方法体里没有这个限制。 */
    int firstUninitialized = Integer.MAX_VALUE;
    /** 正在分析 super(...) / this(...) 的实参：这时父类部分还没有构造好，不能用 this */
    boolean beforeSuper = false;

    private final List<Map<String, LocalSymbol>> scopes = new ArrayList<>();
    final List<Typed.Target> targets = new ArrayList<>();

    Env(ClassSymbol clazz, MethodSymbol method, boolean isStatic) {
        this.clazz = clazz;
        this.method = method;
        this.isStatic = isStatic;
        enter();
    }

    void enter() { scopes.add(new LinkedHashMap<>()); }
    void leave() { scopes.remove(scopes.size() - 1); }

    /** 从最内层往外找 */
    LocalSymbol find(String name) {
        for (int i = scopes.size() - 1; i >= 0; i--) {
            LocalSymbol v = scopes.get(i).get(name);
            if (v != null) return v;
        }
        return null;
    }

    /** 和 C 不同，Java 的内层局部变量不能遮蔽外层的局部变量（但可以遮蔽字段），所以查的是所有层 */
    boolean declare(LocalSymbol v) {
        if (find(v.name) != null) return false;
        scopes.get(scopes.size() - 1).put(v.name, v);
        return true;
    }

    List<String> visibleLocals() {
        List<String> names = new ArrayList<>();
        for (Map<String, LocalSymbol> s : scopes) names.addAll(s.keySet());
        return names;
    }
}
