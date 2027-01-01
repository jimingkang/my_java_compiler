/** 把每个阶段的结果打印出来，方便观察。 */
final class Printer {
    private Printer() {
    }

    static void printTokens(String text) {
        var lexer = new Lexer(text);
        for (var token = lexer.nextToken(); token.kind() != SyntaxKind.EndOfFileToken; token = lexer.nextToken()) {
            if (token.kind() != SyntaxKind.WhitespaceToken)
                System.out.println("  " + token.kind() + " '" + token.text() + "'");
        }
    }

    static void printTree(SyntaxNode node) {
        printTree(node, "  ", true);
    }

    private static void printTree(SyntaxNode node, String indent, boolean isLast) {
        var text = node instanceof SyntaxToken t && t.text() != null ? " " + t.text() : "";
        System.out.println(indent + (isLast ? "└──" : "├──") + node.kind() + text);

        var children = node.children();
        for (var i = 0; i < children.size(); i++)
            printTree(children.get(i), indent + (isLast ? "   " : "│  "), i == children.size() - 1);
    }
}
