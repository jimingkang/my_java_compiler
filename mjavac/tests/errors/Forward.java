class Forward {
    int a = b;
    int b = 1;
    int c = c + 1;
    int d = this.e;
    int e = f();
    int f() { return g; }
    int g = 2;
    static int h = i;
    static int i = 3;
    int j = i;
    { k = 1; int m = k; }
    int k;
    static { n = 1; n++; }
    static int n;
    final int p = 1;
    void set() { p = 2; this.p = 3; }
}
