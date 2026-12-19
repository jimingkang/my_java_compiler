// 用法：./ast program.c      解析并打印 AST
#include <fstream>
#include <iostream>
#include <sstream>
#include "ast_printer.hpp"
#include "parser.hpp"

int main(int argc, char** argv) {
    std::string path = argc > 1 ? argv[1] : "../../sample.c";
    std::ifstream in(path);
    if (!in) { std::cerr << "cannot open " << path << "\n"; return 1; }
    std::stringstream ss; ss << in.rdbuf();
    try {
        Program prog = Parser(tokenize(ss.str())).program();
        AstPrinter().print(prog);
    } catch (const CompileError& e) {
        std::cout << path << ": " << e.what() << "\n";
        return 1;
    }
}
