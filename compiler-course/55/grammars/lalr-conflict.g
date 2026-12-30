# LR(1) 没有冲突，但合并成 LALR(1) 以后出现归约-归约冲突
S -> a A d | b B d | a B e | b A e
A -> c
B -> c
