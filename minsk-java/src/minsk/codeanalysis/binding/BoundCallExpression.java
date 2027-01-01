package minsk.codeanalysis.binding;

import java.util.List;

import minsk.codeanalysis.symbols.FunctionSymbol;
import minsk.codeanalysis.symbols.TypeSymbol;
import minsk.codeanalysis.syntax.SyntaxNode;

public final class BoundCallExpression extends BoundExpression {
    private final FunctionSymbol function;
    private final List<BoundExpression> arguments;

    public BoundCallExpression(SyntaxNode syntax, FunctionSymbol function, List<BoundExpression> arguments) {
        super(syntax);
        this.function = function;
        this.arguments = arguments;
    }

    @Override
    public BoundNodeKind kind() {
        return BoundNodeKind.CallExpression;
    }

    @Override
    public TypeSymbol type() {
        return function().type();
    }

    public FunctionSymbol function() {
        return function;
    }

    public List<BoundExpression> arguments() {
        return arguments;
    }
}
