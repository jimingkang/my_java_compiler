package minsk.codeanalysis.text;

import java.util.ArrayList;
import java.util.List;

/**
 * 源代码文本。构造时就把每一行的起止位置算好，
 * 之后用二分查找把字符位置换算成行号（词法分析器不用边扫描边数行）。
 */
public final class SourceText {
    private final String text;
    private final String fileName;
    private final List<TextLine> lines;

    private SourceText(String text, String fileName) {
        this.text = text;
        this.fileName = fileName;
        this.lines = parseLines(this, text);
    }

    public static SourceText from(String text) {
        return from(text, "");
    }

    public static SourceText from(String text, String fileName) {
        return new SourceText(text, fileName);
    }

    private static List<TextLine> parseLines(SourceText sourceText, String text) {
        var result = new ArrayList<TextLine>();

        var position = 0;
        var lineStart = 0;

        while (position < text.length()) {
            var lineBreakWidth = getLineBreakWidth(text, position);

            if (lineBreakWidth == 0) {
                position++;
            } else {
                addLine(result, sourceText, position, lineStart, lineBreakWidth);

                position += lineBreakWidth;
                lineStart = position;
            }
        }

        // 最后一行，可能是空行
        addLine(result, sourceText, position, lineStart, 0);

        return List.copyOf(result);
    }

    private static void addLine(List<TextLine> result, SourceText sourceText, int position, int lineStart, int lineBreakWidth) {
        var lineLength = position - lineStart;
        result.add(new TextLine(sourceText, lineStart, lineLength, lineLength + lineBreakWidth));
    }

    private static int getLineBreakWidth(String text, int position) {
        var c = text.charAt(position);
        var l = position + 1 >= text.length() ? '\0' : text.charAt(position + 1);

        if (c == '\r' && l == '\n')
            return 2;

        if (c == '\r' || c == '\n')
            return 1;

        return 0;
    }

    public List<TextLine> lines() {
        return lines;
    }

    public char charAt(int index) {
        return text.charAt(index);
    }

    public int length() {
        return text.length();
    }

    public String fileName() {
        return fileName;
    }

    /** 二分查找 position 所在的行 */
    public int getLineIndex(int position) {
        var lower = 0;
        var upper = lines.size() - 1;

        while (lower <= upper) {
            var index = lower + (upper - lower) / 2;
            var start = lines.get(index).start();

            if (position == start)
                return index;

            if (start > position)
                upper = index - 1;
            else
                lower = index + 1;
        }

        return lower - 1;
    }

    @Override
    public String toString() {
        return text;
    }

    public String toString(int start, int length) {
        return text.substring(start, start + length);
    }

    public String toString(TextSpan span) {
        return toString(span.start(), span.length());
    }
}
