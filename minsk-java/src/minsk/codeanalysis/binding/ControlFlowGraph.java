package minsk.codeanalysis.binding;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import minsk.io.TextWriter;

/**
 * 控制流图：把线性的语句列表切成基本块，块之间用边表示跳转。
 * 用来做两件事：检查是否所有路径都有返回值，以及删除不可达代码。
 */
public final class ControlFlowGraph {
    private final BasicBlock start;
    private final BasicBlock end;
    private final List<BasicBlock> blocks;
    private final List<BasicBlockBranch> branches;

    private ControlFlowGraph(BasicBlock start, BasicBlock end, List<BasicBlock> blocks, List<BasicBlockBranch> branches) {
        this.start = start;
        this.end = end;
        this.blocks = blocks;
        this.branches = branches;
    }

    public BasicBlock start() {
        return start;
    }

    public BasicBlock end() {
        return end;
    }

    public List<BasicBlock> blocks() {
        return blocks;
    }

    public List<BasicBlockBranch> branches() {
        return branches;
    }

    /** 基本块：只能从头进、从尾出的一段语句 */
    public static final class BasicBlock {
        private final String marker;
        private final List<BoundStatement> statements = new ArrayList<>();
        private final List<BasicBlockBranch> incoming = new ArrayList<>();
        private final List<BasicBlockBranch> outgoing = new ArrayList<>();

        private BasicBlock(String marker) {
            this.marker = marker;
        }

        public List<BoundStatement> statements() {
            return statements;
        }

        public List<BasicBlockBranch> incoming() {
            return incoming;
        }

        public List<BasicBlockBranch> outgoing() {
            return outgoing;
        }

        @Override
        public String toString() {
            if (marker != null)
                return marker;

            var writer = TextWriter.toStringWriter();
            for (var statement : statements)
                BoundNodePrinter.writeTo(statement, writer);
            return writer.toString();
        }
    }

    /** 从 from 到 to 的边。condition 为 null 表示无条件跳转。 */
    public static final class BasicBlockBranch {
        private final BasicBlock from;
        private final BasicBlock to;
        private final BoundExpression condition;

        private BasicBlockBranch(BasicBlock from, BasicBlock to, BoundExpression condition) {
            this.from = from;
            this.to = to;
            this.condition = condition;
        }

        public BasicBlock from() {
            return from;
        }

        public BasicBlock to() {
            return to;
        }

        public BoundExpression condition() {
            return condition;
        }

        @Override
        public String toString() {
            return condition == null ? "" : condition.toString();
        }
    }

    private static final class BasicBlockBuilder {
        private List<BoundStatement> statements = new ArrayList<BoundStatement>();
        private List<BasicBlock> blocks = new ArrayList<BasicBlock>();

        public List<BasicBlock> build(BoundBlockStatement block) {
            for (var statement : block.statements()) {
                switch (statement.kind()) {
                    case LabelStatement:
                        startBlock();
                        statements.add(statement);
                        break;
                    case GotoStatement:
                    case ConditionalGotoStatement:
                    case ReturnStatement:
                        statements.add(statement);
                        startBlock();
                        break;
                    case NopStatement:
                    case VariableDeclaration:
                    case ExpressionStatement:
                        statements.add(statement);
                        break;
                    default:
                        throw new IllegalStateException("Unexpected statement: " + statement.kind());
                }
            }

            endBlock();

            return blocks;
        }

        private void startBlock() {
            endBlock();
        }

        private void endBlock() {
            if (statements.size() > 0) {
                var block = new BasicBlock(null);
                block.statements().addAll(statements);
                blocks.add(block);
                statements.clear();
            }
        }
    }

    private static final class GraphBuilder {
        private Map<BoundStatement, BasicBlock> blockFromStatement = new HashMap<BoundStatement, BasicBlock>();
        private Map<BoundLabel, BasicBlock> blockFromLabel = new HashMap<BoundLabel, BasicBlock>();
        private List<BasicBlockBranch> branches = new ArrayList<BasicBlockBranch>();
        private BasicBlock start = new BasicBlock("<Start>");
        private BasicBlock end = new BasicBlock("<End>");

        public ControlFlowGraph build(List<BasicBlock> blocks) {
            if (blocks.isEmpty())
                connect(start, end, null);
            else
                connect(start, blocks.get(0), null);

            for (var block : blocks) {
                for (var statement : block.statements()) {
                    blockFromStatement.put(statement, block);
                    if (statement instanceof BoundLabelStatement labelStatement)
                        blockFromLabel.put(labelStatement.label(), block);
                }
            }

            for (int i = 0; i < blocks.size(); i++) {
                var current = blocks.get(i);
                var next = i == blocks.size() - 1 ? end : blocks.get(i + 1);

                for (var statement : current.statements()) {
                    var isLastStatementInBlock = statement == current.statements().get(current.statements().size() - 1);
                    switch (statement.kind()) {
                        case GotoStatement:
                            var gs = (BoundGotoStatement) statement;
                            var toBlock = blockFromLabel.get(gs.label());
                            connect(current, toBlock, null);
                            break;
                        case ConditionalGotoStatement:
                            var cgs = (BoundConditionalGotoStatement) statement;
                            var thenBlock = blockFromLabel.get(cgs.label());
                            var elseBlock = next;
                            var negatedCondition = negate(cgs.condition());
                            var thenCondition = cgs.jumpIfTrue() ? cgs.condition() : negatedCondition;
                            var elseCondition = cgs.jumpIfTrue() ? negatedCondition : cgs.condition();
                            connect(current, thenBlock, thenCondition);
                            connect(current, elseBlock, elseCondition);
                            break;
                        case ReturnStatement:
                            connect(current, end, null);
                            break;
                        case NopStatement:
                        case VariableDeclaration:
                        case LabelStatement:
                        case ExpressionStatement:
                            if (isLastStatementInBlock)
                                connect(current, next, null);
                            break;
                        default:
                            throw new IllegalStateException("Unexpected statement: " + statement.kind());
                    }
                }
            }

            // 去掉没有入边的块（不可达代码）。去掉一块可能让别的块也失去入边，所以要反复扫描。
            while (true) {
                var unreachable = blocks.stream().filter(b -> b.incoming().isEmpty()).findFirst();
                if (unreachable.isEmpty())
                    break;
                removeBlock(blocks, unreachable.get());
            }

            blocks.add(0, start);
            blocks.add(end);

            return new ControlFlowGraph(start, end, blocks, branches);
        }

        private void connect(BasicBlock from, BasicBlock to, BoundExpression condition) {
            if (condition instanceof BoundLiteralExpression l) {
                var value = (boolean) l.value();
                if (value)
                    condition = null;
                else
                    return;
            }

            var branch = new BasicBlockBranch(from, to, condition);
            from.outgoing().add(branch);
            to.incoming().add(branch);
            branches.add(branch);
        }

        private void removeBlock(List<BasicBlock> blocks, BasicBlock block) {
            for (var branch : block.incoming()) {
                branch.from().outgoing().remove(branch);
                branches.remove(branch);
            }

            for (var branch : block.outgoing()) {
                branch.to().incoming().remove(branch);
                branches.remove(branch);
            }

            blocks.remove(block);
        }

        private BoundExpression negate(BoundExpression condition) {
            var negated = BoundNodeFactory.not(condition.syntax(), condition);
            if (negated.constantValue() != null)
                return new BoundLiteralExpression(condition.syntax(), negated.constantValue().value());

            return negated;
        }
    }

    /** 输出 Graphviz 的 dot 格式，可以画成图 */
    public void writeTo(TextWriter writer) {
        writer.writeLine("digraph G {");

        var blockIds = new HashMap<BasicBlock, String>();

        for (int i = 0; i < blocks.size(); i++) {
            var id = "N" + i;
            blockIds.put(blocks.get(i), id);
        }

        for (var block : blocks) {
            var id = blockIds.get(block);
            var label = quote(block.toString());
            writer.writeLine("    " + id + " [label = " + label + ", shape = box]");
        }

        for (var branch : branches) {
            var fromId = blockIds.get(branch.from());
            var toId = blockIds.get(branch.to());
            var label = quote(branch.toString());
            writer.writeLine("    " + fromId + " -> " + toId + " [label = " + label + "]");
        }

        writer.writeLine("}");
    }

    private static String quote(String text) {
        return "\"" + text.stripTrailing().replace("\\", "\\\\").replace("\"", "\\\"").replace(System.lineSeparator(), "\\l") + "\"";
    }

    public static ControlFlowGraph create(BoundBlockStatement body) {
        var basicBlockBuilder = new BasicBlockBuilder();
        var blocks = basicBlockBuilder.build(body);

        var graphBuilder = new GraphBuilder();
        return graphBuilder.build(blocks);
    }

    public static boolean allPathsReturn(BoundBlockStatement body) {
        var graph = create(body);

        for (var branch : graph.end().incoming()) {
            var statements = branch.from().statements();
            if (statements.isEmpty() || statements.get(statements.size() - 1).kind() != BoundNodeKind.ReturnStatement)
                return false;
        }

        return true;
    }
}
