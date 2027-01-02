abstract class Shape {
    private int id;
    abstract int area();
}

class Circle extends Shape {
    final int r;
    Circle(int r) { this.r = r; }
    long area() { return 3 * r * r; }
}

class Square extends Shape {
    int side;
    void grow() { id = side + 1; }
    static int twice() { return side * 2; }
}

class Main {
    public static void main(String[] args) {
        Shape s = new Square();
        Square q = s;
        s.grow();
        q.area(1);
        int side = "4";
    }
}
