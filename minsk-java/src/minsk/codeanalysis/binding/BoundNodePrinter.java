package minsk.codeanalysis.binding;

import minsk.codeanalysis.symbols.TypeSymbol;
import minsk.codeanalysis.syntax.SyntaxFacts;
import minsk.codeanalysis.syntax.SyntaxKind;
import minsk.io.TextWriter;

public final class BoundNodePrinter {
    private BoundNodePrinter() {
    }

    public static void writeTo(BoundNode node, TextWriter writer) {
        switch (node.kind()) {
            case BlockStatement:
                writeBlockStatement((BoundBlockStatement) node, writer);
                break;
            case NopStatement:
                writeNopStatement((BoundNopStatement) node, writer);
                break;
            case VariableDeclaration:
                writeVariableDeclaration((BoundVariableDeclaration) node, writer);
                break;
            case IfStatement:
                writeIfStatement((BoundIfStatement) node, writer);
                break;
            case WhileStatement:
                writeWhileStatement((BoundWhileStatement) node, writer);
                break;
            case DoWhileStatement:
                writeDoWhileStatement((BoundDoWhileStatement) node, writer);
                break;
            case ForStatement:
                writeForStatement((BoundForStatement) node, writer);
                break;
            case LabelStatement:
                writeLabelStatement((BoundLabelStatement) node, writer);
                break;
            case GotoStatement:
                writeGotoStatement((BoundGotoStatement) node, writer);
                break;
            case ConditionalGotoStatement:
                writeConditionalGotoStatement((BoundConditionalGotoStatement) node, writer);
                break;
            case ReturnStatement:
                writeReturnStatement((BoundReturnStatement) node, writer);
                break;
            case ExpressionStatement:
                writeExpressionStatement((BoundExpressionStatement) node, writer);
                break;
            case ErrorExpression:
                writeErrorExpression((BoundErrorExpression) node, writer);
                break;
            case LiteralExpression:
                writeLiteralExpression((BoundLiteralExpression) node, writer);
                break;
            case VariableExpression:
                writeVariableExpression((BoundVariableExpression) node, writer);
                break;
            case AssignmentExpression:
                writeAssignmentExpression((BoundAssignmentExpression) node, writer);
                break;
            case CompoundAssignmentExpression:
                writeCompoundAssignmentExpression((BoundCompoundAssignmentExpression) node, writer);
                break;
            case UnaryExpression:
                writeUnaryExpression((BoundUnaryExpression) node, writer);
                break;
            case BinaryExpression:
                writeBinaryExpression((BoundBinaryExpression) node, writer);
                break;
            case CallExpression:
                writeCallExpression((BoundCallExpression) node, writer);
                break;
            case ConversionExpression:
                writeConversionExpression((BoundConversionExpression) node, writer);
                break;
            default:
                throw new IllegalStateException("Unexpected node " + node.kind());
        }
    }

    private static void writeNestedStatement(TextWriter writer, BoundStatement node) {
        var needsIndentation = !(node instanceof BoundBlockStatement);

        if (needsIndentation)
            writer.setIndent(writer.indent() + 1);

        writeTo(node, writer);

        if (needsIndentation)
            writer.setIndent(writer.indent() - 1);
    }

    private static void writeNestedExpression(TextWriter writer, int parentPrecedence, BoundExpression expression) {
        if (expression instanceof BoundUnaryExpression unary)
            writeNestedExpression(writer, parentPrecedence, SyntaxFacts.getUnaryOperatorPrecedence(unary.op().syntaxKind()), unary);
        else if (expression instanceof BoundBinaryExpression binary)
            writeNestedExpression(writer, parentPrecedence, SyntaxFacts.getBinaryOperatorPrecedence(binary.op().syntaxKind()), binary);
        else
            writeTo(expression, writer);
    }

    private static void writeNestedExpression(TextWriter writer, int parentPrecedence, int currentPrecedence, BoundExpression expression) {
        var needsParenthesis = parentPrecedence >= currentPrecedence;

        if (needsParenthesis)
            writer.writePunctuation(SyntaxKind.OpenParenthesisToken);

        writeTo(expression, writer);

        if (needsParenthesis)
            writer.writePunctuation(SyntaxKind.CloseParenthesisToken);
    }

    private static void writeBlockStatement(BoundBlockStatement node, TextWriter writer) {
        writer.writePunctuation(SyntaxKind.OpenBraceToken);
        writer.writeLine();
        writer.setIndent(writer.indent() + 1);

        for (var s : node.statements())
            writeTo(s, writer);

        writer.setIndent(writer.indent() - 1);
        writer.writePunctuation(SyntaxKind.CloseBraceToken);
        writer.writeLine();
    }

    private static void writeNopStatement(BoundNopStatement node, TextWriter writer) {
        writer.writeKeyword("nop");
        writer.writeLine();
    }

    private static void writeVariableDeclaration(BoundVariableDeclaration node, TextWriter writer) {
        writer.writeKeyword(node.variable().isReadOnly() ? SyntaxKind.LetKeyword : SyntaxKind.VarKeyword);
        writer.writeSpace();
        writer.writeIdentifier(node.variable().name());
        writer.writeSpace();
        writer.writePunctuation(SyntaxKind.EqualsToken);
        writer.writeSpace();
        writeTo(node.initializer(), writer);
        writer.writeLine();
    }

    private static void writeIfStatement(BoundIfStatement node, TextWriter writer) {
        writer.writeKeyword(SyntaxKind.IfKeyword);
        writer.writeSpace();
        writeTo(node.condition(), writer);
        writer.writeLine();
        writeNestedStatement(writer, node.thenStatement());

        if (node.elseStatement() != null) {
            writer.writeKeyword(SyntaxKind.ElseKeyword);
            writer.writeLine();
            writeNestedStatement(writer, node.elseStatement());
        }
    }

    private static void writeWhileStatement(BoundWhileStatement node, TextWriter writer) {
        writer.writeKeyword(SyntaxKind.WhileKeyword);
        writer.writeSpace();
        writeTo(node.condition(), writer);
        writer.writeLine();
        writeNestedStatement(writer, node.body());
    }

    private static void writeDoWhileStatement(BoundDoWhileStatement node, TextWriter writer) {
        writer.writeKeyword(SyntaxKind.DoKeyword);
        writer.writeLine();
        writeNestedStatement(writer, node.body());
        writer.writeKeyword(SyntaxKind.WhileKeyword);
        writer.writeSpace();
        writeTo(node.condition(), writer);
        writer.writeLine();
    }

    private static void writeForStatement(BoundForStatement node, TextWriter writer) {
        writer.writeKeyword(SyntaxKind.ForKeyword);
        writer.writeSpace();
        writer.writeIdentifier(node.variable().name());
        writer.writeSpace();
        writer.writePunctuation(SyntaxKind.EqualsToken);
        writer.writeSpace();
        writeTo(node.lowerBound(), writer);
        writer.writeSpace();
        writer.writeKeyword(SyntaxKind.ToKeyword);
        writer.writeSpace();
        writeTo(node.upperBound(), writer);
        writer.writeLine();
        writeNestedStatement(writer, node.body());
    }

    private static void writeLabelStatement(BoundLabelStatement node, TextWriter writer) {
        var unindent = writer.indent() > 0;
        if (unindent)
            writer.setIndent(writer.indent() - 1);

        writer.writePunctuation(node.label().name());
        writer.writePunctuation(SyntaxKind.ColonToken);
        writer.writeLine();

        if (unindent)
            writer.setIndent(writer.indent() + 1);
    }

    private static void writeGotoStatement(BoundGotoStatement node, TextWriter writer) {
        writer.writeKeyword("goto"); // goto 不是 Minsk 的关键字，没有对应的 SyntaxKind
        writer.writeSpace();
        writer.writeIdentifier(node.label().name());
        writer.writeLine();
    }

    private static void writeConditionalGotoStatement(BoundConditionalGotoStatement node, TextWriter writer) {
        writer.writeKeyword("goto"); // goto 不是 Minsk 的关键字，没有对应的 SyntaxKind
        writer.writeSpace();
        writer.writeIdentifier(node.label().name());
        writer.writeSpace();
        writer.writeKeyword(node.jumpIfTrue() ? "if" : "unless");
        writer.writeSpace();
        writeTo(node.condition(), writer);
        writer.writeLine();
    }

    private static void writeReturnStatement(BoundReturnStatement node, TextWriter writer) {
        writer.writeKeyword(SyntaxKind.ReturnKeyword);
        if (node.expression() != null) {
            writer.writeSpace();
            writeTo(node.expression(), writer);
        }
        writer.writeLine();
    }

    private static void writeExpressionStatement(BoundExpressionStatement node, TextWriter writer) {
        writeTo(node.expression(), writer);
        writer.writeLine();
    }

    private static void writeErrorExpression(BoundErrorExpression node, TextWriter writer) {
        writer.writeKeyword("?");
    }

    private static void writeLiteralExpression(BoundLiteralExpression node, TextWriter writer) {
        var value = node.value().toString();

        if (node.type() == TypeSymbol.Bool) {
            writer.writeKeyword((boolean) node.value() ? SyntaxKind.TrueKeyword : SyntaxKind.FalseKeyword);
        } else if (node.type() == TypeSymbol.Int) {
            writer.writeNumber(value);
        } else if (node.type() == TypeSymbol.String) {
            value = "\"" + value.replace("\"", "\"\"") + "\"";
            writer.writeString(value);
        } else {
            throw new IllegalStateException("Unexpected type " + node.type());
        }
    }

    private static void writeVariableExpression(BoundVariableExpression node, TextWriter writer) {
        writer.writeIdentifier(node.variable().name());
    }

    private static void writeAssignmentExpression(BoundAssignmentExpression node, TextWriter writer) {
        writer.writeIdentifier(node.variable().name());
        writer.writeSpace();
        writer.writePunctuation(SyntaxKind.EqualsToken);
        writer.writeSpace();
        writeTo(node.expression(), writer);
    }

    private static void writeCompoundAssignmentExpression(BoundCompoundAssignmentExpression node, TextWriter writer) {
        writer.writeIdentifier(node.variable().name());
        writer.writeSpace();
        writer.writePunctuation(node.op().syntaxKind());
        writer.writePunctuation(SyntaxKind.EqualsToken);
        writer.writeSpace();
        writeTo(node.expression(), writer);
    }

    private static void writeUnaryExpression(BoundUnaryExpression node, TextWriter writer) {
        var precedence = SyntaxFacts.getUnaryOperatorPrecedence(node.op().syntaxKind());

        writer.writePunctuation(node.op().syntaxKind());
        writeNestedExpression(writer, precedence, node.operand());
    }

    private static void writeBinaryExpression(BoundBinaryExpression node, TextWriter writer) {
        var precedence = SyntaxFacts.getBinaryOperatorPrecedence(node.op().syntaxKind());

        writeNestedExpression(writer, precedence, node.left());
        writer.writeSpace();
        writer.writePunctuation(node.op().syntaxKind());
        writer.writeSpace();
        writeNestedExpression(writer, precedence, node.right());
    }

    private static void writeCallExpression(BoundCallExpression node, TextWriter writer) {
        writer.writeIdentifier(node.function().name());
        writer.writePunctuation(SyntaxKind.OpenParenthesisToken);

        var isFirst = true;
        for (var argument : node.arguments()) {
            if (isFirst) {
                isFirst = false;
            } else {
                writer.writePunctuation(SyntaxKind.CommaToken);
                writer.writeSpace();
            }

            writeTo(argument, writer);
        }

        writer.writePunctuation(SyntaxKind.CloseParenthesisToken);
    }

    private static void writeConversionExpression(BoundConversionExpression node, TextWriter writer) {
        writer.writeIdentifier(node.type().name());
        writer.writePunctuation(SyntaxKind.OpenParenthesisToken);
        writeTo(node.expression(), writer);
        writer.writePunctuation(SyntaxKind.CloseParenthesisToken);
    }
}
