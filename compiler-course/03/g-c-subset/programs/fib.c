// 递归：每次调用都有自己的栈帧，n 互不干扰
int fib(int n) {
    if (n < 2) return n;
    return fib(n - 1) + fib(n - 2);
}

int main() {
    for (int i = 0; i <= 10; i++)
        print(fib(i));
    return fib(10);
}
