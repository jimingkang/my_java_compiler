import java.util.BitSet;

/**
 * 第 14 章：在简单 NFA（第 13 章）的基础上构造更复杂的 NFA：连接与闭包 * + ?。
 * 或 | 和括号 ( ) 留到第 15 章。
 *
 * 正则表达式的文法（每个非终结符一个方法，返回一个 NfaPair）：
 *
 *   machine  -> rule rule ...                 多条规则用 ε 边并联（第 15 章）
 *   rule     -> expr                           出口节点标记为接受状态
 *   expr     -> cat_expr ( '|' cat_expr )*     或   （第 15 章）
 *   cat_expr -> factor factor*                 连接 （第 14 章）
 *   factor   -> term ( '*' | '+' | '?' )?      闭包 （第 14 章）
 *   term     -> 'c' | '.' | '[' ccl ']' | '[^' ccl ']'          （本章没有 '(' expr ')'）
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

    /** rule -> cat_expr ；出口标记为接受状态（本章还没有 |，所以 expr 就是 cat_expr） */
    public NfaPair rule(String action, int index) {
        NfaPair p = catExpr();
        if (lexer.match(RegLexer.Token.OR)) error("'|' is implemented in chapter 15");
        if (!lexer.match(RegLexer.Token.EOS)) error("unexpected " + lexer.token());
        p.end.accept = action;
        p.end.ruleIndex = index;
        return p;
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
        if (lexer.match(RegLexer.Token.OPEN_PAREN) || lexer.match(RegLexer.Token.OR))
            error("'(' and '|' are implemented in chapter 15");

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
