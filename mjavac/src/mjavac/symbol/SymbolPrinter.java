package mjavac.symbol;

import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

import mjavac.semantic.Check;

/** 打印符号表：每个类的字段、构造函数，以及"调用某个方法时实际执行哪一个"。 */
public final class SymbolPrinter {
    public static String print(ClassTable classes) {
        StringBuilder out = new StringBuilder();
        for (ClassSymbol c : classes.sourceClasses()) print(c, classes, out);
        return out.toString();
    }

    private static void print(ClassSymbol c, ClassTable classes, StringBuilder out) {
        out.append(c.isInterface() ? "" : modifiers(c.flags)).append(c.kindName()).append(' ').append(c);
        if (!c.isInterface()) out.append(" extends ").append(c.superclass());
        if (!c.interfaces().isEmpty()) out.append(c.isInterface() ? " extends " : " implements ").append(names(c.interfaces()));
        out.append('\n');

        out.append("  字段\n");
        List<ClassSymbol> chain = new ArrayList<>(c.memberLookupOrder());
        for (ClassSymbol s : chain) {
            if (!s.isSource()) continue;
            for (FieldSymbol f : s.fields().values())
                out.append(String.format("    %-28s %s%s%n", modifiers(f.flags) + f.type + " " + f.name,
                        s == c ? "自己声明" : "继承自 " + s, fieldNote(c, f)));
        }
        if (!c.isInterface()) {
            out.append("  构造函数\n");
            for (MethodSymbol m : c.methods())
                if (m.isConstructor()) out.append("    ").append(modifiers(m.flags)).append(m.signature()).append(m.tree == null ? "   自动生成" : "").append('\n');
        }
        out.append("  方法（在 ").append(c).append(" 的对象上调用时执行谁）\n");
        List<String> seen = new ArrayList<>();
        for (int i = chain.size() - 1; i >= 0; i--) {
            ClassSymbol s = chain.get(i);
            if (!s.isSource()) continue;
            for (MethodSymbol m : s.methods()) {
                if (m.isConstructor() || m.isPrivate() && s != c || seen.contains(m.signature())) continue;
                seen.add(m.signature());
                MethodSymbol target = m.isStatic() || m.isPrivate() ? c.declaredMethod(m.name, m.params) : Check.implementation(c, m);
                if (target == null) target = m;
                out.append(String.format("    %-28s → %s%s%n", m.signature() + " : " + target.returnType, target, methodNote(c, target)));
            }
        }
        out.append('\n');
    }

    private static String fieldNote(ClassSymbol c, FieldSymbol f) {
        if (f.owner == c) return "";
        if (Modifier.isPrivate(f.flags)) return "，private，" + c + " 里不能访问";
        FieldSymbol own = c.fields().get(f.name);
        return own != null ? "，被 " + own + " 隐藏" : "";
    }

    private static String methodNote(ClassSymbol c, MethodSymbol m) {
        if (m.isStatic()) return "   static";
        if (m.isPrivate()) return "   private";
        if (m.isAbstract()) return "   抽象，没有方法体";
        List<MethodSymbol> over = Check.overridden(m.owner, m);
        if (m.owner != c) return "   继承";
        return over.isEmpty() ? "" : "   重写 " + String.join("、", over.stream().map(o -> o.owner.name).toList());
    }

    private static String modifiers(int flags) {
        String s = Modifier.toString(flags);
        return s.isEmpty() ? "" : s + " ";
    }

    private static String names(List<ClassSymbol> list) { return String.join(", ", list.stream().map(c -> c.name).toList()); }
}
