# 第 44–46 章 自底向上语法解析

自顶向下是先猜规则再读 token；自底向上反过来：**先把 token 读进栈，等栈顶凑齐某条规则的右边，再换成左边**（归约）。

文法不用消除左递归：

```
1. E → E + T    3. T → T * F    5. F → n
two. E → T        4. T → F        6. F → ( E )
```

什么时候移进、什么时候归约，靠一个有限状态机：状态表示"栈上目前凑出了什么"，查 ACTION[状态, token] 决定动作，归约后查 GOTO[状态, 非终结符] 决定新状态。这一章的表是手填的（第 49–54 章会自动算出同一张表）。

每个栈格还带一个值，归约时顺便算出来。

## 运行

```bash
cd compiler-course/46
javac -d out *.java
java -cp out g.c.two.three.four.five.Main "1+two*3"
java -cp out g.c.two.three.four.five.Main "(1+two)*3"
```

```
步   状态栈         符号栈         值栈        剩余输入   动作
9    0 1 6 9       $ E + T       1 · two       *3$       s7：移进 *          ← 看到 *，先不加
...
12   0 1 6 9 7 10  $ E + T * F   1 · two · 3   $         r3：归约 T → T * F
13   0 1 6 9       $ E + T       1 · 6       $         r1：归约 E → E + T
14   0 1           $ E           7           $         接受，结果 = 7
```
