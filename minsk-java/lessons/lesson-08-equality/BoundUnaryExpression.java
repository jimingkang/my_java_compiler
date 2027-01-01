/** 一元运算。类型由运算符表决定。 */
record BoundUnaryExpression(BoundUnaryOperator op, BoundExpression operand) implements BoundExpression {
    @Override
    public Class<?> type() {
        return op.type();
    }
}
