# 第 3E 讲：从六条表达式文法到函数、变量和完整程序（C++20）

前面 a–d 四步处理的只是 `1+2*3;` 这样的表达式。这一讲把文法扩展成一个"真正的程序"：
有函数定义、参数、局部变量、嵌套作用域和函数调用，并按编译器的标准流水线一步步实现：

```
文法 Grammar          grammar.ebnf
    ↓ 描述
程序结构               sample.c
    ↓ 解析
AST                   1-parser（只识别） → 2-ast（建树）
    ↓ 语义分析
符号表 + 类型系统       3-symbols
    ↓
解释执行 / 中间代码     4-interp / 5-ir
```

详细讲解见 [docs/3E-函数与变量.md](../../../docs/3E-函数与变量.md)。

| 目录 | 新增文件 | 做什么 |
|---|---|---|
| `1-parser/` | `lexer.hpp` `recognizer.hpp` | 按 EBNF 递归下降，只判断语法对不对；`-t` 打印规则调用过程 |
| `2-ast/` | `ast.hpp` `parser.hpp` `ast_printer.hpp` | 解析的同时构建 AST 并打印成树 |
| `3-symbols/` | `symbol_table.hpp` `semantic.hpp` | 作用域、符号表、类型检查，给每个变量分配栈帧槽位 |
| `4-interp/` | `interpreter.hpp` | 遍历 AST 执行 `main()`，`-t` 打印调用栈 |
| `5-ir/` | `irgen.hpp` | 把 AST 翻译成三地址码 |

每一步都是独立目录（复制了上一步需要的头文件），只依赖 C++20 标准库。

## 运行

```bash
cd compiler-course/03/e-functions
make            # 编译 5 个步骤（需要 g++ 10+ 或 clang++ 12+）
make run        # 依次运行每一步

# 或者单独运行某一步
cd 4-interp && ./run -t ../sample.c
cd 3-symbols && ./check ../errors.c
```
