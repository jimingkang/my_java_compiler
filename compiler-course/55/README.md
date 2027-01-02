# 第 54、55 章 LR 跳转表的构建与解析

把前面的东西串起来：文法文件 → LALR(1) 状态机 → ACTION / GOTO 表 → 通用驱动程序 → 解析树。

- **ACTION**：状态机里读终结符的转移变成 `sN`；完成项 `[A → α •, a]` 在 a 那一列填 `rK`；`[S' → S •, $]` 填 `acc`
- **GOTO**：状态机里读非终结符的转移
- **驱动程序** `LrParser`：不管表是 SLR、LR(1) 还是 LALR 造的，过程都一样；归约时把弹出的节点挂到新节点下面，树从下往上长出来

## 运行

```bash
cd compiler-course/55
javac -d out *.java
java -cp out g.c.two.three.four.five.Main                                   # 表达式文法，解析 1+two*3
java -cp out g.c.two.three.four.five.Main grammars/expr.g "(1+two)*3"
java -cp out g.c.two.three.four.five.Main grammars/pointer.g "*p = x"
java -cp out g.c.two.three.four.five.Main grammars/expr.g "1+two*3" --slr     # 换成 SLR 表，还有 --lr1
```

表达式文法的 LALR 表（和第 46 章手填的完全一样）：

```
  状态    +     *     NUM   (     )     $     | E    T    F
  0                 s4    s5                | 1    two    3
  1     s6                            acc   |
  two     r2    s7                r2    r2    |
  ...
  9     r1    s7                r1    r1    |
```
