package minsk.codeanalysis.lowering;

import static minsk.codeanalysis.binding.BoundNodeFactory.*;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

import minsk.codeanalysis.binding.BoundBlockStatement;
import minsk.codeanalysis.binding.BoundCompoundAssignmentExpression;
import minsk.codeanalysis.binding.BoundConditionalGotoStatement;
import minsk.codeanalysis.binding.BoundDoWhileStatement;
import minsk.codeanalysis.binding.BoundExpression;
import minsk.codeanalysis.binding.BoundForStatement;
import minsk.codeanalysis.binding.BoundIfStatement;
import minsk.codeanalysis.binding.BoundLabel;
import minsk.codeanalysis.binding.BoundNodeKind;
import minsk.codeanalysis.binding.BoundReturnStatement;
import minsk.codeanalysis.binding.BoundStatement;
import minsk.codeanalysis.binding.BoundTreeRewriter;
import minsk.codeanalysis.binding.BoundWhileStatement;
import minsk.codeanalysis.binding.ControlFlowGraph;
import minsk.codeanalysis.symbols.FunctionSymbol;
import minsk.codeanalysis.symbols.TypeSymbol;

/**
 * 降级（lowering）：把高级的语句改写成低级的语句。
 * if / while / do-while / for 全部变成标签和 goto，再压平成一个线性的语句列表，
 * 后面的求值器和代码生成器就不用再认识这些控制结构了。
 */
public final class Lowerer extends BoundTreeRewriter {
    private int labelCount;

    private Lowerer() {
    }

    private BoundLabel generateLabel() {
        var name = "Label" + ++labelCount;
        return new BoundLabel(name);
    }

    public static BoundBlockStatement lower(FunctionSymbol function, BoundStatement statement) {
        var lowerer = new Lowerer();
        var result = lowerer.rewriteStatement(statement);
        return removeDeadCode(flatten(function, result));
    }

    private static BoundBlockStatement flatten(FunctionSymbol function, BoundStatement statement) {
        var builder = new ArrayList<BoundStatement>();
        var stack = new ArrayDeque<BoundStatement>();
        stack.push(statement);

        while (stack.size() > 0) {
            var current = stack.pop();

            if (current instanceof BoundBlockStatement block) {
                // 倒着压栈，弹出来就是正序
                for (var i = block.statements().size() - 1; i >= 0; i--)
                    stack.push(block.statements().get(i));
            } else {
                builder.add(current);
            }
        }

        if (function.type() == TypeSymbol.Void) {
            if (builder.isEmpty() || canFallThrough(builder.get(builder.size() - 1))) {
                builder.add(new BoundReturnStatement(statement.syntax(), null));
            }
        }

        return new BoundBlockStatement(statement.syntax(), List.copyOf(builder));
    }

    private static boolean canFallThrough(BoundStatement boundStatement) {
        return boundStatement.kind() != BoundNodeKind.ReturnStatement &&
               boundStatement.kind() != BoundNodeKind.GotoStatement;
    }

    private static BoundBlockStatement removeDeadCode(BoundBlockStatement node) {
        var controlFlow = ControlFlowGraph.create(node);
        var reachableStatements = new HashSet<BoundStatement>();
        for (var block : controlFlow.blocks())
            reachableStatements.addAll(block.statements());

        var builder = new ArrayList<>(node.statements());
        builder.removeIf(s -> !reachableStatements.contains(s));

        return new BoundBlockStatement(node.syntax(), List.copyOf(builder));
    }

    @Override
    protected BoundStatement rewriteIfStatement(BoundIfStatement node) {
        if (node.elseStatement() == null) {
            // if <condition>
            //      <then>
            //
            // ---->
            //
            // gotoFalse <condition> end
            // <then>
            // end:

            var endLabel = generateLabel();
            var result = block(
                node.syntax(),
                gotoFalse(node.syntax(), endLabel, node.condition()),
                node.thenStatement(),
                label(node.syntax(), endLabel)
            );

            return rewriteStatement(result);
        } else {
            // if <condition>
            //      <then>
            // else
            //      <else>
            //
            // ---->
            //
            // gotoFalse <condition> else
            // <then>
            // goto end
            // else:
            // <else>
            // end:

            var elseLabel = generateLabel();
            var endLabel = generateLabel();
            var result = block(
                node.syntax(),
                gotoFalse(node.syntax(), elseLabel, node.condition()),
                node.thenStatement(),
                jump(node.syntax(), endLabel),
                label(node.syntax(), elseLabel),
                node.elseStatement(),
                label(node.syntax(), endLabel)
            );

            return rewriteStatement(result);
        }
    }

    @Override
    protected BoundStatement rewriteWhileStatement(BoundWhileStatement node) {
        // while <condition>
        //      <body>
        //
        // ----->
        //
        // goto continue
        // body:
        // <body>
        // continue:
        // gotoTrue <condition> body
        // break:

        var bodyLabel = generateLabel();
        var result = block(
            node.syntax(),
            jump(node.syntax(), node.continueLabel()),
            label(node.syntax(), bodyLabel),
            node.body(),
            label(node.syntax(), node.continueLabel()),
            gotoTrue(node.syntax(), bodyLabel, node.condition()),
            label(node.syntax(), node.breakLabel())
        );

        return rewriteStatement(result);
    }

    @Override
    protected BoundStatement rewriteDoWhileStatement(BoundDoWhileStatement node) {
        // do
        //      <body>
        // while <condition>
        //
        // ----->
        //
        // body:
        // <body>
        // continue:
        // gotoTrue <condition> body
        // break:

        var bodyLabel = generateLabel();
        var result = block(
            node.syntax(),
            label(node.syntax(), bodyLabel),
            node.body(),
            label(node.syntax(), node.continueLabel()),
            gotoTrue(node.syntax(), bodyLabel, node.condition()),
            label(node.syntax(), node.breakLabel())
        );

        return rewriteStatement(result);
    }

    @Override
    protected BoundStatement rewriteForStatement(BoundForStatement node) {
        // for <var> = <lower> to <upper>
        //      <body>
        //
        // ---->
        //
        // {
        //      var <var> = <lower>
        //      let upperBound = <upper>
        //      while (<var> <= upperBound)
        //      {
        //          <body>
        //          continue:
        //          <var> = <var> + 1
        //      }
        // }

        var lowerBound = variableDeclaration(node.syntax(), node.variable(), node.lowerBound());
        var upperBound = constantDeclaration(node.syntax(), "upperBound", node.upperBound());
        var result = block(
            node.syntax(),
            lowerBound,
            upperBound,
            whileLoop(node.syntax(),
                lessOrEqual(
                    node.syntax(),
                    variable(node.syntax(), lowerBound),
                    variable(node.syntax(), upperBound)
                ),
                block(
                    node.syntax(),
                    node.body(),
                    label(node.syntax(), node.continueLabel()),
                    increment(
                        node.syntax(),
                        variable(node.syntax(), lowerBound)
                )
            ),
            node.breakLabel(),
            generateLabel())
        );

        return rewriteStatement(result);
    }

    @Override
    protected BoundStatement rewriteConditionalGotoStatement(BoundConditionalGotoStatement node) {
        if (node.condition().constantValue() != null) {
            var condition = (boolean) node.condition().constantValue().value();
            condition = node.jumpIfTrue() ? condition : !condition;
            if (condition)
                return rewriteStatement(jump(node.syntax(), node.label()));
            else
                return rewriteStatement(nop(node.syntax()));
        }

        return super.rewriteConditionalGotoStatement(node);
    }

    @Override
    protected BoundExpression rewriteCompoundAssignmentExpression(BoundCompoundAssignmentExpression node) {
        var newNode = (BoundCompoundAssignmentExpression) super.rewriteCompoundAssignmentExpression(node);

        // a <op>= b
        //
        // ---->
        //
        // a = (a <op> b)

        var result = assignment(
            newNode.syntax(),
            newNode.variable(),
            binary(
                newNode.syntax(),
                variable(newNode.syntax(), newNode.variable()),
                newNode.op(),
                newNode.expression()
            )
        );

        return result;
    }
}
