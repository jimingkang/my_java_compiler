# 第 49、50 章 构建 LR 语法的有限状态自动机

第 46 章的状态机是手填的，这一章从文法自动构造（LR(0) 项目集规范族）：

- **项目** `[E → E • + T]`：点左边是已经读到的部分
- **闭包**：点后面是非终结符 B，就把 `[B → • …]` 全加进来
- **goto(I, X)**：点越过 X，再求闭包

从 `closure([E' → • E])` 出发不断求 goto，直到没有新状态。这和 NFA → DFA 的子集构造是同一个套路：闭包对应 ε 闭包，goto 对应 move。

## 运行

```bash
cd compiler-course/50
javac -d out *.java
java -cp out g.c.two.three.four.five.Main                       # 表达式文法：12 个状态
java -cp out g.c.two.three.four.five.Main grammars/lr0-ok.g     # 一个没有 LR(0) 冲突的文法
```

表达式文法有两个 LR(0) 冲突，因为 LR(0) 点到末尾就归约，不看下一个 token：

```
状态 two：移进-归约冲突，[E → T •] 想归约，但还能移进 [*]
状态 9：移进-归约冲突，[E → E + T •] 想归约，但还能移进 [*]
```
