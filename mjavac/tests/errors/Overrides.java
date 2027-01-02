class Base {
    public void pub() { }
    protected void prot() { }
    int ret() { return 1; }
    Base self() { return this; }
    static void st() { }
    void inst() { }
    final void fin() { }
    void quiet() { }
    private void priv() { }
}
class Sub extends Base {
    void pub() { }
    public void prot() { }
    long ret() { return 1; }
    Sub self() { return this; }
    void st() { }
    static void inst() { }
    void fin() { }
    void quiet() throws Exception { }
    private int priv() { return 1; }
    @Override public String toString(int x) { return ""; }
    @Override public int hashCode() { return 1; }
    String clone() { return ""; }
    public boolean equals(Sub o) { return true; }
}
interface Runs { int run(); }
abstract class Conflict extends Thread implements Runs { }
