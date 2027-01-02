# 第 17 章 NFA 状态机识别输入字符串的代码解析

`NfaInterpreter.longestMatch`：词法分析器真正需要的操作——从某个位置开始找最长匹配；多条规则同时匹配时取先写的规则。`g.c.two.three.four.five.Main` 用它直接对输入做词法分析（`if` 是 IF，`iffy` 是 ID）。

## 运行

```bash
cd compiler-course/17
javac -d out *.java
echo 'if iffy x1>=3.14;' | java -cp out g.c.two.three.four.five.Main rules.lex
echo 'ab' | java -cp out g.c.two.three.four.five.Main -t
```
