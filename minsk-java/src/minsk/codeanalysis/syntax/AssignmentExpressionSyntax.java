package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

public final class AssignmentExpressionSyntax extends ExpressionSyntax {
    private final SyntaxToken identifierToken;
    private final SyntaxToken assignmentToken;
    private final ExpressionSyntax expression;

    public AssignmentExpressionSyntax(SyntaxTree syntaxTree, SyntaxToken identifierToken, SyntaxToken assignmentToken, ExpressionSyntax expression) {
        super(syntaxTree);
        this.identifierToken = identifierToken;
        this.assignmentToken = assignmentToken;
        this.expression = expression;
    }

    @Override
    public SyntaxKind kind() {
        return SyntaxKind.AssignmentExpression;
    }

    public SyntaxToken identifierToken() {
        return identifierToken;
    }

    public SyntaxToken assignmentToken() {
        return assignmentToken;
    }

    public ExpressionSyntax expression() {
        return expression;
    }

    @Override
    public List<SyntaxNode> getChildren() {
        var children = new ArrayList<SyntaxNode>();
        children.add(identifierToken);
        children.add(assignmentToken);
        children.add(expression);
        return children;
    }
}
