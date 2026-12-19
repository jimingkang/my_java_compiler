/**
 * 用法：
 *   printf 'int iffy = 10; if (iffy <= 20) return "ok"; // 行注释\n' | java Main   (也支持块注释)
 */
public class Main {
    public static void main(String[] args) {
        Input in = new Input();
        in.newFile(args.length > 0 ? new DiskFileHandler(args[0]) : new StdInHandler());
        Lexer lexer = new Lexer(in);
        Token t;
        while ((t = lexer.next()) != Token.EOF) {
            System.out.printf("line %d  %-8s %s%n", lexer.lineno(), t, lexer.text());
        }
    }
}
