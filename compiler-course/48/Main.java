/**
 * 第 47、48 章：自底向上解析的同时生成三地址码。
 *
 * 用法：java -cp out Main "a+b*c"
 *       java -cp out Main "(a+1)*(b+2)"
 */
public class Main {
    public static void main(String[] args) {
        String src = args.length > 0 ? args[0] : "a+b*c";
        System.out.println("解析 " + src + "：");
        var code = CodeGen.generate(src);
        if (code == null) return;
        System.out.println("\n生成的三地址码：");
        code.forEach(c -> System.out.println("  " + c));
    }
}
