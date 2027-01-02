package four;




import java.util.ArrayList;
import java.util.List;

/**
 * 第 3E-3 步：语义分析。语法正确不代表程序有意义，例如：
 *
 *   int f() { return y; }      语法没问题，但 y 没有声明
 *   add(1);                    add 要 2 个参数
 *   int z = print(1);          print 是 void，不能当值用
 *
 * 语义分析遍历 AST，一边维护符号表一边检查，并把每个变量的 slot 写回 AST，
 * 后面的解释器和中间代码生成直接用 slot，不再需要按名字查找。
 */
public class SemanticAnalyzer {
    private final SymbolTable table;
    private final List<String> errors = new ArrayList<>();
    private Function current;

    public SemanticAnalyzer(boolean trace) { table = new SymbolTable(trace); }

    public List<String> errors() { return errors; }
    public SymbolTable table() { return table; }

    public void analyze(Program prog) {
        // 第 1 遍：只登记所有函数的签名——这样 main 可以调用写在它后面的函数
        for (Function f : prog.functions) {
            var sym = new SymbolTable.FuncSymbol(f.name, f.returnType, f.params.size(), f.line, false);
            if (!table.declareFunction(sym)) {
                var old = table.findFunction(f.name);
                error(f.line, "function '" + f.name + "' already defined"
                        + (old.builtin() ? " (built-in)" : " at line " + old.line()));
            }
        }
        var mainFn = table.findFunction("main");
        if (mainFn == null || mainFn.builtin()) error(0, "no 'main' function");
        else if (mainFn.arity() != 0 || mainFn.returnType() != Type.INT) error(mainFn.line(), "main must be 'int main()'");

        // 第 2 遍：逐个检查函数体
        for (Function f : prog.functions) function(f);
    }

    private void error(int line, String msg) {
        errors.add((line > 0 ? "line " + line + ": " : "") + msg);
    }

    private void function(Function f) {
        current = f;
        table.beginFunction(f.name);
        table.enterScope();                        // 参数单独一层
        for (Param p : f.params) {
            var v = table.declare(p.name, p.line);
            if (v == null) error(p.line, "duplicate parameter '" + p.name + "'");
            else p.slot = v.slot();
        }
        block(f.body);
        table.exitScope();
        f.frameSize = table.endFunction();

        if (f.returnType == Type.INT
                && (f.body.stmts.isEmpty() || !(f.body.stmts.get(f.body.stmts.size() - 1) instanceof ReturnStmt)))
            error(f.line, "int function '" + f.name + "' must end with a return statement");
    }

    private void block(BlockStmt b) {
        table.enterScope();
        for (Stmt s : b.stmts) stmt(s);
        table.exitScope();
    }

    private void stmt(Stmt s) {
        if (s instanceof BlockStmt b) {
            block(b);
        } else if (s instanceof DeclStmt d) {
            // 先检查初始化表达式，再声明变量：int x = x; 右边的 x 指外层的 x（或报未声明）
            if (d.init != null) value(d.init);
            var old = table.lookupCurrent(d.name);
            if (old != null) {
                error(d.line, "'" + d.name + "' already declared in this scope at line " + old.line());
            } else {
                d.slot = table.declare(d.name, d.line).slot();
            }
        } else if (s instanceof ReturnStmt r) {
            if (current.returnType == Type.VOID && r.value != null)
                error(r.line, "void function '" + current.name + "' cannot return a value");
            if (current.returnType == Type.INT && r.value == null)
                error(r.line, "int function '" + current.name + "' must return a value");
            if (r.value != null) value(r.value);
        } else if (s instanceof ExprStmt e) {
            expr(e.expr);                          // 语句里可以调用 void 函数
        }
    }

    /** 需要"一个值"的地方：表达式类型必须是 int */
    private void value(Expr e) {
        if (expr(e) == Type.VOID) error(e.line, "void value used in an expression");
    }

    /** 返回表达式的类型 */
    private Type expr(Expr e) {
        if (e instanceof NumberExpr) return Type.INT;
        if (e instanceof VarExpr v) {
            var sym = table.lookup(v.name);
            if (sym != null) v.slot = sym.slot();
            else error(v.line, "undeclared variable '" + v.name + "'");
            return Type.INT;
        }
        if (e instanceof AssignExpr a) {
            value(a.value);
            var sym = table.lookup(a.name);
            if (sym != null) a.slot = sym.slot();
            else error(a.line, "assignment to undeclared variable '" + a.name + "'");
            return Type.INT;
        }
        if (e instanceof BinaryExpr b) {
            value(b.lhs);
            value(b.rhs);
            return Type.INT;
        }
        if (e instanceof UnaryExpr u) {
            value(u.operand);
            return Type.INT;
        }
        if (e instanceof CallExpr c) {
            for (Expr arg : c.args) value(arg);
            var f = table.findFunction(c.callee);
            if (f == null) {
                error(c.line, "call to undefined function '" + c.callee + "'");
                return Type.INT;
            }
            if (c.args.size() != f.arity())
                error(c.line, "'" + c.callee + "' expects " + f.arity() + " argument(s), got " + c.args.size());
            return f.returnType();
        }
        return Type.INT;
    }
}
