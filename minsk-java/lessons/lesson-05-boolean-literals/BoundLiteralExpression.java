/** 字面量。只有值，没有 token：求值不需要知道它在源码里长什么样。 */
record BoundLiteralExpression(Object value) implements BoundExpression {
    @Override
    public Class<?> type() {
        return value.getClass();
    }
}
