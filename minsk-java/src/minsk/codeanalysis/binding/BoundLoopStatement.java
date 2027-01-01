package minsk.codeanalysis.binding;

import minsk.codeanalysis.syntax.SyntaxNode;

public abstract class BoundLoopStatement extends BoundStatement {
    private final BoundLabel breakLabel;
    private final BoundLabel continueLabel;

    protected BoundLoopStatement(SyntaxNode syntax, BoundLabel breakLabel, BoundLabel continueLabel) {
        super(syntax);
        this.breakLabel = breakLabel;
        this.continueLabel = continueLabel;
    }

    public BoundLabel breakLabel() {
        return breakLabel;
    }

    public BoundLabel continueLabel() {
        return continueLabel;
    }
}
