package minsk.codeanalysis.symbols;

import minsk.codeanalysis.syntax.SyntaxKind;
import minsk.io.TextWriter;

public final class SymbolPrinter {
    private SymbolPrinter() {
    }

    public static void writeTo(Symbol symbol, TextWriter writer) {
        switch (symbol.kind()) {
            case Function:
                writeFunctionTo((FunctionSymbol) symbol, writer);
                break;
            case GlobalVariable:
                writeGlobalVariableTo((GlobalVariableSymbol) symbol, writer);
                break;
            case LocalVariable:
                writeLocalVariableTo((LocalVariableSymbol) symbol, writer);
                break;
            case Parameter:
                writeParameterTo((ParameterSymbol) symbol, writer);
                break;
            case Type:
                writeTypeTo((TypeSymbol) symbol, writer);
                break;
            default:
                throw new IllegalStateException("Unexpected symbol: " + symbol.kind());
        }
    }

    private static void writeFunctionTo(FunctionSymbol symbol, TextWriter writer) {
        writer.writeKeyword(SyntaxKind.FunctionKeyword);
        writer.writeSpace();
        writer.writeIdentifier(symbol.name());
        writer.writePunctuation(SyntaxKind.OpenParenthesisToken);

        for (int i = 0; i < symbol.parameters().size(); i++) {
            if (i > 0) {
                writer.writePunctuation(SyntaxKind.CommaToken);
                writer.writeSpace();
            }

            symbol.parameters().get(i).writeTo(writer);
        }

        writer.writePunctuation(SyntaxKind.CloseParenthesisToken);

        if (symbol.type() != TypeSymbol.Void) {
            writer.writePunctuation(SyntaxKind.ColonToken);
            writer.writeSpace();
            symbol.type().writeTo(writer);
        }
    }

    private static void writeGlobalVariableTo(GlobalVariableSymbol symbol, TextWriter writer) {
        writer.writeKeyword(symbol.isReadOnly() ? SyntaxKind.LetKeyword : SyntaxKind.VarKeyword);
        writer.writeSpace();
        writer.writeIdentifier(symbol.name());
        writer.writePunctuation(SyntaxKind.ColonToken);
        writer.writeSpace();
        symbol.type().writeTo(writer);
    }

    private static void writeLocalVariableTo(LocalVariableSymbol symbol, TextWriter writer) {
        writer.writeKeyword(symbol.isReadOnly() ? SyntaxKind.LetKeyword : SyntaxKind.VarKeyword);
        writer.writeSpace();
        writer.writeIdentifier(symbol.name());
        writer.writePunctuation(SyntaxKind.ColonToken);
        writer.writeSpace();
        symbol.type().writeTo(writer);
    }

    private static void writeParameterTo(ParameterSymbol symbol, TextWriter writer) {
        writer.writeIdentifier(symbol.name());
        writer.writePunctuation(SyntaxKind.ColonToken);
        writer.writeSpace();
        symbol.type().writeTo(writer);
    }

    private static void writeTypeTo(TypeSymbol symbol, TextWriter writer) {
        writer.writeIdentifier(symbol.name());
    }
}
