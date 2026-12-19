import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 第 9 章：正则表达式输入预处理——读取规则文件的宏定义段。
 *
 * 用法：java Main [rules.lex]
 */
public class Main {
    public static void main(String[] args) throws Exception {
        String spec = Files.readString(Path.of(args.length > 0 ? args[0] : "rules.lex"));
        MacroHandler macros = new MacroHandler();
        for (String line : spec.split("\n")) {
            if (line.strip().equals("%%")) break;     // 只处理第一段
            macros.addDefinition(line);
        }
        System.out.println("宏定义:");
        macros.dump();
    }
}
