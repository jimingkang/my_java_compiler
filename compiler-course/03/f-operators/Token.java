/**
 * token：kind 只分 5 类，运算符和标点统一是 OP，具体是哪个看 text。
 * 这样解析器里可以直接写 at("+=")，和文法读起来一样。
 */
public record Token(Kind kind, String text) {
    public enum Kind { NUM, ID, KEYWORD, OP, END }

    public boolean is(String s) { return (kind == Kind.OP || kind == Kind.KEYWORD) && text.equals(s); }

    @Override public String toString() { return kind == Kind.END ? "EOF" : text; }
}
