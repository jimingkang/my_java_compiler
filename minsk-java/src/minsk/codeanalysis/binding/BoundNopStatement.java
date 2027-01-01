package minsk.codeanalysis.binding;

import minsk.codeanalysis.syntax.SyntaxNode;

public final class BoundNopStatement extends BoundStatement {
    public BoundNopStatement(SyntaxNode syntax) {
        super(syntax);
    }

    @Override
    public BoundNodeKind kind() {
        return BoundNodeKind.NopStatement;
    }
}
