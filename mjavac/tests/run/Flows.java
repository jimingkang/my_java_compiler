import java.io.IOException;
// 流程规则中合法的写法，以及 try / 循环 / switch 的字节码
class Blank {
    final int a; final String b; static final int S; static final long BIG = 1L << 40; private final int[] data;
    static { int t = 3; S = t * 2; }
    { data = new int[] { 1, 2, 3 }; }
    Blank(int x) { if (x > 0) a = x; else { a = -x; } b = "b" + a; }
    Blank() { this(7); }
    int sum() { int s = 0; for (int d : data) { if (d == 2) continue; s += d; } return s + a; }
}
class Res {
    static String log = "";
    final String n;
    Res(String n) throws IOException { if (n.equals("bad")) throw new IOException("open " + n); this.n = n; log += "+" + n; }
    void close() { log += "-" + n; }
}
public class Flows {
    static int depth;
    static int definite(int n) {
        final int r;
        switch (n) { case 1: r = 10; break; case 2: case 3: r = 20; break; default: r = n > 5 ? 50 : 40; }
        int k;
        for (;;) { k = r + 1; if (k > 0) break; }
        boolean ok;
        if (n > 0 && (ok = n % 2 == 0)) return ok ? k : -k;
        int v; while ((v = n--) > 3) { k += v; }
        return k + v;
    }
    static String use(String name) {
        String r;
        try {
            Res x = new Res(name);
            try { if (name.length() > 3) throw new IllegalStateException(name); r = x.n; } finally { x.close(); }
        } catch (IOException e) { r = e.getMessage(); }
        catch (IllegalStateException e) { return "ise " + e.getMessage(); }
        finally { Res.log += ";"; }
        return r;
    }
    static long loops(long n) {
        long total = 0;
        outer(n);
        do { n--; if (n % 3 == 0) continue; if (n < 2) break; total += n; } while (n > 0);
        for (long i = 0, j = 10; i < j; i += 2, j--) total += i * j;
        while (true) { total++; if (total % 7 == 0) return total; }
    }
    static void outer(long n) { if (n > 3) return; depth++; if (depth < 50) outer(n); }
    static int fact(int n) { return n <= 1 ? 1 : n * fact(n - 1); }
    static boolean prime(int n) { for (int i = 2; i * i <= n; i++) if (n % i == 0) return false; return n > 1; }
    static synchronized int sync(Object o, int n) {
        while (true) { synchronized (o) { if (n > 5) return n; if (n == 3) { n += 2; continue; } n++; } }
    }
    static void sort(int[] a, int lo, int hi) {
        if (lo >= hi) return;
        int p = a[(lo + hi) >>> 1], i = lo, j = hi;
        while (i <= j) { while (a[i] < p) i++; while (a[j] > p) j--; if (i <= j) { int t = a[i]; a[i++] = a[j]; a[j--] = t; } }
        sort(a, lo, j); sort(a, i, hi);
    }
    public static void main(String[] args) throws Exception {
        for (int i = 0; i < 9; i++) System.out.print(definite(i) + " ");
        System.out.println(new Blank().sum() + new Blank(-4).b + Blank.S + Blank.BIG);
        System.out.println(use("a") + use("bad") + use("long") + Res.log);
        System.out.println(loops(20) + " " + depth + " " + loops(2) + " " + depth + " " + fact(10) + " " + sync("o", 0));
        int[] a = { 5, 3, 9, -1, 0, 3, 8 }; sort(a, 0, a.length - 1);
        String s = ""; for (int x : a) s += x + ","; for (int i = 0; i < 20; i++) if (prime(i)) s += i + " "; System.out.println(s);
        int[] bad = new int[1];
        try { bad[a.length] = 1; } catch (ArrayIndexOutOfBoundsException e) { System.out.println("oob"); }
        bad = null;
        System.out.println(bad[0]);
    }
}
