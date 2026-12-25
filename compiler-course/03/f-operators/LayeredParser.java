import java.util.List;

/**
 * 写法一：每一级优先级一个方法——第 3 章六条规则（c-loops 循环版）的直接扩展。
 *
 *   原来的六条规则               扩展后
 *   expression -> term {+ term}    additive       = multiplicative { ("+"|"-") multiplicative }
 *   term -> factor {* factor}      multiplicative = cast { ("*"|"/"|"%") cast }
 *   factor -> NUM | (expression)   cast / unary / postfix / primary（在 ParserBase 里）
 *
 * 在 additive 上面再一层层往上加：shift、relational、equality、bitAnd、bitXor、bitOr、logicalAnd、logicalOr。
 * 每个方法的样子完全一样：先调下一层，再用 while 循环吃掉本层的运算符（循环 => 左结合）。
 */
public class LayeredParser extends ParserBase {
    public LayeredParser(List<Token> toks) { super(toks); }

    /** 12: logicalOr = logicalAnd { "||" logicalAnd } */
    @Override
    protected Expr logicalOr() {
        Expr left = logicalAnd();
        while (at("||")) { String op = advance().text(); left = new Binary(op, left, logicalAnd()); }
        return left;
    }

    /** 11: logicalAnd = bitOr { "&&" bitOr } */
    private Expr logicalAnd() {
        Expr left = bitOr();
        while (at("&&")) { String op = advance().text(); left = new Binary(op, left, bitOr()); }
        return left;
    }

    /** 10: bitOr = bitXor { "|" bitXor } */
    private Expr bitOr() {
        Expr left = bitXor();
        while (at("|")) { String op = advance().text(); left = new Binary(op, left, bitXor()); }
        return left;
    }

    /** 9: bitXor = bitAnd { "^" bitAnd } */
    private Expr bitXor() {
        Expr left = bitAnd();
        while (at("^")) { String op = advance().text(); left = new Binary(op, left, bitAnd()); }
        return left;
    }

    /** 8: bitAnd = equality { "&" equality } */
    private Expr bitAnd() {
        Expr left = equality();
        while (at("&")) { String op = advance().text(); left = new Binary(op, left, equality()); }
        return left;
    }

    /** 7: equality = relational { ("==" | "!=") relational } */
    private Expr equality() {
        Expr left = relational();
        while (atAny("==", "!=")) { String op = advance().text(); left = new Binary(op, left, relational()); }
        return left;
    }

    /** 6: relational = shift { ("<" | ">" | "<=" | ">=") shift } */
    private Expr relational() {
        Expr left = shift();
        while (atAny("<", ">", "<=", ">=")) { String op = advance().text(); left = new Binary(op, left, shift()); }
        return left;
    }

    /** 5: shift = additive { ("<<" | ">>") additive } */
    private Expr shift() {
        Expr left = additive();
        while (atAny("<<", ">>")) { String op = advance().text(); left = new Binary(op, left, additive()); }
        return left;
    }

    /** 4: additive = multiplicative { ("+" | "-") multiplicative }      ← 原来的 expression */
    private Expr additive() {
        Expr left = multiplicative();
        while (atAny("+", "-")) { String op = advance().text(); left = new Binary(op, left, multiplicative()); }
        return left;
    }

    /** 3: multiplicative = cast { ("*" | "/" | "%") cast }              ← 原来的 term */
    private Expr multiplicative() {
        Expr left = cast();
        while (atAny("*", "/", "%")) { String op = advance().text(); left = new Binary(op, left, cast()); }
        return left;
    }
}
