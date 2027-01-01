package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

import minsk.codeanalysis.DiagnosticBag;
import minsk.codeanalysis.symbols.TypeSymbol;
import minsk.codeanalysis.text.SourceText;
import minsk.codeanalysis.text.TextLocation;
import minsk.codeanalysis.text.TextSpan;

/**
 * 词法分析器：手写的 switch，一次产出一个 token。
 * 空白和注释不丢弃，而是作为"琐碎内容"（trivia）挂在相邻的 token 上，
 * 所以把语法树里所有 token 连同 trivia 拼起来，能一字不差地还原源码。
 */
public final class Lexer {
    private final DiagnosticBag diagnostics = new DiagnosticBag();
    private final SyntaxTree syntaxTree;
    private final SourceText text;
    private int position;

    private int start;
    private SyntaxKind kind;
    private Object value;
    private List<SyntaxTrivia> triviaBuilder = new ArrayList<SyntaxTrivia>();

    public Lexer(SyntaxTree syntaxTree) {
        this.syntaxTree = syntaxTree;
        this.text = syntaxTree.text();
    }

    public DiagnosticBag diagnostics() {
        return diagnostics;
    }

    private char current() {
        return peek(0);
    }

    private char lookahead() {
        return peek(1);
    }

    private char peek(int offset) {
        var index = position + offset;

        if (index >= text.length())
            return '\0';

        return text.charAt(index);
    }

    public SyntaxToken lex() {
        readTrivia(true);

        var leadingTrivia = List.copyOf(triviaBuilder);
        var tokenStart = position;

        readToken();

        var tokenKind = kind;
        var tokenValue = value;
        var tokenLength = position - start;

        readTrivia(false);

        var trailingTrivia = List.copyOf(triviaBuilder);

        var tokenText = SyntaxFacts.getText(tokenKind);
        if (tokenText == null)
            tokenText = text.toString(tokenStart, tokenLength);

        return new SyntaxToken(syntaxTree, tokenKind, tokenStart, tokenText, tokenValue, leadingTrivia, trailingTrivia);
    }

    private void readTrivia(boolean leading) {
        triviaBuilder.clear();

        var done = false;

        while (!done) {
            start = position;
            kind = SyntaxKind.BadToken;
            value = null;

            switch (current()) {
                case '\0':
                    done = true;
                    break;
                case '/':
                    if (lookahead() == '/') {
                        readSingleLineComment();
                    } else if (lookahead() == '*') {
                        readMultiLineComment();
                    } else {
                        done = true;
                    }
                    break;
                case '\n':
                case '\r':
                    if (!leading)
                        done = true;
                    readLineBreak();
                    break;
                case ' ':
                case '\t':
                    readWhiteSpace();
                    break;
                default:
                    if (Character.isWhitespace(current()))
                        readWhiteSpace();
                    else
                        done = true;
                    break;
            }

            var length = position - start;
            if (length > 0) {
                var triviaText = text.toString(start, length);
                var trivia = new SyntaxTrivia(syntaxTree, kind, start, triviaText);
                triviaBuilder.add(trivia);
            }
        }
    }

    private void readLineBreak() {
        if (current() == '\r' && lookahead() == '\n') {
            position += 2;
        } else {
            position++;
        }

        kind = SyntaxKind.LineBreakTrivia;
    }

    private void readWhiteSpace() {
        var done = false;

        while (!done) {
            switch (current()) {
                case '\0':
                case '\r':
                case '\n':
                    done = true;
                    break;
                default:
                    if (!Character.isWhitespace(current()))
                        done = true;
                    else
                        position++;
                    break;
            }
        }

        kind = SyntaxKind.WhitespaceTrivia;
    }

    private void readSingleLineComment() {
        position += 2;
        var done = false;

        while (!done) {
            switch (current()) {
                case '\0':
                case '\r':
                case '\n':
                    done = true;
                    break;
                default:
                    position++;
                    break;
            }
        }

        kind = SyntaxKind.SingleLineCommentTrivia;
    }

    private void readMultiLineComment() {
        position += 2;
        var done = false;

        while (!done) {
            switch (current()) {
                case '\0':
                    var span = new TextSpan(start, 2);
                    var location = new TextLocation(text, span);
                    diagnostics.reportUnterminatedMultiLineComment(location);
                    done = true;
                    break;
                case '*':
                    if (lookahead() == '/') {
                        position++;
                        done = true;
                    }
                    position++;
                    break;
                default:
                    position++;
                    break;
            }
        }

        kind = SyntaxKind.MultiLineCommentTrivia;
    }

    private void readToken() {
        start = position;
        kind = SyntaxKind.BadToken;
        value = null;

        switch (current()) {
            case '\0':
                kind = SyntaxKind.EndOfFileToken;
                break;
            case '+':
                position++;
                if (current() != '=') {
                    kind = SyntaxKind.PlusToken;
                } else {
                    kind = SyntaxKind.PlusEqualsToken;
                    position++;
                }
                break;
            case '-':
                position++;
                if (current() != '=') {
                    kind = SyntaxKind.MinusToken;
                } else {
                    kind = SyntaxKind.MinusEqualsToken;
                    position++;
                }
                break;
            case '*':
                position++;
                if (current() != '=') {
                    kind = SyntaxKind.StarToken;
                } else {
                    kind = SyntaxKind.StarEqualsToken;
                    position++;
                }
                break;
            case '/':
                position++;
                if (current() != '=') {
                    kind = SyntaxKind.SlashToken;
                } else {
                    kind = SyntaxKind.SlashEqualsToken;
                    position++;
                }
                break;
            case '(':
                kind = SyntaxKind.OpenParenthesisToken;
                position++;
                break;
            case ')':
                kind = SyntaxKind.CloseParenthesisToken;
                position++;
                break;
            case '{':
                kind = SyntaxKind.OpenBraceToken;
                position++;
                break;
            case '}':
                kind = SyntaxKind.CloseBraceToken;
                position++;
                break;
            case ':':
                kind = SyntaxKind.ColonToken;
                position++;
                break;
            case ',':
                kind = SyntaxKind.CommaToken;
                position++;
                break;
            case '~':
                kind = SyntaxKind.TildeToken;
                position++;
                break;
            case '^':
                position++;
                if (current() != '=') {
                    kind = SyntaxKind.HatToken;
                } else {
                    kind = SyntaxKind.HatEqualsToken;
                    position++;
                }
                break;
            case '&':
                position++;
                if (current() == '&') {
                    kind = SyntaxKind.AmpersandAmpersandToken;
                    position++;
                } else if (current() == '=') {
                    kind = SyntaxKind.AmpersandEqualsToken;
                    position++;
                } else {
                    kind = SyntaxKind.AmpersandToken;
                }
                break;
            case '|':
                position++;
                if (current() == '|') {
                    kind = SyntaxKind.PipePipeToken;
                    position++;
                } else if (current() == '=') {
                    kind = SyntaxKind.PipeEqualsToken;
                    position++;
                } else {
                    kind = SyntaxKind.PipeToken;
                }
                break;
            case '=':
                position++;
                if (current() != '=') {
                    kind = SyntaxKind.EqualsToken;
                } else {
                    kind = SyntaxKind.EqualsEqualsToken;
                    position++;
                }
                break;
            case '!':
                position++;
                if (current() != '=') {
                    kind = SyntaxKind.BangToken;
                } else {
                    kind = SyntaxKind.BangEqualsToken;
                    position++;
                }
                break;
            case '<':
                position++;
                if (current() != '=') {
                    kind = SyntaxKind.LessToken;
                } else {
                    kind = SyntaxKind.LessOrEqualsToken;
                    position++;
                }
                break;
            case '>':
                position++;
                if (current() != '=') {
                    kind = SyntaxKind.GreaterToken;
                } else {
                    kind = SyntaxKind.GreaterOrEqualsToken;
                    position++;
                }
                break;
            case '"':
                readString();
                break;
            case '0': case '1': case '2': case '3': case '4':
            case '5': case '6': case '7': case '8': case '9':
                readNumber();
                break;
            case '_':
                readIdentifierOrKeyword();
                break;
            default:
                if (Character.isLetter(current())) {
                    readIdentifierOrKeyword();
                } else {
                    var span = new TextSpan(position, 1);
                    var location = new TextLocation(text, span);
                    diagnostics.reportBadCharacter(location, current());
                    position++;
                }
                break;
        }
    }

    private void readString() {
        // 跳过开头的引号
        position++;

        var sb = new StringBuilder();
        var done = false;

        while (!done) {
            switch (current()) {
                case '\0':
                case '\r':
                case '\n':
                    var span = new TextSpan(start, 1);
                    var location = new TextLocation(text, span);
                    diagnostics.reportUnterminatedString(location);
                    done = true;
                    break;
                case '"':
                    if (lookahead() == '"') {
                        sb.append(current());
                        position += 2;
                    } else {
                        position++;
                        done = true;
                    }
                    break;
                default:
                    sb.append(current());
                    position++;
                    break;
            }
        }

        kind = SyntaxKind.StringToken;
        value = sb.toString();
    }

    private void readNumber() {
        while (isDigit(current()))
            position++;

        var length = position - start;
        var tokenText = text.toString(start, length);
        var number = 0;
        try {
            number = Integer.parseInt(tokenText);
        } catch (NumberFormatException e) {
            var span = new TextSpan(start, length);
            var location = new TextLocation(text, span);
            diagnostics.reportInvalidNumber(location, tokenText, TypeSymbol.Int);
        }

        value = number;
        kind = SyntaxKind.NumberToken;
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private void readIdentifierOrKeyword() {
        while (Character.isLetterOrDigit(current()) || current() == '_')
            position++;

        var length = position - start;
        var tokenText = text.toString(start, length);
        kind = SyntaxFacts.getKeywordKind(tokenText);
    }
}
