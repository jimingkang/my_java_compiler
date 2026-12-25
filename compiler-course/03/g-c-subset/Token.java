/** token：运算符、标点、关键字都按 text 区分；line 用于报错 */
public record Token(Kind kind, String text, int line) {
    public enum Kind { NUM, ID, KEYWORD, OP, END }

    public boolean is(String s) { return (kind == Kind.OP || kind == Kind.KEYWORD) && text.equals(s); }

    @Override public String toString() { return kind == Kind.END ? "EOF" : text; }
}
