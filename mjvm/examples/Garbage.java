// 制造大量垃圾，同时保留一些对象，检查 GC 没有回收错。讲解见 docs/Java进程内存与垃圾回收.md
//
//   make run C=Garbage F="-Xmx1m -verbose:gc"
class Node {
    int value;
    Node left, right;

    Node(int value) { this.value = value; }

    static Node tree(int depth, int value) {
        Node n = new Node(value);
        if (depth > 0) {
            n.left = tree(depth - 1, value * 2);
            n.right = tree(depth - 1, value * 2 + 1);
        }
        return n;
    }

    int sum() {
        int s = value;
        if (left != null) s += left.sum();
        if (right != null) s += right.sum();
        return s;
    }
}

// 每个线程反复建树、求和、扔掉，手里一直留着一棵
class Builder extends Thread {
    static Object lock = new Object();
    static Node shared;                 // 各线程轮流往这条链上挂节点
    static int links;

    int id;
    String result = "";

    Builder(int id) { this.id = id; }

    public void run() {
        Node keep = Node.tree(7, id);
        int want = keep.sum();
        int bad = 0;
        for (int i = 0; i < 60; i++) {
            Node t = Node.tree(7, id);
            if (t.sum() != want) bad++;
            if (keep.sum() != want) bad++;
            synchronized (lock) {
                Node n = new Node(1);
                n.left = shared;
                shared = n;
                links++;
            }
        }
        result = "builder " + id + ": sum=" + want + " bad=" + bad;
    }
}

public class Garbage {
    static Object[] kept = new Object[40];

    public static void main(String[] args) throws InterruptedException {
        // 1. 分配约 20 MB，只留 40 KB
        for (int i = 0; i < 20000; i++) {
            byte[] b = new byte[1000];
            b[0] = (byte) i;
            b[999] = (byte) (i + 1);
            if (i % 500 == 0) kept[i / 500] = b;
        }
        int ok = 0;
        for (int i = 0; i < 40; i++) {
            byte[] b = (byte[]) kept[i];
            if (b[0] == (byte) (i * 500) && b[999] == (byte) (i * 500 + 1) && b[500] == 0) ok++;
        }
        System.out.println("kept arrays intact: " + ok);

        // 2. 互相引用的一对，没有别人引用，也要能回收
        for (int i = 0; i < 20000; i++) {
            Node a = new Node(i), b = new Node(-i);
            a.left = b;
            b.left = a;
        }
        System.out.println("cycles done");

        // 3. 字符串：每次拼接都产生新的 StringBuilder 和 String
        String s = "";
        for (int i = 0; i < 300; i++) s = s + (i % 10);
        System.out.println("string length " + s.length() + ", ends with " + s.charAt(299));

        // 4. 四个线程同时分配，任何一个触发 GC 都要让其他线程先停下
        Builder[] bs = new Builder[4];
        for (int i = 0; i < 4; i++) {
            bs[i] = new Builder(i + 1);
            bs[i].start();
        }
        for (int i = 0; i < 4; i++) bs[i].join();
        for (int i = 0; i < 4; i++) System.out.println(bs[i].result);
        int n = 0;
        for (Node p = Builder.shared; p != null; p = p.left) n += p.value;
        System.out.println("shared list " + n + " of " + Builder.links);

        kept = null;
        System.gc();
        System.out.println("done");
    }
}
