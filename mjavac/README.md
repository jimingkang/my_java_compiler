# mjavac：用 Java 写的 javac

把一个 Java 子集编译成标准的 `.class` 文件，用系统的 `java` 命令就能运行。重点是 **class 的语义分析**：类、字段、方法怎么登记，名字怎么找到它指的东西，继承和重写怎么检查。

思路和前面的课程是同一条线：token → 语法树 → 语义分析 → 生成代码。支持的语法和后端的做法参考了 [xv6-aarch64 的 rpi3-java 分支](https://github.com/jimingkang/xv6-aarch64/tree/rpi3-java/minijava)里用 C 写的 `minijava/javac/mjavac.c`。

**讲解在 [docs/class的语义分析.md](../docs/class的语义分析.md)，建议从那里开始。**

## 运行

需要 JDK 17 或更高版本，没有其他依赖。

```bash
./mjavac.sh -d out/demo examples/Animals.java
java -cp out/demo Animals
```

想看中间结果，加一个选项：

| 选项 | 看到什么 |
|---|---|
| `--tokens` | 词法分析切出来的单词 |
| `--ast` | 语法树：还没有类型，名字只是字符串 |
| `--symbols` | **符号表**：每个类有哪些字段和方法，调用某个方法时执行谁 |
| `--trace` | **每个名字是怎么找到的**，按源码逐行说明 |
| `--typed` | 类型树：语义分析的结果，省略的 `this`、`super()`、类型转换都补上了 |

## 结构

各阶段和真 javac 里的类同名，以后读 OpenJDK 的源码可以对上号。

| 阶段 | 文件 | 做什么 |
|---|---|---|
| 词法 | `parser/Lexer` | 字符 → token |
| 语法 | `parser/Parser`、`Tree` | token → 语法树 |
| 登记 | `semantic/Enter` | 把类名、继承关系、成员签名填进符号表，分三遍 |
| 类之间 | `semantic/Check` | 重写是否合法，抽象方法是否都实现了 |
| 方法体 | `semantic/Attr`、`Resolve`、`Env` | 每个名字指谁，每个表达式什么类型；语法树 → 类型树（`Typed`） |
| 流程 | `semantic/Flow` | 不可达语句、缺 return、变量未赋值、final、受检异常 |
| 生成 | `gen/Gen`、`Code` | 类型树 → 字节码 |
| 写文件 | `gen/ClassWriter`、`ConstantPool` | 写出 class 文件 |

符号表的各个部分在 `symbol/`：`ClassTable` → `ClassSymbol` → `FieldSymbol` / `MethodSymbol`，以及 `LocalSymbol`。

## 支持什么

- **类**：`class`、`abstract class`、`interface`、`final`，单继承，多接口，字段初值，`{ }` 和 `static { }` 初始化块
- **方法**：重载、重写（包括返回更具体的类型）、多个构造函数、`this(...)`、`super(...)`、`super.m()`、`@Override`
- **访问控制**：`public`、`protected`、`private`，以及 JDK 类里 `protected` 成员的规则
- **类型**：全部 8 种基本类型、数组（多维、初始化列表）、引用类型、强制转换、`instanceof`
- **语句**：`if`、`while`、`do`、`for`、数组的 for-each、`switch`（整数和 `char`）、`try / catch / finally`、`throw`、`synchronized`
- **JDK 的类**：任何 public 类都能用，可以 `import`。真 javac 读 JDK 的 class 文件，这里用反射读到同样的信息

**不支持**（遇到会明确报错）：泛型、lambda、内部类和匿名类、枚举、`package`、自动装箱、可变参数、`default` 方法、对字符串 `switch`、try-with-resources、`var`。

因为没有泛型和装箱，用集合时要写成老式的样子：`(String) list.get(0)`。

## 测试

```bash
./test.sh                  # 全部测试，约 15 秒
./test.sh 某个文件.java     # 拿自己的程序试：和真 javac 各编译一遍，比较运行输出
```

标准答案是真 javac，不是手写的预期结果：

- `tests/run/`：能编译的程序，两边编译后运行，输出逐字相同。
- `tests/errors/`：有错的程序，两边报错的行号完全相同。
- 随机改坏：把能编译的程序随机改一两处，两边必须同时接受或同时拒绝；都接受时运行输出也要相同，包括没被捕获的异常和它的行号。用 `SEED=数字 ./test.sh` 换一批。

## 和 mjavac.c 的区别

| | `mjavac.c` | 这里 |
|---|---|---|
| 类型检查 | 和生成字节码在同一遍里，`gen_expr` 一边发指令一边返回类型 | 单独的 `Attr`，结果是一棵类型树 |
| 报错 | 遇到第一个就退出 | 语义错误一次报全 |
| 重载 | 不支持 | 支持，按实参类型选最具体的 |
| 流程检查 | 只有"缺 return" | 可达性、未赋值、`final`、受检异常 |
| JDK 的类 | 写死一小张表 | 全部可用 |

生成的都是 49 版 class 文件，不需要 `StackMapTable`，所以也能在 minijava 的 `mjvm` 上运行。
