import java.util.ArrayList;
import java.util.List;

/**
 * 绑定：语法树 → 绑定树，也就是语义分析。
 *
 * 语法分析只管"形状对不对"，这里管"有没有意义"：自底向上算出每个表达式的类型，
 * 再看这个运算符能不能用在这些类型上。
 */
final class Binder {
    private final List<String> diagnostics = new ArrayList<>();

    List<String> diagnostics() {
        return diagnostics;
    }

    BoundExpression bindExpression(ExpressionSyntax syntax) {
        switch (syntax.kind()) {
            case ParenthesizedExpression:
                // 括号的作用已经体现在树的形状里了，绑定树不再需要它
                return bindExpression(((ParenthesizedExpressionSyntax) syntax).expression());
            case LiteralExpression:
                return bindLiteralExpression((LiteralExpressionSyntax) syntax);
            case UnaryExpression:
                return bindUnaryExpression((UnaryExpressionSyntax) syntax);
            case BinaryExpression:
                return bindBinaryExpression((BinaryExpressionSyntax) syntax);
            default:
                throw new IllegalStateException("Unexpected syntax " + syntax.kind());
        }
    }

    private BoundExpression bindLiteralExpression(LiteralExpressionSyntax syntax) {
        // 语法分析造出来的假 token 没有值，当作 0
        var value = syntax.value();
        return new BoundLiteralExpression(value == null ? 0 : value);
    }

    private BoundExpression bindUnaryExpression(UnaryExpressionSyntax syntax) {
        var boundOperand = bindExpression(syntax.operand());
        var boundOperator = BoundUnaryOperator.bind(syntax.operatorToken().kind(), boundOperand.type());

        if (boundOperator == null) {
            diagnostics.add("Unary operator '" + syntax.operatorToken().text() + "' is not defined for type " + boundOperand.type().getSimpleName() + ".");
            return boundOperand;
        }

        return new BoundUnaryExpression(boundOperator, boundOperand);
    }

    private BoundExpression bindBinaryExpression(BinaryExpressionSyntax syntax) {
        var boundLeft = bindExpression(syntax.left());
        var boundRight = bindExpression(syntax.right());
        var boundOperator = BoundBinaryOperator.bind(syntax.operatorToken().kind(), boundLeft.type(), boundRight.type());

        if (boundOperator == null) {
            diagnostics.add("Binary operator '" + syntax.operatorToken().text() + "' is not defined for types " +
                            boundLeft.type().getSimpleName() + " and " + boundRight.type().getSimpleName() + ".");
            return boundLeft;
        }

        return new BoundBinaryExpression(boundLeft, boundOperator, boundRight);
    }
}
