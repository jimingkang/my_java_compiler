import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 第 10 章：宏替换。
 *
 * 把规则里的 {NAME} 替换成 (宏体)。注意三点：
 *  1. 替换时加括号：D 是 a|b 时，{D}* 必须变成 (a|b)* 而不是 a|b*；
 *  2. 宏体里还可以引用别的宏，要递归展开，并检测 A->B->A 这样的循环引用；
 *  3. 双引号和方括号里的内容是普通字符，"{D}"、[{}] 不展开；反斜杠转义的 \{ 也不展开。
 *
 * 同时负责读规则段：每行是 "正则 空白 动作名"，正则在第一个不在引号/方括号里的空白处结束。
 */
public class RegularExpressionHandler {
    /** 一条词法规则 */
    public static class Rule {
        public final String regex;      // 宏展开之前
        public final String expanded;   // 宏展开之后
        public final String action;     // 匹配成功后返回的 token 名

        Rule(String regex, String expanded, String action) {
            this.regex = regex; this.expanded = expanded; this.action = action;
        }
    }

    private final MacroHandler macros;
    private final List<Rule> rules = new ArrayList<>();

    public RegularExpressionHandler(MacroHandler macros) { this.macros = macros; }

    public List<Rule> rules() { return rules; }

    /** 解析整个规则文件（两段，用 %% 分隔；没有 %% 时整个文件都当规则） */
    public static RegularExpressionHandler parseSpec(String spec) {
        MacroHandler mh = new MacroHandler();
        RegularExpressionHandler rh = new RegularExpressionHandler(mh);
        String[] lines = spec.split("\n", -1);
        boolean hasSep = false;
        for (String l : lines) if (l.strip().equals("%%")) hasSep = true;
        boolean inRules = !hasSep;
        for (String l : lines) {
            if (l.strip().equals("%%")) { inRules = true; continue; }
            if (inRules) rh.addRule(l); else mh.addDefinition(l);
        }
        return rh;
    }

    public void addRule(String line) {
        String s = line.strip();
        if (s.isEmpty() || s.startsWith("#")) return;
        int end = regexEnd(s);
        String regex = s.substring(0, end);
        String action = s.substring(end).strip();
        if (action.isEmpty()) action = "RULE" + rules.size();
        rules.add(new Rule(regex, expand(regex), action));
    }

    /** 找到正则的结束位置：第一个不在引号、方括号里，也没被转义的空白 */
    private static int regexEnd(String s) {
        boolean inQuote = false, inCcl = false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\') { i++; continue; }
            if (c == '"' && !inCcl) inQuote = !inQuote;
            else if (!inQuote && c == '[') inCcl = true;
            else if (!inQuote && c == ']') inCcl = false;
            else if (!inQuote && !inCcl && Character.isWhitespace(c)) return i;
        }
        return s.length();
    }

    public String expand(String regex) { return expand(regex, new HashSet<>()); }

    private String expand(String regex, Set<String> expanding) {
        StringBuilder out = new StringBuilder();
        boolean inQuote = false, inCcl = false;
        for (int i = 0; i < regex.length(); i++) {
            char c = regex.charAt(i);
            if (c == '\\' && i + 1 < regex.length()) {          // 转义字符原样保留
                out.append(c).append(regex.charAt(++i));
            } else if (c == '"' && !inCcl) {
                inQuote = !inQuote;
                out.append(c);
            } else if (c == '[' && !inQuote) {
                inCcl = true;
                out.append(c);
            } else if (c == ']' && !inQuote) {
                inCcl = false;
                out.append(c);
            } else if (c == '{' && !inQuote && !inCcl) {
                int close = regex.indexOf('}', i);
                if (close < 0) throw new IllegalArgumentException("missing '}' in " + regex);
                String name = regex.substring(i + 1, close);
                if (!expanding.add(name)) throw new IllegalArgumentException("recursive macro {" + name + "}");
                out.append('(').append(expand(macros.get(name), expanding)).append(')');
                expanding.remove(name);
                i = close;
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }
}
