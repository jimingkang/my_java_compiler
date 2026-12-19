// 用法：./check program.c      语义分析：打印符号表的变化、检查错误、打印带 slot 的 AST
#include <fstream>
#include <iostream>
#include <sstream>
#include "ast_printer.hpp"
#include "parser.hpp"
#include "semantic.hpp"

int main(int argc, char** argv) {
    std::string path = argc > 1 ? argv[1] : "../../sample.c";
    std::ifstream in(path);
    if (!in) { std::cerr << "cannot open " << path << "\n"; return 1; }
    std::stringstream ss; ss << in.rdbuf();
    try {
        Program prog = Parser(tokenize(ss.str())).program();

        std::cout << "== 符号表的变化\n";
        SemanticAnalyzer sema(true);
        sema.analyze(prog);

        std::cout << "\n== 函数表\n";
        for (auto& [name, f] : sema.table().functions())
            std::cout << "  " << typeName(f.returnType) << " " << name << "/" << f.arity
                      << (f.builtin ? "  (built-in)" : "  line " + std::to_string(f.line)) << "\n";

        if (!sema.errors().empty()) {
            std::cout << "\n== 语义错误\n";
            for (auto& e : sema.errors()) std::cout << "  " << path << ": " << e << "\n";
            return 1;
        }
        std::cout << "\n== 带 slot 的 AST\n";
        AstPrinter(true).print(prog);
    } catch (const CompileError& e) {
        std::cout << path << ": " << e.what() << "\n";
        return 1;
    }
}
