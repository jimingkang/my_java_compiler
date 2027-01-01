package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

public final class ElseClauseSyntax extends SyntaxNode {
    private final SyntaxToken elseKeyword;
    private final StatementSyntax elseStatement;

    public ElseClauseSyntax(SyntaxTree syntaxTree, SyntaxToken elseKeyword, StatementSyntax elseStatement) {
        super(syntaxTree);
        this.elseKeyword = elseKeyword;
        this.elseStatement = elseStatement;
    }

    @Override
    public SyntaxKind kind() {
        return SyntaxKind.ElseClause;
    }

    public SyntaxToken elseKeyword() {
        return elseKeyword;
    }

    public StatementSyntax elseStatement() {
        return elseStatement;
    }

    @Override
    public List<SyntaxNode> getChildren() {
        var children = new ArrayList<SyntaxNode>();
        children.add(elseKeyword);
        children.add(elseStatement);
        return children;
    }
}
