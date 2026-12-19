/**
 * 第 16 章：使用 NFA 识别输入字符串（整串匹配），并打印每一步的状态集合。
 *
 * 用法：
 *   java Main                       # 内置例子：a(b|c)*d 对几组字符串
 *   java Main 'regex' str1 str2...  # 自己的正则和字符串
 */
public class Main {
    public static void main(String[] args) {
        String re = args.length > 0 ? args[0] : "a(b|c)*d";
        String[] inputs = args.length > 1 ? java.util.Arrays.copyOfRange(args, 1, args.length)
                                          : new String[]{"ad", "abcbd", "abc", "abxd"};
        NfaPair p = new NfaMachineConstructor(re).rule("MATCH", 0);
        System.out.println("regex: " + re);
        NfaPrinter.print(p.start);
        NfaInterpreter it = new NfaInterpreter(p.start).trace(true);
        for (String s : inputs) {
            System.out.println("\ninput \"" + s + "\":");
            System.out.println("  => " + (it.matchWhole(s) != null ? "accepted" : "rejected"));
        }
    }
}
