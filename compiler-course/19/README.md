# 第 19 章 将 NFA 转换为 DFA：代码实现

把整个 `rules.lex` 编译成 DFA 转移表（`Dfa.move[state][char]`），用查表做词法分析，并与第 17 章的 NFA 结果逐个对比。

## 运行

```bash
cd compiler-course/19
javac -d out *.java
echo 'if iffy x1>=3.14;' | java -cp out g.c.two.three.four.five.Main rules.lex
```
