import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 第 9 章：正则表达式输入预处理——解析宏定义。
 *
 * 规则文件分两段，用一行 %% 隔开（和 lex 一样）：
 *
 *   D     [0-9]              <- 宏定义：名字 + 空白 + 正则
 *   L     [a-zA-Z_]
 *   %%
 *   {L}({L}|{D})*   ID       <- 规则：正则 + 空白 + 动作名
 *
 * 这个类负责第一段：把每行宏定义读进一张 名字 -> 正则 的表。
 * 以 # 开头的行和空行会被忽略。
 */
public class MacroHandler {
    private final Map<String, String> macros = new LinkedHashMap<>();

    /** 解析一行宏定义，例如 "D   [0-9]" */
    public void addDefinition(String line) {
        line = line.strip();
        if (line.isEmpty() || line.startsWith("#")) return;
        int i = 0;
        while (i < line.length() && !Character.isWhitespace(line.charAt(i))) i++;
        String name = line.substring(0, i);
        String body = line.substring(i).strip();
        if (body.isEmpty()) throw new IllegalArgumentException("macro " + name + " has no body");
        if (macros.containsKey(name)) throw new IllegalArgumentException("macro " + name + " defined twice");
        macros.put(name, body);
    }

    public String get(String name) {
        String body = macros.get(name);
        if (body == null) throw new IllegalArgumentException("undefined macro {" + name + "}");
        return body;
    }

    public Map<String, String> all() { return macros; }

    public void dump() {
        macros.forEach((k, v) -> System.out.println("  " + k + " -> " + v));
    }
}
