import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 第 54、55 章：LR 跳转表的构建，以及利用跳转表实现语法解析。
 *
 *   文法 → LALR(1) 状态机 → ACTION / GOTO 表 → 通用驱动程序 → 解析树
 *
 * 用法：java -cp out Main                                    表达式文法，解析 1+2*3
 *       java -cp out Main grammars/expr.g "(1+2)*3"
 *       java -cp out Main grammars/pointer.g "*p = x"
 *       java -cp out Main grammars/expr.g "1+2*3" --slr       换成 SLR 表（还有 --lr1）
 */
public class Main {
    public static void main(String[] args) throws Exception {
        List<String> pos = new ArrayList<>();
        String kind = "lalr";
        for (String a : args) {
            if (a.equals("--slr")) kind = "slr";
            else if (a.equals("--lr1")) kind = "lr1";
            else pos.add(a);
        }
        String file = pos.size() > 0 ? pos.get(0) : "grammars/expr.g";
        String src = pos.size() > 1 ? pos.get(1) : "1+2*3";
        Grammar g = Grammar.parse(Files.readString(Path.of(file))).augmented();
        System.out.println(file + "：");
        g.print();

        LrTable table = switch (kind) {
            case "slr" -> LrTable.slr(g, new Lr0Automaton(g), new FollowSet(g, new FirstSet(g)));
            case "lr1" -> LrTable.lr1(g, new Lr1Automaton(g));
            default -> LrTable.lr1(g, new Lalr(new Lr1Automaton(g)).automaton);
        };
        System.out.println("\n" + kind.toUpperCase() + " 跳转表（s=移进并转到该状态，r=按第几条规则归约，acc=接受；竖线右边是 GOTO）：");
        table.print();
        if (!table.conflicts.isEmpty()) {
            System.out.println("\n冲突（表里保留先填的动作）：");
            table.conflicts.forEach(c -> System.out.println("  " + c));
        }

        System.out.println("\n解析 " + src + "：");
        try {
            Node tree = new LrParser(g, table).parse(Lexer.tokenize(src, g.terminals));
            System.out.println("\n解析树：");
            tree.print();
        } catch (IllegalStateException e) {
            System.out.println(e.getMessage());
        }
    }
}
