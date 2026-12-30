import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * 表驱动的 LL(1) 解析器，也就是"下推自动机 + 一张表"。
 *
 * 栈里放的是"还没处理的文法符号"（每个符号对应解析树上一个还没长完的节点）：
 * <ul>
 *   <li>栈顶是终结符：必须和下一个 token 相同，相同就弹出、读下一个 token（匹配）</li>
 *   <li>栈顶是非终结符 A：查表 M[A, 下一个 token] 得到 A → X1…Xn，弹出 A，把 Xn…X1 倒着压进去（展开）</li>
 *   <li>栈里只剩 $，输入也到了 $：接受</li>
 * </ul>
 */
public class LLParser {
    public interface Table { Grammar.Production get(String nonterminal, String token); }

    final Grammar g;
    final Table table;
    public boolean trace = true;

    public LLParser(Grammar g, Table table) { this.g = g; this.table = table; }

    public Node parse(List<Token> input) {
        Node root = new Node(g.start, false);
        Deque<Node> stack = new ArrayDeque<>();
        stack.push(new Node("$", true));
        stack.push(root);
        int pos = 0, step = 1;
        if (trace) System.out.printf("%-4s %-44s %-20s %s%n", "步", "栈（左边是栈顶）", "剩余输入", "动作");
        while (true) {
            Node top = stack.peek();
            Token tok = input.get(pos);
            String stackText = String.join(" ", stack.stream().map(n -> n.symbol).toList());
            String rest = String.join(" ", input.subList(pos, input.size()).stream().map(Token::type).toList());
            String action;
            if (top.symbol.equals("$") && tok.type().equals("$")) {
                log(step, stackText, rest, "接受");
                return root;
            } else if (top.terminal) {
                if (!top.symbol.equals(tok.type()))
                    throw error(step, stackText, rest, "期望 " + top.symbol + "，实际是 " + tok);
                top.text = tok.text();
                stack.pop();
                pos++;
                action = "匹配 " + tok;
            } else {
                Grammar.Production p = table.get(top.symbol, tok.type());
                if (p == null)
                    throw error(step, stackText, rest, "表格 M[" + top.symbol + ", " + tok.type() + "] 是空的，"
                            + top.symbol + " 不能以 " + tok.type() + " 开头");
                stack.pop();
                for (String s : p.rhs()) top.children.add(new Node(s, g.isTerminal(s)));
                for (int i = p.rhs().size() - 1; i >= 0; i--) stack.push(top.children.get(i));
                action = "M[" + top.symbol + ", " + tok.type() + "] = " + p;
            }
            log(step++, stackText, rest, action);
        }
    }

    void log(int step, String stack, String rest, String action) {
        if (trace) System.out.printf("%-4d %-44s %-20s %s%n", step, stack, rest, action);
    }

    RuntimeException error(int step, String stack, String rest, String msg) {
        log(step, stack, rest, "错误：" + msg);
        return new IllegalStateException("语法错误：" + msg);
    }
}
