package mjavac.gen;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

import mjavac.gen.Code.Label;
import mjavac.semantic.Typed;
import mjavac.semantic.Typed.Expr;
import mjavac.semantic.Typed.Stmt;
import mjavac.symbol.ClassSymbol;
import mjavac.symbol.FieldSymbol;
import mjavac.symbol.LocalSymbol;
import mjavac.symbol.MethodSymbol;
import mjavac.symbol.Type;
import mjavac.symbol.Type.Prim;

/**
 * 代码生成：类型树 → 一个方法的字节码。
 * 所有名字和类型在 Attr 里都已确定，这里只做翻译，不会再报"找不到"之类的错误。
 */
final class Gen {
    private final ClassSymbol clazz;
    private final ConstantPool pool;
    private final Code code = new Code();
    private int nextLocal = 0;

    /** 从里到外的"环境"：循环 / switch，以及 try、synchronized。break 和 return 要知道自己穿过了哪些。 */
    private static class Context { }
    private static final class JumpContext extends Context {
        final Typed.Target target;
        final Label breakLabel = new Label(), continueLabel = new Label();
        JumpContext(Typed.Target target) { this.target = target; }
    }
    private static final class TryContext extends Context {
        final Runnable finalizer;                                // 离开时必须执行的代码；只有 catch 时为 null
        final int start;
        final List<int[]> gaps = new ArrayList<>();              // 范围里不受保护的部分：内联进来的 finally
        int gapStart = -1;
        TryContext(Runnable finalizer, int start) { this.finalizer = finalizer; this.start = start; }
    }
    private List<Context> contexts = new ArrayList<>();

    Gen(ClassSymbol clazz, ConstantPool pool) {
        this.clazz = clazz;
        this.pool = pool;
    }

    Code code() { return code; }

    // ---------------------------------------------------------------- 方法

    void method(Typed.MethodBody m, List<Typed.Initializer> initializers) {
        if (!m.symbol().isStatic()) nextLocal = 1;               // 0 号是 this
        for (LocalSymbol p : m.params()) newLocal(p);
        code.maxLocals = nextLocal;
        for (Stmt s : m.body().stmts()) {
            stmt(s);
            // 字段初值插在 super(...) 之后；以 this(...) 开头的构造函数不插，否则会执行两遍
            if (s instanceof Typed.CtorCall c && c.isSuper()) initializers(initializers, false);
        }
        finish(m.symbol().returnType, m.body().end());
    }

    void staticInitializer(List<Typed.Initializer> initializers) {
        initializers(initializers, true);
        finish(Prim.VOID, -1);
    }

    private void initializers(List<Typed.Initializer> list, boolean isStatic) {
        for (Typed.Initializer i : list) if (i.isStatic() == isStatic) stmt(i.stmt());
    }

    private void finish(Type returnType, int end) {
        if (!code.isAlive()) return;
        if (returnType != Prim.VOID) throw new IllegalStateException("method can complete normally");
        if (end >= 0) line(end);
        code.emit(Op.RETURN, 0);
    }

    /** 桥接方法：Dog copy() 重写 Animal copy() 时，描述符不同，JVM 认为是两个方法，要加一个 Animal copy() 转过去 */
    void bridge(MethodSymbol from, MethodSymbol to) {
        code.line(clazz.source.line(clazz.tree.pos()));
        load(clazz, 0);
        int slot = 1;
        for (Type p : from.params) { load(p, slot); slot += p.size(); }
        code.maxLocals = slot;
        invoke(Op.INVOKEVIRTUAL, clazz, to);
        code.emit(Op.IRETURN + kind(to.returnType), -to.returnType.size());
    }

    private int newLocal(Type type) {
        int slot = nextLocal;
        nextLocal += type.size();
        code.maxLocals = Math.max(code.maxLocals, nextLocal);
        return slot;
    }

    private void newLocal(LocalSymbol v) { v.slot = newLocal(v.type); }

    private void line(int pos) { code.line(clazz.source.line(pos)); }

    // ---------------------------------------------------------------- 语句

    private void stmt(Stmt s) {
        if (!code.isAlive()) return;
        if (s instanceof Typed.Block b) {
            int saved = nextLocal;
            for (Stmt x : b.stmts()) stmt(x);
            nextLocal = saved;                                   // 出了 { }，里面变量的位置可以重用
            return;
        }
        line(s.pos());
        if (s instanceof Typed.LocalVar v) {
            if (v.init() != null) expr(v.init());
            newLocal(v.symbol());
            if (v.init() != null) store(v.symbol().type, v.symbol().slot);
        } else if (s instanceof Typed.ExprStmt e) {
            discard(e.expr());
        } else if (s instanceof Typed.If i) {
            Label otherwise = new Label(), end = new Label();
            jump(i.cond(), false, otherwise);
            stmt(i.then());
            if (i.otherwise() != null) code.branch(Op.GOTO, 0, end);
            code.place(otherwise);
            if (i.otherwise() != null) stmt(i.otherwise());
            code.place(end);
        } else if (s instanceof Typed.While w) {
            loop(List.of(), w.cond(), List.of(), w.body(), w.target());
        } else if (s instanceof Typed.For f) {
            loop(f.init(), f.cond(), f.step(), f.body(), f.target());
        } else if (s instanceof Typed.DoWhile w) {
            JumpContext c = new JumpContext(w.target());
            Label start = new Label();
            code.place(start);
            inContext(c, () -> stmt(w.body()));
            code.place(c.continueLabel);
            jump(w.cond(), true, start);
            code.place(c.breakLabel);
        } else if (s instanceof Typed.Break b) {
            leave(b.target(), false);
        } else if (s instanceof Typed.Continue c) {
            leave(c.target(), true);
        } else if (s instanceof Typed.Return r) {
            returnStmt(r);
        } else if (s instanceof Typed.Throw t) {
            expr(t.value());
            code.emit(Op.ATHROW, -1);
        } else if (s instanceof Typed.Switch w) {
            switchStmt(w);
        } else if (s instanceof Typed.Try t) {
            if (t.finallyBody() == null) tryCatch(t);
            else protect(() -> tryCatch(t), () -> stmt(t.finallyBody()), false);
        } else if (s instanceof Typed.Synchronized y) {
            int saved = nextLocal, lock = newLocal(y.lock().type());
            expr(y.lock());
            code.emit(Op.DUP, 1);
            store(y.lock().type(), lock);                        // 解锁时必须是同一个对象，所以先存起来
            code.emit(Op.MONITORENTER, -1);
            protect(() -> stmt(y.body()), () -> {
                load(y.lock().type(), lock);
                code.emit(Op.MONITOREXIT, -1);
            }, true);
            nextLocal = saved;
        } else if (s instanceof Typed.CtorCall c) {
            load(clazz, 0);
            for (Expr a : c.args()) expr(a);
            invoke(Op.INVOKESPECIAL, c.constructor().owner, c.constructor());
        }
    }

    private void inContext(Context c, Runnable body) {
        contexts.add(c);
        body.run();
        contexts.remove(contexts.size() - 1);
    }

    private void loop(List<Stmt> init, Expr cond, List<Stmt> step, Stmt body, Typed.Target target) {
        int saved = nextLocal;
        for (Stmt s : init) stmt(s);
        JumpContext c = new JumpContext(target);
        Label start = new Label();
        code.place(start);
        if (cond != null) jump(cond, false, c.breakLabel);
        inContext(c, () -> stmt(body));
        code.place(c.continueLabel);
        for (Stmt s : step) stmt(s);
        code.branch(Op.GOTO, 0, start);
        code.place(c.breakLabel);
        nextLocal = saved;
    }

    private void switchStmt(Typed.Switch w) {
        expr(w.selector());
        JumpContext c = new JumpContext(w.target());
        TreeMap<Integer, Label> sorted = new TreeMap<>();
        List<Label> labels = new ArrayList<>();
        Label other = c.breakLabel;
        for (Typed.Case k : w.cases()) {
            Label l = new Label();
            labels.add(l);
            if (k.label() == null) other = l;
            else sorted.put(k.label(), l);
        }
        code.switchOn(sorted.keySet().stream().mapToInt(i -> i).toArray(), sorted.values().toArray(new Label[0]), other);
        int saved = nextLocal;
        inContext(c, () -> {
            for (int i = 0; i < labels.size(); i++) {
                code.place(labels.get(i));
                for (Stmt s : w.cases().get(i).stmts()) declareOrStmt(s);
            }
        });
        code.place(c.breakLabel);
        nextLocal = saved;
    }

    /** case 1: int x; case 2: x = 5; —— 声明所在的代码可能执行不到，但变量仍然要有位置 */
    private void declareOrStmt(Stmt s) {
        if (!code.isAlive() && s instanceof Typed.LocalVar v) newLocal(v.symbol());
        else stmt(s);
    }

    // ---------------------------------------------------------------- try / finally / synchronized

    /**
     * JVM 没有 finally 指令。做法是把 finalizer 复制到每一条离开的路上：
     * 正常结束、return / break / continue（见 unwind）、以及抛出异常（下面的处理代码，做完再把异常抛出去）。
     */
    private void protect(Runnable body, Runnable finalizer, boolean coverHandler) {
        TryContext c = new TryContext(finalizer, code.pc());
        inContext(c, body);
        int end = code.pc();
        Label after = new Label();
        if (code.isAlive()) {
            finalizer.run();
            code.branch(Op.GOTO, 0, after);
        }
        if (addHandlers(c, end, 0)) {
            int handler = code.pc();
            code.enterHandler();
            int saved = nextLocal, exception = newLocal(Prim.NULL);
            store(Prim.NULL, exception);
            finalizer.run();
            if (coverHandler) code.handler(handler, code.pc(), handler, 0);
            load(Prim.NULL, exception);
            code.emit(Op.ATHROW, -1);
            nextLocal = saved;
        }
        code.place(after);
    }

    private void tryCatch(Typed.Try t) {
        TryContext c = new TryContext(null, code.pc());
        inContext(c, () -> stmt(t.body()));
        int end = code.pc();
        Label after = new Label();
        code.branch(Op.GOTO, 0, after);
        for (Typed.Catch k : t.catches()) {
            if (!addHandlers(c, end, pool.classRef(k.type().internalName))) continue;   // try 块是空的
            code.enterHandler();
            int saved = nextLocal;
            line(k.pos());
            newLocal(k.param());
            store(k.type(), k.param().slot);
            stmt(k.body());
            nextLocal = saved;
            code.branch(Op.GOTO, 0, after);
        }
        code.place(after);
    }

    /** 把 [start, end) 去掉空隙后写进异常表，处理代码就从当前位置开始。一段都没有就返回 false。 */
    private boolean addHandlers(TryContext c, int end, int type) {
        int from = c.start;
        boolean any = false;
        List<int[]> gaps = new ArrayList<>(c.gaps);
        gaps.add(new int[] { end, end });
        for (int[] g : gaps) {
            if (g[0] > from) {
                code.handler(from, g[0], code.pc(), type);
                any = true;
            }
            from = Math.max(from, g[1]);
        }
        return any;
    }

    /** 离开第 depth 层及更里面的环境：从里到外执行 finalizer，再由 jump 发出真正的跳转 */
    private void unwind(int depth, Runnable jump) {
        List<Context> all = contexts;
        for (int i = all.size() - 1; i >= depth; i--) {
            if (!(all.get(i) instanceof TryContext t)) continue;
            if (t.gapStart < 0) t.gapStart = code.pc();
            if (t.finalizer == null) continue;
            contexts = new ArrayList<>(all.subList(0, i));       // finalizer 运行在 try 的外面
            t.finalizer.run();
        }
        contexts = all;
        jump.run();
        for (int i = all.size() - 1; i >= depth; i--) {
            if (!(all.get(i) instanceof TryContext t)) continue;
            t.gaps.add(new int[] { t.gapStart, code.pc() });
            t.gapStart = -1;
        }
    }

    private void leave(Typed.Target target, boolean isContinue) {
        for (int i = contexts.size() - 1; i >= 0; i--) {
            if (contexts.get(i) instanceof JumpContext c && c.target == target) {
                unwind(i, () -> code.branch(Op.GOTO, 0, isContinue ? c.continueLabel : c.breakLabel));
                return;
            }
        }
        throw new IllegalStateException("jump target not found");
    }

    private void returnStmt(Typed.Return r) {
        if (r.value() == null) {
            unwind(0, () -> code.emit(Op.RETURN, 0));
            return;
        }
        Type type = r.value().type();
        int ret = Op.IRETURN + kind(type);
        expr(r.value());
        boolean hasFinalizer = contexts.stream().anyMatch(c -> c instanceof TryContext t && t.finalizer != null);
        if (!hasFinalizer) {
            unwind(0, () -> code.emit(ret, -type.size()));
            return;
        }
        int saved = nextLocal, temp = newLocal(type);            // 返回值先存起来：finally 里改变量不影响它
        store(type, temp);
        unwind(0, () -> {
            load(type, temp);
            code.emit(ret, -type.size());
        });
        nextLocal = saved;
    }

    // ---------------------------------------------------------------- 指令的小工具

    /** int 类（包括 boolean、char）→ 0，long → 1，float → 2，double → 3，引用 → 4 */
    private static int kind(Type t) {
        if (t == Prim.LONG) return 1;
        if (t == Prim.FLOAT) return 2;
        if (t == Prim.DOUBLE) return 3;
        return t.isPrimitive() ? 0 : 4;
    }

    /** 数组元素的读写指令多分出 byte、char、short */
    private static int elementKind(Type t) {
        if (t == Prim.BYTE || t == Prim.BOOLEAN) return 5;
        if (t == Prim.CHAR) return 6;
        if (t == Prim.SHORT) return 7;
        return kind(t);
    }

    private void load(Type t, int slot) { local(Op.ILOAD, Op.ILOAD_0, t, slot, t.isPrimitive() ? t.size() : 1); }
    private void store(Type t, int slot) { local(Op.ISTORE, Op.ISTORE_0, t, slot, t.isPrimitive() ? -t.size() : -1); }

    private void local(int op, int shortOp, Type t, int slot, int delta) {
        if (slot < 0) throw new IllegalStateException("local variable without slot");
        if (slot <= 3) code.emit(shortOp + kind(t) * 4 + slot, delta);
        else if (slot <= 255) code.emit(op + kind(t), delta, slot, 1);
        else code.emit(Op.WIDE, delta, (op + kind(t)) << 16 | slot, 3);
    }

    private void field(int op, int delta, Typed.Field f) {
        FieldSymbol s = f.symbol();
        code.emit(op, delta, pool.field(f.site().internalName, s.name, s.type.descriptor()), 2);
    }

    private void invoke(int op, ClassSymbol site, MethodSymbol m) { invoke(op, site, m.name, m.descriptor(), m.params, m.returnType); }

    private void invoke(int op, ClassSymbol site, String name, String descriptor, List<Type> params, Type returnType) {
        int args = op == Op.INVOKESTATIC ? 0 : 1;
        for (Type p : params) args += p.size();
        int ref = pool.method(site.internalName, name, descriptor, site.isInterface());
        int delta = returnType.size() - args;
        // 栈深度按"先弹参数再压结果"计算，中间不会更深，一次加上净变化即可
        if (op == Op.INVOKEINTERFACE) code.emit(op, delta, ref << 16 | args << 8, 4);
        else code.emit(op, delta, ref, 2);
    }

    /** 调用 JDK 的固定方法，用于字符串拼接 */
    private void invokeJdk(int op, String owner, String name, String descriptor, int delta) {
        code.emit(op, delta, pool.method(owner, name, descriptor, false), 2);
    }

    private void constant(Object v, Type type) {
        if (v == null) code.emit(Op.ACONST_NULL, 1);
        else if (v instanceof Boolean b) code.emit(Op.ICONST_0 + (b ? 1 : 0), 1);
        else if (v instanceof Integer i) intConstant(i);
        else if (v instanceof Long l) {
            if (l == 0 || l == 1) code.emit(Op.LCONST_0 + (int) (long) l, 2);
            else code.emit(Op.LDC2_W, 2, pool.longValue(l), 2);
        } else if (v instanceof Float f) {
            if (f.equals(0f) || f.equals(1f) || f.equals(2f)) code.emit(Op.FCONST_0 + (int) (float) f, 1);
            else loadConstant(pool.floating(f));
        } else if (v instanceof Double d) {
            if (d.equals(0d) || d.equals(1d)) code.emit(Op.DCONST_0 + (int) (double) d, 2);
            else code.emit(Op.LDC2_W, 2, pool.doubleValue(d), 2);
        } else loadConstant(pool.string((String) v));
    }

    private void intConstant(int i) {
        if (i >= -1 && i <= 5) code.emit(Op.ICONST_0 + i, 1);
        else if (i == (byte) i) code.emit(Op.BIPUSH, 1, i, 1);
        else if (i == (short) i) code.emit(Op.SIPUSH, 1, i, 2);
        else loadConstant(pool.integer(i));
    }

    private void loadConstant(int index) {
        if (index <= 255) code.emit(Op.LDC, 1, index, 1);
        else code.emit(Op.LDC_W, 1, index, 2);
    }

    // ---------------------------------------------------------------- 表达式

    /** 计算表达式，结果不要：x++; 和 m(); 这样的语句 */
    private void discard(Expr e) {
        if (e instanceof Typed.Assign a) { assign(a, false); return; }
        if (e instanceof Typed.CompoundAssign a) { compoundAssign(a, false); return; }
        expr(e);
        int size = e.type().isPrimitive() || e.type() == Prim.VOID ? e.type().size() : 1;
        if (size > 0) code.emit(size == 2 ? Op.POP2 : Op.POP, -size);
    }

    /** 计算表达式，结果留在操作数栈顶 */
    private void expr(Expr e) {
        if (!code.isAlive()) return;
        if (e instanceof Typed.Const c) {
            constant(c.value(), c.type());
        } else if (e instanceof Typed.Local l) {
            load(l.symbol().type, l.symbol().slot);
        } else if (e instanceof Typed.This) {
            load(clazz, 0);
        } else if (e instanceof Typed.Field f) {
            prepare(f);
            loadFrom(f);
        } else if (e instanceof Typed.Index i) {
            prepare(i);
            loadFrom(i);
        } else if (e instanceof Typed.ArrayLength a) {
            expr(a.array());
            code.emit(Op.ARRAYLENGTH, 0);
        } else if (e instanceof Typed.Call c) {
            call(c);
        } else if (e instanceof Typed.New n) {
            code.emit(Op.NEW, 1, pool.classRef(n.constructor().owner.internalName), 2);
            code.emit(Op.DUP, 1);                                // 构造函数用掉一份引用，留一份作为结果
            for (Expr a : n.args()) expr(a);
            line(n.pos());
            invoke(Op.INVOKESPECIAL, n.constructor().owner, n.constructor());
        } else if (e instanceof Typed.NewArray n) {
            for (Expr d : n.dims()) expr(d);
            if (n.dims().size() == 1) newArray(((Type.Array) n.type()).element());
            else code.emit(Op.MULTIANEWARRAY, 1 - n.dims().size(), pool.classRef(className(n.type())) << 8 | n.dims().size(), 3);
        } else if (e instanceof Typed.ArrayLiteral a) {
            Type element = a.type().element();
            intConstant(a.elements().size());
            newArray(element);
            for (int i = 0; i < a.elements().size(); i++) {
                code.emit(Op.DUP, 1);
                intConstant(i);
                expr(a.elements().get(i));
                code.emit(Op.IASTORE + elementKind(element), -2 - element.size());
            }
        } else if (e instanceof Typed.Unary u && !u.op().equals("!")) {
            expr(u.operand());
            int kind = kind(u.type());
            if (u.op().equals("-")) code.emit(Op.INEG + kind, 0);
            else {                                               // ~x 就是 x ^ -1
                constant(kind == 1 ? (Object) (-1L) : (Object) (-1), u.type());
                code.emit(Op.IXOR + kind, -u.type().size());
            }
        } else if (e instanceof Typed.Concat c) {
            concat(c);
        } else if (e instanceof Typed.Convert c) {
            expr(c.expr());
            convert(c.expr().type(), c.type());
        } else if (e instanceof Typed.InstanceOf i) {
            expr(i.expr());
            code.emit(Op.INSTANCEOF, 0, pool.classRef(className(i.target())), 2);
        } else if (e instanceof Typed.Conditional c) {
            Label otherwise = new Label(), end = new Label();
            jump(c.cond(), false, otherwise);
            expr(c.then());
            code.branch(Op.GOTO, 0, end);
            code.place(otherwise);
            expr(c.otherwise());
            code.place(end);
        } else if (e instanceof Typed.Assign a) {
            assign(a, true);
        } else if (e instanceof Typed.CompoundAssign a) {
            compoundAssign(a, true);
        } else if (e instanceof Typed.Binary b && isArithmetic(b.op())) {
            expr(b.left());
            expr(b.right());
            arithmetic(b.op(), b.type());
        } else {                                                 // 比较和逻辑运算：用跳转得到 0 或 1
            Label no = new Label(), end = new Label();
            jump(e, false, no);
            code.emit(Op.ICONST_0 + 1, 1);
            code.branch(Op.GOTO, 0, end);
            code.place(no);
            code.emit(Op.ICONST_0, 1);
            code.place(end);
        }
    }

    private static boolean isArithmetic(String op) {
        switch (op) {
            case "==": case "!=": case "<": case "<=": case ">": case ">=": case "&&": case "||": return false;
            default: return true;
        }
    }

    private void arithmetic(String op, Type type) {
        int k = kind(type), base;
        boolean shift = false;
        switch (op) {
            case "+": base = Op.IADD; break;
            case "-": base = Op.ISUB; break;
            case "*": base = Op.IMUL; break;
            case "/": base = Op.IDIV; break;
            case "%": base = Op.IREM; break;
            case "&": base = Op.IAND; break;
            case "|": base = Op.IOR; break;
            case "^": base = Op.IXOR; break;
            case "<<": base = Op.ISHL; shift = true; break;
            case ">>": base = Op.ISHR; shift = true; break;
            default: base = Op.IUSHR; shift = true; break;
        }
        code.emit(base + k, shift ? -1 : -type.size());
    }

    private static String className(Type t) { return t instanceof ClassSymbol c ? c.internalName : t.descriptor(); }

    private void newArray(Type element) {
        if (element instanceof Prim p) {
            int[] codes = { 4, 8, 5, 9, 10, 11, 6, 7 };          // 按 Prim 的顺序：boolean byte char short int long float double
            code.emit(Op.NEWARRAY, 0, codes[p.ordinal()], 1);
        } else {
            code.emit(Op.ANEWARRAY, 0, pool.classRef(className(element)), 2);
        }
    }

    private void convert(Type from, Type to) {
        if (!from.isPrimitive()) {
            code.emit(Op.CHECKCAST, 0, pool.classRef(className(to)), 2);
            return;
        }
        int a = kind(from), b = kind(to);
        // i2l i2f i2d l2i l2f l2d f2i f2l f2d d2i d2l d2f 连续排列
        if (a != b) code.emit(Op.I2L + a * 3 + (b > a ? b - 1 : b), to.size() - from.size());
        if (to == Prim.BYTE && from != Prim.BYTE) code.emit(Op.I2B, 0);
        if (to == Prim.CHAR && from != Prim.CHAR) code.emit(Op.I2C, 0);
        if (to == Prim.SHORT && from != Prim.SHORT && from != Prim.BYTE) code.emit(Op.I2S, 0);
    }

    private void call(Typed.Call c) {
        MethodSymbol m = c.symbol();
        if (c.receiver() != null) {
            expr(c.receiver());
            if (m.isStatic()) code.emit(Op.POP, -1);             // obj.staticMethod()：obj 要计算，但不传进去
        }
        for (Expr a : c.args()) expr(a);
        line(c.pos());
        int op = m.isStatic() ? Op.INVOKESTATIC
                : c.isSuper() || m.isPrivate() ? Op.INVOKESPECIAL        // 固定执行这一个，不看对象的实际类型
                : c.site().isInterface() ? Op.INVOKEINTERFACE
                : Op.INVOKEVIRTUAL;                                      // 看对象的实际类型
        invoke(op, c.site(), m);
    }

    // ---------------------------------------------------------------- 条件跳转

    /** 条件 e 的值等于 when 时跳到 target，否则继续往下走。&& 和 || 的短路就是靠它实现的。 */
    private void jump(Expr e, boolean when, Label target) {
        if (!code.isAlive()) return;
        if (e instanceof Typed.Const c) {
            if (c.value().equals(when)) code.branch(Op.GOTO, 0, target);
        } else if (e instanceof Typed.Unary u) {                 // 类型是 boolean 的一元运算只有 !
            jump(u.operand(), !when, target);
        } else if (e instanceof Typed.Binary b && (b.op().equals("&&") || b.op().equals("||"))) {
            boolean decides = b.op().equals("||");               // 左边等于 decides 时结果已定，不看右边
            if (when == decides) {
                jump(b.left(), when, target);
                jump(b.right(), when, target);
            } else {
                Label skip = new Label();
                jump(b.left(), decides, skip);
                jump(b.right(), when, target);
                code.place(skip);
            }
        } else if (e instanceof Typed.Binary b && !isArithmetic(b.op())) {
            compareAndJump(b, when, target);
        } else {
            expr(e);
            code.branch(Op.IFEQ + (when ? 1 : 0), -1, target);
        }
    }

    private void compareAndJump(Typed.Binary b, boolean when, Label target) {
        int cond = List.of("==", "!=", "<", ">=", ">", "<=").indexOf(b.op());   // 和 ifeq ifne iflt ifge ifgt ifle 的顺序一致
        if (!when) cond ^= 1;                                                   // 相邻两个互为反面
        Type t = b.operandType();
        expr(b.left());
        if (t.isReference()) {
            if (b.right() instanceof Typed.Const c && c.value() == null) {
                code.branch(Op.IFNULL + cond, -1, target);
                return;
            }
            expr(b.right());
            code.branch(Op.IF_ACMPEQ + cond, -2, target);
        } else if (kind(t) == 0) {
            if (b.right() instanceof Typed.Const c && Integer.valueOf(0).equals(c.value())) {
                code.branch(Op.IFEQ + cond, -1, target);
                return;
            }
            expr(b.right());
            code.branch(Op.IF_ICMPEQ + cond, -2, target);
        } else {
            expr(b.right());
            // NaN 和任何数比较都要得到 false：< 用 cmpg（NaN 算大），其余用 cmpl（NaN 算小）
            boolean less = b.op().startsWith("<");
            int op = t == Prim.LONG ? Op.LCMP : t == Prim.FLOAT ? (less ? Op.FCMPG : Op.FCMPL) : (less ? Op.DCMPG : Op.DCMPL);
            code.emit(op, 1 - 2 * t.size());
            code.branch(Op.IFEQ + cond, -1, target);
        }
    }

    // ---------------------------------------------------------------- 赋值

    /** 把"位置"放到栈上：局部变量和静态字段不用放，obj.f 放 obj，a[i] 放 a 和 i。返回放了几格。 */
    private int prepare(Expr target) {
        if (target instanceof Typed.Field f && f.receiver() != null) {
            expr(f.receiver());
            if (!f.symbol().isStatic()) return 1;
            code.emit(Op.POP, -1);                               // obj.staticField：obj 要计算，但用不上
        } else if (target instanceof Typed.Index i) {
            expr(i.array());
            expr(i.index());
            return 2;
        }
        return 0;
    }

    private void loadFrom(Expr target) {
        Type t = target.type();
        int size = t.isPrimitive() ? t.size() : 1;
        if (target instanceof Typed.Local l) load(t, l.symbol().slot);
        else if (target instanceof Typed.Index) code.emit(Op.IALOAD + elementKind(t), size - 2);
        else if (target instanceof Typed.Field f) {
            if (f.symbol().isStatic()) field(Op.GETSTATIC, size, f);
            else field(Op.GETFIELD, size - 1, f);
        }
    }

    private void storeTo(Expr target) {
        Type t = target.type();
        int size = t.isPrimitive() ? t.size() : 1;
        if (target instanceof Typed.Local l) store(t, l.symbol().slot);
        else if (target instanceof Typed.Index) code.emit(Op.IASTORE + elementKind(t), -size - 2);
        else if (target instanceof Typed.Field f) {
            if (f.symbol().isStatic()) field(Op.PUTSTATIC, -size, f);
            else field(Op.PUTFIELD, -size - 1, f);
        }
    }

    /** 把栈顶的值复制一份，插到"位置"的下面：dup、dup_x1、dup_x2 及其两格版本连续排列 */
    private void keepCopy(Type t, int placeSize) {
        code.emit((t.size() == 2 ? Op.DUP2 : Op.DUP) + placeSize, t.size());
    }

    private void assign(Typed.Assign a, boolean needValue) {
        int place = prepare(a.target());
        expr(a.value());
        if (needValue) keepCopy(a.type(), place);
        storeTo(a.target());
    }

    private void compoundAssign(Typed.CompoundAssign a, boolean needValue) {
        Type type = a.type();
        if (a.target() instanceof Typed.Local l && type == Prim.INT && a.opType() == Prim.INT && (a.op().equals("+") || a.op().equals("-"))
                && a.value() instanceof Typed.Const c && Math.abs((long) (Integer) c.value()) <= 127 && l.symbol().slot <= 255) {
            if (needValue && a.postfix()) expr(l);
            int delta = a.op().equals("+") ? (Integer) c.value() : -(Integer) c.value();
            code.emit(Op.IINC, 0, l.symbol().slot << 8 | delta & 0xff, 2);
            if (needValue && !a.postfix()) expr(l);
            return;
        }
        if (!a.opType().isPrimitive()) {
            stringAppend(a, needValue);
            return;
        }
        int place = prepare(a.target());
        if (place > 0) code.emit(place == 2 ? Op.DUP2 : Op.DUP, place);   // 位置要用两次：先读再写
        loadFrom(a.target());
        if (needValue && a.postfix()) keepCopy(type, place);
        if (!type.equals(a.opType())) convert(type, a.opType());
        expr(a.value());
        arithmetic(a.op(), a.opType());
        if (!type.equals(a.opType())) convert(a.opType(), type);          // b += 1 隐含 (byte)
        if (needValue && !a.postfix()) keepCopy(type, place);
        storeTo(a.target());
    }

    // ---------------------------------------------------------------- 字符串拼接

    private static final String BUILDER = "java/lang/StringBuilder";

    private void newBuilder() {
        code.emit(Op.NEW, 1, pool.classRef(BUILDER), 2);
        code.emit(Op.DUP, 1);
        invokeJdk(Op.INVOKESPECIAL, BUILDER, "<init>", "()V", -1);
    }

    /** 把栈顶的值追加到它下面的 StringBuilder。append 有一组重载，选哪个由类型决定。 */
    private void append(Type t) {
        String d = t == Prim.BYTE || t == Prim.SHORT ? "I" : t.isPrimitive() ? t.descriptor()
                : t instanceof ClassSymbol c && c.internalName.equals("java/lang/String") ? c.descriptor() : "Ljava/lang/Object;";
        invokeJdk(Op.INVOKEVIRTUAL, BUILDER, "append", "(" + d + ")L" + BUILDER + ";", t.isPrimitive() ? -t.size() : -1);
    }

    private void builderToString() { invokeJdk(Op.INVOKEVIRTUAL, BUILDER, "toString", "()Ljava/lang/String;", 0); }

    /** a + b + c  →  new StringBuilder().append(a).append(b).append(c).toString() */
    private void concat(Typed.Concat c) {
        List<Expr> parts = new ArrayList<>();
        Expr e = c;
        while (e instanceof Typed.Concat x) {
            parts.add(x.right());
            e = x.left();
        }
        parts.add(e);
        newBuilder();
        for (int i = parts.size() - 1; i >= 0; i--) {
            expr(parts.get(i));
            append(parts.get(i).type());
        }
        builderToString();
    }

    /** s += x。StringBuilder 要在读 s 之前建好；位置多留一份在它下面，最后写回去时用。 */
    private void stringAppend(Typed.CompoundAssign a, boolean needValue) {
        newBuilder();
        int place = prepare(a.target());
        if (place == 1) code.emit(Op.DUP + 1, 1);                 // dup_x1：  sb obj    → obj sb obj
        if (place == 2) code.emit(Op.DUP2 + 1, 2);                // dup2_x1： sb arr i  → arr i sb arr i
        loadFrom(a.target());
        append(a.type());
        expr(a.value());
        append(a.value().type());
        builderToString();
        if (needValue) keepCopy(a.type(), place);
        storeTo(a.target());
    }
}
