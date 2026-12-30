import java.util.ArrayList;
import java.util.List;

/**
 * 自底向上的语法解析：一个有限状态机 + 一个栈 + 一张手填的跳转表。
 *
 * 文法（不用消除左递归，直接用最自然的写法）：
 * <pre>
 *   1. E → E + T      3. T → T * F      5. F → n
 *   2. E → T          4. T → F          6. F → ( E )
 * </pre>
 *
 * 状态机认的是"栈上目前凑出了什么"：比如状态 9 表示栈顶是 E + T。
 * 每一步看（栈顶状态, 下一个 token）查 ACTION 表：
 * <ul>
 *   <li>sN：移进——token 压栈，转到状态 N</li>
 *   <li>rK：归约——栈顶正好是第 K 条规则的右边，弹掉，换成左边；再查 GOTO 表决定压入哪个状态</li>
 *   <li>acc：接受</li>
 * </ul>
 * 这一章的表是手填的（就是第 49–54 章程序算出来的那张），这里先把"怎么用表"讲清楚。
 * 每个栈格除了状态还带一个值，归约时顺便把值算出来——这就是"边解析边计算"。
 */
public class LrDriver {
    static final String[] PRODS = {"", "E → E + T", "E → T", "T → T * F", "T → F", "F → n", "F → ( E )"};
    static final String[] LHS = {"", "E", "E", "T", "T", "F", "F"};
    static final int[] LEN = {0, 3, 1, 3, 1, 1, 3};

    static final String COLS = "n+*()$";
    /** ACTION[状态][列]，列的顺序是 n + * ( ) $ */
    static final String[][] ACTION = {
            /* 0 */ {"s4", "",   "",   "s5", "",    ""},
            /* 1 */ {"",   "s6", "",   "",   "",    "acc"},
            /* 2 */ {"",   "r2", "s7", "",   "r2",  "r2"},
            /* 3 */ {"",   "r4", "r4", "",   "r4",  "r4"},
            /* 4 */ {"",   "r5", "r5", "",   "r5",  "r5"},
            /* 5 */ {"s4", "",   "",   "s5", "",    ""},
            /* 6 */ {"s4", "",   "",   "s5", "",    ""},
            /* 7 */ {"s4", "",   "",   "s5", "",    ""},
            /* 8 */ {"",   "s6", "",   "",   "s11", ""},
            /* 9 */ {"",   "r1", "s7", "",   "r1",  "r1"},
            /* 10 */ {"",  "r3", "r3", "",   "r3",  "r3"},
            /* 11 */ {"",  "r6", "r6", "",   "r6",  "r6"},
    };
    /** GOTO[状态][E, T, F]，-1 表示没有 */
    static final int[][] GOTO = {
            {1, 2, 3}, {-1, -1, -1}, {-1, -1, -1}, {-1, -1, -1}, {-1, -1, -1}, {8, 2, 3},
            {-1, 9, 3}, {-1, -1, 10}, {-1, -1, -1}, {-1, -1, -1}, {-1, -1, -1}, {-1, -1, -1},
    };

    record Tok(char type, String text) { }

    /** 词法：数字 → n，其他字符原样 */
    static List<Tok> lex(String src) {
        List<Tok> out = new ArrayList<>();
        for (int i = 0; i < src.length(); i++) {
            char c = src.charAt(i);
            if (Character.isWhitespace(c)) continue;
            if (Character.isDigit(c)) {
                int j = i;
                while (j + 1 < src.length() && Character.isDigit(src.charAt(j + 1))) j++;
                out.add(new Tok('n', src.substring(i, j + 1)));
                i = j;
            } else out.add(new Tok(c, String.valueOf(c)));
        }
        out.add(new Tok('$', "$"));
        return out;
    }

    static Integer evaluate(String src) {
        List<Tok> in = lex(src);
        List<Integer> states = new ArrayList<>(List.of(0));
        List<String> symbols = new ArrayList<>(List.of("$"));
        List<Integer> values = new ArrayList<>(List.of(0));      // 和状态一一对应；token 和运算符的值不用，放 0
        int pos = 0, step = 1;
        System.out.printf("%-4s %-16s %-14s %-18s %-10s %s%n", "步", "状态栈", "符号栈", "值栈", "剩余输入", "动作");
        while (true) {
            int s = states.get(states.size() - 1);
            Tok t = in.get(pos);
            int col = COLS.indexOf(t.type());
            String act = col < 0 ? "" : ACTION[s][col];
            StringBuilder rest = new StringBuilder();
            for (Tok x : in.subList(pos, in.size())) rest.append(x.text());
            String row = String.format("%-4d %-16s %-14s %-18s %-10s ", step++, join(states), String.join(" ", symbols),
                    showValues(symbols, values), rest);
            if (act.isEmpty()) {
                System.out.println(row + "错误：状态 " + s + " 遇到 " + t.text() + " 没有动作");
                return null;
            }
            if (act.equals("acc")) {
                System.out.println(row + "接受，结果 = " + values.get(values.size() - 1));
                return values.get(values.size() - 1);
            }
            int n = Integer.parseInt(act.substring(1));
            if (act.charAt(0) == 's') {
                states.add(n);
                symbols.add(t.type() == 'n' ? "n" : t.text());
                values.add(t.type() == 'n' ? Integer.parseInt(t.text()) : 0);
                pos++;
                System.out.println(row + act + "：移进 " + t.text());
            } else {
                int k = LEN[n];
                List<Integer> v = new ArrayList<>(values.subList(values.size() - k, values.size()));   // 右边各符号的值
                for (int i = 0; i < k; i++) {
                    states.remove(states.size() - 1);
                    symbols.remove(symbols.size() - 1);
                    values.remove(values.size() - 1);
                }
                int value = switch (n) {
                    case 1 -> v.get(0) + v.get(2);        // E → E + T
                    case 3 -> v.get(0) * v.get(2);        // T → T * F
                    case 6 -> v.get(1);                   // F → ( E )
                    default -> v.get(0);                  // E → T, T → F, F → n：值原样往上传
                };
                int exposed = states.get(states.size() - 1);
                int to = GOTO[exposed]["ETF".indexOf(LHS[n])];
                states.add(to);
                symbols.add(LHS[n]);
                values.add(value);
                System.out.println(row + act + "：归约 " + PRODS[n] + "，GOTO[" + exposed + ", " + LHS[n] + "] = " + to);
            }
        }
    }

    static String join(List<Integer> xs) {
        StringBuilder sb = new StringBuilder();
        for (int x : xs) sb.append(sb.isEmpty() ? "" : " ").append(x);
        return sb.toString();
    }

    /** 只显示非终结符和数字的值，运算符位置显示成 · */
    static String showValues(List<String> symbols, List<Integer> values) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < symbols.size(); i++) {
            String sym = symbols.get(i);
            sb.append(sb.isEmpty() ? "" : " ").append(sym.equals("n") || Character.isUpperCase(sym.charAt(0)) ? values.get(i) : "·");
        }
        return sb.toString();
    }
}
