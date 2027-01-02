package three;
import java.util.List;

/** 把 AST 打印成一棵树。用 instanceof 模式匹配判断节点类型——简单直观，适合学习。 */
public class AstPrinter {
    private final boolean showSlots;

    public AstPrinter(boolean showSlots) { this.showSlots = showSlots; }

    public void print(Program p) {
        System.out.println("Program");
        for (int i = 0; i < p.functions.size(); i++) function(p.functions.get(i), "", i == p.functions.size() - 1);
    }

    private String slot(int s) { return showSlots && s >= 0 ? "  [slot " + s + "]" : ""; }

    private static void line(String prefix, boolean last, String text) {
        System.out.println(prefix + (last ? "└── " : "├── ") + text);
    }

    private static String child(String prefix, boolean last) { return prefix + (last ? "    " : "│   "); }

    private void function(Function f, String prefix, boolean last) {
        StringBuilder sig = new StringBuilder("Function " + f.returnType.text + " " + f.name + "(");
        for (int i = 0; i < f.params.size(); i++) {
            sig.append(i > 0 ? ", int " : "int ").append(f.params.get(i).name).append(slot(f.params.get(i).slot));
        }
        sig.append(")");
        if (showSlots) sig.append("  frame=").append(f.frameSize);
        line(prefix, last, sig.toString());
        stmt(f.body, child(prefix, last), true);
    }

    private void stmt(Stmt s, String prefix, boolean last) {
        String p = child(prefix, last);
        if (s instanceof BlockStmt b) {
            line(prefix, last, "Block");
            for (int i = 0; i < b.stmts.size(); i++) stmt(b.stmts.get(i), p, i == b.stmts.size() - 1);
        } else if (s instanceof DeclStmt d) {
            line(prefix, last, "Decl int " + d.name + slot(d.slot));
            if (d.init != null) expr(d.init, p, true);
        } else if (s instanceof ReturnStmt r) {
            line(prefix, last, "Return");
            if (r.value != null) expr(r.value, p, true);
        } else if (s instanceof ExprStmt e) {
            line(prefix, last, "ExprStmt");
            expr(e.expr, p, true);
        }
    }

    private void expr(Expr e, String prefix, boolean last) {
        String p = child(prefix, last);
        if (e instanceof NumberExpr n) {
            line(prefix, last, "Number " + n.value);
        } else if (e instanceof VarExpr v) {
            line(prefix, last, "Var " + v.name + slot(v.slot));
        } else if (e instanceof AssignExpr a) {
            line(prefix, last, "Assign " + a.name + slot(a.slot));
            expr(a.value, p, true);
        } else if (e instanceof BinaryExpr b) {
            line(prefix, last, "Binary " + b.op);
            expr(b.lhs, p, false);
            expr(b.rhs, p, true);
        } else if (e instanceof UnaryExpr u) {
            line(prefix, last, "Unary " + u.op);
            expr(u.operand, p, true);
        } else if (e instanceof CallExpr c) {
            line(prefix, last, "Call " + c.callee);
            List<Expr> args = c.args;
            for (int i = 0; i < args.size(); i++) expr(args.get(i), p, i == args.size() - 1);
        }
    }
}
