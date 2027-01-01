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

    /** 绑定树：每个节点后面带上类型 */
    static void printBound(BoundExpression node) {
        printBound(node, "  ", true);
    }

    private static void printBound(BoundExpression node, String indent, boolean isLast) {
        var childIndent = indent + (isLast ? "   " : "│  ");
        System.out.print(indent + (isLast ? "└──" : "├──"));

        if (node instanceof BoundLiteralExpression n) {
            System.out.println(n.value() + " : " + n.type().getSimpleName());
        } else if (node instanceof BoundUnaryExpression u) {
            System.out.println(u.operatorKind() + " : " + u.type().getSimpleName());
            printBound(u.operand(), childIndent, true);
        } else if (node instanceof BoundBinaryExpression b) {
            System.out.println(b.operatorKind() + " : " + b.type().getSimpleName());
            printBound(b.left(), childIndent, false);
            printBound(b.right(), childIndent, true);
        }
    }
}
