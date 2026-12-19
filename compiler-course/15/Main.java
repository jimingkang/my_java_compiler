import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 第 15 章：实现 | 和括号，并把多条规则并联成一台大 NFA。
 *
 * 用法：
 *   java Main -e 'a(b|c)*'     # 构造一条正则的 NFA
 *   java Main [rules.lex]      # 把规则文件里的所有规则构造成一台 NFA
 */
public class Main {
    public static void main(String[] args) throws Exception {
        if (args.length == 2 && args[0].equals("-e")) {
            NfaPair p = new NfaMachineConstructor(args[1]).rule("MATCH", 0);
            NfaPrinter.print(p.start);
            return;
        }
        String spec = Files.readString(Path.of(args.length > 0 ? args[0] : "rules.lex"));
        RegularExpressionHandler h = RegularExpressionHandler.parseSpec(spec);
        Nfa start = NfaMachineConstructor.buildMachine(h.rules());
        NfaPrinter.print(start);
        System.out.println("共 " + NfaPrinter.collect(start).size() + " 个 NFA 状态");
    }
}
