package minsk.codeanalysis.binding;

import minsk.codeanalysis.symbols.TypeSymbol;
import minsk.codeanalysis.symbols.VariableSymbol;
import minsk.codeanalysis.syntax.SyntaxNode;

public final class BoundVariableExpression extends BoundExpression {
    private final VariableSymbol variable;

    public BoundVariableExpression(SyntaxNode syntax, VariableSymbol variable) {
        super(syntax);
        this.variable = variable;
    }

    @Override
    public BoundNodeKind kind() {
        return BoundNodeKind.VariableExpression;
    }

    @Override
    public TypeSymbol type() {
        return variable().type();
    }

    public VariableSymbol variable() {
        return variable;
    }

    @Override
    public BoundConstant constantValue() {
        return variable().constant();
    }
}
