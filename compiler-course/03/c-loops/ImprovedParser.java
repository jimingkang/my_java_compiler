/**
 * 第 3 章 c：语法解析改进——把尾递归改写成循环。
 *
 * 观察 b-recursive 里的规则 3 和规则 5：
 *   expression' -> + term expression' | 空
 * 方法的最后一步是调用自己（尾递归），可以直接展开成 while 循环，
 * 于是 expression' 和 term' 两个方法被合并进 expression 和 term：
 *
 *   statements -> ( expression ; )*
 *   expression -> term ( + term )*
 *   term       -> factor ( * factor )*
 *   factor     -> NUM_OR_ID | ( expression )
 *
 * 少了一半的方法和递归深度，识别能力完全一样。
 */
public class ImprovedParser {
    private final Lexer lexer;
    private boolean legal = true;

    public ImprovedParser(Lexer lexer) { this.lexer = lexer; }

    public boolean isLegal() { return legal; }

    private void error(String msg) {
        if (legal) System.out.println("line " + lexer.lineno + ": " + msg + " (near '" + lexer.text + "')");
        legal = false;
    }

    public void statements() {
        while (legal && !lexer.match(Lexer.EOF)) {
            expression();
            if (!legal) return;
            if (lexer.match(Lexer.SEMI)) lexer.advance();
            else error("missing ';'");
        }
    }

    private void expression() {
        term();
        while (legal && lexer.match(Lexer.PLUS)) {
            lexer.advance();
            term();
        }
        if (legal && lexer.match(Lexer.UNKNOWN_SYMBOL)) error("unknown symbol");
    }

    private void term() {
        factor();
        while (legal && lexer.match(Lexer.TIMES)) {
            lexer.advance();
            factor();
        }
    }

    private void factor() {
        if (!legal) return;
        if (lexer.match(Lexer.NUM_OR_ID)) {
            lexer.advance();
        } else if (lexer.match(Lexer.LP)) {
            lexer.advance();
            expression();
            if (!legal) return;
            if (lexer.match(Lexer.RP)) lexer.advance();
            else error("missing ')'");
        } else {
            error("expected number, identifier or '('");
        }
    }
}
