package minsk.codeanalysis.symbols;

import minsk.io.TextWriter;

/** 符号：程序里有名字的东西（函数、变量、参数、类型）。按引用比较，同名的两个符号不是同一个。 */
public abstract class Symbol {
    private final String name;

    protected Symbol(String name) {
        this.name = name;
    }

    public abstract SymbolKind kind();

    public String name() {
        return name;
    }

    public void writeTo(TextWriter writer) {
        SymbolPrinter.writeTo(this, writer);
    }

    @Override
    public String toString() {
        var writer = TextWriter.toStringWriter();
        writeTo(writer);
        return writer.toString();
    }
}
