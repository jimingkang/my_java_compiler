package minsk.codeanalysis.binding;

public final class BoundLabel {
    private final String name;

    public BoundLabel(String name) {
        this.name = name;
    }

    public String name() {
        return name;
    }

    @Override
    public String toString() {
        return name();
    }
}
