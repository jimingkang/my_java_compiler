import java.util.BitSet;
import java.util.List;

/**
 * 第 13–15 章：Thompson 构造——用递归下降分析正则表达式，同时拼出 NFA。
 *
 * 正则表达式的文法（每个非终结符一个方法，返回一个 NfaPair）：
 *
 *   machine  -> rule rule ...                 多条规则用 ε 边并联（第 15 章）
 *   rule     -> expr                           出口节点标记为接受状态
 *   expr     -> cat_expr ( '|' cat_expr )*     或   （第 15 章）
 *   cat_expr -> factor factor*                 连接 （第 14 章）
 *   factor   -> term ( '*' | '+' | '?' )?      闭包 （第 14 章）
 *   term     -> 'c' | '.' | '[' ccl ']' | '[^' ccl ']' | '(' expr ')'
 *                                              单字符、任意字符、字符集（第 13 章）
 *
 * 各种构造（s/e 是片段的入口/出口，-->c 表示读字符 c，-->ε 表示空转移）：
 *
 *   字符 c :    s --c--> e
 *   字符集  :    s --[set]--> e
 *   ab     :    a.end 与 b.start 合并（把 b.start 的内容复制进 a.end）
 *   a|b    :    s --ε--> a.start, s --ε--> b.start, a.end --ε--> e, b.end --ε--> e
 *   a*     :    s --ε--> a.start, s --ε--> e, a.end --ε--> a.start, a.end --ε--> e
 *   a+     :    同 a*，但没有 s --ε--> e
 *   a?     :    同 a*，但没有 a.end --ε--> a.start
 */
public class NfaMachineConstructor {
    private final RegLexer lexer;

    public NfaMachineConstructor(String regex) { this.lexer = new RegLexer(regex); }

    /** 把一组规则构造成一台大 NFA：新的入口用 ε 边连向每条规则的入口 */
    public static Nfa buildMachine(List<RegularExpressionHandler.Rule> rules) {
        Nfa start = null, prev = null;
        for (int i = 0; i < rules.size(); i++) {
            RegularExpressionHandler.Rule r = rules.get(i);
            NfaPair p = new NfaMachineConstructor(r.expanded).rule(r.action, i);
            Nfa link = new Nfa();
            link.edge = Nfa.EPSILON;
            link.next = p.start;
            if (start == null) start = link; else prev.next2 = link;
            prev = link;
        }
        return start;
    }

    /** rule -> expr ；出口标记为接受状态 */
    public NfaPair rule(String action, int index) {
        NfaPair p = expr();
        if (!lexer.match(RegLexer.Token.EOS)) error("unexpected " + lexer.token());
        p.end.accept = action;
        p.end.ruleIndex = index;
        return p;
    }

    /** expr -> cat_expr ( '|' cat_expr )* */
    private NfaPair expr() {
        NfaPair left = catExpr();
        while (lexer.match(RegLexer.Token.OR)) {
            lexer.advance();
            NfaPair right = catExpr();

            Nfa start = new Nfa();
            start.edge = Nfa.EPSILON;
            start.next = left.start;
            start.next2 = right.start;

            Nfa end = new Nfa();
            left.end.edge = Nfa.EPSILON;
            left.end.next = end;
            right.end.edge = Nfa.EPSILON;
            right.end.next = end;

            left = new NfaPair(start, end);
        }
        return left;
    }

    /** cat_expr -> factor factor* */
    private NfaPair catExpr() {
        if (!firstInCat()) error("expression expected");
        NfaPair left = factor();
        while (firstInCat()) {
            NfaPair right = factor();
            // 把 right.start 并入 left.end：省掉一个节点和一条 ε 边
            left.end.edge = right.start.edge;
            left.end.inputSet = right.start.inputSet;
            left.end.next = right.start.next;
            left.end.next2 = right.start.next2;
            if (right.end == right.start) right.end = left.end;
            left.end = right.end;
        }
        return left;
    }

    /** 当前 token 能否作为 cat_expr 中一个 factor 的开头 */
    private boolean firstInCat() {
        switch (lexer.token()) {
            case CLOSE_PAREN:
            case AT_EOL:
            case OR:
            case EOS:
                return false;
            case CLOSURE:
            case PLUS_CLOSE:
            case OPTIONAL:
                error("'" + (char) lexer.lexeme() + "' must follow an expression");
                return false;
            case CCL_END:
                error("unmatched ']'");
                return false;
            case AT_BOL:
                error("'^' is only allowed at the start of a rule (not supported here)");
                return false;
            default:
                return true;
        }
    }

    /** factor -> term ( '*' | '+' | '?' )? */
    private NfaPair factor() {
        NfaPair p = term();
        RegLexer.Token t = lexer.token();
        if (t != RegLexer.Token.CLOSURE && t != RegLexer.Token.PLUS_CLOSE && t != RegLexer.Token.OPTIONAL) return p;

        Nfa start = new Nfa();
        Nfa end = new Nfa();
        start.edge = Nfa.EPSILON;
        start.next = p.start;
        p.end.edge = Nfa.EPSILON;
        p.end.next = end;

        if (t != RegLexer.Token.PLUS_CLOSE) start.next2 = end;          // * 和 ? 可以一次都不匹配
        if (t != RegLexer.Token.OPTIONAL) p.end.next2 = p.start;        // * 和 + 可以重复
        lexer.advance();
        return new NfaPair(start, end);
    }

    /** term -> 'c' | '.' | '[' ccl ']' | '[^' ccl ']' | '(' expr ')' */
    private NfaPair term() {
        if (lexer.match(RegLexer.Token.OPEN_PAREN)) {
            lexer.advance();
            NfaPair p = expr();
            if (!lexer.match(RegLexer.Token.CLOSE_PAREN)) error("missing ')'");
            lexer.advance();
            return p;
        }

        Nfa start = new Nfa();
        Nfa end = new Nfa();
        start.next = end;

        if (lexer.match(RegLexer.Token.ANY)) {
            BitSet set = new BitSet(Nfa.ASCII);
            set.set(0, Nfa.ASCII);
            set.clear('\n');                    // . 不匹配换行
            start.setCcl(set);
            lexer.advance();
        } else if (lexer.match(RegLexer.Token.CCL_START)) {
            lexer.advance();
            boolean negate = false;
            if (lexer.match(RegLexer.Token.AT_BOL)) { negate = true; lexer.advance(); }
            BitSet set = new BitSet(Nfa.ASCII);
            ccl(set);
            if (negate) {
                set.flip(0, Nfa.ASCII);
                set.clear('\n');
            }
            start.setCcl(set);
            if (!lexer.match(RegLexer.Token.CCL_END)) error("missing ']'");
            lexer.advance();
        } else {
            start.edge = lexer.lexeme();        // 普通字符（包括 DASH 等在这里当字符用）
            lexer.advance();
        }
        return new NfaPair(start, end);
    }

    /** 方括号里的内容：单个字符或 a-z 这样的区间 */
    private void ccl(BitSet set) {
        while (!lexer.match(RegLexer.Token.CCL_END)) {
            if (lexer.match(RegLexer.Token.EOS)) error("missing ']'");
            int first = lexer.lexeme();
            lexer.advance();
            if (lexer.match(RegLexer.Token.DASH)) {
                lexer.advance();
                if (lexer.match(RegLexer.Token.CCL_END)) {     // [a-] 里最后的 - 当普通字符
                    set.set(first);
                    set.set('-');
                    break;
                }
                int last = lexer.lexeme();
                lexer.advance();
                if (first > last) error("bad range " + (char) first + "-" + (char) last);
                set.set(first, last + 1);
            } else {
                set.set(first);
            }
        }
    }

    private void error(String msg) {
        throw new IllegalArgumentException(msg + " at position " + lexer.position() + " in /" + lexer.source() + "/");
    }
}
