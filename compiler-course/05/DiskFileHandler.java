import java.io.FileInputStream;
import java.io.IOException;

/** 从磁盘文件读取。 */
public class DiskFileHandler implements FileHandler {
    private final String path;
    private FileInputStream in;

    public DiskFileHandler(String path) { this.path = path; }

    @Override
    public void open() {
        try { in = new FileInputStream(path); }
        catch (IOException e) { throw new RuntimeException("cannot open " + path, e); }
    }

    @Override
    public void close() {
        try { if (in != null) in.close(); }
        catch (IOException ignored) { }
    }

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
