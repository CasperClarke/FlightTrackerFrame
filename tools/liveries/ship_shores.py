"""What stands behind a cruise ship at its pier: something that tells one port from another. SHORES gives the drawing for each port's code.
1000 units wide, on the water at 0. A ship hides the middle up to about 110, so what matters has to be higher than that, up to 320."""
import math
from ship_kit import *
from ship_more import palm
from ship_ncl import flow
R_ = R
def land(c1, c2, *q, hi=None):
    """Hills, from a line of tops."""
    o = G(c1, c2, hi or max(u for _, u in q), 0, *q); o[1] = flow([(-20, q[0][1])] + list(q) + [(1020, q[-1][1])]) + ' L 1020 240 L -20 240 Z'; return [o]
def sand(h=12): return land('#f3e3b4', '#dcc488', (0, h * .7), (200, h), (500, h * .8), (800, h), (1000, h * .7))
def block(x, w, h, c=('#dfe6ea', '#a9b8c4'), glass='#5f7f98', top=0, step=8):
    """A building with windows."""
    o = [H(c[0], c[1], x, x + w, (x, 0), (x, h), (x + w, h), (x + w, 0))]
    if top == 1: o += [R_(c[1], x + w * .25, x + w * .75, h, h + 8)]
    if top == 2: o += [P(c[0], (x, h), (x + w / 2, h + w * .5), (x + w, h)), S(c[1], 1.4, (x + w / 2, h + w * .5), (x + w / 2, h + w * .5 + 22))]
    return o + [win(x + 4, x + w - 2, u, step, 4, 6, glass) for u in range(int(h) - 7, 8, -13)]
def tree(x, up, h, c=('#2f7a4a', '#1f5a38')): return [G(c[0], c[1], up + h, up, (x - h * .2, up), (x, up + h), (x + h * .2, up))]
def firs(x0, x1, up, h, n_=12): return [t for i in range(n_) for t in tree(x0 + (x1 - x0) * (i + .5) / n_ + (i * 37 % 11 - 5), up + (i * 53 % 7), h * (.75 + (i * 29 % 10) * .04))]
def tube_(c, w, *q): return [['s', flow(q, False, 1), c, w], ['s', flow([(x - w * .1, u + w * .22) for x, u in q], False, 1), '#55ffffff', n1(w * .28)]]
def centered(x, up, size, room, c, s): size = min(size, room / measure(s)); return text(x - measure(s) * size / 2, up, n1(size), c, s)
def hut(x, w, h, up=10, roof='#b98a4e'): return [S('#7a5a38', 2.4, (x + w * .15, up), (x + w * .15, up + h * .6)), S('#7a5a38', 2.4, (x + w * .85, up), (x + w * .85, up + h * .6)), G(roof, '#8a6232', up + h, up + h * .5, (x - w * .1, up + h * .5), (x + w * .5, up + h), (x + w * 1.1, up + h * .5))]
def lighthouse(x, up, h, w=24, bands=None, c=('#ffffff', '#c9d2d8'), cap='#c5303c'):
    p = lambda a, b: (x + (a - .5) * w * (1 - b * .42), up + h * b); o = [H(c[0], c[1], x - w / 2, x + w / 2, p(0, 0), p(0, .8), p(1, .8), p(1, 0))]
    for i in range(bands and 3 or 0): o += [H(bands[0], bands[1], x - w / 2, x + w / 2, p(0, .1 + i * .25), p(0, .22 + i * .25), p(1, .22 + i * .25), p(1, .1 + i * .25))]
    return o + [R_('#38444e', x - w * .42, x + w * .42, up + h * .8, up + h * .825), RG('#ffe9a8', '#e0b84c', x - w * .22, x + w * .22, up + h * .825, up + h * .91), P(cap, (x - w * .3, up + h * .91), (x, up + h), (x + w * .3, up + h * .91))]

def striped(cs, w, *q):
    """A water slide in rings of two colors."""
    o = [['s', flow(q, False, 1), cs[0], w]]; pts = []
    for i in range(len(q) - 1):
        n_ = max(2, int(math.hypot(q[i + 1][0] - q[i][0], q[i + 1][1] - q[i][1]) / (w * .95))); a, b_, c, d = q[max(0, i - 1)], q[i], q[i + 1], q[min(len(q) - 1, i + 2)]
        for k in range(n_):
            t = k / n_; f = lambda j: .5 * (2 * b_[j] + (c[j] - a[j]) * t + (2 * a[j] - 5 * b_[j] + 4 * c[j] - d[j]) * t * t + (3 * b_[j] - a[j] - 3 * c[j] + d[j]) * t ** 3); pts.append((f(0), f(1)))
    for u, v in list(zip(pts, pts[1:]))[::2]: o += [['s', path([u, v], False), cs[1], w]]
    return o + [['s', flow([(x - w * .1, u + w * .25) for x, u in q], False, 1), '#4dffffff', n1(w * .2)]]
def cococay():
    """Royal Caribbean's island: Daredevil's Peak in orange and red slats with the dark red slide round it, the ringed slides of Thrill Waterpark, the balloon and the sign."""
    o = land('#6fae62', '#3f8a52', (0, 44), (160, 60), (400, 48), (700, 64), (1000, 46)) + [x for i in range(12) for x in palm(284 + i * 64, 24, 52 + i * 29 % 22, (6, -6)[i % 2], ('#2f8f50', '#4aa862'))] + sand(16)
    x = 330; red, deep = '#b3162c', '#7d0f22'; turn = [(262, 52), (206, 58), (150, 74), (92, 96)]  # Height, and how far it swings out.
    # What goes round behind the tower.
    o += [['s', flow([(x - r, u - 6), (x, u + 13), (x + r, u - 9)], False, 1), deep, 11] for u, r in turn]
    o += [S('#efe0b8', 4, (x + a, 14), (x + a, 296)) for a in (-40, -4, 40)] + [S('#efe0b8', 1.8, (x - 40, 24 + i * 34), (x + 40, 50 + i * 34)) for i in range(8)]
    for i in range(18):  # Slats, orange below and red above, none as long as the next.
        a = x - 45 + i * 5.1; t = 286 + i * 53 % 25; m = 120 + i * 71 % 66; f = 24 + i * 47 % 60
        o += [G('#e8483f', '#ee6a35', t, m, (a, m), (a, t), (a + 4, t), (a + 4, m)), G('#f07a2c', '#f5a63a', m, f, (a, f), (a, m), (a + 4, m), (a + 4, f))]
    o += [S('#efe0b8', 1.6, (x - 4, 296), (x - 4, 322))]
    for (u, r), (v, r2) in zip(turn, turn[1:] + [(34, 130)]): o += tube_(red, 11, (x + r, u - 9), (x + r * .7, u - 26), (x, u - 36), (x - r2 * .8, v + 10), (x - r2, v - 6))
    o += tube_('#d8c42a', 10, (x + 20, 96), (x + 74, 80), (x + 96, 52), (x + 70, 32), (x + 120, 20)) + tube_('#58b83a', 10, (x + 30, 124), (x + 90, 112), (x + 128, 84), (x + 118, 52), (x + 164, 22))
    # Thrill Waterpark behind it.
    x = 580; o += [*[S('#c9d2d8', 3.4, (x + a, 14), (x + a, 176)) for a in (-34, 0, 34)], *[S('#c9d2d8', 1.6, (x - 34, 24 + i * 38), (x + 34, 52 + i * 38)) for i in range(4)], R_('#8d99a3', x - 42, x + 42, 168, 174), P('#2f86a8', (x - 50, 190), (x - 20, 212), (x + 20, 212), (x + 50, 190)), S('#c9d2d8', 2.4, (x - 38, 172), (x - 38, 192)), S('#c9d2d8', 2.4, (x + 38, 172), (x + 38, 192))]
    o += [S('#c9d2d8', 2.6, (a, 14), (a, u)) for a, u in ((660, 150), (712, 124), (690, 80), (520, 130), (486, 100))]
    o += striped(('#8a3f9c', '#f2d43a'), 17, (x + 30, 176), (x + 86, 172), (x + 134, 146), (x + 120, 112), (x + 70, 104), (x + 62, 74), (x + 112, 54), (x + 180, 40)) + striped(('#2fa04a', '#eef4ea'), 14, (x - 30, 172), (x - 72, 162), (x - 100, 130), (x - 78, 100), (x - 104, 66), (x - 60, 34)) + striped(('#e0457f', '#f7d94a'), 14, (x + 10, 170), (x + 48, 142), (x + 20, 112), (x - 24, 92), (x + 4, 60), (x + 46, 26))
    # Up, Up and Away: stripes, a pale crown and anchor.
    x, u = 850, 252; o += [S('#8d99a3', 1.4, (x, 20), (x - 7, 180)), S('#8d99a3', 1.4, (x + 4, 20), (x + 7, 180)), RG('#59656e', '#2b343c', x - 13, x + 13, 172, 182), *[S('#8d99a3', .8, (x + a, 182), (x + a * 3.4, 206)) for a in (-9, -3, 3, 9)], P('#e8573f', *circle(x, u, 58, 60))]
    for c, r in (('#f2b134', 46), ('#e0457f', 33), ('#2fb3a8', 19), ('#f2d43a', 7)): o += [P(c, *circle(x, u, r, 60))]
    o += [G('#33ffffff', '#33000000', u + 60, u - 60, *circle(x, u, 58, 60)), P('#fff7e8', *circle(x, u + 2, 18)), S('#2f3f7c', 3, (x, u + 12), (x, u - 9)), F('#2f3f7c', 3, (x - 10, u - 2), (x, u - 10), (x + 10, u - 2)), S('#2f3f7c', 2.4, (x - 6, u + 7), (x + 6, u + 7))]
    # The sign at the pier.
    o += [S('#7a5a38', 3, (a, 20), (a, 84)) for a in (24, 84, 144, 204)] + [S('#7a5a38', 3, (14, 82), (232, 82)), fit(18.4, 84, 36, 212, '#8a4a12', 'PERFECT DAY'), fit(16, 86, 36, 212, '#ffb52e', 'PERFECT DAY')]
    return o + palm(930, 12, 136, -14) + palm(980, 12, 104, 10) + hut(760, 60, 48)
def miami():
    """Downtown behind Biscayne Bay, the Freedom Tower and palms."""
    b = [(20, 44, 120), (70, 36, 170), (112, 50, 140), (168, 34, 214), (208, 46, 176), (262, 40, 256), (308, 36, 200), (392, 48, 230), (446, 38, 288), (490, 50, 206), (546, 40, 262), (592, 52, 180), (650, 38, 236), (694, 48, 160), (748, 40, 204), (794, 52, 142), (852, 40, 174), (898, 60, 118)]
    cs = [('#dfe9f0', '#9fb6c6'), ('#a9d3e2', '#5f97b4'), ('#f0ebe2', '#c2b9a8'), ('#c4dbe8', '#7fa3ba')]; g = ['#7f9db0', '#3f7492', '#8a9aa4', '#527f99']
    o = [x for i, (a, w, h) in enumerate(b) for x in block(a, w, h, cs[i % 4], g[i % 4], i % 3 == 1)]
    o += [H('#f2d9a0', '#cfae6c', 344, 388, (344, 0), (344, 130), (352, 130), (352, 178), (380, 178), (380, 130), (388, 130), (388, 0)), P('#d9b56c', (354, 178), (358, 196), (374, 196), (378, 178)), P('#b98a3e', (360, 196), (366, 222), (372, 196)), *[win(348, 386, u, 8, 3.6, 6, '#8a6f3e') for u in range(120, 10, -14)], *[win(355, 379, u, 7, 3.4, 6, '#8a6f3e') for u in (170, 156, 142)]]
    return o + land('#4f9f5c', '#2f7a44', (0, 18), (300, 24), (700, 18), (1000, 24)) + [x for i, h in enumerate((130, 104, 142, 96)) for x in palm((14, 48, 960, 922)[i], 8, h, (8, -8, -8, 10)[i])]
def canaveral():
    """The Exploration Tower like a sail, and a rocket on its pad."""
    o = land('#6fae6a', '#4a8a54', (0, 22), (400, 28), (700, 20), (1000, 26)) + [x for i in range(9) for x in block(560 + i * 42, 36, 40 + (i * 37 % 26), ('#f3efe4', '#cfc4ae'), '#8a9aa4')]
    x = 150; g = G('#f7fafb', '#a9c0cc', 268, 10, (x, 10), (x, 260), (x + 90, 10)); g[1] = 'M %s 220 L %s -40 C %s 0 %s 90 %s 220 Z' % (x, x + 18, x + 66, x + 104, x + 108); o += [g]
    o += [S('#7f9db0', 1.6, (x + 18 - i * 1.4 + 1, 262 - i * 30), (x + 34 + i * 10 - (i * i) * .28, 262 - i * 30)) for i in range(1, 8)] + [R_('#4f8fae', x + 8, x + 60, 12, 80), S('#ffffff', 5, (x - 2, 10), (x + 18, 274)), win(x + 14, x + 56, 70, 9, 6, 10, '#bfe0ec'), win(x + 14, x + 60, 50, 9, 6, 10, '#bfe0ec')]
    x = 430
    o += [R_('#8d99a3', x - 40, x + 60, 10, 22), *[S('#7f8d98', 2.6, (x + a, 22), (x + a, 238)) for a in (34, 52)], *[S('#9fadb7', 1.4, (x + 34, 30 + i * 21), (x + 52, 46 + i * 21)) for i in range(10)], S('#7f8d98', 2, (x + 10, 180), (x + 34, 180)), S('#7f8d98', 2, (x + 10, 120), (x + 34, 120)), S('#59656e', 1.4, (x + 43, 238), (x + 43, 268))]
    o += [H('#ffffff', '#c3ced5', x - 11, x + 11, (x - 11, 24), (x - 11, 206), (x + 11, 206), (x + 11, 24)), R_('#22303b', x - 11, x + 11, 124, 134), H('#ffffff', '#c3ced5', x - 16, x + 16, (x - 11, 204), (x - 16, 214), (x - 16, 242), (x, 270), (x + 16, 242), (x + 16, 214), (x + 11, 204)), *[P('#22303b', (x + a - 5, 24), (x + a, 50), (x + a + 5, 24)) for a in (-10, 10)]]
    return o + palm(60, 10, 120, 10) + palm(300, 10, 92, -8) + palm(930, 10, 126, -10) + palm(520, 10, 80, 8)
def nassau():
    """The Royal Towers on Paradise Island, with their bridge in the sky, and the old harbour light."""
    o = land('#5fae6a', '#3f8a52', (0, 20), (300, 30), (700, 26), (1000, 18)); pk = ('#f0b49a', '#cf8a74')
    for x in (330, 560):
        o += block(x, 110, 196, pk, '#8a5a58') + [P('#e59f86', (x - 6, 196), (x - 6, 204), (x + 116, 204), (x + 116, 196)), *[H(*pk, x + a, x + a + 26, (x + a, 200), (x + a, 236), (x + a + 26, 236), (x + a + 26, 200)) for a in (4, 42, 80)], *[P('#3f8f8a', (x + a - 3, 236), (x + a + 13, 236 + t), (x + a + 29, 236)) for a, t in ((4, 34), (42, 56), (80, 34))], *[win(x + a + 5, x + a + 24, 228, 9, 5, 14, '#8a5a58') for a in (4, 42, 80)]]
    a = G('#f0b49a', '#cf8a74', 204, 120, (440, 120), (440, 204), (560, 204), (560, 120)); a[1] = 'M 440 34 L 560 34 L 560 78 Q 500 36 440 78 Z'; o += [a, win(446, 556, 194, 11, 6, 10, '#8a5a58'), P('#3f8f8a', (474, 195), (500, 230), (526, 195))]
    for x, h in ((230, 130), (286, 110), (680, 130), (736, 108), (790, 90)): o += block(x, 48, h, pk, '#8a5a58', 0) + [P('#3f8f8a', (x - 4, h), (x + 24, h + 20), (x + 52, h))]
    return o + sand(12) + lighthouse(110, 8, 190, 34) + palm(40, 8, 100, 10) + palm(180, 8, 88, -8) + palm(880, 8, 134, -12) + palm(950, 8, 104, 10)
def sthomas():
    """Charlotte Amalie: green hills with white houses and red roofs, Blackbeard's Castle on top."""
    o = land('#7fb98a', '#5f9f74', (0, 150), (180, 210), (380, 262), (560, 214), (760, 286), (1000, 190)) + land('#4f9f5c', '#2f7a44', (0, 96), (200, 150), (420, 122), (600, 158), (820, 128), (1000, 156))
    tops = lambda x: 96 + 40 * math.sin(x / 150)
    for i in range(34):
        x = 18 + (i * 173) % 950; u = 18 + (i * 67) % 112; w = 24 + i * 7 % 12; o += [H('#ffffff', '#d9dfe2', x, x + w, (x, u), (x, u + 16), (x + w, u + 16), (x + w, u)), P(('#d8483a', '#c9543f', '#e07a4a')[i % 3], (x - 3, u + 16), (x + w * .5, u + 27), (x + w + 3, u + 16)), win(x + 4, x + w - 2, u + 11, 7, 3.4, 5, '#6d7f8b')]
    x = 330; o += [H('#cbb28a', '#94794e', x - 22, x + 22, (x - 24, 130), (x - 20, 226), (x + 20, 226), (x + 24, 130)), R_('#b0955f', x - 25, x + 25, 222, 232), *[R_('#b0955f', x - 25 + i * 11, x - 18 + i * 11, 232, 240) for i in range(5)], R_('#4a3a22', x - 4, x + 4, 186, 204), S('#59656e', 1.6, (x, 240), (x, 276)), P('#d8283a', (x, 276), (x + 24, 270), (x, 262))]
    return o + sand(8) + palm(50, 6, 112, 10) + palm(944, 6, 118, -10)
def sanjuan():
    """El Morro: old walls, a sentry box and the three flags."""
    o = land('#6fae6a', '#4f8f5a', (0, 90), (300, 120), (600, 106), (1000, 84))
    o += [G('#d9c49a', '#a68a5c', 176, 0, (40, 0), (70, 120), (330, 120), (344, 168), (700, 168), (716, 110), (930, 110), (960, 0)), G('#cbb283', '#94784c', 90, 0, (0, 0), (14, 74), (420, 74), (440, 0)), G('#cbb283', '#94784c', 84, 0, (560, 0), (580, 66), (1000, 66), (1000, 0))]
    o += [R_('#b89d6c', a, a + 14, u, u + 9) for u, x0, x1 in ((168, 346, 690), (120, 74, 320), (110, 722, 920)) for a in range(x0, x1, 24)] + [win(370, 690, 146, 40, 14, 20, '#5a4629'), win(100, 320, 100, 44, 12, 14, '#5a4629')] + [S('#b89d6c', 1, (60, u), (930, u)) for u in (30, 52, 92)]
    for x, u in ((60, 120), (706, 168)): o += [H('#e6d3ab', '#b0955f', x - 15, x + 15, (x - 12, u - 26), (x - 15, u), (x - 15, u + 42), (x + 15, u + 42), (x + 15, u), (x + 12, u - 26)), P('#cbb283', (x - 19, u + 42), (x - 10, u + 58), (x, u + 66), (x + 10, u + 58), (x + 19, u + 42)), R_('#4a3a22', x - 3, x + 3, u + 14, u + 30), S('#8a6f3e', 1.4, (x, u + 66), (x, u + 76))]
    o += lighthouse(520, 170, 100, 34, None, ('#c9cdd0', '#8f979c'), '#3a4650')
    for x, k in ((400, 0), (440, 1), (480, 2)):
        o += [S('#dfe5e8', 2, (x, 170), (x, 262))]; f = lambda c, a, b: R_(c, x + 1, x + 34, a, b)
        o += [f('#c5303c', 238, 260), *[f('#ffffff', 240 + i * 6, 243 + i * 6) for i in range(3)], P('#2f56ab', (x + 1, 238), (x + 1, 260), (x + 15, 249))] if k == 1 else [f('#c5303c', 238, 260), *[f('#ffffff', 240 + i * 6, 243 + i * 6) for i in range(3)], R_('#2f3f7c', x + 1, x + 15, 248, 260)] if k == 0 else [f('#f7f8f8', 238, 260), S('#b3202c', 2, (x + 3, 240), (x + 32, 258)), S('#b3202c', 2, (x + 3, 258), (x + 32, 240))]
    return o + palm(860, 100, 84, 8) + palm(900, 100, 70, -8)
def maarten():
    """Sint Maarten: a jet right over the beach at Maho."""
    o = land('#8cc09a', '#6fa884', (0, 120), (200, 176), (420, 140), (700, 196), (1000, 130)) + land('#4f9f5c', '#2f7a44', (0, 70), (240, 104), (500, 74), (760, 112), (1000, 76)) + sand(20)
    for x, w, h in ((40, 60, 84), (106, 50, 110), (820, 70, 96), (896, 54, 74)): o += block(x, w, h, ('#ffffff', '#cfd8dd'), '#6d93a8')
    # The jet, wheels down.
    o += [['g', flow([(300, 224), (330, 238), (420, 244), (640, 246), (716, 252), (716, 244), (650, 222), (420, 212), (330, 212)], True, .7), '#ffffff', '#b9c6ce', -16, 20], P('#2f6fd0', (640, 244), (690, 300), (716, 300), (704, 246)), P('#d9e0e4', (650, 240), (720, 262), (738, 262), (700, 236)), win(360, 640, 236, 9, 4.4, 5, '#44586a'), P('#33485a', (312, 230), (326, 238), (340, 238), (338, 230)), P('#c3ced5', (440, 222), (540, 196), (574, 196), (520, 226)), H('#dfe6ea', '#8d9ba6', 446, 500, (446, 196), (450, 210), (498, 210), (500, 200), (490, 194)), P('#33485a', *circle(449, 202, 4, 7))]
    o += [w for x in (344, 506, 530) for w in (S('#7f8d98', 2, (x, 214), (x, 200)), P('#22303b', *circle(x, 197, 5)))]
    for i, x in enumerate((200, 222, 250, 600, 622, 660, 690)): o += [P(('#d8483a', '#2f6fd0', '#f0b51f', '#2f9f5c')[i % 4], (x - 4, 20), (x - 3, 34), (x + 3, 34), (x + 4, 20)), P('#8a5a3a', *circle(x, 38, 4)), S('#8a5a3a', 1.8, (x - 3, 33), (x - 8, 44)), S('#8a5a3a', 1.8, (x + 3, 33), (x + 8, 44))]
    return o + palm(20, 16, 124, 8) + palm(970, 16, 130, -10)
def costamaya():
    """The Mayan pyramid that the cruise ships' trips from here go to."""
    o = land('#5fae6a', '#3f8a52', (0, 40), (300, 56), (700, 48), (1000, 40)) + sand(16)
    x = 500
    for i in range(7): w = 190 - i * 23; u = 20 + i * 27; o += [G('#dccb9f', '#a98f5c', u + 27, u, (x - w, u), (x - w + 9, u + 27), (x + w - 9, u + 27), (x + w, u)), S('#f0e3bf', 1.8, (x - w + 9, u + 27), (x + w - 9, u + 27)), S('#94794a', 1, (x - w + 4, u + 13), (x + w - 4, u + 13))]
    o += [G('#efe2bd', '#b89d68', 210, 20, (x - 40, 20), (x - 24, 209), (x + 24, 209), (x + 40, 20)), *[S('#94794a', 1.2, (x - 39 + i * .8, 28 + i * 9), (x + 39 - i * .8, 28 + i * 9)) for i in range(20)], G('#e6d6ac', '#b0945c', 254, 209, (x - 40, 209), (x - 38, 246), (x + 38, 246), (x + 40, 209)), R_('#4a3a22', x - 7, x + 7, 211, 238), R_('#efe2bd', x - 44, x + 44, 244, 252)]
    o += hut(150, 90, 92, 12) + hut(256, 60, 64, 12) + hut(746, 96, 96, 12) + hut(690, 40, 50, 12)
    return o + palm(60, 12, 140, 14) + palm(112, 12, 104, -10) + palm(880, 12, 120, 10) + palm(950, 12, 136, -10)
def cozumel():
    """The white lighthouse at Punta Sur, a parasail and the divers' flag."""
    o = land('#5fae6a', '#3f8a52', (0, 40), (300, 54), (700, 48), (1000, 40)) + sand(16)
    o += lighthouse(300, 12, 270, 58, None, ('#ffffff', '#c3ced5'), '#d9e0e4') + [R_('#7fa3b4', 295, 305, u, u + 12) for u in (60, 110, 160)] + [H('#ffffff', '#d3dce1', 330, 430, (330, 12), (330, 56), (430, 56), (430, 12)), P('#d8745a', (324, 56), (380, 78), (436, 56)), win(342, 426, 44, 18, 9, 12, '#7fa3b4')]
    x = 640; cs = ('#e8452f', '#f0b51f', '#2f9fd0', '#6fc04a', '#e8452f', '#f0b51f')
    for i, c in enumerate(cs): t0, t1 = math.pi * (1 - i / 6), math.pi * (1 - (i + 1) / 6); o += [P(c, (x, 226), *[(x + 82 * math.cos(t0 + (t1 - t0) * k / 4), 236 + 70 * math.sin(t0 + (t1 - t0) * k / 4)) for k in range(5)])]
    o += [P('#44101c26', (x - 82, 236), (x, 224), (x + 82, 236), (x + 40, 246), (x, 248), (x - 40, 246)), *[S('#e8eef1', 1, (x + a, 236), (x + 2, 172)) for a in (-80, -40, 0, 40, 80)], P('#d8483a', (x - 5, 150), (x - 6, 168), (x + 8, 168), (x + 7, 150)), P('#8a5a3a', *circle(x + 1, 174, 6)), S('#33485a', 3, (x - 2, 150), (x - 10, 136)), S('#33485a', 3, (x + 4, 150), (x - 2, 134)), S('#e8eef1', 1.1, (x + 2, 156), (985, 0))]
    o += hut(500, 90, 84, 12) + hut(740, 80, 74, 12) + [S('#dfe5e8', 2.6, (880, 12), (880, 214)), R_('#d8283a', 882, 950, 164, 212), P('#ffffff', (882, 212), (896, 212), (950, 174), (950, 164), (936, 164), (882, 202))]
    return o + palm(60, 12, 140, 14) + palm(130, 12, 104, -10) + palm(860, 12, 100, 10) + palm(960, 12, 124, -10)
def cayman():
    """Seven Mile Beach, and the green turtle of the islands."""
    o = land('#5fae6a', '#3f8a52', (0, 44), (300, 60), (700, 52), (1000, 44))
    for x, w, h in ((30, 76, 96), (118, 66, 128), (730, 70, 110), (810, 80, 140), (900, 70, 90)): o += block(x, w, h, ('#fff3df', '#d9c4a0'), '#7fa3b4') + [P('#d8745a', (x - 4, h), (x + w * .5, h + 16), (x + w + 4, h))]
    o += sand(18); x, u = 500, 104; skin, dark = '#8fbd66', '#6f9f4e'
    leg = lambda c, *q: ['p', flow([(x + a, v) for a, v in q], True, .9), c]
    o += [leg(dark, (96, 60), (150, 30), (196, 12), (170, 10), (110, 22)), leg(skin, (-112, 70), (-150, 120), (-186, 150), (-224, 150), (-236, 126), (-216, 108), (-180, 96), (-150, 60), (-110, 44)), P('#22303b', *circle(x - 208, 134, 5)), S('#5f8f42', 2.4, (x - 234, 122), (x - 212, 118))]
    top = [(x - 140, 52), (x - 128, 120, x - 80, 172), (x - 40, 212, x + 20, 206), (x + 90, 198, x + 128, 120), (x + 146, 84, x + 152, 44)]
    o += [G('#b08a4e', '#6d5228', 206, 44, *top)] + [P('#c9a463', *[(x + a + r * math.cos(t), v + r * .82 * math.sin(t)) for t in [k * 1.047 for k in range(6)]]) for a, v, r in ((0, 164, 32), (-62, 134, 30), (64, 130, 30), (0, 102, 32), (-86, 82, 22), (92, 76, 24), (-44, 70, 16), (46, 68, 16))]
    o += [G('#e0c78a', '#b8995a', 58, 34, (x - 144, 56), (x - 130, 36), (x + 140, 34), (x + 156, 50)), leg(skin, (-90, 54), (-130, 26), (-176, 10), (-120, 8), (-60, 20), (-46, 46)), leg(skin, (70, 46), (96, 16), (138, 6), (90, 4), (50, 14), (40, 40))]
    return o + palm(16, 14, 140, 10) + palm(206, 14, 96, -10) + palm(700, 14, 104, 10) + palm(976, 14, 136, -10)
def juneau():
    """Steep green mountains with snow, and the red cable car up Mount Roberts."""
    o = land('#dfe9f0', '#8fa9ba', (0, 190), (120, 268), (260, 214), (420, 312), (560, 236), (740, 300), (880, 230), (1000, 262)) + land('#6f9f86', '#3f6f5a', (0, 120), (160, 180), (330, 142), (520, 200), (700, 156), (860, 190), (1000, 140)) + firs(0, 1000, 60, 72, 26) + land('#3f7a56', '#24513a', (0, 60), (250, 82), (500, 66), (750, 86), (1000, 60))
    for i, x in enumerate(range(150, 860, 62)): h = 34 + i * 17 % 20; o += [H('#e9d9b8', '#bfa980', x, x + 52, (x, 0), (x, h), (x + 52, h), (x + 52, 0)) if i % 3 else H('#c9543f', '#93382a', x, x + 52, (x, 0), (x, h), (x + 52, h), (x + 52, 0)), P('#59656e', (x - 3, h), (x + 26, h + 14), (x + 55, h)), win(x + 6, x + 50, h - 8, 12, 7, 10, '#54666f')]
    o += [S('#39454f', 1.8, (60, 30), (640, 262)), S('#39454f', 1.8, (60, 36), (640, 268)), *[w for x, u in ((250, 109), (520, 217)) for w in (S('#39454f', 2.4, (x, u + 2), (x, u - 14)), G('#e8452f', '#a8261c', u - 12, u - 48, (x - 28, u - 14), (x - 32, u - 46), (x + 32, u - 46), (x + 28, u - 14)), win(x - 25, x + 26, u - 20, 13, 10, 13, '#dfeef4'))]]
    return o + [G('#8d9ba6', '#59656e', 70, 0, (40, 0), (44, 60), (84, 60), (88, 0)), S('#8d9ba6', 5, (640, 200), (640, 272)), S('#8d9ba6', 4, (628, 268), (652, 268))]
def seattle():
    """The Space Needle, with Mount Rainier behind."""
    o = [['g', flow([(480, 0), (600, 120), (700, 226), (748, 262), (800, 266), (850, 228), (960, 110), (1060, 0)], False, .5) + ' Z', '#eef4f8', '#8fa9bd', -36, 220]] + land('#7fa394', '#4f7a68', (0, 60), (260, 84), (560, 62), (1000, 80))
    b = [(20, 46, 110), (74, 40, 150), (330, 44, 146), (380, 40, 196), (426, 50, 168), (482, 38, 236), (526, 50, 150), (584, 44, 186), (636, 52, 128), (700, 44, 110), (752, 54, 88), (820, 48, 104), (880, 60, 76)]
    o += [x for i, (a, w, h) in enumerate(b) for x in block(a, w, h, [('#c9d8e2', '#8aa3b4'), ('#6f8fa6', '#46647a'), ('#dfe3e4', '#aab3b8')][i % 3], ['#7f9db0', '#a9c4d6', '#7f8d98'][i % 3], i % 4 == 1)]
    x = 210; o += [['s', flow([(x - 46, 0), (x - 12, 120), (x - 18, 232)], False, .9), '#f4f7f8', 8], ['s', flow([(x + 46, 0), (x + 12, 120), (x + 18, 232)], False, .9), '#d3dce1', 8], R_('#c3ced5', x - 5, x + 5, 0, 236), R_('#e6ecef', x - 24, x + 24, 60, 68), G('#ffffff', '#b9c6ce', 262, 232, (x - 24, 232), (x - 64, 246), (x - 60, 252), (x + 60, 252), (x + 64, 246), (x + 24, 232)), R_('#38505f', x - 48, x + 48, 252, 261), P('#f4f7f8', (x - 54, 261), (x - 20, 274), (x + 20, 274), (x + 54, 261)), P('#dfe6ea', (x - 5, 274), (x, 322), (x + 5, 274))]
    return o + firs(0, 150, 0, 60, 6) + firs(700, 1000, 0, 56, 9)
def newyork():
    """The Statue of Liberty in front of Manhattan."""
    b = [(330, 40, 130), (376, 36, 176), (418, 44, 210), (468, 38, 160), (512, 40, 236), (560, 36, 188), (690, 40, 210), (736, 44, 166), (786, 38, 194), (830, 50, 140), (886, 44, 120), (936, 50, 92)]
    o = [x for i, (a, w, h) in enumerate(b) for x in block(a, w, h, [('#d9cdb8', '#a99a80'), ('#a9c0ce', '#6f8ea2'), ('#c3ccd2', '#8a979f')][i % 3], ['#8a7d66', '#dcebf2', '#6d7d88'][i % 3], i % 3 == 2)]
    x = 610; o += [H('#e3e6e6', '#a3adb2', x, x + 64, (x, 0), (x, 150), (x + 8, 150), (x + 8, 214), (x + 16, 214), (x + 16, 250), (x + 26, 264), (x + 38, 264), (x + 48, 250), (x + 48, 214), (x + 56, 214), (x + 56, 150), (x + 64, 150), (x + 64, 0)), S('#8a979f', 3, (x + 32, 264), (x + 32, 316)), *[win(x + 18, x + 48, u, 8, 3.4, 8, '#6d7d88') for u in range(240, 20, -15)]]
    c, d, e = '#7fc4ac', '#4f9682', '#a9dcc8'; x = 170
    o += [G('#d9cdb0', '#a8976f', 110, 0, (x - 70, 0), (x - 62, 34), (x - 40, 34), (x - 32, 108), (x + 32, 108), (x + 40, 34), (x + 62, 34), (x + 70, 0)), win(x - 26, x + 28, 96, 13, 8, 14, '#6d5f3e'), H(c, d, x - 28, x + 30, (x - 28, 108), (x - 20, 180), (x - 18, 226), (x + 14, 228), (x + 24, 180), (x + 30, 108)), *[S(d, 1.6, (x - 18 + i * 11, 112), (x - 12 + i * 6, 200)) for i in range(5)], S(c, 10, (x + 12, 218), (x + 26, 262)), S(e, 3, (x + 9, 222), (x + 23, 262)), P(d, (x + 18, 266), (x + 36, 266), (x + 32, 276), (x + 22, 276)), G('#ffe07a', '#f0a51f', 300, 276, (x + 21, 276), (x + 18, 288), (x + 30, 304), (x + 35, 286), (x + 33, 276))]
    return o + [P(c, *circle(x - 2, 240, 12, 14)), *[P(c, (x - 2 + 10 * math.cos(t - .1), 246 + 9 * math.sin(t - .1)), (x - 2 + 32 * math.cos(t), 246 + 26 * math.sin(t)), (x - 2 + 10 * math.cos(t + .1), 246 + 9 * math.sin(t + .1))) for t in [math.pi * (.08 + i * .14) for i in range(7)]], S(d, 2.4, (x - 14, 247), (x + 10, 247)), P(d, (x - 34, 176), (x - 28, 206), (x - 14, 202), (x - 18, 172))] + firs(40, 100, 0, 34, 4)
def celebration():
    """Carnival's Celebration Key: the sandcastle ten stories high, with its slides."""
    o = land('#5fae6a', '#3f8a52', (0, 40), (300, 52), (700, 48), (1000, 40)) + sand(16); a, b, ln = '#f2d79a', '#cfa75e', '#b98f49'
    def turret(x, w, h, up=16, flag='#d8483a'):
        k = [H(a, b, x - w / 2, x + w / 2, (x - w * .56, up), (x - w / 2, up + h), (x + w / 2, up + h), (x + w * .56, up)), R_(a, x - w * .6, x + w * .6, up + h, up + h + 8)] + [R_(b, x - w * .6 + i * w * .26, x - w * .6 + i * w * .26 + w * .15, up + h + 8, up + h + 16) for i in range(5)]
        return k + [S(ln, 1, (x - w * .52, up + h * v), (x + w * .52, up + h * v)) for v in (.25, .5, .75)] + [R_('#7a5a2c', x - 4, x + 4, up + h * .56, up + h * .72), S('#59656e', 1.6, (x, up + h + 14), (x, up + h + 46)), P(flag, (x, up + h + 46), (x + 22, up + h + 39), (x, up + h + 31))]
    o += turret(500, 96, 226) + turret(410, 62, 158, 16, '#2f6fd0') + turret(592, 62, 168, 16, '#f0b51f') + turret(340, 50, 104) + turret(664, 50, 112, 16, '#2f9f5c')
    o += [R_(a, 330, 676, 16, 84), *[R_(b, 334 + i * 20, 344 + i * 20, 84, 92) for i in range(17)], P('#7a5a2c', (478, 16), (478, 56), (500, 74), (522, 56), (522, 16))]
    o += tube_('#2f9fd0', 9, (610, 178), (700, 176), (740, 130), (690, 104), (740, 66), (800, 22)) + tube_('#e8452f', 9, (394, 168), (300, 166), (262, 122), (310, 92), (256, 58), (200, 22))
    return o + palm(60, 12, 140, 12) + palm(130, 12, 104, -10) + palm(870, 12, 126, 10) + palm(946, 12, 140, -12) + hut(150, 50, 42, 12)
def keywest():
    """The buoy at the southernmost point."""
    o = land('#5fae6a', '#3f8a52', (0, 38), (300, 46), (700, 42), (1000, 38))
    for i, x in enumerate((30, 110, 670, 760, 850)): h = 70 + i * 23 % 26; o += block(x, 70, h, [('#fdf3d8', '#e0cda0'), ('#d3ecf0', '#9fcad3'), ('#f7d3d0', '#dba39f')][i % 3], '#6d8794', 0, 14) + [P('#8d99a3', (x - 5, h), (x + 35, h + 28), (x + 75, h))]
    x = 470; o += [R_('#b9c2c8', x - 130, x + 130, 0, 16)]; r = lambda c, u, h, w0, w1: H(c, '#33000000' if c == 0 else c, x - w0, x + w0, (x - w0, u), (x - w1, u + h), (x + w1, u + h), (x + w0, u))
    q = [('#c5303c', 16, 40, 86, 86), ('#23282e', 56, 34, 86, 86), ('#f0c02a', 90, 66, 86, 86), ('#23282e', 156, 26, 86, 80), ('#c5303c', 182, 46, 80, 34), ('#c5303c', 228, 22, 34, 30)]
    o += [r(*v) for v in q] + [H('#44ffffff', '#00ffffff', x - 86, x - 20, (x - 86, 16), (x - 86, 156), (x - 34, 228), (x - 20, 228), (x - 20, 16)), H('#00000000', '#44000000', x + 10, x + 86, (x + 10, 16), (x + 10, 228), (x + 34, 228), (x + 86, 156), (x + 86, 16)), P('#c5303c', (x - 8, 250), (x, 268), (x + 8, 250))]
    o += [centered(x, 133, 22, 140, '#23282e', '90 MILES'), centered(x, 107, 22, 130, '#23282e', 'TO CUBA'), centered(x, 164, 15, 138, '#ffffff', 'THE CONCH REPUBLIC'), centered(x, 67, 15, 150, '#ffffff', 'SOUTHERNMOST POINT'), centered(x, 30, 19, 130, '#ffffff', 'KEY WEST, FL')]
    return o + palm(250, 12, 140, 12) + palm(310, 12, 104, -10) + palm(620, 12, 126, -10) + palm(960, 12, 140, -10)
# ---------------------------------------------------------------- Parts for the others
GREEN, GREEN2, SEAHILL = ('#5fae6a', '#3f8a52'), ('#4f9f5c', '#2f7a44'), ('#8cc09a', '#6fa884')
CITY = [('#dfe9f0', '#9fb6c6'), ('#a9d3e2', '#5f97b4'), ('#f0ebe2', '#c2b9a8'), ('#c4dbe8', '#7fa3ba')]; GLASS = ['#7f9db0', '#3f7492', '#8a9aa4', '#527f99']
def skyline(x0, x1, lo, hi, seed=1, w=40, cs=CITY):
    """High rises, all a little different."""
    o, x, i = [], x0, seed
    while x < x1: b = w * (.8 + (i * 37 % 10) * .05); o += block(round(x), round(b), lo + (hi - lo) * (i * 61 % 17) / 16, cs[i % len(cs)], GLASS[i % 4], i % 3, 9); x += b + 6 + i * 7 % 9; i += 1
    return o
def houses(x0, x1, up=0, h=34, w=40, cs=('#fdf3d8', '#d3ecf0', '#f7d3d0', '#dcefd0', '#f9e0b8'), roof=('#d8745a', '#8d99a3', '#c9543f')):
    """A row of small houses in many colors."""
    o, x, i = [], x0, 0
    while x + w <= x1 + 1: k = h * (.8 + (i * 31 % 9) * .06); c = cs[i % len(cs)]; o += [H(c, mixed(c), x, x + w - 3, (x, up), (x, up + k), (x + w - 3, up + k), (x + w - 3, up)), P(roof[i * 5 % len(roof)], (x - 2, up + k), (x + w / 2 - 1, up + k + w * .28), (x + w - 1, up + k)), win(x + 5, x + w - 6, up + k - 7, 10, 5.4, 8, '#5f7684')]; x += w; i += 1
    return o
def mixed(c, d='#5a6a78', t=.22): a, b = [[int(q[j:j + 2], 16) for j in (1, 3, 5)] for q in (c, d)]; return '#%02x%02x%02x' % tuple(int(u + (v - u) * t) for u, v in zip(a, b))
def cables(x0, x1, up, towers, h, c='#e9eef1', wire='#c3ced5', fan=9, piers=70):
    """A bridge hung from towers by straight cables."""
    o = [R_(mixed(c, t=.4), x, x + 8, 0, up) for x in range(int(x0) + 20, int(x1), piers)] + [R_('#8d99a3', x0, x1, up, up + 7), S('#dfe5e8', 1.4, (x0, up + 8), (x1, up + 8))]
    for t in towers: r = min(abs(t - u) for u in list(towers) + [x0 - 60, x1 + 60] if u != t) * (.5 if len(towers) > 1 else .8); o += [S(wire, 1.2, (t, up + h * (1 - i * .07)), (t + d * r * (1 - i / (fan + 1)), up + 7)) for i in range(fan) for d in (-1, 1)] + [G(c, mixed(c), up + h, 0, (t - 11, 0), (t - 3, up + h), (t + 3, up + h), (t + 11, 0))]
    return o
def hung(x0, x1, up, a, b, h, c='#c8452f', end=.28):
    """A suspension bridge with two towers, a and b."""
    sag = lambda x, p, q, lo, hi: lo + (hi - lo) * ((2 * (x - p) / (q - p) - 1) ** 2); o = [R_(mixed(c, t=.1), x0, x1, up, up + 8), S(mixed(c, '#ffffff', .3), 1.4, (x0, up + 8.4), (x1, up + 8.4))]
    curve = lambda p, q, lo: [(p + (q - p) * i / 16, sag(p + (q - p) * i / 16, p, q, lo, up + h)) for i in range(17)]
    side = lambda t, e: [(t + (e - t) * i / 8, up + 8 + (h - 8) * (1 - i / 8) ** 1.7) for i in range(9)]
    for q in (curve(a, b, up + 14), side(a, x0), side(b, x1)): o += [S(c, 3, *q), *[S(c, 1, (x, u), (x, up + 6)) for x, u in q[1:-1]]]
    for t in (a, b): o += [R_(mixed(c, t=.45), t - 16, t + 16, 0, 14)] + [H(c, mixed(c), t + d - 4, t + d + 4, (t + d - 5, 8), (t + d - 3.4, up + h + 4), (t + d + 3.4, up + h + 4), (t + d + 5, 8)) for d in (-9, 9)] + [R_(c, t - 9, t + 9, up + h * k, up + h * k + 7) for k in (.3, .62, .95)]
    return o
def ferris(x, r, base=10, cs=('#d8483a', '#f0b51f', '#2f8fd0', '#2f9f5c'), c='#eef2f4'):
    y = base + r + 12; o = [S('#8d99a3', 4, (x - r * .5, base), (x, y)), S('#8d99a3', 4, (x + r * .5, base), (x, y)), *[S(c, 1.4, (x, y), (x + r * math.cos(t), y + r * math.sin(t))) for t in [i * math.pi / 8 for i in range(16)]], F(c, 4, *[(x + r * math.cos(i * math.pi / 12), y + r * math.sin(i * math.pi / 12)) for i in range(25)]), F(c, 1.6, *[(x + r * .82 * math.cos(i * math.pi / 12), y + r * .82 * math.sin(i * math.pi / 12)) for i in range(25)])]
    return o + [w for i in range(16) for w in [P(cs[i % len(cs)], (x + r * math.cos(i * math.pi / 8) - 7, y + r * math.sin(i * math.pi / 8) - 9), (x + r * math.cos(i * math.pi / 8) - 6, y + r * math.sin(i * math.pi / 8) + 1), (x + r * math.cos(i * math.pi / 8) + 6, y + r * math.sin(i * math.pi / 8) + 1), (x + r * math.cos(i * math.pi / 8) + 7, y + r * math.sin(i * math.pi / 8) - 9))]] + [P('#59656e', *circle(x, y, 6))]
def steeple(x, up, w, h, c='#ffffff', roof='#5f6f7c', cross=1):
    o = [H(c, mixed(c), x - w / 2, x + w / 2, (x - w / 2, up), (x - w / 2, up + h * .6), (x + w / 2, up + h * .6), (x + w / 2, up)), P(roof, (x - w * .58, up + h * .6), (x, up + h), (x + w * .58, up + h * .6)), RG('#59656e', '#33404a', x - w * .16, x + w * .16, up + h * .38, up + h * .53)]
    return o + ([S(roof, 1.6, (x, up + h - 2), (x, up + h + 14)), S(roof, 1.6, (x - 4, up + h + 8), (x + 4, up + h + 8))] if cross else [])
def dome2(x, up, r, c='#d9a441', drum=0): return [H('#f3ead6', '#cbbd9d', x - r * .86, x + r * .86, (x - r * .86, up), (x - r * .86, up + drum), (x + r * .86, up + drum), (x + r * .86, up))] * (drum > 0) + [H(mixed(c, '#ffffff', .2), mixed(c), x - r, x + r, (x - r, up + drum), (x - r, up + drum + r * .5, x - r * .6, up + drum + r * .85), (x - r * .3, up + drum + r * 1.05, x, up + drum + r * 1.1), (x + r * .3, up + drum + r * 1.05, x + r * .6, up + drum + r * .85), (x + r, up + drum + r * .5, x + r, up + drum)), R_('#f3ead6', x - r * .14, x + r * .14, up + drum + r * 1.05, up + drum + r * 1.4), P(c, (x - r * .2, up + drum + r * 1.4), (x, up + drum + r * 1.75), (x + r * .2, up + drum + r * 1.4))]
def falls(x, w, lo, hi): return [G('#ffffff', '#cfe9f2', hi, lo, (x - w * .4, hi), (x + w * .4, hi), (x + w * .6, lo), (x - w * .6, lo)), *[S('#a9d3e2', 1.2, (x + a * w, hi - 4), (x + a * w * 1.4, lo + 4)) for a in (-.22, .02, .24)], P('#aaffffff', *circle(x, lo + 3, w * 1.1, 8))]
def sail(x, up=2, h=80, c='#ffffff', hull_='#2f5f8f'): return [S('#8a6a48', 1.8, (x, up + 6), (x, up + h)), G(c, mixed(c, t=.15), up + h, up + 10, (x + 2, up + 11), (x + 2, up + h - 2), (x + h * .42, up + 13)), P(mixed(c, t=.08), (x - 2, up + h * .86), (x - h * .3, up + 11), (x - 2, up + 11)), P(hull_, (x - h * .34, up + 8), (x + h * .44, up + 9), (x + h * .34, up), (x - h * .24, up))]
def flag(x, up, h, w, *bands, tall=0): u = tall or w * .62; n_ = len(bands); return [S('#dfe5e8', max(2, w * .03), (x, up), (x, up + h))] + [['p', flow([(x + 1, up + h - 3 - u * i / n_), (x + w * .33, up + h - u * i / n_), (x + w * .66, up + h - 6 - u * i / n_), (x + w, up + h - 2 - u * i / n_)], False, 1) + ' L' + ' L'.join(pt(q) for q in [(x + w, up + h - 2 - u * (i + 1) / n_), (x + w * .66, up + h - 6 - u * (i + 1) / n_), (x + w * .33, up + h - u * (i + 1) / n_), (x + 1, up + h - 3 - u * (i + 1) / n_)]) + ' Z', c] for i, c in enumerate(bands)]
def tail2(x, up, w, c='#33485a'): return [G(mixed(c, '#ffffff', .15), mixed(c, '#000000', .2), up + w * .8, up, (x - w * .1, up), (x - w * .08, up + w * .3, x - w * .16, up + w * .42), (x - w * .36, up + w * .5, x - w * .6, up + w * .8), (x - w * .2, up + w * .78, x, up + w * .62), (x + w * .2, up + w * .78, x + w * .6, up + w * .8), (x + w * .36, up + w * .5, x + w * .16, up + w * .42), (x + w * .08, up + w * .3, x + w * .1, up)), P('#ccffffff', *circle(x, up + 2, w * .4, 6))]
def totem(x, up, h, w=20):
    o = [H('#a8623a', '#6d3a20', x - w / 2, x + w / 2, (x - w / 2, up), (x - w / 2, up + h), (x + w / 2, up + h), (x + w / 2, up))]; k = h / 5
    for i, c in enumerate(('#c5303c', '#2f8f8a', '#f0b51f', '#c5303c', '#2f6f9f')): u = up + i * k; o += [R_(c, x - w * .5, x + w * .5, u + k * .1, u + k * .24), P('#f7f1e0', *circle(x - w * .22, u + k * .62, w * .15)), P('#f7f1e0', *circle(x + w * .22, u + k * .62, w * .15)), P('#1f262c', *circle(x - w * .22, u + k * .62, w * .07)), P('#1f262c', *circle(x + w * .22, u + k * .62, w * .07)), P(c, (x - w * .16, u + k * .5), (x + w * .16, u + k * .5), (x, u + k * .32))]
    return o + [P('#1f262c', (x - w * .4, up + h * .9), (x - w * 2, up + h * .98), (x - w * 1.9, up + h * .84), (x - w * .4, up + h * .78)), P('#1f262c', (x + w * .4, up + h * .9), (x + w * 2, up + h * .98), (x + w * 1.9, up + h * .84), (x + w * .4, up + h * .78)), *[P(c, (x + d * w * .8, up + h * .905), (x + d * w * 1.8, up + h * .945), (x + d * w * 1.75, up + h * .9), (x + d * w * .8, up + h * .86)) for d, c in ((-1, '#c5303c'), (1, '#c5303c'))]]
def warship(x, k=1, no=''):
    """A grey battleship with her guns."""
    p = lambda *q: [(x + a * k, b * k) for a, b in q]
    o = [G('#a9b5bd', '#6d7a84', 36 * k, 0, *p((0, 40), (30, 0), (400, 0), (424, 32), (260, 26), (60, 30))), *[H('#b9c4cb', '#7d8a94', x + a * k, x + b * k, *p((a, 26), (a, h), (b, h), (b, 26))) for a, b, h in ((132, 290, 48), (146, 264, 66), (164, 236, 88), (178, 204, 132), (228, 250, 104))]]
    o += [w for a, d in ((66, -1), (106, -1), (330, 1)) for u in (a,) for w in (G('#c3cdd4', '#7d8a94', 48 * k + (a == 106) * 12 * k, 28 * k, *p((u - 16, 28), (u - 14, 46 + (a == 106) * 12), (u + 14, 46 + (a == 106) * 12), (u + 18, 28))), *[S('#7d8a94', 3 * k, *p((u + d * 12, 40 + i * 3 + (a == 106) * 12), (u + d * 62, 48 + i * 3 + (a == 106) * 12))) for i in (0, 1)])]
    return o + [S('#8d99a3', 2 * k, *p((191, 130), (191, 176))), S('#8d99a3', 1.6 * k, *p((176, 156), (206, 156))), win(x + 140 * k, x + 284 * k, 60 * k, 12 * k, 4 * k, 4 * k, '#4f5d67'), win(x + 168 * k, x + 232 * k, 80 * k, 10 * k, 4 * k, 4 * k, '#4f5d67')] + ([text(x + 34 * k, 13 * k, 20 * k, '#f4f6f7', no)] if no else [])
def flamingo(x, up, h, d=1):
    c, e = '#f08a9f', '#e0607f'; w = h * .3; return [S(e, 2, (x - 3, up), (x - 3, up + h * .5)), S(e, 2, (x + 4, up), (x + 4, up + h * .5)), ['p', flow([(x - w * .7 * d, up + h * .56), (x - w * .1 * d, up + h * .7), (x + w * .5 * d, up + h * .62), (x + w * .1 * d, up + h * .47)], True, 1), c], F(c, h * .055, (x + w * .4 * d, up + h * .6), (x + w * .95 * d, up + h * .68), (x + w * .6 * d, up + h * .82), (x + w * .8 * d, up + h * .96), (x + w * 1.05 * d, up + h * .95)), P('#2b2226', (x + w * 1.0 * d, up + h * .98), (x + w * 1.32 * d, up + h * .86), (x + w * 1.02 * d, up + h * .9))]
def palms(*xs, up=12, h=120): return [w for i, x in enumerate(xs) for w in palm(x, up, h * (.76 + (i * 41 % 7) * .05), (12, -10)[x > 500])]

# ---------------------------------------------------------------- The United States
def lauderdale():
    """Beach towers, yachts and the Hillsboro lighthouse."""
    o = skyline(230, 930, 70, 200, 3, 58) + land(*GREEN2, (0, 22), (500, 26), (1000, 20)) + sand(12)
    x = 120; o += [S('#e9eef1', 4, (x - 44, 10), (x - 8, 214)), S('#e9eef1', 4, (x + 44, 10), (x + 8, 214)), S('#c3ced5', 7, (x, 10), (x, 214)), *[S('#c3ced5', 2, (x - 44 + i * 7, 10 + i * 40), (x + 44 - i * 7, 10 + i * 40)) for i in range(1, 5)], *[S('#c3ced5', 1.4, (x - 44 + i * 7, 10 + i * 40), (x + 37 - i * 7, 50 + i * 40)) for i in range(5)], R_('#22303b', x - 18, x + 18, 212, 218), RG('#ffe9a8', '#e0b84c', x - 11, x + 11, 218, 240), P('#22303b', (x - 15, 240), (x, 258), (x + 15, 240))]
    return o + sail(660, 4, 170, '#ffffff', '#ffffff') + sail(800, 4, 140, '#fdf6e6', '#22406b') + palms(30, 200, 260, 900, 970)
def tampa():
    """The Sunshine Skyway that every ship from here sails under, with its yellow cables."""
    o = land(*SEAHILL, (0, 30), (500, 22), (1000, 32)); o += cables(0, 1000, 96, (330, 670), 214, '#f3ead6', '#f0c02a', 13, 58)
    return o + skyline(60, 200, 40, 92, 5, 30) + land(*GREEN2, (0, 24), (200, 16), (500, 4), (800, 16), (1000, 24)) + palms(24, 70, 930, 980)
def galveston():
    """The Pleasure Pier with its big wheel and coaster."""
    o = houses(20, 300, 8, 40, 46) + houses(740, 990, 8, 40, 46) + sand(16)
    o += [R_('#8a6a48', 250, 820, 34, 42), *[S('#6d5236', 4, (x, 0), (x, 36)) for x in range(260, 820, 26)]] + ferris(400, 118, 42) + [F('#c5303c', 6, (520, 60), (556, 190), (590, 250), (622, 180), (650, 80), (690, 130), (716, 160), (744, 110), (790, 62)), *[S('#b9c4cb', 1.8, (x, 42), (x, u)) for x, u in ((540, 130), (560, 200), (590, 248), (616, 196), (636, 126), (676, 112), (716, 158), (740, 116), (770, 80))]]
    x = 480; o += [H('#f7f1e0', '#cfc4a8', x - 6, x + 60, (x, 42), (x, 80), (x + 56, 80), (x + 56, 42)), P('#2f8fd0', (x - 6, 80), (x + 28, 104), (x + 62, 80))]
    return o + palms(20, 210, 880, 976)
def orleans():
    """The cathedral on Jackson Square, and a paddle steamer."""
    o = skyline(620, 980, 90, 190, 4, 44) + land(*GREEN2, (0, 24), (500, 30), (1000, 22)); x = 330
    o += [H('#f7f3e8', '#cfc8b4', x - 96, x + 96, (x - 96, 10), (x - 96, 112), (x + 96, 112), (x + 96, 10)), P('#f7f3e8', (x - 60, 112), (x, 150), (x + 60, 112))] + steeple(x, 112, 44, 206, '#f7f3e8', '#59656e') + steeple(x - 86, 60, 38, 180, '#f7f3e8', '#59656e') + steeple(x + 86, 60, 38, 180, '#f7f3e8', '#59656e') + [win(x - 90, x + 92, 92, 26, 11, 24, '#6d7f8b'), P('#59656e', *circle(x, 136, 9))]
    x = 640; o += [G('#ffffff', '#cfd8dd', 24, 0, (x, 0), (x - 26, 24), (x + 250, 24), (x + 250, 0)), *[w for i in range(3) for w in (R_('#ffffff', x + i * 14, x + 236 - i * 8, 24 + i * 26, 50 + i * 26), win(x + 6 + i * 14, x + 230 - i * 8, 44 + i * 26, 11, 5, 11, '#5f7684'), S('#c5303c', 2, (x - 8 + i * 14, 50 + i * 26), (x + 242 - i * 8, 50 + i * 26)))], *[w for a in (60, 92) for w in (R_('#2b333b', x + a, x + a + 10, 100, 176), P('#2b333b', (x + a - 5, 176), (x + a - 8, 190), (x + a + 18, 190), (x + a + 15, 176)))], *[S('#c5303c', 4, (x + 264, 34), (x + 264 + 40 * math.cos(i * .785), 34 + 40 * math.sin(i * .785))) for i in range(8)], F('#c5303c', 4, *[(x + 264 + 38 * math.cos(i * .524), 34 + 38 * math.sin(i * .524)) for i in range(13)])]
    return o + firs(100, 220, 8, 60, 4) + palms(40, 560)
def mobile():
    """The battleship USS Alabama, and the tower downtown."""
    o = skyline(40, 420, 70, 150, 2, 42); x = 200; o += block(x, 54, 232, CITY[1], GLASS[1]) + [P('#5f97b4', (x, 232), (x + 27, 270), (x + 54, 232)), S('#8d99a3', 2.4, (x + 27, 268), (x + 27, 306))]
    return o + land(*GREEN2, (0, 24), (500, 12), (1000, 20)) + warship(470, 1.18, '60') + firs(20, 180, 6, 50, 6)
def jacksonville():
    """The blue Main Street Bridge with its two lift towers."""
    o = skyline(40, 960, 90, 210, 7, 50); c = '#2f7fd0'
    for t in (380, 620): o += [H(c, '#1d5796', t - 14, t + 14, (t - 14, 0), (t - 12, 250), (t + 12, 250), (t + 14, 0)), *[S('#8fc0ea', 1.6, (t - 12, 20 + i * 30), (t + 12, 46 + i * 30)) for i in range(7)], R_('#1d5796', t - 18, t + 18, 246, 256)]
    top = lambda x: 84 + 44 * abs(math.sin((x - 80) / 280 * math.pi)); q = [(x, top(x)) for x in range(80, 960, 35)]
    o += [R_(c, 0, 1000, 76, 86), S(c, 4, *q), *[S(c, 2, (x, 84), (x, u)) for x, u in q], *[S(c, 1.6, a, (b[0], 84)) for a, b in zip(q, q[1:])], S(c, 5, (380, 236), (620, 236)), *[R_('#8d99a3', x, x + 16, 0, 78) for x in (90, 230, 760, 900)]]
    return o + palms(20, 50, 950)
def charleston():
    """The Ravenel Bridge with its two diamond towers, and church steeples."""
    o = land(*SEAHILL, (0, 26), (500, 14), (1000, 30)) + cables(180, 1000, 92, (470, 800), 226, '#f2f4f4', '#dfe7eb', 14, 80)
    for t in (470, 800): o += [S('#f7f8f8', 8, (t - 30, 92), (t, 312)), S('#f7f8f8', 8, (t + 30, 92), (t, 312)), S('#e3e8ea', 8, (t - 30, 92), (t - 12, 0)), S('#e3e8ea', 8, (t + 30, 92), (t + 12, 0))]
    return o + houses(10, 330, 8, 52, 40) + steeple(96, 50, 30, 200) + steeple(230, 44, 26, 160, '#f3ead6', '#8a6a48') + palms(28, 360, 950)
def baltimore():
    """The Inner Harbor: the aquarium's glass pyramid, and the USS Constellation."""
    o = skyline(20, 980, 90, 220, 9, 48) + [H('#b9683f', '#8a4527', 60, 92, (56, 0), (62, 214), (88, 214), (94, 0))] + land(*GREEN2, (0, 14), (1000, 14)); x = 700
    o += [H('#d9d4c9', '#a69f90', x - 90, x + 100, (x - 90, 0), (x - 90, 70), (x + 100, 70), (x + 100, 0)), P('#8fc0d8', (x - 80, 70), (x - 10, 170), (x + 40, 70)), P('#5f97b4', (x - 10, 170), (x + 40, 70), (x + 70, 70)), P('#a9d3e2', (x + 20, 70), (x + 70, 128), (x + 104, 70)), *[S('#e9f4f8', 1.2, (x - 80 + i * 14, 70 + i * 20), (x + 40 - i * 10, 70 + i * 20)) for i in range(1, 5)], fit(x - 70, 32, 20, 150, '#2f5f8f', 'AQUARIUM')]
    x = 300; o += [G('#2b333b', '#151a1f', 34, 0, (x - 110, 34), (x - 90, 0), (x + 100, 0), (x + 116, 38)), S('#f4f6f7', 4, (x - 106, 22), (x + 112, 24)), *[w for a, h in ((-66, 190), (0, 214), (62, 176)) for w in (S('#8a6a48', 4, (x + a, 30), (x + a, h)), *[S('#8a6a48', 2.4, (x + a - 30 + i * 6, 70 + i * h * .19), (x + a + 30 - i * 6, 70 + i * h * .19)) for i in range(4)], S('#59656e', .8, (x + a - 26, 32), (x + a, h - 10)), S('#59656e', .8, (x + a + 26, 32), (x + a, h - 10)))], S('#8a6a48', 3, (x - 108, 32), (x - 156, 58))]
    return o
def norfolk():
    """The battleship Wisconsin, moored downtown."""
    return skyline(20, 980, 80, 190, 6, 46) + land(*GREEN2, (0, 16), (1000, 16)) + warship(250, 1.4, '64')
def liberty():
    """Lower Manhattan across the water, One World Trade Center, and the statue from the New Jersey side."""
    b = skyline(30, 640, 110, 230, 11, 40); x = 380; o = b + [H('#cfe2ec', '#7fa3ba', x - 26, x + 26, (x - 26, 0), (x - 26, 40), (x - 15, 284), (x + 15, 284), (x + 26, 40), (x + 26, 0)), P('#eef6fa', (x - 26, 40), (x, 284), (x + 26, 40)), S('#8d99a3', 2.4, (x, 284), (x, 326))]
    q = newyork(); k = next(i for i, s in enumerate(q) if s[0] == 'g' and '#d9cdb0' in s); t = q[k:]; return o + [['clip', path([(660, -10), (660, 330), (1000, 330), (1000, -10)])]] + [moved(s, 640) for s in t] + [['unclip']] + firs(690, 960, 0, 34, 6)
def moved(s, dx):
    """The same step further to the right. For p, s, g, win, only straight steps down."""
    import re
    s = list(s)
    if s[0] in 'psg': s[1] = shifted(s[1], dx)
    elif s[0] == 'h': s[1] = shifted(s[1], dx); s[4] += dx; s[5] += dx
    elif s[0] == 'win': s[1] += dx; s[2] += dx
    return s
def shifted(d, dx):
    out, x = [], True
    for w in d.replace('M', 'M ').replace('L', ' L ').replace('Q', ' Q ').replace('C', ' C ').replace('Z', ' Z').split():
        if w.isalpha(): out.append(w); x = True
        else: out.append(n(float(w) + dx) if x else w); x = not x
    return ' '.join(out)
def brooklyn():
    """The Brooklyn Bridge with its pointed stone arches."""
    o = skyline(20, 420, 110, 240, 13, 38); up = 96; q = lambda a, b, lo, hi: [(a + (b - a) * i / 16, lo + (hi - lo) * (2 * i / 16 - 1) ** 2) for i in range(17)]; half = lambda t, e: [(t + (e - t) * i / 8, up + 8 + 146 * (1 - i / 8) ** 1.6) for i in range(9)]
    o += [R_('#8a7458', 0, 1000, up, up + 9), S('#c9b48f', 1.6, (0, up + 10), (1000, up + 10))]
    for c in (q(300, 760, up + 18, up + 154), half(300, 0), half(760, 1000)): o += [S('#dfe5e8', 2.6, *c), *[S('#cfd8dd', .9, (x, u), (x, up + 8)) for x, u in c]]
    for t in (300, 760):
        o += [S('#cfd8dd', .8, (t, up + 152), (t + d * i * 26, up + 8)) for i in range(1, 7) for d in (-1, 1)] + [G('#c9b48f', '#8f7750', up + 166, 0, (t - 42, 0), (t - 36, up + 158), (t - 42, up + 158), (t - 42, up + 166), (t + 42, up + 166), (t + 42, up + 158), (t + 36, up + 158), (t + 42, 0))]
        o += [P('#6fa3c6', (t + d - 9, up + 9), (t + d - 9, up + 92), (t + d - 7, up + 116, t + d, up + 132), (t + d + 7, up + 116, t + d + 9, up + 92), (t + d + 9, up + 9)) for d in (-16, 16)] + [S('#a68f66', 1, (t - 38, u), (t + 38, u)) for u in (up + 146, 80, 50, 24)]
    return o
def boston():
    """The Zakim Bridge and the Custom House Tower."""
    o = skyline(20, 460, 100, 230, 5, 44); x = 250; o += [H('#e6dcc6', '#b3a585', x - 26, x + 26, (x - 34, 0), (x - 34, 70), (x - 26, 74), (x - 26, 214), (x + 26, 214), (x + 26, 74), (x + 34, 70), (x + 34, 0)), P('#8a9aa4', (x - 28, 214), (x, 286), (x + 28, 214)), P('#22303b', *circle(x, 196, 14)), P('#f7e7b8', *circle(x, 196, 11)), S('#22303b', 1.6, (x, 196), (x, 205)), S('#22303b', 1.6, (x, 196), (x + 6, 193)), *[win(x - 20, x + 22, u, 10, 5, 9, '#7a7058') for u in range(172, 20, -16)]]
    o += cables(460, 1000, 70, (620, 850), 200, '#f2f4f4', '#ffffff', 12, 90)
    for t in (620, 850): o += [S('#e9ecec', 8, (t - 26, 0), (t, 214)), S('#e9ecec', 8, (t + 26, 0), (t, 214)), P('#d9d4c9', (t - 5, 212), (t, 282), (t + 5, 212)), R_('#d9d4c9', t - 6, t + 6, 206, 230)]
    return o
def portland():
    """Portland Head Light on its rocks."""
    o = land(*SEAHILL, (0, 40), (400, 54), (1000, 36)) + firs(20, 330, 30, 60, 10) + [G('#a89f92', '#6d655a', 96, 0, (240, 0), (290, 44), (360, 60), (430, 88), (760, 92), (850, 70), (930, 40), (980, 0)), *[S('#857b6d', 2, (a, 6), (b, u)) for a, b, u in ((330, 380, 54), (460, 490, 80), (600, 620, 84), (740, 760, 80), (850, 830, 58))], G(*GREEN, 100, 78, (420, 84), (560, 96), (760, 92), (770, 84))]
    return o + lighthouse(520, 90, 218, 50, None, ('#ffffff', '#c9d2d8'), '#22303b') + houses(560, 760, 90, 46, 66, ('#ffffff',), ('#b8433a',)) + firs(850, 990, 6, 50, 5)
def barharbor():
    """Cadillac Mountain, lobster boats and buoys."""
    o = land('#8fa9ba', '#6f8c9c', (0, 120), (240, 220), (480, 176), (720, 262), (1000, 150)) + land('#5f9474', '#3f6f5a', (0, 80), (260, 140), (520, 104), (780, 156), (1000, 90)) + firs(0, 1000, 34, 70, 30) + houses(140, 480, 6, 44, 48, ('#ffffff', '#c9543f', '#d9e3e8'), ('#59656e',)) + steeple(520, 6, 34, 190)
    x = 640; o += [G('#ffffff', '#cfd8dd', 34, 0, (x, 34), (x + 24, 0), (x + 196, 0), (x + 200, 22)), S('#c5303c', 4, (x + 6, 27), (x + 199, 17)), RG('#ffffff', '#d9e0e4', x + 44, x + 104, 26, 72), R_('#c5303c', x + 36, x + 114, 72, 78), win(x + 50, x + 100, 66, 18, 13, 16, '#44586a'), S('#8d99a3', 2, (x + 84, 78), (x + 84, 128))]
    return o + [w for a in range(4) for w in (R_('#c98a3c', 870 + a % 2 * 40, 904 + a % 2 * 40, a // 2 * 24, 21 + a // 2 * 24), win(872 + a % 2 * 40, 904 + a % 2 * 40, 18 + a // 2 * 24, 8, 5, 14, '#6d4a1e'))]
def newport():
    """The Pell Bridge and the sailing yachts."""
    return land(*SEAHILL, (0, 40), (500, 26), (1000, 44)) + hung(0, 1000, 104, 320, 700, 190, '#cfdde2') + land(*GREEN2, (0, 30), (200, 14), (500, 2), (800, 12), (1000, 28)) + sail(170, 2, 200, '#ffffff', '#22406b') + sail(510, 2, 232, '#ffffff', '#c5303c') + sail(850, 2, 184, '#fdf6e6', '#2f7a44')
def losangeles():
    """San Pedro: the green Vincent Thomas Bridge and the harbor cranes."""
    o = land('#c9b48f', '#a08a60', (0, 70), (220, 110), (480, 74), (760, 96), (1000, 60)) + hung(0, 1000, 104, 330, 690, 180, '#3f9474')
    for x in (60, 180, 820, 920): o += [S('#2f6fd0', 5, (x, 0), (x, 150)), S('#2f6fd0', 5, (x + 44, 0), (x + 44, 150)), S('#2f6fd0', 5, (x - 46, 126), (x + 80, 126)), S('#2f6fd0', 4, (x + 22, 194), (x + 22, 126)), S('#2f6fd0', 1.8, (x + 22, 192), (x - 44, 128)), S('#2f6fd0', 1.8, (x + 22, 192), (x + 78, 128))]
    return o + [R_(('#c5303c', '#2f8fd0', '#e08a2f', '#2f9f7c')[(i * 7 + r_) % 4], 10 + i * 38, 46 + i * 38, r_ * 15, 14 + r_ * 15) for i in range(26) if not 6 < i < 19 for r_ in range(1 + i * 5 % 3)] + palms(300, 700, 740)
def longbeach():
    """The old liner Queen Mary, and the city behind."""
    o = skyline(20, 980, 90, 190, 3, 46) + land(*GREEN2, (0, 18), (1000, 18)); x = 210
    o += [G('#2b333b', '#151a1f', 60, 0, (x, 64), (x + 34, 0), (x + 560, 0), (x + 584, 50), (x + 560, 56), (x + 60, 54)), R_('#a8261c', x + 32, x + 562, 0, 8), RG('#ffffff', '#cfd8dd', x + 90, x + 500, 54, 74), RG('#ffffff', '#d3dce1', x + 112, x + 474, 74, 92), RG('#ffffff', '#d3dce1', x + 130, x + 180, 92, 116), win(x + 96, x + 498, 69, 11, 5, 8, '#54666f'), win(x + 118, x + 470, 88, 11, 5, 8, '#54666f'), win(x + 40, x + 556, 44, 12, 4, 4, '#dfe5e8'), win(x + 40, x + 556, 30, 12, 4, 4, '#dfe5e8')]
    o += [w for a in (216, 296, 376) for w in (H('#e8573f', '#a8321c', x + a, x + a + 36, (x + a, 92), (x + a + 8, 168), (x + a + 44, 168), (x + a + 36, 92)), P('#1f262c', (x + a + 6.4, 152), (x + a + 8, 168), (x + a + 44, 168), (x + a + 42.4, 152)), S('#1f262c', 1.6, (x + a + 3, 120), (x + a + 39, 120)))] + [S('#8a6a48', 4, (x + 80, 56), (x + 88, 200)), S('#8a6a48', 4, (x + 510, 56), (x + 518, 190)), S('#59656e', 1, (x + 88, 196), (x + 518, 188))]
    return o + palms(40, 100, 860, 930, 975)
def sandiego():
    """The curved Coronado bridge, and the carrier Midway."""
    o = skyline(20, 460, 90, 200, 8, 44) + land(*GREEN2, (0, 16), (1000, 12)); q = [(430, 20), (520, 70), (620, 112), (720, 130), (820, 128), (920, 108), (1010, 80)]
    o += [w for x, u in ((520, 70), (580, 98), (640, 116), (700, 128), (760, 131), (820, 128), (880, 117), (940, 102)) for w in (['p', path([(x - 9, 0), (x - 6, u - 30), (x - 12, u), (x + 12, u), (x + 6, u - 30), (x + 9, 0)]), '#5f8fc6'],)] + [F('#2f6fb0', 11, *q), F('#a9c9ea', 2, *[(x, u + 6) for x, u in q])]
    x = 110; return o + [G('#a9b5bd', '#6d7a84', 50, 0, (x, 50), (x + 40, 0), (x + 330, 0), (x + 372, 50)), R_('#59656e', x - 6, x + 380, 50, 56), H('#c3cdd4', '#7d8a94', x + 210, x + 262, (x + 210, 56), (x + 214, 128), (x + 256, 128), (x + 262, 56)), S('#8d99a3', 3, (x + 236, 128), (x + 236, 186)), S('#8d99a3', 2, (x + 220, 158), (x + 252, 158)), fit(x + 222, 80, 26, 30, '#ffffff', '41'), *[w for a in (30, 80, 130, 300) for w in (P('#7d8a94', (x + a, 58), (x + a + 34, 58), (x + a + 40, 74), (x + a + 30, 66), (x + a + 6, 66)),)]] + palms(30, 80, 560)
def francisco():
    """The Golden Gate."""
    o = land('#9fb89a', '#7a9a74', (0, 150), (140, 190), (300, 110), (520, 56), (760, 74), (1000, 130)) + hung(0, 1000, 92, 300, 690, 212, '#d0452a')
    return o + land('#8a9a5f', '#5f7440', (0, 66), (120, 44), (240, 8), (500, 0), (760, 6), (900, 40), (1000, 62))
def astoria():
    """The long green Astoria-Megler Bridge, and the painted column on the hill."""
    o = land('#7fa394', '#4f7a68', (0, 60), (400, 40), (1000, 70)) + land(*GREEN2, (0, 60), (150, 120), (300, 60), (400, 10), (1000, 0)); x = 150
    o += [H('#e6d3ab', '#a88a5c', x - 15, x + 15, (x - 16, 112), (x - 14, 262), (x + 14, 262), (x + 16, 112)), *[S('#8a5a34', 2.4, (x - 14.6, 130 + i * 22), (x + 14.6, 142 + i * 22)) for i in range(6)], R_('#59656e', x - 19, x + 19, 262, 268), dome2(x, 268, 13, '#4f8f7c')]
    top = lambda t: 122 + 86 * abs(math.sin((t - 380) / 300 * math.pi)) if 380 <= t <= 980 else 122
    q = [(t, top(t)) for t in range(380, 981, 30)]; c = '#4f9f7c'
    return o + [R_(c, 200, 1000, 112, 122), S(c, 5, *q), *[S(c, 2, (a, 120), (a, u)) for a, u in q], *[S(c, 1.6, a, (b[0], 120)) for a, b in zip(q, q[1:])], *[R_('#b3aa9a', a, a + 14, 0, 114) for a in (250, 310, 374, 674, 974)]] + houses(20, 240, 4, 34, 36) + firs(20, 110, 60, 50, 4)
def catalina():
    """The round Casino in Avalon Bay."""
    o = land('#b3b07a', '#8a8a55', (0, 120), (200, 220), (440, 160), (660, 250), (1000, 150)) + land('#8fa35f', '#647a40', (0, 60), (300, 100), (620, 80), (1000, 110)); x = 400
    o += [H('#fbf6ea', '#c9bea2', x - 120, x + 120, (x - 120, 0), (x - 120, 116), (x + 120, 116), (x + 120, 0)), H('#fbf6ea', '#d0c5a8', x - 104, x + 104, (x - 104, 116), (x - 104, 158), (x + 104, 158), (x + 104, 116)), P('#d8745a', (x - 128, 158), (x - 60, 196), (x + 60, 196), (x + 128, 158)), dome2(x, 194, 16, '#d8745a', 8), *[P('#6d7f8b', (x - 112 + i * 25, 62), (x - 112 + i * 25, 92), (x - 104 + i * 25, 106, x - 96 + i * 25, 92), (x - 96 + i * 25, 62)) for i in range(9)], *[P('#6d7f8b', (x - 112 + i * 25, 6), (x - 112 + i * 25, 40), (x - 96 + i * 25, 40), (x - 96 + i * 25, 6)) for i in range(9)], win(x - 96, x + 100, 146, 16, 8, 18, '#6d7f8b')]
    return o + houses(590, 960, 14, 34, 36) + houses(640, 900, 58, 28, 32) + sail(90, 2, 110) + sail(200, 2, 90) + sail(960, 2, 100) + palms(560, 600)
def ketchikan():
    """Totem poles, and the houses on stilts of Creek Street."""
    o = land('#7fa394', '#4f7a68', (0, 170), (240, 268), (480, 200), (740, 290), (1000, 190)) + land('#4f8f6a', '#2f6a48', (0, 110), (300, 160), (640, 120), (1000, 150)) + firs(0, 1000, 60, 74, 28)
    o += [S('#6d5236', 3.4, (x, 0), (x, 36)) for x in range(270, 960, 20)] + [R_('#8a6a48', 256, 960, 32, 38)] + houses(262, 950, 38, 56, 58, ('#c9543f', '#4f9f8a', '#e0b84c', '#5f8fc6', '#e9d9b8', '#8f5fa0'), ('#59656e', '#4a5560'))
    return o + totem(90, 6, 250, 30) + totem(190, 6, 200, 26)
def skagway():
    """The White Pass train on its way up between the mountains."""
    o = land('#dfe9f0', '#8fa9ba', (0, 250), (180, 310), (340, 170), (500, 150), (700, 300), (880, 252), (1000, 300)) + land('#6f9f86', '#3f6f5a', (0, 170), (240, 170), (420, 90), (640, 120), (820, 190), (1000, 170)) + firs(0, 330, 90, 70, 9) + firs(620, 1000, 90, 74, 11)
    o += [R_('#8a7a62', 0, 1000, 92, 100), *[w for x in range(60, 960, 60) for w in (S('#6d5236', 4, (x, 0), (x - 6, 92)), S('#6d5236', 4, (x + 14, 0), (x + 20, 92)), S('#6d5236', 1.8, (x, 40), (x + 14, 60)))], S('#59656e', 2, (0, 101), (1000, 101))]
    x = 250; o += [w for i in range(4) for w in (H('#c5303c', '#8f1f28', x + 160 + i * 116, x + 268 + i * 116, (x + 160 + i * 116, 108), (x + 160 + i * 116, 142), (x + 268 + i * 116, 142), (x + 268 + i * 116, 108)), win(x + 168 + i * 116, x + 264 + i * 116, 136, 14, 9, 13, '#f7e7b8'), R_('#4a5560', x + 157 + i * 116, x + 271 + i * 116, 142, 148), *[P('#22282e', *circle(x + a + i * 116, 106, 6)) for a in (176, 192, 236, 252)])]
    o += [H('#2f7a4a', '#1f5232', x + 10, x + 150, (x + 10, 108), (x + 10, 134), (x + 44, 140), (x + 100, 140), (x + 100, 160), (x + 150, 160), (x + 150, 108)), P('#f0c02a', (x + 10, 118), (x + 10, 124), (x + 150, 124), (x + 150, 118)), R_('#22282e', x + 28, x + 38, 138, 164), P('#22282e', (x + 24, 164), (x + 42, 164), (x + 39, 172), (x + 27, 172)), win(x + 106, x + 148, 154, 20, 14, 13, '#dfeef4'), *[P('#22282e', *circle(x + a, 107, 9)) for a in (36, 62, 88, 124)], *[P('#ccffffff', *circle(x + 34 + i * 24, 186 + i * 14, 12 + i * 5)) for i in range(4)]]
    return o + firs(20, 980, 0, 56, 22)
def sitka():
    """Mount Edgecumbe, and the green domes of St. Michael's."""
    o = [['g', flow([(420, 0), (560, 110), (690, 216), (730, 222), (780, 214), (900, 110), (1040, 0)], False, .5) + ' Z', '#eaf1f5', '#7f9fb0', 0, 200]] + land('#6f9f86', '#3f6f5a', (0, 130), (200, 180), (420, 90), (700, 50), (1000, 70)) + firs(0, 1000, 26, 66, 26) + houses(400, 860, 6, 42, 46, ('#ffffff', '#d9e3e8', '#c9543f'), ('#59656e',)); x = 250
    return o + [H('#dfe5e6', '#a9b5ba', x - 70, x + 90, (x - 70, 0), (x - 70, 84), (x + 90, 84), (x + 90, 0)), P('#6d7f8b', (x - 76, 84), (x - 60, 106), (x + 80, 106), (x + 96, 84)), H('#dfe5e6', '#a9b5ba', x - 60, x - 20, (x - 60, 84), (x - 60, 172), (x - 20, 172), (x - 20, 84)), *dome2(x - 40, 172, 24, '#4f9f86'), *dome2(x + 44, 100, 30, '#4f9f86', 12), S('#f0c02a', 2.6, (x - 40, 212), (x - 40, 240)), S('#f0c02a', 2.6, (x - 48, 230), (x - 32, 230)), S('#f0c02a', 2.6, (x + 44, 162), (x + 44, 186)), S('#f0c02a', 2.6, (x + 37, 178), (x + 51, 178)), win(x - 54, x - 22, 150, 16, 9, 20, '#54666f'), win(x - 60, x + 88, 66, 24, 11, 24, '#54666f')]
def icystrait():
    """The red salmon cannery, and a whale's tail."""
    o = land('#8fa9ba', '#6f8c9c', (0, 180), (260, 262), (520, 200), (780, 280), (1000, 200)) + land('#4f8f6a', '#2f6a48', (0, 110), (300, 160), (640, 120), (1000, 150)) + firs(0, 1000, 60, 76, 28) + [S('#6d5236', 3.4, (x, 0), (x, 30)) for x in range(420, 900, 20)] + [R_('#8a6a48', 400, 900, 26, 32)]
    for x, w, h in ((420, 150, 56), (580, 170, 74), (760, 120, 50)): o += [H('#c5402f', '#8f2a1c', x, x + w, (x, 32), (x, 32 + h), (x + w, 32 + h), (x + w, 32)), P('#d9e0e4', (x - 6, 32 + h), (x + w / 2, 32 + h + w * .26), (x + w + 6, 32 + h)), win(x + 10, x + w - 6, 20 + h, 24, 13, 16, '#ffffff')]
    return o + tail2(210, 6, 190)
def whittier():
    """Portage: blue ice coming down between white peaks."""
    o = land('#eef4f8', '#8fa9bd', (0, 240), (160, 306), (320, 200), (500, 150), (660, 210), (820, 312), (1000, 236)) + [G('#f4fbff', '#6fb8dc', 170, 0, (400, 0), (450, 100), (490, 170), (560, 168), (590, 100), (660, 0)), *[F('#4f9fcc', 2, (520 + a * .3, 160), (526 + a * .7, 80), (530 + a, 0)) for a in (-90, -56, -22, 14, 50, 86)]] + land('#5f9474', '#2f5f48', (0, 150), (200, 120), (360, 40), (420, 0), (640, 0), (720, 50), (860, 120), (1000, 150))
    return o + firs(0, 330, 10, 74, 14) + firs(720, 1000, 10, 74, 12) + [P('#dff2fa', (430, 0), (446, 26), (476, 34), (500, 0)), P('#bfe3f2', (590, 0), (600, 20), (630, 24), (650, 0))]
def seward():
    """Resurrection Bay: high peaks, a puffin on its rock and fishing boats."""
    o = land('#eef4f8', '#8fa9bd', (0, 210), (140, 280), (300, 220), (470, 318), (640, 226), (820, 296), (1000, 220)) + land('#5f8f86', '#335f58', (0, 110), (240, 150), (520, 120), (800, 160), (1000, 110)) + firs(0, 1000, 30, 70, 26); x = 240
    o += [G('#8f8a80', '#5a564e', 70, 0, (120, 0), (160, 46), (230, 70), (310, 56), (380, 0)), P('#22282e', (x - 34, 66), (x - 46, 120), (x - 30, 170), (x + 4, 186), (x + 34, 172), (x + 46, 120), (x + 30, 66)), ['p', flow([(x - 20, 66), (x - 34, 108), (x - 24, 140), (x + 2, 142), (x + 10, 104), (x + 6, 66)], True, .9), '#ffffff'], P('#f4f6f7', *circle(x - 14, 160, 19)), P('#22282e', *circle(x - 16, 164, 4)), G('#f0a51f', '#d0402a', 172, 142, (x - 30, 172), (x - 72, 160), (x - 60, 148), (x - 30, 146)), S('#e8573f', 5, (x - 14, 68), (x - 18, 60)), S('#e8573f', 5, (x + 6, 68), (x + 4, 60))]
    return o + sail(640, 2, 140, '#ffffff', '#c5303c') + sail(780, 2, 116, '#ffffff', '#2f5f8f') + sail(900, 2, 130, '#fdf6e6', '#2f7a44')
def honolulu():
    """Diamond Head, Waikiki and the Aloha Tower."""
    o = [['g', flow([(480, 0), (540, 110), (620, 184), (700, 196), (780, 190), (850, 210), (900, 176), (960, 80), (1040, 20)], False, .6) + ' L 1040 230 Z', '#a8a26a', '#5f7a48', 20, 200], *[F('#8a8a55', 3, (a, 170), (a - 20, 100), (a - 36, 40)) for a in (640, 700, 760, 820, 880)]] + skyline(300, 640, 80, 170, 2, 44) + skyline(20, 120, 80, 130, 5, 40) + land(*GREEN2, (0, 22), (1000, 26)) + sand(14); x = 190
    o += [H('#f7efdc', '#cbbd9d', x - 30, x + 30, (x - 30, 0), (x - 30, 196), (x + 30, 196), (x + 30, 0)), R_('#e6d9ba', x - 36, x + 36, 196, 204), H('#f7efdc', '#cbbd9d', x - 22, x + 22, (x - 22, 204), (x - 22, 232), (x + 22, 232), (x + 22, 204)), *dome2(x, 232, 20, '#4f8f7c'), P('#22303b', *circle(x, 170, 19)), P('#fffdf4', *circle(x, 170, 16)), S('#22303b', 2, (x, 170), (x, 182)), S('#22303b', 2, (x, 170), (x + 8, 166)), fit(x - 26, 128, 17, 52, '#6d5a34', 'ALOHA'), *[win(x - 24, x + 28, u, 18, 9, 16, '#7a8a86') for u in (112, 84, 56, 28)]]
    return o + palms(40, 100, 270, 660, 900, 970, h=136)
def maui():
    """Haleakala, a humpback's tail and a windsurfer."""
    o = land('#8fa9ba', '#7f9f8a', (0, 90), (200, 150), (420, 236), (620, 258), (820, 190), (1000, 110)) + land(*GREEN, (0, 60), (300, 90), (640, 66), (1000, 80)) + sand(16) + tail2(330, 6, 200)
    x = 640; o += [P('#f0b51f', (x - 50, 4), (x + 60, 4), (x + 74, 14), (x - 40, 12)), G('#e0457f', '#f0a51f', 190, 26, (x, 14), (x + 6, 190), (x + 40, 150, x + 78, 60), (x + 70, 44)), S('#ffffff', 2, (x + 4, 120), (x + 58, 96)), S('#22303b', 3, (x - 20, 14), (x - 12, 46)), S('#22303b', 3, (x - 6, 14), (x - 12, 46)), S('#2f6fd0', 9, (x - 12, 46), (x - 22, 74)), S('#c98f68', 3.4, (x - 20, 72), (x + 4, 66)), P('#c98f68', *circle(x - 25, 86, 8))]
    return o + palms(40, 110, 880, 960, h=140)
def hilo():
    """Mauna Loa with red lava, and Rainbow Falls."""
    o = land('#8a8f9a', '#5a6470', (0, 120), (260, 210), (520, 268), (760, 214), (1000, 140), hi=280) + [F('#f0701f', 7, (520, 262), (560, 200), (548, 150), (620, 90)), F('#ffd23c', 2.4, (520, 262), (560, 200), (548, 150), (620, 90)), F('#f0701f', 5, (548, 160), (490, 120), (470, 80)), *[P('#aae0dcd8', *circle(516 + i * 26, 284 + i * 7, 18 + i * 5, 12 + i * 2)) for i in range(4)]]
    return o + land('#3f8f52', '#1f5f38', (0, 110), (200, 150), (380, 130), (560, 70), (800, 100), (1000, 120)) + [P('#3a4a40', (150, 0), (170, 124), (330, 124), (350, 0))] + falls(250, 66, 6, 122) + [F(c, 4, (170, 20 + i * 4), (250, 70 + i * 4), (330, 20 + i * 4)) for i, c in enumerate(('#8a5fd0', '#2f8fd0', '#4fb84a', '#f0d02a', '#e8573f'))] + palms(60, 110, 420, 700, 800, 930, h=130)
def kona():
    """The lava-stone church of Kailua, and Hualalai."""
    o = land('#8fae9a', '#5f8a6a', (0, 130), (300, 210), (560, 250), (800, 190), (1000, 130)) + land(*GREEN2, (0, 50), (500, 70), (1000, 54)) + sand(12); x = 440
    o += [H('#7a6a5a', '#4a3e34', x, x + 200, (x, 6), (x, 78), (x + 200, 78), (x + 200, 6)), P('#5f6f7c', (x - 8, 78), (x + 20, 122), (x + 180, 122), (x + 208, 78)), win(x + 60, x + 190, 62, 34, 16, 34, '#e9e2d0')] + steeple(x + 14, 6, 52, 246, '#f7f3e8', '#8a4a3a') + houses(120, 380, 6, 40, 52, ('#ffffff', '#fdf3d8', '#d3ecf0'), ('#8a4a3a',)) + houses(700, 900, 6, 40, 50, ('#fdf3d8', '#f7d3d0'), ('#8a4a3a',))
    return o + palms(40, 90, 400, 680, 930, 980, h=150)
def kauai():
    """Green cliffs like curtains, waterfalls and the Ninini lighthouse."""
    o = [['g', flow([(-20, 180), (60, 268), (130, 190), (210, 300), (290, 210), (380, 316), (470, 220), (560, 296), (650, 200), (740, 280), (830, 190), (920, 250), (1020, 160)], False, .35) + ' L 1020 240 L -20 240 Z', '#6fae62', '#2f6a3a', -80, 230]] + [F('#3f7a40', 5, (x, u), (x + d * 14, u * .6), (x + d * 36, 30)) for x, u in ((60, 250), (210, 280), (380, 296), (560, 276), (740, 262), (920, 234)) for d in (-1, 1)] + falls(290, 16, 30, 206) + falls(650, 16, 30, 196) + sand(18)
    return o + lighthouse(830, 12, 170, 34, None, ('#f7e7b8', '#c9b27a'), '#59656e') + palms(40, 120, 480, 900, 970, h=130)
# ---------------------------------------------------------------- Canada
def vancouver():
    """The five sails of Canada Place, under the North Shore mountains."""
    o = land('#dfe9f0', '#8fa9ba', (0, 210), (160, 282), (320, 220), (520, 308), (700, 230), (860, 290), (1000, 220)) + land('#6f9f86', '#3f6f5a', (0, 120), (300, 160), (600, 130), (1000, 150)) + skyline(20, 330, 110, 220, 6, 42) + skyline(860, 990, 100, 200, 3, 42)
    o += [RG('#e9eef1', '#a9b8c4', 330, 850, 0, 56), win(340, 846, 44, 14, 9, 14, '#6d93a8'), win(340, 846, 22, 14, 9, 14, '#6d93a8')]
    for i in range(5): x = 344 + i * 100; g = G('#ffffff', '#c3d0d8', 176, 56, (x, 56), (x + 50, 176), (x + 100, 56)); g[1] = 'M %s 174 Q %s 120 %s 54 Q %s 120 %s 174 Z' % (x, x + 40, x + 46, x + 58, x + 100); o += [g, S('#c3d0d8', 1.4, (x + 46, 174), (x + 46, 56)), S('#8d99a3', 2, (x + 46, 176), (x + 46, 192))]
    return o
def victoria():
    """The Parliament Buildings with their green domes."""
    o = land('#8fa9ba', '#6f8c9c', (0, 130), (300, 180), (700, 150), (1000, 190)) + land(*GREEN, (0, 40), (1000, 40)); c = ('#d9d2c2', '#a39a86'); x = 500
    o += [H(*c, 230, 770, (230, 10), (230, 96), (770, 96), (770, 10)), P('#59706a', (224, 96), (244, 120), (756, 120), (776, 96)), win(242, 764, 80, 20, 10, 20, '#54666f'), win(242, 764, 44, 20, 10, 20, '#54666f'), H(*c, x - 46, x + 46, (x - 46, 10), (x - 46, 152), (x + 46, 152), (x + 46, 10)), *dome2(x, 152, 44, '#4f9f86', 20), S('#f0c02a', 4, (x, 246), (x, 266)), P('#54666f', (x - 14, 10), (x - 14, 70), (x, 90, x + 14, 70), (x + 14, 10)), win(x - 34, x + 38, 134, 24, 14, 28, '#54666f')]
    for a in (250, 380, 620, 750): o += [H(*c, a - 20, a + 20, (a - 20, 10), (a - 20, 128), (a + 20, 128), (a + 20, 10)), *dome2(a, 128, 20, '#4f9f86', 6)]
    return o + totem(110, 6, 200, 24) + firs(150, 220, 10, 90, 2) + firs(810, 980, 10, 90, 5)
def rupert():
    """Totem poles by the rain forest."""
    return land('#7fa394', '#4f7a68', (0, 190), (260, 280), (520, 210), (760, 270), (1000, 200)) + land('#4f8f6a', '#2f6a48', (0, 110), (300, 150), (640, 120), (1000, 150)) + firs(0, 1000, 40, 96, 26) + houses(520, 900, 6, 44, 54, ('#c9543f', '#e9d9b8', '#5f8fc6'), ('#59656e',)) + totem(160, 6, 260, 32) + totem(290, 6, 210, 28) + totem(420, 6, 170, 24)
def halifax():
    """Peggy's Cove light on its bare rocks, and the Old Town Clock."""
    o = land(*SEAHILL, (0, 60), (400, 40), (1000, 100)) + land(*GREEN, (420, 0), (560, 46), (700, 96), (860, 104), (1000, 84)) + houses(560, 960, 8, 44, 46, ('#c9543f', '#5f8fc6', '#e0b84c', '#4f9f8a', '#f4f6f7'), ('#4a5560',)); x = 780
    o += [H('#ffffff', '#cfd8dd', x - 56, x + 56, (x - 56, 84), (x - 56, 118), (x + 56, 118), (x + 56, 84)), H('#ffffff', '#cfd8dd', x - 20, x + 20, (x - 24, 118), (x - 20, 182), (x + 20, 182), (x + 24, 118)), P('#22303b', *circle(x, 164, 13)), P('#fffdf4', *circle(x, 164, 11)), S('#22303b', 1.6, (x, 164), (x, 172)), S('#22303b', 1.6, (x, 164), (x + 5, 162)), *dome2(x, 182, 18, '#4f8f7c', 14), win(x - 50, x + 54, 110, 16, 8, 14, '#6d7f8b')]
    return o + [G('#cfc6b8', '#8f8578', 70, 0, (30, 0), (90, 36), (170, 60), (300, 68), (400, 44), (480, 0)), S('#a69c8e', 2, (120, 20), (180, 52)), S('#a69c8e', 2, (330, 10), (300, 58))] + lighthouse(250, 62, 230, 62, None, ('#ffffff', '#c9d2d8'), '#c5303c')
def saintjohn():
    """The covered bridge and the high tides of Fundy, with the city market's hill."""
    o = land(*SEAHILL, (0, 90), (300, 130), (700, 100), (1000, 140)) + houses(40, 960, 60, 50, 50, ('#b8433a', '#8a4a3a', '#d9cdb8', '#c98a5f'), ('#4a5560',)) + steeple(300, 60, 40, 220, '#c98a5f', '#4a5560') + steeple(640, 60, 34, 180, '#d9cdb8', '#4f8f7c') + [G('#b8795a', '#7a4530', 66, 0, (0, 0), (0, 62), (1000, 62), (1000, 0))]
    x = 330; return o + [S('#6d5236', 6, (a, 0), (a, 30)) for a in (350, 500, 650)] + [H('#c5402f', '#8f2a1c', x, x + 340, (x, 28), (x, 84), (x + 340, 84), (x + 340, 28)), P('#59656e', (x - 10, 84), (x + 14, 108), (x + 326, 108), (x + 350, 84)), P('#22282e', (x + 8, 28), (x + 8, 66), (x + 24, 76), (x + 40, 66), (x + 40, 28)), win(x + 70, x + 330, 70, 40, 18, 14, '#22282e')] + firs(20, 300, 0, 60, 8) + firs(700, 990, 0, 60, 8)
def sydney_ns():
    """The biggest fiddle in the world, that stands at the pier."""
    o = land(*SEAHILL, (0, 80), (300, 110), (700, 90), (1000, 120)) + houses(20, 380, 6, 44, 46, ('#ffffff', '#5f8fc6', '#c9543f', '#e0b84c'), ('#4a5560',)) + houses(640, 980, 6, 44, 46, ('#ffffff', '#4f9f8a', '#c9543f'), ('#4a5560',)); x = 510
    body = [(x - 44, 14), (x - 62, 44), (x - 50, 78), (x - 30, 94), (x - 46, 116), (x - 38, 146), (x, 160), (x + 38, 146), (x + 46, 116), (x + 30, 94), (x + 50, 78), (x + 62, 44), (x + 44, 14), (x, 4)]
    return o + [['h', flow(body, True, 1), '#d98a3c', '#8a4a1c', x - 60, x + 60], ['s', flow(body, True, 1), '#6d3a16', 2.4], P('#2b2220', (x - 8, 60), (x - 7, 150), (x + 7, 150), (x + 8, 60)), H('#b8703a', '#7a4420', x - 7, x + 7, (x - 7, 150), (x - 5, 276), (x + 5, 276), (x + 7, 150)), P('#2b2220', (x - 5, 150), (x - 4, 262), (x + 4, 262), (x + 5, 150)), F('#8a4a1c', 9, (x, 274), (x + 2, 296), (x + 14, 298), (x + 12, 286)), *[S('#2b2220', 4, (x + d * 5, u), (x + d * 17, u + 3)) for d, u in ((-1, 268), (1, 262), (-1, 282), (1, 278))], *[S('#f4f1e6', .9, (x + a, 26), (x + a * .6, 272)) for a in (-4, -1.4, 1.4, 4)], S('#f7e7b8', 5, (x - 17, 62), (x + 17, 62)), F('#2b2220', 3, (x - 24, 84), (x - 30, 70), (x - 22, 52)), F('#2b2220', 3, (x + 24, 84), (x + 30, 70), (x + 22, 52)), S('#8a5a34', 4, (x + 74, 8), (x + 112, 262)), S('#f4f1e6', 2, (x + 82, 12), (x + 118, 254))] + firs(400, 440, 6, 70, 2)
def quebec():
    """The Chateau Frontenac on its cliff."""
    o = land(*SEAHILL, (0, 60), (1000, 60)) + [G('#8f9a7a', '#5f6a50', 110, 0, (120, 0), (170, 90), (300, 108), (800, 104), (900, 80), (960, 0))] + houses(20, 980, 4, 46, 42, ('#d9cdb8', '#c98a5f', '#f4efe2', '#b8795a'), ('#c5402f', '#4a5560', '#4f8f7c')); c = ('#c98a5f', '#8a5434'); r = '#4f8f7c'
    def wing(a, b, lo, h, t=30): return [H(*c, a, b, (a, lo), (a, lo + h), (b, lo + h), (b, lo)), P(r, (a - 4, lo + h), (a + 8, lo + h + t), (b - 8, lo + h + t), (b + 4, lo + h)), *[win(a + 6, b - 4, u, 13, 6, 9, '#f0e3c8') for u in range(int(lo + h) - 7, int(lo) + 8, -17)], win(a + 14, b - 14, lo + h + t * .6, 22, 8, 9, '#f0e3c8')]
    o += wing(260, 440, 104, 62) + wing(560, 740, 104, 62) + wing(440, 560, 104, 134, 56)
    for x, h in ((262, 84), (738, 84), (440, 100), (560, 100)): o += [H(*c, x - 17, x + 17, (x - 17, 100), (x - 17, 104 + h), (x + 17, 104 + h), (x + 17, 100)), P(r, (x - 20, 104 + h), (x, 104 + h + 48), (x + 20, 104 + h))]
    return o
def montreal():
    """The big wheel of the Old Port, and the clock tower."""
    o = land(*GREEN, (0, 100), (240, 170), (460, 190), (700, 140), (1000, 90)) + skyline(330, 980, 80, 190, 4, 46) + ferris(220, 124, 6, ('#ffffff', '#dfe9f0'), '#ffffff'); x = 800
    return o + [H('#f4efe2', '#bfb59c', x - 24, x + 24, (x - 28, 0), (x - 24, 196), (x + 24, 196), (x + 28, 0)), R_('#e6dcc6', x - 28, x + 28, 196, 204), P('#22303b', *circle(x, 172, 19)), P('#fffdf4', *circle(x, 172, 16)), S('#22303b', 2, (x, 172), (x, 184)), S('#22303b', 2, (x, 172), (x + 8, 168)), *dome2(x, 204, 18, '#8a9aa4', 14)] + land(*GREEN2, (0, 12), (1000, 12)) + firs(420, 700, 4, 44, 9)
SHORES_US = dict(USPEF=lauderdale, USTPA=tampa, USGLS=galveston, USMSY=orleans, USMOB=mobile, USJAX=jacksonville, USCHS=charleston, USBAL=baltimore, USORF=norfolk, USBYC=liberty, USBKN=brooklyn, USBOS=boston, USPWM=portland, USBHB=barharbor, USNPT=newport, USLAX=losangeles, USLGB=longbeach, USSAN=sandiego, USSFO=francisco, USAST=astoria, USAVX=catalina, USKTN=ketchikan, USSGY=skagway, USSIT=sitka, USICY=icystrait, USWHT=whittier, USSWD=seward, USHNL=honolulu, USOGG=maui, USITO=hilo, USKOA=kona, USNIJ=kauai,
    CAVAN=vancouver, CAVIC=victoria, CAPRR=rupert, CAHAL=halifax, CASJB=saintjohn, CASYD=sydney_ns, CAQUE=quebec, CAMTR=montreal)
# ---------------------------------------------------------------- The Bahamas, Bermuda and the Caribbean
def lighthouse2(x, up, h, w=30, a='#c5303c', b='#ffffff', cap='#22303b', n_=5):
    """Banded."""
    p = lambda k, t: (x + (k - .5) * w * (1 - t * .42), up + h * t); o = []
    for i in range(n_): c = (a, b)[i % 2]; o += [H(c, mixed(c), x - w / 2, x + w / 2, p(0, i * .82 / n_), p(0, (i + 1) * .82 / n_), p(1, (i + 1) * .82 / n_), p(1, i * .82 / n_))]
    return o + [R_('#38444e', x - w * .42, x + w * .42, up + h * .82, up + h * .845), RG('#ffe9a8', '#e0b84c', x - w * .22, x + w * .22, up + h * .845, up + h * .92), P(cap, (x - w * .32, up + h * .92), (x, up + h), (x + w * .32, up + h * .92))]
def isle(*q): return land(*GREEN, *(q or ((0, 36), (300, 50), (700, 44), (1000, 36)))) + sand(16)
def umbrella(x, up=10, k=1, a='#d8483a', b='#ffffff'): return [S('#dfe5e8', 2 * k, (x, up), (x, up + 40 * k)), *[P((a, b)[i % 2], (x, up + 44 * k), (x - 26 * k + i * 10.4 * k, up + 30 * k), (x - 26 * k + (i + 1) * 10.4 * k, up + 30 * k)) for i in range(5)], P('#f7f1e0', (x + 8 * k, up), (x + 10 * k, up + 5 * k), (x + 40 * k, up + 6 * k), (x + 52 * k, up + 16 * k), (x + 54 * k, up + 14 * k), (x + 42 * k, up))]
def freeport():
    """The harbor's straw-roofed market, and a dolphin show."""
    c = '#5f87a5'; dolphin = lambda x, u, k: [['p', flow([(x - 60 * k, u - 16 * k), (x - 30 * k, u + 14 * k), (x + 14 * k, u + 24 * k), (x + 50 * k, u + 6 * k), (x + 74 * k, u - 6 * k), (x + 48 * k, u - 8 * k), (x + 6 * k, u - 2 * k), (x - 34 * k, u - 12 * k)], True, .9), c], P(mixed(c), (x + 2 * k, u + 20 * k), (x - 14 * k, u + 44 * k), (x - 20 * k, u + 18 * k)), P(mixed(c), (x - 54 * k, u - 14 * k), (x - 90 * k, u - 14 * k), (x - 74 * k, u - 32 * k), (x - 58 * k, u - 50 * k), (x - 46 * k, u - 18 * k)), F('#e9f1f5', 5 * k, (x + 56 * k, u - 5 * k), (x + 10 * k, u - 2 * k), (x - 26 * k, u - 8 * k)), P('#17212a', *circle(x + 44 * k, u + 3 * k, 2.6 * k))]
    return isle() + houses(60, 320, 10, 50, 52) + houses(700, 960, 10, 50, 52) + dolphin(470, 210, 1.25) + dolphin(600, 140, .95) + [P('#ccffffff', *circle(x, 10, 40, 7)) for x in (400, 540)] + palms(30, 350, 680, 975)
def oceancay():
    """MSC's island: the red and white lighthouse."""
    return isle() + lighthouse2(500, 10, 290, 66, '#c5303c', '#ffffff', '#c5303c', 7) + houses(560, 740, 10, 44, 58, ('#ffffff', '#d3ecf0')) + hut(240, 80, 74, 12) + hut(140, 60, 60, 12) + [w for x in (350, 800, 870) for w in umbrella(x, 10, 1.3, '#2f6fb0')] + palms(60, 120, 420, 930, 975)
def halfmoon():
    """The bar in a pirate ship, and riders on the beach."""
    x = 330; o = isle() + [G('#9a6a3c', '#5f3d20', 74, 8, (x, 74), (x + 34, 8), (x + 250, 8), (x + 300, 90), (x + 240, 84), (x + 236, 58), (x + 60, 54)), S('#d9b070', 3, (x + 10, 58), (x + 288, 70)), win(x + 60, x + 230, 40, 34, 14, 12, '#2b2018')]
    o += [w for a, h in ((86, 250), (186, 220)) for w in (S('#6d4a2a', 6, (x + a, 50), (x + a, h)), *[['p', flow([(x + a - 50 + i * 12, h - 20 - i * 70), (x + a - 10, h - 26 - i * 70), (x + a + 44 - i * 6, h - 20 - i * 70), (x + a + 52 - i * 4, h - 74 - i * 60), (x + a, h - 66 - i * 60), (x + a - 54 + i * 4, h - 74 - i * 60)], True, .6), '#fbf6ea'] for i in (1, 0)])] + [P('#1f262c', (x + 86, 276), (x + 126, 272), (x + 124, 250), (x + 86, 252)), P('#ffffff', *circle(x + 104, 264, 7)), S('#6d4a2a', 3, (x + 86, 246), (x + 86, 278)), S('#6d4a2a', 4, (x + 6, 70), (x - 46, 104))]
    return o + [w for a in (150, 710) for w in umbrella(a, 10, 1.4)] + hut(790, 90, 84, 12) + palms(50, 110, 260, 760, 920, 975, h=136)
def princesscays():
    """The lookout tower on the beach, and rows of umbrellas."""
    x = 520; o = isle() + [S('#a8703c', 6, (x + a, 12), (x + a * .7, 170)) for a in (-46, 46)] + [S('#a8703c', 3, (x - 44 + i * 4, 20 + i * 38), (x + 40 - i * 4, 52 + i * 38)) for i in range(4)] + [R_('#8a5a30', x - 56, x + 56, 168, 178), RG('#c98f58', '#8a5a30', x - 44, x + 44, 178, 212), P('#c08a4a', (x - 74, 210), (x, 276), (x + 74, 210)), win(x - 34, x + 40, 206, 26, 16, 18, '#4a3320')]
    return o + [w for a, c in ((130, '#2f6fb0'), (230, '#f0b51f'), (330, '#d8483a'), (660, '#2f9f7c'), (760, '#d8483a'), (850, '#2f6fb0')) for w in umbrella(a, 10, 1.5, c)] + palms(50, 410, 620, 930, 980, h=140)
def stirrup():
    """The old lighthouse on its hill, zip lines and the new slides."""
    o = land(*GREEN, (0, 80), (200, 116), (380, 60), (700, 44), (1000, 50)) + sand(16) + lighthouse(180, 108, 180, 42) + [S('#59656e', 1.6, (210, 220), (930, 90)), *[w for x, u in ((430, 174), (640, 136)) for w in (S('#59656e', 1.4, (x, u + 6), (x, u - 14)), P('#d8483a', (x - 6, u - 14), (x + 8, u - 14), (x + 6, u - 34), (x - 5, u - 34)), P('#c98f68', *circle(x + 1, u - 8, 6)))], S('#8a6a48', 5, (930, 14), (930, 96))]
    x = 560; o += [S('#8d99a3', 4, (x - 24, 14), (x - 20, 190)), S('#8d99a3', 4, (x + 24, 14), (x + 20, 190)), P('#2f8fd0', (x - 32, 188), (x, 216), (x + 32, 188))] + tube_('#f0b51f', 11, (x + 16, 180), (x + 80, 160), (x + 60, 120), (x + 130, 90), (x + 110, 50), (x + 180, 20)) + tube_('#e0457f', 11, (x - 16, 176), (x - 80, 140), (x - 50, 100), (x - 110, 60), (x - 90, 20)) + tube_('#2f9f7c', 11, (x, 150), (x + 30, 100), (x - 6, 60), (x + 50, 20))
    return o + palms(40, 100, 340, 820, 890, 975)
def bimini():
    """The wreck of the concrete ship Sapona, and a big game fish."""
    x = 560; o = isle() + [G('#a89f92', '#6d655a', 96, 0, (x, 92), (x + 30, 0), (x + 330, 0), (x + 350, 70), (x + 300, 78), (x + 60, 84)), *[RG('#4f86a3', '#33586d', x + 50 + i * 42, x + 76 + i * 42, 14, 60) for i in range(6)], R_('#8f867a', x + 240, x + 300, 76, 126), S('#8f867a', 4, (x + 120, 80), (x + 124, 150))]
    c = '#2f5f9f'; o += [['p', flow([(130, 120), (190, 190), (290, 214), (390, 176), (440, 120), (380, 128), (290, 144), (200, 130)], True, .8), c], ['p', flow([(136, 118), (210, 144), (300, 156), (400, 142), (436, 120), (360, 122), (280, 134), (200, 122)], True, .8), '#dfe9ee'], S('#2b3a4a', 4, (434, 124), (520, 92)), P('#1f4478', (200, 184), (250, 268), (330, 206)), P('#1f4478', (146, 132), (86, 184), (112, 126), (92, 66), (142, 116)), P('#17212a', *circle(408, 146, 5)), P('#ccffffff', *circle(140, 10, 60, 8))]
    return o + palms(40, 470, 940, 985)
def bermuda():
    """The twin clock towers of the Dockyard, white stepped roofs, and Gibbs Hill light."""
    o = land(*GREEN, (0, 80), (200, 110), (500, 60), (1000, 70)) + lighthouse(150, 100, 200, 38, None, ('#ffffff', '#cfd8dd'), '#c5303c') + houses(20, 330, 6, 50, 54, ('#f7b9c2', '#fbe39a', '#a9dcd0', '#f7cda0', '#c3d3f0'), ('#ffffff',)) + houses(780, 990, 6, 50, 52, ('#f7cda0', '#a9dcd0', '#f7b9c2'), ('#ffffff',))
    c = ('#d9c79c', '#a38f62'); o += [H(*c, 390, 740, (390, 0), (390, 110), (740, 110), (740, 0)), P('#8d99a3', (384, 110), (400, 128), (730, 128), (746, 110)), win(410, 724, 86, 32, 14, 28, '#5f6a70'), win(410, 724, 40, 32, 14, 28, '#5f6a70')]
    for x in (440, 690): o += [H(*c, x - 28, x + 28, (x - 28, 0), (x - 28, 210), (x + 28, 210), (x + 28, 0)), R_('#c9b684', x - 32, x + 32, 206, 214), P('#ffffff', *circle(x, 182, 17)), S('#22303b', 2.4, (x, 182), (x, 194)), S('#22303b', 2.4, (x, 182), (x + 8, 180)), H('#efe2bd', '#b8a270', x - 17, x + 17, (x - 17, 214), (x - 17, 244), (x + 17, 244), (x + 17, 214)), *dome2(x, 244, 17, '#59656e')]
    return o
# Mexico and Central America
def progreso():
    """The longest pier in the world, flamingos, and the lighthouse."""
    return isle((0, 30), (500, 34), (1000, 30)) + lighthouse(820, 10, 230, 44) + houses(560, 780, 10, 48, 50) + houses(860, 990, 10, 48, 44) + [R_('#b9b09c', 0, 540, 60, 70), *[P('#a39a86', *[(x + a, u) for a, u in ((0, 0), (0, 40), (14, 56), (36, 56), (50, 40), (50, 0), (42, 0), (42, 36), (34, 46), (16, 46), (8, 36), (8, 0))]) for x in range(0, 520, 52)]] + flamingo(150, 62, 180) + flamingo(270, 62, 150, -1) + flamingo(400, 62, 200) + palms(560, 975)
def ensenada():
    """The giant flag over the harbor."""
    o = land('#c9b48f', '#a08a60', (0, 130), (260, 190), (560, 140), (800, 200), (1000, 150)) + houses(20, 980, 6, 46, 48, ('#fdf3d8', '#f7cda0', '#d3ecf0', '#f4f6f7', '#e8a08a')) + flag(470, 4, 306, 210, '#2f7a4a', tall=128)
    o = o[:-1]; k = 70; u = 306
    for i, c in enumerate(('#1f7a4a', '#f7f8f8', '#c5303c')): a = 473 + i * k; d = (0, 4, -3, 2)[i]; e = (0, 4, -3, 2)[i + 1]; o += [P(c, (a, u + d), (a + k, u + e), (a + k, u - 120 + e), (a, u - 120 + d))]
    return o + [['p', flow([(556, 244), (572, 268), (590, 262), (606, 268), (596, 240), (580, 226)], True, .8), '#8a5a34'], F('#2f7a4a', 4, (556, 236), (580, 218), (606, 236))] + palms(40, 420, 760, 940)
def cabo():
    """The Arch, at the very end of the land."""
    o = sand(10) + [G('#e0bd86', '#a8794a', 268, 0, (180, 0), (210, 90), (260, 150), (330, 200), (390, 262), (450, 250), (500, 262), (560, 214), (610, 150), (640, 80), (650, 0), (586, 0), (574, 70), (540, 126), (500, 142), (462, 118), (440, 60), (436, 0)), G('#d9b27a', '#9a6c40', 170, 0, (650, 0), (680, 70), (720, 140), (760, 168), (800, 120), (850, 60), (880, 0)), G('#e6c792', '#b0824f', 110, 0, (40, 0), (80, 60), (130, 108), (190, 70), (240, 0))]
    o += [S('#8f6238', 2.4, a, b) for a, b in (((300, 170), (330, 40)), ((370, 236), (390, 70)), ((250, 130), (270, 20)), ((600, 150), (616, 30)), ((750, 150), (740, 30)), ((780, 130), (800, 20)))] + [P('#7a5a44', *circle(780 + i * 26, 12, 16, 7)) for i in range(3)]
    return o + sail(930, 2, 120) + sail(100, 2, 80)
def mazatlan():
    """El Faro on its hill, and the divers' cliff."""
    return land('#c9b48f', '#a08a60', (0, 60), (400, 90), (1000, 70)) + [['g', flow([(120, 0), (200, 90), (300, 186), (350, 200), (400, 190), (500, 90), (600, 0)], False, .5) + ' Z', '#8a9a5f', '#5f7440', 30, 230]] + lighthouse(350, 196, 110, 32) + houses(560, 970, 6, 48, 48, ('#fbe39a', '#f7b9c2', '#a9dcd0', '#f7cda0')) + steeple(690, 6, 40, 210, '#fbe39a', '#f0b51f') + steeple(750, 6, 40, 210, '#fbe39a', '#f0b51f') + palms(40, 100, 560, 940)
def vallarta():
    """The church with the crown, under the Sierra Madre."""
    o = land('#7fa394', '#4f7a68', (0, 190), (240, 270), (500, 210), (760, 290), (1000, 200)) + land(*GREEN2, (0, 90), (300, 130), (700, 100), (1000, 130)) + houses(40, 960, 40, 42, 46, ('#ffffff',), ('#c9543f',)) + houses(20, 980, 4, 44, 48, ('#ffffff', '#fdf3d8'), ('#c9543f',)); x = 480; c = ('#d99a72', '#a5663f')
    o += [H(*c, x - 30, x + 30, (x - 30, 4), (x - 30, 134), (x + 30, 134), (x + 30, 4)), H(*c, x - 25, x + 25, (x - 25, 134), (x - 25, 186), (x + 25, 186), (x + 25, 134)), P('#4a3320', (x - 9, 142), (x - 9, 166), (x, 178, x + 9, 166), (x + 9, 142)), P('#4a3320', (x - 10, 74), (x - 10, 104), (x, 118, x + 10, 104), (x + 10, 74)), R_('#e6b08a', x - 33, x + 33, 130, 137), H(*c, x - 18, x + 18, (x - 18, 186), (x - 18, 214), (x + 18, 214), (x + 18, 186))]
    return o + [w for i in range(5) for w in (F('#e8c060', 4, (x - 20 + i * 10, 214), (x - 32 + i * 16, 240), (x, 264)),)] + [R_('#e8c060', x - 22, x + 22, 212, 219), P('#e8c060', *circle(x, 267, 6)), S('#e8c060', 3, (x, 270), (x, 288)), S('#e8c060', 3, (x - 6, 281), (x + 6, 281))] + palms(30, 370, 600, 960)
def lapaz():
    """The mushroom rock of Balandra."""
    return land('#c9a57a', '#a07a50', (0, 110), (260, 160), (500, 90), (760, 150), (1000, 120)) + sand(14) + [G('#d9b27a', '#8a5f3a', 200, 0, (470, 0), (474, 60), (462, 96), (400, 120), (380, 160), (420, 194), (500, 206), (580, 196), (616, 160), (590, 118), (524, 96), (516, 60), (524, 0)), S('#9a6c40', 2.4, (400, 150), (600, 150)), S('#9a6c40', 2, (420, 176), (580, 178)), G('#cfa56c', '#8a5f3a', 60, 0, (640, 0), (660, 40), (720, 60), (800, 40), (840, 0))] + [w for x, h in ((110, 120), (900, 140), (200, 80)) for w in (S('#3f7a4a', 14, (x, 14), (x, h)), F('#3f7a4a', 10, (x, h * .45), (x - 28, h * .5), (x - 28, h * .8)), F('#3f7a4a', 10, (x, h * .36), (x + 28, h * .42), (x + 28, h * .72)))]
def huatulco():
    """Green bays and the fishing boats."""
    return land('#7fa394', '#4f7a68', (0, 150), (260, 220), (520, 150), (780, 240), (1000, 160)) + land(*GREEN2, (0, 90), (240, 130), (460, 50), (700, 60), (1000, 130)) + sand(20) + [w for x in (460, 560, 660) for w in (hut(x, 74, 66, 14))] + [w for x, c in ((180, '#d8483a'), (300, '#2f8fd0'), (800, '#f0b51f')) for w in (P(c, (x - 44, 18), (x - 34, 2), (x + 34, 2), (x + 50, 22)), R_('#ffffff', x - 10, x + 14, 18, 34))] + palms(40, 100, 400, 760, 900, 970, h=150)
def acapulco():
    """The bay's hotels, and a diver off La Quebrada."""
    o = land('#8fae9a', '#5f8a6a', (0, 190), (300, 150), (640, 210), (1000, 170)) + skyline(380, 980, 80, 200, 4, 50, [('#ffffff', '#cfd8dd'), ('#fdf3d8', '#dcc8a0'), ('#f0ebe2', '#c2b9a8')]) + sand(12) + [G('#a8855a', '#6d5236', 276, 0, (0, 0), (0, 262), (120, 276), (190, 250), (206, 170), (230, 100), (250, 0)), S('#7a5c3a', 3, (60, 250), (90, 40)), S('#7a5c3a', 3, (150, 240), (170, 60)), S('#7a5c3a', 3, (196, 180), (216, 30))]
    return o + [S('#c98f68', 7, (270, 232), (312, 204)), S('#d8483a', 8, (283, 223), (294, 216)), S('#c98f68', 3.4, (300, 214), (346, 214)), S('#c98f68', 3.4, (302, 208), (330, 178)), P('#8a5a3a', *circle(320, 198, 8)), P('#ccffffff', *circle(330, 8, 30, 6))] + palms(420, 700, 960)
def roatan():
    """The chairlift at Mahogany Bay, over the jungle."""
    o = land(*SEAHILL, (0, 150), (260, 200), (560, 170), (800, 230), (1000, 180)) + land(*GREEN2, (0, 90), (300, 130), (700, 100), (1000, 120)) + sand(16) + [w for i in range(12) for w in palm(30 + i * 86, 50, 76 + i * 23 % 30, (8, -8)[i % 2])]
    o += [S('#59656e', 1.6, (60, 90), (330, 212), (640, 250), (960, 200)), S('#59656e', 1.6, (60, 80), (330, 202), (640, 240), (960, 190))] + [w for x, u in ((330, 216), (640, 254)) for w in (S('#8d99a3', 7, (x, 20), (x, u)), S('#8d99a3', 5, (x - 20, u), (x + 20, u)))]
    return o + [w for x, u in ((190, 142), (430, 218), (540, 234), (760, 234), (870, 216)) for w in (S('#59656e', 2.4, (x, u), (x, u - 40)), R_('#d8483a', x - 20, x + 20, u - 44, u - 38), S('#59656e', 2.4, (x - 20, u - 40), (x - 20, u - 22)), S('#f0b51f', 4, (x - 8, u - 38), (x - 8, u - 24)), S('#2f8fd0', 4, (x + 8, u - 38), (x + 8, u - 24)), P('#8a5a3a', *circle(x - 8, u - 19, 5)), P('#d9a684', *circle(x + 8, u - 19, 5)))] + palms(20, 980)
def belize():
    """The swing bridge town, a toucan and the Baron Bliss light."""
    return isle() + lighthouse(150, 10, 200, 44, ('#c5303c', '#94222c')) + houses(220, 420, 10, 50, 50) + houses(760, 960, 10, 50, 50) + toucan(560, 60, 1.3) + palms(40, 90, 975)
def trunk(x, up):
    """The tree a bird's branch belongs to."""
    return [P('#7a5a38', (x - 9, 0), (x - 7, up + 30), (x + 7, up + 30), (x + 12, 0))] + [P(c, *circle(x + a, up + b, w, h)) for a, b, w, h, c in ((-20, 46, 40, 24, '#2f7a44'), (26, 52, 44, 26, '#3f8f52'), (0, 72, 40, 24, '#4f9f5a'))]
def toucan(x, up, k=1):
    p = lambda *q: [(x + a * k, up + b * k) for a, b in q]
    return [S('#7a5a38', 9 * k, *p((-60, 6), (104, -4)))] + trunk(x + 108 * k, up) + [ P('#17191d', *p((26, 10), (70, -56), (52, -60), (10, 0))), ['p', flow(p((-30, 10), (-40, 70), (-20, 124), (16, 140), (40, 118), (40, 60), (24, 10)), True, .9), '#1b1e23'], ['p', flow(p((-34, 74), (-30, 118), (-8, 128), (8, 108), (-4, 78), (-20, 66)), True, .9), '#ffe45a'], ['g', flow(p((-22, 130), (-70, 138), (-122, 120), (-134, 96), (-110, 102), (-60, 108), (-20, 106)), True, .7), '#f0a51f', '#4fb84a', 0, 230], P('#c5303c', *p((-134, 98), (-124, 116), (-112, 104))), S('#2b3036', 1.6 * k, *p((-24, 116), (-128, 104))), P('#4fb84a', *circle(x - 6 * k, up + 122 * k, 11 * k)), P('#17191d', *circle(x - 6 * k, up + 122 * k, 5 * k)), P('#c5303c', *p((10, 12), (26, 4), (30, 16))), S('#5f8fc6', 4 * k, *p((-10, 14), (-14, 2))), S('#5f8fc6', 4 * k, *p((6, 12), (4, 0)))]
def harvest():
    """Norwegian's island in Belize: the lighthouse that zip lines start from."""
    o = isle() + lighthouse2(300, 10, 270, 64, '#2f6fb0', '#ffffff', '#c5303c', 5) + [S('#59656e', 2, (322, 214), (900, 90)), S('#8a6a48', 6, (900, 14), (900, 96))]
    return o + [w for x in (500, 700) for u in (214 - (x - 322) * .2145,) for w in (S('#59656e', 1.6, (x, u), (x, u - 18)), P('#e0457f', (x - 8, u - 18), (x + 8, u - 18), (x + 6, u - 42), (x - 6, u - 42)), P('#c98f68', *circle(x, u - 12, 7)))] + [w for x in (420, 530, 640, 760) for w in (hut(x, 80, 60, 12))] + palms(50, 110, 200, 860, 950, h=140)
def quetzal(x, up, k=1):
    p = lambda *q: [(x + a * k, up + b * k) for a, b in q]
    return trunk(x - 92 * k, up) + [S('#7a5a38', 8 * k, *p((-92, 4), (60, 0))), F('#1f9f6a', 9 * k, *p((14, 20), (34, -30), (20, -66))), F('#2fc08a', 5 * k, *p((8, 20), (22, -26), (4, -60))), ['p', flow(p((-26, 14), (-30, 62), (-8, 96), (18, 90), (28, 50), (14, 10)), True, .9), '#1fa06c'], ['p', flow(p((-28, 20), (-30, 54), (-8, 62), (4, 30), (-6, 10)), True, .9), '#d0303c'], P('#1fa06c', *circle(x - 12 * k, up + 100 * k, 19 * k)), P('#2fc08a', *p((-26, 112), (-10, 132), (6, 114))), P('#f0c02a', *p((-30, 104), (-46, 96), (-28, 94))), P('#17191d', *circle(x - 18 * k, up + 103 * k, 4 * k))]
def guatemala():
    """The quetzal, and the Castillo de San Felipe."""
    o = land('#7fa394', '#4f7a68', (0, 170), (300, 250), (600, 190), (1000, 230)) + land(*GREEN2, (0, 80), (400, 110), (1000, 90)) + sand(12)
    return o + fort(560, 340, 86) + quetzal(300, 90, 1.35) + palms(40, 110, 500, 930, 980, h=140)
def fort(x, w, h, c=('#d9c49a', '#a68a5c'), box=1):
    o = [G(*c, h, 0, (x - 12, 0), (x, h), (x + w, h), (x + w + 12, 0)), *[R_(mixed(c[0], t=.1), a, a + 14, h, h + 10) for a in range(int(x), int(x + w - 12), 24)], win(x + 20, x + w - 16, h * .6, 46, 15, 15, '#5a4629')]
    return o + [w for a in ((x + 2, x + w - 2) if box else ()) for w in (H(*c, a - 15, a + 15, (a - 13, h - 24), (a - 15, h), (a - 15, h + 40), (a + 15, h + 40), (a + 15, h), (a + 13, h - 24)), P(mixed(c[0]), (a - 19, h + 40), (a, h + 66), (a + 19, h + 40)), R_('#4a3a22', a - 3, a + 3, h + 12, h + 28))]
def limon():
    """The rain forest, with a toucan and a sloth's green."""
    return land('#7fa394', '#4f7a68', (0, 180), (260, 250), (560, 200), (1000, 260)) + land(*GREEN2, (0, 110), (300, 150), (700, 120), (1000, 150)) + [P('#2f5a40', (766, 10), (782, 196), (858, 196), (876, 10))] + falls(820, 44, 14, 190) + sand(12) + [w for i in range(9) if i != 6 and i != 7 for w in palm(30 + i * 118, 20, 90 + i * 37 % 50, (10, -10)[i % 2])] + toucan(430, 90, 1.5)
def puntarenas():
    """Arenal's cone, and the long pier."""
    return [['g', flow([(300, 0), (420, 110), (530, 250), (570, 268), (610, 250), (730, 110), (860, 0)], False, .4) + ' Z', '#7a8a86', '#3f7a52', -30, 200]] + [P('#aaf4f6f7', *circle(590 + i * 26, 284 + i * 7, 18 + i * 5, 12 + i * 2)) for i in range(4)] + land(*GREEN2, (0, 80), (300, 70), (700, 60), (1000, 90)) + sand(14) + houses(60, 280, 12, 44, 48) + palms(30, 340, 460, 720, 840, 960, h=140)
def caldera():
    """The scarlet macaws of the Pacific side."""
    def macaw(x, u, k):
        p = lambda *q: [(x + a * k, u + b * k) for a, b in q]
        return [P('#c5303c', *p((20, -6), (110, -50), (30, -20))), P('#2f6fd0', *p((26, -10), (96, -58), (22, -22))), ['p', flow(p((-34, 6), (0, 18), (30, 2), (24, -16), (-10, -12)), True, .9), '#d8283a'], P('#d8283a', *p((-8, 10), (10, 76), (26, 6))), P('#f0c02a', *p((4, 50), (18, 88), (24, 34))), P('#2f6fd0', *p((12, 66), (30, 104), (30, 36))), P('#d8283a', *circle(x - 38 * k, u + 8 * k, 14 * k)), P('#f7f1e0', *circle(x - 42 * k, u + 8 * k, 7 * k)), P('#2b2220', *p((-52, 10), (-62, -2), (-46, 0))), P('#17191d', *circle(x - 41 * k, u + 10 * k, 2.4 * k))]
    return land('#7fa394', '#4f7a68', (0, 120), (260, 180), (560, 130), (1000, 190)) + land(*GREEN2, (0, 70), (300, 100), (700, 80), (1000, 100)) + sand(16) + macaw(330, 200, 1.5) + macaw(590, 230, 1.2) + palms(40, 110, 180, 480, 760, 850, 960, h=150)
def colon():
    """The locks of the Panama Canal with a freighter in them."""
    o = land('#7fa394', '#4f7a68', (0, 110), (300, 150), (700, 120), (1000, 150)) + [RG('#d9d4c9', '#a69f90', 0, 1000, 0, 46), R_('#8f8778', 0, 1000, 44, 50), *[P('#6d757c', (x, 0), (x, 62), (x + 60, 54), (x + 60, 0)) for x in (250, 700)], *[S('#4a535b', 2, (x, 12 + i * 14), (x + 60, 10 + i * 13)) for x in (250, 700) for i in range(4)]]
    x = 340; o += [G('#c5402f', '#8f2a1c', 96, 46, (x, 96), (x + 14, 50), (x + 330, 50), (x + 340, 90)), *[R_(('#2f6fb0', '#e08a2f', '#2f9f7c', '#d8483a', '#c9d2d8')[(i * 3 + r_ * 2) % 5], x + 16 + i * 26, x + 41 + i * 26, 92 + r_ * 20, 111 + r_ * 20) for i in range(9) for r_ in range(3 + i % 3)], RG('#ffffff', '#cfd8dd', x + 262, x + 316, 90, 210), win(x + 268, x + 314, 202, 12, 7, 8, '#44586a'), *[win(x + 268, x + 314, u, 12, 5, 6, '#6d7f8b') for u in (184, 168, 152, 136, 120)], R_('#2f6fb0', x + 284, x + 300, 210, 232)]
    x = 860; return o + [H('#f7f3e8', '#cfc8b4', x - 60, x + 60, (x - 60, 50), (x - 60, 110), (x + 60, 110), (x + 60, 50)), P('#c5402f', (x - 72, 110), (x, 150), (x + 72, 110)), win(x - 50, x + 56, 94, 22, 12, 22, '#6d7f8b')] + [w for a in (150, 640) for w in (R_('#c9d2d8', a, a + 34, 50, 68), R_('#f0b51f', a + 4, a + 30, 68, 78))] + palms(40, 90, 780, 970, up=48, h=100)
def amador():
    """Panama City's towers, with the twisted one, and the Bridge of the Americas."""
    x = 700; return skyline(470, 990, 110, 260, 4, 38) + [H('#6fc0a8', '#3f8a78', x - 22, x + 22, *[(x - 22 + (i % 2) * 8, i * 27) for i in range(11)], (x, 304), *[(x + 14 + (i % 2) * 8, i * 27) for i in range(10, -1, -1)]), *[S('#bfe6d9', 1.4, (x - 18, 10 + i * 27), (x + 18, 30 + i * 27)) for i in range(10)]] + land(*SEAHILL, (0, 90), (200, 40), (460, 10), (1000, 14)) + (lambda q: [R_('#8d99a3', 0, 520, 80, 90), S('#7f8d98', 6, *q), S('#7f8d98', 3, *[(a, u - 24) for a, u in q]), *[S('#8d99a3', 2, (a, 84), (a, u)) for a, u in q], *[R_('#a39a86', a, a + 12, 0, 82) for a in (70, 420)]])([(80 + i * 30, 84 + 110 * math.sin(i / 11 * math.pi)) for i in range(12)]) + palms(30, 450, 960)
def cartagena():
    """The walls and the cathedral's yellow dome."""
    o = skyline(720, 990, 130, 240, 2, 38, [('#ffffff', '#cfd8dd')]) + houses(60, 700, 56, 62, 54, ('#f0b51f', '#e8745a', '#5f9fc6', '#f7cda0', '#e0607f', '#fdf3d8'), ('#c9543f',)); x = 380
    o += [H('#f0b85a', '#c08434', x - 36, x + 36, (x - 36, 56), (x - 36, 190), (x + 36, 190), (x + 36, 56)), R_('#f7e3b8', x - 40, x + 40, 186, 194), H('#f0b85a', '#c08434', x - 28, x + 28, (x - 28, 194), (x - 28, 226), (x + 28, 226), (x + 28, 194)), *dome2(x, 226, 28, '#e8745a'), P('#5a4629', (x - 10, 200), (x - 10, 216), (x, 224, x + 10, 216), (x + 10, 200)), P('#5a4629', (x - 12, 120), (x - 12, 152), (x, 166, x + 12, 152), (x + 12, 120)), S('#f7e3b8', 2.6, (x, 274), (x, 292)), S('#f7e3b8', 2.6, (x - 6, 285), (x + 6, 285))]
    return o + fort(0, 700, 62) + palms(720, 780, 950, up=4)
def marta():
    """The snow of the Sierra Nevada behind the beach."""
    return land('#eef4f8', '#8fa9bd', (0, 160), (240, 220), (480, 312), (620, 270), (800, 300), (1000, 190), hi=330) + land('#6f9f86', '#3f6f5a', (0, 110), (300, 170), (620, 150), (1000, 130)) + skyline(560, 900, 60, 140, 2, 44, [('#ffffff', '#cfd8dd'), ('#fdf3d8', '#dcc8a0')]) + isle() + [w for a in (300, 420) for w in umbrella(a, 10, 1.5)] + palms(40, 110, 220, 520, 940, h=150)
# The islands
def ochorios():
    """Dunn's River Falls, that people climb hand in hand."""
    o = land(*SEAHILL, (0, 190), (300, 250), (640, 210), (1000, 240)) + land(*GREEN2, (0, 150), (300, 210), (520, 190), (760, 90), (1000, 110)) + [w for i in range(7) for w in palm(30 + i * 34 + (i > 3) * 330, 70 if i < 4 else 60, 90, (8, -8)[i % 2])]
    for i in range(6): a, b_ = 300 - i * 16, 500 + i * 16; u = 172 - i * 30; o += [G('#ffffff', '#bfe3f2', u + 24, u - 10, (a + 14, u + 24), (b_ - 14, u + 24), (b_, u - 8), (a, u - 8)), *[P('#8f8578', *circle(a + 30 + k * 52 + i % 2 * 20, u - 6, 17, 9)) for k in range(4 + i // 3)], *[S('#9fd0e4', 1.6, (a + 40 + k * 34, u + 22), (a + 36 + k * 35, u)) for k in range(5)]]
    for i, (x, u) in enumerate(((360, 42), (384, 70), (410, 98), (436, 126))): o += [S(('#d8483a', '#f0b51f', '#2f6fd0', '#e0457f')[i], 11, (x, u + 6), (x, u + 22)), P('#8a5a3a', *circle(x, u + 34, 8)), S('#8a5a3a', 4, (x + 4, u + 20), (x + 22, u + 38))]
    return o + sand(12) + houses(640, 940, 10, 48, 50) + palms(600, 970, h=140)
def falmouth():
    """The Georgian town with its water square, and a doctor bird."""
    x, u = 520, 190; bird = [['p', flow([(x - 50, u), (x - 20, u + 22), (x + 20, u + 16), (x + 44, u - 14), (x + 8, u - 16), (x - 30, u - 14)], True, .9), '#1f9f6a'], P('#17191d', *circle(x - 52, u + 14, 17)), S('#d0303c', 5, (x - 68, u + 12), (x - 116, u + 2)), P('#2fc08a', (x - 6, u + 10), (x - 20, u + 86), (x + 30, u + 60), (x + 24, u + 10)), F('#17191d', 5, (x + 36, u - 8), (x + 90, u - 40), (x + 104, u - 110)), F('#17191d', 5, (x + 34, u - 12), (x + 70, u - 60), (x + 66, u - 116)), P('#ffffff', *circle(x - 57, u + 18, 3))]
    return land(*SEAHILL, (0, 100), (300, 140), (700, 110), (1000, 150)) + sand(12) + houses(40, 400, 10, 62, 60, ('#f7f3e8', '#fdf3d8', '#e8c9a8', '#d3ecf0'), ('#8a4a3a',)) + houses(640, 960, 10, 62, 60, ('#fdf3d8', '#f7f3e8', '#f7cda0'), ('#8a4a3a',)) + bird + palms(20, 420, 620, 980)
def montego():
    """Rafts on the river, and Rose Hall's great house on the hill."""
    o = land(*SEAHILL, (0, 170), (300, 210), (700, 170), (1000, 200)) + land(*GREEN2, (0, 90), (300, 130), (560, 136), (800, 90), (1000, 100)) + sand(14); x = 330
    o += [H('#e6d3ab', '#b0955f', x, x + 220, (x, 126), (x, 200), (x + 220, 200), (x + 220, 126)), P('#59656e', (x - 10, 200), (x + 36, 234), (x + 184, 234), (x + 230, 200)), win(x + 14, x + 214, 190, 26, 13, 20, '#54666f'), win(x + 14, x + 214, 158, 26, 13, 22, '#54666f'), R_('#f7f3e8', x + 96, x + 126, 126, 152)]
    return o + [w for a in (180, 660, 760) for w in umbrella(a, 10, 1.6, '#2f9f7c', '#f0c02a')] + palms(40, 110, 290, 600, 850, 950, h=150)
def labadee():
    """Royal Caribbean's cove in Haiti: the Dragon coaster, and the long zip line."""
    o = land(*SEAHILL, (0, 230), (240, 280), (520, 200), (1000, 240)) + land(*GREEN2, (0, 150), (260, 190), (540, 110), (1000, 130)) + sand(18) + [S('#59656e', 2, (120, 250), (960, 60)), S('#59656e', 2, (130, 250), (970, 60))] + [w for x in (360, 560) for u in (250 - (x - 120) * .226,) for w in (P('#f0b51f', (x - 8, u - 6), (x + 8, u - 6), (x + 30, u - 22), (x + 24, u - 28)), P('#8a5a3a', *circle(x - 8, u - 12, 7)))]
    return o + [F('#c5402f', 7, (560, 24), (610, 120), (680, 150), (740, 100), (780, 60), (840, 110), (900, 120), (940, 60)), *[S('#8d99a3', 3, (x, 14), (x, u)) for x, u in ((590, 84), (640, 142), (700, 142), (760, 78), (820, 92), (880, 124), (926, 88))], R_('#2f6fd0', 646, 690, 152, 164), P('#c98f68', *circle(660, 172, 7)), P('#8a5a3a', *circle(678, 172, 7))] + hut(300, 90, 76, 14) + hut(410, 70, 64, 14) + palms(40, 110, 240, 520, 975, h=150)
def puertoplata():
    """The cable car up Isabel de Torres, with Christ on the top, and Fort San Felipe."""
    o = [['g', flow([(-20, 60), (200, 120), (440, 236), (560, 266), (680, 232), (860, 120), (1020, 80)], False, .5) + ' L 1020 240 L -20 240 Z', '#5fa86a', '#2f6a44', -40, 220]] + [S('#e9ecec', 9, (560, 262), (560, 308)), S('#e9ecec', 6, (536, 298), (584, 298)), P('#e9ecec', *circle(560, 314, 6)), S('#59656e', 2, (80, 40), (520, 256)), R_('#59656e', 66, 96, 4, 50)]
    o += [w for x in (230, 400) for u in (40 + (x - 80) * .49,) for w in (S('#59656e', 2.4, (x, u), (x, u - 14)), G('#f0b51f', '#c98a1c', u - 14, u - 50, (x - 26, u - 16), (x - 30, u - 48), (x + 30, u - 48), (x + 26, u - 16)), win(x - 23, x + 24, u - 22, 16, 13, 14, '#dfeef4'))]
    return o + houses(560, 800, 8, 46, 48, ('#fbe39a', '#f7b9c2', '#a9dcd0')) + fort(830, 130, 70) + palms(20, 330, 520, 980)
def laromana():
    """Altos de Chavon: a stone village above the river."""
    o = land(*SEAHILL, (0, 100), (400, 140), (1000, 110)) + [G('#b8a07a', '#7a6648', 120, 0, (240, 0), (270, 104), (420, 118), (820, 114), (880, 60), (920, 0))] + houses(280, 420, 104, 50, 46, ('#c9b48f', '#b8a07a'), ('#b8643a',)) + houses(640, 840, 104, 50, 48, ('#c9b48f', '#b8a07a'), ('#b8643a',)); x = 520
    return o + [H('#d2bd96', '#96805a', x - 60, x + 70, (x - 60, 110), (x - 60, 176), (x, 214), (x + 70, 176), (x + 70, 110)), P('#4a3a22', (x - 14, 110), (x - 14, 140), (x + 2, 158, x + 18, 140), (x + 18, 110)), P('#4a3a22', *circle(x + 2, 180, 9)), H('#d2bd96', '#96805a', x - 26, x + 30, (x - 26, 200), (x - 26, 248), (x + 2, 262), (x + 30, 248), (x + 30, 200)), *[P('#4a3a22', (x + a - 7, 212), (x + a - 7, 230), (x + a, 238, x + a + 7, 230), (x + a + 7, 212)) for a in (-10, 14)]] + sand(10) + palms(40, 110, 180, 460, 610, 940, h=140)
def santodomingo():
    """Alcazar de Colon and the Ozama Fort."""
    o = skyline(20, 980, 80, 160, 5, 46, [('#ffffff', '#cfd8dd'), ('#fdf3d8', '#dcc8a0')]); x = 200; c = ('#e6d3ab', '#b0955f')
    o += [H(*c, x, x + 330, (x, 6), (x, 130), (x + 330, 130), (x + 330, 6))] + [P('#6d5a3a', (x + 66 + i * 40, 10 + r_ * 62), (x + 66 + i * 40, 40 + r_ * 62), (x + 80 + i * 40, 58 + r_ * 62, x + 94 + i * 40, 40 + r_ * 62), (x + 94 + i * 40, 10 + r_ * 62)) for i in range(5) for r_ in (0, 1)] + [R_('#cbb283', x + a, x + a + 12, 130, 140) for a in range(0, 320, 20)] + [win(x + 12, x + 54, 110, 24, 12, 18, '#6d5a3a'), win(x + 284, x + 326, 110, 24, 12, 18, '#6d5a3a')]
    x = 690; return o + land(*GREEN2, (0, 10), (1000, 10)) + [H(*c, x - 54, x + 54, (x - 54, 6), (x - 54, 236), (x + 54, 236), (x + 54, 6)), *[R_('#cbb283', x - 58 + i * 21, x - 45 + i * 21, 236, 252) for i in range(6)], *[H(*c, a - 11, a + 11, (a - 11, 180), (a - 11, 256), (a + 11, 256), (a + 11, 180)) for a in (x - 54, x + 54)], win(x - 30, x + 40, 190, 34, 12, 24, '#4a3a22'), win(x - 30, x + 40, 110, 34, 12, 24, '#4a3a22')] + palms(40, 130, 580, 830, 960, up=6)
def samana():
    """Humpback whales come here every winter; the footbridge to the little cays."""
    def arches(q): return [F('#e9ecec', 6, *q), F('#e9ecec', 2, *[(x, u + 12) for x, u in q]), *[S('#dfe5e8', 5, (x, 0), (x, u)) for x, u in q[1:-1]]]
    return land(*SEAHILL, (0, 160), (300, 220), (640, 170), (1000, 210)) + land(*GREEN2, (0, 90), (300, 110), (520, 40), (760, 20), (1000, 110)) + arches([(470, 60), (560, 74), (650, 80), (740, 78), (830, 72), (920, 70)]) + sand(8) + tail2(290, 6, 210) + houses(20, 160, 8, 44, 46) + palms(30, 170, 480, 940, 980)
def caborojo():
    """The Eagles' Bay: red cliffs and empty beaches."""
    return land('#d98a5a', '#a5532f', (0, 200), (200, 224), (400, 160), (540, 70), (1000, 40)) + [F('#b8643a', 3, (0, 150), (180, 170), (380, 116), (500, 50)), F('#e8a878', 3, (0, 110), (180, 124), (360, 84), (470, 30))] + land(*GREEN, (0, 40), (360, 44), (1000, 40)) + sand(22) + flamingo(560, 14, 150) + flamingo(650, 14, 120, -1) + [w for a in (760, 850) for w in umbrella(a, 14, 1.5, '#2f8fd0')] + palms(70, 420, 940, 985)
def grandturk():
    """John Glenn's capsule, that came down off this island, and the old lighthouse."""
    x = 500; o = isle() + lighthouse(180, 10, 210, 40, None, ('#ffffff', '#cfd8dd'), '#59656e') + houses(230, 380, 10, 44, 50, ('#ffffff', '#d3ecf0'), ('#c9543f',)) + [R_('#b9c2c8', x - 90, x + 90, 10, 30), S('#8d99a3', 6, (x - 60, 30), (x - 44, 62)), S('#8d99a3', 6, (x + 60, 30), (x + 44, 62))]
    o += [H('#59656e', '#22282e', x - 72, x + 72, (x - 72, 74), (x - 28, 190), (x + 28, 190), (x + 72, 74)), P('#a8703c', (x - 74, 76), (x - 60, 60, x, 56), (x + 60, 60, x + 74, 76)), H('#59656e', '#22282e', x - 26, x + 26, (x - 26, 190), (x - 26, 228), (x + 26, 228), (x + 26, 190)), R_('#59656e', x - 18, x + 18, 228, 246), *[S('#8d99a3', 1.2, (x - 70 + i * 14, 78), (x - 27 + i * 5.4, 188)) for i in range(11)], P('#dfeef4', (x - 13, 122), (x - 9, 148), (x + 9, 148), (x + 13, 122)), fit(x - 40, 84, 13, 80, '#ffffff', 'UNITED STATES'), fit(x - 36, 104, 14, 72, '#ffffff', 'Friendship')]
    return o + [w for a in (640, 740) for w in umbrella(a, 10, 1.5)] + hut(810, 80, 76, 12) + palms(40, 100, 420, 920, 975, h=140)
def stcroix():
    """The red Fort Frederik."""
    return land(*SEAHILL, (0, 90), (300, 150), (640, 120), (1000, 160)) + land(*GREEN, (0, 50), (500, 60), (1000, 50)) + sand(12) + fort(320, 340, 100, ('#d0584a', '#96352a')) + [H('#e06a5a', '#a03a2e', 400, 580, (400, 100), (400, 156), (580, 156), (580, 100)), P('#ffffff', (392, 156), (410, 174), (570, 174), (588, 156)), win(414, 574, 142, 28, 14, 24, '#ffffff')] + flag(490, 170, 110, 60, '#ffffff') + [P('#f0c02a', *circle(520, 260, 8))] + houses(60, 300, 10, 48, 48) + houses(720, 940, 10, 48, 50) + palms(30, 290, 700, 960)
def tortola():
    """Green hills straight out of the sea, and the yachts of the BVI."""
    return land(*SEAHILL, (0, 220), (200, 280), (440, 220), (700, 300), (1000, 220)) + land(*GREEN2, (0, 120), (240, 170), (520, 130), (800, 180), (1000, 140)) + houses(100, 520, 30, 34, 42) + houses(560, 900, 50, 34, 42) + sand(8) + sail(130, 2, 190) + sail(330, 2, 230, '#ffffff', '#c5303c') + sail(560, 2, 200, '#fdf6e6', '#2f7a44') + sail(740, 2, 240) + sail(910, 2, 180, '#ffffff', '#f0b51f')
def kitts():
    """Brimstone Hill, and the sugar train."""
    o = land('#7fa394', '#4f7a68', (0, 160), (260, 230), (520, 304), (760, 220), (1000, 150)) + land(*GREEN2, (0, 90), (240, 150), (460, 90), (1000, 80)) + [G('#a89a80', '#6d6048', 206, 120, (140, 110), (160, 190), (320, 190), (340, 110)), *[R_('#b8aa90', a, a + 14, 190, 200) for a in range(160, 312, 24)], S('#dfe5e8', 2.6, (240, 190), (240, 250)), R_('#2f7a4a', 242, 286, 226, 248), win(176, 312, 168, 32, 14, 14, '#4a3a22')]
    o += [R_('#8a7a62', 0, 1000, 52, 58), *[S('#6d5236', 4, (x, 0), (x, 54)) for x in range(20, 1000, 44)]]
    for i in range(5): x = 420 + i * 112; c = ('#2f8fa0', '#f0b51f')[i % 2]; o += [H(c, mixed(c), x, x + 104, (x, 66), (x, 92), (x + 104, 92), (x + 104, 66)), R_('#ffffff', x + 4, x + 100, 92, 112), win(x + 8, x + 100, 110, 16, 10, 16, '#54666f'), P('#f4f6f7', (x - 2, 112), (x + 8, 122), (x + 96, 122), (x + 106, 112)), P('#22282e', *circle(x + 24, 64, 7)), P('#22282e', *circle(x + 80, 64, 7))]
    x = 316; o += [H('#2f6fb0', '#1b3f6d', x, x + 94, (x, 66), (x, 90), (x + 50, 90), (x + 50, 118), (x + 94, 118), (x + 94, 66)), win(x + 56, x + 92, 112, 18, 13, 14, '#dfeef4'), P('#22282e', *circle(x + 20, 64, 7)), P('#22282e', *circle(x + 70, 64, 7)), R_('#22282e', x + 16, x + 26, 90, 104)]
    return o + palms(30, 90, 970, up=60, h=90)
def antigua():
    """The cathedral's twin towers in St. John's, and a windmill of the old sugar days."""
    o = land(*SEAHILL, (0, 120), (300, 160), (700, 130), (1000, 170)) + houses(20, 980, 30, 46, 50) + sand(8); x = 470; c = ('#e9e2d0', '#b3a98e')
    o += [H(*c, x - 90, x + 90, (x - 90, 20), (x - 90, 130), (x, 160), (x + 90, 130), (x + 90, 20)), *[w for a in (x - 66, x + 66) for w in (H(*c, a - 25, a + 25, (a - 25, 20), (a - 25, 206), (a + 25, 206), (a + 25, 20)), R_('#f7f3e8', a - 29, a + 29, 200, 208), P('#4a5560', (a - 12, 156), (a - 12, 180), (a, 194, a + 12, 180), (a + 12, 156)), *dome2(a, 208, 24, '#8d99a3', 12))], P('#4a5560', (x - 13, 20), (x - 13, 60), (x, 78, x + 13, 60), (x + 13, 20)), P('#4a5560', *circle(x, 116, 13))]
    x = 810; return o + [H('#c9b48f', '#8f7a56', x - 42, x + 42, (x - 42, 8), (x - 26, 150), (x + 26, 150), (x + 42, 8)), P('#8a6a48', (x - 30, 148), (x, 180), (x + 30, 148)), *[S('#7a5a38', 5, (x, 160), (x + 100 * math.cos(t), 160 + 100 * math.sin(t))) for t in (.5, 2.07, 3.64, 5.21)], *[S('#e9e2d0', 12, (x + 34 * math.cos(t), 160 + 34 * math.sin(t)), (x + 94 * math.cos(t), 160 + 94 * math.sin(t))) for t in (.6, 2.17, 3.74, 5.31)]] + palms(40, 300, 640, 960)
def dominica():
    """The nature island: steep forest, Trafalgar's twin falls and a sperm whale."""
    o = land('#7fa394', '#4f7a68', (0, 200), (220, 290), (440, 220), (640, 312), (860, 230), (1000, 270)) + land(*GREEN2, (0, 140), (260, 200), (500, 170), (760, 210), (1000, 150)) + [P('#2f5a40', (560, 20), (580, 196), (740, 200), (760, 20))] + falls(620, 34, 20, 196) + falls(700, 24, 20, 180) + [w for i in range(12) for w in palm(20 + i * 86, 30 + i * 17 % 50, 60, (6, -6)[i % 2]) if not 520 < 20 + i * 86 < 780]
    return o + [['g', flow([(110, 6), (130, 60), (200, 82), (330, 70), (420, 30), (440, 6)], False, .6) + ' Z', '#59656e', '#33404a', 150, 230], P('#17191d', *circle(180, 30, 4)), S('#59707c', 3, (120, 24), (190, 20)), F('#e9f4f8', 6, (146, 80), (136, 124), (104, 140)), F('#e9f4f8', 6, (146, 80), (150, 130), (176, 144))] + houses(800, 980, 6, 42, 44)
def martinique():
    """Mount Pelee, and the Schoelcher library's dome."""
    o = [['g', flow([(60, 0), (220, 110), (380, 240), (460, 268), (560, 240), (760, 110), (960, 20)], False, .5) + ' Z', '#7f9f8a', '#3f7a52', -30, 210]] + [P('#aaf4f6f7', *circle(470 + i * 34, 262 + i * 5, 34, 12)) for i in (-1, 0, 1, 2)] + houses(20, 340, 8, 50, 52, ('#fbe39a', '#f7cda0', '#f7f3e8', '#e8745a')) + houses(680, 980, 8, 50, 50, ('#f7f3e8', '#a9dcd0', '#fbe39a')) + sand(8); x = 510
    o += [H('#f0d9a0', '#bf9a58', x - 110, x + 110, (x - 110, 6), (x - 110, 96), (x + 110, 96), (x + 110, 6)), R_('#c5503c', x - 114, x + 114, 92, 102), *[P('#4f8fa3', (x - 98 + i * 34, 20), (x - 98 + i * 34, 60), (x - 86 + i * 34, 80, x - 74 + i * 34, 60), (x - 74 + i * 34, 20)) for i in range(6)], H('#e0b86a', '#a8803c', x - 54, x + 54, (x - 54, 102), (x - 54, 134), (x + 54, 134), (x + 54, 102)), *dome2(x, 134, 54, '#5f9fae'), *[F('#e9d9a0', 2, (x + a, 136), (x + a * .8, 172), (x, 194)) for a in (-44, -22, 0, 22, 44)]]
    return o + steeple(240, 20, 40, 210, '#f7e7c8', '#59656e') + palms(40, 370, 650, 960)
def guadeloupe():
    """La Soufriere steaming, and the Memorial's silver lace on the harbor."""
    o = [['g', flow([(420, 0), (560, 120), (680, 240), (740, 262), (800, 240), (920, 130), (1040, 40)], False, .5) + ' L 1040 230 Z', '#7f9f8a', '#3f7a52', -30, 210]] + [P('#aaf4f6f7', *circle(750 + i * 24, 280 + i * 8, 18 + i * 5, 11 + i * 2)) for i in range(4)] + land(*GREEN2, (0, 40), (1000, 50)) + sand(8)
    o += [H('#3a434c', '#22282e', 100, 520, (100, 8), (100, 104), (520, 124), (520, 8)), F('#dfe5e8', 9, (80, 60), (180, 116), (300, 96), (420, 150), (540, 110)), F('#dfe5e8', 7, (90, 104), (200, 70), (320, 134), (440, 104), (530, 140)), F('#c3ced5', 6, (110, 30), (220, 100), (340, 70), (460, 120), (536, 70)), win(120, 510, 40, 26, 14, 18, '#f7e7b8')]
    return o + houses(580, 960, 8, 48, 50) + palms(40, 560, 980, h=150)
def lucia():
    """The Pitons."""
    return [['g', flow([(120, 0), (190, 90), (250, 220), (296, 306), (330, 300), (390, 200), (450, 90), (520, 20), (560, 0)], False, .35) + ' Z', '#5f9f6f', '#2f6a44', -90, 200], ['g', flow([(470, 0), (540, 70), (610, 190), (660, 272), (700, 268), (770, 180), (840, 80), (930, 0)], False, .35) + ' Z', '#6fae7a', '#357548', -60, 210], F('#8f9a86', 4, (300, 296), (280, 220), (240, 130)), F('#8f9a86', 4, (326, 290), (350, 200), (400, 110)), F('#8f9a86', 4, (668, 262), (640, 180), (590, 100)), F('#8f9a86', 4, (694, 260), (730, 170), (780, 90))] + land(*GREEN2, (0, 70), (200, 40), (500, 26), (800, 40), (1000, 80)) + sand(12) + hut(470, 70, 60, 10) + hut(560, 50, 46, 10) + sail(860, 2, 120) + palms(30, 90, 420, 660, 960, h=120)
def vincent():
    """La Soufriere of Saint Vincent, and the arches of Kingstown."""
    o = [['g', flow([(40, 0), (200, 130), (330, 250), (400, 240), (460, 252), (600, 130), (760, 20)], False, .5) + ' Z', '#6f9f7a', '#2f6a44', -20, 220]] + [P('#aaf4f6f7', *circle(400 + i * 24, 262 + i * 8, 18 + i * 5, 11 + i * 2)) for i in range(4)] + land(*GREEN2, (0, 80), (400, 60), (800, 110), (1000, 140)) + sand(8); x = 560
    o += [H('#d9a07a', '#a5663f', x, x + 300, (x, 8), (x, 92), (x + 300, 92), (x + 300, 8)), P('#c5402f', (x - 8, 92), (x + 20, 118), (x + 280, 118), (x + 308, 92)), *[P('#f7f3e8', (x + 14 + i * 40, 8), (x + 14 + i * 40, 34), (x + 27 + i * 40, 52, x + 40 + i * 40, 34), (x + 40 + i * 40, 8)) for i in range(7)], win(x + 14, x + 294, 82, 40, 18, 18, '#f7f3e8')] + steeple(x + 150, 90, 40, 160, '#d9a07a', '#59656e')
    return o + houses(100, 540, 8, 44, 48) + palms(40, 540, 900, 970)
def barbados():
    """A flying fish over the Careenage, and the Parliament with its clock."""
    o = land(*GREEN, (0, 60), (1000, 60)) + sand(8) + houses(20, 260, 8, 50, 52) + houses(760, 980, 8, 50, 50); x = 560; c = ('#d9cba8', '#a39470')
    o += [H(*c, x - 150, x + 150, (x - 150, 6), (x - 150, 90), (x + 150, 90), (x + 150, 6)), P('#c5402f', (x - 156, 90), (x - 136, 112), (x + 136, 112), (x + 156, 90)), *[P('#54666f', (x - 136 + i * 34, 16), (x - 136 + i * 34, 52), (x - 125 + i * 34, 72, x - 114 + i * 34, 52), (x - 114 + i * 34, 16)) for i in range(9)], H(*c, x - 30, x + 30, (x - 30, 6), (x - 30, 206), (x + 30, 206), (x + 30, 6)), *[R_('#cbbd98', x - 33 + i * 18, x - 21 + i * 18, 206, 220) for i in range(4)], P('#ffffff', *circle(x, 176, 17)), S('#22303b', 2.4, (x, 176), (x, 189)), S('#22303b', 2.4, (x, 176), (x + 8, 174))]
    c = '#4f8fc0'; return o + [P('#bfd9ec', (270, 226), (190, 304), (320, 262)), P('#a9cbe4', (300, 214), (330, 296), (350, 232)), ['p', flow([(170, 190), (220, 212), (310, 236), (380, 246), (392, 236), (330, 206), (230, 186)], True, .9), c], ['p', flow([(190, 190), (300, 206), (380, 236), (320, 204), (230, 185)], True, .8), '#eef4f7'], P(mixed(c), (180, 198), (126, 218), (150, 188), (116, 150), (184, 186)), P('#17191d', *circle(368, 238, 5))] + palms(30, 290, 740, 970)
def grenada():
    """St. George's round its horseshoe harbor, with the fort and the nutmeg."""
    o = land(*SEAHILL, (0, 200), (260, 260), (600, 210), (1000, 250)) + land(*GREEN2, (0, 160), (220, 190), (460, 90), (720, 110), (1000, 170)) + houses(40, 980, 70, 34, 42, ('#ffffff', '#fbe39a', '#f7b9c2', '#f7cda0'), ('#d8483a',)) + houses(20, 980, 34, 38, 44, ('#fdf3d8', '#ffffff', '#a9dcd0'), ('#d8483a',)) + houses(240, 980, 2, 40, 46, ('#f7cda0', '#fbe39a', '#d3ecf0', '#ffffff'), ('#d8483a',)) + steeple(520, 60, 38, 200, '#e9d9b8', '#59656e')
    return o + [G('#a89a80', '#6d6048', 200, 0, (0, 0), (0, 196), (180, 200), (220, 0)), *[R_('#b8aa90', a, a + 14, 198, 210) for a in range(0, 170, 24)], S('#dfe5e8', 2.6, (90, 200), (90, 262)), R_('#c5303c', 92, 138, 234, 258), P('#f0c02a', *circle(115, 246, 7)), win(20, 170, 160, 40, 15, 15, '#4a3a22')] + [w for x, c in ((420, '#d8483a'), (620, '#2f8fd0'), (800, '#f0b51f')) for w in (P(c, (x - 36, 14), (x - 28, 0), (x + 28, 0), (x + 40, 16)), S('#8a6a48', 3, (x, 12), (x, 60)))]
def spain():
    """The Red House, a steel pan and the Northern Range."""
    o = land('#7fa394', '#4f7a68', (0, 190), (300, 250), (640, 200), (1000, 240)) + skyline(830, 990, 110, 220, 3, 46) + sand(8); x = 300
    o += [H('#c5503c', '#8f3426', x - 190, x + 190, (x - 190, 6), (x - 190, 96), (x + 190, 96), (x + 190, 6)), R_('#f7f3e8', x - 196, x + 196, 92, 102), *[P('#f7f3e8', (x - 176 + i * 42, 18), (x - 176 + i * 42, 58), (x - 163 + i * 42, 78, x - 150 + i * 42, 58), (x - 150 + i * 42, 18)) for i in range(9)], H('#c5503c', '#8f3426', x - 46, x + 46, (x - 46, 100), (x - 46, 138), (x + 46, 138), (x + 46, 100)), *dome2(x, 138, 46, '#4f9f86', 10)]
    x = 680; return o + [S('#8d99a3', 5, (x - 70, 6), (x - 48, 96)), S('#8d99a3', 5, (x + 70, 6), (x + 48, 96)), G('#e9eef1', '#8d99a3', 116, 50, (x - 76, 108), (x - 60, 60, x, 54), (x + 60, 60, x + 76, 108)), P('#c3ced5', *circle(x, 108, 76, 17)), *[P('#8d99a3', *circle(x + a, 108 + b, 14, 5)) for a, b in ((-42, 2), (0, 7), (42, 2), (-20, -6), (22, -6))], S('#8a5a34', 4, (x - 40, 176), (x - 12, 118)), S('#8a5a34', 4, (x + 60, 180), (x + 26, 116)), P('#d8483a', *circle(x - 11, 117, 6)), P('#d8483a', *circle(x + 25, 115, 6))] + palms(40, 85, 535, 960)
def tobago():
    """Pigeon Point: the thatched jetty."""
    x = 520; return land(*GREEN2, (0, 100), (240, 130), (460, 50), (1000, 40)) + sand(20) + [S('#7a5a38', 6, (a, 0), (a, 44)) for a in range(330, 680, 34)] + [R_('#a8794a', 300, 700, 42, 52), *[S('#7a5a38', 7, (x + a, 52), (x + a, 126)) for a in (-90, -30, 30, 90)], P('#b98a4e', (x - 140, 112), (x - 110, 158), (x + 110, 158), (x + 140, 112)), P('#a07238', (x - 72, 152), (x, 216), (x + 72, 152)), *[S('#8a6232', 2, (x - 120 + i * 24, 114), (x - 96 + i * 19, 156)) for i in range(11)]] + palms(40, 110, 200, 270, 780, 860, 940, h=190)
def aruba():
    """The Dutch gables of Oranjestad, a divi-divi tree and the California lighthouse."""
    o = isle((0, 40), (200, 66), (400, 36), (1000, 34)) + lighthouse(150, 40, 220, 40, None, ('#e6d3ab', '#b0955f'), '#59656e') + gables(420, 860, 12, 80)
    return o + [F('#7a5a38', 12, (300, 10), (296, 60), (326, 90), (330, 100)), *[['p', flow([(296 + a, 92 + b), (340 + a, 122 + b), (410 + a, 116 + b), (430 + a, 100 + b), (360 + a, 90 + b)], True, .9), c] for a, b, c in ((0, 0, '#3f8a4a'), (-14, 18, '#4f9f5a'), (24, 24, '#3f8a4a'))]] + palms(50, 890, 960)
def gables(x0, x1, up, h, cs=('#e8745a', '#4f9fc0', '#f0c04a', '#7fc4a0', '#f2a0a8', '#e09a4a', '#8fb0e0')):
    """Dutch houses, each with its curly gable."""
    o, x, i = [], x0, 0
    while x < x1 - 30:
        w = 52 + i * 17 % 22; k = h * (.82 + i * 29 % 9 * .05); c = cs[i % len(cs)]; m = x + w / 2; t = up + k
        o += [H(c, mixed(c), x, x + w - 2, (x, up), (x, t), (x + w - 2, t), (x + w - 2, up)), P(c, (x, t), (x + 2, t + 14, x + w * .22, t + 14), (x + w * .22, t + 30, m - 6, t + 32), (m, t + 42), (m + 5, t + 32), (x + w * .78, t + 30, x + w * .78, t + 14), (x + w - 4, t + 14, x + w - 2, t)), F('#ffffff', 3, (x + 1, t), (x + w * .22, t + 15), (m, t + 40), (x + w * .78, t + 15), (x + w - 3, t)), S('#ffffff', 2.4, (x, t), (x + w - 2, t)), *[win(x + 7, x + w - 6, u, 15, 9, 14, '#ffffff') for u in range(int(t) - 8, int(up) + 16, -26)], *[win(x + 9, x + w - 6, u - 2, 15, 5, 10, '#44586a') for u in range(int(t) - 8, int(up) + 16, -26)], P('#44586a', *circle(m, t + 18, 5))]
        x += w; i += 1
    return o
def curacao():
    """The Handelskade in all its colors, and the high Juliana bridge."""
    return [F('#8d99a3', 12, (-10, 196), (200, 232), (500, 246), (800, 232), (1010, 196)), *[H('#b9c2c8', '#7f8a93', x - 10, x + 10, (x - 14, 0), (x - 8, u), (x + 8, u), (x + 14, 0)) for x, u in ((150, 222), (850, 222))]] + gables(170, 850, 0, 128) + palms(40, 100, 890, 960, up=0)
def bonaire():
    """Pink salt pans with their white pyramids, and flamingos."""
    return [G('#f7c3cc', '#e59aa8', 30, 0, (0, 0), (0, 26), (1000, 30), (1000, 0)), *[H('#ffffff', '#cfd8dd', x - w, x + w, (x - w, 24), (x, 24 + w * .95), (x + w, 24)) for x, w in ((640, 130), (820, 150), (960, 110), (520, 90))]] + flamingo(160, 14, 230) + flamingo(300, 14, 190, -1) + flamingo(420, 14, 210) + sand(8) + palms(50, 90)
def castaway():
    """Disney's older island: Pelican Plunge, two pale slides round a wooden platform on piles out in the water."""
    wood, dark, cream = '#a0623c', '#6a3d24', '#f2e3a0'; x = 500
    o = isle() + palms(40, 110, 180, 250, 780, 850, 920, 980, h=130) + [P('#cc7fd6da', *circle(x, 6, 250, 14))]
    o += [w for u, r in ((204, 78), (146, 96), (92, 112)) for w in tube_('#c9b566', 17, (x - r, u - 6), (x, u + 20), (x + r, u - 8))]                      # What goes round behind.
    o += [S(wood if i % 2 else dark, 9, (x - 150 + i * 27, 0), (x - 150 + i * 27, 58 + i * 31 % 22)) for i in range(12)] + [RG(wood, dark, x - 160, x + 160, 38, 50)]
    o += [S(dark, 6, (x + a, 44), (x + a, 236)) for a in (-44, 0, 44)] + [S(wood, 3, (x - 44, 54 + i * 44), (x + 44, 88 + i * 44)) for i in range(4)] + [R_(wood, x - 60, x + 60, u, u + 8) for u in (118, 176, 226)]
    o += [S(dark, 4, (x + a, 232), (x + a, 268)) for a in (-46, 46)] + [G('#4fb3a8', '#2b7f7a', 300, 262, (x - 70, 262), (x, 300), (x + 70, 262)), S('#8a3a30', 3.4, (x + 16, 290), (x + 16, 326)), P('#d8483a', (x + 17, 326), (x + 44, 318), (x + 17, 309))]
    for (u, r), (v, q) in zip(((204, 78), (146, 96), (92, 112)), ((146, 96), (92, 112), (40, 150))): o += tube_(cream, 18, (x + r, u - 8), (x + r * .6, u - 26), (x, u - 34), (x - q * .7, v + 14), (x - q, v - 6))
    o += tube_(cream, 18, (x + 40, 196), (x + 124, 180), (x + 150, 140), (x + 118, 108), (x + 170, 76), (x + 200, 24))
    o += [S(dark, 5, (x + a, 46), (x + a, 116)) for a in (196, 262)] + [G('#4fb3a8', '#2b7f7a', 146, 112, (x + 172, 112), (x + 229, 146), (x + 286, 112)), R_(wood, x + 180, x + 278, 40, 50), *[S(dark, 7, (x + a, 0), (x + a, 44)) for a in (190, 229, 268)]]
    return o + [w for a, c in ((130, '#e07a3a'), (840, '#2f8fd0')) for w in umbrella(a, 10, 1.4, c)]
def lookout():
    """Disney's newer island: the bright cone roofs of its Junkanoo square, rows of umbrellas and the pale cliffs of the point."""
    o = isle((0, 60), (300, 74), (640, 60), (1000, 50)) + [G('#e9e0cd', '#a99c84', 128, 0, (742, 0), (760, 58), (792, 70), (806, 112), (868, 126), (930, 118), (966, 104), (1000, 108), (1000, 0)), P('#3f8a52', (800, 108), (830, 134), (880, 140), (940, 132), (1000, 122), (1000, 106), (930, 116), (868, 124)), *[S('#8f836d', 2, (a, u), (a + 46, u + 5)) for a, u in ((770, 48), (820, 84), (880, 60), (900, 96), (930, 36), (820, 30))], P('#7d7260', (850, 0), (854, 28), (872, 38, 890, 28), (894, 0))]
    for x, w, h, c, d in ((250, 200, 200, '#f0b51f', '#d8483a'), (430, 250, 270, '#e8743a', '#2fa8a0'), (610, 190, 190, '#2fa8a0', '#f0b51f')):
        top, eave = h, h * .52; at = lambda k, t: (x + (k - .5) * w * (1 - t) * 1.0, eave + (top - eave) * t ** 1.25)
        o += [S('#7a5230', 6, (x + a * w, 10), (x + a * w, eave + 6)) for a in (-.36, -.12, .12, .36)] + [RG('#8a5f3a', '#5f3f24', x - w * .4, x + w * .4, 10, 34)]
        o += [G(c, mixed(c), top, eave, at(0, 0), at(.1, .5), at(.5, 1), at(.9, .5), at(1, 0))] + [P(d, at(k, 0), at(k + .06, .34), at(k + .12, 0)) for k in (.02, .2, .38, .56, .74)] + [S(d, 4, (x - w * .27, eave + (top - eave) * .42), (x + w * .27, eave + (top - eave) * .42)), S('#5f3f24', 3, (x, top - 2), (x, top + 24)), P(d, (x, top + 24), (x + 26, top + 16), (x, top + 8))]
    return o + [w for i, a in enumerate((60, 140, 330, 520, 690)) for w in umbrella(a, 10, 1.5, ('#2fa8a0', '#f0c02a', '#2f6fb0')[i % 3])] + palms(20, 110, 340, 530, 720, h=150)
def ponce():
    """The old fire house, all red and black stripes, before the cathedral's two towers."""
    o = land(*GREEN, (0, 110), (260, 150), (600, 120), (1000, 140)) + sand(10); c = ('#d6e4ee', '#9fb6c8')
    for x in (600, 720): o += [H(*c, x - 30, x + 30, (x - 30, 0), (x - 30, 220), (x + 30, 220), (x + 30, 0)), *dome2(x, 220, 30, '#b9c7d2'), S('#8d99a3', 3, (x, 246), (x, 276)), S('#8d99a3', 3, (x - 8, 266), (x + 8, 266)), P('#54666f', (x - 9, 150), (x - 9, 182), (x, 194, x + 9, 182), (x + 9, 150))]
    o += [H(*c, 630, 690, (630, 0), (630, 170), (660, 200), (690, 170), (690, 0)), P('#54666f', *circle(660, 150, 13))]; x = 330
    def striped_(a, b, lo, hi): return [R_(('#c9252f', '#1f1f24')[i % 2], a, b, lo + i * 12, min(hi, lo + (i + 1) * 12)) for i in range(int((hi - lo + 11) // 12))]
    o += striped_(x - 130, x + 130, 6, 150) + [P('#c9252f', (x - 140, 148), (x - 60, 176), (x + 60, 176), (x + 140, 148))]
    for a in (-104, 104): o += striped_(x + a - 34, x + a + 34, 6, 210) + [P('#1f1f24', (x + a - 42, 208), (x + a, 250), (x + a + 42, 208)), S('#8d99a3', 2, (x + a, 248), (x + a, 268)), P('#fbe9b0', (x + a - 11, 164), (x + a - 11, 192), (x + a, 204, x + a + 11, 192), (x + a + 11, 164)), P('#fbe9b0', (x + a - 11, 96), (x + a - 11, 124), (x + a, 136, x + a + 11, 124), (x + a + 11, 96))]
    return o + [P('#fbe9b0', (x + a - 13, 88), (x + a - 13, 124), (x + a, 140, x + a + 13, 124), (x + a + 13, 88)) for a in (-40, 0, 40)] + houses(800, 960, 6, 60, 54, ('#fbe39a', '#f7b9c2', '#a9dcd0'), ('#b8643a',)) + palms(60, 150, 510, 785, 975, h=140)
SHORES_CARIB = dict(BSGOC=castaway, BSELE=lookout, PRPSE=ponce, BSFPO=freeport, BSOCE=oceancay, BSHMC=halfmoon, BSPCC=princesscays, BSGSC=stirrup, BSBIM=bimini, BMBDA=bermuda, MXPGO=progreso, MXESE=ensenada, MXCSL=cabo, MXMZT=mazatlan, MXPVR=vallarta, MXLAP=lapaz, MXHUX=huatulco, MXACA=acapulco, HNRTB=roatan, BZBZE=belize, BZHAR=harvest, GTSTC=guatemala, CRLIO=limon, CRPAS=puntarenas, CRCAL=caldera, PAONX=colon, PAFAM=amador, COCTG=cartagena, COSMR=marta,
    JMOCJ=ochorios, JMFMH=falmouth, JMMBJ=montego, HTLBD=labadee, DOPOP=puertoplata, DOLRM=laromana, DOSDQ=santodomingo, DOSAM=samana, DOCAB=caborojo, TCGDT=grandturk, VISTX=stcroix, VGTOV=tortola, KNBAS=kitts, AGSJO=antigua, DMRSU=dominica, MQFDF=martinique, GPPTP=guadeloupe, LCCAS=lucia, VCKTN=vincent, BBBGI=barbados, GDSTG=grenada, TTPOS=spain, TTTAB=tobago, AWORJ=aruba, CWWIL=curacao, BQKRA=bonaire)
SHORES = {'BSCOC': cococay, 'USMIA': miami, 'USPCV': canaveral, 'BSNAS': nassau, 'VISTT': sthomas, 'USSJU': sanjuan, 'SXPHI': maarten, 'MXCZM': cozumel, 'MXCTM': costamaya, 'KYGEC': cayman, 'USJNU': juneau, 'USSEA': seattle, 'USNYC': newyork, 'BSCEL': celebration, 'USEYW': keywest}
SHORES.update(SHORES_US)
SHORES.update(SHORES_CARIB)
from ship_world import SHORES_WORLD  # Last, because it uses all of the above.
SHORES.update(SHORES_WORLD)
