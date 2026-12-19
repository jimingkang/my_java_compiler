import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 第 20–21 章：DFA 最小化（分割法）。
 *
 * 两个状态"等价"：从它们出发，任何输入串的结果（接受为哪个 token / 不接受）都一样。
 * 等价的状态可以合并成一个。算法：
 *
 *   1. 初始划分：非接受状态一组；接受状态按动作名分组（ID 和 INT 不能合并）
 *   2. 反复检查每个组：组内两个状态，如果存在某个字符 c，使它们转移到"不同的组"
 *      （或一个有转移一个没有），就把这个组拆开
 *   3. 直到没有组能再拆，每个组就是最小 DFA 的一个状态
 */
public class MinimizeDfa {
    private boolean trace = false;

    public MinimizeDfa trace(boolean on) { trace = on; return this; }

    public Dfa minimize(Dfa dfa) {
        int n = dfa.size();
        int[] group = new int[n];

        // 1. 初始划分
        Map<String, Integer> initial = new LinkedHashMap<>();
        for (int s = 0; s < n; s++) {
            String key = dfa.accept[s] == null ? "" : dfa.accept[s];
            group[s] = initial.computeIfAbsent(key, k -> initial.size());
        }
        int groups = initial.size();
        if (trace) printPartition("initial", group, groups);

        // 2. 反复拆分：一个状态的"签名" = (所在组, 每个字符转移到的组)，签名相同才留在同一组
        int round = 0;
        while (true) {
            Map<String, Integer> sig = new LinkedHashMap<>();
            int[] newGroup = new int[n];
            for (int s = 0; s < n; s++) {
                int[] key = new int[Nfa.ASCII + 1];
                key[0] = group[s];
                for (int c = 0; c < Nfa.ASCII; c++) {
                    int to = dfa.move[s][c];
                    key[c + 1] = to == Dfa.FAIL ? -1 : group[to];
                }
                newGroup[s] = sig.computeIfAbsent(Arrays.toString(key), k -> sig.size());
            }
            int newCount = sig.size();
            group = newGroup;
            if (trace) printPartition("round " + (++round), group, newCount);
            if (newCount == groups) break;
            groups = newCount;
        }

        // 3. 每组变成一个新状态；保证开始状态所在的组编号为 0
        int[] renum = new int[groups];
        Arrays.fill(renum, -1);
        int next = 0;
        renum[group[0]] = next++;
        for (int s = 0; s < n; s++) if (renum[group[s]] < 0) renum[group[s]] = next++;

        int[][] move = new int[groups][Nfa.ASCII];
        String[] accept = new String[groups];
        int[] rule = new int[groups];
        for (int s = 0; s < n; s++) {
            int g = renum[group[s]];
            for (int c = 0; c < Nfa.ASCII; c++) {
                int to = dfa.move[s][c];
                move[g][c] = to == Dfa.FAIL ? Dfa.FAIL : renum[group[to]];
            }
            accept[g] = dfa.accept[s];
            rule[g] = dfa.ruleIndex[s];
        }
        return new Dfa(move, accept, rule);
    }

    private static void printPartition(String title, int[] group, int count) {
        Map<Integer, List<Integer>> m = new HashMap<>();
        for (int s = 0; s < group.length; s++) m.computeIfAbsent(group[s], k -> new ArrayList<>()).add(s);
        StringBuilder sb = new StringBuilder("  " + title + ": ");
        for (int g = 0; g < count; g++) sb.append(m.get(g)).append(' ');
        System.out.println(sb);
    }
}
