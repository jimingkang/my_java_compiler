import java.util.Map;

/**
 * 第 6 章：一个手写的（if-else 驱动的）词法分析器，建立在第 5 章的 Input 之上。
 *
 * 这种写法直观，但每加一类 token 都要改代码，规则之间的冲突（最长匹配、优先级）
 * 也要靠人去保证。下一章开始用"有限状态机"来系统地描述识别过程，
 * 再往后（第 8–21 章）就能从正则表达式自动生成状态机。
 */
public class Lexer {
    private static final Map<String, Token> KEYWORDS = Map.of(
            "if", Token.IF, "else", Token.ELSE, "while", Token.WHILE, "for", Token.FOR,
            "return", Token.RETURN, "int", Token.INT, "float", Token.FLOAT, "void", Token.VOID);

    private final Input in;

    public Lexer(Input in) { this.in = in; }

    public String text() { return in.text(); }
    public int lineno() { return in.lineno(); }

    public Token next() {
        skipSpacesAndComments();
        if (in.lookahead(1) == Input.EOF) return Token.EOF;

        in.markStart();
        int c = in.advance();
        Token t;
        if (Character.isLetter(c) || c == '_') {
            while (Character.isLetterOrDigit(in.lookahead(1)) || in.lookahead(1) == '_') in.advance();
            in.markEnd();
            t = KEYWORDS.getOrDefault(in.text(), Token.ID);   // 先当标识符识别，再查关键字表
        } else if (Character.isDigit(c)) {
            while (Character.isDigit(in.lookahead(1))) in.advance();
            in.markEnd();
            t = Token.NUMBER;
        } else if (c == '"') {
            while (in.lookahead(1) != '"' && in.lookahead(1) != '\n' && in.lookahead(1) != Input.EOF) in.advance();
            if (in.lookahead(1) == '"') { in.advance(); t = Token.STRING; } else t = Token.UNKNOWN;
            in.markEnd();
        } else {
            t = operator(c);
            in.markEnd();
        }
        return t;
    }

    /** 运算符：需要向前看一个字符来实现最长匹配 */
    private Token operator(int c) {
        switch (c) {
            case '+': return Token.PLUS;
            case '-': return Token.MINUS;
            case '*': return Token.STAR;
            case '/': return Token.SLASH;
            case '(': return Token.LP;
            case ')': return Token.RP;
            case '{': return Token.LC;
            case '}': return Token.RC;
            case ';': return Token.SEMI;
            case ',': return Token.COMMA;
            case '=': return twoChar('=', Token.EQ, Token.ASSIGN);
            case '<': return twoChar('=', Token.LE, Token.LT);
            case '>': return twoChar('=', Token.GE, Token.GT);
            case '!': return twoChar('=', Token.NE, Token.UNKNOWN);
            default:  return Token.UNKNOWN;
        }
    }

    private Token twoChar(int second, Token ifMatch, Token otherwise) {
        if (in.lookahead(1) == second) { in.advance(); return ifMatch; }
        return otherwise;
    }

    private void skipSpacesAndComments() {
        while (true) {
            int c = in.lookahead(1);
            if (c != Input.EOF && Character.isWhitespace(c)) {
                in.advance();
            } else if (c == '/' && in.lookahead(2) == '/') {           // 行注释
                while (in.lookahead(1) != '\n' && in.lookahead(1) != Input.EOF) in.advance();
            } else if (c == '/' && in.lookahead(2) == '*') {           // 块注释
                in.advance(); in.advance();
                while (in.lookahead(1) != Input.EOF && !(in.lookahead(1) == '*' && in.lookahead(2) == '/')) in.advance();
                if (in.lookahead(1) != Input.EOF) { in.advance(); in.advance(); }
            } else {
                return;
            }
        }
    }
}
