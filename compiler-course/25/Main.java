/**
 * 第 24、25 章：压栈式有限状态自动机（PDA）及其代码实现。
 *
 * 两个 DFA 做不到、PDA 能做到的例子：
 *   1. 括号配对：(()(()))
 *   2. aⁿbⁿ：先 n 个 a 再 n 个 b
 *
 * 用法：java -cp out Main                 跑内置例子
 *       java -cp out Main paren "(()())"   括号机器
 *       java -cp out Main anbn  "aaabbb"   aⁿbⁿ 机器
 */
public class Main {
    /** 括号配对：读到 ( 就压一个 (，读到 ) 就弹一个 (；最后栈里只剩栈底才算配对 */
    static Pda paren() {
        return new Pda("括号配对 PDA", "q", java.util.Set.of("acc"))
                .rule("q", '(', 'Z', "q", "(Z")
                .rule("q", '(', '(', "q", "((")
                .rule("q", ')', '(', "q", "")
                .rule("q", Pda.EPS, 'Z', "acc", "Z");
    }

    /** aⁿbⁿ（n ≥ 1）：q0 读 a 压 a；读到第一个 b 转到 q1；q1 每读一个 b 弹一个 a */
    static Pda anbn() {
        return new Pda("aⁿbⁿ PDA", "q0", java.util.Set.of("acc"))
                .rule("q0", 'a', 'Z', "q0", "aZ")
                .rule("q0", 'a', 'a', "q0", "aa")
                .rule("q0", 'b', 'a', "q1", "")
                .rule("q1", 'b', 'a', "q1", "")
                .rule("q1", Pda.EPS, 'Z', "acc", "Z");
    }

    public static void main(String[] args) {
        if (args.length == 2) {
            Pda p = args[0].equals("anbn") ? anbn() : paren();
            p.printRules();
            System.out.println(p.run(args[1], true) ? "接受" : "拒绝");
            return;
        }
        Pda p = paren();
        p.printRules();
        System.out.println("\n输入 (()(()))：");
        p.run("(()(()))", true);
        System.out.println("\n其他输入：");
        for (String s : new String[]{"", "()", "(()", "())", ")(", "((((((((((()))))))))))"})
            System.out.printf("  %-24s %s%n", s.isEmpty() ? "(空串)" : s, p.run(s, false) ? "接受" : "拒绝");

        System.out.println();
        Pda q = anbn();
        q.printRules();
        System.out.println("\n输入 aaabbb：");
        q.run("aaabbb", true);
        System.out.println("\n其他输入：");
        for (String s : new String[]{"ab", "aabb", "aab", "abb", "abab", "ba"})
            System.out.printf("  %-24s %s%n", s, q.run(s, false) ? "接受" : "拒绝");
    }
}
