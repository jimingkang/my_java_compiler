// 安全点：让所有 Java 线程停在已知的地方，GC 才能放心地看它们的栈。
//
// 每个线程有一个状态：
//   RUNNING  可能正在读写堆
//   SAFE     保证不碰堆（睡在信号量上、sleep、或者正停在安全点）；
//            进入前已经把寄存器和 sp 存进 Thread，GC 可以扫描它的栈
//
// 两边用 Dekker 式的握手，顺序相反，所以至少有一方看得见对方：
//   线程： state = RUNNING;  再看 gc_request
//   GC：   gc_request = 1;   再等每个 state == SAFE
//
// 持有 VM 内部自旋锁（heap_lock、load_lock、m->spin ...）时不能进入 SAFE。
// 这样 GC 等的线程总能往前走，不会死锁。

enum { TS_SAFE, TS_RUNNING };               // 0 = SAFE：新线程在真正开跑之前就是安全的

static volatile int gc_request;

// 把被调用者保存的寄存器和 sp 存下来。必须内联：记录的 sp 所在的栈帧
// 在整个 SAFE 期间都要活着。对象指针可能只存在于某个寄存器里。
static inline __attribute__((always_inline)) void
save_context(Thread *t)
{
#if defined(__aarch64__)
  asm volatile("stp x19, x20, [%1, #0]\n\tstp x21, x22, [%1, #16]\n\t"
               "stp x23, x24, [%1, #32]\n\tstp x25, x26, [%1, #48]\n\t"
               "stp x27, x28, [%1, #64]\n\tstr x29, [%1, #80]\n\tmov %0, sp"
               : "=&r"(t->gc_sp) : "r"(t->gc_regs) : "memory");
#elif defined(__x86_64__)
  asm volatile("movq %%rbx, 0(%1)\n\tmovq %%rbp, 8(%1)\n\tmovq %%r12, 16(%1)\n\t"
               "movq %%r13, 24(%1)\n\tmovq %%r14, 32(%1)\n\tmovq %%r15, 40(%1)\n\t"
               "movq %%rsp, %0"
               : "=&r"(t->gc_sp) : "r"(t->gc_regs) : "memory");
#else
#error "mjvm GC: only AArch64 and x86-64 are supported"
#endif
}

static inline __attribute__((always_inline)) void
safe_enter(Thread *t)
{
  save_context(t);
  __atomic_store_n(&t->gc_state, TS_SAFE, __ATOMIC_SEQ_CST);
}

static inline __attribute__((always_inline)) void
safe_leave(Thread *t)
{
  for(;;){
    __atomic_store_n(&t->gc_state, TS_RUNNING, __ATOMIC_SEQ_CST);
    if(!__atomic_load_n(&gc_request, __ATOMIC_SEQ_CST)) return;
    __atomic_store_n(&t->gc_state, TS_SAFE, __ATOMIC_SEQ_CST);      // GC 正在进行：退回去等
    while(__atomic_load_n(&gc_request, __ATOMIC_ACQUIRE)) plat_yield();
  }
}

static __attribute__((noinline)) void
safepoint(Thread *t)
{
  safe_enter(t);
  safe_leave(t);
}

// 解释器每条字节码前、抢锁自旋时都检查一次；平时只是一次普通的读
#define SAFEPOINT_POLL(t) \
  do { if(__builtin_expect(__atomic_load_n(&gc_request, __ATOMIC_RELAXED), 0)) safepoint(t); } while(0)
