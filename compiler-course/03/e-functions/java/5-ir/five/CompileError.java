package five;


/** 编译期错误（词法、语法错误），带行号 */
public class CompileError extends RuntimeException {
    public final int line;

    public CompileError(int line, String msg) {
        super("line " + line + ": " + msg);
        this.line = line;
    }
}
