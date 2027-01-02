# 第 53 章 LR(1) 有限状态机的压缩（LALR）

LR(1) 会因为向前看符号不同，把同一组 LR(0) 项目拆成几个状态。LALR(1) 把**核心**（去掉向前看符号后的项目集）相同的状态合并，向前看符号取并集：

```
LR(1) I4  [F → NUM •, $/*/+]      括号外面
LR(1) I11 [F → NUM •, )/*/+]      括号里面
            ↓ 核心相同，合并
LALR  I4  [F → NUM •, $/*/+/)]
```

表达式文法：LR(1) 22 个状态 → LALR(1) 12 个，没有冲突。yacc / Bison 默认用的就是 LALR(1)。

合并偶尔会制造 LR(1) 本来没有的**归约-归约**冲突（`grammars/lalr-conflict.g`）：

```
LR(1)  ：14 个状态，冲突 0 个
LALR(1)：13 个状态，冲突 two 个
状态 6 遇到 e：归约-归约冲突 r6（归约 B → c） / r5（归约 A → c）
```

## 运行

```bash
cd compiler-course/53
javac -d out *.java
java -cp out g.c.two.three.four.five.Main                            # 22 → 12
java -cp out g.c.two.three.four.five.Main grammars/pointer.g         # SLR 不行，LALR 可以
java -cp out g.c.two.three.four.five.Main grammars/lalr-conflict.g   # 合并出冲突
java -cp out g.c.two.three.four.five.Main grammars/expr.g --states   # 合并前后的全部状态
```
