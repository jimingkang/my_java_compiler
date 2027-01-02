# 第 14 章 代码实现 Thompson 构造：在简单 NFA 的基础上构造更复杂的 NFA

`NfaMachineConstructor` 第二版：加入 `cat_expr`（连接，把前一个片段的出口和后一个片段的入口合并）和 `factor`（闭包 `*` `+` `?`）。

## 运行

```bash
cd compiler-course/14
javac -d out *.java
java -cp out g.c.two.three.four.five.Main
java -cp out g.c.two.three.four.five.Main '[a-z]+[0-9]?'
```
