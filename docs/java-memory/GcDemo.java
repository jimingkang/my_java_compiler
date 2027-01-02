import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

// 看对象怎样分配、存活、晋升、被回收。讲解见 ../Java进程内存与垃圾回收.md
//
//   javac -d out GcDemo.java
//   java -Xms64m -Xmx64m -Xmn16m -XX:+UseSerialGC '-Xlog:gc*,gc+age=trace' -cp out GcDemo
//
// 加一个参数（毫秒）会在结束前停住，方便用 jcmd 和 /proc/<pid>/maps 观察。
public class GcDemo {
    static List<byte[]> keep = new ArrayList<>();         // 静态字段是 GC Root

    static class Node { Node other; }

    public static void main(String[] args) throws Exception {
        for (int i = 0; i < 60000; i++) {
            byte[] b = new byte[1024];                    // 下一轮循环就没人引用它了
            if (i % 50 == 0) keep.add(b);                 // 每 50 个留下 1 个
        }
        System.out.println("kept " + keep.size());
        if (args.length > 0) Thread.sleep(Long.parseLong(args[0]));

        WeakReference<Node> w = cycle();                  // 两个对象互相引用，外面没人引用
        keep = null;                                      // 1200 个数组也不再可达
        System.gc();
        System.out.println("cycle collected: " + (w.get() == null));
    }

    static WeakReference<Node> cycle() {
        Node a = new Node(), b = new Node();
        a.other = b;
        b.other = a;
        return new WeakReference<>(a);
    }
}
