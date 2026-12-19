// 词法分析：把源代码切成 token。
// 和第 3 章 a-lexer 相比，新增了关键字(int void return)、标识符、逗号、花括号、减号、除号、等号。
#pragma once
#include <cctype>
#include <stdexcept>
#include <string>
#include <string_view>
#include <vector>

enum class Tok {
    End,
    Int, Void, Return,           // 关键字
    Ident, Number,
    Plus, Minus, Star, Slash,    // + - * /
    Assign,                      // =
    LParen, RParen, LBrace, RBrace,
    Comma, Semi
};

inline std::string_view tokName(Tok t) {
    static constexpr std::string_view names[] = {
        "EOF", "int", "void", "return", "IDENT", "NUMBER",
        "+", "-", "*", "/", "=", "(", ")", "{", "}", ",", ";"};
    return names[static_cast<int>(t)];
}

struct Token {
    Tok kind;
    std::string text;
    int line;
};

struct CompileError : std::runtime_error {
    int line;
    CompileError(int line, const std::string& msg)
        : std::runtime_error("line " + std::to_string(line) + ": " + msg), line(line) {}
};

inline std::vector<Token> tokenize(std::string_view src) {
    std::vector<Token> out;
    int line = 1;
    size_t i = 0;
    while (i < src.size()) {
        char c = src[i];
        if (c == '\n') { ++line; ++i; continue; }
        if (std::isspace(static_cast<unsigned char>(c))) { ++i; continue; }
        if (c == '/' && i + 1 < src.size() && src[i + 1] == '/') {           // 行注释
            while (i < src.size() && src[i] != '\n') ++i;
            continue;
        }
        if (std::isalpha(static_cast<unsigned char>(c)) || c == '_') {
            size_t start = i;
            while (i < src.size() && (std::isalnum(static_cast<unsigned char>(src[i])) || src[i] == '_')) ++i;
            std::string word(src.substr(start, i - start));
            Tok k = word == "int" ? Tok::Int : word == "void" ? Tok::Void
                  : word == "return" ? Tok::Return : Tok::Ident;
            out.push_back({k, word, line});
            continue;
        }
        if (std::isdigit(static_cast<unsigned char>(c))) {
            size_t start = i;
            while (i < src.size() && std::isdigit(static_cast<unsigned char>(src[i]))) ++i;
            out.push_back({Tok::Number, std::string(src.substr(start, i - start)), line});
            continue;
        }
        Tok k;
        switch (c) {
            case '+': k = Tok::Plus; break;
            case '-': k = Tok::Minus; break;
            case '*': k = Tok::Star; break;
            case '/': k = Tok::Slash; break;
            case '=': k = Tok::Assign; break;
            case '(': k = Tok::LParen; break;
            case ')': k = Tok::RParen; break;
            case '{': k = Tok::LBrace; break;
            case '}': k = Tok::RBrace; break;
            case ',': k = Tok::Comma; break;
            case ';': k = Tok::Semi; break;
            default: throw CompileError(line, std::string("unknown character '") + c + "'");
        }
        out.push_back({k, std::string(1, c), line});
        ++i;
    }
    out.push_back({Tok::End, "", line});
    return out;
}
