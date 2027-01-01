package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

import minsk.codeanalysis.DiagnosticBag;
import minsk.codeanalysis.text.SourceText;

/**
 * 语法分析器：手写递归下降，每种语句一个方法，所有运算符共用 parseBinaryExpression 一个方法。
 * 遇到错误不抛异常：matchToken 记下错误，补一个假的 token，继续往下分析，所以一次能报出多个错误。
 */
public final class Parser {
    private final DiagnosticBag diagnostics = new DiagnosticBag();
    private final SyntaxTree syntaxTree;
    private final SourceText text;
    private final List<SyntaxToken> tokens;
    private int position;

    public Parser(SyntaxTree syntaxTree) {
        var tokens = new ArrayList<SyntaxToken>();
        var badTokens = new ArrayList<SyntaxToken>();

        var lexer = new Lexer(syntaxTree);
        SyntaxToken token;
        do {
            token = lexer.lex();

            if (token.kind() == SyntaxKind.BadToken) {
                badTokens.add(token);
            } else {
                if (badTokens.size() > 0) {
                    var leadingTrivia = new ArrayList<>(token.leadingTrivia());
                    var index = 0;

                    for (var badToken : badTokens) {
                        for (var lt : badToken.leadingTrivia())
                            leadingTrivia.add(index++, lt);

                        var trivia = new SyntaxTrivia(syntaxTree, SyntaxKind.SkippedTextTrivia, badToken.position(), badToken.text());
                        leadingTrivia.add(index++, trivia);

                        for (var tt : badToken.trailingTrivia())
                            leadingTrivia.add(index++, tt);
                    }

                    badTokens.clear();
                    token = new SyntaxToken(token.syntaxTree(), token.kind(), token.position(), token.text(), token.value(), List.copyOf(leadingTrivia), token.trailingTrivia());
                }

                tokens.add(token);
            }
        } while (token.kind() != SyntaxKind.EndOfFileToken);

        this.syntaxTree = syntaxTree;
        this.text = syntaxTree.text();
        this.tokens = List.copyOf(tokens);
        diagnostics.addAll(lexer.diagnostics().toList());
    }

    public DiagnosticBag diagnostics() {
        return diagnostics;
    }

    private SyntaxToken peek(int offset) {
        var index = position + offset;
        if (index >= tokens.size())
            return tokens.get(tokens.size() - 1);

        return tokens.get(index);
    }

    private SyntaxToken current() {
        return peek(0);
    }

    private SyntaxToken nextToken() {
        var current = current();
        position++;
        return current;
    }

    private SyntaxToken matchToken(SyntaxKind kind) {
        if (current().kind() == kind)
            return nextToken();

        diagnostics.reportUnexpectedToken(current().location(), current().kind(), kind);
        return new SyntaxToken(syntaxTree, kind, current().position(), null, null, List.of(), List.of());
    }

    public CompilationUnitSyntax parseCompilationUnit() {
        var members = parseMembers();
        var endOfFileToken = matchToken(SyntaxKind.EndOfFileToken);
        return new CompilationUnitSyntax(syntaxTree, members, endOfFileToken);
    }

    private List<MemberSyntax> parseMembers() {
        var members = new ArrayList<MemberSyntax>();

        while (current().kind() != SyntaxKind.EndOfFileToken) {
            var startToken = current();

            var member = parseMember();
            members.add(member);

            // 如果一个 token 都没消费掉，就跳过当前 token，避免死循环。
            // 不用再报错：刚才尝试解析表达式语句时已经报过了。
            if (current() == startToken)
                nextToken();
        }

        return List.copyOf(members);
    }

    private MemberSyntax parseMember() {
        if (current().kind() == SyntaxKind.FunctionKeyword)
            return parseFunctionDeclaration();

        return parseGlobalStatement();
    }

    private MemberSyntax parseFunctionDeclaration() {
        var functionKeyword = matchToken(SyntaxKind.FunctionKeyword);
        var identifier = matchToken(SyntaxKind.IdentifierToken);
        var openParenthesisToken = matchToken(SyntaxKind.OpenParenthesisToken);
        var parameters = parseParameterList();
        var closeParenthesisToken = matchToken(SyntaxKind.CloseParenthesisToken);
        var type = parseOptionalTypeClause();
        var body = parseBlockStatement();
        return new FunctionDeclarationSyntax(syntaxTree, functionKeyword, identifier, openParenthesisToken, parameters, closeParenthesisToken, type, body);
    }

    private SeparatedSyntaxList<ParameterSyntax> parseParameterList() {
        var nodesAndSeparators = new ArrayList<SyntaxNode>();

        var parseNextParameter = true;
        while (parseNextParameter &&
               current().kind() != SyntaxKind.CloseParenthesisToken &&
               current().kind() != SyntaxKind.EndOfFileToken) {
            var parameter = parseParameter();
            nodesAndSeparators.add(parameter);

            if (current().kind() == SyntaxKind.CommaToken) {
                var comma = matchToken(SyntaxKind.CommaToken);
                nodesAndSeparators.add(comma);
            } else {
                parseNextParameter = false;
            }
        }

        return new SeparatedSyntaxList<ParameterSyntax>(List.copyOf(nodesAndSeparators));
    }

    private ParameterSyntax parseParameter() {
        var identifier = matchToken(SyntaxKind.IdentifierToken);
        var type = parseTypeClause();
        return new ParameterSyntax(syntaxTree, identifier, type);
    }

    private MemberSyntax parseGlobalStatement() {
        var statement = parseStatement();
        return new GlobalStatementSyntax(syntaxTree, statement);
    }

    private StatementSyntax parseStatement() {
        switch (current().kind()) {
            case OpenBraceToken:
                return parseBlockStatement();
            case LetKeyword:
            case VarKeyword:
                return parseVariableDeclaration();
            case IfKeyword:
                return parseIfStatement();
            case WhileKeyword:
                return parseWhileStatement();
            case DoKeyword:
                return parseDoWhileStatement();
            case ForKeyword:
                return parseForStatement();
            case BreakKeyword:
                return parseBreakStatement();
            case ContinueKeyword:
                return parseContinueStatement();
            case ReturnKeyword:
                return parseReturnStatement();
            default:
                return parseExpressionStatement();
        }
    }

    private BlockStatementSyntax parseBlockStatement() {
        var statements = new ArrayList<StatementSyntax>();

        var openBraceToken = matchToken(SyntaxKind.OpenBraceToken);

        while (current().kind() != SyntaxKind.EndOfFileToken &&
               current().kind() != SyntaxKind.CloseBraceToken) {
            var startToken = current();

            var statement = parseStatement();
            statements.add(statement);

            // 同上：没有消费 token 就跳过一个，避免死循环
            if (current() == startToken)
                nextToken();
        }

        var closeBraceToken = matchToken(SyntaxKind.CloseBraceToken);

        return new BlockStatementSyntax(syntaxTree, openBraceToken, List.copyOf(statements), closeBraceToken);
    }

    private StatementSyntax parseVariableDeclaration() {
        var expected = current().kind() == SyntaxKind.LetKeyword ? SyntaxKind.LetKeyword : SyntaxKind.VarKeyword;
        var keyword = matchToken(expected);
        var identifier = matchToken(SyntaxKind.IdentifierToken);
        var typeClause = parseOptionalTypeClause();
        var equals = matchToken(SyntaxKind.EqualsToken);
        var initializer = parseExpression();
        return new VariableDeclarationSyntax(syntaxTree, keyword, identifier, typeClause, equals, initializer);
    }

    private TypeClauseSyntax parseOptionalTypeClause() {
        if (current().kind() != SyntaxKind.ColonToken)
            return null;

        return parseTypeClause();
    }

    private TypeClauseSyntax parseTypeClause() {
        var colonToken = matchToken(SyntaxKind.ColonToken);
        var identifier = matchToken(SyntaxKind.IdentifierToken);
        return new TypeClauseSyntax(syntaxTree, colonToken, identifier);
    }

    private StatementSyntax parseIfStatement() {
        var keyword = matchToken(SyntaxKind.IfKeyword);
        var condition = parseExpression();
        var statement = parseStatement();
        var elseClause = parseOptionalElseClause();
        return new IfStatementSyntax(syntaxTree, keyword, condition, statement, elseClause);
    }

    private ElseClauseSyntax parseOptionalElseClause() {
        if (current().kind() != SyntaxKind.ElseKeyword)
            return null;

        var keyword = nextToken();
        var statement = parseStatement();
        return new ElseClauseSyntax(syntaxTree, keyword, statement);
    }

    private StatementSyntax parseWhileStatement() {
        var keyword = matchToken(SyntaxKind.WhileKeyword);
        var condition = parseExpression();
        var body = parseStatement();
        return new WhileStatementSyntax(syntaxTree, keyword, condition, body);
    }

    private StatementSyntax parseDoWhileStatement() {
        var doKeyword = matchToken(SyntaxKind.DoKeyword);
        var body = parseStatement();
        var whileKeyword = matchToken(SyntaxKind.WhileKeyword);
        var condition = parseExpression();
        return new DoWhileStatementSyntax(syntaxTree, doKeyword, body, whileKeyword, condition);
    }

    private StatementSyntax parseForStatement() {
        var keyword = matchToken(SyntaxKind.ForKeyword);
        var identifier = matchToken(SyntaxKind.IdentifierToken);
        var equalsToken = matchToken(SyntaxKind.EqualsToken);
        var lowerBound = parseExpression();
        var toKeyword = matchToken(SyntaxKind.ToKeyword);
        var upperBound = parseExpression();
        var body = parseStatement();
        return new ForStatementSyntax(syntaxTree, keyword, identifier, equalsToken, lowerBound, toKeyword, upperBound, body);
    }

    private StatementSyntax parseBreakStatement() {
        var keyword = matchToken(SyntaxKind.BreakKeyword);
        return new BreakStatementSyntax(syntaxTree, keyword);
    }

    private StatementSyntax parseContinueStatement() {
        var keyword = matchToken(SyntaxKind.ContinueKeyword);
        return new ContinueStatementSyntax(syntaxTree, keyword);
    }

    private StatementSyntax parseReturnStatement() {
        var keyword = matchToken(SyntaxKind.ReturnKeyword);
        var keywordLine = text.getLineIndex(keyword.span().start());
        var currentLine = text.getLineIndex(current().span().start());
        var isEof = current().kind() == SyntaxKind.EndOfFileToken;
        var sameLine = !isEof && keywordLine == currentLine;
        var expression = sameLine ? parseExpression() : null;
        return new ReturnStatementSyntax(syntaxTree, keyword, expression);
    }

    private ExpressionStatementSyntax parseExpressionStatement() {
        var expression = parseExpression();
        return new ExpressionStatementSyntax(syntaxTree, expression);
    }

    private ExpressionSyntax parseExpression() {
        return parseAssignmentExpression();
    }

    private ExpressionSyntax parseAssignmentExpression() {
        if (peek(0).kind() == SyntaxKind.IdentifierToken) {
            switch (peek(1).kind()) {
                case PlusEqualsToken:
                case MinusEqualsToken:
                case StarEqualsToken:
                case SlashEqualsToken:
                case AmpersandEqualsToken:
                case PipeEqualsToken:
                case HatEqualsToken:
                case EqualsToken:
                    var identifierToken = nextToken();
                    var operatorToken = nextToken();
                    var right = parseAssignmentExpression();
                    return new AssignmentExpressionSyntax(syntaxTree, identifierToken, operatorToken, right);
            }
        }
        return parseBinaryExpression(0);
    }

    /**
     * 用一个方法处理所有一元、二元运算符，优先级查 {@link SyntaxFacts} 里的表。
     *
     * 循环的条件是"当前运算符比 parentPrecedence 更紧"：
     *   1 + 2 * 3   解析 + 的右边时 parentPrecedence = 4，看到 *（5 > 4），继续吃，得到 1 + (2 * 3)
     *   1 - 2 - 3   解析第一个 - 的右边时 parentPrecedence = 4，看到 -（4 <= 4），停下，得到 (1 - 2) - 3
     */
    private ExpressionSyntax parseBinaryExpression(int parentPrecedence) {
        ExpressionSyntax left;
        var unaryOperatorPrecedence = SyntaxFacts.getUnaryOperatorPrecedence(current().kind());
        if (unaryOperatorPrecedence != 0 && unaryOperatorPrecedence >= parentPrecedence) {
            var operatorToken = nextToken();
            var operand = parseBinaryExpression(unaryOperatorPrecedence);
            left = new UnaryExpressionSyntax(syntaxTree, operatorToken, operand);
        } else {
            left = parsePrimaryExpression();
        }

        while (true) {
            var precedence = SyntaxFacts.getBinaryOperatorPrecedence(current().kind());
            if (precedence == 0 || precedence <= parentPrecedence)
                break;

            var operatorToken = nextToken();
            var right = parseBinaryExpression(precedence);
            left = new BinaryExpressionSyntax(syntaxTree, left, operatorToken, right);
        }

        return left;
    }

    private ExpressionSyntax parsePrimaryExpression() {
        switch (current().kind()) {
            case OpenParenthesisToken:
                return parseParenthesizedExpression();

            case FalseKeyword:
            case TrueKeyword:
                return parseBooleanLiteral();

            case NumberToken:
                return parseNumberLiteral();

            case StringToken:
                return parseStringLiteral();

            case IdentifierToken:
            default:
                return parseNameOrCallExpression();
        }
    }

    private ExpressionSyntax parseParenthesizedExpression() {
        var left = matchToken(SyntaxKind.OpenParenthesisToken);
        var expression = parseExpression();
        var right = matchToken(SyntaxKind.CloseParenthesisToken);
        return new ParenthesizedExpressionSyntax(syntaxTree, left, expression, right);
    }

    private ExpressionSyntax parseBooleanLiteral() {
        var isTrue = current().kind() == SyntaxKind.TrueKeyword;
        var keywordToken = isTrue ? matchToken(SyntaxKind.TrueKeyword) : matchToken(SyntaxKind.FalseKeyword);
        return new LiteralExpressionSyntax(syntaxTree, keywordToken, isTrue);
    }

    private ExpressionSyntax parseNumberLiteral() {
        var numberToken = matchToken(SyntaxKind.NumberToken);
        return new LiteralExpressionSyntax(syntaxTree, numberToken);
    }

    private ExpressionSyntax parseStringLiteral() {
        var stringToken = matchToken(SyntaxKind.StringToken);
        return new LiteralExpressionSyntax(syntaxTree, stringToken);
    }

    private ExpressionSyntax parseNameOrCallExpression() {
        if (peek(0).kind() == SyntaxKind.IdentifierToken && peek(1).kind() == SyntaxKind.OpenParenthesisToken)
            return parseCallExpression();

        return parseNameExpression();
    }

    private ExpressionSyntax parseCallExpression() {
        var identifier = matchToken(SyntaxKind.IdentifierToken);
        var openParenthesisToken = matchToken(SyntaxKind.OpenParenthesisToken);
        var arguments = parseArguments();
        var closeParenthesisToken = matchToken(SyntaxKind.CloseParenthesisToken);
        return new CallExpressionSyntax(syntaxTree, identifier, openParenthesisToken, arguments, closeParenthesisToken);
    }

    private SeparatedSyntaxList<ExpressionSyntax> parseArguments() {
        var nodesAndSeparators = new ArrayList<SyntaxNode>();

        var parseNextArgument = true;
        while (parseNextArgument &&
               current().kind() != SyntaxKind.CloseParenthesisToken &&
               current().kind() != SyntaxKind.EndOfFileToken) {
            var expression = parseExpression();
            nodesAndSeparators.add(expression);

            if (current().kind() == SyntaxKind.CommaToken) {
                var comma = matchToken(SyntaxKind.CommaToken);
                nodesAndSeparators.add(comma);
            } else {
                parseNextArgument = false;
            }
        }

        return new SeparatedSyntaxList<ExpressionSyntax>(List.copyOf(nodesAndSeparators));
    }

    private ExpressionSyntax parseNameExpression() {
        var identifierToken = matchToken(SyntaxKind.IdentifierToken);
        return new NameExpressionSyntax(syntaxTree, identifierToken);
    }
}
