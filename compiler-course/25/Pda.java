import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Set;

/**
 * 压栈式有限状态自动机（PDA）= 有限状态机 + 一个栈。
 *
 * 每条转移规则读：当前状态、下一个输入字符（也可以不读，记作 ε）、栈顶符号；
 * 做：换到新状态，弹出栈顶，再压入一串符号（串的第一个字符成为新的栈顶；空串就是只弹不压）。
 *
 * 和 DFA 比，多出来的只有"看栈顶、改栈顶"这一件事，但这个栈没有上限，
 * 所以它能记住任意多层括号——DFA 的状态数有限，做不到。
 *
 * 这里实现的是确定的 PDA：任何时刻最多只有一条规则能用。
 * 接受条件：输入读完，并且停在接受状态。
 */
public class Pda {
    public static final char EPS = 0;          // 不读输入的转移
    public static final char BOTTOM = 'Z';     // 栈底符号

    /** (state, input, top) → (next, push) */
    record Rule(String state, char input, char top, String next, String push) {
        @Override public String toString() {
            return "(" + state + ", " + (input == EPS ? "ε" : String.valueOf(input)) + ", " + top + ") → ("
                    + next + ", " + (push.isEmpty() ? "弹出" : "压 " + push) + ")";
        }
    }

    final String name;
    final String start;
    final Set<String> accepting;
    final List<Rule> rules = new ArrayList<>();

    Pda(String name, String start, Set<String> accepting) {
        this.name = name;
        this.start = start;
        this.accepting = accepting;
    }

    Pda rule(String state, char input, char top, String next, String push) {
        rules.add(new Rule(state, input, top, next, push));
        return this;
    }

    Rule find(String state, Character input, char top) {
        for (Rule r : rules)
            if (r.state.equals(state) && r.top == top && (r.input == EPS || (input != null && r.input == input))) return r;
        return null;
    }

    boolean run(String input, boolean trace) {
        Deque<Character> stack = new ArrayDeque<>();
        stack.push(BOTTOM);
        String state = start;
        int pos = 0, step = 1;
        if (trace) System.out.printf("  %-4s %-6s %-12s %-12s %s%n", "步", "状态", "剩余输入", "栈(左=栈顶)", "用的规则");
        while (true) {
            Character c = pos < input.length() ? input.charAt(pos) : null;
            Rule r = stack.isEmpty() ? null : find(state, c, stack.peek());
            String rest = input.substring(pos).isEmpty() ? "(读完)" : input.substring(pos);
            String st = stackText(stack);
            if (r == null) {
                boolean ok = c == null && accepting.contains(state);
                if (trace) System.out.printf("  %-4d %-6s %-12s %-12s %s%n", step, state, rest, st,
                        ok ? "停在接受状态，输入读完：接受" : "没有规则可用：拒绝");
                return ok;
            }
            if (trace) System.out.printf("  %-4d %-6s %-12s %-12s %s%n", step++, state, rest, st, r);
            stack.pop();
            for (int i = r.push.length() - 1; i >= 0; i--) stack.push(r.push.charAt(i));
            if (r.input != EPS) pos++;
            state = r.next;
        }
    }

    static String stackText(Deque<Character> stack) {
        StringBuilder sb = new StringBuilder();
        for (char ch : stack) sb.append(ch);
        return sb.isEmpty() ? "(空)" : sb.toString();
    }

    void printRules() {
        System.out.println(name + "，开始状态 " + start + "，接受状态 " + accepting + "：");
        for (Rule r : rules) System.out.println("  " + r);
    }
}
