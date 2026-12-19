// 第 3E 讲的示例程序：两个函数、参数、局部变量、嵌套作用域、函数调用
int add(int a, int b) {
    int sum = a + b;
    return sum;
}

int main() {
    int x = 3;
    int y = 4;
    {
        int x = 10;          // 内层的 x 遮蔽外层的 x
        y = add(x, y);       // y = 14
    }
    print(x);                // 3：出了内层块，x 又是外层的那个
    print(y);                // 14
    return add(x, y) * 2;    // 34
}
