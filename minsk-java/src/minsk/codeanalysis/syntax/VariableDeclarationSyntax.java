package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

public final class VariableDeclarationSyntax extends StatementSyntax {
    private final SyntaxToken keyword;
    private final SyntaxToken identifier;
    private final TypeClauseSyntax typeClause;
    private final SyntaxToken equalsToken;
    private final ExpressionSyntax initializer;

    public VariableDeclarationSyntax(SyntaxTree syntaxTree, SyntaxToken keyword, SyntaxToken identifier, TypeClauseSyntax typeClause, SyntaxToken equalsToken, ExpressionSyntax initializer) {
        super(syntaxTree);
        this.keyword = keyword;
        this.identifier = identifier;
        this.typeClause = typeClause;
        this.equalsToken = equalsToken;
        this.initializer = initializer;
    }

    @Override
    public SyntaxKind kind() {
        return SyntaxKind.VariableDeclaration;
    }

    public SyntaxToken keyword() {
        return keyword;
    }

    public SyntaxToken identifier() {
        return identifier;
    }

    public TypeClauseSyntax typeClause() {
        return typeClause;
    }

    public SyntaxToken equalsToken() {
        return equalsToken;
    }

    public ExpressionSyntax initializer() {
        return initializer;
    }

    @Override
    public List<SyntaxNode> getChildren() {
        var children = new ArrayList<SyntaxNode>();
        children.add(keyword);
        children.add(identifier);
        if (typeClause != null)
            children.add(typeClause);
        children.add(equalsToken);
        children.add(initializer);
        return children;
    }
}
