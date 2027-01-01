package mjavac.parser;

import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.util.List;

/** 打印语法树。每个节点都是 record，用反射列出它的各个部分，不用给每种节点单独写一段。 */
public class TreePrinter {
    private final StringBuilder out = new StringBuilder();

    public static String print(Tree.Unit unit) {
        TreePrinter p = new TreePrinter();
        for (Tree.ClassDecl c : unit.classes()) p.node("", c, 0);
        return p.out.toString();
    }

    private void line(int depth, String text) { out.append("  ".repeat(depth)).append(text).append('\n'); }

    private void node(String label, Record r, int depth) {
        StringBuilder head = new StringBuilder(label).append(r.getClass().getSimpleName());
        for (RecordComponent c : r.getClass().getRecordComponents()) {
            String s = inline(c.getName(), get(r, c));
            if (s != null) head.append(' ').append(s);
        }
        line(depth, head.toString());
        for (RecordComponent c : r.getClass().getRecordComponents()) {
            Object v = get(r, c);
            if (v instanceof Tree t && !(v instanceof Tree.TypeName)) node(c.getName() + ": ", (Record) t, depth + 1);
            if (v instanceof List<?> list && !list.isEmpty() && !(list.get(0) instanceof Tree.TypeName)) {
                line(depth + 1, c.getName() + ":");
                for (Object item : list) node("", (Record) item, depth + 2);
            }
        }
    }

    /** 能写在一行里的部分：名字、运算符、类型、修饰符；其余返回 null */
    private static String inline(String name, Object v) {
        if (name.equals("pos") || name.equals("end")) return null;
        if (name.equals("value") && v == null) return null;
        if (v instanceof Tree.TypeName t) return name + "=" + type(t);
        if (v instanceof List<?> list && !list.isEmpty() && list.get(0) instanceof Tree.TypeName)
            return name + "=" + list.stream().map(t -> type((Tree.TypeName) t)).toList();
        if (v instanceof Tree.Modifiers m) {
            int flags = m.flags();
            if ((flags & Modifier.INTERFACE) != 0) flags &= ~Modifier.ABSTRACT;
            String s = Modifier.toString(flags) + (m.override() ? " @Override" : "");
            return s.isEmpty() ? null : "[" + s.trim() + "]";
        }
        if (v instanceof Boolean b && !name.equals("value")) return b ? name : null;
        if (v instanceof Tree || v instanceof List<?> || v == null) return null;
        if (name.equals("value")) return v instanceof String ? "\"" + v + "\"" : v instanceof Character ? "'" + v + "'" : v.toString();
        return "'" + v + "'";
    }

    private static String type(Tree.TypeName t) { return t.name() + "[]".repeat(t.dims()); }

    private static Object get(Record r, RecordComponent c) {
        try {
            return c.getAccessor().invoke(r);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
