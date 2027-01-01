package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

public final class LiteralExpressionSyntax extends ExpressionSyntax {
    private final SyntaxToken literalToken;
    private final Object value;

    public LiteralExpressionSyntax(SyntaxTree syntaxTree, SyntaxToken literalToken) {
        this(syntaxTree, literalToken, literalToken.value());
    }

    public LiteralExpressionSyntax(SyntaxTree syntaxTree, SyntaxToken literalToken, Object value) {
        super(syntaxTree);
        this.literalToken = literalToken;
        this.value = value;
    }

    @Override
    public SyntaxKind kind() {
        return SyntaxKind.LiteralExpression;
    }

    public SyntaxToken literalToken() {
        return literalToken;
    }

    public Object value() {
        return value;
    }

    @Override
    public List<SyntaxNode> getChildren() {
        var children = new ArrayList<SyntaxNode>();
        children.add(literalToken);
        return children;
    }
}
