package mjavac.semantic;

import mjavac.symbol.Type;
import mjavac.symbol.Type.Prim;

/** 编译期计算常量。不只是优化：Java 规定 while (true)、byte b = 1 + 2、case 2 * 3 的合法性都取决于常量的值。 */
final class ConstFold {
    /** 把常量转成另一种基本类型；int 及更窄的类型、char 统一存成 Integer */
    static Object convert(Object v, Type to) {
        if (!(v instanceof Number n) || !(to instanceof Prim p)) return v;
        switch (p) {
            case BYTE: return (int) (byte) toInt(n);
            case SHORT: return (int) (short) toInt(n);
            case CHAR: return (int) (char) toInt(n);
            case INT: return toInt(n);
            // Number.longValue() 等方法和 Java 的强制转换结果相同
            case LONG: return n.longValue();
            case FLOAT: return n.floatValue();
            case DOUBLE: return n.doubleValue();
            default: return v;
        }
    }

    private static int toInt(Number n) { return n.intValue(); }

    static Object unary(String op, Object v) {
        switch (op) {
            case "!": return !(Boolean) v;
            case "~": return v instanceof Long l ? (Object) ~l : (Object) ~(Integer) v;
            case "-":
                if (v instanceof Integer i) return -i;
                if (v instanceof Long l) return -l;
                if (v instanceof Float f) return -f;
                return -(Double) v;
            default: return v;
        }
    }

    /** 两边已经转成相同类型（移位的右边是 Integer）。整数除以 0 返回 null：不是常量，留到运行时抛异常。 */
    static Object binary(String op, Object a, Object b) {
        if (a instanceof Boolean x && b instanceof Boolean y) {
            switch (op) {
                case "&&": case "&": return x & y;
                case "||": case "|": return x | y;
                case "^": case "!=": return x ^ y;
                case "==": return x == y.booleanValue();
                default: return null;
            }
        }
        if (a instanceof String x && b instanceof String y) return op.equals("==") ? (Object) x.equals(y) : op.equals("!=") ? !x.equals(y) : null;
        if (a instanceof Integer || a instanceof Long) {
            boolean isInt = a instanceof Integer;
            long x = ((Number) a).longValue(), y = ((Number) b).longValue(), r;
            switch (op) {
                case "+": r = x + y; break;
                case "-": r = x - y; break;
                case "*": r = x * y; break;
                case "/": if (y == 0) return null; r = x / y; break;
                case "%": if (y == 0) return null; r = x % y; break;
                case "&": r = x & y; break;
                case "|": r = x | y; break;
                case "^": r = x ^ y; break;
                case "<<": r = isInt ? (int) x << y : x << y; break;
                case ">>": r = isInt ? (int) x >> y : x >> y; break;
                case ">>>": r = isInt ? (int) x >>> y : x >>> y; break;
                case "==": return x == y;
                case "!=": return x != y;
                case "<": return x < y;
                case "<=": return x <= y;
                case ">": return x > y;
                case ">=": return x >= y;
                default: return null;
            }
            return isInt ? (Object) (int) r : (Object) r;
        }
        if (a instanceof Float || a instanceof Double) {
            boolean isFloat = a instanceof Float;
            double x = ((Number) a).doubleValue(), y = ((Number) b).doubleValue(), r;
            switch (op) {
                // float 的加减乘除先按 double 算再舍入到 float，结果和直接按 float 算相同
                case "+": r = x + y; break;
                case "-": r = x - y; break;
                case "*": r = x * y; break;
                case "/": r = x / y; break;
                case "%": r = x % y; break;
                case "==": return x == y;
                case "!=": return x != y;
                case "<": return x < y;
                case "<=": return x <= y;
                case ">": return x > y;
                case ">=": return x >= y;
                default: return null;
            }
            return isFloat ? (Object) (float) r : (Object) r;
        }
        return null;
    }

    /** 拼进字符串时的样子：char 存成了 Integer，要还原 */
    static String toText(Object v, Type type) { return type == Prim.CHAR ? String.valueOf((char) (int) (Integer) v) : String.valueOf(v); }

    /** byte b = 10 合法，byte b = 1000 不合法 */
    static boolean fits(Object v, Type to) {
        if (!(v instanceof Integer i)) return false;
        return to == Prim.BYTE && i == (byte) (int) i || to == Prim.SHORT && i == (short) (int) i || to == Prim.CHAR && i == (char) (int) i;
    }
}
