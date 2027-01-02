/** 关于语法的"事实表"。 */
final class SyntaxFacts {
    private SyntaxFacts() {
    }

    /** 一元运算符的优先级。比所有二元运算符都高，所以 -1 * 3 是 (-1) * 3 */
    static int getUnaryOperatorPrecedence(SyntaxKind kind) {
        switch (kind) {
            case PlusToken:
            case MinusToken:
            case BangToken:
                return 6;

            default:
                return 0;
        }
    }

    /** 二元运算符的优先级，数字越大结合越紧；0 表示不是二元运算符 */
    static int getBinaryOperatorPrecedence(SyntaxKind kind) {
        switch (kind) {
            case StarToken:
            case SlashToken:
                return 5;

            case PlusToken:
            case MinusToken:
                return 4;

            case EqualsEqualsToken:
            case BangEqualsToken:
                return 3;

            case AmpersandAmpersandToken:
                return 2;

            case PipePipeToken:
                return 1;

            default:
                return 0;
        }
    }

    /** 一个单词是关键字还是普通名字。加关键字只改这里，词法分析器不用动。 */
    static SyntaxKind getKeywordKind(String text) {
        switch (text) {
            case "true":
                return SyntaxKind.TrueKeyword;
            case "false":
                return SyntaxKind.FalseKeyword;
            default:
                return SyntaxKind.IdentifierToken;
        }
    }
}
