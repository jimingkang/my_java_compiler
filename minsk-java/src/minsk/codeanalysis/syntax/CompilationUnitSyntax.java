package minsk.codeanalysis.syntax;

import java.util.ArrayList;
import java.util.List;

public final class CompilationUnitSyntax extends SyntaxNode {
    private final List<MemberSyntax> members;
    private final SyntaxToken endOfFileToken;

    public CompilationUnitSyntax(SyntaxTree syntaxTree, List<MemberSyntax> members, SyntaxToken endOfFileToken) {
        super(syntaxTree);
        this.members = members;
        this.endOfFileToken = endOfFileToken;
    }

    @Override
    public SyntaxKind kind() {
        return SyntaxKind.CompilationUnit;
    }

    public List<MemberSyntax> members() {
        return members;
    }

    public SyntaxToken endOfFileToken() {
        return endOfFileToken;
    }

    @Override
    public List<SyntaxNode> getChildren() {
        var children = new ArrayList<SyntaxNode>();
        children.addAll(members);
        children.add(endOfFileToken);
        return children;
    }
}
