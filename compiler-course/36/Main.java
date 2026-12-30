import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 第 35、36 章：构建语法解析表的第一步——FIRST 集。
 *
 * 用法：java -cp out Main                        六条规则
 *       java -cp out Main grammars/nullable.g     有可空符号的文法
 */
public class Main {
    public static void main(String[] args) throws Exception {
        String file = args.length > 0 ? args[0] : "grammars/six-rules.g";
        Grammar g = Grammar.parse(Files.readString(Path.of(file)));
        System.out.println(file + "：");
        g.print();
        System.out.println();
        FirstSet f = new FirstSet(g);
        f.print();
        System.out.println("\n每条规则右边的 FIRST（第 39 章造表就用它）：");
        for (Grammar.Production p : g.prods)
            System.out.printf("  %-40s FIRST = %s%s%n", p, f.firstOf(p.rhs()), f.nullable(p.rhs()) ? "，能为空" : "");
    }
}
