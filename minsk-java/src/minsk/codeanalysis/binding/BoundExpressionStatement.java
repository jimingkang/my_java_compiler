package minsk.codeanalysis.binding;

import minsk.codeanalysis.syntax.SyntaxNode;

public final class BoundExpressionStatement extends BoundStatement {
    private final BoundExpression expression;

    public BoundExpressionStatement(SyntaxNode syntax, BoundExpression expression) {
        super(syntax);
        this.expression = expression;
    }

    @Override
    public BoundNodeKind kind() {
        return BoundNodeKind.ExpressionStatement;
    }

    public BoundExpression expression() {
        return expression;
    }
}
