import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/**
 * LR(1) 和 LALR(1)：自动构造状态机和 ACTION/GOTO 表，再用"状态栈"做移进-归约解析。
 *
 * 文法（不需要消除左递归，直接用最自然的写法）：
 *   S' → E          （增广：接受时归约到它）
 *   E  → E + T | T
 *   T  → T * F | F
 *   F  → n | ( E )
 *
 * 用法：java -cp out LR1 "1+2*3"          用 LALR(1) 表解析并打印每一步
 *       java -cp out LR1 --states          打印 LR(1) 和 LALR(1) 的全部状态
 *       java -cp out LR1 --ambiguous       换成有歧义的 E → E + E | E * E | n，看移进/归约冲突
 */
public class LR1 {
    // ======================= 文法 =======================
    record Prod(String lhs, List<String> rhs) {
        @Override public String toString() { return lhs + " → " + (rhs.isEmpty() ? "ε" : String.join(" ", rhs)); }
    }

    final List<Prod> prods = new ArrayList<>();
    final Set<String> nonterminals = new LinkedHashSet<>();
    final Set<String> terminals = new LinkedHashSet<>();

    void rule(String lhs, String... rhs) {
        prods.add(new Prod(lhs, List.of(rhs)));
        nonterminals.add(lhs);
    }

    void finish() {
        for (Prod p : prods) for (String s : p.rhs()) if (!nonterminals.contains(s)) terminals.add(s);
        terminals.add("$");
        computeFirst();
    }

    // FIRST（这个文法没有空产生式，所以 FIRST 只看第一个符号就够了；为通用起见仍按标准算法写）
    final Map<String, Set<String>> first = new HashMap<>();

    void computeFirst() {
        for (String t : terminals) first.put(t, Set.of(t));
        for (String a : nonterminals) first.put(a, new LinkedHashSet<>());
        boolean changed = true;
        while (changed) {
            changed = false;
            for (Prod p : prods) {
                if (p.rhs().isEmpty()) continue;
                changed |= first.get(p.lhs()).addAll(first.get(p.rhs().get(0)));
            }
        }
    }

    // ======================= LR(1) 项目 =======================
    /**
     * 项目 [A → α • β, a]：正在识别规则 A → αβ，已经读完 α（点的左边），
     * 读完 β 之后，如果下一个 token 是 a，就可以归约成 A。a 叫"向前看符号"。
     */
    record Item(int prod, int dot, String look) {
        Item advance() { return new Item(prod, dot + 1, look); }
        Core core() { return new Core(prod, dot); }
    }

    /** 去掉向前看符号的项目——LALR 按它合并状态 */
    record Core(int prod, int dot) { }

    String nextSymbol(Item it) {
        List<String> rhs = prods.get(it.prod()).rhs();
        return it.dot() < rhs.size() ? rhs.get(it.dot()) : null;
    }

    /** 闭包：点后面是非终结符 B，就把 B 的所有规则以 [B → • γ, b] 的形式加进来，b ∈ FIRST(点后面 B 之后的部分 + a) */
    Set<Item> closure(Set<Item> items) {
        Set<Item> result = new LinkedHashSet<>(items);
        List<Item> work = new ArrayList<>(items);
        while (!work.isEmpty()) {
            Item it = work.remove(work.size() - 1);
            String b = nextSymbol(it);
            if (b == null || !nonterminals.contains(b)) continue;
            List<String> rhs = prods.get(it.prod()).rhs();
            Set<String> looks = it.dot() + 1 < rhs.size() ? first.get(rhs.get(it.dot() + 1)) : Set.of(it.look());
            for (int i = 0; i < prods.size(); i++) {
                if (!prods.get(i).lhs().equals(b)) continue;
                for (String la : looks) {
                    Item n = new Item(i, 0, la);
                    if (result.add(n)) work.add(n);
                }
            }
        }
        return result;
    }

    Set<Item> gotoSet(Set<Item> state, String x) {
        Set<Item> moved = new LinkedHashSet<>();
        for (Item it : state) if (x.equals(nextSymbol(it))) moved.add(it.advance());
        return moved.isEmpty() ? moved : closure(moved);
    }

    // ======================= 状态机 =======================
    static class Automaton {
        final List<Set<Item>> states = new ArrayList<>();
        final List<Map<String, Integer>> trans = new ArrayList<>();
    }

    /** 规范 LR(1) 状态机：从 closure([S' → • E, $]) 出发，对每个符号求 goto，直到没有新状态 */
    Automaton canonical() {
        Automaton a = new Automaton();
        Map<Set<Item>, Integer> index = new HashMap<>();
        Set<Item> s0 = closure(Set.of(new Item(0, 0, "$")));
        a.states.add(s0);
        index.put(s0, 0);
        List<String> symbols = new ArrayList<>(nonterminals);
        symbols.addAll(terminals);
        for (int i = 0; i < a.states.size(); i++) {
            Map<String, Integer> t = new LinkedHashMap<>();
            for (String x : symbols) {
                Set<Item> next = gotoSet(a.states.get(i), x);
                if (next.isEmpty()) continue;
                Integer j = index.get(next);
                if (j == null) {
                    j = a.states.size();
                    a.states.add(next);
                    index.put(next, j);
                }
                t.put(x, j);
            }
            a.trans.add(t);
        }
        return a;
    }

    /** LALR(1)：把"核心"（去掉向前看符号后的项目集）相同的 LR(1) 状态合并，向前看符号取并集 */
    Automaton lalr(Automaton lr) {
        Map<Set<Core>, Integer> byCore = new LinkedHashMap<>();
        int[] newIndex = new int[lr.states.size()];
        Automaton a = new Automaton();
        for (int i = 0; i < lr.states.size(); i++) {
            Set<Core> core = new LinkedHashSet<>();
            for (Item it : lr.states.get(i)) core.add(it.core());
            Integer j = byCore.get(core);
            if (j == null) {
                j = a.states.size();
                byCore.put(core, j);
                a.states.add(new LinkedHashSet<>());
                a.trans.add(new LinkedHashMap<>());
            }
            a.states.get(j).addAll(lr.states.get(i));
            newIndex[i] = j;
        }
        for (int i = 0; i < lr.states.size(); i++)
            for (var e : lr.trans.get(i).entrySet()) a.trans.get(newIndex[i]).put(e.getKey(), newIndex[e.getValue()]);
        return a;
    }

    // ======================= ACTION / GOTO 表 =======================
    /** action：s5 = 移进并转到状态 5；r3 = 按第 3 条规则归约；acc = 接受 */
    List<Map<String, String>> actionTable(Automaton a, List<String> conflicts) {
        List<Map<String, String>> table = new ArrayList<>();
        for (int i = 0; i < a.states.size(); i++) {
            Map<String, String> row = new TreeMap<>();
            for (var e : a.trans.get(i).entrySet())
                if (terminals.contains(e.getKey())) row.put(e.getKey(), "s" + e.getValue());
            for (Item it : a.states.get(i)) {
                if (nextSymbol(it) != null) continue;                    // 点不在末尾：不能归约
                String act = it.prod() == 0 ? "acc" : "r" + it.prod();
                String old = row.put(it.look(), act);
                if (old != null && !old.equals(act)) {
                    conflicts.add("state " + i + " on '" + it.look() + "': " + old + " / " + act);
                    row.put(it.look(), old);
                }
            }
            table.add(row);
        }
        return table;
    }

    // ======================= 解析 =======================
    /** 状态栈：每次移进压入一个状态；归约时弹出 |右边| 个状态，再按 GOTO 压入左边对应的状态 */
    boolean parse(Automaton a, List<Map<String, String>> action, List<String> input) {
        List<Integer> states = new ArrayList<>(List.of(0));
        List<String> symbols = new ArrayList<>(List.of("$"));        // 只为了打印：和状态一一对应的符号
        int pos = 0, step = 1;
        System.out.printf("%-4s %-26s %-12s %s%n", "步", "符号栈（右边是栈顶）", "剩余输入", "动作");
        while (true) {
            int s = states.get(states.size() - 1);
            String tok = input.get(pos);
            String act = action.get(s).get(tok);
            String rest = String.join("", input.subList(pos, input.size()));
            String stackText = String.join(" ", symbols);
            if (act == null) {
                System.out.printf("%-4d %-26s %-12s 错误：状态 %d 遇到 %s 没有动作%n", step, stackText, rest, s, tok);
                return false;
            }
            if (act.equals("acc")) {
                System.out.printf("%-4d %-26s %-12s 接受%n", step, stackText, rest);
                return true;
            }
            if (act.startsWith("s")) {
                states.add(Integer.parseInt(act.substring(1)));
                symbols.add(tok);
                pos++;
                System.out.printf("%-4d %-26s %-12s 移进 %s%n", step++, stackText, rest, tok);
            } else {
                Prod p = prods.get(Integer.parseInt(act.substring(1)));
                for (int k = 0; k < p.rhs().size(); k++) {
                    states.remove(states.size() - 1);
                    symbols.remove(symbols.size() - 1);
                }
                int top = states.get(states.size() - 1);
                states.add(a.trans.get(top).get(p.lhs()));             // GOTO
                symbols.add(p.lhs());
                System.out.printf("%-4d %-26s %-12s 看到 %s，归约 %s%n", step++, stackText, rest, tok, p);
            }
        }
    }

    String showItems(Set<Item> state) {
        // 同一个核心的多个向前看符号合并显示：[F → n •, +/*/$]
        Map<Core, Set<String>> m = new LinkedHashMap<>();
        for (Item it : state) m.computeIfAbsent(it.core(), k -> new LinkedHashSet<>()).add(it.look());
        StringBuilder sb = new StringBuilder();
        for (var e : m.entrySet()) {
            Prod p = prods.get(e.getKey().prod());
            List<String> parts = new ArrayList<>(p.rhs());
            parts.add(e.getKey().dot(), "•");
            sb.append("    [").append(p.lhs()).append(" → ").append(String.join(" ", parts))
              .append(", ").append(String.join("/", e.getValue())).append("]\n");
        }
        return sb.toString();
    }

    public static void main(String[] args) {
        LR1 g = new LR1();
        g.rule("S'", "E");
        if (args.length > 0 && args[0].equals("--ambiguous")) {
            g.rule("E", "E", "+", "E"); g.rule("E", "E", "*", "E"); g.rule("E", "n");
            g.finish();
            List<String> conflicts = new ArrayList<>();
            Automaton la = g.lalr(g.canonical());
            g.actionTable(la, conflicts);
            for (int i = 0; i < g.prods.size(); i++) System.out.println("规则 " + i + "：" + g.prods.get(i));
            System.out.println("有歧义的文法，LALR(1) 冲突：");
            conflicts.forEach(c -> System.out.println("  " + c));
            return;
        }
        g.rule("E", "E", "+", "T"); g.rule("E", "T");
        g.rule("T", "T", "*", "F"); g.rule("T", "F");
        g.rule("F", "n"); g.rule("F", "(", "E", ")");
        g.finish();

        Automaton lr = g.canonical();
        Automaton la = g.lalr(lr);
        List<String> c1 = new ArrayList<>(), c2 = new ArrayList<>();
        g.actionTable(lr, c1);
        List<Map<String, String>> action = g.actionTable(la, c2);
        System.out.println("规范 LR(1) 状态数：" + lr.states.size() + "，冲突：" + (c1.isEmpty() ? "无" : c1));
        System.out.println("LALR(1)   状态数：" + la.states.size() + "，冲突：" + (c2.isEmpty() ? "无" : c2));

        if (args.length > 0 && args[0].equals("--states")) {
            System.out.println("\n===== LR(1) 状态 =====");
            for (int i = 0; i < lr.states.size(); i++) System.out.print("I" + i + "  " + lr.trans.get(i) + "\n" + g.showItems(lr.states.get(i)));
            System.out.println("\n===== LALR(1) 状态 =====");
            for (int i = 0; i < la.states.size(); i++) System.out.print("I" + i + "  " + la.trans.get(i) + "\n" + g.showItems(la.states.get(i)));
            return;
        }
        System.out.println("\nLALR(1) ACTION 表（s=移进并转到该状态，r=按第几条规则归约，acc=接受）：");
        for (int i = 0; i < g.prods.size(); i++) System.out.println("  规则 " + i + "：" + g.prods.get(i));
        for (int i = 0; i < action.size(); i++) System.out.println("  状态 " + i + "：" + action.get(i) + "   GOTO " + gotoPart(g, la, i));

        String src = args.length > 0 ? args[0] : "1+2*3";
        System.out.println("\n解析 " + src + "：");
        System.out.println(g.parse(la, action, LL1.tokens(src)) ? "合法" : "不合法");
    }

    static Map<String, Integer> gotoPart(LR1 g, Automaton a, int i) {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (var e : a.trans.get(i).entrySet()) if (g.nonterminals.contains(e.getKey())) m.put(e.getKey(), e.getValue());
        return m;
    }

    @Override public int hashCode() { return Objects.hash(prods); }
}
