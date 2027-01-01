package minsk.codeanalysis.symbols;

import java.util.List;

/** 内置函数。它们和用户函数一样是 FunctionSymbol，只是没有函数体，求值器和代码生成器会特殊处理。 */
public final class BuiltinFunctions {
    public static final FunctionSymbol Print = new FunctionSymbol("print", List.of(new ParameterSymbol("text", TypeSymbol.Any, 0)), TypeSymbol.Void, null);
    public static final FunctionSymbol Input = new FunctionSymbol("input", List.of(), TypeSymbol.String, null);
    public static final FunctionSymbol Rnd = new FunctionSymbol("rnd", List.of(new ParameterSymbol("max", TypeSymbol.Int, 0)), TypeSymbol.Int, null);

    private BuiltinFunctions() {
    }

    public static List<FunctionSymbol> getAll() {
        return List.of(Print, Input, Rnd);
    }
}
