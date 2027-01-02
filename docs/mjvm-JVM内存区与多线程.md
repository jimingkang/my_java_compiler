# mjvm：JVM 的内存区、class 加载、main 的执行，以及线程怎样落到 xv6

代码在 [`mjvm/`](../mjvm/)。它是一个约 3000 行的 C 程序，能运行真 `javac --release 8` 编译出来的 `.class`，原本写给 xv6-aarch64。

文中的输出都是实际运行得到的：第 1 到 5 节用 `Areas.java`，第 6 节用 `Handoff.java`。标着“xv6”的是在 QEMU（raspi3b，4 核）里的 xv6 上跑的。想自己看：

```bash
cd mjvm && make
make run C=Areas F="-areas -trace"     # 内存区 + 每条字节码
make run C=Handoff F=-v                # 线程和锁
```

目录：[1 总图](#1-总图) · [2 方法区](#2-方法区) · [3 常量池](#3-常量池) · [4 堆](#4-堆) · [5 从 class 文件到 main](#5-从-class-文件到-main) · [6 多线程：从 synchronized 到 xv6](#6-多线程从-synchronized-到-xv6) · [7 和 HotSpot 对照](#7-和-hotspot-对照) · [8 已知问题和练习](#8-已知问题和练习)

---

## 1. 总图

JVM 规范把运行时内存分成几块。按“谁能看到”来记最清楚：

| 内存区 | 归谁 | 放什么 | 在 mjvm 里 |
|---|---|---|---|
| 方法区 | 所有线程共享 | 类的结构、字节码、静态字段 | `struct Class`、`Method`、`Field` |
| 运行时常量池 | 共享，每个类一份，属于方法区 | 字面量和符号引用 | `Class.cp`，一个 `CPEntry` 数组 |
| 堆 | 所有线程共享 | `new` 出来的对象和数组 | `struct Object`、`struct Array` |
| Java 栈 | 每个线程一个 | 栈帧：局部变量表 + 操作数栈 | `invoke()` 里的两个 C 局部数组 |
| pc | 每个线程一个 | 当前执行到哪条字节码 | `invoke()` 里的局部变量 `pc` |

**规范只规定这些区的作用，不规定它们在内存里怎么摆。** mjvm 分成两块：对象和数组在一整块 Java 堆里，由 GC 管；类、常量池、线程栈都从 `vm_alloc()` 里依次切出来，只增不减。所以“方法区”和“栈”是按**内容**区分的，不是按地址区分的。

这是 xv6 上运行 `Areas` 时的真实地址：

```
0x000000  mjvm 程序自己的代码
0x01a000  ┌ Java 堆，8 MB（-Xmx）                 堆
          │ 0x01a0a0  Box 对象
          │ 0x01a0c0  int[4]
          │ 0x01a0f0  String "value"
0x81a000  ├ GC 的标记栈，2 MB                     GC 自己用
0xa1a010  ├ vm_alloc 要的第一块 1 MB
          │ 0xa1a010  GC 的两张位图               GC 自己用
          │ 0xa3a030  Class java/lang/Object      方法区
          │ 0xa400d0  Class Areas                 方法区
          │ 0xa40190  Areas 的常量池              方法区
          │ 之后 512 KB 是 main 线程的栈          栈
          │ 0xac0a00  Class Box                   方法区（执行到 new Box 才加载）
0xb1a010  ├ Areas.class、Box.class 的文件内容     字节码就留在这里，不拷贝
          └
```

这一整段都属于 xv6 进程的 brk 堆，用 `sbrk` 扩大。注意“进程的堆”和“Java 的堆”是两回事：Java 的方法区、堆和线程栈，在操作系统眼里全都是同一个进程的普通数据。

---

## 2. 方法区

一个类加载之后就是一个 `struct Class`（[`mjvm.c`](../mjvm/vm/mjvm.c)，略去次要字段）：

```c
typedef struct Class {
  char *name;  struct Class *super;
  int ncp;       CPEntry *cp;       // 常量池
  int nfields;   Field  *fields;    // 字段：名字、类型、第几个槽
  int nmethods;  Method *methods;   // 方法：名字、描述符、字节码
  int ninst;                        // 一个对象要几个槽（含父类的）
  Slot *statics;                    // 静态字段的值
  Method **vtable;  int vtlen;      // 虚方法表
  Object *mirror;                   // 对应的 java.lang.Class 对象
  volatile int state;               // 已加载 / 已链接 / 正在初始化 / 已初始化
} Class;
```

`-areas` 在退出时把它打印出来：

```
class Box  Class@0xac0a00  super=java/lang/Object  mirror=0xac0f20
  常量池 cp@0xac0ac0  21 项（Utf8 13 项），符号引用和字符串 5 项，已解析 5 项
  静态字段 made:I  statics[0] = 1
  实例字段 value:I  对象里的第 0 槽
  方法 <init>(I)V  code@0xb1a31b 18 字节  stack=2 locals=2
  方法 add(I)V  code@0xb1a35f 11 字节  stack=3 locals=2  vtable[8]
```

三点值得看：

1. **静态字段有值，实例字段只有编号。** `made` 整个类只有一份，值就存在这里。`value` 每个对象各有一份，方法区只记“它是第 0 槽”，值在堆里。
2. **方法只有一份。** 创建一万个 `Box`，`add` 的字节码仍然只有这 11 字节。对象里不存方法，只存一个指向类的指针。
3. **`add` 在 `vtable[8]`。** 0 到 7 号是从 `Object` 继承的 8 个方法（`hashCode`、`equals`、`toString`、`wait` 等）。子类重写方法时会覆盖同一个格子，所以 `invokevirtual` 只要取 `对象->cls->vtable[8]`，就能找到实际类型的版本。这就是多态。`<init>` 不参与多态，所以没有格子。

---

## 3. 常量池

### 它解决什么问题

字节码指令很短，`putfield` 只有 3 个字节，放不下“`Box` 类的、`int` 类型的、名叫 `value` 的字段”。编译器也不可能知道这个字段运行时在什么地址。所以编译器把名字写进常量池，指令里只放一个下标。

常量池的项一层一层互相指，最底下都是 `Utf8` 文字：

```
#15 Fieldref     #7.#16
#7  Class        #8          → "Box"
#16 NameAndType  #17:#18     → "value" : "I"
```

### 运行时常量池多了什么

class 文件里的是“死”的文字。读进内存后，每项多了一个指针：

```c
typedef struct CPEntry {
  uint8_t tag;  uint16_t a, b;             // 来自 class 文件
  union { int32_t i; int64_t j; char *s; } v;
  void *resolved;                          // 运行时才填：真正的地址
} CPEntry;
```

第一次执行到某条指令时，mjvm 顺着名字找到真正的字段或方法，把地址记进 `resolved`，这叫**解析**。以后直接用。`resolve_field()` 就是这样：

```c
Field *f = e->resolved;
if(f) return f;                            // 以后每次都走这里
Class *k = resolve_class(t, c, e->a);      // Box 没加载就先加载
f = find_field(k, name, desc);             // 按名字和类型查
e->resolved = f;                           // 记住（真代码用 store-release，别的线程也会读）
```

解析时 `-areas` 打印：

```
[resolve] main: Box #8 Class Box  -> 0xac0a00
[resolve] main: Box #7 Fieldref Box.value:I  -> 0xac0d18
[resolve] main: Areas #25 String value  -> 0x1a0f0
```

两个现象：

- **用到才解析。** `Areas` 有 13 项符号引用和字符串，只解析了 10 项。没解析的是 `#1`、`#2`（`Areas` 的构造方法要用，但没人 `new Areas()`）和 `#34`。
- **常量池是每个类私有的。** `Box.value` 在 `Box` 里是 `#7`，在 `Areas` 里是 `#15`，各自解析一次，得到同一个地址 `0xac0d18`。

### 和“字符串常量池”不是一回事

中文里这两个名字很像，但它们是两样东西：

| | 运行时常量池 | 字符串常量池 |
|---|---|---|
| 有几个 | 每个类一个 | 整个 JVM 一个 |
| mjvm 里 | `Class.cp` | `jstrtab` 哈希表 |
| 放什么 | 各种符号引用和字面量 | 字符串内容 → String 对象 |

`ldc "value"` 先看自己类的 `#25` 解析过没有；没有就拿文字去 `jstrtab` 里找，找不到才新建 String 对象。因此不同类里写的 `"value"` 是同一个对象，`==` 为真。String 对象本身仍在堆里。

---

## 4. 堆

对象就是 16 字节的头，后面跟着字段：

```c
typedef struct Object {
  struct Class *cls;              // 指回方法区：我是什么类
  volatile int64_t lock;          // 锁字：synchronized 用，见第 6 节
} Object;                         // 后面紧跟 ninst 个 8 字节的槽
```

`new Box(40)` 之后：

```
栈帧 locals[1]          堆 0x1a0a0                     方法区 0xac0a00
┌──────────┐           ┌──────────────────┐           ┌──────────────┐
│ 0x1a0a0  │ ────────▶ │ cls   = 0xac0a00 │ ────────▶ │ Class Box    │
└──────────┘           │ lock  = 0        │           │ statics, 方法│
 引用在栈上             │ 槽 0  = 40        │           │ vtable, 常量池│
                       └──────────────────┘           └──────────────┘
                        对象在堆里，24 字节              类型信息只有一份
```

`Box a = new Box(40)` 这一行就用到了三个区：引用 `a` 在**栈**上，对象在**堆**里，对象的类在**方法区**。

**分配**是从空闲链表里找一个够大的洞，切下前面一段（`gc_alloc()`）：

```c
spin_lock(&jheap_lock);           // 所有线程共用一个堆，要加锁
o = take_hole(size);              // 第一个够大的洞
spin_unlock(&jheap_lock);
if(!o) collect(t, ...);           // 没有就先做一次 GC，再试
memset(o, 0, size);               // 所以字段默认是 0 / null / false
o->cls = c;
```

**垃圾回收**是标记-清除。进程内存的全貌、分配和 GC 的原理与实现，见[《Java 进程的内存、对象分配和垃圾回收》](Java进程内存与垃圾回收.md)。

`-areas` 的统计还能看出另一件事：这个小程序的对象一共只有 304 字节，一个线程的栈却有 512 KB。

---

## 5. 从 class 文件到 main

已有的大图 [`mjvm-load-and-run.svg`](../mjvm/doc/mjvm-load-and-run.svg) 逐字节画了另一个例子 `Calc`，可以配合着看。

### 5.1 启动

```
main()                                         C 程序入口
 ├ gc_init()              要来 Java 堆和 GC 的位图
 ├ define_builtins()      用 C 建好 Object、String、Thread、System 等内置类
 ├ 建一个名叫 "main" 的 java.lang.Thread 对象
 ├ load_class("Areas")    读文件、解析、链接
 ├ find_method(main, "([Ljava/lang/String;)V")   按名字和描述符找 main
 ├ 把命令行参数做成 String[]
 ├ plat_thread_start(thread_main)   另开一个线程跑 main
 └ plat_thread_join()     等所有 Java 线程结束，再退出
```

Java 的 `main` 不在进程的初始线程上跑，因为 xv6 给进程的栈只有 16 KB，而 mjvm 给每个 Java 线程 512 KB。

### 5.2 加载、链接、初始化

这三步常被混在一起，它们发生在不同的时刻：

| 步骤 | 函数 | 做什么 | 什么时候 |
|---|---|---|---|
| 加载 | `load_class` → `parse_class` | 读 `Box.class`，检查 `CAFEBABE`，依次读常量池、字段、方法 | 第一次需要这个类时 |
| 链接 | `link_class` | 加载父类；给字段编号；给静态字段分配空间（全是 0）；建 vtable；建 mirror 对象 | 紧跟加载 |
| 解析 | `resolve_*` | 符号引用 → 地址（第 3 节） | 每条指令第一次执行时 |
| 初始化 | `init_class` | 先初始化父类，再执行 `<clinit>`（静态字段的赋值和 `static {}`） | 第一次 `new`、访问静态字段、调用静态方法 |

所以 `static int x = 5;` 在链接后是 0，初始化后才是 5。

两个并发细节：

- **初始化只能执行一次。** 两个线程同时第一次用到 `Box`，`init_class` 用 mirror 对象的锁来保证：后到的线程等先到的做完。
- mjvm 省略了**校验**这一步，直接相信 class 文件。HotSpot 会先检查字节码是否合法。

### 5.3 执行

解释器 `invoke()` 是一个循环加一个大 `switch`：

```c
static int invoke(Thread *t, Method *m, Slot *args, Slot *ret) {
  Slot locals[m->max_locals + 1];     // 局部变量表 ┐ 这就是 Java 栈帧，
  Slot stack[m->max_stack + 2];       // 操作数栈   ┘ 大小由 javac 算好
  int pc = 0;
  for(;;){
    uint8_t op = code[pc++];
    switch(op){ case 0x60: /* iadd */ ...  case 0xb6: /* invokevirtual */ ... }
  }
}
```

Java 方法调用 Java 方法，就是 C 函数 `invoke` 递归调用自己。所以 **Java 栈帧就在线程的 C 栈里**，方法返回时自然消失。

用 `-trace` 看 `a.add(2)`，缩进一层就是多一个栈帧（地址缩短为 `Box@`）：

```
Areas.main 10: aload_1         stack:              | locals: args Box@ 0
Areas.main 11: iconst_2        stack: Box@         | locals: args Box@ 0
Areas.main 12: invokevirtual   stack: Box@ 2       | locals: args Box@ 0
  Box.add 0: aload_0           stack:              | locals: Box@ 2        ← 新栈帧
  Box.add 1: aload_0           stack: Box@         | locals: Box@ 2
  Box.add 2: getfield          stack: Box@ Box@    | locals: Box@ 2
  Box.add 5: iload_1           stack: Box@ 40      | locals: Box@ 2
  Box.add 6: iadd              stack: Box@ 40 2    | locals: Box@ 2
  Box.add 7: putfield          stack: Box@ 42      | locals: Box@ 2
  Box.add 10: return           stack:              | locals: Box@ 2
Areas.main 15: iconst_4        stack:              | locals: args Box@ 0   ← 栈帧消失
```

调用者操作数栈上的 `Box@ 2`，变成了被调用者的 `locals[0]`（即 `this`）和 `locals[1]`（即 `n`）。参数就是这样传的。

---

## 6. 多线程：从 synchronized 到 xv6

### 6.1 先分清三层

```
Java     Thread.start()      synchronized 抢不到锁        wait() / notify()       Thread.sleep()
            │                        │                        │                       │
mjvm     n_thread_start        park() / unpark()          park() / unpark()       n_thread_sleep
            │                        │                        │                       │
系统调用  clone(共享内存)     sync_wait / sync_signal    sync_wait / sync_signal   sleep
            │                        │                        │                       │
内核     do_clone → 新 proc    sleep(chan) / wakeup(chan) ── 改 p->state，调度器换人 ──
```

**JVM 不做线程调度。** mjvm 的一个 Java 线程就是 xv6 的一个 `struct proc`，谁在哪个核上跑、什么时候切换，全由内核决定。JVM 负责的是锁：谁拥有锁、谁在排队，它自己记在用户态；只有确定要睡或要叫醒别人时，才进内核。

### 6.2 `start()`：一个共享内存的 proc

mjvm 从 `vm_alloc` 拿 512 KB 当栈，建一个初值为 0 的信号量，然后调用 `thread_clone(thread_main, 线程, 栈顶)`。内核的 [`do_clone`](https://github.com/jimingkang/xv6-aarch64/blob/7d36e19/kernel/core/proc.c#L1160) 建一个新的 `struct proc`：

| 新线程自己的 | 和其他线程共用的 |
|---|---|
| `struct proc`、tid、`state` | `p->vm`：页表、brk 堆 |
| 内核栈、trapframe | 打开的文件 |
| 用户栈（`trapframe->sp`） | 当前目录 |

**JVM 的“共享”和“私有”就来自这里。** 页表是同一张，所以一个线程 `new` 的对象，别的线程用同一个地址就能读到，方法区和堆于是天然共享。寄存器和栈各有一份，所以 `pc`、操作数栈、局部变量表天然私有。

严格说，栈的私有只是“各用各的”：512 KB 的栈也在共享内存里，硬件不阻止别的线程去读（GC 正是靠这一点扫描别人的栈），只是 Java 语言不给你拿到局部变量地址的办法。

`fork` 走的是同一个 `do_clone`，区别是复制一份页表而不是共用，所以子进程看不到父进程之后的修改。

### 6.3 抢不到锁时：一路睡到内核

每个对象头里的锁字有三种状态：

```
0                                没有人持有
线程号<<32 | 重入次数<<2 | 01     thin：有人持有，没人排队。加锁只要一次 CAS，不进内核
ObjectMonitor 地址 | 10          inflated：有人在排队或 wait，队列在 ObjectMonitor 里
```

没有竞争时，`synchronized` 只是一次 CAS，内核完全不知道有这把锁。CAS 的汇编见 [`thin-lock-cas.md`](../mjvm/doc/thin-lock-cas.md)（那是从 xv6 仓库带来的原文，里面的行号对应原版 `mjvm.c`）。

有竞争时看 `Handoff`：`holder` 拿着锁睡 200 ms，`blocked` 来抢。我在内核里临时加了几条打印（补丁：[`trace-threads.patch`](../mjvm/xv6/trace-threads.patch)），在 xv6 上得到下面的输出。`[mjvm]` 来自用户态，`[k]` 来自内核；两边同时往串口写会互相穿插，我把穿插的字符理顺了，并只留下和这把锁有关的行：

```
[k] cpu0 tid 18 clone -> tid 19 (tgid 17)                      main 启动 holder
holder: got the lock, sleeping 200 ms                          一次 CAS，没进内核
[k] cpu3 tid 18 clone -> tid 20 (tgid 17)                      main 启动 blocked
blocked: trying
[mjvm] blocked: inflate Object@9e790 (contention), thin owner=holder
[mjvm] blocked: blocked on Object@9e790 (owner holder), park
[k] cpu0 tid 20 sync_wait(sem 2): value=0 -> SLEEPING          睡着，cpu0 让出来了
holder: releasing
[k] cpu1 tid 19 sync_signal(sem 2): value->1, wakeup           holder 解锁时叫醒它
[k] cpu0 tid 20 sync_wait(sem 2): woken, RUNNING again, value->0
blocked: got the lock
```

逐步对应到代码：

1. **自旋。** `blocked` 先重试 64 次，超过 8 次后每次让出 CPU（`sched_yield`）。多数锁很快就放开，睡一觉反而更贵。
2. **膨胀。** 还是拿不到，就分配一个 `ObjectMonitor`，把持有者抄进去，用 CAS 换掉锁字。
3. **排队并 park。** 把自己挂到 entry 队列，调用 `sync_wait(自己的信号量)`。
4. **进内核。** `svc` 指令 → `el0sync` 保存寄存器 → `usertrap` → `syscall` → [`ksync_wait`](https://github.com/jimingkang/xv6-aarch64/blob/7d36e19/kernel/core/sync.c#L105)。信号量是 0，于是 `sleep()`：

   ```c
   acquire(&p->lock);  release(lk);          // 先拿进程锁，再放信号量的锁
   p->chan = chan;  p->state = SLEEPING;     // 记下在等什么
   sched();                                  // swtch 到本核的调度器
   ```
5. **调度器换人。** [`scheduler()`](https://github.com/jimingkang/xv6-aarch64/blob/7d36e19/kernel/core/proc.c#L1744) 只挑 `RUNNABLE` 的，所以睡着的线程不占 CPU。
6. **解锁。** `holder` 看到锁字已经膨胀，就把 `owner` 直接改成队首的 `blocked`，再 `sync_signal`。内核把值加 1，`wakeup()` 把等在这个信号量上的线程改成 `RUNNABLE`。
7. **恢复。** 某个空闲的核挑中它，`swtch` 回到当初 `sched()` 的位置，一路返回用户态。醒来时不一定还在原来的核上：xv6 的所有核都从同一张进程表里挑人，我另一次运行时它就睡在 cpu1、醒在 cpu0。

**为什么不会丢失唤醒？** 两层各有保证：

- 如果 `signal` 比 `wait` 先到，信号量的值已经是 1，`wait` 根本不会睡。所以 park 用的是**信号量**，它能记住“叫过了”。
- 在内核里，“检查值是不是 0”和“标记为 SLEEPING”之间，`sleep()` 始终握着信号量的锁或自己的 `p->lock`，而唤醒一方两把都要拿，插不进来。

### 6.4 `wait` / `notify` / `join`

它们用的是同一对 `park` / `unpark`，差别只在用户态的队列：

- `wait()`：把自己放进 **wait 队列**，**完全放开锁**，park。
- `notify()`：把一个线程从 wait 队列**挪到 entry 队列**，并不叫醒它。要等通知者放开锁，它才真正醒来。所以 `notify` 之后对方不会马上运行。
- `join()`：就是 `synchronized(t) { while(t.isAlive()) t.wait(); }`。线程结束时，JVM 替它执行一次 `notifyAll()`。

所以 `h.join()` 里 main 也睡在一个信号量上。队列图见 [`lockword-wait-notify.svg`](../mjvm/doc/lockword-wait-notify.svg)。

另有一个容易混的地方：mjvm 退出前，初始线程用 `tjoin` 系统调用回收所有线程。这和 Java 的 `join()` 是两回事，前者等的是内核线程变成 `ZOMBIE`，后者等的是 `alive` 变成 0。

### 6.5 时间片：为什么 `n = n + 1` 会丢

`Counter` 让 4 个线程各加 20000 次，xv6 上的结果：

```
racy             = 69776   <-- lost 10224 updates
volatile         = 69811   <-- lost 10189 (volatile is not atomic)
synchronized m() = 80000
synchronized {}  = 80000
```

`n = n + 1` 不是一步，而是三步：`getfield` 读出旧值，`iadd` 加 1，`putfield` 写回。两个线程都读到 5，都写回 6，就丢了一次。两种情况会造成这种交错：

- **真正同时运行。** 4 个核各跑一个线程，这是主要原因。
- **被抢占。** 每个核的时钟每 10 ms 中断一次。普通线程的时间片是 10 次，也就是 100 ms，用完就在 `userirq()` 里 `yield()`。上面的 `Counter` 运行时，内核打印过 `tid 23 timer: slice used up -> yield`。中断可能落在任意两条机器指令之间，Java 代码察觉不到。

`volatile` 只保证读到最新值（ARM 上用 `LDAR`/`STLR`），不能把“读、加、写”合成一步，所以照样丢。`synchronized` 让别的线程进不来，才是对的。

注意，**持有锁的线程也会被抢占**。它被换下去时锁仍是它的，别人来抢只能自旋或睡眠，等它再次被调度、执行到解锁为止。

### 6.6 内存也是用到才给

`sbrk(1 MB)` 在内核里只是改 `vm->brk` 这个数字，一页物理内存都没有分配。第一次写某一页时：

```
写内存 → 页表里没有 → 缺页异常 → usertrap → user_page_fault
      → handle_user_mm_fault → kalloc 一页、清零、填页表 → 回去重新执行那条指令
```

两个线程同时碰到同一页时，内核在填页表前会再检查一次，后到的把自己那页还回去。

---

## 7. 和 HotSpot 对照

| | mjvm | HotSpot |
|---|---|---|
| 方法区 | `vm_alloc` 里的 `struct Class` | Metaspace（JDK 8 起，使用本地内存）里的 `InstanceKlass` |
| 静态字段 | `Class.statics` | `java.lang.Class` 镜像对象里，在 Java 堆中 |
| 运行时常量池 | `CPEntry.resolved` | `ConstantPool`，解析结果另存一份缓存 |
| 字符串常量池 | `jstrtab` | `StringTable`，String 对象在堆里 |
| 对象头 | 类指针 + 锁字，共 16 字节 | mark word + 类指针；mark word 还要放 hash 和 GC 年龄 |
| 堆分配 | 全局一把锁，空闲链表 | 每个线程有私有的小块（TLAB），多数分配不用锁 |
| 垃圾回收 | 停下所有线程的标记-清除 | G1、ZGC 等 |
| 执行 | C 的 `switch` | 模板解释器 + JIT 编译成机器码 |
| 栈帧 | `invoke` 的 C 局部数组 | 解释器自己管理的栈帧，同样在线程的本地栈上 |
| 平台线程 | xv6 `clone` | Linux 上 `pthread_create`，底层也是 `clone` |
| 阻塞 | 每线程一个内核信号量 | 每线程一个 `ParkEvent` / `Parker`，Linux 上最终是 futex |

思路是一样的：一个平台线程对应一个内核线程，没有竞争的锁不进内核，真要等才睡。JDK 21 的**虚拟线程**是例外，它由 JVM 自己调度，很多个虚拟线程共用少数内核线程。

---

## 8. 已知问题和练习

**已修：信号量用完就不还。** xv6 的同步对象表是全局的，一共 64 个，进程退出时内核不回收，原版 mjvm 也没有销毁它们。我在 xv6 上连续运行 `Counter`（每次用 9 个），第 8 次报 `out of kernel sync objects`，之后任何 Java 程序都起不来，直到重启。本目录的 `plat_xv6.c` 改成退出时逐个 `sync_destroy`，连跑 9 次正常。如果用 `System.exit` 退出时还有线程睡着，那几个仍然会漏，彻底的办法是让内核在进程退出时回收。

**xv6 上的睡眠很粗。** `usleep` 按 100 ms 的时钟滴答向上取整，所以 `Thread.sleep(50)` 在 xv6 上可能睡到 100 ms。同一个 `Handoff`，Linux 上用了 201 ms，xv6 上用了 345 ms（含打印的开销）。

**练习**

1. 在 `Box` 里加 `static int base = 100;`，用 `-trace` 看 `<clinit>` 是被 `main` 的哪条指令触发的。再把它加到 `Areas` 里，位置有什么不同？
2. 写两个类，各打印一次 `"same"`，用 `-areas` 确认两个常量池解析到同一个 String 地址。
3. 把 `Handoff` 里的 `Thread.sleep(200)` 改成 `Thread.sleep(0)`，用 `-v` 看锁还会不会膨胀，并解释原因。
4. GC 和分配的练习见[另一篇](Java进程内存与垃圾回收.md#5-练习)。
