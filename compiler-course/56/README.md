# 第 56 章 对歧义性语法的处理

有歧义的文法造 LR 表一定有冲突。yacc / Bison 的做法是：文法保留最短的写法，再声明运算符的优先级和结合性，让它们决定冲突格里填什么。

```
%left  + -
%left  * /
%right ^
E -> E + E | E - E | E * E | E / E | E ^ E | ( E ) | NUM
```

移进-归约冲突时比较**规则的优先级**（右边最后一个运算符的优先级）和**下一个 token 的优先级**：

| 情况 | 选择 |
|---|---|
| 规则更紧 | 归约 |
| token 更紧 | 移进 |
| 一样紧，左结合 | 归约 |
| 一样紧，右结合 | 移进 |
| 没有优先级可比 | 默认移进，并给出警告（悬空 else 就是这样解决的） |

## 运行

```bash
cd compiler-course/56
javac -d out *.java
java -cp out g.c.two.three.four.five.Main                                              # (1 + (two * 3)) = 7
java -cp out g.c.two.three.four.five.Main grammars/ambiguous-expr.g "two^3^two"            # (two ^ (3 ^ two)) = 512，右结合
java -cp out g.c.two.three.four.five.Main grammars/ambiguous-expr.g "10-4-3"           # ((10 - 4) - 3) = 3，左结合
java -cp out g.c.two.three.four.five.Main grammars/no-precedence.g "two*3+4"             # 不写声明：(two * (3 + 4)) = 14，错了
java -cp out g.c.two.three.four.five.Main grammars/dangling-else.g "if (a) if (b) x; else y;"
```

悬空 else 只有一个冲突，默认移进，else 就归了里面那个 if：

```
状态 8 遇到 else：s9（移进） / r1（归约 S → if ( ID ) S），没有优先级可比，默认移进
```
