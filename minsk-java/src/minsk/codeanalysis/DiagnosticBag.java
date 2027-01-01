package minsk.codeanalysis;

import java.util.ArrayList;
import java.util.List;

import minsk.codeanalysis.symbols.TypeSymbol;
import minsk.codeanalysis.syntax.BlockStatementSyntax;
import minsk.codeanalysis.syntax.BreakStatementSyntax;
import minsk.codeanalysis.syntax.CallExpressionSyntax;
import minsk.codeanalysis.syntax.ContinueStatementSyntax;
import minsk.codeanalysis.syntax.DoWhileStatementSyntax;
import minsk.codeanalysis.syntax.ExpressionStatementSyntax;
import minsk.codeanalysis.syntax.ForStatementSyntax;
import minsk.codeanalysis.syntax.IfStatementSyntax;
import minsk.codeanalysis.syntax.ReturnStatementSyntax;
import minsk.codeanalysis.syntax.SyntaxKind;
import minsk.codeanalysis.syntax.SyntaxNode;
import minsk.codeanalysis.syntax.VariableDeclarationSyntax;
import minsk.codeanalysis.syntax.WhileStatementSyntax;
import minsk.codeanalysis.text.TextLocation;

/** 收集诊断信息。所有报错文字都集中在这里，方便统一修改。 */
public final class DiagnosticBag {
    private final List<Diagnostic> diagnostics = new ArrayList<Diagnostic>();

    public List<Diagnostic> toList() {
        return List.copyOf(diagnostics);
    }

    public boolean isEmpty() {
        return diagnostics.isEmpty();
    }

    public void addAll(List<Diagnostic> diagnostics) {
        this.diagnostics.addAll(diagnostics);
    }

    private void reportError(TextLocation location, String message) {
        var diagnostic = Diagnostic.error(location, message);
        diagnostics.add(diagnostic);
    }

    private void reportWarning(TextLocation location, String message) {
        var diagnostic = Diagnostic.warning(location, message);
        diagnostics.add(diagnostic);
    }

    public void reportInvalidNumber(TextLocation location, String text, TypeSymbol type) {
        var message = "The number " + text + " isn't valid " + type + ".";
        reportError(location, message);
    }

    public void reportBadCharacter(TextLocation location, char character) {
        var message = "Bad character input: '" + character + "'.";
        reportError(location, message);
    }

    public void reportUnterminatedString(TextLocation location) {
        var message = "Unterminated string literal.";
        reportError(location, message);
    }

    public void reportUnterminatedMultiLineComment(TextLocation location) {
        var message = "Unterminated multi-line comment.";
        reportError(location, message);
    }

    public void reportUnexpectedToken(TextLocation location, SyntaxKind actualKind, SyntaxKind expectedKind) {
        var message = "Unexpected token <" + actualKind + ">, expected <" + expectedKind + ">.";
        reportError(location, message);
    }

    public void reportUndefinedUnaryOperator(TextLocation location, String operatorText, TypeSymbol operandType) {
        var message = "Unary operator '" + operatorText + "' is not defined for type '" + operandType + "'.";
        reportError(location, message);
    }

    public void reportUndefinedBinaryOperator(TextLocation location, String operatorText, TypeSymbol leftType, TypeSymbol rightType) {
        var message = "Binary operator '" + operatorText + "' is not defined for types '" + leftType + "' and '" + rightType + "'.";
        reportError(location, message);
    }

    public void reportParameterAlreadyDeclared(TextLocation location, String parameterName) {
        var message = "A parameter with the name '" + parameterName + "' already exists.";
        reportError(location, message);
    }

    public void reportUndefinedVariable(TextLocation location, String name) {
        var message = "Variable '" + name + "' doesn't exist.";
        reportError(location, message);
    }

    public void reportNotAVariable(TextLocation location, String name) {
        var message = "'" + name + "' is not a variable.";
        reportError(location, message);
    }

    public void reportUndefinedType(TextLocation location, String name) {
        var message = "Type '" + name + "' doesn't exist.";
        reportError(location, message);
    }

    public void reportCannotConvert(TextLocation location, TypeSymbol fromType, TypeSymbol toType) {
        var message = "Cannot convert type '" + fromType + "' to '" + (toType == null ? "" : toType) + "'.";
        reportError(location, message);
    }

    public void reportCannotConvertImplicitly(TextLocation location, TypeSymbol fromType, TypeSymbol toType) {
        var message = "Cannot convert type '" + fromType + "' to '" + (toType == null ? "" : toType) + "'. An explicit conversion exists (are you missing a cast?)";
        reportError(location, message);
    }

    public void reportSymbolAlreadyDeclared(TextLocation location, String name) {
        var message = "'" + name + "' is already declared.";
        reportError(location, message);
    }

    public void reportCannotAssign(TextLocation location, String name) {
        var message = "Variable '" + name + "' is read-only and cannot be assigned to.";
        reportError(location, message);
    }

    public void reportUndefinedFunction(TextLocation location, String name) {
        var message = "Function '" + name + "' doesn't exist.";
        reportError(location, message);
    }

    public void reportNotAFunction(TextLocation location, String name) {
        var message = "'" + name + "' is not a function.";
        reportError(location, message);
    }

    public void reportWrongArgumentCount(TextLocation location, String name, int expectedCount, int actualCount) {
        var message = "Function '" + name + "' requires " + expectedCount + " arguments but was given " + actualCount + ".";
        reportError(location, message);
    }

    public void reportExpressionMustHaveValue(TextLocation location) {
        var message = "Expression must have a value.";
        reportError(location, message);
    }

    public void reportInvalidBreakOrContinue(TextLocation location, String text) {
        var message = "The keyword '" + text + "' can only be used inside of loops.";
        reportError(location, message);
    }

    public void reportAllPathsMustReturn(TextLocation location) {
        var message = "Not all code paths return a value.";
        reportError(location, message);
    }

    public void reportInvalidReturnExpression(TextLocation location, String functionName) {
        var message = "Since the function '" + functionName + "' does not return a value the 'return' keyword cannot be followed by an expression.";
        reportError(location, message);
    }

    public void reportInvalidReturnWithValueInGlobalStatements(TextLocation location) {
        var message = "The 'return' keyword cannot be followed by an expression in global statements.";
        reportError(location, message);
    }

    public void reportMissingReturnExpression(TextLocation location, TypeSymbol returnType) {
        var message = "An expression of type '" + returnType + "' is expected.";
        reportError(location, message);
    }

    public void reportInvalidExpressionStatement(TextLocation location) {
        var message = "Only assignment and call expressions can be used as a statement.";
        reportError(location, message);
    }

    public void reportOnlyOneFileCanHaveGlobalStatements(TextLocation location) {
        var message = "At most one file can have global statements.";
        reportError(location, message);
    }

    public void reportMainMustHaveCorrectSignature(TextLocation location) {
        var message = "main must not take arguments and not return anything.";
        reportError(location, message);
    }

    public void reportCannotMixMainAndGlobalStatements(TextLocation location) {
        var message = "Cannot declare main function when global statements are used.";
        reportError(location, message);
    }

    public void reportUnreachableCode(TextLocation location) {
        var message = "Unreachable code detected.";
        reportWarning(location, message);
    }

    public void reportUnreachableCode(SyntaxNode node) {
        switch (node.kind()) {
            case BlockStatement:
                var statements = ((BlockStatementSyntax) node).statements();
                // 空的块不用报
                if (!statements.isEmpty())
                    reportUnreachableCode(statements.get(0));
                return;
            case VariableDeclaration:
                reportUnreachableCode(((VariableDeclarationSyntax) node).keyword().location());
                return;
            case IfStatement:
                reportUnreachableCode(((IfStatementSyntax) node).ifKeyword().location());
                return;
            case WhileStatement:
                reportUnreachableCode(((WhileStatementSyntax) node).whileKeyword().location());
                return;
            case DoWhileStatement:
                reportUnreachableCode(((DoWhileStatementSyntax) node).doKeyword().location());
                return;
            case ForStatement:
                reportUnreachableCode(((ForStatementSyntax) node).keyword().location());
                return;
            case BreakStatement:
                reportUnreachableCode(((BreakStatementSyntax) node).keyword().location());
                return;
            case ContinueStatement:
                reportUnreachableCode(((ContinueStatementSyntax) node).keyword().location());
                return;
            case ReturnStatement:
                reportUnreachableCode(((ReturnStatementSyntax) node).returnKeyword().location());
                return;
            case ExpressionStatement:
                var expression = ((ExpressionStatementSyntax) node).expression();
                reportUnreachableCode(expression);
                return;
            case CallExpression:
                reportUnreachableCode(((CallExpressionSyntax) node).identifier().location());
                return;
            default:
                // 与原版不同：原版没有处理赋值语句，遇到 if false { a = 1 } 会崩溃
                reportUnreachableCode(node.location());
                return;
        }
    }
}
