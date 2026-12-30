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
 * 第 47、48 章：在归约的时候生成代码。
 *
 * 和第 46 章用的是同一张表、同一个驱动循环，只改了两处：
 * <ul>
 *   <li>栈格里的值不再是数字，而是"这个值放在哪里"：一个常量、一个变量名，或者一个临时变量 t0、t1 …</li>
 *   <li>归约 E → E + T、T → T * F 时，生成一条三地址码 tK = 左 op 右，把 tK 作为新符号的值</li>
 * </ul>
 * 自底向上解析天然适合生成代码：归约的时候，右边每个符号的值都已经算好、就在栈上，
 * 而且归约的顺序正好就是计算的顺序（先乘后加）。
 */
public class CodeGen {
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

    /** 词法：数字和变量名都是 n（第 3 章的 NUM_OR_ID），其他字符原样 */
    static List<Tok> lex(String src) {
        List<Tok> out = new ArrayList<>();
        for (int i = 0; i < src.length(); i++) {
            char c = src.charAt(i);
            if (Character.isWhitespace(c)) continue;
            if (Character.isLetterOrDigit(c) || c == '_') {
                int j = i;
                while (j + 1 < src.length() && (Character.isLetterOrDigit(src.charAt(j + 1)) || src.charAt(j + 1) == '_')) j++;
                out.add(new Tok('n', src.substring(i, j + 1)));
                i = j;
            } else out.add(new Tok(c, String.valueOf(c)));
        }
        out.add(new Tok('$', "$"));
        return out;
    }

    static int temps = 0;
    static final List<String> code = new ArrayList<>();

    static List<String> generate(String src) {
        temps = 0;
        code.clear();
        List<Tok> in = lex(src);
        List<Integer> states = new ArrayList<>(List.of(0));
        List<String> symbols = new ArrayList<>(List.of("$"));
        List<String> values = new ArrayList<>(List.of(""));     // 和状态一一对应：值放在哪里；运算符的位置放空串
        int pos = 0, step = 1;
        System.out.printf("%-4s %-16s %-14s %-18s %-12s %s%n", "步", "状态栈", "符号栈", "值（放在哪里）", "剩余输入", "动作");
        while (true) {
            int s = states.get(states.size() - 1);
            Tok t = in.get(pos);
            int col = COLS.indexOf(t.type());
            String act = col < 0 ? "" : ACTION[s][col];
            StringBuilder rest = new StringBuilder();
            for (Tok x : in.subList(pos, in.size())) rest.append(x.text());
            String row = String.format("%-4d %-16s %-14s %-18s %-12s ", step++, join(states), String.join(" ", symbols),
                    showValues(symbols, values), rest);
            if (act.isEmpty()) {
                System.out.println(row + "错误：状态 " + s + " 遇到 " + t.text() + " 没有动作");
                return null;
            }
            if (act.equals("acc")) {
                System.out.println(row + "接受，结果在 " + values.get(values.size() - 1));
                return code;
            }
            int n = Integer.parseInt(act.substring(1));
            if (act.charAt(0) == 's') {
                states.add(n);
                symbols.add(t.type() == 'n' ? "n" : t.text());
                values.add(t.type() == 'n' ? t.text() : "");
                pos++;
                System.out.println(row + act + "：移进 " + t.text());
            } else {
                int k = LEN[n];
                List<String> v = new ArrayList<>(values.subList(values.size() - k, values.size()));    // 右边各符号的值
                for (int i = 0; i < k; i++) {
                    states.remove(states.size() - 1);
                    symbols.remove(symbols.size() - 1);
                    values.remove(values.size() - 1);
                }
                String emitted = "";
                String value = switch (n) {
                    case 1, 3 -> {                         // E → E + T、T → T * F：生成一条指令
                        String t0 = "t" + temps++;
                        emitted = t0 + " = " + v.get(0) + " " + (n == 1 ? "+" : "*") + " " + v.get(2);
                        code.add(emitted);
                        yield t0;
                    }
                    case 6 -> v.get(1);                    // F → ( E )：括号不产生代码
                    default -> v.get(0);                   // E → T, T → F, F → n：位置原样往上传
                };
                int exposed = states.get(states.size() - 1);
                int to = GOTO[exposed]["ETF".indexOf(LHS[n])];
                states.add(to);
                symbols.add(LHS[n]);
                values.add(value);
                System.out.println(row + act + "：归约 " + PRODS[n] + (emitted.isEmpty() ? "" : "，生成 " + emitted));
            }
        }
    }

    static String join(List<Integer> xs) {
        StringBuilder sb = new StringBuilder();
        for (int x : xs) sb.append(sb.isEmpty() ? "" : " ").append(x);
        return sb.toString();
    }

    /** 只显示非终结符和 n 的值，运算符位置显示成 · */
    static String showValues(List<String> symbols, List<String> values) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < symbols.size(); i++) {
            String sym = symbols.get(i);
            sb.append(sb.isEmpty() ? "" : " ").append(sym.equals("n") || Character.isUpperCase(sym.charAt(0)) ? values.get(i) : "·");
        }
        return sb.toString();
    }
}
