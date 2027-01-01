package minsk.codeanalysis.symbols;

import minsk.codeanalysis.binding.BoundConstant;

public final class GlobalVariableSymbol extends VariableSymbol {
    public GlobalVariableSymbol(String name, boolean isReadOnly, TypeSymbol type, BoundConstant constant) {
        super(name, isReadOnly, type, constant);
    }

    @Override
    public SymbolKind kind() {
        return SymbolKind.GlobalVariable;
    }
}
