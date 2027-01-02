/** 一元运算的含义。语法上都叫 MinusToken，含义上这里是"取负"，二元那边是"减法"。 */
enum BoundUnaryOperatorKind {
    Identity,
    Negation,
    LogicalNegation
}
