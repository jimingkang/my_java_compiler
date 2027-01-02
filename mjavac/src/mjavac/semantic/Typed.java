package mjavac.semantic;

import java.util.List;

import mjavac.symbol.ClassSymbol;
import mjavac.symbol.FieldSymbol;
import mjavac.symbol.LocalSymbol;
import mjavac.symbol.MethodSymbol;
import mjavac.symbol.Type;
import mjavac.symbol.Type.Prim;

/**
 * 类型树：语义分析的结果。和语法树比，名字全部换成了符号，每个表达式都有类型，省略的东西都补上了：
 *   x           → Local(x) 或 Field(This, x) 或 Field(null, x)
 *   speak()     → Call(This, Animal.speak())
 *   1 + 2L      → Binary(Convert(1, long), 2L)
 *   for-each    → 普通 for
 * 后面的 Flow 和 Gen 只看这棵树，不再按名字查任何东西。
 */
public sealed interface Typed {
    int pos();

    /** 一个类的全部代码。initializers 是字段初值和 { } 块，按源码顺序排列。 */
    record ClassBody(ClassSymbol symbol, List<Initializer> initializers, List<MethodBody> methods) { }
    record Initializer(boolean isStatic, Stmt stmt) { }
    record MethodBody(MethodSymbol symbol, List<LocalSymbol> params, Block body) { }

    /** break / continue 跳到哪个循环或 switch */
    final class Target {
        public final boolean isLoop;
        public Target(boolean isLoop) { this.isLoop = isLoop; }
    }

    // ---------------------------------------------------------------- 语句

    sealed interface Stmt extends Typed { }
    record Block(int pos, List<Stmt> stmts, int end) implements Stmt { }
    record LocalVar(int pos, LocalSymbol symbol, Expr init) implements Stmt { }
    record ExprStmt(int pos, Expr expr) implements Stmt { }
    record If(int pos, Expr cond, Stmt then, Stmt otherwise) implements Stmt { }
    record While(int pos, Expr cond, Stmt body, Target target) implements Stmt { }
    record DoWhile(int pos, Stmt body, Expr cond, Target target) implements Stmt { }
    /** cond 为 null 表示一直循环 */
    record For(int pos, List<Stmt> init, Expr cond, List<Stmt> step, Stmt body, Target target) implements Stmt { }
    record Return(int pos, Expr value) implements Stmt { }
    record Throw(int pos, Expr value) implements Stmt { }
    record Break(int pos, Target target) implements Stmt { }
    record Continue(int pos, Target target) implements Stmt { }
    record Switch(int pos, Expr selector, List<Case> cases, Target target) implements Stmt { }
    /** label 是 null 表示 default */
    record Case(int pos, Integer label, List<Stmt> stmts) { }
    record Try(int pos, Block body, List<Catch> catches, Block finallyBody) implements Stmt { }
    record Catch(int pos, LocalSymbol param, ClassSymbol type, Block body) { }
    record Synchronized(int pos, Expr lock, Block body) implements Stmt { }
    record CtorCall(int pos, MethodSymbol constructor, boolean isSuper, List<Expr> args) implements Stmt { }

    // ---------------------------------------------------------------- 表达式

    sealed interface Expr extends Typed { Type type(); }

    /** 常量。int 及更窄的类型和 char 都存成 Integer */
    record Const(int pos, Object value, Type type) implements Expr { }
    record Local(int pos, LocalSymbol symbol) implements Expr {
        public Type type() { return symbol.type; }
    }
    /** receiver 为 null 表示静态字段。site 是从哪个类型访问的，写进 class 文件。 */
    record Field(int pos, Expr receiver, FieldSymbol symbol, ClassSymbol site) implements Expr {
        public Type type() { return symbol.type; }
    }
    record ArrayLength(int pos, Expr array) implements Expr {
        public Type type() { return Prim.INT; }
    }
    record Index(int pos, Expr array, Expr index, Type type) implements Expr { }
    record This(int pos, ClassSymbol type) implements Expr { }
    /** isSuper：super.m()，固定调用父类的版本，不做动态分派 */
    record Call(int pos, Expr receiver, MethodSymbol symbol, ClassSymbol site, boolean isSuper, List<Expr> args) implements Expr {
        public Type type() { return symbol.returnType; }
    }
    record New(int pos, MethodSymbol constructor, List<Expr> args) implements Expr {
        public Type type() { return constructor.owner; }
    }
    record NewArray(int pos, Type type, List<Expr> dims) implements Expr { }
    record ArrayLiteral(int pos, Type.Array type, List<Expr> elements) implements Expr { }
    /** ! - ~ */
    record Unary(int pos, String op, Expr operand, Type type) implements Expr { }
    /** operandType 是两边共同的类型：1 < 2L 按 long 比较，结果是 boolean。移位的右边例外，总是 int。 */
    record Binary(int pos, String op, Expr left, Expr right, Type operandType, Type type) implements Expr { }
    record Concat(int pos, Expr left, Expr right, ClassSymbol type) implements Expr { }
    record Convert(int pos, Expr expr, Type type) implements Expr { }
    record InstanceOf(int pos, Expr expr, Type target) implements Expr {
        public Type type() { return Prim.BOOLEAN; }
    }
    record Conditional(int pos, Expr cond, Expr then, Expr otherwise, Type type) implements Expr { }
    record Assign(int pos, Expr target, Expr value) implements Expr {
        public Type type() { return target.type(); }
    }
    /** target = (类型)(target op value)，target 只求值一次。x++ 就是 +1，postfix 表示结果取旧值。 */
    record CompoundAssign(int pos, Expr target, String op, Expr value, Type opType, boolean postfix) implements Expr {
        public Type type() { return target.type(); }
    }
    /** 分析失败的表达式 */
    record Bad(int pos) implements Expr {
        public Type type() { return Prim.ERROR; }
    }
}
