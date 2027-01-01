/** 一元运算。类型和操作数相同。 */
record BoundUnaryExpression(BoundUnaryOperator op, BoundExpression operand) implements BoundExpression {
    @Override
    public Class<?> type() {
        return operand.type();
    }
}
