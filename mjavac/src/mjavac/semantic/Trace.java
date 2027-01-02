package mjavac.semantic;

import java.io.PrintStream;
import java.util.HashSet;
import java.util.Set;

import mjavac.Source;

/** --trace：把名字解析的每一步打印出来。平时 out 是 null，什么都不做。 */
public final class Trace {
    private final PrintStream out;
    private boolean paused = false;
    private String header;               // 有内容时才打印
    private int lastLine = -1;
    private Source lastSource;
    private final Set<String> said = new HashSet<>();   // 同一行里同一个名字只说一次

    public Trace(PrintStream out) { this.out = out; }

    void pause(boolean p) { paused = p; }
    boolean on() { return out != null && !paused; }

    void method(Env env) {
        if (!on()) return;
        header = "\n== " + (env.method != null ? env.method : env.clazz + (env.isStatic ? " 的静态初始化" : " 的实例初始化"))
                + (env.isStatic ? "（static，没有 this）" : "");
        lastLine = -1;
    }

    /** 先打印这一行源码（同一行只打印一次），再打印说明 */
    void say(Source source, int pos, String text) {
        if (!on()) return;
        if (header != null) out.println(header);
        header = null;
        int line = source.line(pos);
        if (line != lastLine || source != lastSource) {
            out.println(line + " | " + source.snippet(pos).split("\n")[0].strip());
            lastLine = line;
            lastSource = source;
            said.clear();
        }
        if (said.add(text)) out.println("      " + text);
    }
}
