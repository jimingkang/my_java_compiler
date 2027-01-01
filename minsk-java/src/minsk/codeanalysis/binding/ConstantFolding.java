package minsk.codeanalysis.binding;

import java.util.Objects;

import minsk.codeanalysis.symbols.TypeSymbol;

/** 常量折叠：操作数都是常量时，编译期就把结果算出来。返回 null 表示不是常量。 */
public final class ConstantFolding {
    private ConstantFolding() {
    }

    public static BoundConstant fold(BoundUnaryOperator op, BoundExpression operand) {
        if (operand.constantValue() == null)
            return null;

        var value = operand.constantValue().value();
        return new BoundConstant(switch (op.kind()) {
            case Identity -> value;
            case Negation -> -(int) value;
            case LogicalNegation -> !(boolean) value;
            case OnesComplement -> ~(int) value;
        });
    }

    public static BoundConstant fold(BoundExpression left, BoundBinaryOperator op, BoundExpression right) {
        var leftConstant = left.constantValue();
        var rightConstant = right.constantValue();

        // && 和 || 只知道一边也可能算出结果：false && x 一定是 false，true || x 一定是 true

        if (op.kind() == BoundBinaryOperatorKind.LogicalAnd) {
            if (leftConstant != null && !(boolean) leftConstant.value() ||
                rightConstant != null && !(boolean) rightConstant.value())
                return new BoundConstant(false);
        }

        if (op.kind() == BoundBinaryOperatorKind.LogicalOr) {
            if (leftConstant != null && (boolean) leftConstant.value() ||
                rightConstant != null && (boolean) rightConstant.value())
                return new BoundConstant(true);
        }

        if (leftConstant == null || rightConstant == null)
            return null;

        var l = leftConstant.value();
        var r = rightConstant.value();
        var isInt = left.type() == TypeSymbol.Int;

        // 与原版不同：原版在这里直接做除法，源码里写 1 / 0 会让编译器自己崩溃。
        // 这里不折叠，留到运行时再报除零错误。
        if (op.kind() == BoundBinaryOperatorKind.Division && (int) r == 0)
            return null;

        // 用 switch 语句而不是 switch 表达式：分支里 int 和 boolean 混用，写成 ?: 会触发自动拆箱
        Object value;
        switch (op.kind()) {
            case Addition:
                if (isInt)
                    value = (int) l + (int) r;
                else
                    value = (String) l + (String) r;
                break;
            case Subtraction:
                value = (int) l - (int) r;
                break;
            case Multiplication:
                value = (int) l * (int) r;
                break;
            case Division:
                value = (int) l / (int) r;
                break;
            case BitwiseAnd:
                if (isInt)
                    value = (int) l & (int) r;
                else
                    value = (boolean) l & (boolean) r;
                break;
            case BitwiseOr:
                if (isInt)
                    value = (int) l | (int) r;
                else
                    value = (boolean) l | (boolean) r;
                break;
            case BitwiseXor:
                if (isInt)
                    value = (int) l ^ (int) r;
                else
                    value = (boolean) l ^ (boolean) r;
                break;
            case LogicalAnd:
                value = (boolean) l && (boolean) r;
                break;
            case LogicalOr:
                value = (boolean) l || (boolean) r;
                break;
            case Equals:
                value = Objects.equals(l, r);
                break;
            case NotEquals:
                value = !Objects.equals(l, r);
                break;
            case Less:
                value = (int) l < (int) r;
                break;
            case LessOrEquals:
                value = (int) l <= (int) r;
                break;
            case Greater:
                value = (int) l > (int) r;
                break;
            case GreaterOrEquals:
                value = (int) l >= (int) r;
                break;
            default:
                throw new IllegalStateException("Unexpected binary operator " + op.kind());
        }
        return new BoundConstant(value);
    }
}
