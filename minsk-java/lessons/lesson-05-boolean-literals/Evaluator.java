/** 求值：后序遍历绑定树。它不再接触任何 token，只看运算的含义。 */
final class Evaluator {
    private final BoundExpression root;

    Evaluator(BoundExpression root) {
        this.root = root;
    }

    Object evaluate() {
        return evaluateExpression(root);
    }

    private Object evaluateExpression(BoundExpression node) {
        if (node instanceof BoundLiteralExpression n)
            return n.value();

        if (node instanceof BoundUnaryExpression u) {
            var operand = (int) evaluateExpression(u.operand());

            switch (u.operatorKind()) {
                case Identity:
                    return operand;
                case Negation:
                    return -operand;
                default:
                    throw new IllegalStateException("Unexpected unary operator " + u.operatorKind());
            }
        }

        if (node instanceof BoundBinaryExpression b) {
            var left = (int) evaluateExpression(b.left());
            var right = (int) evaluateExpression(b.right());

            switch (b.operatorKind()) {
                case Addition:
                    return left + right;
                case Subtraction:
                    return left - right;
                case Multiplication:
                    return left * right;
                case Division:
                    return left / right;
                default:
                    throw new IllegalStateException("Unexpected binary operator " + b.operatorKind());
            }
        }

        throw new IllegalStateException("Unexpected node " + node);
    }
}
