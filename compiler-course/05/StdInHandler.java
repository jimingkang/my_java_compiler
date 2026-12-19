import java.io.IOException;
import java.io.InputStream;

/** 从标准输入读取（课程里的 StdInHandler）。 */
public class StdInHandler implements FileHandler {
    private final InputStream in;

    public StdInHandler() { this(System.in); }
    public StdInHandler(InputStream in) { this.in = in; }

    @Override public void open() { }
    @Override public void close() { }

    @Override
    public int read(byte[] buf, int begin, int len) {
        try {
            int total = 0;
            while (total < len) {
                int n = in.read(buf, begin + total, len - total);
                if (n <= 0) break;
                total += n;
            }
            return total;
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
