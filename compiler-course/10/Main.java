import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 第 10 章：宏替换——把规则里的 {NAME} 展开成 (宏体)。
 *
 * 用法：java Main [rules.lex]
 */
public class Main {
    public static void main(String[] args) throws Exception {
        String spec = Files.readString(Path.of(args.length > 0 ? args[0] : "rules.lex"));
        RegularExpressionHandler h = RegularExpressionHandler.parseSpec(spec);
        for (RegularExpressionHandler.Rule r : h.rules()) {
            System.out.printf("%-8s %s%n         => %s%n", r.action, r.regex, r.expanded);
        }

        System.out.println("\n几个特殊情况:");
        MacroHandler m = new MacroHandler();
        m.addDefinition("AB   a|b");
        m.addDefinition("X    {AB}c");      // 宏里引用宏
        m.addDefinition("R1   x{R2}");
        m.addDefinition("R2   y{R1}");      // 循环引用
        RegularExpressionHandler rh = new RegularExpressionHandler(m);
        for (String re : new String[]{"{AB}*", "{X}+", "\"{AB}\"", "[{}]", "\\{AB}", "{R1}", "{NOPE}"}) {
            try {
                System.out.printf("  %-8s => %s%n", re, rh.expand(re));
            } catch (IllegalArgumentException e) {
                System.out.printf("  %-8s => error: %s%n", re, e.getMessage());
            }
        }
    }
}
