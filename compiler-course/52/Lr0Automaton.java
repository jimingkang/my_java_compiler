import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * LR(0) 状态机。
 *
 * 项目 [A → α • β]：正在识别规则 A → αβ，已经读完了点左边的 α。
 * 状态 = 一组项目，表示"现在可能处在这几条规则的这些位置"。
 * <ul>
 *   <li>闭包：点后面是非终结符 B，就把 B 的每条规则 [B → • γ] 都加进来（想读 B，就得准备从头读 B）</li>
 *   <li>goto(I, X)：把 I 里点后面是 X 的项目的点右移一格，再求闭包——读入 X 之后到的状态</li>
 * </ul>
 * 从 closure([S' → • S]) 出发，对每个状态、每个符号求 goto，直到不再出现新状态。
 * 这和 NFA → DFA 的子集构造是同一个套路：closure 对应 ε 闭包，goto 对应 move。
 */
public class Lr0Automaton {
    public record Item(int prod, int dot) {
        Item advance() { return new Item(prod, dot + 1); }
    }

    final Grammar g;     // 增广文法，第 0 条是 S' → S
    public final List<Set<Item>> states = new ArrayList<>();
    public final List<Map<String, Integer>> trans = new ArrayList<>();

    public Lr0Automaton(Grammar augmented) {
        this.g = augmented;
        Map<Set<Item>, Integer> index = new HashMap<>();
        Set<Item> s0 = closure(Set.of(new Item(0, 0)));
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
            String b = next(work.remove(work.size() - 1));
            if (b == null || g.isTerminal(b)) continue;
            for (Grammar.Production p : g.of(b)) {
                Item n = new Item(p.id(), 0);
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

    public String show(Item it) {
        Grammar.Production p = g.prods.get(it.prod());
        List<String> parts = new ArrayList<>(p.rhs());
        parts.add(it.dot(), "•");
        return "[" + p.lhs() + " → " + String.join(" ", parts) + "]";
    }

    /**
     * LR(0) 的规则：点到了末尾就归约，不看下一个 token。
     * 所以一个状态里只要有一个"完成项"，又有别的完成项或者能移进的项目，就冲突。
     */
    public List<String> conflicts() {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < states.size(); i++) {
            List<Item> done = new ArrayList<>();
            boolean canShift = false;
            for (Item it : states.get(i)) {
                String x = next(it);
                if (x == null && it.prod() != 0) done.add(it);
                if (x != null && g.isTerminal(x)) canShift = true;
            }
            if (done.size() > 1) out.add("状态 " + i + "：归约-归约冲突 " + done.stream().map(this::show).toList());
            if (!done.isEmpty() && canShift) out.add("状态 " + i + "：移进-归约冲突，" + show(done.get(0)) + " 想归约，但还能移进 "
                    + states.get(i).stream().map(this::next).filter(x -> x != null && g.isTerminal(x)).distinct().toList());
        }
        return out;
    }

    public void print() {
        for (int i = 0; i < states.size(); i++) {
            System.out.println("  I" + i + "  " + trans.get(i));
            for (Item it : states.get(i)) System.out.println("        " + show(it));
        }
    }
}
