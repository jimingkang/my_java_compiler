# 第 10 章 Thompson 构造：代码实现正则表达式的宏替换

`RegularExpressionHandler` 把 `{NAME}` 替换成 `(宏体)`：

- 加括号，保证 `{D}*` 中 `D=a|b` 时得到 `(a|b)*`
- 宏里可以引用宏，递归展开，并检测循环引用
- 双引号、方括号里的 `{}` 和转义的 `\{` 不展开

## 运行

```bash
cd compiler-course/10
javac -d out *.java
java -cp out g.c.two.three.four.five.Main rules.lex
```
