# mjvm：一个小 JVM

用 C 写的 Java 虚拟机：读 `.class`，用解释器执行，支持线程、`synchronized`、`wait/notify`、异常和垃圾回收。

**原理讲解：**

- [内存区、class 加载、main 的执行、多线程到 xv6](../docs/mjvm-JVM内存区与多线程.md)
- [进程内存、对象分配、垃圾回收](../docs/Java进程内存与垃圾回收.md)

```bash
make                                   # 需要 C 编译器和 JDK
make test                              # 10 个示例，8 个和真 java 的输出逐字比较；再用 GC 压力模式跑一遍
make run C=Counter                     # 运行一个示例
make run C=Areas F="-areas -trace"     # 打印方法区、常量池、堆，以及每条字节码
make run C=Garbage F="-Xmx1m -verbose:gc"   # 用 1 MB 的堆，打印每次 GC
make run C=Handoff F=-v                # 打印类加载、线程启动、锁膨胀、阻塞
```

| 文件 | 内容 |
|---|---|
| `vm/mjvm.c` | 虚拟机本体 |
| `vm/gc.h` | Java 堆、分配、标记-清除 |
| `vm/safepoint.h` | 让所有线程停在安全点 |
| `vm/inspect.h` | `-areas` 和 `-trace` 两个观察开关 |
| `vm/plat.h` | 虚拟机需要操作系统提供的服务 |
| `vm/plat_host.c` / `vm/plat_xv6.c` | 在 Linux、macOS 上（pthread）/ 在 xv6 上（系统调用）的实现 |
| `examples/` | 示例程序，`Areas`、`Handoff`、`Garbage` 配合讲解使用 |
| `doc/` | 原仓库里的图和 CAS 讲解 |
| `xv6/trace-threads.patch` | 给 xv6 内核加打印，看线程睡眠和唤醒 |

## 来源和改动

取自 [xv6-aarch64](https://github.com/jimingkang/xv6-aarch64) 的 `rpi3-java` 分支 `minijava/`，提交 `7d36e19`，许可证见 `LICENSE`。改动有四处：

- 新增垃圾回收：`gc.h`、`safepoint.h`，以及 `mjvm.c` 里的分配、睡眠和线程启停。选项有 `-Xmx<n>m`（默认 8 MB）、`-verbose:gc` 和 `-gcstress`（每次分配前都回收，用来找错）。
- 新增 `-areas` 和 `-trace`（`inspect.h`，以及 `mjvm.c` 里的挂钩）。
- `plat_xv6.c`：退出时销毁信号量，否则多跑几次就会用完内核的 64 个。要内存时不再整块清零，内核给的页本来就是 0。
- 新增示例 `Areas.java`、`Handoff.java` 和 `Garbage.java`。

## 在 xv6 里运行

需要 AArch64 的 gcc 和 g++、`qemu-system-aarch64`、`debugfs`。在一份 xv6-aarch64 的 `rpi3-java` 分支里：

```bash
cp /路径/my_java_compiler/mjvm/vm/*.[ch]      minijava/jvm/
cp /路径/my_java_compiler/mjvm/examples/*.java minijava/examples/
git apply /路径/my_java_compiler/mjvm/xv6/trace-threads.patch    # 可选：看内核的睡眠和唤醒
make -C minijava qemu                          # 登录 root / xv6
```

```
$ mjvm -v -cp /root/classes Handoff
```
