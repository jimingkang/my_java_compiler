import java.util.ArrayList;
import java.util.List;

/**
 * 语义分析：3E 的检查（作用域、未声明、重复声明、参数个数、void 当值用、return）
 * 加上本步新增的：
 *   - break / continue 必须在循环里
 *   - for (int i = ...) 里声明的 i 只在 for 里有效（for 自己是一层作用域）
 *   - 本语言只有 int：指针 * &、数组 []、结构体 . -> 能解析，但在这里报"不支持"
 */
public class SemanticAnalyzer {
    private final SymbolTable table;
    private final List<String> errors = new ArrayList<>();
    private Function current;
    private int loopDepth = 0;

    public SemanticAnalyzer(boolean trace) { table = new SymbolTable(trace); }

    public List<String> errors() { return errors; }
    public SymbolTable table() { return table; }

    public void analyze(Program prog) {
        for (Function f : prog.functions) {                      // 第 1 遍：登记函数签名
            var sym = new SymbolTable.FuncSymbol(f.name, f.returnType, f.params.size(), f.line, false);
            if (!table.declareFunction(sym)) {
                var old = table.findFunction(f.name);
                error(f.line, "function '" + f.name + "' already defined" + (old.builtin() ? " (built-in)" : " at line " + old.line()));
            }
        }
        var mainFn = table.findFunction("main");
        if (mainFn == null || mainFn.builtin()) error(0, "no 'main' function");
        else if (mainFn.arity() != 0 || !mainFn.returnType().equals("int")) error(mainFn.line(), "main must be 'int main()'");

        for (Function f : prog.functions) function(f);           // 第 2 遍：检查函数体
    }

    private void error(int line, String msg) { errors.add((line > 0 ? "line " + line + ": " : "") + msg); }

    private void function(Function f) {
        current = f;
        table.beginFunction(f.name);
        table.enterScope();
        for (Param p : f.params) {
            var v = table.declare(p.name, p.line);
            if (v == null) error(p.line, "duplicate parameter '" + p.name + "'");
            else p.slot = v.slot();
        }
        block(f.body);
        table.exitScope();
        f.frameSize = table.endFunction();
        // 有了 if 以后，"最后一条是 return" 不再是好的检查（if/else 两边都 return 也行），
        // 所以 int 函数没有 return 时运行期返回 0，和很多 C 编译器的行为一样，这里不报错。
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
            for (Declarator v : d.vars) {
                if (v.init != null) value(v.init);
                var old = table.lookupCurrent(v.name);
                if (old != null) error(v.line, "'" + v.name + "' already declared in this scope at line " + old.line());
                else v.slot = table.declare(v.name, v.line).slot();
            }
        } else if (s instanceof ExprStmt e) {
            if (e.expr != null) expr(e.expr);
        } else if (s instanceof IfStmt i) {
            value(i.cond);
            stmt(i.then);
            if (i.otherwise != null) stmt(i.otherwise);
        } else if (s instanceof WhileStmt w) {
            value(w.cond);
            loop(w.body);
        } else if (s instanceof DoWhileStmt w) {
            loop(w.body);
            value(w.cond);
        } else if (s instanceof ForStmt f) {
            table.enterScope();                                  // for 的 init 里声明的变量只在 for 里有效
            if (f.init != null) stmt(f.init);
            if (f.cond != null) value(f.cond);
            if (f.step != null) expr(f.step);
            loop(f.body);
            table.exitScope();
        } else if (s instanceof BreakStmt || s instanceof ContinueStmt) {
            if (loopDepth == 0) error(s.line, "'" + (s instanceof BreakStmt ? "break" : "continue") + "' outside of a loop");
        } else if (s instanceof ReturnStmt r) {
            if (current.returnType.equals("void") && r.value != null) error(r.line, "void function '" + current.name + "' cannot return a value");
            if (current.returnType.equals("int") && r.value == null) error(r.line, "int function '" + current.name + "' must return a value");
            if (r.value != null) value(r.value);
        }
    }

    private void loop(Stmt body) {
        loopDepth++;
        stmt(body);
        loopDepth--;
    }

    private void value(Expr e) {
        if (expr(e).equals("void")) error(e.line, "void value used in an expression");
    }

    /** 返回表达式的类型："int" 或 "void" */
    private String expr(Expr e) {
        if (e instanceof Num || e instanceof SizeofType) return "int";
        if (e instanceof Var v) {
            var sym = table.lookup(v.name);
            if (sym != null) v.slot = sym.slot();
            else error(v.line, table.findFunction(v.name) != null
                    ? "'" + v.name + "' is a function; did you mean " + v.name + "(...)?"
                    : "undeclared variable '" + v.name + "'");
            return "int";
        }
        if (e instanceof Assign a) {
            value(a.value);
            target(a.target, a.op);
            return "int";
        }
        if (e instanceof Binary b) {
            if (b.op.equals(",")) { expr(b.left); return expr(b.right); }   // 逗号的左边可以是 void
            value(b.left);
            value(b.right);
            return "int";
        }
        if (e instanceof Cond c) {
            value(c.cond);
            value(c.then);
            value(c.otherwise);
            return "int";
        }
        if (e instanceof Prefix p) {
            if (p.op.equals("*") || p.op.equals("&")) {
                error(p.line, "pointer operator '" + p.op + "' is not supported: this language only has int (pointers: course ch. 93)");
                return "int";
            }
            if (p.op.equals("++") || p.op.equals("--")) target(p.operand, p.op);
            else if (p.op.equals("sizeof")) expr(p.operand);           // sizeof 不计算操作数，但名字要存在
            else value(p.operand);
            return "int";
        }
        if (e instanceof Postfix p) {
            target(p.operand, p.op);
            return "int";
        }
        if (e instanceof Cast c) {
            if (c.type.endsWith("*")) error(c.line, "pointer cast is not supported");
            value(c.operand);
            return "int";
        }
        if (e instanceof Unsupported u) {
            error(u.line, u.what + " " + u.text + " is not supported: this language only has int");
            return "int";
        }
        if (e instanceof Call c) {
            for (Expr arg : c.args) value(arg);
            var f = table.findFunction(c.callee);
            if (f == null) {
                error(c.line, table.lookup(c.callee) != null
                        ? "'" + c.callee + "' is a variable, not a function"
                        : "call to undefined function '" + c.callee + "'");
                return "int";
            }
            if (c.args.size() != f.arity())
                error(c.line, "'" + c.callee + "' expects " + f.arity() + " argument(s), got " + c.args.size());
            return f.returnType();
        }
        return "int";
    }

    /**
     * 赋值、++、-- 的目标。语法分析已经保证它是左值（变量、*p、a[i]、s.f）；
     * 本语言只支持变量，其余几种在 expr() 里报"不支持"。
     */
    private void target(Expr t, String op) {
        expr(t);
    }
}
