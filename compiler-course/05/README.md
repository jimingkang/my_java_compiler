# 第 5 章 输入系统代码实现

`Input` 类：输入缓冲系统（对应 Holub《CCompiler Design in C》中的 `ii_*` 函数）。

- `markStart / markEnd`：圈出当前词素，`text()` 取出原文
- `lookahead(n)`：向前看 n 个字符而不移动
- `pushback(n) / toMark()`：回退多读的字符
- `markPrev / prevText`：记住上一个词素
- `flush`：读指针进入"危险区"时，把未处理的数据搬到缓冲区开头并补充新数据，保证词素不会被切断

`g.c.two.three.four.five.Main` 用它写了一个最小的单词切分器（区分 `=` 和 `==` 靠 `lookahead(1)`）。传一个很小的 maxLex（例如 4）可以观察缓冲区反复 flush。

## 运行

```bash
cd compiler-course/05
javac -d out *.java
printf 'int count = 123;\nif (count == 10) x <= y;\n' | java -cp out g.c.two.three.four.five.Main
printf 'abc defgh 12345' | java -cp out g.c.two.three.four.five.Main 4
```
