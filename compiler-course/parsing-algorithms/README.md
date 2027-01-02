# 语法分析算法演示

配合 [docs/编译器前端概念总览.md](../../docs/编译器前端概念总览.md)，都用表达式文法解析 `1+two*3`，每一步都打印出来。

| 文件 | 算法 | 运行 |
|---|---|---|
| `LL1.java` | 自动算 FIRST/FOLLOW，造 LL(1) 表，表驱动自顶向下解析 | `java -cp out LL1 "1+two*3"`；`--left-recursive` 看左递归文法的冲突 |
| `LR1.java` | 构造规范 LR(1) 状态机，合并成 LALR(1)，移进-归约解析 | `java -cp out LR1 "1+two*3"`；`--states` 打印全部状态；`--ambiguous` 看歧义文法的冲突 |
| `ShuntingYard.java` | 调度场：操作数栈 + 运算符栈 | `java -cp out ShuntingYard "(1+two)*3-4/two"` |

递归下降和优先级爬升的代码在 [03/f-operators](../03/f-operators/)。

```bash
cd compiler-course/parsing-algorithms
javac -d out *.java
java -cp out LL1
java -cp out LR1
java -cp out ShuntingYard
```
