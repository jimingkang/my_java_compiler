/**
 * 求值：后序遍历绑定树。它不再接触任何 token，只看运算的含义。
 * 这里的强制转换不会失败，因为 Binder 已经检查过类型。
 */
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
            var operand = evaluateExpression(u.operand());

            switch (u.operatorKind()) {
                case Identity:
                    return (int) operand;
                case Negation:
                    return -(int) operand;
                case LogicalNegation:
                    return !(boolean) operand;
                default:
                    throw new IllegalStateException("Unexpected unary operator " + u.operatorKind());
            }
        }

        if (node instanceof BoundBinaryExpression b) {
            var left = evaluateExpression(b.left());
            var right = evaluateExpression(b.right());

            switch (b.operatorKind()) {
                case Addition:
                    return (int) left + (int) right;
                case Subtraction:
                    return (int) left - (int) right;
                case Multiplication:
                    return (int) left * (int) right;
                case Division:
                    return (int) left / (int) right;
                // 和原版一样没有短路：left 和 right 在上面都已经算过了
                case LogicalAnd:
                    return (boolean) left && (boolean) right;
                case LogicalOr:
                    return (boolean) left || (boolean) right;
                default:
                    throw new IllegalStateException("Unexpected binary operator " + b.operatorKind());
            }
        }

        throw new IllegalStateException("Unexpected node " + node);
    }
}
