package minsk.codeanalysis.symbols;

public final class TypeSymbol extends Symbol {
    public static final TypeSymbol Error = new TypeSymbol("?");
    public static final TypeSymbol Any = new TypeSymbol("any");
    public static final TypeSymbol Bool = new TypeSymbol("bool");
    public static final TypeSymbol Int = new TypeSymbol("int");
    public static final TypeSymbol String = new TypeSymbol("string");
    public static final TypeSymbol Void = new TypeSymbol("void");

    private TypeSymbol(String name) {
        super(name);
    }

    @Override
    public SymbolKind kind() {
        return SymbolKind.Type;
    }
}
