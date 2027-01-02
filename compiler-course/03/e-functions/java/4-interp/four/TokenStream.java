package four;






import java.util.List;

/** 语法分析器共用的 token 读取工具：peek 向前看、advance 前进、expect 断言。 */
public class TokenStream {
    private final List<Token> toks;
    private int pos = 0;

    public TokenStream(List<Token> toks) { this.toks = toks; }

    public Token peek() { return peek(0); }
    public Token peek(int k) { return toks.get(Math.min(pos + k, toks.size() - 1)); }

    public boolean at(Tok k) { return peek().kind() == k; }
    /** 向前看第 ahead 个 token（0 是当前） */
    public boolean at(Tok k, int ahead) { return peek(ahead).kind() == k; }

    public Token advance() {
        Token t = peek();
        if (!at(Tok.END)) pos++;
        return t;
    }

    public Token expect(Tok k) {
        if (!at(k)) throw new CompileError(peek().line(), "expected '" + k.text + "' but got '" + show(peek()) + "'");
        return advance();
    }

    public static String show(Token t) { return t.kind() == Tok.END ? "EOF" : t.text(); }
}
