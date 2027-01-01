package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

public final class ForStatementSyntax extends StatementSyntax {
    private final SyntaxToken keyword;
    private final SyntaxToken identifier;
    private final SyntaxToken equalsToken;
    private final ExpressionSyntax lowerBound;
    private final SyntaxToken toKeyword;
    private final ExpressionSyntax upperBound;
    private final StatementSyntax body;

    public ForStatementSyntax(SyntaxTree syntaxTree, SyntaxToken keyword, SyntaxToken identifier, SyntaxToken equalsToken, ExpressionSyntax lowerBound, SyntaxToken toKeyword, ExpressionSyntax upperBound, StatementSyntax body) {
        super(syntaxTree);
        this.keyword = keyword;
        this.identifier = identifier;
        this.equalsToken = equalsToken;
        this.lowerBound = lowerBound;
        this.toKeyword = toKeyword;
        this.upperBound = upperBound;
        this.body = body;
    }

    @Override
    public SyntaxKind kind() {
        return SyntaxKind.ForStatement;
    }

    public SyntaxToken keyword() {
        return keyword;
    }

    public SyntaxToken identifier() {
        return identifier;
    }

    public SyntaxToken equalsToken() {
        return equalsToken;
    }

    public ExpressionSyntax lowerBound() {
        return lowerBound;
    }

    public SyntaxToken toKeyword() {
        return toKeyword;
    }

    public ExpressionSyntax upperBound() {
        return upperBound;
    }

    public StatementSyntax body() {
        return body;
    }

    @Override
    public List<SyntaxNode> getChildren() {
        var children = new ArrayList<SyntaxNode>();
        children.add(keyword);
        children.add(identifier);
        children.add(equalsToken);
        children.add(lowerBound);
        children.add(toKeyword);
        children.add(upperBound);
        children.add(body);
        return children;
    }
}
