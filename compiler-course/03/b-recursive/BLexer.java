/**
 * 词法分析器（修正版）：把字符流切成 token 流。
 * 与原仓库相比：一次性读入全部源码、用下标 pos 扫描（不再反复 substring），
 * 修掉了"跳过空白后漏字符""行尾标识符越界""输入读完后重复读取"三个 bug。
 */
public class BLexer {
    public static final int EOF = 0, SEMI = 1, PLUS = 2, TIMES = 3, LP = 4, RP = 5,
            NUM_OR_ID = 6, UNKNOWN_SYMBOL = 7;

    private final String src;
    private int pos = 0;
    public int lookAhead = -1;   // 当前 token 的类别
    public String text = "";     // 当前 token 的原文（symbol / lexeme）
    public int lineno = 1;

    public BLexer(String src) { this.src = src; }

    /** 读出下一个 token，更新 lookAhead 和 text */
    private int lex() {
        while (pos < src.length()) {
            char c = src.charAt(pos);
            if (c == '\n') { lineno++; pos++; continue; }
            if (Character.isWhitespace(c)) { pos++; continue; }
            int start = pos;
            switch (c) {
                case ';': pos++; text = ";"; return SEMI;
                case '+': pos++; text = "+"; return PLUS;
                case '*': pos++; text = "*"; return TIMES;
                case '(': pos++; text = "("; return LP;
                case ')': pos++; text = ")"; return RP;
                default:
                    if (Character.isLetterOrDigit(c)) {
                        while (pos < src.length() && Character.isLetterOrDigit(src.charAt(pos))) pos++;
                        text = src.substring(start, pos);
                        return NUM_OR_ID;
                    }
                    pos++; text = String.valueOf(c);
                    return UNKNOWN_SYMBOL;
            }
        }
        text = "";
        return EOF;
    }

    public void advance() { lookAhead = lex(); }

    public boolean match(int token) {
        if (lookAhead == -1) lookAhead = lex();
        return lookAhead == token;
    }

    public static String name(int t) {
        return new String[]{"EOF", "SEMI", "PLUS", "TIMES", "LP", "RP", "NUM_OR_ID", "UNKNOWN_SYMBOL"}[t];
    }

    /** 只跑词法分析，打印 token 流 */
    public void dump() {
        while (!match(EOF)) {
            System.out.println("Token: " + name(lookAhead) + ", Symbol: " + text);
            advance();
        }
    }
}
