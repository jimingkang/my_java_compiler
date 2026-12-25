import java.util.List;

/*
 * 表达式的 AST。C 的 40 多个运算符，按"形状"只有这几种节点。
 * show() 把树打印成"全加括号"的形式，一眼就能看出优先级和结合性：
 *     a = b += c * d - e   ==>   (a = (b += ((c * d) - e)))
 */
abstract class Expr {
    abstract String show();
}

class Num extends Expr {
    final int value;
    Num(int value) { this.value = value; }
    String show() { return String.valueOf(value); }
}

class Var extends Expr {
    final String name;
    Var(String name) { this.name = name; }
    String show() { return name; }
}

/** 二元运算：算术、移位、比较、位运算、逻辑、逗号 */
class Binary extends Expr {
    final String op;
    final Expr left, right;
    Binary(String op, Expr left, Expr right) { this.op = op; this.left = left; this.right = right; }
    String show() { return "(" + left.show() + " " + op + " " + right.show() + ")"; }
}

/** 赋值：= += -= *= /= %= <<= >>= &= ^= |= */
class Assign extends Expr {
    final String op;
    final Expr target, value;
    Assign(String op, Expr target, Expr value) { this.op = op; this.target = target; this.value = value; }
    String show() { return "(" + target.show() + " " + op + " " + value.show() + ")"; }
}

/** 条件运算 c ? a : b */
class Cond extends Expr {
    final Expr cond, then, otherwise;
    Cond(Expr cond, Expr then, Expr otherwise) { this.cond = cond; this.then = then; this.otherwise = otherwise; }
    String show() { return "(" + cond.show() + " ? " + then.show() + " : " + otherwise.show() + ")"; }
}

/** 前缀一元运算：++x --x +x -x !x ~x *p &x sizeof x */
class Prefix extends Expr {
    final String op;
    final Expr operand;
    Prefix(String op, Expr operand) { this.op = op; this.operand = operand; }
    String show() { return "(" + op + (op.equals("sizeof") ? " " : "") + operand.show() + ")"; }
}

/** 后缀 x++ x-- */
class Postfix extends Expr {
    final String op;
    final Expr operand;
    Postfix(String op, Expr operand) { this.op = op; this.operand = operand; }
    String show() { return "(" + operand.show() + op + ")"; }
}

/** 类型转换 (int)x，以及 sizeof(int) 里的类型 */
class Cast extends Expr {
    final String type;
    final Expr operand;
    Cast(String type, Expr operand) { this.type = type; this.operand = operand; }
    String show() { return "((" + type + ")" + operand.show() + ")"; }
}

class SizeofType extends Expr {
    final String type;
    SizeofType(String type) { this.type = type; }
    String show() { return "(sizeof(" + type + "))"; }
}

/** 函数调用 f(a, b) */
class Call extends Expr {
    final Expr fn;
    final List<Expr> args;
    Call(Expr fn, List<Expr> args) { this.fn = fn; this.args = args; }
    String show() {
        StringBuilder sb = new StringBuilder(fn.show()).append("(");
        for (int i = 0; i < args.size(); i++) sb.append(i > 0 ? ", " : "").append(args.get(i).show());
        return sb.append(")").toString();
    }
}

/** 下标 a[i] */
class Index extends Expr {
    final Expr array, index;
    Index(Expr array, Expr index) { this.array = array; this.index = index; }
    String show() { return "(" + array.show() + "[" + index.show() + "])"; }
}

/** 成员访问 s.f 和 p->f */
class Member extends Expr {
    final String op;   // "." 或 "->"
    final Expr object;
    final String field;
    Member(String op, Expr object, String field) { this.op = op; this.object = object; this.field = field; }
    String show() { return "(" + object.show() + op + field + ")"; }
}
