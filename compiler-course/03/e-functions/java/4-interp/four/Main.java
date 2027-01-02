package four;








import java.nio.file.Files;
import java.nio.file.Path;

/** 用法：java -cp out Main [-t] ../../sample.c      解析 -> 语义分析 -> 解释执行 main()；-t 打印函数调用和栈帧 */
public class Main {
    public static void main(String[] args) throws Exception {
        boolean trace = false;
        String path = findSample().toString();
        for (String a : args) { if (a.equals("-t")) trace = true; else path = a; }
        try {
            Program prog = new Parser(new TokenStream(Lexer.tokenize(Files.readString(Path.of(path))))).program();
            SemanticAnalyzer sema = new SemanticAnalyzer(false);
            sema.analyze(prog);
            if (!sema.errors().isEmpty()) {
                for (String e : sema.errors()) System.out.println(path + ": " + e);
                System.exit(1);
            }
            int result = new Interpreter(prog, trace).run();
            System.out.println("main returned " + result);
        } catch (CompileError | Interpreter.RuntimeError e) {
            System.out.println(path + ": " + e.getMessage());
            System.exit(1);
        }
    }

    private static Path findSample() {
        Path cwd = Path.of(System.getProperty("user.dir")).toAbsolutePath();
        for (Path base = cwd; base != null; base = base.getParent()) {
            Path candidate = base.resolve("compiler-course/03/e-functions/sample.c");
            if (Files.isRegularFile(candidate)) return candidate;
        }
        Path relative = cwd.resolve("../../sample.c").normalize();
        if (Files.isRegularFile(relative)) return relative;
        relative = cwd.resolve("../../../sample.c").normalize();
        if (Files.isRegularFile(relative)) return relative;
        return cwd.resolve("compiler-course/03/e-functions/sample.c");
    }
}
