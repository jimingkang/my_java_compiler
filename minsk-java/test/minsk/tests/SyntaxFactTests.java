package minsk.tests;

import static minsk.tests.Assert.assertEquals;
import static minsk.tests.Assert.assertSingle;

import minsk.codeanalysis.syntax.SyntaxFacts;
import minsk.codeanalysis.syntax.SyntaxKind;
import minsk.codeanalysis.syntax.SyntaxTree;

final class SyntaxFactTests {
    @Test
    void getTextRoundTrips() {
        for (var kind : SyntaxKind.values()) {
            var text = SyntaxFacts.getText(kind);
            if (text == null)
                continue;

            var token = assertSingle(SyntaxTree.parseTokens(text));
            assertEquals(kind, token.kind());
            assertEquals(text, token.text());
        }
    }
}
