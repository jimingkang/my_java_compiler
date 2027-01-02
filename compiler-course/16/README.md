# 第 16 章 使用 NFA 状态机识别输入字符串

`NfaInterpreter.matchWhole`：维护一个 NFA 状态集合，`current = ε-closure(move(current, c))`，最后集合里有接受状态就匹配成功。`g.c.two.three.four.five.Main` 打印每一步的集合。

## 运行

```bash
cd compiler-course/16
javac -d out *.java
java -cp out g.c.two.three.four.five.Main
java -cp out g.c.two.three.four.five.Main '(a|b)*abb' aabb abab
```
