import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Set;
import java.util.TreeSet;
import java.util.Comparator;

/**
 * 第 16–17 章：用 NFA 识别输入字符串。
 *
 * NFA 在同一时刻可以处在"多个状态"，所以模拟时维护一个状态集合：
 *
 *   current = ε-closure({start})
 *   对每个输入字符 c：
 *       current = ε-closure(move(current, c))
 *       如果 current 为空：失败
 *   最后 current 里有接受状态 => 匹配成功
 *
 *   ε-closure(S)：从 S 中的状态出发，只走 ε 边能到达的所有状态（包括 S 本身）
 *   move(S, c)  ：从 S 中的状态出发，读入 c 一步能到达的所有状态
 */
public class NfaInterpreter {
    private final Nfa start;
    private boolean trace = false;

    public NfaInterpreter(Nfa start) { this.start = start; }

    public NfaInterpreter trace(boolean on) { trace = on; return this; }

    private static Set<Nfa> newSet() { return new TreeSet<>(Comparator.comparingInt(n -> n.state)); }

    public static Set<Nfa> eClosure(Set<Nfa> input) {
        Set<Nfa> result = newSet();
        Deque<Nfa> stack = new ArrayDeque<>(input);
        result.addAll(input);
        while (!stack.isEmpty()) {
            Nfa n = stack.pop();
            if (n.edge != Nfa.EPSILON) continue;
            for (Nfa t : new Nfa[]{n.next, n.next2}) {
                if (t != null && result.add(t)) stack.push(t);
            }
        }
        return result;
    }

    public static Set<Nfa> move(Set<Nfa> input, int c) {
        Set<Nfa> result = newSet();
        for (Nfa n : input) if (n.accepts(c) && n.next != null) result.add(n.next);
        return result;
    }

    /** 集合里优先级最高（ruleIndex 最小）的接受状态，没有则返回 null */
    public static Nfa bestAccept(Set<Nfa> set) {
        Nfa best = null;
        for (Nfa n : set) if (n.isAccepting() && (best == null || n.ruleIndex < best.ruleIndex)) best = n;
        return best;
    }

    public static String show(Set<Nfa> set) {
        StringBuilder sb = new StringBuilder("{");
        for (Nfa n : set) { if (sb.length() > 1) sb.append(','); sb.append(n.state); }
        return sb.append('}').toString();
    }

    /** 整个字符串是否能被 NFA 接受（第 16 章） */
    public String matchWhole(String s) {
        Set<Nfa> current = eClosure(Set.of(start));
        if (trace) System.out.println("    ε-closure({" + start.state + "}) = " + show(current));
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            Set<Nfa> moved = move(current, c);
            current = eClosure(moved);
            if (trace) System.out.println("    '" + CharUtil.show(c) + "': move = " + show(moved) + ", ε-closure = " + show(current));
            if (current.isEmpty()) return null;
        }
        Nfa acc = bestAccept(current);
        return acc == null ? null : acc.accept;
    }

    /**
     * 第 17 章：从 s[from] 开始找最长匹配（词法分析器真正需要的操作）。
     * 一边走一边记住"最后一次处在接受状态时的位置"，走不下去时退回到那里。
     * @return {结束位置, 规则下标}；没有匹配时返回 null
     */
    public int[] longestMatch(String s, int from) {
        Set<Nfa> current = eClosure(Set.of(start));
        int lastEnd = -1, lastRule = -1;
        Nfa acc = bestAccept(current);
        if (acc != null) { lastEnd = from; lastRule = acc.ruleIndex; }
        for (int i = from; i < s.length(); i++) {
            current = eClosure(move(current, s.charAt(i)));
            if (trace) System.out.println("    '" + CharUtil.show(s.charAt(i)) + "' -> " + show(current));
            if (current.isEmpty()) break;
            acc = bestAccept(current);
            if (acc != null) { lastEnd = i + 1; lastRule = acc.ruleIndex; }
        }
        return lastEnd < 0 ? null : new int[]{lastEnd, lastRule};
    }
}
