package minsk.codeanalysis.symbols;

import java.util.List;

import minsk.codeanalysis.syntax.FunctionDeclarationSyntax;

public final class FunctionSymbol extends Symbol {
    private final FunctionDeclarationSyntax declaration;
    private final List<ParameterSymbol> parameters;
    private final TypeSymbol type;

    public FunctionSymbol(String name, List<ParameterSymbol> parameters, TypeSymbol type, FunctionDeclarationSyntax declaration) {
        super(name);
        this.parameters = parameters;
        this.type = type;
        this.declaration = declaration;
    }

    @Override
    public SymbolKind kind() {
        return SymbolKind.Function;
    }

    public FunctionDeclarationSyntax declaration() {
        return declaration;
    }

    public List<ParameterSymbol> parameters() {
        return parameters;
    }

    public TypeSymbol type() {
        return type;
    }
}
