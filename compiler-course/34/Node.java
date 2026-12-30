import java.util.ArrayList;
import java.util.List;

/** 解析树的节点：终结符节点记下源代码里的原文，非终结符节点有子节点 */
public class Node {
    public final String symbol;
    public final boolean terminal;
    public String text;
    public final List<Node> children = new ArrayList<>();

    public Node(String symbol, boolean terminal) { this.symbol = symbol; this.terminal = terminal; }

    String label() {
        if (terminal) return text == null || text.equals(symbol) ? symbol : symbol + " " + text;
        return children.isEmpty() ? symbol + " → ε" : symbol;
    }

    public void print() {
        System.out.println(label());
        printChildren("");
    }

    private void printChildren(String prefix) {
        for (int i = 0; i < children.size(); i++) {
            boolean last = i == children.size() - 1;
            Node c = children.get(i);
            System.out.println(prefix + (last ? "└── " : "├── ") + c.label());
            c.printChildren(prefix + (last ? "    " : "│   "));
        }
    }
}
