package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

public final class UnaryExpressionSyntax extends ExpressionSyntax {
    private final SyntaxToken operatorToken;
    private final ExpressionSyntax operand;

    public UnaryExpressionSyntax(SyntaxTree syntaxTree, SyntaxToken operatorToken, ExpressionSyntax operand) {
        super(syntaxTree);
        this.operatorToken = operatorToken;
        this.operand = operand;
    }

    @Override
    public SyntaxKind kind() {
        return SyntaxKind.UnaryExpression;
    }

    public SyntaxToken operatorToken() {
        return operatorToken;
    }

    public ExpressionSyntax operand() {
        return operand;
    }

    @Override
    public List<SyntaxNode> getChildren() {
        var children = new ArrayList<SyntaxNode>();
        children.add(operatorToken);
        children.add(operand);
        return children;
    }
}
