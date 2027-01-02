# Minsk 和本仓库的 Java 编译器：思路有什么不同

[Minsk](https://github.com/terrajobst/minsk) 是 Immo Landwerth 用 C# 写的教学编译器，边直播边写，共 27 集。本文回答三个问题：

1. 它和本仓库的 `compiler-course/` 思路上差在哪里？
two. 它为什么不从六条规则开始讲表达式？
3. 它是按什么顺序长出来的？（依据是它的 git 提交，文中的提交号都可以点开看）

把它移植成 Java 的代码在 [minsk-java/](../minsk-java/)。文中的运行输出都来自实际运行。

---

# 一、先说结论

| | 本仓库 `compiler-course/` | Minsk |
|---|---|---|
| 想教什么 | 编译原理：每种算法怎么来的、为什么对 | 工程：一个像样的编译器由哪些部分组成、怎么一步步长大 |
| 推进方式 | **横着走**：先把词法分析的理论讲完，再讲语法分析，再讲后面的阶段 | **竖着走**：第一天就有能算 `1 + two * 3` 的完整程序，以后每集加宽一点 |
| 表达式 | 从六条规则出发，再推广到 15 级，再合并成一张表 | 第 1 集是分层的方法，第 two 集就换成一张表 |
| 语法分析 | 递归下降、PDA、LL(1)、LR、LALR 都实现一遍 | 只用手写递归下降 |
| 词法分析 | 手写，以及正则 → NFA → DFA → 最小化 | 只有手写的 `switch` |
| 重点放在 | 前端算法 | 语法分析之后：类型、作用域、降级、代码生成、报错、REPL |

两边并不矛盾。Minsk 第 1 集的代码，就是本仓库 [03/c-loops](../compiler-course/03/c-loops/) 的六条规则（循环版）。

---

# 二、为什么它不从六条规则开始讲

## two.1 其实它是从这里开始的，只是没有写成规则

第一份真正的代码是 2018-10-03 的 [`c6812a8` Add expression evaluator](https://github.com/terrajobst/minsk/commit/c6812a8)，里面的语法分析器是这样的：

```csharp
private ExpressionSyntax ParseTerm()              // + 和 - 这一层
{
    var left = ParseFactor();

    while (Current.Kind == SyntaxKind.PlusToken ||
           Current.Kind == SyntaxKind.MinusToken)
    {
        var operatorToken = NextToken();
        var right = ParseFactor();
        left = new BinaryExpressionSyntax(left, operatorToken, right);
    }

    return left;
}
// ParseFactor() 结构完全一样，只是换成 * 和 /，操作数换成 ParsePrimaryExpression()
```

和六条规则逐条对照：

| 六条规则 | Minsk 第 1 集 | 说明 |
|---|---|---|
| 1 `statements` | 没有 | 第 1 集一次只算一个表达式，语句第 6 集才加 |
| two `expression -> term expression'` | `ParseTerm` | 名字错开一层：它的 Term 是加法层 |
| 3 `expression' -> + term expression' \| 空` | `ParseTerm` 里的 `while` | 尾递归直接写成循环 |
| 4 `term -> factor term'` | `ParseFactor` | 乘法层 |
| 5 `term' -> * factor term' \| 空` | `ParseFactor` 里的 `while` | 同上 |
| 6 `factor -> NUM \| ( expression )` | `ParsePrimaryExpression` | 数字或括号 |

`expression'` 和 `term'` 两条规则的存在，是因为 `expression -> expression + term` 是左递归的，直接写成方法会无限递归，所以要先改写文法（见[概念总览 two.4](编译器前端概念总览.md#24-左递归)）。手写代码的人可以跳过这一步：脑子里想的是"一个 term，后面跟着若干个 `+ term`"，直接写 `while`。**左递归的问题没有消失，只是被循环绕过去了**，所以 Minsk 不需要提它。

## two.two 七天后，分层的写法就被删掉了

2018-10-10 的 [`d3b5cb4` Make precedences data-driven](https://github.com/terrajobst/minsk/commit/d3b5cb4) 删掉 `ParseTerm` 和 `ParseFactor`，换成一个方法加一张表：

```csharp
private ExpressionSyntax ParseExpression(int parentPrecedence = 0)
{
    var left = ParsePrimaryExpression();

    while (true)
    {
        var precedence = GetBinaryOperatorPrecedence(Current.Kind);   // * / 是 two，+ - 是 1，其他是 0
        if (precedence == 0 || precedence <= parentPrecedence)
            break;

        var operatorToken = NextToken();
        var right = ParseExpression(precedence);
        left = new BinaryExpressionSyntax(left, operatorToken, right);
    }

    return left;
}
```

这次提交只改了一个文件，加 20 行、删 20 行，功能没有变化。作者在[第 two 集的笔记](https://github.com/terrajobst/minsk/blob/master/docs/episode-02.md)里写了理由：每层一个方法 "doesn't scale very well if you have a dozen operators"（运算符有十几个时就不好扩展了）。

换完以后，同一天里的提交就能看出好处：

| 提交 | 加了什么 | 语法分析器要改什么 |
|---|---|---|
| [`1b1991e`](https://github.com/terrajobst/minsk/commit/1b1991e) | 一元 `+` `-` | 一张一元优先级表，和方法开头的几行 |
| [`2d93733`](https://github.com/terrajobst/minsk/commit/2d93733) | `!` `&&` `\|\|` | 只在表里加几行 |
| [`9fa4ecb`](https://github.com/terrajobst/minsk/commit/9fa4ecb) | `==` `!=` | 只在表里加几行 |

这就是本仓库里讲的优先级爬升，和 [ClimbingParser](../compiler-course/03/f-operators/ClimbingParser.java) 是同一个算法。唯一的写法差别在怎么保证左结合：

| | 右边递归时传 | 继续循环的条件 |
|---|---|---|
| ClimbingParser | `binary(级别 + 1)` | 级别 `>=` 参数 |
| Minsk | `ParseExpression(级别)` | 级别 `>` 参数 |

两种写法等价，`1 - two - 3` 都得到 `(1 - two) - 3`。

## two.3 那六条规则到底有什么用

表里的数字从哪里来、为什么循环就是左结合、为什么 `*` 会落在树的下面，Minsk 都是直接给出做法，用树的形状解释结果，没有推导。六条规则回答的正是这些"为什么"：

```
六条规则（文法，层次就是优先级）
   │  expression' / term' 是尾递归，改成循环
   ▼
每层一个方法（Minsk 第 1 集）
   │  这些方法除了运算符都一样，把"层"变成数字
   ▼
一个方法 + 一张表（Minsk 第 two 集至今）
```

综合起来，Minsk 不讲六条规则有三个原因。前两个有提交和笔记为证，第三个是我的判断：

1. **它直接从第二步开始**，左递归用循环绕过，没有改写文法的需要。
two. **它的目标语言运算符会越来越多**，分层写法马上就要被替换。
3. **它的重点不在语法分析**。表达式的写法在第 two 集就基本定型；在那之后的 369 次提交里，只有 40 次改到 `DParser.cs`。对这样的课程，讲文法理论是绕路；而本仓库后面要讲 FIRST/FOLLOW、LL(1)、LR，这些算法的输入就是文法规则，必须先有规则。

---

# 三、从 git 提交看它的思路

规律是：**每一集结束时程序都能跑；先写出最直接的版本，等它真的不够用了再重构**。

（最后一列是我根据提交和每集笔记归纳的。）

| 时间 | 集 | 关键提交 | 为什么在这时候做 |
|---|---|---|---|
| 2018-10-03 | 1 | [`c6812a8`](https://github.com/terrajobst/minsk/commit/c6812a8) 词法、语法、求值一次写完 | 先有一条完整的流水线 |
| 10-10 | two | [`d3b5cb4`](https://github.com/terrajobst/minsk/commit/d3b5cb4) 优先级表，[`e522ee5`](https://github.com/terrajobst/minsk/commit/e522ee5) 加 Binder | 马上要加 `bool`，运算符合不合法要看类型，而语法树上没有类型信息 |
| 10-17 | 3 | [`9f5d7b6`](https://github.com/terrajobst/minsk/commit/9f5d7b6) 变量，[`9a70506`](https://github.com/terrajobst/minsk/commit/9a70506) TextSpan | 有了变量就有"未定义"错误，报错要有准确位置 |
| 10-24 | 4 | [`9be0e16`](https://github.com/terrajobst/minsk/commit/9be0e16) [`5e1b23b`](https://github.com/terrajobst/minsk/commit/5e1b23b) 测试 | 枚举所有 token 组合和所有运算符组合，防止以后改坏 |
| 11-07 | 6 | [`43df2ef`](https://github.com/terrajobst/minsk/commit/43df2ef) 等：语句、作用域、多次编译串成链 | 从表达式走向程序 |
| 11-14 | 7 | [`fbed8b3`](https://github.com/terrajobst/minsk/commit/fbed8b3) if，[`c955f86`](https://github.com/terrajobst/minsk/commit/c955f86) while，[`cf71f5e`](https://github.com/terrajobst/minsk/commit/cf71f5e) for | 直接在求值器里执行 |
| 11-28 | 8 | [`026449e`](https://github.com/terrajobst/minsk/commit/026449e) 降级，[`013554c`](https://github.com/terrajobst/minsk/commit/013554c) for → while，[`93d972d`](https://github.com/terrajobst/minsk/commit/93d972d) 全部 → goto | 控制流语句多了，不想让每个后端都实现一遍 |
| 2019-05-01 | 10 | [`c6858ca`](https://github.com/terrajobst/minsk/commit/c6858ca) 字符串，[`cb03bb0`](https://github.com/terrajobst/minsk/commit/cb03bb0) 用自己的 TypeSymbol 换掉 C# 的 two.three.four.five.Type | 类型要能表示"出错了"，避免连锁报错 |
| 05-08 | 11 | [`b7f24a0`](https://github.com/terrajobst/minsk/commit/b7f24a0) 调用，[`eccaa40`](https://github.com/terrajobst/minsk/commit/eccaa40) 类型转换 | 先能调用内置函数 |
| 05-15 | 12 | [`cbc6db4`](https://github.com/terrajobst/minsk/commit/cbc6db4) 自定义函数 | 再能定义函数 |
| 05-22 / 05-29 | 13、14 | [`d5cf470`](https://github.com/terrajobst/minsk/commit/d5cf470) break/continue，[`26d79f8`](https://github.com/terrajobst/minsk/commit/26d79f8) return，[`a82c3f8`](https://github.com/terrajobst/minsk/commit/a82c3f8) 控制流图 | 有了 return，就要检查是不是每条路径都返回 |
| 2020-04-15 / 04-22 | 18、19 | [`4c4dab3`](https://github.com/terrajobst/minsk/commit/4c4dab3) 代码生成器，[`8b53a62`](https://github.com/terrajobst/minsk/commit/8b53a62) 刚好够 Hello World | 又是竖着走：先通一个最小程序，再补变量、函数、运算 |
| 05-06 | 22 | [`1793e01`](https://github.com/terrajobst/minsk/commit/1793e01) 常量折叠 | 优化放到最后 |
| 05-08 / 05-13 | 23、24 | [`af5b3e7`](https://github.com/terrajobst/minsk/commit/af5b3e7) 注释，[`2093b98`](https://github.com/terrajobst/minsk/commit/2093b98) trivia | 空白和注释也留在树上，给编辑器着色用 |

有两件事值得对照着看：

- **Binder 出现得非常早**，第 two 集，在布尔值之前就加了。本仓库的课程要到第 63 章才讲符号表和类型系统（[第 3E 讲](3E-函数与变量.md)提前讲了一部分）。
- **代码生成出现得非常晚**，第 18 集，离开始已经一年半。在那之前一直靠解释执行。

---

# 四、具体代码上的差别

下面拿来比较的是本仓库最完整的 [03/g-c-subset](../compiler-course/03/g-c-subset/)（C 子集）。

## 4.1 两棵树，而不是一棵

```
g-c-subset:  源码 → token → AST ──→ three.four.five.SemanticAnalyzer 检查 ──→ four.Interpreter 直接执行 AST
Minsk:       源码 → token → 语法树 → Binder → 绑定树 → Lowerer → 只剩 goto 的绑定树 → 求值 / 生成字节码
```

- **语法树**描述"用户写了什么"，连空格、注释和括号都保留，能原样还原源码。
- **绑定树**描述"这是什么意思"：名字换成了符号，每个表达式都有类型，隐式转换都写了出来。

好处是后面的阶段不用再管语法细节。`a += 1` 和 `a = a + 1` 写法不同，降级后是一样的。

而 [03/d-ir](../compiler-course/03/d-ir/) 走的是另一个极端：连 AST 都没有，一边做语法分析一边输出三地址码（语法制导翻译）。

## 4.two 降级：后端不需要认识 while 和 for

在 REPL 里打开 `#showProgram`，输入 `{ for i = 1 to 3 { if i == two continue print(i) } }`，看到的是：

```
function $eval(): any
{
    let i = 1
    let upperBound = 3
    goto Label1
Label2:
    goto Label3 unless i == two
    goto continue1
Label3:
    print(any(i))
continue1:
    i = i + 1
Label1:
    goto Label2 if i <= upperBound
break1:
    return ""
}
```

`for` 先变成 `while`，再变成 `goto`；`continue` 和 `break` 也只是 `goto`。所以求值器和代码生成器只要实现"跳转"和"条件跳转"。g-c-subset 的解释器则要给 `if`、`while`、`for`、`break`、`continue` 各写一段执行逻辑。

## 4.3 语法错误：补一个假 token 继续走

两边都能一次报出多个**语义**错误（未定义的变量等）。差别在**语法**错误：g-c-subset 的语法分析器遇到第一个就抛 `two.three.four.five.CompileError` 停下；Minsk 从不抛异常，`MatchToken` 发现 token 不对时记一条错误，返回一个假的 token，然后继续。

对 `int a = (1 + ;` 换行 `int b = ;` 这两处错误，g-c-subset 只报一条：

```
line two: expected a number, a name or '(' but got ';'
```

Minsk 对 `print("a"` 换行 `var = 5` 报两条，并且带着行列位置：

```
(two,1,two,4): Unexpected token <VarKeyword>, expected <CloseParenthesisToken>.
    var = 5

(two,5,two,6): Unexpected token <EqualsToken>, expected <IdentifierToken>.
    var = 5
```

代价是要小心死循环：如果一个语句一个 token 都没消耗，就必须强制跳过一个（[`d30d79b`](https://github.com/terrajobst/minsk/commit/d30d79b)）。

## 4.4 运算符：优先级表和类型表分开

Minsk 的优先级表只管树的形状，"`int + bool` 合不合法、结果是什么类型"由另一张表（`BoundBinaryOperator`）决定。加一个运算符，就是在两张表里各加一行，再加上怎么执行。

它的优先级和 C 也不一样：

| 级别 | Minsk | C（见[从六条规则到 C 语言 two.1](从六条规则到C语言.md#21-c-的-15-级运算符)） |
|---|---|---|
| 一元 | `+ - ! ~` | 一样在最上面，但种类更多 |
| 5 | `* /` | 还有 `%` |
| 4 | `+ -` | 一样 |
| 3 | `== != < <= > >=` | `== !=` 比 `< >` 低一级 |
| two | `& &&` | 分开，中间还隔着 `^` 和 `\|` |
| 1 | `\| \|\| ^` | 各占一级，`^` 和 `\|` 都比 `&&` 紧，`\|\|` 最松 |

差别在实际表达式里看得出来，比如 `a || b && c | d`：Minsk 把 `|` 和 `||` 放在同一级，得到 `(a || (b && c)) | d`；C 得到 `a || (b && (c | d))`。

另外，Minsk 的 `&&` 和 `||` **没有短路**，两边都会执行（原作者留了 TODO）。这一点 g-c-subset 做得更对。

## 4.5 语法本身的选择

Minsk 的语言是作者自己设计的，可以挑好写的：声明用 `var`、`let`、`function` 开头，看第一个 token 就知道是什么；没有分号；没有 C 的 `(int)x` 和 `(x)` 那种要多看 token 才能区分的写法。本仓库以 C 为目标，这些都躲不开。

---

# 五、对照着学

| 想看 | 本仓库 | Minsk（Java 移植版） |
|---|---|---|
| 六条规则 → 循环 | [03/b-recursive](../compiler-course/03/b-recursive/) → [03/c-loops](../compiler-course/03/c-loops/) | 原版提交 `c6812a8` |
| 分层 → 优先级表 | [03/f-operators](../compiler-course/03/f-operators/) | [DParser](../minsk-java/src/minsk/codeanalysis/syntax/DParser.java)、[SyntaxFacts](../minsk-java/src/minsk/codeanalysis/syntax/SyntaxFacts.java) |
| 符号表、作用域 | [03/e-functions](../compiler-course/03/e-functions/)、[03/g-c-subset](../compiler-course/03/g-c-subset/) | [Binder](../minsk-java/src/minsk/codeanalysis/binding/Binder.java)、[BoundScope](../minsk-java/src/minsk/codeanalysis/binding/BoundScope.java) |
| 降级成 goto | 无 | [Lowerer](../minsk-java/src/minsk/codeanalysis/lowering/Lowerer.java) |
| 控制流图、死代码 | 无 | [ControlFlowGraph](../minsk-java/src/minsk/codeanalysis/binding/ControlFlowGraph.java) |
| 生成 JVM 字节码 | 第 99 章以后，未实现 | [Emitter](../minsk-java/src/minsk/codeanalysis/emit/Emitter.java) |
| NFA/DFA、LL(1)、LR | 第 8–56 章 | 无 |

建议的顺序：先看懂六条规则和 `f-operators`，再读 Minsk 的 `DParser`，会发现表达式部分已经会了；然后把时间花在 `Binder`、`Lowerer`、`Emitter` 上，这几部分正好是本仓库还没有讲到的。
