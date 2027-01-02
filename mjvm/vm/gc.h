// Java 堆和垃圾回收：停下所有线程的标记-清除（stop-the-world mark-sweep）。
//
// 堆是启动时一次要来的一整块（-Xmx，默认 8 MB），按 16 字节一格。两张位图：
//   start_bits  这一格是不是某个对象的开头
//   mark_bits   这个对象在本次 GC 里是否可达
// 空闲的地方串成一条空闲链表，节点就写在空闲内存自己身上。
//
// 对象从不移动：mjvm 的 C 代码（native 方法、解释器）到处拿着 Object*，
// 而且 C 栈上分不清一个 8 字节的值是整数还是指针。所以扫描栈时“宁可错留，
// 不可错杀”：看起来指向某个对象就当它是引用（保守扫描）。堆里的对象有
// 类型信息，只扫描引用字段（精确扫描）。

#define GRAIN 16L

typedef struct Free { long size; struct Free *next; } Free;

static long jheap_size = 8L << 20;          // -Xmx
static char *jheap, *jheap_end;
static uint64_t *start_bits, *mark_bits;
static Object **mark_stack;                 // 已标记、字段还没看的对象
static long mark_top;
static volatile int jheap_lock;
static Free *free_list, **rover = &free_list;
static long jheap_used;                     // 已分配出去的字节（含还没回收的垃圾）
static int log_gc, gc_stress;
static long gc_count, gc_us, gc_freed;
static ObjectMonitor *free_monitors;
static volatile int mon_lock;

#define BIT_GET(b, i) ((b)[(i) >> 6] >> ((i) & 63) & 1)
#define BIT_SET(b, i) ((b)[(i) >> 6] |= 1UL << ((i) & 63))
#define BIT_CLR(b, i) ((b)[(i) >> 6] &= ~(1UL << ((i) & 63)))
#define GRAIN_OF(p) (((char *)(p) - jheap) / GRAIN)

static void
gc_init(void)
{
  long grains = jheap_size / GRAIN, words = grains / 64 + 1;
  jheap = plat_chunk(jheap_size + GRAIN);
  // 能进标记栈的对象都有引用字段，至少占 32 字节，而且只进一次，所以不会溢出
  mark_stack = (Object **)plat_chunk(jheap_size / 32 * sizeof(Object *));
  if(!jheap || !mark_stack) fatal("cannot reserve the Java heap", 0);
  jheap = (char *)(((uint64_t)jheap + GRAIN - 1) & ~(uint64_t)(GRAIN - 1));
  jheap_end = jheap + jheap_size;
  note_chunk(jheap, jheap_size);
  start_bits = vm_alloc(words * 8);
  mark_bits = vm_alloc(words * 8);
  free_list = (Free *)jheap;
  free_list->size = jheap_size;
  free_list->next = 0;
}

static long
object_size(Object *o)
{
  long n = o->cls->elemdesc ? (long)sizeof(Array) + (long)((Array *)o)->length * ((Array *)o)->esize
                            : (long)sizeof(Object) + o->cls->ninst * (long)sizeof(Slot);
  return (n + GRAIN - 1) & ~(GRAIN - 1);
}

// ---- 标记

// p 若落在某个活着的对象里（包括指向对象中间），返回这个对象
static Object *
find_object(void *p)
{
  if((char *)p < jheap || (char *)p >= jheap_end) return 0;
  long g = GRAIN_OF(p), w = g >> 6;
  uint64_t m = start_bits[w] & (~0UL >> (63 - (g & 63)));    // 本字里不超过 g 的位
  while(!m){ if(--w < 0) return 0; m = start_bits[w]; }
  Object *o = (Object *)(jheap + (w * 64 + 63 - __builtin_clzl(m)) * GRAIN);
  return (char *)p < (char *)o + object_size(o) ? o : 0;
}

static int
has_refs(Class *c)
{
  return c->elemdesc ? c->elemdesc[0] == 'L' || c->elemdesc[0] == '[' : c->hasrefs;
}

static void
mark(void *p)
{
  Object *o = find_object(p);
  if(!o) return;
  long g = GRAIN_OF(o);
  if(BIT_GET(mark_bits, g)) return;         // 已经标过：循环引用到这里就停
  BIT_SET(mark_bits, g);
  if(has_refs(o->cls)) mark_stack[mark_top++] = o;
}

static void
drain(void)
{
  while(mark_top){
    Object *o = mark_stack[--mark_top];
    if(o->cls->elemdesc){
      Object **e = (Object **)((Array *)o)->data;
      for(int i = 0; i < ((Array *)o)->length; i++) mark(e[i]);
    } else
      for(int i = 0; i < o->cls->ninst; i++)
        if(o->cls->isref[i]) mark(FIELDS(o)[i].p);
  }
}

static void
mark_roots(void)
{
  for(int i = 1; i <= nthreads; i++){       // 1. 每个线程：VM 里的引用、寄存器、整段 C 栈
    Thread *t = threads[i];
    mark(t->obj); mark(t->exc); mark(t->entry_arg); mark(t->mon_obj);
    if(t->gc_base){
      for(int k = 0; k < GC_NREGS; k++) mark(t->gc_regs[k]);
      for(void **p = (void **)((uint64_t)t->gc_sp & ~7UL); (char *)p < t->gc_base; p++) mark(*p);
    }
    drain();
  }
  for(Class *c = classes; c; c = c->next)   // 2. 静态字段
    for(int i = 0; i < c->nfields; i++){
      Field *f = &c->fields[i];
      if((f->flags & ACC_STATIC) && (f->desc[0] == 'L' || f->desc[0] == '['))
        mark(c->statics[f->index].p);
    }
  for(int i = 0; i < 512; i++)              // 3. 字符串常量池
    for(JStr *e = jstrtab[i]; e; e = e->next) mark(e->o);
  drain();
}

// ---- 清除

static ObjectMonitor *
new_monitor(void)
{
  spin_lock(&mon_lock);
  ObjectMonitor *m = free_monitors;
  if(m) free_monitors = (ObjectMonitor *)m->obj;
  spin_unlock(&mon_lock);
  if(!m) return vm_alloc(sizeof *m);
  memset(m, 0, sizeof *m);
  return m;
}

static void
free_monitor(ObjectMonitor *m)
{
  spin_lock(&mon_lock);
  m->obj = (Object *)free_monitors;         // 借 obj 字段串链表
  free_monitors = m;
  spin_unlock(&mon_lock);
}

// 按地址从头走一遍：留下标记过的，其余连同原来的空闲处合并成新的空闲链表
static long
sweep(void)
{
  long nfreed = 0, live = 0, words = jheap_size / GRAIN / 64 + 1;
  char *hole = jheap;                       // 上一个活对象的末尾
  Free **tail = &free_list;
  for(long w = 0; w <= words; w++){
    uint64_t m = w < words ? start_bits[w] : 0;
    while(m || w == words){
      Object *o = 0;
      char *at = jheap_end;
      if(w < words){
        long g = w * 64 + __builtin_ctzl(m);
        m &= m - 1;
        o = (Object *)(jheap + g * GRAIN);
        at = (char *)o;
        if(!BIT_GET(mark_bits, g)){         // 垃圾
          if(LW_TAG(o->lock) == LW_INFLATED) free_monitor((ObjectMonitor *)(o->lock & ~3L));
          BIT_CLR(start_bits, g);
          nfreed++;
          continue;
        }
      }
      if(at > hole){
        Free *f = (Free *)hole;
        if(gc_stress) memset(f, 0xdd, at - hole);     // 错杀了活对象时，立刻就会露馅
        f->size = at - hole;
        *tail = f;
        tail = &f->next;
      }
      if(!o) break;
      hole = at + object_size(o);
      live += object_size(o);
    }
  }
  *tail = 0;
  rover = &free_list;
  memset(mark_bits, 0, words * 8);
  jheap_used = live;
  return nfreed;
}

// ---- 一次完整的 GC。返回 0 表示别的线程刚做完一次

static __attribute__((noinline)) int
collect(Thread *me, const char *why)
{
  int expect = 0;
  if(!__atomic_compare_exchange_n(&gc_request, &expect, 1, 0, __ATOMIC_SEQ_CST, __ATOMIC_SEQ_CST)){
    safepoint(me);
    return 0;
  }
  long t0 = plat_now_us();
  save_context(me);
  // 等其他线程都停下。nthreads 每次重新读：还没停下的线程可能刚建了新线程
  for(int i = 1; i <= __atomic_load_n(&nthreads, __ATOMIC_SEQ_CST); i++){
    Thread *t;
    while((t = __atomic_load_n(&threads[i], __ATOMIC_ACQUIRE)) != me &&
          (!t || __atomic_load_n(&t->gc_state, __ATOMIC_SEQ_CST) != TS_SAFE)) plat_yield();
  }
  long before = jheap_used, t1 = plat_now_us();
  mark_roots();
  long n = sweep(), t2 = plat_now_us();
  gc_freed += before - jheap_used;
  gc_us += t2 - t0;
  if(log_gc)
    say("[gc] GC(%l) Pause Mark-Sweep (%s) %lK->%lK(%lK) %l us, stopping threads %l us, freed %l objects\n",
        gc_count, why, before / 1024, jheap_used / 1024, jheap_size / 1024, t2 - t0, t1 - t0, n);
  gc_count++;
  __atomic_store_n(&gc_request, 0, __ATOMIC_SEQ_CST);     // 放大家走
  return 1;
}

// ---- 分配：从空闲链表上次停下的地方往后找第一个够大的洞，切下前面一段

static void *
take_hole(long size)
{
  for(int pass = 0; pass < 2; pass++){
    for(Free **l = rover; *l; l = &(*l)->next){
      Free *f = *l;
      if(f->size < size) continue;
      long rest = f->size - size;
      Free *next = f->next;
      if(rest){
        Free *r = (Free *)((char *)f + size);
        r->size = rest;
        r->next = next;
        *l = r;
      } else *l = next;
      rover = l;
      return f;
    }
    rover = &free_list;                     // 到尾了，从头再找一遍
  }
  return 0;
}

static Object *
gc_alloc(Thread *t, Class *c, long size)
{
  size = (size + GRAIN - 1) & ~(GRAIN - 1);
  if(gc_stress && t) collect(t, "stress");
  for(int tries = 0; ; ){
    spin_lock(&jheap_lock);
    Object *o = size <= jheap_size ? take_hole(size) : 0;
    if(o){
      BIT_SET(start_bits, GRAIN_OF(o));
      jheap_used += size;
    }
    spin_unlock(&jheap_lock);
    if(o){                                  // 这里到返回之间没有安全点，GC 看不到半成品
      memset(o, 0, size);
      o->cls = c;
      return o;
    }
    if(!t || size > jheap_size || tries == 3) break;
    tries += collect(t, "Allocation Failure");
  }
  say("mjvm: java.lang.OutOfMemoryError: Java heap space (%l bytes requested, -Xmx%lK)\n", size, jheap_size / 1024);
  plat_exit(1);
}

static void
n_sys_gc(Thread *t, Slot *a, Slot *r)
{
  while(!collect(t, "System.gc()")) ;
}
