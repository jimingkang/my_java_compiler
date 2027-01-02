package mjavac.semantic;

import java.util.List;
import java.util.stream.Collectors;

import mjavac.symbol.LocalSymbol;
import mjavac.symbol.MethodSymbol;
import mjavac.symbol.Type.Prim;

/**
 * 把类型树按 Java 的样子打印出来，但把语义分析补上的东西都写明：
 * 省略的 this、字段和方法属于哪个类、隐式类型转换、自动加的 super()。
 */
public final class TypedPrinter {
    private final StringBuilder out = new StringBuilder();
    private int depth = 1;

    public static String print(Typed.ClassBody c) {
        TypedPrinter p = new TypedPrinter();
        p.out.append(c.symbol().kindName()).append(' ').append(c.symbol()).append('\n');
        for (Typed.Initializer i : c.initializers()) {
            p.line(i.isStatic() ? "静态初始化" : "实例初始化（放进每个调用 super(...) 的构造函数）");
            p.nested(i.stmt());
        }
        for (Typed.MethodBody m : c.methods()) {
            MethodSymbol s = m.symbol();
            String params = m.params().stream().map(v -> v.type + " " + v.name).collect(Collectors.joining(", ", "(", ")"));
            p.line((s.isStatic() ? "static " : "") + (s.isConstructor() ? "构造函数 " + s.owner : s.returnType + " " + s.name) + params);
            p.nested(m.body());
        }
        return p.out.append('\n').toString();
    }

    private void line(String s) { out.append("    ".repeat(depth - 1)).append("  ").append(s).append('\n'); }

    private void nested(Typed.Stmt s) {
        depth++;
        if (s instanceof Typed.Block b) for (Typed.Stmt x : b.stmts()) stmt(x);
        else stmt(s);
        depth--;
    }

    private void stmt(Typed.Stmt s) {
        if (s instanceof Typed.Block b) {
            line("{");
            nested(b);
            line("}");
        } else if (s instanceof Typed.LocalVar v) {
            line(declare(v));
        } else if (s instanceof Typed.ExprStmt e) {
            line(alone(e.expr()));
        } else if (s instanceof Typed.If i) {
            line("if " + expr(i.cond()));
            nested(i.then());
            if (i.otherwise() != null) { line("else"); nested(i.otherwise()); }
        } else if (s instanceof Typed.While w) {
            line("while " + expr(w.cond()));
            nested(w.body());
        } else if (s instanceof Typed.DoWhile w) {
            line("do");
            nested(w.body());
            line("while " + expr(w.cond()));
        } else if (s instanceof Typed.For f) {
            line("for " + inline(f.init()) + "; " + (f.cond() == null ? "" : expr(f.cond())) + "; " + inline(f.step()));
            nested(f.body());
        } else if (s instanceof Typed.Return r) {
            line("return" + (r.value() == null ? "" : " " + expr(r.value())));
        } else if (s instanceof Typed.Throw t) {
            line("throw " + expr(t.value()));
        } else if (s instanceof Typed.Break) {
            line("break");
        } else if (s instanceof Typed.Continue) {
            line("continue");
        } else if (s instanceof Typed.Switch w) {
            line("switch " + expr(w.selector()));
            for (Typed.Case c : w.cases()) {
                line(c.label() == null ? "default:" : "case " + c.label() + ":");
                depth++;
                for (Typed.Stmt x : c.stmts()) stmt(x);
                depth--;
            }
        } else if (s instanceof Typed.Try t) {
            line("try");
            nested(t.body());
            for (Typed.Catch c : t.catches()) { line("catch " + c.type() + " " + c.param().name); nested(c.body()); }
            if (t.finallyBody() != null) { line("finally"); nested(t.finallyBody()); }
        } else if (s instanceof Typed.Synchronized y) {
            line("synchronized " + expr(y.lock()));
            nested(y.body());
        } else if (s instanceof Typed.CtorCall c) {
            line((c.isSuper() ? "super" : "this") + args(c.args()) + "  → 构造函数 " + c.constructor());
        }
    }

    private static String declare(Typed.LocalVar v) {
        LocalSymbol s = v.symbol();
        return s.type + " " + s.name + (v.init() == null ? "" : " = " + expr(v.init()));
    }

    private static String inline(List<Typed.Stmt> list) {
        return list.stream().map(s -> s instanceof Typed.LocalVar v ? declare(v) : alone(((Typed.ExprStmt) s).expr())).collect(Collectors.joining(", "));
    }

    /** 单独成句的表达式，结果没人用，不用区分 x++ 和 ++x */
    private static String alone(Typed.Expr e) {
        return e instanceof Typed.CompoundAssign a ? expr(new Typed.CompoundAssign(a.pos(), a.target(), a.op(), a.value(), a.opType(), false)) : expr(e);
    }

    private static String args(List<Typed.Expr> args) {
        return args.stream().map(TypedPrinter::expr).collect(Collectors.joining(", ", "(", ")"));
    }

    private static String expr(Typed.Expr e) {
        if (e instanceof Typed.Const c) {
            if (c.value() instanceof String s) return "\"" + s.replace("\n", "\\n") + "\"";
            if (c.type() == Prim.CHAR) return "'" + (char) (int) (Integer) c.value() + "'";
            return String.valueOf(c.value()) + (c.type() == Prim.LONG ? "L" : c.type() == Prim.FLOAT ? "f" : "");
        }
        if (e instanceof Typed.Local l) return l.symbol().name;
        if (e instanceof Typed.This) return "this";
        if (e instanceof Typed.Field f) return f.receiver() == null ? f.symbol().toString() : expr(f.receiver()) + ".{" + f.symbol() + "}";
        if (e instanceof Typed.ArrayLength a) return expr(a.array()) + ".length";
        if (e instanceof Typed.Index i) return expr(i.array()) + "[" + expr(i.index()) + "]";
        if (e instanceof Typed.Call c)
            return (c.receiver() == null ? "" : c.isSuper() ? "super." : expr(c.receiver()) + ".") + "{" + c.symbol() + "}" + args(c.args());
        if (e instanceof Typed.New n) return "new {" + n.constructor() + "}" + args(n.args());
        if (e instanceof Typed.NewArray n) return "new " + n.type() + args(n.dims());
        if (e instanceof Typed.ArrayLiteral a) return "new " + a.type() + a.elements().stream().map(TypedPrinter::expr).collect(Collectors.joining(", ", "{", "}"));
        if (e instanceof Typed.Unary u) return u.op() + expr(u.operand());
        if (e instanceof Typed.Binary b) return "(" + expr(b.left()) + " " + b.op() + " " + expr(b.right()) + ")";
        if (e instanceof Typed.Concat c) return "(" + expr(c.left()) + " ++ " + expr(c.right()) + ")";
        if (e instanceof Typed.Convert c) return "(" + c.type() + ") " + expr(c.expr());
        if (e instanceof Typed.InstanceOf i) return "(" + expr(i.expr()) + " instanceof " + i.target() + ")";
        if (e instanceof Typed.Conditional c) return "(" + expr(c.cond()) + " ? " + expr(c.then()) + " : " + expr(c.otherwise()) + ")";
        if (e instanceof Typed.Assign a) return expr(a.target()) + " = " + expr(a.value());
        if (e instanceof Typed.CompoundAssign a) return expr(a.target()) + " " + a.op() + "= " + expr(a.value()) + (a.postfix() ? "（结果取旧值）" : "");
        return "?";
    }
}
