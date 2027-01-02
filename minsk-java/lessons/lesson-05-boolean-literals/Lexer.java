import java.util.ArrayList;
import java.util.List;

/** 词法分析器：字符 → token。每次调用 nextToken() 返回一个，到末尾后一直返回 EndOfFileToken。 */
final class Lexer {
    private final String text;
    private final List<String> diagnostics = new ArrayList<>();
    private int position;

    Lexer(String text) {
        this.text = text;
    }

    List<String> diagnostics() {
        return diagnostics;
    }

    private char current() {
        return position >= text.length() ? '\0' : text.charAt(position);
    }

    SyntaxToken nextToken() {
        if (position >= text.length())
            return new SyntaxToken(SyntaxKind.EndOfFileToken, position, "\0", null);

        var start = position;

        if (isDigit(current())) {
            while (isDigit(current()))
                position++;

            var number = text.substring(start, position);
            var value = 0;
            try {
                value = Integer.parseInt(number);
            } catch (NumberFormatException e) {
                diagnostics.add("The number " + number + " isn't valid Int32.");
            }
            return new SyntaxToken(SyntaxKind.NumberToken, start, number, value);
        }

        if (Character.isWhitespace(current())) {
            while (Character.isWhitespace(current()))
                position++;

            return new SyntaxToken(SyntaxKind.WhitespaceToken, start, text.substring(start, position), null);
        }

        if (Character.isLetter(current())) {
            while (Character.isLetter(current()))
                position++;

            var word = text.substring(start, position);
            return new SyntaxToken(SyntaxFacts.getKeywordKind(word), start, word, null);
        }

        switch (current()) {
            case '+':
                return operator(SyntaxKind.PlusToken, 1);
            case '-':
                return operator(SyntaxKind.MinusToken, 1);
            case '*':
                return operator(SyntaxKind.StarToken, 1);
            case '/':
                return operator(SyntaxKind.SlashToken, 1);
            case '(':
                return operator(SyntaxKind.OpenParenthesisToken, 1);
            case ')':
                return operator(SyntaxKind.CloseParenthesisToken, 1);
        }

        diagnostics.add("ERROR: bad character input: '" + current() + "'");
        return operator(SyntaxKind.BadToken, 1);
    }

    /** 取 length 个字符作为一个 token，并前进 */
    private SyntaxToken operator(SyntaxKind kind, int length) {
        var start = position;
        position += length;
        return new SyntaxToken(kind, start, text.substring(start, position), null);
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }
}
