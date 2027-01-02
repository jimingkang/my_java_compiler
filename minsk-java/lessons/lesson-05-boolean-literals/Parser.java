import java.util.ArrayList;
import java.util.List;

/**
 * 语法分析器：token 列表 → 表达式树。
 *
 * 优先级不再由方法的层次决定，而是查 SyntaxFacts 里的表。
 */
final class Parser {
    private final List<SyntaxToken> tokens = new ArrayList<>();
    private final List<String> diagnostics = new ArrayList<>();
    private int position;

    Parser(String text) {
        var lexer = new Lexer(text);
        SyntaxToken token;
        do {
            token = lexer.nextToken();

            // 空白和非法字符对语法没有意义，在这里丢掉
            if (token.kind() != SyntaxKind.WhitespaceToken && token.kind() != SyntaxKind.BadToken)
                tokens.add(token);
        } while (token.kind() != SyntaxKind.EndOfFileToken);

        diagnostics.addAll(lexer.diagnostics());
    }

    private SyntaxToken current() {
        // 末尾的 EndOfFileToken 可以反复读到
        return tokens.get(Math.min(position, tokens.size() - 1));
    }

    private SyntaxToken nextToken() {
        var current = current();
        position++;
        return current;
    }

    /** 期望一个 kind 类型的 token。不是的话记一条错误，并造一个假的返回，这样分析可以继续往下走。 */
    private SyntaxToken matchToken(SyntaxKind kind) {
        if (current().kind() == kind)
            return nextToken();

        diagnostics.add("ERROR: Unexpected token <" + current().kind() + ">, expected <" + kind + ">.");
        return new SyntaxToken(kind, current().position(), null, null);
    }

    SyntaxTree parse() {
        var expression = parseExpression(0);
        matchToken(SyntaxKind.EndOfFileToken);
        return new SyntaxTree(expression, diagnostics);
    }

    /**
     * 所有运算符共用这一个方法：开头的 + - 是一元，操作数后面的 + - 是二元，靠位置区分。
     *
     * parentPrecedence 是左边那个运算符的优先级：
     * 只有比它更紧的运算符，才能把当前的 left 抢过来当自己的左操作数。
     */
    private ExpressionSyntax parseExpression(int parentPrecedence) {
        ExpressionSyntax left;
        var unaryOperatorPrecedence = SyntaxFacts.getUnaryOperatorPrecedence(current().kind());
        if (unaryOperatorPrecedence != 0 && unaryOperatorPrecedence >= parentPrecedence) {
            var operatorToken = nextToken();
            var operand = parseExpression(unaryOperatorPrecedence);
            left = new UnaryExpressionSyntax(operatorToken, operand);
        } else {
            left = parsePrimaryExpression();
        }

        while (true) {
            var precedence = SyntaxFacts.getBinaryOperatorPrecedence(current().kind());
            if (precedence == 0 || precedence <= parentPrecedence)    // 0 表示不是二元运算符；相等也停下，所以是左结合
                break;

            var operatorToken = nextToken();
            var right = parseExpression(precedence);
            left = new BinaryExpressionSyntax(left, operatorToken, right);
        }

        return left;
    }

    private ExpressionSyntax parsePrimaryExpression() {
        switch (current().kind()) {
            case OpenParenthesisToken: {
                var left = nextToken();
                var expression = parseExpression(0);
                var right = matchToken(SyntaxKind.CloseParenthesisToken);
                return new ParenthesizedExpressionSyntax(left, expression, right);
            }

            case FalseKeyword:
            case TrueKeyword: {
                var keywordToken = nextToken();
                var value = keywordToken.kind() == SyntaxKind.TrueKeyword;
                return new LiteralExpressionSyntax(keywordToken, value);
            }

            default: {
                var numberToken = matchToken(SyntaxKind.NumberToken);
                return new LiteralExpressionSyntax(numberToken);
            }
        }
    }
}
