"""How the rockets of rockets.py are drawn: their stages, tops and boosters, as lines E like those of spacecraft.py.

Every rocket gets a drawing from its line in rockets.py: sizes, colors, seams, engines. LOOKS adds what makes each one its
own, from photos: bands, lettering, flags, soot. A part is called first, second, top (the nose cone) or booster, and 0,0
is the middle of its foot. The app itself draws legs, grid fins and flames. A capsule on top comes from spacecraft.py.
Photos looked at are NASA's, their numbers are beside each rocket; those without a number follow published descriptions
and wait for a photo.
"""
import math
from spacecraft import fade, box, oval, n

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

F9 = band(3.7, -1.6, 0, '2b2d31') + seams(3.7, (-15.5, -17.2, -30.5)) + pipe(-.9, -35.6, -1.6, 'e8eaeb', .22)
CORE = band(3.7, -42, -35.8, '232529') + seams(3.7, (-38.9,), '50808890')
# What each has besides: first, second, top, booster. bells: how many engines are seen from the side, their width and length; bell: that of the second stage.
# Signs of one flight (a NASA badge, a customer's logo) stay off. Lettering only where a photo shows it or it is sure.
LOOKS = {
    # KSC-20201120-PH-SPX01_0005, KSC-20260927-PH-SPX01_0008
    'Falcon 9': dict(bells=(3, .95, .7), first=F9 + soot(3.7, -30, -1.6) + CORE + usa(.5, -34.6, 1.4) + stack('SPACEX', .5, -27, 1.15, '2f5fae'), bell=(2.5, 2.6), second=seams(3.7, (-5.2, -9.6)) + pipe(-.9, -13.6, -.4, 'e8eaeb')),
    # KSC-20241013-PH-SPX02_0001, KSC-20231010-PH-SPX01_0003: the middle one is often new, the outer ones have flown
    'Falcon Heavy': dict(bells=(3, .95, .7), first=F9 + soot(3.7, -14, 0, '38') + CORE, bell=(2.5, 2.6), second=seams(3.7, (-5.2, -9.6)) + pipe(-.9, -13.6, -.4, 'e8eaeb') + usa(.4, -2.6, 1.6),
        booster=F9 + soot(3.7, -36, 0, 'a0')+ soot(3.7, -30, 0, '50') + ['26292d ' + box(-1.95, -37.6, -1.2, -36) + box(1.2, -37.6, 1.95, -36), 'd034373c M-1.95 -1L-1.5 -9.5L-1.1 -1ZM1.95 -1L1.5 -9.5L1.1 -1Z'] + seams(3.7, (-36, -38.1))),
    # NHQ20261217_admin_0001 and _0006 (the booster); the ship from published descriptions
    'Starship': dict(bells=(6, 1.25, 1.1), first=seams(9, [-1.83 * i for i in range(1, 38)], '28303840', .1) + band(9, -72, -68.4, '4a4f55') + ['c0181b1f ' + ''.join('M%s -71.6H%sL%s -68.8H%sZ' % (n(x - .7), n(x + .7), n(x + .25), n(x - .25)) for x in (-3.4, -1.7, 0, 1.7, 3.4)), fade('6f757c', 'b4bac0', '6f757c', x0=-5.2, x1=-4.3) + ' M-4.5 -25L-5.2 -23V-2H-4.5Z', '5b6168 M4.5 -25L5.2 -23V-2H4.5Z', '70404850~.5 M-1.6 -64V-3'] + soot(9, -14, 0, '60')),
    # KSC-20251113-PH-BLU01_0001 and _0005: gold where it gets hot
    'New Glenn': dict(bells=(4, 1.7, 1.5), first=['f0f2f5 M-3.5 -14L-5.3 -4.4V-2H-3.5ZM3.5 -14L5.3 -4.4V-2H3.5Z', 'b98a4a~.4 M-3.5 -14L-5.3 -4.4V-2M3.5 -14L5.3 -4.4V-2', '8f6a38 M-3.5 -52.4L-5.9 -53.4V-55.4L-3.5 -56ZM3.5 -52.4L5.9 -53.4V-55.4L3.5 -56Z'] + band(7, -6, 0, 'a57b42') + ['70523a1e~.12 M-3.5 -3H3.5M-2 -6V0M0 -6V0M2 -6V0'] + band(7, -57, -52.4, '6b5536') + ['70302414~.14 M-3.5 -54.7H3.5'] + seams(7, (-19, -36, -48)) + pipe(-2, -52, -6.2, 'c9b48c', .4) + ['24508c M.4 -20C2.3 -17.4 2.3 -13.4 .8 -10C1.1 -13.6 1 -17 .4 -20Z'], bell=(3, 2.8), second=seams(7, (-5, -11))),
    # KSC-20240105-PH-CSH01_0039
    'Vulcan': dict(bells=(2, 1.9, 1.8), first=['c8333c M-2.7 -21C-.2 -20.5 1.4 -17 .9 -13C.5 -9.6 -1 -7.2 -2.7 -6.4Z', '4a4f56 M-2.7 -5.6C.3 -7 2 -10.5 2 -15.4C2.6 -9 1.4 -3.4 -.6 -1.2H-2.7Z', '80858c M2.7 -17C2.9 -10 2.2 -4 .4 -1.2H2.7Z', '3a3e44 ' + box(-2.7, -27.4, 2.7, -26.4)] + band(5.4, -1.2, 0, '3a3e44') + seams(5.4, (-24, -31)), bell=(1.7, 2.4), second=seams(5.4, (-3.4, -9)) + word('ULA', 0, -7.4, 1.5, '1f3a78', False), booster=seams(1.6, (-2, -8, -14))),
    # KSC-20200728-PH-JBS01_0081, KSC-20210713-PH-ANV01_0177
    'Atlas V': dict(bells=(2, 1.35, 1.6), color='a87f68', first=band(3.8, -2.6, 0, 'e8e6e0') + seams(3.8, (-9.8, -19, -30.4), '60482c1c') + pipe(1.1, -30.4, -2.6, 'd9d3c4', .28) + band(3.8, -32, -31.2, 'e4dccd'), bell=(1.5, 2.2), second=seams(3.1, (-3, -10)) + word('ULA', 0, -9.2, .85, '1f3a78', False), top=usa(0, -8.6, 2.4) + ['2c5cae M-1.2 -4L-.7 -6.4H.7L1.2 -4H.4L.1 -5.6L-.4 -4Z'], booster=seams(1.6, (-2.2, -9))),
    'Atlas V N': dict(like='Atlas V'),
    # KSC-01172026-Artemis II_Rollout-9 and -23
    'Space Launch System': dict(bells=(3, 2.3, 2.4), first=[fade('00f0b070', '40f3bd80', '00f0b070', y0=-46, y1=-38) + ' ' + box(-4.2, -46, 4.2, -38)] + band(8.4, -44.4, -43.6, 'e8b277') + band(8.4, -51.6, -50.8, 'e8b277') + seams(8.4, (-6, -48, -60), '505a2c10', .16) + pipe(-3, -58, -2, 'e6d9c4', .4) + pipe(3.3, -43, -2, 'c98a4a', .3) + band(8.4, -2.2, 0, 'b06a30'), bell=(2.1, 2.6), second=[cone(8.4, 0, 5.1, -8, 'd8803c'), tube(5.1, -12, -8, 'f0f0f0')] + seams(5.1, (-8.2, -10.4)),
        booster=band(3.7, -2.4, 0, '3b3f45') + seams(3.7, (-10.5, -18.6, -26.7, -34.8, -42.9), '90505860', .14) + ['30343a ' + box(-1.85, -44.4, 1.85, -43.6)] + worm(.15, -24.4, 2.1, 'd3262e') + ['30343a ' + ''.join(box(x, y, x + .3, y + 1.6) for x, y in ((-1.2, -41), (-.9, -39.4), (-1.2, -22), (-.9, -20.4), (-1.2, -12), (-.9, -10.4)))], bsharp=.15),
    # KSC-20240525-PH-RKL01_0003, KSC-20230507-PH-RLS01_0006
    'Electron': dict(bells=(3, .32, .3), first=seams(1.2, (-11.5, -4.2, -7.8), '60808890', .03) + pipe(-.2, -11.2, -.4, '4a4e55', .06) + stack('ELECTRON', .26, -3.9, .24, 'd8dbde', 1.6), bell=(.8, .9), second=seams(1.2, (-1.2,), '60808890', .03), sharp=.12, top=['d9dcdf ' + box(-.6, -.3, .6, 0)]),
    'Neutron': dict(bells=(4, 1.2, 1), first=['1b1e22 M-3.5 -10L-5.4 -3V-1H-3.5ZM3.5 -10L5.4 -3V-1H3.5ZM-3.5 -22L-5.7 -23.4V-24.8L-3.5 -25ZM3.5 -22L5.7 -23.4V-24.8L3.5 -25Z'] + seams(7, (-6, -20), '50808890')),
    # KSC-20240701-PH-FRF01_0005 and _0014
    'Firefly Alpha': dict(bells=(2, .6, .55), first=seams(1.8, (-5, -11), '50808890') + stack('FIREFLY', 0, -17.2, .95, 'eceeef', 1.4) + ['f2d024~.2 M.1 %sL.36 %s' % (n(-8.8), n(-9.2))], second=band(1.8, -6, -4.7, 'f0f1f1') + band(1.9, -4.75, -4.5, '6a4a40')),
    # 201309060003HQ
    'Minotaur': dict(bells=(1, 1.3, .8), first=seams(2.3, (-5, -9.6), t=.07) + word('MINOTAUR', 0, -12.6, .3, '30353b', False), second=seams(2.3, (-1.4, -3))),
    # KSC-07PD-0974, VAFB-20181014-PH_TNV01_0037: three fins at its tail
    'Pegasus': dict(bells=(1, .8, .6), first=['d3d6d8 M-.6 -1.7L-1.5 -.5V-.15L-.6 -.3Z', 'e6e8ea M.6 -1.7L1.5 -.5V-.15L.6 -.3Z', 'c2c6c9 M-.07 -1.8L.07 -1.8V-.2H-.07Z'] + seams(1.3, (-3, -8.8), t=.05)), 'Terran R': dict(bells=(4, 1.1, 1)), 'Nova': dict(bells=(3, .9, .8)),
    'Ariane 6': dict(bells=(1, 2.1, 2.4), first=band(5.4, -2.5, 0, 'd8d5cc') + seams(5.4, (-9, -27)), bell=(1.9, 2.2), second=seams(5.4, (-3, -8)), top=word('ARIANE', 0, -9.6, .95, '24407c', False), booster=seams(3.4, (-3, -11), t=.12)),
    'Vega': dict(bells=(1, 1.7, 1), first=seams(3.4, (-3, -10)) + word('VEGA', 0, -8.4, 1.1, '24407c')),
    # NHQ202511260004
    'Soyuz': dict(bells=(2, .8, .7), first=band(2.9, -4.5, 0, 'c98a4b') + seams(2.9, (-11, -20), t=.08) + ['e02a2c30 ' + box(-1.45, -28, 1.45, -26.4), 'b8b0a0~.12 M-1.45 -26.4L-.7 -28L0 -26.4L.7 -28L1.45 -26.4'], color='9aa39a', bell=(1.7, 1.1), second=band(2.7, -7, -5.8, 'd8d8d2') + seams(2.7, (-2.2,), t=.08) + RUSSIA(0, -4.8, 1.1)),
    'Soyuz-5': dict(bells=(1, 2.2, 2), first=RUSSIA(0, -34, 1.8) + seams(4.1, (-12, -25))),
    'Angara 1': dict(bells=(1, 1.7, 1.6), first=RUSSIA(0, -20, 1.4) + seams(2.9, (-8, -23))),
    'Angara A5': dict(bells=(1, 1.7, 1.6), first=RUSSIA(0, -20, 1.4) + seams(2.9, (-8, -23)), booster=seams(2.9, (-8, -20))),
    'Proton': dict(bells=(3, 1.2, 1), first=seams(6.6, (-4, -17)) + ['80788088~.14 M-2.1 -19V-1M2.1 -19V-1'], second=RUSSIA(0, -12, 1.8) + seams(4.1, (-6, -14))),
    'H3': dict(bells=(2, 1.7, 1.7), first=band(5.3, -2.6, 0, 'e8e6e0') + seams(5.3, (-13, -34), '505a2c10'), second=seams(5.3, (-3, -9), '505a2c10'), top=JAPAN(0, -5.4, 2) + word('H3', 0, -8.6, 1.8, 'c9283a', False), booster=seams(2.5, (-2.6, -10))),
    'Epsilon': dict(bells=(1, 1.5, 1), first=JAPAN(0, -11.4, 1.2) + seams(2.6, (-2, -12))),
    'Kii': dict(bells=(1, .8, .6)),
    'PSLV': dict(bells=(1, 1.6, 1.2), first=seams(2.8, (-3.4, -6.8, -10.2, -13.6, -17), '80704830'), second=seams(2.8, (-4, -11)), top=INDIA(0, -4.4, 1.2) + word('ISRO', 0, -3.2, .55, '24407c', False)),
    'GSLV': dict(bells=(1, 1.6, 1.2), first=seams(2.8, (-3.4, -6.8, -10.2, -13.6, -17), '80704830'), second=seams(2.8, (-4, -12)), top=INDIA(0, -4.4, 1.4) + word('ISRO', 0, -3, .65, '24407c', False), booster=seams(2.1, (-3, -12), t=.08)),
    'Launch Vehicle Mark-3': dict(bells=(2, 1.2, 1.2), first=seams(4, (-4, -13, -20.6)), second=seams(4, (-3, -12.6)), top=INDIA(0, -5.2, 1.8) + word('ISRO', 0, -3.4, .8, '24407c', False), booster=seams(3.2, (-3, -11, -19), t=.12)),
    'SSLV': dict(bells=(1, 1.1, .8), first=INDIA(0, -16.6, 1)), 'Vikram': dict(bells=(1, .9, .7), first=INDIA(0, -10, .9)),
    'KSLV-2': dict(bells=(2, 1.1, 1), first=KOREA(0, -18.6, 1.7) + seams(3.5, (-7, -20.6))),
    'Spectrum': dict(bells=(2, .6, .5)), 'Eris': dict(bells=(1, 1, .8)),
    'Zhuque-3': dict(bells=(3, 1, .9), first=CHINA(0, -41, 1.8) + seams(4.5, [-1.9 * i for i in range(1, 24)], '28303840', .07)),
    'Zhuque-2': dict(bells=(2, 1.1, 1), first=CHINA(0, -31, 1.4) + seams(3.35, (-12, -24))),
}
for kind, s in (('Long March', 'CZ'), ('Long March 2F', 'CZ-2F'), ('Long March 3B', 'CZ-3B'), ('Long March 3C', 'CZ-3C'), ('Long March 5', 'CZ-5'), ('Long March 5B', 'CZ-5B'), ('Long March 6', 'CZ-6'), ('Long March 6A', 'CZ-6A'), ('Long March 7', 'CZ-7'), ('Long March 8', 'CZ-8'), ('Long March 8A', 'CZ-8A'), ('Long March 10', 'CZ-10'), ('Long March 11', 'CZ-11'), ('Long March 12', 'CZ-12')):
    LOOKS[kind] = dict(china=s)

def parts(line):
    name, first, second, top, boosters, fuel, _, flags = line.split('|')[:8]
    a = LOOKS.get(name, {}); a = dict(LOOKS[a['like']], **a) if 'like' in a else dict(a)
    w, h, c = first.split(','); w, h, c = float(w), float(h), a.get('color', c)
    count, bw, bh = a.get('bells', (2 if w > 1.6 and fuel != 'S' else 1, w * .42 if fuel != 'S' else w * .6, w * .4))
    if 'china' in a:
        a['first'] = CHINA(0, -h * .9, w * .42) + (word(a['china'], 0, -h * .8, w * .32, '24509c') if not boosters or float(boosters.split(',')[2]) < h * .62 else []) + seams(w, (-h * .3, -h * .62, -h * .95))
    out = {}
    out['first'] = [bell((i - (count - 1) / 2) * w / count * .98, bw, bh) for i in range(count)] + [tube(w, -h, 0, c)] + a.get('first', seams(w, (-h * .3, -h * .65)))
    w2, h2, c2 = second.split(','); w2, h2 = float(w2), float(h2)
    b = a.get('bell', (w2 * .5, w2 * .5))
    out['second'] = [bell(0, *b), tube(w2, -h2, 0, c2)] + a.get('second', seams(w2, (-h2 * .3, -h2 * .7)) if h2 > 2 else [])
    if a.get('second') and name.startswith('Space Launch'): out['second'] = [bell(0, *b)] + a['second']
    kind, w3, h3, c3 = top.split(','); w3, h3 = float(w3), float(h3)
    if kind in 'FN': out['top'] = nose(w3, w2, h3, c3, a.get('sharp', .5)) + a.get('top', [])
    if kind == 'T' or name == 'Soyuz': out['crew'] = nose(w3, w2, h3 * .75, c3) + crew(w3, h3, c3)
    if kind == 'S': out['top'] = ship(w3, h3)
    if boosters:
        _, bw, bt, bc = boosters.split(','); bw, bt = float(bw), float(bt); up = bw * 1.6
        if 'P' in flags: out['booster'] = strapon(bw, bt, bc)
        else: out['booster'] = [bell(0, bw * .62, bw * .45) if 'L' not in flags else bell(0, bw * .5, .7), tube(bw, -bt + up, 0, bc)] + a.get('booster', seams(bw, (-bt * .3, -bt * .6))) + [lift(x, -bt + up) for x in nose(bw, bw, up, bc, a.get('bsharp', .5))]
    return {name + ' ' + k: (max(w, w3), v) for k, v in out.items()}

def lift(step, dy):
    from spacecraft import shift
    return shift(step, dy)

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
