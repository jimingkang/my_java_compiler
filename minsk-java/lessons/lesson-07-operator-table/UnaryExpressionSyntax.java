import java.util.List;

/** 运算符 操作数。 */
record UnaryExpressionSyntax(SyntaxToken operatorToken, ExpressionSyntax operand) implements ExpressionSyntax {
    @Override
    public SyntaxKind kind() {
        return SyntaxKind.UnaryExpression;
    }

    @Override
    public List<SyntaxNode> children() {
        return List.of(operatorToken, operand);
    }
}
