// 作用域：内层遮蔽外层；for 里声明的 i 只在 for 里有效
int main() {
    int x = 1;
    int i = 100;
    {
        int x = 2;
        print(x);                // 2
        {
            int x = 3;
            print(x);            // 3
        }
        print(x);                // 2
    }
    for (int i = 0; i < 3; i++) {
        int x = i * 10;
        print(x);                // 0 10 20
    }
    print(i);                    // 100：for 里的 i 已经失效
    print(x);                    // 1
    return 0;
}
