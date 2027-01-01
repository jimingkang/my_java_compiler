package minsk.codeanalysis.binding;

import java.util.List;

import minsk.codeanalysis.symbols.LocalVariableSymbol;
import minsk.codeanalysis.symbols.TypeSymbol;
import minsk.codeanalysis.symbols.VariableSymbol;
import minsk.codeanalysis.syntax.SyntaxKind;
import minsk.codeanalysis.syntax.SyntaxNode;

/** 造绑定树节点的简写，配合 static import 使用。goto、while 是 Java 关键字，所以改叫 jump、whileLoop。 */
public final class BoundNodeFactory {
    private BoundNodeFactory() {
    }

    public static BoundBlockStatement block(SyntaxNode syntax, BoundStatement... statements) {
        return new BoundBlockStatement(syntax, List.of(statements));
    }

    public static BoundVariableDeclaration variableDeclaration(SyntaxNode syntax, VariableSymbol symbol, BoundExpression initializer) {
        return new BoundVariableDeclaration(syntax, symbol, initializer);
    }

    public static BoundVariableDeclaration variableDeclaration(SyntaxNode syntax, String name, BoundExpression initializer) {
        return variableDeclarationInternal(syntax, name, initializer, false);
    }

    public static BoundVariableDeclaration constantDeclaration(SyntaxNode syntax, String name, BoundExpression initializer) {
        return variableDeclarationInternal(syntax, name, initializer, true);
    }

    private static BoundVariableDeclaration variableDeclarationInternal(SyntaxNode syntax, String name, BoundExpression initializer, boolean isReadOnly) {
        var local = new LocalVariableSymbol(name, isReadOnly, initializer.type(), initializer.constantValue());
        return new BoundVariableDeclaration(syntax, local, initializer);
    }

    public static BoundWhileStatement whileLoop(SyntaxNode syntax, BoundExpression condition, BoundStatement body, BoundLabel breakLabel, BoundLabel continueLabel) {
        return new BoundWhileStatement(syntax, condition, body, breakLabel, continueLabel);
    }

    public static BoundGotoStatement jump(SyntaxNode syntax, BoundLabel label) {
        return new BoundGotoStatement(syntax, label);
    }

    public static BoundConditionalGotoStatement gotoTrue(SyntaxNode syntax, BoundLabel label, BoundExpression condition) {
        return new BoundConditionalGotoStatement(syntax, label, condition, true);
    }

    public static BoundConditionalGotoStatement gotoFalse(SyntaxNode syntax, BoundLabel label, BoundExpression condition) {
        return new BoundConditionalGotoStatement(syntax, label, condition, false);
    }

    public static BoundLabelStatement label(SyntaxNode syntax, BoundLabel label) {
        return new BoundLabelStatement(syntax, label);
    }

    public static BoundNopStatement nop(SyntaxNode syntax) {
        return new BoundNopStatement(syntax);
    }

    public static BoundAssignmentExpression assignment(SyntaxNode syntax, VariableSymbol variable, BoundExpression expression) {
        return new BoundAssignmentExpression(syntax, variable, expression);
    }

    public static BoundBinaryExpression binary(SyntaxNode syntax, BoundExpression left, SyntaxKind kind, BoundExpression right) {
        var op = BoundBinaryOperator.bind(kind, left.type(), right.type());
        return binary(syntax, left, op, right);
    }

    public static BoundBinaryExpression binary(SyntaxNode syntax, BoundExpression left, BoundBinaryOperator op, BoundExpression right) {
        return new BoundBinaryExpression(syntax, left, op, right);
    }

    public static BoundBinaryExpression add(SyntaxNode syntax, BoundExpression left, BoundExpression right) {
        return binary(syntax, left, SyntaxKind.PlusToken, right);
    }

    public static BoundBinaryExpression lessOrEqual(SyntaxNode syntax, BoundExpression left, BoundExpression right) {
        return binary(syntax, left, SyntaxKind.LessOrEqualsToken, right);
    }

    public static BoundExpressionStatement increment(SyntaxNode syntax, BoundVariableExpression variable) {
        var increment = add(syntax, variable, literal(syntax, 1));
        var incrementAssign = new BoundAssignmentExpression(syntax, variable.variable(), increment);
        return new BoundExpressionStatement(syntax, incrementAssign);
    }

    public static BoundUnaryExpression not(SyntaxNode syntax, BoundExpression condition) {

        var op = BoundUnaryOperator.bind(SyntaxKind.BangToken, TypeSymbol.Bool);
        return new BoundUnaryExpression(syntax, op, condition);
    }

    public static BoundVariableExpression variable(SyntaxNode syntax, BoundVariableDeclaration variable) {
        return variable(syntax, variable.variable());
    }

    public static BoundVariableExpression variable(SyntaxNode syntax, VariableSymbol variable) {
        return new BoundVariableExpression(syntax, variable);
    }

    public static BoundLiteralExpression literal(SyntaxNode syntax, Object literal) {

        return new BoundLiteralExpression(syntax, literal);
    }
}
