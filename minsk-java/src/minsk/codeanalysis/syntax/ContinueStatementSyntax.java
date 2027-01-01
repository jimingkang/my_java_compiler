package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

public final class ContinueStatementSyntax extends StatementSyntax {
    private final SyntaxToken keyword;

    public ContinueStatementSyntax(SyntaxTree syntaxTree, SyntaxToken keyword) {
        super(syntaxTree);
        this.keyword = keyword;
    }

    @Override
    public SyntaxKind kind() {
        return SyntaxKind.ContinueStatement;
    }

    public SyntaxToken keyword() {
        return keyword;
    }

    @Override
    public List<SyntaxNode> getChildren() {
        var children = new ArrayList<SyntaxNode>();
        children.add(keyword);
        return children;
    }
}
