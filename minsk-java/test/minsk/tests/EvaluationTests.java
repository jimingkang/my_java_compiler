package minsk.tests;

import static minsk.tests.Assert.assertEquals;
import static minsk.tests.Assert.assertTrue;

import java.util.HashMap;

import minsk.codeanalysis.Compilation;
import minsk.codeanalysis.syntax.SyntaxTree;

/**
 * 端到端测试：输入源码，检查求值结果或者报错。
 *
 * 报错测试里用 [ ] 标出期望的报错位置，见 {@link AnnotatedText}。这样写比手数下标清楚得多。
 */
final class EvaluationTests {
    @Test
    void evaluatorComputesCorrectValues() {
        assertValue("1", 1);
        assertValue("+1", 1);
        assertValue("-1", -1);
        assertValue("~1", -2);
        assertValue("14 + 12", 26);
        assertValue("12 - 3", 9);
        assertValue("4 * 2", 8);
        assertValue("9 / 3", 3);
        assertValue("(10)", 10);
        assertValue("12 == 3", false);
        assertValue("3 == 3", true);
        assertValue("12 != 3", true);
        assertValue("3 != 3", false);
        assertValue("3 < 4", true);
        assertValue("5 < 4", false);
        assertValue("4 <= 4", true);
        assertValue("4 <= 5", true);
        assertValue("5 <= 4", false);
        assertValue("4 > 3", true);
        assertValue("4 > 5", false);
        assertValue("4 >= 4", true);
        assertValue("5 >= 4", true);
        assertValue("4 >= 5", false);
        assertValue("1 | 2", 3);
        assertValue("1 | 0", 1);
        assertValue("1 & 3", 1);
        assertValue("1 & 0", 0);
        assertValue("1 ^ 0", 1);
        assertValue("0 ^ 1", 1);
        assertValue("1 ^ 3", 2);
        assertValue("false == false", true);
        assertValue("true == false", false);
        assertValue("false != false", false);
        assertValue("true != false", true);
        assertValue("true && true", true);
        assertValue("false || false", false);
        assertValue("false | false", false);
        assertValue("false | true", true);
        assertValue("true | false", true);
        assertValue("true | true", true);
        assertValue("false & false", false);
        assertValue("false & true", false);
        assertValue("true & false", false);
        assertValue("true & true", true);
        assertValue("false ^ false", false);
        assertValue("true ^ false", true);
        assertValue("false ^ true", true);
        assertValue("true ^ true", false);
        assertValue("true", true);
        assertValue("false", false);
        assertValue("!true", false);
        assertValue("!false", true);
        assertValue("var a = 10 return a", 10);
        assertValue("\"test\"", "test");
        assertValue("\"te\"\"st\"", "te\"st");
        assertValue("\"test\" == \"test\"", true);
        assertValue("\"test\" != \"test\"", false);
        assertValue("\"test\" == \"abc\"", false);
        assertValue("\"test\" != \"abc\"", true);
        assertValue("\"test\" + \"abc\"", "testabc");
        assertValue("{ var a : any = 0 var b : any = \"b\" return a == b }", false);
        assertValue("{ var a : any = 0 var b : any = \"b\" return a != b }", true);
        assertValue("{ var a : any = 0 var b : any = 0 return a == b }", true);
        assertValue("{ var a : any = 0 var b : any = 0 return a != b }", false);
        assertValue("{ var a = 10 return a * a }", 100);
        assertValue("{ var a = 0 return (a = 10) * a }", 100);
        assertValue("{ var a = 0 if a == 0 a = 10 return a }", 10);
        assertValue("{ var a = 0 if a == 4 a = 10 return a }", 0);
        assertValue("{ var a = 0 if a == 0 a = 10 else a = 5 return a }", 10);
        assertValue("{ var a = 0 if a == 4 a = 10 else a = 5 return a }", 5);
        assertValue("{ var i = 10 var result = 0 while i > 0 { result = result + i i = i - 1} return result }", 55);
        assertValue("{ var result = 0 for i = 1 to 10 { result = result + i } return result }", 55);
        assertValue("{ var a = 10 for i = 1 to (a = a - 1) { } return a }", 9);
        assertValue("{ var a = 0 do a = a + 1 while a < 10 return a}", 10);
        assertValue("{ var i = 0 while i < 5 { i = i + 1 if i == 5 continue } return i }", 5);
        assertValue("{ var i = 0 do { i = i + 1 if i == 5 continue } while i < 5 return i }", 5);
        assertValue("{ var a = 1 a += (2 + 3) return a }", 6);
        assertValue("{ var a = 1 a -= (2 + 3) return a }", -4);
        assertValue("{ var a = 1 a *= (2 + 3) return a }", 5);
        assertValue("{ var a = 1 a /= (2 + 3) return a }", 0);
        assertValue("{ var a = true a &= (false) return a }", false);
        assertValue("{ var a = true a |= (false) return a }", true);
        assertValue("{ var a = true a ^= (true) return a }", false);
        assertValue("{ var a = 1 a |= 0 return a }", 1);
        assertValue("{ var a = 1 a &= 3 return a }", 1);
        assertValue("{ var a = 1 a &= 0 return a }", 0);
        assertValue("{ var a = 1 a ^= 0 return a }", 1);
        assertValue("{ var a = 1 var b = 2 var c = 3 a += b += c return a }", 6);
        assertValue("{ var a = 1 var b = 2 var c = 3 a += b += c return b }", 5);
    }

    @Test
    void evaluatorVariableDeclarationReportsRedeclaration() {
        var text = """
                {
                    var x = 10
                    var y = 100
                    {
                        var x = 10
                    }
                    var [x] = 5
                }
                """;

        var diagnostics = """
                'x' is already declared.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorBlockStatementNoInfiniteLoop() {
        var text = """
                {
                [)][]
                """;

        var diagnostics = """
                Unexpected token <CloseParenthesisToken>, expected <IdentifierToken>.
                Unexpected token <EndOfFileToken>, expected <CloseBraceToken>.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorInvokeFunctionArgumentsMissing() {
        var text = """
                print([)]
                """;

        var diagnostics = """
                two.three.four.five.Function 'print' requires 1 arguments but was given 0.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorInvokeFunctionArgumentsExceeding() {
        var text = """
                print("Hello"[, " ", " world!"])
                """;

        var diagnostics = """
                two.three.four.five.Function 'print' requires 1 arguments but was given 3.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorInvokeFunctionArgumentsNoInfiniteLoop() {
        var text = """
                print("Hi"[[=]][)]
                """;

        var diagnostics = """
                Unexpected token <EqualsToken>, expected <CloseParenthesisToken>.
                Unexpected token <EqualsToken>, expected <IdentifierToken>.
                Unexpected token <CloseParenthesisToken>, expected <IdentifierToken>.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorFunctionParametersNoInfiniteLoop() {
        var text = """
                function hi(name: string[[[=]]][)]
                {
                    print("Hi " + name + "!" )
                }[]
                """;

        var diagnostics = """
                Unexpected token <EqualsToken>, expected <CloseParenthesisToken>.
                Unexpected token <EqualsToken>, expected <OpenBraceToken>.
                Unexpected token <EqualsToken>, expected <IdentifierToken>.
                Unexpected token <CloseParenthesisToken>, expected <IdentifierToken>.
                Unexpected token <EndOfFileToken>, expected <CloseBraceToken>.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorFunctionReturnMissing() {
        var text = """
                function [add](a: int, b: int): int
                {
                }
                """;

        var diagnostics = """
                Not all code paths return a value.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorIfStatementReportsCannotConvert() {
        var text = """
                {
                    var x = 0
                    if [10]
                        x = 10
                }
                """;

        var diagnostics = """
                Cannot convert type 'int' to 'bool'.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorWhileStatementReportsCannotConvert() {
        var text = """
                {
                    var x = 0
                    while [10]
                        x = 10
                }
                """;

        var diagnostics = """
                Cannot convert type 'int' to 'bool'.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorDoWhileStatementReportsCannotConvert() {
        var text = """
                {
                    var x = 0
                    do
                        x = 10
                    while [10]
                }
                """;

        var diagnostics = """
                Cannot convert type 'int' to 'bool'.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorForStatementReportsCannotConvertLowerBound() {
        var text = """
                {
                    var result = 0
                    for i = [false] to 10
                        result = result + i
                }
                """;

        var diagnostics = """
                Cannot convert type 'bool' to 'int'.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorForStatementReportsCannotConvertUpperBound() {
        var text = """
                {
                    var result = 0
                    for i = 1 to [true]
                        result = result + i
                }
                """;

        var diagnostics = """
                Cannot convert type 'bool' to 'int'.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorNameExpressionReportsUndefined() {
        var text = "[x] * 10";

        var diagnostics = """
                Variable 'x' doesn't exist.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorNameExpressionReportsNoErrorForInsertedToken() {
        var text = "1 + []";

        var diagnostics = """
                Unexpected token <EndOfFileToken>, expected <IdentifierToken>.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorUnaryExpressionReportsUndefined() {
        var text = "[+]true";

        var diagnostics = """
                Unary operator '+' is not defined for type 'bool'.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorBinaryExpressionReportsUndefined() {
        var text = "10 [*] false";

        var diagnostics = """
                f.Binary operator '*' is not defined for types 'int' and 'bool'.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorCompoundExpressionReportsUndefined() {
        var text = """
                var x = 10
                x [+=] false
                """;

        var diagnostics = """
                f.Binary operator '+=' is not defined for types 'int' and 'bool'.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorAssignmentExpressionReportsUndefined() {
        var text = "[x] = 10";

        var diagnostics = """
                Variable 'x' doesn't exist.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorCompoundExpressionAssignemntNonDefinedVariableReportsUndefined() {
        var text = "[x] += 10";

        var diagnostics = """
                Variable 'x' doesn't exist.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorAssignmentExpressionReportsNotAVariable() {
        var text = "[print] = 42";

        var diagnostics = """
                'print' is not a variable.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorAssignmentExpressionReportsCannotAssign() {
        var text = """
                {
                    let x = 10
                    x [=] 0
                }
                """;

        var diagnostics = """
                Variable 'x' is read-only and cannot be assigned to.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorCompoundDeclarationExpressionReportsCannotAssign() {
        var text = """
                {
                    let x = 10
                    x [+=] 1
                }
                """;

        var diagnostics = """
                Variable 'x' is read-only and cannot be assigned to.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorAssignmentExpressionReportsCannotConvert() {
        var text = """
                {
                    var x = 10
                    x = [true]
                }
                """;

        var diagnostics = """
                Cannot convert type 'bool' to 'int'.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorCallExpressionReportsUndefined() {
        var text = "[foo](42)";

        var diagnostics = """
                two.three.four.five.Function 'foo' doesn't exist.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorCallExpressionReportsNotAFunction() {
        var text = """
                {
                    let foo = 42
                    [foo](42)
                }
                """;

        var diagnostics = """
                'foo' is not a function.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorVariablesCanShadowFunctions() {
        var text = """
                {
                    let print = 42
                    [print]("test")
                }
                """;

        var diagnostics = """
                'print' is not a function.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorVoidFunctionShouldNotReturnValue() {
        var text = """
                function test()
                {
                    return [1]
                }
                """;

        var diagnostics = """
                Since the function 'test' does not return a value the 'return' keyword cannot be followed by an expression.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorFunctionWithReturnValueShouldNotReturnVoid() {
        var text = """
                function test(): int
                {
                    [return]
                }
                """;

        var diagnostics = """
                An expression of type 'int' is expected.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorNotAllCodePathsReturnValue() {
        var text = """
                function [test](n: int): bool
                {
                    if (n > 10)
                       return true
                }
                """;

        var diagnostics = """
                Not all code paths return a value.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorExpressionMustHaveValue() {
        var text = """
                function test(n: int)
                {
                    return
                }

                let value = [test(100)]
                """;

        var diagnostics = """
                Expression must have a value.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorIfStatementReportsNotReachableCodeWarning() {
        var text = """
                function test()
                {
                    let x = 4 * 3
                    if x > 12
                    {
                        [print]("x")
                    }
                    else
                    {
                        print("x")
                    }
                }
                """;

        var diagnostics = """
                Unreachable code detected.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorElseStatementReportsNotReachableCodeWarning() {
        var text = """
                function test(): int
                {
                    if true
                    {
                        return 1
                    }
                    else
                    {
                        [return] 0
                    }
                }
                """;

        var diagnostics = """
                Unreachable code detected.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorWhileStatementReportsNotReachableCodeWarning() {
        var text = """
                function test()
                {
                    while false
                    {
                        [continue]
                    }
                }
                """;

        var diagnostics = """
                Unreachable code detected.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorParameterAlreadyDeclared() {
        var text = """
                function sum(a: int, b: int, [a: int]): int
                {
                    return a + b + c
                }
                """;

        var diagnostics = """
                A parameter with the name 'a' already exists.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorFunctionMustHaveName() {
        var text = """
                function [(]a: int, b: int): int
                {
                    return a + b
                }
                """;

        var diagnostics = """
                Unexpected token <OpenParenthesisToken>, expected <IdentifierToken>.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorWrongArgumentType() {
        var text = """
                function test(n: int): bool
                {
                    return n > 10
                }
                let testValue = "string"
                test([testValue])
                """;

        var diagnostics = """
                Cannot convert type 'string' to 'int'. An explicit conversion exists (are you missing a cast?)
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorBadType() {
        var text = """
                function test(n: [invalidtype])
                {
                }
                """;

        var diagnostics = """
                two.three.four.five.Type 'invalidtype' doesn't exist.
                """;

        assertDiagnostics(text, diagnostics);
    }

    @Test
    void evaluatorInvalidBreakOrContinue() {
        for (var keyword : new String[] { "break", "continue" })
            assertDiagnostics("[" + keyword + "]", "The keyword '" + keyword + "' can only be used inside of loops.");
    }

    @Test
    void evaluatorScriptReturn() {
        assertValue("return", "");
    }

    // ---------------- 以下是移植时新加的：原版在这些输入上会崩溃，或者不执行 ----------------

    @Test
    void evaluatorUnreachableAssignmentReportsWarning() {
        assertDiagnostics("{ var a = 1 if false [a = 2] }", "Unreachable code detected.");
    }

    @Test
    void evaluatorDivisionByConstantZeroIsNotFolded() {
        var compilation = Compilation.createScript(null, SyntaxTree.parse("1 / 0"));
        Assert.assertThrows(ArithmeticException.class, () -> compilation.evaluate(new HashMap<>()));
    }

    @Test
    void evaluatorWarningsDoNotPreventExecution() {
        assertValue("{ var a = 1 if false a = 2 return a }", 1);

        // 前一次输入的警告也不能影响后一次
        var first = Compilation.createScript(null, SyntaxTree.parse("if false { print(1) }"));
        var second = Compilation.createScript(first, SyntaxTree.parse("4 + 4"));
        var result = second.evaluate(new HashMap<>());
        assertTrue(result.diagnostics().isEmpty());
        assertEquals(8, result.value());
    }

    private static void assertValue(String text, Object expectedValue) {
        var compilation = Compilation.createScript(null, SyntaxTree.parse(text));
        var result = compilation.evaluate(new HashMap<>());

        assertTrue(!Compilation.hasErrors(result.diagnostics()));
        assertEquals(expectedValue, result.value());
    }

    private static void assertDiagnostics(String text, String diagnosticText) {
        var annotatedText = AnnotatedText.parse(text);
        var compilation = Compilation.createScript(null, SyntaxTree.parse(annotatedText.text()));
        var diagnostics = compilation.evaluate(new HashMap<>()).diagnostics();

        var expectedMessages = diagnosticText.lines().toList();

        if (annotatedText.spans().size() != expectedMessages.size())
            throw new IllegalStateException("Must mark as many spans as there are expected diagnostics");

        assertEquals(expectedMessages.size(), diagnostics.size());

        for (var i = 0; i < expectedMessages.size(); i++) {
            assertEquals(expectedMessages.get(i), diagnostics.get(i).message());
            assertEquals(annotatedText.spans().get(i), diagnostics.get(i).location().span());
        }
    }
}
