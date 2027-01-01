package minsk.codeanalysis.binding;

import minsk.codeanalysis.syntax.SyntaxNode;

public final class BoundConditionalGotoStatement extends BoundStatement {
    private final BoundLabel label;
    private final BoundExpression condition;
    private final boolean jumpIfTrue;

    public BoundConditionalGotoStatement(SyntaxNode syntax, BoundLabel label, BoundExpression condition, boolean jumpIfTrue) {
        super(syntax);
        this.label = label;
        this.condition = condition;
        this.jumpIfTrue = jumpIfTrue;
    }

    @Override
    public BoundNodeKind kind() {
        return BoundNodeKind.ConditionalGotoStatement;
    }

    public BoundLabel label() {
        return label;
    }

    public BoundExpression condition() {
        return condition;
    }

    public boolean jumpIfTrue() {
        return jumpIfTrue;
    }
}
