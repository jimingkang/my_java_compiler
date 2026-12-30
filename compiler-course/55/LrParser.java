import java.util.ArrayList;
import java.util.List;

/**
 * 通用的 LR 驱动程序：不管表是 SLR、LR(1) 还是 LALR(1) 造的，解析过程都一样。
 *
 * 栈里每一格是一对（状态, 解析树节点）：
 * <ul>
 *   <li>ACTION = sN：把当前 token 做成叶子节点，和状态 N 一起压栈，读下一个 token</li>
 *   <li>ACTION = rK：规则 K 是 A → X1…Xn，弹出 n 格，这 n 个节点成为新节点 A 的孩子；
 *       再看露出来的栈顶状态 s，压入（GOTO[s, A], A）</li>
 *   <li>ACTION = acc：接受，栈里那棵树就是结果</li>
 * </ul>
 * 栈上的符号都是"已经认出来的东西"，一边归约一边把树从下往上拼起来。
 */
public class LrParser {
    final Grammar g;
    final LrTable table;
    public boolean trace = true;

    public LrParser(Grammar augmented, LrTable table) { this.g = augmented; this.table = table; }

    public Node parse(List<Token> input) {
        List<Integer> states = new ArrayList<>(List.of(0));
        List<Node> nodes = new ArrayList<>(List.of(new Node("$", true)));
        int pos = 0, step = 1;
        if (trace) System.out.printf("%-4s %-20s %-26s %-18s %s%n", "步", "状态栈", "符号栈", "剩余输入", "动作");
        while (true) {
            int s = states.get(states.size() - 1);
            Token tok = input.get(pos);
            LrTable.Action act = table.action.get(s).get(tok.type());
            String st = String.join(" ", states.stream().map(String::valueOf).toList());
            String sy = String.join(" ", nodes.stream().map(n -> n.symbol).toList());
            String rest = String.join(" ", input.subList(pos, input.size()).stream().map(Token::type).toList());
            if (act == null) {
                log(step, st, sy, rest, "错误：状态 " + s + " 遇到 " + tok.type() + " 没有动作，期望 " + table.action.get(s).keySet());
                throw new IllegalStateException("语法错误：在 " + tok + " 处，期望 " + table.action.get(s).keySet());
            }
            switch (act.kind()) {
                case 'a' -> {
                    log(step, st, sy, rest, "接受");
                    return nodes.get(nodes.size() - 1);
                }
                case 's' -> {
                    Node leaf = new Node(tok.type(), true);
                    leaf.text = tok.text();
                    states.add(act.n());
                    nodes.add(leaf);
                    pos++;
                    log(step++, st, sy, rest, act + "：移进 " + tok);
                }
                default -> {
                    Grammar.Production p = g.prods.get(act.n());
                    Node parent = new Node(p.lhs(), false);
                    int n = p.rhs().size();
                    parent.children.addAll(nodes.subList(nodes.size() - n, nodes.size()));
                    for (int k = 0; k < n; k++) {
                        states.remove(states.size() - 1);
                        nodes.remove(nodes.size() - 1);
                    }
                    int exposed = states.get(states.size() - 1);
                    int to = table.gotoTable.get(exposed).get(p.lhs());
                    states.add(to);
                    nodes.add(parent);
                    log(step++, st, sy, rest, act + "：归约 " + p + "，GOTO[" + exposed + ", " + p.lhs() + "] = " + to);
                }
            }
        }
    }

    void log(int step, String st, String sy, String rest, String action) {
        if (trace) System.out.printf("%-4d %-20s %-26s %-18s %s%n", step, st, sy, rest, action);
    }
}
