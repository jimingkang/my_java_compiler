// 配合 docs/mjvm-JVM内存区与多线程.md：一个程序里同时用到
// 方法区（类、静态字段、字节码）、常量池、堆（对象、数组）和线程栈。
class Box {
    static int made;            // 静态字段：在方法区的 Class.statics 里
    int value;                  // 实例字段：在堆里每个 Box 对象身上

    Box(int v) {
        value = v;
        made = made + 1;
    }

    synchronized void add(int n) {
        value = value + n;
    }
}

public class Areas {
    public static void main(String[] args) {
        Box a = new Box(40);
        a.add(2);
        int[] nums = new int[4];
        nums[0] = a.value;
        System.out.println("value");
        System.out.println(nums[0]);
        System.out.println("value");    // 和上面是同一个常量池项
    }
}
