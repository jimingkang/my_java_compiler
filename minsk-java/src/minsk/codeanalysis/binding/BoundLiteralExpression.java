package minsk.codeanalysis.binding;

import minsk.codeanalysis.symbols.TypeSymbol;
import minsk.codeanalysis.syntax.SyntaxNode;

public final class BoundLiteralExpression extends BoundExpression {
    private final TypeSymbol type;
    private final BoundConstant constantValue;

    public BoundLiteralExpression(SyntaxNode syntax, Object value) {
        super(syntax);
        if (value instanceof Boolean)
            this.type = TypeSymbol.Bool;
        else if (value instanceof Integer)
            this.type = TypeSymbol.Int;
        else if (value instanceof String)
            this.type = TypeSymbol.String;
        else
            throw new IllegalStateException("Unexpected literal '" + value + "' of type " + value.getClass());

        this.constantValue = new BoundConstant(value);
    }

    @Override
    public BoundNodeKind kind() {
        return BoundNodeKind.LiteralExpression;
    }

    @Override
    public TypeSymbol type() {
        return type;
    }

    public Object value() {
        return constantValue().value();
    }

    @Override
    public BoundConstant constantValue() {
        return constantValue;
    }
}
