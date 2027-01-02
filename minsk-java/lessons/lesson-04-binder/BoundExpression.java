/** 绑定树的节点。和语法树最大的不同：每个节点都知道自己的类型。 */
interface BoundExpression {
    Class<?> type();
}
