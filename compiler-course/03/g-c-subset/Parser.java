import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 语法分析：3E 的程序/函数/块/声明 + 控制流语句 + f-operators 的全部运算符。
 *
 *   program     = { function }
 *   function    = ("int" | "void") ID "(" [ "int" ID { "," "int" ID } ] ")" block
 *   block       = "{" { declaration | statement } "}"
 *   declaration = "int" declarator { "," declarator } ";"        declarator = ID [ "=" assignment ]
 *   statement   = block
 *               | "if" "(" expression ")" statement [ "else" statement ]
 *               | "while" "(" expression ")" statement
 *               | "do" statement "while" "(" expression ")" ";"
 *               | "for" "(" [ declaration-or-expression ] ";" [ expression ] ";" [ expression ] ")" statement
 *               | "break" ";" | "continue" ";" | "return" [ expression ] ";"
 *               | [ expression ] ";"
 *
 * 表达式部分和 f-operators 一样：逗号、赋值、条件三层各一个方法，
 * 中间 10 层二元运算用优先级爬升（一张表 + 一个方法），然后是 cast / unary / postfix / primary。
 */
public class Parser {
    private final List<Token> toks;
    private int pos = 0;

    public Parser(List<Token> toks) { this.toks = toks; }

    // ---------------- token 工具 ----------------
    private Token peek(int k) { return toks.get(Math.min(pos + k, toks.size() - 1)); }
    private Token peek() { return peek(0); }
    private boolean at(String s) { return peek().is(s); }
    private boolean atAny(String... ss) {
        for (String s : ss) if (at(s)) return true;
        return false;
    }
    private Token advance() {
        Token t = peek();
        if (t.kind() != Token.Kind.END) pos++;
        return t;
    }
    private Token expect(String s) {
        if (!at(s)) throw new CompileError(peek().line(), "expected '" + s + "' but got '" + peek() + "'");
        return advance();
    }
    private Token expectId() {
        if (peek().kind() != Token.Kind.ID) throw new CompileError(peek().line(), "expected a name but got '" + peek() + "'");
        return advance();
    }

    // ======================= 程序和函数 =======================
    public Program program() {
        Program p = new Program();
        while (peek().kind() != Token.Kind.END) p.functions.add(function());
        return p;
    }

    private Function function() {
        Function f = new Function();
        f.line = peek().line();
        if (!atAny("int", "void")) throw new CompileError(peek().line(), "expected 'int' or 'void' at start of function");
        f.returnType = advance().text();
        f.name = expectId().text();
        expect("(");
        if (!at(")")) {
            f.params.add(param());
            while (at(",")) {
                advance();
                f.params.add(param());
            }
        }
        expect(")");
        f.body = block();
        return f;
    }

    private Param param() {
        expect("int");
        Token id = expectId();
        Param p = new Param();
        p.name = id.text();
        p.line = id.line();
        return p;
    }

    // ======================= 语句 =======================
    private BlockStmt block() {
        BlockStmt b = new BlockStmt();
        b.line = expect("{").line();
        while (!at("}") && peek().kind() != Token.Kind.END) {
            b.stmts.add(at("int") ? declaration() : statement());
        }
        expect("}");
        return b;
    }

    /** declaration = "int" declarator { "," declarator } ";" —— 这里的逗号是分隔符，不是逗号运算符 */
    private DeclStmt declaration() {
        DeclStmt d = new DeclStmt();
        d.line = expect("int").line();
        d.vars.add(declarator());
        while (at(",")) {
            advance();
            d.vars.add(declarator());
        }
        expect(";");
        return d;
    }

    private Declarator declarator() {
        Declarator v = new Declarator();
        Token id = expectId();
        v.name = id.text();
        v.line = id.line();
        if (at("=")) {
            advance();
            v.init = assignment();            // 用 assignment 而不是 expression：int a = 1, b = 2; 里的逗号不能被吃掉
        }
        return v;
    }

    private Stmt statement() {
        int line = peek().line();
        if (at("{")) return block();
        if (at("if")) {
            advance();
            IfStmt s = new IfStmt();
            s.line = line;
            s.cond = parenExpr();
            s.then = statement();
            if (at("else")) {                 // else 和最近的 if 配对：因为内层的 if 先看到 else
                advance();
                s.otherwise = statement();
            }
            return s;
        }
        if (at("while")) {
            advance();
            WhileStmt s = new WhileStmt();
            s.line = line;
            s.cond = parenExpr();
            s.body = statement();
            return s;
        }
        if (at("do")) {
            advance();
            DoWhileStmt s = new DoWhileStmt();
            s.line = line;
            s.body = statement();
            expect("while");
            s.cond = parenExpr();
            expect(";");
            return s;
        }
        if (at("for")) {
            advance();
            ForStmt s = new ForStmt();
            s.line = line;
            expect("(");
            if (at("int")) {
                s.init = declaration();       // declaration 自己吃掉 ;
            } else {
                if (!at(";")) {
                    ExprStmt init = new ExprStmt();
                    init.line = peek().line();
                    init.expr = expression();
                    s.init = init;
                }
                expect(";");
            }
            if (!at(";")) s.cond = expression();
            expect(";");
            if (!at(")")) s.step = expression();
            expect(")");
            s.body = statement();
            return s;
        }
        if (at("break") || at("continue")) {
            Stmt s = advance().text().equals("break") ? new BreakStmt() : new ContinueStmt();
            s.line = line;
            expect(";");
            return s;
        }
        if (at("return")) {
            advance();
            ReturnStmt s = new ReturnStmt();
            s.line = line;
            if (!at(";")) s.value = expression();
            expect(";");
            return s;
        }
        ExprStmt s = new ExprStmt();
        s.line = line;
        if (!at(";")) s.expr = expression();
        expect(";");
        return s;
    }

    private Expr parenExpr() {
        expect("(");
        Expr e = expression();
        expect(")");
        return e;
    }

    // ======================= 表达式 =======================
    private <T extends Expr> T node(T e, int line) {
        e.line = line;
        return e;
    }

    /** 15: expression = assignment { "," assignment } */
    private Expr expression() {
        Expr left = assignment();
        while (at(",")) {
            Binary b = node(new Binary(), advance().line());
            b.op = ",";
            b.left = left;
            b.right = assignment();
            left = b;
        }
        return left;
    }

    static final Set<String> ASSIGN_OPS = Set.of("=", "+=", "-=", "*=", "/=", "%=", "<<=", ">>=", "&=", "^=", "|=");

    /** 14: assignment = conditional [ assignOp assignment ]   右结合，左边必须是左值 */
    private Expr assignment() {
        Expr left = conditional();
        if (peek().kind() == Token.Kind.OP && ASSIGN_OPS.contains(peek().text())) {
            Token op = advance();
            if (!isLvalue(left)) throw new CompileError(op.line(), "left side of '" + op.text() + "' is not assignable: " + left.show());
            Assign a = node(new Assign(), op.line());
            a.op = op.text();
            a.target = left;
            a.value = assignment();
            return a;
        }
        return left;
    }

    static boolean isLvalue(Expr e) {
        return e instanceof Var || e instanceof Unsupported || (e instanceof Prefix p && p.op.equals("*"));
    }

    /** 13: conditional = logicalOr [ "?" expression ":" conditional ]   右结合 */
    private Expr conditional() {
        Expr c = binary(1);
        if (at("?")) {
            Cond e = node(new Cond(), advance().line());
            e.cond = c;
            e.then = expression();
            expect(":");
            e.otherwise = conditional();
            return e;
        }
        return c;
    }

    /** 12 ~ 3：优先级爬升，数字越大越紧 */
    static final Map<String, Integer> PREC = Map.ofEntries(
            Map.entry("||", 1), Map.entry("&&", 2), Map.entry("|", 3), Map.entry("^", 4), Map.entry("&", 5),
            Map.entry("==", 6), Map.entry("!=", 6),
            Map.entry("<", 7), Map.entry(">", 7), Map.entry("<=", 7), Map.entry(">=", 7),
            Map.entry("<<", 8), Map.entry(">>", 8),
            Map.entry("+", 9), Map.entry("-", 9),
            Map.entry("*", 10), Map.entry("/", 10), Map.entry("%", 10));

    private int prec(Token t) { return t.kind() == Token.Kind.OP ? PREC.getOrDefault(t.text(), 0) : 0; }

    private Expr binary(int minPrec) {
        Expr left = cast();
        while (prec(peek()) > 0 && prec(peek()) >= minPrec) {
            Token op = advance();
            Binary b = node(new Binary(), op.line());
            b.op = op.text();
            b.left = left;
            b.right = binary(PREC.get(op.text()) + 1);
            left = b;
        }
        return left;
    }

    private boolean atType(int k) { return peek(k).is("int") || peek(k).is("char"); }

    private String type() {
        StringBuilder t = new StringBuilder(advance().text());
        while (at("*")) { advance(); t.append('*'); }
        return t.toString();
    }

    /** 2: cast = "(" type ")" cast | unary */
    private Expr cast() {
        if (at("(") && atType(1)) {
            Cast c = node(new Cast(), advance().line());
            c.type = type();
            expect(")");
            c.operand = cast();
            return c;
        }
        return unary();
    }

    /** 2: 前缀一元运算，右结合 */
    private Expr unary() {
        int line = peek().line();
        if (atAny("++", "--")) {
            Prefix p = node(new Prefix(), line);
            p.op = advance().text();
            p.operand = unary();
            if (!isLvalue(p.operand)) throw new CompileError(line, "operand of prefix '" + p.op + "' is not assignable");
            return p;
        }
        if (atAny("+", "-", "!", "~", "*", "&")) {
            Prefix p = node(new Prefix(), line);
            p.op = advance().text();
            p.operand = cast();
            return p;
        }
        if (at("sizeof")) {
            advance();
            if (at("(") && atType(1)) {
                advance();
                SizeofType s = node(new SizeofType(), line);
                s.type = type();
                expect(")");
                return s;
            }
            Prefix p = node(new Prefix(), line);
            p.op = "sizeof";
            p.operand = unary();
            return p;
        }
        return postfix();
    }

    /** 1: 后缀，左结合 */
    private Expr postfix() {
        Expr e = primary();
        while (true) {
            int line = peek().line();
            if (at("(")) {
                if (!(e instanceof Var v)) throw new CompileError(line, "only a function name can be called");
                advance();
                Call c = node(new Call(), line);
                c.callee = v.name;
                if (!at(")")) {
                    c.args.add(assignment());
                    while (at(",")) { advance(); c.args.add(assignment()); }
                }
                expect(")");
                e = c;
            } else if (at("[")) {
                advance();
                Expr idx = expression();
                expect("]");
                Unsupported u = node(new Unsupported(), line);
                u.what = "array index";
                u.text = "(" + e.show() + "[" + idx.show() + "])";
                e = u;
            } else if (atAny(".", "->")) {
                String op = advance().text();
                Unsupported u = node(new Unsupported(), line);
                u.what = "struct member '" + op + "'";
                u.text = "(" + e.show() + op + expectId().text() + ")";
                e = u;
            } else if (atAny("++", "--")) {
                if (!isLvalue(e)) throw new CompileError(line, "operand of postfix '" + peek() + "' is not assignable");
                Postfix p = node(new Postfix(), line);
                p.op = advance().text();
                p.operand = e;
                e = p;
            } else {
                return e;
            }
        }
    }

    /** primary = NUM | ID | "(" expression ")" */
    private Expr primary() {
        Token t = peek();
        if (t.kind() == Token.Kind.NUM) {
            advance();
            Num n = node(new Num(), t.line());
            try {
                n.value = Integer.parseInt(t.text());
            } catch (NumberFormatException ex) {
                throw new CompileError(t.line(), "number too large: " + t.text());
            }
            return n;
        }
        if (t.kind() == Token.Kind.ID) {
            advance();
            Var v = node(new Var(), t.line());
            v.name = t.text();
            return v;
        }
        if (at("(")) {
            advance();
            Expr e = expression();
            expect(")");
            return e;
        }
        throw new CompileError(t.line(), "expected a number, a name or '(' but got '" + t + "'");
    }
}
