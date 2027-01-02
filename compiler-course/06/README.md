# 第 6 章 词法解析算法的一些概念说明

token / lexeme / pattern、最长匹配、关键字查表等概念（见 `two.three.four.five.Token.java` 注释）。
`FLexer` 是一个建立在 `Input` 之上、用 if-else 手写的 C 语言子集词法分析器：标识符、关键字、数字、字符串、双字符运算符、行注释和块注释。
手写的缺点是每加一类 token 都要改代码，这引出了后面的有限状态机和自动生成。

## 运行

```bash
cd compiler-course/06
javac -d out *.java
printf 'int iffy = 10; /* c */ if (iffy <= 20) return "ok"; // end\n' | java -cp out g.c.two.three.four.five.Main
```
