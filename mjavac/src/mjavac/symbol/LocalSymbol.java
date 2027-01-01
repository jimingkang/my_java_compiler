package mjavac.symbol;

public final class LocalSymbol {
    public final String name;
    public final Type type;
    public final boolean isFinal;
    public final boolean isParam;
    public final int pos;

    public boolean hasInit;              // 声明时就给了初值
    public boolean reassigned;           // 声明以后又被赋值过
    public Object constant;              // final 且初值是常量时的值
    public int slot = -1;                // 在栈帧里的位置，由 Gen 分配

    public LocalSymbol(String name, Type type, boolean isFinal, boolean isParam, int pos) {
        this.name = name;
        this.type = type;
        this.isFinal = isFinal;
        this.isParam = isParam;
        this.pos = pos;
    }
}
