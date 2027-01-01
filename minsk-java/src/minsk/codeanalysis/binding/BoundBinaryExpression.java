package minsk.codeanalysis.binding;

import minsk.codeanalysis.symbols.TypeSymbol;
import minsk.codeanalysis.syntax.SyntaxNode;

public final class BoundBinaryExpression extends BoundExpression {
    private final BoundExpression left;
    private final BoundBinaryOperator op;
    private final BoundExpression right;
    private final BoundConstant constantValue;

    public BoundBinaryExpression(SyntaxNode syntax, BoundExpression left, BoundBinaryOperator op, BoundExpression right) {
        super(syntax);
        this.left = left;
        this.op = op;
        this.right = right;
        this.constantValue = ConstantFolding.fold(left, op, right);
    }

    @Override
    public BoundNodeKind kind() {
        return BoundNodeKind.BinaryExpression;
    }

    @Override
    public TypeSymbol type() {
        return op().type();
    }

    public BoundExpression left() {
        return left;
    }

    public BoundBinaryOperator op() {
        return op;
    }

    public BoundExpression right() {
        return right;
    }

    @Override
    public BoundConstant constantValue() {
        return constantValue;
    }
}
