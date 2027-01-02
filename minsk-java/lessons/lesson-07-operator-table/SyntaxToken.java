import java.util.List;

/** 词法分析的产物：种类、在源码里的位置、原文，以及（数字的）值。 */
record SyntaxToken(SyntaxKind kind, int position, String text, Object value) implements SyntaxNode {
    @Override
    public List<SyntaxNode> children() {
        return List.of();
    }
}
