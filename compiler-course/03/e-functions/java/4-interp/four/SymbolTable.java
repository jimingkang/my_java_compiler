package four;


import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 符号表：记录"名字 -> 它是什么"。
 *
 *   函数表（全局作用域）：add -> 返回 int，2 个参数
 *   作用域栈（每个 { } 一层）：
 *        [0] 函数参数     a -> slot 0, b -> slot 1
 *        [1] 函数体       sum -> slot 2
 *        [2] 内层块       ...
 *
 * 查变量时从栈顶（最内层）往下找，找到的第一个就是它——内层的同名变量会"遮蔽"外层。
 * 离开一个 { } 时弹出栈顶，里面声明的变量随之失效。
 */
public class SymbolTable {
    /** 变量：slot 是它在函数栈帧里的位置；解释器和中间代码都靠它找到变量 */
    public record VarSymbol(String name, int slot, int line) { }

    /** 函数：本语言所有参数都是 int，所以"返回类型 + 参数个数"就是完整的签名 */
    public record FuncSymbol(String name, Type returnType, int arity, int line, boolean builtin) { }

    private final boolean trace;
    private final Map<String, FuncSymbol> funcs = new TreeMap<>();
    private final List<Map<String, VarSymbol>> scopes = new ArrayList<>();
    private final List<List<String>> order = new ArrayList<>();   // 只用于打印：每层按声明顺序
    private int nextSlot = 0;

    public SymbolTable(boolean trace) {
        this.trace = trace;
        funcs.put("print", new FuncSymbol("print", Type.VOID, 1, 0, true));   // 内置函数
    }

    // ---- 函数 ----
    public boolean declareFunction(FuncSymbol f) { return funcs.putIfAbsent(f.name(), f) == null; }
    public FuncSymbol findFunction(String name) { return funcs.get(name); }
    public Map<String, FuncSymbol> functions() { return funcs; }

    // ---- 变量和作用域 ----
    public void beginFunction(String name) {
        nextSlot = 0;
        scopes.clear();
        order.clear();
        if (trace) System.out.println("function " + name + ":");
    }

    /** 返回栈帧大小 */
    public int endFunction() { return nextSlot; }

    public void enterScope() {
        scopes.add(new HashMap<>());
        order.add(new ArrayList<>());
        if (trace) System.out.println(indent() + "enter scope " + (scopes.size() - 1));
    }

    public void exitScope() {
        if (trace) {
            List<String> vars = order.get(order.size() - 1);
            System.out.println(indent() + "exit  scope " + (scopes.size() - 1) + "  { " + String.join(", ", vars) + (vars.isEmpty() ? "}" : " }"));
        }
        scopes.remove(scopes.size() - 1);
        order.remove(order.size() - 1);
    }

    /** 在当前（最内层）作用域声明变量；同一层重名返回 null */
    public VarSymbol declare(String name, int line) {
        Map<String, VarSymbol> top = scopes.get(scopes.size() - 1);
        if (top.containsKey(name)) return null;
        VarSymbol v = new VarSymbol(name, nextSlot++, line);
        top.put(name, v);
        order.get(order.size() - 1).add(name + "@" + v.slot());
        if (trace) System.out.println(indent() + "  declare " + name + " -> slot " + v.slot() + "  (line " + line + ")");
        return v;
    }

    /** 从内向外查找 */
    public VarSymbol lookup(String name) {
        for (int i = scopes.size() - 1; i >= 0; i--) {
            VarSymbol v = scopes.get(i).get(name);
            if (v != null) return v;
        }
        return null;
    }

    /** 只看当前这一层，用来报告"同一作用域里重复声明" */
    public VarSymbol lookupCurrent(String name) { return scopes.get(scopes.size() - 1).get(name); }

    private String indent() { return "  ".repeat(scopes.size()); }
}
