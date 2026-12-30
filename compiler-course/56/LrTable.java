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
 * 一格要填两个动作就是冲突。第 56 章按 yacc 的办法处理：
 * <ul>
 *   <li>移进-归约：规则和 token 都有优先级，就比较：规则紧就归约，token 紧就移进；
 *       一样紧看结合性：左结合归约，右结合移进，不结合报错。这样解决的记在 resolved 里</li>
 *   <li>没有优先级可比：默认移进（悬空 else 就是这样解决的），记在 conflicts 里当警告</li>
 *   <li>归约-归约：选编号小的规则，记在 conflicts 里</li>
 * </ul>
 */
public class LrTable {
    public record Action(char kind, int n) {
        @Override public String toString() { return kind == 'a' ? "acc" : kind + "" + n; }
    }

    final Grammar g;
    public final List<Map<String, Action>> action = new ArrayList<>();
    public final List<Map<String, Integer>> gotoTable = new ArrayList<>();
    public final List<String> conflicts = new ArrayList<>();
    public final List<String> resolved = new ArrayList<>();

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
        Map<String, Action> row = action.get(state);
        Action old = row.putIfAbsent(la, act);
        if (old == null || old.equals(act)) return;
        String where = "状态 " + state + " 遇到 " + la + "：" + describe(old) + " / " + describe(act);
        if (old.kind() == 'r') {                                   // 归约-归约：编号小的赢
            if (act.n() < old.n()) row.put(la, act);
            conflicts.add(where + "，归约-归约冲突，选规则 " + Math.min(old.n(), act.n()));
            return;
        }
        // 移进-归约
        int rulePrec = g.precedenceOf(g.prods.get(prod));
        Integer tokPrec = g.precedence.get(la);
        if (rulePrec == 0 || tokPrec == null) {
            conflicts.add(where + "，没有优先级可比，默认移进");
            return;
        }
        String choice;
        if (rulePrec > tokPrec) { row.put(la, act); choice = "规则比 " + la + " 紧，归约"; }
        else if (rulePrec < tokPrec) choice = la + " 比规则紧，移进";
        else switch (g.assoc.get(la)) {
            case 'l' -> { row.put(la, act); choice = "一样紧，" + la + " 左结合，归约"; }
            case 'r' -> choice = "一样紧，" + la + " 右结合，移进";
            default -> { row.remove(la); choice = "一样紧，" + la + " 不结合，报错"; }
        }
        resolved.add(where + " → " + choice);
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
