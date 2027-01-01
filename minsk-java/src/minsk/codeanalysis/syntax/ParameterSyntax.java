package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

public final class ParameterSyntax extends SyntaxNode {
    private final SyntaxToken identifier;
    private final TypeClauseSyntax type;

    public ParameterSyntax(SyntaxTree syntaxTree, SyntaxToken identifier, TypeClauseSyntax type) {
        super(syntaxTree);
        this.identifier = identifier;
        this.type = type;
    }

    @Override
    public SyntaxKind kind() {
        return SyntaxKind.Parameter;
    }

    public SyntaxToken identifier() {
        return identifier;
    }

    public TypeClauseSyntax type() {
        return type;
    }

    @Override
    public List<SyntaxNode> getChildren() {
        var children = new ArrayList<SyntaxNode>();
        children.add(identifier);
        children.add(type);
        return children;
    }
}
