package three;
import java.util.ArrayList;
import java.util.List;

/*
 * 抽象语法树（AST）。
 * 语法分析树会记下每一条规则（expression -> assignment -> additive -> ...），
 * AST 只保留"程序是什么"：1 + 2 就是一个 three.BinaryExpr(+) 节点和两个 three.NumberExpr 子节点，
 * 中间那一串 additive/term/unary/primary 层次都被丢掉了——优先级已经体现在树的形状里。
 *
 * 所有节点类都放在这个文件里（包内可见），方便对照阅读。
 */

// ---------- 表达式 ----------
abstract class Expr {
    int line;
}

class NumberExpr extends Expr {
    int value;
}

/** 变量引用。slot 由第 3 步语义分析填写：变量在函数栈帧里的位置 */
class VarExpr extends Expr {
    String name;
    int slot = -1;
}

class AssignExpr extends Expr {
    String name;
    Expr value;
    int slot = -1;
}

class BinaryExpr extends Expr {
    char op;          // + - * /
    Expr lhs, rhs;
}

class UnaryExpr extends Expr {
    char op = '-';
    Expr operand;
}

class CallExpr extends Expr {
    String callee;
    List<Expr> args = new ArrayList<>();
}

// ---------- 语句 ----------
abstract class Stmt {
    int line;
}

/** int x = 1; */
class DeclStmt extends Stmt {
    String name;
    Expr init;        // 可以为 null
    int slot = -1;
}

/** return expr;  value 可以为 null（void 函数） */
class ReturnStmt extends Stmt {
    Expr value;
}

/** { ... }，一个新的作用域 */
class BlockStmt extends Stmt {
    List<Stmt> stmts = new ArrayList<>();
}

/** add(1, 2); */
class ExprStmt extends Stmt {
    Expr expr;
}

// ---------- 函数和程序 ----------
enum Type {
    INT("int"), VOID("void");

    final String text;

    Type(String text) { this.text = text; }
}

class Param {
    String name;
    int line;
    int slot = -1;

    Param(String name, int line) { this.name = name; this.line = line; }
}

class Function {
    Type returnType;
    String name;
    List<Param> params = new ArrayList<>();
    BlockStmt body;
    int line;
    int frameSize;    // 第 3 步填写：栈帧里一共要几个变量槽位
}

class Program {
    List<Function> functions = new ArrayList<>();
}
