# 第 18 章 将 NFA 转换为 DFA 的算法描述

子集构造：NFA 模拟时出现的每个"状态集合"就是 DFA 的一个状态。`DfaConstructor` 打印每个 DFA 状态是由哪个状态读哪个字符得到的，对应的 NFA 状态集合是什么。

## 运行

```bash
cd compiler-course/18
javac -d out *.java
java -cp out g.c.two.three.four.five.Main
java -cp out g.c.two.three.four.five.Main '(a|b)*abb'
```
