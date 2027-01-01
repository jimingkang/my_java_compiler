package minsk.codeanalysis.binding;

import minsk.codeanalysis.symbols.TypeSymbol;
import minsk.codeanalysis.syntax.SyntaxNode;

public abstract class BoundExpression extends BoundNode {
    protected BoundExpression(SyntaxNode syntax) {
        super(syntax);
    }

    public abstract TypeSymbol type();
    public BoundConstant constantValue() {
        return null;
    }
}
