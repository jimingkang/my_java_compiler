import java.util.BitSet;

/**
 * NFA 的一个状态（节点）。Thompson 构造出来的 NFA 有个特点：
 * 每个节点最多两条出边——要么一条字符边，要么一两条 ε 边。
 *
 *   edge == 某个字符 c   ：next 是读入 c 后到达的节点
 *   edge == CCL          ：读入 inputSet 里的任一字符后到达 next（字符集 [a-z]、. 等）
 *   edge == EPSILON      ：不读字符就能到达 next（以及 next2）
 *   edge == EMPTY        ：没有出边（终止节点）
 */
public class Nfa {
    public static final int EPSILON = -1;
    public static final int CCL = -2;
    public static final int EMPTY = -3;
    public static final int ASCII = 128;

    private static int counter = 0;

    public final int state = counter++;
    public int edge = EMPTY;
    public BitSet inputSet;     // edge == CCL 时有效
    public Nfa next;
    public Nfa next2;           // 只有 ε 边会用到第二条
    public String accept;       // 非空表示接受状态，内容是规则的动作名
    public int ruleIndex = -1;  // 第几条规则（越小优先级越高）

    public static void resetCounter() { counter = 0; }

    public boolean isAccepting() { return accept != null; }

    public void setCcl(BitSet set) {
        edge = CCL;
        inputSet = set;
    }

    /** 读入字符 c 能否沿这条边走 */
    public boolean accepts(int c) {
        if (edge == CCL) return c >= 0 && c < ASCII && inputSet.get(c);
        return edge >= 0 && edge == c;
    }

    public String edgeLabel() {
        switch (edge) {
            case EPSILON: return "ε";
            case EMPTY:   return "";
            case CCL:     return cclLabel(inputSet);
            default:      return "'" + CharUtil.show(edge) + "'";
        }
    }

    /** 把字符集压缩成区间显示，例如 [0-9a-f] */
    public static String cclLabel(BitSet set) {
        if (set.cardinality() >= ASCII - 1) return "[ANY" + (set.get('\n') ? "" : " except \\n") + "]";
        StringBuilder sb = new StringBuilder("[");
        for (int i = set.nextSetBit(0); i >= 0; ) {
            int j = i;
            while (j + 1 < ASCII && set.get(j + 1)) j++;
            sb.append(CharUtil.show(i));
            if (j > i + 1) sb.append('-');
            if (j > i) sb.append(CharUtil.show(j));
            i = set.nextSetBit(j + 1);
        }
        return sb.append(']').toString();
    }
}
