import java.nio.charset.StandardCharsets;

/** 从内存字符串读取，写测试和演示最方便。 */
public class StringHandler implements FileHandler {
    private final byte[] data;
    private int pos = 0;

    public StringHandler(String s) { data = s.getBytes(StandardCharsets.UTF_8); }

    @Override public void open() { pos = 0; }
    @Override public void close() { }

    @Override
    public int read(byte[] buf, int begin, int len) {
        int n = Math.min(len, data.length - pos);
        System.arraycopy(data, pos, buf, begin, n);
        pos += n;
        return n;
    }
}
