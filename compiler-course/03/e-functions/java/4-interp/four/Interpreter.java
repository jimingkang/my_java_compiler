package four;


import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 第 3E-4 步：解释执行——直接遍历（已经过语义分析的）AST 来运行程序。
 *
 * 运行时的关键结构是"调用栈"：每调用一次函数，压入一个栈帧(Frame)，
 * 栈帧里有 frameSize 个槽位，变量按语义分析分配的 slot 存取：
 *
 *   main 调用 add(10, 4) 时：
 *   ┌───────────────────────────┐
 *   │ add : [a=10, b=4, sum=14] │  ← 栈顶，当前正在执行
 *   ├───────────────────────────┤
 *   │ main: [x=3, y=4, x=10]    │
 *   └───────────────────────────┘
 *
 * 因为每次调用都有自己的栈帧，递归调用之间的同名变量互不影响。
 */
public class Interpreter {
    public static class RuntimeError extends RuntimeException {
        public RuntimeError(int line, String msg) { super("runtime error at line " + line + ": " + msg); }
    }

    private record Frame(Function fn, int[] slots) { }

    /** 执行一条语句的结果：是否遇到了 return，以及返回值 */
    private record Flow(boolean returned, int value) {
        static final Flow NORMAL = new Flow(false, 0);
    }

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

    private int call(String name, int[] args, int line) {
        if (name.equals("print")) {                                   // 内置函数
            System.out.println((trace ? indent() + "print: " : "") + args[0]);
            return 0;
        }
        Function fn = funcs.get(name);
        if (stack.size() >= MAX_DEPTH) throw new RuntimeError(line, "stack overflow (recursion too deep)");

        Frame frame = new Frame(fn, new int[fn.frameSize]);
        for (int i = 0; i < args.length; i++) frame.slots()[fn.params.get(i).slot] = args[i];   // 传参 = 拷贝到新栈帧
        if (trace) {
            StringBuilder sb = new StringBuilder(indent() + "call " + name + "(");
            for (int i = 0; i < args.length; i++) sb.append(i > 0 ? ", " : "").append(fn.params.get(i).name).append("=").append(args[i]);
            System.out.println(sb + ")   frame size " + fn.frameSize);
        }
        stack.push(frame);
        Flow flow = exec(fn.body);
        if (trace) System.out.println(indent() + "return " + flow.value() + " from " + name + "   frame " + Arrays.toString(frame.slots()));
        stack.pop();                                                  // 栈帧销毁，局部变量随之消失
        return flow.value();
    }

    private int[] slots() { return stack.peek().slots(); }

    private Flow exec(Stmt s) {
        if (s instanceof BlockStmt b) {
            for (Stmt st : b.stmts) {
                Flow f = exec(st);
                if (f.returned()) return f;                           // return 要一路跳出所有嵌套的块
            }
            return Flow.NORMAL;
        }
        if (s instanceof DeclStmt d) {
            slots()[d.slot] = d.init != null ? eval(d.init) : 0;
            return Flow.NORMAL;
        }
        if (s instanceof ReturnStmt r) {
            return new Flow(true, r.value != null ? eval(r.value) : 0);
        }
        if (s instanceof ExprStmt e) {
            eval(e.expr);
        }
        return Flow.NORMAL;
    }

    private int eval(Expr e) {
        if (e instanceof NumberExpr n) return n.value;
        if (e instanceof VarExpr v) return slots()[v.slot];
        if (e instanceof AssignExpr a) return slots()[a.slot] = eval(a.value);
        if (e instanceof UnaryExpr u) return -eval(u.operand);
        if (e instanceof BinaryExpr b) {
            int l = eval(b.lhs), r = eval(b.rhs);
            switch (b.op) {
                case '+': return l + r;
                case '-': return l - r;
                case '*': return l * r;
                default:
                    if (r == 0) throw new RuntimeError(b.line, "division by zero");
                    return l / r;
            }
        }
        if (e instanceof CallExpr c) {
            List<Expr> argExprs = c.args;
            int[] args = new int[argExprs.size()];
            for (int i = 0; i < args.length; i++) args[i] = eval(argExprs.get(i));   // 先在调用者的栈帧里算好实参
            return call(c.callee, args, c.line);
        }
        throw new RuntimeError(e.line, "unknown expression");
    }
}
