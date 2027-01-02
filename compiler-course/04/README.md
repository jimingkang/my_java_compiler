# 第 4 章 输入系统及分词系统概述

词法分析器不直接读文件，而是通过两层：

```
FLexer  ->  Input（缓冲、向前看、回退，第 5 章）  ->  FileHandler（从哪里读）
```

本章实现 `FileHandler` 接口和三种输入源：`StdInHandler`（标准输入）、`DiskFileHandler`（文件）、`StringHandler`（内存字符串）。
`g.c.two.three.four.five.Main` 每次只读 8 个字节，演示单词会被切在两块之间——这正是第 5 章需要缓冲区的原因。

## 运行

```bash
cd compiler-course/04
javac -d out *.java
echo "int  count = 123;" | java -cp out g.c.two.three.four.five.Main
```
