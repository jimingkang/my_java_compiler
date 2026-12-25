import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** f-operators 的词法分析器 + 语句关键字 + 行号 + 注释 */
public class Lexer {
    private static final String[] OPS = {
        "<<=", ">>=",
        "->", "++", "--", "<<", ">>", "<=", ">=", "==", "!=", "&&", "||",
        "+=", "-=", "*=", "/=", "%=", "&=", "^=", "|=",
        "+", "-", "*", "/", "%", "<", ">", "=", "!", "~", "&", "|", "^",
        "?", ":", ",", ".", "(", ")", "[", "]", "{", "}", ";"
    };

    private static final Set<String> KEYWORDS = Set.of(
            "int", "char", "void", "sizeof",
            "if", "else", "while", "do", "for", "break", "continue", "return");

    public static List<Token> tokenize(String src) {
        List<Token> out = new ArrayList<>();
        int i = 0, line = 1;
        outer:
        while (i < src.length()) {
            char c = src.charAt(i);
            if (c == '\n') { line++; i++; continue; }
            if (Character.isWhitespace(c)) { i++; continue; }
            if (src.startsWith("//", i)) {
                while (i < src.length() && src.charAt(i) != '\n') i++;
                continue;
            }
            if (src.startsWith("/*", i)) {
                int end = src.indexOf("*/", i + 2);
                if (end < 0) throw new CompileError(line, "unterminated comment");
                for (int k = i; k < end; k++) if (src.charAt(k) == '\n') line++;
                i = end + 2;
                continue;
            }
            if (Character.isDigit(c)) {
                int s = i;
                while (i < src.length() && Character.isDigit(src.charAt(i))) i++;
                out.add(new Token(Token.Kind.NUM, src.substring(s, i), line));
                continue;
            }
            if (Character.isLetter(c) || c == '_') {
                int s = i;
                while (i < src.length() && (Character.isLetterOrDigit(src.charAt(i)) || src.charAt(i) == '_')) i++;
                String w = src.substring(s, i);
                out.add(new Token(KEYWORDS.contains(w) ? Token.Kind.KEYWORD : Token.Kind.ID, w, line));
                continue;
            }
            for (String op : OPS) {
                if (src.startsWith(op, i)) {
                    out.add(new Token(Token.Kind.OP, op, line));
                    i += op.length();
                    continue outer;
                }
            }
            throw new CompileError(line, "unknown character '" + c + "'");
        }
        out.add(new Token(Token.Kind.END, "", line));
        return out;
    }
}
