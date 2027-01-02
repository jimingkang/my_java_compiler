package mjavac.semantic;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import mjavac.Log;
import mjavac.parser.Tree;
import mjavac.symbol.ClassSymbol;
import mjavac.symbol.ClassTable;
import mjavac.symbol.FieldSymbol;
import mjavac.symbol.LocalSymbol;
import mjavac.symbol.MethodSymbol;
import mjavac.symbol.Type;
import mjavac.symbol.Type.Prim;
import mjavac.semantic.Typed.Const;
import mjavac.semantic.Typed.Expr;

/**
 * 语义分析第三步：分析方法体。自底向上走一遍语法树，回答每个名字指的是谁、每个表达式是什么类型，生成类型树。
 * 相当于 Minsk 的 Binder，多出来的部分都和 class 有关：字段、this、继承、重载、访问权限、静态上下文。
 */
public final class Attr {
    private final ClassTable classes;
    private final Types types;
    private final Enter enter;
    private final Resolve resolve;
    private final Log log;
    private final Trace trace;
    private Env env;

    public Attr(ClassTable classes, Types types, Enter enter, Log log, Trace trace) {
        this.classes = classes;
        this.types = types;
        this.enter = enter;
        this.log = log;
        this.trace = trace;
        this.resolve = new Resolve(classes, types, log, trace);
    }

    private void error(int pos, String message) { log.error(env.clazz.source, pos, message); }

    private Expr bad(int pos, String message) {
        error(pos, message);
        return new Typed.Bad(pos);
    }

    private static boolean isBad(Type t) {
        return t == Prim.ERROR || t instanceof Type.Array a && isBad(a.element());
    }

    // ---------------------------------------------------------------- 类和方法

    public Typed.ClassBody attribClass(ClassSymbol c) {
        List<Typed.Initializer> initializers = new ArrayList<>();
        List<Typed.MethodBody> methods = new ArrayList<>();
        for (Tree.Member member : c.tree.members()) {
            if (member instanceof Tree.FieldDecl f) {
                FieldSymbol sym = c.fields().get(f.name());
                if (f.init() == null || sym == null || sym.tree != f) continue;
                env = new Env(c, null, sym.isStatic());
                env.firstUninitialized = sym.index;
                trace.method(env);
                Expr target = new Typed.Field(f.pos(), sym.isStatic() ? null : new Typed.This(f.pos(), c), sym, c);
                Expr value = initializer(f.init(), sym.type);
                initializers.add(new Typed.Initializer(sym.isStatic(), new Typed.ExprStmt(f.pos(), new Typed.Assign(f.pos(), target, value))));
            } else if (member instanceof Tree.InitBlock b) {
                env = new Env(c, null, b.isStatic());
                env.firstUninitialized = (int) c.fields().values().stream().filter(f -> f.tree.pos() < b.pos()).count();
                trace.method(env);
                initializers.add(new Typed.Initializer(b.isStatic(), block(b.body())));
            } else if (member instanceof Tree.MethodDecl m && m.body() != null) {
                MethodSymbol sym = c.methods().stream().filter(s -> s.tree == m).findFirst().orElse(null);
                if (sym != null) methods.add(methodBody(c, sym));
            }
        }
        for (MethodSymbol m : c.methods())
            if (m.isConstructor() && m.tree == null) methods.add(defaultConstructor(c, m));
        return new Typed.ClassBody(c, initializers, methods);
    }

    /** 自动生成的构造函数：只有一句 super(); */
    private Typed.MethodBody defaultConstructor(ClassSymbol c, MethodSymbol m) {
        env = new Env(c, m, false);
        trace.method(env);
        int pos = c.tree.pos();
        Typed.Stmt superCall = ctorCall(new Tree.CtorCall(pos, true, List.of()));
        return new Typed.MethodBody(m, List.of(), new Typed.Block(pos, List.of(superCall), pos));
    }

    private Typed.MethodBody methodBody(ClassSymbol c, MethodSymbol m) {
        env = new Env(c, m, m.isStatic());
        trace.method(env);
        List<LocalSymbol> params = new ArrayList<>();
        for (int i = 0; i < m.params.size(); i++) {
            Tree.Param p = m.tree.params().get(i);
            LocalSymbol v = new LocalSymbol(p.name(), m.params.get(i), p.isFinal(), true, p.pos());
            declare(v);
            params.add(v);
        }
        Tree.Block body = m.tree.body();
        List<Typed.Stmt> stmts = new ArrayList<>();
        List<Tree.Stmt> source = body.stmts();
        if (m.isConstructor()) {
            // 构造函数第一句必须是 this(...) 或 super(...)，没写就补上 super()
            if (!source.isEmpty() && source.get(0) instanceof Tree.CtorCall call) {
                stmts.add(ctorCall(call));
                source = source.subList(1, source.size());
            } else {
                stmts.add(ctorCall(new Tree.CtorCall(body.pos(), true, List.of())));
            }
        }
        env.enter();
        stmts.addAll(stmts(source));
        env.leave();
        return new Typed.MethodBody(m, params, new Typed.Block(body.pos(), stmts, body.end()));
    }

    private Typed.Stmt ctorCall(Tree.CtorCall call) {
        ClassSymbol site = call.isSuper() ? env.clazz.superclass() : env.clazz;
        env.beforeSuper = true;
        List<Expr> args = exprs(call.args());
        env.beforeSuper = false;
        MethodSymbol target = null;
        if (args.stream().noneMatch(a -> isBad(a.type()))) target = resolve.findMethod(env, call.pos(), site, "<init>", args, call.isSuper(), null);
        if (target == null) return new Typed.ExprStmt(call.pos(), new Typed.Bad(call.pos()));
        if (target == env.method) error(call.pos(), "recursive constructor invocation");
        return new Typed.CtorCall(call.pos(), target, call.isSuper(), convertArgs(args, target));
    }

    private void declare(LocalSymbol v) {
        if (v.type == Prim.VOID) error(v.pos, "illegal start of expression: void variable " + v.name);
        if (!env.declare(v)) error(v.pos, "variable " + v.name + " is already defined in "
                + (env.method != null ? "method " + env.method.signature() : "class " + env.clazz));
    }

    // ---------------------------------------------------------------- 语句

    private List<Typed.Stmt> stmts(List<Tree.Stmt> list) {
        List<Typed.Stmt> out = new ArrayList<>();
        for (Tree.Stmt s : list) out.add(stmt(s));
        return out;
    }

    private Typed.Block block(Tree.Block b) {
        env.enter();
        List<Typed.Stmt> stmts = stmts(b.stmts());
        env.leave();
        return new Typed.Block(b.pos(), stmts, b.end());
    }

    /** 单独一条语句也开一层作用域 */
    private Typed.Stmt scoped(Tree.Stmt s) {
        env.enter();
        Typed.Stmt t = stmt(s);
        env.leave();
        return t;
    }

    private Typed.Stmt loopBody(Tree.Stmt s, Typed.Target target) {
        env.targets.add(target);
        Typed.Stmt body = scoped(s);
        env.targets.remove(env.targets.size() - 1);
        return body;
    }

    private Typed.Stmt stmt(Tree.Stmt s) {
        if (s instanceof Tree.Block b) return block(b);
        if (s instanceof Tree.LocalVar v) return localVar(v);
        if (s instanceof Tree.ExprStmt e) return new Typed.ExprStmt(e.pos(), expr(e.expr()));
        if (s instanceof Tree.If i)
            return new Typed.If(i.pos(), condition(i.cond()), scoped(i.then()), i.otherwise() == null ? null : scoped(i.otherwise()));
        if (s instanceof Tree.While w) {
            Typed.Target target = new Typed.Target(true);
            return new Typed.While(w.pos(), condition(w.cond()), loopBody(w.body(), target), target);
        }
        if (s instanceof Tree.DoWhile w) {
            Typed.Target target = new Typed.Target(true);
            return new Typed.DoWhile(w.pos(), loopBody(w.body(), target), condition(w.cond()), target);
        }
        if (s instanceof Tree.For f) {
            env.enter();                                     // for (int i...) 的 i 只在 for 里有效
            Typed.Target target = new Typed.Target(true);
            List<Typed.Stmt> init = stmts(f.init());
            Expr cond = f.cond() == null ? null : condition(f.cond());
            List<Typed.Stmt> step = new ArrayList<>();
            for (Tree.Expr e : f.step()) step.add(new Typed.ExprStmt(e.pos(), expr(e)));
            Typed.Stmt body = loopBody(f.body(), target);
            env.leave();
            return new Typed.For(f.pos(), init, cond, step, body, target);
        }
        if (s instanceof Tree.ForEach f) return forEach(f);
        if (s instanceof Tree.Return r) return returnStmt(r);
        if (s instanceof Tree.Throw t) return new Typed.Throw(t.pos(), convert(expr(t.value()), classes.throwable, t.value().pos()));
        if (s instanceof Tree.Break b) {
            if (env.targets.isEmpty()) return badStmt(b.pos(), "break outside switch or loop");
            return new Typed.Break(b.pos(), env.targets.get(env.targets.size() - 1));
        }
        if (s instanceof Tree.Continue c) {
            for (int i = env.targets.size() - 1; i >= 0; i--)
                if (env.targets.get(i).isLoop) return new Typed.Continue(c.pos(), env.targets.get(i));
            return badStmt(c.pos(), "continue outside of loop");
        }
        if (s instanceof Tree.Switch w) return switchStmt(w);
        if (s instanceof Tree.Try t) return tryStmt(t);
        if (s instanceof Tree.Synchronized y) {
            Expr lock = expr(y.lock());
            if (!isBad(lock.type()) && (!lock.type().isReference() || lock.type() == Prim.NULL))
                error(y.lock().pos(), "unexpected type: required reference, found " + lock.type());
            return new Typed.Synchronized(y.pos(), lock, block(y.body()));
        }
        Tree.CtorCall c = (Tree.CtorCall) s;
        return badStmt(c.pos(), "call to " + (c.isSuper() ? "super" : "this") + " must be first statement in constructor");
    }

    private Typed.Stmt badStmt(int pos, String message) { return new Typed.ExprStmt(pos, bad(pos, message)); }

    private Typed.Stmt localVar(Tree.LocalVar v) {
        Type type = enter.resolve(env.clazz, v.type());
        LocalSymbol sym = new LocalSymbol(v.name(), type, v.isFinal(), false, v.pos());
        sym.hasInit = v.init() != null;
        declare(sym);                                        // 先声明再分析初值：int x = x + 1 的右边就是它自己，由 Flow 报"未初始化"
        Expr init = v.init() == null ? null : initializer(v.init(), type);
        if (v.isFinal() && init instanceof Const c && c.value() != null) sym.constant = c.value();
        return new Typed.LocalVar(v.pos(), sym, init);
    }

    private Expr initializer(Tree.Expr init, Type type) {
        if (init instanceof Tree.ArrayInit a && a.type() == null) return arrayLiteral(a, type);
        return convert(expr(init), type, init.pos());
    }

    /** for (T x : array) body  →  for (T[] a = array, int i = 0; i < a.length; i++) { T x = a[i]; body } */
    private Typed.Stmt forEach(Tree.ForEach f) {
        int pos = f.pos();
        Expr array = expr(f.array());
        env.enter();
        Type varType = enter.resolve(env.clazz, f.var().type());
        LocalSymbol var = new LocalSymbol(f.var().name(), varType, f.var().isFinal(), false, f.var().pos());
        declare(var);
        Typed.Target target = new Typed.Target(true);
        Typed.Stmt body = loopBody(f.body(), target);
        env.leave();
        if (isBad(array.type())) return new Typed.ExprStmt(pos, array);
        if (!(array.type() instanceof Type.Array t))
            return badStmt(f.array().pos(), "for-each not applicable to expression type: mjavac only supports arrays, found " + array.type());

        LocalSymbol a = new LocalSymbol("$array", t, true, false, pos), i = new LocalSymbol("$i", Prim.INT, false, false, pos);
        Expr index = new Typed.Local(pos, i), one = new Const(pos, 1, Prim.INT);
        Expr element = convert(new Typed.Index(pos, new Typed.Local(pos, a), index, t.element()), varType, f.array().pos());
        Typed.Stmt whole = new Typed.Block(pos, List.of(new Typed.LocalVar(f.var().pos(), var, element), body), pos);
        return new Typed.For(pos,
                List.of(new Typed.LocalVar(pos, a, array), new Typed.LocalVar(pos, i, new Const(pos, 0, Prim.INT))),
                new Typed.Binary(pos, "<", index, new Typed.ArrayLength(pos, new Typed.Local(pos, a)), Prim.INT, Prim.BOOLEAN),
                List.of(new Typed.ExprStmt(pos, new Typed.CompoundAssign(pos, index, "+", one, Prim.INT, true))),
                whole, target);
    }

    private Typed.Stmt returnStmt(Tree.Return r) {
        if (env.method == null) return badStmt(r.pos(), "return outside method");
        Type expected = env.method.returnType;
        if (r.value() == null) {
            if (expected != Prim.VOID) return badStmt(r.pos(), "incompatible types: missing return value");
            return new Typed.Return(r.pos(), null);
        }
        Expr value = expr(r.value());
        if (expected == Prim.VOID) return badStmt(r.value().pos(), "incompatible types: unexpected return value");
        return new Typed.Return(r.pos(), convert(value, expected, r.value().pos()));
    }

    private Typed.Stmt switchStmt(Tree.Switch w) {
        Expr selector = expr(w.selector());
        Type type = selector.type();
        boolean ok = type.isIntegral() && type != Prim.LONG;
        if (!ok && !isBad(type)) error(w.selector().pos(), "switch on " + type + " is not supported by mjavac (only char, byte, short, int)");
        Typed.Target target = new Typed.Target(false);
        env.targets.add(target);
        env.enter();                                         // 所有 case 共用一层作用域
        Set<Object> seen = new HashSet<>();
        List<Typed.Case> cases = new ArrayList<>();
        for (Tree.Case c : w.cases()) {
            Integer label = null;
            if (c.label() != null) {
                Expr e = expr(c.label());
                if (ok && !isBad(e.type())) e = convert(e, type, c.label().pos());
                if (e instanceof Const k && k.value() instanceof Integer i) label = i;
                else if (ok && !isBad(e.type())) error(c.label().pos(), "constant expression required");
            }
            if (c.label() == null && !seen.add("default")) error(c.pos(), "duplicate default label");
            if (label != null && !seen.add(label)) error(c.label().pos(), "duplicate case label");
            cases.add(new Typed.Case(c.pos(), label, stmts(c.stmts())));
        }
        env.leave();
        env.targets.remove(env.targets.size() - 1);
        return new Typed.Switch(w.pos(), convertQuietly(selector, Prim.INT), cases, target);
    }

    private Typed.Stmt tryStmt(Tree.Try t) {
        Typed.Block body = block(t.body());
        List<Typed.Catch> catches = new ArrayList<>();
        for (Tree.Catch c : t.catches()) {
            env.enter();
            Type type = enter.resolve(env.clazz, c.param().type());
            LocalSymbol param = new LocalSymbol(c.param().name(), type, c.param().isFinal(), true, c.param().pos());
            declare(param);
            Typed.Block catchBody = block(c.body());
            env.leave();
            if (isBad(type)) continue;
            if (type instanceof ClassSymbol e && e.isSubclassOf(classes.throwable)) catches.add(new Typed.Catch(c.pos(), param, e, catchBody));
            else error(c.param().type().pos(), "incompatible types: " + type + " cannot be converted to Throwable");
        }
        return new Typed.Try(t.pos(), body, catches, t.finallyBody() == null ? null : block(t.finallyBody()));
    }

    // ---------------------------------------------------------------- 类型转换

    private Expr condition(Tree.Expr e) { return convert(expr(e), Prim.BOOLEAN, e.pos()); }

    /** 赋值、初始化、return 用的转换。不相容就报错；相容但类型不同就包一层 Convert。 */
    private Expr convert(Expr e, Type to, int pos) {
        if (isBad(e.type()) || isBad(to)) return e;
        if (e instanceof Typed.Conditional c && c.type().isReference() && to.isReference())
            return new Typed.Conditional(c.pos(), c.cond(), convert(c.then(), to, pos), convert(c.otherwise(), to, pos), to);
        if (e instanceof Const c && c.type().isIntegral() && c.type() != Prim.LONG && ConstFold.fits(c.value(), to)) return new Const(c.pos(), c.value(), to);
        if (types.isAssignable(e.type(), to)) return convertQuietly(e, to);
        boolean lossy = e.type().isNumeric() && to.isNumeric();
        return bad(pos, "incompatible types: " + (lossy ? "possible lossy conversion from " + e.type() + " to " + to : cannotConvert(e.type(), to)));
    }

    private String cannotConvert(Type from, Type to) {
        return from + " cannot be converted to " + to + (types.needsBoxing(from, to) ? " (boxing is not supported by mjavac)" : "");
    }

    /** 已知合法的转换。引用类型的向上转换在运行时什么都不用做，所以不生成节点。 */
    private Expr convertQuietly(Expr e, Type to) {
        if (e.type().equals(to) || isBad(e.type()) || e.type().isReference()) return e;
        if (e instanceof Const c) return new Const(c.pos(), ConstFold.convert(c.value(), to), to);
        return new Typed.Convert(e.pos(), e, to);
    }

    private List<Expr> convertArgs(List<Expr> args, MethodSymbol m) {
        List<Expr> out = new ArrayList<>();
        for (int i = 0; i < args.size(); i++) out.add(convert(args.get(i), m.params.get(i), args.get(i).pos()));
        return out;
    }

    // ---------------------------------------------------------------- 表达式

    private List<Expr> exprs(List<Tree.Expr> list) {
        List<Expr> out = new ArrayList<>();
        for (Tree.Expr e : list) out.add(value(e));
        return out;
    }

    /** 需要一个值的地方，void 方法的调用不行 */
    private Expr value(Tree.Expr tree) {
        Expr e = expr(tree);
        return e.type() == Prim.VOID ? bad(tree.pos(), "'void' type not allowed here") : e;
    }

    private Expr expr(Tree.Expr e) {
        int pos = e.pos();
        if (e instanceof Tree.Literal l) return literal(l);
        if (e instanceof Tree.Ident i) return ident(i);
        if (e instanceof Tree.This) return thisExpr(pos, "this");
        if (e instanceof Tree.Select s) return select(s);
        if (e instanceof Tree.Call c) return call(c);
        if (e instanceof Tree.New n) return newObject(n);
        if (e instanceof Tree.Index i) {
            Expr array = value(i.array());
            Expr index = value(i.index());
            if (isBad(array.type()) || isBad(index.type())) return new Typed.Bad(pos);
            if (!(array.type() instanceof Type.Array t)) return bad(pos, "array required, but " + array.type() + " found");
            return new Typed.Index(pos, array, convert(index, Prim.INT, i.index().pos()), t.element());
        }
        if (e instanceof Tree.NewArray n) {
            Type type = enter.resolve(env.clazz, n.type());
            List<Expr> dims = new ArrayList<>();
            for (Tree.Expr d : n.dimExprs()) dims.add(convert(value(d), Prim.INT, d.pos()));
            return isBad(type) ? new Typed.Bad(pos) : new Typed.NewArray(pos, type, dims);
        }
        if (e instanceof Tree.ArrayInit a) return a.type() == null ? bad(pos, "illegal initializer") : arrayLiteral(a, enter.resolve(env.clazz, a.type()));
        if (e instanceof Tree.Unary u) return unary(u);
        if (e instanceof Tree.Binary b) return binary(b.pos(), b.op(), value(b.left()), value(b.right()));
        if (e instanceof Tree.Assign a) return assign(a);
        if (e instanceof Tree.CompoundAssign a) return compoundAssign(a.pos(), a.target(), a.op(), value(a.value()), false);
        if (e instanceof Tree.IncDec i)
            return incDec(i);
        if (e instanceof Tree.Conditional c) return conditional(c);
        if (e instanceof Tree.Cast c) return cast(c);
        if (e instanceof Tree.InstanceOf i) {
            Expr v = value(i.expr());
            Type type = enter.resolve(env.clazz, i.type());
            if (isBad(v.type()) || isBad(type)) return new Typed.Bad(pos);
            if (!v.type().isReference() || !type.isReference()) return bad(i.expr().pos(), "unexpected type: required reference, found " + (type.isReference() ? v.type() : type));
            if (!types.isCastable(v.type(), type)) return bad(pos, "incompatible types: " + v.type() + " cannot be converted to " + type);
            return new Typed.InstanceOf(pos, v, type);
        }
        return bad(pos, "'.' expected");                     // 单独的 super，语法分析已经排除
    }

    private Expr literal(Tree.Literal l) {
        Object v = l.value();
        if (v == null) return new Const(l.pos(), null, Prim.NULL);
        if (v instanceof Character c) return new Const(l.pos(), (int) c, Prim.CHAR);
        Type type = v instanceof Integer ? Prim.INT : v instanceof Long ? Prim.LONG : v instanceof Float ? Prim.FLOAT
                : v instanceof Double ? Prim.DOUBLE : v instanceof Boolean ? Prim.BOOLEAN : classes.string;
        return new Const(l.pos(), v, type);
    }

    private Expr arrayLiteral(Tree.ArrayInit a, Type type) {
        if (isBad(type)) return new Typed.Bad(a.pos());
        if (!(type instanceof Type.Array t)) return bad(a.pos(), "illegal initializer for " + type);
        List<Expr> elements = new ArrayList<>();
        for (Tree.Expr e : a.elements()) elements.add(initializer(e, t.element()));
        return new Typed.ArrayLiteral(a.pos(), t, elements);
    }

    // ---------------------------------------------------------------- 名字

    private Expr thisExpr(int pos, String word) {
        if (env.isStatic) return bad(pos, "non-static variable " + word + " cannot be referenced from a static context");
        if (env.beforeSuper) return bad(pos, "cannot reference " + word + " before supertype constructor has been called");
        return new Typed.This(pos, env.clazz);
    }

    /**
     * 单独一个名字 x。查找顺序：局部变量和参数 → 本类和父类的字段。
     * 找到实例字段时，补上省略的 this。
     */
    private Expr ident(Tree.Ident i) {
        Expr e = variable(i);
        if (e != null) return e;
        trace.say(env.clazz.source, i.pos(), "名字 " + i.name() + "：局部变量 ✗，字段 " + resolve.fieldPath(env.clazz, i.name()) + "，找不到");
        return bad(i.pos(), "cannot find symbol: variable " + i.name() + ", location: " + env.clazz.kindName() + " " + env.clazz);
    }

    /** 名字不是变量时返回 null，不报错：它还可能是类名 */
    private Expr variable(Tree.Ident i) {
        int pos = i.pos();
        LocalSymbol v = env.find(i.name());
        if (v != null) {
            trace.say(env.clazz.source, pos, "名字 " + v.name + "：局部变量 ✓ " + v.type);
            return v.constant != null ? new Const(pos, v.constant, v.type) : new Typed.Local(pos, v);
        }
        FieldSymbol f = resolve.findField(env.clazz, i.name());
        if (f == null) return null;
        trace.say(env.clazz.source, pos, "名字 " + f.name + "：局部变量 ✗，字段 " + resolve.fieldPath(env.clazz, f.name) + " "
                + f.type + (f.isStatic() ? "，static" : "，补上 this → this." + f.name));
        if (!f.isStatic() && env.isStatic) return bad(pos, "non-static variable " + f.name + " cannot be referenced from a static context");
        if (!f.isStatic() && env.beforeSuper) return bad(pos, "cannot reference " + f.name + " before supertype constructor has been called");
        if (f.owner == env.clazz && f.isStatic() == env.isStatic && f.index >= env.firstUninitialized)
            return bad(pos, "illegal forward reference");
        return field(pos, f.isStatic() ? null : new Typed.This(pos, env.clazz), f, env.clazz, false, true);
    }

    private Expr field(int pos, Expr receiver, FieldSymbol f, ClassSymbol site, boolean viaSuper, boolean simpleName) {
        if (!resolve.isAccessible(env, f.owner, f.flags, site, receiver == null ? site : receiver.type(), viaSuper, false))
            return bad(pos, f.name + " has " + Resolve.accessName(f.flags) + " access in " + f.owner);
        if (isBad(f.type)) return new Typed.Bad(pos);
        if (simpleName) {                                    // 只有 x 和 类名.x 这两种写法才算常量
            Object constant = constantOf(f);
            if (constant != null) return new Const(pos, constant, f.type);
        }
        // 接口常量直接写接口名，不写"通过哪个类看到的"，省得 JVM 再去找一遍
        return new Typed.Field(pos, receiver, f, f.owner.isInterface() ? f.owner : site);
    }

    /** final 字段的初值是常量表达式时，它就是常量。第一次用到时才算，因为它可能写在后面，甚至在别的类里。 */
    private Object constantOf(FieldSymbol f) {
        if (f.constantKnown || !f.isFinal() || f.tree == null || f.tree.init() == null) return f.constant;
        f.constantKnown = true;                              // 先标记，A = B; B = A; 这样的循环就停在这里
        if (!f.type.isPrimitive() && f.type != classes.string) return null;
        Env saved = env;
        boolean wasOn = trace.on();
        trace.pause(true);
        log.mute(() -> {
            env = new Env(f.owner, null, f.isStatic());
            if (convert(expr(f.tree.init()), f.type, f.tree.pos()) instanceof Const c) f.constant = c.value();
        });
        if (wasOn) trace.pause(false);
        env = saved;
        return f.constant;
    }

    /**
     * a.b 的左边 a 有歧义：可能是变量，也可能是类名，还可能是包名的一部分。规则是先当变量找，再当类名找。
     * 返回 Expr 或 ClassSymbol；都不是时返回 null，这时 a 可能是 java.util 这样的包名。
     */
    private Object qualifier(Tree.Expr e) {
        if (e instanceof Tree.Ident i) {
            Expr v = variable(i);
            if (v != null) return v;
            ClassSymbol c = classes.find(i.name(), env.clazz.imports);
            if (c != null) trace.say(env.clazz.source, i.pos(), "名字 " + i.name() + "：不是变量，是类名");
            return c;
        }
        if (e instanceof Tree.Select s) {
            String name = dotted(s);
            if (name != null && qualifier(firstName(s)) == null) return classes.find(name, env.clazz.imports);
        }
        return value(e);
    }

    private static Tree.Ident firstName(Tree.Expr e) {
        while (e instanceof Tree.Select s) e = s.target();
        return (Tree.Ident) e;
    }

    /** Select(Select(java, util), List) → "java.util.List"；不是纯名字就返回 null */
    private static String dotted(Tree.Expr e) {
        if (e instanceof Tree.Ident i) return i.name();
        if (e instanceof Tree.Select s) {
            String left = dotted(s.target());
            return left == null ? null : left + "." + s.name();
        }
        return null;
    }

    private Expr unknownQualifier(Tree.Expr e) {
        if (e instanceof Tree.Ident i) return bad(i.pos(), "cannot find symbol: variable " + i.name() + ", location: " + env.clazz.kindName() + " " + env.clazz);
        return bad(e.pos(), "package " + dotted(((Tree.Select) e).target()) + " does not exist");
    }

    private Expr select(Tree.Select s) {
        int pos = s.pos();
        boolean viaSuper = s.target() instanceof Tree.Super;
        Object q = viaSuper ? thisExpr(s.target().pos(), "super") : qualifier(s.target());
        if (q == null) return unknownQualifier(s.target());
        Expr receiver = q instanceof Expr e ? e : null;
        if (receiver != null && isBad(receiver.type())) return new Typed.Bad(pos);
        if (receiver != null && receiver.type() instanceof Type.Array && s.name().equals("length")) return new Typed.ArrayLength(pos, receiver);
        Type type = receiver != null ? receiver.type() : (ClassSymbol) q;
        if (type.isPrimitive() || type == Prim.NULL) return bad(pos, type + " cannot be dereferenced");
        ClassSymbol site = viaSuper ? env.clazz.superclass() : type instanceof ClassSymbol c ? c : classes.object;

        FieldSymbol f = resolve.findField(site, s.name());
        trace.say(env.clazz.source, pos, "字段 ." + s.name() + "：左边的类型是 " + type + "，" + resolve.fieldPath(site, s.name()) + (f == null ? "，找不到" : " " + f.type));
        if (f == null) return bad(pos, "cannot find symbol: variable " + s.name() + ", location: " + site.kindName() + " " + site);
        if (receiver == null && !f.isStatic()) return bad(pos, "non-static variable " + f.name + " cannot be referenced from a static context");
        return field(pos, receiver, f, site, viaSuper, receiver == null);
    }

    // ---------------------------------------------------------------- 调用

    private Expr call(Tree.Call c) {
        int pos = c.pos();
        boolean viaSuper = c.target() instanceof Tree.Super;
        Object q = null;
        if (viaSuper) q = thisExpr(c.target().pos(), "super");
        else if (c.target() != null) q = qualifier(c.target());
        List<Expr> args = exprs(c.args());
        if (c.target() != null && q == null) return unknownQualifier(c.target());
        if (q instanceof Expr e && isBad(e.type()) || args.stream().anyMatch(a -> isBad(a.type()))) return new Typed.Bad(pos);

        Expr receiver = q instanceof Expr e ? e : null;
        Type type = receiver != null ? receiver.type() : q != null ? (ClassSymbol) q : env.clazz;
        if (type.isPrimitive() || type == Prim.VOID || type == Prim.NULL) return bad(pos, type + " cannot be dereferenced");
        ClassSymbol site = viaSuper ? env.clazz.superclass() : type instanceof ClassSymbol k ? k : classes.object;
        MethodSymbol m = resolve.findMethod(env, pos, site, c.name(), args, viaSuper, type);
        if (m == null || isBad(m.returnType) || m.params.stream().anyMatch(Attr::isBad)) return new Typed.Bad(pos);

        if (!m.isStatic() && receiver == null) {
            if (q != null || env.isStatic) return bad(pos, "non-static method " + m.signature() + " cannot be referenced from a static context");
            if (env.beforeSuper) return bad(pos, "cannot reference " + m.name + " before supertype constructor has been called");
            receiver = new Typed.This(pos, env.clazz);       // 省略的 this
        }
        if (viaSuper && m.isAbstract()) return bad(pos, "abstract method " + m.signature() + " in " + m.owner + " cannot be accessed directly");
        if (m.isStatic() && m.owner.isInterface()) return bad(pos, "static interface methods are not supported by mjavac");
        if (trace.on()) {
            String how = m.isStatic() ? "静态方法，编译时就确定了" : viaSuper ? "super 调用，固定执行 " + m
                    : m.isPrivate() ? "private 方法，固定执行 " + m
                    : m.owner.isInterface() ? "接口方法，运行时按对象的实际类型决定执行谁" : "虚方法，运行时按对象的实际类型决定执行谁";
            trace.say(env.clazz.source, pos, "    选中 " + m + " : " + m.returnType + "，" + how);
        }
        return new Typed.Call(pos, receiver, m, m.owner == classes.object ? classes.object : site, viaSuper, convertArgs(args, m));
    }

    private Expr newObject(Tree.New n) {
        Type type = enter.resolve(env.clazz, n.type());
        List<Expr> args = exprs(n.args());
        if (isBad(type) || args.stream().anyMatch(a -> isBad(a.type()))) return new Typed.Bad(n.pos());
        if (!(type instanceof ClassSymbol c)) return bad(n.type().pos(), "unexpected type: required class, found " + type);
        if (c.isAbstract()) return bad(n.pos(), c + " is abstract; cannot be instantiated");
        MethodSymbol m = resolve.findMethod(env, n.pos(), c, "<init>", args, false, null);
        if (m == null || m.params.stream().anyMatch(Attr::isBad)) return new Typed.Bad(n.pos());
        return new Typed.New(n.pos(), m, convertArgs(args, m));
    }

    // ---------------------------------------------------------------- 运算

    private Expr unary(Tree.Unary u) {
        Expr v = value(u.operand());
        Type t = v.type();
        if (isBad(t)) return v;
        boolean ok = u.op().equals("!") ? t == Prim.BOOLEAN : u.op().equals("~") ? t.isIntegral() : t.isNumeric();
        if (!ok) return bad(u.pos(), "bad operand type " + t + " for unary operator '" + u.op() + "'" + unboxingHint(t, t));
        Type type = t == Prim.BOOLEAN ? t : Types.promote(t);
        v = convertQuietly(v, type);
        if (v instanceof Const c) return new Const(u.pos(), ConstFold.unary(u.op(), c.value()), type);
        return u.op().equals("+") ? v : new Typed.Unary(u.pos(), u.op(), v, type);
    }

    private String unboxingHint(Type a, Type b) {
        return types.isWrapper(a) || types.isWrapper(b) ? " (boxing is not supported by mjavac)" : "";
    }

    /** 两边的共同类型；运算符不适用于这两种类型时返回 null。移位时只由左边决定。 */
    private Type operandType(String op, Type a, Type b) {
        boolean numeric = a.isNumeric() && b.isNumeric(), integral = a.isIntegral() && b.isIntegral();
        boolean bool = a == Prim.BOOLEAN && b == Prim.BOOLEAN;
        switch (op) {
            case "+": case "-": case "*": case "/": case "%":
            case "<": case "<=": case ">": case ">=": return numeric ? Types.promote(a, b) : null;
            case "&": case "|": case "^": return bool ? Prim.BOOLEAN : integral ? Types.promote(a, b) : null;
            case "<<": case ">>": case ">>>": return integral ? Types.promote(a) : null;
            case "&&": case "||": return bool ? Prim.BOOLEAN : null;
            default:                                         // == !=
                if (numeric) return Types.promote(a, b);
                if (bool) return Prim.BOOLEAN;
                return a.isReference() && b.isReference() && (types.isCastable(a, b) || types.isCastable(b, a)) ? classes.object : null;
        }
    }

    private static boolean isShift(String op) { return op.equals("<<") || op.equals(">>") || op.equals(">>>"); }

    private Expr binary(int pos, String op, Expr left, Expr right) {
        Type a = left.type(), b = right.type();
        if (isBad(a) || isBad(b)) return new Typed.Bad(pos);
        if (op.equals("+") && (a == classes.string || b == classes.string)) {
            if (left instanceof Const x && right instanceof Const y && a != Prim.NULL && b != Prim.NULL)
                return new Const(pos, ConstFold.toText(x.value(), a) + ConstFold.toText(y.value(), b), classes.string);
            return new Typed.Concat(pos, left, right, classes.string);
        }
        Type operand = operandType(op, a, b);
        if (operand == null) {
            if ((op.equals("==") || op.equals("!=")) && a.isReference() && b.isReference()) return bad(pos, "incomparable types: " + a + " and " + b);
            return bad(pos, "bad operand types for binary operator '" + op + "': " + a + " and " + b + unboxingHint(a, b));
        }
        left = convertQuietly(left, operand);
        right = isShift(op) ? shiftCount(right) : convertQuietly(right, operand);
        boolean isBoolean = Set.of("==", "!=", "<", "<=", ">", ">=").contains(op);
        Type type = isBoolean ? Prim.BOOLEAN : operand;
        if (left instanceof Const x && right instanceof Const y && x.value() != null && y.value() != null) {
            Object v = ConstFold.binary(op, x.value(), y.value());
            if (v != null) return new Const(pos, v, type);
        }
        return new Typed.Binary(pos, op, left, right, operand, type);
    }

    /** 移位的距离在字节码里总是 int，long 的距离只有低位有用 */
    private Expr shiftCount(Expr e) { return convertQuietly(e, Prim.INT); }

    private Expr conditional(Tree.Conditional c) {
        Expr cond = condition(c.cond());
        Expr a = value(c.then()), b = value(c.otherwise());
        if (isBad(cond.type()) || isBad(a.type()) || isBad(b.type())) return new Typed.Bad(c.pos());
        Type type;
        if (a.type().equals(b.type())) type = a.type();
        else if (a.type().isNumeric() && b.type().isNumeric()) {
            if (b instanceof Const k && b.type() == Prim.INT && ConstFold.fits(k.value(), a.type())) type = a.type();
            else if (a instanceof Const k && a.type() == Prim.INT && ConstFold.fits(k.value(), b.type())) type = b.type();
            else if (Set.of((Type) Prim.BYTE, Prim.SHORT).containsAll(Set.of(a.type(), b.type()))) type = Prim.SHORT;
            else type = Types.promote(a.type(), b.type());
        } else if (a.type().isReference() && b.type().isReference()) type = types.common(a.type(), b.type());
        else return bad(c.pos(), "incompatible types: bad type in conditional expression: " + a.type() + " and " + b.type() + " (boxing is not supported by mjavac)");
        a = convertQuietly(a, type);
        b = convertQuietly(b, type);
        if (cond instanceof Const k && a instanceof Const x && b instanceof Const y && x.value() != null && y.value() != null)
            return new Const(c.pos(), (Boolean) k.value() ? x.value() : y.value(), type);
        return new Typed.Conditional(c.pos(), cond, a, b, type);
    }

    private Expr cast(Tree.Cast c) {
        Expr v = value(c.expr());
        Type to = enter.resolve(env.clazz, c.type());
        if (isBad(v.type()) || isBad(to)) return new Typed.Bad(c.pos());
        if (!types.isCastable(v.type(), to)) return bad(c.pos(), "incompatible types: " + cannotConvert(v.type(), to));
        if (v.type().isPrimitive()) {
            Expr converted = convertQuietly(v, to);
            return converted == v && !(v instanceof Const) ? new Typed.Convert(c.pos(), v, to) : converted;
        }
        if (v instanceof Const k && k.value() != null && to == classes.string) return v;
        return new Typed.Convert(c.pos(), v, to);            // 向下转换：运行时检查（checkcast）
    }

    // ---------------------------------------------------------------- 赋值

    /** 赋值的左边：必须是变量、字段或数组元素，且不能是 final */
    private Expr target(Tree.Expr tree, boolean compound) {
        int saved = env.firstUninitialized;
        if (!compound) env.firstUninitialized = Integer.MAX_VALUE;            // 初始化块里可以给后面的字段赋值，只是不能读
        Expr e;
        if (tree instanceof Tree.Ident i) e = rawVariable(i);
        else if (tree instanceof Tree.Select || tree instanceof Tree.Index) e = expr(tree);
        else e = bad(tree.pos(), "unexpected type: required variable, found value");
        env.firstUninitialized = saved;
        if (e instanceof Typed.Local l) {
            l.symbol().reassigned = true;
            if (l.symbol().isFinal && l.symbol().hasInit) return bad(tree.pos(), "cannot assign a value to final variable " + l.symbol().name);
        } else if (e instanceof Typed.Field f) {
            FieldSymbol s = f.symbol();
            if (s.isFinal() && !mayInitialize(tree, s)) return bad(tree.pos(), "cannot assign a value to final variable " + s.name);
        } else if (e instanceof Typed.ArrayLength) {
            return bad(tree.pos(), "cannot assign a value to final variable length");
        } else if (e instanceof Const) {
            return bad(tree.pos(), "cannot assign a value to final variable " + (tree instanceof Tree.Select s ? s.name() : ((Tree.Ident) tree).name()));
        }
        return e;
    }

    /** 声明时有初值的 final 局部变量会被替换成常量或者不能再赋值 */
    private Expr rawVariable(Tree.Ident i) {
        LocalSymbol v = env.find(i.name());
        return v != null ? new Typed.Local(i.pos(), v) : ident(i);
    }

    /** final 字段只能在本类的构造函数或初始化块里，用 x 或 this.x 的写法赋值；"恰好一次"由 Flow 检查 */
    private boolean mayInitialize(Tree.Expr tree, FieldSymbol f) {
        boolean simple = tree instanceof Tree.Ident || tree instanceof Tree.Select s && s.target() instanceof Tree.This;
        boolean initializing = env.method == null || env.method.isConstructor();
        return f.isBlankFinal() && f.owner == env.clazz && simple && initializing && f.isStatic() == env.isStatic;
    }

    private Expr assign(Tree.Assign a) {
        Expr target = target(a.target(), false);
        if (isBad(target.type())) {
            expr(a.value());
            return target;
        }
        return new Typed.Assign(a.pos(), target, convert(expr(a.value()), target.type(), a.value().pos()));
    }

    /** x++ 就是 x += 1，但字符串不行 */
    private Expr incDec(Tree.IncDec i) {
        Expr e = compoundAssign(i.pos(), i.target(), i.op().substring(1), new Const(i.pos(), 1, Prim.INT), !i.prefix());
        if (isBad(e.type()) || e.type().isNumeric()) return e;
        return bad(i.pos(), "bad operand type " + e.type() + " for unary operator '" + i.op() + "'" + unboxingHint(e.type(), e.type()));
    }

    private Expr compoundAssign(int pos, Tree.Expr targetTree, String op, Expr value, boolean postfix) {
        Expr target = target(targetTree, true);
        Type t = target.type();
        if (isBad(t) || isBad(value.type())) return new Typed.Bad(pos);
        if (op.equals("+") && types.isAssignable(classes.string, t))
            return t == classes.string || value.type() == classes.string ? new Typed.CompoundAssign(pos, target, op, value, classes.string, postfix)
                    : bad(pos, "bad operand types for binary operator '+': " + t + " and " + value.type());
        Type operand = operandType(op, t, value.type());
        if (operand == null) return bad(pos, "bad operand types for binary operator '" + op + "': " + t + " and " + value.type() + unboxingHint(t, value.type()));
        value = isShift(op) ? shiftCount(value) : convertQuietly(value, operand);
        return new Typed.CompoundAssign(pos, target, op, value, operand, postfix);
    }
}
