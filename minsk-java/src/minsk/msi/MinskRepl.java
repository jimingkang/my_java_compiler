package minsk.msi;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import minsk.codeanalysis.Compilation;
import minsk.codeanalysis.authoring.Classifier;
import minsk.codeanalysis.symbols.FunctionSymbol;
import minsk.codeanalysis.symbols.Symbol;
import minsk.codeanalysis.symbols.VariableSymbol;
import minsk.codeanalysis.syntax.SyntaxTree;
import minsk.io.ConsoleColor;
import minsk.runtime.MinskRuntime;

/** Minsk 语言的 REPL：判断输入是否完整、着色、求值、保存历史输入。 */
final class MinskRepl extends Repl {
    private static final Compilation EMPTY_COMPILATION = Compilation.createScript(null);

    private final Map<VariableSymbol, Object> variables = new HashMap<>();
    private Compilation previous;
    private boolean loadingSubmission;
    private boolean showTree;
    private boolean showProgram;

    MinskRepl() {
        loadSubmissions();
    }

    @Override
    protected void renderLine(List<String> lines, int lineIndex) {
        var syntaxTree = SyntaxTree.parse(String.join("\n", lines));
        var lineSpan = syntaxTree.text().lines().get(lineIndex).span();

        for (var classifiedSpan : Classifier.classify(syntaxTree, lineSpan)) {
            var color = switch (classifiedSpan.classification()) {
                case Keyword -> ConsoleColor.Blue;
                case Identifier -> ConsoleColor.DarkYellow;
                case Number -> ConsoleColor.Cyan;
                case String -> ConsoleColor.Magenta;
                case Comment -> ConsoleColor.Green;
                case Text -> ConsoleColor.DarkGray;
            };
            out.write(color, syntaxTree.text().toString(classifiedSpan.span()));
        }
    }

    @MetaCommand(name = "exit", description = "Exits the REPL")
    private void evaluateExit() {
        System.exit(0);
    }

    @MetaCommand(name = "cls", description = "Clears the screen")
    private void evaluateCls() {
        System.out.print("\u001B[H\u001B[2J");
    }

    @MetaCommand(name = "reset", description = "Clears all previous submissions")
    private void evaluateReset() {
        previous = null;
        variables.clear();
        clearSubmissions();
    }

    @MetaCommand(name = "showTree", description = "Shows the parse tree")
    private void evaluateShowTree() {
        showTree = !showTree;
        out.writeLine(showTree ? "Showing parse trees." : "Not showing parse trees.");
    }

    @MetaCommand(name = "showProgram", description = "Shows the bound tree")
    private void evaluateShowProgram() {
        showProgram = !showProgram;
        out.writeLine(showProgram ? "Showing bound tree." : "Not showing bound tree.");
    }

    @MetaCommand(name = "load", description = "Loads a script file")
    private void evaluateLoad(String path) throws IOException {
        var file = Path.of(path).toAbsolutePath();
        if (!Files.isRegularFile(file)) {
            out.writeLine(ConsoleColor.Red, "error: file does not exist '" + file + "'");
            return;
        }

        evaluateSubmission(Files.readString(file));
    }

    @MetaCommand(name = "ls", description = "Lists all symbols")
    private void evaluateLs() {
        var compilation = previous != null ? previous : EMPTY_COMPILATION;
        compilation.getSymbols().stream()
                .sorted(Comparator.comparing(Symbol::kind).thenComparing(Symbol::name))
                .forEach(symbol -> {
                    symbol.writeTo(out);
                    out.writeLine();
                });
    }

    @MetaCommand(name = "dump", description = "Shows bound tree of a given function")
    private void evaluateDump(String functionName) {
        var compilation = previous != null ? previous : EMPTY_COMPILATION;
        for (var symbol : compilation.getSymbols()) {
            if (symbol instanceof FunctionSymbol function && function.name().equals(functionName)) {
                compilation.emitTree(function, out);
                return;
            }
        }

        out.writeLine(ConsoleColor.Red, "error: function '" + functionName + "' does not exist");
    }

    /** 最后一个语法节点的最后一个 token 是补出来的，说明还没写完，继续读下一行。连续两个空行强制结束。 */
    @Override
    protected boolean isCompleteSubmission(String text) {
        if (text.isEmpty() || text.endsWith("\n\n"))
            return true;

        var members = SyntaxTree.parse(text).root().members();
        return !members.isEmpty() && !members.get(members.size() - 1).getLastToken().isMissing();
    }

    @Override
    protected void evaluateSubmission(String text) {
        var syntaxTree = SyntaxTree.parse(text);
        var compilation = Compilation.createScript(previous, syntaxTree);

        if (showTree)
            syntaxTree.root().writeTo(out);

        if (showProgram)
            compilation.emitTree(out);

        try {
            var result = compilation.evaluate(variables);

            if (!result.diagnostics().isEmpty())
                out.writeDiagnostics(result.diagnostics());

            if (Compilation.hasErrors(result.diagnostics()))
                return;

            if (result.value() != null)
                out.writeLine(ConsoleColor.White, MinskRuntime.toString(result.value()));
        } catch (ArithmeticException | IllegalArgumentException | StackOverflowError e) {
            // 与原版不同：除以零、int("abc") 这类运行时错误只报出来，不让整个 REPL 退出
            out.writeLine(ConsoleColor.Red, "runtime error: " + (e.getMessage() != null ? e.getMessage() : "stack overflow"));
            return;
        }

        previous = compilation;
        saveSubmission(text);
    }

    // ---------------- 保存输入，下次启动时重新执行一遍 ----------------

    private static Path getSubmissionsDirectory() {
        var home = System.getProperty("minsk.home", System.getProperty("user.home") + "/.minsk-java");
        return Path.of(home, "submissions");
    }

    private static List<Path> listSubmissions() {
        var directory = getSubmissionsDirectory();
        if (!Files.isDirectory(directory))
            return List.of();

        try (var files = Files.list(directory)) {
            return files.filter(f -> f.getFileName().toString().matches("submission\\d+")).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void loadSubmissions() {
        var files = listSubmissions();
        if (files.isEmpty())
            return;

        out.writeLine(ConsoleColor.DarkGray, "Loaded " + files.size() + " submission(s)");

        loadingSubmission = true;
        try {
            for (var file : files)
                evaluateSubmission(Files.readString(file));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            loadingSubmission = false;
        }
    }

    private static void clearSubmissions() {
        try {
            for (var file : listSubmissions())
                Files.delete(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private void saveSubmission(String text) {
        if (loadingSubmission)
            return;

        try {
            var directory = getSubmissionsDirectory();
            Files.createDirectories(directory);
            var name = String.format("submission%04d", listSubmissions().size());
            Files.writeString(directory.resolve(name), text);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
