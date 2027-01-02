# 第 21 章 DFA 最小化：代码实现及其解析

完整流水线：规则文件 → 宏展开 → Thompson NFA → 子集构造 DFA → 最小化 → 查表词法分析。示例规则从 68 个 NFA 状态 → 25 个 DFA 状态 → 16 个最小 DFA 状态，并校验最小化前后结果一致。

## 运行

```bash
cd compiler-course/21
javac -d out *.java
echo 'if iffy x1>=3.14; else .5' | java -cp out g.c.two.three.four.five.Main rules.lex
```
