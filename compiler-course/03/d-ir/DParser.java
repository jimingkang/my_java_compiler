import java.util.ArrayList;
import java.util.List;

/**
 * 递归下降语法分析器 + 语法制导翻译（生成三地址码）。
 *
 * 文法（已消除左递归）：
 *   statements  -> expression ; statements | 空(EOF)
 *   expression  -> term expr'
 *   expr'       -> + term expr' | 空
 *   term        -> factor term'
 *   term'       -> * factor term' | 空
 *   factor      -> NUM_OR_ID | ( expression )
 *
 * 每个非终结符对应一个方法；每个方法返回"保存结果的临时变量名"，
 * 这就是在语法分析的同时完成翻译（syntax-directed translation）。
 */
public class DParser {
    private final DLexer lexer;
    private final List<String> errors = new ArrayList<>();
    private final List<String> code = new ArrayList<>();
    private int tempCount = 0;

    public DParser(DLexer lexer) { this.lexer = lexer; }

    public List<String> errors() { return errors; }
    public List<String> code() { return code; }

    private String newTemp() { return "t" + (tempCount++); }

    private void error(String msg) {
        errors.add("line " + lexer.lineno + ": " + msg + " (near '" + lexer.text + "')");
    }

    /** statements -> expression ; statements | 空 */
    public void statements() {
        while (!lexer.match(DLexer.EOF)) {
            tempCount = 0;                       // 每条语句重新分配临时变量
            String r = expression();
            code.add("print " + r);
            if (lexer.match(DLexer.SEMI)) {
                lexer.advance();
            } else {
                error("missing ';'");
                // 简单的错误恢复（panic mode）：跳到下一个分号
                while (!lexer.match(DLexer.EOF) && !lexer.match(DLexer.SEMI)) lexer.advance();
                if (lexer.match(DLexer.SEMI)) lexer.advance();
            }
        }
    }

    /** expression -> term expr' ；expr' -> + term expr' | 空（尾递归改写成循环） */
    private String expression() {
        String left = term();
        while (lexer.match(DLexer.PLUS)) {
            lexer.advance();
            String right = term();
            String t = newTemp();
            code.add(t + " = " + left + " + " + right);
            left = t;
        }
        return left;
    }

    /** term -> factor term' ；term' -> * factor term' | 空 */
    private String term() {
        String left = factor();
        while (lexer.match(DLexer.TIMES)) {
            lexer.advance();
            String right = factor();
            String t = newTemp();
            code.add(t + " = " + left + " * " + right);
            left = t;
        }
        return left;
    }

    /** factor -> NUM_OR_ID | ( expression ) */
    private String factor() {
        if (lexer.match(DLexer.NUM_OR_ID)) {
            String t = newTemp();
            code.add(t + " = " + lexer.text);
            lexer.advance();
            return t;
        }
        if (lexer.match(DLexer.LP)) {
            lexer.advance();
            String r = expression();
            if (lexer.match(DLexer.RP)) lexer.advance();
            else error("missing ')'");
            return r;
        }
        if (lexer.match(DLexer.UNKNOWN_SYMBOL)) {
            error("unknown symbol");
            lexer.advance();
        } else {
            error("expected number, identifier or '('");
        }
        return "?";
    }
}
