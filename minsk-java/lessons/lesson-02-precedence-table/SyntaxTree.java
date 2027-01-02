import java.util.List;

/** 语法分析的结果：树根，加上词法和语法分析中发现的错误。 */
record SyntaxTree(ExpressionSyntax root, List<String> diagnostics) {
    static SyntaxTree parse(String text) {
        return new Parser(text).parse();
    }
}
