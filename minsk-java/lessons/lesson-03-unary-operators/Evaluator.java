/** 求值：后序遍历语法树，先算左右孩子，再按运算符合并。 */
final class Evaluator {
    private final ExpressionSyntax root;

    Evaluator(ExpressionSyntax root) {
        this.root = root;
    }

    int evaluate() {
        return evaluateExpression(root);
    }

    private int evaluateExpression(ExpressionSyntax node) {
        if (node instanceof LiteralExpressionSyntax n)
            return (int) n.literalToken().value();

        if (node instanceof UnaryExpressionSyntax u) {
            var operand = evaluateExpression(u.operand());

            switch (u.operatorToken().kind()) {
                case PlusToken:
                    return operand;
                case MinusToken:
                    return -operand;
                default:
                    throw new IllegalStateException("Unexpected unary operator " + u.operatorToken().kind());
            }
        }

        if (node instanceof BinaryExpressionSyntax b) {
            var left = evaluateExpression(b.left());
            var right = evaluateExpression(b.right());

            switch (b.operatorToken().kind()) {
                case PlusToken:
                    return left + right;
                case MinusToken:
                    return left - right;
                case StarToken:
                    return left * right;
                case SlashToken:
                    return left / right;
                default:
                    throw new IllegalStateException("Unexpected binary operator " + b.operatorToken().kind());
            }
        }

        if (node instanceof ParenthesizedExpressionSyntax p)
            return evaluateExpression(p.expression());

        throw new IllegalStateException("Unexpected node " + node.kind());
    }
}
