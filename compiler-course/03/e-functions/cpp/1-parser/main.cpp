// 用法：./parse [-t] program.c      -t 打印每条规则的进入过程
#include <fstream>
#include <iostream>
#include <sstream>
#include "recognizer.hpp"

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
        Recognizer r(tokenize(ss.str()), trace);
        r.program();
        std::cout << path << ": syntax OK\n";
    } catch (const CompileError& e) {
        std::cout << path << ": " << e.what() << "\n";
        return 1;
    }
}
