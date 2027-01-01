package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

public final class DoWhileStatementSyntax extends StatementSyntax {
    private final SyntaxToken doKeyword;
    private final StatementSyntax body;
    private final SyntaxToken whileKeyword;
    private final ExpressionSyntax condition;

    public DoWhileStatementSyntax(SyntaxTree syntaxTree, SyntaxToken doKeyword, StatementSyntax body, SyntaxToken whileKeyword, ExpressionSyntax condition) {
        super(syntaxTree);
        this.doKeyword = doKeyword;
        this.body = body;
        this.whileKeyword = whileKeyword;
        this.condition = condition;
    }

    @Override
    public SyntaxKind kind() {
        return SyntaxKind.DoWhileStatement;
    }

    public SyntaxToken doKeyword() {
        return doKeyword;
    }

    public StatementSyntax body() {
        return body;
    }

    public SyntaxToken whileKeyword() {
        return whileKeyword;
    }

    public ExpressionSyntax condition() {
        return condition;
    }

    @Override
    public List<SyntaxNode> getChildren() {
        var children = new ArrayList<SyntaxNode>();
        children.add(doKeyword);
        children.add(body);
        children.add(whileKeyword);
        children.add(condition);
        return children;
    }
}
