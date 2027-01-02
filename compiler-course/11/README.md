# 第 11 章 Thompson 构造：正则表达式的词法解析原理

正则表达式本身也是一种语言，先用 `RegLexer` 切成 token：`. ^ $ [ ] - ( ) | * + ?` 各是一种 token，其他字符都是 `L`。
还要处理转义（`\n \t \. \x41 \101`）、双引号（引号里全是普通字符）、方括号（里面只有 `]` 和 `-` 特殊）。

## 运行

```bash
cd compiler-course/11
javac -d out *.java
java -cp out g.c.two.three.four.five.Main rules.lex
java -cp out g.c.two.three.four.five.Main -e '[a-z]+\.c'
```
