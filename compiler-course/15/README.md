# 第 15 章 代码实现 Thompson 构造：实现正则表达式 OR 连接后的 NFA

`NfaMachineConstructor` 完整版：加入 `expr`（`|`）和括号；`buildMachine` 把规则文件里所有规则用 ε 边并联成一台大 NFA，每条规则的出口标记为接受状态。

## 运行

```bash
cd compiler-course/15
javac -d out *.java
java -cp out g.c.two.three.four.five.Main -e 'a(b|c)*'
java -cp out g.c.two.three.four.five.Main rules.lex
```
