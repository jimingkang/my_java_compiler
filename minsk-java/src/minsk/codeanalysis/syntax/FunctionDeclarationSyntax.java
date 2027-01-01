package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

public final class FunctionDeclarationSyntax extends MemberSyntax {
    private final SyntaxToken functionKeyword;
    private final SyntaxToken identifier;
    private final SyntaxToken openParenthesisToken;
    private final SeparatedSyntaxList<ParameterSyntax> parameters;
    private final SyntaxToken closeParenthesisToken;
    private final TypeClauseSyntax type;
    private final BlockStatementSyntax body;

    public FunctionDeclarationSyntax(SyntaxTree syntaxTree, SyntaxToken functionKeyword, SyntaxToken identifier, SyntaxToken openParenthesisToken, SeparatedSyntaxList<ParameterSyntax> parameters, SyntaxToken closeParenthesisToken, TypeClauseSyntax type, BlockStatementSyntax body) {
        super(syntaxTree);
        this.functionKeyword = functionKeyword;
        this.identifier = identifier;
        this.openParenthesisToken = openParenthesisToken;
        this.parameters = parameters;
        this.closeParenthesisToken = closeParenthesisToken;
        this.type = type;
        this.body = body;
    }

    @Override
    public SyntaxKind kind() {
        return SyntaxKind.FunctionDeclaration;
    }

    public SyntaxToken functionKeyword() {
        return functionKeyword;
    }

    public SyntaxToken identifier() {
        return identifier;
    }

    public SyntaxToken openParenthesisToken() {
        return openParenthesisToken;
    }

    public SeparatedSyntaxList<ParameterSyntax> parameters() {
        return parameters;
    }

    public SyntaxToken closeParenthesisToken() {
        return closeParenthesisToken;
    }

    public TypeClauseSyntax type() {
        return type;
    }

    public BlockStatementSyntax body() {
        return body;
    }

    @Override
    public List<SyntaxNode> getChildren() {
        var children = new ArrayList<SyntaxNode>();
        children.add(functionKeyword);
        children.add(identifier);
        children.add(openParenthesisToken);
        children.addAll(parameters.getWithSeparators());
        children.add(closeParenthesisToken);
        if (type != null)
            children.add(type);
        children.add(body);
        return children;
    }
}
