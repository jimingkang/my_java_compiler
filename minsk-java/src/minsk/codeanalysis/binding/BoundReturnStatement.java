package minsk.codeanalysis.binding;

import minsk.codeanalysis.syntax.SyntaxNode;

public final class BoundReturnStatement extends BoundStatement {
    private final BoundExpression expression;

    public BoundReturnStatement(SyntaxNode syntax, BoundExpression expression) {
        super(syntax);
        this.expression = expression;
    }

    @Override
    public BoundNodeKind kind() {
        return BoundNodeKind.ReturnStatement;
    }

    public BoundExpression expression() {
        return expression;
    }
}
