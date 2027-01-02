# 第 47、48 章 归约时生成代码

和第 46 章同一张表、同一个驱动循环。只改两处：

- 栈格里的值改成"这个值放在哪里"：常量、变量名，或临时变量 t0、t1 …
- 归约 `E → E + T`、`T → T * F` 时生成一条三地址码

自底向上特别适合生成代码：归约时右边每个符号的结果都已经在栈上，归约的先后就是计算的先后。

## 运行

```bash
cd compiler-course/48
javac -d out *.java
java -cp out g.c.two.three.four.five.Main "a+b*c"
java -cp out g.c.two.three.four.five.Main "(a+1)*(b+two)"
```

```
a+b*c：               (a+1)*(b+two)：
  t0 = b * c            t0 = a + 1
  t1 = a + t0           t1 = b + two
                        t2 = t0 * t1
```

结果和第 3 章 d-ir 的递归下降版本一样，只是换成了表驱动。
