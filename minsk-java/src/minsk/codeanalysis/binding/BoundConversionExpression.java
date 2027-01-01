package minsk.codeanalysis.binding;

import minsk.codeanalysis.symbols.TypeSymbol;
import minsk.codeanalysis.syntax.SyntaxNode;

public final class BoundConversionExpression extends BoundExpression {
    private final TypeSymbol type;
    private final BoundExpression expression;

    public BoundConversionExpression(SyntaxNode syntax, TypeSymbol type, BoundExpression expression) {
        super(syntax);
        this.type = type;
        this.expression = expression;
    }

    @Override
    public BoundNodeKind kind() {
        return BoundNodeKind.ConversionExpression;
    }

    @Override
    public TypeSymbol type() {
        return type;
    }

    public BoundExpression expression() {
        return expression;
    }
}
