import java.util.List;

/** 括号表达式。语法树忠实记录用户写了什么，所以括号也留在树上。 */
record ParenthesizedExpressionSyntax(SyntaxToken openParenthesisToken, ExpressionSyntax expression, SyntaxToken closeParenthesisToken)
        implements ExpressionSyntax {
    @Override
    public SyntaxKind kind() {
        return SyntaxKind.ParenthesizedExpression;
    }

    @Override
    public List<SyntaxNode> children() {
        return List.of(openParenthesisToken, expression, closeParenthesisToken);
    }
}
