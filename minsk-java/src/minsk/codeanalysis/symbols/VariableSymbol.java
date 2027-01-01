package minsk.codeanalysis.symbols;

import minsk.codeanalysis.binding.BoundConstant;

public abstract class VariableSymbol extends Symbol {
    private final boolean isReadOnly;
    private final TypeSymbol type;
    private final BoundConstant constant;

    public VariableSymbol(String name, boolean isReadOnly, TypeSymbol type, BoundConstant constant) {
        super(name);
        this.isReadOnly = isReadOnly;
        this.type = type;
        this.constant = isReadOnly ? constant : null;
    }

    public boolean isReadOnly() {
        return isReadOnly;
    }

    public TypeSymbol type() {
        return type;
    }

    public BoundConstant constant() {
        return constant;
    }
}
