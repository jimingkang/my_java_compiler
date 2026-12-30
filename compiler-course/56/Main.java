import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 第 56 章：对歧义性语法的处理。
 *
 * 有歧义的文法造 LR 表一定有冲突。与其把文法改成 E/T/F 好几层，不如保留最短的写法，
 * 再像 yacc / Bison 那样声明运算符的优先级和结合性，用它们来决定冲突格里填移进还是归约。
 *
 * 用法：java -cp out Main                                           带优先级声明，解析 1+2*3
 *       java -cp out Main grammars/ambiguous-expr.g "2^3^2"         右结合
 *       java -cp out Main grammars/ambiguous-expr.g "10-4-3"        左结合
 *       java -cp out Main grammars/no-precedence.g "2*3+4"          不写声明：冲突全按移进处理，算成 2*(3+4)
 *       java -cp out Main grammars/dangling-else.g "if (a) if (b) x; else y;"
 */
public class Main {
    public static void main(String[] args) throws Exception {
        String file = args.length > 0 ? args[0] : "grammars/ambiguous-expr.g";
        String src = args.length > 1 ? args[1] : "1+2*3";
        Grammar g = Grammar.parse(Files.readString(Path.of(file))).augmented();
        System.out.println(file + "：");
        g.print();
        if (!g.precedence.isEmpty()) System.out.println("  优先级（越大越紧）：" + g.precedence + "，结合性：" + g.assoc);

        LrTable table = LrTable.lr1(g, new Lalr(new Lr1Automaton(g)).automaton);
        System.out.println("\nLALR(1) 跳转表：");
        table.print();
        if (!table.resolved.isEmpty()) {
            System.out.println("\n用优先级和结合性解决的冲突：");
            table.resolved.forEach(c -> System.out.println("  " + c));
        }
        if (!table.conflicts.isEmpty()) {
            System.out.println("\n没法用优先级解决的冲突（警告）：");
            table.conflicts.forEach(c -> System.out.println("  " + c));
        }

        System.out.println("\n解析 " + src + "：");
        try {
            Node tree = new LrParser(g, table).parse(Lexer.tokenize(src, g.terminals));
            System.out.println("\n解析树：");
            tree.print();
            if (g.terminals.contains("NUM"))
                System.out.println("\n加上括号：" + Evaluator.show(tree) + " = " + Evaluator.eval(tree));
        } catch (IllegalStateException e) {
            System.out.println(e.getMessage());
        }
    }
}
