package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

public final class GlobalStatementSyntax extends MemberSyntax {
    private final StatementSyntax statement;

    public GlobalStatementSyntax(SyntaxTree syntaxTree, StatementSyntax statement) {
        super(syntaxTree);
        this.statement = statement;
    }

    @Override
    public SyntaxKind kind() {
        return SyntaxKind.GlobalStatement;
    }

    public StatementSyntax statement() {
        return statement;
    }

    @Override
    public List<SyntaxNode> getChildren() {
        var children = new ArrayList<SyntaxNode>();
        children.add(statement);
        return children;
    }
}
