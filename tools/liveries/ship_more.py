"""Ships of lines with fewer ships: Margaritaville at Sea and Disney. And Enchantment of the Seas with her longer hull."""
import math, re
from ship_kit import *
from ship_carnival import terraces
from ship_ncl import ribbon, tube, flow
import ship_royal, ship_carnival as c

# ---------------------------------------------------------------- longer
def longer(steps, cut, k, gap, all_=0):
    """The same ship with a piece put in at cut: what lies before and behind it gets narrower by k, as a ship is always 1000 long."""
    X = lambda x: n1(x * k + (gap if x > cut else 0) + all_); o = []
    def way(d):                                                           # Every second number of a path is an x.
        i = [0]
        def num(m): i[0] += 1; return str(X(float(m[0]))) if i[0] % 2 else m[0]
        return re.sub(r'-?\d+\.?\d*', num, d)
    for s in flat(steps):
        s = list(s); t = s[0]
        if t in ('p', 's', 'g', 'h'): s[1] = way(s[1])
        if t == 'h': s[4], s[5] = X(s[4]), X(s[5])
        if t in ('bal', 'win'): s[1], s[2] = X(s[1]), X(s[2])
        if t in ('boat', 't'): s[1] = X(s[1])
        o.append(s)
    return o
def enchantment():
    """Cut in two in 2005 and made 22 meters longer: a piece amidships, with bridges on arches over the pool deck."""
    o = longer(ship_royal.vision(), 430, .927, 73); i = o.index(PAINT)
    new = [G('#ffffff', '#c9d2d7', 122, 117, (424, 117), (424, 122), (496, 122), (496, 117))]
    for x in (404, 432): new += [F('#2f8f82', 2.6, (x, 118), (x + 14, 134), (x + 36, 139), (x + 58, 134), (x + 72, 118)), *[S('#8fbdb4', .7, (x + a, 118), (x + a, u)) for a, u in ((14, 134), (25, 138), (36, 139), (47, 138), (58, 134))]]
    # The pool deck hangs out over the side here.
    new += [G('#ffffff', '#b9c6cf', 108, 100, (414, 108), (420, 100, 432, 100), (484, 100), (496, 100, 502, 108)), *glassrail(414, 502, 108, 5, '#aa3f9a8a')]
    own = boats([300, 335, 370], 74, 32, '#dfe5e8') + boats([407, 446, 668, 826], 74, 36, '#e07a3c')
    k = next(n for n, s in enumerate(o) if s[0] == 'boat'); o = o[:k] + own + [s for s in o[k:] if s[0] != 'boat']; i = o.index(PAINT)
    return o[:i] + new + o[i:]
def enchantment_top():
    b = 54; o = [s for s in longer(ship_royal.vision_top(), 440, .927, 73) if s[0] != 'boat']
    return o + [slab(424, 498, 9 - b, b - 9, TEAK, 6), *water(438, 482, -15, 15, 8), *tub(462, 30, 6), *tub(462, -30, 6)] + [slab(x, x + 9, -b, b, '#dfe7e8', 2) for x in (428, 484)]

# ---------------------------------------------------------------- Margaritaville at Sea
TEAL, SAND, GREEN, INK = '#2fa9b8', '#e9cf9a', '#2f9f5c', '#1f2f66'
def palm(x, up, h, lean=8, g=('#2f9f5c', '#58b86a'), trunk='#8a5a34'):
    t = (x + lean, up + h); w = h * .42
    o = [F(trunk, max(1.2, h * .07), (x, up), (x + lean * .35, up + h * .5), t)]
    for i, (a, b, d) in enumerate(((-1, .1, -.42), (-.8, .42, .0), (-.2, .62, .42), (.4, .58, .3), (.95, .34, -.05), (.95, .02, -.5), (-.45, -.1, -.62))):
        o += [['p', flow([t, (t[0] + a * w * .55, t[1] + b * w), (t[0] + a * w, t[1] + d * w), (t[0] + a * w * .5, t[1] + (b - .22) * w)], True, .8), g[i % 2]]]
    return o
def round_(x, up, r, c_, ry=None): return P(c_, *circle(x, up, r, ry))
def cans(xs, base, h, w, body=('#46b8b4', '#1f8f96'), top=None):
    """Funnels as tall cans with a palm on them and a black rim."""
    o = []
    for x in xs: o += [H(body[0], body[1], x, x + w, (x, base), (x + 1, base + h), (x + w - 1, base + h), (x + w, base)), G('#2a3138', '#11161a', base + h, base + h * .72, (x - .5, base + h * .72), (x - 1, base + h), (x + w + 1, base + h), (x + w + .5, base + h * .72)), S('#59656e', .8, (x, base + h * .86), (x + w, base + h * .86))] + palm(x + w * .42, base + h * .1, h * .4, w * .12, ('#2f9f5c', '#7fd06a'))
    return o
def gull(x, up, k=1, c_='#24427e'): return [['p', flow([(x - 9 * k, up + 3 * k), (x - 3 * k, up + 3.4 * k), (x, up), (x + 4 * k, up + 4 * k), (x + 9 * k, up + 4.4 * k), (x + 2 * k, up - 1.6 * k), (x - 4 * k, up)], True, .6), c_]]
def hullof(k): return {'fortuna': hull(68, 47, 44, 84, 250), 'isle': hull(64, 48, 46, 66, 250), 'paradise': hull(84, 90, 92, 92, 210)}[k][0]
def sea(k, art, own): return [['clip', path(hullof(k))]] + art + [['unclip'], SPLIT] + own
def beachcomber():
    a = [G('#3fb2d4', '#2b86bd', 70, 0, (-4, 0), (-4, 72), (420, 72), (408, 40), (430, 22), (470, 8), (486, 0)), G(SAND, '#e2bd7c', 48, 0, (404, 50), (424, 36), (416, 22), (450, 12), (468, 0), (560, 0), (520, 9), (476, 18), (470, 30), (440, 48)), F('#ffffff', 1.6, (408, 48), (424, 34), (418, 22), (452, 11), (474, 0))]
    a += [G('#e2bd7c', '#d8ac66', 40, 0, (870, 0), (846, 12), (862, 26), (884, 38), (900, 0)), G('#3fb2d4', '#2b86bd', 44, 0, (1004, 48), (906, 46), (884, 30), (872, 14), (892, 0), (1004, 0)), F('#ffffff', 1.4, (908, 46), (884, 30), (872, 14), (892, 0))]
    # A yellow band under the deck, and the big sunset.
    a += [G('#ffd23c', '#eeb21f', 74, 46, (-4, 66), (-4, 74), (420, 74), (420, 43), (260, 44.6), (130, 46)), S('#e4742c', 1.6, (-4, 65.6), (60, 53), (130, 45.6), (260, 44.2), (420, 42.6))]
    disc = [round_(222, 21, 42, '#ffffff', 20.6), round_(222, 21, 39, '#f7a13a', 18.8), round_(222, 26, 24, '#f26a2c', 12), P('#ffd27a', (184, 24), (260, 24), (261, 21), (183, 21)), P('#ffd27a', (186, 17), (258, 17), (254, 13), (190, 13)), P('#3fb2d4', (188, 11), (256, 11), (244, 5), (200, 5)), P(SAND, (200, 5), (244, 5), (232, 2), (212, 2))]
    disc += palm(170, 4, 32, 9) + palm(276, 1, 34, -7) + palm(290, 1, 22, 4) + gull(212, 36, .4) + gull(230, 34, .4)
    a += longer(disc, 9999, 1, 0, -36) + gull(92, 36, 1, '#1f3f7c') + gull(70, 45, .7, '#e4742c')
    own = [fit(141, 15, 21, 96, '#ffffff', 'Beachcomber', 1), fit(140, 15.6, 21, 96, INK, 'Beachcomber', 1), fit(150, 47.6, 6.6, 92, '#1f3f7c', "It's Always 5 o'Clock", 1), fit(505, 17, 11, 176, '#b8562c', 'Trip Around the Sun', 1), fit(894, 17, 8, 74, '#ffffff', 'MARGARITAVILLE', 1), fit(350, 66.4, 7.4, 92, INK, 'MARGARITAVILLE', 1)]
    own += [G('#4fc0c0', '#2b9aa2', 150, 126, (446, 150), (470, 146), (640, 124), (640, 120), (560, 126), (446, 143))] + cans((672,), 145, 50, 42)
    return sea('fortuna', a, own)
def islander():
    a = [G('#4fc4d0', '#7fdcd8', 66, 0, (-4, 0), (-4, 70), (380, 70), (410, 38), (470, 20), (560, 12), (640, 0)), ['p', flow([(330, 0), (400, 20), (470, 15), (560, 22), (660, 9), (760, 14), (860, 4), (940, 0)], True, .6), '#8fe0dc'], F('#ffffff', 1.4, (380, 42), (440, 24), (520, 18), (600, 21), (700, 10), (800, 12), (900, 2))]
    a += [G('#4fc4d0', '#2f9fb8', 48, 0, (1004, 50), (920, 46), (890, 22), (902, 0), (1004, 0))]
    a += [ribbon('#2fa58a', (60, 20, 1), (100, 24, 5), (160, 12, 7), (230, 7, 3)), ribbon('#7fcf6a', (90, 5, 1), (140, 9, 4), (200, 5, 3), (270, 3, 1))]
    # A compass as large as the hull is high, half white and half green.
    a += [round_(150, 23, 24, '#f2fbf6', 19)] + [P('#4fb58f', (150, 23), (150 + 23 * math.cos(t), 23 + 18 * math.sin(t)), (150 + 23 * math.cos(t + .39), 23 + 18 * math.sin(t + .39))) for t in [k * .785 for k in range(8)]]
    a += palm(118, 6, 32, -7) + palm(188, 3, 33, 6) + palm(206, 2, 22, 8) + gull(84, 34, .9, '#e4742c') + gull(64, 44, .7, '#1f4f9f')
    a += [P('#1f4f9f', (-4, 60), (-4, 70), (420, 70), (470, 46), (360, 44), (250, 41), (130, 43), (50, 52))]
    own = [fit(105, 16, 24, 92, '#ffffff', 'Islander', 1), fit(104, 16.8, 24, 92, INK, 'Islander', 1), fit(130, 44.8, 6.6, 110, '#ffffff', "It's Always 5 o'Clock", 1), fit(226, 27, 11, 90, INK, 'MARGARITAVILLE', 1), fit(256, 18.6, 7, 60, INK, 'at Sea', 1), fit(900, 21, 8, 74, INK, 'MARGARITAVILLE', 1)]
    return sea('isle', a, own + [S('#3fb2b4', 3, (330, 146), (560, 146)), S('#3fb2b4', 3, (740, 146), (930, 146)), G('#8fcf5a', '#5f9f3a', 162, 143, (826, 143), (826, 162), (836, 162), (836, 143))] + cans((680,), 160, 36, 38, ('#7fdcc4', '#3fae9c')))
def paradise():
    """Built as Costa Classica: straight sides, large round windows, and three cans for a funnel."""
    q, h = hull(84, 90, 92, 92, 210)
    o = [G('#ffffff', '#ccd5da', 124, 84, (150, 84), (180, 100), (196, 124), (985, 124), (992, 84))]
    o += [G('#bfe6ea', '#9fd3da', 108, 88, (90, 84), (190, 88), (200, 108), (992, 110), (994, 90)), win(214, 984, 105, 11.4, 5, 11, '#2f4350')]
    # The open deck with the boats, and the decks above it.
    o += [RG('#22303b', '#7e8e99', 330, 900, 111, 130), win(336, 898, 130, 24, 2, 19, '#f1f4f4')] + boats([388, 446, 504, 562], 129, 46, ORANGE) + boats([690, 740, 790, 840], 129, 44, ORANGE) + [R('#f6f7f6', 320, 940, 130, 133)]
    o += [G('#fbfbf9', '#d0d8dc', 150, 131, (296, 131), (312, 150), (900, 146), (930, 131)), RG('#2c3a45', '#667784', 330, 880, 134, 143), win(336, 878, 143, 10, .9, 9, '#aebac2'), *rail(330, 890, 149)]
    # Forward: a slope in light blue, and the bridge as a round tower.
    o += [G('#cdeef0', '#a5d8de', 134, 88, (170, 88), (202, 112), (226, 134), (330, 134), (330, 106), (206, 106)), RG('#2c3a45', '#667784', 246, 326, 108, 114), G('#ffffff', '#ccd5da', 146, 130, (212, 130), (212, 146), (300, 146), (312, 130)), RG('#1f2d38', '#3a4a57', 208, 262, 135, 143), win(210, 262, 143, 6.6, .9, 8, '#b7c4cc'), P('#ffffff', (204, 143), (206, 147), (270, 147), (270, 143))]
    o += tower(232, 146, 34, 12)
    # The round lounge high up, with its radars.
    o += [G('#ffffff', '#c6d0d6', 172, 149, (346, 149), (340, 162), (346, 172), (452, 172), (458, 162), (452, 149)), RG('#2c3a45', '#5f717e', 342, 456, 156, 166), win(346, 454, 166, 8, .9, 10, '#b7c4cc'), G('#ffffff', '#d5dce0', 182, 171, (364, 171), (370, 182), (428, 182), (436, 171))] + dome(420, 181, 9) + dome(382, 181, 6) + tower(400, 181, 32, 18)
    o += house(640, 830, 148, 160, 8, 14, 'win') + dome(664, 160, 8) + house(690, 800, 160, 168, 6, 10)
    o += terraces(902, 984, 124, 8, 2, 6) + [G('#ffffff', '#c9d2d8', 132, 96, (930, 96), (930, 132), (976, 130), (990, 96)), win(938, 976, 126, 9, 5, 5, '#33444f')]
    o += h + [PAINT] + [w for u, x0 in ((80, 378), (66, 378), (52, 378), (38, 230)) for a, e in (((x0, 560), (780, 984)) if u == 80 else ((x0, 846), (962, 984)) if u in (52, 66) else ((x0, 984),)) for w in ports(a, e, u, 13.6, 5, '#33424d')] + ports(230, 960, 24, 13.6, 3.4, '#4a5b69')
    return o + [R('#1f4f9f', 76, 984, 0, 11), S('#9fce3c', 1.8, (74, 12), (986, 12))] + [OWN]
def paradise_top():
    b = 70
    o = base(b, [388, 446, 504, 562, 690, 740, 790, 840], 46, '#de5528', 200) + roof(230, 330, -46, 46, '#eef6f6', '#bfd6da', 12) + stack(400, 0, 56, 50, '#f6f7f7', '#b9c6cf', 0) + globe(420, 14, 9) + globe(384, -14, 6)
    return o + lido(476, 640, b - 10, 1) + roof(652, 800, -36, 36) + [x for a in (704, 728, 752) for x in stack(a, 0, 14, 15, '#4fb3b8', '#1f7f8a', 2)] + lido(812, 890, b - 10, 1) + aftpool(900, b - 12, x1=978)
def paradise_paint():
    a = [ribbon('#2f9fb8', (30, 60, 1), (90, 36, 8), (150, 22, 6), (220, 16, 1)), ribbon('#7fd0c8', (50, 74, 1), (110, 52, 6), (170, 36, 5), (240, 24, 1)), ribbon('#e9b52e', (70, 24, 1), (120, 30, 4), (180, 16, 3), (226, 14, 1)), ribbon('#1f4f9f', (24, 74, 1), (70, 58, 4), (130, 44, 2), (170, 42, .6))]
    a += palm(206, 20, 58, -6) + palm(190, 18, 34, -10)
    # The macaw.
    a += [ribbon('#f0b51f', (66, 70, 1), (84, 60, 5), (100, 46, 4), (112, 30, .6)), ribbon('#2f6fd0', (60, 78, .6), (82, 68, 4), (108, 60, 3), (132, 60, .5)), ribbon('#d8483a', (84, 54, .5), (96, 44, 2.4), (104, 26, .6)), round_(66, 73, 4.4, '#f0b51f'), P('#22303b', (61, 74), (56, 70), (62, 69))]
    own = [fit(238, 70, 16, 126, INK, 'MARGARITAVILLE', 1), fit(280, 60, 8, 60, INK, 'at Sea', 1), fit(250, 45, 18, 100, '#1f5f9f', 'Paradise', 1), P('#f4fafa', (220, 115), (220, 128), (330, 128), (330, 115)), S('#2b4f9f', 1.4, (0, 84), (90, 87), (992, 92)), fit(570, 77, 9.4, 200, INK, 'Changes in Latitudes, Changes in Attitudes', 1), fit(226, 119, 8, 98, '#2f8f9f', "It's Always 5 o'Clock", 1), fit(864, 56, 11, 88, INK, 'MARGARITAVILLE', 1)]
    return sea('paradise', a, own + cans((700, 724, 748), 167, 50, 20))

# ---------------------------------------------------------------- Disney
NAVY_, GOLD, RED = ('#1b2b47', '#0d1626'), '#e3b04b', ('#d8283a', '#96141f')
def mouse(x, up, r, c_='#ffffff'): return [round_(x, up, r, c_), round_(x - r * .86, up + r * 1.02, r * .62, c_), round_(x + r * .86, up + r * 1.02, r * .62, c_)]
def redfunnel(x, base, h, w):
    """Red, a little raked, with white bands at the foot and a black top with pipes."""
    p = lambda a, b: (x + w * a + h * b * .16, base + h * b)
    o = [G(*RED, base + h * .8, base, p(0, 0), p(.07, .74), p(.93, .74), p(1, 0)), P('#ffffff', p(0, .05), p(.01, .11), p(.99, .11), p(1, .05)), P('#16202e', p(0, 0), p(0, .05), p(1, .05), p(1, 0))]
    o += [G('#2a323c', '#0e1319', base + h * .84, base + h * .7, p(.05, .7), p(.06, .84), p(.94, .84), p(.95, .7)), *[S('#e8edf0', .9, p(.1, v), p(.92, v)) for v in (.745, .79)]]
    o += [H('#4a545e', '#11161b', n1(p(.12 + i * .16, .84)[0]), n1(p(.12 + i * .16, .84)[0] + w * .11), p(.12 + i * .16, .84), p(.13 + i * .16, 1), p(.24 + i * .16, 1), p(.23 + i * .16, .84)) for i in range(5)]
    return o + mouse(x + w * .5 + h * .06, base + h * .36, h * .1)
def disney(kind='dream'):
    """Magic is the smaller and older class, Wish the newest; Dream lies between. White over a navy hull, with a gold line."""
    small, wish = kind in ('magic', 'wonder'), kind == 'wish'; bow_, mid = (57, 40) if small else (69, 42)
    q = [(0, bow_), (28, bow_ * .42, 64, 0), (990, 0), (998, 8, 1000, 26), (998, mid), (330, mid + 2), (170, mid + 6, 0, bow_)]
    h = [G(*NAVY_, bow_, 0, *q), H('#22ffffff', '#00ffffff', 0, 110, *q), H('#00000000', '#55000000', 900, 1000, *q), S(GOLD, 1.6, (6, bow_ - 5), (170, mid + 3.4), (330, mid - 1.6), (996, mid - 4)), P('#ffffff', (0, bow_), (170, mid + 6), (330, mid + 1), (998, mid), (998, mid + 2), (330, mid + 4), (170, mid + 10), (0, bow_ + 3))]
    look = dict(wall='#e9edf0', room='#4f6576', rl='#8fa9ba')
    if small:
        top = 104
        o = [G('#ffffff', '#ccd5da', 66, 36, (30, 50), (60, 62), (110, 66), (300, 66), (300, 38), (120, 40))]
        o += [G('#fbfbf9', '#cfd8dd', top, 40, (96, 44), (120, 66), (164, 98), (180, top), (858, top), (880, 96), (960, 62), (984, 40))]
        o += [w for i in range(5) for w in ports(140 + i * 9, 268 if i < 3 else 240 if i < 4 else 200, 63 + i * 8.4, 10.4, 3.4, '#3f525e')]
        o += [bal(286, 890 - i * 12, 74 + i * 9.6, 1, 9.6, 8, *look.values()) for i in range(4)] + [S('#ffffff', 1.3, (150, 74 + i * 9.6), (930 - i * 22, 74 + i * 9.6)) for i in range(4)] + [win(893 - i * 15, 940 - i * 27, 72 + i * 9, 9, 5, 4, '#3f525e') for i in range(4)]
        o += recess(300, 860, 44, 62, [330 + i * 49 for i in range(10)], 38, '#f0b02a')
        o += bridge(150, 262, 88, 8, 12) + house(196, 400, top, 114, 10, 8, '#33475a') + house(400, 860, top, 112, 4, 14, 'win') + house(214, 330, 114, 123, 12, 10, 'win')
        o += tower(306, 123, 40, 26) + dome(240, 123, 7) + dome(268, 123, 5) + house(716, 836, 112, 122, 10, 14, 'win') + dome(738, 122, 9) + dome(816, 122, 7) + dome(790, 122, 6) + tower(766, 122, 28, 18)
        o += (slidetower(566, 112, 30, ('#c9e4ea', '#a9cfd8'), .8, 1) if kind == 'magic' else []) + slidetower(676, 112, 18, ('#f0b51f', '#f0c84a'), .8, 1) + redfunnel(428, 110, 54, 54) + redfunnel(604, 110, 54, 54)
    else:
        top = 126 if not wish else 131; n_ = 8
        o = [G('#ffffff', '#ccd5da', 72, 38, (24, 66), (70, 70), (160, 72), (330, 66), (330, 40), (150, 44))]
        f0, f1, a0, a1 = (150, 226, 986, 916) if not wish else (138, 220, 984, 948)
        o += [G('#fbfbf9', '#cfd8dd', top, 38, (f0 - 14, 42), (f0, 60), (f0 + 34, 88), (f1, top), (a1, top), (a0 - 22, 70), (a0, 40))]
        g = (top - 62) / 7
        o += [w for i in range(7) for w in ports(f0 + 22 + i * 10.4, 282, 60 + i * g, 11.4, 5, '#2f4252')] + [w for i in range(7) for w in ports(a1 - 26, a0 - 12 - i * (a0 - a1) / 8, 60 + i * g, 11.4, 5, '#2f4252')]
        o += [bal(290, a1 - 34, 62 + (i + 1) * g, 1, g, 7.8, *look.values()) for i in range(7)] + [S('#ffffff', 1.3, (f0 + 6 + i * 11, 62 + i * g), (a0 - 6 - i * (a0 - a1) / 8, 62 + i * g)) for i in range(8)]
        for x in (330, 520, 710) if not wish else (320, 480, 640, 800): o += [R('#f1f3f4', x, x + 5, 64, top)]
        o += (recess(300, 800, 46, 62, [346, 398, 450, 502, 566, 618, 670, 722], 46, '#f0b02a') if not wish else recess(450, 840, 46, 62, [484 + i * 50 for i in range(7)], 44, '#f0b02a') + ports(306, 440, 57, 12, 4.4, '#3f525e'))
        o += bridge(196, 300, 100 if not wish else 104, 9, 12) + house(f1 - 6, 430, top, top + 11, 12, 8, '#33475a') + house(430, 900, top, top + 7, 4, 20, 'win')
        if wish: o += house(f1 + 18, 400, top + 11, top + 21, 14, 12, '#33475a') + house(f1 + 50, 330, top + 21, top + 30, 10, 10, 'win')
        d = top + (30 if wish else 11)
        o += tower(344 if not wish else 312, d, 40 if not wish else 30, 26) + dome(270 if not wish else 350, d - (0 if not wish else 9), 7) + dome(296 if not wish else 376, d - (0 if not wish else 9), 5) + dome(822, top + 7, 9) + tower(850, top + 7, 28, 18)
        # The water coaster that runs on posts from funnel to funnel.
        y = top + 7; o += [S('#dfe5e8', 1.2, (x, y), (x, y + u)) for x, u in ((516, 12), (546, 17), (576, 16), (606, 17), (636, 15), (662, 12))]
        o += [F('#bfe3e8' if not wish else '#f2f5f6', 4.4, (500, y + 13), (530, y + 17), (570, y + 19), (610, y + 17), (650, y + 16), (690, y + 9)), F('#3fa9b8' if not wish else '#8fa9ba', 1.1, (500, y + 11), (530, y + 15), (570, y + 17), (610, y + 15), (650, y + 14), (690, y + 7))] + ([F('#f0c02a', 4, (590, y + 6), (612, y + 12), (634, y + 7), (656, y + 12), (676, y + 5))] if wish else [])
        w = 62; o += redfunnel(444, top + 4, 56, w) + redfunnel(676, top + 4, 56, w)
    # The scrolls at the bow, a small crest, the boot.
    o += h + [PAINT, R('#c5283a', 62, 992, 0, 6), S('#ffffff', 1.2, (60, 6.6), (993, 6.6))] + [w for u, a, b in ([(mid - 12, 310, 960)] if not wish else [(mid - 12, 150, 290), (mid - 12, 404, 960)]) + [(mid - 22, 180, 950)] for w in ports(a, b, u, 9, 2.4, '#8fa0b4')]
    s = lambda x, u, r, t=1: F(GOLD, 1.3, *[(x + r * (1 - i / 9) * t * [1, .7, 0, -.7, -1, -.7, 0, .7][i % 8], u + r * (1 - i / 9) * [0, .7, 1, .7, 0, -.7, -1, -.7][i % 8]) for i in range(8)])
    for i in range(5): x = 26 + i * 18; u = bow_ - 12 - i * 2.6; o += [s(x, u, 5.4 - i * .5, 1 if i % 2 else -1), F(GOLD, 1.2, (x - 9, u - 4), (x, u - 7), (x + 11, u - 3))]
    return o + mouse(112, bow_ * .36, 3.6, GOLD) + [OWN]
def disney_top(kind='dream'):
    small = kind in ('magic', 'wonder'); b = 55 if small else 54
    o = base(b, [330 + i * 49 for i in range(10)] if small else [484 + i * 50 for i in range(7)] if kind == 'wish' else [346, 398, 450, 502, 566, 618, 670, 722], 38 if small else 46, '#f0c02a', 160 if small else 200)
    o += roof(236, 404, -34, 34, '#f2f4f4', '#c7d0d6', 12, 14) + globe(268, 16, 7) + globe(300, -16, 5)
    f = lambda x: stack(x, 0, 28, 19, '#d8283a', '#8e141f', 5)
    u, v = (458, 636) if small else (478, 710)
    o += roof(u - 38, u + 38, -30, 30) + f(u) + lido(u + 46, v - 46, b - 9, 1) + roof(v - 38, v + 38, -30, 30) + f(v)
    if small: o += [F('#f0b51f', 4.4, (682, 8), (694, 20), (708, 10), (700, -4), (686, -10), (694, -20), (712, -16))]
    if not small: ride = [(470, 40), (580, 43), (716, 40), (748, 20), (748, -20), (716, -40), (580, -43), (470, -40), (446, 0)]; o += [['s', flow(ride, True, 1), '#f4f7f8', 5], ['s', flow(ride, True, 1), '#7fc4d0' if kind == 'dream' else '#f0c02a', 2.2]]
    return o + court(764, 832, 30) + globe(846, 14, 7) + aftpool(862, b - 9, x1=966)
def disney_name(a, kind):
    """The name in gold, and the figure that hangs at each ship's stern."""
    mid = 40 if kind in ('magic', 'dwonder') else 42; x, u = 984, mid - 12; skin = '#f3cfa8'
    B = lambda c, dx, du, rx, ry=None: round_(x + dx, u + du, rx, c, ry); L = lambda c, w, *q: S(c, w, *[(x + a, u + b) for a, b in q])
    who = {'Magic': [B('#2f8f4f', 0, -5, 3, 5), L('#e08a2c', 2, (0, -1), (5, 2)), B('#2a2f36', 1, 3, 3), B(skin, 3.4, 2.4, 2.2, 1.5), L('#2f8f4f', 2.4, (0, 6), (2, 8.6)), L('#2a2f36', 1.4, (-1.6, 4), (-3.4, -.6))],
           'Wonder': [B('#2f6fd0', 0, -4, 3.2, 4.6), B('#ffffff', 0, -9, 3.4, 2.4), B('#ffffff', 1, 3, 3), B('#f0a02c', 4, 2.2, 2.2, 1.1), B('#2f6fd0', .6, 6, 3, 1.3), L('#ffffff', 1.8, (0, -2), (5, -1))],
           'Dream': [B('#c5303c', 0, -5, 4, 6), B('#22272e', 1, 3, 2.8), B(skin, 2.4, 2.4, 1.8), P('#2f5fc0', (x - 2, u + 5), (x + 1, u + 13), (x + 4, u + 5)), L('#c5303c', 2, (0, -1), (6, 2))],
           'Fantasy': [B('#9aa8b6', 0, -4, 4, 4.6), B('#9aa8b6', 1, 3, 3.2), B('#c4aeb8', -4, 3.6, 3.8, 3), L('#9aa8b6', 1.6, (3.6, 2), (5.6, -1.6), (4.8, -4)), B('#e4b52e', 1, 6.4, 2, 1.2), B('#e4b52e', 0, -4, 1.6, 4)],
           'Wish': [B('#9a62b8', 0, -5, 3.6, 5.6), B(skin, 1, 3.6, 2.3), L('#f0c84a', 2.6, (-1, 5), (-4, 0), (-4.6, -8), (-2, -14)), L(skin, 1.3, (1, 0), (6, 3))],
           'Treasure': [B('#3f9f4a', -1, -1, 2.6, 4), B(skin, 0, 5, 2.1), P('#2f7f3a', (x - 3, u + 6), (x + 1, u + 10), (x + 4, u + 6)), B('#b8283a', 3, -9, 3.2, 4), B('#22272e', 4, -3.6, 2.2), L('#b8283a', 1.2, (2, -2), (6, -1))],
           'Destiny': [B('#2f55b0', 0, -6, 2.6, 4), B('#d3283a', 0, -1.4, 3, 3.2), B('#d3283a', 1, 4, 2.6), B('#ffffff', 2, 4.4, .9), L('#d3283a', 1.8, (0, 0), (5, 4)), L('#2f55b0', 1.8, (0, -8), (4, -11)), L('#e9eef2', .6, (5, 4), (3, 12))]}[a.split()[-1]]
    return [SPLIT, fit(188 if kind != 'wish' else 294, mid - (9.6 if kind != 'wish' else 14.6), 11.6, 112 if kind != 'wish' else 104, GOLD, a, 1)] + who
