package minsk.codeanalysis.binding;

public final class BoundConstant {
    private final Object value;

    public BoundConstant(Object value) {
        this.value = value;
    }

    public Object value() {
        return value;
    }
}
