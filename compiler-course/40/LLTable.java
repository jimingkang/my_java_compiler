import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * LL(1) 解析表 M[A, t]：栈顶是非终结符 A、下一个 token 是 t 时，A 该展开成哪条规则。
 *
 * 对每条规则 A → α：
 * <ol>
 *   <li>FIRST(α) 里的每个 t：M[A, t] = A → α</li>
 *   <li>如果 α 能为空：FOLLOW(A) 里的每个 t：M[A, t] = A → α</li>
 * </ol>
 * 同一格要填两条规则，就说明这个文法不是 LL(1) 的，记下冲突。
 */
public class LLTable {
    final Grammar g;
    public final Map<String, Map<String, Grammar.Production>> table = new LinkedHashMap<>();
    public final List<String> conflicts = new ArrayList<>();

    public LLTable(Grammar g, FirstSet f, FollowSet fo) {
        this.g = g;
        for (String a : g.nonterminals) table.put(a, new LinkedHashMap<>());
        for (Grammar.Production p : g.prods) {
            Set<String> cols = new LinkedHashSet<>(f.firstOf(p.rhs()));
            if (f.nullable(p.rhs())) cols.addAll(fo.of(p.lhs()));
            for (String t : cols) {
                Grammar.Production old = table.get(p.lhs()).putIfAbsent(t, p);
                if (old != null) conflicts.add("M[" + p.lhs() + ", " + t + "] 既可以是 " + old + "，也可以是 " + p);
            }
        }
    }

    public Grammar.Production get(String a, String t) { return table.get(a).get(t); }

    public void print() {
        List<String> cols = new ArrayList<>(g.terminals);
        int w = 4, lw = 4;
        for (Grammar.Production p : g.prods) { w = Math.max(w, rhs(p).length() + 2); lw = Math.max(lw, p.lhs().length() + 2); }
        System.out.println("  （格子里只写规则右边，左边就是这一行的非终结符）");
        StringBuilder head = new StringBuilder("  " + pad("", lw));
        for (String c : cols) head.append(pad(c, w));
        System.out.println(head);
        for (var e : table.entrySet()) {
            StringBuilder sb = new StringBuilder("  " + pad(e.getKey(), lw));
            for (String c : cols) {
                Grammar.Production p = e.getValue().get(c);
                sb.append(pad(p == null ? "" : rhs(p), w));
            }
            System.out.println(sb.toString().stripTrailing());
        }
    }

    static String rhs(Grammar.Production p) { return p.rhs().isEmpty() ? Grammar.EPSILON : String.join(" ", p.rhs()); }

    /** 按显示宽度补空格（ε、→ 都算一个字符宽） */
    static String pad(String s, int w) { return s + " ".repeat(Math.max(1, w - s.length())); }
}
