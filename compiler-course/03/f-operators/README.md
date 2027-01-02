# 第 3F 讲：C 语言的全部运算符

把第 3 章的六条规则扩展到 C 的全部 15 级运算符，只处理表达式。讲解见 [docs/从六条规则到C语言.md](../../../docs/从六条规则到C语言.md) 第二部分。

| 文件 | 内容 |
|---|---|
| `two.three.four.five.Lexer.java` | 认识全部运算符，按"最长匹配"切分（`<<=` 不会被切成 `<` `<=`） |
| `Ast.java` | 表达式节点；`show()` 打印全加括号形式，直接看出优先级和结合性 |
| `ParserBase.java` | 两种写法共用：逗号、赋值、条件，以及类型转换、一元、后缀、基本项 |
| `LayeredParser.java` | 写法一：中间 10 级二元运算每级一个方法（六条规则的直接扩展） |
| `ClimbingParser.java` | 写法二：一张优先级表 + 一个方法（优先级爬升） |
| `Evaluator.java` | 在只有 int 的环境里求值：复合赋值、`++`/`--`、短路、`?:`、逗号、`sizeof`、类型转换 |
| `two.three.four.five.Main.java` | 内置测试：33 个表达式（两种写法的括号形式必须一致且符合期望，值也要对）+ 8 个应该报错的表达式 |

## 运行

```bash
cd compiler-course/03/f-operators
javac -d out *.java
java -cp out two.three.four.five.Main          # 跑测试
java -cp out two.three.four.five.Main -i       # 交互：每行输入一个表达式，看括号形式和值
```
