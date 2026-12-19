// 把 AST 打印成一棵树。用 dynamic_cast 判断节点类型——简单直观，适合学习。
#pragma once
#include <iostream>
#include <string>
#include "ast.hpp"

class AstPrinter {
public:
    explicit AstPrinter(bool showSlots = false) : showSlots_(showSlots) {}

    void print(const Program& p) {
        std::cout << "Program\n";
        for (size_t i = 0; i < p.functions.size(); ++i)
            function(*p.functions[i], "", i + 1 == p.functions.size());
    }

private:
    bool showSlots_;

    std::string slot(int s) const { return showSlots_ && s >= 0 ? "  [slot " + std::to_string(s) + "]" : ""; }

    static void line(const std::string& prefix, bool last, const std::string& text) {
        std::cout << prefix << (last ? "└── " : "├── ") << text << "\n";
    }
    static std::string child(const std::string& prefix, bool last) { return prefix + (last ? "    " : "│   "); }

    void function(const Function& f, const std::string& prefix, bool last) {
        std::string sig = std::string("Function ") + typeName(f.returnType) + " " + f.name + "(";
        for (size_t i = 0; i < f.params.size(); ++i) sig += (i ? ", int " : "int ") + f.params[i].name + slot(f.params[i].slot);
        sig += ")";
        if (showSlots_) sig += "  frame=" + std::to_string(f.frameSize);
        line(prefix, last, sig);
        stmt(*f.body, child(prefix, last), true);
    }

    void stmt(const Stmt& s, const std::string& prefix, bool last) {
        std::string p = child(prefix, last);
        if (auto* b = dynamic_cast<const BlockStmt*>(&s)) {
            line(prefix, last, "Block");
            for (size_t i = 0; i < b->stmts.size(); ++i) stmt(*b->stmts[i], p, i + 1 == b->stmts.size());
        } else if (auto* d = dynamic_cast<const DeclStmt*>(&s)) {
            line(prefix, last, "Decl int " + d->name + slot(d->slot));
            if (d->init) expr(*d->init, p, true);
        } else if (auto* r = dynamic_cast<const ReturnStmt*>(&s)) {
            line(prefix, last, "Return");
            if (r->value) expr(*r->value, p, true);
        } else if (auto* e = dynamic_cast<const ExprStmt*>(&s)) {
            line(prefix, last, "ExprStmt");
            expr(*e->expr, p, true);
        }
    }

    void expr(const Expr& e, const std::string& prefix, bool last) {
        std::string p = child(prefix, last);
        if (auto* n = dynamic_cast<const NumberExpr*>(&e)) {
            line(prefix, last, "Number " + std::to_string(n->value));
        } else if (auto* v = dynamic_cast<const VarExpr*>(&e)) {
            line(prefix, last, "Var " + v->name + slot(v->slot));
        } else if (auto* a = dynamic_cast<const AssignExpr*>(&e)) {
            line(prefix, last, "Assign " + a->name + slot(a->slot));
            expr(*a->value, p, true);
        } else if (auto* b = dynamic_cast<const BinaryExpr*>(&e)) {
            line(prefix, last, std::string("Binary ") + b->op);
            expr(*b->lhs, p, false);
            expr(*b->rhs, p, true);
        } else if (auto* u = dynamic_cast<const UnaryExpr*>(&e)) {
            line(prefix, last, std::string("Unary ") + u->op);
            expr(*u->operand, p, true);
        } else if (auto* c = dynamic_cast<const CallExpr*>(&e)) {
            line(prefix, last, "Call " + c->callee);
            for (size_t i = 0; i < c->args.size(); ++i) expr(*c->args[i], p, i + 1 == c->args.size());
        }
    }
};
