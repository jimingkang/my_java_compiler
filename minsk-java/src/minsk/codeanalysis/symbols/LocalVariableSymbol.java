package minsk.codeanalysis.symbols;

import minsk.codeanalysis.binding.BoundConstant;

public class LocalVariableSymbol extends VariableSymbol {
    public LocalVariableSymbol(String name, boolean isReadOnly, TypeSymbol type, BoundConstant constant) {
        super(name, isReadOnly, type, constant);
    }

    @Override
    public SymbolKind kind() {
        return SymbolKind.LocalVariable;
    }
}
