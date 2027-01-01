package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

public final class BinaryExpressionSyntax extends ExpressionSyntax {
    private final ExpressionSyntax left;
    private final SyntaxToken operatorToken;
    private final ExpressionSyntax right;

    public BinaryExpressionSyntax(SyntaxTree syntaxTree, ExpressionSyntax left, SyntaxToken operatorToken, ExpressionSyntax right) {
        super(syntaxTree);
        this.left = left;
        this.operatorToken = operatorToken;
        this.right = right;
    }

    @Override
    public SyntaxKind kind() {
        return SyntaxKind.BinaryExpression;
    }

    public ExpressionSyntax left() {
        return left;
    }

    public SyntaxToken operatorToken() {
        return operatorToken;
    }

    public ExpressionSyntax right() {
        return right;
    }

    @Override
    public List<SyntaxNode> getChildren() {
        var children = new ArrayList<SyntaxNode>();
        children.add(left);
        children.add(operatorToken);
        children.add(right);
        return children;
    }
}
