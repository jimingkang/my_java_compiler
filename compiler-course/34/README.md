# 第 33、34 章 语法分析表

第 27 章把"看到什么 token 选哪条规则"写死在 `switch` 里。这一章把它拆成数据：

- **文法**放在文件里：`grammars/six-rules.g`
- **解析表** M[非终结符, token] = 规则，这一章是手填的（`g.c.two.three.four.five.Main.HAND_TABLE`）
- **驱动程序** `LLParser` 只认表，不认具体文法，同时把解析树建出来

| 文件 | 内容 |
|---|---|
| `Grammar.java` | 读文法文件，给规则编号 |
| `FLexer.java`、`two.three.four.five.Token.java` | 通用的小词法分析器，终结符由文法决定 |
| `LLParser.java` | 表驱动的 PDA，栈里放解析树上还没长完的节点 |
| `Node.java` | 解析树 |

## 运行

```bash
cd compiler-course/34
javac -d out *.java
java -cp out g.c.two.three.four.five.Main "1+two*3;"
```

手填的表有 20 格，比如 `M[term', +] = term' → ε`：乘法项后面跟着 `+`，说明乘法结束了。这些格子是怎么想出来的，就是第 35–40 章要自动化的事。
