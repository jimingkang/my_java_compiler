import java.io.IOException;
class Flows {
    final int a;
    final int b = 1;
    final int c;
    static final int D;
    Flows() { a = 1; }
    Flows(int x) { a = 1; a = 2; c = 3; }
    Flows(long x) { this(); }
    Flows(char x) { if (x > 'a') { a = 1; } c = a; }
    Flows(byte x) { while (x > 0) { a = 1; x--; } c = 1; }
    Flows(short x) { a = 1; c = 2; if (x > 1) return; }
    Flows(boolean x) { if (x) return; a = 1; c = 2; }
    int miss(int x) { if (x > 0) return 1; }
    int ok1(int x) { while (true) { if (x > 0) return 1; } }
    int ok2(int x) { do { return 1; } while (x > 0); }
    int ok3(int x) { for (;;) { } }
    int brk(int x) { while (true) { if (x > 0) break; } }
    int unreach() { return 1; int y = 2; }
    void unreach2() { while (true) { } int z; z = 1; }
    void unreach3() { for (;;) { break; } int k; throw new RuntimeException(); }
    void unreach4() { while (false) { int q = 1; } }
    void unreach5() { while (true) { continue; int i = 1; } }
    int sw(int x) { switch (x) { case 1: return 1; default: return 2; } }
    int sw2(int x) { switch (x) { case 1: return 1; default: break; } }
    void init(boolean p, int n) {
        int x; if (p) x = 1; System.out.println(x);
        int y; if (p) y = 1; else y = 2; System.out.println(y);
        int z; while (n > 0) { z = 1; n--; } System.out.println(z);
        int w; if (p && (w = 1) > 0) System.out.println(w); else System.out.println(w);
        int v; if (p || (v = 1) > 0) System.out.println(v);
        int u; u++;
        int t; t += 1;
        int s = s + 1;
        int r; switch (n) { case 1: r = 1; break; case 2: r = 2; } System.out.println(r);
        int q; switch (n) { case 1: r = 1; q = 1; break; default: q = 2; } System.out.println(q);
        int o; try { o = Integer.parseInt("1"); } catch (RuntimeException e) { } System.out.println(o);
        int m; try { m = 1; } finally { n = 2; } System.out.println(m);
        int l; try { n = 1; } finally { l = 2; } System.out.println(l);
        int k; for (;;) { k = 1; break; } System.out.println(k);
        boolean j; if (!(p && (j = true))) return; System.out.println(j);
    }
    void finals(final int p) {
        p = 1;
        final int a; a = 1; a = 2;
        final int c; if (p > 1) c = 1; c = 2;
        final int d; for (int i = 0; i < 2; i++) { d = i; }
        final int e; for (;;) { e = 1; break; }
        final int f; try { f = 1; } finally { } f = 2;
        final int g; try { g = Integer.parseInt("1"); } catch (RuntimeException x) { g = 2; }
    }
    static void io() throws IOException { }
    void exc() {
        io();
        try { io(); } catch (IOException e) { }
        try { io(); } catch (Exception e) { }
        try { int x = 1; } catch (IOException e) { }
        try { int x = 1; } catch (Exception e) { }
        try { io(); } catch (Exception e) { } catch (RuntimeException e) { }
        try { io(); } finally { }
        try { io(); } catch (RuntimeException e) { }
        throw new Exception();
    }
    void rethrow() { try { int x = 1; } catch (Exception e) { throw e; } }
    void rethrow2() { try { io(); } catch (Exception e) { throw e; } }
    void rethrow3() { try { int x = 1; } catch (Exception e) { e = new Exception(); throw e; } }
    int fin() { return 1; }
    int finRet() { try { io(); } finally { return 1; } }
}
