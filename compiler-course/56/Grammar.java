import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 上下文无关文法：产生式列表 + 终结符 + 非终结符 + 开始符号。
 *
 * 文本格式（# 开头是注释）：
 * <pre>
 *   E  -> T E'
 *   E' -> + T E' | ε
 *   F  -> NUM
 *       | ( E )          以 | 开头的行接着上一条规则写
 * </pre>
 * 出现在某条规则左边的符号是非终结符，其余都是终结符。第一条规则的左边是开始符号。
 * ε（或者 | 后面什么都不写）表示空。
 *
 * 第 56 章加了优先级声明（和 yacc / Bison 一样，写在规则前面，越往下越紧）：
 * <pre>
 *   %left  + -
 *   %left  * /
 *   %right ^
 * </pre>
 */
public class Grammar {
    public record Production(int id, String lhs, List<String> rhs) {
        @Override public String toString() { return lhs + " → " + (rhs.isEmpty() ? "ε" : String.join(" ", rhs)); }
    }

    public static final String EPSILON = "ε";

    public final List<Production> prods = new ArrayList<>();
    public final Set<String> nonterminals = new LinkedHashSet<>();
    public final Set<String> terminals = new LinkedHashSet<>();
    public String start;

    /** 终结符的优先级（数字越大越紧）和结合性：'l' 左结合、'r' 右结合、'n' 不结合 */
    public final java.util.Map<String, Integer> precedence = new java.util.HashMap<>();
    public final java.util.Map<String, Character> assoc = new java.util.HashMap<>();

    public static Grammar parse(String text) {
        Grammar g = new Grammar();
        List<String[]> raw = new ArrayList<>();          // [lhs, 一个右边]
        String lhs = null;
        for (String line : text.split("\n")) {
            int hash = line.indexOf('#');
            if (hash >= 0) line = line.substring(0, hash);
            line = line.trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("%")) {                       // %left / %right / %nonassoc
                String[] parts = line.split("\\s+");
                char a = switch (parts[0]) {
                    case "%left" -> 'l';
                    case "%right" -> 'r';
                    case "%nonassoc" -> 'n';
                    default -> throw new IllegalArgumentException("不认识的声明：" + parts[0]);
                };
                int level = g.precedence.values().stream().max(Integer::compare).orElse(0) + 1;
                for (int k = 1; k < parts.length; k++) { g.precedence.put(parts[k], level); g.assoc.put(parts[k], a); }
                continue;
            }
            String body;
            if (line.startsWith("|")) {
                if (lhs == null) throw new IllegalArgumentException("| 前面没有规则：" + line);
                body = line;
            } else {
                int arrow = line.indexOf("->");
                if (arrow < 0) throw new IllegalArgumentException("缺少 ->：" + line);
                lhs = line.substring(0, arrow).trim();
                body = line.substring(arrow + 2);
                if (g.start == null) g.start = lhs;
                g.nonterminals.add(lhs);
            }
            String[] alts = body.split("\\|", -1);
            for (int k = 0; k < alts.length; k++) {
                if (line.startsWith("|") && k == 0) continue;     // "| xxx" 切出来的第一段是空的，跳过
                raw.add(new String[]{lhs, alts[k].trim()});
            }
        }
        for (String[] r : raw) g.add(r[0], r[1].isEmpty() || r[1].equals(EPSILON) ? List.of() : List.of(r[1].split("\\s+")));
        g.finish();
        return g;
    }

    public void add(String lhs, List<String> rhs) {
        prods.add(new Production(prods.size(), lhs, rhs));
        nonterminals.add(lhs);
    }

    void finish() {
        terminals.clear();
        for (Production p : prods) for (String s : p.rhs()) if (!nonterminals.contains(s)) terminals.add(s);
        terminals.add("$");
    }

    public boolean isTerminal(String s) { return !nonterminals.contains(s); }

    public List<Production> of(String lhs) {
        return prods.stream().filter(p -> p.lhs().equals(lhs)).toList();
    }

    /** 增广文法：加一条 S' → S 作为第 0 条规则，LR 用它判断"接受" */
    public Grammar augmented() {
        Grammar g = new Grammar();
        g.precedence.putAll(precedence);
        g.assoc.putAll(assoc);
        g.start = start + "'";
        g.add(g.start, List.of(start));
        for (Production p : prods) g.add(p.lhs(), p.rhs());
        g.finish();
        return g;
    }

    /** 规则的优先级 = 右边最后一个有优先级的终结符的优先级（yacc 的规定）；没有就是 0 */
    public int precedenceOf(Production p) {
        for (int i = p.rhs().size() - 1; i >= 0; i--) {
            Integer v = precedence.get(p.rhs().get(i));
            if (v != null) return v;
        }
        return 0;
    }

    public void print() {
        for (Production p : prods) System.out.println("  " + p.id() + ". " + p);
    }
}
