// 第 3E-1 步：递归下降识别完整程序（只检查语法，不建树）。
// 和第 3 章的六条规则一样：EBNF 里每个非终结符对应一个方法；
// { ... } 变成 while 循环，[ ... ] 变成 if，| 变成看 lookahead 选分支。
#pragma once
#include <iostream>
#include <string>
#include <vector>
#include "lexer.hpp"

class Recognizer {
public:
    explicit Recognizer(std::vector<Token> toks, bool trace = false)
        : toks_(std::move(toks)), trace_(trace) {}

    // program = { function } EOF
    void program() {
        Enter e(this, "program");
        while (!at(Tok::End)) function();
    }

private:
    std::vector<Token> toks_;
    size_t pos_ = 0;
    bool trace_;
    int depth_ = 0;

    // 打印"进入了哪条规则"，缩进表示调用深度——这就是语法树的形状
    struct Enter {
        Recognizer* r;
        Enter(Recognizer* r, const char* rule) : r(r) {
            if (r->trace_)
                std::cout << std::string(r->depth_ * 2, ' ') << rule
                          << "   <next: " << (r->peek().text.empty() ? "EOF" : r->peek().text) << ">\n";
            ++r->depth_;
        }
        ~Enter() { --r->depth_; }
    };

    const Token& peek(int k = 0) const { return toks_[std::min(pos_ + k, toks_.size() - 1)]; }
    bool at(Tok k, int ahead = 0) const { return peek(ahead).kind == k; }
    void advance() { if (!at(Tok::End)) ++pos_; }
    void expect(Tok k) {
        if (!at(k))
            throw CompileError(peek().line, "expected '" + std::string(tokName(k)) + "' but got '" +
                                                (peek().text.empty() ? "EOF" : peek().text) + "'");
        advance();
    }

    // function = type IDENT "(" [ params ] ")" block
    void function() {
        Enter e(this, "function");
        if (at(Tok::Int) || at(Tok::Void)) advance();
        else throw CompileError(peek().line, "expected 'int' or 'void' at start of function");
        expect(Tok::Ident);
        expect(Tok::LParen);
        if (!at(Tok::RParen)) params();
        expect(Tok::RParen);
        block();
    }

    // params = "int" IDENT { "," "int" IDENT }
    void params() {
        Enter e(this, "params");
        expect(Tok::Int); expect(Tok::Ident);
        while (at(Tok::Comma)) { advance(); expect(Tok::Int); expect(Tok::Ident); }
    }

    // block = "{" { statement } "}"
    void block() {
        Enter e(this, "block");
        expect(Tok::LBrace);
        while (!at(Tok::RBrace) && !at(Tok::End)) statement();
        expect(Tok::RBrace);
    }

    // statement = declaration | "return" [expression] ";" | block | expression ";"
    void statement() {
        Enter e(this, "statement");
        if (at(Tok::Int)) { declaration(); return; }
        if (at(Tok::LBrace)) { block(); return; }
        if (at(Tok::Return)) {
            advance();
            if (!at(Tok::Semi)) expression();
            expect(Tok::Semi);
            return;
        }
        expression();
        expect(Tok::Semi);
    }

    // declaration = "int" IDENT [ "=" expression ] ";"
    void declaration() {
        Enter e(this, "declaration");
        expect(Tok::Int);
        expect(Tok::Ident);
        if (at(Tok::Assign)) { advance(); expression(); }
        expect(Tok::Semi);
    }

    // expression = assignment
    void expression() { Enter e(this, "expression"); assignment(); }

    // assignment = IDENT "=" assignment | additive
    // 两个分支都可能以 IDENT 开头，所以要向前看 2 个 token 才能决定（LL(2)）
    void assignment() {
        Enter e(this, "assignment");
        if (at(Tok::Ident) && at(Tok::Assign, 1)) {
            advance(); advance();
            assignment();
        } else {
            additive();
        }
    }

    // additive = term { ("+" | "-") term }
    void additive() {
        Enter e(this, "additive");
        term();
        while (at(Tok::Plus) || at(Tok::Minus)) { advance(); term(); }
    }

    // term = unary { ("*" | "/") unary }
    void term() {
        Enter e(this, "term");
        unary();
        while (at(Tok::Star) || at(Tok::Slash)) { advance(); unary(); }
    }

    // unary = "-" unary | primary
    void unary() {
        if (at(Tok::Minus)) { advance(); unary(); return; }
        primary();
    }

    // primary = NUMBER | IDENT | IDENT "(" [args] ")" | "(" expression ")"
    void primary() {
        Enter e(this, "primary");
        if (at(Tok::Number)) { advance(); return; }
        if (at(Tok::Ident)) {
            advance();
            if (at(Tok::LParen)) {                 // 函数调用
                advance();
                if (!at(Tok::RParen)) {
                    expression();
                    while (at(Tok::Comma)) { advance(); expression(); }
                }
                expect(Tok::RParen);
            }
            return;
        }
        if (at(Tok::LParen)) { advance(); expression(); expect(Tok::RParen); return; }
        throw CompileError(peek().line, "expected number, variable, call or '(' but got '" +
                                            (peek().text.empty() ? "EOF" : peek().text) + "'");
    }
};
