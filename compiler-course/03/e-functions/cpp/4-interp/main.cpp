// 用法：./run [-t] program.c      解析 -> 语义分析 -> 解释执行 main()；-t 打印函数调用和栈帧
#include <fstream>
#include <iostream>
#include <sstream>
#include "interpreter.hpp"
#include "parser.hpp"
#include "semantic.hpp"

int main(int argc, char** argv) {
    bool trace = false;
    std::string path = "../../sample.c";
    for (int i = 1; i < argc; ++i) {
        std::string a = argv[i];
        if (a == "-t") trace = true; else path = a;
    }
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
        int result = Interpreter(prog, trace).run();
        std::cout << "main returned " << result << "\n";
    } catch (const std::exception& e) {
        std::cout << path << ": " << e.what() << "\n";
        return 1;
    }
}
