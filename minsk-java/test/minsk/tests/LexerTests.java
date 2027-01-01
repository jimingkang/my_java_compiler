package minsk.tests;

import static minsk.tests.Assert.assertEquals;
import static minsk.tests.Assert.assertSingle;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import minsk.codeanalysis.Diagnostic;
import minsk.codeanalysis.syntax.SyntaxFacts;
import minsk.codeanalysis.syntax.SyntaxKind;
import minsk.codeanalysis.syntax.SyntaxTree;
import minsk.codeanalysis.text.TextSpan;

/** 不是挑几个例子测，而是枚举：每种 token 单独测一遍，再两两组合测一遍。新加的 token 会自动进入测试。 */
final class LexerTests {
    private record Sample(SyntaxKind kind, String text) {
    }

    private static final List<Sample> SEPARATORS = List.of(
            new Sample(SyntaxKind.WhitespaceTrivia, " "),
            new Sample(SyntaxKind.WhitespaceTrivia, "  "),
            new Sample(SyntaxKind.LineBreakTrivia, "\r"),
            new Sample(SyntaxKind.LineBreakTrivia, "\n"),
            new Sample(SyntaxKind.LineBreakTrivia, "\r\n"),
            new Sample(SyntaxKind.MultiLineCommentTrivia, "/**/"));

    private static final List<Sample> TOKENS = tokens();

    private static List<Sample> tokens() {
        var result = new ArrayList<Sample>();
        for (var kind : SyntaxKind.values()) {
            if (SyntaxFacts.getText(kind) != null)
                result.add(new Sample(kind, SyntaxFacts.getText(kind)));
        }
        result.add(new Sample(SyntaxKind.NumberToken, "1"));
        result.add(new Sample(SyntaxKind.NumberToken, "123"));
        result.add(new Sample(SyntaxKind.IdentifierToken, "a"));
        result.add(new Sample(SyntaxKind.IdentifierToken, "abc"));
        result.add(new Sample(SyntaxKind.StringToken, "\"Test\""));
        result.add(new Sample(SyntaxKind.StringToken, "\"Te\"\"st\""));
        return result;
    }

    @Test
    void lexesUnterminatedString() {
        var diagnostics = new ArrayList<Diagnostic>();
        var token = assertSingle(SyntaxTree.parseTokens("\"text", false, diagnostics));
        assertEquals(SyntaxKind.StringToken, token.kind());
        assertEquals("\"text", token.text());

        var diagnostic = assertSingle(diagnostics);
        assertEquals(new TextSpan(0, 1), diagnostic.location().span());
        assertEquals("Unterminated string literal.", diagnostic.message());
    }

    @Test
    void coversAllTokens() {
        var untested = EnumSet.noneOf(SyntaxKind.class);
        for (var kind : SyntaxKind.values()) {
            if (SyntaxFacts.isToken(kind))
                untested.add(kind);
        }
        untested.remove(SyntaxKind.BadToken);
        untested.remove(SyntaxKind.EndOfFileToken);
        for (var t : TOKENS)
            untested.remove(t.kind());

        assertEquals(Set.of(), untested);
    }

    @Test
    void lexesToken() {
        for (var t : TOKENS) {
            var token = assertSingle(SyntaxTree.parseTokens(t.text()));
            assertEquals(t.kind(), token.kind());
            assertEquals(t.text(), token.text());
        }
    }

    @Test
    void lexesSeparator() {
        for (var t : SEPARATORS) {
            var token = assertSingle(SyntaxTree.parseTokens(t.text(), true, new ArrayList<>()));
            var trivia = assertSingle(token.leadingTrivia());
            assertEquals(t.kind(), trivia.kind());
            assertEquals(t.text(), trivia.text());
        }
    }

    @Test
    void lexesTokenPairs() {
        for (var t1 : TOKENS) {
            for (var t2 : TOKENS) {
                if (requiresSeparator(t1.kind(), t2.kind())) {
                    for (var separator : SEPARATORS) {
                        // "/" 后面紧跟 "/**/" 会变成单行注释
                        if (t1.kind() == SyntaxKind.SlashToken && separator.kind() == SyntaxKind.MultiLineCommentTrivia)
                            continue;
                        assertPair(t1, separator, t2);
                    }
                } else {
                    assertPair(t1, null, t2);
                }
            }
        }
    }

    private static void assertPair(Sample t1, Sample separator, Sample t2) {
        var tokens = SyntaxTree.parseTokens(t1.text() + (separator == null ? "" : separator.text()) + t2.text());

        assertEquals(2, tokens.size());
        assertEquals(t1.kind(), tokens.get(0).kind());
        assertEquals(t1.text(), tokens.get(0).text());
        assertEquals(t2.kind(), tokens.get(1).kind());
        assertEquals(t2.text(), tokens.get(1).text());

        if (separator != null) {
            var trivia = assertSingle(tokens.get(0).trailingTrivia());
            assertEquals(separator.kind(), trivia.kind());
            assertEquals(separator.text(), trivia.text());
        }
    }

    @Test
    void lexesIdentifiers() {
        for (var name : List.of("foo", "foo42", "foo_42", "_foo")) {
            var token = assertSingle(SyntaxTree.parseTokens(name));
            assertEquals(SyntaxKind.IdentifierToken, token.kind());
            assertEquals(name, token.text());
        }
    }

    /** 两个 token 直接连着写，会不会被读成别的 token */
    private static boolean requiresSeparator(SyntaxKind t1, SyntaxKind t2) {
        var isWord1 = t1 == SyntaxKind.IdentifierToken || SyntaxFacts.isKeyword(t1);
        var isWord2 = t2 == SyntaxKind.IdentifierToken || SyntaxFacts.isKeyword(t2);
        var startsWithEquals = t2 == SyntaxKind.EqualsToken || t2 == SyntaxKind.EqualsEqualsToken;

        if (isWord1)
            return isWord2 || t2 == SyntaxKind.NumberToken;

        return switch (t1) {
            case NumberToken -> t2 == SyntaxKind.NumberToken;
            case StringToken -> t2 == SyntaxKind.StringToken;
            case BangToken, EqualsToken, PlusToken, MinusToken, StarToken, LessToken, GreaterToken, HatToken -> startsWithEquals;
            case SlashToken -> startsWithEquals ||
                               t2 == SyntaxKind.SlashToken || t2 == SyntaxKind.SlashEqualsToken ||
                               t2 == SyntaxKind.StarToken || t2 == SyntaxKind.StarEqualsToken;
            case AmpersandToken -> startsWithEquals ||
                                   t2 == SyntaxKind.AmpersandToken || t2 == SyntaxKind.AmpersandAmpersandToken ||
                                   t2 == SyntaxKind.AmpersandEqualsToken;
            case PipeToken -> startsWithEquals ||
                              t2 == SyntaxKind.PipeToken || t2 == SyntaxKind.PipePipeToken ||
                              t2 == SyntaxKind.PipeEqualsToken;
            default -> false;
        };
    }
}
