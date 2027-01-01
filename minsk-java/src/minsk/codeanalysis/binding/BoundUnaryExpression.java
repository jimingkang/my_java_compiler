package minsk.codeanalysis.binding;

import minsk.codeanalysis.symbols.TypeSymbol;
import minsk.codeanalysis.syntax.SyntaxNode;

public final class BoundUnaryExpression extends BoundExpression {
    private final BoundUnaryOperator op;
    private final BoundExpression operand;
    private final BoundConstant constantValue;

    public BoundUnaryExpression(SyntaxNode syntax, BoundUnaryOperator op, BoundExpression operand) {
        super(syntax);
        this.op = op;
        this.operand = operand;
        this.constantValue = ConstantFolding.fold(op, operand);
    }

    @Override
    public BoundNodeKind kind() {
        return BoundNodeKind.UnaryExpression;
    }

    @Override
    public TypeSymbol type() {
        return op().type();
    }

    public BoundUnaryOperator op() {
        return op;
    }

    public BoundExpression operand() {
        return operand;
    }

    @Override
    public BoundConstant constantValue() {
        return constantValue;
    }
}
