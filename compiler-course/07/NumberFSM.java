import java.util.Arrays;

/**
 * 第 7 章：表驱动的有限状态机，识别整数和浮点数。
 *
 * 状态与转移（[n] 是接受状态，(n) 是中间状态）：
 *
 *   (0) --digit--> [1]     (0) --'.'--> (2)
 *   [1] --digit--> [1]     [1] --'.'--> [3]     [1] --e/E--> (4)
 *   (2) --digit--> [3]
 *   [3] --digit--> [3]     [3] --e/E--> (4)
 *   (4) --digit--> [6]     (4) --+/- --> (5)
 *   (5) --digit--> [6]
 *   [6] --digit--> [6]
 *
 *   [1] INT      例：0  42  123
 *   [3] FLOAT    例：3.14  .5  5.
 *   [6] FLOAT    例：1e10  1.2E-3  .5e+2
 *
 * 转移表 table[state][charClass]，把"识别逻辑"变成"查表"，
 * 换一套规则只要换一张表，驱动代码不用改——这就是后面词法分析器生成器的思路。
 */
public class NumberFSM implements FSM {
    // 字符类别
    private static final int DIGIT = 0, DOT = 1, EXP = 2, SIGN = 3, OTHER = 4, NCLASS = 5;
    private static final int NSTATE = 7;

    private final int[][] table = new int[NSTATE][NCLASS];
    private final String[] accept = new String[NSTATE];

    public NumberFSM() {
        for (int[] row : table) Arrays.fill(row, FAIL);
        table[0][DIGIT] = 1;  table[0][DOT] = 2;
        table[1][DIGIT] = 1;  table[1][DOT] = 3;  table[1][EXP] = 4;
        table[2][DIGIT] = 3;
        table[3][DIGIT] = 3;  table[3][EXP] = 4;
        table[4][DIGIT] = 6;  table[4][SIGN] = 5;
        table[5][DIGIT] = 6;
        table[6][DIGIT] = 6;
        accept[1] = "INT";
        accept[3] = "FLOAT";
        accept[6] = "FLOAT";
    }

    private static int classOf(int c) {
        if (c >= '0' && c <= '9') return DIGIT;
        if (c == '.') return DOT;
        if (c == 'e' || c == 'E') return EXP;
        if (c == '+' || c == '-') return SIGN;
        return OTHER;
    }

    @Override public int next(int state, int c) { return table[state][classOf(c)]; }
    @Override public boolean isAccepting(int state) { return accept[state] != null; }
    @Override public String acceptName(int state) { return accept[state]; }

    /** 打印转移表，方便对照状态图 */
    public void dumpTable() {
        System.out.println("state | digit   .    e   +/-  other | accept");
        for (int s = 0; s < NSTATE; s++) {
            StringBuilder sb = new StringBuilder(String.format("  %d   |", s));
            for (int k = 0; k < NCLASS; k++) sb.append(String.format(" %4s", table[s][k] == FAIL ? "-" : table[s][k]));
            sb.append(" | ").append(accept[s] == null ? "" : accept[s]);
            System.out.println(sb);
        }
    }
}
