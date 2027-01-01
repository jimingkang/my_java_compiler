package minsk.io;

/** 对应 .NET 的 ConsoleColor，这里只列用到的颜色，值是 ANSI 转义序列里的颜色码。 */
public enum ConsoleColor {
    Blue(94), DarkYellow(33), Cyan(96), Magenta(95), DarkGray(90),
    Green(92), DarkGreen(32), Red(91), DarkRed(31), White(97);

    private final int code;

    ConsoleColor(int code) {
        this.code = code;
    }

    public String paint(String text) {
        return "\u001B[" + code + "m" + text + "\u001B[0m";
    }
}
