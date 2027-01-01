/** 求值：后序遍历绑定树。它不再接触任何 token，只看运算的含义。 */
final class Evaluator {
    private final BoundExpression root;

    Evaluator(BoundExpression root) {
        this.root = root;
    }

    int evaluate() {
        return evaluateExpression(root);
    }

    private int evaluateExpression(BoundExpression node) {
        if (node instanceof BoundLiteralExpression n)
            return (int) n.value();

        if (node instanceof BoundUnaryExpression u) {
            var operand = evaluateExpression(u.operand());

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
            var left = evaluateExpression(b.left());
            var right = evaluateExpression(b.right());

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
