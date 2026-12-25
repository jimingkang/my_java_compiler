import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;

/**
 * 调度场算法（shunting-yard，Dijkstra 提出）：一个操作数栈 + 一个运算符栈，边读边算。
 *
 * 规则：读到运算符 op 时，只要运算符栈顶的运算符"不比 op 松"（左结合时：级别 >= op），
 *       就先把栈顶算掉；然后把 op 压栈。读到 ( 直接压栈；读到 ) 一直算到 (。读完后把栈里剩下的都算掉。
 *
 * 这和 LALR 决定"移进还是归约"是同一个道理：栈顶运算符更紧（或同级左结合）=> 归约（先算它）；否则 => 移进。
 *
 * 用法：java -cp out ShuntingYard "1+2*3"
 *       java -cp out ShuntingYard "(1+2)*3-4/2"
 *       java -cp out ShuntingYard "2^3^2"         ^ 在这里当作乘方（右结合），注意 C 里的 ^ 是异或
 */
public class ShuntingYard {
    static final Map<String, Integer> PREC = Map.of("+", 1, "-", 1, "*", 2, "/", 2, "^", 3);
    static final Map<String, Boolean> RIGHT = Map.of("^", true);

    final Deque<Integer> values = new ArrayDeque<>();
    final Deque<String> ops = new ArrayDeque<>();

    static List<String> tokens(String src) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < src.length(); i++) {
            char c = src.charAt(i);
            if (Character.isWhitespace(c)) continue;
            if (Character.isDigit(c)) {
                int s = i;
                while (i + 1 < src.length() && Character.isDigit(src.charAt(i + 1))) i++;
                out.add(src.substring(s, i + 1));
            } else {
                out.add(String.valueOf(c));
            }
        }
        return out;
    }

    /** 弹出一个运算符和两个操作数，算完把结果压回去 */
    String reduce() {
        String op = ops.pop();
        int r = values.pop(), l = values.pop();
        int v = switch (op) {
            case "+" -> l + r;
            case "-" -> l - r;
            case "*" -> l * r;
            case "/" -> l / r;
            default -> (int) Math.pow(l, r);
        };
        values.push(v);
        return "算 " + l + op + r + "=" + v;
    }

    void row(String read, String note) {
        List<Integer> vs = new ArrayList<>(values);
        java.util.Collections.reverse(vs);
        List<String> os = new ArrayList<>(ops);
        java.util.Collections.reverse(os);
        System.out.printf("%-6s %-16s %-14s %s%n", read, vs.toString(), os.toString(), note);
    }

    int run(String src) {
        System.out.printf("%-6s %-16s %-14s %s%n", "读到", "操作数栈(右=顶)", "运算符栈(右=顶)", "说明");
        for (String t : tokens(src)) {
            if (Character.isDigit(t.charAt(0))) {
                values.push(Integer.parseInt(t));
                row(t, "压入操作数");
            } else if (t.equals("(")) {
                ops.push(t);
                row(t, "压入");
            } else if (t.equals(")")) {
                while (!ops.peek().equals("(")) row("", reduce() + "（遇到右括号，算到左括号为止）");
                ops.pop();
                row(t, "弹掉左括号");
            } else {
                while (!ops.isEmpty() && !ops.peek().equals("(") && shouldReduceFirst(ops.peek(), t)) {
                    String top = ops.peek();
                    row("", reduce() + "（栈顶 " + top + " 不比 " + t + " 松，先算它）");
                }
                String note = "压入";
                if (!ops.isEmpty() && !ops.peek().equals("(")) {
                    note = ops.peek().equals(t) ? "压入（同级但右结合，栈顶的先不算）" : "压入（" + t + " 比栈顶 " + ops.peek() + " 紧）";
                }
                ops.push(t);
                row(t, note);
            }
        }
        while (!ops.isEmpty()) row("结束", reduce());
        return values.pop();
    }

    /** 栈顶 top 是否应该在 op 之前先算 */
    static boolean shouldReduceFirst(String top, String op) {
        int pt = PREC.get(top), po = PREC.get(op);
        return RIGHT.getOrDefault(op, false) ? pt > po : pt >= po;
    }

    public static void main(String[] args) {
        String src = args.length > 0 ? args[0] : "1+2*3";
        System.out.println(src + " = " + new ShuntingYard().run(src));
    }
}
