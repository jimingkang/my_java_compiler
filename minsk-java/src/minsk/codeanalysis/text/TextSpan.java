package minsk.codeanalysis.text;

/** 源码中的一段范围 [start, end)。每个 token、每条报错都带着它，所以报错能精确到字符。 */
public record TextSpan(int start, int length) {
    public int end() {
        return start + length;
    }

    public static TextSpan fromBounds(int start, int end) {
        return new TextSpan(start, end - start);
    }

    public boolean overlapsWith(TextSpan span) {
        return start < span.end() && end() > span.start;
    }

    @Override
    public String toString() {
        return start + ".." + end();
    }
}
