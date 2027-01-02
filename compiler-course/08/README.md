# 第 8 章 Thompson 构造：将正则表达式转换为有限状态自动机

Thompson 构造的核心：单个字符、连接 `ab`、或 `a|b`、闭包 `a*` 各有一个固定的 NFA 片段模板，每个片段只有一个入口和一个出口，可以像积木一样嵌套。
本章还不解析正则字符串，而是在 `g.c.two.three.four.five.Main` 里手工调用这几条规则拼出 `a(b|c)*` 的 NFA。

- `Nfa`：NFA 节点（字符边 / 字符集边 / ε 边）
- `NfaPair`：一个片段的入口和出口
- `NfaPrinter`：打印整个 NFA

## 运行

```bash
cd compiler-course/08
javac -d out *.java
java -cp out g.c.two.three.four.five.Main
```
