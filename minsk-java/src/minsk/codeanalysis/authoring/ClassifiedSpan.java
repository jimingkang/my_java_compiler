package minsk.codeanalysis.authoring;

import minsk.codeanalysis.text.TextSpan;

public final class ClassifiedSpan {
    private final TextSpan span;
    private final Classification classification;

    public ClassifiedSpan(TextSpan span, Classification classification) {
        this.span = span;
        this.classification = classification;
    }

    public TextSpan span() {
        return span;
    }

    public Classification classification() {
        return classification;
    }
}
