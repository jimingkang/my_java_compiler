package one;




import java.nio.file.Files;
import java.nio.file.Path;

/** 用法：java -cp out two.three.four.five.Main [-t] ../../sample.c      -t 打印每条规则的进入过程 */
public class Main {
    public static void main(String[] args) throws Exception {
        boolean trace = false;
        String path = sourcePath(args);
        for (String a : args) { if (a.equals("-t")) trace = true; else path = a; }
        try {
            new Recognizer(new TokenStream(Lexer.tokenize(Files.readString(Path.of(path)))), trace).program();
            System.out.println(path + ": syntax OK");
        } catch (CompileError e) {
            System.out.println(path + ": " + e.getMessage());
            System.exit(1);
        }
    }

    private static String sourcePath(String[] args) {
        for (String arg : args) {
            if (!arg.equals("-t")) return arg;
        }
        return findSample().toString();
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
