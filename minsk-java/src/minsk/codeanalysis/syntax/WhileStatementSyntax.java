package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

public final class WhileStatementSyntax extends StatementSyntax {
    private final SyntaxToken whileKeyword;
    private final ExpressionSyntax condition;
    private final StatementSyntax body;

    public WhileStatementSyntax(SyntaxTree syntaxTree, SyntaxToken whileKeyword, ExpressionSyntax condition, StatementSyntax body) {
        super(syntaxTree);
        this.whileKeyword = whileKeyword;
        this.condition = condition;
        this.body = body;
    }

    @Override
    public SyntaxKind kind() {
        return SyntaxKind.WhileStatement;
    }

    public SyntaxToken whileKeyword() {
        return whileKeyword;
    }

    public ExpressionSyntax condition() {
        return condition;
    }

    public StatementSyntax body() {
        return body;
    }

    @Override
    public List<SyntaxNode> getChildren() {
        var children = new ArrayList<SyntaxNode>();
        children.add(whileKeyword);
        children.add(condition);
        children.add(body);
        return children;
    }
}
