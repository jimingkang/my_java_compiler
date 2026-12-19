/**
 * 第 7 章演示：用 NumberFSM 驱动识别数字，并实现"最长匹配 + 回退"。
 *
 * 驱动算法：从 START 出发逐个读字符，每进入一个接受状态就 markEnd() 记下位置；
 * 走不下去时 toMark() 回退到最后一次接受的位置。例如 "1e+x"：
 * 读到 'x' 时卡在状态 5，回退到 "1"（INT），"e+x" 留给后面处理。
 *
 * 用法：
 *   echo "12 3.14 .5 1e10 1.2e-3 5. 1e+x . abc" | java Main
 */
public class Main {
    public static void main(String[] args) {
        NumberFSM fsm = new NumberFSM();
        fsm.dumpTable();
        System.out.println();

        Input in = new Input();
        in.newFile(new StdInHandler());
        while (true) {
            while (in.lookahead(1) != Input.EOF && Character.isWhitespace(in.lookahead(1))) in.advance();
            if (in.lookahead(1) == Input.EOF) break;

            in.markStart();
            int state = FSM.START;
            String lastAccept = null;
            while (in.lookahead(1) != Input.EOF) {
                int nextState = fsm.next(state, in.lookahead(1));
                if (nextState == FSM.FAIL) break;
                in.advance();
                state = nextState;
                if (fsm.isAccepting(state)) {
                    lastAccept = fsm.acceptName(state);
                    in.markEnd();        // 记住最后一次接受的位置
                }
            }
            if (lastAccept != null) {
                in.toMark();             // 回退多读的字符
                System.out.printf("%-6s %s%n", lastAccept, in.text());
            } else {
                in.toMark();
                in.advance();            // 不是数字：跳过一个字符
                in.markEnd();
                System.out.printf("%-6s %s%n", "ERROR", in.text());
            }
        }
    }
}
