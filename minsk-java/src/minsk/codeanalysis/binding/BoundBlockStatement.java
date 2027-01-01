package minsk.codeanalysis.binding;

import java.util.List;

import minsk.codeanalysis.syntax.SyntaxNode;

public final class BoundBlockStatement extends BoundStatement {
    private final List<BoundStatement> statements;

    public BoundBlockStatement(SyntaxNode syntax, List<BoundStatement> statements) {
        super(syntax);
        this.statements = statements;
    }

    @Override
    public BoundNodeKind kind() {
        return BoundNodeKind.BlockStatement;
    }

    public List<BoundStatement> statements() {
        return statements;
    }
}
