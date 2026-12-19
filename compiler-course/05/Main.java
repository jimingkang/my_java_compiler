/**
 * 第 5 章演示：用 Input 做一个最小的单词切分器。
 *
 *  - markStart / markEnd 圈出词素，text() 取出原文
 *  - lookahead(1) 向前看一个字符，区分 "=" 和 "=="、"<" 和 "<="
 *  - 第一个参数可以指定很小的 maxLex（例如 4），观察缓冲区 flush 也不会把单词切断
 *
 * 用法：
 *   printf 'int count = 123;\nif (count == 10) x <= y;\n' | java Main
 *   printf 'abc defgh 12345' | java Main 4
 */
public class Main {
    public static void main(String[] args) {
        int maxLex = args.length > 0 ? Integer.parseInt(args[0]) : 1024;
        Input in = new Input(2, maxLex);
        in.newFile(new StdInHandler());

        while (true) {
            // 跳过空白
            while (in.lookahead(1) != Input.EOF && Character.isWhitespace(in.lookahead(1))) in.advance();
            if (in.lookahead(1) == Input.EOF) break;

            in.markStart();
            int c = in.advance();
            String kind;
            if (Character.isLetter(c) || c == '_') {
                while (Character.isLetterOrDigit(in.lookahead(1)) || in.lookahead(1) == '_') in.advance();
                kind = "ID";
            } else if (Character.isDigit(c)) {
                while (Character.isDigit(in.lookahead(1))) in.advance();
                kind = "NUM";
            } else if ((c == '=' || c == '<' || c == '>' || c == '!') && in.lookahead(1) == '=') {
                in.advance();          // 双字符运算符：靠向前看一个字符决定
                kind = "OP";
            } else {
                kind = "OP";
            }
            in.markEnd();
            System.out.printf("line %d  %-4s %s%n", in.lineno(), kind, in.text());
            in.markPrev();
        }
    }
}
