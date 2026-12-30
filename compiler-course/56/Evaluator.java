/**
 * 在解析树上求值（只认表达式文法的几种形状）：
 *   NUM、( E )、E op E，以及只有一个孩子的节点（值原样往上传）。
 */
public class Evaluator {
    public static long eval(Node n) {
        if (n.terminal) return Long.parseLong(n.text);
        var c = n.children;
        if (c.size() == 1) return eval(c.get(0));
        if (c.size() == 3 && c.get(0).symbol.equals("(")) return eval(c.get(1));
        if (c.size() == 3) {
            long a = eval(c.get(0)), b = eval(c.get(2));
            return switch (c.get(1).symbol) {
                case "+" -> a + b;
                case "-" -> a - b;
                case "*" -> a * b;
                case "/" -> a / b;
                case "^" -> (long) Math.pow(a, b);
                default -> throw new IllegalStateException("不认识的运算符 " + c.get(1).symbol);
            };
        }
        throw new IllegalStateException("不认识的节点 " + n.symbol);
    }

    /** 把解析树写回带括号的式子，一眼看出谁先算 */
    public static String show(Node n) {
        if (n.terminal) return n.text;
        var c = n.children;
        if (c.size() == 1) return show(c.get(0));
        if (c.get(0).symbol.equals("(")) return show(c.get(1));
        return "(" + show(c.get(0)) + " " + c.get(1).symbol + " " + show(c.get(2)) + ")";
    }
}
