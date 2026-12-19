/**
 * 第 8 章：Thompson 构造的思想——用几条固定的"拼装规则"，把正则表达式变成 NFA。
 *
 * 任何正则表达式都由三种运算组合而成：连接 ab、或 a|b、闭包 a*。
 * Thompson 构造为"单个字符"和这三种运算各给出一个 NFA 片段模板，
 * 每个片段只有一个入口和一个出口，所以可以像搭积木一样嵌套拼装。
 *
 * 本章先不解析正则表达式字符串，而是手工调用这几条规则，拼出 a(b|c)* 的 NFA。
 * 第 9–15 章会写一个正则表达式的语法分析器，自动完成这件事。
 *
 * 用法：java Main
 */
public class Main {
    /** 单个字符：s --c--> e */
    static NfaPair ch(char c) {
        Nfa s = new Nfa(), e = new Nfa();
        s.edge = c;
        s.next = e;
        return new NfaPair(s, e);
    }

    /** 连接 ab：a.end --ε--> b.start（第 14 章会进一步把这两个节点合并成一个） */
    static NfaPair cat(NfaPair a, NfaPair b) {
        a.end.edge = Nfa.EPSILON;
        a.end.next = b.start;
        return new NfaPair(a.start, b.end);
    }

    /** 或 a|b：新入口分别 ε 到 a、b；a、b 的出口都 ε 到新出口 */
    static NfaPair or(NfaPair a, NfaPair b) {
        Nfa s = new Nfa(), e = new Nfa();
        s.edge = Nfa.EPSILON;
        s.next = a.start;
        s.next2 = b.start;
        a.end.edge = Nfa.EPSILON;
        a.end.next = e;
        b.end.edge = Nfa.EPSILON;
        b.end.next = e;
        return new NfaPair(s, e);
    }

    /** 闭包 a*：可以跳过 a（s --ε--> e），也可以重复 a（a.end --ε--> a.start） */
    static NfaPair star(NfaPair a) {
        Nfa s = new Nfa(), e = new Nfa();
        s.edge = Nfa.EPSILON;
        s.next = a.start;
        s.next2 = e;
        a.end.edge = Nfa.EPSILON;
        a.end.next = e;
        a.end.next2 = a.start;
        return new NfaPair(s, e);
    }

    public static void main(String[] args) {
        System.out.println("字符 a:");
        NfaPrinter.print(ch('a').start);

        Nfa.resetCounter();
        System.out.println("\nb|c:");
        NfaPrinter.print(or(ch('b'), ch('c')).start);

        Nfa.resetCounter();
        System.out.println("\n(b|c)*:");
        NfaPrinter.print(star(or(ch('b'), ch('c'))).start);

        Nfa.resetCounter();
        System.out.println("\na(b|c)*:");
        NfaPair m = cat(ch('a'), star(or(ch('b'), ch('c'))));
        m.end.accept = "MATCH";
        NfaPrinter.print(m.start);
    }
}
