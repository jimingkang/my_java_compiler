package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

public final class ReturnStatementSyntax extends StatementSyntax {
    private final SyntaxToken returnKeyword;
    private final ExpressionSyntax expression;

    public ReturnStatementSyntax(SyntaxTree syntaxTree, SyntaxToken returnKeyword, ExpressionSyntax expression) {
        super(syntaxTree);
        this.returnKeyword = returnKeyword;
        this.expression = expression;
    }

    @Override
    public SyntaxKind kind() {
        return SyntaxKind.ReturnStatement;
    }

    public SyntaxToken returnKeyword() {
        return returnKeyword;
    }

    public ExpressionSyntax expression() {
        return expression;
    }

    @Override
    public List<SyntaxNode> getChildren() {
        var children = new ArrayList<SyntaxNode>();
        children.add(returnKeyword);
        if (expression != null)
            children.add(expression);
        return children;
    }
}
