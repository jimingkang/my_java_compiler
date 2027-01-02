import java.util.List;

/** 字面量：只包着一个 token。token 本身不是表达式，包上这一层才是。 */
record LiteralExpressionSyntax(SyntaxToken literalToken) implements ExpressionSyntax {
    @Override
    public SyntaxKind kind() {
        return SyntaxKind.LiteralExpression;
    }

    @Override
    public List<SyntaxNode> children() {
        return List.of(literalToken);
    }
}
