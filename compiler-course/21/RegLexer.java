/**
 * 第 11 章：正则表达式的词法分析。
 *
 * 正则表达式本身也是一种"语言"，要先切成 token 再做语法分析（第 13–15 章）。
 * 特殊字符各自成为一种 token，其余都是普通字符 L：
 *
 *   .  ANY          ^  AT_BOL        $  AT_EOL
 *   [  CCL_START    ]  CCL_END       -  DASH
 *   (  OPEN_PAREN   )  CLOSE_PAREN   |  OR
 *   *  CLOSURE      +  PLUS_CLOSE    ?  OPTIONAL
 *
 * 还要处理：
 *   - 转义：\n \t \r \f \b \\ \. 等，\x41 十六进制，\101 八进制；转义后的字符一律是 L
 *   - 双引号：引号里的所有字符都是 L（"a+b" 匹配三个字符 a + b），引号本身不产生 token
 *   - DASH 只在 [...] 里有意义，在外面它就是普通字符
 */
public class RegLexer {
    public enum Token {
        EOS, ANY, AT_BOL, AT_EOL, CCL_END, CCL_START, CLOSE_PAREN, CLOSURE,
        DASH, L, OPEN_PAREN, OPTIONAL, OR, PLUS_CLOSE
    }

    private final String regex;
    private int pos = 0;
    private boolean inQuote = false;
    private boolean inCcl = false;

    private Token current;
    private int lexeme;          // 当前 token 对应的字符

    public RegLexer(String regex) {
        this.regex = regex;
        advance();
    }

    public Token token() { return current; }
    public int lexeme() { return lexeme; }
    public boolean match(Token t) { return current == t; }
    public String source() { return regex; }
    public int position() { return pos; }

    public Token advance() {
        // 跳过成对出现的引号
        while (pos < regex.length() && regex.charAt(pos) == '"') {
            inQuote = !inQuote;
            pos++;
        }
        if (pos >= regex.length()) {
            if (inQuote) throw new IllegalArgumentException("unterminated \" in " + regex);
            current = Token.EOS;
            lexeme = 0;
            return current;
        }

        char c = regex.charAt(pos);
        if (c == '\\') {
            pos++;
            lexeme = escape();
            current = Token.L;
            return current;
        }
        pos++;
        lexeme = c;
        if (inQuote) {
            current = Token.L;
        } else if (inCcl) {
            // 方括号里只有 ] 和 - 是特殊的（开头的 ^ 由语法分析器处理）
            if (c == ']') { current = Token.CCL_END; inCcl = false; }
            else if (c == '-') current = Token.DASH;
            else if (c == '^') current = Token.AT_BOL;
            else current = Token.L;
        } else {
            switch (c) {
                case '.': current = Token.ANY; break;
                case '^': current = Token.AT_BOL; break;
                case '$': current = Token.AT_EOL; break;
                case '[': current = Token.CCL_START; inCcl = true; break;
                case ']': current = Token.CCL_END; break;
                case '(': current = Token.OPEN_PAREN; break;
                case ')': current = Token.CLOSE_PAREN; break;
                case '|': current = Token.OR; break;
                case '*': current = Token.CLOSURE; break;
                case '+': current = Token.PLUS_CLOSE; break;
                case '?': current = Token.OPTIONAL; break;
                default:  current = Token.L;
            }
        }
        return current;
    }

    /** pos 指向反斜杠后面的字符 */
    private int escape() {
        if (pos >= regex.length()) return '\\';
        char c = regex.charAt(pos++);
        switch (c) {
            case 'n': return '\n';
            case 't': return '\t';
            case 'r': return '\r';
            case 'f': return '\f';
            case 'b': return '\b';
            case 's': return ' ';
            case 'e': return 27;
            case 'x': {
                int v = 0, n = 0;
                while (n < 2 && pos < regex.length() && Character.digit(regex.charAt(pos), 16) >= 0) {
                    v = v * 16 + Character.digit(regex.charAt(pos++), 16); n++;
                }
                return v;
            }
            default:
                if (c >= '0' && c <= '7') {
                    int v = c - '0', n = 1;
                    while (n < 3 && pos < regex.length() && regex.charAt(pos) >= '0' && regex.charAt(pos) <= '7') {
                        v = v * 8 + (regex.charAt(pos++) - '0'); n++;
                    }
                    return v;
                }
                return c;     // \. \* \\ 等：就是字符本身
        }
    }

    /** 把整个正则的 token 序列打印出来（第 12 章调试用） */
    public static void dump(String regex) {
        RegLexer lx = new RegLexer(regex);
        StringBuilder sb = new StringBuilder();
        while (!lx.match(Token.EOS)) {
            sb.append(lx.token()).append('(').append(CharUtil.show(lx.lexeme())).append(") ");
            lx.advance();
        }
        System.out.println("  " + sb + "EOS");
    }
}
