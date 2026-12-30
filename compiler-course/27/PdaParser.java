import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * 用 PDA 做自顶向下的语法分析——第 3 章那六条规则，不用递归，改用一个显式的栈。
 *
 * <pre>
 *   statements  -> expression ; statements | ε
 *   expression  -> term expression'
 *   expression' -> + term expression' | ε
 *   term        -> factor term'
 *   term'       -> * factor term' | ε
 *   factor      -> NUM_OR_ID | ( expression )
 * </pre>
 *
 * 递归下降里，"调用 term() 之后还要回来处理 expression'"这件事记在 Java 的调用栈里。
 * 这里把它显式化：栈里放的就是"接下来还要识别的符号"。
 * <ul>
 *   <li>栈顶是终结符：必须和当前 token 一样，一样就弹掉、读下一个</li>
 *   <li>栈顶是非终结符：看当前 token 选一条规则，弹出它，把规则右边倒着压进去</li>
 * </ul>
 * "看当前 token 选规则"在这一章还是写死在 switch 里的；第 33–34 章把它变成一张表。
 */
public class PdaParser {
    final List<Token> tokens;
    int pos = 0;

    PdaParser(List<Token> tokens) { this.tokens = tokens; }

    /** 数字和标识符在这套文法里是同一种 token */
    String look() {
        String t = tokens.get(pos).type();
        return t.equals("NUM") || t.equals("ID") ? "NUM_OR_ID" : t;
    }

    boolean parse() {
        Deque<String> stack = new ArrayDeque<>();
        stack.push("statements");
        int step = 1;
        System.out.printf("%-4s %-44s %-10s %s%n", "步", "栈（左边是栈顶）", "当前", "动作");
        while (!stack.isEmpty()) {
            String top = stack.pop();
            String la = look();
            String before = top + (stack.isEmpty() ? "" : " " + String.join(" ", stack));
            String action;
            switch (top) {
                case "statements" -> {
                    if (la.equals("$")) action = "输入结束，statements -> ε";
                    else { push(stack, "expression", ";", "statements"); action = "statements -> expression ; statements"; }
                }
                case "expression" -> { push(stack, "term", "expression'"); action = "expression -> term expression'"; }
                case "expression'" -> {
                    if (la.equals("+")) { push(stack, "+", "term", "expression'"); action = "看到 +，expression' -> + term expression'"; }
                    else action = "看到 " + la + "，加法结束，expression' -> ε";
                }
                case "term" -> { push(stack, "factor", "term'"); action = "term -> factor term'"; }
                case "term'" -> {
                    if (la.equals("*")) { push(stack, "*", "factor", "term'"); action = "看到 *，term' -> * factor term'"; }
                    else action = "看到 " + la + "，乘法结束，term' -> ε";
                }
                case "factor" -> {
                    if (la.equals("NUM_OR_ID")) { push(stack, "NUM_OR_ID"); action = "factor -> NUM_OR_ID"; }
                    else if (la.equals("(")) { push(stack, "(", "expression", ")"); action = "factor -> ( expression )"; }
                    else return error(step, before, la, "factor 只能以数字、变量或 ( 开头");
                }
                default -> {                                     // 终结符：匹配
                    if (!top.equals(la)) return error(step, before, la, "期望 " + top);
                    action = "匹配 " + tokens.get(pos).text();
                    pos++;
                }
            }
            System.out.printf("%-4d %-44s %-10s %s%n", step++, before, la, action);
        }
        if (!look().equals("$")) return error(step, "(空)", look(), "栈已经空了，输入却没读完");
        System.out.printf("%-4d %-44s %-10s %s%n", step, "(空)", "$", "栈空，输入也读完：接受");
        return true;
    }

    /** 规则右边倒着压，这样右边第一个符号在栈顶 */
    static void push(Deque<String> stack, String... rhs) {
        for (int i = rhs.length - 1; i >= 0; i--) stack.push(rhs[i]);
    }

    boolean error(int step, String stack, String la, String msg) {
        System.out.printf("%-4d %-44s %-10s 错误：%s%n", step, stack, la, msg);
        return false;
    }
}
