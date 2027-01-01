package minsk.codeanalysis.text;

/** 源码中的一行。length 不含换行符。 */
public final class TextLine {
    private final SourceText text;
    private final int start;
    private final int length;
    private final int lengthIncludingLineBreak;

    TextLine(SourceText text, int start, int length, int lengthIncludingLineBreak) {
        this.text = text;
        this.start = start;
        this.length = length;
        this.lengthIncludingLineBreak = lengthIncludingLineBreak;
    }

    public int start() {
        return start;
    }

    public int length() {
        return length;
    }

    public int end() {
        return start + length;
    }

    public TextSpan span() {
        return new TextSpan(start, length);
    }

    public TextSpan spanIncludingLineBreak() {
        return new TextSpan(start, lengthIncludingLineBreak);
    }

    @Override
    public String toString() {
        return text.toString(span());
    }
}
