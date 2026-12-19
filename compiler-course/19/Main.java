import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 第 19 章：NFA 转 DFA 的代码实现——把整个规则文件编译成 DFA 转移表，
 * 再用"查表"做词法分析，并和第 17 章的 NFA 结果对比。
 *
 * 用法：echo 'if iffy x1>=3.14;' | java Main [rules.lex]
 */
public class Main {
    public static void main(String[] args) throws Exception {
        RegularExpressionHandler h = RegularExpressionHandler.parseSpec(
                Files.readString(Path.of(args.length > 0 ? args[0] : "rules.lex")));
        Nfa start = NfaMachineConstructor.buildMachine(h.rules());
        Dfa dfa = new DfaConstructor().build(start);
        System.out.println("NFA " + NfaPrinter.collect(start).size() + " 个状态 -> DFA " + dfa.size() + " 个状态");
        dfa.print();

        String src = new String(System.in.readAllBytes());
        NfaInterpreter nfa = new NfaInterpreter(start);
        System.out.println();
        int i = 0;
        while (i < src.length()) {
            int[] m = dfa.longestMatch(src, i);
            int[] n = nfa.longestMatch(src, i);
            if (m == null || m[0] == i) {
                System.out.println("ERROR    '" + CharUtil.show(src.charAt(i)) + "'");
                i++;
                continue;
            }
            String action = dfa.accept[m[1]];
            if (n == null || n[0] != m[0] || !h.rules().get(n[1]).action.equals(action))
                System.out.println("!! NFA 和 DFA 结果不一致");
            if (!action.equals("WS")) System.out.printf("%-8s %s%n", action, src.substring(i, m[0]));
            i = m[0];
        }
    }
}
