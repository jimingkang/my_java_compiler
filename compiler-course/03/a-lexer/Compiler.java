import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 第 3 章 a：只做词法分析，把字符流切成 token 流并打印。
 * 用法：echo "1+2*(3+abc);" | java Compiler
 */
public class Compiler {
    public static void main(String[] args) throws IOException {
        String src = new String(System.in.readAllBytes(), StandardCharsets.UTF_8);
        new Lexer(src).dump();
    }
}
