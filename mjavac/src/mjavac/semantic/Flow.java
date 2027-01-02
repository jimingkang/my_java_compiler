package mjavac.semantic;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import mjavac.Log;
import mjavac.semantic.Typed.Target;
import mjavac.symbol.ClassSymbol;
import mjavac.symbol.ClassTable;
import mjavac.symbol.FieldSymbol;
import mjavac.symbol.LocalSymbol;
import mjavac.symbol.MethodSymbol;
import mjavac.symbol.Type.Prim;

/**
 * 语义分析第四步：流程检查。Attr 一次看一个表达式，这里沿着执行顺序走一遍，检查和"路径"有关的规则：
 *   - 可达性：return 后面不能有语句；非 void 方法每条路径都要 return
 *   - 明确赋值：局部变量读之前一定已经赋值；final 字段在每个构造函数里恰好赋值一次
 *   - 受检异常：要么 catch，要么写进 throws
 */
public final class Flow {
    /**
     * 程序执行到某一点时的赋值情况。
     * assigned：每条路径都已赋值的变量；maybe：至少一条路径赋过值的变量（检查 final 用）。
     * 两条路径汇合时，assigned 取交集，maybe 取并集。
     */
    private record State(BitSet assigned, BitSet maybe) {
        State copy() { return new State((BitSet) assigned.clone(), (BitSet) maybe.clone()); }

        State join(State other) {
            State s = copy();
            s.assigned.and(other.assigned);
            s.maybe.or(other.maybe);
            return s;
        }
    }

    /** break / continue / return 带走的状态，在它们的目的地汇合 */
    private record Jump(Target target, boolean isContinue, State state) { }
    private record Thrown(ClassSymbol type, int pos) { }

    private final ClassTable classes;
    private final Types types;
    private final Log log;

    private ClassSymbol clazz;
    private final Map<Object, Integer> index = new HashMap<>();          // 变量 → 位编号
    private State state;
    private State whenTrue, whenFalse;                                   // 条件表达式为真、为假时各自的状态
    private boolean alive;                                               // 执行能不能到达这里
    private List<Jump> jumps = new ArrayList<>();
    private List<Thrown> thrown = new ArrayList<>();
    private BitSet everAssigned = new BitSet();                          // try 块里任何地方赋过值的变量
    private BitSet secondPass;                                           // 循环第二遍：上一轮循环可能已赋值的变量
    private final Map<LocalSymbol, List<Thrown>> rethrow = new HashMap<>();

    public Flow(ClassTable classes, Types types, Log log) {
        this.classes = classes;
        this.types = types;
        this.log = log;
    }

    private void error(int pos, String message) { log.error(clazz.source, pos, message); }

    // ---------------------------------------------------------------- 类和方法

    public void analyze(Typed.ClassBody body) {
        clazz = body.symbol();
        index.clear();
        List<FieldSymbol> blank = clazz.fields().values().stream().filter(FieldSymbol::isBlankFinal).toList();
        for (FieldSymbol f : blank) index.put(f, index.size());

        State afterStatic = initializers(body, true, List.of());
        for (FieldSymbol f : blank)
            if (f.isStatic() && !afterStatic.assigned.get(index.get(f))) error(f.tree.pos(), "variable " + f.name + " might not have been initialized");

        // 实例初始化代码会被放进每个构造函数，它抛的受检异常必须每个构造函数都声明
        List<MethodSymbol> constructors = clazz.methods().stream().filter(MethodSymbol::isConstructor).toList();
        List<ClassSymbol> allowed = new ArrayList<>();
        for (ClassSymbol e : constructors.isEmpty() ? List.<ClassSymbol>of() : constructors.get(0).thrown)
            if (constructors.stream().allMatch(c -> c.thrown.stream().anyMatch(e::isSubclassOf))) allowed.add(e);
        State afterInstance = initializers(body, false, allowed);

        for (Typed.MethodBody m : body.methods()) method(m, blank, afterInstance);
    }

    private static State empty() { return new State(new BitSet(), new BitSet()); }

    private State initializers(Typed.ClassBody body, boolean isStatic, List<ClassSymbol> allowed) {
        begin(empty());
        for (Typed.Initializer i : body.initializers()) {
            if (i.isStatic() != isStatic) continue;
            stmt(i.stmt());
            if (!alive) error(i.stmt().pos(), "initializer must be able to complete normally");
            alive = true;
        }
        uncaught(allowed);
        return state;
    }

    private void begin(State s) {
        state = s;
        alive = true;
        jumps = new ArrayList<>();
        thrown = new ArrayList<>();
    }

    private void method(Typed.MethodBody m, List<FieldSymbol> blank, State afterInitializers) {
        begin(empty());
        boolean constructor = m.symbol().isConstructor();
        // 普通方法运行时，final 字段早已赋好值
        if (!constructor) for (FieldSymbol f : blank) state.assigned.set(index.get(f));
        for (LocalSymbol p : m.params()) assign(declare(p));

        boolean checkFields = false;
        for (Typed.Stmt s : m.body().stmts()) {
            stmt(s);
            if (s instanceof Typed.CtorCall c) {
                checkFields = c.isSuper();
                // super() 之后执行字段初值；this(...) 之后所有字段都已由另一个构造函数赋好
                if (c.isSuper()) { state.assigned.or(afterInitializers.assigned); state.maybe.or(afterInitializers.maybe); }
                else for (FieldSymbol f : blank) { state.assigned.set(index.get(f)); state.maybe.set(index.get(f)); }
            }
        }
        if (alive && m.symbol().returnType != Prim.VOID) error(m.body().end(), "missing return statement");
        if (checkFields) {
            State end = state;
            if (!alive) end = vacuous();
            for (Jump j : jumps) end = end.join(j.state);
            for (FieldSymbol f : blank)
                if (!f.isStatic() && !end.assigned.get(index.get(f)))
                    error(m.symbol().tree == null ? f.tree.pos() : m.body().end(), "variable " + f.name + (m.symbol().tree == null ? " not initialized in the default constructor" : " might not have been initialized"));
        }
        uncaught(m.symbol().thrown);
    }

    private void uncaught(List<ClassSymbol> allowed) {
        for (Thrown t : thrown)
            if (allowed.stream().noneMatch(t.type::isSubclassOf))
                error(t.pos, "unreported exception " + t.type + "; must be caught or declared to be thrown");
    }

    // ---------------------------------------------------------------- 变量

    private int declare(LocalSymbol v) {
        int i = index.computeIfAbsent(v, k -> index.size());
        state.assigned.clear(i);
        state.maybe.clear(i);
        return i;
    }

    private void assign(int i) {
        state.assigned.set(i);
        state.maybe.set(i);
        everAssigned.set(i);
    }

    private void assignTo(Typed.Expr target) {
        Object v;
        boolean isFinal;
        String name;
        if (target instanceof Typed.Local l) { v = l.symbol(); isFinal = l.symbol().isFinal; name = l.symbol().name; }
        else if (target instanceof Typed.Field f) { v = f.symbol(); isFinal = f.symbol().isFinal(); name = f.symbol().name; }
        else return;
        Integer i = index.get(v);
        if (i == null) return;
        if (isFinal && target instanceof Typed.Local l && l.symbol().isParam)
            error(target.pos(), "final parameter " + name + " may not be assigned");
        else if (isFinal && state.maybe.get(i))
            error(target.pos(), "variable " + name + (secondPass != null && secondPass.get(i) ? " might be assigned in loop" : " might already have been assigned"));
        assign(i);
    }

    private void use(Object v, String name, int pos) {
        Integer i = index.get(v);
        if (i == null || state.assigned.get(i)) return;
        error(pos, "variable " + name + " might not have been initialized");
        state.assigned.set(i);                               // 只报一次
    }

    /** 到不了的地方：任何变量都可以当作已赋值，因为这条路径不会真的执行 */
    private State vacuous() {
        State s = empty();
        s.assigned.set(0, index.size());
        return s;
    }

    // ---------------------------------------------------------------- 语句

    private void stmt(Typed.Stmt s) {
        if (!alive) {
            error(s.pos(), "unreachable statement");
            alive = true;
        }
        if (s instanceof Typed.Block b) {
            for (Typed.Stmt x : b.stmts()) stmt(x);
        } else if (s instanceof Typed.LocalVar v) {
            int i = declare(v.symbol());
            if (v.init() != null) {
                expr(v.init());
                assign(i);
            }
        } else if (s instanceof Typed.ExprStmt e) {
            expr(e.expr());
        } else if (s instanceof Typed.If i) {
            ifStmt(i);
        } else if (s instanceof Typed.While w) {
            loop(null, w.cond(), List.of(), w.body(), w.target(), false);
        } else if (s instanceof Typed.DoWhile w) {
            loop(null, w.cond(), List.of(), w.body(), w.target(), true);
        } else if (s instanceof Typed.For f) {
            loop(f.init(), f.cond(), f.step(), f.body(), f.target(), false);
        } else if (s instanceof Typed.Return r) {
            if (r.value() != null) expr(r.value());
            jump(null, false);
        } else if (s instanceof Typed.Break b) {
            jump(b.target(), false);
        } else if (s instanceof Typed.Continue c) {
            jump(c.target(), true);
        } else if (s instanceof Typed.Throw t) {
            expr(t.value());
            throwStmt(t);
        } else if (s instanceof Typed.Switch w) {
            switchStmt(w);
        } else if (s instanceof Typed.Try t) {
            tryStmt(t);
        } else if (s instanceof Typed.Synchronized y) {
            expr(y.lock());
            stmt(y.body());
        } else if (s instanceof Typed.CtorCall c) {
            for (Typed.Expr a : c.args()) expr(a);
            called(c.constructor(), c.pos());
        }
    }

    private void jump(Target target, boolean isContinue) {
        jumps.add(new Jump(target, isContinue, state));
        state = vacuous();
        alive = false;
    }

    /** 把跳到这里的状态并进当前状态；返回有没有跳过来的 */
    private boolean land(Target target, boolean isContinue) {
        boolean any = false;
        for (Jump j : List.copyOf(jumps)) {
            if (j.target != target || j.isContinue != isContinue) continue;
            jumps.remove(j);
            state = state.join(j.state);
            any = true;
        }
        alive |= any;
        return any;
    }

    private void ifStmt(Typed.If i) {
        condition(i.cond());
        State otherwise = whenFalse;
        state = whenTrue;
        stmt(i.then());
        State afterThen = state;
        boolean thenAlive = alive;
        state = otherwise;
        alive = true;
        if (i.otherwise() != null) stmt(i.otherwise());
        state = state.join(afterThen);
        alive |= thenAlive;                                  // if (true) 不特殊对待，这样可以写 if (DEBUG) return;
    }

    private static boolean isConst(Typed.Expr e, boolean value) {
        return value && e == null || e instanceof Typed.Const c && c.value().equals(value);
    }

    private void loop(List<Typed.Stmt> init, Typed.Expr cond, List<Typed.Stmt> step, Typed.Stmt body, Target target, boolean bodyFirst) {
        if (init != null) for (Typed.Stmt s : init) stmt(s);
        State entry = state.copy();
        State back = loopOnce(cond, step, body, target, bodyFirst);
        BitSet added = (BitSet) back.maybe.clone();
        added.andNot(entry.maybe);
        if (added.isEmpty()) return;
        // 循环体里赋过值的变量，第二次进入循环时已经有值了。带着它们再走一遍，才能发现 final 被赋值两次。
        State after = state;
        boolean afterAlive = alive;
        BitSet saved = secondPass;
        secondPass = (BitSet) added.clone();
        if (saved != null) secondPass.or(saved);
        state = entry.copy();
        state.maybe.or(added);
        alive = true;
        loopOnce(cond, step, body, target, bodyFirst);
        secondPass = saved;
        state = after;
        state.maybe.or(added);
        alive = afterAlive;
    }

    /** 走一遍循环，结束时 state 是循环之后的状态；返回回到循环开头时的状态 */
    private State loopOnce(Typed.Expr cond, List<Typed.Stmt> step, Typed.Stmt body, Target target, boolean bodyFirst) {
        State exit, back;
        boolean exits;
        if (bodyFirst) {
            stmt(body);
            land(target, true);
            exits = alive && !isConst(cond, true);
            condition(cond);
            back = whenTrue;
            exit = whenFalse;
        } else {
            if (cond == null) { whenTrue = state; whenFalse = vacuous(); } else condition(cond);
            exit = whenFalse;
            exits = !isConst(cond, true);
            state = whenTrue;
            alive = !isConst(cond, false);
            stmt(body);
            land(target, true);
            alive = true;
            for (Typed.Stmt s : step) stmt(s);
            back = state;
        }
        state = exit;
        alive = exits;
        land(target, false);
        return back;
    }

    private void switchStmt(Typed.Switch w) {
        expr(w.selector());
        State entry = state;
        boolean hasDefault = false;
        state = vacuous();
        alive = false;
        for (Typed.Case c : w.cases()) {
            hasDefault |= c.label() == null;
            // 进入一个 case 有两条路：从上面直接跳来，或者从前一个 case 贯穿下来
            state = entry.join(state);
            alive = true;
            for (Typed.Stmt s : c.stmts()) stmt(s);
        }
        if (!hasDefault) {
            state = state.join(entry);
            alive = true;
        }
        if (w.cases().isEmpty()) alive = true;
        land(w.target(), false);
    }

    // ---------------------------------------------------------------- 异常

    private void called(MethodSymbol m, int pos) {
        for (ClassSymbol e : m.thrown) markThrown(e, pos);
    }

    private void markThrown(ClassSymbol e, int pos) {
        if (!types.isUnchecked(e)) thrown.add(new Thrown(e, pos));
    }

    private void throwStmt(Typed.Throw t) {
        // catch (Exception e) { throw e; }：e 没被改过，那么能抛出的只有 try 块里真正会抛的那些
        List<Thrown> precise = t.value() instanceof Typed.Local l && !l.symbol().reassigned ? rethrow.get(l.symbol()) : null;
        if (precise != null) for (Thrown p : precise) markThrown(p.type, t.pos());
        else if (t.value().type() instanceof ClassSymbol e) markThrown(e, t.pos());
        state = vacuous();
        alive = false;
    }

    private void tryStmt(Typed.Try t) {
        State entry = state.copy();
        BitSet savedEver = everAssigned;
        everAssigned = new BitSet();
        List<Thrown> outerThrown = thrown;
        int firstJump = jumps.size();

        thrown = new ArrayList<>();
        stmt(t.body());
        List<Thrown> bodyThrown = thrown;
        State end = state;
        boolean endAlive = alive;

        // 异常可能在 try 块的任何一点抛出：进入 catch 时只能相信 try 之前的赋值，但 try 里的赋值都"可能"发生过
        State atCatch = entry.copy();
        atCatch.maybe.or(everAssigned);
        List<Thrown> remaining = new ArrayList<>(bodyThrown);
        List<Thrown> fromCatches = new ArrayList<>();
        List<ClassSymbol> caught = new ArrayList<>();
        for (Typed.Catch c : t.catches()) {
            if (caught.stream().anyMatch(c.type()::isSubclassOf)) error(c.pos(), "exception " + c.type() + " has already been caught");
            else if (isNeverThrown(c.type(), bodyThrown)) error(c.pos(), "exception " + c.type() + " is never thrown in body of corresponding try statement");
            caught.add(c.type());
            List<Thrown> reaching = new ArrayList<>();
            for (Thrown x : remaining) if (x.type.isSubclassOf(c.type())) reaching.add(x);
            remaining.removeAll(reaching);
            if (!types.isUnchecked(c.type())) rethrow.put(c.param(), reaching);

            thrown = fromCatches;
            state = atCatch.copy();
            alive = true;
            assign(declare(c.param()));
            stmt(c.body());
            end = end.join(state);
            endAlive |= alive;
        }
        remaining.addAll(fromCatches);

        if (t.finallyBody() != null) {
            State atFinally = entry.copy();
            atFinally.maybe.or(everAssigned);
            state = atFinally.copy();
            alive = true;
            thrown = new ArrayList<>();
            List<Jump> pending = new ArrayList<>(jumps.subList(firstJump, jumps.size()));
            jumps.subList(firstJump, jumps.size()).clear();
            stmt(t.finallyBody());
            if (alive) {
                for (Jump j : pending) jumps.add(new Jump(j.target, j.isContinue, afterFinally(j.state, state)));
                end = afterFinally(end, state);
            } else {                                         // finally 里 return 了：try 里的跳转和异常全被它取代
                end = vacuous();
                endAlive = false;
                remaining.clear();
            }
            remaining.addAll(thrown);
        }
        state = end;
        alive = endAlive;
        everAssigned.or(savedEver);
        thrown = outerThrown;
        thrown.addAll(remaining);
    }

    private static State afterFinally(State before, State fin) {
        State s = before.copy();
        s.assigned.or(fin.assigned);
        s.maybe.or(fin.maybe);
        return s;
    }

    /** 捕获一个受检异常，而 try 块里没有任何东西会抛它（Exception 和 Throwable 除外，它们包含非受检异常） */
    private boolean isNeverThrown(ClassSymbol e, List<Thrown> bodyThrown) {
        if (types.isUnchecked(e) || e == classes.throwable || e == classes.library("java.lang.Exception")) return false;
        return bodyThrown.stream().noneMatch(t -> t.type.isSubclassOf(e) || e.isSubclassOf(t.type));
    }

    // ---------------------------------------------------------------- 表达式

    /** 分析一个条件，结果放在 whenTrue / whenFalse：x > 0 && (y = 1) > 0 为真时 y 一定赋过值，为假时不一定 */
    private void condition(Typed.Expr e) {
        if (e instanceof Typed.Const c) {
            boolean value = (Boolean) c.value();
            whenTrue = value ? state.copy() : vacuous();
            whenFalse = value ? vacuous() : state.copy();
        } else if (e instanceof Typed.Unary u && u.op().equals("!")) {
            condition(u.operand());
            State t = whenTrue;
            whenTrue = whenFalse;
            whenFalse = t;
        } else if (e instanceof Typed.Binary b && (b.op().equals("&&") || b.op().equals("||"))) {
            boolean and = b.op().equals("&&");
            condition(b.left());
            State shortcut = and ? whenFalse : whenTrue;
            state = and ? whenTrue : whenFalse;
            condition(b.right());
            if (and) whenFalse = whenFalse.join(shortcut);
            else whenTrue = whenTrue.join(shortcut);
        } else if (e instanceof Typed.Conditional c) {
            condition(c.cond());
            State otherwise = whenFalse;
            state = whenTrue;
            condition(c.then());
            State t = whenTrue, f = whenFalse;
            state = otherwise;
            condition(c.otherwise());
            whenTrue = whenTrue.join(t);
            whenFalse = whenFalse.join(f);
        } else {
            expr(e);
            whenTrue = state.copy();
            whenFalse = state.copy();
        }
    }

    private void expr(Typed.Expr e) {
        boolean shortCircuit = e instanceof Typed.Binary b && (b.op().equals("&&") || b.op().equals("||"))
                || e instanceof Typed.Conditional c && c.type() == Prim.BOOLEAN;
        if (shortCircuit) {
            condition(e);
            state = whenTrue.join(whenFalse);
        } else if (e instanceof Typed.Local l) {
            use(l.symbol(), l.symbol().name, l.pos());
        } else if (e instanceof Typed.Field f) {
            if (f.receiver() != null && !(f.receiver() instanceof Typed.This)) expr(f.receiver());
            else use(f.symbol(), f.symbol().name, f.pos());
        } else if (e instanceof Typed.ArrayLength a) {
            expr(a.array());
        } else if (e instanceof Typed.Index i) {
            expr(i.array());
            expr(i.index());
        } else if (e instanceof Typed.Call c) {
            if (c.receiver() != null) expr(c.receiver());
            for (Typed.Expr a : c.args()) expr(a);
            called(c.symbol(), c.pos());
        } else if (e instanceof Typed.New n) {
            for (Typed.Expr a : n.args()) expr(a);
            called(n.constructor(), n.pos());
        } else if (e instanceof Typed.NewArray n) {
            for (Typed.Expr d : n.dims()) expr(d);
        } else if (e instanceof Typed.ArrayLiteral a) {
            for (Typed.Expr x : a.elements()) expr(x);
        } else if (e instanceof Typed.Unary u) {
            expr(u.operand());
        } else if (e instanceof Typed.Binary b) {
            expr(b.left());
            expr(b.right());
        } else if (e instanceof Typed.Concat c) {
            expr(c.left());
            expr(c.right());
        } else if (e instanceof Typed.Convert c) {
            expr(c.expr());
        } else if (e instanceof Typed.InstanceOf i) {
            expr(i.expr());
        } else if (e instanceof Typed.Conditional c) {
            condition(c.cond());
            State otherwise = whenFalse;
            state = whenTrue;
            expr(c.then());
            State then = state;
            state = otherwise;
            expr(c.otherwise());
            state = state.join(then);
        } else if (e instanceof Typed.Assign a) {
            lvalue(a.target());
            expr(a.value());
            assignTo(a.target());
        } else if (e instanceof Typed.CompoundAssign a) {
            expr(a.target());
            expr(a.value());
            assignTo(a.target());
        }
    }

    /** 赋值的左边不读它自己，只计算 a.f 的 a、a[i] 的 a 和 i */
    private void lvalue(Typed.Expr target) {
        if (target instanceof Typed.Field f && f.receiver() != null) expr(f.receiver());
        if (target instanceof Typed.Index i) { expr(i.array()); expr(i.index()); }
    }
}
