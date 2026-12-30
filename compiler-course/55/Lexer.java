import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 通用的小词法分析器：终结符集合由文法决定。
 * <ul>
 *   <li>数字 → NUM</li>
 *   <li>单词：如果文法里有这个终结符（比如 if、else）就是关键字，否则是 ID</li>
 *   <li>其他字符：在文法的终结符里找最长匹配（== 优先于 =），找不到就当单个字符</li>
 * </ul>
 * 末尾补一个 $ 表示输入结束。
 */
public class Lexer {
    public static List<Token> tokenize(String src, Set<String> terminals) {
        List<Token> out = new ArrayList<>();
        int i = 0;
        while (i < src.length()) {
            char c = src.charAt(i);
            if (Character.isWhitespace(c)) { i++; continue; }
            int j = i + 1;
            if (Character.isDigit(c)) {
                while (j < src.length() && Character.isDigit(src.charAt(j))) j++;
                out.add(new Token("NUM", src.substring(i, j)));
            } else if (Character.isLetter(c) || c == '_') {
                while (j < src.length() && (Character.isLetterOrDigit(src.charAt(j)) || src.charAt(j) == '_')) j++;
                String word = src.substring(i, j);
                out.add(new Token(terminals.contains(word) ? word : "ID", word));
            } else {
                String best = String.valueOf(c);
                for (String t : terminals)
                    if (t.length() > best.length() && src.startsWith(t, i) && !Character.isLetterOrDigit(t.charAt(0))) best = t;
                j = i + best.length();
                out.add(new Token(best, best));
            }
            i = j;
        }
        out.add(new Token("$", "$"));
        return out;
    }
}
