# 悬空 else：if (c) if (c) s else s 里的 else 归谁？造 LL(1) 表时会冲突
S     -> if ( ID ) S ElsePart | ID ;
ElsePart -> else S | ε
