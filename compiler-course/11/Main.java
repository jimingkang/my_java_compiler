import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 第 11 章：正则表达式的词法解析——把展开后的正则切成 token。
 *
 * 用法：
 *   java Main [rules.lex]          # 对规则文件里的每条正则做词法分析
 *   java Main -e '[a-z]+\.c'       # 只分析命令行给出的正则
 */
public class Main {
    public static void main(String[] args) throws Exception {
        if (args.length == 2 && args[0].equals("-e")) {
            System.out.println(args[1]);
            RegLexer.dump(args[1]);
            return;
        }
        String spec = Files.readString(Path.of(args.length > 0 ? args[0] : "rules.lex"));
        for (RegularExpressionHandler.Rule r : RegularExpressionHandler.parseSpec(spec).rules()) {
            System.out.println(r.action + ": " + r.expanded);
            RegLexer.dump(r.expanded);
        }
    }
}
