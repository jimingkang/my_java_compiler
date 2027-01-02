abstract class Animal {
    static int count;
    String name;
    int legs = 4;

    Animal(String name) {
        this.name = name;
        count++;
    }

    abstract String sound();

    void speak() { System.out.println(name + ": " + sound()); }
    void speak(int times) { for (int i = 0; i < times; i++) speak(); }
}

class Dog extends Animal {
    Dog(String name) { super(name); }

    String sound() { return "woof"; }
}

class Bird extends Animal {
    int legs = 2;

    Bird() { super("bird"); }

    String sound() { return "tweet"; }
    void speak() {
        super.speak();
        System.out.println("(" + legs + " legs, not " + super.legs + ")");
    }
}

public class Animals {
    public static void main(String[] args) {
        Animal a = new Bird();
        a.speak();
        System.out.println(a.legs);

        Dog d = new Dog("rex");
        d.speak(2);
        System.out.println(Animal.count);
    }
}
