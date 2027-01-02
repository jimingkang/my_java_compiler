/**
 * 第 3 章 b：基本六条规则的递归下降语法分析（只判断语句是否合法，不生成代码）。
 *
 * 原始文法 expression -> expression + term 是左递归的，递归下降会无限递归，
 * 所以改写成下面六条规则（消除左递归）：
 *
 *   1. statements  -> expression ; | expression ; statements
 *   2. expression  -> term expression'
 *   3. expression' -> + term expression' | 空
 *   4. term        -> factor term'
 *   5. term'       -> * factor term' | 空
 *   6. factor      -> NUM_OR_ID | ( expression )
 *
 * 每条规则对应一个方法，方法之间互相递归调用，这就是"递归下降"。
 * 与参考仓库相比修掉了：合法时多次打印 "legal"、出错后继续往下走。
 */
public class BasicParser {
    private final BLexer lexer;
    private boolean legal = true;

    public BasicParser(BLexer lexer) { this.lexer = lexer; }

    public boolean isLegal() { return legal; }

    private void error(String msg) {
        if (legal) System.out.println("line " + lexer.lineno + ": " + msg + " (near '" + lexer.text + "')");
        legal = false;
    }

    /** 规则 1: statements -> expression ; | expression ; statements */
    public void statements() {
        expression();
        if (!legal) return;
        if (lexer.match(BLexer.SEMI)) {
            lexer.advance();
        } else {
            error("missing ';'");
            return;
        }
        if (!lexer.match(BLexer.EOF)) statements();   // 分号后还有内容，按右边那条规则继续
    }

    /** 规则 2: expression -> term expression' */
    private void expression() {
        term();
        exprPrime();
    }

    /** 规则 3: expression' -> + term expression' | 空 */
    private void exprPrime() {
        if (!legal) return;
        if (lexer.match(BLexer.PLUS)) {
            lexer.advance();
            term();
            exprPrime();
        } else if (lexer.match(BLexer.UNKNOWN_SYMBOL)) {
            error("unknown symbol");
        }
        // 否则就是"空"：什么也不读，直接返回
    }

    /** 规则 4: term -> factor term' */
    private void term() {
        factor();
        termPrime();
    }

    /** 规则 5: term' -> * factor term' | 空 */
    private void termPrime() {
        if (!legal) return;
        if (lexer.match(BLexer.TIMES)) {
            lexer.advance();
            factor();
            termPrime();
        }
    }

    /** 规则 6: factor -> NUM_OR_ID | ( expression ) */
    private void factor() {
        if (!legal) return;
        if (lexer.match(BLexer.NUM_OR_ID)) {
            lexer.advance();
        } else if (lexer.match(BLexer.LP)) {
            lexer.advance();
            expression();
            if (!legal) return;
            if (lexer.match(BLexer.RP)) lexer.advance();
            else error("missing ')'");
        } else {
            error("expected number, identifier or '('");
        }
    }
}
