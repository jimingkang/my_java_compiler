package one;




/**
 * 第 3E-1 步：递归下降识别完整程序（只检查语法，不建树）。
 *
 * 和第 3 章的六条规则一样：EBNF 里每个非终结符对应一个方法；
 * { ... } 变成 while 循环，[ ... ] 变成 if，| 变成看 lookahead 选分支。
 */
public class Recognizer {
    private final TokenStream ts;
    private final boolean trace;
    private int depth = 0;

    public Recognizer(TokenStream ts, boolean trace) {
        this.ts = ts;
        this.trace = trace;
    }

    /** 打印"进入了哪条规则"，缩进表示调用深度——这就是语法分析树的形状 */
    private void enter(String rule) {
        if (trace) System.out.println("  ".repeat(depth) + rule + "   <next: " + TokenStream.show(ts.peek()) + ">");
        depth++;
    }

    private void leave() { depth--; }

    /** program = { function } EOF */
    public void program() {
        enter("program");
        while (!ts.at(Tok.END)) function();
        leave();
    }

    /** function = type IDENT "(" [ params ] ")" block */
    private void function() {
        enter("function");
        if (ts.at(Tok.INT) || ts.at(Tok.VOID)) ts.advance();
        else throw new CompileError(ts.peek().line(), "expected 'int' or 'void' at start of function");
        ts.expect(Tok.IDENT);
        ts.expect(Tok.LPAREN);
        if (!ts.at(Tok.RPAREN)) params();
        ts.expect(Tok.RPAREN);
        block();
        leave();
    }

    /** params = "int" IDENT { "," "int" IDENT } */
    private void params() {
        enter("params");
        ts.expect(Tok.INT);
        ts.expect(Tok.IDENT);
        while (ts.at(Tok.COMMA)) {
            ts.advance();
            ts.expect(Tok.INT);
            ts.expect(Tok.IDENT);
        }
        leave();
    }

    /** block = "{" { statement } "}" */
    private void block() {
        enter("block");
        ts.expect(Tok.LBRACE);
        while (!ts.at(Tok.RBRACE) && !ts.at(Tok.END)) statement();
        ts.expect(Tok.RBRACE);
        leave();
    }

    /** statement = declaration | "return" [ expression ] ";" | block | expression ";" */
    private void statement() {
        enter("statement");
        if (ts.at(Tok.INT)) {
            declaration();
        } else if (ts.at(Tok.LBRACE)) {
            block();
        } else if (ts.at(Tok.RETURN)) {
            ts.advance();
            if (!ts.at(Tok.SEMI)) expression();
            ts.expect(Tok.SEMI);
        } else {
            expression();
            ts.expect(Tok.SEMI);
        }
        leave();
    }

    /** declaration = "int" IDENT [ "=" expression ] ";" */
    private void declaration() {
        enter("declaration");
        ts.expect(Tok.INT);
        ts.expect(Tok.IDENT);
        if (ts.at(Tok.ASSIGN)) {
            ts.advance();
            expression();
        }
        ts.expect(Tok.SEMI);
        leave();
    }

    /** expression = assignment */
    private void expression() {
        enter("expression");
        assignment();
        leave();
    }

    /**
     * assignment = IDENT "=" assignment | additive
     * 两个分支都可能以 IDENT 开头，所以要向前看 2 个 token 才能决定（LL(2)）
     */
    private void assignment() {
        enter("assignment");
        if (ts.at(Tok.IDENT) && ts.at(Tok.ASSIGN, 1)) {
            ts.advance();
            ts.advance();
            assignment();
        } else {
            additive();
        }
        leave();
    }

    /** additive = term { ("+" | "-") term } */
    private void additive() {
        enter("additive");
        term();
        while (ts.at(Tok.PLUS) || ts.at(Tok.MINUS)) {
            ts.advance();
            term();
        }
        leave();
    }

    /** term = unary { ("*" | "/") unary } */
    private void term() {
        enter("term");
        unary();
        while (ts.at(Tok.STAR) || ts.at(Tok.SLASH)) {
            ts.advance();
            unary();
        }
        leave();
    }

    /** unary = "-" unary | primary */
    private void unary() {
        if (ts.at(Tok.MINUS)) {
            ts.advance();
            unary();
        } else {
            primary();
        }
    }

    /** primary = NUMBER | IDENT | IDENT "(" [ args ] ")" | "(" expression ")" */
    private void primary() {
        enter("primary");
        if (ts.at(Tok.NUMBER)) {
            ts.advance();
        } else if (ts.at(Tok.IDENT)) {
            ts.advance();
            if (ts.at(Tok.LPAREN)) {                     // 函数调用
                ts.advance();
                if (!ts.at(Tok.RPAREN)) {
                    expression();
                    while (ts.at(Tok.COMMA)) {
                        ts.advance();
                        expression();
                    }
                }
                ts.expect(Tok.RPAREN);
            }
        } else if (ts.at(Tok.LPAREN)) {
            ts.advance();
            expression();
            ts.expect(Tok.RPAREN);
        } else {
            throw new CompileError(ts.peek().line(),
                    "expected number, variable, call or '(' but got '" + TokenStream.show(ts.peek()) + "'");
        }
        leave();
    }
}
