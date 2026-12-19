/** 有限状态机接口：给定当前状态和输入字符，返回下一个状态；FAIL 表示没有转移。 */
public interface FSM {
    int FAIL = -1;
    int START = 0;

    int next(int state, int c);

    boolean isAccepting(int state);

    /** 接受状态对应的 token 名 */
    String acceptName(int state);
}
