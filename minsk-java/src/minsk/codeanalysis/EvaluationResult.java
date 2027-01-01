package minsk.codeanalysis;

import java.util.List;

public final class EvaluationResult {
    private final List<Diagnostic> diagnostics;
    private final Object value;

    public EvaluationResult(List<Diagnostic> diagnostics, Object value) {
        this.diagnostics = diagnostics;
        this.value = value;
    }

    public List<Diagnostic> diagnostics() {
        return diagnostics;
    }

    public Object value() {
        return value;
    }
}
