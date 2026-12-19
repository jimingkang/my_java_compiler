/**
 * 第 12 章：词法解析的调试演示——逐个 token 打印 RegLexer 的内部状态，
 * 重点观察转义、引号、方括号这几种"同一个字符含义不同"的情况。
 *
 * 用法：
 *   java Main                      # 跑内置的几个例子
 *   java Main '"a+b"|[+\-]'        # 调试自己的正则
 */
public class Main {
    public static void main(String[] args) {
        String[] samples = args.length > 0 ? args : new String[]{
                "a+b",          // + 是闭包
                "\"a+b\"",      // 引号里的 + 是普通字符
                "a\\+b",        // 转义后的 + 也是普通字符
                "[a-z]-",       // 方括号里的 - 是 DASH，外面的 - 是普通字符
                "[^.*]",        // 方括号里的 . * 都是普通字符
                "\\x41\\101\\n" // 十六进制、八进制、换行转义
        };
        for (String re : samples) {
            System.out.println("regex: " + re);
            RegLexer lx = new RegLexer(re);
            while (true) {
                System.out.printf("   pos=%-3d %-12s lexeme=%s%n", lx.position(), lx.token(), CharUtil.show(lx.lexeme()));
                if (lx.match(RegLexer.Token.EOS)) break;
                lx.advance();
            }
        }
    }
}
