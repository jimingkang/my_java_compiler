import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * LR 跳转表：ACTION[状态, token] 和 GOTO[状态, 非终结符]。
 * <ul>
 *   <li>s5：移进，转到状态 5</li>
 *   <li>r3：按第 3 条规则归约</li>
 *   <li>acc：接受</li>
 *   <li>GOTO[状态, A] = 归约出 A 以后转到哪个状态</li>
 * </ul>
 * 移进和 GOTO 都直接来自状态机的转移；区别只在"什么时候归约"：
 * <ul>
 *   <li>SLR：完成项 [A → α •]，下一个 token 在 FOLLOW(A) 里就归约</li>
 *   <li>LR(1) / LALR(1)：完成项 [A → α •, a]，下一个 token 是 a 才归约</li>
 * </ul>
 * 一格要填两个动作就是冲突；这里保留先填的那个（移进先填，所以移进-归约冲突默认选移进），并记下来。
 */
public class LrTable {
    public record Action(char kind, int n) {
        @Override public String toString() { return kind == 'a' ? "acc" : kind + "" + n; }
    }

    final Grammar g;
    public final List<Map<String, Action>> action = new ArrayList<>();
    public final List<Map<String, Integer>> gotoTable = new ArrayList<>();
    public final List<String> conflicts = new ArrayList<>();

    LrTable(Grammar augmented) { this.g = augmented; }

    /** 用 LR(0) 状态机 + FOLLOW 集造 SLR(1) 表 */
    public static LrTable slr(Grammar augmented, Lr0Automaton a, FollowSet follow) {
        LrTable t = new LrTable(augmented);
        for (int i = 0; i < a.states.size(); i++) {
            t.addShiftsAndGotos(a.trans.get(i));
            for (Lr0Automaton.Item it : a.states.get(i))
                if (a.next(it) == null)
                    for (String la : it.prod() == 0 ? List.of("$") : new ArrayList<>(follow.of(augmented.prods.get(it.prod()).lhs())))
                        t.addReduce(i, la, it.prod());
        }
        return t;
    }

    /** 用 LR(1) 或 LALR(1) 状态机造表：向前看符号直接写在项目里 */
    public static LrTable lr1(Grammar augmented, Lr1Automaton a) {
        LrTable t = new LrTable(augmented);
        for (int i = 0; i < a.states.size(); i++) {
            t.addShiftsAndGotos(a.trans.get(i));
            for (Lr1Automaton.Item it : a.states.get(i))
                if (a.next(it) == null) t.addReduce(i, it.look(), it.prod());
        }
        return t;
    }

    void addShiftsAndGotos(Map<String, Integer> trans) {
        Map<String, Action> row = new TreeMap<>();
        Map<String, Integer> gotoRow = new LinkedHashMap<>();
        for (var e : trans.entrySet()) {
            if (g.isTerminal(e.getKey())) row.put(e.getKey(), new Action('s', e.getValue()));
            else gotoRow.put(e.getKey(), e.getValue());
        }
        action.add(row);
        gotoTable.add(gotoRow);
    }

    void addReduce(int state, String la, int prod) {
        Action act = prod == 0 ? new Action('a', 0) : new Action('r', prod);
        Action old = action.get(state).putIfAbsent(la, act);
        if (old != null && !old.equals(act)) {
            String kind = old.kind() == 's' ? "移进-归约" : "归约-归约";
            conflicts.add("状态 " + state + " 遇到 " + la + "：" + kind + "冲突 " + describe(old) + " / " + describe(act));
        }
    }

    String describe(Action a) {
        return switch (a.kind()) {
            case 's' -> a + "（移进）";
            case 'r' -> a + "（归约 " + g.prods.get(a.n()) + "）";
            default -> "acc";
        };
    }

    public void print() {
        List<String> terms = new ArrayList<>(g.terminals);
        List<String> nts = new ArrayList<>(g.nonterminals);
        nts.remove(g.start);
        StringBuilder head = new StringBuilder(String.format("  %-6s", "状态"));
        for (String t : terms) head.append(String.format("%-6s", t));
        head.append("| ");
        for (String n : nts) head.append(String.format("%-5s", n));
        System.out.println(head);
        for (int i = 0; i < action.size(); i++) {
            StringBuilder sb = new StringBuilder(String.format("  %-6d", i));
            for (String t : terms) {
                Action a = action.get(i).get(t);
                sb.append(String.format("%-6s", a == null ? "" : a));
            }
            sb.append("| ");
            for (String n : nts) {
                Integer j = gotoTable.get(i).get(n);
                sb.append(String.format("%-5s", j == null ? "" : j));
            }
            System.out.println(sb.toString().stripTrailing());
        }
    }
}
