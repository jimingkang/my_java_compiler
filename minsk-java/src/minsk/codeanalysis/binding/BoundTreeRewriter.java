package minsk.codeanalysis.binding;

import java.util.ArrayList;
import java.util.List;

public abstract class BoundTreeRewriter {
    public BoundStatement rewriteStatement(BoundStatement node) {
        switch (node.kind()) {
            case BlockStatement:
                return rewriteBlockStatement((BoundBlockStatement) node);
            case NopStatement:
                return rewriteNopStatement((BoundNopStatement) node);
            case VariableDeclaration:
                return rewriteVariableDeclaration((BoundVariableDeclaration) node);
            case IfStatement:
                return rewriteIfStatement((BoundIfStatement) node);
            case WhileStatement:
                return rewriteWhileStatement((BoundWhileStatement) node);
            case DoWhileStatement:
                return rewriteDoWhileStatement((BoundDoWhileStatement) node);
            case ForStatement:
                return rewriteForStatement((BoundForStatement) node);
            case LabelStatement:
                return rewriteLabelStatement((BoundLabelStatement) node);
            case GotoStatement:
                return rewriteGotoStatement((BoundGotoStatement) node);
            case ConditionalGotoStatement:
                return rewriteConditionalGotoStatement((BoundConditionalGotoStatement) node);
            case ReturnStatement:
                return rewriteReturnStatement((BoundReturnStatement) node);
            case ExpressionStatement:
                return rewriteExpressionStatement((BoundExpressionStatement) node);
            default:
                throw new IllegalStateException("Unexpected node: " + node.kind());
        }
    }

    protected BoundStatement rewriteBlockStatement(BoundBlockStatement node) {
        List<BoundStatement> builder = null;

        for (var i = 0; i< node.statements().size(); i++) {
            var oldStatement = node.statements().get(i);
            var newStatement = rewriteStatement(oldStatement);
            if (newStatement != oldStatement) {
                if (builder == null) {
                    builder = new ArrayList<BoundStatement>();

                    for (var j = 0; j < i; j++)
                        builder.add(node.statements().get(j));
                }
            }

            if (builder != null)
                builder.add(newStatement);
        }

        if (builder == null)
            return node;

        return new BoundBlockStatement(node.syntax(), List.copyOf(builder));
    }

    protected BoundStatement rewriteNopStatement(BoundNopStatement node) {
        return node;
    }

    protected BoundStatement rewriteVariableDeclaration(BoundVariableDeclaration node) {
        var initializer = rewriteExpression(node.initializer());
        if (initializer == node.initializer())
            return node;

        return new BoundVariableDeclaration(node.syntax(), node.variable(), initializer);
    }

    protected BoundStatement rewriteIfStatement(BoundIfStatement node) {
        var condition = rewriteExpression(node.condition());
        var thenStatement = rewriteStatement(node.thenStatement());
        var elseStatement = node.elseStatement() == null ? null : rewriteStatement(node.elseStatement());
        if (condition == node.condition() && thenStatement == node.thenStatement() && elseStatement == node.elseStatement())
            return node;

        return new BoundIfStatement(node.syntax(), condition, thenStatement, elseStatement);
    }

    protected BoundStatement rewriteWhileStatement(BoundWhileStatement node) {
        var condition = rewriteExpression(node.condition());
        var body = rewriteStatement(node.body());
        if (condition == node.condition() && body == node.body())
            return node;

        return new BoundWhileStatement(node.syntax(), condition, body, node.breakLabel(), node.continueLabel());
    }

    protected BoundStatement rewriteDoWhileStatement(BoundDoWhileStatement node) {
        var body = rewriteStatement(node.body());
        var condition = rewriteExpression(node.condition());
        if (body == node.body() && condition == node.condition())
            return node;

        return new BoundDoWhileStatement(node.syntax(), body, condition, node.breakLabel(), node.continueLabel());
    }

    protected BoundStatement rewriteForStatement(BoundForStatement node) {
        var lowerBound = rewriteExpression(node.lowerBound());
        var upperBound = rewriteExpression(node.upperBound());
        var body = rewriteStatement(node.body());
        if (lowerBound == node.lowerBound() && upperBound == node.upperBound() && body == node.body())
            return node;

        return new BoundForStatement(node.syntax(), node.variable(), lowerBound, upperBound, body, node.breakLabel(), node.continueLabel());
    }

    protected BoundStatement rewriteLabelStatement(BoundLabelStatement node) {
        return node;
    }

    protected BoundStatement rewriteGotoStatement(BoundGotoStatement node) {
        return node;
    }

    protected BoundStatement rewriteConditionalGotoStatement(BoundConditionalGotoStatement node) {
        var condition = rewriteExpression(node.condition());
        if (condition == node.condition())
            return node;

        return new BoundConditionalGotoStatement(node.syntax(), node.label(), condition, node.jumpIfTrue());
    }

    protected BoundStatement rewriteReturnStatement(BoundReturnStatement node) {
        var expression = node.expression() == null ? null : rewriteExpression(node.expression());
        if (expression == node.expression())
            return node;

        return new BoundReturnStatement(node.syntax(), expression);
    }

    protected BoundStatement rewriteExpressionStatement(BoundExpressionStatement node) {
        var expression = rewriteExpression(node.expression());
        if (expression == node.expression())
            return node;

        return new BoundExpressionStatement(node.syntax(), expression);
    }

    public BoundExpression rewriteExpression(BoundExpression node) {
        switch (node.kind()) {
            case ErrorExpression:
                return rewriteErrorExpression((BoundErrorExpression) node);
            case LiteralExpression:
                return rewriteLiteralExpression((BoundLiteralExpression) node);
            case VariableExpression:
                return rewriteVariableExpression((BoundVariableExpression) node);
            case AssignmentExpression:
                return rewriteAssignmentExpression((BoundAssignmentExpression) node);
            case CompoundAssignmentExpression:
                return rewriteCompoundAssignmentExpression((BoundCompoundAssignmentExpression) node);
            case UnaryExpression:
                return rewriteUnaryExpression((BoundUnaryExpression) node);
            case BinaryExpression:
                return rewriteBinaryExpression((BoundBinaryExpression) node);
            case CallExpression:
                return rewriteCallExpression((BoundCallExpression) node);
            case ConversionExpression:
                return rewriteConversionExpression((BoundConversionExpression) node);
            default:
                throw new IllegalStateException("Unexpected node: " + node.kind());
        }
    }

    protected BoundExpression rewriteErrorExpression(BoundErrorExpression node) {
        return node;
    }

    protected BoundExpression rewriteLiteralExpression(BoundLiteralExpression node) {
        return node;
    }

    protected BoundExpression rewriteVariableExpression(BoundVariableExpression node) {
        return node;
    }

    protected BoundExpression rewriteAssignmentExpression(BoundAssignmentExpression node) {
        var expression = rewriteExpression(node.expression());
        if (expression == node.expression())
            return node;

        return new BoundAssignmentExpression(node.syntax(), node.variable(), expression);
    }

    protected BoundExpression rewriteCompoundAssignmentExpression(BoundCompoundAssignmentExpression node) {
        var expression = rewriteExpression(node.expression());
        if (expression == node.expression())
            return node;

        return new BoundCompoundAssignmentExpression(node.syntax(), node.variable(), node.op(), expression);
    }

    protected BoundExpression rewriteUnaryExpression(BoundUnaryExpression node) {
        var operand = rewriteExpression(node.operand());
        if (operand == node.operand())
            return node;

        return new BoundUnaryExpression(node.syntax(), node.op(), operand);
    }

    protected BoundExpression rewriteBinaryExpression(BoundBinaryExpression node) {
        var left = rewriteExpression(node.left());
        var right = rewriteExpression(node.right());
        if (left == node.left() && right == node.right())
            return node;

        return new BoundBinaryExpression(node.syntax(), left, node.op(), right);
    }

    protected BoundExpression rewriteCallExpression(BoundCallExpression node) {
        List<BoundExpression> builder = null;

        for (var i = 0; i< node.arguments().size(); i++) {
            var oldArgument = node.arguments().get(i);
            var newArgument = rewriteExpression(oldArgument);
            if (newArgument != oldArgument) {
                if (builder == null) {
                    builder = new ArrayList<BoundExpression>();

                    for (var j = 0; j < i; j++)
                        builder.add(node.arguments().get(j));
                }
            }

            if (builder != null)
                builder.add(newArgument);
        }

        if (builder == null)
            return node;

        return new BoundCallExpression(node.syntax(), node.function(), List.copyOf(builder));
    }

    protected BoundExpression rewriteConversionExpression(BoundConversionExpression node) {
        var expression = rewriteExpression(node.expression());
        if (expression == node.expression())
            return node;

        return new BoundConversionExpression(node.syntax(), node.type(), expression);
    }
}
