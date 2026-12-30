import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * FOLLOW 集：在合法的输入里，紧跟在非终结符 A 后面的 token 可能是什么。
 *
 * 算法（同样反复做到不再变化）：
 * <ol>
 *   <li>开始符号后面跟着输入结束：$ ∈ FOLLOW(S)</li>
 *   <li>A → α B β：FIRST(β) 里的都能跟在 B 后面</li>
 *   <li>A → α B β 且 β 能为空（包括 β 本来就是空）：A 后面能跟的，B 后面也能跟，FOLLOW(A) ⊆ FOLLOW(B)</li>
 * </ol>
 */
public class FollowSet {
    public final Map<String, Set<String>> follow = new LinkedHashMap<>();
    public final int rounds;

    public FollowSet(Grammar g, FirstSet f) {
        for (String a : g.nonterminals) follow.put(a, new LinkedHashSet<>());
        follow.get(g.start).add("$");
        boolean changed = true;
        int round = 0;
        while (changed) {
            changed = false;
            round++;
            for (Grammar.Production p : g.prods) {
                List<String> rhs = p.rhs();
                for (int i = 0; i < rhs.size(); i++) {
                    String b = rhs.get(i);
                    if (g.isTerminal(b)) continue;
                    List<String> beta = rhs.subList(i + 1, rhs.size());
                    changed |= follow.get(b).addAll(f.firstOf(beta));                        // 规则 2
                    if (f.nullable(beta)) changed |= follow.get(b).addAll(follow.get(p.lhs())); // 规则 3
                }
            }
        }
        rounds = round;
    }

    public Set<String> of(String a) { return follow.get(a); }

    public void print() {
        System.out.println("FOLLOW 集（迭代 " + rounds + " 轮后不再变化）：");
        for (var e : follow.entrySet())
            System.out.printf("  FOLLOW(%s) = { %s }%n", e.getKey(), String.join(", ", e.getValue()));
    }
}
