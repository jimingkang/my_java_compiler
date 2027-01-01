// class 的语义：字段和方法的查找、隐藏、重写、重载、final、构造顺序
interface Shape { int SIDES = 0; int area(); String name(); }
interface Scalable extends Shape { Scalable scale(int k); }
abstract class Base implements Shape {
    protected int w = 1, h;
    private static int made = 0;
    final String tag;
    Base(String tag) { this.tag = tag; made++; init(); }
    Base() { this("none"); }
    void init() { h = 2; }
    public int area() { return w * h; }
    static int made() { return made; }
    private String secret() { return "base"; }
    String reveal() { return secret() + tag; }
}
class Rect extends Base implements Scalable {
    int w = 10;
    Rect(int w, int h) { super("rect"); this.w = w; super.w = w; this.h = h; }
    Rect(int a) { this(a, a); }
    public String name() { return "rect" + w + "x" + h; }
    public Rect scale(int k) { return new Rect(w * k, h * k); }
    String secret() { return "rect"; }
    static int made() { return -1; }
}
final class Square extends Rect {
    private final int side;
    private int cache;
    { cache = -1; }
    Square(int s) { super(s); if (s < 0) { side = 0; } else { side = s; } }
    @Override public int area() { if (cache < 0) cache = super.area(); return cache; }
    public String name() { return "square" + side + super.name(); }
    boolean same(Square o) { return o != null && o.side == side; }
    boolean same(Object o) { return o instanceof Square && same((Square) o); }
}
class NotFound extends Exception { NotFound(String m) { super(m); } }
public class Classes {
    private Shape[] items = new Shape[2];
    private int size;
    static Classes shared = new Classes();
    void add(Shape s) {
        if (size == items.length) {
            Shape[] bigger = new Shape[size * 2];
            for (int i = 0; i < size; i++) bigger[i] = items[i];
            items = bigger;
        }
        items[size++] = s;
    }
    Shape find(String name) throws NotFound {
        for (int i = 0; i < size; i++) if (items[i].name().equals(name)) return items[i];
        throw new NotFound("no " + name);
    }
    int total() { int sum = 0; for (Shape s : items) { if (s == null) break; sum += s.area(); } return sum; }
    static String kind(Shape s) { return "shape"; }
    static String kind(Rect r) { return "rect"; }
    static String kind(Object o) { return "object"; }
    public static void main(String[] args) {
        Rect r = new Rect(2, 3);
        Base b = r;
        Shape s = new Square(4);
        shared.add(r); shared.add(s); shared.add(r.scale(2));
        System.out.println(r.w + " " + b.w + " " + ((Base) r).w + " " + b.area() + " " + b.reveal() + " " + r.secret());
        System.out.println(kind(r) + kind(b) + kind(s) + kind("x") + " " + Base.made() + Rect.made() + " " + shared.total());
        Square q = (Square) s;
        System.out.println(q.same(s) + " " + q.same(q) + " " + q.same("q") + " " + q.name() + " " + Square.SIDES + " " + q.area());
        try {
            System.out.println(shared.find("rect4x6").area());
            shared.find("circle");
        } catch (NotFound e) {
            System.out.println(e.getMessage());
        } finally {
            System.out.println("done " + shared.size);
        }
    }
}
