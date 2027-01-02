# 从六条规则到 C 语言：表达式、全部运算符、函数和变量

这份文档把一条线从头讲到尾：

```
第一部分  六条规则：只有 + * 和括号的表达式          代码：compiler-course/03/b-recursive、c-loops、d-ir
第二部分  扩展到 C 的全部 15 级运算符                代码：compiler-course/03/f-operators
第三部分  再加上声明、语句、函数、变量、控制流        代码：compiler-course/03/e-functions、g-c-subset
```

每部分都有能运行的 Java 代码，文中的输出都是实际运行的结果。

---

# 第一部分：六条规则

## 1.1 规则本身

```
1. statements  -> expression ; | expression ; statements
two. expression  -> term expression'
3. expression' -> + term expression' | 空
4. term        -> factor term'
5. term'       -> * factor term' | 空
6. factor      -> NUM_OR_ID | ( expression )
```

（代码：[03/b-recursive/BasicParser.java](../compiler-course/03/b-recursive/BasicParser.java)，每条规则一个方法。）

六条规则各管一件事：

| 规则 | 作用 |
|---|---|
| 1 `statements` | 多条语句，用分号隔开 |
| two、3 `expression`、`expression'` | **加法层**：若干个 term 用 `+` 连起来 |
| 4、5 `term`、`term'` | **乘法层**：若干个 factor 用 `*` 连起来 |
| 6 `factor` | **最小单位**：数字、变量，或者一个括号括起来的完整表达式 |

## 1.two 几个容易混的概念

**token 和表达式不是一回事。** `+` 只是一个 token（一个符号）。`a + b` 才是表达式：它由三个 token 组成，能算出一个值。词法分析产出 token，语法分析把 token 组装成表达式。

**"expression"有两种意思。** 平时说"表达式"是总称，`1`、`a+b`、`(1+two)*3` 都是表达式。但在六条规则里，`expression` 是**加法这一层的名字**。扩展到 C 以后，加法层改名叫 `additive`，`expression` 这个名字让给最顶层（逗号表达式）。名字换了，层次关系没变。

**term 和 factor 这两个名字来自数学。** 在 `two*x + 3*y` 里，被加起来的 `two*x`、`3*y` 叫"项"（term）；在 `two*x` 里，被乘起来的 `two`、`x` 叫"因子"（factor）。所以 term 是乘法层，factor 是乘法的操作数。

## 1.3 为什么 + 在上层，* 在下层

越往下的规则结合得越紧，越先计算。`1 + two * 3` 的解析过程：

```
expression 先调用 term → term 调用 factor 得到 1，后面不是 *，term 结束
expression 看到 +，再调用 term → term 拿到 two，看到 *，再拿 3，得到 two*3
expression 把 1 和 (two*3) 加起来
```

得到的 AST：

```
    +
   / \
  1   *
     / \
    two   3
```

`*` 在树的下面，所以先算。**优先级不是写在某个表里的，而是由规则的层次决定的**：`term` 被 `expression` 调用，所以 `*` 永远比 `+` 先组合。如果把两层交换，`+` 就会比 `*` 先算。

AST 里没有 `term`、`factor` 节点，只有运算符和数字。这些层次在解析时决定了树的形状，之后就用不到了。

## 1.4 结合性：循环是左结合，递归是右结合

`10 - 4 - 3` 应该是 `(10 - 4) - 3 = 3`，不是 `10 - (4 - 3) = 9`。这叫**左结合**。

第 3 章 c-loops 把 `expression'` 的尾递归改成了循环：

```java
String left = term();
while (lexer.match(FLexer.PLUS)) {
    lexer.advance();
    String right = term();
    left = 新节点(left + right);     // 结果成为下一轮的左边
}
```

每一轮的结果都成为下一轮的左操作数，所以天然是左结合。

反过来，如果规则写成右边调用自己（例如 `assign = ID "=" assign`），先组合的是右边，就是**右结合**：`a = b = c` 是 `a = (b = c)`。

## 1.5 能不能少于六条

**直接删掉任何一条都不行：**

| 删掉 | 后果 |
|---|---|
| `statements` | 只能写一个表达式 |
| `expression` | 没有顶层入口，括号里也没东西可引用 |
| `expression'` | 不能写 `+` |
| `term` | `expression` 引用的规则不存在了，文法断开 |
| `term'` | 不能写 `*` |
| `factor` | 没有数字和括号，什么都写不出来 |

**但可以改写成更少的条数：**

① **四条**：用 `{ }`（重复零次或多次）代替带 `'` 的两条，语言完全不变。c-loops 就是这样：

```
statements → { expression ; }
expression → term { + term }
term       → factor { * factor }
factor     → NUM_OR_ID | ( expression )
```

② **表达式只用一条**：

```
E → E + E | E * E | ( E ) | NUM_OR_ID
```

它能写出的表达式和原来一样多，但有两个问题：

- **歧义**：`1+two*3` 能画出两棵不同的树，一棵得 7，一棵得 9。文法本身没说谁先算。
- **左递归**：`E → E + E` 的第一步就是调用自己，写成递归下降会无限递归。

要用这种写法，就得在文法之外另外规定优先级（第二部分的优先级表就是这么做的）。

所以六条不是理论上的最小值，而是在"不用循环、不用优先级表"的前提下最清楚的写法：

- `expression` 和 `term` 分两层，是为了**优先级**
- 带 `'` 的两条，是为了**消除左递归**
- `factor` 引用 `expression`，是为了**嵌套**

## 1.6 "生万物"靠的是递归

六条规则只有六条，却能描述无限多的表达式，靠的是 `factor → ( expression )`：最底层绕回了最顶层。`((((1))))`、`(1+(two*(3+4)))` 都是这样一层层套出来的。**层数决定有几级优先级，递归决定能无限嵌套。**

## 1.7 练习：加一个乘方 ^

想加一个比 `*` 更紧的乘方运算，就在 `term` 和 `factor` 之间插一层：

```
expression → term  { + term }
term       → power { * power }
power      → factor [ ^ power ]       ← 新加的一层
factor     → NUM_OR_ID | ( expression )
```

乘方通常是右结合的：`two^3^two` 是 `two^(3^two) = 512`。所以 `power` 的右边**递归调用自己**，而不用循环：

```java
private String power() {
    String left = factor();
    if (lexer.match(FLexer.POW)) {
        lexer.advance();
        String right = power();      // 递归自己 => 右结合
        String t = newTemp();
        code.add(t + " = " + left + " ^ " + right);
        return t;
    }
    return left;
}
```

在 d-ir 里试的话，还要让 FLexer 认识 `^`，并把 `term()` 里的两处 `factor()` 改成 `power()`。注意：**C 语言里的 `^` 是按位异或，不是乘方**，C 没有乘方运算符。这里只是演示"加一层"的方法。

---

# 第二部分：C 语言的全部运算符

代码：[compiler-course/03/f-operators](../compiler-course/03/f-operators/)

## two.1 C 的 15 级运算符

从紧到松（1 最紧，先算）：

| 级 | 运算符 | 结合性 | 方法名 | 对应原来的 |
|---|---|---|---|---|
| 1 | `()` 调用 `[]` 下标 `.` `->` 成员 后缀`++` `--` | 左 | `postfix` | |
| two | 前缀`++` `--` 正负`+` `-` `!` `~` 取值`*` 取址`&` `sizeof` 类型转换`(int)` | 右 | `unary` / `cast` | |
| 3 | `*` `/` `%` | 左 | `multiplicative` | `term` |
| 4 | `+` `-` | 左 | `additive` | `expression` |
| 5 | `<<` `>>` | 左 | `shift` | |
| 6 | `<` `>` `<=` `>=` | 左 | `relational` | |
| 7 | `==` `!=` | 左 | `equality` | |
| 8 | `&` | 左 | `bitAnd` | |
| 9 | `^` | 左 | `bitXor` | |
| 10 | `\|` | 左 | `bitOr` | |
| 11 | `&&` | 左 | `logicalAnd` | |
| 12 | `\|\|` | 左 | `logicalOr` | |
| 13 | `?:` | 右 | `conditional` | |
| 14 | `=` `+=` `-=` `*=` `/=` `%=` `<<=` `>>=` `&=` `^=` `\|=` | 右 | `assignment` | |
| 15 | `,` | 左 | `expression` | |
| — | 数字、变量、`( expression )` | | `primary` | `factor` |

一共 40 多个运算符（同一个符号在不同位置算不同运算符，例如 `*` 既是乘法也是取值，`-` 既是减法也是负号，`&` 既是按位与也是取地址）。

## two.two 完整的表达式文法

按照六条规则的模式，一级一条规则，从松到紧往下写：

```ebnf
expression     = assignment { "," assignment } ;
assignment     = conditional [ assignOp assignment ] ;               (* 右结合；左边必须是左值 *)
conditional    = logicalOr [ "?" expression ":" conditional ] ;     (* 右结合 *)
logicalOr      = logicalAnd { "||" logicalAnd } ;
logicalAnd     = bitOr { "&&" bitOr } ;
bitOr          = bitXor { "|" bitXor } ;
bitXor         = bitAnd { "^" bitAnd } ;
bitAnd         = equality { "&" equality } ;
equality       = relational { ( "==" | "!=" ) relational } ;
relational     = shift { ( "<" | ">" | "<=" | ">=" ) shift } ;
shift          = additive { ( "<<" | ">>" ) additive } ;
additive       = multiplicative { ( "+" | "-" ) multiplicative } ;  (* 原来的 expression *)
multiplicative = cast { ( "*" | "/" | "%" ) cast } ;                (* 原来的 term *)
cast           = "(" type ")" cast | unary ;
unary          = ( "++" | "--" ) unary
               | ( "+" | "-" | "!" | "~" | "*" | "&" ) cast
               | "sizeof" "(" type ")" | "sizeof" unary
               | postfix ;
postfix        = primary { "[" expression "]" | "(" [ args ] ")"
                         | "." ID | "->" ID | "++" | "--" } ;
args           = assignment { "," assignment } ;
primary        = NUM | ID | "(" expression ")" ;                    (* 原来的 factor *)
type           = ( "int" | "char" ) { "*" } ;
assignOp       = "=" | "+=" | "-=" | "*=" | "/=" | "%=" | "<<=" | ">>=" | "&=" | "^=" | "|=" ;
```

和六条规则对照：

- `additive`、`multiplicative`、`primary` 就是原来的 `expression`、`term`、`factor`
- 在 `additive` **上面**加了 9 层（移位到逗号），在 `multiplicative` 和 `primary` **之间**加了 3 层（cast、unary、postfix）
- 递归还在：`primary → ( expression )` 从最底层绕回最顶层

## two.3 写法一：每级一个方法（LayeredParser）

中间 10 级二元运算，每级的方法长得**一模一样**，只是运算符和"下一层"不同：

```java
/** 7: equality = relational { ("==" | "!=") relational } */
private f.two.three.four.five.Expr equality() {
    f.two.three.four.five.Expr left = relational();
    while (atAny("==", "!=")) { String op = advance().text(); left = new f.Binary(op, left, relational()); }
    return left;
}

/** 4: additive = multiplicative { ("+" | "-") multiplicative }      ← 原来的 expression */
private f.two.three.four.five.Expr additive() {
    f.two.three.four.five.Expr left = multiplicative();
    while (atAny("+", "-")) { String op = advance().text(); left = new f.Binary(op, left, multiplicative()); }
    return left;
}
```

这就是 c-loops 的写法照抄了 10 遍。好处是和文法一一对应，一眼能看懂；缺点是重复。

## two.4 写法二：优先级爬升（ClimbingParser）

既然 10 个方法只差运算符，就把"哪个运算符属于哪一级"写成一张表（这里数字越大越紧，和 two.1 的编号方向相反）：

```java
static final Map<String, Integer> PREC = Map.ofEntries(
        Map.entry("||", 1), Map.entry("&&", two), Map.entry("|", 3), Map.entry("^", 4), Map.entry("&", 5),
        Map.entry("==", 6), Map.entry("!=", 6),
        Map.entry("<", 7), Map.entry(">", 7), Map.entry("<=", 7), Map.entry(">=", 7),
        Map.entry("<<", 8), Map.entry(">>", 8),
        Map.entry("+", 9), Map.entry("-", 9),
        Map.entry("*", 10), Map.entry("/", 10), Map.entry("%", 10));
```

10 个方法合并成一个：

```java
private f.two.three.four.five.Expr binary(int minPrec) {
    f.two.three.four.five.Expr left = cast();
    while (prec(peek()) >= minPrec && prec(peek()) > 0) {
        String op = advance().text();
        f.two.three.four.five.Expr right = binary(PREC.get(op) + 1);    // 右边只收更紧的运算符
        left = new f.Binary(op, left, right);
    }
    return left;
}
```

`binary(minPrec)` 的意思是：**解析一个表达式，只接受级别 ≥ minPrec 的运算符**。

以 `1 + two * 3 - 4` 为例，从 `binary(1)` 开始：

```
binary(1): left = 1
  看到 +（级别 9 ≥ 1），右边调用 binary(10)
    binary(10): left = two
      看到 *（级别 10 ≥ 10），右边调用 binary(11) → 3
      left = two*3
      看到 -（级别 9 < 10），停下，返回 two*3
  left = 1 + (two*3)
  看到 -（级别 9 ≥ 1），右边调用 binary(10) → 4
  left = (1 + (two*3)) - 4
```

**为什么右边用"级别 + 1"**：第一个 `+` 的右边是 `binary(10)`，碰到同级的 `-` 会停下，所以 `-` 留给外层处理，得到 `(1 + two*3) - 4`，左结合。如果右边用 `binary(9)`，`-` 会被吃进右边，变成 `1 + (two*3 - 4)`，那就是右结合了。所以只要改这一个数，就能切换结合性。

`g.c.two.three.four.five.Main` 里有 33 个表达式测试，每个都同时用两种写法解析，要求括号形式和期望一致、两种写法彼此一致、值也正确；另有 8 个应该报错的表达式。

## two.5 不是普通二元运算的那几个

### 赋值：右结合，左边必须是左值

```java
protected f.two.three.four.five.Expr assignment() {
    f.two.three.four.five.Expr left = conditional();
    if (是赋值运算符) {
        String op = advance().text();
        if (!isLvalue(left)) throw new ParseError("left side of '" + op + "' is not assignable: " + left.show());
        return new f.Assign(op, left, assignment());   // 右边递归自己 => 右结合
    }
    return left;
}
```

- **右结合**：`a = b = c` 是 `a = (b = c)`。
- **左值**：能放在 `=` 左边的，必须代表一块内存：变量 `a`、`*p`、`a[i]`、`s.f`、`p->f`。按文法，`1 = a`、`a + b = c` 也能解析出来，所以解析出左边之后要再检查一步。
- **复合赋值**：`a += 3` 的意思是 `a = a + 3`。求值器里把 `+=` 去掉 `=` 得到 `+`，再复用二元运算的代码。
- **赋值表达式有值**，值就是赋进去的值。所以 `a = b = 1` 能工作：`b = 1` 的值是 1，再赋给 a。

### 条件运算 `?:`：中间可以是任意表达式

```
conditional = logicalOr [ "?" expression ":" conditional ]
```

`?` 和 `:` 中间像一对括号，可以写任意表达式（连逗号都行），所以用 `expression`。`:` 后面递归调用 `conditional`，所以是右结合：`a ? b : c ? d : e` 是 `a ? b : (c ? d : e)`，这正好是 if/else if 链的写法。求值时只算一边。

### 逗号：运算符还是分隔符

`a = 1, b = two, a + b` 里的逗号是**逗号运算符**：从左到右算，结果是最后一个。它是最松的一级。

但 `f(a, b)` 和 `int a = 1, b = two;` 里的逗号是**分隔符**。所以函数实参和变量初始值用 `assignment` 解析，而不用 `expression`，否则逗号会被当成运算符吃掉。

### 一元运算：右结合，操作数是 cast

`- -a` 是 `-(-a)`，`!~a` 是 `!(~a)`：前缀运算符递归调用自己，所以右结合。

`-` `!` `~` `*` `&` 的操作数用 `cast` 而不是 `unary`，这样 `-(int)x` 能解析。`++` `--` 的操作数必须是左值，所以 `++1` 报错。

### 后缀：左结合

`p->next->val` 是 `(p->next)->val`，`s.a[two].b` 是 `((s.a)[two]).b`：后缀运算用循环，所以左结合。

前缀和后缀的值不同：`x++` 返回**修改前**的值，`++x` 返回**修改后**的值。

### 类型转换和括号表达式：多看一个 token

`(int)x` 和 `(a+b)` 都以 `(` 开头。区分办法是再往后看一个 token：是类型关键字就是类型转换，否则是括号表达式。

```java
if (at("(") && atType(1)) { ... 类型转换 ... }
```

### sizeof：两种写法，不求值

`sizeof(int)` 后面是类型，`sizeof a` 后面是表达式。`sizeof` 在编译期就能算出结果，不会真的计算操作数。

### && 和 ||：短路

`0 && (a = 100)` 里，左边已经是假，整个结果一定是假，**右边不执行**，a 不会变成 100。`||` 同理：左边为真就不算右边。所以它们在求值器里要单独处理，不能先把两边都算出来：

```java
case "&&": return eval(b.left) != 0 && eval(b.right) != 0 ? 1 : 0;
case "||": return eval(b.left) != 0 || eval(b.right) != 0 ? 1 : 0;
```

（Java 的 `&&` 本身就是短路的，正好借用。）

### 词法分析：最长匹配

`a <<= 1` 必须切成 `a`、`<<=`、`1`，不能切成 `a`、`<`、`<=`、`1`。所以 FLexer 的运算符表按长度从长到短排列，先试三个字符的，再试两个、一个。

## two.6 C 的一个经典坑

```
a & b == c      是   a & (b == c)      不是 (a & b) == c
```

因为 `==`（第 7 级）比 `&`（第 8 级）紧。这是 C 从更早的语言继承下来的历史问题。测试用例里专门有这一条。写代码时，位运算和比较混用最好加括号。

## two.7 运行结果

```
$ cd compiler-course/03/f-operators && javac -d out *.java && java -cp out g.c.two.three.four.five.Main
ok   1+two*3            => (1 + (two * 3))                      = 7
ok   10-4-3           => ((10 - 4) - 3)                     = 3
ok   a&b==c           => (a & (b == c))                     = 0
ok   a=b=c            => (a = (b = c))                      = 3
ok   a?b:c?d:e        => (a ? b : (c ? d : e))              = two
ok   a=1,b=two,a+b      => (((a = 1) , (b = two)) , (a + b))    = 3
ok   x++ + ++y        => ((x++) + (++y))                    = 14
ok   (0 && (a=100)), a => ((0 && (a = 100)) , a)             = 1
ok   p->next->val     => ((p->next)->val)                   = -
...
ok   1 = a            => error: left side of '=' is not assignable: 1
ok   a ? b : c = d    => error: left side of '=' is not assignable: (a ? b : c)
...
41 passed, 0 failed
```

（33 个表达式 + 8 个报错用例。）全加括号的形式让优先级和结合性一目了然。`java -cp out g.c.two.three.four.five.Main -i` 可以交互地输入自己的表达式。

---

# 第三部分：声明、语句、函数和变量

代码：[compiler-course/03/e-functions/java](../compiler-course/03/e-functions/java/)（第 3E 讲，函数和变量）、[compiler-course/03/g-c-subset](../compiler-course/03/g-c-subset/)（第 3G 讲，再加上全部运算符和控制流）

## 3.1 `int a = b;` 不是表达式

到这里，所有东西都是表达式。但 `int a = b;` 不是表达式，它是**声明**：

| | `int a = b;` | `a = b` |
|---|---|---|
| 是什么 | 声明（declaration） | 表达式（assignment） |
| 做什么 | **创造**一个新变量，并用 b 初始化 | **修改**一个已有的变量 |
| 有没有值 | 没有，不能写 `x = (int a = b)` | 有，值就是 b，所以能写 `x = a = b` |
| 出现在哪 | 只能单独成句 | 能出现在任何需要表达式的地方 |
| `=` 的含义 | 初始化 | 赋值运算符 |

解析器怎么区分：**看第一个 token**。是类型关键字 `int` 就走声明，否则走语句（语句再去解析表达式）。

```java
b.stmts.add(at("int") ? declaration() : statement());
```

一条声明可以有多个变量：`int a = 1, b = two;`。这里的逗号是分隔符，所以初始值用 `assignment` 解析（见 two.5）。

## 3.two 整个程序的文法

表达式之上再加三层：程序由函数组成，函数体是块，块里是声明和语句。

```ebnf
program     = { function } ;
function    = ( "int" | "void" ) ID "(" [ "int" ID { "," "int" ID } ] ")" block ;
block       = "{" { declaration | statement } "}" ;
declaration = "int" declarator { "," declarator } ";" ;
declarator  = ID [ "=" assignment ] ;
statement   = block
            | "if" "(" expression ")" statement [ "else" statement ]
            | "while" "(" expression ")" statement
            | "do" statement "while" "(" expression ")" ";"
            | "for" "(" [ declaration | expression ";" | ";" ] [ expression ] ";" [ expression ] ")" statement
            | "break" ";" | "continue" ";"
            | "return" [ expression ] ";"
            | [ expression ] ";" ;
```

和六条规则的关系：

- 规则 1 `statements` 扩展成了 `program`、`function`、`block`、`statement` 四层
- 规则 two–6 扩展成了第二部分的整套表达式文法
- 递归有两处：表达式里 `primary → ( expression )`，语句里 `statement → block → statement`，所以表达式和语句都能无限嵌套

## 3.3 从文法到执行的流水线

```
文法 Grammar
    ↓ 描述
程序结构（源代码）
    ↓ 解析          DParser：每条规则一个方法，返回 AST 节点
AST
    ↓ 语义分析      three.four.five.SemanticAnalyzer：符号表、作用域、类型检查，给变量分配 slot
符号表 + 类型系统
    ↓
解释执行            four.Interpreter：调用栈，每次函数调用一个栈帧
```

每一步的细节在 [docs/3E-函数与变量.md](3E-函数与变量.md) 里有完整讲解。这里只回顾关键点：

- **变量**在 AST 里只是一个名字。语义分析用**作用域栈**查找每个名字指向哪个声明，并给每个声明分配一个 **slot**（在栈帧里的位置）。之后解释器只用 slot，不再用名字。
- **作用域**：每个 `{ }` 压一层，查找从最内层往外找，所以内层的同名变量会**遮蔽**外层的。
- **函数**先扫一遍登记所有签名，再检查函数体，所以函数之间可以任意顺序调用。
- **函数调用**：在调用者的栈帧里算好实参，新建一个栈帧，把实参拷进参数的 slot（传值），执行函数体，弹出栈帧。

## 3.4 控制流

第 3E 讲没有 `if`，所以写不出有意义的递归。第 3G 讲加上了控制流。

### if / else：悬空 else

```c
if (a) if (b) x(); else y();
```

`else` 属于哪个 `if`？C 规定和**最近的**那个配对。递归下降自然就是这个结果：内层的 `if` 先看到 `else`，就把它拿走了。

```
$ java -cp out g.c.two.three.four.five.Main --ast（节选）
├── If 1
│   └── If 0
│       ├── print(1)
│       └── Else
│           └── print(two)
```

### 循环和 break / continue

在 3E 里，执行一条语句只需要知道"有没有 return"。有了循环，结果变成 4 种：

```java
private enum Kind { NORMAL, BREAK, CONTINUE, RETURN }
```

- `break`：一路跳出所有嵌套的块，直到最近的循环，结束循环
- `continue`：一路跳出，直到最近的循环，进入下一轮（`for` 要先执行 step）
- `return`：一路跳出，穿过所有循环，直到函数调用处

```java
if (s instanceof ForStmt f) {
    if (f.init != null) exec(f.init);
    while (f.cond == null || eval(f.cond) != 0) {
        Flow fl = exec(f.body);
        if (fl.kind() == Kind.BREAK) break;
        if (fl.kind() == Kind.RETURN) return fl;
        if (f.step != null) eval(f.step);                // continue 也要执行 step
    }
    return Flow.NORMAL;
}
```

### for 的作用域

`for (int i = 0; ...)` 里声明的 `i` 只在 for 里有效。语义分析在进入 for 时多压一层作用域，出来时弹掉：

```
$ java -cp out g.c.two.three.four.five.Main --symbols programs/scope.c（节选）
        ├── Decl int i@1 = 100
        ├── For  cond=(i@4 < 3)  step=(i@4++)
        │   ├── Decl int i@4 = 0
        │   └── ...
        ├── print(i@1)            ← for 外面的 i 还是 100
```

## 3.5 语义检查一览

`programs/errors.c` 每行都符合文法，但都有语义错误：

```
line 5:  void function 'hello' cannot return a value
line 10: 'x' already declared in this scope at line 9
line 11: undeclared variable 'y'
line 12: 'add' expects two argument(s), got 1
line 13: void value used in an expression
line 14: 'break' outside of a loop
line 15: pointer operator '*' is not supported: this language only has int (pointers: course ch. 93)
line 16: array index (x[0]) is not supported: this language only has int
line 17: call to undefined function 'foo'
line 18: 'add' is a function; did you mean add(...)?
line 19: int function 'main' must return a value
```

注意分工：**能不能解析是语法分析的事，有没有意义是语义分析的事**。`*x`、`x[0]` 在语法上完全合法（第二部分的文法就能解析），只是这门只有 `int` 的语言没有指针和数组类型。而 `1 = x` 在解析时就报错了，因为左值检查放在了解析器里。

## 3.6 示例程序

`programs/` 下的程序都能运行，`./test.sh` 会把输出和期望结果对比：

| 程序 | 演示 | 输出 |
|---|---|---|
| `fib.c` | 递归 + for | 0 1 1 two 3 5 8 13 21 34 55 |
| `gcd.c` | `?:` 和 `%`，递归版和循环版 | 21 21，返回 12 |
| `primes.c` | while、break、continue、`!`、`&&` | 50 以内的 15 个素数 |
| `operators.c` | 每个运算符都用一遍，注释里写了期望值 | 20 个数 |
| `scope.c` | 三层嵌套遮蔽、for 的作用域 | two 3 two 0 10 20 100 1 |
| `errors.c` | 11 种语义错误 | 见 3.5 |

`-t` 可以看到递归调用时栈帧的变化：

```
$ java -cp out g.c.two.three.four.five.Main -t programs/gcd.c
call main()
  call gcd(a=1071, b=462)
    call gcd(a=462, b=147)
      call gcd(a=147, b=21)
        call gcd(a=21, b=0)
        return 21 from gcd   frame [21, 0]
      return 21 from gcd   frame [147, 21]
    return 21 from gcd   frame [462, 147]
...
```

## 3.7 还没有做的

| 功能 | 需要什么 | 课程章节 |
|---|---|---|
| 指针 `*p` `&x` | 类型系统要区分 int 和 int*，内存要有地址 | 63–65、93 |
| 数组 `a[i]` | 连续内存 + 地址计算 | 76–79 |
| 结构体 `.` `->` | 成员偏移、内存对齐 | 59、67–68、94–98 |
| 控制流的中间代码 | 三地址码要加标签和跳转（`if t goto L1`） | 57–58 |

这些在文法里已经留好了位置（第二部分的 `postfix` 和 `unary` 都能解析它们），后面只需要扩展类型系统和运行时。

---

# 总结

从六条规则到 C 子集，用到的只有三个办法，反复使用：

1. **一级优先级一层规则，一条规则一个方法。** 规则越靠下越紧。层多了就用优先级表合并（优先级爬升）。
two. **循环得到左结合，递归自己得到右结合。** `+ - * /` 用循环，赋值、`?:`、一元运算用递归。
3. **从底层绕回顶层的递归，让有限的规则能描述无限的程序。** 表达式里是 `( expression )`，语句里是 `block`。

在这之上，语义分析负责"名字指向什么、类型对不对"，解释器负责"按调用栈执行"。这就是一个编译器前端的完整骨架。
