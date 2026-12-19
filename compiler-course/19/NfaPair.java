/** 一个 NFA 片段：只有一个入口 start 和一个出口 end（Thompson 构造的基本单位）。 */
public class NfaPair {
    public Nfa start;
    public Nfa end;

    public NfaPair() { }
    public NfaPair(Nfa start, Nfa end) { this.start = start; this.end = end; }
}
