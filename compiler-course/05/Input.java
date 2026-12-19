/**
 * 第 5 章：输入缓冲系统（对应课程 / Holub《Compiler Design in C》里的 ii_* 函数）。
 *
 * 缓冲区布局：
 *
 *   startBuf                    sMark   eMark  next         DANGER    endBuf   END
 *   |                            |       |      |              |         |      |
 *   v                            v       v      v              v         v      v
 *   +----------------------------+-------+------+--------------+---------+------+
 *   |        已经处理过的字符      | 当前词素 |   向前看的字符     | 危险区  | 未用 |
 *   +----------------------------+-------+------+--------------+---------+------+
 *
 *  - sMark / eMark：当前词素(lexeme)的开始和结束，text() 返回这一段
 *  - pMark：上一个词素的开始，用来支持"回看上一个单词"
 *  - next：下一个要读的字符
 *  - 当 next 越过 DANGER（距离缓冲区末尾不足 MAXLOOK 个字符）时调用 flush()：
 *    把 [min(pMark, sMark), endBuf) 搬到缓冲区开头，再从 FileHandler 读数据填满后半部分。
 *    这样词素永远不会被"切成两半"，向前看 MAXLOOK 个字符也总是安全的。
 *
 * 只按字节处理，适合 ASCII 源程序。
 */
public class Input {
    public static final int EOF = 0;

    private final int maxLook;   // 最多向前看几个字符
    private final int maxLex;    // 一个词素最长多少字符
    private final int bufSize;
    private final byte[] buf;

    private int endBuf;          // 有效数据的末尾（不含）
    private int next;            // 下一个要读的字符
    private int sMark, eMark;    // 当前词素
    private int pMark = -1;      // 上一个词素的开始，-1 表示没有
    private int pLineno, pLength;
    private int lineno = 1, mLineno = 1;
    private boolean eofRead;
    private FileHandler handler;

    public Input() { this(16, 1024); }

    /** 可以传很小的 maxLex 来观察缓冲区被反复 flush 的过程 */
    public Input(int maxLook, int maxLex) {
        this.maxLook = maxLook;
        this.maxLex = maxLex;
        this.bufSize = maxLex * 3 + 2 * maxLook;
        this.buf = new byte[bufSize];
    }

    /** 换一个输入源，并读入第一块数据 */
    public void newFile(FileHandler h) {
        if (handler != null) handler.close();
        handler = h;
        handler.open();
        endBuf = next = sMark = eMark = bufSize;   // 缓冲区为空，强制 flush
        pMark = -1;
        lineno = mLineno = 1;
        eofRead = false;
        flush(true);
    }

    private int danger() { return endBuf - maxLook; }

    public String text() { return new String(buf, sMark, eMark - sMark); }
    public int length() { return eMark - sMark; }
    public int lineno() { return lineno; }

    public String prevText() { return pMark < 0 ? "" : new String(buf, pMark, pLength); }
    public int prevLineno() { return pLineno; }

    /** 把当前位置标记为词素开始 */
    public int markStart() {
        mLineno = lineno;
        eMark = sMark = next;
        return sMark;
    }

    /** 把当前位置标记为词素结束 */
    public int markEnd() {
        mLineno = lineno;
        eMark = next;
        return eMark;
    }

    /** 词素开头去掉一个字符 */
    public boolean moveStart() {
        if (sMark >= eMark) return false;
        sMark++;
        return true;
    }

    /** 回到 eMark：之前多读的字符全部退回 */
    public int toMark() {
        lineno = mLineno;
        next = eMark;
        return next;
    }

    /** 记住当前词素，作为"上一个词素" */
    public void markPrev() {
        pMark = sMark;
        pLineno = lineno;
        pLength = eMark - sMark;
    }

    private boolean noMoreChars() { return eofRead && next >= endBuf; }

    /**
     * 读下一个字符并前进。
     * @return 字符；EOF(0) 表示输入结束；-1 表示词素太长、缓冲区放不下
     */
    public int advance() {
        if (noMoreChars()) return EOF;
        if (!eofRead && flush(false) < 0) return -1;
        if (next >= endBuf) return EOF;
        int c = buf[next++] & 0xff;
        if (c == '\n') lineno++;
        return c;
    }

    /**
     * 向前看第 n 个字符（n=1 是下一个将被 advance 读到的字符），不移动 next。
     */
    public int lookahead(int n) {
        if (n < 1 || n > maxLook) throw new IllegalArgumentException("lookahead out of range: " + n);
        int p = next + n - 1;
        if (p >= endBuf) return EOF;
        return buf[p] & 0xff;
    }

    /** 退回 n 个字符，但不能退到 sMark 之前 */
    public boolean pushback(int n) {
        while (--n >= 0 && next > sMark) {
            if (buf[--next] == '\n') lineno--;
        }
        if (next < eMark) {
            eMark = next;
            mLineno = lineno;
        }
        return next > sMark;
    }

    /**
     * 必要时搬移缓冲区并补充数据。
     * @param force 为 true 时无论 next 在哪里都执行
     * @return 0 成功 / 1 已到文件尾 / -1 词素太长
     */
    int flush(boolean force) {
        if (noMoreChars()) return 1;
        if (eofRead) return 1;
        if (next < danger() && !force) return 0;

        int leftEdge = (pMark >= 0 && pMark < sMark) ? pMark : sMark;
        int shift = leftEdge;
        if (shift < maxLex && !force) {
            // 搬了也腾不出 maxLex 的空间：词素太长
            if (shift == 0) return -1;
        }
        int copyAmt = endBuf - leftEdge;
        System.arraycopy(buf, leftEdge, buf, 0, copyAmt);
        endBuf -= shift;
        next -= shift;
        sMark -= shift;
        eMark -= shift;
        if (pMark >= 0) pMark -= shift;

        // 从 FileHandler 补数据，填满缓冲区剩余空间
        int want = bufSize - endBuf;
        int got = handler.read(buf, endBuf, want);
        if (got < want) eofRead = true;
        endBuf += got;
        return 0;
    }
}
