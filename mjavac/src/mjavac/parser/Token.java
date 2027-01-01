package mjavac.parser;

/** value 是字面量的值：Integer / Long / Float / Double / Character / String */
public record Token(Kind kind, String text, Object value, int pos) {
    public enum Kind { IDENT, KEYWORD, LITERAL, OP, EOF }

    public boolean is(String s) { return (kind == Kind.OP || kind == Kind.KEYWORD) && text.equals(s); }
}
