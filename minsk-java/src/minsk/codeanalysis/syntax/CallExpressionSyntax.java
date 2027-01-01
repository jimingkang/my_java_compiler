package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

public final class CallExpressionSyntax extends ExpressionSyntax {
    private final SyntaxToken identifier;
    private final SyntaxToken openParenthesisToken;
    private final SeparatedSyntaxList<ExpressionSyntax> arguments;
    private final SyntaxToken closeParenthesisToken;

    public CallExpressionSyntax(SyntaxTree syntaxTree, SyntaxToken identifier, SyntaxToken openParenthesisToken, SeparatedSyntaxList<ExpressionSyntax> arguments, SyntaxToken closeParenthesisToken) {
        super(syntaxTree);
        this.identifier = identifier;
        this.openParenthesisToken = openParenthesisToken;
        this.arguments = arguments;
        this.closeParenthesisToken = closeParenthesisToken;
    }

    @Override
    public SyntaxKind kind() {
        return SyntaxKind.CallExpression;
    }

    public SyntaxToken identifier() {
        return identifier;
    }

    public SyntaxToken openParenthesisToken() {
        return openParenthesisToken;
    }

    public SeparatedSyntaxList<ExpressionSyntax> arguments() {
        return arguments;
    }

    public SyntaxToken closeParenthesisToken() {
        return closeParenthesisToken;
    }

    @Override
    public List<SyntaxNode> getChildren() {
        var children = new ArrayList<SyntaxNode>();
        children.add(identifier);
        children.add(openParenthesisToken);
        children.addAll(arguments.getWithSeparators());
        children.add(closeParenthesisToken);
        return children;
    }
}
