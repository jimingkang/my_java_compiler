# 第 51、52 章 LR 状态机的缺陷与改进

LR(0) 的缺陷是归约时不看下一个 token。两种改进：

| | 归约条件 | 状态数 |
|---|---|---|
| SLR(1) | 下一个 token ∈ FOLLOW(A) | 和 LR(0) 一样 |
| LR(1) | 下一个 token = 项目自己带的向前看符号 | 更多 |

表达式文法：`*` 不在 FOLLOW(E) 里，SLR 就够了。但 FOLLOW 是整个文法统计出来的，有时太粗：

```
S → L = R | R
L → * R | ID
R → L
```

`=` 在 FOLLOW(R) 里（因为 `*R = …`），所以 SLR 在 `[R → L •]` 和 `[S → L • = R]` 同时出现的状态上冲突。LR(1) 的项目 `[R → L •, $]` 只在 `$` 时归约，冲突消失。

## 运行

```bash
cd compiler-course/52
javac -d out *.java
java -cp out g.c.two.three.four.five.Main                               # 表达式：LR(0) 冲突，SLR 没有
java -cp out g.c.two.three.four.five.Main grammars/pointer.g            # SLR 冲突，LR(1) 没有（14 个状态）
java -cp out g.c.two.three.four.five.Main grammars/pointer.g --states   # 打印 LR(1) 全部状态
```

```
SLR 状态 two 遇到 =：移进-归约冲突 s6（移进） / r5（归约 R → L）
LR(1) 没有冲突
```
