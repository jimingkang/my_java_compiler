package minsk.codeanalysis.binding;

import minsk.codeanalysis.syntax.SyntaxNode;
import minsk.io.TextWriter;

/**
 * 绑定树的节点。语法树记录"源码长什么样"，绑定树记录"它是什么意思"：
 * 名字已经变成符号，表达式已经有类型，括号已经没有了。
 */
public abstract class BoundNode {
    private final SyntaxNode syntax;

    protected BoundNode(SyntaxNode syntax) {
        this.syntax = syntax;
    }

    public abstract BoundNodeKind kind();

    /** 这个节点是从哪个语法节点来的 */
    public SyntaxNode syntax() {
        return syntax;
    }

    @Override
    public String toString() {
        var writer = TextWriter.toStringWriter();
        BoundNodePrinter.writeTo(this, writer);
        return writer.toString();
    }
}
