package mjavac;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 收集错误。语法错误遇到第一个就停；语义错误会尽量多报，所以要先存起来。 */
public class Log {
    public record Error(Source source, int pos, String message) { }

    /** 语法错误：后面的 token 已经不可信，直接放弃这个文件 */
    public static class SyntaxError extends RuntimeException {
        private static final long serialVersionUID = 1;
        public final int pos;
        public SyntaxError(int pos, String message) { super(message); this.pos = pos; }
    }

    private final List<Error> errors = new ArrayList<>();
    private int muted = 0;

    public void error(Source source, int pos, String message) {
        if (muted > 0) return;
        for (Error e : errors) if (e.source == source && e.pos == pos) return;   // 同一位置只报第一个
        errors.add(new Error(source, pos, message));
    }

    public boolean hasErrors() { return !errors.isEmpty(); }

    /** 按文件和位置排好序 */
    public List<Error> errors() {
        errors.sort(Comparator.comparing((Error e) -> e.source.path()).thenComparing(Error::pos));
        return errors;
    }

    /** 执行一段分析但不报错。Attr 提前计算常量时用，正式分析那一遍会再报。 */
    public void mute(Runnable action) {
        muted++;
        try { action.run(); } finally { muted--; }
    }

    public void print(PrintStream out) {
        for (Error e : errors()) {
            out.println(e.source.path() + ":" + e.source.line(e.pos) + ": error: " + e.message);
            out.println(e.source.snippet(e.pos));
        }
        out.println(errors.size() + (errors.size() == 1 ? " error" : " errors"));
    }
}
