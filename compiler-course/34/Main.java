import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * 第 33、34 章：语法分析自动化之语法分析表。
 *
 * 第 27 章把"看到什么 token 选哪条规则"写死在 switch 里。这一章把它拿出来变成数据：
 *   一份文法（grammars/six-rules.g） + 一张表 M[非终结符, token] = 规则编号
 * 驱动程序 LLParser 只认表，不认具体文法——换一份文法、换一张表，同一个驱动程序照样能用。
 *
 * 这张表现在是手填的（下面的 HAND_TABLE）；第 35–40 章用 FIRST / FOLLOW 集自动算出它。
 *
 * 用法：java -cp out Main "1+2*3;"
 */
public class Main {
    /** 手填的解析表：{非终结符, token, 规则编号}（规则编号见运行时打印的文法） */
    static final Object[][] HAND_TABLE = {
            {"statements", "NUM", 0}, {"statements", "ID", 0}, {"statements", "(", 0}, {"statements", "$", 1},
            {"expression", "NUM", 2}, {"expression", "ID", 2}, {"expression", "(", 2},
            {"expression'", "+", 3}, {"expression'", ";", 4}, {"expression'", ")", 4},
            {"term", "NUM", 5}, {"term", "ID", 5}, {"term", "(", 5},
            {"term'", "*", 6}, {"term'", "+", 7}, {"term'", ";", 7}, {"term'", ")", 7},
            {"factor", "NUM", 8}, {"factor", "ID", 9}, {"factor", "(", 10},
    };

    public static void main(String[] args) throws Exception {
        Grammar g = Grammar.parse(Files.readString(Path.of("grammars/six-rules.g")));
        System.out.println("文法：");
        g.print();

        Map<String, Map<String, Grammar.Production>> table = new HashMap<>();
        for (Object[] e : HAND_TABLE)
            table.computeIfAbsent((String) e[0], k -> new HashMap<>()).put((String) e[1], g.prods.get((Integer) e[2]));
        System.out.println("\n手填的解析表（没列出的格子都是错误）：");
        for (Object[] e : HAND_TABLE) System.out.printf("  M[%s, %s] = %s%n", e[0], e[1], g.prods.get((Integer) e[2]));

        String src = args.length > 0 ? args[0] : "1+2*3;";
        System.out.println("\n解析 " + src + "：");
        LLParser parser = new LLParser(g, (a, t) -> table.getOrDefault(a, Map.of()).get(t));
        try {
            Node tree = parser.parse(Lexer.tokenize(src, g.terminals));
            System.out.println("\n解析树：");
            tree.print();
        } catch (IllegalStateException e) {
            System.out.println(e.getMessage());
        }
    }
}
