# 第 3 章的六条规则（数字和变量分成 NUM、ID 两种 token）
statements  -> expression ; statements | ε
expression  -> term expression'
expression' -> + term expression' | ε
term        -> factor term'
term'       -> * factor term' | ε
factor      -> NUM | ID | ( expression )
