/** 关于语法的"事实表"。 */
final class SyntaxFacts {
    private SyntaxFacts() {
    }

    /** 二元运算符的优先级，数字越大结合越紧；0 表示不是二元运算符 */
    static int getBinaryOperatorPrecedence(SyntaxKind kind) {
        switch (kind) {
            case StarToken:
            case SlashToken:
                return 2;

            case PlusToken:
            case MinusToken:
                return 1;

            default:
                return 0;
        }
    }
}
