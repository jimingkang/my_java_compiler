class Animal {
    private int secret;
    private void hush() { }
    static int count;
    int legs;
    void speak() { }
    static void census() { }
    protected Animal(int n) { }
}
class Dog extends Animal {
    Dog() { }
    Dog(int a) { super(a); this.secret = 1; }
    Dog(String s) { super(s); }
    Dog(long l) { super(legs); }
    void test() {
        secret = 1;
        super.secret = 2;
        hush();
        legz = 3;
        this.legz = 3;
        bark();
        speak(1);
        int legs = 1;
        int legs = 2;
        for (int i = 0; i < 1; i++) { int legs = 3; }
        for (int i = 0; i < 1; i++) { }
        i = 2;
        Cat c = null;
        String s = "a";
        s.length = 3;
        s.size();
        s.length().foo();
        legs.foo();
        java.util.Lisst l;
        foo.bar.baz();
        Math.foo();
        new Animal();
        new Animal(1, 2);
        new Runnable();
    }
    static void stat() {
        legs = 1;
        this.legs = 1;
        speak();
        super.speak();
        Animal.speak();
        Animal.legs = 2;
        count = 1;
        census();
        new Dog().speak();
    }
}
class Empty extends Animal { }
class Loop { Loop() { this(1); } Loop(int a) { this(a, 1); } Loop(int a, int b) { this.x = 1; } final int x; }
