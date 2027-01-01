package minsk.codeanalysis.binding;

import minsk.codeanalysis.syntax.SyntaxNode;

public final class BoundIfStatement extends BoundStatement {
    private final BoundExpression condition;
    private final BoundStatement thenStatement;
    private final BoundStatement elseStatement;

    public BoundIfStatement(SyntaxNode syntax, BoundExpression condition, BoundStatement thenStatement, BoundStatement elseStatement) {
        super(syntax);
        this.condition = condition;
        this.thenStatement = thenStatement;
        this.elseStatement = elseStatement;
    }

    @Override
    public BoundNodeKind kind() {
        return BoundNodeKind.IfStatement;
    }

    public BoundExpression condition() {
        return condition;
    }

    public BoundStatement thenStatement() {
        return thenStatement;
    }

    public BoundStatement elseStatement() {
        return elseStatement;
    }
}
