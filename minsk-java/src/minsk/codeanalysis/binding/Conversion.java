package minsk.codeanalysis.binding;

import minsk.codeanalysis.symbols.TypeSymbol;

public final class Conversion {
    private final boolean exists;
    private final boolean isIdentity;
    private final boolean isImplicit;

    public static final Conversion None = new Conversion(false, false, false);
    public static final Conversion Identity = new Conversion(true, true, true);
    public static final Conversion Implicit = new Conversion(true, false, true);
    public static final Conversion Explicit = new Conversion(true, false, false);

    private Conversion(boolean exists, boolean isIdentity, boolean isImplicit) {
        this.exists = exists;
        this.isIdentity = isIdentity;
        this.isImplicit = isImplicit;
    }

    public boolean exists() {
        return exists;
    }

    public boolean isIdentity() {
        return isIdentity;
    }

    public boolean isImplicit() {
        return isImplicit;
    }

    public boolean isExplicit() {
        return exists() && !isImplicit();
    }

    public static Conversion classify(TypeSymbol from, TypeSymbol to) {
        if (from == to)
            return Conversion.Identity;

        if (from != TypeSymbol.Void && to == TypeSymbol.Any) {
            return Conversion.Implicit;
        }

        if (from == TypeSymbol.Any && to != TypeSymbol.Void) {
            return Conversion.Explicit;
        }

        if (from == TypeSymbol.Bool || from == TypeSymbol.Int) {
            if (to == TypeSymbol.String)
                return Conversion.Explicit;
        }

        if (from == TypeSymbol.String) {
            if (to == TypeSymbol.Bool || to == TypeSymbol.Int)
                return Conversion.Explicit;
        }

        return Conversion.None;
    }
}
