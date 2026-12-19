// 第 3E-5 步：中间代码生成——把 AST 翻译成三地址码（和第 3 章 d-ir 是同一种形式）。
//
// 和第 3 章相比多了两件事：
//   1. 变量名带上 slot：x$0 和 x$2 是两个不同的 x（外层和内层），不会搞混
//   2. 函数调用：先用 param 逐个传参，再 call，返回值放进临时变量
//
//   y = add(x, y);   ==>    param x$2
//                           param y$1
//                           t0 = call add, 2
//                           y$1 = t0
#pragma once
#include <string>
#include <vector>
#include "ast.hpp"

class IrGenerator {
public:
    std::vector<std::string> generate(const Program& prog) {
        for (auto& f : prog.functions) function(*f);
        return code_;
    }

private:
    std::vector<std::string> code_;
    int temp_ = 0;

    void emit(const std::string& s) { code_.push_back("    " + s); }
    std::string newTemp() { return "t" + std::to_string(temp_++); }
    static std::string var(const std::string& name, int slot) { return name + "$" + std::to_string(slot); }

    void function(const Function& f) {
        temp_ = 0;
        std::string head = f.name + ":";
        if (!f.params.empty()) {
            head += "        ; params";
            for (auto& p : f.params) head += " " + var(p.name, p.slot);
        }
        code_.push_back(head);
        stmt(*f.body);
        if (f.returnType == Type::Void) emit("return");
        code_.push_back("");
    }

    void stmt(const Stmt& s) {
        if (auto* b = dynamic_cast<const BlockStmt*>(&s)) {
            for (auto& st : b->stmts) stmt(*st);
        } else if (auto* d = dynamic_cast<const DeclStmt*>(&s)) {
            emit(var(d->name, d->slot) + " = " + (d->init ? expr(*d->init) : "0"));
        } else if (auto* r = dynamic_cast<const ReturnStmt*>(&s)) {
            emit(r->value ? "return " + expr(*r->value) : "return");
        } else if (auto* e = dynamic_cast<const ExprStmt*>(&s)) {
            expr(*e->expr, /*wantValue=*/false);
        }
    }

    // 返回"保存结果的地方"：数字、变量名或临时变量
    std::string expr(const Expr& e, bool wantValue = true) {
        if (auto* n = dynamic_cast<const NumberExpr*>(&e)) return std::to_string(n->value);
        if (auto* v = dynamic_cast<const VarExpr*>(&e)) return var(v->name, v->slot);
        if (auto* a = dynamic_cast<const AssignExpr*>(&e)) {
            std::string target = var(a->name, a->slot);
            emit(target + " = " + expr(*a->value));
            return target;
        }
        if (auto* u = dynamic_cast<const UnaryExpr*>(&e)) {
            std::string t = newTemp();
            emit(t + " = -" + expr(*u->operand));
            return t;
        }
        if (auto* b = dynamic_cast<const BinaryExpr*>(&e)) {
            std::string l = expr(*b->lhs), r = expr(*b->rhs);
            std::string t = newTemp();
            emit(t + " = " + l + " " + b->op + " " + r);
            return t;
        }
        if (auto* c = dynamic_cast<const CallExpr*>(&e)) {
            std::vector<std::string> args;
            for (auto& a : c->args) args.push_back(expr(*a));     // 先把所有实参算完
            for (auto& a : args) emit("param " + a);
            std::string n = std::to_string(args.size());
            if (!wantValue) {
                emit("call " + c->callee + ", " + n);
                return "";
            }
            std::string t = newTemp();
            emit(t + " = call " + c->callee + ", " + n);
            return t;
        }
        return "?";
    }
};
