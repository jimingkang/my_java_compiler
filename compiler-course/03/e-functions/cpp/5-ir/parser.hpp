// 第 3E-2 步：在递归下降的同时构建 AST。
// 和第 3 章 d-ir 的做法一样：每个方法返回一个值——那时返回临时变量名，这里返回 AST 节点。
#pragma once
#include "ast.hpp"
#include "lexer.hpp"

class Parser {
public:
    explicit Parser(std::vector<Token> toks) : toks_(std::move(toks)) {}

    // program = { function } EOF
    Program program() {
        Program p;
        while (!at(Tok::End)) p.functions.push_back(function());
        return p;
    }

private:
    std::vector<Token> toks_;
    size_t pos_ = 0;

    const Token& peek(int k = 0) const { return toks_[std::min(pos_ + k, toks_.size() - 1)]; }
    bool at(Tok k, int ahead = 0) const { return peek(ahead).kind == k; }
    const Token& advance() { const Token& t = peek(); if (!at(Tok::End)) ++pos_; return t; }
    const Token& expect(Tok k) {
        if (!at(k))
            throw CompileError(peek().line, "expected '" + std::string(tokName(k)) + "' but got '" +
                                                (peek().text.empty() ? "EOF" : peek().text) + "'");
        return advance();
    }

    template <class T> static std::unique_ptr<T> make(int line) {
        auto n = std::make_unique<T>();
        n->line = line;
        return n;
    }

    // function = type IDENT "(" [ params ] ")" block
    std::unique_ptr<Function> function() {
        auto f = std::make_unique<Function>();
        f->line = peek().line;
        if (at(Tok::Int)) f->returnType = Type::Int;
        else if (at(Tok::Void)) f->returnType = Type::Void;
        else throw CompileError(peek().line, "expected 'int' or 'void' at start of function");
        advance();
        f->name = expect(Tok::Ident).text;
        expect(Tok::LParen);
        if (!at(Tok::RParen)) {                    // params = "int" IDENT { "," "int" IDENT }
            param(*f);
            while (at(Tok::Comma)) { advance(); param(*f); }
        }
        expect(Tok::RParen);
        f->body = block();
        return f;
    }

    void param(Function& f) {
        expect(Tok::Int);
        const Token& id = expect(Tok::Ident);
        f.params.push_back({id.text, id.line});
    }

    // block = "{" { statement } "}"
    std::unique_ptr<BlockStmt> block() {
        auto b = make<BlockStmt>(expect(Tok::LBrace).line);
        while (!at(Tok::RBrace) && !at(Tok::End)) b->stmts.push_back(statement());
        expect(Tok::RBrace);
        return b;
    }

    // statement = declaration | "return" [expression] ";" | block | expression ";"
    StmtPtr statement() {
        if (at(Tok::Int)) {                         // declaration = "int" IDENT [ "=" expression ] ";"
            auto d = make<DeclStmt>(advance().line);
            d->name = expect(Tok::Ident).text;
            if (at(Tok::Assign)) { advance(); d->init = expression(); }
            expect(Tok::Semi);
            return d;
        }
        if (at(Tok::LBrace)) return block();
        if (at(Tok::Return)) {
            auto r = make<ReturnStmt>(advance().line);
            if (!at(Tok::Semi)) r->value = expression();
            expect(Tok::Semi);
            return r;
        }
        auto s = make<ExprStmt>(peek().line);
        s->expr = expression();
        expect(Tok::Semi);
        return s;
    }

    // expression = assignment
    ExprPtr expression() { return assignment(); }

    // assignment = IDENT "=" assignment | additive     （向前看 2 个 token）
    ExprPtr assignment() {
        if (at(Tok::Ident) && at(Tok::Assign, 1)) {
            auto a = make<AssignExpr>(peek().line);
            a->name = advance().text;
            advance();                               // =
            a->value = assignment();                 // 递归在右边 => 右结合
            return a;
        }
        return additive();
    }

    // additive = term { ("+" | "-") term }        循环在左边 => 左结合
    ExprPtr additive() {
        ExprPtr left = term();
        while (at(Tok::Plus) || at(Tok::Minus)) {
            auto b = make<BinaryExpr>(peek().line);
            b->op = advance().text[0];
            b->lhs = std::move(left);
            b->rhs = term();
            left = std::move(b);
        }
        return left;
    }

    // term = unary { ("*" | "/") unary }
    ExprPtr term() {
        ExprPtr left = unary();
        while (at(Tok::Star) || at(Tok::Slash)) {
            auto b = make<BinaryExpr>(peek().line);
            b->op = advance().text[0];
            b->lhs = std::move(left);
            b->rhs = unary();
            left = std::move(b);
        }
        return left;
    }

    // unary = "-" unary | primary
    ExprPtr unary() {
        if (at(Tok::Minus)) {
            auto u = make<UnaryExpr>(advance().line);
            u->operand = unary();
            return u;
        }
        return primary();
    }

    // primary = NUMBER | IDENT | IDENT "(" [args] ")" | "(" expression ")"
    ExprPtr primary() {
        if (at(Tok::Number)) {
            auto n = make<NumberExpr>(peek().line);
            n->value = std::stoi(advance().text);
            return n;
        }
        if (at(Tok::Ident)) {
            if (at(Tok::LParen, 1)) {                // 函数调用
                auto c = make<CallExpr>(peek().line);
                c->callee = advance().text;
                advance();                           // (
                if (!at(Tok::RParen)) {
                    c->args.push_back(expression());
                    while (at(Tok::Comma)) { advance(); c->args.push_back(expression()); }
                }
                expect(Tok::RParen);
                return c;
            }
            auto v = make<VarExpr>(peek().line);
            v->name = advance().text;
            return v;
        }
        if (at(Tok::LParen)) {
            advance();
            ExprPtr e = expression();
            expect(Tok::RParen);
            return e;                                // 括号不产生节点
        }
        throw CompileError(peek().line, "expected number, variable, call or '(' but got '" +
                                            (peek().text.empty() ? "EOF" : peek().text) + "'");
    }
};
