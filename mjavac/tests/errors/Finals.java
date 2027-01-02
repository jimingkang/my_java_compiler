class Finals {
    final int a = 1;
    static final int S = 2;
    final int blank;
    Finals(Finals o) { blank = 1; a = 2; o.blank = 3; S = 4; }
    void set() {
        blank = 1;
        this.a++;
        final int x = 1;
        x = 2;
        x++;
        final String[] arr = { "a" };
        arr[0] = "b";
        arr = null;
    }
}
