import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * LL(1)：自动计算 FIRST、FOLLOW，造解析表，再用"一个显式栈 + 一张表"做自顶向下解析。
 *
 * 文法（已消除左递归，就是第 3 章的六条规则去掉 statements）：
 *   E  → T E'
 *   E' → + T E' | 空
 *   T  → F T'
 *   T' → * F T' | 空
 *   F  → n | ( E )
 *
 * 用法：java -cp out LL1 "1+2*3"
 *       java -cp out LL1 --left-recursive      试试左递归文法：造表时报冲突
 */
public class LL1 {
    static final String EMPTY = "ε";
    final Map<String, List<List<String>>> g = new LinkedHashMap<>();
    final Map<String, Set<String>> first = new LinkedHashMap<>();
    final Map<String, Set<String>> follow = new LinkedHashMap<>();
    final Map<String, Map<String, List<String>>> table = new LinkedHashMap<>();
    final String start;

    LL1(String start) { this.start = start; }

    void rule(String lhs, String... rhs) {
        g.computeIfAbsent(lhs, k -> new ArrayList<>()).add(List.of(rhs));
    }

    boolean isNonterminal(String s) { return g.containsKey(s); }

    /** 一串符号的 FIRST：前面的符号能为空，才继续看后一个 */
    Set<String> firstOf(List<String> symbols) {
        Set<String> result = new LinkedHashSet<>();
        for (String s : symbols) {
            if (!isNonterminal(s)) { result.add(s); return result; }
            Set<String> f = first.get(s);
            for (String t : f) if (!t.equals(EMPTY)) result.add(t);
            if (!f.contains(EMPTY)) return result;
        }
        result.add(EMPTY);                    // 全都能为空（包括空串本身）
        return result;
    }

    /** FIRST(A)：A 推导出的串可能以哪些 token 开头。反复计算直到不再变化（不动点） */
    void computeFirst() {
        for (String a : g.keySet()) first.put(a, new LinkedHashSet<>());
        boolean changed = true;
        while (changed) {
            changed = false;
            for (String a : g.keySet())
                for (List<String> rhs : g.get(a))
                    changed |= first.get(a).addAll(firstOf(rhs));
        }
    }

    /** FOLLOW(A)：在合法的句子里，紧跟在 A 后面的可能是哪些 token */
    void computeFollow() {
        for (String a : g.keySet()) follow.put(a, new LinkedHashSet<>());
        follow.get(start).add("$");
        boolean changed = true;
        while (changed) {
            changed = false;
            for (String a : g.keySet())
                for (List<String> rhs : g.get(a))
                    for (int i = 0; i < rhs.size(); i++) {
                        String b = rhs.get(i);
                        if (!isNonterminal(b)) continue;
                        Set<String> next = firstOf(rhs.subList(i + 1, rhs.size()));
                        boolean canEnd = next.remove(EMPTY);
                        changed |= follow.get(b).addAll(next);                       // B 后面那串的开头
                        if (canEnd) changed |= follow.get(b).addAll(follow.get(a));  // B 在末尾：A 后面跟什么，B 后面就跟什么
                    }
        }
    }

    /** 表格 [A, t] = 看到 t 时 A 该展开成哪个右边。同一格填两次 => 不是 LL(1) */
    void buildTable() {
        for (String a : g.keySet()) {
            table.put(a, new LinkedHashMap<>());
            for (List<String> rhs : g.get(a)) {
                Set<String> cols = firstOf(rhs);
                if (cols.remove(EMPTY)) cols.addAll(follow.get(a));
                for (String t : cols) {
                    List<String> old = table.get(a).put(t, rhs);
                    if (old != null)
                        throw new IllegalStateException("not LL(1): conflict at [" + a + ", " + t + "]: "
                                + show(old) + " vs " + show(rhs));
                }
            }
        }
    }

    static String show(List<String> rhs) { return rhs.isEmpty() ? EMPTY : String.join(" ", rhs); }

    /** 把 "1+2*3" 变成 [n, +, n, *, n, $] */
    static List<String> tokens(String src) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < src.length(); i++) {
            char c = src.charAt(i);
            if (Character.isWhitespace(c)) continue;
            if (Character.isDigit(c)) {
                while (i + 1 < src.length() && Character.isDigit(src.charAt(i + 1))) i++;
                out.add("n");
            } else {
                out.add(String.valueOf(c));
            }
        }
        out.add("$");
        return out;
    }

    /** 表驱动解析：栈里放"还没匹配的符号"，栈顶是非终结符就查表展开，是 token 就匹配 */
    boolean parse(List<String> input) {
        Deque<String> stack = new ArrayDeque<>();
        stack.push("$");
        stack.push(start);
        int pos = 0, step = 1;
        System.out.printf("%-4s %-22s %-12s %s%n", "步", "栈（左边是栈顶）", "剩余输入", "动作");
        while (true) {
            String top = stack.peek();
            String tok = input.get(pos);
            String stackText = String.join(" ", stack);
            String rest = String.join("", input.subList(pos, input.size()));
            String action;
            boolean done = false, ok = false;
            if (top.equals("$") && tok.equals("$")) {
                action = "两边都是 $，接受";
                done = ok = true;
            } else if (!isNonterminal(top)) {
                if (top.equals(tok)) {
                    stack.pop();
                    pos++;
                    action = "匹配 " + tok;
                } else {
                    action = "错误：期望 " + top + "，实际是 " + tok;
                    done = true;
                }
            } else {
                List<String> rhs = table.get(top).get(tok);
                if (rhs == null) {
                    action = "错误：表格 [" + top + ", " + tok + "] 是空的";
                    done = true;
                } else {
                    stack.pop();
                    for (int i = rhs.size() - 1; i >= 0; i--) stack.push(rhs.get(i));   // 右边倒着压，第一个符号在栈顶
                    action = "查 [" + top + ", " + tok + "]：" + top + " → " + show(rhs);
                }
            }
            System.out.printf("%-4d %-22s %-12s %s%n", step++, stackText, rest, action);
            if (done) return ok;
        }
    }

    void printSets() {
        System.out.println("FIRST:");
        first.forEach((a, s) -> System.out.println("  " + a + " = " + s));
        System.out.println("FOLLOW:");
        follow.forEach((a, s) -> System.out.println("  " + a + " = " + s));
        System.out.println("解析表（行是栈顶的非终结符，列是下一个 token）:");
        List<String> cols = List.of("n", "+", "*", "(", ")", "$");
        StringBuilder head = new StringBuilder(String.format("  %-4s", ""));
        for (String c : cols) head.append(String.format("%-12s", c));
        System.out.println(head);
        table.forEach((a, row) -> {
            StringBuilder sb = new StringBuilder(String.format("  %-4s", a));
            for (String c : cols) sb.append(String.format("%-12s", row.containsKey(c) ? a + "→" + show(row.get(c)) : ""));
            System.out.println(sb);
        });
    }

    public static void main(String[] args) {
        LL1 p = new LL1("E");
        if (args.length > 0 && args[0].equals("--left-recursive")) {
            p.rule("E", "E", "+", "T"); p.rule("E", "T");
            p.rule("T", "T", "*", "F"); p.rule("T", "F");
            p.rule("F", "n"); p.rule("F", "(", "E", ")");
            p.computeFirst();
            p.computeFollow();
            try {
                p.buildTable();
            } catch (IllegalStateException e) {
                System.out.println("左递归文法造表失败：" + e.getMessage());
            }
            return;
        }
        p.rule("E", "T", "E'");
        p.rule("E'", "+", "T", "E'"); p.rule("E'");
        p.rule("T", "F", "T'");
        p.rule("T'", "*", "F", "T'"); p.rule("T'");
        p.rule("F", "n"); p.rule("F", "(", "E", ")");
        p.computeFirst();
        p.computeFollow();
        p.buildTable();
        p.printSets();
        String src = args.length > 0 ? args[0] : "1+2*3";
        System.out.println("\n解析 " + src + "：");
        System.out.println(p.parse(tokens(src)) ? "合法" : "不合法");
    }
}
