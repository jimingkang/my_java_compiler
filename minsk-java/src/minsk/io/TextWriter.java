package minsk.io;

import java.io.PrintStream;
import java.util.Comparator;
import java.util.List;

import minsk.codeanalysis.Diagnostic;
import minsk.codeanalysis.syntax.SyntaxFacts;
import minsk.codeanalysis.syntax.SyntaxKind;
import minsk.codeanalysis.text.TextSpan;

/**
 * 带颜色和缩进的输出。合并了原版用到的三样东西：
 * .NET 的 TextWriter、IndentedTextWriter，以及 Minsk 的 TextWriterExtensions。
 */
public final class TextWriter {
    private static final String NEW_LINE = System.lineSeparator();

    private final PrintStream stream;      // 二选一：写到流……
    private final StringBuilder buffer;    // ……或者写到内存
    private final boolean useColor;
    private int indent;
    private boolean atLineStart = true;

    private TextWriter(PrintStream stream, StringBuilder buffer, boolean useColor) {
        this.stream = stream;
        this.buffer = buffer;
        this.useColor = useColor;
    }

    /** 写到标准输出或标准错误，只有在终端里才带颜色 */
    public static TextWriter to(PrintStream stream) {
        return new TextWriter(stream, null, isTerminal());
    }

    /** 写到内存，用 toString() 取结果 */
    public static TextWriter toStringWriter() {
        return new TextWriter(null, new StringBuilder(), false);
    }

    /** 标准输入输出是否连着终端（被重定向到文件或管道时不输出颜色码） */
    public static boolean isTerminal() {
        var console = System.console();
        if (console == null)
            return false;
        try {
            // JDK 22 起，重定向时 System.console() 也不为 null，要再问一次 isTerminal()
            return (boolean) java.io.Console.class.getMethod("isTerminal").invoke(console);
        } catch (ReflectiveOperationException e) {
            return true;
        }
    }

    public int indent() {
        return indent;
    }

    public void setIndent(int indent) {
        this.indent = indent;
    }

    private void append(String text) {
        if (stream != null)
            stream.print(text);
        else
            buffer.append(text);
    }

    public void write(String text) {
        if (atLineStart && indent > 0)
            append("    ".repeat(indent));
        atLineStart = false;
        append(text);
    }

    public void write(ConsoleColor color, String text) {
        write(useColor ? color.paint(text) : text);
    }

    public void writeLine() {
        append(NEW_LINE);
        atLineStart = true;
    }

    public void writeLine(String text) {
        write(text);
        writeLine();
    }

    public void writeLine(ConsoleColor color, String text) {
        write(color, text);
        writeLine();
    }

    public void writeKeyword(SyntaxKind kind) {
        writeKeyword(SyntaxFacts.getText(kind));
    }

    public void writeKeyword(String text) {
        write(ConsoleColor.Blue, text);
    }

    public void writeIdentifier(String text) {
        write(ConsoleColor.DarkYellow, text);
    }

    public void writeNumber(String text) {
        write(ConsoleColor.Cyan, text);
    }

    public void writeString(String text) {
        write(ConsoleColor.Magenta, text);
    }

    public void writeSpace() {
        writePunctuation(" ");
    }

    public void writePunctuation(SyntaxKind kind) {
        writePunctuation(SyntaxFacts.getText(kind));
    }

    public void writePunctuation(String text) {
        write(ConsoleColor.DarkGray, text);
    }

    /** 打印诊断信息：先是没有位置的，再按文件和位置排序，并标出出错的那一段源码 */
    public void writeDiagnostics(List<Diagnostic> diagnostics) {
        for (var diagnostic : diagnostics) {
            if (diagnostic.location() == null)
                writeLine(messageColor(diagnostic), diagnostic.message());
        }

        var located = diagnostics.stream()
                .filter(d -> d.location() != null)
                .sorted(Comparator.comparing((Diagnostic d) -> d.location().fileName())
                        .thenComparing(d -> d.location().span().start())
                        .thenComparing(d -> d.location().span().length()))
                .toList();

        for (var diagnostic : located) {
            var location = diagnostic.location();
            var text = location.text();
            var span = location.span();
            var line = text.lines().get(text.getLineIndex(span.start()));

            writeLine();
            writeLine(messageColor(diagnostic), String.format("%s(%d,%d,%d,%d): %s",
                    location.fileName(),
                    location.startLine() + 1, location.startCharacter() + 1,
                    location.endLine() + 1, location.endCharacter() + 1,
                    diagnostic));

            // 与原版不同：错误跨行时（比如报错范围一直延伸到后面几行），
            // span.end() 会超过本行末尾，原版算后缀时长度为负，直接抛异常。
            var prefix = text.toString(TextSpan.fromBounds(line.start(), span.start()));
            var error = text.toString(span);
            var suffix = span.end() <= line.end() ? text.toString(TextSpan.fromBounds(span.end(), line.end())) : "";

            write("    ");
            write(prefix);
            write(ConsoleColor.DarkRed, error);
            write(suffix);
            writeLine();
        }

        writeLine();
    }

    private static ConsoleColor messageColor(Diagnostic diagnostic) {
        return diagnostic.isWarning() ? ConsoleColor.DarkYellow : ConsoleColor.DarkRed;
    }

    @Override
    public String toString() {
        return buffer != null ? buffer.toString() : super.toString();
    }
}
