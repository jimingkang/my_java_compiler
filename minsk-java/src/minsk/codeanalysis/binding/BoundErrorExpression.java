package minsk.codeanalysis.binding;

import minsk.codeanalysis.symbols.TypeSymbol;
import minsk.codeanalysis.syntax.SyntaxNode;

// TODO: Should the error expression accept an array of bound nodes so that we don't drop
//       parts of the bound tree on the floor?

public final class BoundErrorExpression extends BoundExpression {
    public BoundErrorExpression(SyntaxNode syntax) {
        super(syntax);
    }

    @Override
    public BoundNodeKind kind() {
        return BoundNodeKind.ErrorExpression;
    }

    @Override
    public TypeSymbol type() {
        return TypeSymbol.Error;
    }
}
