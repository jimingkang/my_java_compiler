import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 用法：
 *   echo "1+2*3;" | java Compiler          # 语法检查 + 生成三地址码
 *   echo "1+2*3;" | java Compiler --tokens # 只看词法分析结果
 */
public class DCompiler {
    public static void main(String[] args) throws IOException {
        String src = new String(System.in.readAllBytes(), StandardCharsets.UTF_8);
        if (args.length > 0 && args[0].equals("--tokens")) {
            new DLexer(src).dump();
            return;
        }
        DParser parser = new DParser(new DLexer(src));
        parser.statements();
        if (parser.errors().isEmpty()) {
            System.out.println("The statements are legal. Generated code:");
            parser.code().forEach(l -> System.out.println("  " + l));
        } else {
            parser.errors().forEach(System.out::println);
        }
    }
}
