# 第 12 章 Thompson 构造词法解析代码调试演示

逐个 token 打印 `RegLexer` 的位置、token 类型和字符，重点观察同一个字符在不同上下文中的含义：`a+b`、`"a+b"`、`a\+b`、`[a-z]-`、`[^.*]`。

## 运行

```bash
cd compiler-course/12
javac -d out *.java
java -cp out g.c.two.three.four.five.Main
java -cp out g.c.two.three.four.five.Main '"a+b"|[+\-]'
```
