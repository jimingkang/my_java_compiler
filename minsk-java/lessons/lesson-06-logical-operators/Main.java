import java.util.ArrayList;
import java.util.Scanner;

/** 每行输入一个表达式，依次打印每个阶段的结果。 */
public class Main {
    public static void main(String[] args) {
        var scanner = new Scanner(System.in);
        while (scanner.hasNextLine()) {
            var line = scanner.nextLine();
            if (!line.isBlank())
                run(line);
        }
    }

    private static void run(String line) {
        System.out.println("> " + line);

        System.out.println("tokens:");
        Printer.printTokens(line);

        var syntaxTree = SyntaxTree.parse(line);
        System.out.println("语法树:");
        Printer.printTree(syntaxTree.root());

        var binder = new Binder();
        var boundExpression = binder.bindExpression(syntaxTree.root());

        var diagnostics = new ArrayList<>(syntaxTree.diagnostics());
        diagnostics.addAll(binder.diagnostics());

        if (diagnostics.isEmpty()) {
            System.out.println("绑定树:");
            Printer.printBound(boundExpression);

            try {
                System.out.println("结果: " + new Evaluator(boundExpression).evaluate());
            } catch (ArithmeticException e) {
                System.out.println("运行时错误: " + e.getMessage());
            }
        } else {
            for (var diagnostic : diagnostics)
                System.out.println("错误: " + diagnostic);
        }

        System.out.println();
    }
}
