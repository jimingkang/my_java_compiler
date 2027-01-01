package minsk.codeanalysis.binding;

import minsk.codeanalysis.symbols.VariableSymbol;
import minsk.codeanalysis.syntax.SyntaxNode;

public final class BoundVariableDeclaration extends BoundStatement {
    private final VariableSymbol variable;
    private final BoundExpression initializer;

    public BoundVariableDeclaration(SyntaxNode syntax, VariableSymbol variable, BoundExpression initializer) {
        super(syntax);
        this.variable = variable;
        this.initializer = initializer;
    }

    @Override
    public BoundNodeKind kind() {
        return BoundNodeKind.VariableDeclaration;
    }

    public VariableSymbol variable() {
        return variable;
    }

    public BoundExpression initializer() {
        return initializer;
    }
}
