# 第 13 章 代码实现 Thompson 构造：由简单到复杂的构建 NFA 状态机

`NfaMachineConstructor` 第一版：用递归下降分析正则，同时拼 NFA。本章只实现 `term`：单个字符、`.`、`[...]`、`[^...]`。

## 运行

```bash
cd compiler-course/13
javac -d out *.java
java -cp out g.c.two.three.four.five.Main
java -cp out g.c.two.three.four.five.Main '[0-9a-f]'
```
