# 有歧义的表达式文法：只有一个非终结符，优先级和结合性全靠下面的声明
%left  + -
%left  * /
%right ^
E -> E + E | E - E | E * E | E / E | E ^ E | ( E ) | NUM
