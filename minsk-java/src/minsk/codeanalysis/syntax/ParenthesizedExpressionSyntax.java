package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

public final class ParenthesizedExpressionSyntax extends ExpressionSyntax {
    private final SyntaxToken openParenthesisToken;
    private final ExpressionSyntax expression;
    private final SyntaxToken closeParenthesisToken;

    public ParenthesizedExpressionSyntax(SyntaxTree syntaxTree, SyntaxToken openParenthesisToken, ExpressionSyntax expression, SyntaxToken closeParenthesisToken) {
        super(syntaxTree);
        this.openParenthesisToken = openParenthesisToken;
        this.expression = expression;
        this.closeParenthesisToken = closeParenthesisToken;
    }

    @Override
    public SyntaxKind kind() {
        return SyntaxKind.ParenthesizedExpression;
    }

    public SyntaxToken openParenthesisToken() {
        return openParenthesisToken;
    }

    public ExpressionSyntax expression() {
        return expression;
    }

    public SyntaxToken closeParenthesisToken() {
        return closeParenthesisToken;
    }

    @Override
    public List<SyntaxNode> getChildren() {
        var children = new ArrayList<SyntaxNode>();
        children.add(openParenthesisToken);
        children.add(expression);
        children.add(closeParenthesisToken);
        return children;
    }
}
