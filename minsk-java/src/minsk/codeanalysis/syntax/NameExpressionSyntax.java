package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

public final class NameExpressionSyntax extends ExpressionSyntax {
    private final SyntaxToken identifierToken;

    public NameExpressionSyntax(SyntaxTree syntaxTree, SyntaxToken identifierToken) {
        super(syntaxTree);
        this.identifierToken = identifierToken;
    }

    @Override
    public SyntaxKind kind() {
        return SyntaxKind.NameExpression;
    }

    public SyntaxToken identifierToken() {
        return identifierToken;
    }

    @Override
    public List<SyntaxNode> getChildren() {
        var children = new ArrayList<SyntaxNode>();
        children.add(identifierToken);
        return children;
    }
}
