package minsk.codeanalysis.binding;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import minsk.codeanalysis.symbols.FunctionSymbol;
import minsk.codeanalysis.symbols.Symbol;
import minsk.codeanalysis.symbols.VariableSymbol;

/** 作用域：一张"名字 → 符号"的表，加一个指向外层作用域的指针。查找时从内往外一层层找。 */
public final class BoundScope {
    private final BoundScope parent;
    private final Map<String, Symbol> symbols = new LinkedHashMap<>();

    public BoundScope(BoundScope parent) {
        this.parent = parent;
    }

    public BoundScope parent() {
        return parent;
    }

    public boolean tryDeclareVariable(VariableSymbol variable) {
        return tryDeclareSymbol(variable);
    }

    public boolean tryDeclareFunction(FunctionSymbol function) {
        return tryDeclareSymbol(function);
    }

    /** 同一层里重名返回 false；和外层重名是允许的（遮蔽） */
    private boolean tryDeclareSymbol(Symbol symbol) {
        return symbols.putIfAbsent(symbol.name(), symbol) == null;
    }

    public Symbol tryLookupSymbol(String name) {
        var symbol = symbols.get(name);
        if (symbol != null)
            return symbol;

        return parent == null ? null : parent.tryLookupSymbol(name);
    }

    public List<VariableSymbol> getDeclaredVariables() {
        return getDeclaredSymbols(VariableSymbol.class);
    }

    public List<FunctionSymbol> getDeclaredFunctions() {
        return getDeclaredSymbols(FunctionSymbol.class);
    }

    private <T extends Symbol> List<T> getDeclaredSymbols(Class<T> type) {
        return symbols.values().stream().filter(type::isInstance).map(type::cast).toList();
    }
}
