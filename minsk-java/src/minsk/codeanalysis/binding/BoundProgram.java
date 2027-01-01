package minsk.codeanalysis.binding;

import java.util.List;
import java.util.Map;

import minsk.codeanalysis.Diagnostic;
import minsk.codeanalysis.symbols.FunctionSymbol;

public final class BoundProgram {
    private final BoundProgram previous;
    private final List<Diagnostic> diagnostics;
    private final FunctionSymbol mainFunction;
    private final FunctionSymbol scriptFunction;
    private final Map<FunctionSymbol, BoundBlockStatement> functions;

    public BoundProgram(BoundProgram previous,
                        List<Diagnostic> diagnostics,
                        FunctionSymbol mainFunction,
                        FunctionSymbol scriptFunction,
                        Map<FunctionSymbol, BoundBlockStatement> functions) {
        this.previous = previous;
        this.diagnostics = diagnostics;
        this.mainFunction = mainFunction;
        this.scriptFunction = scriptFunction;
        this.functions = functions;
    }

    public BoundProgram previous() {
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

    /** 每个函数降级之后的函数体 */
    public Map<FunctionSymbol, BoundBlockStatement> functions() {
        return functions;
    }
}
