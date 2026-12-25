/** 编译期错误（词法、语法、语义），带行号 */
public class CompileError extends RuntimeException {
    public CompileError(int line, String msg) { super("line " + line + ": " + msg); }
}
