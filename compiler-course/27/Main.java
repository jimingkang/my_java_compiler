import java.util.Set;

/**
 * 第 26、27 章：利用 PDA 做自顶向下的语法分析。
 *
 * 用法：java -cp out Main "1+2*3;"
 *       java -cp out Main "(a+b)*c; 4;"
 */
public class Main {
    public static void main(String[] args) {
        String src = args.length > 0 ? args[0] : "1+2*3;";
        System.out.println("输入：" + src);
        var tokens = Lexer.tokenize(src, Set.of("+", "*", "(", ")", ";"));
        System.out.println("token：" + tokens + "\n");
        System.out.println(new PdaParser(tokens).parse() ? "\n合法" : "\n不合法");
    }
}
