/**
 * 第 44–46 章：自底向上语法解析的基本原理，用有限状态机 + 栈实现。
 *
 * 用法：java -cp out Main "1+2*3"
 */
public class Main {
    public static void main(String[] args) {
        String src = args.length > 0 ? args[0] : "1+2*3";
        System.out.println("解析并计算 " + src + "：");
        LrDriver.evaluate(src);
    }
}
