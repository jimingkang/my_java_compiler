/**
 * 第 6 章：词法分析的几个基本概念
 *
 *  - token（记号）：单词的"类别"，例如 ID、NUMBER、IF、PLUS。语法分析器只关心类别。
 *  - lexeme（词素）：源代码中真实出现的那串字符，例如 "count"、"123"、"if"。
 *  - pattern（模式）：描述某类 token 能由哪些字符串组成的规则，
 *    例如 ID 的模式是 "字母或下划线开头，后跟字母、数字、下划线"，写成正则就是 [a-zA-Z_][a-zA-Z0-9_]*。
 *  - 最长匹配原则：例如 "<=" 不能拆成 "<" 和 "="；"iffy" 是标识符而不是关键字 if + fy。
 *  - 关键字通常先按标识符识别，再查表判断是否为保留字。
 */
public enum Token {
    EOF, ID, NUMBER, STRING,
    // 关键字
    IF, ELSE, WHILE, FOR, RETURN, INT, FLOAT, VOID,
    // 运算符和分隔符
    PLUS, MINUS, STAR, SLASH, ASSIGN, EQ, NE, LT, LE, GT, GE,
    LP, RP, LC, RC, SEMI, COMMA,
    UNKNOWN
}
