/**
 * 第 4 章演示：输入源只能"一块一块"地读。
 * 这里故意每次只读 8 个字节，展示为什么后面需要一个缓冲区来拼接、回退字符，
 * 也就是第 5 章的 Input 类要解决的问题。
 *
 * 用法：
 *   echo "int  count = 123;" | java Main          # 从标准输入读
 *   java Main somefile.c                           # 从文件读
 */
public class Main {
    public static void main(String[] args) {
        FileHandler h = args.length > 0 ? new DiskFileHandler(args[0]) : new StdInHandler();
        h.open();
        byte[] chunk = new byte[8];
        int n, i = 0;
        while ((n = h.read(chunk, 0, chunk.length)) > 0) {
            String s = new String(chunk, 0, n).replace("\n", "\\n");
            System.out.println("chunk " + (i++) + " (" + n + " bytes): [" + s + "]");
        }
        h.close();
        System.out.println("注意：单词 \"count\"、\"123\" 可能被切在两个块之间——词法分析器不能直接对块工作。");
    }
}
