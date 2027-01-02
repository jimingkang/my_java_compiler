/** 二元运算。类型由运算符表决定，不再等于左操作数的类型：1 == 2 的两边是 int，结果是 bool。 */
record BoundBinaryExpression(BoundExpression left, BoundBinaryOperator op, BoundExpression right) implements BoundExpression {
    @Override
    public Class<?> type() {
        return op.type();
    }
}
