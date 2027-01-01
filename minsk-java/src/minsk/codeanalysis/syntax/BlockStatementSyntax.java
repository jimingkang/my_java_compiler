package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

public final class BlockStatementSyntax extends StatementSyntax {
    private final SyntaxToken openBraceToken;
    private final List<StatementSyntax> statements;
    private final SyntaxToken closeBraceToken;

    public BlockStatementSyntax(SyntaxTree syntaxTree, SyntaxToken openBraceToken, List<StatementSyntax> statements, SyntaxToken closeBraceToken) {
        super(syntaxTree);
        this.openBraceToken = openBraceToken;
        this.statements = statements;
        this.closeBraceToken = closeBraceToken;
    }

    @Override
    public SyntaxKind kind() {
        return SyntaxKind.BlockStatement;
    }

    public SyntaxToken openBraceToken() {
        return openBraceToken;
    }

    public List<StatementSyntax> statements() {
        return statements;
    }

    public SyntaxToken closeBraceToken() {
        return closeBraceToken;
    }

    @Override
    public List<SyntaxNode> getChildren() {
        var children = new ArrayList<SyntaxNode>();
        children.add(openBraceToken);
        children.addAll(statements);
        children.add(closeBraceToken);
        return children;
    }
}
