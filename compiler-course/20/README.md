# 第 20 章 DFA 最小化算法

分割法：先按"非接受 / 接受且动作相同"分组，再反复把"读同一字符会走到不同组"的状态拆开，直到稳定。`g.c.two.three.four.five.Main` 打印每一轮划分；`(a|b)*abb` 从 5 个状态化简为 4 个（和龙书一致）。

## 运行

```bash
cd compiler-course/20
javac -d out *.java
java -cp out g.c.two.three.four.five.Main
java -cp out g.c.two.three.four.five.Main 'a(b|c)*d'
```
