/**
 * 第 20 章：DFA 最小化算法——打印每一轮划分，观察等价状态如何被合并。
 *
 * 用法：
 *   java Main                  # 内置例子 (a|b)*abb
 *   java Main 'a(b|c)*d'
 */
public class Main {
    public static void main(String[] args) {
        String re = args.length > 0 ? args[0] : "(a|b)*abb";
        NfaPair p = new NfaMachineConstructor(re).rule("MATCH", 0);
        Dfa dfa = new DfaConstructor().build(p.start);
        System.out.println("regex: " + re + "\n子集构造得到的 DFA（" + dfa.size() + " 个状态）:");
        dfa.print();
        System.out.println("\n划分过程:");
        Dfa min = new MinimizeDfa().trace(true).minimize(dfa);
        System.out.println("\n最小 DFA（" + min.size() + " 个状态）:");
        min.print();
    }
}
