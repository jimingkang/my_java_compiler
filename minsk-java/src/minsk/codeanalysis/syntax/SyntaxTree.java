package minsk.codeanalysis.syntax;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import minsk.codeanalysis.Diagnostic;
import minsk.codeanalysis.text.SourceText;

/** 一个源文件对应一棵语法树：文本 + 根节点 + 词法和语法错误。 */
public final class SyntaxTree {
    /** 分析的结果（原版用两个 out 参数返回） */
    private record ParseResult(CompilationUnitSyntax root, List<Diagnostic> diagnostics) {
    }

    private interface ParseHandler {
        ParseResult parse(SyntaxTree syntaxTree);
    }

    private final SourceText text;
    private final List<Diagnostic> diagnostics;
    private final CompilationUnitSyntax root;
    private Map<SyntaxNode, SyntaxNode> parents;

    private SyntaxTree(SourceText text, ParseHandler handler) {
        this.text = text;

        var result = handler.parse(this);
        this.diagnostics = List.copyOf(result.diagnostics());
        this.root = result.root();
    }

    public SourceText text() {
        return text;
    }

    public List<Diagnostic> diagnostics() {
        return diagnostics;
    }

    public CompilationUnitSyntax root() {
        return root;
    }

    public static SyntaxTree load(Path path) throws IOException {
        var text = Files.readString(path);
        // 去掉 UTF-8 BOM
        if (text.startsWith("\uFEFF"))
            text = text.substring(1);
        return parse(SourceText.from(text, path.toString()));
    }

    public static SyntaxTree parse(String text) {
        return parse(SourceText.from(text));
    }

    public static SyntaxTree parse(SourceText text) {
        return new SyntaxTree(text, syntaxTree -> {
            var parser = new Parser(syntaxTree);
            var root = parser.parseCompilationUnit();
            return new ParseResult(root, parser.diagnostics().toList());
        });
    }

    public static List<SyntaxToken> parseTokens(String text) {
        return parseTokens(text, false, new ArrayList<>());
    }

    /** 只做词法分析。diagnostics 是输出参数，词法错误会加到里面。 */
    public static List<SyntaxToken> parseTokens(String text, boolean includeEndOfFile, List<Diagnostic> diagnostics) {
        var tokens = new ArrayList<SyntaxToken>();

        var syntaxTree = new SyntaxTree(SourceText.from(text), st -> {
            var lexer = new Lexer(st);
            while (true) {
                var token = lexer.lex();
                var isEndOfFile = token.kind() == SyntaxKind.EndOfFileToken;

                if (!isEndOfFile || includeEndOfFile)
                    tokens.add(token);

                if (isEndOfFile)
                    return new ParseResult(new CompilationUnitSyntax(st, List.of(), token), lexer.diagnostics().toList());
            }
        });

        diagnostics.addAll(syntaxTree.diagnostics());
        return List.copyOf(tokens);
    }

    /** 节点自己不存父节点（树是自底向上建的，建子节点时父节点还不存在），第一次用到时才整棵树扫一遍。 */
    synchronized SyntaxNode getParent(SyntaxNode syntaxNode) {
        if (parents == null) {
            parents = new IdentityHashMap<>();
            parents.put(root, null);
            collectParents(root);
        }

        return parents.get(syntaxNode);
    }

    private void collectParents(SyntaxNode node) {
        for (var child : node.getChildren()) {
            parents.put(child, node);
            collectParents(child);
        }
    }
}
