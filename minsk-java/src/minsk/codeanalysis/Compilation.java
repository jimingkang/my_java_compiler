package minsk.codeanalysis;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import minsk.codeanalysis.binding.Binder;
import minsk.codeanalysis.binding.BoundGlobalScope;
import minsk.codeanalysis.binding.BoundNodePrinter;
import minsk.codeanalysis.binding.BoundProgram;
import minsk.codeanalysis.emit.Emitter;
import minsk.codeanalysis.symbols.BuiltinFunctions;
import minsk.codeanalysis.symbols.FunctionSymbol;
import minsk.codeanalysis.symbols.Symbol;
import minsk.codeanalysis.symbols.VariableSymbol;
import minsk.codeanalysis.syntax.SyntaxTree;
import minsk.io.TextWriter;

/**
 * 一次编译，是整个编译器对外的入口：给它语法树，可以求值（evaluate）、打印（emitTree）或生成字节码（emit）。
 *
 * previous 把多次编译串成链：REPL 里每输入一段就是一次新的编译，它能看到前面定义的变量和函数。
 */
public final class Compilation {
    private final boolean isScript;
    private final Compilation previous;
    private final List<SyntaxTree> syntaxTrees;
    private BoundGlobalScope globalScope;

    private Compilation(boolean isScript, Compilation previous, SyntaxTree... syntaxTrees) {
        this.isScript = isScript;
        this.previous = previous;
        this.syntaxTrees = List.of(syntaxTrees);
    }

    /** 普通程序：从 main 开始执行 */
    public static Compilation create(SyntaxTree... syntaxTrees) {
        return new Compilation(false, null, syntaxTrees);
    }

    /** 脚本（REPL）：允许单独写一个表达式，并返回它的值 */
    public static Compilation createScript(Compilation previous, SyntaxTree... syntaxTrees) {
        return new Compilation(true, previous, syntaxTrees);
    }

    public boolean isScript() {
        return isScript;
    }

    public Compilation previous() {
        return previous;
    }

    public List<SyntaxTree> syntaxTrees() {
        return syntaxTrees;
    }

    public FunctionSymbol mainFunction() {
        return globalScope().mainFunction();
    }

    public List<FunctionSymbol> functions() {
        return globalScope().functions();
    }

    public List<VariableSymbol> variables() {
        return globalScope().variables();
    }

    /** 第一次用到时才绑定，结果缓存起来 */
    synchronized BoundGlobalScope globalScope() {
        if (globalScope == null)
            globalScope = Binder.bindGlobalScope(isScript, previous == null ? null : previous.globalScope(), syntaxTrees);

        return globalScope;
    }

    /** 当前可见的所有符号。同名的只取最近定义的那个。 */
    public List<Symbol> getSymbols() {
        var result = new ArrayList<Symbol>();
        var seenSymbolNames = new HashSet<String>();

        for (var submission = this; submission != null; submission = submission.previous) {
            var candidates = new ArrayList<Symbol>();
            candidates.addAll(submission.functions());
            candidates.addAll(submission.variables());
            candidates.addAll(BuiltinFunctions.getAll());

            for (var symbol : candidates) {
                if (seenSymbolNames.add(symbol.name()))
                    result.add(symbol);
            }
        }

        return result;
    }

    private BoundProgram getProgram() {
        var previousProgram = previous == null ? null : previous.getProgram();
        return Binder.bindProgram(isScript, previousProgram, globalScope());
    }

    public EvaluationResult evaluate(Map<VariableSymbol, Object> variables) {
        if (hasErrors(globalScope().diagnostics()))
            return new EvaluationResult(globalScope().diagnostics(), null);

        var program = getProgram();
        if (hasErrors(program.diagnostics()))
            return new EvaluationResult(program.diagnostics(), null);

        var value = new Evaluator(program, variables).evaluate();
        return new EvaluationResult(program.diagnostics(), value);
    }

    public static boolean hasErrors(List<Diagnostic> diagnostics) {
        return diagnostics.stream().anyMatch(Diagnostic::isError);
    }

    /** 打印入口函数降级之后的绑定树 */
    public void emitTree(TextWriter writer) {
        if (globalScope().mainFunction() != null)
            emitTree(globalScope().mainFunction(), writer);
        else if (globalScope().scriptFunction() != null)
            emitTree(globalScope().scriptFunction(), writer);
    }

    /** 打印某个函数降级之后的绑定树 */
    public void emitTree(FunctionSymbol symbol, TextWriter writer) {
        symbol.writeTo(writer);
        writer.writeLine();

        // 函数可能是在之前的某次编译里定义的
        for (var program = getProgram(); program != null; program = program.previous()) {
            var body = program.functions().get(symbol);
            if (body != null) {
                BoundNodePrinter.writeTo(body, writer);
                return;
            }
        }
    }

    /** 生成可以直接运行的 jar：java -jar outputPath */
    public List<Diagnostic> emit(Path outputPath) throws IOException {
        var diagnostics = new ArrayList<Diagnostic>();
        for (var syntaxTree : syntaxTrees)
            diagnostics.addAll(syntaxTree.diagnostics());
        // 绑定器已经把语法错误带过来了，这里只补上语义错误，避免同一条错误报两遍
        for (var diagnostic : globalScope().diagnostics()) {
            if (!diagnostics.contains(diagnostic))
                diagnostics.add(diagnostic);
        }
        if (hasErrors(diagnostics))
            return diagnostics;

        var program = getProgram();
        if (hasErrors(program.diagnostics()))
            return program.diagnostics();

        Emitter.emit(program, outputPath);
        return program.diagnostics();    // 这里只可能剩下警告
    }
}
