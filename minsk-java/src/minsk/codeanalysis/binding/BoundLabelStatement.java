package minsk.codeanalysis.binding;

import minsk.codeanalysis.syntax.SyntaxNode;

public final class BoundLabelStatement extends BoundStatement {
    private final BoundLabel label;

    public BoundLabelStatement(SyntaxNode syntax, BoundLabel label) {
        super(syntax);
        this.label = label;
    }

    @Override
    public BoundNodeKind kind() {
        return BoundNodeKind.LabelStatement;
    }

    public BoundLabel label() {
        return label;
    }
}
