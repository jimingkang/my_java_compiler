/** 一元运算符表的一行："哪个符号" + "操作数是什么类型" → "什么运算" + "结果是什么类型"。 */
record BoundUnaryOperator(SyntaxKind syntaxKind, BoundUnaryOperatorKind kind, Class<?> operandType, Class<?> type) {
    /** 结果和操作数类型相同 */
    private BoundUnaryOperator(SyntaxKind syntaxKind, BoundUnaryOperatorKind kind, Class<?> operandType) {
        this(syntaxKind, kind, operandType, operandType);
    }

    private static final BoundUnaryOperator[] OPERATORS = {
            new BoundUnaryOperator(SyntaxKind.BangToken, BoundUnaryOperatorKind.LogicalNegation, Boolean.class),

            new BoundUnaryOperator(SyntaxKind.PlusToken, BoundUnaryOperatorKind.Identity, Integer.class),
            new BoundUnaryOperator(SyntaxKind.MinusToken, BoundUnaryOperatorKind.Negation, Integer.class),
    };

    /** 返回 null 表示这个运算符不能用在这个类型上 */
    static BoundUnaryOperator bind(SyntaxKind syntaxKind, Class<?> operandType) {
        for (var op : OPERATORS) {
            if (op.syntaxKind == syntaxKind && op.operandType == operandType)
                return op;
        }

        return null;
    }
}
