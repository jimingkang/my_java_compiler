package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

public final class TypeClauseSyntax extends SyntaxNode {
    private final SyntaxToken colonToken;
    private final SyntaxToken identifier;

    public TypeClauseSyntax(SyntaxTree syntaxTree, SyntaxToken colonToken, SyntaxToken identifier) {
        super(syntaxTree);
        this.colonToken = colonToken;
        this.identifier = identifier;
    }

    @Override
    public SyntaxKind kind() {
        return SyntaxKind.TypeClause;
    }

    public SyntaxToken colonToken() {
        return colonToken;
    }

    public SyntaxToken identifier() {
        return identifier;
    }

    @Override
    public List<SyntaxNode> getChildren() {
        var children = new ArrayList<SyntaxNode>();
        children.add(colonToken);
        children.add(identifier);
        return children;
    }
}
