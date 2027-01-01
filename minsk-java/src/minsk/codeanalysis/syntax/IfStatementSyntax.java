package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

public final class IfStatementSyntax extends StatementSyntax {
    private final SyntaxToken ifKeyword;
    private final ExpressionSyntax condition;
    private final StatementSyntax thenStatement;
    private final ElseClauseSyntax elseClause;

    public IfStatementSyntax(SyntaxTree syntaxTree, SyntaxToken ifKeyword, ExpressionSyntax condition, StatementSyntax thenStatement, ElseClauseSyntax elseClause) {
        super(syntaxTree);
        this.ifKeyword = ifKeyword;
        this.condition = condition;
        this.thenStatement = thenStatement;
        this.elseClause = elseClause;
    }

    @Override
    public SyntaxKind kind() {
        return SyntaxKind.IfStatement;
    }

    public SyntaxToken ifKeyword() {
        return ifKeyword;
    }

    public ExpressionSyntax condition() {
        return condition;
    }

    public StatementSyntax thenStatement() {
        return thenStatement;
    }

    public ElseClauseSyntax elseClause() {
        return elseClause;
    }

    @Override
    public List<SyntaxNode> getChildren() {
        var children = new ArrayList<SyntaxNode>();
        children.add(ifKeyword);
        children.add(condition);
        children.add(thenStatement);
        if (elseClause != null)
            children.add(elseClause);
        return children;
    }
}
