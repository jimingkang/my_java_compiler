package minsk.codeanalysis.binding;

import minsk.codeanalysis.syntax.SyntaxNode;

public final class BoundDoWhileStatement extends BoundLoopStatement {
    private final BoundStatement body;
    private final BoundExpression condition;

    public BoundDoWhileStatement(SyntaxNode syntax, BoundStatement body, BoundExpression condition, BoundLabel breakLabel, BoundLabel continueLabel) {
        super(syntax, breakLabel, continueLabel);
        this.body = body;
        this.condition = condition;
    }

    @Override
    public BoundNodeKind kind() {
        return BoundNodeKind.DoWhileStatement;
    }

    public BoundStatement body() {
        return body;
    }

    public BoundExpression condition() {
        return condition;
    }
}
