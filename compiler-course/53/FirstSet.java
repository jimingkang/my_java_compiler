import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * FIRST 集：一个符号（或一串符号）推导出来的东西，第一个 token 可能是什么。
 *
 * 算法（反复做，直到所有集合都不再变大——"不动点"）：
 * <ol>
 *   <li>终结符 t：FIRST(t) = {t}</li>
 *   <li>A → X1 X2 … Xn：把 FIRST(X1) 加进 FIRST(A)；如果 X1 能为空，再加 FIRST(X2)；依此类推</li>
 *   <li>如果 X1 … Xn 全都能为空（包括右边本来就是空），A 能为空</li>
 * </ol>
 * "能为空"单独用 nullable 集合记，FIRST 集里不放 ε；打印时再把 ε 加上，方便对照课本。
 */
public class FirstSet {
    final Grammar g;
    public final Set<String> nullable = new LinkedHashSet<>();
    public final Map<String, Set<String>> first = new LinkedHashMap<>();

    public FirstSet(Grammar g) {
        this.g = g;
        for (String a : g.nonterminals) first.put(a, new LinkedHashSet<>());
        boolean changed = true;
        int round = 0;
        while (changed) {
            changed = false;
            round++;
            for (Grammar.Production p : g.prods) {
                changed |= first.get(p.lhs()).addAll(firstOf(p.rhs()));
                if (nullable(p.rhs())) changed |= nullable.add(p.lhs());
            }
        }
        rounds = round;
    }

    /** 迭代了几轮才稳定（演示用） */
    public final int rounds;

    public boolean nullable(List<String> seq) {
        for (String s : seq) if (g.isTerminal(s) || !nullable.contains(s)) return false;
        return true;
    }

    /** 一串符号的 FIRST：前面的符号能为空，才继续看后一个 */
    public Set<String> firstOf(List<String> seq) {
        Set<String> r = new LinkedHashSet<>();
        for (String s : seq) {
            if (g.isTerminal(s)) { r.add(s); break; }
            r.addAll(first.get(s));
            if (!nullable.contains(s)) break;
        }
        return r;
    }

    public void print() {
        System.out.println("FIRST 集（迭代 " + rounds + " 轮后不再变化）：");
        for (var e : first.entrySet()) {
            Set<String> s = new LinkedHashSet<>(e.getValue());
            if (nullable.contains(e.getKey())) s.add(Grammar.EPSILON);
            System.out.printf("  FIRST(%s) = { %s }%n", e.getKey(), String.join(", ", s));
        }
    }
}
