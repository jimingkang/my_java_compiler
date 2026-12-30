import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * LR(1) 状态机的压缩：把"核心"相同的状态合并成一个，向前看符号取并集，得到 LALR(1)。
 *
 * 核心 = 去掉向前看符号后的项目集，也就是 LR(0) 项目集。所以合并后的状态数和 LR(0) 一样少，
 * 而大多数情况下冲突和 LR(1) 一样少。yacc / Bison 默认生成的就是 LALR(1)。
 *
 * 合并后转移不会打架：核心相同的两个状态，读同一个符号到达的状态核心也相同，合并后还是同一个。
 */
public class Lalr {
    public final Lr1Automaton automaton;
    /** mapping[i] = LR(1) 的第 i 个状态被合并到了 LALR 的第几个状态 */
    public final int[] mapping;

    public Lalr(Lr1Automaton lr) {
        Lr1Automaton a = new Lr1Automaton(lr.g, lr.first, true);
        Map<Set<Lr1Automaton.Core>, Integer> byCore = new LinkedHashMap<>();
        int[] newIndex = new int[lr.states.size()];
        for (int i = 0; i < lr.states.size(); i++) {
            Set<Lr1Automaton.Core> core = new LinkedHashSet<>();
            for (Lr1Automaton.Item it : lr.states.get(i)) core.add(it.core());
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
            for (var e : lr.trans.get(i).entrySet())
                a.trans.get(newIndex[i]).put(e.getKey(), newIndex[e.getValue()]);
        automaton = a;
        mapping = newIndex;
    }
}
