import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 第 39、40 章：完成自顶向下解析表的构建——文法文件进去，LL(1) 解析器出来。
 *
 *   文法 → FIRST → FOLLOW → 解析表（检查冲突）→ 表驱动解析 → 解析树
 *
 * 用法：java -cp out Main                                     六条规则，解析 1+2*3;
 *       java -cp out Main grammars/six-rules.g "(a+b)*c; 4;"
 *       java -cp out Main grammars/left-recursive.g          左递归：造表冲突
 *       java -cp out Main grammars/if-else.g                 悬空 else：造表冲突
 */
public class Main {
    public static void main(String[] args) throws Exception {
        String file = args.length > 0 ? args[0] : "grammars/six-rules.g";
        String src = args.length > 1 ? args[1] : "1+2*3;";
        Grammar g = Grammar.parse(Files.readString(Path.of(file)));
        System.out.println(file + "：");
        g.print();
        System.out.println();
        FirstSet f = new FirstSet(g);
        f.print();
        System.out.println();
        FollowSet fo = new FollowSet(g, f);
        fo.print();

        LLTable table = new LLTable(g, f, fo);
        System.out.println("\nLL(1) 解析表：");
        table.print();
        if (!table.conflicts.isEmpty()) {
            System.out.println("\n这个文法不是 LL(1) 的，有冲突：");
            table.conflicts.forEach(c -> System.out.println("  " + c));
            System.out.println("（表里保留的是先填的那条规则）");
            if (args.length < 2) return;
        }

        System.out.println("\n解析 " + src + "：");
        try {
            Node tree = new LLParser(g, table::get).parse(Lexer.tokenize(src, g.terminals));
            System.out.println("\n解析树：");
            tree.print();
        } catch (IllegalStateException e) {
            System.out.println(e.getMessage());
        }
    }
}
