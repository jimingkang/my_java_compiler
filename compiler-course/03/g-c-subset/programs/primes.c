// 循环、break、continue、逻辑运算：打印 50 以内的素数
int isPrime(int n) {
    if (n < 2) return 0;
    for (int d = 2; d * d <= n; d++) {
        if (n % d == 0) return 0;
    }
    return 1;
}

int main() {
    int count = 0, n = 0;
    while (1) {
        n++;
        if (n > 50) break;
        if (!isPrime(n)) continue;
        print(n);
        count += 1;
    }
    return count;                // 15 个
}
