import java.util.ArrayList;
import java.util.*;

// 覆盖面测试：表达式、转换、控制流、class 的各种规则。和真 javac 编译后的输出逐行对比。
interface Named { String PREFIX = "<" + 1 + ">"; String name(); }
interface Copyable { Object copy(); }
abstract class Animal implements Named, Comparable, Copyable {
    static int count;
    private int secret = 7;
    protected String name = "animal";
    final int id;
    { count++; log("Animal init"); }
    Animal() { this("anon"); log("Animal()"); }
    Animal(String n) { id = count; name = n; describe(); }
    void describe() { System.out.println("animal " + name + " " + secret); }
    abstract int legs();
    public String name() { return name; }
    static void log(String s) { System.out.println("[" + s + "]"); }
    int secret() { return secret + hidden(); }
    private int hidden() { return 1; }
    public int compareTo(Object o) { return legs() - ((Animal) o).legs(); }
    public Animal copy() { return this; }
    String describeTwice() { describe(); this.describe(); return PREFIX; }
    boolean sameSecret(Animal o) { return o.secret == secret; }
}
class Dog extends Animal {
    String name = "field-in-dog";
    int volume = 3;
    Dog() { super("dog"); volume += 1; }
    Dog(int v) { volume = v; }
    void describe() { System.out.println("dog " + name + " " + super.name + " " + volume); }
    int legs() { return 4; }
    public Dog copy() { Dog d = new Dog(volume); d.name = name + "'"; return d; }
    int hidden() { return 100; }
    public String toString() { return "Dog#" + id + ":" + super.name(); }
}
class Bird extends Animal { int legs() { return 2; } }
class Over {
    static String f(int x) { return "int"; }
    static String f(long x) { return "long"; }
    static String f(double x) { return "double"; }
    static String f(Object x) { return "Object"; }
    static String f(String x) { return "String"; }
    static String f(char x) { return "char"; }
    static String g(Animal a, Object b) { return "AO"; }
    static String g(Dog a, Object b) { return "DO"; }
    static String h(float x) { return "float"; }
    static String h(Animal x) { return "Animal"; }
}
class BadInput extends Exception {
    final int code;
    BadInput(String m, int code) { super(m); this.code = code; }
}
class Consts {
    static final int A = Consts.B + 1, C = 3 * A;
    static final int B = 10;
    static final String S = "s" + C + 'c' + 1.5f + true;
    static final char CH = 'a' + 1;
    static final byte BY = (byte) 200;
    static final int[] TABLE = { 1, 2, A };
    static int order = 5;
    static { order *= 2; TABLE[0] = order; }
}
class Worker extends Thread {
    int total; final Object lock;
    Worker(Object l) { lock = l; }
    public void run() { for (int i = 0; i < 1000; i++) synchronized (lock) { total += i; } }
}
public class Everything {
    static int calls;
    int field = 1;
    static int side(int x) { calls++; return x; }
    static boolean t(String s) { System.out.print(s); return true; }
    static boolean f(String s) { System.out.print(s); return false; }

    static void arithmetic() {
        byte b = 10; short s = 300; char c = 'x'; int i = 1 << 20; long l = 1L << 40; float fl = 1.1f; double d = 2.5;
        b += 300; s *= 200; c++; c += 1; i >>>= 3; l ^= 0xFFL; fl /= 3; d %= 0.7; i <<= 33L; l >>= 2; l >>>= 1;
        System.out.println(b + " " + s + " " + c + " " + i + " " + l + " " + fl + " " + d);
        System.out.println((int) 3.99e10 + " " + (long) -2.5f + " " + (char) 66.6 + " " + (byte) 300 + " " + (short) 70000L + " " + (int) 'z' + " " + (float) 1e50 + " " + (byte) fl);
        System.out.println(7 / 2 + " " + -7 / 2 + " " + -7 % 3 + " " + 7 / 2.0 + " " + (1 + 2 + "3" + 4 + 5) + " " + (char) (c + 1) + (c + 1));
        System.out.println((~5) + " " + ~5L + " " + -l + " " + (5 & 3 | 4 ^ 1) + " " + (true ^ false) + " " + (i > 3 & l > 3) + " " + -d + " " + +b);
        System.out.println(Integer.MIN_VALUE + " " + -2147483648 + " " + -9223372036854775808L + " " + 0x7fff_ffff + " " + 0b101 + " " + 017 + " " + 1e3 + " " + .5f + " " + 0xFFFFFFFF);
        double nan = 0.0 / 0; float fnan = 0f / 0;
        System.out.println((nan < 1) + " " + (nan > 1) + " " + (nan >= 1) + " " + !(nan <= 1) + " " + (nan == nan) + " " + (nan != nan) + " " + (fnan < 1) + " " + !(fnan > 1));
        long big = Long.MAX_VALUE; int x = 5;
        x = x++ + ++x; System.out.println(x + " " + (big + 1) + " " + (x-- - --x) + " " + x + " " + (big > x) + " " + -0.0 + " " + -0f);
        int[] a = { 5, 6, 7 }; int k = 0;
        a[k++] += 10; a[k++]++; int r = a[k]--; System.out.println(a[0] + " " + a[1] + " " + a[2] + " " + r + " " + k);
        long[] la = new long[2]; la[1] = la[0] = 5; la[side(1)] += 2; long old = la[1]++; System.out.println(la[1] + " " + old + " " + calls);
        double[] da = { 1, 2L, 'a' }; da[0]++; System.out.println(da[0] + da[2]);
        byte[] ba = new byte[3]; ba[1] = -1; ba[1] >>>= 1; boolean[] za = { true, false }; za[1] |= za[0]; char[] ca = { 'a', 98 }; ca[0]++; short[] sa = { 1 }; sa[0]--;
        System.out.println(ba[1] + " " + za[1] + " " + ca[0] + ca[1] + " " + sa[0]);
        final int K = 5; byte fits = K; char fc = K + 60; System.out.println(fits + fc);
        System.out.println(1 > 0 ? 'a' : 0); System.out.println(x > 0 ? 'a' : x); System.out.println(x > 0 ? 1 : 2.0);
        int y; if (x > 100 && (y = x) > 3) System.out.println(y); else y = 4; System.out.println(y);
    }
    static void strings() {
        String s = null; s += "x"; s += 1; s += 'c'; s += 2.5; s += null; Object o = "o"; o += "p"; o += s;
        System.out.println(s + o); char[] cs = { 'h', 'i' }; System.out.println(cs); System.out.println(String.valueOf(cs) + cs.length);
        String[] arr = new String[2]; arr[0] += "a"; System.out.println(arr[0] + arr[1]); System.out.println("a" + "b" == "ab");
        System.out.println("\t\"q\"\\ \u4f60\101 é" + "中文".length()); byte b = 1; short sh = 2; System.out.println("" + b + sh + 3L + 4f + 5.0 + true + null + 'c');
        System.out.println("abc".substring(1).toUpperCase().equals("BC") && "x".compareTo("y") < 0);
    }
    static int fin(int n) { try { if (n == 0) return 1; if (n == 1) throw new RuntimeException("r"); calls++; } catch (RuntimeException e) { return 2; } finally { calls += 10; if (n == 5) return 50; } return 3; }
    static String nested(int n) {
        String s = "";
        for (int i = 0; ; i++) {
            try { try { s += i; if (i == n) break; if (i % 2 == 0) continue; s += "o"; } finally { s += "f"; } s += "e"; } finally { s += "|"; }
        }
        return s;
    }
    static long ret2(Object lock) { synchronized (lock) { try { return 1L << 33; } finally { synchronized (lock) { calls++; } } } }
    static int sw(int x) { int r = 0; switch (x) { case 1: int q = 5; r = q; case 2: q = 3; r += q; break; default: r = -1; case 'c': r += 100; } return r; }
    static int sw2(char c) { switch (c) { case 'a': return 1; case 'z': return 2; } return 0; }
    static void check(int n) throws BadInput { if (n < 0) throw new BadInput("neg", n); }
    static void rethrow(int n) throws BadInput { try { check(n); } catch (Exception e) { System.out.println("re"); throw e; } }
    static void control() {
        for (int i = 0; i < 7; i++) System.out.print(fin(i) + " " + nested(i) + " "); System.out.println(calls + " " + ret2("x") + " " + calls);
        System.out.println(sw(1) + " " + sw(2) + " " + sw(99) + " " + sw(7) + " " + sw2('a') + sw2('z') + sw2('q'));
        try { rethrow(1); rethrow(-3); } catch (BadInput e) { System.out.println(e.getMessage() + e.code); }
        try { Object o = "s"; Integer i = (Integer) o; } catch (ClassCastException e) { System.out.println("cce"); }
        try { int z = 0; System.out.println(1 / z); } catch (ArithmeticException e) { System.out.println(e.getMessage()); }
        boolean b = t("1") && f("2") || t("3") && !f("4") | t("5"); System.out.println(b); if (!(t("a") || f("b")) || f("c")) System.out.println("no"); else System.out.println("else");
        int i = 0; do { if (i == 2) continue; if (i == 5) break; System.out.print(i); } while (i++ < 10); while (true) { if (i-- < 0) break; } System.out.println(i);
        for (String s : new String[] { "a", "b" }) { for (char c : s.toCharArray()) System.out.print(c + "."); } System.out.println();
        for (int p = 0, q = 10; p < q; p++, q--) if (p == 3) System.out.println(p * q); long sum = 0; for (long v : new int[] { 1, 2 }) sum += v; System.out.println(sum);
        int[][] m = new int[3][4]; m[1][2] = 5; m[2][3] += m[1][2]++; int[][][] m3 = new int[2][][]; System.out.println(m[1][2] + m[2][3] + " " + m.length + m[0].length + (m3[0] == null)); int[][] jag = { { 1 }, {}, { 2, 3 } }; System.out.println(jag[2][1] + jag[1].length); Object[] oa = { 'c' + "", new int[0], null }; System.out.println(oa.length);
    }
    static void objects() throws Exception {
        Dog d = new Dog(); Animal a = d; System.out.println(a.name + " " + d.name + " " + ((Animal) d).name + " " + a.name() + " " + a.secret() + " " + d);
        Animal c = a.copy(); System.out.println(c.describeTwice()); Object o = ((Copyable) a).copy(); System.out.println(o instanceof Dog); System.out.println(((Dog) o).volume + " " + ((Dog) o).name + d.copy().volume);
        Animal[] zoo = { new Bird(), d, new Bird() }; Arrays.sort(zoo); for (Animal z : zoo) System.out.print(z.legs()); System.out.println(" " + Animal.count + " " + Named.PREFIX + d.PREFIX + Dog.PREFIX);
        byte b = 1; short s = 1; System.out.println(Over.f(b) + Over.f(s) + Over.f('c') + Over.f(1) + Over.f(1L) + Over.f(1f) + Over.f("s") + Over.f(d) + Over.f(new int[0]) + Over.g(d, d) + Over.g(a, d) + Over.h(5L) + Over.h(d) + Over.f(null));
        System.out.println(Consts.A + " " + Consts.C + " " + Consts.S + Consts.CH + Consts.BY + Consts.TABLE[0] + Consts.TABLE[2] + Consts.order);
        List list = new ArrayList(); list.add("x"); list.add(d); System.out.println(list.size() + (String) list.get(0) + list); java.util.Map map = new java.util.HashMap(); map.put("k", "v"); System.out.println(map.get("k")); StringBuilder sb = new StringBuilder(); sb.append(1).append('c').append("s").reverse(); System.out.println(sb.length() + sb.toString());
        Object lock = new Object(); Worker w1 = new Worker(lock), w2 = new Worker(lock); w1.start(); w2.start(); w1.join(); w2.join(); System.out.println(w1.total + w2.total); Named n = d.legs() > 2 ? new Bird() : d; System.out.println(n.name() + n.toString().startsWith("Bird@") + n.equals(n)); System.out.println(a.sameSecret(c) + " " + (a == c) + (a != null) + (null == a)); Everything e = new Everything(); e.field += e.field++ + ++e.field; System.out.println(e.field + Math.max(e.field, 2) + " " + Math.abs(-2.5)); new Everything().inst(); String t = e.field > 0 ? null : "x"; System.out.println(t); long h = e.hashCode(); System.out.println(h == e.hashCode()); e = null; System.out.println(e.calls);
    }
    void inst() { int field = 9; this.field = field; field = this.field + 1; System.out.println(field + this.field + other().field); }
    Everything other() { return this; }
    public static void main(String[] args) throws Exception { arithmetic(); strings(); control(); objects(); big(1, 2L, 3.0, 4f, 5L); }
    static void big(int a, long b, double c, float d, long e) { long g = e + b; double h = c * d; int i = (int) (g + h); System.out.println(a + b + c + d + e + g + h + i); }
}
