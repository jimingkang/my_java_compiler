import java.util.ArrayList;
import java.util.List;

/**
 * 语法分析器：token 列表 → 表达式树。手写递归下降，每级优先级一个方法：
 *
 *   parseTerm     加减这一层，操作数是 factor
 *   parseFactor   乘除这一层，操作数是 primary
 *   parsePrimary  数字，或者括号括起来的完整表达式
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
        var expression = parseExpression();
        matchToken(SyntaxKind.EndOfFileToken);
        return new SyntaxTree(expression, diagnostics);
    }

    private ExpressionSyntax parseExpression() {
        return parseTerm();
    }

    private ExpressionSyntax parseTerm() {
        var left = parseFactor();

        while (current().kind() == SyntaxKind.PlusToken ||
               current().kind() == SyntaxKind.MinusToken) {
            var operatorToken = nextToken();
            var right = parseFactor();
            left = new BinaryExpressionSyntax(left, operatorToken, right);    // 已有的整棵树变成左孩子，所以是左结合
        }

        return left;
    }

    private ExpressionSyntax parseFactor() {
        var left = parsePrimaryExpression();

        while (current().kind() == SyntaxKind.StarToken ||
               current().kind() == SyntaxKind.SlashToken) {
            var operatorToken = nextToken();
            var right = parsePrimaryExpression();
            left = new BinaryExpressionSyntax(left, operatorToken, right);
        }

        return left;
    }

    private ExpressionSyntax parsePrimaryExpression() {
        switch (current().kind()) {
            case OpenParenthesisToken: {
                var left = nextToken();
                var expression = parseExpression();
                var right = matchToken(SyntaxKind.CloseParenthesisToken);
                return new ParenthesizedExpressionSyntax(left, expression, right);
            }

            default: {
                var numberToken = matchToken(SyntaxKind.NumberToken);
                return new LiteralExpressionSyntax(numberToken);
            }
        }
    }
}
