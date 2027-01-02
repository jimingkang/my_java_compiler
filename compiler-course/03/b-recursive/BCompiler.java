import java.io.IOException;
import java.nio.charset.StandardCharsets;

/** 用法：echo "1+2*(3+4);" | java Compiler */
public class BCompiler {
    public static void main(String[] args) throws IOException {
        String src = new String(System.in.readAllBytes(), StandardCharsets.UTF_8);
        BasicParser parser = new BasicParser(new BLexer(src));
        parser.statements();
        if (parser.isLegal()) System.out.println("The statements are legal");
    }
}
