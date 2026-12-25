import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 两种解析器共用的部分：最松的三层（逗号、赋值、条件）和最紧的三层（类型转换、一元、后缀、基本项）。
 * 中间 10 层二元运算符由子类实现：
 *   LayeredParser  每层一个方法，是六条规则的直接扩展
 *   ClimbingParser 用一张优先级表 + 一个方法（优先级爬升）
 *
 * C 运算符从松到紧共 15 级：
 *   15 ,                       comma        左结合
 *   14 = += -= ... |=          assignment   右结合      ← 本类
 *   13 ?:                      conditional  右结合      ← 本类
 *   12 ||  11 &&  10 |  9 ^  8 &
 *   7 == !=  6 < > <= >=  5 << >>                       ← 子类
 *   4 + -   3 * / %                                      ← 子类（原来的 expression 和 term）
 *   2 前缀 ++ -- + - ! ~ * & sizeof (type)  右结合      ← 本类
 *   1 后缀 () [] . -> ++ --                左结合       ← 本类（原来的 factor 在这一级之下）
 */
public abstract class ParserBase {
    private final List<Token> toks;
    private int pos = 0;

    protected ParserBase(List<Token> toks) { this.toks = toks; }

    // ---------------- token 工具 ----------------
    protected Token peek(int k) { return toks.get(Math.min(pos + k, toks.size() - 1)); }
    protected Token peek() { return peek(0); }
    protected boolean at(String op) { return peek().is(op); }
    protected boolean atAny(String... ops) {
        for (String op : ops) if (at(op)) return true;
        return false;
    }
    protected Token advance() {
        Token t = peek();
        if (t.kind() != Token.Kind.END) pos++;
        return t;
    }
    protected void expect(String op) {
        if (!at(op)) throw new ParseError("expected '" + op + "' but got '" + peek() + "'");
        advance();
    }

    /** 解析一个完整的表达式，并要求后面没有多余的 token */
    public Expr parse() {
        Expr e = expression();
        if (peek().kind() != Token.Kind.END) throw new ParseError("unexpected '" + peek() + "'");
        return e;
    }

    // ---------------- 第 15 级：逗号 ----------------
    /** expression = assignment { "," assignment } */
    public Expr expression() {
        Expr left = assignment();
        while (at(",")) {
            advance();
            left = new Binary(",", left, assignment());
        }
        return left;
    }

    // ---------------- 第 14 级：赋值（右结合） ----------------
    static final Set<String> ASSIGN_OPS = Set.of("=", "+=", "-=", "*=", "/=", "%=", "<<=", ">>=", "&=", "^=", "|=");

    /**
     * assignment = conditional [ assignOp assignment ]
     * 右边递归调用自己 => a = b = c 是 a = (b = c)
     * 左边必须"能被赋值"（左值），所以 1 = x、a + b = c 都在这里报错。
     */
    protected Expr assignment() {
        Expr left = conditional();
        if (ASSIGN_OPS.contains(peek().text()) && peek().kind() == Token.Kind.OP) {
            String op = advance().text();
            if (!isLvalue(left)) throw new ParseError("left side of '" + op + "' is not assignable: " + left.show());
            return new Assign(op, left, assignment());
        }
        return left;
    }

    /** 左值：代表一块内存、能出现在 = 左边的表达式 */
    static boolean isLvalue(Expr e) {
        return e instanceof Var || e instanceof Index || e instanceof Member
                || (e instanceof Prefix p && p.op.equals("*"));
    }

    // ---------------- 第 13 级：条件（右结合） ----------------
    /**
     * conditional = logicalOr [ "?" expression ":" conditional ]
     * 中间可以是任意表达式（连逗号都行），右边递归调用自己 => a ? b : c ? d : e 是 a ? b : (c ? d : e)
     */
    protected Expr conditional() {
        Expr cond = logicalOr();
        if (at("?")) {
            advance();
            Expr then = expression();
            expect(":");
            return new Cond(cond, then, conditional());
        }
        return cond;
    }

    // ---------------- 第 12 ~ 3 级：二元运算，子类实现 ----------------
    protected abstract Expr logicalOr();

    // ---------------- 第 2 级：类型转换和前缀一元（右结合） ----------------
    protected boolean atType(int k) { return peek(k).is("int") || peek(k).is("char"); }

    /** type = ("int" | "char") { "*" } */
    protected String type() {
        if (!atType(0)) throw new ParseError("expected a type but got '" + peek() + "'");
        StringBuilder t = new StringBuilder(advance().text());
        while (at("*")) { advance(); t.append('*'); }
        return t.toString();
    }

    /**
     * cast = "(" type ")" cast | unary
     * 看到 "(" 时要再往后看一个 token：是类型就是类型转换 (int)x，否则是括号表达式 (a+b)
     */
    protected Expr cast() {
        if (at("(") && atType(1)) {
            advance();
            String t = type();
            expect(")");
            return new Cast(t, cast());
        }
        return unary();
    }

    /**
     * unary = ("++" | "--") unary
     *       | ("+" | "-" | "!" | "~" | "*" | "&") cast
     *       | "sizeof" "(" type ")" | "sizeof" unary
     *       | postfix
     * 前缀运算符递归调用自己 => - - x 是 -(-x)，右结合
     */
    protected Expr unary() {
        if (atAny("++", "--")) {
            String op = advance().text();
            Expr operand = unary();
            if (!isLvalue(operand)) throw new ParseError("operand of prefix '" + op + "' is not assignable");
            return new Prefix(op, operand);
        }
        if (atAny("+", "-", "!", "~", "*", "&")) {
            String op = advance().text();
            return new Prefix(op, cast());
        }
        if (at("sizeof")) {
            advance();
            if (at("(") && atType(1)) {
                advance();
                String t = type();
                expect(")");
                return new SizeofType(t);
            }
            return new Prefix("sizeof", unary());
        }
        return postfix();
    }

    // ---------------- 第 1 级：后缀（左结合） ----------------
    /**
     * postfix = primary { "[" expression "]" | "(" [ args ] ")" | "." ID | "->" ID | "++" | "--" }
     * 用循环 => a[1](2).x 是 ((a[1])(2)).x，左结合
     */
    protected Expr postfix() {
        Expr e = primary();
        while (true) {
            if (at("[")) {
                advance();
                Expr idx = expression();
                expect("]");
                e = new Index(e, idx);
            } else if (at("(")) {
                advance();
                List<Expr> args = new ArrayList<>();
                if (!at(")")) {
                    args.add(assignment());              // 实参用 assignment 而不是 expression：逗号在这里是分隔符
                    while (at(",")) { advance(); args.add(assignment()); }
                }
                expect(")");
                e = new Call(e, args);
            } else if (atAny(".", "->")) {
                String op = advance().text();
                if (peek().kind() != Token.Kind.ID) throw new ParseError("expected field name after '" + op + "'");
                e = new Member(op, e, advance().text());
            } else if (atAny("++", "--")) {
                String op = advance().text();
                if (!isLvalue(e)) throw new ParseError("operand of postfix '" + op + "' is not assignable");
                e = new Postfix(op, e);
            } else {
                return e;
            }
        }
    }

    // ---------------- 基本项：原来的 factor ----------------
    /** primary = NUM | ID | "(" expression ")" */
    protected Expr primary() {
        Token t = peek();
        if (t.kind() == Token.Kind.NUM) { advance(); return new Num(Integer.parseInt(t.text())); }
        if (t.kind() == Token.Kind.ID) { advance(); return new Var(t.text()); }
        if (at("(")) {
            advance();
            Expr e = expression();                       // 从最底层绕回最顶层：嵌套的来源
            expect(")");
            return e;
        }
        throw new ParseError("expected a number, a name or '(' but got '" + t + "'");
    }
}
