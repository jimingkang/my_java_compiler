package four;






import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 词法分析：把源代码切成 token 列表。支持 // 行注释。 */
public class Lexer {
    private static final Map<String, Tok> KEYWORDS = Map.of("int", Tok.INT, "void", Tok.VOID, "return", Tok.RETURN);

    public static List<Token> tokenize(String src) {
        List<Token> out = new ArrayList<>();
        int line = 1, i = 0;
        while (i < src.length()) {
            char c = src.charAt(i);
            if (c == '\n') { line++; i++; continue; }
            if (Character.isWhitespace(c)) { i++; continue; }
            if (c == '/' && i + 1 < src.length() && src.charAt(i + 1) == '/') {      // 行注释
                while (i < src.length() && src.charAt(i) != '\n') i++;
                continue;
            }
            if (Character.isLetter(c) || c == '_') {
                int start = i;
                while (i < src.length() && (Character.isLetterOrDigit(src.charAt(i)) || src.charAt(i) == '_')) i++;
                String word = src.substring(start, i);
                out.add(new Token(KEYWORDS.getOrDefault(word, Tok.IDENT), word, line));
                continue;
            }
            if (Character.isDigit(c)) {
                int start = i;
                while (i < src.length() && Character.isDigit(src.charAt(i))) i++;
                out.add(new Token(Tok.NUMBER, src.substring(start, i), line));
                continue;
            }
            Tok k = switch (c) {
                case '+' -> Tok.PLUS;
                case '-' -> Tok.MINUS;
                case '*' -> Tok.STAR;
                case '/' -> Tok.SLASH;
                case '=' -> Tok.ASSIGN;
                case '(' -> Tok.LPAREN;
                case ')' -> Tok.RPAREN;
                case '{' -> Tok.LBRACE;
                case '}' -> Tok.RBRACE;
                case ',' -> Tok.COMMA;
                case ';' -> Tok.SEMI;
                default -> throw new CompileError(line, "unknown character '" + c + "'");
            };
            out.add(new Token(k, String.valueOf(c), line));
            i++;
        }
        out.add(new Token(Tok.END, "", line));
        return out;
    }
}
