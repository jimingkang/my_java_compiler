# 第 3 章 语法解析改进及代码生成

从参考项目（yfsyfs/backend 的 `compiler 语法解析`）出发，分四步：

| 子目录 | 内容 |
|---|---|
| `a-lexer/` | 词法分析：把 `1+2*(3+abc);` 切成 token 流。修掉了原代码跳过空白漏字符、行尾越界、读完后重复读取等 bug |
| `b-recursive/` | **基本六条规则**的递归下降语法分析（只判断语句是否合法） |
| `c-loops/` | 把规则 3、5 的尾递归改写成 while 循环，方法数减半 |
| `d-ir/` | 语法制导翻译：一边分析一边生成三地址码 |
| `e-functions/` | **第 3E 讲（Java，附 C++20 对照版）**：扩展到函数、变量、作用域的完整程序文法；AST、符号表、解释执行、中间代码。见 [e-functions/README.md](e-functions/README.md) |

基本六条规则（消除左递归之后）：

```
1. statements  -> expression ; | expression ; statements
2. expression  -> term expression'
3. expression' -> + term expression' | 空
4. term        -> factor term'
5. term'       -> * factor term' | 空
6. factor      -> NUM_OR_ID | ( expression )
```

## 运行

```bash
# 在 compiler-course/03 目录下，每行单独运行
cd a-lexer && javac -d out *.java && echo "1+2*(3+abc);" | java -cp out Compiler
cd b-recursive && javac -d out *.java && echo "1+2*(3+4);" | java -cp out Compiler
cd c-loops && javac -d out *.java && echo "1+;" | java -cp out Compiler
cd d-ir && javac -d out *.java && echo "1+2*3; (4+5)*6;" | java -cp out Compiler
```
