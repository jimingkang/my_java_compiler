package minsk.codeanalysis.syntax;

import java.util.Arrays;
import java.util.List;

/** 关于语法的"事实表"：运算符优先级、关键字、每种 token 的固定文字。 */
public final class SyntaxFacts {
    private SyntaxFacts() {
    }

    /** 一元运算符的优先级，数字越大结合越紧；0 表示不是一元运算符 */
    public static int getUnaryOperatorPrecedence(SyntaxKind kind) {
        switch (kind) {
            case PlusToken:
            case MinusToken:
            case BangToken:
            case TildeToken:
                return 6;

            default:
                return 0;
        }
    }

    /**
     * 二元运算符的优先级，数字越大结合越紧；0 表示不是二元运算符。
     *
     * 六条规则里的 expression / term 两层，在这里就是 4 和 5 两个数字。
     * 要加一级优先级，只需要改这张表，不用加新的语法规则和新的方法。
     */
    public static int getBinaryOperatorPrecedence(SyntaxKind kind) {
        switch (kind) {
            case StarToken:
            case SlashToken:
                return 5;

            case PlusToken:
            case MinusToken:
                return 4;

            case EqualsEqualsToken:
            case BangEqualsToken:
            case LessToken:
            case LessOrEqualsToken:
            case GreaterToken:
            case GreaterOrEqualsToken:
                return 3;

            case AmpersandToken:
            case AmpersandAmpersandToken:
                return 2;

            case PipeToken:
            case PipePipeToken:
            case HatToken:
                return 1;

            default:
                return 0;
        }
    }

    public static boolean isComment(SyntaxKind kind) {
        return kind == SyntaxKind.SingleLineCommentTrivia ||
               kind == SyntaxKind.MultiLineCommentTrivia;
    }

    public static SyntaxKind getKeywordKind(String text) {
        switch (text) {
            case "break":
                return SyntaxKind.BreakKeyword;
            case "continue":
                return SyntaxKind.ContinueKeyword;
            case "else":
                return SyntaxKind.ElseKeyword;
            case "false":
                return SyntaxKind.FalseKeyword;
            case "for":
                return SyntaxKind.ForKeyword;
            case "function":
                return SyntaxKind.FunctionKeyword;
            case "if":
                return SyntaxKind.IfKeyword;
            case "let":
                return SyntaxKind.LetKeyword;
            case "return":
                return SyntaxKind.ReturnKeyword;
            case "to":
                return SyntaxKind.ToKeyword;
            case "true":
                return SyntaxKind.TrueKeyword;
            case "var":
                return SyntaxKind.VarKeyword;
            case "while":
                return SyntaxKind.WhileKeyword;
            case "do":
                return SyntaxKind.DoKeyword;
            default:
                return SyntaxKind.IdentifierToken;
        }
    }

    public static List<SyntaxKind> getUnaryOperatorKinds() {
        return Arrays.stream(SyntaxKind.values()).filter(kind -> getUnaryOperatorPrecedence(kind) > 0).toList();
    }

    public static List<SyntaxKind> getBinaryOperatorKinds() {
        return Arrays.stream(SyntaxKind.values()).filter(kind -> getBinaryOperatorPrecedence(kind) > 0).toList();
    }

    public static String getText(SyntaxKind kind) {
        switch (kind) {
            case PlusToken:
                return "+";
             case PlusEqualsToken:
                return "+=";
            case MinusToken:
                return "-";
            case MinusEqualsToken:
                return "-=";
            case StarToken:
                return "*";
            case StarEqualsToken:
                return "*=";
            case SlashToken:
                return "/";
            case SlashEqualsToken:
                return "/=";
            case BangToken:
                return "!";
            case EqualsToken:
                return "=";
            case TildeToken:
                return "~";
            case LessToken:
                return "<";
            case LessOrEqualsToken:
                return "<=";
            case GreaterToken:
                return ">";
            case GreaterOrEqualsToken:
                return ">=";
            case AmpersandToken:
                return "&";
            case AmpersandAmpersandToken:
                return "&&";
            case AmpersandEqualsToken:
                return "&=";
            case PipeToken:
                return "|";
            case PipeEqualsToken:
                return "|=";
            case PipePipeToken:
                return "||";
            case HatToken:
                return "^";
            case HatEqualsToken:
                return "^=";
            case EqualsEqualsToken:
                return "==";
            case BangEqualsToken:
                return "!=";
            case OpenParenthesisToken:
                return "(";
            case CloseParenthesisToken:
                return ")";
            case OpenBraceToken:
                return "{";
            case CloseBraceToken:
                return "}";
            case ColonToken:
                return ":";
            case CommaToken:
                return ",";
            case BreakKeyword:
                return "break";
            case ContinueKeyword:
                return "continue";
            case ElseKeyword:
                return "else";
            case FalseKeyword:
                return "false";
            case ForKeyword:
                return "for";
            case FunctionKeyword:
                return "function";
            case IfKeyword:
                return "if";
            case LetKeyword:
                return "let";
            case ReturnKeyword:
                return "return";
            case ToKeyword:
                return "to";
            case TrueKeyword:
                return "true";
            case VarKeyword:
                return "var";
            case WhileKeyword:
                return "while";
            case DoKeyword:
                return "do";
            default:
                return null;
        }
    }

    public static boolean isTrivia(SyntaxKind kind) {
        switch (kind) {
            case SkippedTextTrivia:
            case LineBreakTrivia:
            case WhitespaceTrivia:
            case SingleLineCommentTrivia:
            case MultiLineCommentTrivia:
                return true;
            default:
                return false;
        }
    }

    public static boolean isKeyword(SyntaxKind kind) {
        return kind.toString().endsWith("Keyword");
    }

    public static boolean isToken(SyntaxKind kind) {
        return !isTrivia(kind) &&
               (isKeyword(kind) || kind.toString().endsWith("Token"));
    }
    public static SyntaxKind getBinaryOperatorOfAssignmentOperator(SyntaxKind kind) {
        switch(kind) {
            case PlusEqualsToken:
                return SyntaxKind.PlusToken;
            case MinusEqualsToken:
                return SyntaxKind.MinusToken;
            case StarEqualsToken:
                return SyntaxKind.StarToken;
            case SlashEqualsToken:
                return SyntaxKind.SlashToken;
            case AmpersandEqualsToken:
                return SyntaxKind.AmpersandToken;
            case PipeEqualsToken:
                return SyntaxKind.PipeToken;
            case HatEqualsToken:
                return SyntaxKind.HatToken;
            default:
                throw new IllegalStateException("Unexpected syntax: '" + kind + "'");
        }
    }
}
