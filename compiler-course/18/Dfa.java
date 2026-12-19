import java.util.Arrays;

/**
 * 确定的有限状态自动机：每个状态读入一个字符最多只有一个去处，用一张二维表表示。
 *   move[state][c] = 下一个状态，-1 表示没有转移
 *   accept[state]  = 接受状态对应的动作名，null 表示不是接受状态
 *   状态 0 是开始状态
 */
public class Dfa {
    public static final int FAIL = -1;

    public final int[][] move;
    public final String[] accept;
    public final int[] ruleIndex;

    public Dfa(int[][] move, String[] accept, int[] ruleIndex) {
        this.move = move; this.accept = accept; this.ruleIndex = ruleIndex;
    }

    public int size() { return move.length; }

    /** 从 s[from] 开始的最长匹配：{结束位置, 状态}，没有匹配返回 null */
    public int[] longestMatch(String s, int from) {
        int state = 0, lastEnd = -1, lastState = -1;
        if (accept[0] != null) { lastEnd = from; lastState = 0; }
        for (int i = from; i < s.length(); i++) {
            int c = s.charAt(i);
            if (c >= Nfa.ASCII) break;
            state = move[state][c];
            if (state == FAIL) break;
            if (accept[state] != null) { lastEnd = i + 1; lastState = state; }
        }
        return lastEnd < 0 ? null : new int[]{lastEnd, lastState};
    }

    /** 打印转移表：把转移到同一目标的字符合并成区间显示 */
    public void print() {
        for (int s = 0; s < size(); s++) {
            StringBuilder sb = new StringBuilder(String.format("  %s%3d:", accept[s] != null ? "*" : " ", s));
            int c = 0;
            while (c < Nfa.ASCII) {
                int to = move[s][c];
                if (to == FAIL) { c++; continue; }
                java.util.BitSet set = new java.util.BitSet();
                for (int k = c; k < Nfa.ASCII; k++) if (move[s][k] == to) set.set(k);
                // 只在第一次遇到这个目标时输出
                boolean first = true;
                for (int k = 0; k < c; k++) if (move[s][k] == to) { first = false; break; }
                if (first) sb.append("  ").append(Nfa.cclLabel(set)).append("->").append(to);
                c++;
            }
            if (accept[s] != null) sb.append("   [accept ").append(accept[s]).append("]");
            System.out.println(sb);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof Dfa)) return false;
        Dfa d = (Dfa) o;
        return Arrays.deepEquals(move, d.move) && Arrays.equals(accept, d.accept);
    }

    @Override
    public int hashCode() { return Arrays.deepHashCode(move); }
}
