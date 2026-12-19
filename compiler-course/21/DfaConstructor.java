import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 第 18–19 章：子集构造法，把 NFA 转换成 DFA。
 *
 * 思路：NFA 模拟时用到的每一个"状态集合"，就是 DFA 的一个状态。
 *
 *   D0 = ε-closure({nfa.start})，放进未处理列表
 *   while 还有未处理的 DFA 状态 D：
 *       for 每个字符 c：
 *           U = ε-closure(move(D, c))
 *           if U 为空：D 读 c 没有转移
 *           else if U 还没出现过：新建一个 DFA 状态，放进未处理列表
 *           记录 D --c--> U
 *   DFA 状态 D 是接受状态 <=> D 里有 NFA 接受状态；多个时取规则下标最小的（先写的规则优先）
 */
public class DfaConstructor {
    private boolean trace = false;

    public DfaConstructor trace(boolean on) { trace = on; return this; }

    public Dfa build(Nfa start) {
        List<Set<Nfa>> states = new ArrayList<>();
        Map<Set<Nfa>, Integer> index = new HashMap<>();
        List<int[]> rows = new ArrayList<>();

        Set<Nfa> d0 = NfaInterpreter.eClosure(Set.of(start));
        states.add(d0);
        index.put(d0, 0);
        if (trace) System.out.println("  D0 = ε-closure({" + start.state + "}) = " + NfaInterpreter.show(d0));

        for (int i = 0; i < states.size(); i++) {          // states 在循环中会变长：它就是"未处理列表"
            Set<Nfa> d = states.get(i);
            int[] row = new int[Nfa.ASCII];
            for (int c = 0; c < Nfa.ASCII; c++) {
                Set<Nfa> moved = NfaInterpreter.move(d, c);
                if (moved.isEmpty()) { row[c] = Dfa.FAIL; continue; }
                Set<Nfa> u = NfaInterpreter.eClosure(moved);
                Integer to = index.get(u);
                if (to == null) {
                    to = states.size();
                    states.add(u);
                    index.put(u, to);
                    if (trace) System.out.println("  D" + to + " = ε-closure(move(D" + i + ", '" + CharUtil.show(c) + "')) = " + NfaInterpreter.show(u));
                }
                row[c] = to;
            }
            rows.add(row);
        }

        int n = states.size();
        int[][] move = rows.toArray(new int[0][]);
        String[] accept = new String[n];
        int[] rule = new int[n];
        for (int i = 0; i < n; i++) {
            Nfa acc = NfaInterpreter.bestAccept(states.get(i));
            accept[i] = acc == null ? null : acc.accept;
            rule[i] = acc == null ? -1 : acc.ruleIndex;
        }
        return new Dfa(move, accept, rule);
    }
}
