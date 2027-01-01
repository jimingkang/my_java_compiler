/** 一元运算。类型和操作数相同。 */
record BoundUnaryExpression(BoundUnaryOperatorKind operatorKind, BoundExpression operand) implements BoundExpression {
    @Override
    public Class<?> type() {
        return operand.type();
    }
}
