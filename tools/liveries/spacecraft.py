"""Spacecraft, traced from photos. make_liveries.py puts them in the livery file, lines E.

    name|across|step|step...

    name     Crew Dragon         the capsule alone, as it comes home. 0,0 is the middle of its heat shield, up is negative, in meters.
             Crew Dragon up      with everything it has in space or on its rocket. 0,0 is the middle of its foot.
             Starliner launch    the same on its rocket, where it looks different there. Crew Dragon and Starliner go without, Orion can't.
             Crew Dragon chutes  the open parachutes and their lines. 0,0 is where they hold the capsule, sizes as they look good on the card.
             Cygnus load         folded up, as it rides under a nose cone, for once that is off. 0,0 is the middle of its foot.
             25544               a station, by its number in the orbit list. 0,0 is its middle.
    across   how wide the drawing is, to fit it to a place
    step     paint, a space and a path as in SVG. They are drawn in order. The paint is
                 f0f2f4              a color, or with its opacity in front, as in 80f0f2f4
                 f0f2f4~0.05         a line this wide
                 f0f2f4>a0a8b0@0,0,4,0        a fill that changes from the first color at 0,0 to the last at 4,0; as many colors as needed

The app draws its own simple shape for a ship that has none here. Photos are only looked at, never put in.
"""
import re

def n(v): return ('%.2f' % v).rstrip('0').rstrip('.').replace('-0.', '-.').lstrip() if abs(v) >= .005 else '0'
def fade(*c, x0=0, y0=0, x1=0, y1=0): return '%s@%s,%s,%s,%s' % ('>'.join(c), n(x0), n(y0), n(x1), n(y1))
def box(x0, y0, x1, y1): return 'M%s %sH%sV%sH%sZ' % (n(x0), n(y0), n(x1), n(y1), n(x0))
def oval(x, y, rx, ry, turn=0): return 'M%s %sA%s %s %d 1 1 %s %sA%s %s %d 1 1 %s %sZ' % (*turned(x, y, -rx, turn), n(rx), n(ry), turn, *turned(x, y, rx, turn), n(rx), n(ry), turn, *turned(x, y, -rx, turn))
def turned(x, y, r, turn):
    import math
    return n(x + r * math.cos(math.radians(turn))), n(y + r * math.sin(math.radians(turn)))

# ---------------------------------------------------------------- Crew Dragon: NASA photos KSC-20200501-PH-SPX01_0001 (hatch side and engine pod),
# KSC-20260927-PH-SPX01_0009 (trunk, half radiator and half solar cells), KSC-20210113-PH-SPX01_0001 (after landing), KSC-20190308-PH_CSH01_0190 (parachutes)
BODY = 'M-1.9 0C-2.02 -.12 -2.04 -.35 -1.99 -.6C-1.93 -.95 -1.8 -1.35 -1.66 -1.75C-1.48 -2.25 -1.3 -2.75 -1.13 -3.2L1.13 -3.2C1.3 -2.75 1.48 -2.25 1.66 -1.75C1.8 -1.35 1.93 -.95 1.99 -.6C2.04 -.35 2.02 -.12 1.9 0Z'
NOSE = 'M-1.13 -3.2C-.98 -3.62 -.72 -4.05 -.42 -4.3C-.17 -4.49 .17 -4.49 .42 -4.3C.72 -4.05 .98 -3.62 1.13 -3.2Z'
WHITE = ('dfe4e8', 'ffffff', 'f6f8f9', 'dde2e6', 'a9b2ba')

def dragon(home):
    """home: scorched, on its heat shield."""
    s = []
    if home: s += ['241f1c M-1.86 -.04C-1.6 .3 -.8 .46 0 .46C.8 .46 1.6 .3 1.86 -.04Z', '4a3f38~.05 M-1.78 .06C-1.4 .28 -.7 .38 0 .38C.7 .38 1.4 .28 1.78 .06']
    s += [fade(*WHITE, x0=-2, x1=2) + ' ' + BODY, fade('eef1f3', 'ffffff', 'f3f5f6', 'd3d9de', 'a3acb4', x0=-1.1, x1=1.1) + ' ' + NOSE]
    s += ['50ffffff M-.72 -3.28C-.62 -3.62 -.46 -3.95 -.28 -4.14C-.4 -3.85 -.48 -3.55 -.52 -3.28Z']
    # The engine pod: a hood that comes out of the side, the nozzles in its shade.
    s += ['30707c88 M.28 -.36C.42 -1.1 .62 -1.75 .84 -2.12C1.0 -2.34 1.34 -2.32 1.46 -2.1C1.68 -1.6 1.88 -.95 1.93 -.36Z',
          fade('c3cbd2', 'f4f6f7', 'ffffff', 'c9d0d6', x0=.3, x1=1.85) + ' M.38 -.36C.52 -1.08 .7 -1.66 .9 -2.02C1.04 -2.2 1.28 -2.18 1.38 -2.0C1.6 -1.52 1.78 -.92 1.84 -.36Z',
          fade('79848e', 'aab4bc', 'dfe4e7', y0=-1.75, y1=-.4) + ' M.62 -.38C.72 -.92 .84 -1.34 .96 -1.62C1.04 -1.76 1.2 -1.76 1.27 -1.62C1.43 -1.3 1.56 -.86 1.62 -.38Z',
          '59636d ' + oval(1.0, -1.36, .085, .13), '59636d ' + oval(1.22, -1.36, .085, .13)]
    # The second pod, at the far edge.
    s += ['28606c78 M-1.98 -.42C-1.94 -.95 -1.86 -1.4 -1.72 -1.78C-1.62 -1.4 -1.56 -.9 -1.58 -.42Z']
    # The hatch with its window, and the round window beside it.
    s += ['70808c97~.035 M-1.12 -1.02C-1.2 -1.02 -1.24 -1.1 -1.22 -1.2L-.98 -2.5C-.95 -2.62 -.88 -2.68 -.78 -2.68L-.4 -2.68C-.3 -2.68 -.24 -2.6 -.25 -2.5L-.35 -1.16C-.36 -1.06 -.42 -1.02 -.5 -1.02Z',
          'b9a679 ' + oval(-.66, -2.18, .2, .27, 6), '14181d ' + oval(-.66, -2.18, .155, .22, 6), '907f97ad M-.75 -2.33C-.7 -2.39 -.62 -2.39 -.58 -2.34L-.74 -2.1Z',
          'c4b48b ' + oval(.18, -2.5, .17, .25, -4), '14181d ' + oval(.18, -2.5, .13, .2, -4), '907f97ad M.1 -2.62C.14 -2.68 .2 -2.68 .24 -2.63L.1 -2.42Z']
    # Its small thrusters.
    s += ['3a424a ' + oval(.03, -1.72, .07, .15, 24), '3a424a ' + oval(.18, -1.42, .06, .11, -18), '3a424a ' + oval(-1.42, -1.42, .05, .12, 14), '3a424a ' + oval(.05, -.8, .05, .09)]
    # The seam of the nose cone, the paint line, NASA's round badge, the name.
    s += ['9a5a44~.045 M-1.13 -3.2H1.13', 'c0c7cd~.03 M-1.2 -3.02H1.2',
          '1f4f9e ' + oval(.82, -2.66, .15, .15), 'e6ffffff~.03 M.71 -2.66H.93', 'd8383c~.022 M.7 -2.6L.94 -2.73',
          '3c4650 M-1.0 -.76L-.84 -.88L-.7 -.79L-.5 -.86L-.62 -.72L-.72 -.68L-.86 -.72Z', '903c4650~.05 M-1.06 -.58H-.42']
    if home:  # Brown from the heat, most of it low down and on the side that faced the air.
        s += [fade('00b08a52', '55b08a52', 'a08a6236', y0=-2.6, y1=0) + ' ' + BODY, '50745030 M-1.98 -.5C-1.6 -.9 -1.5 -.5 -1.2 -1.2C-1.1 -.6 -.9 -.8 -.7 -.4C-.4 -.9 -.2 -.5 0 -.7C.2 -.4 .5 -.8 .7 -.4C1 -.7 1.3 -.5 1.98 -.5C2.03 -.3 2 -.1 1.9 0H-1.9C-2 -.1 -2.03 -.3 -1.98 -.5Z',
              '30a07c4c ' + NOSE]
        s += ['2b2624~.09 M-1.93 -.05H1.93']
    else: s += [fade('c9d0d6', 'f4f6f7', 'cdd4d9', '8f99a2', x0=-2, x1=2) + ' M-1.99 -.34H1.99C2.02 -.2 1.98 -.08 1.9 0H-1.9C-1.98 -.08 -2.02 -.2 -1.99 -.34Z', 'b0603f~.05 M-1.9 -.02H1.9']
    return s

def shift(step, dy, dx=0):
    """The same step this much further down, and to the right. Only for steps with absolute M L C H V A Z."""
    paint, path = step.split(' ', 1)
    if '@' in paint:
        c, at = paint.split('@'); x0, y0, x1, y1 = map(float, at.split(',')); paint = '%s@%s,%s,%s,%s' % (c, n(x0 + dx), n(y0 + dy), n(x1 + dx), n(y1 + dy))
    out = ''
    for cmd, rest in re.findall('([MLCHVAZ])([^MLCHVAZ]*)', path):
        v = [float(x) for x in re.findall(r'-?\d*\.?\d+', rest)]
        if cmd in 'MLC': v = [x + (dy if i % 2 else dx) for i, x in enumerate(v)]
        elif cmd == 'V': v = [x + dy for x in v]
        elif cmd == 'H': v = [x + dx for x in v]
        elif cmd == 'A': v[5] += dx; v[6] += dy
        out += cmd + ' '.join(map(n, v))
    return paint + ' ' + out

def trunk():
    T = -3.6
    s = ['9aa3ab M-1.78 -2.95L-2.02 -2.6L-2.78 -.62L-2.78 -.06L-1.78 -.3Z', fade('eef1f3', 'c5ccd2', x0=-2.8, x1=-1.8) + ' M-1.8 -2.8L-2.02 -2.45L-2.72 -.62L-2.72 -.12L-1.8 -.34Z',
         '15191f M1.78 -2.95L2.02 -2.6L2.78 -.62L2.78 -.06L1.78 -.3Z', '3a4350~.03 M1.98 -2.4L2.68 -.6M2.0 -1.5H2.36M1.98 -.8H2.62']  # Its fins.
    s += [fade('d5dade', 'fbfcfc', 'f0f2f3', 'cfd5da', x0=-1.85, x1=.2) + ' ' + box(-1.85, T, .1, 0)]
    s += ['60808b95~.022 ' + ''.join('M%s %sV0' % (n(x), n(T)) for x in (-1.7, -1.5, -1.26, -1.0, -.72, -.43, -.14))]  # Radiators.
    s += [fade('1c2a3d', '27394f', '16202d', '0a0e14', x0=.1, x1=1.85) + ' ' + box(.1, T, 1.85, 0)]  # Solar cells.
    s += ['50587490~.02 ' + ''.join('M%s %sV0' % (n(x), n(T)) for x in (.5, .88, 1.22, 1.5, 1.7)) + ''.join('M.1 %sH1.85' % n(y) for y in (-3.2, -2.8, -2.4, -2.0, -1.6, -1.2, -.8, -.4)),
          '307fa3c8 ' + box(.55, T, .8, 0), 'c8ced3~.06 M.1 %sV0' % n(T)]
    s += ['a8b0b7 ' + box(-1.85, -.12, 1.85, 0), 'd9dee2 M-1.02 -1.5C-1.02 -1.62 -.72 -1.62 -.72 -1.5V-1.02C-.72 -.9 -1.02 -.9 -1.02 -1.02Z', '4d5560 M-.96 -1.44C-.96 -1.52 -.78 -1.52 -.78 -1.44V-1.1C-.78 -1.02 -.96 -1.02 -.96 -1.1Z',
          '30000000 ' + box(-1.85, T, 1.85, T + .16)]
    # The capsule, and the arm that brings it power from the trunk.
    s += [shift(x, T) for x in dragon(False)]
    return s + [shift(x, T) for x in ('b3bbc2 M-.28 -.98C-.28 -1.1 .1 -1.1 .1 -.98V.24C.1 .38 -.28 .38 -.28 .24Z', 'fafbfb M-.26 -.98C-.26 -1.07 .05 -1.07 .05 -.98V.2C.05 .32 -.26 .32 -.26 .2Z', '2c333a M-.17 -.84H-.04V-.3H-.17Z')]

def canopy(x, y, r, lean, strips='cc4a34', rings=()):
    """An open parachute, seen a little from below: colored strips from the top down to a white skirt, or rings: color, from and until how far down."""
    import math
    a = math.radians(lean)
    def at(u, v): return n(x + (u * math.cos(a) - v * math.sin(a)) * r), n(y + (u * math.sin(a) + v * math.cos(a)) * r)
    def P(*p):
        o = 'M%s %s' % at(*p[0])
        for q in p[1:]: o += ('L%s %s' if len(q) == 2 else 'C%s %s %s %s %s %s') % tuple(sum((at(q[i], q[i + 1]) for i in range(0, len(q), 2)), ()))
        return o + 'Z'
    s = ['c9c3bd ' + P((-.94, .1), (-.8, .34, -.4, .42, 0, .42), (.4, .42, .8, .34, .94, .1), (.6, 0, -.6, 0, -.94, .1)),
         'f7f4f0 ' + P((-1, 0), (-1.02, -.5, -.55, -.8, 0, -.8), (.55, -.8, 1.02, -.5, 1, 0), (.96, .2, .5, .3, 0, .3), (-.5, .3, -.96, .2, -1, 0))]
    edge = lambda k, v: (math.sin(k) * (1 - .0 * v), 0)
    m = 8
    for c, hi, lo in rings:
        w = lambda v: math.sin(math.pi / 2 * min(1, v) ** .55); h = lambda v: -.8 + .8 * v
        s.append(c + ' ' + P((-w(lo), h(lo)), (-w(lo) * .5, h(lo) + .26 * lo, w(lo) * .5, h(lo) + .26 * lo, w(lo), h(lo)), (w((lo + hi) / 2) * 1.01, h((lo + hi) / 2), w(hi), h(hi), w(hi), h(hi)), (w(hi) * .5, h(hi) + .26 * hi, -w(hi) * .5, h(hi) + .26 * hi, -w(hi), h(hi)), (-w(hi), h(hi), -w((lo + hi) / 2) * 1.01, h((lo + hi) / 2), -w(lo), h(lo))))
    for i in range(0 if rings else m):  # Every other strip is red, from the top down to where the white skirt begins.
        k0, k1 = -math.pi / 2 + math.pi * (i + .1) / m, -math.pi / 2 + math.pi * (i + .62) / m
        lo = lambda k: (.99 * math.sin(k), -.12 + .2 * math.cos(k)); hi = lambda k: (.17 * math.sin(k), -.77 + .03 * math.cos(k)); mid = lambda k: (.76 * math.sin(k), -.56 + .1 * math.cos(k))
        s.append(strips + ' ' + P(hi(k0), hi(k1), (*mid(k1), *lo(k1), *lo(k1)), lo(k0), (*mid(k0), *hi(k0), *hi(k0))))
    s += [fade('00000000', '00000000', '38000000', x0=x - r, x1=x + r) + ' ' + P((-1, 0), (-1.02, -.5, -.55, -.8, 0, -.8), (.55, -.8, 1.02, -.5, 1, 0), (.96, .2, .5, .3, 0, .3), (-.5, .3, -.96, .2, -1, 0)),
          '66b5aca3~.12 ' + 'M%s %s' % at(-.99, .02) + 'C%s %s %s %s %s %s' % (*at(-.5, .2), *at(.5, .2), *at(.99, .02))]
    return s

FOUR = [(-15.5, -31.5, 7.4, -14), (15.5, -31, 7.4, 15), (-4.4, -35.5, 7.8, -4), (5.4, -27.5, 8, 5)]
THREE = [(-13.5, -31.5, 8, -13), (13.5, -31.5, 8, 13), (0, -33.5, 8.4, 0)]
def chutes(where=FOUR, **look):
    lines = 'c0f1f1ee~.13 '
    for x, y, r, _ in where:
        for u in (-.9, -.3, .3, .9): lines += 'M0 -4L%s %s' % (n(x * .06 + u * .3), n(-10)) + 'L%s %s' % (n(x + u * r), n(y + r * .2))
    return [lines] + [s for w in where for s in canopy(*w, **look)]


def tube(x0, y0, x1, y1, c=('b9c0c6', 'f7f8f8', 'e3e7ea', '8f989f'), flat=False):
    """A round module: upright, or with flat lying on its side."""
    return fade(*c, y0=y0, y1=y1) + ' ' + box(x0, y0, x1, y1) if flat else fade(*c, x0=x0, x1=x1) + ' ' + box(x0, y0, x1, y1)
def grid(x0, y0, x1, y1, nx, ny, c, w=.03):
    return '%s~%s ' % (c, n(w)) + ''.join('M%s %sV%s' % (n(x0 + (x1 - x0) * i / nx), n(y0), n(y1)) for i in range(nx + 1)) + ''.join('M%s %sH%s' % (n(x0), n(y0 + (y1 - y0) * i / ny), n(x1)) for i in range(ny + 1))
def panel(x0, y0, x1, y1, nx, ny, c=('24395f', '3c5a8c', '1c2d4c'), line='607f9ac4', w=.05):
    return [fade(*c, x0=x0, y0=y0, x1=x1, y1=y1) + ' ' + box(x0, y0, x1, y1), grid(x0, y0, x1, y1, nx, ny, line, w)]

# ---------------------------------------------------------------- The Space Station: NASA photos jsc2021e064213_alt and jsc2021e064215_alt, on its round flight in 2021
def iss():
    s = []
    for side in (-1, 1):
        for x in (35, 49):  # Its big wings, two strips of cells with a mast between, and on six of the eight the newer dark ones in front.
            x *= side
            for up in (-1, 1):
                y0, y1 = sorted((up * 3.5, up * 37))
                for d in (-1, 1): s += panel(*sorted((x + d * .7, x + d * 5.3))[:1], y0, sorted((x + d * .7, x + d * 5.3))[1], y1, 3, 16, ('8a5a34', 'b87a45', '5e3b22'), '703a2414', .22)
                s += ['d8d2c4~.5 M%s %sV%s' % (n(x), n(y0), n(y1)), 'e8e4da~.7 M%s %sH%s' % (n(x - 5.4), n(up * 37), n(x + 5.4))]
                if not (x == -35 and up == 1 or x == 49 and up == -1):
                    a, b = sorted((up * 4, up * 23)); s += panel(x - 3.6, a, x + 3.6, b, 2, 9, ('1d2a4a', '32477a', '141d36'), '706c86bd', .16)
        s += [tube(side * 42 - 1.7, 1.5, side * 42 + 1.7, 14, ('c9d2da', 'f4f7f9', 'aab6c0')), grid(side * 42 - 1.7, 1.5, side * 42 + 1.7, 14, 1, 6, '90788694', .2)]
        for i in (0, 1, 2):  # The white radiators.
            x = side * (12.5 + i * 3.5); s += [fade('f7fafc', 'cfdbe6', 'e9f0f5', y0=2, y1=24) + ' ' + box(x - 1.6, 2, x + 1.6, 24), grid(x - 1.6, 2, x + 1.6, 24, 1, 8, '808a9cac', .2)]
    # The long truss.
    s += [fade('d9dde0', 'f6f6f4', '8d9499', y0=-2.2, y1=2.2) + ' ' + box(-54, -2.1, 54, 2.1), '806b7177~.35 ' + ''.join('M%s -2L%s 2L%s -2' % (n(x), n(x + 2.25), n(x + 4.5)) for x in [i * 4.5 - 54 for i in range(24)]), 'c0a87b42 ' + ''.join(box(x - 1.3, -2.6, x + 1.3, 2.6) for x in (-49, -35, 35, 49)), 'e6e3da ' + ''.join(box(x - .8, -3, x + .8, 3) for x in (-28, 28))]
    flat = dict(flat=True)
    # Across: Columbus and Kibo in front, Tranquility and Quest behind the truss.
    s += [tube(-9.5, -13.2, -2, -8.8, **flat), tube(2, -13.2, 13.5, -8.8, **flat), '90808a92~.2 M-7 -13.2V-8.8M-4.5 -13.2V-8.8M5 -13.2V-8.8M8 -13.2V-8.8M11 -13.2V-8.8', 'c3ccd3 M13.5 -12.6H20V-9H13.5Z', '7d8b97 M14.5 -14.4H16.3V-12H14.5ZM17.2 -14.8H19.2V-12H17.2ZM15 -9.6H17V-7.4H15ZM18 -9.6H19.8V-7.8H18Z', tube(6, -17.4, 10, -13.2),
          tube(-9.5, 4.2, -2, 8.6, **flat), tube(2, 4, 7.5, 8, **flat), 'c9882f ' + oval(-6, 9.6, 1.6, 1.6), 'f0d9a8~.25 M-7.6 9.6H-4.4M-6 8V11.2', 'e4e7e9 ' + oval(6, 10, 2, 2.6)]
    # In line: a Dragon at the front, Harmony, Destiny, Unity, Zarya, Zvezda, a Soyuz at the end.
    s += [fade('d5dade', 'ffffff', 'a9b2ba', x0=-2, x1=2) + ' M-2 -21.5H2L1.1 -17.6H-1.1Z', '1b2738 ' + box(-1.8, -24.8, 1.8, -21.5), tube(-2.2, -17.6, 2.2, -8), tube(-2.2, -7.6, 2.2, 2.6), tube(-2.2, 3, 2.2, 9), 'b0707a82~.22 M-2.2 -13.5H2.2M-2.2 -4.5H2.2M-2.2 -1H2.2M-2.2 6H2.2', '2f363d ' + box(-1.4, 9, 1.4, 10.4)]
    for y in (15, 27): s += panel(-15 if y == 27 else -8.5, y - 1.7, -2, y + 1.7, 8, 2, ('2d4f86', '4b73b4', '223c68'), '80a4bede', .14) + panel(2, y - 1.7, 15 if y == 27 else 8.5, y + 1.7, 8, 2, ('2d4f86', '4b73b4', '223c68'), '80a4bede', .14)
    G = ('8f9288', 'e4e4da', 'c0c1b6', '6d7069')
    s += [tube(-2, 10.4, 2, 22.5, G), tube(-2.1, 23.5, 2.1, 31, G), tube(-1.5, 31, 1.5, 36, G), 'c0545750 ' + box(-2.3, 22.3, 2.3, 23.6), tube(-6.5, 21.2, -2, 24.6, G, True), tube(2, 21.6, 5.5, 24.2, G, True), '904b4e48~.2 M-2 14H2M-2 18.5H2M-2.1 27H2.1']
    s += panel(-5, 39.2, -1, 40.6, 4, 1) + panel(1, 39.2, 5, 40.6, 4, 1) + [tube(-1.2, 36, 1.2, 38.4, ('1c1f1e', '4b4f4b', '141615')), tube(-1.3, 38.4, 1.3, 42, ('9a9d9b', 'eceeec', '6f7371'))]
    return s

# ---------------------------------------------------------------- Tiangong: photo of its station page in the launch list (LL), taken by a crew on its way home in 2023. Three modules like a T, long wings at the ends.
def tiangong():
    s = []
    blue = ('2a3f78', '4a66ad', '1f2f5c'); gold = ('3a3026', '5a4a36', '2a221b')
    for side in (-1, 1):
        x = side * 20.5
        for up in (-1, 1):
            y0, y1 = sorted((up * 3.4, up * 28)); s += ['d9dcdf~.5 M%s 0V%s' % (n(x), n(up * 28))]
            for a in (x - 2.5, x + .3): s += panel(a, y0, a + 2.2, y1, 3, 18, gold, 'a0b99560', .1) + ['d9683a~.2 M%s %sV%sM%s %sV%s' % (n(a), n(y0), n(y1), n(a + 2.2), n(y0), n(y1)), 'd9683a~.55 M%s %sH%sM%s %sH%s' % (n(a - .1), n(y0), n(a + 2.3), n(a - .1), n(y1), n(a + 2.3))]
        a, b = sorted((side * 2, side * 14)); s += panel(a, 11.2, b, 14.2, 12, 3, gold, 'a0b99560', .1) + ['d9683a~.25 M%s 11.2H%sM%s 14.2H%s' % (n(a), n(b), n(a), n(b)), 'd9683a~.5 M%s 11.1V14.3' % n(b if side > 0 else a)]
        a, b = sorted((side * 2, side * 19)); c, d = sorted((side * 18.6, side * 21.6))
        s += [tube(a, -2.1, b, 2.1, flat=True), tube(c, -1.4, d, 1.4, flat=True), '90808a92~.16 ' + ''.join('M%s -2.1V2.1' % n(side * v) for v in (5, 8.5, 12, 15.5)), 'c8463c ' + box(*sorted((side * 9.4, side * 11.2))[:1], -.5, sorted((side * 9.4, side * 11.2))[1], .5)]
    s += [tube(-1.4, 1.5, 1.4, 8.5), 'e9ecee M-1.4 8.5L-2.1 10H2.1L1.4 8.5Z', tube(-2.1, 10, 2.1, 17.5), '90808a92~.16 M-1.4 5H1.4M-2.1 12.5H2.1M-2.1 15H2.1', 'c8463c ' + box(-.45, 13, .45, 14.6), fade('ffffff', 'dfe4e7', '9aa3ab', x0=-2, x1=2) + ' ' + oval(0, 0, 2.3, 2.3), '5b6670 ' + oval(0, 0, .9, .9)]
    # A cargo ship at the back, a crew ship in front.
    s += panel(-9, 22, -1.7, 24, 6, 1, blue) + panel(1.7, 22, 9, 24, 6, 1, blue) + [tube(-1.7, 18, 1.7, 25.5, ('a9b0b5', 'f1f2f2', '848c92')), '6b747b ' + box(-1.2, 25.5, 1.2, 26.3)]
    s += panel(-7, -9.6, -1.3, -8, 5, 1, blue) + panel(1.3, -9.6, 7, -8, 5, 1, blue) + [tube(-1.1, -4.6, 1.1, -2.2, ('a0a59c', 'e6e8e0', '7e837b')), tube(-1.25, -7, 1.25, -4.8, ('8b9087', 'd7dad1', '6b7068')), tube(-1.35, -10.4, 1.35, -7.2, ('a0a59c', 'e6e8e0', '7e837b'))]
    return s

# ---------------------------------------------------------------- Hubble: NASA photos GSFC_20171208_Archive_e002151 and s31-151-008
def hubble():
    foil = ('77716a', 'f1eee6', 'c9c3b7', '9d968a', '4e4943'); s = []
    for side in (-1, 1):
        a, b = sorted((side * 3.4, side * 6.2))
        s += ['c9c4b8~.16 M%s .6H%s' % (n(side * 1.6), n(side * 3.4)), fade('b39a62', 'e2d3a4', '8d7340', x0=a, x1=b, y0=-3, y1=4) + ' ' + box(a, -3.1, b, 4.1), grid(a, -3.1, b, 4.1, 2, 4, 'e0e9e2cf', .09), 'a05c4520 ' + ''.join(box(a + .5 + i * 1.4 - .12, y, a + .5 + i * 1.4 + .3, y + .16) for i in range(2) for y in (-2.4, -1.4, -.4, 1.1, 2.1, 3.1)), '7a6a48~.07 M%s .5L%s -3.1M%s .5L%s 4.1' % (n(side * 3.4), n(side * 6.2), n(side * 3.4), n(side * 6.2))]
        s += ['c7c9ca~.12 M%s -1.4L%s -2.4' % (n(side * 1.5), n(side * 2.7)), 'e3e4e4 ' + oval(side * 2.8, -2.6, .55, .3, side * 35)]  # Its dishes.
    s += ['3a3632 M-1.5 -6.6L-2.6 -9.3C-2.4 -9.7 -1.6 -9.8 -1.2 -9.5L-.6 -6.6Z', fade('d8d4ca', '8c867c', x0=-2.4, x1=-.8) + ' M-1.5 -6.7L-2.5 -9.2C-2.2 -9.5 -1.7 -9.6 -1.35 -9.4L-.8 -6.7Z']  # The open lid.
    s += [fade(*foil, x0=-1.55, x1=1.55) + ' ' + box(-1.55, -6.6, 1.55, .4), '1c1a18 ' + oval(0, -6.6, 1.5, .28), fade(*foil, x0=-2.15, x1=2.15) + ' M-1.6 .4H1.6L2.15 1.1V6.2C2.1 6.6 1.7 6.8 1.4 6.8H-1.4C-1.7 6.8 -2.1 6.6 -2.15 6.2V1.1Z']
    s += ['80504a42~.06 M-1.55 -5H1.55M-1.55 -3.2H1.55M-1.55 -1.4H1.55M-2.15 1.5H2.15M-2.15 3H2.15M-2.15 5.6H2.15M-.9 1.5V5.6M.35 1.5V5.6M1.4 1.5V5.6', 'd8b04a~.09 M-1.55 -.6H1.55M-2 1H2', '60ffffff ' + box(-1.05, -6.3, -.75, .3), '50ffffff ' + box(-1.5, 1.6, -1.15, 5.5), '8a5d564c ' + box(.45, 3.2, 1.3, 5.3)]
    return s

# ---------------------------------------------------------------- Soyuz: NASA photos iss073e1197951 and iss074e0814100, landed ones NHQ201806030027. 
def soyuz(dark, light, cloth, span, band, cargo=False, folded=False):
    """cargo: a Progress, with a tank section in place of the capsule. folded: as it rides under its nose cone."""
    s = []
    if folded: s += [tube(x - .12, -2.3, x + .12, -.4, ('2b2f3a', '4c5262', '3a3f4d', '1d2029')) for x in (-1.38, 1.38)]
    else:
      for side in (-1, 1):
          a, b = sorted((side * 1.2, side * span)); s += panel(a, -2.1, b, -.75, 10, 2, ('2b2f3a', '4c5262', '1d2029'), '90b9b08c', .035)
          s += ['d8d6cc~.07 ' + ''.join('M%s -2.15V-.7' % n(side * (1.2 + (span - 1.2) * i / 4)) for i in range(1, 5))]
    s += ['3a3d40 M-.45 0H.45L.62 .32H-.62Z', tube(-1.36, -.5, 1.36, 0, light), fade(*light, x0=-1.36, x1=1.36) + ' M-1.1 -2.6L-1.36 -.5H1.36L1.1 -2.6Z', '907b7f80~.03 M-1.33 -.7H1.33M-1.2 -1.9H1.2', tube(-1.1, -2.9, 1.1, -2.6, dark)]
    s += [fade(*dark, x0=-1.1, x1=1.1) + (' M-1.1 -2.9V-3.7L-.72 -4.85H.72L1.1 -3.7V-2.9Z' if cargo else ' M-1.1 -2.9C-1.12 -3.6 -.95 -4.4 -.62 -4.85H.62C.95 -4.4 1.12 -3.6 1.1 -2.9Z'), fade(*dark, x0=-1.12, x1=1.12) + ' M-.62 -4.85C-1.0 -5.05 -1.15 -5.5 -1.13 -5.95C-1.1 -6.6 -.75 -7.0 -.45 -7.1H.45C.75 -7.0 1.1 -6.6 1.13 -5.95C1.15 -5.5 1.0 -5.05 .62 -4.85Z',
          'b9bdbd ' + box(-.45, -7.32, .45, -7.08), '7d8283 ' + box(-.16, -7.62, .16, -7.32), cloth + '~.035 M-1.05 -3.4C-.4 -3.2 .4 -3.2 1.05 -3.4M-.9 -4.2C-.4 -4.05 .4 -4.05 .9 -4.2M-1.1 -5.6C-.5 -5.4 .5 -5.4 1.1 -5.6',
          *(['80202428~.04 M-1.1 -3.7H1.1'] if cargo else ['11151a ' + oval(.55, -3.75, .17, .19), 'c8cccf~.05 ' + oval(.55, -3.75, .17, .19)])] + band
    if not folded: s += ['c9cccc~.06 M1.0 -6.3L1.6 -6.75', 'e8e9e6 ' + oval(1.75, -6.85, .32, .2, -50), '8f9494 ' + oval(1.78, -6.87, .16, .1, -50)]
    return s
def shenzhou(folded):
    """Photo of its page in the launch list (LL): a drum with cone ends in front, both it and the capsule of grey metal, the rear white with a pale green band."""
    steel, grey = ('7f868a', 'e2e5e6', 'b9bec1', '6b7175'), ('62686c', 'c3c8ca', '989ea1', '54595d'); s = []
    for x in (-1, 1):
        if folded: s += [tube(x * 1.5 - .12, -2.4, x * 1.5 + .12, -.4, ('2b2f3a', '4c5262', '3a3f4d', '1d2029'))]
        else: a, b = sorted((x * 1.4, x * 8.5)); s += panel(a, -2.0, b, -.6, 12, 2, ('4a3a34', '6d574c', '35292a'), '70b09a86', .035) + ['d8d6cc~.07 ' + ''.join('M%s -2.05V-.55' % n(x * (1.4 + 7.1 * i / 4)) for i in range(1, 5))]
    s += ['3a3d40 M-.45 0H.45L.62 .32H-.62Z', fade(*BLUEISH, x0=-1.4, x1=1.4) + ' M-1.26 -2.95L-1.26 -.5L-1.4 0H1.4L1.26 -.5V-2.95Z', '90a9cdb4 ' + box(-1.26, -2.35, 1.26, -2.1), '60788084~.03 M-1.26 -1.8H1.26M-1.26 -1.5H1.26M-1.26 -1.2H1.26M-1.26 -.9H1.26M-1.28 -.5H1.28', '26292c ' + box(-1.26, -3.05, 1.26, -2.92)]
    s += [fade(*grey, x0=-1.26, x1=1.26) + ' M-1.26 -3.05C-1.26 -3.9 -1.02 -4.7 -.62 -5.2H.62C1.02 -4.7 1.26 -3.9 1.26 -3.05Z', '3f4448 ' + oval(.3, -4.0, .17, .2), 'dfe3e4 ' + oval(-.45, -4.45, .13, .13), '8a9094 ' + box(-.6, -5.4, .6, -5.2),
          fade(*steel, x0=-1.13, x1=1.13) + ' M-.62 -5.4L-1.13 -6.0V-7.5L-.75 -8.1H.75L1.13 -7.5V-6.0L.62 -5.4Z', '70505a60~.035 M-1.13 -6H1.13M-1.13 -7.5H1.13', '9aa0a3 ' + box(-.7, -8.35, .7, -8.1), '5f666a ' + box(-.8, -8.6, .8, -8.35), 'c3c8ca ' + box(-.45, -8.8, .45, -8.6)]
    s += ['c8ccce ' + ''.join(box(x - .09, y - .12, x + .09, y + .12) for x, y in ((-1.2, -6.3), (1.2, -6.9), (-1.32, -2.6), (1.32, -2.6))), 'd23a32 ' + box(-.45, -7.0, .3, -6.5), 'f4d35a ' + oval(-.28, -6.86, .08, .08)]
    return s
RUSSIA = ['f2f2f0 ' + box(-.55, -5.98, .25, -5.82), '2f57a6 ' + box(-.55, -5.82, .25, -5.66), 'c93a34 ' + box(-.55, -5.66, .25, -5.5)]
def bell(k):
    """The capsule of a Soyuz, burnt by the heat. k makes it a little larger, or it would be lost under its parachute."""
    b = lambda *v: tuple(x * k for x in v)
    shape = 'M%s 0C%s %s %s %s %s %sC%s %s %s %s 0 %sC%s %s %s %s %s %sC%s %s %s %s %s 0Z' % tuple(map(n, b(-1.08, -1.14, -.7, -.98, -1.45, -.66, -1.88, -.45, -2.08, -.2, -2.12, -2.12, .2, -2.12, .45, -2.08, .66, -1.88, .98, -1.45, 1.14, -.7, 1.08)))
    return ['1c1917 M%s 0C%s %s %s %s %s 0Z' % tuple(map(n, b(-1.08, -.7, .28, .7, .28, 1.08))), fade('5d5046', 'a08d78', '84725f', '3a312a', x0=-1.1 * k, x1=1.1 * k) + ' ' + shape, fade('00000000', '8024190f', y0=-1.7 * k, y1=0) + ' ' + shape,
            '60d8c39c M%s %sL%s %sL%s %sL%s %sZ' % tuple(map(n, b(-.62, -1.7, -.2, -1.95, -.3, -1.1, -.6, -.9))), '503a2f26~.04 M%s %sH%sM%s %sH%s' % tuple(map(n, b(-.98, -1.2, .98, -1.1, -.5, 1.1))),
            '0f1113 ' + oval(.35 * k, -1.0 * k, .2 * k, .22 * k), 'b9a98f~.06 ' + oval(.35 * k, -1.0 * k, .2 * k, .22 * k), '2a2420 ' + oval(-.35 * k, -1.45 * k, .16 * k, .2 * k)]

# ---------------------------------------------------------------- Starliner: NASA photos KSC-20191016-PH-BOE01_0001, KSC-20210729-PH-KLS01_0011, KSC-20220518-PH-KLS01_0071
def starliner(home):
    s = []
    cone = 'M-2.2 -.55L-1.02 -2.62C-.8 -2.98 -.4 -3.2 0 -3.2C.4 -3.2 .8 -2.98 1.02 -2.62L2.2 -.55Z'
    s += ['2a2420 M-2.1 -.05C-1.4 .3 1.4 .3 2.1 -.05Z'] if home else []
    s += [fade('8d9499', 'f4f5f5', 'c9ced2', '6d757b', x0=-2.28, x1=2.28) + ' M-2.2 -.55C-2.34 -.4 -2.32 -.12 -2.1 0H2.1C2.32 -.12 2.34 -.4 2.2 -.55Z', fade('c3c8cc', 'f6f7f7', 'e4e7e9', 'a2abb2', x0=-2, x1=2) + ' ' + cone,
          '23272c M-2.2 -.55L-2.05 -.82H2.05L2.2 -.55Z', 'd8dcdf~.04 M-1.95 -.68H1.95', '70949ca3~.03 M-1.05 -2.6H1.05M.1 -2.6L.25 -.82M-1.7 -1.45H1.75']
    # The black panels with the windows, the stripes, Boeing's round sign, the flag, the thrusters.
    s += ['1d2126 M-1.62 -1.42L-1.16 -2.22H-.42L-.6 -1.42Z', 'd3d7d9 ' + oval(-.86, -1.82, .23, .26), '0e1114 ' + oval(-.86, -1.82, .16, .19), '707f97ad M-.95 -1.93L-.82 -1.98L-.93 -1.74Z', '1d2126 M-1.86 -.95L-1.7 -1.24H-1.42V-.95ZM-1.3 -.95V-1.24H-1.02V-.95Z', 'cfd4d6 ' + oval(-1.6, -1.08, .07, .1) + oval(-1.16, -1.08, .07, .1), '1d2126 M.95 -.9V-1.2H1.72L1.9 -.9Z',
          '2f6fd6 ' + ''.join('M%s -2.4L%s -2.24H%sL%s -2.4Z' % (n(x + .07), n(x), n(x + .15), n(x + .22)) for x in (-.3, 0, .72)), '2f6fd6 ' + oval(.52, -1.98, .27, .27), 'f1f4f6~.045 ' + oval(.52, -1.98, .16, .09, -25), '2f6fd6 ' + ''.join(box(x, -1.36, x + .1, -1.24) for x in (-.3, -.16, -.02, .12, .26, .4)), 'e8e9ea ' + box(.72, -1.44, 1.12, -1.22), 'c93a34~.03 M.86 -1.42H1.12M.72 -1.33H1.12M.72 -1.24H1.12', '28468c ' + box(.72, -1.44, .87, -1.33)]
    if home: s += [fade('00806040', '60664a30', y0=-2.4, y1=-.2) + ' ' + cone]
    return s
def starliner_up(launch):
    T = -2.6 - (1.6 if launch else 0); foot = -1.6 if launch else 0; s = []
    if launch: s += [fade('9aa1a6', 'eef0f0', 'c4c9cc', '757d83', x0=-2, x1=2) + ' M-1.55 0H1.55L2.3 -1.1V-1.7H-2.3V-1.1Z', '80707a82~.04 M-2.3 -1.1H2.3']
    else: s += ['3c4147 ' + ''.join('M%s 0H%sL%s .5H%sZ' % (n(x - .22), n(x + .22), n(x + .36), n(x - .36)) for x in (-1.2, 0, 1.2)), '26324a ' + box(-1.9, -.06, 1.9, .05)]
    s += [tube(-2.28, T + .45, 2.28, foot, ('c6cbce', 'fafafa', 'eceeef', 'a4adb3')), fade('1b1f24', '3a4047', '14171b', x0=-2.35, x1=2.35) + ' M-2.35 %sH2.35L2.28 %sH-2.28Z' % (n(T + .4), n(T + .75)), 'c0dfe3e5 ' + ''.join(oval(x / 4, T + .57, .045, .06) for x in range(-8, 9)),
          tube(-2.2, T + .02, 2.2, T + .4, ('c6cbce', 'fafafa', 'eceeef', 'a4adb3')), '809aa2a8 ' + ''.join(oval(x * .55, T + y, .035, .035) for x in (-3, -2, -1, 0, 1, 2, 3) for y in (1.1, 1.55, 2.0))]
    for x in (-2.35, -.35, 1.65): s += [fade('b4bbc0', 'ffffff', 'd2d7da', x0=x, x1=x + .7) + ' M%s %sC%s %s %s %s %s %sV%sC%s %s %s %s %s %sZ' % tuple(map(n, (x, T + .95, x, T + .7, x + .7, T + .7, x + .7, T + .95, T + 1.75, x + .7, T + 1.95, x, T + 1.95, x, T + 1.75))), '4a5259 ' + oval(x + .35, T + 1.2, .11, .11) + oval(x + .35, T + 1.55, .11, .11)]
    return s + [shift(x, T) for x in starliner(False)]

# ---------------------------------------------------------------- Orion: NASA photos KSC-314D-0556_0008 (after landing), cmasaw4_20221118222348_076 and art002e012489 (in space), KSC-20260410-PH-JNV01_0001 (parachutes)
def orion(home):
    cone = 'M-2.5 -.45L-1.12 -2.65H1.12L2.5 -.45C2.56 -.2 2.4 0 2.15 0H-2.15C-2.4 0 -2.56 -.2 -2.5 -.45Z'
    s = ['6b5a48 M-2.4 -.05C-1.6 .52 1.6 .52 2.4 -.05Z' if home else 'c9b48e M-2.4 -.05C-1.6 .4 1.6 .4 2.4 -.05Z', fade('23272b', '5e666c', '43494f', '15181b', x0=-2.4, x1=2.4) + ' ' + cone, '50808a92~.025 ' + ''.join('M%s -2.6L%s -.1' % (n(x * .45), n(x)) for x in (-2, -1.5, -1, -.5, 0, .5, 1, 1.5, 2)) + ''.join('M%s %sH%s' % (n(-2.5 + k * 1.38), n(-.45 - k * 2.2), n(2.5 - k * 1.38)) for k in (0, .2, .4, .6, .8))]
    for x in (-1.15, -.42, .42, 1.15): s += ['14171a M%s -1.55L%s -2.12H%sL%s -1.55Z' % (n(x - .27), n(x * .82 - .17), n(x * .82 + .17), n(x + .27)), ('a98d6c' if home else '8fa3b3') + ' M%s -1.63L%s -2.02H%sL%s -1.63Z' % (n(x - .17), n(x * .84 - .1), n(x * .84 + .1), n(x + .17))]
    s += ['14171a ' + oval(-1.75, -.75, .12, .12) + oval(-1.42, -.75, .12, .12) + oval(1.6, -.75, .12, .12) + oval(.1, -.95, .1, .1), 'c5cbd0~.02 ' + oval(-1.75, -.75, .12, .12) + oval(-1.42, -.75, .12, .12) + oval(1.6, -.75, .12, .12), 'e6e8e9 ' + box(-.95, -.98, -.35, -.68), 'c93a34~.04 M-.95 -.93H-.35M-.95 -.83H-.35M-.95 -.73H-.35', '28468c ' + box(-.95, -.98, -.7, -.83),
          fade('6b7277', 'c9ced1', '4d5358', x0=-1.1, x1=1.1) + ' ' + box(-1.05, -3.0, 1.05, -2.65), '8f979c ' + box(-.62, -3.3, .62, -3.0), '2d3236 ' + oval(-.8, -2.82, .14, .12) + oval(.8, -2.82, .14, .12)]
    if home: s += [fade('00553c28', '80553c28', y0=-2.6, y1=0) + ' ' + cone]
    return s
def orion_up():
    s = []
    for side in (-1, 1):
        a, b = sorted((side * 2.3, side * 9)); s += panel(a, -2.7, b, -.7, 9, 4, ('33261c', '5a4534', '241a13'), '90a08a6c', .035) + ['b9bdc0~.09 M%s -1.7H%s' % (n(side * 2), n(side * 2.4)), 'c9ccce~.07 ' + ''.join('M%s -2.75V-.65' % n(side * v) for v in (2.3, 4.5, 6.8, 9))]
    s += ['4a4f54 M-.5 0H.5L.95 .95H-.95Z', '70777c~.05 M-.7 .45H.7', tube(-2.05, -3.4, 2.05, 0, ('c3c9cd', 'ffffff', 'eff1f2', '9da6ad')), '80909aa2~.03 M-2.05 -1.1H2.05M-2.05 -2.2H2.05M-.7 -3.4V0M.8 -3.4V0', '5a6268 ' + oval(-1.35, -2.8, .13, .13) + oval(-1.0, -2.8, .13, .13) + oval(1.4, -2.8, .13, .13) + oval(1.4, -.6, .13, .13) + oval(-1.35, -.6, .13, .13),
          fade('c3c9cd', 'ffffff', 'f3f4f5', 'a0a9b0', x0=-2.55, x1=2.55) + ' M-2.1 -3.4L-2.55 -3.8V-5.2H2.55V-3.8L2.1 -3.4Z', '3b4248~.06 M-2.55 -5.17H2.55M-2.5 -3.85H2.5', 'd23a32~.09 M-.75 -4.35V-4.75L-.5 -4.35V-4.75M-.36 -4.35L-.2 -4.75L-.04 -4.35M.36 -4.75H.16V-4.55H.36V-4.35H.12M.5 -4.35L.66 -4.75L.82 -4.35']
    return s + [shift(x, -5.2) for x in orion(False)]
def orion_launch():
    W = ('b9c0c5', 'ffffff', 'f1f2f3', '99a2a9')
    return [fade('b98a4e', 'e3b87a', '966a34', x0=-2.6, x1=2.6) + ' M-2.55 0H2.55V-1.1H-2.55Z', tube(-2.6, -6.4, 2.6, -1.1, W), '70909aa2~.04 M-2.6 -2.8H2.6M-2.6 -4.9H2.6M-.9 -6.4V-1.1M.9 -6.4V-1.1', 'd23a32~.12 M-.95 -3.6V-4.2L-.6 -3.6V-4.2M-.42 -3.6L-.2 -4.2L.02 -3.6M.55 -4.2H.27V-3.9H.55V-3.6H.22M.75 -3.6L.97 -4.2L1.19 -3.6',
            fade(*W, x0=-2.6, x1=2.6) + ' M-2.6 -6.4C-2.55 -8.2 -1.9 -9.9 -.85 -11.1L-.5 -11.9H.5L.85 -11.1C1.9 -9.9 2.55 -8.2 2.6 -6.4Z', '60808a92~.04 M-2.6 -6.4H2.6M-1.75 -9.7H1.75M0 -11.1V-6.4', '30363b ' + box(-.35, -7.6, .35, -6.9),
            tube(-.46, -18.4, .46, -11.9, W), '3b4248 ' + ''.join('M%s -12.5L%s -12.1L%s -12.6Z' % (n(a * .46), n(a * .8), n(a * .46)) for a in (-1, 1)), '40464b~.1 M-.46 -14.6H.46M-.46 -16.9H.46', 'a8b0b6 ' + oval(-.2, -17.3, .07, .14) + oval(.2, -17.3, .07, .14), fade(*W, x0=-.46, x1=.46) + ' M-.46 -18.4C-.4 -19.1 -.2 -19.7 0 -20C.2 -19.7 .4 -19.1 .46 -18.4Z']

BLUEISH = ('5c625c', 'e9ebe5', 'cfd2ca', '8b9088')
# ---------------------------------------------------------------- the cargo ships
def cargo_dragon(steps):
    """A Crew Dragon without windows and escape engines: NASA photos iss065e327741, iss065e333863."""
    return [x for x in steps if x.split(' ')[0] not in ('b9a679', '14181d', '907f97ad', 'c4b48b', '59636d')]

def cygnus(folded):
    """The long one, Cygnus XL: NASA photos iss075e0155789, iss075e0189518 (barrel, round solar cells), iss071e418233."""
    import math
    grey = ('9aa0a4', 'f4f5f5', 'd9dcdd', '6d7479'); s = []
    for x in (-1, 1):
        if folded: s += [tube(x * 1.5 - .16, -1.7, x * 1.5 + .16, -.2, ('5a3a1c', 'a06a32', '7a4e24', '3a2512'))]; continue
        cx, cy, r = x * 4.05, -.95, 2.0
        p = [(cx + r * math.cos(math.radians(18 + 36 * i)), cy + r * math.sin(math.radians(18 + 36 * i))) for i in range(10)]
        s += ['8f9498~.12 M%s -.95H%s' % (n(x * 1.2), n(cx)), fade('4a2413', 'a2542a', '6b3219', x0=cx - r, x1=cx + r, y0=cy - r, y1=cy + r) + ' M' + 'L'.join('%s %s' % (n(a), n(b)) for a, b in p) + 'Z',
              'c0f0b060~.05 ' + ''.join('M%s %sL%s %s' % (n(cx), n(cy), n(a), n(b)) for a, b in p), '70301408~.03 ' + ''.join('M' + 'L'.join('%s %s' % (n(cx + (a - cx) * k), n(cy + (b - cy) * k)) for a, b in p) + 'Z' for k in (.35, .55, .75, .92)), 'd9b27a ' + oval(cx, cy, .16, .16)]
    s += ['33373b M-.5 0H.5L.62 .4H-.62Z', tube(-1.15, -1.7, 1.15, 0, ('2a2622', '6b5a3c', '453b2a', '17140f')), 'c79a45 M-1.0 -1.45H-.45V-.9H-1.0ZM.2 -.8H.85V-.3H.2Z', 'c8ccce M-.3 -1.4H.1V-.95H-.3ZM.45 -1.5H.95V-1.1H.45Z', '90101214~.05 M-1.15 -.85H1.15M-.38 -1.7V0M.32 -1.7V0']
    s += [tube(-1.53, -8.1, 1.53, -1.7, grey), fade(*grey, x0=-1.53, x1=1.53) + ' M-1.53 -8.1L-1.2 -8.5H1.2L1.53 -8.1Z', '4b5156 ' + box(-1.0, -8.72, 1.0, -8.5)]
    s += ['c03a4045~.09 ' + ''.join('M-1.53 %sH1.53' % n(y) for y in (-1.76, -3.3, -4.9, -6.5, -8.06)), '60ffffff~.05 ' + ''.join('M-1.53 %sH1.53' % n(y + .1) for y in (-3.3, -4.9, -6.5)), '50586065~.04 ' + ''.join('M%s %sV%s' % (n(x), n(y), n(y + 1.3)) for y in (-3.15, -4.75, -6.35, -7.9) for x in (-.95, -.1, .8))]
    return s

def htvx(folded):
    """All in gold foil: NASA photos iss073e0988449, iss073e0988464, iss074e0365023."""
    gold = ('6b4a12', 'ffd873', 'c08a24', '4f350c'); s = []
    for x in (-1, 1):
        if folded: s += ['2b1719 ' + box(min(x * 1.95, x * 2.2), -6.1, max(x * 1.95, x * 2.2), -3.7)]; continue
        a, b = sorted((x * 3.2, x * 9.1)); s += ['4f5a2c ' + box(min(x * 1.9, x * 3.2), -5.9, max(x * 1.9, x * 3.2), -4.1), 'dfe3e4 ' + box(min(x * 2.2, x * 2.9), -5.4, max(x * 2.2, x * 2.9), -4.6)]
        s += panel(a, -5.95, b, -4.05, 12, 4, ('2a1416', '54282a', '1c0d0f'), '807a4040', .04) + ['c8c8c4~.07 ' + ''.join('M%s -5.95V-4.05' % n(x * v) for v in (3.2, 4.68, 6.15, 7.63, 9.1))]
    s += ['2b2f35 M-1.5 -7.7H-.35V-6.6H-1.5ZM.5 -7.4H1.5V-6.6H.5Z', '80aab2ba~.05 M-1.5 -7.15H-.35M-.92 -7.7V-6.6M1.0 -7.4V-6.6', 'c8ccce~.08 M-1.8 -6.5V-7.2H-1.6M1.8 -6.5V-7.0']
    s += [tube(-2.05, -6.6, 2.05, -3.6, ('5a4312', 'e9b94c', '8f6a20', '3d2a0a')), 'b8c2c8 M-1.6 -6.2H-.5V-5.0H-1.6Z', '6f7a80 M-.3 -6.3H.7V-5.2H-.3Z', '3a4046 M.9 -6.0H1.75V-4.9H.9Z', '4a5a2e M-1.7 -4.8H-.6V-3.9H-1.7Z', '88929a M.1 -4.8H1.1V-4.1H.1Z', '70201405~.05 M-2.05 -4.95H2.05M-.4 -6.6V-3.6M.8 -6.6V-3.6']
    s += [tube(-2.2, -3.5, 2.2, 0, gold), '3a2a10 ' + box(-2.1, -3.65, 2.1, -3.45), '58fff0b0 M-1.7 -3.2L-1.0 -2.2L-1.5 -1.4L-.8 -.5L-1.6 -.3ZM-.2 -3.1L.3 -2.3L-.1 -1.2L.2 -.4L-.5 -1.1Z', '505a3808 M.6 -3.2L1.2 -2.0L.8 -.9L1.5 -.3L1.9 -1.4L1.4 -2.6ZM-.7 -2.8L-.4 -1.7L-.8 -.7Z', 'e6e6e2~.12 M-2.2 -.05H2.2', 'b07a20 M-1.1 0H1.1L.9 .35H-.9Z']
    return s

def tianzhou(folded):
    """Picture of its page in the launch list (LL), sizes as China's news agencies give them: 10.6 m long, 3.35 and 2.8 wide, 14.9 across its wings."""
    c = ('8d9295', 'fafaf8', 'dfe2e1', '7d8386'); s = []
    if folded: s += [tube(x - .12, -2.8, x + .12, -.5, ('2b2f3a', '4c5262', '3a3f4d', '1d2029')) for x in (-1.5, 1.5)]
    else:
        for x in (-1, 1): a, b = sorted((x * 1.45, x * 7.45)); s += panel(a, -3.2, b, -.7, 12, 2, ('1b2334', '2c3850', '141a28'), '505f7090', .03) + ['d8dad8~.07 ' + ''.join('M%s -3.25V-.65' % n(x * v) for v in (2.65, 3.85, 5.05, 6.25, 7.45))]
    s += ['33373b M-.95 0H-.25L-.2 .3H-1.0ZM.25 0H.95L1.0 .3H.2Z', tube(-1.4, -3.3, 1.4, 0, c), fade(*c, x0=-1.6, x1=1.6) + ' M-1.4 -3.3L-1.67 -3.8H1.67L1.4 -3.3Z', tube(-1.67, -8.6, 1.67, -3.8, c), fade(*c, x0=-1.67, x1=1.67) + ' M-1.67 -8.6L-.75 -9.9H.75L1.67 -8.6Z', 'a5abae ' + box(-.65, -10.4, .65, -9.9), '5a6064 ' + box(-.4, -10.6, .4, -10.4)]
    return s + ['60606a70~.05 M-1.4 -1.6H1.4M-1.67 -5.4H1.67M-1.67 -7.0H1.67M-1.67 -8.6H1.67', 'd9b428 ' + ''.join(box(x - .13, y - .1, x + .13, y + .16) for x, y in ((-1.32, -3.1), (1.32, -3.1), (-1.3, -.5), (1.3, -.5), (-1.5, -8.7), (1.5, -8.7), (-.8, -9.5), (.8, -9.5))), 'e4e6e6 ' + oval(1.75, -3.35, .42, .3, -35), '8f9494 ' + oval(1.78, -3.37, .12, .09, -35), 'd2312b ' + box(-.6, -6.7, .6, -5.9), 'f6d34c ' + oval(-.38, -6.45, .12, .12)]

def dream_chaser(folded):
    """Its belly, with the cargo module Shooting Star behind it: NASA photos GRC-2024-C-00100, GRC-2024-C-00115."""
    tile = ('16181b', '3a3e43', '26292d', '0d0e10'); s = []
    if not folded: s += [panel_ for x in (-1, 1) for panel_ in panel(min(x * 1.4, x * 5.2), -2.6, max(x * 1.4, x * 5.2), -.9, 6, 2, ('16181d', '343a46', '0f1115'), '707f8794')]
    s += ['3a3d42 M-.6 0H.6L.75 .4H-.75Z', fade('b9bfc3', 'fbfbfa', 'e6e8e8', '8c9398', x0=-1.7, x1=1.7) + ' M-1.7 0L-1.35 -4.5H1.35L1.7 0Z', '80788088~.05 M-1.6 -1.2H1.6M-1.5 -2.6H1.5M-.6 -4.2L-.75 0M.6 -4.2L.75 0', '2b2f34 M-1.0 -3.4H-.75V-2.9H-1.0ZM.35 -1.0H.7V-.5H.35Z']
    # Wings: folded up along its sides for the ride, spread in space.
    for x in (-1, 1):
        w = ((1.1, -9.2), (1.95, -6.2), (2.15, -4.5), (1.2, -4.6)) if folded else ((1.1, -9.4), (3.75, -5.9), (3.75, -4.7), (1.2, -4.9))
        s += [fade('3a3e43', '1b1d20', x0=x * 1.1, x1=x * w[2][0]) + ' M' + 'L'.join('%s %s' % (n(x * a), n(b)) for a, b in w) + 'Z', 'e4e6e6~.1 M' + 'L'.join('%s %s' % (n(x * a), n(b)) for a, b in w[:3]), '60b8bcc0~.04 M%s %sL%s %s' % (n(x * w[3][0]), n(w[3][1] - .7), n(x * w[2][0]), n(w[2][1] - .55))]
    body = 'M-1.35 -4.4C-1.6 -6.6 -1.55 -9.4 -1.15 -11.4C-.85 -12.8 -.4 -13.4 0 -13.4C.4 -13.4 .85 -12.8 1.15 -11.4C1.55 -9.4 1.6 -6.6 1.35 -4.4Z'
    s += ['f0f1f0 ' + body, fade(*tile, x0=-1.35, x1=1.35) + ' M-1.12 -4.4C-1.32 -6.6 -1.26 -9.4 -.94 -11.3C-.7 -12.5 -.35 -13.1 0 -13.1C.35 -13.1 .7 -12.5 .94 -11.3C1.26 -9.4 1.32 -6.6 1.12 -4.4Z']
    s += ['38b8bcc0~.03 ' + ''.join('M-1.1 %sH1.1' % n(-4.9 - .55 * i) for i in range(13)) + ''.join('M%s -4.5V-12' % n(x) for x in (-.8, -.4, 0, .4, .8)), 'e8e9e7 ' + box(-.3, -9.0, .3, -8.2), '60202428~.04 ' + box(-.3, -9.0, .3, -8.2)]
    return s

DARK, LIGHT = ('0f1211', '474c47', '2a2e2b', '090b0a'), ('a3a7a6', 'fbfbf9', 'e6e7e4', '868c8c')
SHIPS = {'Dragon up': (5.6, cargo_dragon(trunk())), 'Cygnus up': (12.2, cygnus(False)), 'Cygnus load': (3.4, cygnus(True)),
    'Progress up': (10.6, soyuz(DARK, LIGHT, '80a5673a', 5.3, RUSSIA, True)), 'Progress load': (3, soyuz(DARK, LIGHT, '80a5673a', 5.3, RUSSIA, True, True)),
    'Soyuz load': (3, soyuz(DARK, LIGHT, '80a5673a', 5.3, RUSSIA, False, True)), 'Shenzhou load': (3.2, shenzhou(True)),
    'HTV-X up': (18.3, htvx(False)), 'HTV-X load': (4.5, htvx(True)), 'Tianzhou up': (15, tianzhou(False)), 'Tianzhou load': (3.5, tianzhou(True)),
    'Dream Chaser up': (10.4, dream_chaser(False)), 'Dream Chaser load': (4.4, dream_chaser(True)),
    'Crew Dragon': (4.1, dragon(True)), 'Crew Dragon up': (5.6, trunk()), 'Crew Dragon chutes': (46, chutes()),
    'Starliner': (4.6, starliner(True)), 'Starliner up': (4.8, starliner_up(False)), 'Starliner launch': (4.8, starliner_up(True)),
    'Starliner chutes': (44, chutes(THREE, rings=(('2f57a6', .02, .3), ('c93a34', .55, .86)))),
    'Orion': (5.1, orion(True)), 'Orion up': (18.2, orion_up()), 'Orion launch': (5.2, orion_launch()), 'Orion chutes': (44, chutes(THREE)),
    'Soyuz': (3, bell(1.35)), 'Soyuz up': (10.6, soyuz(('0f1211', '474c47', '2a2e2b', '090b0a'), ('a3a7a6', 'fbfbf9', 'e6e7e4', '868c8c'), '80a5673a', 5.3, RUSSIA)), 'Soyuz chutes': (28, chutes([(0, -31, 12.5, 0)], rings=(('e07b34', .05, .3), ('e07b34', .52, .74)))),
    'Shenzhou': (3.4, bell(1.5)), 'Shenzhou up': (17, shenzhou(False)), 'Shenzhou chutes': (28, chutes([(0, -31, 12.5, 0)], rings=(('d2432f', .05, .26), ('d2432f', .44, .62), ('d2432f', .78, .92)))),
    '25544': (109, iss()), '48274': (62, tiangong()), '20580': (21, hubble())}

COLOR = '[0-9a-f]{6}(?:[0-9a-f]{2})?'
def lines(rockets):
    import rocketart
    out = []
    for name, (across, steps) in [*SHIPS.items(), *rocketart.drawings(rockets).items()]:
        for s in steps:
            assert re.fullmatch(r'%s(~[\d.]+|(>%s)+@(-?[\d.]+,){3}-?[\d.]+)? M[-MLHVCSQTAZmlhvcsqtaz0-9., ]+' % (COLOR, COLOR), s), 'spacecraft.py: %s: %s' % (name, s)
        assert '|' not in name and len(steps) <= 400
        out.append('E %s|%s|%s' % (name, n(across), '|'.join(steps)))
    return out
