import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 第 49、50 章：构建 LR 语法的有限状态自动机（LR(0) 项目集规范族）。
 *
 * 用法：java -cp out Main                       表达式文法：12 个状态，有 LR(0) 冲突
 *       java -cp out Main grammars/lr0-ok.g      一个没有 LR(0) 冲突的文法
 */
public class Main {
    public static void main(String[] args) throws Exception {
        String file = args.length > 0 ? args[0] : "grammars/expr.g";
        Grammar g = Grammar.parse(Files.readString(Path.of(file))).augmented();
        System.out.println(file + "（加了第 0 条 " + g.prods.get(0) + "，归约到它就是接受）：");
        g.print();

        Lr0Automaton a = new Lr0Automaton(g);
        System.out.println("\nLR(0) 状态机，共 " + a.states.size() + " 个状态（每个状态后面是它的转移）：");
        a.print();

        var conflicts = a.conflicts();
        System.out.println();
        if (conflicts.isEmpty()) System.out.println("没有冲突：这是 LR(0) 文法，点到末尾就可以放心归约。");
        else {
            System.out.println("LR(0) 冲突（点到末尾就归约、不看下一个 token，会和移进打架）：");
            conflicts.forEach(c -> System.out.println("  " + c));
            System.out.println("第 51、52 章讲怎么用向前看的 token 解决。");
        }
    }
}
