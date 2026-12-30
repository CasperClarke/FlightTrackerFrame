"""Pieces that most cruise ships are put together from. ships.py has the drawing steps and what they mean."""
from ships import *
from ships import n1
DARK, LIGHT = '#22313c', '#4c606d'
# Where a ship's own paint goes: PAINT under the windows, OWN on top of everything. A ship's list has SPLIT between the two.
PAINT, OWN, SPLIT = ['paint'], ['own'], ['-']
def fronts(o, x1=330, up=66, rim='#c8d3d9', skip=(0, 0)):
    """The windows in front once more, to go on top of the paint. rim: a pale frame, so that they show on dark colors."""
    w = [s for s in flat(o) if s[0] == 'win' and s[1] < x1 and s[3] < SKY - up and s[5] > 2 and not skip[0] < SKY - s[3] < skip[1]]
    return [t for s in w for t in (framed(s, rim) if rim else [s])]
def framed(s, rim='#c8d3d9', by=.7): return [[*s[:1], n1(s[1] - by), n1(s[2] + by), n1(s[3] - by), s[4], n1(s[5] + 2 * by), n1(s[6] + 2 * by), rim], s]
def bowports(x0, x1, up, step=8, s=2.8, c='#24323d'): return framed(ports(x0, x1, up, step, s, c)[0], '#d5dee3', .6)
YELLOW, ORANGE = '#f0b51f', '#e4572e'

def hull(bow, mid, aft, rake=52, sheer=250, c1='#ffffff', c2='#cfd9e0', stern=1000, foot=990):
    """The hull itself: bow, mid and aft are how high it is there. Gives its outline and the steps."""
    q = [(0, bow), (rake * .4, bow * .42, rake, 0), (foot, 0), (stern - 2, 7, stern, 26), (stern - 2, aft), (sheer, mid), (sheer * .55, mid + (bow - mid) * .28, 0, bow)]
    return q, [G(c1, c2, bow, 0, *q), H('#40304a60', '#00304a60', 0, 90, *q), H('#00304a60', '#38304a60', 930, 1000, *q), S('#ffffff', 1.1, (2, bow - .5), (sheer * .55, mid + (bow - mid) * .3), (sheer, mid), (stern - 3, aft))]
def boot(c, rake=52, foot=990, h=3): return [R(c, rake - h * .6, foot, 0, h)]
def lerp(a, t, e=1): return a[0] + (a[1] - a[0]) * t ** e if isinstance(a, tuple) else a
def tiers(n, gap, lo, front, aft, inner=None, outer=None, bend=1.5, cell=7.8, wall=WALL, room=ROOM, rl=RAIL, face=SUN, edge='#ffffff', holes=1, dark='#33444f'):
    """Decks on top of one another. front and aft: where the lowest and the top one end; inner and outer: where the balconies do."""
    o = []; inner = inner or (front[0] + 60, front[1] + 60); outer = outer or (aft[0] - 14, aft[1] - 14) if isinstance(aft, tuple) else outer or aft - 14
    F_, A_ = [lerp(front, i / max(1, n - 1), bend) for i in range(n + 1)], [lerp(aft, i / max(1, n - 1)) for i in range(n + 1)]
    pts = [(F_[0], lo)] + [(F_[i], lo + i * gap) for i in range(1, n)] + [(F_[n - 1] + 3, lo + n * gap), (A_[n - 1], lo + n * gap)] + [(A_[i], lo + i * gap) for i in range(n - 1, -1, -1)]
    if lo < 80: pts = [(F_[0] + 14, lo - 16)] + pts + [(A_[0] - 4, lo - 16)]                    # Down behind the hull, so that no sky shows between.
    o += [G(face, '#ccd5da', lo + n * gap, lo, *pts)]
    for i in range(n):
        u, t = lo + i * gap, i / max(1, n - 1); a, b, f, z = lerp(inner, t), lerp(outer, t), F_[i], A_[i]
        o += [bal(a, b, u + gap, 1, gap, cell, wall, room, rl)]
        if holes and a - f > 16: o += [win(f + 7, a - 3, u + gap * .72, 7.4, 3.8, gap * .36, '#53636f')]
        if z - b > 7: o += [RG(dark, '#8292a0', b, z - 3, u + gap * .12, u + gap * .86), R('#8fdfe6ea', b, z - 1, u + gap * .1, u + gap * .4)]
        o += [S(edge, 1.3, (f, u + .4), (z, u + .4))]
    return o + [H('#45304454', '#00304454', F_[0], F_[0] + 70, *[(F_[0], lo), (F_[n - 1] + 3, lo + n * gap), (F_[n - 1] + 60, lo + n * gap), (F_[0] + 60, lo)])]
def recess(x0, x1, lo, hi, at, w, c, lip=True, posts=0):
    """The open deck the lifeboats hang in."""
    return [RG(DARK, '#7e8d98', x0, x1, lo, hi)] + ([win(x0 + 6, x1 - 2, hi, posts, 1.6, hi - lo, '#dbe2e6')] if posts else []) + boats(at, lo + (hi - lo) * .92, w, c) + ([R('#f6f7f6', x0 - 4, x1 + 4, hi - .4, hi + 1.8)] if lip else [])
def bridge(x0, x1, up, h=8, wing=5, glass='#1f2d38', c='#f4f6f6'):
    return [P(c, (x0 + 3, up - 4), (x0, up), (x0 + 1, up + h + 2.6), (x1, up + h + 3), (x1, up - 5)), P(glass, (x0 - wing, up + .6), (x0 - wing + 1.4, up + h), (x1 - 4, up + h), (x1 - 6, up + .6)), win(x0 - wing + 4, x1 - 8, up + h, 6.6, .9, h - .6, '#b7c4cc'), P('#ffffff', (x0 - wing - 2, up + h), (x0 - wing + 2, up + h + 2.6), (x1, up + h + 2.6), (x1, up + h))]
def house(x0, x1, lo, hi, sf=5, sa=4, glass=None, c=SUN, rails=True, bars=11):
    o = [G(c, '#cbd4d9', hi, lo, (x0, lo), (x0 + sf, hi), (x1 - sa, hi), (x1, lo))]; m = hi - lo
    if glass == 'win': o += [win(x0 + sf + 4, x1 - sa - 3, lo + m * .72, 9.5, 5.6, m * .4, '#566773')]
    elif glass: o += [G(glass, '#6d7f8b', lo + m * .84, lo + m * .16, (x0 + sf * .2 + 1, lo + m * .16), (x0 + sf * .84 + 1, lo + m * .84), (x1 - sa - 2, lo + m * .84), (x1 - 2, lo + m * .16)), win(x0 + sf + 5, x1 - sa - 4, lo + m * .84, bars, .9, m * .68, '#c3ced5')]
    return o + (rail(x0 + sf + 2, x1 - sa - 2, hi, 3) if rails else [])
def mast(x, up, h, c='#eef2f4', lean=5):
    return [P(c, (x - 6, up), (x - 1.6 + lean, up + h * .7), (x + 1.8 + lean, up + h * .7), (x + 8, up)), S(c, 1.4, (x + lean, up + h * .6), (x + lean, up + h)), S(c, 1.8, (x - 9 + lean, up + h * .55), (x + 9 + lean, up + h * .55)), S('#cfd8dd', 1.3, (x - 6 + lean, up + h * .75), (x + 7 + lean, up + h * .75)), S(c, 1.2, (x - 8, up + h * .35), (x + 10, up + h * .35))]
def glassrail(x0, x1, up, h=4, c='#8f4f9a93'): return [R(c, x0, x1, up, up + h), S('#eef3f4', .7, (x0, up + h), (x1, up + h))]
def ports(x0, x1, up, step=8, s=2.6, c='#5d6d78'): return [win(x0, x1, up, step, s, s, c)]
def slides(x, up, k=1, cs=('#e2b02a', '#2f7fc4', '#e4572e')):
    p = lambda a, b: (x + a * k, up + b * k)
    return [S('#dfe5e8', 1.2, p(-14, 0), p(-14, 20)), S('#dfe5e8', 1.2, p(2, 0), p(2, 24)), S('#dfe5e8', 1.2, p(18, 0), p(18, 14)), F(cs[0], 3.4 * k, p(0, 23), p(-16, 21), p(-20, 16), p(-4, 14), p(-12, 7), p(-24, 3)), F(cs[1], 3.4 * k, p(2, 22), p(18, 19), p(22, 13), p(8, 10), p(20, 5), p(32, 3)), F(cs[2], 3 * k, p(4, 18), p(-4, 11), p(10, 6), p(-2, 2))]

# Funnels.
def whale(x, up, k=1, body=('#d23a44', '#8e1622'), blue=False):
    """Carnival's: a tail with two wings, seen from the side, so one is behind the other."""
    p = lambda *q: tuple(x + v * k if i % 2 == 0 else up + v * k for i, v in enumerate(q))
    o = [G(*body, up + 60 * k, up, p(-24, 0), p(-9, 14, -5, 36), p(-14, 48), p(14, 50), p(12, 28, 24, 0)), P('#ffffff', p(-8, 0), p(6, 18, 2, 46), p(8, 47), p(12, 20, 4, 0))]
    o += [G('#3a63bd', '#142c66', up + 50 * k, up, p(4, 0), p(13, 20, 8, 47), p(16, 49), p(17, 28, 26, 0))] if blue else []
    o += [G(body[0], body[1], up + 62 * k, up + 40 * k, p(-10, 40), p(-20, 52), p(-38, 58), p(-36, 63), p(-10, 62, 12, 54), p(16, 46)), G(*(('#2b4d9f', '#14275a') if blue else body), up + 66 * k, up + 42 * k, p(6, 43), p(20, 54), p(48, 58), p(51, 63), p(46, 66), p(20, 64, 0, 56)), B('#14191f', p(-33, 60.5), p(-22, 62.5), p(-8, 60), p(-22, 58)), B('#14191f', p(28, 63), p(40, 64.6), p(49, 62.5), p(38, 60.5))]
    return o
def pipes(x, up, n, step, h, w=6, c=('#d6dadd', '#5b666f'), lean=-1.5):
    return [H(*c, n1(x + i * step), n1(x + i * step + w), (x + i * step, up), (x + i * step + lean, up + h), (x + i * step + w + lean, up + h), (x + i * step + w, up)) for i in range(n)] + [S('#30383f', 1.5, (x + i * step + lean + .6, up + h), (x + i * step + w + lean - .6, up + h)) for i in range(n)]
def compass(x, up, r, c):
    import math
    o = [F(c, r * .16, *circle_pts(x, up, r * .62)), P(c, *circle(x, up, r * .32))]
    for i in range(16):
        a, b, l = i * math.pi / 8, .16, r * (1 if i % 2 == 0 else .82)
        o.append(P(c, (x + r * .66 * math.cos(a - b), up + r * .66 * math.sin(a - b)), (x + l * math.cos(a), up + l * math.sin(a)), (x + r * .66 * math.cos(a + b), up + r * .66 * math.sin(a + b))))
    return o
def msclogo(x, up, k=1, c='#1c2a4d'): return compass(x, up + 7.5 * k, 11.5 * k, c) + [text(x + 14 * k, up, 21 * k, c, 'MSC', 1)]
def carnivallogo(x, up, k=1):
    p = lambda a, b, *q: (x + a * k, up + b * k) + tuple((x if i % 2 == 0 else up) + v * k for i, v in enumerate(q))
    return [P('#b3202c', p(0, 0), p(9, 18, 22, 27), p(34, 25), p(22, 16, 18, 0)), P('#1f3f8f', p(20, 0), p(22, 13, 30, 20), p(27, 9, 28, 0)), text(x + 30 * k, up + .5 * k, 23 * k, '#16213d', 'Carnival', 1)]
def ncllogo(x, up, k=1): return [P('#2c7fc0', *[(x + a * k, up + b * k) for a, b in ((0, 0), (0, 15), (30, 15), (30, 0))]), text(x + 3 * k, up + 5 * k, 11 * k, '#ffffff', 'NCL'), F('#bfe3f5', 1.3 * k, *[(x + a * k, up + b * k) for a, b in ((2, 3), (9, 4.6), (16, 3), (23, 4.6), (28, 3))])]
def nclfunnel(x, up, k=1, w=62, h=48, c=('#2a3b78', '#121b42')):
    p = lambda a, b: (x + a * k, up + b * k)
    return [G(*c, up + h * k, up, p(0, 0), p(w * .22, h * .5), p(w * .3, h), p(w * .86, h), p(w, 0)), *pipes(x + w * .34 * k, up + h * k, 5, w * .1 * k, 9 * k, 4.4 * k, ('#5a6478', '#1a2136'), 2), S('#50708fd0', 1, p(w * .1, h * .22), p(w * .95, h * .22)), *ncllogo(x + w * .42 * k, up + h * .4 * k, .8 * k)]
def royalfunnel(x, up, w, h, n=5, louvers=5, bulge=.16):
    o = [G('#ffffff', '#b4c2cc', up + h, up, (x, up), (x + w * bulge, up + h * .4, x + w * .24, up + h), (x + w * .8, up + h), (x + w * .86, up + h * .4, x + w, up))]
    o += [S('#7d93a2', 1.3, (x + w * (.1 + i * .03), up + h * (.12 + i * .15)), (x + w * (.93 - i * .025), up + h * (.12 + i * .15))) for i in range(louvers)]
    return o + pipes(x + w * .27, up + h, n, w * .5 / n, h * .26, w * .36 / n) + anchor(x + w * .52, up + h * .22, h / 46, NAVY)

# Ships traced from a photo of their side.
def along(line, up):
    """Where a line of (x, up) points, lowest first, is at a height."""
    if up <= line[0][1]: return line[0][0]
    for (a, u), (b, v) in zip(line, line[1:]):
        if up <= v: return a + (b - a) * (up - u) / max(.01, v - u)
    return line[-1][0]
def decks(front, aft, rows, wall='#eef0ef', room='#33424d', rl='#71818c', cell=7.6):
    """Decks one by one, from the lowest: (from, to, what, where the cabins at the side begin, where they end). What: b balconies, c dark balconies
    without glass, w windows, g glass all along, p plain, d a dark open deck. Each deck keeps to the two lines, and its white edge stands out a little."""
    o = []
    for r in rows:
        lo, hi, what = r[:3]; f, a = along(front, lo), along(aft, lo); f2, a2 = max(f, along(front, hi) - 2), min(a, along(aft, hi) + 2); m = hi - lo
        x0, x1 = (list(r[3:]) + [f2 + 34, a2 - 3][len(r) - 3:])[:2]
        o += [G('#ffffff', '#cfd8dd', hi, lo, (f, lo), ((f + f2) / 2 - .5, hi - .4), (f2, hi), (a2, hi), (a, lo))]
        if what in 'bc' and x0 - f2 > 14: o += [RG('#3b4a56', '#8494a0', f2 + 6, x0 - 1, lo + m * .16, lo + m * .5)] if m > 9 else [win(f2 + 6, x0 - 3, lo + m * .7, 7, 3.6, m * .34, '#53636f')]
        if what == 'b': o += [bal(x0, x1, hi, 1, m, cell, wall, room, rl)]
        if what == 'c': o += [RG('#26333e', '#53636f', x0, x1, lo + m * .3, hi - 1), win(x0 + 3, x1 - 1, hi - 1, cell, .9, m * .6, '#a9b6be')]
        if what == 'w': o += [win(x0, x1, lo + m * .74, 8.4, 4.6, m * .42, '#4e5f6b')]
        if what == 'g': o += [RG('#2c3a45', '#667784', x0, x1, lo + m * .14, lo + m * .86), win(x0 + 5, x1 - 2, lo + m * .86, 10, .9, m * .72, '#aebac2')]
        if what == 'd': o += [RG('#22303b', '#6d7d89', x0, x1, lo, hi - 1), win(x0 + 8, x1 - 2, hi - 1, 22, 1.6, m - 1, '#e6eaec')]
        o += [S('#ffffff', 1.7, (f2 - 3, hi), (a2 + 2, hi)), S('#55304454', .7, (f2 + 2, hi - 1.2), (a2 - 1, hi - 1.2))]
    return o
def dome(x, base, r):
    """A radar dome on its post, which stands on base."""
    return [P('#dbe2e6', (x - r * .5, base), (x - r * .3, base + r * .9), (x + r * .3, base + r * .9), (x + r * .5, base)), G('#ffffff', '#b2bec6', base + r * 2.6, base + r * .6, *circle(x, base + r * 1.6, r))]
def tower(x, base, h, w=16, c='#eef2f4'):
    """A lattice mast with its radars."""
    return [P(c, (x - w * .5, base), (x - w * .2, base + h * .5), (x + w * .2, base + h * .5), (x + w * .5, base)), S('#cfd8dd', 1, (x - w * .3, base + h * .3), (x + w * .3, base + h * .3)), S(c, 2, (x - w * .62, base + h * .48), (x + w * .62, base + h * .48)), S(c, 2.4, (x, base + h * .4), (x, base + h * .8)),
            S(c, 1.7, (x - w * .4, base + h * .7), (x + w * .4, base + h * .7)), S(c, 1, (x, base + h * .7), (x, base + h)), S('#cfd8dd', .8, (x - w * .5, base + h * .48), (x - w * .5, base + h * .66)), S('#cfd8dd', .8, (x + w * .5, base + h * .48), (x + w * .5, base + h * .62))]
def cage(x0, x1, base, h):
    """Nets around a sports court, or the frame of a ropes course."""
    k = max(2, int((x1 - x0) / 14)); return [R('#30dfe8ec', x0, x1, base, base + h)] + [S('#c9d3d9', .9, (x0 + (x1 - x0) * i / k, base), (x0 + (x1 - x0) * i / k, base + h)) for i in range(k + 1)] + [S('#c9d3d9', 1, (x0, base + h * v), (x1, base + h * v)) for v in (.5, 1)]
def slidetower(x, base, h=26, cs=('#f0b51f', '#2f7fc4', '#e4572e'), k=1, to=-1):
    """Water slides: stairs up a tower, and tubes that wind down from its top to the deck. to: -1 toward the bow, 1 toward the stern."""
    p = lambda a, b: (x + a * k * to, base + b * h)
    o = [S('#cdd6db', 1.1, p(a, 0), p(a, b)) for a, b in ((14, .74), (30, .5), (44, .3))]
    for i, c in enumerate(cs): d = i * 5; o += [F(c, 3 * k, p(2, 1 - i * .1), p(16 + d, .92 - i * .1), p(30 + d, .74 - i * .12), p(24 + d, .56 - i * .1), p(12 + d, .52 - i * .12), p(20 + d, .34 - i * .08), p(38 + d, .24 - i * .06), p(48 + d * 1.4, .05))]
    return o + [G('#f7f8f8', '#c2ccd2', base + h, base, p(-5, 0), p(-5, 1), p(5, 1), p(5, 0)), S('#8b9ba6', .9, p(-5, .28), p(5, .5)), S('#8b9ba6', .9, p(-5, .6), p(5, .82)), S('#e4572e' if len(cs) < 3 else cs[0], 1.8, p(-7, 1.02), p(7, 1.02))]
def tail(x, base, h, w=1, c=('#d4313d', '#981a26'), b=('#2f56ab', '#152d69')):
    """Carnival's whale tail: red in front, a white curve, blue behind; the wings sweep aft, so the near one hides the other."""
    p = lambda a, v: (x + a * w, base + v * h); q = lambda a, v, e, z: p(a, v) + p(e, z)
    return [G(*b, base + h * .86, base, p(2, 0), q(12, .3, 14, .8), p(28, .8), q(25, .4, 33, 0)), *[S('#6f8fd0', .7, p(18.5, .2 + i * .07), p(27.5 - i * .3, .2 + i * .07)) for i in range(6)],
            P(b[1], p(20, .74), q(40, .8, 64, .93), p(66, .9), q(44, .72, 27, .6)), P('#ffffff', p(-2, 0), q(8, .34, 4, .8), p(24, .84), q(46, .87, 66, .96), p(66, .92), q(42, .8, 24, .7), q(21, .3, 13, 0)),
            G(*c, base + h, base, p(-34, 0), q(-17, .4, -9, .84), q(-4, .93, 6, .9), q(12, .8, 9, .5), q(8, .2, 3, 0)), S('#66ffffff', .8, p(-26, .06), p(-6, .74)),
            G('#dd3d48', '#8e1622', base + h, base + h * .78, p(-6, .88), q(8, .96, 26, .95), q(46, .97, 62, 1), p(70, .95), q(46, .86, 26, .82), q(12, .78, 4, .74)), P('#161c22', p(58, .995), p(69, .985), p(73, .945), p(66, .925)),
            G('#e04650', '#9a1a26', base + h * .98, base + h * .8, p(-9, .82), p(-15, .93), q(-6, .985, 8, .97), p(12, .86)), S('#5d0f19', 1.4 * w, p(-14.6, .93), q(-6, .98, 6, .965)), P('#c0333f', p(4, .95), p(9, 1.02), p(13, 1.02), p(15, .95))]
def tailtop(x, k=1):
    p = lambda a, b: (x + a * k, b * k)
    o = [P('#55101c26', p(-8, 0), p(12, -6), p(44, -52), p(68, -56), p(30, -6), p(40, 38), p(60, 34), p(10, 4)), H('#c62a37', '#d4313d', n1(x - 36 * k), n1(x), p(-36, 12), p(2, 16), p(2, -16), p(-36, -12)), P('#ffffff', p(0, 16), p(6, 16.5), p(6, -16.5), p(0, -16)), H('#2f56ab', '#152d69', n1(x + 5 * k), n1(x + 32 * k), p(6, 16.5), p(32, 13), p(32, -13), p(6, -16.5))]
    for s in (1, -1): o += [G('#d4313d', '#a51d29', 50 * k, -50 * k, p(-6, 4 * s), p(6, 24 * s), p(34, 46 * s), p(58, 52 * s), p(62, 46 * s), p(36, 32 * s), p(16, 4 * s)), S('#ffffff', 1.4, p(14, 8 * s), p(38, 33 * s), p(62, 46 * s)), P('#161c22', p(52, 51 * s), p(62, 53 * s), p(66, 45 * s), p(58, 45 * s))]
    return o + [P('#ffffff', p(2, 2), p(16, 1), p(16, -1), p(2, -2))]

# From above.
def base(b, at, w, c, bx=120, fore='#b7c3c9', c1=SUN, c2='#cfd7dc', cab=(150, 960), blunt=.8, seat=SEAT, fine=0):
    """Hull, boats, foredeck, bridge and the open top deck."""
    ring, h = deck(b, [(3, .16 - fine * .06), (14, .36 - fine * .1), (40, .58 - fine * .08), (85, .8 - fine * .04), (135, .95), (190, 1)], [(975, 1), (994, .92), (1000, blunt)], c1, c2)
    f = [(x, w_ * .8) for x, w_ in ((bx - 30, b * .84), (60, b * .66), (30, b * .44), (10, b * .16))]
    o = [*boatline(at, b + 1.2, w, c), h, ['p', flow([(x, -y) for x, y in f] + [(6, 0)] + f[::-1], False, 1) + ' Z', fore], P('#8fa0aa', *circle(44, 8, 4)), P('#8fa0aa', *circle(44, -8, 4)), S('#8fa0aa', 1.4, (14, 0), (34, 0))]
    o += [P('#55101c26', (bx + 14, b - 6), (bx + 22, b - 6), (bx + 12, -b - 12), (bx, -b - 12)), P('#22303b', (bx, b + 6), (bx + 8, b + 6), (bx + 2, 0), (bx + 8, -b - 6), (bx, -b - 6), (bx - 9, 0)), P('#f2f4f3', (bx + 6, b + 6), (bx + 24, b + 6), (bx + 24, -b - 6), (bx + 6, -b - 6), (bx - 1, 0))]
    return o + [*cabins(cab[0], cab[1], b), inset(bx + 26, 966, b - 6, seat)]
def lido(x0, x1, b, pools=1, c=TEAK, sun='#ffffff', tone='#f3e3b8'):
    o = [slab(x0, x1, -b, b, c, 8)]; m = (x1 - x0) / pools
    for i in range(pools): o += [*water(x0 + m * i + m * .2, x0 + m * i + m * .62, -b * .34, b * .34, 9), *tub(x0 + m * i + m * .78, b * .4, 6), *tub(x0 + m * i + m * .78, -b * .4, 6)]
    return o + [x for y, k in ((b - 3, sun), (b - 13, tone), (-b + 21, tone), (-b + 8, sun)) for x in chairs(x0 + 6, x1 - 4, y, k)]
def court(x0, x1, b, c='#3f79ad'): m = (x0 + x1) / 2; return [slab(x0, x1, -b, b, '#26343d', 3), slab(x0 + 2, x1 - 2, 2 - b, b - 2, c, 3), S('#e8eef2', 1.3, (m, 2 - b), (m, b - 2)), F('#e8eef2', 1.1, *circle_pts(m, 0, b * .26)), S('#e8eef2', 1.2, (x0 + 7, 6 - b), (x0 + 7, b - 6)), S('#e8eef2', 1.2, (x1 - 7, 6 - b), (x1 - 7, b - 6))]
def roof(x0, x1, y0, y1, c='#f4f6f5', shade='#c9d2d7', bars=0, r=6): return [slab(x0 + 3, x1 + 3, y0 - 5, y1 - 3, '#55101c26', r), G(c, shade, y1, y0, *slabpts(x0, x1, y0, y1, r))] + ([win(x0 + 6, x1 - 4, y1 - 2, bars, 1.2, y1 - y0 - 4, '#7799aabb')] if bars else [])
def slabpts(x0, x1, y0, y1, r): return (x0 + r, y1), (x1 - r, y1), (x1, y1, x1, y1 - r), (x1, y0 + r), (x1, y0, x1 - r, y0), (x0 + r, y0), (x0, y0, x0, y0 + r), (x0, y1 - r), (x0, y1, x0 + r, y1)
def stack(x, y, rx, ry, c1, c2, holes=5, hole='#20272d'): return [P('#55101c26', *circle(x + 5, y - 6, rx, ry)), G(c1, c2, y + ry, y - ry, *circle(x, y, rx, ry))] + [P(hole, *circle(x - rx * .5 + rx * i * 1.1 / max(1, holes - 1), y + (ry * .22 if i % 2 else -ry * .22), min(rx, ry) * .2)) for i in range(holes)]
def whaletop(x, k=1, blue=False, c=('#c62a37', '#8e1622')):
    p = lambda a, b: (x + a * k, b * k); w = ('#2f55a8', '#152c68') if blue else c
    return [P('#55101c26', p(-8, 0), p(12, -4), p(36, -54), p(60, -58), p(30, -6), p(34, 40), p(54, 38), p(10, 4)), G(*c, 18 * k, -18 * k, p(-34, 14), p(4, 15), p(4, -15), p(-34, -14)), G(*w, 46 * k, -46 * k, p(-4, 14), p(12, 22), p(34, 42), p(58, 48), p(61, 42), p(38, 30), p(22, 11), p(22, -11), p(38, -30), p(61, -42), p(58, -48), p(34, -42), p(12, -22), p(-4, -14)), S('#ffffff', 2.4 * k, p(-2, 14), p(-7, 0), p(-2, -14)), P('#10161c', *circle(x - 20 * k, 0, 9 * k, 7 * k))]
def slidestop(x, k=1, cs=('#e2b02a', '#2f7fc4', '#e4572e')):
    p = lambda a, b: (x + a * k, b * k)
    return [slab(x - 32 * k, x + 32 * k, -46 * k, 46 * k, '#8fcbd0', 6), *raised(x - 8 * k, x + 8 * k, -8 * k, 8 * k, '#e9ecec'), F(cs[0], 5 * k, p(0, 4), p(-22, 18), p(-4, 38), p(22, 26), p(12, 10)), F(cs[1], 5 * k, p(0, -4), p(-24, -20), p(0, -40), p(24, -24), p(14, -10)), F(cs[2], 4 * k, p(6, 0), p(26, 10), p(28, 34))]
def aftpool(x0, b, c=TEAK, x1=993): return [slab(x0, x1, -b, b, c, 9), *water(x0 + (x1 - x0) * .28, x0 + (x1 - x0) * .66, -b * .32, b * .32, 8), *tub(x0 + (x1 - x0) * .5, b * .62, 6), *tub(x0 + (x1 - x0) * .5, -b * .62, 6), *chairs(x0 + 5, x1 - 5, b - 3), *chairs(x0 + 5, x1 - 5, -b + 8)]
def flat(steps): return [t for s in steps for t in (flat(s) if isinstance(s[0], (list, tuple)) else [s])]
def plain():
    """Any other cruise ship."""
    q, h = hull(74, 56, 53, 60, 240)
    o = tiers(6, 9.4, 66, (112, 176), (990, 960), (236, 256), (956, 936), 1.2, 8, holes=1) + recess(270, 900, 53, 65, [310, 360, 410, 460, 510, 660, 710, 760, 810], 42, '#e9853a', posts=50) + bridge(136, 260, 106, 8)
    o += house(186, 950, 122, 131, 14, 8, '#3f5160') + house(220, 380, 131, 143, 12, 10, 'win') + mast(276, 143, 38) + ball(340, 152, 6) + house(560, 790, 131, 143, 8, 8, 'win') + ball(800, 140, 5)
    o += [G('#2f6fae', '#173a66', 190, 143, (664, 143), (676, 188), (724, 188), (742, 143)), R('#ffffff', 672, 732, 162, 169), *pipes(682, 187, 4, 10, 10, 6)]
    return o + h + [S('#2f6fae', 2.6, (30, 50), (260, 43), (996, 43))] + ports(210, 960, 33, 8, 3) + ports(230, 930, 22, 12, 2.2) + boot('#8e2430', 60) + [PAINT, OWN]
def plain_top():
    b = 56
    return base(b, [310, 360, 410, 460, 510, 660, 710, 760, 810], 42, '#e07a34', 146) + roof(200, 384, -34, 34, bars=12) + globe(340, 16) + lido(402, 548, b - 9, 1) + roof(560, 790, -32, 32, bars=14) + stack(704, 0, 34, 19, '#2f6fae', '#173a66', 4, '#9fb4c8') + court(806, 862, 32) + aftpool(880, b - 9)
