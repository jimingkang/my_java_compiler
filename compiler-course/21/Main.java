import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 第 21 章：完整的词法分析器生成流程
 *
 *   规则文件 --宏展开--> 正则 --Thompson--> NFA --子集构造--> DFA --最小化--> 最小 DFA --查表--> token
 *
 * 用法：echo 'if iffy x1>=3.14; else .5' | java Main [rules.lex]
 */
public class Main {
    public static void main(String[] args) throws Exception {
        RegularExpressionHandler h = RegularExpressionHandler.parseSpec(
                Files.readString(Path.of(args.length > 0 ? args[0] : "rules.lex")));
        Nfa start = NfaMachineConstructor.buildMachine(h.rules());
        Dfa dfa = new DfaConstructor().build(start);
        Dfa min = new MinimizeDfa().minimize(dfa);
        System.out.printf("NFA %d 个状态 -> DFA %d 个状态 -> 最小 DFA %d 个状态%n",
                NfaPrinter.collect(start).size(), dfa.size(), min.size());
        min.print();

        String src = new String(System.in.readAllBytes());
        System.out.println();
        int i = 0;
        while (i < src.length()) {
            int[] m = min.longestMatch(src, i);
            int[] d = dfa.longestMatch(src, i);
            if (m == null || m[0] == i) {
                System.out.println("ERROR    '" + CharUtil.show(src.charAt(i)) + "'");
                i++;
                continue;
            }
            String action = min.accept[m[1]];
            if (d == null || d[0] != m[0] || !dfa.accept[d[1]].equals(action))
                System.out.println("!! 最小化前后结果不一致");
            if (!action.equals("WS")) System.out.printf("%-8s %s%n", action, src.substring(i, m[0]));
            i = m[0];
        }
    }
}
