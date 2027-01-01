package minsk.codeanalysis.binding;

import minsk.codeanalysis.symbols.VariableSymbol;
import minsk.codeanalysis.syntax.SyntaxNode;

public final class BoundForStatement extends BoundLoopStatement {
    private final VariableSymbol variable;
    private final BoundExpression lowerBound;
    private final BoundExpression upperBound;
    private final BoundStatement body;

    public BoundForStatement(SyntaxNode syntax, VariableSymbol variable, BoundExpression lowerBound, BoundExpression upperBound, BoundStatement body, BoundLabel breakLabel, BoundLabel continueLabel) {
        super(syntax, breakLabel, continueLabel);
        this.variable = variable;
        this.lowerBound = lowerBound;
        this.upperBound = upperBound;
        this.body = body;
    }

    @Override
    public BoundNodeKind kind() {
        return BoundNodeKind.ForStatement;
    }

    public VariableSymbol variable() {
        return variable;
    }

    public BoundExpression lowerBound() {
        return lowerBound;
    }

    public BoundExpression upperBound() {
        return upperBound;
    }

    public BoundStatement body() {
        return body;
    }
}
