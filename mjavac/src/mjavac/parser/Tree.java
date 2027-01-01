package mjavac.parser;

import java.util.List;

import mjavac.Source;

/**
 * 语法树：只记录"源码里写了什么"，名字全是字符串，没有类型，也不知道名字指的是谁。
 * 例如 a.b 在这里只是 Select(Ident a, "b")，a 是变量、类还是包名，要到 Attr 才知道。
 */
public sealed interface Tree {
    int pos();

    record Unit(Source source, List<Import> imports, List<ClassDecl> classes) { }

    /** import java.util.List; 或 import java.util.*;（name 不含 ".*"） */
    record Import(int pos, String name, boolean wildcard) implements Tree { }

    /** flags 直接用 class 文件里的访问标志，和 java.lang.reflect.Modifier 的值相同 */
    record Modifiers(int pos, int flags, boolean override) { }

    /** 类型的写法：name 是 "int"、"Dog" 或 "java.util.List"，dims 是后面 [] 的个数 */
    record TypeName(int pos, String name, int dims) implements Tree { }

    // ---------------------------------------------------------------- 声明

    /** 接口的 extends 列表也放在 interfaces 里 */
    record ClassDecl(int pos, Modifiers mods, String name, TypeName superclass, List<TypeName> interfaces,
                     List<Member> members) implements Tree { }

    sealed interface Member extends Tree { }
    record FieldDecl(int pos, Modifiers mods, TypeName type, String name, Expr init) implements Member { }
    /** 构造函数：name 是 "<init>"，returnType 是 null；抽象方法：body 是 null */
    record MethodDecl(int pos, Modifiers mods, TypeName returnType, String name, List<Param> params,
                      List<TypeName> thrown, Block body) implements Member { }
    record InitBlock(int pos, boolean isStatic, Block body) implements Member { }
    record Param(int pos, boolean isFinal, TypeName type, String name) implements Tree { }

    // ---------------------------------------------------------------- 语句

    sealed interface Stmt extends Tree { }
    /** end 是右大括号的位置，"missing return statement" 报在那里 */
    record Block(int pos, List<Stmt> stmts, int end) implements Stmt { }
    record LocalVar(int pos, boolean isFinal, TypeName type, String name, Expr init) implements Stmt { }
    record ExprStmt(int pos, Expr expr) implements Stmt { }
    record If(int pos, Expr cond, Stmt then, Stmt otherwise) implements Stmt { }
    record While(int pos, Expr cond, Stmt body) implements Stmt { }
    record DoWhile(int pos, Stmt body, Expr cond) implements Stmt { }
    record For(int pos, List<Stmt> init, Expr cond, List<Expr> step, Stmt body) implements Stmt { }
    record ForEach(int pos, LocalVar var, Expr array, Stmt body) implements Stmt { }
    record Return(int pos, Expr value) implements Stmt { }
    record Throw(int pos, Expr value) implements Stmt { }
    record Break(int pos) implements Stmt { }
    record Continue(int pos) implements Stmt { }
    record Switch(int pos, Expr selector, List<Case> cases) implements Stmt { }
    /** label 是 null 表示 default */
    record Case(int pos, Expr label, List<Stmt> stmts) implements Tree { }
    record Try(int pos, Block body, List<Catch> catches, Block finallyBody) implements Stmt { }
    record Catch(int pos, Param param, Block body) implements Tree { }
    record Synchronized(int pos, Expr lock, Block body) implements Stmt { }
    /** this(...) 或 super(...)，只能是构造函数的第一条语句 */
    record CtorCall(int pos, boolean isSuper, List<Expr> args) implements Stmt { }

    // ---------------------------------------------------------------- 表达式

    sealed interface Expr extends Tree { }
    /** value 为 null 就是 null 字面量 */
    record Literal(int pos, Object value) implements Expr { }
    record Ident(int pos, String name) implements Expr { }
    record This(int pos) implements Expr { }
    /** 只出现在 super.f 和 super.m() 里 */
    record Super(int pos) implements Expr { }
    record Select(int pos, Expr target, String name) implements Expr { }
    record Index(int pos, Expr array, Expr index) implements Expr { }
    /** target 为 null 表示直接写 m(...) */
    record Call(int pos, Expr target, String name, List<Expr> args) implements Expr { }
    record New(int pos, TypeName type, List<Expr> args) implements Expr { }
    /** new int[a][b][]：dimExprs 是 a、b，type.dims 是总维数 3 */
    record NewArray(int pos, TypeName type, List<Expr> dimExprs) implements Expr { }
    /** { 1, 2, 3 }；type 为 null 表示类型由左边的声明决定 */
    record ArrayInit(int pos, TypeName type, List<Expr> elements) implements Expr { }
    record Unary(int pos, String op, Expr operand) implements Expr { }
    record IncDec(int pos, String op, boolean prefix, Expr target) implements Expr { }
    record Binary(int pos, String op, Expr left, Expr right) implements Expr { }
    record InstanceOf(int pos, Expr expr, TypeName type) implements Expr { }
    record Cast(int pos, TypeName type, Expr expr) implements Expr { }
    record Conditional(int pos, Expr cond, Expr then, Expr otherwise) implements Expr { }
    record Assign(int pos, Expr target, Expr value) implements Expr { }
    /** op 是 "+"、"<<" 等，不含等号 */
    record CompoundAssign(int pos, String op, Expr target, Expr value) implements Expr { }
}
