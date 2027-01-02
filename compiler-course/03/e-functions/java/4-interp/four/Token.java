package four;




/** 一个 token：类别 + 原文 + 行号 */
public record Token(Tok kind, String text, int line) { }
