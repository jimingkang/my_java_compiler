# C 风格的赋值：*p = q、x = *y。SLR 会冲突，LR(1) 不会
S -> L = R | R
L -> * R | ID
R -> L
