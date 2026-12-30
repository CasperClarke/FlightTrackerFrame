"""Spacecraft, traced from photos. make_liveries.py puts them in the livery file, lines E.

    name|across|step|step...

    name     Crew Dragon         the capsule alone, as it comes home. 0,0 is the middle of its heat shield, up is negative, in meters.
             Crew Dragon up      with everything it has in space or on its rocket. 0,0 is the middle of its foot.
             Crew Dragon chutes  the open parachutes and their lines. 0,0 is where they hold the capsule, sizes as they look good on the card.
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

def shift(step, dy):
    """The same step this much further down. Only for steps with absolute M L C H V A Z."""
    paint, path = step.split(' ', 1)
    if '@' in paint:
        c, at = paint.split('@'); x0, y0, x1, y1 = map(float, at.split(',')); paint = '%s@%s,%s,%s,%s' % (c, n(x0), n(y0 + dy), n(x1), n(y1 + dy))
    out = ''
    for cmd, rest in re.findall('([MLCHVAZ])([^MLCHVAZ]*)', path):
        v = [float(x) for x in re.findall(r'-?\d*\.?\d+', rest)]
        if cmd in 'MLC': v = [x + dy if i % 2 else x for i, x in enumerate(v)]
        elif cmd == 'V': v = [x + dy for x in v]
        elif cmd == 'A': v[6] += dy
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

def canopy(x, y, r, lean):
    """An open parachute, seen a little from below: red and white strips, and a white skirt."""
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
    for i in range(m):  # Every other strip is red, from the top down to where the white skirt begins.
        k0, k1 = -math.pi / 2 + math.pi * (i + .1) / m, -math.pi / 2 + math.pi * (i + .62) / m
        lo = lambda k: (.99 * math.sin(k), -.12 + .2 * math.cos(k)); hi = lambda k: (.17 * math.sin(k), -.77 + .03 * math.cos(k)); mid = lambda k: (.76 * math.sin(k), -.56 + .1 * math.cos(k))
        s.append('cc4a34 ' + P(hi(k0), hi(k1), (*mid(k1), *lo(k1), *lo(k1)), lo(k0), (*mid(k0), *hi(k0), *hi(k0))))
    s += [fade('00000000', '00000000', '38000000', x0=x - r, x1=x + r) + ' ' + P((-1, 0), (-1.02, -.5, -.55, -.8, 0, -.8), (.55, -.8, 1.02, -.5, 1, 0), (.96, .2, .5, .3, 0, .3), (-.5, .3, -.96, .2, -1, 0)),
          '66b5aca3~.12 ' + 'M%s %s' % at(-.99, .02) + 'C%s %s %s %s %s %s' % (*at(-.5, .2), *at(.5, .2), *at(.99, .02))]
    return s

def chutes():
    where = [(-15.5, -31.5, 7.4, -14), (15.5, -31, 7.4, 15), (-4.4, -35.5, 7.8, -4), (5.4, -27.5, 8, 5)]
    lines = 'c0f1f1ee~.13 '
    for x, y, r, _ in where:
        for u in (-.9, -.3, .3, .9): lines += 'M0 -4L%s %s' % (n(x * .06 + u * .3), n(-10)) + 'L%s %s' % (n(x + u * r), n(y + r * .2))
    return [lines] + [s for w in where for s in canopy(*w)]

SHIPS = {'Crew Dragon': (4.1, dragon(True)), 'Crew Dragon up': (5.6, trunk()), 'Crew Dragon chutes': (46, chutes())}

COLOR = '[0-9a-f]{6}(?:[0-9a-f]{2})?'
def lines():
    out = []
    for name, (across, steps) in SHIPS.items():
        for s in steps:
            assert re.fullmatch(r'%s(~[\d.]+|(>%s)+@(-?[\d.]+,){3}-?[\d.]+)? M[-MLHVCSQTAZmlhvcsqtaz0-9., ]+' % (COLOR, COLOR), s), 'spacecraft.py: %s: %s' % (name, s)
        assert '|' not in name and len(steps) <= 400
        out.append('E %s|%s|%s' % (name, n(across), '|'.join(steps)))
    return out
