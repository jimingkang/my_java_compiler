import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 第 37、38 章：FOLLOW 集。
 *
 * 用法：java -cp out Main                        六条规则
 *       java -cp out Main grammars/nullable.g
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
        System.out.println();
        new FollowSet(g, f).print();
    }
}
