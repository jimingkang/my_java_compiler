import java.util.List;

/** 左操作数 运算符 右操作数。所有二元运算符共用这一个类，区别只在 operatorToken。 */
record BinaryExpressionSyntax(ExpressionSyntax left, SyntaxToken operatorToken, ExpressionSyntax right) implements ExpressionSyntax {
    @Override
    public SyntaxKind kind() {
        return SyntaxKind.BinaryExpression;
    }

    @Override
    public List<SyntaxNode> children() {
        return List.of(left, operatorToken, right);
    }
}
