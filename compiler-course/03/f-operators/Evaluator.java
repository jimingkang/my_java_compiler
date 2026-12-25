import java.util.Map;

/**
 * 求值器：在一个"变量名 -> int"的环境里计算表达式，用来验证每个运算符的语义。
 *
 * 只支持 int：指针（* &）、数组下标、结构体成员、函数调用能解析，但这里不能求值，
 * 函数调用在 g-c-subset 里实现，指针/数组/结构体在课程第 76 章以后。
 */
public class Evaluator {
    public static class EvalError extends RuntimeException {
        public EvalError(String msg) { super(msg); }
    }

    private final Map<String, Integer> env;

    public Evaluator(Map<String, Integer> env) { this.env = env; }

    public int eval(Expr e) {
        if (e instanceof Num n) return n.value;
        if (e instanceof Var v) return get(v.name);
        if (e instanceof Binary b) return binary(b);
        if (e instanceof Assign a) {
            String name = varName(a.target, a.op);
            int value = a.op.equals("=")
                    ? eval(a.value)
                    : arith(a.op.substring(0, a.op.length() - 1), get(name), eval(a.value));   // a += 3 就是 a = a + 3
            env.put(name, value);
            return value;                                       // 赋值表达式的值就是赋进去的值，所以 a = b = 1 能工作
        }
        if (e instanceof Cond c) return eval(c.cond) != 0 ? eval(c.then) : eval(c.otherwise);   // 只算一边
        if (e instanceof Prefix p) return prefix(p);
        if (e instanceof Postfix p) {
            String name = varName(p.operand, p.op);
            int old = get(name);
            env.put(name, p.op.equals("++") ? old + 1 : old - 1);
            return old;                                         // 后缀：返回修改前的值
        }
        if (e instanceof Cast c) {
            int v = eval(c.operand);
            if (c.type.equals("int")) return v;
            if (c.type.equals("char")) return (byte) v;         // 截断成 8 位
            throw new EvalError("pointer cast needs pointers");
        }
        if (e instanceof SizeofType s) return s.type.endsWith("*") ? 8 : s.type.equals("char") ? 1 : 4;
        if (e instanceof Call) throw new EvalError("function call: see g-c-subset");
        if (e instanceof Index) throw new EvalError("array index needs arrays (course ch. 76+)");
        if (e instanceof Member) throw new EvalError("struct member needs structs (course ch. 94+)");
        throw new EvalError("cannot evaluate " + e.show());
    }

    private int get(String name) {
        Integer v = env.get(name);
        if (v == null) throw new EvalError("undefined variable '" + name + "'");
        return v;
    }

    private static String varName(Expr target, String op) {
        if (target instanceof Var v) return v.name;
        throw new EvalError("'" + op + "' on " + target.show() + " needs pointers/arrays/structs");
    }

    private int binary(Binary b) {
        switch (b.op) {
            case ",":  eval(b.left); return eval(b.right);                          // 先算左边、丢掉，结果是右边
            case "&&": return eval(b.left) != 0 && eval(b.right) != 0 ? 1 : 0;       // 短路：左边为假就不算右边
            case "||": return eval(b.left) != 0 || eval(b.right) != 0 ? 1 : 0;       // 短路：左边为真就不算右边
            default:   return arith(b.op, eval(b.left), eval(b.right));
        }
    }

    static int arith(String op, int l, int r) {
        switch (op) {
            case "+":  return l + r;
            case "-":  return l - r;
            case "*":  return l * r;
            case "/":  if (r == 0) throw new EvalError("division by zero"); return l / r;
            case "%":  if (r == 0) throw new EvalError("division by zero"); return l % r;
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
            default: throw new EvalError("unknown operator " + op);
        }
    }

    private int prefix(Prefix p) {
        switch (p.op) {
            case "++": case "--": {
                String name = varName(p.operand, p.op);
                int v = get(name) + (p.op.equals("++") ? 1 : -1);
                env.put(name, v);
                return v;                                       // 前缀：返回修改后的值
            }
            case "+": return eval(p.operand);
            case "-": return -eval(p.operand);
            case "!": return eval(p.operand) == 0 ? 1 : 0;
            case "~": return ~eval(p.operand);
            case "sizeof": return 4;                            // 这里所有表达式都是 int；sizeof 不计算操作数
            default: throw new EvalError("'" + p.op + "' needs pointers (course ch. 93)");
        }
    }
}
