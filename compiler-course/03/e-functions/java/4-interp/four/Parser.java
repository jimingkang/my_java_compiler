package four;







/**
 * 第 3E-2 步：在递归下降的同时构建 AST。
 * 和第 3 章 d-ir 的做法一样：每个方法返回一个值——那时返回临时变量名，这里返回 AST 节点。
 */
public class Parser {
    private final TokenStream ts;

    public Parser(TokenStream ts) { this.ts = ts; }

    /** program = { function } EOF */
    public Program program() {
        Program p = new Program();
        while (!ts.at(Tok.END)) p.functions.add(function());
        return p;
    }

    /** function = type IDENT "(" [ params ] ")" block */
    private Function function() {
        Function f = new Function();
        f.line = ts.peek().line();
        if (ts.at(Tok.INT)) f.returnType = Type.INT;
        else if (ts.at(Tok.VOID)) f.returnType = Type.VOID;
        else throw new CompileError(ts.peek().line(), "expected 'int' or 'void' at start of function");
        ts.advance();
        f.name = ts.expect(Tok.IDENT).text();
        ts.expect(Tok.LPAREN);
        if (!ts.at(Tok.RPAREN)) {                  // params = "int" IDENT { "," "int" IDENT }
            param(f);
            while (ts.at(Tok.COMMA)) {
                ts.advance();
                param(f);
            }
        }
        ts.expect(Tok.RPAREN);
        f.body = block();
        return f;
    }

    private void param(Function f) {
        ts.expect(Tok.INT);
        Token id = ts.expect(Tok.IDENT);
        f.params.add(new Param(id.text(), id.line()));
    }

    /** block = "{" { statement } "}" */
    private BlockStmt block() {
        BlockStmt b = new BlockStmt();
        b.line = ts.expect(Tok.LBRACE).line();
        while (!ts.at(Tok.RBRACE) && !ts.at(Tok.END)) b.stmts.add(statement());
        ts.expect(Tok.RBRACE);
        return b;
    }

    /** statement = declaration | "return" [ expression ] ";" | block | expression ";" */
    private Stmt statement() {
        if (ts.at(Tok.INT)) {                      // declaration = "int" IDENT [ "=" expression ] ";"
            DeclStmt d = new DeclStmt();
            d.line = ts.advance().line();
            d.name = ts.expect(Tok.IDENT).text();
            if (ts.at(Tok.ASSIGN)) {
                ts.advance();
                d.init = expression();
            }
            ts.expect(Tok.SEMI);
            return d;
        }
        if (ts.at(Tok.LBRACE)) return block();
        if (ts.at(Tok.RETURN)) {
            ReturnStmt r = new ReturnStmt();
            r.line = ts.advance().line();
            if (!ts.at(Tok.SEMI)) r.value = expression();
            ts.expect(Tok.SEMI);
            return r;
        }
        ExprStmt s = new ExprStmt();
        s.line = ts.peek().line();
        s.expr = expression();
        ts.expect(Tok.SEMI);
        return s;
    }

    /** expression = assignment */
    private Expr expression() { return assignment(); }

    /** assignment = IDENT "=" assignment | additive     （向前看 2 个 token） */
    private Expr assignment() {
        if (ts.at(Tok.IDENT) && ts.at(Tok.ASSIGN, 1)) {
            AssignExpr a = new AssignExpr();
            a.line = ts.peek().line();
            a.name = ts.advance().text();
            ts.advance();                          // =
            a.value = assignment();                // 递归在右边 => 右结合
            return a;
        }
        return additive();
    }

    /** additive = term { ("+" | "-") term }        循环在左边 => 左结合 */
    private Expr additive() {
        Expr left = term();
        while (ts.at(Tok.PLUS) || ts.at(Tok.MINUS)) {
            BinaryExpr b = new BinaryExpr();
            b.line = ts.peek().line();
            b.op = ts.advance().text().charAt(0);
            b.lhs = left;
            b.rhs = term();
            left = b;
        }
        return left;
    }

    /** term = unary { ("*" | "/") unary } */
    private Expr term() {
        Expr left = unary();
        while (ts.at(Tok.STAR) || ts.at(Tok.SLASH)) {
            BinaryExpr b = new BinaryExpr();
            b.line = ts.peek().line();
            b.op = ts.advance().text().charAt(0);
            b.lhs = left;
            b.rhs = unary();
            left = b;
        }
        return left;
    }

    /** unary = "-" unary | primary */
    private Expr unary() {
        if (ts.at(Tok.MINUS)) {
            UnaryExpr u = new UnaryExpr();
            u.line = ts.advance().line();
            u.operand = unary();
            return u;
        }
        return primary();
    }

    /** primary = NUMBER | IDENT | IDENT "(" [ args ] ")" | "(" expression ")" */
    private Expr primary() {
        if (ts.at(Tok.NUMBER)) {
            NumberExpr n = new NumberExpr();
            n.line = ts.peek().line();
            n.value = Integer.parseInt(ts.advance().text());
            return n;
        }
        if (ts.at(Tok.IDENT)) {
            if (ts.at(Tok.LPAREN, 1)) {            // 函数调用
                CallExpr c = new CallExpr();
                c.line = ts.peek().line();
                c.callee = ts.advance().text();
                ts.advance();                      // (
                if (!ts.at(Tok.RPAREN)) {
                    c.args.add(expression());
                    while (ts.at(Tok.COMMA)) {
                        ts.advance();
                        c.args.add(expression());
                    }
                }
                ts.expect(Tok.RPAREN);
                return c;
            }
            VarExpr v = new VarExpr();
            v.line = ts.peek().line();
            v.name = ts.advance().text();
            return v;
        }
        if (ts.at(Tok.LPAREN)) {
            ts.advance();
            Expr e = expression();
            ts.expect(Tok.RPAREN);
            return e;                              // 括号不产生节点
        }
        throw new CompileError(ts.peek().line(),
                "expected number, variable, call or '(' but got '" + TokenStream.show(ts.peek()) + "'");
    }
}
