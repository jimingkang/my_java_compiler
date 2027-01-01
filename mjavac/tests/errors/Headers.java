class A extends B { }
class B extends A { }
class C extends Missing { }
final class F { }
class G extends F { }
interface I { void m(); int n(); }
class J extends I { }
class K implements F { }
class L implements I { public void m() { } }
class M implements I { void m() { } public int n() { return 1; } }
abstract class N implements I { }
class N { }
class P implements I, I { public void m() { } public int n() { return 0; } }
abstract final class Q { }
class R extends String { }
