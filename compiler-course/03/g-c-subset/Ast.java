import java.util.ArrayList;
import java.util.List;

/*
 * AST = f-operators 的表达式节点（加上 line、slot）+ 3E 的语句和函数节点 + 控制流语句。
 */

// ======================= 表达式 =======================
abstract class Expr {
    int line;
    static boolean showSlots = false;   // 为 true 时变量显示成 name@slot（打印语义分析结果时用）
    abstract String show();             // 全加括号形式
}

class Num extends Expr {
    int value;
    String show() { return String.valueOf(value); }
}

class Var extends Expr {
    String name;
    int slot = -1;                // 语义分析填写
    String show() { return showSlots && slot >= 0 ? name + "@" + slot : name; }
}

class Binary extends Expr {
    String op;
    Expr left, right;
    String show() { return "(" + left.show() + " " + op + " " + right.show() + ")"; }
}

class Assign extends Expr {
    String op;
    Expr target, value;
    String show() { return "(" + target.show() + " " + op + " " + value.show() + ")"; }
}

class Cond extends Expr {
    Expr cond, then, otherwise;
    String show() { return "(" + cond.show() + " ? " + then.show() + " : " + otherwise.show() + ")"; }
}

class Prefix extends Expr {
    String op;
    Expr operand;
    String show() { return "(" + op + (op.equals("sizeof") ? " " : "") + operand.show() + ")"; }
}

class Postfix extends Expr {
    String op;
    Expr operand;
    String show() { return "(" + operand.show() + op + ")"; }
}

class Cast extends Expr {
    String type;
    Expr operand;
    String show() { return "((" + type + ")" + operand.show() + ")"; }
}

class SizeofType extends Expr {
    String type;
    String show() { return "(sizeof(" + type + "))"; }
}

class Call extends Expr {
    String callee;
    List<Expr> args = new ArrayList<>();
    String show() {
        StringBuilder sb = new StringBuilder(callee).append("(");
        for (int i = 0; i < args.size(); i++) sb.append(i > 0 ? ", " : "").append(args.get(i).show());
        return sb.append(")").toString();
    }
}

/** 能解析但本语言（只有 int）不支持的后缀：a[i]  s.f  p->f，语义分析阶段报错 */
class Unsupported extends Expr {
    String what;
    String text;
    String show() { return text; }
}

// ======================= 语句 =======================
abstract class Stmt {
    int line;
}

/** int a = 1, b; —— 一条声明可以有多个变量 */
class DeclStmt extends Stmt {
    List<Declarator> vars = new ArrayList<>();
}

class Declarator {
    String name;
    Expr init;
    int line;
    int slot = -1;
}

class BlockStmt extends Stmt {
    List<Stmt> stmts = new ArrayList<>();
}

class ExprStmt extends Stmt {
    Expr expr;                    // 可以为 null：空语句 ;
}

class IfStmt extends Stmt {
    Expr cond;
    Stmt then, otherwise;         // otherwise 可以为 null
}

class WhileStmt extends Stmt {
    Expr cond;
    Stmt body;
}

class DoWhileStmt extends Stmt {
    Stmt body;
    Expr cond;
}

/** for (init; cond; step) body；init 可以是声明，它的作用域只在 for 里 */
class ForStmt extends Stmt {
    Stmt init;                    // DeclStmt 或 ExprStmt，可以为 null
    Expr cond, step;              // 可以为 null
    Stmt body;
}

class BreakStmt extends Stmt { }

class ContinueStmt extends Stmt { }

class ReturnStmt extends Stmt {
    Expr value;
}

// ======================= 函数和程序 =======================
class Param {
    String name;
    int line;
    int slot = -1;
}

class Function {
    String returnType;            // "int" / "void"
    String name;
    List<Param> params = new ArrayList<>();
    BlockStmt body;
    int line;
    int frameSize;
}

class Program {
    List<Function> functions = new ArrayList<>();
}
