package minsk.codeanalysis.text;

/** 文件 + 范围。行号、列号都从 0 开始，打印时再加 1。 */
public record TextLocation(SourceText text, TextSpan span) {
    public String fileName() {
        return text.fileName();
    }

    public int startLine() {
        return text.getLineIndex(span.start());
    }

    public int startCharacter() {
        return span.start() - text.lines().get(startLine()).start();
    }

    public int endLine() {
        return text.getLineIndex(span.end());
    }

    public int endCharacter() {
        return span.end() - text.lines().get(endLine()).start();
    }
}
