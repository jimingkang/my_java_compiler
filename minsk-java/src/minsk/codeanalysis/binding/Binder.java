package minsk.codeanalysis.binding;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import minsk.codeanalysis.Compilation;
import minsk.codeanalysis.Diagnostic;
import minsk.codeanalysis.DiagnosticBag;
import minsk.codeanalysis.lowering.Lowerer;
import minsk.codeanalysis.symbols.BuiltinFunctions;
import minsk.codeanalysis.symbols.FunctionSymbol;
import minsk.codeanalysis.symbols.GlobalVariableSymbol;
import minsk.codeanalysis.symbols.LocalVariableSymbol;
import minsk.codeanalysis.symbols.ParameterSymbol;
import minsk.codeanalysis.symbols.TypeSymbol;
import minsk.codeanalysis.symbols.VariableSymbol;
import minsk.codeanalysis.syntax.AssignmentExpressionSyntax;
import minsk.codeanalysis.syntax.BinaryExpressionSyntax;
import minsk.codeanalysis.syntax.BlockStatementSyntax;
import minsk.codeanalysis.syntax.BreakStatementSyntax;
import minsk.codeanalysis.syntax.CallExpressionSyntax;
import minsk.codeanalysis.syntax.ContinueStatementSyntax;
import minsk.codeanalysis.syntax.DoWhileStatementSyntax;
import minsk.codeanalysis.syntax.ExpressionStatementSyntax;
import minsk.codeanalysis.syntax.ExpressionSyntax;
import minsk.codeanalysis.syntax.ForStatementSyntax;
import minsk.codeanalysis.syntax.FunctionDeclarationSyntax;
import minsk.codeanalysis.syntax.GlobalStatementSyntax;
import minsk.codeanalysis.syntax.IfStatementSyntax;
import minsk.codeanalysis.syntax.LiteralExpressionSyntax;
import minsk.codeanalysis.syntax.NameExpressionSyntax;
import minsk.codeanalysis.syntax.ParenthesizedExpressionSyntax;
import minsk.codeanalysis.syntax.ReturnStatementSyntax;
import minsk.codeanalysis.syntax.StatementSyntax;
import minsk.codeanalysis.syntax.SyntaxFacts;
import minsk.codeanalysis.syntax.SyntaxKind;
import minsk.codeanalysis.syntax.SyntaxNode;
import minsk.codeanalysis.syntax.SyntaxToken;
import minsk.codeanalysis.syntax.SyntaxTree;
import minsk.codeanalysis.syntax.TypeClauseSyntax;
import minsk.codeanalysis.syntax.UnaryExpressionSyntax;
import minsk.codeanalysis.syntax.VariableDeclarationSyntax;
import minsk.codeanalysis.syntax.WhileStatementSyntax;
import minsk.codeanalysis.text.TextLocation;
import minsk.codeanalysis.text.TextSpan;

/**
 * 绑定器，也就是语义分析：把语法树翻译成绑定树。
 * 在这里查名字（名字 → 符号）、算类型、检查各种语义规则。
 */
public final class Binder {
    private final DiagnosticBag diagnostics = new DiagnosticBag();
    private final boolean isScript;
    private final FunctionSymbol function;

    /** 一层循环的 break / continue 跳转目标 */
    private record LoopLabels(BoundLabel breakLabel, BoundLabel continueLabel) {
    }

    private final Deque<LoopLabels> loopStack = new ArrayDeque<>();
    private int labelCounter;
    private BoundScope scope;

    private Binder(boolean isScript, BoundScope parent, FunctionSymbol function) {
        scope = new BoundScope(parent);
        this.isScript = isScript;
        this.function = function;

        if (function != null) {
            for (var p : function.parameters())
                scope.tryDeclareVariable(p);
        }
    }

    public static BoundGlobalScope bindGlobalScope(boolean isScript, BoundGlobalScope previous, List<SyntaxTree> syntaxTrees) {
        var parentScope = createParentScope(previous);
        var binder = new Binder(isScript, parentScope, null);

        for (var syntaxTree : syntaxTrees)
            binder.diagnostics().addAll(syntaxTree.diagnostics());

        if (!binder.diagnostics().isEmpty())
            return new BoundGlobalScope(previous, binder.diagnostics().toList(), null, null, List.of(), List.of(), List.of());

        // 先登记所有函数，再绑定语句，所以函数可以先调用、后定义
        for (var syntaxTree : syntaxTrees) {
            for (var member : syntaxTree.root().members()) {
                if (member instanceof FunctionDeclarationSyntax function)
                    binder.bindFunctionDeclaration(function);
            }
        }

        var globalStatements = new ArrayList<GlobalStatementSyntax>();
        var firstGlobalStatementPerSyntaxTree = new ArrayList<GlobalStatementSyntax>();

        for (var syntaxTree : syntaxTrees) {
            var isFirst = true;
            for (var member : syntaxTree.root().members()) {
                if (member instanceof GlobalStatementSyntax globalStatement) {
                    globalStatements.add(globalStatement);
                    if (isFirst)
                        firstGlobalStatementPerSyntaxTree.add(globalStatement);
                    isFirst = false;
                }
            }
        }

        var statements = new ArrayList<BoundStatement>();

        for (var globalStatement : globalStatements) {
            var statement = binder.bindGlobalStatement(globalStatement.statement());
            statements.add(statement);
        }

        // Check global statements

        if (firstGlobalStatementPerSyntaxTree.size() > 1) {
            for (var globalStatement : firstGlobalStatementPerSyntaxTree)
                binder.diagnostics().reportOnlyOneFileCanHaveGlobalStatements(globalStatement.location());
        }

        // Check for main/script with global statements

        var functions = binder.scope.getDeclaredFunctions();

        FunctionSymbol mainFunction;
        FunctionSymbol scriptFunction;

        if (isScript) {
            mainFunction = null;
            if (!globalStatements.isEmpty()) {
                scriptFunction = new FunctionSymbol("$eval", List.of(), TypeSymbol.Any, null);
            } else {
                scriptFunction = null;
            }
        } else {
            mainFunction = functions.stream().filter(f -> f.name().equals("main")).findFirst().orElse(null);
            scriptFunction = null;

            if (mainFunction != null) {
                if (mainFunction.type() != TypeSymbol.Void || !mainFunction.parameters().isEmpty())
                    binder.diagnostics().reportMainMustHaveCorrectSignature(mainFunction.declaration().identifier().location());
            }

            if (!globalStatements.isEmpty()) {
                if (mainFunction != null) {
                    binder.diagnostics().reportCannotMixMainAndGlobalStatements(mainFunction.declaration().identifier().location());

                    for (var globalStatement : firstGlobalStatementPerSyntaxTree)
                        binder.diagnostics().reportCannotMixMainAndGlobalStatements(globalStatement.location());
                } else {
                    mainFunction = new FunctionSymbol("main", List.of(), TypeSymbol.Void, null);
                }
            }
        }

        var diagnostics = new ArrayList<Diagnostic>();
        // 与原版不同：原版把上一次编译的警告也带过来，于是 REPL 里出现一次警告后，后面的输入全都不会执行
        if (previous != null)
            previous.diagnostics().stream().filter(Diagnostic::isError).forEach(diagnostics::add);
        diagnostics.addAll(binder.diagnostics().toList());

        var variables = binder.scope.getDeclaredVariables();

        return new BoundGlobalScope(previous, diagnostics, mainFunction, scriptFunction, functions, variables, List.copyOf(statements));
    }

    public static BoundProgram bindProgram(boolean isScript, BoundProgram previous, BoundGlobalScope globalScope) {
        var parentScope = createParentScope(globalScope);

        // 与原版不同：原版只要有诊断（包括警告）就返回空程序，于是带警告的程序不会执行
        if (Compilation.hasErrors(globalScope.diagnostics()))
            return new BoundProgram(previous, globalScope.diagnostics(), null, null, Map.of());

        var functionBodies = new LinkedHashMap<FunctionSymbol, BoundBlockStatement>();
        var diagnostics = new ArrayList<>(globalScope.diagnostics());

        for (var function : globalScope.functions()) {
            var binder = new Binder(isScript, parentScope, function);
            var body = binder.bindStatement(function.declaration().body());
            var loweredBody = Lowerer.lower(function, body);

            if (function.type() != TypeSymbol.Void && !ControlFlowGraph.allPathsReturn(loweredBody))
                binder.diagnostics.reportAllPathsMustReturn(function.declaration().identifier().location());

            functionBodies.put(function, loweredBody);

            diagnostics.addAll(binder.diagnostics().toList());
        }

        var compilationUnit = globalScope.statements().isEmpty()
                ? null
                : globalScope.statements().get(0).syntax().syntaxTree().root();

        if (globalScope.mainFunction() != null && !globalScope.statements().isEmpty()) {
            var body = Lowerer.lower(globalScope.mainFunction(), new BoundBlockStatement(compilationUnit, globalScope.statements()));
            functionBodies.put(globalScope.mainFunction(), body);
        } else if (globalScope.scriptFunction() != null) {
            var statements = new ArrayList<>(globalScope.statements());
            if (statements.size() == 1 &&
                statements.get(0) instanceof BoundExpressionStatement es &&
                es.expression().type() != TypeSymbol.Void) {
                statements.set(0, new BoundReturnStatement(es.expression().syntax(), es.expression()));
            } else if (!statements.isEmpty() && statements.get(statements.size() - 1).kind() != BoundNodeKind.ReturnStatement) {
                var nullValue = new BoundLiteralExpression(compilationUnit, "");
                statements.add(new BoundReturnStatement(compilationUnit, nullValue));
            }

            var body = Lowerer.lower(globalScope.scriptFunction(), new BoundBlockStatement(compilationUnit, statements));
            functionBodies.put(globalScope.scriptFunction(), body);
        }

        return new BoundProgram(previous,
                                List.copyOf(diagnostics),
                                globalScope.mainFunction(),
                                globalScope.scriptFunction(),
                                functionBodies);
    }

    private void bindFunctionDeclaration(FunctionDeclarationSyntax syntax) {
        var parameters = new ArrayList<ParameterSymbol>();

        var seenParameterNames = new HashSet<String>();

        for (var parameterSyntax : syntax.parameters()) {
            var parameterName = parameterSyntax.identifier().text();
            var parameterType = bindTypeClause(parameterSyntax.type());
            if (!seenParameterNames.add(parameterName)) {
                diagnostics.reportParameterAlreadyDeclared(parameterSyntax.location(), parameterName);
            } else {
                var parameter = new ParameterSymbol(parameterName, parameterType, parameters.size());
                parameters.add(parameter);
            }
        }

        var type = bindTypeClause(syntax.type());
        if (type == null)
            type = TypeSymbol.Void;

        var function = new FunctionSymbol(syntax.identifier().text(), List.copyOf(parameters), type, syntax);
        if (!scope.tryDeclareFunction(function))
            diagnostics.reportSymbolAlreadyDeclared(syntax.identifier().location(), function.name());
    }

    private static BoundScope createParentScope(BoundGlobalScope previous) {
        var stack = new ArrayDeque<BoundGlobalScope>();
        while (previous != null) {
            stack.push(previous);
            previous = previous.previous();
        }

        var parent = createRootScope();

        while (stack.size() > 0) {
            previous = stack.pop();
            var scope = new BoundScope(parent);

            for (var f : previous.functions())
                scope.tryDeclareFunction(f);

            for (var v : previous.variables())
                scope.tryDeclareVariable(v);

            parent = scope;
        }

        return parent;
    }

    private static BoundScope createRootScope() {
        var result = new BoundScope(null);

        for (var f : BuiltinFunctions.getAll())
            result.tryDeclareFunction(f);

        return result;
    }

    public DiagnosticBag diagnostics() {
        return diagnostics;
    }

    private BoundStatement bindErrorStatement(SyntaxNode syntax) {
        return new BoundExpressionStatement(syntax, new BoundErrorExpression(syntax));
    }

    private BoundStatement bindGlobalStatement(StatementSyntax syntax) {
        return bindStatement(syntax, true);
    }

    private BoundStatement bindStatement(StatementSyntax syntax) {
        return bindStatement(syntax, false);
    }

    private BoundStatement bindStatement(StatementSyntax syntax, boolean isGlobal) {
        var result = bindStatementInternal(syntax);

        if (!isScript || !isGlobal) {
            if (result instanceof BoundExpressionStatement es) {
                var isAllowedExpression = es.expression().kind() == BoundNodeKind.ErrorExpression ||
                                          es.expression().kind() == BoundNodeKind.AssignmentExpression ||
                                          es.expression().kind() == BoundNodeKind.CallExpression ||
                                          es.expression().kind() == BoundNodeKind.CompoundAssignmentExpression;
                if (!isAllowedExpression)
                    diagnostics.reportInvalidExpressionStatement(syntax.location());
            }
        }

        return result;
    }

    private BoundStatement bindStatementInternal(StatementSyntax syntax) {
        switch (syntax.kind()) {
            case BlockStatement:
                return bindBlockStatement((BlockStatementSyntax) syntax);
            case VariableDeclaration:
                return bindVariableDeclaration((VariableDeclarationSyntax) syntax);
            case IfStatement:
                return bindIfStatement((IfStatementSyntax) syntax);
            case WhileStatement:
                return bindWhileStatement((WhileStatementSyntax) syntax);
            case DoWhileStatement:
                return bindDoWhileStatement((DoWhileStatementSyntax) syntax);
            case ForStatement:
                return bindForStatement((ForStatementSyntax) syntax);
            case BreakStatement:
                return bindBreakStatement((BreakStatementSyntax) syntax);
            case ContinueStatement:
                return bindContinueStatement((ContinueStatementSyntax) syntax);
            case ReturnStatement:
                return bindReturnStatement((ReturnStatementSyntax) syntax);
            case ExpressionStatement:
                return bindExpressionStatement((ExpressionStatementSyntax) syntax);
            default:
                throw new IllegalStateException("Unexpected syntax " + syntax.kind());
        }
    }

    private BoundStatement bindBlockStatement(BlockStatementSyntax syntax) {
        var statements = new ArrayList<BoundStatement>();
        scope = new BoundScope(scope);

        for (var statementSyntax : syntax.statements()) {
            var statement = bindStatement(statementSyntax);
            statements.add(statement);
        }

        scope = scope.parent();

        return new BoundBlockStatement(syntax, List.copyOf(statements));
    }

    private BoundStatement bindVariableDeclaration(VariableDeclarationSyntax syntax) {
        var isReadOnly = syntax.keyword().kind() == SyntaxKind.LetKeyword;
        var type = bindTypeClause(syntax.typeClause());
        var initializer = bindExpression(syntax.initializer());
        var variableType = type != null ? type : initializer.type();
        var variable = bindVariableDeclaration(syntax.identifier(), isReadOnly, variableType, initializer.constantValue());
        var convertedInitializer = bindConversion(syntax.initializer().location(), initializer, variableType);

        return new BoundVariableDeclaration(syntax, variable, convertedInitializer);
    }

    private TypeSymbol bindTypeClause(TypeClauseSyntax syntax) {
        if (syntax == null)
            return null;

        var type = lookupType(syntax.identifier().text());
        if (type == null)
            diagnostics.reportUndefinedType(syntax.identifier().location(), syntax.identifier().text());

        return type;
    }

    private BoundStatement bindIfStatement(IfStatementSyntax syntax) {
        var condition = bindExpression(syntax.condition(), TypeSymbol.Bool);

        if (condition.constantValue() != null) {
            if (!(boolean) condition.constantValue().value())
                diagnostics.reportUnreachableCode(syntax.thenStatement());
            else if (syntax.elseClause() != null)
                diagnostics.reportUnreachableCode(syntax.elseClause().elseStatement());
        }

        var thenStatement = bindStatement(syntax.thenStatement());
        var elseStatement = syntax.elseClause() == null ? null : bindStatement(syntax.elseClause().elseStatement());
        return new BoundIfStatement(syntax, condition, thenStatement, elseStatement);
    }

    private BoundStatement bindWhileStatement(WhileStatementSyntax syntax) {
        var condition = bindExpression(syntax.condition(), TypeSymbol.Bool);

        if (condition.constantValue() != null) {
            if (!(boolean) condition.constantValue().value()) {
                diagnostics.reportUnreachableCode(syntax.body());
            }
        }

        var labels = createLoopLabels();
        var body = bindLoopBody(syntax.body(), labels);
        return new BoundWhileStatement(syntax, condition, body, labels.breakLabel(), labels.continueLabel());
    }

    private BoundStatement bindDoWhileStatement(DoWhileStatementSyntax syntax) {
        var labels = createLoopLabels();
        var body = bindLoopBody(syntax.body(), labels);
        var condition = bindExpression(syntax.condition(), TypeSymbol.Bool);
        return new BoundDoWhileStatement(syntax, body, condition, labels.breakLabel(), labels.continueLabel());
    }

    private BoundStatement bindForStatement(ForStatementSyntax syntax) {
        var lowerBound = bindExpression(syntax.lowerBound(), TypeSymbol.Int);
        var upperBound = bindExpression(syntax.upperBound(), TypeSymbol.Int);

        scope = new BoundScope(scope);

        var variable = bindVariableDeclaration(syntax.identifier(), true, TypeSymbol.Int, null);
        var labels = createLoopLabels();
        var body = bindLoopBody(syntax.body(), labels);

        scope = scope.parent();

        return new BoundForStatement(syntax, variable, lowerBound, upperBound, body, labels.breakLabel(), labels.continueLabel());
    }

    private LoopLabels createLoopLabels() {
        labelCounter++;
        return new LoopLabels(new BoundLabel("break" + labelCounter), new BoundLabel("continue" + labelCounter));
    }

    private BoundStatement bindLoopBody(StatementSyntax body, LoopLabels labels) {
        loopStack.push(labels);
        var boundBody = bindStatement(body);
        loopStack.pop();

        return boundBody;
    }

    private BoundStatement bindBreakStatement(BreakStatementSyntax syntax) {
        if (loopStack.isEmpty()) {
            diagnostics.reportInvalidBreakOrContinue(syntax.keyword().location(), syntax.keyword().text());
            return bindErrorStatement(syntax);
        }

        var breakLabel = loopStack.peek().breakLabel();
        return new BoundGotoStatement(syntax, breakLabel);
    }

    private BoundStatement bindContinueStatement(ContinueStatementSyntax syntax) {
        if (loopStack.isEmpty()) {
            diagnostics.reportInvalidBreakOrContinue(syntax.keyword().location(), syntax.keyword().text());
            return bindErrorStatement(syntax);
        }

        var continueLabel = loopStack.peek().continueLabel();
        return new BoundGotoStatement(syntax, continueLabel);
    }

    private BoundStatement bindReturnStatement(ReturnStatementSyntax syntax) {
        var expression = syntax.expression() == null ? null : bindExpression(syntax.expression());

        if (function == null) {
            if (isScript) {
                // 脚本里 return 带不带值都行
                if (expression == null)
                    expression = new BoundLiteralExpression(syntax, "");
            } else if (expression != null) {
                // main 不能返回值
                diagnostics.reportInvalidReturnWithValueInGlobalStatements(syntax.expression().location());
            }
        } else {
            if (function.type() == TypeSymbol.Void) {
                if (expression != null)
                    diagnostics.reportInvalidReturnExpression(syntax.expression().location(), function.name());
            } else {
                if (expression == null)
                    diagnostics.reportMissingReturnExpression(syntax.returnKeyword().location(), function.type());
                else
                    expression = bindConversion(syntax.expression().location(), expression, function.type());
            }
        }

        return new BoundReturnStatement(syntax, expression);
    }

    private BoundStatement bindExpressionStatement(ExpressionStatementSyntax syntax) {
        var expression = bindExpression(syntax.expression(), true);
        return new BoundExpressionStatement(syntax, expression);
    }

    private BoundExpression bindExpression(ExpressionSyntax syntax, TypeSymbol targetType) {
        return bindConversion(syntax, targetType, false);
    }

    private BoundExpression bindExpression(ExpressionSyntax syntax) {
        return bindExpression(syntax, false);
    }

    private BoundExpression bindExpression(ExpressionSyntax syntax, boolean canBeVoid) {
        var result = bindExpressionInternal(syntax);
        if (!canBeVoid && result.type() == TypeSymbol.Void) {
            diagnostics.reportExpressionMustHaveValue(syntax.location());
            return new BoundErrorExpression(syntax);
        }

        return result;
    }

    private BoundExpression bindExpressionInternal(ExpressionSyntax syntax) {
        switch (syntax.kind()) {
            case ParenthesizedExpression:
                return bindParenthesizedExpression((ParenthesizedExpressionSyntax) syntax);
            case LiteralExpression:
                return bindLiteralExpression((LiteralExpressionSyntax) syntax);
            case NameExpression:
                return bindNameExpression((NameExpressionSyntax) syntax);
            case AssignmentExpression:
                return bindAssignmentExpression((AssignmentExpressionSyntax) syntax);
            case UnaryExpression:
                return bindUnaryExpression((UnaryExpressionSyntax) syntax);
            case BinaryExpression:
                return bindBinaryExpression((BinaryExpressionSyntax) syntax);
            case CallExpression:
                return bindCallExpression((CallExpressionSyntax) syntax);
            default:
                throw new IllegalStateException("Unexpected syntax " + syntax.kind());
        }
    }

    private BoundExpression bindParenthesizedExpression(ParenthesizedExpressionSyntax syntax) {
        return bindExpression(syntax.expression());
    }

    private BoundExpression bindLiteralExpression(LiteralExpressionSyntax syntax) {
        var value = syntax.value() != null ? syntax.value() : (Object) 0;
        return new BoundLiteralExpression(syntax, value);
    }

    private BoundExpression bindNameExpression(NameExpressionSyntax syntax) {
        var name = syntax.identifierToken().text();
        if (syntax.identifierToken().isMissing()) {
            // 这个 token 是语法分析器补出来的，已经报过错了，不再重复报
            return new BoundErrorExpression(syntax);
        }

        var variable = bindVariableReference(syntax.identifierToken());
        if (variable == null)
            return new BoundErrorExpression(syntax);

        return new BoundVariableExpression(syntax, variable);
    }

    private BoundExpression bindAssignmentExpression(AssignmentExpressionSyntax syntax) {
        var name = syntax.identifierToken().text();
        var boundExpression = bindExpression(syntax.expression());

        var variable = bindVariableReference(syntax.identifierToken());
        if (variable == null)
            return boundExpression;

        if (variable.isReadOnly())
            diagnostics.reportCannotAssign(syntax.assignmentToken().location(), name);

        if (syntax.assignmentToken().kind() != SyntaxKind.EqualsToken) {
            var equivalentOperatorTokenKind = SyntaxFacts.getBinaryOperatorOfAssignmentOperator(syntax.assignmentToken().kind());
            var boundOperator = BoundBinaryOperator.bind(equivalentOperatorTokenKind, variable.type(), boundExpression.type());

            if (boundOperator == null) {
                diagnostics.reportUndefinedBinaryOperator(syntax.assignmentToken().location(), syntax.assignmentToken().text(), variable.type(), boundExpression.type());
                return new BoundErrorExpression(syntax);
            }

            var convertedExpression = bindConversion(syntax.expression().location(), boundExpression, variable.type());
            return new BoundCompoundAssignmentExpression(syntax, variable, boundOperator, convertedExpression);
        } else {
            var convertedExpression = bindConversion(syntax.expression().location(), boundExpression, variable.type());
            return new BoundAssignmentExpression(syntax, variable, convertedExpression);
        }
    }

    private BoundExpression bindUnaryExpression(UnaryExpressionSyntax syntax) {
        var boundOperand = bindExpression(syntax.operand());

        if (boundOperand.type() == TypeSymbol.Error)
            return new BoundErrorExpression(syntax);

        var boundOperator = BoundUnaryOperator.bind(syntax.operatorToken().kind(), boundOperand.type());

        if (boundOperator == null) {
            diagnostics.reportUndefinedUnaryOperator(syntax.operatorToken().location(), syntax.operatorToken().text(), boundOperand.type());
            return new BoundErrorExpression(syntax);
        }

        return new BoundUnaryExpression(syntax, boundOperator, boundOperand);
    }

    private BoundExpression bindBinaryExpression(BinaryExpressionSyntax syntax) {
        var boundLeft = bindExpression(syntax.left());
        var boundRight = bindExpression(syntax.right());

        if (boundLeft.type() == TypeSymbol.Error || boundRight.type() == TypeSymbol.Error)
            return new BoundErrorExpression(syntax);

        var boundOperator = BoundBinaryOperator.bind(syntax.operatorToken().kind(), boundLeft.type(), boundRight.type());

        if (boundOperator == null) {
            diagnostics.reportUndefinedBinaryOperator(syntax.operatorToken().location(), syntax.operatorToken().text(), boundLeft.type(), boundRight.type());
            return new BoundErrorExpression(syntax);
        }

        return new BoundBinaryExpression(syntax, boundLeft, boundOperator, boundRight);
    }

    private BoundExpression bindCallExpression(CallExpressionSyntax syntax) {
        // int(x)、string(x) 这样的写法是类型转换，不是函数调用
        var type = lookupType(syntax.identifier().text());
        if (syntax.arguments().size() == 1 && type != null)
            return bindConversion(syntax.arguments().get(0), type, true);

        var boundArguments = new ArrayList<BoundExpression>();

        for (var argument : syntax.arguments()) {
            var boundArgument = bindExpression(argument);
            boundArguments.add(boundArgument);
        }

        var symbol = scope.tryLookupSymbol(syntax.identifier().text());
        if (symbol == null) {
            diagnostics.reportUndefinedFunction(syntax.identifier().location(), syntax.identifier().text());
            return new BoundErrorExpression(syntax);
        }

        if (!(symbol instanceof FunctionSymbol function)) {
            diagnostics.reportNotAFunction(syntax.identifier().location(), syntax.identifier().text());
            return new BoundErrorExpression(syntax);
        }

        if (syntax.arguments().size() != function.parameters().size()) {
            TextSpan span;
            if (syntax.arguments().size() > function.parameters().size()) {
                SyntaxNode firstExceedingNode;
                if (function.parameters().size() > 0)
                    firstExceedingNode = syntax.arguments().getSeparator(function.parameters().size() - 1);
                else
                    firstExceedingNode = syntax.arguments().get(0);
                var lastExceedingArgument = syntax.arguments().get(syntax.arguments().size() - 1);
                span = TextSpan.fromBounds(firstExceedingNode.span().start(), lastExceedingArgument.span().end());
            } else {
                span = syntax.closeParenthesisToken().span();
            }
            var location = new TextLocation(syntax.syntaxTree().text(), span);
            diagnostics.reportWrongArgumentCount(location, function.name(), function.parameters().size(), syntax.arguments().size());
            return new BoundErrorExpression(syntax);
        }

        for (var i = 0; i < syntax.arguments().size(); i++) {
            var argumentLocation = syntax.arguments().get(i).location();
            var argument = boundArguments.get(i);
            var parameter = function.parameters().get(i);
            boundArguments.set(i, bindConversion(argumentLocation, argument, parameter.type()));
        }

        return new BoundCallExpression(syntax, function, List.copyOf(boundArguments));
    }

    private BoundExpression bindConversion(ExpressionSyntax syntax, TypeSymbol type, boolean allowExplicit) {
        var expression = bindExpression(syntax);
        return bindConversion(syntax.location(), expression, type, allowExplicit);
    }

    private BoundExpression bindConversion(TextLocation diagnosticLocation, BoundExpression expression, TypeSymbol type) {
        return bindConversion(diagnosticLocation, expression, type, false);
    }

    private BoundExpression bindConversion(TextLocation diagnosticLocation, BoundExpression expression, TypeSymbol type, boolean allowExplicit) {
        var conversion = Conversion.classify(expression.type(), type);

        if (!conversion.exists()) {
            if (expression.type() != TypeSymbol.Error && type != TypeSymbol.Error)
                diagnostics.reportCannotConvert(diagnosticLocation, expression.type(), type);

            return new BoundErrorExpression(expression.syntax());
        }

        if (!allowExplicit && conversion.isExplicit()) {
            diagnostics.reportCannotConvertImplicitly(diagnosticLocation, expression.type(), type);
        }

        if (conversion.isIdentity())
            return expression;

        return new BoundConversionExpression(expression.syntax(), type, expression);
    }

    private VariableSymbol bindVariableDeclaration(SyntaxToken identifier, boolean isReadOnly, TypeSymbol type, BoundConstant constant) {
        var name = identifier.text();
        var declare = !identifier.isMissing();
        var variable = function == null
                ? new GlobalVariableSymbol(name, isReadOnly, type, constant)
                : new LocalVariableSymbol(name, isReadOnly, type, constant);

        if (declare && !scope.tryDeclareVariable(variable))
            diagnostics.reportSymbolAlreadyDeclared(identifier.location(), name);

        return variable;
    }

    private VariableSymbol bindVariableReference(SyntaxToken identifierToken) {
        var name = identifierToken.text();
        var symbol = scope.tryLookupSymbol(name);

        if (symbol instanceof VariableSymbol variable)
            return variable;

        if (symbol == null)
            diagnostics.reportUndefinedVariable(identifierToken.location(), name);
        else
            diagnostics.reportNotAVariable(identifierToken.location(), name);

        return null;
    }

    private TypeSymbol lookupType(String name) {
        switch (name) {
            case "any":
                return TypeSymbol.Any;
            case "bool":
                return TypeSymbol.Bool;
            case "int":
                return TypeSymbol.Int;
            case "string":
                return TypeSymbol.String;
            default:
                return null;
        }
    }
}
