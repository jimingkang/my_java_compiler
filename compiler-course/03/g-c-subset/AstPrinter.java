/** 打印语句树；表达式用全加括号形式显示在一行里，方便看清优先级 */
public class AstPrinter {
    private final boolean showSlots;

    public AstPrinter(boolean showSlots) { this.showSlots = showSlots; }

    public void print(Program p) {
        System.out.println("Program");
        for (int i = 0; i < p.functions.size(); i++) {
            Function f = p.functions.get(i);
            boolean last = i == p.functions.size() - 1;
            StringBuilder sig = new StringBuilder("Function " + f.returnType + " " + f.name + "(");
            for (int k = 0; k < f.params.size(); k++)
                sig.append(k > 0 ? ", " : "").append("int ").append(f.params.get(k).name).append(slot(f.params.get(k).slot));
            sig.append(")").append(showSlots ? "  frame=" + f.frameSize : "");
            line("", last, sig.toString());
            stmt(f.body, child("", last), true);
        }
    }

    private String slot(int s) { return showSlots && s >= 0 ? "@" + s : ""; }

    private static void line(String prefix, boolean last, String text) {
        System.out.println(prefix + (last ? "└── " : "├── ") + text);
    }

    private static String child(String prefix, boolean last) { return prefix + (last ? "    " : "│   "); }

    private String ex(Expr e) {
        Expr.showSlots = showSlots;
        return e.show();
    }

    private void stmt(Stmt s, String prefix, boolean last) {
        String p = child(prefix, last);
        if (s instanceof BlockStmt b) {
            line(prefix, last, "Block");
            for (int i = 0; i < b.stmts.size(); i++) stmt(b.stmts.get(i), p, i == b.stmts.size() - 1);
        } else if (s instanceof DeclStmt d) {
            StringBuilder sb = new StringBuilder("Decl int ");
            for (int i = 0; i < d.vars.size(); i++) {
                Declarator v = d.vars.get(i);
                sb.append(i > 0 ? ", " : "").append(v.name).append(slot(v.slot));
                if (v.init != null) sb.append(" = ").append(ex(v.init));
            }
            line(prefix, last, sb.toString());
        } else if (s instanceof ExprStmt e) {
            line(prefix, last, e.expr == null ? "Empty ;" : ex(e.expr));
        } else if (s instanceof IfStmt i) {
            line(prefix, last, "If " + ex(i.cond));
            stmt(i.then, p, i.otherwise == null);
            if (i.otherwise != null) {
                line(p, true, "Else");
                stmt(i.otherwise, child(p, true), true);
            }
        } else if (s instanceof WhileStmt w) {
            line(prefix, last, "While " + ex(w.cond));
            stmt(w.body, p, true);
        } else if (s instanceof DoWhileStmt w) {
            line(prefix, last, "DoWhile " + ex(w.cond));
            stmt(w.body, p, true);
        } else if (s instanceof ForStmt f) {
            line(prefix, last, "For  cond=" + (f.cond == null ? "-" : ex(f.cond)) + "  step=" + (f.step == null ? "-" : ex(f.step)));
            if (f.init != null) stmt(f.init, p, false);
            stmt(f.body, p, true);
        } else if (s instanceof BreakStmt) {
            line(prefix, last, "Break");
        } else if (s instanceof ContinueStmt) {
            line(prefix, last, "Continue");
        } else if (s instanceof ReturnStmt r) {
            line(prefix, last, "Return" + (r.value == null ? "" : " " + ex(r.value)));
        }
    }
}
