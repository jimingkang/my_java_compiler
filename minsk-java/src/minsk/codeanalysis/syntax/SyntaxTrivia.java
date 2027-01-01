package minsk.codeanalysis.syntax;

import minsk.codeanalysis.text.TextSpan;

public final class SyntaxTrivia {
    private final SyntaxTree syntaxTree;
    private final SyntaxKind kind;
    private final int position;
    private final String text;

    public SyntaxTrivia(SyntaxTree syntaxTree, SyntaxKind kind, int position, String text) {
        this.syntaxTree = syntaxTree;
        this.kind = kind;
        this.position = position;
        this.text = text;
    }

    public SyntaxTree syntaxTree() {
        return syntaxTree;
    }

    public SyntaxKind kind() {
        return kind;
    }

    public int position() {
        return position;
    }

    public TextSpan span() {
        return new TextSpan(position(), text.length());
    }

    public String text() {
        return text;
    }
}
