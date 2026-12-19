import java.util.BitSet;

/**
 * 第 13 章：由简单到复杂构建 NFA——本章只实现最简单的 term：
 * 单个字符、. 任意字符、[...] 字符集、[^...] 取反字符集。
 * 连接和闭包在第 14 章，或和括号在第 15 章。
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

    /** rule -> term ；本章一条规则只能是一个 term */
    public NfaPair rule(String action, int index) {
        if (lexer.match(RegLexer.Token.EOS)) error("expression expected");
        if (lexer.match(RegLexer.Token.CLOSURE) || lexer.match(RegLexer.Token.PLUS_CLOSE) || lexer.match(RegLexer.Token.OPTIONAL))
            error("'*' '+' '?' are implemented in chapter 14");
        NfaPair p = term();
        if (lexer.match(RegLexer.Token.CLOSURE) || lexer.match(RegLexer.Token.PLUS_CLOSE) || lexer.match(RegLexer.Token.OPTIONAL))
            error("'*' '+' '?' are implemented in chapter 14");
        if (!lexer.match(RegLexer.Token.EOS)) error("only one term per rule in chapter 13, concatenation is chapter 14");
        if (!lexer.match(RegLexer.Token.EOS)) error("unexpected " + lexer.token());
        p.end.accept = action;
        p.end.ruleIndex = index;
        return p;
    }

    /** term -> 'c' | '.' | '[' ccl ']' | '[^' ccl ']' | '(' expr ')' */
    private NfaPair term() {
        if (lexer.match(RegLexer.Token.OPEN_PAREN) || lexer.match(RegLexer.Token.OR))
            error("'(' and '|' are implemented in chapter 15");
        if (lexer.match(RegLexer.Token.CCL_END)) error("unmatched ']'");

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
