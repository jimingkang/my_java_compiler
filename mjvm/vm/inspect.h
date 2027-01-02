// 观察 mjvm 内部的两个开关。只读不改 VM 状态，由 mjvm.c 在中间 #include。
//
//   -areas   常量池项第一次解析时打印一行；退出时打印方法区、堆、线程栈
//   -trace   逐条打印用户类的字节码：pc、指令、操作数栈、局部变量表
//
// 槽没有类型信息：落在堆地址范围内的值按指针打印（0x...），其余按整数打印。

static int show_areas, trace_code;
static uint64_t heap_lo = ~0UL, heap_hi;       // mjvm 从系统拿到的内存范围
static volatile long st_objs, st_objbytes;

static void
note_chunk(char *m, long n)
{
  if((uint64_t)m < heap_lo) heap_lo = (uint64_t)m;
  if((uint64_t)m + n > heap_hi) heap_hi = (uint64_t)m + n;
}

static void
note_object(Class *c, long bytes)
{
  if(!show_areas) return;
  __atomic_add_fetch(&c->nobj, 1, __ATOMIC_RELAXED);
  __atomic_add_fetch(&c->objbytes, bytes, __ATOMIC_RELAXED);
  __atomic_add_fetch(&st_objs, 1, __ATOMIC_RELAXED);
  __atomic_add_fetch(&st_objbytes, bytes, __ATOMIC_RELAXED);
}

// ---- 常量池

static const char *
cp_tagname(int tag)
{
  switch(tag){
  case 1: return "Utf8";
  case 3: return "Integer";
  case 5: return "Long";
  case 7: return "Class";
  case 8: return "String";
  case 9: return "Fieldref";
  case 10: return "Methodref";
  case 11: return "InterfaceMethodref";
  case 12: return "NameAndType";
  }
  return "?";
}

// 沿着下标把一项翻译成文字，例如 Methodref -> Class.name:desc
static void
show_cp(const char *who, Class *c, int i)
{
  CPEntry *e = &c->cp[i];
  const char *tn = cp_tagname(e->tag);
  if(e->tag == 9 || e->tag == 10 || e->tag == 11){
    CPEntry *nt = &c->cp[e->b];
    say("%s#%d %s %s.%s:%s", who, i, tn, cp_classname(c, e->a), cp_utf8(c, nt->a), cp_utf8(c, nt->b));
  } else if(e->tag == 7 || e->tag == 8)
    say("%s#%d %s %s", who, i, tn, cp_utf8(c, e->a));
  else if(e->tag == 3)
    say("%s#%d %s %d", who, i, tn, e->v.i);
  else if(e->tag == 5)
    say("%s#%d %s %l", who, i, tn, (long)e->v.j);
  if(e->resolved) say("  -> %p", e->resolved);
  say("\n");
}

static void
note_resolved(Thread *t, Class *c, int i)
{
  char b[200];
  if(!show_areas) return;
  int n = 0;
  const char *parts[] = {"[resolve] ", t && t->obj ? thread_name(t) : "vm", ": ", c->name, " "};
  for(int k = 0; k < 5; k++)
    for(const char *s = parts[k]; *s && n < 190; ) b[n++] = *s++;
  b[n] = 0;
  show_cp(b, c, i);
}

// ---- 退出时的总览

static void
show_slot(int64_t v)
{
  if((uint64_t)v >= heap_lo && (uint64_t)v < heap_hi) say("%p", (void *)v);
  else say("%l", (long)v);
}

static void
show_method_area(void)
{
  int nbuiltin = 0;
  say("\n== 方法区：每个类一个 struct Class ==\n");
  for(Class *c = classes; c; c = c->next){
    if(!c->ncp){ nbuiltin++; continue; }         // 内置类和数组类没有常量池
    say("class %s  Class@%p  super=%s  mirror=%p\n", c->name, c, c->supername, c->mirror);
    int res = 0, kinds = 0, utf = 0;
    for(int i = 1; i < c->ncp; i++){
      int tag = c->cp[i].tag;
      if(tag == 1) utf++;
      if(tag >= 7 && tag <= 11){ kinds++; if(c->cp[i].resolved) res++; }
    }
    say("  常量池 cp@%p  %d 项（Utf8 %d 项），符号引用和字符串 %d 项，已解析 %d 项\n",
        c->cp, c->ncp - 1, utf, kinds, res);
    for(int i = 1; i < c->ncp; i++){
      int tag = c->cp[i].tag;
      if((tag >= 7 && tag <= 11) || tag == 3 || tag == 5) show_cp("    ", c, i);
    }
    for(int i = 0; i < c->nfields; i++){
      Field *f = &c->fields[i];
      if(f->flags & ACC_STATIC){
        say("  静态字段 %s:%s  statics[%d] = ", f->name, f->desc, f->index);
        show_slot(c->statics[f->index].j);
        say("\n");
      } else
        say("  实例字段 %s:%s  对象里的第 %d 槽\n", f->name, f->desc, f->index);
    }
    for(int i = 0; i < c->nmethods; i++){
      Method *m = &c->methods[i];
      say("  方法 %s%s  code@%p %d 字节  stack=%d locals=%d", m->name, m->desc, m->code,
          (int)m->code_len, m->max_stack, m->max_locals);
      if(m->vindex >= 0) say("  vtable[%d]", m->vindex);
      say("\n");
    }
  }
  say("（另有 %d 个内置类和数组类，由 C 代码直接建立）\n", nbuiltin);
}

static void
show_heap(void)
{
  say("\n== 堆：new 出来的对象和数组 ==\n");
  for(Class *c = classes; c; c = c->next)
    if(c->nobj) say("  %l 个 %s，共 %l 字节\n", c->nobj, c->name, c->objbytes);
  say("  以上是累计分配：%l 个，%l 字节\n", st_objs, st_objbytes);
  say("  堆 %p，共 %l KB，现在占用 %l 字节（按 16 取整），做过 %l 次 GC，回收 %l 字节\n",
      jheap, jheap_size / 1024, jheap_used, gc_count, gc_freed);
  say("\n== 堆以外，vm_alloc 一共发出 %l KB（不归 GC 管）==\n", heap_used / 1024);
  say("  线程的 C 栈（栈帧在里面）  %l KB\n", st_stackbytes / 1024);
  say("  其余：类、常量池、名字、ObjectMonitor、GC 位图  %l KB\n",
      (heap_used - st_stackbytes) / 1024);
}

// ---- 逐条字节码

static const char *const opnames[256] = {
  [0x00] = "nop", "aconst_null", "iconst_m1", "iconst_0", "iconst_1", "iconst_2", "iconst_3",
  "iconst_4", "iconst_5", "lconst_0", "lconst_1",
  [0x10] = "bipush", "sipush", "ldc", "ldc_w", "ldc2_w", "iload", "lload",
  [0x19] = "aload", "iload_0", "iload_1", "iload_2", "iload_3",
  "lload_0", "lload_1", "lload_2", "lload_3",
  [0x2a] = "aload_0", "aload_1", "aload_2", "aload_3", "iaload", "laload",
  [0x32] = "aaload", "baload", "caload", "saload", "istore", "lstore",
  [0x3a] = "astore", "istore_0", "istore_1", "istore_2", "istore_3",
  "lstore_0", "lstore_1", "lstore_2", "lstore_3",
  [0x4b] = "astore_0", "astore_1", "astore_2", "astore_3", "iastore", "lastore",
  [0x53] = "aastore", "bastore", "castore", "sastore", "pop", "pop2", "dup", "dup_x1",
  "dup_x2", "dup2",
  [0x5f] = "swap", "iadd", "ladd",
  [0x64] = "isub", "lsub", [0x68] = "imul", "lmul", [0x6c] = "idiv", "ldiv",
  [0x70] = "irem", "lrem", [0x74] = "ineg", "lneg",
  [0x78] = "ishl", [0x7a] = "ishr", [0x7c] = "iushr",
  [0x7e] = "iand", "land", "ior", "lor", "ixor",
  [0x84] = "iinc", "i2l", [0x88] = "l2i", [0x91] = "i2b", "i2c", "i2s", "lcmp",
  [0x99] = "ifeq", "ifne", "iflt", "ifge", "ifgt", "ifle",
  "if_icmpeq", "if_icmpne", "if_icmplt", "if_icmpge", "if_icmpgt", "if_icmple",
  "if_acmpeq", "if_acmpne", "goto",
  [0xaa] = "tableswitch", "lookupswitch", "ireturn", "lreturn",
  [0xb0] = "areturn", "return", "getstatic", "putstatic", "getfield", "putfield",
  "invokevirtual", "invokespecial", "invokestatic", "invokeinterface",
  [0xbb] = "new", "newarray", "anewarray", "arraylength", "athrow", "checkcast",
  "instanceof", "monitorenter", "monitorexit", "wide",
  [0xc6] = "ifnull", "ifnonnull", "goto_w",
};

static int
fmt_slots(char *b, int n, Slot *s, int cnt)
{
  for(int i = 0; i < cnt && i < 6; i++){
    int64_t v = s[i].j;
    b[n++] = ' ';
    if((uint64_t)v >= heap_lo && (uint64_t)v < heap_hi){ b[n++] = '0'; b[n++] = 'x'; n += fmt_hex(b + n, v); }
    else n += fmt_long(b + n, v);
  }
  if(cnt > 6){ memcpy(b + n, " ...", 4); n += 4; }
  return n;
}

static void
trace_op(Thread *t, Method *m, int pc, Slot *stack, Slot *sp, Slot *locals)
{
  char s[180], l[180], ind[34], pad[20];
  const char *on = opnames[m->code[pc]] ? opnames[m->code[pc]] : "?";
  s[fmt_slots(s, 0, stack, sp - stack)] = 0;
  l[fmt_slots(l, 0, locals, m->max_locals)] = 0;
  int d = (t->depth - 1) * 2, w = 16 - slen(on);
  if(d > 32) d = 32;
  memset(ind, ' ', d); ind[d] = 0;
  if(w < 1) w = 1;
  memset(pad, ' ', w); pad[w] = 0;
  say("[%s] %s%s.%s %d: %s%sstack:%s | locals:%s\n", thread_name(t), ind, m->cls->name, m->name,
      pc, on, pad, s, l);
}
