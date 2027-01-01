package minsk.codeanalysis.symbols;

public final class ParameterSymbol extends LocalVariableSymbol {
    private final int ordinal;

    public ParameterSymbol(String name, TypeSymbol type, int ordinal) {
        super(name, true, type, null);
        this.ordinal = ordinal;
    }

    @Override
    public SymbolKind kind() {
        return SymbolKind.Parameter;
    }

    public int ordinal() {
        return ordinal;
    }
}
