/**
 * 第 13 章：由简单到复杂构建 NFA——单字符、.、字符集。
 *
 * 用法：
 *   java Main                  # 跑内置例子
 *   java Main '[0-9a-f]'       # 构造自己的正则（本章只支持单个 term）
 */
public class Main {
    public static void main(String[] args) {
        String[] samples = args.length > 0 ? args : new String[]{"a", ".", "[0-9a-f]", "[^a-z]", "\\n", "a*"};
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
