import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 第 51、52 章：LR 状态机的缺陷与改进。
 *
 *   缺陷：LR(0) 点到末尾就归约，表达式文法里 [E → T •] 和 [T → T • * F] 在同一个状态，冲突。
 *   改进一（SLR）：只在下一个 token ∈ FOLLOW(E) 时才归约。* 不在 FOLLOW(E) 里，冲突消失。
 *   改进二（LR(1)）：FOLLOW 是整个文法的统计，太粗；给每个项目带上自己的向前看符号，更精确。
 *
 * 用法：java -cp out Main                        表达式文法：SLR 就够了
 *       java -cp out Main grammars/pointer.g      SLR 冲突，LR(1) 没问题
 *       java -cp out Main grammars/pointer.g --states   打印 LR(1) 的全部状态
 */
public class Main {
    public static void main(String[] args) throws Exception {
        String file = args.length > 0 && !args[0].startsWith("--") ? args[0] : "grammars/expr.g";
        boolean states = String.join(" ", args).contains("--states");
        Grammar g = Grammar.parse(Files.readString(Path.of(file))).augmented();
        System.out.println(file + "：");
        g.print();

        Lr0Automaton lr0 = new Lr0Automaton(g);
        System.out.println("\n① LR(0)：" + lr0.states.size() + " 个状态");
        var c0 = lr0.conflicts();
        if (c0.isEmpty()) System.out.println("  没有冲突");
        c0.forEach(c -> System.out.println("  " + c));

        FirstSet f = new FirstSet(g);
        FollowSet fo = new FollowSet(g, f);
        System.out.println("\n② SLR(1)：同一个状态机，归约时看 FOLLOW 集");
        fo.print();
        LrTable slr = LrTable.slr(g, lr0, fo);
        slr.print();
        if (slr.conflicts.isEmpty()) System.out.println("  SLR 没有冲突");
        slr.conflicts.forEach(c -> System.out.println("  SLR " + c));

        Lr1Automaton lr1 = new Lr1Automaton(g);
        LrTable t1 = LrTable.lr1(g, lr1);
        System.out.println("\n③ LR(1)：每个项目带自己的向前看符号，" + lr1.states.size() + " 个状态");
        if (states) lr1.print();
        t1.print();
        if (t1.conflicts.isEmpty()) System.out.println("  LR(1) 没有冲突");
        t1.conflicts.forEach(c -> System.out.println("  LR(1) " + c));
    }
}
