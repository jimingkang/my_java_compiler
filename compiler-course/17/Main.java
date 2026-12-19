import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 第 17 章：用 NFA 做词法分析——在输入中反复寻找"最长匹配"。
 *
 * 多条规则都能匹配时：先比长度（最长匹配），长度相同比规则顺序（先写的优先）。
 * 所以 "if" 是 IF，"iffy" 是 ID。
 *
 * 用法：
 *   echo 'if iffy x1>=3.14;' | java Main [rules.lex]
 *   echo 'ab' | java Main -t       # -t 打印每一步的 NFA 状态集合
 */
public class Main {
    public static void main(String[] args) throws Exception {
        boolean trace = false;
        String file = "rules.lex";
        for (String a : args) { if (a.equals("-t")) trace = true; else file = a; }

        RegularExpressionHandler h = RegularExpressionHandler.parseSpec(Files.readString(Path.of(file)));
        Nfa start = NfaMachineConstructor.buildMachine(h.rules());
        NfaInterpreter it = new NfaInterpreter(start).trace(trace);

        String src = new String(System.in.readAllBytes());
        int i = 0;
        while (i < src.length()) {
            int[] m = it.longestMatch(src, i);
            if (m == null || m[0] == i) {
                System.out.println("ERROR    '" + CharUtil.show(src.charAt(i)) + "'");
                i++;
                continue;
            }
            String action = h.rules().get(m[1]).action;
            if (!action.equals("WS")) System.out.printf("%-8s %s%n", action, src.substring(i, m[0]));
            i = m[0];
        }
    }
}
