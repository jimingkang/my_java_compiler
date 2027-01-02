# 第 39、40 章 完成自顶向下解析表的构建

文法文件进去，LL(1) 解析器出来：

```
文法 → FIRST → FOLLOW → 解析表（检查冲突）→ 表驱动解析 → 解析树
```

对每条规则 A → α：FIRST(α) 里的每个 t，填 M[A, t] = A → α；α 能为空，再对 FOLLOW(A) 里的每个 t 填一次。同一格要填两条就是冲突，说明这个文法不是 LL(1) 的。

自动算出来的表和第 34 章手填的那张一样。

## 运行

```bash
cd compiler-course/40
javac -d out *.java
java -cp out g.c.two.three.four.five.Main                                       # 六条规则，解析 1+two*3;
java -cp out g.c.two.three.four.five.Main grammars/six-rules.g "(a+b)*c; 4;"
java -cp out g.c.two.three.four.five.Main grammars/left-recursive.g             # 左递归：4 个冲突
java -cp out g.c.two.three.four.five.Main grammars/if-else.g                    # 悬空 else：1 个冲突
```

两种冲突：

```
左递归：  M[E, NUM] 既可以是 E → E + T，也可以是 E → T
悬空 else：M[ElsePart, else] 既可以是 ElsePart → else S，也可以是 ElsePart → ε
```

左递归要改写文法；悬空 else 习惯上保留先填的 `else S`，也就是 else 跟最近的 if：

```bash
java -cp out g.c.two.three.four.five.Main grammars/if-else.g "if (a) if (b) x; else y;"
```
