// 把 C 的运算符都用一遍；注释里是期望的输出
int main() {
    int a = 6, b = 3, x;

    print(a + b * 2 - a / b % 2);    // 6 + 6 - (2 % 2) = 12
    print(a << 2 | 1);               // (24) | 1 = 25
    print(a & b == 3);               // a & (b == 3) = 6 & 1 = 0：== 比 & 紧
    print((a & b) == 2);             // 1
    print(a ^ b);                    // 5
    print(~a);                       // -7
    print(!a + !0);                  // 0 + 1 = 1
    print(a > b && b > a || a == 6); // 1

    x = a = b = 10;                  // 右结合：x = (a = (b = 10))
    print(x + a + b);                // 30

    x = 5;
    x += 3; x -= 1; x *= 4; x /= 2; x %= 5;   // 8 7 28 14 4
    print(x);                        // 4
    x <<= 3; x >>= 1; x |= 1; x &= 7; x ^= 2; // 32 16 17 1 3
    print(x);                        // 3

    int i = 5;
    print(i++);                      // 5，之后 i = 6
    print(++i);                      // 7
    print(i--);                      // 7，之后 i = 6
    print(--i);                      // 5
    // 注意：不要在同一个表达式里对同一个变量改两次，如 i++ + ++i，
    // 在 C 里这是未定义行为（不同编译器结果不同）。

    print(a > b ? a : b);            // 10
    print(0 ? 1 : 0 ? 2 : 3);        // 右结合：0 ? 1 : (0 ? 2 : 3) = 3

    int calls = 0;
    0 && (calls = 1);                // 短路：右边不执行
    1 || (calls = 1);                // 短路：右边不执行
    print(calls);                    // 0

    x = (a = 1, b = 2, a + b);       // 逗号：从左到右算，值是最后一个
    print(x);                        // 3

    print(sizeof(int) + sizeof x);   // 8：sizeof 在编译期就能算出，不会求值 x
    print((char)300);                // 300 截断成 8 位 = 44
    return 0;
}
