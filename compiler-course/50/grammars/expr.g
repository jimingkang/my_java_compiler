# 表达式文法：左递归，不用改写
E -> E + T | T
T -> T * F | F
F -> NUM | ( E )
