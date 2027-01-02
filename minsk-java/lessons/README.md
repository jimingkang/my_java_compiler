# Minsk 分课：从 token 到表达式，再到 bind

把 Minsk 第 1、2 集的 git 提交变成 8 课。每一课是**当时那一步**的完整 Java 代码，能单独编译运行，只比上一课多一件事。

| 课 | 多了什么 | 原版提交 |
|---|---|---|
| [1](lesson-01-expression-tree/) | 字符 → token → 表达式树 → 结果，每级优先级一个方法 | [`c6812a8`](https://github.com/terrajobst/minsk/commit/c6812a8) |
| [2](lesson-02-precedence-table/) | 优先级写成一张表，方法合并成一个 | [`d3b5cb4`](https://github.com/terrajobst/minsk/commit/d3b5cb4)、[`b6dba24`](https://github.com/terrajobst/minsk/commit/b6dba24) |
| [3](lesson-03-unary-operators/) | 一元 `+` `-` | [`1b1991e`](https://github.com/terrajobst/minsk/commit/1b1991e) |
| [4](lesson-04-binder/) | **Binder**：语法树 → 带类型的绑定树 | [`e522ee5`](https://github.com/terrajobst/minsk/commit/e522ee5) |
| [5](lesson-05-boolean-literals/) | `true` `false`，第二种类型 | [`ceef26b`](https://github.com/terrajobst/minsk/commit/ceef26b) |
| [6](lesson-06-logical-operators/) | `!` `&&` `\|\|` | [`2d93733`](https://github.com/terrajobst/minsk/commit/2d93733) |
| [7](lesson-07-operator-table/) | Binder 里的 `switch` 换成运算符表（重构，功能不变） | [`a31e06d`](https://github.com/terrajobst/minsk/commit/a31e06d) |
| [8](lesson-08-equality/) | `==` `!=`，结果类型和操作数类型不同 | [`9fa4ecb`](https://github.com/terrajobst/minsk/commit/9fa4ecb)、[`ad17f05`](https://github.com/terrajobst/minsk/commit/ad17f05) |

## 怎么用

```bash
cd lesson-08-equality
javac -encoding UTF-8 -d out *.java
echo "1 == 1 && 2 != 3" | java -cp out Main     # 不加 echo 就是逐行输入
```

程序会打印每个阶段的结果：tokens、语法树、绑定树（第 4 课起）、结果或错误。

**最好的读法是看两课之间的差别**，它就是作者那次提交做的事：

```bash
git diff --no-index lesson-05-boolean-literals lesson-06-logical-operators
```

`./test.sh` 编译全部 8 课，运行每课的 `examples.txt`，并和 `expected.txt` 对比。

---

## 全貌：`1 + 2 == 3` 经过了什么

这是第 8 课的实际输出，中间加了说明。

**① Lexer：字符 → token。** 只认单词，不管顺序对不对，`) + 1 (` 它也照样切开。

```
NumberToken '1'   PlusToken '+'   NumberToken '2'   EqualsEqualsToken '=='   NumberToken '3'
```

**② Parser：token → 语法树。** 决定谁和谁先结合。它只查优先级，不知道什么是类型，所以 `1 + true` 在这一步也是合法的。

```
└──BinaryExpression
   ├──BinaryExpression
   │  ├──LiteralExpression
   │  │  └──NumberToken 1
   │  ├──PlusToken +
   │  └──LiteralExpression
   │     └──NumberToken 2
   ├──EqualsEqualsToken ==
   └──LiteralExpression
      └──NumberToken 3
```

**③ Binder：语法树 → 绑定树。** 自底向上给每个节点算出类型，把"符号"换成"含义"。

```
└──Equals : Boolean
   ├──Addition : Integer
   │  ├──1 : Integer
   │  └──2 : Integer
   └──3 : Integer
```

**④ Evaluator：绑定树 → 值。** 先算孩子再合并，得到 `true`。

三种形式里，同一个东西的名字不一样，这正是每一层的分工：

| | `-`（在 `-1` 里） | `-`（在 `3 - 1` 里） | 谁决定的 |
|---|---|---|---|
| token | `MinusToken` | `MinusToken` | 字符长得一样，Lexer 分不出来 |
| 语法树 | `UnaryExpression` | `BinaryExpression` | 出现的位置，Parser 决定 |
| 绑定树 | `Negation` | `Subtraction` | 含义和类型，Binder 决定 |

---

## 第 1 课：token 怎么变成表达式

**token 不是表达式。** `NumberToken 1` 是一个单词；`LiteralExpression` 包着它，才是一个有值的表达式。Parser 做的事就是不断地包：

```
parsePrimaryExpression   NumberToken                →  LiteralExpression
                         ( 表达式 )                  →  ParenthesizedExpression
parseFactor / parseTerm  表达式 运算符token 表达式     →  BinaryExpression
```

`BinaryExpression` 的左右两边又是表达式，所以能无限嵌套，树就是这样长出来的。

`parseTerm` 里的循环把已有的整棵树变成新节点的左孩子，所以 `10 - 4 - 3` 是 `(10 - 4) - 3`，左结合：

```java
var left = parseFactor();
while (当前是 + 或 -) {
    var operatorToken = nextToken();
    var right = parseFactor();
    left = new BinaryExpressionSyntax(left, operatorToken, right);
}
```

`matchToken` 也值得看：期望的 token 没出现时，它记一条错误，造一个假 token 返回。所以 `1 + * 2` 报错以后仍然有一棵完整的树，后面的代码不用处理 `null`。

和六条规则的逐条对照见 [docs/Minsk对比.md](../../docs/Minsk对比.md#21-其实它是从这里开始的只是没有写成规则)。

## 第 2 课：优先级变成数据

`parseTerm` 和 `parseFactor` 除了运算符以外完全一样。把"在哪一层"变成数字，两个方法就合并成一个 `parseExpression(parentPrecedence)`。

跟一遍 `1 + 2 * 3`：

```
parseExpression(0)   left = 1，看到 +（1 > 0），收下
  parseExpression(1)   left = 2，看到 *（2 > 1），收下
    parseExpression(2)   left = 3，到末尾，返回 3
  left = 2 * 3，返回
left = 1 + (2 * 3)
```

换成 `1 * 2 + 3`，第二层是 `parseExpression(2)`，看到 `+`（1 ≤ 2）就停下，把 2 还给 `*`。

输出和第 1 课完全一样（两课的 `expected.txt` 相同），说明这只是重构。好处从第 3 课开始体现。

## 第 3 课：一元运算符

`-` 有两种用法，靠**位置**区分：还没有左操作数时出现的是一元，已经有了以后出现的是二元。所以检查一元运算符的代码放在 `parseExpression` 的最前面。

一元的优先级（3）比所有二元运算符都高，于是 `-1 + 2` 是 `(-1) + 2`。

这一课 Evaluator 直接根据 `PlusToken`、`MinusToken` 计算。一个 token 在一元里是一个意思，在二元里是另一个意思，这是下一课要解决的问题之一。

## 第 4 课：Binder，为什么要第二棵树

语言里现在只有整数，没有 Binder 也能算。作者提前加它，是因为下面就要加 `bool`：到时候 `1 + true` 的形状完全正确，但没有意义，必须有一个地方来判断。

为什么不直接在语法树上加一个"类型"字段？因为两棵树回答的是不同的问题：

| | 语法树 | 绑定树 |
|---|---|---|
| 回答 | 用户写了什么 | 这是什么意思 |
| 运算符 | `MinusToken` | `Negation` 或 `Subtraction` |
| 括号 | 保留 | 去掉，作用已经体现在形状里 |
| 类型 | 没有 | 每个节点都有 |
| 出错时 | 仍然要有一棵完整的树 | 不会被拿去执行 |

`Binder.bindBinaryExpression` 是这条线的核心，四步：

```java
var boundLeft = bindExpression(syntax.left());                     // 1. 先绑定左边，得到它的类型
var boundRight = bindExpression(syntax.right());                   // 2. 再绑定右边
var boundOperatorKind = bindBinaryOperatorKind(                    // 3. 符号 + 左类型 + 右类型 → 含义
        syntax.operatorToken().kind(), boundLeft.type(), boundRight.type());
if (boundOperatorKind == null) { 报错; return boundLeft; }          // 4. 查不到就是类型错误
return new BoundBinaryExpression(boundLeft, boundOperatorKind, boundRight);
```

Evaluator 从这一课起只认绑定树，不再接触 token。

> 原版这个提交忘了处理括号，`(1 + 2)` 会让程序崩溃，第 8 课对应的 `ad17f05` 才补上。这里直接写对了。

## 第 5 课：true 和 false

第二种类型出现了，每一层的改动：

- **Lexer**：读一整个单词，再问 `SyntaxFacts.getKeywordKind` 它是不是关键字。以后加关键字不用再改 Lexer。
- **Parser**：`parsePrimaryExpression` 多一个分支。`true` 也是字面量，所以没有新的节点类，只给 `LiteralExpression` 加了 `value`。
- **Binder**：几乎没动。字面量的类型就是值的类型，`true` 自动得到 `Boolean`。
- **Evaluator**：返回值从 `int` 变成 `Object`。

上一课铺好的路马上用上了：

```
> 1 + true
错误: Binary operator '+' is not defined for types Integer and Boolean.
```

> 原版这个提交里 `true` 求出来是 `false`：它先读走了关键字，再去看"当前 token"是不是 `true`，看到的已经是下一个。下一个提交 `2d93733` 顺手修了。这里直接写对了。

## 第 6 课：! && ||

- **Lexer**：`&&` 有两个字符，要用 `lookahead()` 多看一个。
- **SyntaxFacts**：`&&` 是 2，`||` 是 1，原来的都往上挪两级。于是 `true || true && false` 是 `true || (true && false)`。
- **Parser：一个字都没改。** 这就是第 2 课的回报。
- **Binder**：`bindXxxOperatorKind` 里加一段"如果是 Boolean"。
- **Evaluator**：加三个 `case`。因为 Binder 已经检查过类型，`(boolean) left` 这样的强制转换不会失败。

`&&` 和 `||` 在 Minsk 里没有短路：进入 `switch` 之前，左右两边都已经算过了。

## 第 7 课：把类型规则也变成表

第 6 课的 Binder 里有一堆嵌套的"如果类型是……再看符号是……"。这和第 1 课的 `parseTerm`、`parseFactor` 是同一种问题，解法也一样，**把规则变成数据**：

```java
new BoundBinaryOperator(SyntaxKind.PlusToken, BoundBinaryOperatorKind.Addition, Integer.class),
new BoundBinaryOperator(SyntaxKind.AmpersandAmpersandToken, BoundBinaryOperatorKind.LogicalAnd, Boolean.class),
```

`bind(符号, 左类型, 右类型)` 就是在表里找一行，找不到就是类型错误。现在有两张表，各管各的：

| 表 | 决定什么 | 谁用 |
|---|---|---|
| `SyntaxFacts` 优先级表 | 树的形状 | Parser |
| `BoundBinaryOperator` 运算符表 | 类型是否合法、是什么运算 | Binder |

## 第 8 课：== 和 !=

`==` 和前面的运算符有两点不同：

1. **同一个符号用于两种类型**：`1 == 2` 和 `true == false` 都可以。在表里就是两行。
2. **结果类型和操作数类型不同**：`1 == 2` 两边是 int，结果是 bool。

第 2 点让原来的写法出错了。之前"二元表达式的类型 = 左边的类型"，照这样 `1 == 1` 会被当成 int。我把第 8 课的这一行改回去试了一下：

```
> 1 == 1 && 2 != 3
错误: Binary operator '&&' is not defined for types Integer and Integer.
```

所以运算符表多了一列"结果类型"，`BoundBinaryExpression.type()` 改为返回 `op.type()`。

Lexer 里 `!` 和 `!=` 开头相同，要先看后面是不是 `=`，即最长匹配。

---

## 总结：加一个运算符，每层改哪里

| 层 | 文件 | `!` | `&&` `\|\|` | `==` `!=` |
|---|---|---|---|---|
| 词法 | `SyntaxKind`、`Lexer` | 一个字符 | 多看一个字符 | 多看一个字符，并和 `!` 区分 |
| 语法 | `SyntaxFacts` | 一元表加一行 | 二元表加两级 | 二元表加一级 |
| | `Parser` | 不改 | 不改 | 不改 |
| 绑定 | `BoundXxxOperatorKind` | 加一个含义 | 加两个 | 加两个 |
| | `BoundXxxOperator`（第 7 课起） | 一行 | 各一行 | 各两行，结果类型是 bool |
| | `Binder` | 不改 | 不改 | 不改 |
| 求值 | `Evaluator` | 一个 `case` | 两个 | 两个 |

（第 6 课还没有运算符表，当时 `!` `&&` `||` 是写在 `Binder` 里的。）

## 练习：加一个 `<`

在第 8 课上自己加，按上面的表走一遍，一共改六个文件、每处一两行：

1. `SyntaxKind` 加 `LessToken`
2. `Lexer` 加 `case '<'`
3. `SyntaxFacts` 里和 `==` 放在同一级
4. `BoundBinaryOperatorKind` 加 `Less`
5. `BoundBinaryOperator` 加一行：两边 `Integer.class`，结果 `Boolean.class`
6. `Evaluator` 加 `case Less`

做对的话，`1 + 1 < 3 && true` 得到 `true`，`true < false` 报类型错误。再想一想：加 `<=` 时 Lexer 要注意什么？

## 和原版的关系

- 类名和结构照着原版，用 Java 的 `record` 写节点类，所以短很多。为了让相邻两课的差别更干净，第 1 课直接用了第 2 集才改的名字 `LiteralExpression`（原名 `NumberExpression`）。
- 打印 tokens 和绑定树是为了讲解新加的，原版当时只能打印语法树。
- 每一课都和原版对应的提交用同样的 3000 个表达式比对过语法树、错误和结果，除了上面提到的两个原版错误（括号崩溃、`true` 变成 `false`）以外全部一致。
- 类型在这里用 Java 的 `Integer.class`、`Boolean.class` 表示，和原版当时用 C# 的 `Type` 一样。后来原版换成了自己的 `TypeSymbol`，完整移植版 [minsk-java](../) 里就是这样。

接下来原版第 3 集加的是变量和赋值，完整版的 [Parser](../src/minsk/codeanalysis/syntax/Parser.java) 和 [Binder](../src/minsk/codeanalysis/binding/Binder.java) 可以当作终点来读。
