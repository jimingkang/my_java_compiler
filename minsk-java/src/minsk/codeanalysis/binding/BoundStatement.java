package minsk.codeanalysis.binding;

import minsk.codeanalysis.syntax.SyntaxNode;

public abstract class BoundStatement extends BoundNode {
    protected BoundStatement(SyntaxNode syntax) {
        super(syntax);
    }
}
