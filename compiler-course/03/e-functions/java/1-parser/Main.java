import java.nio.file.Files;
import java.nio.file.Path;

/** 用法：java -cp out Main [-t] ../../sample.c      -t 打印每条规则的进入过程 */
public class Main {
    public static void main(String[] args) throws Exception {
        boolean trace = false;
        String path = "../../sample.c";
        for (String a : args) { if (a.equals("-t")) trace = true; else path = a; }
        try {
            new Recognizer(new TokenStream(Lexer.tokenize(Files.readString(Path.of(path)))), trace).program();
            System.out.println(path + ": syntax OK");
        } catch (CompileError e) {
            System.out.println(path + ": " + e.getMessage());
            System.exit(1);
        }
    }
}
