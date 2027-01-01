"""What passes behind a train on its card, and platforms. Lines ZL of the livery file: ZL and a letter, what it is, [far], [near]. Tab separated.

1000 wide and 330 high, the top of the rails is 300 down. The frame draws each picture once and then only slides it: far slowly, near fast. So both
go on at the right edge where they begin at the left one: `hills` are waves that fit, `each` draws what crosses an edge on both sides. No sky, the app
paints it by the time of day, and darkens the rest at night. Heights here go up from the rails. Made for a train of 60 to 80 units high (about 17 to the
meter), which hides the strip right above the rails: what is to be seen has to be higher. Few flat shapes, every line under 6 KB.
"""
import json
from math import pi, sin
from ships import n

def pt(p): return '%s %s' % (n(p[0]), n(300 - p[1]))
def d(pts, close=True): return 'M' + pt(pts[0]) + ''.join(' L' + pt(p) if len(p) == 2 else ' Q%s %s' % (pt(p[:2]), pt(p[2:])) for p in pts[1:]) + (' Z' if close else '')
def P(c, *pts): return ['p', d(pts), c]
def M(c, *shapes): return ['p', ' '.join(d(s) for s in shapes), c]                     # Many shapes of one color in one step.
def S(c, w, *lines): return ['s', ' '.join(d(l, False) for l in lines), c, w]
def G(a, b, hi, lo, *pts): return ['g', d(pts), a, b, 300 - hi, 300 - lo]
def R(c, x0, x1, lo, hi): return P(c, (x0, lo), (x0, hi), (x1, hi), (x1, lo))
def box(x0, x1, lo, hi): return [(x0, lo), (x0, hi), (x1, hi), (x1, lo)]
def win(x0, x1, up, step, w, h, c): return ['win', x0, x1, 300 - up, step, w, h, c]
def spots(c, r, *at): return ['s', ' '.join('M%s L%s' % (pt((x, u)), pt((x + .1, u))) for x, u in at), c, 2 * r]
def each(f, *xs, room=90):
    """f(x) for every x; near an edge also on the other side."""
    return [s for x in xs for z in (x, *([x + 1000] if x < room else []), *([x - 1000] if x > 1000 - room else [])) for s in f(z)]
def hills(c, base, *waves, lo=0, to=None, step=50, shade=None):
    """A soft skyline. waves: (height, how many across, where it starts). It ends as high as it begins."""
    at = lambda x: base + sum(h * sin(2 * pi * (k * x / 1000 + s)) for h, k, s in waves)
    q = [(-step, at(-step))] + [(x, at(x), x + step / 2, (at(x) + at(x + step)) / 2) for x in range(0, 1001, step)]
    q += [(1010, lo), (-step, lo)]
    return G(c, shade, base + sum(abs(w[0]) for w in waves), lo, *q) if shade else P(c, *q)
def height(x, base, *waves): return base + sum(h * sin(2 * pi * (k * x / 1000 + s)) for h, k, s in waves)
def track(ground, edge='#00000000'):
    """The ground by the rails, the ballast and the rail: part of near, since they go by just as fast."""
    return [R(ground, 0, 1000, -30, 9), R('#8f887d', 0, 1000, -14, -2), win(0, 1000, -4, 12.5, 8, 4, '#6b5a4c'), R('#5b6268', 0, 1000, -3, 0)]
def spruce(c, *at):
    """Spruces: (x, foot, height)."""
    o = []
    for x, u, h in at:
        w = h * .2
        for z in (x, *([x + 1000] if x < 60 else []), *([x - 1000] if x > 940 else [])):
            o.append([(z, u + h), (z + w * .55, u + h * .6), (z + w * .3, u + h * .6), (z + w * .8, u + h * .32), (z + w * .45, u + h * .32), (z + w, u), (z - w, u), (z - w * .45, u + h * .32), (z - w * .8, u + h * .32), (z - w * .3, u + h * .6), (z - w * .55, u + h * .6)])
    return M(c, *o)
def crowns(c, *at): return M(c, *[[(z - w, u), (z - w * 1.15, u + w * .9, z - w * .5, u + w * 1.05), (z - w * .1, u + w * 1.9, z + w * .5, u + w * 1.1), (z + w * 1.15, u + w * .9, z + w, u)] for x, u, w in at for z in (x, *([x + 1000] if x < w * 1.2 else []), *([x - 1000] if x > 1000 - w * 1.2 else []))])
def trees(c, *at):
    """Round trees, without their trunks: (x, lower edge, half the width)."""
    return M(c, *[[(z - w * .4, u), (z - w * 1.25, u - w * .1, z - w * .95, u + w * .55), (z - w, u + w * 1.15, z - w * .4, u + w * 1.25), (z + w * .1, u + w * 1.95, z + w * .55, u + w * 1.2), (z + w * 1.15, u + w * .95, z + w, u + w * .45), (z + w * 1.1, u - w * .12, z + w * .35, u)] for x, u, w in at for z in (x, *([x + 1000] if x < w * 1.2 else []), *([x - 1000] if x > 1000 - w * 1.2 else []))])
def treeline(c, base, waves, apart, tall, lo=0):
    """A dense wood seen from far: one jagged edge, so it costs little."""
    q = [(-4, lo)]; m = round(1000 / apart)
    for i in range(m + 1):
        x = i * 1000 / m; u = height(x, base, *waves); k = i % m * 7 % 5
        q += [(x - apart * .46, u), (x, u + tall * (.72 + k * .1)), (x + apart * .46, u)]
    return P(c, *q, (1010, lo))
def poles(c, up, *xs, wire='#50303a40'):
    """Telegraph poles; the wires sag between them and go on over the edge."""
    xs = list(xs); z = [xs[-1] - 1000] + xs + [xs[0] + 1000]
    w = [[(a + o, up - 6), ((a + b) / 2 + o, up - 22, b + o, up - 6)] for a, b in zip(z, z[1:]) for o in (-9, 9)]
    return [S(wire, 1, *w), S(c, 3.4, *[((x, 0), (x, up)) for x in xs]), S(c, 2.6, *[((x - 11, up - 7), (x + 11, up - 7)) for x in xs])]

def mountains():
    def peak(x, h, w, snow=True):
        ridge = [(x, h), (x + w * .07, h * .8), (x - w * .03, h * .62), (x + w * .1, h * .4), (x + w * .04, 40)]
        o = [P('#8fa3b5', (x - w, 40), (x - w * .52, h * .56), (x - w * .4, h * .58), (x, h), (x + w * .36, h * .66), (x + w * .5, h * .6), (x + w, 40)), P('#748a9f', *ridge, (x + w, 40), (x + w * .5, h * .6), (x + w * .36, h * .66))]
        if snow: o += [P('#f4f7f9', (x, h), (x - w * .23, h * .76), (x - w * .15, h * .78), (x - w * .1, h * .69), (x - w * .03, h * .76), (x + w * .05, h * .72), (x + w * .07, h * .8)), P('#cfdbe5', (x, h), (x + w * .07, h * .8), (x + w * .05, h * .72), (x + w * .13, h * .78), (x + w * .2, h * .73), (x + w * .21, h * .8))]
        return o
    f = [hills('#b3c3d0', 128, (16, 3, .1), (9, 7, .4))]
    for x, h, w in ((70, 196, 190), (395, 236, 230), (690, 184, 180), (880, 222, 210)): f += each(lambda z: peak(z, h, w), x, room=240)
    f += [hills('#6f8f86', 92, (15, 2, .3), (7, 5, .1)), treeline('#4f7567', 62, ((11, 3, .6), (5, 8, .2)), 19, 22), treeline('#41665a', 38, ((9, 2, .1), (4, 5, .6)), 25, 32)]
    near = [hills('#7f9a5c', 16, (4, 2, .1), (2, 5, .3)), spruce('#2f5347', (60, 4, 150), (104, 4, 112), (322, 4, 128), (590, 4, 164), (632, 4, 120), (668, 4, 96), (905, 4, 134)), spruce('#3f6a58', (84, 2, 92), (300, 2, 84), (345, 2, 74), (612, 2, 88), (930, 2, 86))]
    return f, near + [M('#98a0a2', [(180, 4), (186, 20), (202, 24), (216, 14), (222, 4)], [(450, 4), (462, 30), (484, 34), (500, 18), (508, 4)], [(780, 4), (788, 18), (804, 20), (814, 4)])] + track('#8b9a68')
def rolling():
    w1, w2, w3 = ((20, 2, .1), (8, 3, .5)), ((16, 2, .55), (9, 3, .1)), ((12, 1, .2), (10, 2, .8))
    f = [hills('#a9c4b4', 134, *w1), hills('#8fb37e', 108, *w2), crowns('#6e9868', *[(x, height(x, 104, *w2), 7 + x % 5) for x in (40, 54, 190, 430, 446, 462, 640, 810, 824)])]
    f += [hills('#a5c071', 78, *w3, shade='#86a95a')]
    f += [S('#55708f4a', 2, *[[(x - 60, 30), (x - 20, 54, x + 30, height(x + 30, 74, *w3))] for x in (120, 150, 180, 210, 240)])]
    f += [crowns('#55814f', *[(x, height(x, 72, *w3), 11 + x % 7) for x in (20, 300, 322, 560, 600, 905, 930)])]
    # A farm on the hill.
    y = height(745, 72, *w3)
    f += [R('#b0413a', 720, 762, y, y + 22), P('#8f3531', (716, y + 22), (726, y + 36), (756, y + 36), (766, y + 22)), R('#f0ece2', 736, 747, y, y + 14), R('#d8dcdc', 769, 781, y, y + 38), P('#9aa7ad', (768, y + 38), (775, y + 47, 782, y + 38)), R('#efe9dc', 795, 815, y, y + 15), P('#6b6460', (792, y + 15), (805, y + 26), (818, y + 15))]
    near = [hills('#86a857', 17, (5, 2, .3), (3, 5, .7)), M('#6b4f3a', *[box(x - 4, x + 4, 0, 52) for x in (150, 700)]), trees('#4c7a45', (150, 46, 40), (700, 40, 46), (122, 44, 22), (737, 42, 25)), crowns('#5f9150', (30, 2, 22), (62, 2, 16), (340, 2, 20), (375, 2, 28), (880, 2, 20), (910, 2, 26), (560, 2, 15))]
    return f, near + track('#94ad62')
def forest():
    f = [hills('#9fb9ad', 150, (16, 2, .2), (7, 5, .6)), hills('#7fa08c', 124, (14, 3, .5), (6, 7, .1), step=25)]
    f += [treeline('#5f8a70', 88, ((12, 2, .8), (5, 5, .2)), 17, 36), treeline('#477460', 50, ((9, 3, .1),), 25, 58)]
    near = [hills('#55793f', 15, (4, 3, .2)), M('#5c4534', *[box(x - w, x + w, 0, 95) for x, w in ((40, 5), (250, 6), (470, 5), (765, 6))], *[box(x - 3, x + 3, 0, 72) for x in (66, 222, 540, 800)]), trees('#33603f', (40, 78, 40), (250, 88, 48), (470, 74, 38), (765, 84, 50)), trees('#467a4a', (66, 64, 30), (222, 70, 30), (540, 62, 30), (800, 68, 32)),
            spruce('#28503d', (130, 2, 176), (345, 2, 150), (385, 2, 118), (640, 2, 182), (690, 2, 126), (900, 2, 158), (945, 2, 120)), crowns('#4d7c42', (170, 0, 22), (300, 0, 18), (430, 0, 24), (590, 0, 20), (840, 0, 24), (985, 0, 18))]
    return f, near + track('#6d8550')
def plains():
    f = [R('#a9bd86', 0, 1000, 0, 98), M('#86a07a', *[box(x, x + w, 97, 103) for x, w in ((40, 120), (330, 60), (560, 170), (860, 90))]), crowns('#7b9870', (60, 99, 7), (78, 99, 9), (345, 99, 8), (600, 99, 9), (620, 99, 7), (890, 99, 8)),
         R('#dcc66f', 0, 1000, 74, 90), M('#c6d08a', box(0, 260, 80, 90), box(700, 1000, 80, 90)), M('#9fb763', [(0, 50), (0, 74), (480, 74), (380, 50)], [(820, 50), (880, 74), (1000, 74), (1000, 50)]), R('#d9b95a', 0, 1000, 0, 52), S('#40a07f2c', 2, *[[(x, 52), (x + (x - 500) * .9, 0)] for x in range(0, 1001, 50)])]
    # Grain elevator, a farm, a windmill.
    f += [M('#e3e5e2', *[box(x, x + 17, 90, 152) for x in (430, 448, 466, 484)], box(442, 488, 150, 170)), M('#c3c9c9', *[box(x + 11, x + 17, 90, 152) for x in (430, 448, 466, 484)], box(474, 488, 150, 170)), P('#8c979c', (438, 170), (465, 179), (492, 170)), R('#b9624a', 506, 540, 90, 112), P('#8a4a3c', (503, 112), (523, 124), (543, 112)),
          R('#b0413a', 148, 184, 88, 110), P('#8f3531', (145, 110), (154, 122), (178, 122), (187, 110)), R('#d5dadb', 190, 200, 88, 126), R('#efe9dc', 212, 230, 88, 102), P('#6b6460', (209, 102), (221, 111), (233, 102)), crowns('#5f8a55', (246, 88, 12), (262, 88, 9)),
          S('#8c979c', 1.6, ((790, 88), (796, 138)), ((802, 88), (796, 138)), ((792, 106), (800, 106))), S('#a7b0b4', 2, *[((796 - 11 * a, 138 - 11 * b), (796 + 11 * a, 138 + 11 * b)) for a, b in ((1, 0), (0, 1), (.7, .7), (.7, -.7))])]
    near = [hills('#b9a24c', 20, (3, 3, .2), (2, 7, .5), step=25), S('#d8c272', 2, *[[(x, 12), (x + 3, 30 + x * 7 % 9)] for x in range(6, 1000, 18)]), *poles('#6a5443', 132, 125, 375, 625, 875), crowns('#7f9a4f', (40, 0, 14), (300, 0, 18), (520, 0, 13), (760, 0, 17))]
    return f, near + track('#a9a060')
def desert():
    def mesa(x, w, h, c='#c9785a', s='#a95f4a', lo=60):
        return [P(c, (x - w - h * .45, lo), (x - w - h * .1, lo + h * .42), (x - w, lo + h * .45), (x - w * .96, lo + h), (x + w * .9, lo + h), (x + w, lo + h * .45), (x + w + h * .1, lo + h * .42), (x + w + h * .45, lo)), P(s, (x + w * .35, lo + h), (x + w * .9, lo + h), (x + w, lo + h * .45), (x + w + h * .1, lo + h * .42), (x + w + h * .45, lo), (x + w * .5, lo), (x + w * .42, lo + h * .45)), R('#40fff0d8', x - w * .97, x + w * .92, lo + h * .78, lo + h * .86)]
    f = [hills('#d9b3a4', 112, (12, 2, .2), (7, 5, .5)), hills('#cf9c88', 92, (9, 3, .7), (5, 7, .1))]
    f += each(lambda z: mesa(z, 120, 104), 210, room=180) + mesa(470, 26, 118) + mesa(540, 11, 88) + each(lambda z: mesa(z, 92, 84), 800, room=180)
    f += [hills('#dba777', 66, (6, 2, .4), (3, 5, .1), shade='#e2bd8b'), M('#8f9a68', *[[(x - 5, u), (x - 4, u + 6), (x, u + 8), (x + 5, u + 6), (x + 6, u)] for x, u in ((60, 50), (150, 38), (270, 54), (355, 36), (610, 50), (690, 40), (905, 52), (960, 36))])]
    def cactus(x, h): return [S('#4f7a55', 13, ((x, 0), (x, h))), S('#4f7a55', 9, ((x, h * .42), (x - 22, h * .42, x - 22, h * .6), (x - 22, h * .78)), ((x, h * .34), (x + 21, h * .34, x + 21, h * .52), (x + 21, h * .68))), S('#40ffffff', 1.6, ((x - 3, 6), (x - 3, h)))]
    near = [hills('#d79f6a', 15, (5, 2, .6), (2, 5, .2))] + cactus(140, 140) + cactus(620, 158) + cactus(700, 104) + [crowns('#8d9a66', (60, 2, 17), (250, 2, 20), (330, 2, 14), (480, 2, 21), (790, 2, 16), (930, 2, 22)), M('#b5714f', [(390, 4), (398, 26), (420, 31), (438, 17), (446, 4)], [(860, 4), (868, 17), (884, 19), (892, 4)])]
    return f, near + track('#d9a873')
def coast():
    f = [G('#5b97b5', '#3f7f9f', 118, 30, (0, 0), (0, 118), (1000, 118), (1000, 0)), S('#50ffffff', 1.6, *[((x, u), (x + w, u)) for x, u, w in ((60, 108, 50), (190, 96, 70), (330, 110, 40), (420, 88, 80), (560, 102, 60), (30, 78, 60), (270, 72, 70), (520, 76, 50), (900, 84, 60))]),
         P('#7c9a7c', (640, 112), (668, 130), (700, 138), (760, 158), (820, 164), (870, 152), (930, 128), (985, 112)), P('#b3a58e', (640, 112), (652, 120), (700, 122), (760, 130), (830, 132), (900, 124), (985, 112), (940, 107), (700, 106)),
         P('#f3f3ef', (737, 148), (740, 190), (752, 190), (755, 148)), R('#c8463e', 739, 753.5, 162, 174), R('#37434b', 741, 751, 190, 199), P('#c8463e', (739, 199), (746, 207), (753, 199)), R('#efe9dc', 764, 790, 158, 172), P('#a5503f', (761, 172), (777, 182), (793, 172)),
         P('#f6f6f2', (300, 104), (300, 142), (322, 106)), P('#e4e8e8', (297, 106), (297, 136), (283, 107)), P('#a8483c', (280, 104), (326, 104), (318, 98), (288, 98)), P('#f6f6f2', (505, 113), (505, 130), (515, 114)), R('#8a5a44', 498, 517, 110, 113)]
    f += [hills('#cfe3e6', 50, (5, 2, .1), (3, 5, .4)), hills('#e3d3a8', 45, (5, 2, .1), (3, 5, .4))]
    near = [hills('#d9c794', 20, (7, 2, .4), (3, 5, .1)), S('#8ea25c', 2.2, *[[(x, 12), (x + k, 34 + x * 7 % 13)] for x in range(10, 1000, 42) for k in (-7, 1, 9)]), crowns('#7f9a57', (90, 2, 20), (118, 2, 14), (410, 2, 22), (700, 2, 19), (730, 2, 13), (930, 2, 18)),
            M('#8b7a66', *[box(x, x + 4, 0, 40) for x in range(180, 361, 30)], *[box(x, x + 4, 0, 40) for x in range(500, 651, 30)]), S('#6b8b7a66', 1.6, ((182, 32), (362, 32)), ((182, 20), (362, 20)), ((502, 32), (652, 32)), ((502, 20), (652, 20)))]
    return f, near + track('#c9ba88')
def city():
    f = [M('#a9bac7', *[box(x, x + w, 0, h) for x, w, h in ((0, 46, 128), (60, 40, 150), (150, 60, 134), (250, 44, 172), (330, 50, 146), (440, 40, 190), (520, 60, 150), (610, 36, 176), (690, 70, 140), (790, 40, 182), (850, 60, 150), (940, 60, 128))])]
    a = ((20, 52, 112), (84, 44, 158), (136, 62, 100), (206, 40, 200), (262, 58, 126), (372, 50, 168), (430, 64, 108), (502, 42, 226), (556, 56, 138), (640, 48, 184), (700, 70, 116), (782, 50, 156), (842, 44, 206), (896, 70, 122))
    f += [M('#7f95a6', *[box(x, x + w, 0, h) for x, w, h in a]), M('#6c8395', *[box(x + w * .7, x + w, 0, h) for x, w, h in a]), S('#6c8395', 2.4, ((523, 226), (523, 250)), ((226, 200), (226, 216))), P('#7f95a6', (842, 206), (864, 228), (886, 206))]
    f += [['win', x + 5, n1(x + w * .7), 300 - h + 8 + r * 24, 8, 4, 8, '#c5d5df'] for x, w, h in a for r in range(max(1, int((h - 92) / 24)))]
    f += [crowns('#6f9073', *[(x, 62, 20 + x % 9) for x in range(20, 1000, 47)]), R('#6f9073', 0, 1000, 0, 66)]
    def house(x, w, h, c, roof): return [R(c, x, x + w, 0, h), R(roof, x - 2, x + w + 2, h - 2, h + 5), win(x + 9, x + w - 6, h - 12, 22, 11, 16, '#3e4c56'), win(x + 9, x + w - 6, h - 40, 22, 11, 16, '#3e4c56')]
    near = [R('#8d9a8a', 0, 1000, 0, 16)] + house(30, 120, 112, '#a9604c', '#7d4638') + house(154, 84, 92, '#c9b79a', '#8f7f68') + house(420, 140, 120, '#8b7f78', '#5f5650') + house(564, 76, 96, '#b3705a', '#7d4638') + house(800, 108, 106, '#c2a888', '#86715a')
    near += [trees('#5b8554', (285, 30, 32), (330, 24, 26), (690, 30, 34), (745, 24, 27), (955, 28, 30)), M('#5d4a3a', *[box(x - 3, x + 3, 0, 36) for x in (285, 330, 690, 745, 955)]), R('#9aa1a3', 0, 1000, 4, 24), win(0, 1000, 24, 40, 2, 20, '#7f888b')]
    return f, near + track('#8d9189')
def station():
    """A platform with a roof, and the building behind it. Generic: it stands for every station."""
    f = [hills('#a9c4b4', 120, (12, 2, .3), (6, 5, .1)), hills('#86aa86', 84, (9, 3, .2)), crowns('#6f9a6e', *[(x, 76, 20 + x % 11) for x in range(15, 1000, 58)]), R('#6f9a6e', 0, 1000, 0, 80)]
    near = [R('#b0654f', 300, 700, 0, 168), R('#9c5745', 620, 700, 0, 168), P('#5c6a72', (286, 166), (322, 206), (678, 206), (714, 166)), P('#b0654f', (440, 168), (440, 200), (500, 236), (560, 200), (560, 168)), P('#5c6a72', (430, 196), (500, 241), (570, 196), (566, 190), (500, 232), (434, 190)),
            spots('#f4f1e6', 15, (500, 200)), S('#2f3a41', 2.2, ((500, 200), (500, 210)), ((500, 200), (507, 197))), win(322, 430, 152, 36, 20, 22, '#e9dfc4'), win(578, 690, 152, 36, 20, 22, '#e9dfc4')]
    near += [R('#c9ccc8', 0, 1000, 0, 16), R('#e3c74a', 0, 1000, 14, 17), R('#a5aaa6', 0, 1000, 0, 11)]
    # The roof over the platform, and what stands under it.
    near += [M('#4a5a63', *[box(x - 3, x + 3, 16, 118) for x in range(50, 1000, 100)]), S('#4a5a63', 3, *[[(x - 20, 118), (x, 100), (x + 20, 118)] for x in range(50, 1000, 100)]), R('#37464f', 0, 1000, 116, 122), P('#6f8591', (0, 122), (0, 130), (1000, 130), (1000, 122)), win(0, 1000, 130, 50, 1.6, 8, '#5a6f7b')]
    near += [R('#22557a', 455, 545, 92, 108), win(466, 536, 103, 12, 8, 4, '#ffffff'), M('#7a5a40', *[box(x, x + 46, 30, 34) for x in (180, 780)], *[box(x, x + 46, 38, 46) for x in (180, 780)])]
    return f, near + track('#9a9a90')
def n1(v): return round(v, 1)

# ---------------------------------------------------------------- platforms, from above
# ZP and a letter, length in meters, what it is, [], [above]: pieces of a platform in the scale of the trains (40 to the meter, middle of the track at 230),
# with the same fields as a vehicle. They lie along the track like cars, on one side of it, and under the train. ZR: the pieces of a small and a big station.
def piece(roof=False, left=False, right=False):
    L = 500; a, b = (90 if left else 0), (410 if right else L); f = lambda y: 230 - y                     # y: away from the middle of the track
    def q(c, x0, x1, lo, hi): return ['p', 'M%s %s L%s %s L%s %s L%s %s Z' % tuple(map(n, (x0, f(lo), x0, f(hi), x1, f(hi), x1, f(lo)))), c]
    over = 0 if right else 6                                                                    # Under the next piece, for curves.
    def slab(c, lo, hi, dx=0, dy=0): return ['p', 'M%s %s L%s %s L%s %s L%s %s Z' % tuple(map(n, (dx + (0 if left else a), f(lo) + dy, a + dx, f(hi) + dy, b + dx + over, f(hi) + dy, (L if right else b) + dx + over, f(lo) + dy))), c]
    o = [slab('#48101c26', 70, 214, 6, 8), slab('#b9bcb7', 70, 214), slab('#cfd1cb', 74, 210) if not (left or right) else slab('#c6c9c3', 70, 214)]
    o += [q('#e3c74a', 0 if not left else 20, L if not right else 480, 76, 86), ['win', a + 2, b, f(205), 62.5, 1.6, 112, '#9fa39d']]
    if roof:
        o += [q('#50101c26', 0, L, 92, 196), q('#62788a', 0, L, 150, 204), q('#7f95a5', 0, L, 104, 150), q('#98acb9', 0, L, 146, 154), ['win', 0, L, f(204), 50, 2, 100, '#40304050'], q('#d6dde1', 110, 190, 118, 136), q('#d6dde1', 360, 440, 118, 136)]
    elif not (left or right):
        o += [q('#8a6a4c', 180, 240, 176, 190), q('#8a6a4c', 300, 360, 176, 190)] + [['s', 'M%s %s L%s %s' % (x, f(160), x + .1, f(160)), c, w] for x in (110, 420) for c, w in (('#3a464e', 15), ('#fff3c4', 8))]
    return o
PIECES = {'o': ('open platform', lambda: piece()), 'r': ('platform with a roof', lambda: piece(True)), 'e': ('end of a platform', lambda: piece(left=True)), 'f': ('end of a platform', lambda: piece(right=True))}
ROWS = {'s': ('small station', 'e o r*2 o f'), 'b': ('big station', 'e o r*10 o f')}

L = {'m': ('mountains', mountains), 'h': ('rolling hills', rolling), 'f': ('forest', forest), 'w': ('flat woods', lambda: (forest()[0][2:], forest()[1])), 'p': ('plains and farmland', plains), 'd': ('desert', desert), 'c': ('coast or lake', coast), 'u': ('city', city), 's': ('station platform', station)}
def lines():
    o = []
    for k, (label, f) in L.items():
        far, near = f()
        o.append('ZL%s\t%s\t%s\t%s' % (k, label, *[json.dumps([s for s in x if s[-1] != '#00000000'], separators=(',', ':')) for x in (far, near)]))
    o += ['ZP%s\t12.5\t%s\t[]\t%s' % (k, label, json.dumps(f(), separators=(',', ':'))) for k, (label, f) in PIECES.items()]
    o += ['ZR%s\t%s\t%s' % (k, *v) for k, v in ROWS.items()]
    assert all(l.isascii() for l in o)
    return o
if __name__ == '__main__':
    for l in lines(): print(len(l), l[:60].replace('\t', ' | '))
