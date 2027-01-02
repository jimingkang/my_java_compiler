import java.util.List;

/** 字面量。数字的值由词法分析器算好，放在 token 里；true 和 false 的值由语法分析器给出。 */
record LiteralExpressionSyntax(SyntaxToken literalToken, Object value) implements ExpressionSyntax {
    LiteralExpressionSyntax(SyntaxToken literalToken) {
        this(literalToken, literalToken.value());
    }

    @Override
    public SyntaxKind kind() {
        return SyntaxKind.LiteralExpression;
    }

    @Override
    public List<SyntaxNode> children() {
        return List.of(literalToken);
    }
}
