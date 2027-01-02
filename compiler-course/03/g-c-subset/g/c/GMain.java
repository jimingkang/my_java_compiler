package g.c;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 用法：
 *   java -cp out g.c.Main programs/fib.c            运行
 *   java -cp out g.c.Main -t programs/fib.c         运行并打印函数调用
 *   java -cp out g.c.Main --ast programs/fib.c      打印 AST（表达式用全括号形式）
 *   java -cp out g.c.Main --symbols programs/fib.c  打印符号表变化和带 slot 的 AST
 */
public class GMain {
    public static void main(String[] args) throws Exception {
        String mode = "run";
        boolean trace = false;
        String path = null;
        for (String a : args) {
            switch (a) {
                case "-t" -> trace = true;
                case "--ast" -> mode = "ast";
                case "--symbols" -> mode = "symbols";
                default -> path = a;
            }
        }
        if (path == null) {
            System.out.println("usage: java -cp out g.c.Main [-t | --ast | --symbols] program.c");
            System.exit(2);
        }
        try {
            Program prog = new Parser(Lexer.tokenize(Files.readString(Path.of(path)))).program();
            if (mode.equals("ast")) {
                new AstPrinter(false).print(prog);
                return;
            }
            SemanticAnalyzer sema = new SemanticAnalyzer(mode.equals("symbols"));
            sema.analyze(prog);
            if (!sema.errors().isEmpty()) {
                for (String e : sema.errors()) System.out.println(path + ": " + e);
                System.exit(1);
            }
            if (mode.equals("symbols")) {
                System.out.println();
                new AstPrinter(true).print(prog);
                return;
            }
            int result = new Interpreter(prog, trace).run();
            System.out.println("main returned " + result);
        } catch (CompileError | Interpreter.RuntimeError e) {
            System.out.println(path + ": " + e.getMessage());
            System.exit(1);
        }
    }
}
