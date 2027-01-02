# 生成本目录的 SVG：python3 draw.py
import html, os
HERE = os.path.dirname(os.path.abspath(__file__))
INK, MUT, LINE = '#1f2937', '#5b6472', '#9aa3af'
BLUE, GREEN, AMBER, PURP, GRAY, RED = ('#dbeafe', '#2563eb'), ('#d9f2e3', '#15803d'), ('#fdecc8', '#b45309'), \
    ('#ebe4fd', '#6d28d9'), ('#eef0f3', '#6b7280'), ('#fde2e2', '#b91c1c')


class Svg:
    def __init__(s, w, h, title):
        s.w, s.h, s.o = w, h, [f'<title>{html.escape(title)}</title>', f'<rect width="{w}" height="{h}" fill="#fff"/>',
            '<defs><marker id="a" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse">'
            f'<path d="M0 0L10 5L0 10z" fill="{INK}"/></marker>'
            '<marker id="r" viewBox="0 0 10 10" refX="9" refY="5" markerWidth="7" markerHeight="7" orient="auto-start-reverse">'
            f'<path d="M0 0L10 5L0 10z" fill="{RED[1]}"/></marker>'
            '<pattern id="d" width="6" height="6" patternUnits="userSpaceOnUse" patternTransform="rotate(45)">'
            '<rect width="6" height="6" fill="#f3f4f6"/><path d="M0 0V6" stroke="#b6bcc6" stroke-width="2"/></pattern></defs>']

    def box(s, x, y, w, h, c, r=4, dash=False, sw=1.4):
        f, k = c
        s.o.append(f'<rect x="{x}" y="{y}" width="{w}" height="{h}" rx="{r}" fill="{f}" stroke="{k}" stroke-width="{sw}"'
                   + (' stroke-dasharray="5 4"' if dash else '') + '/>')

    def t(s, x, y, text, size=14, c=INK, a='start', b=False, mono=False):
        fam = ' font-family="Menlo,Consolas,DejaVu Sans Mono,monospace"' if mono else ''
        s.o.append(f'<text x="{x}" y="{y}" font-size="{size}" fill="{c}" text-anchor="{a}"{fam}'
                   + (' font-weight="700"' if b else '') + f'>{html.escape(text)}</text>')

    def ln(s, pts, c=INK, m='a', dash=False, w=1.6):
        d = 'M' + 'L'.join(f'{x} {y}' for x, y in pts)
        s.o.append(f'<path d="{d}" fill="none" stroke="{c}" stroke-width="{w}"' + (f' marker-end="url(#{m})"' if m else '')
                   + (' stroke-dasharray="5 4"' if dash else '') + '/>')

    def save(s, name):
        open(os.path.join(HERE, name), 'w').write(
            f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {s.w} {s.h}" width="{s.w}" height="{s.h}" '
            'font-family="PingFang SC,Microsoft YaHei,Noto Sans CJK SC,WenQuanYi Zen Hei,sans-serif">' + '\n'.join(s.o) + '</svg>\n')


DEAD, LIVE = ('url(#d)', '#9aa3af'), GREEN

# ---------------------------------------------------------------- 1 进程内存
g = Svg(1080, 800, 'Java 进程的内存分布')
g.t(40, 40, '一个 Java 进程的虚拟内存（实测：JDK 21，-Xmx64m，Serial GC）', 20, b=True)
g.t(40, 64, '按地址从高到低，高度不按比例。虚线框：只预留了地址，用到多少才占多少物理内存。', 14, MUT)
g.t(40, 94, '起始地址', 13, MUT); g.t(210, 94, '这段内存是什么', 13, MUT); g.t(590, 94, '里面放什么', 13, MUT); g.t(1040, 94, '谁使用', 13, MUT, 'end')
rows = [
    ('7ffeabc9d000', '进程初始线程的栈', '152 KB', 'java 启动器，建好 JVM 后只是等着', '启动器', GRAY, 0, 46),
    ('7f42f2600000', 'libjvm.so', '约 21 MB', 'JVM 自己的程序：解释器、JIT 编译器、GC', '共享', GRAY, 0, 46),
    ('7f42f2500000', 'Java 线程的栈，每个线程一段', '各约 1 MB', '栈帧：局部变量表、操作数栈、返回地址', '线程私有', AMBER, 1, 62),
    ('7f42ec000000', 'JVM 的本地内存（malloc）', '几 MB', 'JVM 内部的 C++ 对象：线程、符号表、GC 数据', '共享', GRAY, 0, 46),
    ('7f42e3800000', 'lib/modules 文件映射', '135 MB', 'JDK 自带类库的 .class 内容', '共享', GRAY, 0, 46),
    ('7f42d4800000', '代码缓存', '预留 240 MB', 'JIT 编译出来的机器码', '共享', PURP, 1, 54),
    ('7f4294000000', '元空间（方法区）：类结构', '预留 1 GB', '每个类的字段表、vtable；方法、字节码和常量池', '共享', BLUE, 1, 62),
    ('7f4293000000', 'CDS 归档（方法区）', '12.6 MB', '提前解析好的 JDK 常用类，启动更快', '共享', BLUE, 0, 46),
    ('5588b102e000', 'bin/java 和它的 brk 堆', '不到 1 MB', '启动器的程序和少量数据', '启动器', GRAY, 0, 46),
]
y = 106
for ad, name, size, what, who, c, dash, h in rows:
    g.t(40, y + h / 2 + 5, ad, 13, MUT, mono=True)
    g.box(200, y, 370, h, c, dash=bool(dash)); g.t(214, y + h / 2 + 5, name, 15, b=True); g.t(558, y + h / 2 + 5, size, 13, MUT, 'end')
    g.t(590, y + h / 2 + 5, what, 14); g.t(1040, y + h / 2 + 5, who, 14, AMBER[1] if who == '线程私有' else MUT, 'end')
    y += h + 7
g.t(385, y + 11, '…… 大片没有使用的地址 ……', 13, MUT, 'middle'); y += 24
g.t(40, y + 20, '100000000（末尾）', 13, MUT, mono=True); g.t(40, y + 92, '0fd000000', 13, MUT, mono=True); g.t(40, y + 134, '0fc000000', 13, MUT, mono=True)
g.box(200, y, 370, 138, GREEN, sw=2.4)
g.t(214, y + 20, 'Java 堆', 15, b=True); g.t(558, y + 20, '64 MB（-Xmx）', 13, MUT, 'end')
g.box(212, y + 30, 346, 50, ('#fff', GREEN[1])); g.t(226, y + 60, '老年代 Old', 14); g.t(546, y + 60, '48 MB', 13, MUT, 'end')
g.box(212, y + 88, 226, 40, ('#fff', GREEN[1])); g.t(226, y + 113, 'Eden 12.9 MB', 14)
g.box(442, y + 88, 56, 40, ('#fff', GREEN[1])); g.t(470, y + 113, 'From', 13, a='middle')
g.box(502, y + 88, 56, 40, ('#fff', GREEN[1])); g.t(530, y + 113, 'To', 13, a='middle')
g.t(590, y + 20, '所有 new 出来的对象和数组', 14, b=True); g.t(1040, y + 20, '共享', 14, MUT, 'end')
g.t(590, y + 46, 'GC 只管这一块。', 14)
g.t(590, y + 72, '静态字段的值也在这里（跟着 Class 对象）。', 14)
g.t(590, y + 98, '下面一行合起来是年轻代：新对象先放 Eden。', 14)
g.t(590, y + 124, 'From 和 To 是两个幸存区，各 1.6 MB。', 14)
g.h = y + 160
g.o[1] = f'<rect width="{g.w}" height="{g.h}" fill="#fff"/>'
g1 = g

# ---------------------------------------------------------------- 2 分配
g = Svg(1080, 760, '对象在堆里怎样分配')
g.t(40, 40, '执行 Box a = new Box(40) 时发生了什么', 20, b=True)
steps = [('1 查类', ['常量池 → Box 类', '没加载就先加载', '得到对象大小 16 字节']),
         ('2 切一块内存', ['在自己的 TLAB 里', '指针往后挪 16 字节', '不用加锁']),
         ('3 清零、填对象头', ['字段先全是 0', '写 mark word', '写类指针']),
         ('4 执行构造方法', ['<init> 把 40', '写进 value', '']),
         ('5 引用入栈', ['地址存进局部变量 a', '对象在堆，', '引用在栈'])]
for i, (h, ls) in enumerate(steps):
    x = 40 + i * 204
    g.box(x, 64, 184, 108, BLUE if i != 1 else GREEN); g.t(x + 12, 88, h, 15, b=True)
    for k, l in enumerate(ls): g.t(x + 12, 112 + k * 21, l, 14)
    if i < 4: g.ln([(x + 184, 118), (x + 203, 118)])
g.t(40, 214, '第 2 步放大看：每个线程先从 Eden 领一块自己的 TLAB', 17, b=True)
g.box(40, 262, 1000, 96, ('#f7fbf8', GREEN[1]), sw=2); g.t(40, 252, 'Eden', 14, GREEN[1], b=True)
def tlab(x, w, used, name, c, tx):
    g.box(x, 276, w, 68, ('#fff', c[1])); g.box(x, 276, used, 68, c)
    for k in range(1, int(used // 24)): g.ln([(x + k * 24, 276), (x + k * 24, 344)], c[1], None, w=.7)
    g.t(tx, 380, name, 14, c[1], b=True)
    g.ln([(x + used, 400), (x + used, 347)], c[1]); g.t(x + used, 416, 'top', 13, c[1], 'middle', mono=True)
tlab(52, 280, 168, 'main 线程的 TLAB', BLUE, 52); tlab(344, 280, 96, '线程 B 的 TLAB', AMBER, 456)
g.t(834, 315, '还没领走的 Eden', 14, MUT, 'middle')
g.t(40, 446, '分配 = 检查 top + 大小 ≤ 末尾，然后 top += 大小。各线程只动自己的 top，所以不用锁。', 14)
g.t(40, 469, 'TLAB 用完，再去 Eden 领一块（要同步）。实测第一块 264 KB。Eden 也用完，就触发一次年轻代 GC。', 14)
g.t(40, 514, '对象本身的样子（64 位 JDK 21，默认压缩指针）', 17, b=True)
def obj(x, y, parts, cap):
    for w, lab, sub, c in parts:
        g.box(x, y, w, 46, c, 0); g.t(x + w / 2, y + 21, lab, 14, a='middle'); g.t(x + w / 2, y + 38, sub, 12, MUT, 'middle'); x += w + 0
    g.t(40, y + 27, cap, 14, b=True)
obj(190, 532, [(200, 'mark word：锁、hash、年龄', '8 字节', PURP), (130, '类指针', '4 字节', BLUE), (130, 'value = 40', '4 字节', GREEN)], 'Box')
g.t(672, 559, '共 16 字节', 14, MUT)
obj(190, 592, [(200, 'mark word', '8 字节', PURP), (130, '类指针', '4 字节', BLUE), (130, '长度 1024', '4 字节', AMBER), (240, '1024 个元素', '1024 字节', GREEN)], 'byte[1024]')
g.t(912, 619, '共 1040 字节', 14, MUT)
g.t(40, 678, '不走 Eden 的情况', 15, b=True)
g.t(190, 678, '特别大的数组：Eden 放不下时直接进老年代；G1 里超过半个 Region 的对象放进专门的 Humongous 区。', 14)
g.t(40, 708, '根本不进堆', 15, b=True)
g.t(190, 708, 'JIT 发现对象只在方法内部使用（逃逸分析），会把字段拆成普通变量，不创建对象。', 14)
g.h = 736
g.o[1] = f'<rect width="{g.w}" height="{g.h}" fill="#fff"/>'
g.save('2-allocation.svg')

# ---------------------------------------------------------------- 3 年轻代 GC
g = Svg(1080, 900, '年轻代垃圾回收：复制和晋升')
g.t(40, 40, '年轻代 GC：只搬活的，剩下的整块清空', 20, b=True)
g.t(40, 64, '数字是 GcDemo 的真实日志。每 50 个 1 KB 数组留下 1 个，其余立刻变成垃圾。', 14, MUT)
g.box(40, 80, 22, 16, LIVE, 2); g.t(70, 93, '活对象（方块里的数字是年龄）', 13)
g.box(290, 80, 22, 16, DEAD, 2); g.t(320, 93, '垃圾', 13)
X = dict(E=(160, 390), A=(562, 110), B=(684, 110), O=(806, 234))
def row(y, tag, sub, E, A, B, O, labs):
    g.t(40, y + 26, tag, 15, b=True)
    for k, l in enumerate(sub): g.t(40, y + 47 + 18 * k, l, 13, MUT)
    for k, (name, cells) in zip('EABO', zip(labs, (E, A, B, O))):
        x, w = X[k]; g.box(x, y, w, 64, ('#fff', INK if cells else LINE))
        g.t(x + w / 2, y - 7, name, 13, MUT, 'middle')
        for j, c in enumerate(cells):
            cx = x + 6 + j * 25
            g.box(cx, y + 20, 22, 24, DEAD if c == 'x' else LIVE, 2)
            if c != 'x': g.t(cx + 11, y + 37, str(c), 13, GREEN[1], 'middle', True)
full = list('xxx0xxxx0xxx0xx'); full = [0 if c == '0' else c for c in full]
L1, L2 = ('Eden', 'S0（From）', 'S1（To）', '老年代'), ('Eden', 'S0（To）', 'S1（From）', '老年代')
row(140, 'Eden 满了', ['第 1 次 GC 前'], full, [], [], [], L1)
g.ln([(355, 204), (355, 222), (739, 222), (739, 234)], GREEN[1]); g.t(547, 217, '活的复制到空的幸存区，年龄变 1', 13, GREEN[1], 'middle')
row(258, '第 1 次 GC 后', ['13184K → 328K'], [], [], [1], [], ('Eden（整块清空）', 'S0', 'S1', '老年代'))
row(366, '又满了', ['第 2 次 GC 前'], full, [], [1], [], L2)
g.ln([(355, 430), (355, 448), (600, 448), (600, 460)], GREEN[1]); g.ln([(739, 430), (739, 448), (634, 448), (634, 460)], GREEN[1])
g.t(478, 443, 'Eden 和 S1 的活对象都搬到 S0', 13, GREEN[1], 'middle')
row(484, '第 2 次 GC 后', ['13512K → 591K', '年龄 2、年龄 1'], [], [2, 1], [], [], ('Eden（整块清空）', 'S0', 'S1（清空）', '老年代'))
row(592, '第 3 次 GC 后', ['13775K → 855K', '幸存区过半了'], [], [], [3, 2, 1], [], ('Eden（整块清空）', 'S0（清空）', 'S1', '老年代'))
g.ln([(709, 656), (709, 676), (920, 676), (920, 690)], RED[1], 'r'); g.t(814, 671, '年龄到 3 的晋升', 13, RED[1], 'middle')
row(714, '第 4 次 GC 后', ['老年代', '1074K → 1401K'], [], [3, 2, 1], [], [3], ('Eden（整块清空）', 'S0', 'S1（清空）', '老年代（+327K）'))
g.t(40, 818, '每次只停 0.35 到 0.47 毫秒：GC 的工作量取决于活对象有多少，和垃圾有多少无关。', 15, b=True)
g.t(40, 843, '晋升年龄上限是 15。这里第 3 次就定为 3，因为幸存区里的活对象超过了它容量的一半（876 KB > 800 KB）。', 14)
g.t(40, 866, '图中只画出几个代表性的方块；启动时老年代已有的 1074K 是 JDK 自带的归档对象，没有画。', 13, MUT)
g.h = 886
g.o[1] = f'<rect width="{g.w}" height="{g.h}" fill="#fff"/>'
g.save('3-young-gc.svg')

# ---------------------------------------------------------------- 4 可达性和算法
g = Svg(1080, 800, '怎样判断垃圾，怎样回收')
g.t(40, 40, '第一步：从 GC Root 出发，走得到的就是活的', 20, b=True)
g.box(40, 64, 250, 232, AMBER); g.t(56, 90, 'GC Root（起点）', 15, b=True)
roots = ['线程栈里的局部变量', '静态字段', 'JNI 引用', '正在用的锁对象']
for i, r in enumerate(roots): g.box(56, 104 + i * 46, 218, 36, ('#fff', AMBER[1])); g.t(70, 127 + i * 46, r, 14)
g.box(340, 64, 700, 232, ('#f7fbf8', GREEN[1]), sw=2); g.t(356, 88, '堆', 15, GREEN[1], b=True)
def n(x, y, l, live=True): g.box(x, y, 72, 36, LIVE if live else DEAD); g.t(x + 36, y + 23, l, 15, a='middle', b=True)
n(400, 104, 'A'); n(530, 104, 'B'); n(660, 104, 'C'); n(400, 160, 'D'); n(530, 220, 'E')
g.ln([(274, 122), (398, 122)]); g.ln([(472, 122), (528, 122)]); g.ln([(602, 122), (658, 122)])
g.ln([(274, 168), (398, 176)]); g.ln([(472, 186), (528, 226)])
n(790, 104, 'X', False); n(930, 104, 'Y', False); n(860, 220, 'Z', False)
g.ln([(862, 114), (928, 114)], RED[1], 'r'); g.ln([(930, 130), (864, 130)], RED[1], 'r')
g.t(896, 168, 'X 和 Y 互相引用，', 14, RED[1], 'middle'); g.t(896, 188, '但没有 Root 能走到：是垃圾', 14, RED[1], 'middle')
g.t(40, 326, '所以 JVM 不用“引用计数”：计数法里 X 和 Y 的计数都是 1，永远回收不掉。GcDemo 里实测，这样的一对被回收了。', 14)
g.t(40, 374, '第二步：三种回收办法', 20, b=True)
mem = 'LxLxxLxLLx'
def strip(x, y, s):
    for i, c in enumerate(s):
        g.box(x + i * 32, y, 30, 34, LIVE if c == 'L' else DEAD if c == 'x' else ('#fff', LINE), 2)
def algo(y, name, after, lines, who, two=False):
    g.t(40, y + 23, name, 16, b=True); strip(190, y, mem); g.ln([(516, y + 17), (556, y + 17)])
    strip(564, y, after)
    for k, l in enumerate(lines): g.t(190, y + 58 + k * 21, l, 14)
    g.t(906, y + 15, '用在', 13, MUT)
    for k, l in enumerate(who): g.t(906, y + 34 + k * 19, l, 14)
algo(396, '标记-清除', 'L.L..L.LL.', ['不搬对象，只把垃圾的位置记成空闲。', '缺点：空闲处零零碎碎，放不下大对象。'], ['CMS（JDK 14 已删）', '本仓库的 mjvm'])
algo(500, '标记-整理', 'LLLLL.....', ['活对象挤到一头。没有碎片，也不多占地方。', '缺点：要搬对象、改所有引用，较慢。适合活对象多的老年代。'], ['Serial、Parallel', '的老年代'])
algo(604, '复制', '..........', ['活对象搬到空地，原来那块整个清空。', '好处：没有碎片，分配只要挪指针。', '缺点：要留一块空地。适合活对象少的年轻代。'], ['几乎所有年轻代', 'G1、ZGC 按区域用'])
g.box(564, 604, 318, 34, ('#fff', LINE), 2); g.t(723, 626, '原来的空间：全空', 14, MUT, 'middle')
strip(564, 642, 'LLLLL')
g.t(732, 664, '新空间', 14, MUT)
g.h = 728
g.o[1] = f'<rect width="{g.w}" height="{g.h}" fill="#fff"/>'
g.save('4-reachability-and-algorithms.svg')

# ---------------------------------------------------------------- 5 G1
g = Svg(1080, 560, 'G1 的 Region')
g.t(40, 40, 'G1：把堆切成许多小 Region，每次只回收一部分', 20, b=True)
g.t(40, 64, 'JDK 9 起，它是服务器级机器上的默认 GC。示意图，格子数不代表真实大小。', 14, MUT)
before = ['EOFEOSFO', 'OEFOEFHH', 'FOEOFEOS']
after_ = ['FOFFFFFO', 'OFSOFOHH', 'FFFOSFOF']
K = dict(E=('#dbeafe', '#2563eb', 'E'), S=('#ebe4fd', '#6d28d9', 'S'), O=('#fdecc8', '#b45309', 'O'), H=('#fde2e2', '#b91c1c', 'H'), F=('#fff', '#c3c9d2', ''))
def grid(x, rows, mark=()):
    for r, row_ in enumerate(rows):
        for c, k in enumerate(row_):
            f, st, l = K[k]; g.box(x + c * 54, 108 + r * 54, 50, 50, (f, st), 3, sw=1.4)
            if l: g.t(x + c * 54 + 25, 139 + r * 54, l, 17, st, 'middle', True)
            if (r, c) in mark: g.box(x + c * 54 - 2, 106 + r * 54, 54, 54, ('none', RED[1]), 5, sw=3)
g.t(40, 98, '一次混合回收之前', 15, b=True); g.t(612, 98, '之后', 15, b=True)
ev = [(r, c) for r, row_ in enumerate(before) for c, k in enumerate(row_) if k in 'ES'] + [(2, 1), (0, 4)]
grid(40, before, ev); grid(612, after_); g.ln([(482, 186), (600, 186)]); g.t(541, 176, '活的复制走', 13, MUT, 'middle')
for i, (k, l) in enumerate([('E', 'Eden'), ('S', '幸存区'), ('O', '老年代'), ('H', '大对象'), ('F', '空闲')]):
    x = 40 + i * 130; f, st, _ = K[k]; g.box(x, 290, 22, 22, (f, st), 3); g.t(x + 30, 307, l, 14)
g.box(700, 290, 22, 22, ('none', RED[1]), 3, sw=3); g.t(730, 307, '这次选中回收的 Region', 14)
for i, l in enumerate([
    ('不再是两大块', '哪个 Region 当 Eden、当老年代，随时可以改。'),
    ('挑垃圾多的先收', '名字 Garbage-First 就是这个意思。年轻代全收，老年代只挑几个最划算的。'),
    ('控制停顿', '按 -XX:MaxGCPauseMillis（默认 200 毫秒）估算这次收几个。这是目标，不是保证。'),
    ('标记时不停程序', '老年代的标记和 Java 线程同时进行，只有开头、收尾和复制时要停。')]):
    g.t(40, 356 + i * 30, l[0], 15, b=True); g.t(200, 356 + i * 30, l[1], 14)
g.h = 474
g.o[1] = f'<rect width="{g.w}" height="{g.h}" fill="#fff"/>'
g.save('5-g1.svg')

g1.save('1-process-memory.svg')

# ---------------------------------------------------------------- 6 mjvm 的 GC
g = Svg(1080, 1000, 'mjvm 的垃圾回收')
g.t(40, 40, 'mjvm 的一次 GC', 20, b=True)
g.t(40, 74, '1 停下所有线程（safepoint.h）', 17, b=True)
g.box(470, 92, 300, 196, ('#fdf2f2', RED[1]), dash=True); g.t(620, 110, '所有线程都停着', 13, RED[1], 'middle', True)
def bar(y, x0, x1, c, txt): g.box(x0, y, x1 - x0, 34, c, 3); g.t((x0 + x1) / 2, y + 22, txt, 13, a='middle')
for i, l in enumerate(['线程 A', '线程 B', '线程 C']): g.t(40, 142 + i * 56, l, 15, b=True)
STOP = ('#fff', LINE)
bar(120, 130, 330, GREEN, '执行字节码'); bar(120, 332, 468, AMBER, '堆满，要求 GC'); bar(120, 470, 770, RED, '标记、清除'); bar(120, 772, 1040, GREEN, '拿到内存，继续')
bar(176, 130, 400, GREEN, '执行字节码'); bar(176, 402, 468, AMBER, '发现'); bar(176, 470, 770, STOP, '停在安全点'); bar(176, 772, 1040, GREEN, '继续执行')
bar(232, 130, 620, GRAY, '在内核里睡觉（等锁、sleep），本来就不碰堆'); bar(232, 622, 770, STOP, '醒了也先等'); bar(232, 772, 1040, GREEN, '继续执行')
g.t(40, 312, 'B 在每条字节码之前看一眼 gc_request，所以最多再执行一条就停。停之前把寄存器和 sp 存好，GC 才能看它的栈。', 14)

g.t(40, 364, '2 标记：从 GC Root 出发（gc.h 的 mark_roots、drain）', 17, b=True)
g.box(40, 382, 300, 150, AMBER); g.t(56, 406, 'GC Root', 15, b=True)
for i, l in enumerate(['每个线程的寄存器和整段 C 栈', '静态字段', '字符串常量池']): g.box(56, 416 + i * 38, 268, 32, ('#fff', AMBER[1])); g.t(68, 437 + i * 38, l, 14)
g.t(370, 406, '扫描栈：保守', 15, b=True)
g.t(370, 428, 'C 栈上的 8 个字节分不清是整数还是指针。只要落在某个对象里，', 14)
g.t(370, 448, '就当它是引用。可能多留垃圾，但不会错杀活对象。', 14)
g.t(370, 482, '扫描对象：精确', 15, b=True)
g.t(370, 504, '对象知道自己的类，类知道哪些字段是引用，只看那些字段。', 14)
g.t(370, 524, '标过的不再进栈，所以循环引用不会绕圈。', 14)

g.t(40, 584, '3 清除：没标记的连成空闲链表（sweep）', 17, b=True)
cells = [(1, 'L', 'A'), (2, 'x', ''), (1, 'L', 'B'), (1, 'x', ''), (1, 'x', ''), (2, 'L', 'C'), (1, 'x', ''), (3, 'F', '空闲')]   # 每单位 72 宽
def heap(y, cs):
    x = 184; out = []
    for w, k, l in cs:
        c = LIVE if k == 'L' else DEAD if k == 'x' else ('#fff', LINE)
        g.box(x, y, w * 71, 44, c, 2); out.append((x, w, k))
        if l: g.t(x + w * 71 / 2, y + 28, l, 15 if k == 'L' else 13, INK if k == 'L' else MUT, 'middle', k == 'L')
        x += w * 71
    return out
g.t(40, 630, '标记完', 15, b=True); xs = heap(602, cells)
for r_, (lab, f) in enumerate([('start_bits', lambda k: k in 'Lx'), ('mark_bits', lambda k: k == 'L')]):
    g.t(40, 668 + r_ * 22, lab, 13, MUT, mono=True)
    for x, w, k in xs:
        for j in range(w):
            on = f(k) and j == 0
            g.t(x + j * 71 + 35, 668 + r_ * 22, '1' if on else '0', 13, GREEN[1] if on else LINE, 'middle', on, True)
g.t(40, 748, '清除后', 15, b=True)
xs = heap(720, [(1, 'L', 'A'), (2, 'F', '空闲'), (1, 'L', 'B'), (2, 'F', '空闲，两块合一'), (2, 'L', 'C'), (4, 'F', '空闲')])
free = [(x + w * 71 / 2) for x, w, k in xs if k == 'F']
g.t(40, 796, 'free_list', 13, MUT, mono=True)
g.ln([(120, 792), (free[0], 792), (free[0], 767)])
g.ln([(free[0] + 30, 764), (free[0] + 30, 782), (free[1], 782), (free[1], 767)]); g.ln([(free[1] + 30, 764), (free[1] + 30, 782), (free[2], 782), (free[2], 767)])
g.t(40, 832, 'start_bits 记“这里是一个对象的开头”，mark_bits 记“这次走到了”。有 1 没 1，就是垃圾。', 14)
g.t(40, 855, '活对象 A、B、C 的地址都没变。链表节点就写在空闲内存自己身上，不另占地方。', 14)
g.t(40, 878, '下次 new 从链表里找第一个够大的洞，切下前面一段。', 14)
g.h = 900
g.o[1] = f'<rect width="{g.w}" height="{g.h}" fill="#fff"/>'
g.save('6-mjvm-gc.svg')
