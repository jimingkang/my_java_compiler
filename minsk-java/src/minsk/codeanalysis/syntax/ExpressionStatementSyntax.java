package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

public final class ExpressionStatementSyntax extends StatementSyntax {
    private final ExpressionSyntax expression;

    public ExpressionStatementSyntax(SyntaxTree syntaxTree, ExpressionSyntax expression) {
        super(syntaxTree);
        this.expression = expression;
    }

    @Override
    public SyntaxKind kind() {
        return SyntaxKind.ExpressionStatement;
    }

    public ExpressionSyntax expression() {
        return expression;
    }

    @Override
    public List<SyntaxNode> getChildren() {
        var children = new ArrayList<SyntaxNode>();
        children.add(expression);
        return children;
    }
}
