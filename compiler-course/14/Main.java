/**
 * 第 14 章：在简单 NFA 的基础上构造更复杂的 NFA——连接 ab 和闭包 a* a+ a?。
 *
 * 用法：
 *   java Main                  # 跑内置例子
 *   java Main '[a-z]+[0-9]?'  # 构造自己的正则（本章还不支持 | 和括号）
 */
public class Main {
    public static void main(String[] args) {
        String[] samples = args.length > 0 ? args : new String[]{"ab", "a*", "a+", "a?", "[a-z][0-9]*", "a|b"};
        for (String re : samples) {
            Nfa.resetCounter();
            System.out.println("regex: " + re);
            try {
                NfaPair p = new NfaMachineConstructor(re).rule("MATCH", 0);
                NfaPrinter.print(p.start);
            } catch (IllegalArgumentException e) {
                System.out.println("  error: " + e.getMessage());
            }
        }
    }
}
