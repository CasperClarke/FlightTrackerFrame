"""How the rockets of rockets.py are drawn: their stages, tops and boosters, as lines E like those of spacecraft.py.

Every rocket gets a drawing from its line in rockets.py: sizes, colors, seams, engines. LOOKS adds what makes each one its
own, from photos: bands, lettering, flags, soot. A part is called first, second, top (the nose cone) or booster, and 0,0
is the middle of its foot. The app itself draws legs, grid fins and flames. A capsule on top comes from spacecraft.py.
Photos looked at are NASA's, their numbers are beside each rocket. LL is the photo that the launch list (Launch Library 2)
shows of that rocket; for rockets that haven't flown yet it is the maker's own picture. Photos are looked at, never copied.
"""
import math
from spacecraft import fade, box, oval, n, shift as lift

def dim(c, k):
    """k below 0 is darker, above lighter."""
    v = [int(c[i:i + 2], 16) for i in (0, 2, 4)]
    return ''.join('%02x' % round(x + (255 - x) * k if k > 0 else x * (1 + k)) for x in v)
def round_(c): return (dim(c, -.12), dim(c, .45), c, dim(c, -.16), dim(c, -.42))
def tube(w, y0, y1, c): return fade(*round_(c), x0=-w / 2, x1=w / 2) + ' ' + box(-w / 2, y0, w / 2, y1)
def cone(w0, y0, w1, y1, c): return fade(*round_(c), x0=-max(w0, w1) / 2, x1=max(w0, w1) / 2) + ' M%s %sH%sL%s %sH%sZ' % tuple(map(n, (-w0 / 2, y0, w0 / 2, w1 / 2, y1, -w1 / 2)))
def seams(w, ys, c='50404850', t=.09): return ['%s~%s ' % (c, n(t)) + ''.join('M%s %sH%s' % (n(-w / 2), n(y), n(w / 2)) for y in ys)] if ys else []
def bell(x, w, tall, c='3a3e44'): return fade(dim(c, -.3), dim(c, .35), dim(c, -.45), x0=x - w / 2, x1=x + w / 2) + ' M%s 0H%sC%s %s %s %s %s %sH%sC%s %s %s %s %s 0Z' % tuple(map(n, (x - w * .2, x + w * .2, x + w * .3, tall * .3, x + w * .48, tall * .6, x + w / 2, tall, x - w / 2, x - w * .48, tall * .6, x - w * .3, tall * .3, x - w * .2)))
def nose(w, under, tall, c, blunt=.5):
    """A nose cone, wider than what it stands on where under is less than w."""
    h, u, neck = w / 2, under / 2, min(w * .5, tall * .14) if under < w else 0; up = min(tall * .62, w * 1.7)
    o = lambda a: 'M%s 0L%s %sV%sC%s %s %s %s 0 %s' % tuple(map(n, (a * u, a * h, -neck, up - tall, a * h, up * .45 - tall, a * h * blunt, up * .06 - tall, -tall)))
    path = o(-1) + 'C%s %s %s %s %s %sV%sL%s 0Z' % tuple(map(n, (h * blunt, up * .06 - tall, h, up * .45 - tall, h, up - tall, -neck, u)))
    return [fade(*round_(c), x0=-h, x1=h) + ' ' + path, '38404850~.05 M0 %sV%s' % (n(-tall), n(-neck)), '40404850~.07 M%s %sH%s' % (n(-h), n(up - tall), n(h))] + (['40404850~.07 M%s %sH%s' % (n(-h), n(-neck), n(h))] if neck else [])

# Letters as lines on a field 2 wide and 4 high.
ABC = {'A': '0 4L1 0L2 4M.4 2.6H1.6', 'B': '0 0V4H1.5L2 3V2.4L1.5 1.9H0M1.5 1.9L1.9 1.5V.5L1.5 0H0', 'C': '2 .4L1.6 0H.4L0 .4V3.6L.4 4H1.6L2 3.6', 'D': '0 0V4H1.3L2 3.2V.8L1.3 0H0', 'E': '2 0H0V4H2M0 2H1.6', 'F': '2 0H0V4M0 2H1.6', 'G': '2 .5L1.6 0H.4L0 .4V3.6L.4 4H2V2.2H1.1', 'H': '0 0V4M2 0V4M0 2H2', 'I': '1 0V4', 'J': '2 0V3.5L1.5 4H.5L0 3.5', 'K': '0 0V4M2 0L0 2.2L2 4', 'L': '0 0V4H2', 'M': '0 4V0L1 2.4L2 0V4', 'N': '0 4V0L2 4V0', 'O': '.4 0H1.6L2 .4V3.6L1.6 4H.4L0 3.6V.4L.4 0', 'P': '0 4V0H1.6L2 .4V1.8L1.6 2.2H0', 'Q': '.4 0H1.6L2 .4V3.6L1.6 4H.4L0 3.6V.4L.4 0M1.2 3L2 4.2', 'W': '0 0L.5 4L1 1.6L1.5 4L2 0', '9': '2 1.8H.4L0 1.4V.4L.4 0H1.6L2 .4V3.5L1.5 4H.4', 'R': '0 4V0H1.6L2 .4V1.6L1.6 2H0M1 2L2 4', 'S': '2 .4L1.6 0H.4L0 .4V1.6L.4 2H1.6L2 2.4V3.6L1.6 4H.4L0 3.6', 'T': '0 0H2M1 0V4', 'U': '0 0V3.6L.4 4H1.6L2 3.6V0', 'V': '0 0L1 4L2 0', 'X': '0 0L2 4M2 0L0 4', 'Y': '0 0L1 2L2 0M1 2V4', 'Z': '0 0H2L0 4H2', '-': '.3 2H1.7', '0': '.4 0H1.6L2 .4V3.6L1.6 4H.4L0 3.6V.4L.4 0', '1': '.4 .8L1.2 0V4', '2': '0 .5L.4 0H1.6L2 .5V1.5L0 4H2', '3': '0 0H2L.9 1.7L2 2.4V3.5L1.5 4H0', '4': '1.6 4V0L0 2.8H2', '5': '2 0H0V1.8H1.5L2 2.3V3.5L1.5 4H0', '6': '2 0H.5L0 .5V3.5L.5 4H1.5L2 3.5V2.3L1.6 1.8H0', '7': '0 0H2L.7 4', '8': '.4 0H1.6L2 .4V1.5L1.6 1.9H.4L0 1.5V.4L.4 0M.4 1.9L0 2.4V3.6L.4 4H1.6L2 3.6V2.4L1.6 1.9'}
def word(s, x, y, size, c, down=True, bold=.75):
    """Lettering in the middle of x, from y: down lays them on their side, to be read from top to bottom, as on most rockets."""
    import re
    k = size / 4; o = ''
    for i, ch in enumerate(s):
        if ch == ' ': continue
        cx, cy = 0, 0
        for cmd, rest in re.findall('([MLHV])([^MLHV]*)', 'M' + ABC[ch]):
            v = [float(q) for q in re.findall(r'-?\d*\.?\d+', rest)]
            if cmd == 'H': cx = v[0]
            elif cmd == 'V': cy = v[0]
            else: cx, cy = v
            a, b = cx + i * 2.9, cy
            p = (x + size / 2 - b * k, y + a * k) if down else (x + (a - len(s) * 1.45 + .45) * k, y + b * k)
            o += ('M' if cmd == 'M' else 'L') + '%s %s' % (n(p[0]), n(p[1]))
    return ['%s~%s %s' % (c, n(bold * k), o)]
def worm(x, y, size, c):
    """NASA's old lettering, lying on its side, to be read from y upward."""
    k = size / 4; o = ''; at = 0
    for wide, path in ((2.4, 'M 0 4 L 0 .6 C 0 -.1 .7 -.1 .9 .5 L 1.5 3.5 C 1.7 4.1 2.4 4.1 2.4 3.4 L 2.4 0'), (2.8, 'M 0 4 L 1 .5 C 1.2 0 1.6 0 1.8 .5 L 2.8 4'), (2.7, 'M 2.6 .1 L .8 .1 C -.2 .1 -.2 1.9 .8 1.9 L 1.9 1.9 C 2.9 1.9 2.9 3.9 1.9 3.9 L 0 3.9'), (2.8, 'M 0 4 L 1 .5 C 1.2 0 1.6 0 1.8 .5 L 2.8 4')):
        t = path.split(); i = 0
        while i < len(t):
            if t[i].isalpha(): o += t[i]; i += 1; first = True; continue
            o += ('' if first else ' ') + '%s %s' % (n(x - size / 2 + float(t[i + 1]) * k), n(y - (at + float(t[i])) * k)); first = False; i += 2
        at += wide + 1.1
    return ['%s~%s %s' % (c, n(.85 * k), o)]
def usa(x, y, w):
    """The flag, w wide, hung from y."""
    h = w * .56
    return ['f4f4f4 ' + box(x - w / 2, y, x + w / 2, y + h), 'c2313a ' + ''.join(box(x - w / 2, y + h * i / 7, x + w / 2, y + h * (i + .5) / 7) for i in range(7)), '2b3f78 ' + box(x - w / 2, y, x - w * .08, y + h * .5)]
def flag(x, y, w, *c, across=False):
    h = w * .64; m = len(c)
    return [k + ' ' + (box(x - w / 2 + w * i / m, y, x - w / 2 + w * (i + 1) / m, y + h) if across else box(x - w / 2, y + h * i / m, x + w / 2, y + h * (i + 1) / m)) for i, k in enumerate(c)]
CHINA = lambda x, y, w: ['d2312b ' + box(x - w / 2, y, x + w / 2, y + w * .64), 'f6d34c ' + oval(x - w * .3, y + w * .2, w * .1, w * .1)]
JAPAN = lambda x, y, w: ['fafafa ' + box(x - w / 2, y, x + w / 2, y + w * .64), 'c9283a ' + oval(x, y + w * .32, w * .19, w * .19)]
INDIA = lambda x, y, w: flag(x, y, w, 'f29b3c', 'fafafa', '3a8f4d')
RUSSIA = lambda x, y, w: flag(x, y, w, 'fafafa', '2f57a6', 'c93a34')
KOREA = lambda x, y, w: ['fafafa ' + box(x - w / 2, y, x + w / 2, y + w * .64), 'c9344a ' + oval(x, y + w * .28, w * .15, w * .1), '2f57a6 ' + oval(x, y + w * .37, w * .15, w * .1)]
BADGE = lambda x, y, r: ['24509c ' + oval(x, y, r, r), 'e8ffffff~%s M%s %sH%s' % (n(r * .24), n(x - r * .65), n(y), n(x + r * .65)), 'd8383c~%s M%s %sL%s %s' % (n(r * .16), n(x - r * .95), n(y + r * .45), n(x + r), n(y - r * .55))]  # NASA's round sign.
def soot(w, y0, y1, a='90'): return [fade('00322c28', a + '322c28', y0=y0, y1=y1) + ' ' + box(-w / 2, y0, w / 2, y1)]
def band(w, y0, y1, c): return [tube(w, y0, y1, c)]
def pipe(x, y0, y1, c='c8ccd0', t=.2): return ['60303840~%s M%s %sV%s' % (n(t * 1.7), n(x), n(y0), n(y1)), '%s~%s M%s %sV%s' % (c, n(t), n(x), n(y0), n(y1))]

def stack(s, x, y, size, c, gap=1.45):
    """Upright letters above each other, as SpaceX and Rocket Lab write them."""
    return [w for i, ch in enumerate(s) for w in word(ch, x, y + i * size * gap, size, c, False)]

# Chinese signs on the same kind of field, 4 by 4: China, manned, spaceflight, academy of sciences, the name of Kuaizhou, and so on.
ABC.update({'Ⅱ': '.5 0V4M1.5 0V4', 'e': '0 2.4H2V1H0V4H1.9', 's': '2 1H0V2.5H2V4H0', 'a': '.1 1H2V4H0V2.5H2', '中': '.4 1H3.6V2.6H.4V1M2 0V4', '国': '.2 .2H3.8V3.8H.2V.2M1 1.1H3M1 2H3M1 2.9H3M2 1.1V2.9', '载': '.2 .8H2.6M1.4 0V1.5M0 1.5H4M.3 2.2H2.3M1.2 1.5L.5 3M.4 3H2.4M1.4 2.2V4M2.7 0L3.1 2.5L4 4M3.7 2L2.6 4', '人': '2 0V1.2L.2 4M2 1.2L3.8 4',
    '航': '1 0L.5 .8V4M.5 .8H1.7V4M.5 2.2H1.7M2.1 .9H4M3 0V.9M2.4 1.8H3.5V3.8H4M2.4 1.8V3L2 4', '天': '.5 .5H3.5M.2 1.8H3.8M2 .5V1.8L.3 4M2 1.8L3.7 4', '科': '1.6 0L.3 .5M0 1.3H2M1 .3V4M1 1.5L0 3M1 1.5L1.9 2.4M2.6 .6L3 1M2.5 1.7L2.9 2.1M2.2 2.9L4 2.5M3.5 0V4',
    '学': '.6 0L1 .7M2 0V.7M3.4 0L2.8 .8M.2 1.6V1H3.8V1.6M.9 1.8H3L2 2.4V4H1.4M.2 2.9H3.8', '院': '.3 4V.2H1.4L.9 1.5L1.4 2.4L.5 2.8M2.7 0V.6M1.7 1.3V.7H3.9V1.3M2 1.6H3.6M1.7 2.3H4M2.4 2.3L1.7 4M3.1 2.3V3.8H4V3.2', '宇': '2 0V.6M.2 1.3V.7H3.8V1.3M.9 1.6H3.1M.2 2.6H3.8M2 1.6V4H1.3',
    '快': '.8 0V4M.2 1V2M1.3 .8L1.6 1.6M1.8 1H3.6V2.2M1.5 2.2H4M2.7 0V2.2L1.6 4M2.7 2.2L3.9 4', '舟': '2 0L1.4 .7M.8 4V.8H3.3V4H2.7M0 2.4H4M2 1.3V1.7M2 2.9V3.3'})
def signs(s, y, size, c, x=0, gap=1.35): return [w for i, ch in enumerate(s) for w in word(ch, x - size / 4, y + i * size * gap, size, c, False, .42)]
def fins(w, tall, out, c='e4e6e8'): return [fade(dim(c, -.15), c, x0=-w / 2 - out, x1=-w / 2) + ' M%s %sL%s %sV0H%sZ' % tuple(map(n, (-w / 2, -tall, -w / 2 - out, -tall * .4, -w / 2))), dim(c, -.22) + ' M%s %sL%s %sV0H%sZ' % tuple(map(n, (w / 2, -tall, w / 2 + out, -tall * .4, w / 2)))]
def rings(w, ys, c='2a3a63', t=.32): return [c + ' ' + ''.join(box(-w / 2, y - t / 2, w / 2, y + t / 2) for y in ys)]
def lattice(w, y0, y1, dark='26292e', light='d8dadc'):
    """An open truss between two stages."""
    m = 4; d = w / m
    return [dark + ' ' + box(-w / 2, y0, w / 2, y1), '%s~%s ' % (light, n(w * .045)) + ''.join('M%s %sL%s %sM%s %sL%s %s' % tuple(map(n, (i * d - w / 2, y0, i * d + d - w / 2, y1, i * d - w / 2, y1, i * d + d - w / 2, y0))) for i in range(m))]
def ticks(x, y0, y1, k=.3, c='c8323a'):
    """The red and white check line up the side, by which cameras see it turn."""
    m = int(abs(y1 - y0) / k); return [c + ' ' + ''.join(box(x + (i % 2) * k * .8, y0 + (y1 - y0) * i / m, x + (i % 2 + 1) * k * .8, y0 + (y1 - y0) * (i + 1) / m) for i in range(m))]
def checked(w, y0, y1, a='b8323a', b='f2efe9', nx=5, ny=4): return band(w, y0, y1, b) + [a + ' ' + ''.join(box(-w / 2 + w * i / nx, y0 + (y1 - y0) * j / ny, -w / 2 + w * (i + 1) / nx, y0 + (y1 - y0) * (j + 1) / ny) for i in range(nx) for j in range(ny) if (i + j) % 2 == 0)]
def mark(y, r, c='24509c', x=0): return ['%s~%s ' % (c, n(r * .2)) + oval(x, y, r, r), '%s~%s M%s %sL%s %sL%s %s' % (c, n(r * .3), n(x - r * .5), n(y + r * .55), n(x), n(y - r * .6), n(x + r * .5), n(y + r * .55))]  # The round sign of China's space industry.
def esa(x, y, size, c='24282e'):
    """ESA's sign low down, its letters read from there up."""
    k = size / 4; o = '%s~%s ' % (c, n(.8 * k))
    for i, ch in enumerate('esa'):
        at = y - size * 1.1 - i * 3.9 * k
        pts = {'e': [(1.5, 0), (1.5, 3), (0, 3), (0, 0), (3, 0), (3, 2.7)], 's': [(0, 2.8), (0, 0), (1.5, 0), (1.5, 2.8), (3, 2.8), (3, 0)], 'a': [(0, .2), (0, 2.8), (3, 2.8), (3, 0), (1.5, 0), (1.5, 2.8)]}[ch]
        o += ''.join(('L' if j else 'M') + '%s %s' % (n(x + (v[0] - 1.5) * k), n(at - v[1] * k)) for j, v in enumerate(pts))
    return [c + ' ' + oval(x, y, size * .55, size * .55), 'e8e4da ' + oval(x + size * .1, y - size * .08, size * .17, size * .17), o]
CN = '24509c'; HAN = '中国航天'

F9 = band(3.7, -1.6, 0, '2b2d31') + seams(3.7, (-15.5, -17.2, -30.5)) + pipe(-.9, -35.6, -1.6, 'e8eaeb', .22)
CORE = band(3.7, -42, -35.8, '232529') + seams(3.7, (-38.9,), '50808890')
# What each has besides: first, second, top, booster. bells: how many engines are seen from the side, their width and length; bell: that of the second stage.
# Signs of one flight (a NASA badge, a customer's logo) stay off. Lettering only where a photo shows it or it is sure.
LOOKS = {
    'Soyuz 2.1b': dict(like='Soyuz', second=lattice(2.7, -.9, 0, '3a3f42', 'c9ccc8') + band(2.7, -2.7, -.9, 'dd6a28') + band(2.7, -4.2, -2.7, '6f756c') + band(2.7, -5.8, -4.2, 'eceee8') + band(2.7, -7, -5.8, '6f756c'), color='7d8378'),
    'Tianlong': dict(bells=(3, 1, .9), first=seams(3.8, (-8, -20, -33)) + rings(3.8, (-44.6,), '5a5f66', .3) + ['80707880~.1 ' + ''.join('M%s -44V-41' % n(-1.6 + i * .4) for i in range(9))], second=rings(3.8, (-.2, -10.6), '4a4f56', .3) + seams(3.8, (-5,)), top=CHINA(0, -7, 1.6)),
    'Astra Rocket': dict(bells=(2, .6, .5), color='b9b7b0', first=usa(-.3, -11.6, .8) + seams(1.8, [-1.1 * i for i in range(1, 13)], '40303840', .05) + ['1d2024 M-.4 -9L.2 -10.2L.6 -8.8L.2 -9.2Z'], second=rings(1.8, (-.2, -1.7), 'dcdedf', .14)),
    'Minotaur-C': dict(bells=(1, 1.4, .9), color='dedcd4', first=seams(2.3, (-.8, -1.4, -10.4), t=.09), own=('second',), second=[cone(2.3, 0, 1.4, -2.6, '1f2542'), tube(1.3, -9, -2.6, 'dedcd4')] + usa(0, -8, .6) + seams(1.3, (-5.4, -8.6))),
    'Minotaur I': dict(bells=(1, 1.1, .7), color='e8b81e', first=['c0a07808~.07 ' + ''.join('M-.85 %sH.85' % n(-i * 1.1) for i in range(1, 9)), 'a0b88a10~.1 M.5 -10V-1', 'c8323a M-.3 -7L-.1 -7.4L.1 -7Z'] + rings(1.7, (-9.7,), 'c99a14', .2) + band(1.7, -11, -9.8, 'f1f1ee'), second=usa(0, -2, .8) + seams(1.3, (-2.8,)), sharp=.6),
    # KSC-20201120-PH-SPX01_0005, KSC-20260927-PH-SPX01_0008
    'Falcon 9': dict(bells=(3, .95, .7), first=F9 + soot(3.7, -30, -1.6) + CORE + usa(.5, -34.6, 1.4) + stack('SPACEX', .5, -27, 1.15, '2f5fae'), bell=(2.5, 2.6), second=seams(3.7, (-5.2, -9.6)) + pipe(-.9, -13.6, -.4, 'e8eaeb')),
    # KSC-20241013-PH-SPX02_0001, KSC-20231010-PH-SPX01_0003: the middle one is often new, the outer ones have flown
    'Falcon Heavy': dict(bells=(3, .95, .7), first=F9 + soot(3.7, -14, 0, '38') + CORE, bell=(2.5, 2.6), second=seams(3.7, (-5.2, -9.6)) + pipe(-.9, -13.6, -.4, 'e8eaeb') + usa(.4, -2.6, 1.6),
        booster=F9 + soot(3.7, -36, 0, 'a0')+ soot(3.7, -30, 0, '50') + ['26292d ' + box(-1.95, -37.6, -1.2, -36) + box(1.2, -37.6, 1.95, -36), 'd034373c M-1.95 -1L-1.5 -9.5L-1.1 -1ZM1.95 -1L1.5 -9.5L1.1 -1Z'] + seams(3.7, (-36, -38.1))),
    # NHQ20261217_admin_0001 and _0006 (the booster); the ship from published descriptions
    'Starship': dict(bells=(6, 1.25, 1.1), first=seams(9, [-1.83 * i for i in range(1, 38)], '28303840', .1) + band(9, -72, -68.4, '4a4f55') + ['c0181b1f ' + ''.join('M%s -71.6H%sL%s -68.8H%sZ' % (n(x - .7), n(x + .7), n(x + .25), n(x - .25)) for x in (-3.4, -1.7, 0, 1.7, 3.4)), fade('6f757c', 'b4bac0', '6f757c', x0=-5.2, x1=-4.3) + ' M-4.5 -25L-5.2 -23V-2H-4.5Z', '5b6168 M4.5 -25L5.2 -23V-2H4.5Z', '70404850~.5 M-1.6 -64V-3'] + soot(9, -14, 0, '60')),
    # KSC-20251113-PH-BLU01_0001 and _0005: gold where it gets hot
    'New Glenn': dict(bells=(4, 1.7, 1.5), first=['f0f2f5 M-3.5 -14L-5.3 -4.4V-2H-3.5ZM3.5 -14L5.3 -4.4V-2H3.5Z', 'b98a4a~.4 M-3.5 -14L-5.3 -4.4V-2M3.5 -14L5.3 -4.4V-2', '8f6a38 M-3.5 -52.4L-5.9 -53.4V-55.4L-3.5 -56ZM3.5 -52.4L5.9 -53.4V-55.4L3.5 -56Z'] + band(7, -6, 0, 'a57b42') + ['70523a1e~.12 M-3.5 -3H3.5M-2 -6V0M0 -6V0M2 -6V0'] + band(7, -57, -52.4, '6b5536') + ['70302414~.14 M-3.5 -54.7H3.5'] + seams(7, (-19, -36, -48)) + pipe(-2, -52, -6.2, 'c9b48c', .4) + band(7, -9.6, -7.4, '2a62ae') + ['f0f2f5~.24 M-1.4 -7.9C-.4 -8.2 .6 -8.6 1.3 -9.2'] + word('BLUE ORIGIN', .4, -27, 1.9, '24508c') + usa(.4, -32, 2.2) + word('NEW GLENN', .4, -45, 1.2, '5a6068'), bell=(3, 2.8), second=seams(7, (-5, -11))),
    # KSC-20240105-PH-CSH01_0039
    'Vulcan': dict(bells=(2, 1.9, 1.8), first=['c8333c M-2.7 -21C-.2 -20.5 1.4 -17 .9 -13C.5 -9.6 -1 -7.2 -2.7 -6.4Z', '4a4f56 M-2.7 -5.6C.3 -7 2 -10.5 2 -15.4C2.6 -9 1.4 -3.4 -.6 -1.2H-2.7Z', '80858c M2.7 -17C2.9 -10 2.2 -4 .4 -1.2H2.7Z', '3a3e44 ' + box(-2.7, -27.4, 2.7, -26.4)] + band(5.4, -1.2, 0, '3a3e44') + seams(5.4, (-24, -31)), bell=(1.7, 2.4), second=seams(5.4, (-3.4, -9)) + word('ULA', 0, -7.4, 1.5, '1f3a78', False), booster=seams(1.6, (-2, -8, -14))),
    # KSC-20200728-PH-JBS01_0081, KSC-20210713-PH-ANV01_0177
    'Atlas V': dict(bells=(2, 1.35, 1.6), color='a87f68', first=band(3.8, -2.6, 0, 'e8e6e0') + seams(3.8, (-9.8, -19, -30.4), '60482c1c') + pipe(1.1, -30.4, -2.6, 'd9d3c4', .28) + band(3.8, -32, -31.2, 'e4dccd'), bell=(1.5, 2.2), second=seams(3.1, (-3, -10)) + word('ULA', 0, -9.2, .85, '1f3a78', False), top=usa(0, -8.6, 2.4) + ['2c5cae M-1.2 -4L-.7 -6.4H.7L1.2 -4H.4L.1 -5.6L-.4 -4Z'], booster=seams(1.6, (-2.2, -9))),
    'Atlas V N': dict(like='Atlas V'),
    # KSC-01172026-Artemis II_Rollout-9 and -23
    'Space Launch System': dict(own=('second',), bells=(3, 2.3, 2.4), first=[fade('00f0b070', '40f3bd80', '00f0b070', y0=-46, y1=-38) + ' ' + box(-4.2, -46, 4.2, -38)] + band(8.4, -44.4, -43.6, 'e8b277') + band(8.4, -51.6, -50.8, 'e8b277') + seams(8.4, (-6, -48, -60), '505a2c10', .16) + pipe(-3, -58, -2, 'e6d9c4', .4) + pipe(3.3, -43, -2, 'c98a4a', .3) + band(8.4, -2.2, 0, 'b06a30'), bell=(2.1, 2.6), second=[cone(8.4, 0, 5.1, -8, 'd8803c'), tube(5.1, -12, -8, 'f0f0f0')] + seams(5.1, (-8.2, -10.4)),
        booster=band(3.7, -2.4, 0, '3b3f45') + seams(3.7, (-10.5, -18.6, -26.7, -34.8, -42.9), '90505860', .14) + ['30343a ' + box(-1.85, -44.4, 1.85, -43.6)] + worm(.15, -24.4, 2.1, 'd3262e') + ['30343a ' + ''.join(box(x, y, x + .3, y + 1.6) for x, y in ((-1.2, -41), (-.9, -39.4), (-1.2, -22), (-.9, -20.4), (-1.2, -12), (-.9, -10.4)))], bsharp=.15),
    # KSC-20240525-PH-RKL01_0003, KSC-20230507-PH-RLS01_0006
    'Electron': dict(bells=(3, .32, .3), first=seams(1.2, (-11.5, -4.2, -7.8), '60808890', .03) + pipe(-.2, -11.2, -.4, '4a4e55', .06) + stack('ELECTRON', .26, -3.9, .24, 'd8dbde', 1.6), bell=(.8, .9), second=seams(1.2, (-1.2,), '60808890', .03), sharp=.12, top=['d9dcdf ' + box(-.6, -.3, .6, 0)]),
    'Neutron': dict(bells=(4, 1.2, 1), own=('first', 'second'), first=[cone(7, 0, 6.3, -28, '3a3634')] + ['23201f M-3.4 -9L-4.7 -2V0H-3.4ZM3.4 -9L4.7 -2V0H3.4Z', '8c8a8a M-2.5 -1L-2.1 -15L-1.6 -1ZM2.5 -1L2.1 -15L1.6 -1Z', 'c0474a4e~.1 M-3.5 -1.2H3.5'] + stack('NEUTRON', 0, -26, .8, 'c9c6c2', 1.5) + seams(6.4, (-27.4,), '50808890'), second=[cone(6.3, 0, 6, -4, '3a3634'), 'c9c6c2~.16 M-1 -1.3H.9M-1 -2H.4L.9 -2.7', 'c8323a~.16 M.2 -1.6L1 -2.9'], bell=(2, 1.8), sharp=.3, top=['23201f M-3 -5.4L-4.5 -4V-2.8L-3 -2.4ZM3 -5.4L4.5 -4V-2.8L3 -2.4Z', '2b2827 M-.25 -5.6H.25L.4 -2.6H-.4Z']),
    # KSC-20240701-PH-FRF01_0005 and _0014
    'Firefly Alpha': dict(bells=(2, .6, .55), first=seams(1.8, (-5, -11), '50808890') + stack('FIREFLY', 0, -17.2, .95, 'eceeef', 1.4) + ['f2d024~.2 M.1 %sL.36 %s' % (n(-8.8), n(-9.2))], second=band(1.8, -6, -4.7, 'f0f1f1') + band(1.9, -4.75, -4.5, '6a4a40')),
    # 201309060003HQ
    'Minotaur IV': dict(like='Minotaur'),
    'Minotaur': dict(bells=(1, 1.3, .8), first=seams(2.3, (-5, -9.6), t=.07) + word('MINOTAUR', 0, -12.6, .3, '30353b', False), second=seams(2.3, (-1.4, -3))),
    # KSC-07PD-0974, VAFB-20181014-PH_TNV01_0037: three fins at its tail
    'Pegasus': dict(bells=(1, .8, .6), first=['d3d6d8 M-.6 -1.7L-1.5 -.5V-.15L-.6 -.3Z', 'e6e8ea M.6 -1.7L1.5 -.5V-.15L.6 -.3Z', 'c2c6c9 M-.07 -1.8L.07 -1.8V-.2H-.07Z'] + seams(1.3, (-3, -8.8), t=.05)), 'Terran R': dict(bells=(4, 1.1, 1), first=['50606870~.1 ' + ''.join('M%s %sH%s' % (n(x * .9 - 2.2 + j % 2 * .45), n(-4 - j * .9), n(x * .9 - 1.9 + j % 2 * .45)) for j in range(9) for x in range(5))] + seams(5.5, (-13, -40)) + word('RELATIVITY', 0, -36, 1.7, '3a3f46') + ['4a4f56 M-2.75 -45.6L-4 -45V-43.4L-2.75 -43ZM2.75 -45.6L4 -45V-43.4L2.75 -43Z'], second=seams(5.5, (-1, -6, -12))), 'Nova': dict(bells=(3, .9, .8), first=seams(4.2, [-7.4 - i * .3 for i in range(5)] + [-21 - i * .22 for i in range(7)], '70404850', .07) + band(4.2, -26, -24, 'eceeee') + ['24262a ' + box(-2.1, -.6, 2.1, 0)], second=band(4.2, -5, 0, 'f0f1f1') + word('STOKE', 0, -4.6, .75, '1d2024', False) + ['1d2024 ' + oval(0, -2, .95, .95), 'f0f1f1 ' + oval(.3, -2.2, .4, .4)], color='b4b7b9', sharp=.25),
    'Ariane 6': dict(bells=(1, 2.1, 2.4), first=band(5.4, -2.5, 0, 'd8d5cc') + seams(5.4, (-9, -20)) + band(5.4, -31, -26.6, 'cfcdc8') + seams(5.4, (-26.6, -29), '80505860') + ['24282e ' + oval(-1.1, -23.1, .55, .55)] + word('esa', .8, -23.9, 1.2, '24282e', False), bell=(1.9, 2.2), second=band(5.4, -5.4, 0, 'dad8d3') + seams(5.4, (-2.6, -5.4, -8), '80505860'), top=['24282e~.24 ' + oval(.9, -11.8, 1, 1), '24282e~.3 M-.4 -5.4L.3 -7.2L1 -5.4'], sharp=.35, booster=seams(3.4, (-3,), t=.12) + ['60646a ' + box(-1.7, -8.4, 1.7, -7.7)], bsharp=.12, bcone=1.75),
    'Vega': dict(bells=(1, 1.7, 1), first=band(3.4, -.5, 0, '6d6455') + seams(3.4, (-1.6,)) + ['e6e0d4 ' + box(-1.6, -10.4, 1.6, -10.3)] + esa(-.1, -2.4, 1.25) + ['c8323a~.14 M.7 -10V-6.4', '24509c~.14 M.7 -9V-8.4M.7 -7.4V-6.9'], own=('second',), second=[cone(3.4, 0, 2.4, -1.6, 'e8e4da'), tube(2.4, -12, -1.6, 'f1efe9')] + rings(2.4, (-2.4, -6.8, -8.4, -11), '4a4436', .22) + ['3a3f46~.16 M-.5 -4.2L0 -5L.5 -4.2'], top=['24509c~.12 ' + oval(0, -5.2, .7, .34), '3a3f46 ' + oval(0, -6.8, .4, .4)]),
    # NHQ202511260004
    'Soyuz': dict(bells=(2, .8, .7), first=band(2.9, -4.5, 0, 'c98a4b') + seams(2.9, (-11, -20), t=.08) + ['e02a2c30 ' + box(-1.45, -28, 1.45, -26.4), 'b8b0a0~.12 M-1.45 -26.4L-.7 -28L0 -26.4L.7 -28L1.45 -26.4'], color='9aa39a', bell=(1.7, 1.1), second=band(2.7, -7, -5.8, 'd8d8d2') + seams(2.7, (-2.2,), t=.08) + RUSSIA(0, -4.8, 1.1)),
    'Soyuz-5': dict(bells=(1, 2.2, 2), first=stack('SUNKAR', 0, -9.8, .95, '2b3350', 1.45) + stack('SOYUZ', 0, -18, .95, '2b3350', 1.45) + ['2f6fc0 ' + box(-.5, -27.6, .5, -26.6)] + rings(4.1, (-10.8,), 'c4c7ca', 1) + lattice(4.1, -40, -36.6, '1f2226', '4c5158') + ['50404850~.12 M1.4 -36V-1'], second=seams(4.1, (-1.2, -7)), top=RUSSIA(-.75, -6.6, 1.2) + ['49a9bf ' + box(.2, -6.6, 1.4, -5.83), '2f3a78 M0 -3L-1.2 -4.8L-.4 -4.2L0 -5L.4 -4.2L1.2 -4.8Z'], sharp=.6),
    'Angara 1': dict(bells=(1, 1.7, 1.6), color='e4e4e2', first=rings(2.9, (-23,), '6a6e74', .2) + seams(2.9, (-8, -16)) + ['3a3f46 ' + oval(0, -6, .5, .5)], second=band(2.7, -.8, 0, '6f747a'), sharp=.12, top=RUSSIA(0, -4.6, 1.2) + ['30343a~.12 ' + oval(0, -2.8, .5, .5)]),
    'Angara A5': dict(bells=(1, 1.7, 1.6), color='dcdedf', first=seams(2.9, (-8, -23)), second=band(3.6, -3.6, 0, 'c9ccce') + rings(3.6, (-3.8, -9), '4a4f56', .5) + rings(3.6, (-13.7,), '5a5f66', .5) + seams(3.6, (-11,)), sharp=.12, booster=seams(2.9, (-6.6, -20)) + ['b8323a~.22 ' + oval(0, -5, .7, .7), 'b8323a ' + oval(0, -5, .32, .32), 'a0505860 ' + box(-.35, -19, .35, -18.6) + box(-.35, -18.2, .35, -17.8)], bsharp=.3),
    'Proton': dict(bells=(3, 1.2, 1), own=('first',), first=[tube(4.1, -21, 0, 'c9ccce')] + lattice(4.1, -21, -17.6, '8b8f93', 'f0f1f1') + [x for a, w in ((-2.45, 1.7), (2.45, 1.7), (-.95, 1.8), (.95, 1.8)) for x in (lift(tube(w, -14.4, 0, 'd3d6d9'), 0, a), lift(cone(w, -14.4, .3, -17.4, 'd3d6d9'), 0, a), '50404850~.1 M%s -14.4H%s' % (n(a - w / 2), n(a + w / 2)))] + ['a03c4147 ' + box(-3.3, -.7, 3.3, 0)], second=['24509c ' + oval(0, -3.6, .95, .95), 'f0f2f4~.16 M-.6 -3.2L0 -4.2L.5 -3.3'] + seams(4.1, (-1, -6, -13.4), '60505860') + RUSSIA(.9, -14.6, 1.3) + ['3a3f46 ' + box(-.3, -16, .3, -15.4)] + rings(4.1, (-20.8,), '26292e', .5), sharp=.08),
    'H3': dict(bells=(2, 1.7, 1.7), color='d9963c', first=band(5.3, -2.6, 0, 'c9b070') + ['b0e8d9a0~.16 M-1.7 -34V-2.6'] + seams(5.3, (-11, -23), '505a3c10') + rings(5.3, (-35.4, -34.2), '8f9a6a', .5) + JAPAN(0, -31.6, 1.5) + stack('JAPAN', 0, -29.4, 1.5, '1f2226', 1.5), second=band(5.3, -11, -3.2, 'b6ac5e') + rings(5.3, (-3.4,), '8f9a6a', .4) + seams(5.3, (-7,), '505a3c10'), top=['30343a ' + box(-1.2, -3.4, -.7, -1.6)] + word('H3', .7, -3, 1.1, '30343a', False), booster=seams(2.5, (-2.6, -10))),
    'Epsilon': dict(bells=(1, 1.5, 1), first=band(2.6, -1.6, 0, 'd8dadb') + rings(2.6, (-1.9,), 'c8323a', .22) + ['c8323a ' + box(.62, -10.6, .8, -2.2)] + word('EPSILON', -.05, -7.4, .75, 'c8323a') + seams(2.6, (-11.4,)), second=seams(2.5, (-.6, -4.2)) + ['c8323a~.26 M-.7 -1.4L0 -2.8L.7 -1.4M-.2 -1.4L.3 -2.3'], sharp=.2),
    'Kii': dict(bells=(1, .8, .6), first=stack('SPACE', 0, -9.6, .5, '23262b', 1.55) + stack('ONE', 0, -5.2, .5, '23262b', 1.55), second=['16181c M-.3 -1L.2 -2.1V-1.2L-.1 -.8Z'] + rings(1.35, (-2.6,), '7a7f86', .07) + rings(1.35, (-.05,), 'c8a0a0', .07), sharp=.2),
    'PSLV': dict(bells=(1, 1.6, 1.2), color='f1ece2', first=band(2.8, -3, 0, '8c2f2c') + ['8c2f2c M-.45 -6.4L0 -7.4L.45 -6.4Z'] + stack('INDIA', 0, -18.9, .85, '23262b', 1.55) + seams(2.8, (-10, -19.4)), second=band(2.8, -4.4, 0, '8c2f2c') + band(2.8, -10.4, -4.4, 'f1ece2') + stack('PSLV', 0, -9.8, .8, '23262b', 1.55) + band(2.8, -15, -10.4, '8c2f2c'), top=INDIA(0, -5.2, 1.3) + word('ISRO', 0, -3.8, .6, '23262b', False) + seams(3.2, (-1.4,)), sharp=.45, booster=seams(1, (-2, -8), t=.07)),
    'GSLV': dict(bells=(1, 1.6, 1.2), color='f1ece2', first=seams(2.8, (-3.4, -10.2, -17)), second=lattice(2.8, -1.8, 0, '2a2c30', '6a6e74') + seams(2.8, (-5, -8.8)) + ['b0505860~.16 ' + oval(0, -5.6, .5, .5)] + band(2.8, -13, -9.8, '3c3d3e') + band(2.8, -18, -13.4, '2a2b2d') + rings(2.8, (-13.2,), 'd8d4ca', .4), top=INDIA(0, -5, 1.5) + word('ISRO', 0, -3.5, .65, '23262b', False), booster=seams(2.1, (-3, -11.4), t=.08) + stack('INDIA', 0, -15.6, .72, '23262b', 1.5), bsharp=.3),
    'Launch Vehicle Mark-3': dict(bells=(2, 1.2, 1.2), color='efe9de', first=seams(4, (-4, -13)), second=band(4, -4.4, 0, 'efe9de') + seams(4, (-1, -4.4)) + band(4, -13.6, -4.4, '2b2b2d') + rings(4, (-6.6,), '4a4b4d', .3) + seams(4, (-10,), '60808890'), top=INDIA(0, -6.2, 1.9) + word('ISRO', 0, -4.4, .85, '23262b', False), booster=seams(3.2, (-3, -11, -18.6), t=.12) + stack('INDIA', 0, -19.6, .95, '23262b', 1.5), bsharp=.35),
    'SSLV': dict(bells=(1, 1.1, .8), first=band(2, -.9, 0, '9c4a30') + checked(2, -2.6, -.9) + checked(2, -6.4, -5) + rings(2, (-6.8,), '3a3f6a', .16) + rings(2, (-14.4,), '3a3f6a', .16) + checked(2, -16.2, -14.8) + ['3a3f46 ' + box(-.18, -12.6, .18, -12) + box(-.18, -11.4, .18, -10.8) + box(-.18, -10.2, .18, -9.6)], second=checked(2, -1.8, -.2) + seams(2, (-3, -4.4)) + band(2, -7.4, -5, '3f97c6') + ['c0e8f2f8~.14 M-.5 -5.6V-6.8L.4 -5.6V-6.8'], top=INDIA(0, -3.2, .9)), 'Vikram': dict(bells=(1, .9, .7), first=band(1.7, -8.9, 0, '1f4f9c') + stack('SKYROOT', 0, -7.6, .55, 'eef2f6', 1.65) + ['%s M-.85 %sL0 %sL.85 %sV%sL0 %sL-.85 %sZ' % (c, *map(n, (y, y - .7, y, y + h, y + h - .7, y + h))) for c, y, h in (('f0f0f0', -9.3, .8), ('dd4a2c', -9.1, .75), ('f0a030', -9.9, .55), ('7d8790', -10.5, .35), ('7d8790', -11, .3))], second=seams(1.7, (-1.4, -4)) + stack('VIKRAM', 0, -5.2, .36, '5a6068', 1.7), top=INDIA(0, -2.6, .7), sharp=.35),
    'KSLV-2': dict(bells=(2, 1.1, 1), first=seams(3.5, (-7, -12.4)) + stack('KSLV-Ⅱ', 0, -20.4, .95, '23262b', 1.45) + ['50606a74~.06 M-1.2 -7V-1M-.4 -7V-1M.4 -7V-1M1.2 -7V-1'], own=('second',), second=[cone(3.5, 0, 2.6, -2.4, 'f0f0f0'), tube(2.6, -16, -2.4, 'f0f0f0')] + seams(2.6, (-2.4, -8.4)) + stack('KOREA', 0, -14.6, .75, '23262b', 1.5), top=KOREA(0, -3.8, 1.5) + seams(2.6, (-1,))),
    'Spectrum': dict(bells=(2, .6, .5), color='26292c', first=band(2, -1.8, 0, 'eceeee') + ['e6e8ea ' + box(-.3, -13.5, .1, -13.35) + box(-.3, -5.1, .1, -4.95) + box(-.36, -11.6, -.28, -9.9)] + seams(2, (-9,), '90a8b0b8', .06), second=band(2, -2, 0, 'eceeee') + ['26292c ' + box(-.7, -2, .1, -1.3) + box(.5, -2, 1, -1.3), '16181a ' + box(-1.15, -4.2, 1.15, -3.8)] + ['e6e8ea ' + box(-.7, -4.8, -.3, -4.5) + box(.3, -4.8, .7, -4.5)], sharp=.35), 'Eris': dict(bells=(1, 1, .8), color='eceef0', first=['24408c M-.7 -10.4C-.2 -11.6 .8 -11.2 .7 -10.2C.4 -10.8 -.1 -10.8 -.3 -10.1ZM.7 -9.2C.2 -8 -.8 -8.4 -.7 -9.4C-.4 -8.8 .1 -8.8 .3 -9.5Z'] + seams(2, (-3.4, -7.4, -13.2)), own=('second',), second=[cone(2, 0, 1.5, -.9, 'dfe2e4'), tube(1.5, -4, -.9, 'eceef0')] + seams(1.5, (-.9,)) + rings(1.5, (-3.8,), '6a6f76', .14), sharp=.15),
    'Zhuque-3': dict(bells=(3, 1, .9), color='aeb8c0', first=seams(4.5, [-1.9 * i for i in range(1, 24)], '28303840', .07) + word('LANDSPACE', 0, -21, 1.2, '50606870') + ['e0b8404a M0 -39L.7 -35.6L2.1 -34.4L.9 -32.6L.8 -29L-.4 -32L-2 -31.6L-1 -34.4L-1.6 -37L-.3 -36.2Z', 'b0b8404a ' + ''.join(box(-1.4 + i * .8, -27.6, -1 + i * .8, -24.4) for i in range(4)), '3a3f46 ' + box(-2.25, -44.2, 2.25, -43)], second=band(4.5, -5, 0, 'eceeee') + stack('ZQ-3', 0, -4.6, .75, '1f2226', 1.4) + band(4.5, -9, -5, '8795a0') + rings(4.5, (-5.2, -8.8), '3a4148', .5), sharp=.25, top=CHINA(0, -7.4, 1.5)),
    'Zhuque-2': dict(bells=(2, 1.1, 1), color='eef0ec', first=fins(3.35, 5, .8, 'dfe3df') + seams(3.35, (-5, -24)) + word('LANDSPACE', .2, -16.4, 1.1, '1f2226') + ['c8262c M.2 -28L1.675 -29V-15.6L.9 -20ZM-1.675 -34V-30L.4 -33L-.2 -34Z'], second=['c8262c M-1.675 0H-.2L-1.675 -3Z'] + rings(3.35, (-1.4,), '4a4f56', .3) + seams(3.35, (-6,)), top=CHINA(.2, -4.6, 1.3)),
}
# China's, from the photos of LL: blue signs down the side (China, spaceflight), the flag on the nose cone, blue rings, red checks.
LOOKS.update({
    'Long March': dict(bells=(2, 1.2, 1), first=fins(3.35, 3, 1.1) + rings(3.35, (-.4, -11, -19.6)) + signs(HAN, -18.4, 1.35, CN) + lattice(3.35, -28, -26.4, '2a3550', 'eceeee'), second=rings(3.35, (-.3, -11.7)) + mark(-9.4, .75) + seams(3.35, (-6,)), top=CHINA(0, -4.6, 1.8)),
    'Long March 2F': dict(bells=(2, 1.2, 1), color='e6e6e1', first=rings(3.35, (-27.8, -20), t=.24) + signs(HAN[2:], -26.6, 1.3, CN) + seams(3.35, (-14,)), second=lattice(3.35, -1.2, 0, '4a4f58', 'e6e6e1') + signs(HAN, -10, 1.6, CN) + CHINA(0, -13, 1.9) + rings(3.35, (-10.8, -13.7), t=.24), booster=fins(2.25, 2, .8, 'd9dad6') + seams(2.25, (-1.4, -7), t=.1) + ticks(-.95, -10.6, -2.4, .2), bsharp=.12),
    'Long March 3B': dict(bells=(2, 1.2, 1), first=rings(3.35, (-25.6, -17.4), t=.24) + signs(HAN, -24.6, 1.3, CN), second=lattice(3.35, -1.2, 0, '2a3550', 'eceeee') + word('CZ-3B', 0, -4.8, .85, '2a3a63', False) + rings(3.35, (-7, -19.4), t=.24) + mark(-13, 1.05), sharp=.62, top=CHINA(0, -4.4, 1.6), booster=fins(2.25, 2, .8) + seams(2.25, (-1.4, -7), t=.1) + rings(2.25, (-12.3,), t=.2), bsharp=.3),
    'Long March 3C': dict(like='Long March 3B', second=lattice(3.35, -1.2, 0, '2a3550', 'eceeee') + word('CZ-3C', 0, -4.8, .85, '2a3a63', False) + rings(3.35, (-7, -19.4), t=.24) + mark(-13, 1.05)),
    'Long March 5': dict(bells=(2, 1.9, 1.8), first=seams(5, (-3, -29, -32.6)) + ['c8323a~.28 ' + oval(0, -30.8, .7, .7)], second=signs(HAN, -9.6, 1.7, CN) + mark(-11, .65), top=CHINA(0, -7.6, 2.4) + seams(5.2, (-3.4,)), sharp=.3, booster=seams(3.35, (-2.6, -13), t=.12) + ticks(-1.4, -20, -2.6, .26), bsharp=.22),
    'Long March 5B': dict(like='Long March 5', first=seams(5, (-3, -29)) + mark(-31.2, 1.1), second=[], top=CHINA(0, -14, 3) + signs('中国载人航天', -11, 1.3, CN) + seams(5.2, (-1,))),
    'Long March 6': dict(bells=(1, 1.6, 1.3), first=rings(3.35, (-1.6, -14), '30363f', 1) + ticks(.9, -12.8, -2.6, .26) + signs(HAN, -12, 1.3, CN, -.4), own=('second',), second=[cone(3.35, 0, 2.25, -1.8, 'f0f0f0'), tube(2.25, -8, -1.8, 'f0f0f0')] + rings(2.25, (-2.4, -7.4), '30363f', .8) + seams(2.25, (-5,)), top=CHINA(0, -3, 1.1), sharp=.25),
    'Long March 6A': dict(bells=(2, 1.2, 1), first=rings(3.35, (-26.6,), '30363f', .3) + signs(HAN, -25, 1.5, CN) + ticks(-1.5, -26, -14, .22), second=word('CZ-6A', 0, -2.6, .85, '2a3a63', False) + band(3.35, -7.6, -5.4, '8d9196') + rings(3.35, (-.4, -9.6), '30363f', .24), top=CHINA(0, -6, 1.8), booster=fins(2, 1.6, .7) + ticks(-.85, -10.6, -1.8, .2) + rings(2, (-1.7,), '30363f', .2), bsharp=.15),
    'Long March 7': dict(bells=(2, 1.2, 1), first=seams(3.35, (-9, -20)), second=signs(HAN, -9.4, 1.5, CN) + rings(3.35, (-1.2, -10.5), t=.24), top=CHINA(0, -6.6, 2) + seams(4.2, (-3.4,)), booster=fins(2.25, 2.4, .9) + rings(2.25, (-2.6, -13, -22.8), t=.2) + ticks(-.95, -22, -3, .2), bsharp=.18),
    'Long March 8': dict(bells=(2, 1.2, 1), color='e6e8ea', first=stack('CZ-8', 0, -23, 1.6, '2a3a63', 1.45) + rings(3.35, (-26, -2.4), t=.22), second=signs(HAN, -8.6, 1.4, CN) + rings(3.35, (-.4, -9.6), t=.22), top=CHINA(0, -6.6, 2), booster=seams(2.25, (-2.6, -13), t=.1) + rings(2.25, (-22.8,), t=.2), bsharp=.18),
    'Long March 8A': dict(like='Long March 8', first=stack('CZ-8A', 0, -23, 1.6, '2a3a63', 1.45) + rings(3.35, (-26, -2.4), t=.22), second=signs(HAN, -10, 1.5, CN) + rings(3.35, (-.4, -11.6), t=.22), top=CHINA(0, -6, 2.1)),
    'Long March 10': dict(bells=(3, 1.2, 1.1), first=rings(5, (-3, -40), 'a4a9ae', .9), second=signs('中国载人航天', -19.6, 1.8, CN) + mark(-3.4, 1.1) + rings(5, (-8, -21), 'a4a9ae', .5), top=[], booster=fins(5, 4, 1.8) + rings(5, (-4, -34.6), 'a4a9ae', .9), bsharp=.15),
    'Long March 10A': dict(bells=(3, 1.2, 1.1), first=rings(5, (-2.6, -41.8), '3a4048', .8) + seams(5, (-12, -24, -36)) + ['40707a84~.12 M-1.4 -38V-4M1.4 -38V-4', '30363f ' + box(-2.2, -40.6, -1.2, -38.6) + box(1.2, -40.6, 2.2, -38.6)], second=seams(5, (-1.4, -8)), top=CHINA(-.8, -7.6, 1.8) + rings(5, (-.4,), '7a8088', .2)),
    'Long March 10B': dict(like='Long March 10A'),
    'Long March 11': dict(bells=(1, 1.2, .8), first=rings(2, (-.5, -8.4, -13.8), '3a4148', .2) + signs(HAN, -7.6, .85, CN), second=seams(2, (-2,)) + CHINA(0, -3.7, 1), sharp=.7),
    'Long March 12': dict(bells=(2, 1.3, 1.1), first=rings(3.8, (-39.6,), t=.5) + mark(-37, .9) + signs(HAN, -35, 1.8, CN) + seams(3.8, (-10, -22)), second=word('CZ-12', 0, -3, .85, '2a3a63', False) + band(3.8, -7.4, -6.2, '4a525c') + mark(-9, .7) + rings(3.8, (-.2, -10.6), t=.2), top=CHINA(0, -6, 2) + seams(5.2, (-2,)), sharp=.35),
    'Kuaizhou': dict(bells=(1, .9, .7), first=['4a4f56 M-.7 -.5H-1.3V-.2H-.7ZM.7 -.5H1.3V-.2H.7Z'] + rings(1.4, (-.2,), '6b5a4a', .3) + signs(HAN, -8, .8, 'c8323a', gap=2) + band(1.4, -13, -10.6, '5d5148'), second=band(1.4, -.8, 0, '5d5148') + signs('快舟', -3.1, .7, 'c8323a', gap=1.4) + rings(1.4, (-3.7,), '5d5148', .25), top=CHINA(0, -1.5, .85), sharp=.35),
    'Kinetica 1': dict(bells=(1, 1.6, 1.1), first=signs('中国科学院', -13, 1.1, '2b3350', gap=1.7) + seams(2.65, (-2, -14.6)), second=seams(2.65, (-.6, -5.4)) + ['2b3350~.14 ' + oval(0, -4, .5, .5)], top=CHINA(0, -4, 1.4), sharp=.35),
    'Kinetica 2': dict(bells=(2, 1.2, 1), first=signs('中科宇航', -26, 1.4, '2b3350', gap=1.7) + seams(3.35, (-3, -30)), second=band(3.35, -9, -1, 'b9bcc0') + rings(3.35, (-1, -8.8), '5a6068', .24), top=CHINA(0, -6, 1.7) + seams(4.2, (-2.4,)), booster=seams(3.35, (-3, -12, -22), t=.12), bsharp=.15),
    'Ceres': dict(bells=(1, .9, .7), first=rings(1.4, (-10.6,), 'c8323a', .16) + ['3a7f5c ' + box(-.3, -7, 0, -6.4), '24409c ' + box(0, -7, .3, -6.4)] + seams(1.4, (-1.2, -8.4), t=.05), second=seams(1.4, (-1.2,), t=.05) + ['5a6068~.08 M-.4 -2.6L0 -3.2L.4 -2.6'], top=CHINA(-.1, -1.9, .7)),
    'Smart Dragon': dict(bells=(1, 1.6, 1.1), first=rings(2.65, (-9.6,), '3a4a7c', .3) + ['3a4a9c ' + box(-.4, -17, .4, -16.2)] + seams(2.65, (-1.4,)), second=seams(2.65, (-.6, -5)), top=CHINA(0, -5, 1.6), sharp=.6),
})

def parts(line):
    name, first, second, top, boosters, fuel, _, flags = line.split('|')[:8]
    a = LOOKS.get(name, {}); a = dict(LOOKS[a['like']], **a) if 'like' in a else dict(a)
    w, h, c = first.split(','); w, h, c = float(w), float(h), a.get('color', c)
    count, bw, bh = a.get('bells', (2 if w > 1.6 and fuel != 'S' else 1, w * .42 if fuel != 'S' else w * .6, w * .4))
    out = {}
    out['first'] = [bell((i - (count - 1) / 2) * w / count * .98, bw, bh) for i in range(count)] + ([] if 'first' in a.get('own', ()) else [tube(w, -h, 0, c)]) + a.get('first', seams(w, (-h * .3, -h * .65)))
    w2, h2, c2 = second.split(','); w2, h2 = float(w2), float(h2)
    b = a.get('bell', (w2 * .5, w2 * .5))
    out['second'] = [bell(0, *b), tube(w2, -h2, 0, c2)] + a.get('second', seams(w2, (-h2 * .3, -h2 * .7)) if h2 > 2 else [])
    if 'second' in a.get('own', ()): out['second'] = [bell(0, *b)] + a['second']
    kind, w3, h3, c3 = top.split(','); w3, h3 = float(w3), float(h3)
    if kind in 'FN': out['top'] = nose(w3, w2, h3, c3, a.get('sharp', .5)) + a.get('top', [])
    if kind == 'T' or name.startswith('Soyuz') and 'P' in flags: out['crew'] = nose(w3, w2, h3 * .75, c3) + crew(w3, h3, c3)
    if kind == 'S': out['top'] = ship(w3, h3)
    if boosters:
        _, bw, bt, bc = boosters.split(','); bw, bt = float(bw), float(bt); up = bw * a.get('bcone', 1.6)
        if 'P' in flags: out['booster'] = strapon(bw, bt, bc)
        else: out['booster'] = [bell(0, bw * .62, bw * .45) if 'L' not in flags else bell(0, bw * .5, .7), tube(bw, -bt + up, 0, bc)] + a.get('booster', seams(bw, (-bt * .3, -bt * .6))) + [lift(x, -bt + up) for x in nose(bw, bw, up, bc, a.get('bsharp', .5))]
    return {name + ' ' + k: (max(w, w3), v) for k, v in out.items()}

def strapon(w, t, c):
    """Of a Soyuz: a long cone that leans on the core, here the one on the left."""
    h = w / 2; tip = h * .95
    return [bell(-h * .45, h * .8, .7), bell(h * .45, h * .8, .7), fade(*round_(c), x0=-h, x1=h) + ' M%s 0H%sL%s %sL%s %sH%sL%s %sZ' % tuple(map(n, (-h, h, h * .95, -t * .4, tip + .12, -t, tip - .12, -h * .6, -t * .42))),
            fade(*round_('c98a4b'), x0=-h, x1=h) + ' M%s 0H%sL%s %sH%sZ' % tuple(map(n, (-h, h, h * .97, -t * .17, -h * .86))), '50404850~.08 M%s %sH%sM%s %sH%s' % tuple(map(n, (-h * .72, -t * .34, h * .95, -h * .2, -t * .6, h * .95)))]

def crew(w, t, c):
    """The escape tower on a crew's fairing, and the four folded panels that steady it."""
    a, b = -t * .72, -t * 1.05
    return [tube(.62, b + 1.1, a, 'd8d8d4'), cone(.62, b + 1.1, .1, b, 'd8d8d4'), cone(1.25, a + .5, .62, a - .7, 'c9ccc8'), '6a7076 ' + ''.join('M%s %sL%s %sH%sZ' % tuple(map(n, (s * .3, b + 2, s * .75, b + 3, s * .3))) for s in (-1, 1)), '505a6068 ' + box(-w * .36, -t * .3, -w * .1, -t * .06) + box(w * .1, -t * .3, w * .36, -t * .06), '70404850~.06 M%s %sH%s' % (n(-w * .48), n(-t * .34), n(w * .48))]

def ship(w, t):
    """Starship: steel to the left, black tiles to the right, four flaps."""
    h = w / 2; up = 15.3
    hull = 'M%s 0V%sC%s %s %s %s 0 %sC%s %s %s %s %s %sV0Z' % tuple(map(n, (-h, up - t, -h, up * .45 - t, -h * .45, up * .05 - t, -t, h * .45, up * .05 - t, h, up * .45 - t, h, up - t)))
    tiles = 'M.7 0V%sC.7 %s .3 %s 0 %sC%s %s %s %s %s %sV0Z' % tuple(map(n, (up - t, up * .5 - t, up * .1 - t, -t, h * .45, up * .05 - t, h, up * .45 - t, h, up - t)))
    s = [bell(x, 1.9, 1.2) for x in (-2.6, 0, 2.6)]
    s += ['80868d M-3.2 -1L-8.2 -2.2V-8L-4 -15Z', '1f2125 M3.2 -1L8.2 -2.2V-8L4 -15Z', '80868d M-3.4 -41.5L-6.4 -38.6V-35L-4.2 -34Z', '1f2125 M3.4 -41.5L6.4 -38.6V-35L4.2 -34Z', '60c8ced4~.12 M-4.6 -13L-8 -7.6M-3.8 -40.6L-6.2 -38']
    s += [fade('7d838a', 'e3e7ea', 'b9bec3', '8d9399', x0=-h, x1=.8) + ' ' + hull, fade('2b2d32', '1f2125', '121316', x0=.7, x1=h) + ' ' + tiles]
    s += seams(w, [-1.83 * i for i in range(1, 20)], '26303840', .09) + ['30101215 ' + box(-3.4, -29.4, -.4, -28.2), '90202327~.1 M-3.4 -29.4H-.4V-28.2H-3.4Z', '30ffffff~.06 M1.6 -34V-1M2.6 -34V-1M3.5 -34V-1']
    return s

def drawings(rockets):
    out = {}
    for l in rockets: out.update(parts(l))
    return out
