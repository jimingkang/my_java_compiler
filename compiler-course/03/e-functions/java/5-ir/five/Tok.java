package five;


/** token 的类别。和第 3 章 a-lexer 相比，新增了关键字(int void return)、标识符、逗号、花括号、减号、除号、等号。 */
public enum Tok {
    END("EOF"),
    INT("int"), VOID("void"), RETURN("return"),     // 关键字
    IDENT("IDENT"), NUMBER("NUMBER"),
    PLUS("+"), MINUS("-"), STAR("*"), SLASH("/"),
    ASSIGN("="),
    LPAREN("("), RPAREN(")"), LBRACE("{"), RBRACE("}"),
    COMMA(","), SEMI(";");

    public final String text;

    Tok(String text) { this.text = text; }
}
