package minsk.codeanalysis.binding;

import minsk.codeanalysis.syntax.SyntaxNode;

public final class BoundGotoStatement extends BoundStatement {
    private final BoundLabel label;

    public BoundGotoStatement(SyntaxNode syntax, BoundLabel label) {
        super(syntax);
        this.label = label;
    }

    @Override
    public BoundNodeKind kind() {
        return BoundNodeKind.GotoStatement;
    }

    public BoundLabel label() {
        return label;
    }
}
