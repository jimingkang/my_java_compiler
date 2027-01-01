package minsk.codeanalysis.binding;

import minsk.codeanalysis.symbols.TypeSymbol;
import minsk.codeanalysis.syntax.SyntaxKind;

public final class BoundUnaryOperator {
    private final SyntaxKind syntaxKind;
    private final BoundUnaryOperatorKind kind;
    private final TypeSymbol operandType;
    private final TypeSymbol type;

    private BoundUnaryOperator(SyntaxKind syntaxKind, BoundUnaryOperatorKind kind, TypeSymbol operandType) {
        this(syntaxKind, kind, operandType, operandType);
    }

    private BoundUnaryOperator(SyntaxKind syntaxKind, BoundUnaryOperatorKind kind, TypeSymbol operandType, TypeSymbol resultType) {
        this.syntaxKind = syntaxKind;
        this.kind = kind;
        this.operandType = operandType;
        this.type = resultType;
    }

    public SyntaxKind syntaxKind() {
        return syntaxKind;
    }

    public BoundUnaryOperatorKind kind() {
        return kind;
    }

    public TypeSymbol operandType() {
        return operandType;
    }

    public TypeSymbol type() {
        return type;
    }

    private static BoundUnaryOperator[] operators = {
        new BoundUnaryOperator(SyntaxKind.BangToken, BoundUnaryOperatorKind.LogicalNegation, TypeSymbol.Bool),

        new BoundUnaryOperator(SyntaxKind.PlusToken, BoundUnaryOperatorKind.Identity, TypeSymbol.Int),
        new BoundUnaryOperator(SyntaxKind.MinusToken, BoundUnaryOperatorKind.Negation, TypeSymbol.Int),
        new BoundUnaryOperator(SyntaxKind.TildeToken, BoundUnaryOperatorKind.OnesComplement, TypeSymbol.Int),
    };

    public static BoundUnaryOperator bind(SyntaxKind syntaxKind, TypeSymbol operandType) {
        for (var op : operators) {
            if (op.syntaxKind() == syntaxKind && op.operandType() == operandType)
                return op;
        }

        return null;
    }
}
