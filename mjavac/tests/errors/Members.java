class A {
    int x;
    String x;
    void f(int a) { }
    int f(int b) { return b; }
    void f(long a) { }
    A(int a) { }
    A(int b) { }
    Foo g;
    abstract void h();
    void noBody();
    private public int y;
    void k(Bar b, int c) { }
}
abstract class B {
    abstract void a() { }
    abstract static void b();
    private abstract void c();
}
interface I {
    private int p = 1;
    void body() { }
    static int q = 2;
}
