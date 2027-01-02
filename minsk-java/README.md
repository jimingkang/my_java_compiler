# minsk-java

[Minsk](https://github.com/terrajobst/minsk)（作者 Immo Landwerth，MIT 许可，见 [LICENSE](LICENSE)）的 Java 移植版，对应原版 master 分支的提交 `c24ae31`。原版用 C# 写，生成 .NET 程序；这里用 Java 写，生成 JVM 的 jar。

它和本仓库其他章节的思路差别见 [docs/Minsk对比.md](../docs/Minsk对比.md)。

**想一步一步看它怎么长出来，先读 [lessons/](lessons/)**：按原版最早的提交分成 8 课，从 token、表达式树讲到 Binder，再加上 `!` `&&` `||` `==` `!=`。

## 运行

只需要 JDK 17 或更高版本，没有第三方依赖。

```bash
./build.sh                                  # 编译到 out/
./test.sh                                   # 编译并运行测试
./msc.sh samples/primes.ms -o primes.jar    # 编译 Minsk 程序
java -jar primes.jar                        # 运行，不需要 minsk-java
./msi.sh                                    # REPL，#help 查看命令，#showTree / #showProgram 打印树
```

REPL 会把输入过的内容存到 `~/.minsk-java/submissions`，下次启动时恢复，用 `#reset` 清空。

语言的样子：

```
var count = 0

function isPrime(n: int): bool
{
    for i = two to n - 1
    {
        if n / i * i == n
            return false
    }
    return true
}
```

## 结构

一段源码依次经过下面这些包：

| 顺序 | 包 / 类 | 做什么 | 原版位置 |
|---|---|---|---|
| 1 | `codeanalysis/text` | 源码文本、位置、行列 | `Text/` |
| two | `codeanalysis/syntax` | `FLexer`、`DParser`、语法树 | `Syntax/` |
| 3 | `codeanalysis/binding`、`symbols` | `Binder` 做名字查找和类型检查，产出绑定树；控制流图；常量折叠 | `Binding/`、`Symbols/` |
| 4 | `codeanalysis/lowering` | `Lowerer` 把 if / while / for 变成 goto | `Lowering/` |
| 5a | `codeanalysis/Evaluator` | 直接执行绑定树（REPL 用） | `Evaluator.cs` |
| 5b | `codeanalysis/emit` | 生成 JVM 字节码，打包成 jar | `Emit/` |
| | `msc`、`msi` | 命令行编译器、REPL | `src/msc`、`src/msi` |
| | `runtime` | 生成的 jar 里带的运行库：print、input、类型转换 | 无，.NET 自带 |

`codeanalysis/Compilation` 是总入口，从它开始读最容易看清全貌。

## 哪些是重写的，哪些没有转

**逐个类对应翻译的**：词法、语法、绑定、控制流图、降级、求值、诊断信息的文字和位置。

**重写的**：

| 部分 | 原版 | 这里 |
|---|---|---|
| 代码生成 | 用 Mono.Cecil 库生成 .NET IL | 自己写 class 文件（`ConstantPool`、`CodeBuilder`），思路相同，指令不同 |
| `getChildren()` | C# Source Generator 在编译时生成 | 每个节点类里手写 |
| REPL 输入 | 逐键读取，边输入边着色，可以用方向键改前面的行 | 按行读入，输完一行再着色，因为 Java 标准库不能逐键读终端 |
| 测试 | xUnit | 一个很小的 `TestRunner`，另外加了原版没有的代码生成测试 |

**没有转的**：MSBuild 项目集成（`samples/*.msproj`）、`msc` 的 `/r` `/m` 选项（只对 .NET 程序集有意义）、VS Code 配置和 CI。

## 行为和原版不同的地方

下面这些是移植时把两边放在一起跑发现的，原版会崩溃或者结果不对：

| 程序 | 原版 | 这里 |
|---|---|---|
| 有警告但没有错误，如 `if false { print(1) }` 在全局语句里 | 程序不执行；编译时不显示警告，生成的程序没有入口 | 显示警告，正常执行 |
| REPL 里出现过上面这种警告 | 之后的输入都不再执行 | 不受影响 |
| 函数里使用全局变量 | 编译时崩溃（解释执行正常） | 全局变量变成静态字段 |
| 到不了的循环 `if false { for i = 0 to 3 … }` | 编译时崩溃 | 正常 |
| 到不了的赋值 `if false { a = two }` | 崩溃 | 报警告 |
| `1 / 0` | 编译器在常量折叠时崩溃 | 不折叠，运行时报错 |
| 一条错误跨越多行 | 打印时崩溃 | 正常打印 |

另外，运行时错误不会让这里的 REPL 退出；数字只认 `0`–`9`；`int` 最小值除以 `-1` 按 Java 的规则溢出，不报错。

故意保留的原版行为：`&&` 和 `||` 不短路；`any == any` 的结果类型是 `any`；布尔值打印成 `True` / `False`。
