# class 是怎么做语义分析的

代码在 [mjavac/](../mjavac/)：用 Java 写的 Java 编译器，输出能直接运行的 `.class`。文中的输出都是实际运行的结果，可以自己重现：

```bash
cd mjavac
./mjavac.sh --symbols examples/Animals.java    # 符号表
./mjavac.sh --trace   examples/Animals.java    # 每个名字怎么找到的
./mjavac.sh --typed   examples/Animals.java    # 语义分析的结果
```

## 先说结论

第 3E 讲的 `SemanticAnalyzer` 已经有了语义分析的骨架：**一张符号表，走两遍**。第一遍登记所有函数的签名，第二遍检查函数体。编译 class 用的还是这个骨架，只是多了三件事：

1. **符号表多了一层。** 原来是"函数 → 局部变量"，现在是"类 → 字段和方法 → 局部变量"，而且类与类之间有继承关系。
2. **查名字多了几步。** 局部变量找不到，还要去本类的字段里找，再去父类里找。找到字段以后，还要补上省略的 `this`。
3. **多了类与类之间的规则。** 子类的方法能不能重写父类的，抽象方法有没有都实现。这些和任何一条语句都无关。

`if`、`while` 在这里没有特殊地位：它们要求条件是 `boolean`，然后继续分析里面的语句。难点都在"这个名字到底是谁"。

```
Lexer → Parser ──▶ Enter ──▶ Check ──▶ Attr ──▶ Flow ──▶ Gen → ClassWriter
token   语法树      登记       类之间     方法体     流程      字节码    .class
                  └────────── 语义分析 ──────────┘
```

---

## 1. 例子

[examples/Animals.java](../mjavac/examples/Animals.java)，删掉了 `Dog`：

```java
abstract class Animal {
    static int count;
    String name;
    int legs = 4;

    Animal(String name) { this.name = name; count++; }

    abstract String sound();
    void speak() { System.out.println(name + ": " + sound()); }
    void speak(int times) { for (int i = 0; i < times; i++) speak(); }
}

class Bird extends Animal {
    int legs = 2;

    Bird() { super("bird"); }

    String sound() { return "tweet"; }
    void speak() {
        super.speak();
        System.out.println("(" + legs + " legs, not " + super.legs + ")");
    }
}
```

语法分析的结果里，名字只是字符串。`name + ": " + sound()` 是这样的：

```
Binary '+'
  left: Binary '+'
    left: Ident 'name'
    right: Literal ": "
  right: Call 'sound'
```

`name` 是局部变量、字段还是根本不存在？`sound` 是谁的方法？语法树回答不了，这就是语义分析要做的事。

## 2. Enter：登记，分三遍

[Enter.java](../mjavac/src/mjavac/semantic/Enter.java) 不看方法体，只把每个类"有什么"填进符号表。

| 遍 | 登记什么 | 为什么要等上一遍 |
|---|---|---|
| 1 | 类名 | |
| 2 | `extends`、`implements` | 父类可能写在后面，甚至在另一个文件里 |
| 3 | 字段和方法的签名 | 参数和字段的类型可以是任何一个类 |

只走一遍行不行？看这两个类：

```java
class Node { List next; }
class List { Node head; int f() { return head.next.head == null ? 0 : 1; } }
```

处理 `Node` 时 `List` 还没出现，反过来写也一样。互相引用时总有一个在后面，所以先登记全部名字，再解析它们。第 3E 讲让 `main` 调用写在后面的函数，用的是同一个办法。

第 2 遍结束后要检查**循环继承**（`A extends B`、`B extends A`）。这个检查必须在这里做：后面每次查名字都要沿父类链往上走，有环就是死循环。

登记完的符号表长这样，它就是 `ClassSymbol` 里的内容：

```
class Bird extends Animal
  字段
    int legs                     自己声明
    static int count             继承自 Animal
    String name                  继承自 Animal
    int legs                     继承自 Animal，被 Bird.legs 隐藏
  构造函数
    Bird()
  方法（在 Bird 的对象上调用时执行谁）
    sound() : String             → Bird.sound()   重写 Animal
    speak() : void               → Bird.speak()   重写 Animal
    speak(int) : void            → Animal.speak(int)   继承
```

注意字段和方法的区别：**字段是隐藏，方法是重写。** 一个 `Bird` 对象里真的有两个 `legs`，一个是 2，一个是 4。而 `speak()` 只有一个会执行。

类没有写构造函数时，`Enter` 补一个无参的。构造函数在 class 文件里是名叫 `<init>` 的普通方法，所以这里也当方法存。

## 3. Check：类与类之间的规则

[Check.java](../mjavac/src/mjavac/semantic/Check.java) 这时所有签名都有了，还没有看任何方法体。

**重写**：子类的方法和父类（或接口）的某个方法**名字和参数类型都相同**，就是重写它，必须满足：

- 返回类型相同，或者是它的子类（`Animal copy()` 可以重写成 `Dog copy()`）
- 访问权限不能更窄
- 不能多抛受检异常
- 父类的方法不是 `final`；两边要么都是 `static`，要么都不是

这几条都来自同一个理由：拿着 `Animal` 类型的变量调用，实际执行的可能是子类的版本，子类不能让调用者的预期落空。

**抽象方法**：对每个非抽象的类，找出它继承到的所有抽象方法，逐个问"在这个类的对象上调用它，会执行谁"。答案如果还是抽象的，就报错。

回答这个问题的是 `Check.implementation`：沿父类链从下往上，第一个名字和参数类型都相同的就是。**JVM 运行时为 `invokevirtual` 选择目标，用的是同一条规则**，上面符号表里 `→` 右边的就是它算出来的。

## 4. Attr：方法体里的每个名字

[Attr.java](../mjavac/src/mjavac/semantic/Attr.java) 自底向上走语法树，每个表达式返回一个带类型的新节点，和 Minsk 的 `Binder` 是同一种做法。它需要知道"我在哪里"：哪个类、是不是静态方法、现在看得见哪些局部变量。这些放在 [Env.java](../mjavac/src/mjavac/semantic/Env.java) 里。

### 4.1 单独一个名字：`x`

查找顺序：**局部变量（从里层到外层）→ 本类的字段 → 父类的字段 → 接口的常量**，找到第一个就停。代码是 `Attr.variable`。

`--trace` 把过程打印出来。构造函数里的 `this.name = name`，同一个词两次指的是不同的东西：

```
7 | this.name = name;
      字段 .name：左边的类型是 Animal，Animal ✓ String
      名字 name：局部变量 ✓ String
```

`speak()` 里的 `name` 前面什么都没有，但没有同名的局部变量，于是找到字段，并补上 `this`：

```
13 | void speak() { System.out.println(name + ": " + sound()); }
      名字 name：局部变量 ✗，字段 Animal ✓ String，补上 this → this.name
```

补 `this` 之前要检查有没有 `this`：

- 在 `static` 方法里没有，报 `non-static variable … cannot be referenced from a static context`。
- 在 `super(...)` 的实参里也不行，这时父类部分还没构造好。

### 4.2 带点的名字：`a.b`

先确定左边 `a` 的类型，再到那个类型里找 `b`。但 `a` 自己就有歧义：`System.out` 的 `System` 是类，`dog.name` 的 `dog` 是变量，两者语法树完全一样。规则是**先当变量找，找不到再当类名找**：

```
      名字 System：不是变量，是类名
      字段 .out：左边的类型是 System，System ✓ PrintStream
```

这里有一个关键点：找字段用的是**变量声明的类型**，不是对象的实际类型。

```java
Animal a = new Bird();
System.out.println(a.legs);     // 4，不是 2
```

```
39 | System.out.println(a.legs);
      字段 .legs：左边的类型是 Animal，Animal ✓ int
```

编译器只知道 `a` 是 `Animal`，所以找到 `Animal.legs`，写进字节码，运行时不再改变。

### 4.3 调用方法：先选签名，再选实现

方法可以重载，名字相同的有好几个，所以不能"找到第一个就停"。[Resolve.findMethod](../mjavac/src/mjavac/semantic/Resolve.java) 分三步：

1. **收集**：自己、父类、接口里所有同名的方法。被重写掉的不算。
2. **筛选**：实参能传进去的留下。
3. **选最具体的**：每个参数都不比别人宽的那个。选不出来就是 `reference to … is ambiguous`。

```
42 | d.speak(2);
      方法 speak(int)：从 Dog 开始找，同名的有 Animal.speak()、Animal.speak(int)
          实参能传进去的：Animal.speak(int)
          选中 Animal.speak(int) : void，虚方法，运行时按对象的实际类型决定执行谁
```

`println(name + …)` 是第 3 步的例子。`println(Object)` 也能接收字符串，但 `String` 更具体：

```
          实参能传进去的：PrintStream.println(Object)、PrintStream.println(String)；最具体的：PrintStream.println(String)
```

所以一次方法调用其实选了两回：

| | 什么时候 | 谁来选 | 依据 |
|---|---|---|---|
| 重载：哪个**签名** | 编译时 | `Resolve` | 变量声明的类型、实参的类型 |
| 重写：哪个**实现** | 运行时 | JVM | 对象的实际类型 |

`a.speak()` 编译时选中 `Animal.speak()`，运行时执行 `Bird.speak()`。有三种调用不做第二步，编译时就定死了：`static` 方法、`private` 方法、`super.m()`。`super.speak()` 如果也按实际类型选，就会回到自己，无限递归。

### 4.4 结果：类型树

`Attr` 的输出里没有悬而未决的名字了。`{ }` 里是名字对应的符号，`++` 是字符串拼接：

```
class Bird
  实例初始化（放进每个调用 super(...) 的构造函数）
      this.{Bird.legs} = 2
  构造函数 Bird()
      super("bird")  → 构造函数 Animal.Animal(String)
  void speak()
      super.{Animal.speak()}()
      System.out.{PrintStream.println(String)}((((("(" ++ this.{Bird.legs}) ++ " legs, not ") ++ this.{Animal.legs}) ++ ")"))
```

`legs` 和 `super.legs` 都是"取 `this` 的字段"，差别只在符号：一个是 `Bird.legs`，一个是 `Animal.legs`。

`int legs = 2;` 不是在声明的地方执行的，它会被放进构造函数，接在 `super(...)` 后面。以 `this(...)` 开头的构造函数不放，否则初始化会做两遍。

## 5. Flow：沿着执行顺序再走一遍

有些错误单看一个表达式看不出来，要看"走到这里之前发生过什么"。[Flow.java](../mjavac/src/mjavac/semantic/Flow.java) 检查三类：

- **可达性**：`return` 后面的语句、缺少 `return`
- **明确赋值**：局部变量读之前一定赋过值；`final` 字段在每个构造函数里恰好赋值一次
- **受检异常**：要么 `catch`，要么写进 `throws`

做法是带着一个集合往前走，集合里是"一定已经赋值的变量"。遇到 `if` 分成两份各走各的，汇合时取**交集**：

```java
int x; if (p) x = 1;             System.out.println(x);   // 错：一条路赋了，一条没赋
int y; if (p) y = 1; else y = 2; System.out.println(y);   // 对
```

这一步不能省。没赋值的局部变量如果混过去，生成的 class 会被 JVM 的字节码校验拒绝。

## 6. 到了字节码，语义分析的结论还在

[Gen.java](../mjavac/src/mjavac/gen/Gen.java) 不再查任何名字，只把类型树翻译成指令。`Bird` 里 `super.speak()` 和 `super.legs`，用 `javap -c` 看到的是：

```
 1: invokespecial #24     // Method Animal.speak:()V     super.speak()：固定调用，不看实际类型
20: getfield      #14     // Field legs:I                legs：本类的，javap 省略了 Bird
32: getfield      #46     // Field Animal.legs:I         super.legs
```

选哪条调用指令，完全由 `Attr` 查到的符号决定：

| 符号 | 指令 |
|---|---|
| `static` 方法 | `invokestatic` |
| 构造函数、`private` 方法、`super.m()` | `invokespecial` |
| 接口里的方法 | `invokeinterface` |
| 其他 | `invokevirtual` |

符号表也没有消失：`ClassSymbol` 里的字段和方法，几乎原样变成 class 文件里的字段表和方法表。另一个编译器编译使用它的代码时，就从 class 文件里把这张符号表读回来。

## 7. 错误各由谁发现

[examples/Broken.java](../mjavac/examples/Broken.java) 里每处错误对应一个阶段：

| 代码 | 报错 | 谁 |
|---|---|---|
| `long area()` 重写 `int area()` | `return type long is not compatible with int` | Check |
| `class Square` 没有实现 `area()` | `is not abstract and does not override abstract method area()` | Check |
| 子类里用父类的 `private int id` | `id has private access in Shape` | Attr |
| `static` 方法里用 `side` | `non-static variable side cannot be referenced…` | Attr |
| `Square q = s;`，`s` 是 `Shape` | `Shape cannot be converted to Square` | Attr |
| `s.grow()`，`grow` 只在 `Square` 里有 | `cannot find symbol: method grow(), location: class Shape` | Attr |

最后一条和 `a.legs` 是同一个道理：`s` 里装的确实是 `Square`，但编译器只看声明的类型。

## 8. 和前面的代码对照

| | 3E / 3G 的 `SemanticAnalyzer` | Minsk 的 `Binder` | 这里 |
|---|---|---|---|
| 全局符号 | 函数表 | 函数表 | `ClassTable`：类 → 字段、方法 |
| 局部符号 | 作用域栈 | 作用域链 | `Env` 里的作用域栈 |
| 第一遍 | 函数签名 | 函数签名 | `Enter`，三遍 |
| 找变量 | 从里层到外层 | 从里层到外层 | 再加上字段、父类、接口 |
| 找函数 | 名字唯一 | 名字唯一 | 重载：名字 + 实参类型 |
| 结果 | 把 slot 写回语法树 | 新的绑定树 | 新的类型树 |

参考的 `minijava/javac/mjavac.c` 没有单独的语义分析阶段：`layout` 和 `check_implements` 对应 `Enter` 和 `Check`，`Attr` 的工作则混在 `gen_expr` 里，一边查类型一边发指令。代码更短，但想知道"语义分析做了什么"时，要在生成指令的代码里把它挑出来。

## 9. 读代码的顺序

1. `symbol/ClassSymbol.java`：符号表里存了什么
2. `semantic/Enter.java` 的 `run`：三遍登记
3. `semantic/Attr.java` 的 `variable`、`select`、`call`：名字的三种用法
4. `semantic/Resolve.java` 的 `findMethod`：重载
5. `semantic/Check.java` 的 `checkOverride`、`implementation`：重写

## 练习

1. 在 `Bird` 里加一个方法 `void speak(long times)`，猜 `new Bird().speak(2)` 调用哪个，再用 `--trace` 验证。
2. 把 `Animal.legs` 改成 `private`，看 `Bird` 里哪一处会报错，是哪个阶段报的。
3. 给 `mjavac` 加上 `var`：`var d = new Dog("rex");`。只需要改 `Attr.localVar`，想一想为什么 `Parser` 不用动。
