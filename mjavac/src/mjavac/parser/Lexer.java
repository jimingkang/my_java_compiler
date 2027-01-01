package mjavac.parser;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import mjavac.Log.SyntaxError;
import mjavac.Source;

/** 词法分析：字符 → token。只认单词，不关心顺序。 */
public class Lexer {
    static final Set<String> KEYWORDS = Set.of(
            "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class", "const",
            "continue", "default", "do", "double", "else", "enum", "extends", "final", "finally", "float",
            "for", "goto", "if", "implements", "import", "instanceof", "int", "interface", "long", "native",
            "new", "package", "private", "protected", "public", "return", "short", "static", "strictfp",
            "super", "switch", "synchronized", "this", "throw", "throws", "transient", "try", "void",
            "volatile", "while", "true", "false", "null");

    /** 长的排前面：最长匹配，">>>=" 不能被切成 ">" ">" ">=" */
    static final String[] OPERATORS = {
            ">>>=", "<<=", ">>=", ">>>", "...", "->", "::", "++", "--", "&&", "||", "==", "!=", "<=", ">=",
            "+=", "-=", "*=", "/=", "%=", "&=", "|=", "^=", "<<", ">>",
            "+", "-", "*", "/", "%", "=", "<", ">", "!", "~", "&", "|", "^", "?", ":",
            "(", ")", "{", "}", "[", "]", ";", ",", ".", "@" };

    private final String src;
    private int pos = 0;

    public Lexer(Source source) { this.src = source.text(); }

    public List<Token> tokens() {
        List<Token> out = new ArrayList<>();
        while (true) {
            Token t = next();
            out.add(t);
            if (t.kind() == Token.Kind.EOF) return out;
        }
    }

    private char at(int i) { return i < src.length() ? src.charAt(i) : '\0'; }

    private Token next() {
        skipBlanks();
        int start = pos;
        if (pos >= src.length()) return new Token(Token.Kind.EOF, "", null, pos);
        char c = at(pos);
        if (Character.isJavaIdentifierStart(c)) {
            while (pos < src.length() && Character.isJavaIdentifierPart(at(pos))) pos++;
            String word = src.substring(start, pos);
            return new Token(KEYWORDS.contains(word) ? Token.Kind.KEYWORD : Token.Kind.IDENT, word, null, start);
        }
        if (isDigit(c) || c == '.' && isDigit(at(pos + 1))) return number();
        if (c == '"') return string();
        if (c == '\'') return character();
        for (String op : OPERATORS) {
            if (src.startsWith(op, pos)) {
                pos += op.length();
                return new Token(Token.Kind.OP, op, null, start);
            }
        }
        throw new SyntaxError(pos, "illegal character: '" + c + "'");
    }

    private void skipBlanks() {
        while (pos < src.length()) {
            if (Character.isWhitespace(at(pos))) {
                pos++;
            } else if (src.startsWith("//", pos)) {
                while (pos < src.length() && at(pos) != '\n') pos++;
            } else if (src.startsWith("/*", pos)) {
                int end = src.indexOf("*/", pos + 2);
                if (end < 0) throw new SyntaxError(pos, "unclosed comment");
                pos = end + 2;
            } else {
                return;
            }
        }
    }

    private static boolean isDigit(char c) { return c >= '0' && c <= '9'; }

    private Token number() {
        int start = pos;
        int radix = 10;
        if (at(pos) == '0' && (at(pos + 1) == 'x' || at(pos + 1) == 'X')) { radix = 16; pos += 2; }
        else if (at(pos) == '0' && (at(pos + 1) == 'b' || at(pos + 1) == 'B')) { radix = 2; pos += 2; }
        int digits = pos;
        boolean floating = false;
        while (Character.digit(at(pos), radix == 2 ? 10 : radix) >= 0 || at(pos) == '_') pos++;
        if (radix == 10) {
            if (at(pos) == '.' && isDigit(at(pos + 1)) || at(pos) == '.' && !Character.isJavaIdentifierStart(at(pos + 1)) && at(pos + 1) != '.') {
                floating = true;
                pos++;
                while (isDigit(at(pos)) || at(pos) == '_') pos++;
            }
            if (at(pos) == 'e' || at(pos) == 'E') {
                floating = true;
                pos++;
                if (at(pos) == '+' || at(pos) == '-') pos++;
                while (isDigit(at(pos))) pos++;
            }
        }
        String body = src.substring(digits, pos).replace("_", "");
        char suffix = Character.toLowerCase(at(pos));
        Object value;
        try {
            if (radix == 10 && (floating || suffix == 'f' || suffix == 'd')) {
                if (suffix == 'f' || suffix == 'd') pos++;
                if (suffix == 'f') value = Float.parseFloat(body);
                else value = Double.parseDouble(body);
            } else {
                if (radix == 10 && body.length() > 1 && body.charAt(0) == '0') { radix = 8; body = body.substring(1); }
                if (suffix == 'l') {
                    pos++;
                    // 9223372036854775808L 只能跟在负号后面，由 Parser 处理
                    if (radix == 10 && body.equals("9223372036854775808")) value = Long.MIN_VALUE;
                    else value = radix == 10 ? Long.parseLong(body) : Long.parseUnsignedLong(body, radix);
                } else if (radix == 10 && body.equals("2147483648")) {
                    value = Integer.MIN_VALUE;
                } else {
                    value = radix == 10 ? Integer.parseInt(body) : Integer.parseUnsignedInt(body, radix);
                }
            }
        } catch (NumberFormatException e) {
            throw new SyntaxError(start, "integer number too large");
        }
        if (Character.isJavaIdentifierPart(at(pos)) && pos < src.length()) throw new SyntaxError(start, "malformed number");
        return new Token(Token.Kind.LITERAL, src.substring(start, pos), value, start);
    }

    private Token string() {
        int start = pos++;
        if (src.startsWith("\"\"", pos)) {
            if (at(pos + 2) == '\n') throw new SyntaxError(start, "text blocks are not supported");
        }
        StringBuilder sb = new StringBuilder();
        while (at(pos) != '"') {
            if (pos >= src.length() || at(pos) == '\n') throw new SyntaxError(start, "unclosed string literal");
            sb.append(charOrEscape());
        }
        pos++;
        return new Token(Token.Kind.LITERAL, src.substring(start, pos), sb.toString(), start);
    }

    private Token character() {
        int start = pos++;
        if (at(pos) == '\'' || at(pos) == '\n') throw new SyntaxError(start, "empty character literal");
        char c = charOrEscape();
        if (at(pos) != '\'') throw new SyntaxError(start, "unclosed character literal");
        pos++;
        return new Token(Token.Kind.LITERAL, src.substring(start, pos), c, start);
    }

    private char charOrEscape() {
        char c = at(pos++);
        if (c != '\\') return c;
        char e = at(pos++);
        switch (e) {
            case 'n': return '\n';
            case 't': return '\t';
            case 'r': return '\r';
            case 'b': return '\b';
            case 'f': return '\f';
            case 's': return ' ';
            case '\\': case '\'': case '"': return e;
            case 'u':
                while (at(pos) == 'u') pos++;
                try {
                    char u = (char) Integer.parseInt(src.substring(pos, Math.min(pos + 4, src.length())), 16);
                    pos += 4;
                    return u;
                } catch (NumberFormatException x) {
                    throw new SyntaxError(pos, "illegal unicode escape");
                }
            default:
                if (e >= '0' && e <= '7') {
                    int v = e - '0';
                    int max = e <= '3' ? 2 : 1;
                    while (max-- > 0 && at(pos) >= '0' && at(pos) <= '7') v = v * 8 + (at(pos++) - '0');
                    return (char) v;
                }
                throw new SyntaxError(pos - 2, "illegal escape character");
        }
    }
}
