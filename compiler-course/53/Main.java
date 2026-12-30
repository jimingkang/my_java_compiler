import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 第 53 章：LR(1) 有限状态机的压缩——合并核心相同的状态，得到 LALR(1)。
 *
 * 用法：java -cp out Main                            表达式文法：22 个状态压成 12 个
 *       java -cp out Main grammars/pointer.g          SLR 不行，LALR 可以
 *       java -cp out Main grammars/lalr-conflict.g    LR(1) 可以，LALR 合并出归约-归约冲突
 *       java -cp out Main grammars/expr.g --states    打印合并前后的全部状态
 */
public class Main {
    public static void main(String[] args) throws Exception {
        String file = args.length > 0 && !args[0].startsWith("--") ? args[0] : "grammars/expr.g";
        boolean states = String.join(" ", args).contains("--states");
        Grammar g = Grammar.parse(Files.readString(Path.of(file))).augmented();
        System.out.println(file + "：");
        g.print();

        Lr1Automaton lr1 = new Lr1Automaton(g);
        Lalr lalr = new Lalr(lr1);
        LrTable t1 = LrTable.lr1(g, lr1);
        LrTable t2 = LrTable.lr1(g, lalr.automaton);
        System.out.println("\nLR(1)  ：" + lr1.states.size() + " 个状态，冲突 " + t1.conflicts.size() + " 个");
        System.out.println("LALR(1)：" + lalr.automaton.states.size() + " 个状态，冲突 " + t2.conflicts.size() + " 个");

        Map<Integer, List<Integer>> groups = new LinkedHashMap<>();
        for (int i = 0; i < lalr.mapping.length; i++) groups.computeIfAbsent(lalr.mapping[i], k -> new ArrayList<>()).add(i);
        System.out.println("\n合并情况（核心相同的 LR(1) 状态合成一个 LALR 状态）：");
        for (var e : groups.entrySet()) {
            if (e.getValue().size() < 2) continue;
            System.out.println("  LR(1) " + e.getValue().stream().map(i -> "I" + i).toList() + " → LALR I" + e.getKey());
            for (int i : e.getValue()) System.out.println("      I" + i + "  " + String.join(" ", lr1.show(lr1.states.get(i))));
            System.out.println("      合并后  " + String.join(" ", lalr.automaton.show(lalr.automaton.states.get(e.getKey()))));
        }
        if (groups.values().stream().allMatch(l -> l.size() < 2)) System.out.println("  没有可以合并的状态");

        if (!t2.conflicts.isEmpty()) {
            System.out.println("\nLALR(1) 的冲突（合并时把向前看符号并在一起造成的）：");
            t2.conflicts.forEach(c -> System.out.println("  " + c));
        }
        if (states) {
            System.out.println("\n===== LR(1) =====");
            lr1.print();
            System.out.println("\n===== LALR(1) =====");
            lalr.automaton.print();
        }
    }
}
