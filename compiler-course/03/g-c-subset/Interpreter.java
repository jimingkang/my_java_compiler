import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/**
 * 解释器 = 3E 的调用栈 + f-operators 的运算符语义 + 控制流。
 *
 * 3E 里 exec() 只需要知道"有没有 return"；有了循环之后，一条语句执行完可能有 4 种结果：
 *   NORMAL    正常执行完，继续下一条
 *   BREAK     遇到 break：一路跳出，直到最近的循环
 *   CONTINUE  遇到 continue：一路跳出，直到最近的循环，进入下一轮
 *   RETURN    遇到 return：一路跳出，直到函数调用处
 */
public class Interpreter {
    public static class RuntimeError extends RuntimeException {
        public RuntimeError(int line, String msg) { super("runtime error at line " + line + ": " + msg); }
    }

    private enum Kind { NORMAL, BREAK, CONTINUE, RETURN }

    private record Flow(Kind kind, int value) {
        static final Flow NORMAL = new Flow(Kind.NORMAL, 0);
    }

    private record Frame(Function fn, int[] slots) { }

    private static final int MAX_DEPTH = 1000;

    private final Map<String, Function> funcs = new HashMap<>();
    private final Deque<Frame> stack = new ArrayDeque<>();
    private final boolean trace;

    public Interpreter(Program prog, boolean trace) {
        this.trace = trace;
        for (Function f : prog.functions) funcs.put(f.name, f);
    }

    public int run() { return call("main", new int[0], 0); }

    private String indent() { return "  ".repeat(stack.size()); }

    private int[] slots() { return stack.peek().slots(); }

    // ======================= 函数调用 =======================
    private int call(String name, int[] args, int line) {
        if (name.equals("print")) {
            System.out.println((trace ? indent() + "print: " : "") + args[0]);
            return 0;
        }
        Function fn = funcs.get(name);
        if (stack.size() >= MAX_DEPTH) throw new RuntimeError(line, "stack overflow (recursion too deep)");
        Frame frame = new Frame(fn, new int[fn.frameSize]);
        for (int i = 0; i < args.length; i++) frame.slots()[fn.params.get(i).slot] = args[i];
        if (trace) {
            StringBuilder sb = new StringBuilder(indent() + "call " + name + "(");
            for (int i = 0; i < args.length; i++) sb.append(i > 0 ? ", " : "").append(fn.params.get(i).name).append("=").append(args[i]);
            System.out.println(sb + ")");
        }
        stack.push(frame);
        Flow flow = exec(fn.body);
        stack.pop();
        int result = flow.kind() == Kind.RETURN ? flow.value() : 0;
        if (trace) System.out.println(indent() + "return " + result + " from " + name + "   frame " + Arrays.toString(frame.slots()));
        return result;
    }

    // ======================= 语句 =======================
    private Flow exec(Stmt s) {
        if (s instanceof BlockStmt b) {
            for (Stmt st : b.stmts) {
                Flow f = exec(st);
                if (f.kind() != Kind.NORMAL) return f;          // break/continue/return 都要跳出块
            }
            return Flow.NORMAL;
        }
        if (s instanceof DeclStmt d) {
            for (Declarator v : d.vars) slots()[v.slot] = v.init != null ? eval(v.init) : 0;
            return Flow.NORMAL;
        }
        if (s instanceof ExprStmt e) {
            if (e.expr != null) eval(e.expr);
            return Flow.NORMAL;
        }
        if (s instanceof IfStmt i) {
            if (eval(i.cond) != 0) return exec(i.then);
            return i.otherwise != null ? exec(i.otherwise) : Flow.NORMAL;
        }
        if (s instanceof WhileStmt w) {
            while (eval(w.cond) != 0) {
                Flow f = exec(w.body);
                if (f.kind() == Kind.BREAK) break;
                if (f.kind() == Kind.RETURN) return f;
                // CONTINUE 和 NORMAL 一样：回到条件判断
            }
            return Flow.NORMAL;
        }
        if (s instanceof DoWhileStmt w) {
            do {
                Flow f = exec(w.body);
                if (f.kind() == Kind.BREAK) break;
                if (f.kind() == Kind.RETURN) return f;
            } while (eval(w.cond) != 0);
            return Flow.NORMAL;
        }
        if (s instanceof ForStmt f) {
            if (f.init != null) exec(f.init);
            while (f.cond == null || eval(f.cond) != 0) {
                Flow fl = exec(f.body);
                if (fl.kind() == Kind.BREAK) break;
                if (fl.kind() == Kind.RETURN) return fl;
                if (f.step != null) eval(f.step);                // continue 也要执行 step
            }
            return Flow.NORMAL;
        }
        if (s instanceof BreakStmt) return new Flow(Kind.BREAK, 0);
        if (s instanceof ContinueStmt) return new Flow(Kind.CONTINUE, 0);
        if (s instanceof ReturnStmt r) return new Flow(Kind.RETURN, r.value != null ? eval(r.value) : 0);
        throw new RuntimeError(s.line, "unknown statement");
    }

    // ======================= 表达式 =======================
    private int eval(Expr e) {
        if (e instanceof Num n) return n.value;
        if (e instanceof Var v) return slots()[v.slot];
        if (e instanceof Binary b) {
            switch (b.op) {
                case ",":  eval(b.left); return eval(b.right);
                case "&&": return eval(b.left) != 0 && eval(b.right) != 0 ? 1 : 0;   // 短路
                case "||": return eval(b.left) != 0 || eval(b.right) != 0 ? 1 : 0;   // 短路
                default:   return arith(b.op, eval(b.left), eval(b.right), b.line);
            }
        }
        if (e instanceof Assign a) {
            int slot = ((Var) a.target).slot;
            int v = a.op.equals("=") ? eval(a.value)
                    : arith(a.op.substring(0, a.op.length() - 1), slots()[slot], eval(a.value), a.line);
            return slots()[slot] = v;
        }
        if (e instanceof Cond c) return eval(c.cond) != 0 ? eval(c.then) : eval(c.otherwise);
        if (e instanceof Prefix p) {
            switch (p.op) {
                case "++": return ++slots()[((Var) p.operand).slot];
                case "--": return --slots()[((Var) p.operand).slot];
                case "+":  return eval(p.operand);
                case "-":  return -eval(p.operand);
                case "!":  return eval(p.operand) == 0 ? 1 : 0;
                case "~":  return ~eval(p.operand);
                case "sizeof": return 4;
                default: throw new RuntimeError(p.line, "unsupported operator " + p.op);
            }
        }
        if (e instanceof Postfix p) {
            int slot = ((Var) p.operand).slot;
            return p.op.equals("++") ? slots()[slot]++ : slots()[slot]--;
        }
        if (e instanceof Cast c) return c.type.equals("char") ? (byte) eval(c.operand) : eval(c.operand);
        if (e instanceof SizeofType s) return s.type.equals("char") ? 1 : 4;
        if (e instanceof Call c) {
            int[] args = new int[c.args.size()];
            for (int i = 0; i < args.length; i++) args[i] = eval(c.args.get(i));
            return call(c.callee, args, c.line);
        }
        throw new RuntimeError(e.line, "cannot evaluate " + e.show());
    }

    private static int arith(String op, int l, int r, int line) {
        switch (op) {
            case "+":  return l + r;
            case "-":  return l - r;
            case "*":  return l * r;
            case "/":  if (r == 0) throw new RuntimeError(line, "division by zero"); return l / r;
            case "%":  if (r == 0) throw new RuntimeError(line, "division by zero"); return l % r;
            case "<<": return l << r;
            case ">>": return l >> r;
            case "<":  return l < r ? 1 : 0;
            case ">":  return l > r ? 1 : 0;
            case "<=": return l <= r ? 1 : 0;
            case ">=": return l >= r ? 1 : 0;
            case "==": return l == r ? 1 : 0;
            case "!=": return l != r ? 1 : 0;
            case "&":  return l & r;
            case "^":  return l ^ r;
            case "|":  return l | r;
            default: throw new RuntimeError(line, "unknown operator " + op);
        }
    }
}
