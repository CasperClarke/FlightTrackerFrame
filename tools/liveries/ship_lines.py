"""Celebrity, Princess and Holland America."""
import math, re
from ship_kit import *
from ship_carnival import terraces
from ship_ncl import ribbon, flow
from ships import SKY

def tall(steps, k):
    """The same drawing for a shorter ship: a ship is always 1000 long, so a shorter one stands higher."""
    Y = lambda y: n1(SKY - (SKY - y) * k); o = []
    def way(d):
        i = [0]
        def num(m): i[0] += 1; return m[0] if i[0] % 2 else str(Y(float(m[0])))
        return re.sub(r'-?\d+\.?\d*', num, d)
    for s in flat(steps):
        s = list(s); t = s[0]
        if t in ('p', 's', 'g', 'h'): s[1] = way(s[1])
        if t == 'g': s[4], s[5] = Y(s[4]), Y(s[5])
        if t == 'bal': s[3], s[5] = Y(s[3]), n1(s[5] * k)
        if t == 'win': s[3], s[6] = Y(s[3]), n1(s[6] * k)
        if t in ('boat', 't'): s[2] = Y(s[2])
        o.append(s)
    return o
def mirror(x0, k, base, *q): return [((x0 - x) * k, (base - y) * k) for x, y in q]
def dots(x0, x1, ups, step=9, s=3, c='#3a4d5b'): return [w for u in ups for w in ports(x0, x1, u, step, s, c)]
def pale(x0, x1, up, step=9, s=2.8, c='#8fa3bd'): return ports(x0, x1, up, step, s, c)

# ---------------------------------------------------------------- Celebrity
BLUE_, BLUE2 = '#26498f', '#122a5e'
SEA = dict(wall='#e8edf0', room='#4a5d6c', rl='#8b9fae')
def cross(x, up, h, c='#ffffff'):
    """Celebrity's X: a wide stroke and a thin one."""
    w = h * .92; return [P(c, (x, up + h), (x + w * .34, up + h), (x + w, up), (x + w * .66, up)), P(c, (x + w * .78, up + h), (x + w, up + h), (x + w * .24, up), (x, up))]
EDGE_HULL = [(9, 64), (1, 34, 0, 6), (6, 0), (984, 0), (1000, 12), (996, 38), (330, 38), (232, 40), (205, 50), (100, 60), (60, 63)]
def edge():
    """A straight bow, balconies that are part of the wall, and the Magic Carpet in its orange frame at the side."""
    o = [G('#ffffff', '#cfd8dd', 60, 34, (180, 34), (190, 56), (980, 56), (992, 34)), *tiers(8, 8.2, 52, (96, 150), (974, 932), (176, 206), (902, 890), 1.1, 7.2, holes=0, **SEA)]
    # The white shoulder with round windows, and the white stern.
    o += [G('#ffffff', '#d3dbe0', 104, 56, (74, 58), (82, 84), (92, 102), (178, 102), (206, 56)), *dots(98, 182, (96, 88, 80, 72), 9.4, 4.6)]
    o += [G('#ffffff', '#cdd6dc', 100, 38, (906, 38), (898, 100), (944, 100), (988, 38)), *dots(910, 938, (94, 85, 76), 9, 4.4), *dots(912, 958, (67, 58, 49), 9, 4.4)]
    # The slope of dark glass over the bridge.
    o += [G('#33506f', '#16263a', 126, 100, (92, 104), (128, 124), (206, 124), (206, 104)), *[S('#8fa9c0', .8, (92 + i * 20, 104), (126 + i * 17, 124)) for i in range(1, 6)], *bridge(84, 190, 101, 6, 8)]
    o += house(140, 306, 118, 128, 14, 6, '#2f4a68') + house(168, 300, 128, 138, 14, 8, '#2f4a68') + dome(196, 138, 7) + dome(284, 138, 8) + dome(260, 138, 6) + tower(232, 138, 36, 30)
    o += [G('#4f7396', '#274059', 134, 118, (322, 118), (330, 128, 348, 134), (366, 128, 374, 118)), *[S('#a9c0d2', .8, (330 + i * 9, 118), (338 + i * 5, 133 - abs(i - 2) * 1.6)) for i in range(5)]] + rail(376, 460, 117.6, 4) + dome(404, 118, 6)
    o += house(536, 600, 117.6, 126, 6, 4, 'win') + house(720, 806, 117.6, 126, 8, 8, 'win') + [G('#7f9f6a', '#4f7a48', 122, 117, (800, 117), (806, 121), (892, 121), (896, 117))] + rail(604, 720, 117.6, 4) + rail(894, 932, 117.6, 4) + dome(846, 121, 8) + dome(822, 121, 6)
    o += [RG(DARK, '#7e8d98', 200, 780, 38, 52), win(212, 776, 52, 58, 1.8, 14, '#dbe2e6'), *boats([246, 304, 362, 420, 560, 618, 676, 734], 50, 44, '#e2562c'), R('#f6f7f6', 196, 806, 51.4, 53.6)]
    q = EDGE_HULL; o += [G(BLUE_, BLUE2, 64, 0, *q), H('#33ffffff', '#00ffffff', 0, 120, *q), H('#00000000', '#44000000', 930, 1000, *q), S('#dfe7ee', 1, (10, 63.6), (100, 60), (205, 50), (232, 40), (995, 38)), PAINT]
    o += pale(262, 408, 28, 9.6, 3) + pale(640, 830, 28, 9.6, 3) + pale(236, 408, 17, 12, 2.6) + pale(646, 850, 17, 12, 2.6) + [P('#0f2048', (52, 22), (52, 27), (64, 27), (64, 22)), S('#c9d6e4', .8, (52, 27), (64, 27))]
    # The white landing under the frame, and the frame itself.
    a = [(416, 0), (436, 22), (466, 37), (524, 37), (560, 26), (596, 12), (628, 0)]
    o += [['p', flow(a) + ' Z', '#fbfbf9'], F('#f08a1f', 2.2, *a), *ports(476, 520, 30, 12, 7, '#2f4252'), *ports(452, 560, 17, 13, 6.4, '#2f4252'), *ports(440, 590, 7, 12, 3, '#5b6c7a')]
    o += [R('#59708f', 469, 521, 40, 144), win(471, 520, 118, 10, 7.6, 5, '#26394e'), *[win(471, 520, 110 - i * 8.2, 10, 7.6, 5.4, '#26394e') for i in range(9)], *[S('#e9eef1', 1, (469, 104 - i * 8.2), (521, 104 - i * 8.2)) for i in range(8)]]
    o += [S('#f08a1f', 5, (467, 36), (467, 144)), S('#f08a1f', 5, (523, 36), (523, 144)), F('#f08a1f', 6, (467, 140), (468, 147), (476, 148), (514, 148), (522, 147), (523, 140)), S('#c76510', 1, (470, 38), (470, 143)), S('#c76510', 1, (526, 38), (526, 143))]
    return o + [G('#ffffff', '#cfd9de', 124, 118, (440, 118), (446, 124), (544, 124), (550, 118)), RG('#33485a', '#6b8294', 442, 548, 110, 118), win(446, 546, 118, 9, .9, 8, '#c9d4da'), S('#f08a1f', 2.4, (436, 109), (554, 109)), OWN]
def celebrity(name, kind):
    full = name.upper()
    if kind == 'edge': return [SPLIT, G('#5f7286', '#2b3c50', 136, 117, (622, 117), (616, 136), (712, 136), (706, 117)), *[S('#e9eef1', 1.2, (630 + i * 18, 117), (640 + i * 18, 135)) for i in range(4)], P('#ffffff', (598, 131), (600, 135), (712, 135), (708, 131)), G(BLUE_, BLUE2, 162, 134, (601, 134), (621, 162), (730, 162), (712, 134)), P('#ffffff', (712, 134), (718, 143), (748, 139), (732, 134)), *([*cross(624, 137, 23, '#f08a3a'), fit(647, 141, 15, 60, '#ffffff', 'CEL')] if name == 'Xcel' else [fit(628, 141, 17, 86, '#ffffff', full)]), fit(110, 46, 7, 34, '#ffffff', 'Celebrity', 1), *([*cross(146, 41, 15, '#f08a3a'), fit(161, 44, 9, 30, '#ffffff', 'CEL')] if name == 'Xcel' else [fit(146, 45, 8, 44, '#ffffff', full)]), *cross(884, 14, 13), fit(858, 17, 6.4, 24, '#ffffff', 'Celebrity', 1), fit(900, 17, 6.4, 24, '#ffffff', 'Cruises', 1)]
    if kind in ('solstice', 'reflection'): return [SPLIT, fit(150, 22, 8, 38, '#ffffff', 'Celebrity', 1), fit(191, 22, 9.4, 62, '#ffffff', full), *cross(868, 9, 16), fit(836, 13, 7, 28, '#ffffff', 'Celebrity', 1), fit(888, 13, 7, 28, '#ffffff', 'Cruises', 1)]
    white = [] if name in ('Millennium', 'Summit') else [['clip', path(hull(62, 37, 40, 66, 230, foot=998)[0])], G('#ffffff', '#cbd5dc', 34, 0, (0, 34), (60, 24), (150, 17.6), (260, 17.6), (1000, 20), (1000, 0), (0, 0)), H('#40304a60', '#00304a60', 0, 90, (0, 34), (60, 24), (90, 21), (90, 0), (0, 0)), ['unclip']]
    if white: return white + [SPLIT, *dots(290, 840, (15,), 9.4, 3, '#44586a'), *dots(250, 850, (7,), 12, 2.6, '#5b6c7a'), fit(150, 23, 8, 38, '#ffffff', 'Celebrity', 1), fit(191, 23, 9.4, 76, '#ffffff', full), *cross(886, 3, 13, '#1d3a78'), fit(858, 7, 6, 25, '#1d3a78', 'Celebrity', 1), fit(903, 7, 6, 25, '#1d3a78', 'Cruises', 1)]
    return [SPLIT, fit(150, 21, 9, 42, '#ffffff', 'Celebrity', 1), fit(195, 21, 10.4, 78, '#ffffff', full), *cross(886, 21, 15), fit(854, 25, 7, 28, '#ffffff', 'Celebrity', 1), fit(906, 25, 7, 28, '#ffffff', 'Cruises', 1)]
def fin(x, base, h, w, top=1):
    """Celebrity's funnel: blue, leaning back, with the X and a black edge at the top."""
    p = lambda a, b: (x + w * a + h * b * .2, base + h * b)
    return [G('#35579f', '#142a5c', base + h, base, p(-.12, 0), p(.12, .5) + p(-.16, .96), p(-.3, 1.02), p(.98, 1), p(.96, .5) + p(1.24, 0)), P('#101b33', p(-.3, 1.02), p(.98, 1), p(.97, .93), p(-.22, .95)), S('#6f8fc8', .9, p(-.04, .1), p(1.12, .1)), *(cross(x + w * .16 + h * .1, base + h * .38, h * .44) if top else [])]
def solstice(kind='solstice'):
    """Two blue funnels, a blue hull up to the boats and tents over the lawn between the funnels."""
    q, h = hull(60, 38, 38, 42, 210, BLUE_, BLUE2, foot=978)
    o = [G('#ffffff', '#cfd8dd', 60, 34, (84, 36), (92, 56), (970, 56), (984, 34)), *tiers(6, 9, 52, (96, 134), (978, 942), (164, 186), (930, 920), 1.1, 7.4, holes=1, **SEA)]
    # The balconies swing out amidships.
    o += [G('#ffffff', '#c3ced6', 108, 50, (568, 52), (574, 104), (662, 104), (668, 52)), *[bal(576, 660, 61 + i * 9, 1, 9, 7.4, '#dfe5e9', '#34495a', '#6d8ba2') for i in range(6)], S('#8895a0', .8, (570, 52), (574, 104)), S('#8895a0', .8, (667, 52), (663, 104))]
    o += bridge(116, 226, 92, 7, 10) + house(150, 380, 106, 114, 12, 12, '#25406b') + house(166, 330, 114, 122, 12, 10, '#25406b') + tower(292, 122, 44, 30) + dome(232, 122, 6) + dome(420, 107, 8) + rail(384, 590, 106.4, 4)
    o += [*[P('#e6c680', (470 + i * 17, 107), (472 + i * 17, 112), (484 + i * 17, 112), (486 + i * 17, 107)) for i in range(5)]]
    o += [G('#ffffff', '#cbd4d9', 126, 106, (590, 106), (600, 122, 622, 126), (924, 116), (934, 106)), P('#213a66', (597, 108), (606, 120, 624, 123), (918, 114), (928, 108)), win(612, 920, 120, 9, .9, 11, '#7f97b8'), S('#ffffff', 1.4, (600, 114), (926, 111))]
    o += [w for i in range(4) for w in (['p', flow([(706 + i * 26, 119), (716 + i * 26, 124), (720 + i * 26, 131), (725 + i * 26, 123), (734 + i * 26, 118)], True, .3), '#ecd39a'], S('#c9a964', .8, (720 + i * 26, 119), (720 + i * 26, 131)))]
    o += fin(664, 122, 40, 32) + fin(804, 118, 42, 32, 0) + dome(900, 115, 6) + tower(882, 115, 14, 10)
    o += [RG(DARK, '#7e8d98', 300, 890, 38, 52), win(312, 886, 52, 38, 1.8, 14, '#dbe2e6'), *boats([350, 388, 426, 464, 502, 540, 680, 718, 756, 794, 832, 870], 50, 32, '#e07a34'), R('#f6f7f6', 292, 906, 51.4, 53.6)]
    o += h + [S('#e6ecf1', 1.4, (3, 60), (116, 44), (210, 38), (996, 38)), PAINT]
    return o + bowports(112, 206, 34.6, 9, 3) + pale(330, 850, 28, 9.4, 3) + pale(250, 820, 17, 12, 2.6) + pale(912, 974, 30, 9, 3) + pale(560, 850, 8, 16, 2.2) + [OWN]
def millennium():
    """One big blue funnel with a wide X, glass lifts at the side, and a white stern."""
    q, h = hull(62, 37, 40, 66, 230, BLUE_, BLUE2, foot=998)
    o = [G('#ffffff', '#cfd8dd', 62, 34, (86, 40), (100, 60), (960, 60), (1000, 34)), *tiers(5, 9.4, 50, (92, 160), (996, 952), (222, 236), (940, 900), 1.1, 7.8, holes=0, **SEA)]
    o += [G('#ffffff', '#d3dbe0', 96, 40, (84, 44), (92, 64), (150, 94), (222, 94), (222, 44)), *dots(104, 216, (62, 54), 9.6, 4.4), *dots(122, 216, (71,), 9.6, 4.4), *dots(140, 216, (80,), 9.6, 4.4), *dots(158, 216, (89,), 9.6, 4.4)]
    o += bridge(150, 262, 97, 7, 10) + house(186, 350, 106, 115, 14, 10, '#25406b') + house(210, 324, 115, 124, 14, 10, '#25406b') + dome(236, 124, 6) + tower(286, 124, 34, 24) + [G('#33569f', '#152b5c', 140, 124, (296, 124), (304, 140), (318, 140), (318, 124))]
    o += rail(352, 590, 97.6, 4) + house(356, 560, 97.6, 107, 6, 6, '#25406b') + dome(420, 107, 6)
    o += [G('#ffffff', '#cbd4d9', 118, 97, (584, 97), (598, 114, 620, 118), (770, 114), (786, 97)), P('#213a66', (592, 99), (604, 112, 622, 115), (764, 111), (780, 99)), win(612, 772, 111, 9, .9, 11, '#7f97b8')]
    # The funnel leans back, its front edge sweeps out over the deck.
    o += [G('#3d62b0', '#142a5c', 168, 114, (628, 114), (640, 130, 634, 150), (640, 160, 656, 164), (722, 168), (724, 158, 704, 140), (706, 124, 728, 114)), P('#101b33', (654, 163), (722, 168), (722, 163), (650, 159)), *cross(646, 120, 34)]
    o += [w for i in range(3) for w in (S('#dfe5e8', 1.6, (738 + i * 14, 112), (738 + i * 14, 136)),)] + [S('#dfe5e8', 1.6, (736, 136), (768, 136))]
    o += house(784, 912, 97.6, 107, 8, 12, '#25406b') + dome(812, 107, 7) + dome(836, 107, 5) + tower(862, 107, 24, 16) + dome(890, 107, 8)
    # Lifts behind blue glass.
    o += [RG('#3b6aa6', '#1b3a68', 604, 642, 40, 97), *[S('#8fb0d6', .8, (604 + i * 9.5, 40), (604 + i * 9.5, 97)) for i in range(1, 4)], *[S('#a9c4e0', .7, (604, 49 + i * 9.4), (642, 49 + i * 9.4)) for i in range(5)]]
    o += [RG(DARK, '#7e8d98', 254, 600, 37, 50), RG(DARK, '#7e8d98', 646, 800, 37, 50), win(262, 598, 50, 40, 1.8, 13, '#dbe2e6'), win(714, 798, 50, 14, 1.4, 13, '#dbe2e6'), *boats([276, 316, 356, 396, 436, 476, 516, 556, 676], 48, 34, '#e07a34'), R('#f6f7f6', 248, 806, 49.4, 51.6)]
    o += [G('#ffffff', '#cdd6dc', 58, 38, (802, 38), (802, 58), (992, 58), (1000, 38)), *dots(812, 978, (54,), 9, 4.6)] + h + [S('#e6ecf1', 1.4, (3, 62), (126, 44), (230, 37), (998, 40)), PAINT]
    return o + bowports(130, 226, 35, 9.4, 3) + pale(290, 840, 26, 9.4, 3) + pale(250, 850, 15, 12, 2.6) + [OWN]
def celebrity_top(kind):
    if kind == 'edge':
        o = base(60, [246, 304, 362, 420, 560, 618, 676, 734], 44, '#e2562c', 96, '#26498f') + roof(150, 300, -36, 36, '#eef2f4', '#c3ced5', 12, 20) + globe(196, 18, 7) + globe(284, -18, 7) + roof(322, 374, -30, 30, '#4f7396', '#274059', 8, 14) + lido(384, 560, 50, 1)
        return o + [slab(440, 552, 56, 78, '#f08a1f', 5), slab(444, 548, 58, 75, '#e6ecef', 4), slab(462, 528, 48, 60, '#f08a1f', 3)] + roof(596, 730, -34, 34) + [slab(622, 728, -30, -22, BLUE_, 3), slab(622, 728, 22, 30, BLUE_, 3)] + stack(680, 0, 34, 15, '#26498f', '#122a5e', 5, '#0b1220') + [slab(762, 884, -46, 46, '#6f9f5c', 10), *tub(790, 24, 6), *tub(850, -22, 6)] + globe(846, 22, 8) + aftpool(894, 46, x1=950)
    if kind in ('solstice', 'reflection'):
        o = base(58, [350 + i * 38 for i in range(6)] + [680 + i * 38 for i in range(6)], 32, '#e07a34', 122, '#26498f') + roof(166, 340, -36, 36, '#eef2f4', '#c3ced5', 12, 20) + globe(232, 18, 6) + globe(420, -20, 8) + lido(392, 580, 48, 2)
        o += roof(606, 706, -34, 34) + stack(672, 0, 22, 14, '#26498f', '#122a5e', 4, '#0b1220') + [slab(714, 800, -46, 46, '#6f9f5c', 8)]
        o += [slab(720 + i * 20, 734 + i * 20, y, y + 13, '#ecd39a' if kind == 'solstice' else '#f4f4ef', 3) for i in range(4) for y in (26, -40)]
        return o + roof(796, 850, -30, 30) + stack(822, 0, 22, 14, '#26498f', '#122a5e', 4, '#0b1220') + globe(900, 14, 6) + aftpool(866, 46, x1=950)
    o = base(55, [276 + i * 40 for i in range(8)] + [676], 34, '#e07a34', 156, '#26498f') + roof(206, 346, -34, 34, '#eef2f4', '#c3ced5', 12, 20) + globe(236, 16, 6) + lido(364, 590, 46, 2) + roof(606, 760, -34, 34) + stack(680, 0, 38, 17, '#26498f', '#122a5e', 5, '#0b1220')
    return o + court(772, 830, 32) + globe(846, 20, 6) + globe(890, -18, 7) + aftpool(852, 44, x1=950)

# ---------------------------------------------------------------- Princess
PB, PN = '#2f7fbf', '#1b3f78'
def witch(x, up, k=1, c=PN, d=PB):
    """The sea witch: a head with long hair that flows aft."""
    p = lambda a, b, w: (x + a * k, up + b * k, w * k)
    return [ribbon(c, p(-9, 1, 1), p(-3, 8, 4), p(8, 8, 4), p(20, 11, 1)), ribbon(d, p(-6, -3, 1), p(3, 2, 3), p(12, 1, 3), p(24, 4, .8)), ribbon(c, p(-3, -7, .8), p(6, -5, 2.4), p(14, -6, 2), p(24, -3, .6)), P('#ffffff', *circle(x - 4 * k, up + 3 * k, 2.6 * k))]
def waves(q, r=1, top=54):
    """The hair of the sea witch, blue on the white bow."""
    a = [ribbon(PN, (10, top - 4, 2), (44, top - 16, 9), (86, top - 22, 7), (130, top - 32, 6), (176, top - 34, 3), (214 * r, top - 38, .6)), ribbon(PB, (16, top - 20, 2), (58, top - 32, 8), (104, top - 36, 6), (150, top - 44, 5), (206 * r, top - 46, .6)), ribbon(PB, (34, top - 2, 1), (72, top - 9, 4.6), (110, top - 19, 4), (150, top - 22, 3), (190 * r, top - 28, .6)), ribbon(PN, (40, top - 38, 1.4), (84, top - 47, 5), (130, top - 50, 3), (176 * r, top - 52, .5))]
    return [['clip', path(q)]] + a + [['unclip']]
PRI = dict(wall='#e4e9ec', room='#33495a', rl='#7f9db2')
def princess_name(a, kind):
    full = a.upper(); at = dict(sphere=((744, 25, 78), (192, 32.4, 56)), royal=((738, 22, 84), (206, 26, 60)), grand=((686, 16.6, 100), (180, 33, 60)), coral=((856, 14.6, 92), (184, 29, 54)), diamond=((690, 16, 98), (172, 31, 62)))[kind]
    u = at[0]; v = at[1]; return waves(dict(sphere=SPHERE, royal=ROYALP, grand=GRANDP, coral=CORAL, diamond=DIAMOND)[kind], 1, dict(sphere=52, royal=50, grand=52, coral=54, diamond=52)[kind]) + [SPLIT, fit(u[0], u[1], 11, u[2], PN, 'PRINCESS CRUISES', 1), fit(v[0], v[1], 7.4, v[2], PN, full, 1)]
def arch(x0, x1, base, h, c='#f7f8f8', seat=None):
    """The long arch that Princess builds round the funnel; the movie screen looks forward from its foot."""
    X = lambda a: x0 + (x1 - x0) * a
    q = [(X(0), base + 1), (X(.14), base + h * .5), (X(.34), base + h * .82), (X(.56), base + h * .92), (X(.8), base + h * .74), (X(.94), base + h * .34), (X(1), base + 1)]; g = G('#8895a0', '#46535f', base + h, base, *q); g[1] = flow(q) + ' Z'
    return [g, F(c, 4.4, *q), S(c, 1.6, (X(.2), base), (X(.42), base + h * .84)), S(c, 1.6, (X(.86), base), (X(.68), base + h * .86)), *pipes(X(.44), base + h * .92, 5, (x1 - x0) * .045, h * .16, (x1 - x0) * .034, ('#8d99a3', '#2b343c'))]
def bigscreen(x, base): return [S('#dfe5e8', 2, (x, base), (x, base + 12)), S('#dfe5e8', 2, (x + 22, base), (x + 22, base + 12)), P('#1d2831', (x - 5, base + 9), (x - 3, base + 24), (x + 26, base + 24), (x + 28, base + 9)), S('#f4f6f6', 1.4, (x - 5, base + 8.6), (x + 28, base + 8.6))]
SPHERE = hull(58, 44, 44, 42, 220, stern=990, foot=974)[0]
def sphere():
    """The glass ball in the middle of the side, a glass dome in front, and blue glass from top to bottom."""
    q, h = hull(58, 44, 44, 42, 220, stern=990, foot=974)
    o = [G('#ffffff', '#cfd8dd', 66, 40, (60, 44), (80, 64), (960, 64), (966, 40)), *tiers(6, 8.4, 56, (92, 140), (972, 982), (190, 212), (930, 940), 1.1, 7.2, holes=0, **PRI), G('#2c5a93', '#17345d', 122, 106, (128, 106), (146, 122), (982, 122), (982, 106)), *[bal(222, 938, 114 + i * 8, 1, 8, 7.2, '#dfe6ea', '#2b4c74', '#6f93b8') for i in range(2)], S('#ffffff', 1.4, (140, 114.4), (984, 114.4)), S('#ffffff', 2, (146, 122.4), (986, 122.4))]
    # In front the decks step up, their rails in slanted white lines.
    o += [P('#f7f8f8', (22 + i * 24, 60 + i * 7), (34 + i * 24, 66 + i * 7), (200, 66 + i * 7), (200, 60 + i * 7)) for i in range(5)] + [win(60 + i * 24, 196, 65.6 + i * 7, 9, 4, 3.6, '#3a5166') for i in range(5)]
    o += bridge(108, 214, 98, 7, 10) + [G('#33659f', '#17345d', 122, 107, (118, 107), (150, 122), (214, 122), (214, 107)), *[S('#8fb0d2', .8, (122 + i * 16, 107), (150 + i * 12, 122)) for i in range(1, 6)]]
    o += [G('#3b6ea8', '#152f56', 148, 122, (196, 122), (198, 140, 220, 147), (240, 151, 262, 147), (284, 140, 286, 122)), *[F('#8fb0d2', .8, (200 + i * 14, 122), (210 + i * 10.4, 137), (228 + i * 4.6, 148)) for i in range(7)], S('#a9c4e0', .8, (199, 134), (284, 134))]
    o += rail(290, 540, 122.6, 4) + house(332, 420, 122.6, 131, 8, 8, 'win') + dome(306, 122.6, 7) + tower(364, 131, 34, 26) + [G('#eef2f4', '#b9c6ce', 160, 131, (384, 131), (392, 160), (402, 160), (398, 131))] + bigscreen(446, 122.6)
    o += arch(544, 732, 122.6, 42) + witch(630, 142, .9) + cage(736, 846, 122.6, 20) + [S('#e2b02a', 2.4, (744, 143), (838, 143)), S('#2f7fbf', 2.4, (744, 133), (838, 133))] + house(850, 930, 122.6, 131, 6, 6, 'win') + dome(946, 122.6, 7) + tower(906, 131, 16, 12)
    o += [RG(DARK, '#7e8d98', 254, 868, 44, 57), win(262, 866, 57, 48, 1.8, 13, '#dbe2e6'), *boats([294, 342, 390, 438, 608, 654, 700, 746, 792, 838], 55, 38, '#e07a34'), R('#f6f7f6', 246, 880, 56.4, 58.6)]
    o += [RG('#214a80', '#122c50', 484, 570, 40, 78), *[S('#6f93b8', .8, (484, 44 + i * 7), (570, 44 + i * 7)) for i in range(5)], G('#4f83bd', '#142f57', 116, 36, *circle(527, 76, 40))]
    o += [w for a in (.25, .55, .82) for w in (['s', flow([(527 - 40 * a, 76), (527 - 40 * a * .72, 76 + 28.6), (527, 116), (527 + 40 * a * .72, 76 + 28.6), (527 + 40 * a, 76), (527 + 40 * a * .72, 76 - 28.6), (527, 36), (527 - 40 * a * .72, 76 - 28.6)], True, 1), '#8fb3d8', .8],)] + [S('#8fb3d8', .8, (527 - math.sqrt(max(0, 1600 - d * d)), 76 + d), (527 + math.sqrt(max(0, 1600 - d * d)), 76 + d)) for d in (-30, -20, -10, 0, 10, 20, 30)] + [F('#dfe8f0', 1.6, *circle_pts(527, 76, 40)), P('#33ffffff', (500, 92), (506, 104, 520, 110), (516, 98, 510, 84))]
    # Aft the blue glass comes down to the hull.
    o += [G('#2c5a93', '#132d52', 66, 30, (944, 40), (950, 66), (984, 66), (992, 34), (960, 34)), *[S('#8fb0d2', .8, (948, 42 + i * 8), (989 - i * 2, 42 + i * 8)) for i in range(3)]]
    k = o[-4:]; return o[:-4] + h + k + [PAINT] + bowports(140, 246, 42.4, 9, 2.8) + dots(268, 730, (33,), 8.6, 3.6) + dots(830, 950, (33,), 8.6, 3.6) + dots(250, 740, (21,), 11, 2.8, '#5b6c7a') + dots(840, 950, (21,), 11, 2.8, '#5b6c7a') + [S('#a9b6be', .8, (x, 12), (x, 20)) for x in (300, 312, 470, 482, 640, 652)] + boot('#1f5f9f', 42, 966, 2.4) + [OWN]
ROYALP = hull(58, 42, 40, 46, 230)[0]
def royalp():
    """Royal class: a slim arch round the funnel, a tall mast amidships, and the glass walk out over the side."""
    q, h = hull(58, 42, 40, 46, 230)
    o = [G('#ffffff', '#cfd8dd', 62, 38, (70, 42), (80, 60), (986, 60), (996, 38)), *tiers(7, 8.1, 54, (84, 142), (996, 946), (180, 200), (950, 918), 1.15, 7.2, holes=1, **PRI)]
    o += [G('#2c5a93', '#17345d', 121, 111, (142, 111), (150, 121), (940, 121), (948, 111)), win(156, 936, 120, 9, .9, 8, '#8fb0d2'), S('#ffffff', 2, (144, 121.6), (944, 121.6))]
    o += bridge(92, 220, 92, 7, 12) + house(176, 250, 121.6, 130, 8, 8, 'win') + tower(206, 130, 36, 28) + dome(236, 130, 6)
    o += [G('#ffffff', '#c3ced5', 134, 121, (300, 121), (304, 134), (372, 134), (376, 121)), win(308, 370, 131, 9, 5, 5, '#51606c'), G('#eef2f4', '#b9c6ce', 172, 134, (330, 134), (352, 172), (362, 172), (352, 134)), S('#dfe5e8', 1.6, (338, 156), (368, 156)), S('#dfe5e8', 1.6, (344, 164), (370, 164))] + dome(312, 134, 7) + dome(366, 134, 7)
    o += rail(252, 300, 122, 4) + lidoglass(384, 520) + bigscreen(494, 122) + arch(528, 760, 121.6, 38) + witch(638, 141, .8) + house(764, 860, 121.6, 132, 12, 12, '#7f909c') + dome(872, 121.6, 8) + rail(884, 940, 122, 4)
    o += [G('#33659f', '#17345d', 121, 104, (458, 104), (458, 121), (548, 121), (548, 104)), win(462, 546, 119, 8, .9, 13, '#8fb0d2'), *[S('#7f909c', .9, (x, 52), (x, 104)) for x in (458, 548)]]
    o += [RG(DARK, '#7e8d98', 288, 874, 42, 55), win(296, 872, 55, 40, 1.8, 13, '#dbe2e6'), *boats([318, 358, 398, 438, 614, 656, 698, 740, 782, 824], 53, 34, '#e07a34'), RG('#33659f', '#17345d', 464, 552, 42, 52), win(468, 550, 51, 8, .9, 8, '#8fb0d2'), R('#f6f7f6', 280, 884, 54.4, 56.6)]
    return o + h + [PAINT] + bowports(124, 280, 39.6, 9, 2.8) + dots(296, 728, (31,), 8.6, 3.6) + dots(850, 980, (31,), 8.6, 3.6) + dots(278, 730, (19,), 11, 2.8, '#5b6c7a') + dots(840, 970, (19,), 11, 2.8, '#5b6c7a') + boot('#1f5f9f', 46, h=2.4) + [OWN]
def lidoglass(x0, x1): return [G('#cfe0ea', '#8fabbd', 130, 121, (x0, 121), (x0 + 8, 130), (x1 - 40, 130), (x1 - 32, 121)), *[S('#ffffff', .9, (x0 + 10 + i * 9, 121), (x0 + 12 + i * 9, 130)) for i in range(int((x1 - x0 - 54) / 9))]]
GRANDP = hull(60, 48, 46, 92, 260)[0]
def grandp(kind='ruby'):
    """Grand class: a tall white leg at the stern, an arch round the funnel, and Skywalkers, the night club high up aft."""
    kind = 'grand' if kind == 'grandp' else kind; d = kind == 'diamond'; po = kind in ('azura', 'ventura'); q, h = hull(60, 48, 46, 92, 260, foot=968, stern=978)
    o = [G('#ffffff', '#cfd8dd', 70, 46, (70, 52), (92, 66), (960, 66), (960, 46)), *decks([(100, 60), (128, 84), (146, 104), (176, 122)], [(956, 50), (952, 122)], [(60, 72, 'w', 130, 250), (72, 81, 'w', 142, 250), (81, 90, 'p'), (90, 99, 'p'), (99, 108, 'p'), (108, 117, 'p')])]
    o += [w for i in range(6) for w in (bal(262 if i < 2 else 196 + i * 5, 950, 71 + i * 9.2, 1, 9.2, 7.4, '#e4e9ec', '#2b3f50', '#7f9db2'), S('#ffffff', 1.4, (256 if i < 2 else 176 + i * 5, 62 + i * 9.2), (954, 62 + i * 9.2)))]
    o += [w for i in range(2, 6) for w in ports(118 + i * 14, 192 + i * 5, 68 + i * 9.2, 9, 4, '#3a5166')]
    o += [G('#2c5a93', '#17345d', 126, 117, (190, 117), (196, 126), (946, 126), (950, 117)), win(204, 944, 125, 9, .9, 7, '#8fb0d2'), S('#ffffff', 2, (188, 126.4), (950, 126.4))]
    o += [*bridge(116, 250, 93, 7, 12), *house(196, 384, 126.4, 135, 12, 10, '#25507f')] + house(214, 270, 135, 142, 6, 6, 'win') + tower(240, 142, 36, 30) + dome(356, 135, 8) + (dome(334, 135, 6) if not d else []) + rail(386, 500, 127, 4)
    o += [P('#eef2f4', (420 + i * 16, 127), (420 + i * 16, 134), (426 + i * 16, 136), (432 + i * 16, 134), (432 + i * 16, 127)) for i in range(3)] + (bigscreen(484, 127) if kind != 'ventura' else [])
    # A low house in front, its roof rising to the arch.
    x = 560 if d else 516; a0, a1, ah = (664, 838, 40) if d else (652, 840, 43)
    o += [G('#33659f', '#17345d', 140, 126, (x, 126), (x + 6, 134), (a0 - 6, 140), (a0 + 4, 126)), win(x + 10, a0 - 4, 133, 9, .9, 6, '#8fb0d2'), S('#ffffff', 1.6, (x + 4, 134.4), (a0, 140.6))] + (arch(a0, a1, 126.4, ah) + witch(736 if d else 732, 145, .9) if not po else [])
    if kind == 'ruby' or d: x0, x1 = (838, 906) if not d else (828, 908); o += [P('#eef2f4', (x0 + 8, 126), (x0 + 12, 142), (x0 + 22, 142), (x0 + 18, 126)), P('#eef2f4', (x1 - 20, 126), (x1 - 22, 142), (x1 - 10, 142), (x1 - 8, 126)), G('#33659f', '#17345d', 156, 142, (x0, 144), (x0 + 6, 156), (x1 - 4, 156), (x1, 144)), win(x0 + 8, x1 - 4, 154, 8, .9, 9, '#8fb0d2'), S('#ffffff', 2.2, (x0 - 3, 142.6), (x1 + 3, 142.6)), S('#ffffff', 2.2, (x0 + 4, 156.6), (x1 - 2, 156.6))] + dome(x0 + 34, 157, 8)
    # Caribbean kept the older kind, that hangs on legs right over the stern.
    if kind == 'caribbean': o += [P('#eef2f4', (900, 126), (912, 152), (922, 152), (912, 126)), G('#33659f', '#17345d', 165, 150, (902, 152), (910, 161), (996, 166), (1000, 151)), win(916, 994, 161, 8, .9, 8, '#8fb0d2'), S('#ffffff', 2.8, (898, 150.6), (1001, 149.6)), S('#ffffff', 2.4, (908, 161.6), (998, 166.6))] + dome(868, 135, 8) + house(850, 888, 126.4, 135, 6, 6, 'win')
    # P&O's two have a blue tower instead of the arch and no night club. Ventura's pool in the middle lies under a glass roof.
    if po: o += house(664, 850, 126.4, 138, 8, 18, 'win') + dome(886, 126, 10) + house(906, 944, 126.4, 135, 6, 4)
    if kind == 'ventura': o += [G('#a9cdd2', '#5f8b94', 143, 126, (470, 126), (478, 139), (490, 143), (536, 143), (548, 139), (554, 126)), *[S('#e6f2f4', .9, (482 + i * 11, 126), (485 + i * 10, 142)) for i in range(6)]]
    if kind == 'grand': o += house(856, 930, 126.4, 135, 8, 6, 'win') + dome(886, 135, 8)
    # The leg at the stern carries a balcony that sticks out.
    o += [G('#ffffff', '#c3ced5', 134, 4, (948, 40), (944, 128), (956, 134), (992, 134), (998, 126), (992, 116), (982, 100), (979, 44), (960, 44)), *([G('#ffffff', '#c3ced5', 152, 126, (958, 126), (962, 152), (996, 152), (997, 126))] if kind == 'caribbean' else []), *[S('#a9b6be', .9, (962, 60 + i * 10), (980, 60 + i * 10)) for i in range(5)], P('#24333f', (954, 122), (956, 129), (990, 129), (993, 122))]
    o += [RG(DARK, '#7e8d98', 262, 836, 47, 61), win(270, 834, 61, 42, 1.8, 14, '#dbe2e6'), *boats([292 + i * 42 for i in range(13)], 59, 34, '#e07a34' if not po else '#e8622a'), R('#f6f7f6', 254, 850, 60.4, 62.6)]
    return o + h + [PAINT] + bowports(150, 250, 47, 9, 3) + dots(280, 940, (36,), 8.8, 4) + dots(260 if not po else 430, 670, (25,), 8.8, 3.4) + dots(800, 950, (25,), 8.8, 3.4) + dots(280 if not po else 360, 660, (13,), 13, 2.6, '#5b6c7a') + dots(810, 950, (13,), 13, 2.6, '#5b6c7a') + boot('#1f5f9f' if not po else '#b3202c', 92, 966, 2.4) + [OWN]
DIAMOND = GRANDP
CORAL = hull(66, 48, 46, 64, 250)[0]
def coral():
    """Coral class: a grey funnel with two pods like jet engines on it, and a slanted white mast far forward."""
    q, h = hull(66, 48, 46, 64, 250, foot=996)
    o = [G('#ffffff', '#cfd8dd', 64, 44, (100, 46), (106, 62), (984, 62), (998, 44)), *tiers(5, 9.2, 60, (100, 146), (998, 966), (206, 230), (950, 924), 1.1, 7.8, holes=1, **PRI)]
    o += [G('#2c5a93', '#17345d', 116, 106, (146, 106), (154, 116), (944, 116), (954, 106)), win(160, 940, 115, 9, .9, 8, '#8fb0d2'), S('#ffffff', 2, (146, 116.4), (950, 116.4))]
    o += bridge(108, 230, 88, 7, 10) + house(160, 250, 116.4, 124, 8, 8, 'win') + [G('#f4f6f7', '#b9c6ce', 166, 116, (268, 116), (294, 164), (306, 166), (290, 116)), *[S('#8fa0ac', 1, (274 + i * 5.6, 124 + i * 9), (292 + i * 4, 124 + i * 9)) for i in range(4)], S('#eef2f4', 2, (284, 152), (318, 152)), S('#eef2f4', 2, (290, 160), (322, 160))]
    o += rail(310, 520, 117, 4) + house(520, 570, 116.4, 124, 6, 6, 'win') + dome(534, 124, 8) + dome(556, 124, 8) + [G('#33659f', '#17345d', 126, 116, (590, 116), (596, 126), (680, 126), (692, 116)), win(600, 680, 124, 9, .9, 7, '#8fb0d2')]
    o += [G('#e9edef', '#aebbc4', 134, 116, (684, 116), (694, 132), (880, 124), (900, 116)), win(700, 872, 124, 9.4, 5, 5, '#4d5e6b')]
    # The funnel, and the pods.
    o += [G('#7d8a95', '#3b4751', 158, 128, (690, 128), (712, 156), (770, 160), (790, 146), (806, 128)), S('#c9d3d9', 1.2, (704, 146), (788, 146)), H('#5b6771', '#1c242b', 696, 800, (700, 156), (698, 166), (708, 170), (786, 168), (798, 160), (788, 154)), S('#aab6be', 1.2, (704, 161), (792, 160)), G('#e9edef', '#8d99a3', 169, 156, *circle(704, 162, 5, 7)), P('#1c242b', *circle(703, 162, 3, 4.6)), S('#c9d3d9', 1, (750, 169), (750, 178))] + witch(736, 138, .7, '#ffffff', '#cfe0ee')
    o += [RG(DARK, '#7e8d98', 276, 820, 47, 60), win(284, 818, 60, 38, 1.8, 13, '#dbe2e6'), *boats([300, 340, 380, 420, 460, 600, 640, 680, 720, 760, 800], 58, 34, '#e07a34'), RG('#1f3f6b', '#122844', 492, 520, 47, 60), R('#f6f7f6', 266, 834, 59.4, 61.6)]
    return o + h + [PAINT] + bowports(134, 250, 45.6, 9, 3) + dots(560, 830, (36,), 11, 5.4, '#2f5f8f') + dots(290, 480, (36,), 11, 5.4, '#2f5f8f') + dots(850, 980, (36,), 9, 4) + dots(280, 840, (25,), 9.4, 3.2) + dots(290, 830, (13,), 13, 2.6, '#5b6c7a') + boot('#1f5f9f', 64, h=2.4) + [OWN]
def princess_top(kind):
    kind = 'grand' if kind == 'grandp' else kind
    if kind == 'sphere':
        o = base(56, [294, 342, 390, 438, 608, 654, 700, 746, 792, 838], 38, '#e07a34', 112) + roof(146, 192, -36, 36, '#2c5a93', '#17345d', 9, 12) + [P('#55101c26', *circle(246, -5, 46, 42)), G('#4f83bd', '#17345d', 42, -42, *circle(241, 0, 46, 42)), *[S('#a9c4e0', .9, (241, 0), (241 + 46 * math.cos(t), 42 * math.sin(t))) for t in [i * .5236 for i in range(12)]], F('#a9c4e0', .9, *circle_pts(241, 0, 23, 21))]
        o += roof(330, 420, -30, 30, bars=12) + globe(306, 20, 7) + lido(436, 546, 46, 1) + [slab(488, 566, y, y + 9, '#2c5a93', 4) for y in (50, -59)]
        return o + roof(552, 730, -28, 28, '#8895a0', '#46535f', 0, 14) + [S('#f7f8f8', 3, (556, y), (726, y)) for y in (24, -24)] + stack(642, 0, 34, 13, '#8d99a3', '#4f5c67', 5) + court(742, 842, 36) + roof(854, 926, -34, 34) + aftpool(932, 46, x1=984)
    if kind == 'royal':
        o = base(58, [318, 358, 398, 438, 614, 656, 698, 740, 782, 824], 34, '#e07a34', 98) + roof(170, 250, -36, 36, '#f2f4f4', '#c7d0d6', 12, 20) + globe(236, 20, 6) + roof(300, 376, -30, 30, bars=12) + globe(312, 18, 7) + globe(366, -18, 7) + lido(386, 520, 48, 2)
        return o + [slab(462, 548, 56, 72, '#7fa9c9', 5), slab(466, 544, 58, 69, '#cfe3ee', 4)] + roof(532, 756, -28, 28, '#8895a0', '#46535f', 0, 14) + [S('#f7f8f8', 3, (536, y), (752, y)) for y in (24, -24)] + stack(650, 0, 36, 13, '#8d99a3', '#4f5c67', 5) + court(768, 856, 36) + globe(872, 18, 8) + aftpool(884, 48, x1=962)
    if kind == 'coral':
        o = base(55, [300, 340, 380, 420, 460, 600, 640, 680, 720, 760, 800], 34, '#e07a34', 116) + roof(166, 250, -34, 34, '#f2f4f4', '#c7d0d6', 12, 18) + [slab(268, 306, -10, 10, '#eef2f4', 4)] + lido(320, 510, 46, 2) + roof(520, 570, -30, 30) + globe(534, 14, 8) + globe(556, -14, 8) + roof(592, 680, -32, 32, '#2c5a93', '#17345d', 9, 8)
        return o + roof(692, 800, -30, 30, '#8895a0', '#4b5863', 0, 10) + [slab(700, 798, y, y + 13, '#2b343c', 6) for y in (12, -25)] + stack(748, 0, 26, 9, '#8d99a3', '#4f5c67', 4) + court(812, 868, 32) + aftpool(876, 46, x1=966)
    b = 65 if kind == 'diamond' else 62
    o = base(b, [292 + i * 42 for i in range(13)], 34, '#e07a34', 122) + roof(194, 384, -38, 38, '#f2f4f4', '#c7d0d6', 12, 24) + globe(356, 20, 8) + lido(394, 522, b - 10, 1)
    a0, a1 = (524, 830) if kind != 'diamond' else (668, 826)
    if kind == 'diamond': o += lido(536, 660, b - 10, 1)
    o += roof(a0, a1, -32, 32, '#8895a0', '#46535f', 0, 14) + [S('#f7f8f8', 3.4, (a0 + 4, y), (a1 - 4, y)) for y in (28, -28)] + stack((a0 + a1) / 2 + 20, 0, 36, 14, '#8d99a3', '#4f5c67', 5)
    if kind in ('ruby', 'diamond'): o += roof(842, 906, -b + 4, b - 4, '#2c5a93', '#17345d', 9, 10) + globe(872, 0, 8) + aftpool(912, b - 12, x1=964)
    if kind == 'grand': o += court(848, 896, 34) + aftpool(902, b - 12, x1=964)
    if kind == 'caribbean': o += aftpool(844, b - 12, x1=912) + roof(924, 994, -b - 2, b + 2, '#f6f7f7', '#c3ced4', 9, 14)
    return o

# ---------------------------------------------------------------- Holland America
HULL1, HULL2 = '#333b52', '#161b29'
HAL = dict(wall='#e9edf0', room='#3b5168', rl='#7893aa')
def halhull(bow, mid, aft, rake, sheer=230, **k):
    q, h = hull(bow, mid, aft, rake, sheer, HULL1, HULL2, **k); return h[:-1] + [S('#f4f6f6', 1.6, (2, bow), (sheer * .55, mid + (bow - mid) * .3), (sheer, mid), (997, aft))]
def holland(x, up, r):
    """The round badge: an old sailing ship in front of a new one."""
    return [P('#1f2a44', *circle(x, up, r)), F('#ffffff', r * .1, *circle_pts(x, up, r * .84)), P('#ffffff', (x - r * .5, up - r * .3), (x - r * .1, up + r * .55), (x + r * .02, up - r * .3)), P('#cfd9e6', (x + r * .08, up - r * .3), (x + r * .14, up + r * .4), (x + r * .56, up - r * .3)), P('#ffffff', (x - r * .62, up - r * .38), (x + r * .64, up - r * .38), (x + r * .44, up - r * .6), (x - r * .44, up - r * .6))]
def halfunnel(x, base, h, w, louvers=0):
    o = [G('#ffffff', '#bcc8d0', base + h, base, (x, base), (x + w * .05, base + h * .84), (x + w * .95, base + h * .84), (x + w, base)), H('#33304454', '#00304454', n1(x), n1(x + w * .3), (x, base), (x + w * .05, base + h * .84), (x + w * .3, base + h * .84), (x + w * .3, base))]
    o += [S('#9fadb7', .8, (x + w * (.6 if louvers == 2 else .1), base + h * (.08 + i * .075)), (x + w * .92, base + h * (.08 + i * .075))) for i in range(10)] if louvers else []
    return o + [P('#1d252d', (x + w * .03, base + h * .84), (x + w * .06, base + h * .9), (x + w * .94, base + h * .9), (x + w * .97, base + h * .84)), *pipes(x + w * .14, base + h * .9, 4, w * .19, h * .12, w * .14, ('#59656e', '#161c22'))]
def pinnacle():
    """Pinnacle class: one tall straight funnel, dark hull, blue glass on top."""
    h = halhull(53, 39, 39, 70, 230)
    o = [G('#ffffff', '#cfd8dd', 58, 34, (70, 40), (84, 54), (986, 54), (998, 34)), *tiers(5, 9.4, 52, (110, 168), (996, 984), (190, 226), (980, 968), 1.1, 7.6, holes=1, **HAL)]
    o += bridge(112, 236, 80, 7, 10) + [R('#ffffff', 166, 984, 98, 101)] + house(148, 356, 100, 110, 14, 6, '#2b4f7c') + house(162, 350, 110, 120, 14, 10, '#2b4f7c') + house(182, 340, 120, 130, 14, 12, '#2b4f7c') + house(206, 300, 130, 137, 8, 8, 'win') + tower(262, 137, 30, 34) + dome(230, 137, 6) + dome(290, 137, 6)
    o += house(360, 500, 100, 110, 4, 10, '#2b4f7c') + rail(366, 490, 110, 4) + [G('#ffffff', '#d0d9de', 112, 100, (500, 100), (506, 112), (600, 112), (610, 100)), win(512, 600, 109, 9, 5, 5, '#3f5870')] + dome(570, 112, 8) + dome(588, 112, 6) + dome(546, 112, 6)
    o += [G('#eef2f4', '#c3ced5', 122, 112, (614, 100), (618, 122), (682, 122), (682, 100)), *[S('#8d9ba6', .9, (620, 104 + i * 3.6), (680, 104 + i * 3.6)) for i in range(5)]] + halfunnel(684, 112, 62, 54, 2) + holland(704, 146, 11)
    o += house(680, 900, 100, 112, 4, 20, '#2b4f7c') + house(738, 850, 112, 120, 4, 12, 'win') + dome(828, 120, 8) + tower(800, 120, 16, 14) + rail(860, 976, 101, 4)
    o += [RG(DARK, '#7e8d98', 254, 800, 39, 53), win(262, 798, 53, 37, 1.8, 14, '#dbe2e6'), *boats([280 + i * 37 for i in range(8)] + [676, 714, 752], 51, 31, '#e2622c'), RG('#1b2633', '#33424f', 566, 628, 39, 52), R('#f6f7f6', 246, 812, 52.4, 54.6)]
    return o + h + [PAINT] + bowports(126, 292, 36.6, 9, 3) + pale(300, 980, 29, 9, 3.2, '#a9b8c8') + pale(240, 970, 17, 11, 2.6, '#8a9ab0') + boot('#5b2430', 70, h=2) + [OWN]
def vistad(sig=True):
    """Vista and Signature class: two funnels side by side like towers, and lifts behind blue glass. The newer two have a deck more on top."""
    h = halhull(56, 40, 40, 76, 250); u = 104
    o = [G('#ffffff', '#cfd8dd', 60, 34, (90, 40), (96, 56), (990, 56), (998, 34)), *tiers(5, 9.6, 56, (108, 166), (998, 976), (206, 236), (980, 958), 1.1, 7.8, holes=1, **HAL)]
    o += [R('#ffffff', 160, 976, u - .4, u + 2)] + bridge(130, 250, 84, 7, 10) + house(140, 330, u, 114, 14, 6, '#2b4f7c') + house(160, 324, 114, 124, 14, 10, '#2b4f7c') + (house(178, 316, 124, 134, 14, 10, '#2b4f7c') if sig else []); t = 134 if sig else 124
    o += house(212, 300, t, t + 6, 6, 6, 'win') + tower(268, t + 6, 28, 30) + dome(236, t + 6, 6) + rail(334, 510, u + 2, 4) + house(340, 500, u + 2, 112, 4, 4, 'win')
    o += house(508, 640, u, 116, 8, 6, '#2b4f7c') + dome(556, 116, 9) + dome(532, 116, 6) + (house(600, 640, 116, 124, 4, 4, 'win') if sig else []) + [G('#ffffff', '#cbd4d9', 122, u, (640, u), (644, 122), (756, 122), (766, u)), win(650, 752, 118, 9, 5, 8, '#3f5870')]
    o += halfunnel(660, 121, 56, 34) + holland(677, 148, 9.6) + halfunnel(702, 121, 56, 34) + holland(719, 148, 9.6)
    o += house(766, 860, u, 114, 6, 12, '#2b4f7c') + cage(770, 844, 114, 12) + dome(892, u + 2, 6) + rail(864, 966, u + 2, 4) + [S('#cfd8dd', 1.4, (972, 105), (994, 120))]
    o += [RG('#3b6aa6', '#142c50', 553, 577, 40, u + 6), *[S('#8fb0d6', .8, (553 + i * 6, 40), (553 + i * 6, u + 6)) for i in range(1, 4)], *[S('#a9c4e0', .7, (553, 50 + i * 9.6), (577, 50 + i * 9.6)) for i in range(6)]]
    o += [RG(DARK, '#7e8d98', 330, 548, 40, 56), RG(DARK, '#7e8d98', 582, 800, 40, 56), win(338, 546, 56, 36, 1.8, 16, '#dbe2e6'), win(590, 798, 56, 36, 1.8, 16, '#dbe2e6'), *boats([356 + i * 36 for i in range(6)] + [608 + i * 36 for i in range(6)], 54, 30, '#e2622c'), R('#f6f7f6', 320, 812, 55.4, 57.8)]
    o += [R('#eef2f4', 812, 994, 40, 56), *dots(820, 984, (52,), 9, 4.6), R('#eef2f4', 206, 324, 40, 56), *dots(214, 320, (52,), 9, 4.6)]
    return o + h + [PAINT] + bowports(146, 306, 37, 9.4, 3) + pale(310, 976, 29, 9, 3.2, '#a9b8c8') + pale(250, 970, 17, 11, 2.6, '#8a9ab0') + boot('#5b2430', 76, h=2) + [OWN]
def rclass(white=False, badge=True):
    """The oldest and smallest: a white wall with large windows, the boats in one long opening, a swept funnel."""
    h = hull(70, 49, 49, 90, 260)[1] if white else halhull(70, 49, 49, 90, 260)
    o = [G('#ffffff', '#cfd8dd', 108, 46, (110, 50), (122, 68), (158, 72), (176, 106), (952, 106), (976, 84), (998, 50))]
    o += [RG('#22303b', '#6d7d89', 262, 700, 51, 78), G('#22303b', '#6d7d89', 78, 51, (262, 51), (250, 56, 246, 64.5), (250, 73, 262, 78)), G('#22303b', '#6d7d89', 78, 51, (700, 51), (712, 56, 716, 64.5), (712, 73, 700, 78)), win(272, 698, 77, 9, 5.4, 7, '#3d5164'), *boats([290 + i * 52 for i in range(8)], 70, 46, '#e2622c'), S('#ffffff', 1.6, (252, 51.4), (710, 51.4))]
    o += dots(196, 240, (76, 66), 10, 5, '#3b5168') + dots(724, 960, (83,), 10, 5.4, '#3b5168') + dots(860, 964, (72, 62), 10, 5, '#3b5168') + dots(310, 940, (92,), 10, 5.4, '#3b5168') + dots(190, 260, (92,), 10, 5.4, '#3b5168')
    o += [bal(230, 930, 106, 1, 9, 9, *HAL.values()), S('#ffffff', 1.8, (170, 106.4), (956, 106.4))] + bridge(150, 262, 97, 8, 10) + house(176, 390, 107, 117, 12, 6, '#2b4f7c') + house(196, 384, 117, 127, 14, 10, '#2b4f7c') + house(220, 350, 127, 135, 12, 10, '#2b4f7c') + tower(300, 135, 28, 34) + dome(258, 135, 6)
    o += house(392, 880, 107, 118, 4, 24, '#2b4f7c') + rail(396, 560, 118, 4) + dome(574, 118, 9) + [G('#dfeedd', '#a9c9b4', 134, 118, (712, 118), (718, 130), (724, 134), (812, 134), (818, 118)), *[S('#ffffff', .9, (724 + i * 13, 118), (724 + i * 13, 134)) for i in range(8)]] + dome(836, 118, 9) + house(600, 706, 118, 130, 8, 4, 'win')
    p = lambda *v: tuple(q + (128 if i % 2 else 650) for i, q in enumerate(v))
    o += [G('#ffffff', '#bcc8d0', 184, 128, p(-10, 0), p(2, 14, 4, 44), p(8, 50), p(52, 54), p(46, 30, 62, 0)), P('#1d252d', p(4, 44), p(2, 54), p(56, 58), p(52, 50)), *pipes(662, 182, 4, 10, 9, 7, ('#59656e', '#161c22'), 1)] + (holland(678, 156, 11) if badge and not white else [])
    return o + [S('#cfd8dd', 1.6, (944, 107), (972, 128))] + h + [PAINT] + bowports(150, 262, 46, 10, 3.4) + pale(280, 980, 38, 10.6, 3.4, '#4d6072' if white else '#a9b8c8') + pale(270, 970, 25, 12, 3, '#6d7f8b' if white else '#8a9ab0') + boot('#1f4f8f' if white else '#7a2430', 90, h=2.4) + [OWN]
def hal_name(a, kind):
    if kind == 'rclass': return [SPLIT, fit(740, 64, 13, 108, '#1f2a44', 'Holland America Line', 1), fit(196, 80.6, 7, 40, '#1f2a44', a, 1)]
    x = 196 if kind == 'pinnacle' else 214
    return [SPLIT, fit(x, 24.6 if kind == 'pinnacle' else 25, 9.6, 90, '#ffffff', 'Holland America Line', 1)]
def hal_top(kind):
    if kind == 'pinnacle':
        o = base(58, [280 + i * 37 for i in range(8)] + [676, 714, 752], 31, '#e2622c', 116, '#5f6b78') + roof(180, 346, -36, 36, '#f2f4f4', '#c7d0d6', 12, 24) + globe(230, 18, 6) + globe(290, -16, 6) + roof(362, 486, -32, 32, '#d9e8ee', '#9fb9c8', 9, 8) + [*water(396, 446, -13, 13, 8)] + roof(506, 600, -30, 30) + globe(570, 16, 8) + globe(546, -16, 6)
        return o + roof(620, 760, -30, 30) + stack(711, 0, 28, 18, '#ffffff', '#bcc8d0', 5) + court(770, 830, 34) + globe(842, 18, 7) + aftpool(856, 46, x1=970)
    if kind == 'rclass':
        b = 68; o = base(b, [290 + i * 52 for i in range(8)], 46, '#e2622c', 156, '#5f6b78') + roof(204, 384, -42, 42, '#f2f4f4', '#c7d0d6', 12, 26) + globe(258, 20, 7) + court(420, 500, 42) + globe(574, 20, 9) + roof(604, 704, -34, 34) + stack(674, 0, 28, 18, '#ffffff', '#bcc8d0', 4)
        return o + roof(714, 818, -40, 40, '#d6ead6', '#9fc3ac', 13, 8) + [*water(740, 790, -14, 14, 8)] + globe(836, -22, 9) + aftpool(850, b - 14, x1=950)
    o = base(56, [356 + i * 36 for i in range(6)] + [608 + i * 36 for i in range(6)], 30, '#e2622c', 136, '#5f6b78') + roof(176, 326, -36, 36, '#f2f4f4', '#c7d0d6', 12, 24) + globe(236, 18, 6) + roof(342, 500, -34, 34, '#d9e8ee', '#9fb9c8', 9, 8) + [*water(396, 450, -13, 13, 8)] + roof(512, 640, -30, 30) + globe(556, 16, 9) + globe(532, -16, 6) + roof(646, 758, -32, 32)
    return o + stack(677, 0, 17, 20, '#ffffff', '#bcc8d0', 4) + stack(719, 0, 17, 20, '#ffffff', '#bcc8d0', 4) + court(772, 844, 34) + globe(892, 20, 6) + aftpool(852, 44, x1=970)
