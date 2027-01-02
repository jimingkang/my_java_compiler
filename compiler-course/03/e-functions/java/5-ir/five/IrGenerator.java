package five;


import java.util.ArrayList;
import java.util.List;

/**
 * 第 3E-5 步：中间代码生成——把 AST 翻译成三地址码（和第 3 章 d-ir 是同一种形式）。
 *
 * 和第 3 章相比多了两件事：
 *   1. 变量名带上 slot：x$0 和 x$2 是两个不同的 x（外层和内层），不会搞混
 *   2. 函数调用：先用 param 逐个传参，再 call，返回值放进临时变量
 *
 *   y = add(x, y);   ==>    param x$2
 *                           param y$1
 *                           t0 = call add, 2
 *                           y$1 = t0
 */
public class IrGenerator {
    private final List<String> code = new ArrayList<>();
    private int temp = 0;

    public List<String> generate(Program prog) {
        for (Function f : prog.functions) function(f);
        return code;
    }

    private void emit(String s) { code.add("    " + s); }
    private String newTemp() { return "t" + (temp++); }
    private static String var(String name, int slot) { return name + "$" + slot; }

    private void function(Function f) {
        temp = 0;
        StringBuilder head = new StringBuilder(f.name + ":");
        if (!f.params.isEmpty()) {
            head.append("        ; params");
            for (Param p : f.params) head.append(' ').append(var(p.name, p.slot));
        }
        code.add(head.toString());
        stmt(f.body);
        if (f.returnType == Type.VOID) emit("return");
        code.add("");
    }

    private void stmt(Stmt s) {
        if (s instanceof BlockStmt b) {
            for (Stmt st : b.stmts) stmt(st);
        } else if (s instanceof DeclStmt d) {
            emit(var(d.name, d.slot) + " = " + (d.init != null ? expr(d.init, true) : "0"));
        } else if (s instanceof ReturnStmt r) {
            emit(r.value != null ? "return " + expr(r.value, true) : "return");
        } else if (s instanceof ExprStmt e) {
            expr(e.expr, false);
        }
    }

    /** 返回"保存结果的地方"：数字、变量名或临时变量 */
    private String expr(Expr e, boolean wantValue) {
        if (e instanceof NumberExpr n) return String.valueOf(n.value);
        if (e instanceof VarExpr v) return var(v.name, v.slot);
        if (e instanceof AssignExpr a) {
            String target = var(a.name, a.slot);
            emit(target + " = " + expr(a.value, true));
            return target;
        }
        if (e instanceof UnaryExpr u) {
            String t = newTemp();
            emit(t + " = -" + expr(u.operand, true));
            return t;
        }
        if (e instanceof BinaryExpr b) {
            String l = expr(b.lhs, true), r = expr(b.rhs, true);
            String t = newTemp();
            emit(t + " = " + l + " " + b.op + " " + r);
            return t;
        }
        if (e instanceof CallExpr c) {
            List<String> args = new ArrayList<>();
            for (Expr a : c.args) args.add(expr(a, true));          // 先把所有实参算完
            for (String a : args) emit("param " + a);
            if (!wantValue) {
                emit("call " + c.callee + ", " + args.size());
                return "";
            }
            String t = newTemp();
            emit(t + " = call " + c.callee + ", " + args.size());
            return t;
        }
        return "?";
    }
}
