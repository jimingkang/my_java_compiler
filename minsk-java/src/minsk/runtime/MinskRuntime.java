package minsk.runtime;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Random;

/**
 * 运行时支持。原版靠 .NET 自带的 Console、Convert、Random，Java 没有语义完全一样的方法，所以集中写在这里。
 *
 * 求值器直接调用它；代码生成器生成的字节码也调用它（编译时会把这个类一起放进 jar）。
 * 两条路走同一份代码，行为就不会不一致。
 */
public final class MinskRuntime {
    private static BufferedReader in;
    private static Random random;

    private MinskRuntime() {
    }

    public static void print(Object value) {
        System.out.println(toString(value));
    }

    /** 读一行；输入已经结束时返回空字符串 */
    public static String input() {
        try {
            System.out.flush();
            var line = reader().readLine();
            return line == null ? "" : line;
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** REPL 和 input() 必须共用同一个缓冲区，否则会互相抢走对方的输入 */
    public static synchronized BufferedReader reader() {
        if (in == null)
            in = new BufferedReader(new InputStreamReader(System.in));
        return in;
    }

    /** [0, max) 之间的随机整数。max 为 0 时返回 0，和 .NET 的 Random.Next 一致 */
    public static int rnd(int max) {
        if (max < 0)
            throw new IllegalArgumentException("rnd: max must not be negative: " + max);
        if (max == 0)
            return 0;
        if (random == null)
            random = new Random();
        return random.nextInt(max);
    }

    public static boolean toBool(Object value) {
        if (value instanceof Boolean b)
            return b;
        if (value instanceof Integer i)
            return i != 0;

        var text = ((String) value).trim();
        if (text.equalsIgnoreCase("true"))
            return true;
        if (text.equalsIgnoreCase("false"))
            return false;
        throw new IllegalArgumentException("'" + value + "' is not a valid bool");
    }

    public static int toInt(Object value) {
        if (value instanceof Integer i)
            return i;
        if (value instanceof Boolean b)
            return b ? 1 : 0;
        return Integer.parseInt(((String) value).trim());
    }

    /** 布尔值按 .NET 的习惯写成 True / False */
    public static String toString(Object value) {
        if (value instanceof Boolean b)
            return b ? "True" : "False";
        return String.valueOf(value);
    }
}
