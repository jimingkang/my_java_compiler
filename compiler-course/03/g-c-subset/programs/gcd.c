// 欧几里得算法：递归版和循环版，用 ?: 和 % 
int gcd(int a, int b) {
    return b == 0 ? a : gcd(b, a % b);
}

int gcdLoop(int a, int b) {
    while (b) {
        int t = a % b;
        a = b;
        b = t;
    }
    return a;
}

int main() {
    print(gcd(1071, 462));       // 21
    print(gcdLoop(1071, 462));   // 21
    return gcd(84, 36);          // 12
}
