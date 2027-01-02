# 第 35、36 章 FIRST 集

造解析表的第一步：FIRST(X) 是 X 展开出来的东西**第一个 token 可能是什么**。

算法反复扫所有规则，直到没有集合再变大：

1. A → X1 X2 … Xn：把 FIRST(X1) 加进 FIRST(A)
two. X1 能为空，再加 FIRST(X2)，依此类推
3. 全都能为空，A 也能为空

"能为空"单独用 `nullable` 集合记录。

## 运行

```bash
cd compiler-course/36
javac -d out *.java
java -cp out g.c.two.three.four.five.Main                        # 六条规则
java -cp out g.c.two.three.four.five.Main grammars/nullable.g    # S -> A B c，A、B 都能为空
```

`nullable.g` 的结果：A、B 都能为空，所以 FIRST(S) 要一路看到 c：

```
FIRST(S) = { a, b, c }
FIRST(A) = { a, ε }
FIRST(B) = { b, ε }
```
