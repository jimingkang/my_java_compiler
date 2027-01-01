package minsk.msc;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;

import minsk.codeanalysis.Compilation;
import minsk.codeanalysis.syntax.SyntaxTree;
import minsk.io.TextWriter;

/** 命令行编译器：把 .ms 源文件编译成可以运行的 jar。 */
public final class Program {
    private static final String USAGE = """
            usage: msc <source-paths> [-o <output.jar>]
              -o <path>    The output path of the jar to create
              -h, --help   Prints help""";

    private Program() {
    }

    public static void main(String[] args) throws IOException {
        System.exit(run(args));
    }

    public static int run(String[] args) throws IOException {
        Path outputPath = null;
        var sourcePaths = new ArrayList<Path>();

        for (var i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "-h", "--help" -> {
                    System.out.println(USAGE);
                    return 0;
                }
                case "-o" -> {
                    if (++i == args.length) {
                        System.err.println("error: -o needs a path");
                        return 1;
                    }
                    outputPath = Path.of(args[i]);
                }
                default -> {
                    if (args[i].startsWith("-")) {
                        System.err.println("error: unknown option '" + args[i] + "'");
                        return 1;
                    }
                    sourcePaths.add(Path.of(args[i]));
                }
            }
        }

        if (sourcePaths.isEmpty()) {
            System.err.println("error: need at least one source file");
            return 1;
        }

        if (outputPath == null) {
            var name = sourcePaths.get(0).getFileName().toString();
            var dot = name.lastIndexOf('.');
            outputPath = sourcePaths.get(0).resolveSibling((dot > 0 ? name.substring(0, dot) : name) + ".jar");
        }

        var syntaxTrees = new ArrayList<SyntaxTree>();
        var hasErrors = false;

        for (var path : sourcePaths) {
            if (!Files.isRegularFile(path)) {
                System.err.println("error: file '" + path + "' doesn't exist");
                hasErrors = true;
                continue;
            }
            syntaxTrees.add(SyntaxTree.load(path));
        }

        if (hasErrors)
            return 1;

        var compilation = Compilation.create(syntaxTrees.toArray(SyntaxTree[]::new));
        var diagnostics = compilation.emit(outputPath);

        if (!diagnostics.isEmpty())
            TextWriter.to(System.err).writeDiagnostics(diagnostics);
        return Compilation.hasErrors(diagnostics) ? 1 : 0;
    }
}
