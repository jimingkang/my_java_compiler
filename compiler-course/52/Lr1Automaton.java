import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * LR(1) 状态机：每个项目多带一个"向前看符号"。
 *
 * [A → α • β, a]：读完 β 以后，只有下一个 token 是 a 才能归约成 A。
 * 闭包时，点后面是 B：[A → α • B γ, a] 产生 [B → • δ, b]，b ∈ FIRST(γ a)
 *   ——B 识别完以后，下一个 token 只能是 γ 的开头；γ 能为空，那就是 a。
 *
 * LR(0) 只问"点到头了没有"，LR(1) 还问"下一个 token 对不对"，所以冲突少得多；
 * 代价是同一组 LR(0) 项目会因为向前看不同而拆成好几个状态，状态数变多。
 */
public class Lr1Automaton {
    public record Item(int prod, int dot, String look) {
        Item advance() { return new Item(prod, dot + 1, look); }
        public Core core() { return new Core(prod, dot); }
    }

    /** 去掉向前看符号的部分（就是 LR(0) 项目），LALR 按它合并状态 */
    public record Core(int prod, int dot) { }

    final Grammar g;
    final FirstSet first;
    public final List<Set<Item>> states = new ArrayList<>();
    public final List<Map<String, Integer>> trans = new ArrayList<>();

    /** 只给 LALR 合并时用：先建空的，再往里填 */
    Lr1Automaton(Grammar g, FirstSet first, boolean empty) { this.g = g; this.first = first; }

    public Lr1Automaton(Grammar augmented) {
        this.g = augmented;
        this.first = new FirstSet(augmented);
        Map<Set<Item>, Integer> index = new HashMap<>();
        Set<Item> s0 = closure(Set.of(new Item(0, 0, "$")));
        states.add(s0);
        index.put(s0, 0);
        List<String> symbols = new ArrayList<>(g.nonterminals);
        symbols.addAll(g.terminals);
        for (int i = 0; i < states.size(); i++) {
            Map<String, Integer> t = new LinkedHashMap<>();
            for (String x : symbols) {
                Set<Item> next = gotoSet(states.get(i), x);
                if (next.isEmpty()) continue;
                Integer j = index.get(next);
                if (j == null) {
                    j = states.size();
                    states.add(next);
                    index.put(next, j);
                }
                t.put(x, j);
            }
            trans.add(t);
        }
    }

    public String next(Item it) {
        List<String> rhs = g.prods.get(it.prod()).rhs();
        return it.dot() < rhs.size() ? rhs.get(it.dot()) : null;
    }

    Set<Item> closure(Set<Item> items) {
        Set<Item> result = new LinkedHashSet<>(items);
        List<Item> work = new ArrayList<>(items);
        while (!work.isEmpty()) {
            Item it = work.remove(work.size() - 1);
            String b = next(it);
            if (b == null || g.isTerminal(b)) continue;
            List<String> rhs = g.prods.get(it.prod()).rhs();
            List<String> gamma = rhs.subList(it.dot() + 1, rhs.size());
            Set<String> looks = new LinkedHashSet<>(first.firstOf(gamma));
            if (first.nullable(gamma)) looks.add(it.look());
            for (Grammar.Production p : g.of(b))
                for (String la : looks) {
                    Item n = new Item(p.id(), 0, la);
                    if (result.add(n)) work.add(n);
                }
        }
        return result;
    }

    Set<Item> gotoSet(Set<Item> state, String x) {
        Set<Item> moved = new LinkedHashSet<>();
        for (Item it : state) if (x.equals(next(it))) moved.add(it.advance());
        return moved.isEmpty() ? moved : closure(moved);
    }

    /** 同一个核心的几个向前看符号合并成一行显示：[F → NUM •, +/$] */
    public List<String> show(Set<Item> state) {
        Map<Core, Set<String>> m = new LinkedHashMap<>();
        for (Item it : state) m.computeIfAbsent(it.core(), k -> new LinkedHashSet<>()).add(it.look());
        List<String> out = new ArrayList<>();
        for (var e : m.entrySet()) {
            Grammar.Production p = g.prods.get(e.getKey().prod());
            List<String> parts = new ArrayList<>(p.rhs());
            parts.add(e.getKey().dot(), "•");
            out.add("[" + p.lhs() + " → " + String.join(" ", parts) + ", " + String.join("/", e.getValue()) + "]");
        }
        return out;
    }

    public void print() {
        for (int i = 0; i < states.size(); i++) {
            System.out.println("  I" + i + "  " + trans.get(i));
            for (String s : show(states.get(i))) System.out.println("        " + s);
        }
    }
}
