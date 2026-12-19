// 语法正确、但语义有错的程序：用来观察语义分析报出的错误
int add(int a, int b) {
    return a + b;
}

void hello() {
    print(1);
    return 2;            // void 函数不能返回值
}

int main() {
    int x = 1;
    int x = 2;           // 同一作用域重复声明
    {
        int x = 3;       // 这是可以的：内层作用域遮蔽外层
    }
    y = 5;               // y 没有声明
    add(1);              // 参数个数不对
    int z = hello();     // void 不能当值用
    foo(x);              // 函数没有定义
    return z;
}
