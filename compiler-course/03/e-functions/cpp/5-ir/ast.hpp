// 抽象语法树（AST）。
// 语法分析树会记下每一条规则（expression -> assignment -> additive -> ...），
// AST 只保留"程序是什么"：1 + 2 就是一个 Binary(+) 节点和两个 Number 子节点，
// 中间那一串 additive/term/unary/primary 层次都被丢掉了——优先级已经体现在树的形状里。
#pragma once
#include <memory>
#include <string>
#include <vector>

// ---------- 表达式 ----------
struct Expr {
    int line = 0;
    virtual ~Expr() = default;
};
using ExprPtr = std::unique_ptr<Expr>;

struct NumberExpr : Expr { int value = 0; };

// 变量引用。slot 由第 3 步语义分析填写：变量在函数栈帧里的位置
struct VarExpr : Expr {
    std::string name;
    int slot = -1;
};

struct AssignExpr : Expr {
    std::string name;
    ExprPtr value;
    int slot = -1;
};

struct BinaryExpr : Expr {
    char op = '+';            // + - * /
    ExprPtr lhs, rhs;
};

struct UnaryExpr : Expr {
    char op = '-';
    ExprPtr operand;
};

struct CallExpr : Expr {
    std::string callee;
    std::vector<ExprPtr> args;
};

// ---------- 语句 ----------
struct Stmt {
    int line = 0;
    virtual ~Stmt() = default;
};
using StmtPtr = std::unique_ptr<Stmt>;

struct DeclStmt : Stmt {      // int x = 1;
    std::string name;
    ExprPtr init;             // 可以为空
    int slot = -1;
};

struct ReturnStmt : Stmt { ExprPtr value; };   // value 可以为空（void 函数）

struct BlockStmt : Stmt { std::vector<StmtPtr> stmts; };   // { ... }，一个新的作用域

struct ExprStmt : Stmt { ExprPtr expr; };      // add(1, 2);

// ---------- 函数和程序 ----------
enum class Type { Int, Void };

inline const char* typeName(Type t) { return t == Type::Int ? "int" : "void"; }

struct Param {
    std::string name;
    int line = 0;
    int slot = -1;
};

struct Function {
    Type returnType = Type::Int;
    std::string name;
    std::vector<Param> params;
    std::unique_ptr<BlockStmt> body;
    int line = 0;
    int frameSize = 0;        // 第 3 步填写：栈帧里一共要几个变量槽位
};

struct Program {
    std::vector<std::unique_ptr<Function>> functions;
};
