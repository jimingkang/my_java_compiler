package minsk.codeanalysis.binding;

import minsk.codeanalysis.symbols.TypeSymbol;
import minsk.codeanalysis.symbols.VariableSymbol;
import minsk.codeanalysis.syntax.SyntaxNode;

public final class BoundAssignmentExpression extends BoundExpression {
    private final VariableSymbol variable;
    private final BoundExpression expression;

    public BoundAssignmentExpression(SyntaxNode syntax, VariableSymbol variable, BoundExpression expression) {
        super(syntax);
        this.variable = variable;
        this.expression = expression;
    }

    @Override
    public BoundNodeKind kind() {
        return BoundNodeKind.AssignmentExpression;
    }

    @Override
    public TypeSymbol type() {
        return expression().type();
    }

    public VariableSymbol variable() {
        return variable;
    }

    public BoundExpression expression() {
        return expression;
    }
}
