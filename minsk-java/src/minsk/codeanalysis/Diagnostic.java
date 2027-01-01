package minsk.codeanalysis;

import minsk.codeanalysis.text.TextLocation;

public final class Diagnostic {
    private final boolean isError;
    private final TextLocation location;
    private final String message;
    private final boolean isWarning;

    private Diagnostic(boolean isError, TextLocation location, String message) {
        this.isError = isError;
        this.location = location;
        this.message = message;
        this.isWarning = !isError();
    }

    public boolean isError() {
        return isError;
    }

    public TextLocation location() {
        return location;
    }

    public String message() {
        return message;
    }

    public boolean isWarning() {
        return isWarning;
    }

    @Override
    public String toString() {
        return message();
    }

    public static Diagnostic error(TextLocation location, String message) {
        return new Diagnostic(true, location, message);
    }

    public static Diagnostic warning(TextLocation location, String message) {
        return new Diagnostic(false, location, message);
    }
}
