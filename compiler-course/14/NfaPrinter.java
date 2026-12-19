import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 从入口开始遍历整个 NFA，按状态编号打印每条边。 */
public class NfaPrinter {
    public static List<Nfa> collect(Nfa start) {
        List<Nfa> all = new ArrayList<>();
        Set<Nfa> seen = new HashSet<>();
        Deque<Nfa> work = new ArrayDeque<>();
        work.push(start);
        while (!work.isEmpty()) {
            Nfa n = work.pop();
            if (!seen.add(n)) continue;
            all.add(n);
            if (n.next != null) work.push(n.next);
            if (n.next2 != null) work.push(n.next2);
        }
        all.sort(Comparator.comparingInt(n -> n.state));
        return all;
    }

    public static void print(Nfa start) {
        System.out.println("  start = " + start.state);
        for (Nfa n : collect(start)) {
            StringBuilder sb = new StringBuilder(String.format("  %3d", n.state));
            if (n.next != null) sb.append("  --").append(n.edgeLabel()).append("--> ").append(n.next.state);
            if (n.next2 != null) sb.append("  --ε--> ").append(n.next2.state);
            if (n.isAccepting()) sb.append("  [accept ").append(n.accept).append("]");
            System.out.println(sb);
        }
    }
}
