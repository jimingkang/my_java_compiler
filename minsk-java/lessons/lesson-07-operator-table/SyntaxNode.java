import java.util.List;

/** 语法树的节点。token 和表达式都是节点，所以打印整棵树只需要一个递归方法。 */
interface SyntaxNode {
    SyntaxKind kind();

    List<SyntaxNode> children();
}
