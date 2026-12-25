# 第 3G 讲：一个能跑的 C 子集——全部运算符 + 函数 + 变量 + 控制流

把三样东西合在一起：

- 第 3E 讲（[e-functions](../e-functions/)）的函数、变量、作用域、符号表和调用栈解释器
- 第 3F 讲（[f-operators](../f-operators/)）的全部运算符
- 新加的控制流：`if`/`else`、`while`、`do`-`while`、`for`、`break`、`continue`

只有 `int` 类型：指针、数组、结构体能解析，但语义分析会报"不支持"（课程第 76 章以后再讲）。
讲解见 [docs/从六条规则到C语言.md](../../../docs/从六条规则到C语言.md) 第三部分。

| 文件 | 内容 |
|---|---|
| `Lexer.java` | 全部运算符 + 语句关键字 + 注释 + 行号 |
| `Ast.java` | 表达式节点（来自 3F）+ 语句和函数节点（来自 3E）+ 控制流语句 |
| `Parser.java` | 程序、函数、块、声明、语句；表达式用优先级爬升 |
| `SymbolTable.java` | 作用域栈 + 函数表（与 3E 相同） |
| `SemanticAnalyzer.java` | 3E 的检查 + break/continue 位置、for 的作用域、不支持的指针/数组/结构体 |
| `Interpreter.java` | 调用栈 + 运算符语义 + NORMAL/BREAK/CONTINUE/RETURN 四种执行结果 |
| `AstPrinter.java` | 打印语句树，表达式显示成全括号形式 |
| `programs/` | 示例：`fib.c` `gcd.c` `primes.c` `operators.c` `scope.c` `errors.c`，以及期望输出 |

## 运行

```bash
cd compiler-course/03/g-c-subset
./test.sh                                    # 编译并跑全部示例，和 .expected 对比

javac -d out *.java
java -cp out Main programs/fib.c             # 运行
java -cp out Main -t programs/gcd.c          # 打印函数调用过程
java -cp out Main --ast programs/primes.c    # 打印 AST
java -cp out Main --symbols programs/scope.c # 打印符号表变化和变量的 slot
java -cp out Main programs/errors.c          # 11 种语义错误
```
