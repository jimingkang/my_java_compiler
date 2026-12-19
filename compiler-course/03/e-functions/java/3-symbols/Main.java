import java.nio.file.Files;
import java.nio.file.Path;

/** 用法：java -cp out Main ../../sample.c      语义分析：打印符号表的变化、检查错误、打印带 slot 的 AST */
public class Main {
    public static void main(String[] args) throws Exception {
        String path = args.length > 0 ? args[0] : "../../sample.c";
        try {
            Program prog = new Parser(new TokenStream(Lexer.tokenize(Files.readString(Path.of(path))))).program();

            System.out.println("== 符号表的变化");
            SemanticAnalyzer sema = new SemanticAnalyzer(true);
            sema.analyze(prog);

            System.out.println("\n== 函数表");
            sema.table().functions().forEach((name, f) -> System.out.println(
                    "  " + f.returnType().text + " " + name + "/" + f.arity()
                    + (f.builtin() ? "  (built-in)" : "  line " + f.line())));

            if (!sema.errors().isEmpty()) {
                System.out.println("\n== 语义错误");
                for (String e : sema.errors()) System.out.println("  " + path + ": " + e);
                System.exit(1);
            }
            System.out.println("\n== 带 slot 的 AST");
            new AstPrinter(true).print(prog);
        } catch (CompileError e) {
            System.out.println(path + ": " + e.getMessage());
            System.exit(1);
        }
    }
}
