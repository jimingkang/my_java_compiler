/** 把字符显示成可读的形式（换行、制表符、空格等），打印 token 和 NFA 时用。 */
public class CharUtil {
    public static String show(int c) {
        switch (c) {
            case '\n': return "\\n";
            case '\t': return "\\t";
            case ' ':  return "' '";
            default:   return c < 32 || c > 126 ? String.format("\\x%02x", c) : String.valueOf((char) c);
        }
    }
}
