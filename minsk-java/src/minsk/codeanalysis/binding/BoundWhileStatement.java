package minsk.codeanalysis.binding;

import minsk.codeanalysis.syntax.SyntaxNode;

public final class BoundWhileStatement extends BoundLoopStatement {
    private final BoundExpression condition;
    private final BoundStatement body;

    public BoundWhileStatement(SyntaxNode syntax, BoundExpression condition, BoundStatement body, BoundLabel breakLabel, BoundLabel continueLabel) {
        super(syntax, breakLabel, continueLabel);
        this.condition = condition;
        this.body = body;
    }

    @Override
    public BoundNodeKind kind() {
        return BoundNodeKind.WhileStatement;
    }

    public BoundExpression condition() {
        return condition;
    }

    public BoundStatement body() {
        return body;
    }
}
