/** 二元运算。类型和左操作数相同。 */
record BoundBinaryExpression(BoundExpression left, BoundBinaryOperatorKind operatorKind, BoundExpression right) implements BoundExpression {
    @Override
    public Class<?> type() {
        return left.type();
    }
}
