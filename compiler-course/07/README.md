# 第 7 章 有限状态机驱动的整型、浮点型数值识别器

`NumberFSM`：表驱动的有限状态机，识别 `42`、`3.14`、`.5`、`5.`、`1e10`、`1.2E-3`。
`g.c.two.three.four.five.Main` 是驱动程序：每进入接受状态就 `markEnd()`，走不下去时 `toMark()` 回退到最后一次接受的位置（最长匹配 + 回退）。
例如 `1e+x` 会识别出 INT `1`，剩下的 `e+x` 留给后面。

## 运行

```bash
cd compiler-course/07
javac -d out *.java
echo "12 3.14 .5 1e10 1.2e-3 5. 1e+x" | java -cp out g.c.two.three.four.five.Main
```
