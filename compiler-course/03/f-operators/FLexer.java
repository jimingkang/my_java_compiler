import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 认识 C 语言全部运算符的词法分析器。
 *
 * 关键是"最长匹配"：看到 '<' 时要先试 "<<="，再试 "<<" 和 "<="，最后才是 "<"。
 * 否则 a <<= 1 会被切成 a < <= 1。所以运算符表按长度从长到短排列。
 */
public class FLexer {
    private static final String[] OPS = {
        "<<=", ">>=",                                                   // 3 个字符
        "->", "++", "--", "<<", ">>", "<=", ">=", "==", "!=", "&&", "||",
        "+=", "-=", "*=", "/=", "%=", "&=", "^=", "|=",                 // 2 个字符
        "+", "-", "*", "/", "%", "<", ">", "=", "!", "~", "&", "|", "^",
        "?", ":", ",", ".", "(", ")", "[", "]", "{", "}", ";"           // 1 个字符
    };

    /** sizeof 是运算符，但写法像关键字；int/char 用于类型转换 (int)x 和 sizeof(int) */
    private static final Set<String> KEYWORDS = Set.of("sizeof", "int", "char");

    public static List<Token> tokenize(String src) {
        List<Token> out = new ArrayList<>();
        int i = 0;
        outer:
        while (i < src.length()) {
            char c = src.charAt(i);
            if (Character.isWhitespace(c)) { i++; continue; }
            if (Character.isDigit(c)) {
                int s = i;
                while (i < src.length() && Character.isDigit(src.charAt(i))) i++;
                out.add(new Token(Token.Kind.NUM, src.substring(s, i)));
                continue;
            }
            if (Character.isLetter(c) || c == '_') {
                int s = i;
                while (i < src.length() && (Character.isLetterOrDigit(src.charAt(i)) || src.charAt(i) == '_')) i++;
                String w = src.substring(s, i);
                out.add(new Token(KEYWORDS.contains(w) ? Token.Kind.KEYWORD : Token.Kind.ID, w));
                continue;
            }
            for (String op : OPS) {                       // 最长匹配
                if (src.startsWith(op, i)) {
                    out.add(new Token(Token.Kind.OP, op));
                    i += op.length();
                    continue outer;
                }
            }
            throw new ParseError("unknown character '" + c + "'");
        }
        out.add(new Token(Token.Kind.END, ""));
        return out;
    }
}
