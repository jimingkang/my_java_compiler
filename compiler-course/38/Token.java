/** 一个 token：type 是文法里的终结符名字（NUM、ID、+、if、$ …），text 是源代码里的原文 */
public record Token(String type, String text) {
    @Override public String toString() { return type.equals(text) ? type : type + "(" + text + ")"; }
}
