package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

import minsk.codeanalysis.text.TextLocation;
import minsk.codeanalysis.text.TextSpan;
import minsk.io.ConsoleColor;
import minsk.io.TextWriter;

public abstract class SyntaxNode {
    private final SyntaxTree syntaxTree;

    protected SyntaxNode(SyntaxTree syntaxTree) {
        this.syntaxTree = syntaxTree;
    }

    public SyntaxTree syntaxTree() {
        return syntaxTree;
    }

    public SyntaxNode parent() {
        return syntaxTree.getParent(this);
    }

    public abstract SyntaxKind kind();

    /** 子节点，按源码顺序。原版用 Roslyn 的 Source Generator 自动生成，Java 版在每个子类里直接写出来。 */
    public abstract List<SyntaxNode> getChildren();

    public TextSpan span() {
        var children = getChildren();
        var first = children.get(0).span();
        var last = children.get(children.size() - 1).span();
        return TextSpan.fromBounds(first.start(), last.end());
    }

    public TextSpan fullSpan() {
        var children = getChildren();
        var first = children.get(0).fullSpan();
        var last = children.get(children.size() - 1).fullSpan();
        return TextSpan.fromBounds(first.start(), last.end());
    }

    public TextLocation location() {
        return new TextLocation(syntaxTree.text(), span());
    }

    public List<SyntaxNode> ancestorsAndSelf() {
        var result = new ArrayList<SyntaxNode>();
        for (var node = this; node != null; node = node.parent())
            result.add(node);
        return result;
    }

    public List<SyntaxNode> ancestors() {
        var result = ancestorsAndSelf();
        return result.subList(1, result.size());
    }

    public SyntaxToken getLastToken() {
        if (this instanceof SyntaxToken token)
            return token;

        // 一个语法节点至少包含一个 token
        var children = getChildren();
        return children.get(children.size() - 1).getLastToken();
    }

    public void writeTo(TextWriter writer) {
        prettyPrint(writer, this, "", true);
    }

    private static void prettyPrint(TextWriter writer, SyntaxNode node, String indent, boolean isLast) {
        var token = node instanceof SyntaxToken t ? t : null;

        if (token != null) {
            for (var trivia : token.leadingTrivia()) {
                writer.write(ConsoleColor.DarkGray, indent + "├──");
                writer.write(ConsoleColor.DarkGreen, "L: " + trivia.kind());
                writer.writeLine();
            }
        }

        var hasTrailingTrivia = token != null && !token.trailingTrivia().isEmpty();
        var tokenMarker = !hasTrailingTrivia && isLast ? "└──" : "├──";

        writer.write(ConsoleColor.DarkGray, indent + tokenMarker);

        var text = node.kind().toString();
        if (token != null && token.value() != null)
            text += " " + token.value();
        writer.write(token != null ? ConsoleColor.Blue : ConsoleColor.Cyan, text);
        writer.writeLine();

        if (token != null) {
            var trailingTrivia = token.trailingTrivia();
            for (var i = 0; i < trailingTrivia.size(); i++) {
                var isLastTrailingTrivia = i == trailingTrivia.size() - 1;
                var triviaMarker = isLast && isLastTrailingTrivia ? "└──" : "├──";

                writer.write(ConsoleColor.DarkGray, indent + triviaMarker);
                writer.write(ConsoleColor.DarkGreen, "T: " + trailingTrivia.get(i).kind());
                writer.writeLine();
            }
        }

        indent += isLast ? "   " : "│  ";

        var children = node.getChildren();
        for (var i = 0; i < children.size(); i++)
            prettyPrint(writer, children.get(i), indent, i == children.size() - 1);
    }

    @Override
    public String toString() {
        var writer = TextWriter.toStringWriter();
        writeTo(writer);
        return writer.toString();
    }
}
