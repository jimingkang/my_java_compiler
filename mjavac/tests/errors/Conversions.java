class A { }
class B extends A { int v; }
class C { }
class Conversions {
    static void f(int a, int b) { }
    static void g(A a, B b) { }
    static void g(B a, A b) { }
    static void v() { }
    int conversions(A a) {
        B b = a;
        b = (B) a;
        C c = (C) a;
        boolean t = a == c;
        boolean i = a instanceof C;
        int x = 1L;
        int y = 2.5;
        byte z = 300;
        byte z2 = 100;
        byte z3 = z2 + 1;
        char ch = -1;
        float fl = 1.5;
        long l = 5;
        String s = 1;
        String s2 = null;
        int n = null;
        boolean bo = 1;
        if (x) { }
        while (1) { }
    }
    void more(A a, B b, int x, String s) {
        int r = "a" - 1;
        r = s * 2;
        boolean q = !x;
        q = x && q;
        q = -q;
        q = ~1.5;
        q = a < b;
        x = x + 1L;
        x += 1L;
        s += a;
        a += 1;
        a = s + b;
        x = v();
        v() ;
        f(1);
        f(1, 2L);
        f(true, 1);
        g(b, b);
        g(a, b);
        g(a, a);
        x.y = 1;
        x[0] = 1;
        int[] arr = { 1, "2" };
        arr["0"] = 1;
        arr = new int["3"];
        arr.length = 3;
        arr.size = 3;
        int[] e = 5;
        return 1;
    }
    int ret() { return; }
    int ret2() { return "a"; }
    void sw(int x, String s, long l) {
        switch (x) { case 1: case 1: break; case x: break; default: default: break; }
        break;
        continue;
        throw s;
    }
    void cat() { try { v(); } catch (String e) { } synchronized (1) { } Object o = { 1 }; }
}
