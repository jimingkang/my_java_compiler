/**
 * 输入系统的最底层：把"从哪里读字符"抽象出来。
 * 词法分析器只管向 Input 要字符，Input 再通过 FileHandler 从标准输入、磁盘文件
 * 或内存字符串里读数据。以后要换输入源，只需要再实现一个 FileHandler。
 */
public interface FileHandler {
    /** 打开输入源 */
    void open();

    /** 关闭输入源 */
    void close();

    /**
     * 从输入源读最多 len 个字节到 buf[begin..begin+len)。
     * @return 实际读到的字节数，0 表示已经读完
     */
    int read(byte[] buf, int begin, int len);
}
