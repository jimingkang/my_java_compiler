// 语法都正确，但语义有错：观察语义分析报出的错误（每行注释是期望的错误）
int add(int a, int b) { return a + b; }

void hello() {
    return 1;           // void 函数不能返回值
}

int main() {
    int x = 1;
    int x = 2;          // 同一作用域重复声明
    y = 3;              // y 没有声明
    add(1);             // 参数个数不对
    x = hello();        // void 不能当值用
    break;              // break 不在循环里
    x = *x;             // 本语言没有指针
    x = x[0];           // 本语言没有数组
    foo();              // 函数没有定义
    x = add;            // add 是函数不是变量
    return;             // int 函数必须返回值
}
