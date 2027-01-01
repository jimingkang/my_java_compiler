package minsk.tests;

import static minsk.tests.Assert.assertEquals;
import static minsk.tests.Assert.assertSingle;

import minsk.codeanalysis.syntax.ExpressionStatementSyntax;
import minsk.codeanalysis.syntax.GlobalStatementSyntax;
import minsk.codeanalysis.syntax.SyntaxFacts;
import minsk.codeanalysis.syntax.SyntaxNode;
import minsk.codeanalysis.syntax.SyntaxToken;
import minsk.codeanalysis.syntax.SyntaxTree;

/** 枚举所有运算符的两两组合，检查树的形状是否符合优先级表。 */
final class ParserTests {
    @Test
    void binaryExpressionHonorsPrecedences() {
        for (var op1 : SyntaxFacts.getBinaryOperatorKinds()) {
            for (var op2 : SyntaxFacts.getBinaryOperatorKinds()) {
                var text1 = SyntaxFacts.getText(op1);
                var text2 = SyntaxFacts.getText(op2);
                var expected = SyntaxFacts.getBinaryOperatorPrecedence(op1) >= SyntaxFacts.getBinaryOperatorPrecedence(op2)
                        ? "((a " + text1 + " b) " + text2 + " c)"      // op2 在树根；优先级相同时左结合
                        : "(a " + text1 + " (b " + text2 + " c))";     // op1 在树根

                assertEquals(expected, shape("a " + text1 + " b " + text2 + " c"));
            }
        }
    }

    @Test
    void unaryExpressionHonorsPrecedences() {
        for (var unary : SyntaxFacts.getUnaryOperatorKinds()) {
            for (var binary : SyntaxFacts.getBinaryOperatorKinds()) {
                var unaryText = SyntaxFacts.getText(unary);
                var binaryText = SyntaxFacts.getText(binary);
                var expected = SyntaxFacts.getUnaryOperatorPrecedence(unary) >= SyntaxFacts.getBinaryOperatorPrecedence(binary)
                        ? "((" + unaryText + " a) " + binaryText + " b)"
                        : "(" + unaryText + " (a " + binaryText + " b))";

                assertEquals(expected, shape(unaryText + " a " + binaryText + " b"));
            }
        }
    }

    @Test
    void assignmentIsRightAssociative() {
        assertEquals("(a = (b += (c + d)))", shape("a = b += c + d"));
    }

    private static String shape(String text) {
        var member = (GlobalStatementSyntax) assertSingle(SyntaxTree.parse(text).root().members());
        return shape(((ExpressionStatementSyntax) member.statement()).expression());
    }

    /** 给每个有多个孩子的节点加上括号，树的形状就能用一行文字表示 */
    private static String shape(SyntaxNode node) {
        if (node instanceof SyntaxToken token)
            return token.text();

        var children = node.getChildren().stream().map(ParserTests::shape).toList();
        return children.size() == 1 ? children.get(0) : "(" + String.join(" ", children) + ")";
    }
}
