import java.util.List;
import java.util.Map;

/**
 * 写法二：优先级爬升（precedence climbing）。
 *
 * LayeredParser 里 10 个方法长得一模一样，只是运算符和"下一层"不同。
 * 把"哪个运算符属于哪一层"写成一张表，10 个方法就合并成一个：
 *
 *   binary(minPrec):
 *       left = cast()
 *       while 当前 token 是二元运算符 且 它的级别 >= minPrec:
 *           op = 当前运算符；前进
 *           right = binary(级别(op) + 1)     ← 右边只收"更紧"的运算符
 *           left = Binary(op, left, right)
 *       return left
 *
 * 为什么右边用"级别 + 1"：解析 1 - 2 - 3 时，第一个 - 的右边调用 binary(10)，
 * 遇到第二个 -（级别 9 < 10）就停下，只拿到 2，于是得到 (1 - 2) - 3，左结合。
 * 如果右边用"级别"本身，就会把第二个 - 也吃进去，得到 1 - (2 - 3)，变成右结合。
 */
public class ClimbingParser extends ParserBase {
    /** 数字越大越紧。和 LayeredParser 的方法一一对应 */
    static final Map<String, Integer> PREC = Map.ofEntries(
            Map.entry("||", 1),
            Map.entry("&&", 2),
            Map.entry("|", 3),
            Map.entry("^", 4),
            Map.entry("&", 5),
            Map.entry("==", 6), Map.entry("!=", 6),
            Map.entry("<", 7), Map.entry(">", 7), Map.entry("<=", 7), Map.entry(">=", 7),
            Map.entry("<<", 8), Map.entry(">>", 8),
            Map.entry("+", 9), Map.entry("-", 9),
            Map.entry("*", 10), Map.entry("/", 10), Map.entry("%", 10));

    public ClimbingParser(List<Token> toks) { super(toks); }

    private int prec(Token t) {
        if (t.kind() != Token.Kind.OP) return 0;
        return PREC.getOrDefault(t.text(), 0);       // 不是二元运算符（如 ) ; ? =）返回 0，循环自然停下
    }

    @Override
    protected Expr logicalOr() { return binary(1); }

    private Expr binary(int minPrec) {
        Expr left = cast();
        while (prec(peek()) >= minPrec && prec(peek()) > 0) {
            String op = advance().text();
            Expr right = binary(PREC.get(op) + 1);
            left = new Binary(op, left, right);
        }
        return left;
    }
}
