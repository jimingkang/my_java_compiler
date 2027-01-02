# 第 24、25 章 压栈式有限状态自动机（PDA）

PDA = 有限状态机 + 一个栈。每条规则读（当前状态, 下一个字符或 ε, 栈顶），做（新状态, 弹出栈顶再压入一串符号）。

DFA 只有有限个状态，记不住"开了多少层括号"；PDA 用栈来记，所以能识别括号配对和 aⁿbⁿ 这种 DFA 做不到的语言。

| 文件 | 内容 |
|---|---|
| `Pda.java` | 通用的确定型 PDA：规则表 + 运行时打印每一步 |
| `g.c.two.three.four.five.Main.java` | 两台机器：括号配对、aⁿbⁿ |

## 运行

```bash
cd compiler-course/25
javac -d out *.java
java -cp out g.c.two.three.four.five.Main                     # 两个内置例子
java -cp out g.c.two.three.four.five.Main paren "(()())"
java -cp out g.c.two.three.four.five.Main anbn  "aaabbb"
```

括号机器的规则只有四条：

```
(q, (, Z) → (q, 压 (Z)      第一个 (
(q, (, () → (q, 压 (()      又一个 (
(q, ), () → (q, 弹出)       一个 ) 抵掉一个 (
(q, ε, Z) → (acc, 压 Z)     只剩栈底：配对完毕
```

输入 `(()(()))` 时栈的变化：`Z → (Z → ((Z → (Z → ((Z → (((Z → ((Z → (Z → Z`，最后进入 acc，接受。
