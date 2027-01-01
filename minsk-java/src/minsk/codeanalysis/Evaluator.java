package minsk.codeanalysis;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import minsk.codeanalysis.binding.BoundAssignmentExpression;
import minsk.codeanalysis.binding.BoundBinaryExpression;
import minsk.codeanalysis.binding.BoundBlockStatement;
import minsk.codeanalysis.binding.BoundCallExpression;
import minsk.codeanalysis.binding.BoundConditionalGotoStatement;
import minsk.codeanalysis.binding.BoundConversionExpression;
import minsk.codeanalysis.binding.BoundExpression;
import minsk.codeanalysis.binding.BoundExpressionStatement;
import minsk.codeanalysis.binding.BoundGotoStatement;
import minsk.codeanalysis.binding.BoundLabel;
import minsk.codeanalysis.binding.BoundLabelStatement;
import minsk.codeanalysis.binding.BoundProgram;
import minsk.codeanalysis.binding.BoundReturnStatement;
import minsk.codeanalysis.binding.BoundUnaryExpression;
import minsk.codeanalysis.binding.BoundVariableDeclaration;
import minsk.codeanalysis.binding.BoundVariableExpression;
import minsk.codeanalysis.symbols.BuiltinFunctions;
import minsk.codeanalysis.symbols.FunctionSymbol;
import minsk.codeanalysis.symbols.SymbolKind;
import minsk.codeanalysis.symbols.TypeSymbol;
import minsk.codeanalysis.symbols.VariableSymbol;
import minsk.runtime.MinskRuntime;

/**
 * 求值器：解释执行降级后的绑定树。语句列表是线性的，用一个下标当"程序计数器"，goto 就是改下标。
 * 全局变量放在 globals 里，每次函数调用压一个新的局部变量表（栈帧）。
 */
public final class Evaluator {
    private final BoundProgram program;
    private final Map<VariableSymbol, Object> globals;
    private final Map<FunctionSymbol, BoundBlockStatement> functions = new HashMap<FunctionSymbol, BoundBlockStatement>();
    private final Deque<Map<VariableSymbol, Object>> locals = new ArrayDeque<Map<VariableSymbol, Object>>();

    private Object lastValue;

    public Evaluator(BoundProgram program, Map<VariableSymbol, Object> variables) {
        this.program = program;
        this.globals = variables;
        locals.push(new HashMap<VariableSymbol, Object>());

        var current = program;
        while (current != null) {
            functions.putAll(current.functions());

            current = current.previous();
        }
    }

    public Object evaluate() {
        var function = program.mainFunction() != null ? program.mainFunction() : program.scriptFunction();
        if (function == null)
            return null;

        var body = functions.get(function);
        return evaluateStatement(body);
    }

    private Object evaluateStatement(BoundBlockStatement body) {
        var labelToIndex = new HashMap<BoundLabel, Integer>();

        for (var i = 0; i < body.statements().size(); i++) {
            if (body.statements().get(i) instanceof BoundLabelStatement l)
                labelToIndex.put(l.label(), i + 1);
        }

        var index = 0;

        while (index < body.statements().size()) {
            var s = body.statements().get(index);

            switch (s.kind()) {
                case NopStatement:
                    index++;
                    break;
                case VariableDeclaration:
                    evaluateVariableDeclaration((BoundVariableDeclaration) s);
                    index++;
                    break;
                case ExpressionStatement:
                    evaluateExpressionStatement((BoundExpressionStatement) s);
                    index++;
                    break;
                case GotoStatement:
                    var gs = (BoundGotoStatement) s;
                    index = labelToIndex.get(gs.label());
                    break;
                case ConditionalGotoStatement:
                    var cgs = (BoundConditionalGotoStatement) s;
                    var condition = (boolean) evaluateExpression(cgs.condition());
                    if (condition == cgs.jumpIfTrue())
                        index = labelToIndex.get(cgs.label());
                    else
                        index++;
                    break;
                case LabelStatement:
                    index++;
                    break;
                case ReturnStatement:
                    var rs = (BoundReturnStatement) s;
                    lastValue = rs.expression() == null ? null : evaluateExpression(rs.expression());
                    return lastValue;
                default:
                    throw new IllegalStateException("Unexpected node " + s.kind());
            }
        }

        return lastValue;
    }

    private void evaluateVariableDeclaration(BoundVariableDeclaration node) {
        var value = evaluateExpression(node.initializer());
        lastValue = value;
        assign(node.variable(), value);
    }

    private void evaluateExpressionStatement(BoundExpressionStatement node) {
        lastValue = evaluateExpression(node.expression());
    }

    private Object evaluateExpression(BoundExpression node) {
        if (node.constantValue() != null)
            return evaluateConstantExpression(node);

        switch (node.kind()) {
            case VariableExpression:
                return evaluateVariableExpression((BoundVariableExpression) node);
            case AssignmentExpression:
                return evaluateAssignmentExpression((BoundAssignmentExpression) node);
            case UnaryExpression:
                return evaluateUnaryExpression((BoundUnaryExpression) node);
            case BinaryExpression:
                return evaluateBinaryExpression((BoundBinaryExpression) node);
            case CallExpression:
                return evaluateCallExpression((BoundCallExpression) node);
            case ConversionExpression:
                return evaluateConversionExpression((BoundConversionExpression) node);
            default:
                throw new IllegalStateException("Unexpected node " + node.kind());
        }
    }

    private static Object evaluateConstantExpression(BoundExpression n) {
        return n.constantValue().value();
    }

    private Object evaluateVariableExpression(BoundVariableExpression v) {
        if (v.variable().kind() == SymbolKind.GlobalVariable) {
            return globals.get(v.variable());
        } else {
            return locals.peek().get(v.variable());
        }
    }

    private Object evaluateAssignmentExpression(BoundAssignmentExpression a) {
        var value = evaluateExpression(a.expression());
        assign(a.variable(), value);
        return value;
    }

    private Object evaluateUnaryExpression(BoundUnaryExpression u) {
        var operand = evaluateExpression(u.operand());

        switch (u.op().kind()) {
            case Identity:
                return (int) operand;
            case Negation:
                return -(int) operand;
            case LogicalNegation:
                return !(boolean) operand;
            case OnesComplement:
                return ~(int) operand;
            default:
                throw new IllegalStateException("Unexpected unary operator " + u.op());
        }
    }

    private Object evaluateBinaryExpression(BoundBinaryExpression b) {
        var left = evaluateExpression(b.left());
        var right = evaluateExpression(b.right());

        switch (b.op().kind()) {
            case Addition:
                if (b.type() == TypeSymbol.Int)
                    return (int) left + (int) right;
                else
                    return (String) left + (String) right;
            case Subtraction:
                return (int) left - (int) right;
            case Multiplication:
                return (int) left * (int) right;
            case Division:
                return (int) left / (int) right;
            case BitwiseAnd:
                if (b.type() == TypeSymbol.Int)
                    return (int) left & (int) right;
                else
                    return (boolean) left & (boolean) right;
            case BitwiseOr:
                if (b.type() == TypeSymbol.Int)
                    return (int) left | (int) right;
                else
                    return (boolean) left | (boolean) right;
            case BitwiseXor:
                if (b.type() == TypeSymbol.Int)
                    return (int) left ^ (int) right;
                else
                    return (boolean) left ^ (boolean) right;
            case LogicalAnd:
                return (boolean) left && (boolean) right;
            case LogicalOr:
                return (boolean) left || (boolean) right;
            case Equals:
                return Objects.equals(left, right);
            case NotEquals:
                return !Objects.equals(left, right);
            case Less:
                return (int) left < (int) right;
            case LessOrEquals:
                return (int) left <= (int) right;
            case Greater:
                return (int) left > (int) right;
            case GreaterOrEquals:
                return (int) left >= (int) right;
            default:
                throw new IllegalStateException("Unexpected binary operator " + b.op());
        }
    }

    private Object evaluateCallExpression(BoundCallExpression node) {
        if (node.function() == BuiltinFunctions.Input) {
            return MinskRuntime.input();
        } else if (node.function() == BuiltinFunctions.Print) {
            var value = evaluateExpression(node.arguments().get(0));
            MinskRuntime.print(value);
            return null;
        } else if (node.function() == BuiltinFunctions.Rnd) {
            var max = (int) evaluateExpression(node.arguments().get(0));
            return MinskRuntime.rnd(max);
        } else {
            var frame = new HashMap<VariableSymbol, Object>();
            for (int i = 0; i < node.arguments().size(); i++) {
                var parameter = node.function().parameters().get(i);
                var value = evaluateExpression(node.arguments().get(i));
                frame.put(parameter, value);
            }

            locals.push(frame);

            var statement = functions.get(node.function());
            var result = evaluateStatement(statement);

            locals.pop();

            return result;
        }
    }

    private Object evaluateConversionExpression(BoundConversionExpression node) {
        var value = evaluateExpression(node.expression());
        if (node.type() == TypeSymbol.Any)
            return value;
        else if (node.type() == TypeSymbol.Bool)
            return MinskRuntime.toBool(value);
        else if (node.type() == TypeSymbol.Int)
            return MinskRuntime.toInt(value);
        else if (node.type() == TypeSymbol.String)
            return MinskRuntime.toString(value);
        else
            throw new IllegalStateException("Unexpected type " + node.type());
    }

    private void assign(VariableSymbol variable, Object value) {
        if (variable.kind() == SymbolKind.GlobalVariable) {
            globals.put(variable, value);
        } else {
            locals.peek().put(variable, value);
        }
    }
}
