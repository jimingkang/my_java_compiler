/**
 * 第 18 章：NFA 转 DFA 的算法（子集构造）——打印每个 DFA 状态对应的 NFA 状态集合。
 *
 * 用法：
 *   java Main                  # 内置例子 a(b|c)*d
 *   java Main '(a|b)*abb'      # 龙书上的经典例子
 */
public class Main {
    public static void main(String[] args) {
        String re = args.length > 0 ? args[0] : "a(b|c)*d";
        NfaPair p = new NfaMachineConstructor(re).rule("MATCH", 0);
        System.out.println("regex: " + re + "\nNFA:");
        NfaPrinter.print(p.start);
        System.out.println("\n子集构造:");
        Dfa dfa = new DfaConstructor().trace(true).build(p.start);
        System.out.println("\nDFA（* 表示接受状态）:");
        dfa.print();
    }
}
