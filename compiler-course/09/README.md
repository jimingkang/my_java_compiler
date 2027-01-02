# 第 9 章 Thompson 构造：正则表达式输入预处理

规则文件 `rules.lex` 和 lex 一样分两段，用 `%%` 隔开：第一段是宏定义（`D [0-9]`），第二段是规则（`{D}+ INT`）。
本章的 `MacroHandler` 解析第一段，建立 名字 -> 正则 的表。

## 运行

```bash
cd compiler-course/09
javac -d out *.java
java -cp out g.c.two.three.four.five.Main rules.lex
```
