package minsk.codeanalysis.binding;

import java.util.List;

import minsk.codeanalysis.Diagnostic;
import minsk.codeanalysis.symbols.FunctionSymbol;
import minsk.codeanalysis.symbols.VariableSymbol;

public final class BoundGlobalScope {
    private final BoundGlobalScope previous;
    private final List<Diagnostic> diagnostics;
    private final FunctionSymbol mainFunction;
    private final FunctionSymbol scriptFunction;
    private final List<FunctionSymbol> functions;
    private final List<VariableSymbol> variables;
    private final List<BoundStatement> statements;

    public BoundGlobalScope(BoundGlobalScope previous,
                            List<Diagnostic> diagnostics,
                            FunctionSymbol mainFunction,
                            FunctionSymbol scriptFunction,
                            List<FunctionSymbol> functions,
                            List<VariableSymbol> variables,
                            List<BoundStatement> statements) {
        this.previous = previous;
        this.diagnostics = diagnostics;
        this.mainFunction = mainFunction;
        this.scriptFunction = scriptFunction;
        this.functions = functions;
        this.variables = variables;
        this.statements = statements;
    }

    public BoundGlobalScope previous() {
        return previous;
    }

    public List<Diagnostic> diagnostics() {
        return diagnostics;
    }

    public FunctionSymbol mainFunction() {
        return mainFunction;
    }

    public FunctionSymbol scriptFunction() {
        return scriptFunction;
    }

    public List<FunctionSymbol> functions() {
        return functions;
    }

    public List<VariableSymbol> variables() {
        return variables;
    }

    public List<BoundStatement> statements() {
        return statements;
    }
}
