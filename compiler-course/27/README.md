# 第 26、27 章 利用 PDA 做自顶向下的语法分析

把第 3 章的六条规则交给一个 PDA：栈里放"接下来还要识别的文法符号"，代替递归下降里的函数调用栈。

```
statements  -> expression ; statements | ε
expression  -> term expression'
expression' -> + term expression' | ε
term        -> factor term'
term'       -> * factor term' | ε
factor      -> NUM_OR_ID | ( expression )
```

- 栈顶是终结符：和当前 token 比较，一样就弹出（匹配）
- 栈顶是非终结符：看当前 token 选规则，弹出它，把右边**倒着**压进去（展开）

这一章"看 token 选规则"还写在 `switch` 里；第 33、34 章把它换成一张表。

## 运行

```bash
cd compiler-course/27
javac -d out *.java
java -cp out g.c.two.three.four.five.Main "1+two*3;"
java -cp out g.c.two.three.four.five.Main "1+*two;"      # 出错的例子
```

`1+two*3;` 一共 20 步，开头几步：

```
步   栈（左边是栈顶）                          当前        动作
1    statements                               NUM_OR_ID  statements -> expression ; statements
two    expression ; statements                  NUM_OR_ID  expression -> term expression'
3    term expression' ; statements            NUM_OR_ID  term -> factor term'
4    factor term' expression' ; statements    NUM_OR_ID  factor -> NUM_OR_ID
5    NUM_OR_ID term' expression' ; statements NUM_OR_ID  匹配 1
6    term' expression' ; statements           +          看到 +，乘法结束，term' -> ε
```
