package minsk.codeanalysis.binding;

import minsk.codeanalysis.symbols.TypeSymbol;
import minsk.codeanalysis.symbols.VariableSymbol;
import minsk.codeanalysis.syntax.SyntaxNode;

public final class BoundCompoundAssignmentExpression extends BoundExpression {
    private final VariableSymbol variable;
    private final BoundBinaryOperator op;
    private final BoundExpression expression;

    public BoundCompoundAssignmentExpression(SyntaxNode syntax, VariableSymbol variable, BoundBinaryOperator op, BoundExpression expression) {
        super(syntax);
        this.variable = variable;
        this.op = op;
        this.expression = expression;
    }

    @Override
    public BoundNodeKind kind() {
        return BoundNodeKind.CompoundAssignmentExpression;
    }

    @Override
    public TypeSymbol type() {
        return expression().type();
    }

    public VariableSymbol variable() {
        return variable;
    }

    public BoundBinaryOperator op() {
        return op;
    }

    public BoundExpression expression() {
        return expression;
    }
}
