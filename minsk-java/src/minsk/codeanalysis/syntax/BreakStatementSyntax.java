package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

public final class BreakStatementSyntax extends StatementSyntax {
    private final SyntaxToken keyword;

    public BreakStatementSyntax(SyntaxTree syntaxTree, SyntaxToken keyword) {
        super(syntaxTree);
        this.keyword = keyword;
    }

    @Override
    public SyntaxKind kind() {
        return SyntaxKind.BreakStatement;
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
