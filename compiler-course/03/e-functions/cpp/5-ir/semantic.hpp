// 第 3E-3 步：语义分析。语法正确不代表程序有意义，例如：
//
//   int f() { return y; }      语法没问题，但 y 没有声明
//   add(1);                    add 要 2 个参数
//   int z = print(1);          print 是 void，不能当值用
//
// 语义分析遍历 AST，一边维护符号表一边检查，并把每个变量的 slot 写回 AST，
// 后面的解释器和中间代码生成直接用 slot，不再需要按名字查找。
#pragma once
#include <string>
#include <vector>
#include "ast.hpp"
#include "lexer.hpp"
#include "symbol_table.hpp"

class SemanticAnalyzer {
public:
    explicit SemanticAnalyzer(bool trace = false) : table_(trace) {}

    const std::vector<std::string>& errors() const { return errors_; }
    const SymbolTable& table() const { return table_; }

    void analyze(Program& prog) {
        // 第 1 遍：只登记所有函数的签名——这样 main 可以调用写在它后面的函数
        for (auto& f : prog.functions) {
            if (!table_.declareFunction({f->name, f->returnType, static_cast<int>(f->params.size()), f->line, false})) {
                auto* old = table_.findFunction(f->name);
                error(f->line, "function '" + f->name + "' already defined" +
                                   (old->builtin ? " (built-in)" : " at line " + std::to_string(old->line)));
            }
        }
        auto* mainFn = table_.findFunction("main");
        if (!mainFn || mainFn->builtin) error(0, "no 'main' function");
        else if (mainFn->arity != 0 || mainFn->returnType != Type::Int) error(mainFn->line, "main must be 'int main()'");

        // 第 2 遍：逐个检查函数体
        for (auto& f : prog.functions) function(*f);
    }

private:
    SymbolTable table_;
    std::vector<std::string> errors_;
    const Function* current_ = nullptr;

    void error(int line, const std::string& msg) {
        errors_.push_back((line ? "line " + std::to_string(line) + ": " : "") + msg);
    }

    void function(Function& f) {
        current_ = &f;
        table_.beginFunction(f.name);
        table_.enterScope();                        // 参数单独一层
        for (auto& p : f.params) {
            auto v = table_.declare(p.name, p.line);
            if (!v) error(p.line, "duplicate parameter '" + p.name + "'");
            else p.slot = v->slot;
        }
        block(*f.body);
        table_.exitScope();
        f.frameSize = table_.endFunction();

        if (f.returnType == Type::Int &&
            (f.body->stmts.empty() || !dynamic_cast<ReturnStmt*>(f.body->stmts.back().get())))
            error(f.line, "int function '" + f.name + "' must end with a return statement");
    }

    void block(BlockStmt& b) {
        table_.enterScope();
        for (auto& s : b.stmts) stmt(*s);
        table_.exitScope();
    }

    void stmt(Stmt& s) {
        if (auto* b = dynamic_cast<BlockStmt*>(&s)) {
            block(*b);
        } else if (auto* d = dynamic_cast<DeclStmt*>(&s)) {
            // 先检查初始化表达式，再声明变量：int x = x; 里右边的 x 指外层的 x（或报未声明）
            if (d->init) value(*d->init);
            if (auto* old = table_.lookupCurrent(d->name)) {
                error(d->line, "'" + d->name + "' already declared in this scope at line " + std::to_string(old->line));
            } else {
                d->slot = table_.declare(d->name, d->line)->slot;
            }
        } else if (auto* r = dynamic_cast<ReturnStmt*>(&s)) {
            if (current_->returnType == Type::Void && r->value)
                error(r->line, "void function '" + current_->name + "' cannot return a value");
            if (current_->returnType == Type::Int && !r->value)
                error(r->line, "int function '" + current_->name + "' must return a value");
            if (r->value) value(*r->value);
        } else if (auto* e = dynamic_cast<ExprStmt*>(&s)) {
            expr(*e->expr);                         // 语句里可以调用 void 函数
        }
    }

    // 需要"一个值"的地方：表达式类型必须是 int
    void value(Expr& e) {
        if (expr(e) == Type::Void) error(e.line, "void value used in an expression");
    }

    // 返回表达式的类型
    Type expr(Expr& e) {
        if (dynamic_cast<NumberExpr*>(&e)) return Type::Int;
        if (auto* v = dynamic_cast<VarExpr*>(&e)) {
            if (auto* sym = table_.lookup(v->name)) v->slot = sym->slot;
            else error(v->line, "undeclared variable '" + v->name + "'");
            return Type::Int;
        }
        if (auto* a = dynamic_cast<AssignExpr*>(&e)) {
            value(*a->value);
            if (auto* sym = table_.lookup(a->name)) a->slot = sym->slot;
            else error(a->line, "assignment to undeclared variable '" + a->name + "'");
            return Type::Int;
        }
        if (auto* b = dynamic_cast<BinaryExpr*>(&e)) {
            value(*b->lhs);
            value(*b->rhs);
            return Type::Int;
        }
        if (auto* u = dynamic_cast<UnaryExpr*>(&e)) {
            value(*u->operand);
            return Type::Int;
        }
        if (auto* c = dynamic_cast<CallExpr*>(&e)) {
            for (auto& arg : c->args) value(*arg);
            auto* f = table_.findFunction(c->callee);
            if (!f) {
                error(c->line, "call to undefined function '" + c->callee + "'");
                return Type::Int;
            }
            if (static_cast<int>(c->args.size()) != f->arity)
                error(c->line, "'" + c->callee + "' expects " + std::to_string(f->arity) + " argument(s), got " +
                                   std::to_string(c->args.size()));
            return f->returnType;
        }
        return Type::Int;
    }
};
