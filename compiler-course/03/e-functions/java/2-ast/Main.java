import java.nio.file.Files;
import java.nio.file.Path;

/** 用法：java -cp out Main ../../sample.c      解析并打印 AST */
public class Main {
    public static void main(String[] args) throws Exception {
        String path = args.length > 0 ? args[0] : "../../sample.c";
        try {
            Program prog = new Parser(new TokenStream(Lexer.tokenize(Files.readString(Path.of(path))))).program();
            new AstPrinter(false).print(prog);
        } catch (CompileError e) {
            System.out.println(path + ": " + e.getMessage());
            System.exit(1);
        }
    }
}
