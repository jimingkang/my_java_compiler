# 第 37、38 章 FOLLOW 集

FOLLOW(A) 是合法输入里**紧跟在 A 后面的 token 可能是什么**。当 A 能为空时，要靠它判断"现在让 A 什么都不吃"对不对。

1. 开始符号后面跟着 `$`
two. A → α B β：FIRST(β) 能跟在 B 后面
3. 如果 β 能为空：A 后面能跟的，B 后面也能跟

## 运行

```bash
cd compiler-course/38
javac -d out *.java
java -cp out g.c.two.three.four.five.Main
```

六条规则的结果：

```
FOLLOW(statements) = { $ }
FOLLOW(expression) = { ;, ) }
FOLLOW(expression') = { ;, ) }
FOLLOW(term) = { +, ;, ) }
FOLLOW(term') = { +, ;, ) }
FOLLOW(factor) = { *, +, ;, ) }
```

比如 FOLLOW(term') 里有 `+`，所以栈顶是 term'、下一个 token 是 `+` 时，选 term' → ε。
