// 用法：./ir program.c      解析 -> 语义分析 -> 生成三地址码
#include <fstream>
#include <iostream>
#include <sstream>
#include "irgen.hpp"
#include "parser.hpp"
#include "semantic.hpp"

int main(int argc, char** argv) {
    std::string path = argc > 1 ? argv[1] : "../../sample.c";
    std::ifstream in(path);
    if (!in) { std::cerr << "cannot open " << path << "\n"; return 1; }
    std::stringstream ss; ss << in.rdbuf();
    try {
        Program prog = Parser(tokenize(ss.str())).program();
        SemanticAnalyzer sema;
        sema.analyze(prog);
        if (!sema.errors().empty()) {
            for (auto& e : sema.errors()) std::cout << path << ": " << e << "\n";
            return 1;
        }
        for (auto& line : IrGenerator().generate(prog)) std::cout << line << "\n";
    } catch (const CompileError& e) {
        std::cout << path << ": " << e.what() << "\n";
        return 1;
    }
}
