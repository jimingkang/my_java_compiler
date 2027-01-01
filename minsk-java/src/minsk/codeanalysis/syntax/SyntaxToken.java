package minsk.codeanalysis.syntax;

import java.util.List;

import minsk.codeanalysis.text.TextSpan;

/** 词法单元。它也是 SyntaxNode，是语法树的叶子。 */
public final class SyntaxToken extends SyntaxNode {
    private final SyntaxKind kind;
    private final int position;
    private final String text;
    private final boolean isMissing;
    private final Object value;
    private final List<SyntaxTrivia> leadingTrivia;
    private final List<SyntaxTrivia> trailingTrivia;

    /** @param text 为 null 表示这个 token 是语法分析器补出来的，源码里没有 */
    SyntaxToken(SyntaxTree syntaxTree, SyntaxKind kind, int position, String text, Object value, List<SyntaxTrivia> leadingTrivia, List<SyntaxTrivia> trailingTrivia) {
        super(syntaxTree);
        this.kind = kind;
        this.position = position;
        this.text = text == null ? "" : text;
        this.isMissing = text == null;
        this.value = value;
        this.leadingTrivia = List.copyOf(leadingTrivia);
        this.trailingTrivia = List.copyOf(trailingTrivia);
    }

    @Override
    public SyntaxKind kind() {
        return kind;
    }

    public int position() {
        return position;
    }

    public String text() {
        return text;
    }

    /** 字面量的值：数字是 Integer，字符串是 String，其他 token 是 null */
    public Object value() {
        return value;
    }

    @Override
    public TextSpan span() {
        return new TextSpan(position, text.length());
    }

    /** 连同前后的空白和注释在内的范围 */
    @Override
    public TextSpan fullSpan() {
        var start = leadingTrivia.isEmpty() ? span().start() : leadingTrivia.get(0).span().start();
        var end = trailingTrivia.isEmpty() ? span().end() : trailingTrivia.get(trailingTrivia.size() - 1).span().end();
        return TextSpan.fromBounds(start, end);
    }

    public List<SyntaxTrivia> leadingTrivia() {
        return leadingTrivia;
    }

    public List<SyntaxTrivia> trailingTrivia() {
        return trailingTrivia;
    }

    @Override
    public List<SyntaxNode> getChildren() {
        return List.of();
    }

    /** 语法分析器为了继续往下分析而补出来的 token，源码里并不存在 */
    public boolean isMissing() {
        return isMissing;
    }
}
