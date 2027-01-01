package minsk.codeanalysis.authoring;

import java.util.ArrayList;
import java.util.List;

import minsk.codeanalysis.syntax.SyntaxFacts;
import minsk.codeanalysis.syntax.SyntaxKind;
import minsk.codeanalysis.syntax.SyntaxNode;
import minsk.codeanalysis.syntax.SyntaxToken;
import minsk.codeanalysis.syntax.SyntaxTree;
import minsk.codeanalysis.syntax.SyntaxTrivia;
import minsk.codeanalysis.text.TextSpan;

public final class Classifier {
    private Classifier() {
    }

    public static List<ClassifiedSpan> classify(SyntaxTree syntaxTree, TextSpan span) {
        var result = new ArrayList<ClassifiedSpan>();
        classifyNode(syntaxTree.root(), span, result);
        return List.copyOf(result);
    }

    private static void classifyNode(SyntaxNode node, TextSpan span, List<ClassifiedSpan> result) {
        if (!node.fullSpan().overlapsWith(span))
            return;

        if (node instanceof SyntaxToken token)
            classifyToken(token, span, result);

        for (var child : node.getChildren())
            classifyNode(child, span, result);
    }

    private static void classifyToken(SyntaxToken token, TextSpan span, List<ClassifiedSpan> result) {
        for (var leadingTrivia : token.leadingTrivia())
            classifyTrivia(leadingTrivia, span, result);

        addClassification(token.kind(), token.span(), span, result);

        for (var trailingTrivia : token.trailingTrivia())
            classifyTrivia(trailingTrivia, span, result);
    }

    private static void classifyTrivia(SyntaxTrivia trivia, TextSpan span, List<ClassifiedSpan> result) {
        addClassification(trivia.kind(), trivia.span(), span, result);
    }

    private static void addClassification(SyntaxKind elementKind, TextSpan elementSpan, TextSpan span, List<ClassifiedSpan> result) {
        if (!elementSpan.overlapsWith(span))
            return;

        var adjustedStart = Math.max(elementSpan.start(), span.start());
        var adjustedEnd = Math.min(elementSpan.end(), span.end());
        var adjustedSpan = TextSpan.fromBounds(adjustedStart, adjustedEnd);
        var classification = getClassification(elementKind);

        var classifiedSpan = new ClassifiedSpan(adjustedSpan, classification);
        result.add(classifiedSpan);
    }

    private static Classification getClassification(SyntaxKind kind) {
        var isKeyword = SyntaxFacts.isKeyword(kind);
        var isIdentifier = kind == SyntaxKind.IdentifierToken;
        var isNumber = kind == SyntaxKind.NumberToken;
        var isString = kind == SyntaxKind.StringToken;
        var isComment = SyntaxFacts.isComment(kind);

        if (isKeyword)
            return Classification.Keyword;
        else if (isIdentifier)
            return Classification.Identifier;
        else if (isNumber)
            return Classification.Number;
        else if (isString)
            return Classification.String;
        else if (isComment)
            return Classification.Comment;
        else
            return Classification.Text;
    }
}
