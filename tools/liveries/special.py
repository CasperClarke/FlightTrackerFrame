"""Special liveries, by tail number, each drawn from photos of the aircraft. Frames as in airlines.py; r counts in body heights from the back of the fin's foot."""
import os, json, math, re
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from airlines import air, bands, face, fin, disc, circle, star, A, W, B, f, BIG
HERE = os.path.dirname(os.path.abspath(__file__))
_font = TTFont(os.path.join(HERE, '..', '..', 'assets', 'Figtree-Medium.ttf')); _glyphs, _cmap = _font.getGlyphSet(), _font.getBestCmap()
def letters(s, c, size, x, y, frame='c', slant=0.0, bold=.05, turn=0):
    """Words in the paint, where its one line of lettering isn't enough: centered on x, with their feet at y; turn: clockwise, in radians."""
    return [[frame, '=' + s, c, size, x, y, bold, slant, turn]]
def outline(s, size, x, y):
    """The same as a path, to put through on(), pin() or back()."""
    k = size / _font['head'].unitsPerEm; at = x - sum(_glyphs[_cmap[ord(q)]].width for q in s) * k / 2
    pen = SVGPathPen(_glyphs, ntos=lambda v: ('%.3f' % v).rstrip('0').rstrip('.'))
    for q in s: g = _glyphs[_cmap[ord(q)]]; g.draw(TransformPen(pen, (k, 0, 0, -k, at, y))); at += g.width * k
    return plain(pen.getCommands())
def plain(d):
    """Spells H and V out as L, which is all the app reads."""
    o, x, y = [], '0', '0'
    for a, v in re.findall(r'([MLHVQCZ])([^MLHVQCZ]*)', d):
        n = re.findall(r'-?[\d.]+', v)
        if a == 'H': x = n[0]; o.append('L%s %s' % (x, y)); continue
        if a == 'V': y = n[0]; o.append('L%s %s' % (x, y)); continue
        if n: x, y = n[-2:]
        o.append(a + ' '.join(n))
    return ' '.join(o)
def pin(ref):
    """Turns paths copied off a photo into the fin's frame. ref: in that photo, the fin's front and back at its foot, and the front of its tip."""
    (x0, y0), (x1, y1), (x2, y2) = ref; a, b, c, d = x1 - x0, x2 - x0, y1 - y0, y2 - y0; q = a * d - b * c
    def go(path):
        o, x = [], None
        for w in re.findall(r'[A-Z]|-?[\d.]+', path):
            if w.isalpha(): o.append(w)
            elif x is None: x = float(w)
            else: u, v = x - x0, float(w) - y0; o.append('%.3f %.3f' % ((u * d - v * b) / q, (a * v - c * u) / q)); x = None
        return ' '.join(o)
    return lambda c, path, *w: ['f', go(path), c, *w]
def back(te, roof, d):
    """The same for the tail end: the back of the fin's foot, the roof and the body's height in the photo."""
    def go(path):
        o, x = [], None
        for w in re.findall(r'[A-Z]|-?[\d.]+', path):
            if w.isalpha(): o.append(w)
            elif x is None: x = float(w)
            else: o.append('%.3f %.3f' % ((x - te) / d, (float(w) - roof) / d)); x = None
        return ' '.join(o)
    return lambda c, path, *w: ['r', go(path), c, *w]
def ring(x, y, r):
    """A circle for the two above."""
    k = r * .552; return f('M', x - r, y, 'C', x - r, y - k, x - k, y - r, x, y - r, 'C', x + k, y - r, x + r, y - k, x + r, y, 'C', x + r, y + k, x + k, y + r, x, y + r, 'C', x - k, y + r, x - r, y + k, x - r, y, 'Z')
def sweep(c, *p, frame='r'): return [[frame, f(*p), c]]

TAILS = {}
def paint(code, name, tails, like, **k):
    """like: the airline whose paint it starts from."""
    A[code] = {**A[like], 'iata': '', 'also': [], 'name': name, **k}
    for t in tails.split() if isinstance(tails, str) else tails: TAILS[t] = (code, A[like]['name'] if False else name)

# ---- JetBlue. Since 2023 blue all over, before that white with a pattern on the fin only.
JB, NAVY, AQUA, SKY = '#1546c8', '#0a1f63', '#6fd0e8', '#3f8fe0'
_fleet = json.load(open(os.path.join(HERE, 'jetblue.json')))
OLD = dict(base='#f4f6f8', body=B(NAVY, .93, .5), eng=NAVY, wl=NAVY, win='#263442', text=dict(s='jetBlue', c=NAVY, big=1))
NEW = dict(base=JB, eng='#123cae', wl='#8a7fd6', win='#0a1f5c', text=dict(s='jetBlue', c='#ffffff', big=1))
def _hops():
    o = fin('#1c63c0')
    for i in range(8):
        y = -.72 + i * .165; o.append(['c', f("M-.9", y + .3, "C-.5", y + .06, "-.1", y, ".5", y + .34), [SKY, NAVY, '#7cc4f0', NAVY][i % 4], [.05, .065][i % 2]])
    return o + letters('jetBlue', '#ffffff', .15, -.2, .36)
paint('JBU1', 'Hops', _fleet['Hops'], 'JBU', **OLD, fin=_hops())
paint('JBU2', 'Hops', _fleet['Hops livery'], 'JBU', **NEW,
      body=sweep('#eef4fa', "M-3.7 1.2 C-3.5 .6 -3.2 .2 -2.7 -.1 L-1.2 -.1 L-.2 .2 L-.2 1.2 Z") + sweep(AQUA, "M-3.2 1.2 C-3 .6 -2.75 .25 -2.3 -.1 L-1.7 -.1 C-2.2 .2 -2.5 .6 -2.65 1.2 Z") + sweep(JB, "M-2.35 1.2 C-2.2 .6 -1.95 .3 -1.5 -.1 L-1.3 -.1 C-1.7 .3 -2 .7 -2.1 1.2 Z") + sweep(AQUA, "M-1.75 1.2 C-1.6 .7 -1.2 .3 -.7 -.1 L.1 -.1 C-.7 .3 -1.1 .7 -1.25 1.2 Z") + sweep(JB, "M-.95 1.2 C-.6 .8 -.2 .45 .5 .2 L.5 -.1 L2 -.1 L2 1.2 Z") + sweep('#eef4fa', "M-.35 1.2 C-.1 .8 .3 .5 .7 .3 L2 .1 L2 1.2 Z"),
      fin=fin(AQUA) + [['f', "M.42 -1 C.42 .2 .3 .6 .0 1 L-.3 1.4 L2 1.2 L2 -1 Z", '#b9a5ec'], ['f', "M.48 -1 C.48 .2 .36 .6 .06 1 L-.2 1.4 L2 1.2 L2 -1 Z", JB], ['f', "M.76 -1 C.76 .3 .8 .7 .74 1.2 L2 1.2 L2 -1 Z", '#eef4fa']])
def _spot(frame, x0, y0, k):
    """The new Spotlight, copied from a photo of an A320 seen from the right, so turned around: large overlapping circles."""
    q = lambda path: ' '.join(w if w.isalpha() else '%.3f' % (((x0 - float(w)) if j % 3 == 1 else (float(w) - y0)) / k) for j, w in enumerate(path.split()))
    o = lambda c, x, y, r, *w: [frame, circle(r / k, (x0 - x) / k, (y - y0) / k), c, *w]
    def lens(a, b, m, n): return [frame, "M%s Q%s %s Q%s %s Z" % tuple(f((x0 - x) / k, (y - y0) / k) for x, y in (a, m, b, n, a)), JB]
    fins = [o('#a5e6ee', 835, 690, 126), o('#a5e6ee', 1055, 855, 118), o('#f0a22c', 1055, 855, 116, 9 / k), o('#f7fafc', 930, 930, 100), lens((945, 833), (1037, 968), (1035, 868), (935, 940))]
    return fins if frame == 'c' else [o('#f7fafc', 1300, 995, 106), o(JB, 1292, 850, 86), o('#6fdbe6', 1190, 1080, 108), lens((1190, 972), (1292, 1090), (1290, 990), (1190, 1070))] + fins[1:]
paint('JBU3', 'Spotlight', _fleet['Spotlight livery'], 'JBU', **{**NEW, 'wl': '#f0a22c'}, body=_spot('r', 870, 915, 173), fin=fin(JB) + _spot('c', 913, 787, 255))
def _tile(frame, x0, y0, k):
    def t(c, a, b, d, e, *round_):
        """round_: the corners that are round, counted from the top left one clockwise."""
        g = lambda x, y: f((x - x0) / k, (y - y0) / k); R = 30; o = ''
        for n, (x, y, ix, iy, jx, jy) in enumerate(((a, b, 0, 1, 1, 0), (d, b, -1, 0, 0, 1), (d, e, 0, -1, -1, 0), (a, e, 1, 0, 0, -1))):
            o += ('L' if n else 'M') + (g(x + ix * R, y + iy * R) + ' Q' + g(x, y) + ' ' + g(x + jx * R, y + jy * R) if n in round_ else g(x, y)) + ' '
        return [frame, o + 'Z', c]
    mint, cyan, navy, white = '#6fe6cf', '#45cdea', '#241c8c', '#f7fafc'
    if frame == 'c': return [t(mint, 1130, 1190, 1222, 1250), t(navy, 1228, 1190, 1340, 1250), t(white, 1080, 1256, 1225, 1335, 2), t(mint, 1232, 1258, 1330, 1330, 3), t(navy, 980, 1335, 1133, 1420, 2), t(cyan, 1140, 1343, 1225, 1420, 3, 1), t(navy, 1232, 1337, 1330, 1420, 0)]
    return [t(mint, 865, 1400, 960, 1505, 3), t(white, 968, 1400, 1070, 1503, 2), t(white, 1078, 1432, 1145, 1505, 3), t(mint, 1152, 1430, 1400, 1508, 2), t(cyan, 770, 1511, 860, 1600, 1), t(navy, 868, 1511, 962, 1600, 0), t(cyan, 970, 1511, 1052, 1600, 1), t(white, 1060, 1511, 1140, 1600, 0)]
paint('JBU10', 'Mint Leaves', _fleet['Mint Leaves livery'] + ['N2205J'], 'JBU', **{**NEW, 'base': '#2f35d6', 'eng': '#2f35d6', 'wl': '#6fe6cf'}, body=_tile('r', 1230, 1425, 150), fin=fin('#2f35d6') + _tile('c', 1202, 1320, 210))
_bl = lambda c, x, y, r=62: ['c', circle(r / 400, (1135 - x) / 400, (y - 275) / 400), c]
paint('JBU11', 'Balloons', _fleet['Balloons'], 'JBU', **OLD, fin=fin('#1c9be0') + [_bl(*v) for v in ((NAVY, 965, 110, 70), ('#5cd3f2', 1060, 100), (NAVY, 1160, 170), ('#5cd3f2', 1045, 185), ('#1c4fa8', 985, 255), ('#c9ecfa', 1100, 248), ('#1c4fa8', 1230, 262), ('#1c9be0', 1050, 322), ('#4fcdf0', 1170, 305),
    (NAVY, 1115, 375), (NAVY, 1225, 362), ('#1c9be0', 1330, 392), ('#1c4fa8', 1060, 420), ('#1c9be0', 1175, 420), ('#4fcdf0', 1285, 412), ('#1c4fa8', 1400, 440), ('#c9ecfa', 1112, 490), (NAVY, 1222, 480), ('#1c9be0', 1340, 470))] + letters('jetBlue', '#ffffff', .15, -.05, .25))

# Single ones.
def _rim(c, r, w): return [['c', circle(r, -.16, .12), c, w]]
_b = letters('B', '#f7b718', .4, -.16, .265, bold=.3) + letters('B', '#111418', .4, -.16, .265, bold=.12)
_spokes = [['c', f("M-.16 .12 L", -.16 + .27 * x, .12 + .27 * y), c, w] for w, c in ((.085, '#111418'), (.05, '#f7b718')) for x, y in ((0, -1), (.87, -.5), (.87, .5), (0, 1), (-.87, .5), (-.87, -.5))]
paint('JBBOS', 'Boston Bruins', 'N632JB', 'JBU', base='#14171c', eng='#14171c', wl='#e9edf1', win='#8d97a3', text=dict(s='jetBlue', c='#ffffff', big=1),
      body=B('#f2b01e', .95, .45) + sweep('#f2b01e', "M-2.6 1.2 C-1.9 1 -1.5 .5 -1.35 -.2 L2 -.2 L2 1.2 Z"), fin=fin('#f2b01e') + [['c', circle(.29, -.16, .12), '#f7f9fb']] + _spokes + _rim('#111418', .29, .05) + _b)
_badge = lambda k: 'M' + ' L'.join('%.3f %.3f' % (-.17 + a * k, .2 + b * k) for a, b in ((-.17, -.34), (.2, -.34), (.31, -.2), (.31, .34), (-.36, .34), (-.36, -.08))) + ' Z'
paint('JBFDNY', 'FDNY', 'N615JB', 'JBU', base='#d8202c', eng='#d8202c', wl='#d8202c', win='#5a1016', text=dict(s='jetBlue', c='#ffffff', big=1),
      body=[], fin=fin('#d8202c') + [['c', _badge(1.09), '#f5c63a'], ['c', _badge(1), '#1d4a86']] + letters('FIRE DEPT', '#f5c63a', .07, -.12, .0, bold=.1) + letters('CITY OF', '#ffffff', .08, -.16, .1, bold=.1) + letters('NEW YORK', '#ffffff', .09, -.18, .2, bold=.1)
      + [['c', "M-.6 .6 L-.6 .44 L-.42 .4 L-.42 .33 L-.37 .33 L-.37 .4 L-.31 .4 L-.31 .27 L-.25 .27 L-.25 .38 L-.19 .38 L-.19 .3 L-.12 .3 L-.12 .41 L-.05 .41 L-.05 .34 L.02 .34 L.02 .42 L.3 .42 L.3 .6 Z", '#f7f9fb']])
_dots = ((-.03, -.13), (.05, -.08), (-.1, -.07), (.13, -.02), (-.02, -.02), (-.17, .0), (.06, .04), (-.09, .05), (-.24, .07), (.12, .1), (-.02, .11), (-.16, .13), (-.28, .16), (.05, .18), (-.09, .19), (-.2, .22), (.0, .25), (-.13, .28), (-.27, .27), (-.05, .33), (-.18, .35))
paint('JBNYPD', 'NYPD', 'N531JL', 'JBU', base='#2433a6', eng='#2433a6', wl='#1d7a4c', win='#0d1550', text=dict(s='jetBlue', c='#ffffff', big=1),
      body=sweep('#f3f1ea', "M-3.1 1.2 L-1.2 -.12 L2 -.12 L2 1.2 Z") + sweep('#17734a', "M-1.55 .12 L-1.2 -.12 L2 -.12 L2 .18 L-.9 .12 Z M-2.75 .95 L-2.2 .57 L-1.2 .6 L2 .42 L2 .62 L-1 1 L-2.2 .95 Z") , fin=fin('#2433a6') + [['c', star('#ffffff', .032, x, y)[0][1], '#ffffff'] for x, y in _dots])

_dot = lambda fr, x, y, r, c, w=None: [fr, circle(r, x, y), c] + ([w] if w else [])
_BL, _WH, _RD = '#7dbce8', '#f3f7fb', '#e0453c'
paint('JBU4', 'Balloons', _fleet['Balloons livery'], 'JBU', **{**NEW, 'base': '#2438b8', 'eng': '#2438b8', 'wl': _RD},
      body=[_dot('r', *v) for v in ((-3.2, .4, .34, _WH), (-2.93, 1.0, .33, _BL), (-2.22, .45, .39, _BL), (-2.22, .97, .35, _WH), (-1.53, .95, .36, _BL), (-1.4, .0, .4, _RD, .04), (-.55, .12, .55, _BL), (-1.1, .47, .37, _WH), (-.78, .78, .32, '#2438b8'), (-.78, .78, .32, _RD, .04), (-.2, .5, .34, _BL), (.4, .4, .4, _BL))],
      fin=fin('#2438b8') + [_dot('c', *v) for v in ((.26, -.4, .3, _BL), (-.06, -.15, .24, '#2438b8'), (.34, -.18, .17, _WH), (-.31, .16, .22, _BL), (.28, .28, .12, _BL), (.13, .12, .2, '#2438b8'), (.13, .12, .2, _RD, .022), (-.44, .36, .17, '#2438b8'), (-.3, .6, .25, _BL), (-.05, .33, .23, _WH), (.12, .56, .17, _BL), (-.62, .5, .2, _RD, .022))])
def _ribbon(c, w, *v): return ['c', 'M%s %s' % v[:2] + ''.join(' C%s %s %s %s %s %s' % v[i:i + 6] for i in range(2, len(v), 6)), c, w]
paint('JBU5', 'Ribbons', _fleet['Ribbons'], 'JBU', **OLD, fin=fin('#1a86d6') + [
    _ribbon('#1c4aa6', .12, -.2, -.6, -.02, -.4, .02, -.28, .18, -.3, .3, -.32, .34, -.4, .5, -.4), _ribbon('#58b9ec', .11, -.4, -.3, -.2, -.2, -.1, -.1, .04, -.14, .2, -.2, .24, -.12, .5, -.14),
    _ribbon('#1c4aa6', .12, -.5, .08, -.34, -.06, -.2, .0, -.08, .08, .04, .16, .16, .06, .4, .02), _ribbon('#58b9ec', .12, -.6, .3, -.42, .14, -.34, .2, -.22, .3, -.1, .38, .1, .3, .4, .22),
    _ribbon('#1c4aa6', .1, -.9, .56, -.6, .34, -.5, .36, -.38, .42, -.2, .5, .0, .5, .4, .4)] + letters('jetBlue', '#ffffff', .15, -.16, .34))

# From photos of N4022J, N534JB, N913JB and N537JT.
_p = pin(((111, 282), (285, 282), (275, 52)))
paint('JBU6', 'Streamers', _fleet['Streamers'], 'JBU', **OLD, fin=fin('#1a80cf') + [
    _p('#5cbcf0', 'M180 170 C210 125 240 160 270 158 C290 156 300 130 330 128 L330 165 C300 175 290 190 262 190 C230 190 210 172 180 210 L140 230 Z'), _p('#1c4f9f', 'M150 212 C190 165 220 178 250 188 C280 196 300 186 330 160 L330 172 C300 200 280 206 250 200 C220 192 195 184 140 240 Z'),
    _p('#5cbcf0', 'M215 100 C240 60 270 110 300 100 L330 80 L330 40 L240 40 Z'), _p('#1c4f9f', 'M225 85 C250 78 262 108 290 108 C305 106 315 96 330 88 L330 72 C310 84 300 94 286 94 C268 92 255 70 235 70 Z'), _p('#1c4f9f', 'M90 290 C120 262 150 268 165 262 C190 240 210 262 230 262 C250 262 265 246 300 250 L300 300 L90 300 Z'), _p('#5cbcf0', 'M110 300 C130 276 160 282 180 268 C200 256 215 284 240 278 C260 272 275 262 300 264 L300 300 Z')] + letters('jetBlue', '#ffffff', .15, -.13, .3))
_p = pin(((479, 235), (668, 235), (660, 38)))
paint('JBU7', 'Spotlight', _fleet['Spotlight'], 'JBU', **OLD, fin=fin('#0f3a78') + [_p('#0a2553', ring(560, 150, 34)), _p('#0a2553', ring(690, 140, 38)), _p('#0a2553', ring(600, 215, 40)), _p('#f4f6f8', 'M645 60 C652 74 655 86 662 95 C672 106 690 112 720 112 L760 30 L620 20 Z')]
    + [_p(c, ring(x, y, r), *w) for c, x, y, r, w in (('#3f9ae4', 620, 121, 18, ()), ('#2a6fc0', 620, 121, 24, (.014,)), ('#3f9ae4', 634, 74, 9, ()), ('#3f9ae4', 648, 90, 5, ()), ('#3f9ae4', 658, 119, 13, ()), ('#2a6fc0', 658, 119, 18, (.012,)), ('#2a7fd0', 566, 178, 20, ()), ('#3f9ae4', 642, 196, 27, ()), ('#2a6fc0', 642, 196, 34, (.016,)), ('#2a7fd0', 590, 222, 22, ()), ('#1f5fae', 530, 222, 24, (.03,)), ('#1f5fae', 688, 150, 24, (.03,)))] + letters('jetBlue', '#ffffff', .15, -.13, .26))
_p = pin(((872, 213), (1035, 213), (1020, 18)))
_tri = [('#5aa9e6', '1004 40 1024 14 1048 66'), ('#2f7fd0', '1024 14 1082 14 1048 66'), ('#1f4fa8', '1048 66 1082 14 1062 76'), ('#1c3f94', '988 66 1030 66 975 100 948 112'), ('#2f7fd0', '988 66 1048 66 986 118'), ('#1c3f94', '1048 66 1030 122 986 118'), ('#3f9a3c', '978 82 976 118 948 152 942 122'), ('#2a6fc0', '930 130 948 152 918 150'), ('#46b03c', '1030 100 1062 76 1052 130 1034 124'), ('#1f4fa8', '1048 66 1066 76 1030 100'), ('#3f8fdc', '986 118 1030 122 1000 160'), ('#2a6fc0', '948 152 986 118 1000 160 960 176'), ('#1c3f94', '1030 122 1052 130 1040 180 1000 160'), ('#2f7fd0', '918 180 960 176 990 212 930 214'), ('#46b03c', '1012 184 1040 180 1035 216 1000 214'), ('#1f4fa8', '960 176 1012 184 990 212')]
paint('JBU8', 'Prism', _fleet['Prism'], 'JBU', **OLD, fin=fin('#15306f') + [_p(c, 'M' + ' L'.join(' '.join(v.split()[i:i + 2]) for i in range(0, len(v.split()), 2)) + ' Z') for c, v in _tri] + letters('jetBlue', '#ffffff', .15, -.13, .24))
_p = pin(((1216, 312), (1370, 312), (1390, -30)))
paint('JBU9', 'Highrise', 'N537JB', 'JBU', **OLD, fin=fin('#14307f') + [['c', f('M', x, y, 'L', x + .055, y - .015, 'L', x + .04, y + .1, 'L', x - .015, y + .115, 'Z'), ('#52c234', '#2f7fe0', '#6ab4f0', '#1f55c8')[(i * 3 + j) % 4]] for i in range(8) for j in range(9) for x, y in ((-.62 + j * .105 - i * .012, .46 - i * .14 - j * .012),)] + letters('jetBlue', '#ffffff', .15, -.13, .22))
# N605JB, with the pair of socks.
_p = pin(((146, 638), (305, 638), (282, 436))); _r = back(305, 625, 132); _RS = '#d3202b'
_s1, _s2 = 'M224 500 L268 494 L276 522 L268 645 L170 645 C200 612 196 575 198 545 Z', 'M232 520 L286 508 L311 562 C314 588 300 612 298 645 L266 645 C268 600 238 575 236 546 Z'
_foot = 'M310 625 L190 625 C165 645 130 640 112 648 C96 660 100 690 128 692 L200 692 C215 692 215 700 195 722 L240 716 L345 684 L354 648 Z'
paint('JBSOX', 'Boston Red Sox', 'N605JB', 'JBU', base='#aab0b6', eng=NAVY, wl=NAVY, win='#263442', text=dict(s='jetBlue', c=NAVY, big=1), body=[_r(_RS, _foot), _r('#f3f5f7', _foot, .03), _r('#f3f5f7', 'M112 656 L142 660 L136 690 C108 690 102 672 112 656 Z')],
      fin=fin('#aab0b6') + [_p(_RS, _s1), _p('#f3f5f7', _s1, .022), _p(_RS, _s2), _p('#f3f5f7', _s2, .022), _p('#f3f5f7', 'M228 508 L226 526 M238 506 L237 520 M248 504 L248 514 M243 524 L248 552 M253 521 L258 550 M263 519 L268 548 M273 517 L279 546', .018)])
# N763JB, as if from the 1970s.
paint('JBOLD', 'Vintage', 'N763JB', 'JBU', base='#f4f6f8', eng='#eef1f4', wl='#17305f', win='#b9c6d6', text=dict(s='JETBLUE AIRWAYS', c='#17305f', size=.17, sp=.06),
      body=[['b', 'M-.1 .3 L.1 .33 L.9 .33 L1.1 .22 L1.1 .3 L.9 .55 L-.1 .55 Z', '#17305f'], ['b', 'M-.1 .55 L.9 .55 L1.1 .3 L1.1 .36 L.92 .7 L.2 .74 C.1 .74 .06 .84 .04 1.1 L-.1 1.1 Z', '#ee7f2d']],
      fin=fin('#17305f') + letters('e', '#4a8fd8', .36, -.2, -.1) + letters('t', '#4a8fd8', .3, -.33, .13) + letters('u', '#4a8fd8', .36, .26, -.36) + letters('d', '#4a8fd8', .36, -.56, .42) + letters('t', '#4a8fd8', .36, .25, .3) + letters('je', '#f4f6f8', .36, .12, -.17) + letters('Bt', '#f4f6f8', .34, -.01, .13) + letters('lue', '#f4f6f8', .36, -.11, .41))
# N775JB, with the ribbon that says support our troops.
_p = pin(((1168, 640), (1305, 640), (1322, 440))); _r = back(1305, 652, 122); _Y = '#f6c21c'
paint('JBVET', 'Vets in Blue', 'N775JB', 'JBU', base='#1a2a63', eng='#1a2a63', wl='#1a2a63', win='#0a1236', text=dict(s='jetBlue', c='#ffffff', big=1), body=[_r(_Y, 'M1255 636 L1330 626 L1336 660 L1390 676 L1384 700 L1300 716 L1260 728 L1220 740 C1250 712 1272 690 1262 660 Z'), _r('#1a2a63', 'M1296 664 L1336 660 L1300 716 L1276 722 Z')],
      fin=fin('#1a2a63') + [_p(_Y, 'M1262 514 L1310 514 L1332 562 L1322 592 L1292 650 L1252 650 L1300 566 L1288 526 Z'), _p(_Y, 'M1262 514 L1284 526 L1264 562 L1318 650 L1278 650 L1230 565 Z'), _p('#1a2a63', 'M1264 562 L1290 604 M1284 526 L1264 562', .014)])
# N633JB, half white and half black.
_K = '#10131a'
paint('JBNET', 'Brooklyn Nets', 'N633JB', 'JBU', **{**OLD, 'eng': _K, 'wl': _K, 'text': dict(s='jetBlue', c=_K, big=1), 'body': B(_K, .93, .4) + sweep(_K, 'M-5.4 1.2 L-5 .94 C-3.6 .85 -2.8 .45 -2.3 -.1 L2 -.1 L2 1.2 Z') + letters('BROOKLYN', '#f4f6f8', .24, -1.95, .78, 'r', .12)},
      fin=fin(_K) + [_dot('c', -.1, .05, .27, '#f4f6f8', .018), _dot('c', -.1, .05, .19, '#f4f6f8'), ['c', 'M-.24 -.08 C-.17 0 -.17 .1 -.24 .18 M.04 -.08 C-.03 0 -.03 .1 .04 .18 M-.29 .05 L.09 .05 M-.1 -.14 L-.1 .24', _K, .012], _dot('c', -.1, .05, .1, '#f4f6f8')] + letters('B', _K, .24, -.1, .135, bold=.08))
paint('JBNYJ', 'New York Jets', 'N746JB', 'JBU', base='#12402f', eng='#1b2b26', wl='#1b2b26', win='#7f9a8e', text=dict(s='JETS', c='#ffffff', big=1, i=1, size=.62),
      body=sweep('#17231f', 'M-2.2 1.2 C-1.6 .8 -1.3 .4 -1.2 -.1 L2 -.1 L2 1.2 Z') + [['b', ' '.join(f('M', .2 + i * .02, .8, 'L', .2 + i * .02, .8 + (.12 if i % 5 == 0 else .07)) for i in range(29)), '#dfe8e3', .0022]], fin=fin('#22332d') + letters('jetBlue', '#ffffff', .15, -.13, .26))
_c = ('#e2574c', '#f0a830', '#2f9f8f', '#4aa3d8', '#e87fa0', '#f3f5f7', '#6cb56a')
paint('JBVAC', 'JetBlue Vacations', 'N648JB', 'JBU', **OLD, fin=fin('#28415f') + [_dot('c', -.66 + j * .15 + (i % 2) * .075, -.46 + i * .13, .072, _c[(i * 3 + j * 2) % 7]) for i in range(9) for j in range(8)])
paint('JBGOOD', 'JetBlue For Good', 'N809JB', 'JBU', **{**OLD, 'wl': '#ea6a2c', 'text': dict(s='jetBlue GOOD', parts=[('jetBlue ', NAVY), ('GOOD', '#ee7a34')], big=1, size=.4), 'body': B('#c9d0d8', .93, .5) + sweep('#2f8fd0', 'M-3.3 1.2 C-2.9 .7 -2.5 .2 -2.2 -.1 L2 -.1 L2 1.2 Z') + sweep('#17305f', 'M-1.9 -.1 L-1.2 -.1 L-1.2 .5 L-1.9 .5 Z M-.75 .5 L2 .2 L2 1.2 L-.75 1.2 Z') + sweep('#8fd0f0', 'M-2.5 .8 L-1.5 .8 L-1.5 1.2 L-2.5 1.2 Z') + sweep('#f3f5f7', 'M-1.2 -.1 L-.75 -.1 L-.75 .6 L-1.2 .6 Z') + sweep('#ee7a34', 'M-2.35 .62 L-2.25 .62 L-2.2 .82 L-2.4 .82 Z')},
      fin=fin('#2f8fd0') + [['c', 'M.1 -.6 L.6 -.6 L.6 -.18 L.1 -.18 Z M-.12 -.1 L.08 -.1 L.08 .2 L-.12 .2 Z M.14 .16 L.5 .16 L.5 .6 L.14 .6 Z', '#17305f'], ['c', 'M-.12 -.6 L.1 -.6 L.1 -.14 L-.4 -.14 Z', '#e6eef5'], ['c', 'M-.12 .2 L.14 .2 L.14 .6 L-.12 .6 Z M-.5 .16 L-.3 .16 L-.3 .6 L-.7 .6 Z', '#8fd0f0'], ['c', 'M.14 -.46 L.36 -.36 L.27 -.34 L.24 -.26 Z', '#f3f5f7'], ['c', 'M-.08 0 C-.08 -.08 .04 -.08 .04 0 L.04 .13 L-.08 .13 Z', '#3f9fdc'], ['c', 'M.16 -.1 L.2 -.1 L.2 .1 L.16 .1 Z M.26 -.1 L.3 -.1 L.3 .1 L.26 .1 Z M-.06 .3 L.1 .3 L.1 .34 L-.06 .34 Z M-.04 .36 L.12 .36 L.12 .4 L-.04 .4 Z', '#ee7a34']])
_fl = lambda x, y, r: [_dot('c', x + r * a, y + r * b, r * .55, c) for a, b, c in ((-.8, .1, '#ef7f2a'), (.8, .1, '#ef7f2a'), (-.4, -.5, '#f29a35'), (.4, -.5, '#f29a35'), (0, .1, '#f7c948'))]
paint('JBPR', 'Puerto Rico', 'N779JB', 'JBU', base='#2fa3e0', eng=NAVY, wl='#2f6fc0', win='#0f4f86', text=dict(s='jetBlue', c='#ffffff', big=1),
      body=[['b', 'M.05 1.2 L.1 .92 C.3 .8 .5 .95 .62 .86 C.72 .78 .78 .72 .9 .66 L.9 1.2 Z', '#1a5fa8'], ['r', 'M-3.2 1 L-2.9 .8 L-2.8 .7 L-2.7 .8 L-2.4 .8 L-2.4 .72 L-2.2 .72 L-2.2 1.2 L-3.2 1.2 Z', '#0f2f66'], ['r', 'M-1.7 .1 C-1.4 -.05 -1.2 .1 -1.25 .3 C-1 .4 -1.1 .8 -1.35 .85 C-1.6 .8 -1.75 .5 -1.7 .1 Z', '#f7c948'], ['r', 'M-1.6 .2 C-1.4 .05 -1.3 .2 -1.4 .4 C-1.3 .6 -1.5 .7 -1.6 .5 Z', '#ef7f2a'], ['r', 'M-3.6 .1 C-2.8 .5 -2 .1 -1 .6 C-.4 .9 .2 .5 1 .4', '#8fd6f5', .03]],
      fin=fin('#2fa3e0') + _fl(.14, -.3, .11) + [['c', 'M.14 -.2 C.1 0 .2 .1 .06 .5', '#8fbf3a', .02], ['c', 'M-.6 .45 C-.3 .3 0 .44 .4 .2', '#8fd6f5', .02]] + letters('jetBlue', '#ffffff', .15, -.1, .3))
_w = lambda s, c, z, x, y, fr='c': letters(s, c, z, x, y, fr, bold=.09)
_G, _S = '#8ab23f', '#8fa3b8'
paint('JBHUM', 'Inspiring Humanity', 'N598JB', 'JBU', **{**OLD, 'body': B(NAVY, .93, .5) + _w('INSPIRING', NAVY, .27, -3.1, .3, 'r') + _w('HUMANITY', NAVY, .29, -3.05, .56, 'r') + _w('CARING', _S, .34, -1.6, .52, 'r') + _w('INTEGRITY', _G, .22, -2.9, .82, 'r') + _w('FUN', NAVY, .22, -2.0, .8, 'r') + _w('PASSION', _G, .2, -.9, .22, 'r')},
      fin=fin('#f4f6f8') + _w('CARING', _S, .1, .2, -.38) + _w('SAFETY', NAVY, .13, .15, -.26) + _w('INTEGRITY', _G, .1, .08, -.16) + _w('PASSION', '#4a7fb8', .13, .02, -.04) + _w('INSPIRING', NAVY, .12, -.04, .08) + _w('HUMANITY', NAVY, .13, -.1, .2) + _w('CARING', _S, .15, -.22, .34) + _w('FUN', _G, .15, .1, .34))
_heart = lambda x, y, k: f('M', x, y + k, 'C', x - k * 1.6, y - k * .1, x - k * .9, y - k * 1.2, x, y - k * .4, 'C', x + k * .9, y - k * 1.2, x + k * 1.6, y - k * .1, x, y + k, 'Z')
paint('JBNY', 'I Love New York', 'N586JB', 'JBU', **{**OLD, 'body': letters('NY', '#20262e', .75, -1.0, .72, 'r', bold=.06, turn=-.9)},
      fin=fin('#f4f6f8') + letters('jetBlue', NAVY, .27, -.13, .1, bold=.06, turn=-1.05) + [['c', _heart(.12, .33, .11), '#dc3b34']])

def port(te, roof, d):
    """back() for a photo of the other side."""
    go = back(0, roof, d); return lambda c, path, *w: go(c, ' '.join(v if v.isalpha() else '%.1f' % (te - float(v)) if (i - sum(q.isalpha() for q in path.split()[:i])) % 2 == 0 else v for i, v in enumerate(path.split())), *w)
def both(a, b, *p):
    """What runs from the fin onto the body, for each."""
    return [a(*v) for v in p], [b(*v) for v in p]
_M, _O, _W = '#d6186b', '#f7901e', '#fdf9f7'
_card = 'M 158 158 L 52 292 L 26 460 C 26 480 60 484 150 504 C 178 500 196 474 214 420 L 262 262 L 292 236 Z'
_f, _b = both(pin(((-27, 395), (253, 395), (235, 66))), back(253, 395, 216), (_M, 'M 158 158 L 60 292 L 26 480 L 150 504 L 214 420 L 262 262 Z'), (_W, _card, .045),
              (_W, 'M 92 284 L 128 278 C 210 282 214 392 128 394 L 74 382 Z'), (_M, 'M 122 312 C 160 316 160 360 116 360 Z'))
_f = [_f[0], [*_f[1][:3], .05], *_f[2:]]; _p = pin(((-27, 395), (253, 395), (235, 66)))
paint('JBDUN', "Dunkin'", 'N643JB', 'JBU', base=_O, eng=_O, wl=_O, win='#5a1238', text=dict(s='jetBlue', c=_W, big=1),
      body=[['b', 'M-.02 .5 C.06 .42 .12 .5 .2 .58 C.3 .68 .42 .62 .5 .52 C.6 .4 .7 .5 .8 .6 C.88 .66 .95 .5 1.02 .4 L1.02 1.2 L-.02 1.2 Z', _M]] + _b
      + [['r', 'M-4.52 .36 L-4.66 .35 L-4.8 .14 L-4.88 .14 L-4.82 .35 L-4.96 .34 L-5.03 .26 L-5.08 .26 L-5.05 .39 L-5.08 .52 L-5.03 .52 L-4.96 .44 L-4.82 .43 L-4.88 .64 L-4.8 .64 L-4.66 .43 L-4.52 .42 C-4.46 .4 -4.46 .38 -4.52 .36 Z', _W]] + letters("DUNKIN'", _W, .42, -3.45, .56, 'r', bold=.12),
      fin=fin(_O) + [_p(_M, 'M 158 158 L 292 236 L 360 40 L 200 20 Z')] + _f + [_p(_W, 'M 164 156 L 296 236 L 284 266 L 108 226 Z'), _p(_W, ring(280, 170, 24))])
_C = '#0a8a41'; _p = pin(((210, 480), (597, 480), (545, 40)))
_f, _b = both(_p, back(597, 480, 235), ('#f4f8f4', 'M 380 250 C 420 205 470 190 520 205 C 590 225 632 270 636 330 L 600 480 L 590 560 L 300 560 Z'))
_sh = lambda x, y, r=11: ' '.join(ring(x + a * r, y + b * r, r) for a, b in ((0, -.95), (-.95, .3), (.95, .3)))
paint('JBCEL', 'Boston Celtics', 'N595JB', 'JBU', base=_C, eng=NAVY, wl=NAVY, win='#04421d', text=dict(s='jetBlue', c='#ffffff', big=1), body=[back(597, 480, 235)('#f4f8f4', 'M 374 470 L 604 470 L 592 556 L 350 556 Z')],
      fin=fin(_C) + _f + [_p(_C, 'M 545 232 C 590 246 618 282 622 326 L 652 300 L 640 250 L 560 205 Z'), _p('#f4f8f4', 'M 540 200 C 600 215 640 255 652 300', .022), _p('#f4f8f4', 'M 572 232 L 592 242 M 600 258 L 612 276', .03),
      _p(_C, 'M 418 236 L 440 226 L 452 262 L 516 246 L 508 214 L 530 222 L 540 262 L 424 288 Z'), _p('#f4f8f4', 'M 452 232 L 506 218 L 512 242 L 458 256 Z'), _p(_C, ring(470, 292, 6)), _p(_C, ring(500, 286, 6)), _p(_C, 'M 474 316 C 488 322 500 318 508 308', .018),
      _p(_C, 'M 440 338 L 420 430 M 540 330 L 566 440 M 462 340 L 490 372 L 520 332', .014)] + [_p(_C, _sh(*v)) for v in ((468, 392), (512, 388), (440, 424), (490, 430), (532, 424))])
_N, _G, _R = '#13224a', '#d3b173', '#e3202e'; _p = pin(((1115, 335), (830, 420), (895, 62)))
_cat = 'M 20 775 C 12 800 30 812 60 806 C 80 800 90 790 104 780 C 140 764 180 766 215 766 C 250 764 290 758 312 764 C 326 772 332 790 324 802 C 310 812 292 808 280 804 C 262 812 262 830 246 836 L 200 836 C 214 822 206 812 192 806 C 170 806 150 812 134 816 C 122 826 124 838 104 840 L 70 840 C 84 826 98 816 98 806 C 78 818 44 822 24 810 C 4 796 8 770 30 764 Z'
_t = port(-148, 738, 105)
paint('JBPAN', 'Florida Panthers', 'N784JB', 'JBU', base=_R, eng='#17296b', wl='#17296b', win='#7d0f1a', text=dict(s='jetBlue', c='#ffffff', big=1),
      body=sweep(_N, 'M-1.0 -.2 L.6 -.2 L.6 1.2 L-.1 1.2 Z') + sweep(_G, 'M-.86 -.2 L-.66 -.2 L.2 1.2 L0 1.2 Z') + sweep('#f3f5f7', 'M.35 -.2 L2 -.2 L2 1.2 L.75 1.2 Z') + [_t(_N, _cat, .13), _t(_G, _cat), _t(_N, 'M 284 768 L 302 772 L 290 780 Z M 312 772 L 324 774 L 318 782 Z M 270 760 L 280 754 L 282 762 Z'), _t('#ffffff', 'M 300 780 L 318 784 L 314 792 L 298 788 Z')],
      fin=fin(_N) + [_p(_G, 'M 1085 300 L 1105 325 L 1035 440 L 1010 425 Z'), _p(_R, 'M 1115 330 L 1150 380 L 1060 470 L 1040 440 Z'), _p(_R, 'M 740 0 L 920 40 L 920 76 L 750 42 Z'), _p(_G, 'M 750 44 L 920 78 L 925 94 L 750 66 Z'),
      _p(_G, 'M 775 118 C 810 128 850 124 880 126 L 890 108 L 916 140 C 940 160 962 172 976 182 L 984 206 C 1000 216 1022 236 1030 258 L 1004 262 C 986 246 960 238 930 246 C 900 254 886 274 888 300 L 870 276 L 796 262 L 790 220 L 826 234 L 806 200 L 806 176 L 786 184 Z'),
      _p(_N, 'M 840 160 C 870 168 900 172 916 180 L 944 214 C 914 220 880 212 862 196 Z'), _p('#ffffff', 'M 846 164 C 872 172 896 174 912 184 L 880 186 L 866 194 Z'), _p(_R, 'M 876 186 L 908 188 L 922 204 L 894 206 Z'),
      _p('#ffffff', 'M 918 268 C 930 256 980 252 996 264 L 1004 290 L 1000 312 L 962 324 L 936 322 L 940 306 L 918 300 L 928 288 Z'), _p('#ffffff', 'M 1010 292 L 1026 272 L 1040 290 L 1016 318 Z'), _p('#ffffff', 'M 946 334 L 1004 320 L 1010 340 L 992 368 L 964 360 Z')])
_SK = '#2f9fe0'; _p = pin(((668, 1150), (965, 1150), (975, 780))); _t = back(1595, 752, 108); _FL = '#f3c69a'; _cl = 'M 0 0 C -2 -14 14 -20 24 -12 C 30 -30 60 -30 66 -10 C 84 -14 92 -2 86 6 L 4 6 Z'
def _at2(d, x, y, k=1):
    o, e = [], 0
    for v in d.split():
        if v.isalpha(): o.append(v)
        else: o.append('%.1f' % (float(v) * k + (y if e % 2 else x))); e += 1
    return ' '.join(o)
_buzz, _bz = both(_p, back(965, 1150, 200), ('#8fd43a', 'M 762 1052 L 790 1044 L 800 1080 L 840 1100 L 880 1096 L 900 1116 L 880 1150 L 830 1166 L 740 1190 L 700 1150 L 720 1090 Z'), ('#f5f6f8', 'M 720 1100 C 724 1070 770 1060 786 1090 C 800 1106 830 1110 860 1104 L 872 1126 L 840 1146 L 780 1160 L 730 1160 Z'),
                    ('#6b3fa0', 'M 724 1096 C 728 1062 768 1058 780 1086 L 776 1124 L 740 1134 Z'), (_FL, 'M 738 1096 C 740 1078 766 1074 770 1094 L 766 1120 L 746 1124 Z'), ('#d8322e', 'M 790 1128 L 806 1122 L 808 1136 L 794 1140 Z'))
_tower = lambda x, k: [_t('#f2d9a0', _at2('M -9 0 L 9 0 L 11 38 L -11 38 Z', x, 812, k)), _t('#d9392b', _at2('M 0 -44 L 13 2 L -13 2 Z', x, 812, k)), _t('#f4c531', ring(x, 812 - 44 * k, 4 * k))]
paint('ASTOY', 'Pixar Pier', 'N537AS', 'ASA', base=_SK, eng=_SK, wl=_SK, win='#0d3f70', text=dict(s='Alaska', c='#ffffff', big=1, i=1),
      body=[_t('#f4f8fb', _at2(_cl, x, y, k)) for x, y, k in ((1250, 782, .8), (1010, 770, .6))] + _tower(1160, 1.0) + _tower(1140, .7) + _tower(1350, 1.0) + _tower(1322, .75)
      + [_t('#f6e7c1', 'M 1186 822 C 1220 796 1280 796 1312 822 L 1308 850 L 1190 850 Z'), _t('#d9392b', 'M 1190 822 C 1222 800 1276 800 1308 822 L 1306 834 L 1192 834 Z')] + letters('PIXAR PIER', '#ffffff', .19, -3.2, .75, 'r', bold=.12)
      + [_t('#f0c83c', 'M 1386 842 L 1446 836 L 1452 862 L 1400 864 Z'), _t('#6b3a1c', 'M 1394 780 L 1434 774 L 1436 812 L 1428 818 L 1396 806 Z'), _t(_FL, 'M 1396 788 C 1404 780 1424 780 1428 790 L 1428 820 C 1424 836 1406 838 1400 824 Z'), _t(_FL, 'M 1372 826 L 1384 822 L 1404 842 L 1396 850 Z'),
         _t('#7d4720', 'M 1378 776 C 1396 786 1440 784 1474 768 C 1460 760 1444 764 1440 764 L 1432 750 L 1404 752 L 1400 768 Z'), _t('#2b1a10', ring(1407, 804, 2.6)), _t('#2b1a10', ring(1420, 803, 2.6)), _t('#a3322b', 'M 1405 820 C 1412 828 1420 826 1424 818 Z')] + _bz,
      fin=fin(_SK) + [_p('#f4f8fb', _at2(_cl, 950, 996, .75)), _p('#f4f8fb', _at2(_cl, 770, 1048, .7)), _p('#d8322e', 'M 938 858 C 944 836 1010 826 1018 842 C 1020 862 950 884 938 858 Z'),
      _p('#f6f3ea', 'M 912 880 L 924 874 L 926 920 L 940 930 L 936 962 L 890 960 L 900 930 Z'), _p('#f0c83c', 'M 880 950 L 930 958 L 916 986 L 868 974 Z'), _p('#b5472a', ring(958, 908, 25)), _p(_FL, ring(948, 918, 21)), _p('#2b1a10', ring(940, 916, 3.5)), _p('#2b1a10', ring(956, 916, 3.5)), _p('#a3322b', 'M 938 927 C 946 936 956 934 960 926 Z'),
      _p('#3a63b0', 'M 868 974 L 916 984 L 904 1000 L 876 994 Z'), _p('#f7f8fa', 'M 806 1068 L 836 1040 L 872 1016 L 884 990 L 906 996 L 900 1026 L 930 1036 L 934 1064 L 916 1068 L 906 1048 L 870 1046 L 836 1062 Z'), _p('#23262b', ring(850, 1040, 8)), _p('#23262b', ring(882, 1028, 8)), _p('#23262b', ring(918, 1046, 8)), _p('#d8322e', 'M 800 1074 L 930 1078 L 944 1096 L 806 1088 Z'), _p('#6b3fa0', 'M 806 1088 L 930 1092 L 910 1104 L 822 1100 Z')] + _buzz)
# Toontown: Goofy up the fin, Donald ahead of him, and the hills with the name.
_p = pin(((300, 722), (447, 722), (445, 493))); _t = back(447, 722, 138); _TS, _TG, _TD = '#63c6d6', '#58b431', '#2c7d34'
_hill = lambda x, y, k: _at2('M -40 40 C -40 10 -26 0 -14 6 C -8 -14 18 -14 22 4 C 40 0 48 20 44 40 Z', x, y, k)
paint('ASTOO', "Mickey's Toontown Express", 'N565AS', 'ASA', base=_TS, eng=_TS, wl=_TS, win='#1f5a55', text=dict(s='Alaska', c='#ffffff', big=1, i=1),
      body=[_t(_TG, 'M -210 880 L -200 800 C -190 770 -160 776 -150 750 C -130 722 -90 736 -80 700 L 600 700 L 600 880 Z'), _t('#f3cf2f', 'M -190 800 C -186 770 -160 764 -140 760 L -120 800 L -150 830 Z')]
      + [_t(_TD, _hill(x, y, k)) for x, y, k in ((-120, 840, 1.1), (-20, 850, 1), (90, 844, 1.2), (190, 830, 1.2))] + [_t('#f4f8fb', _at2(_cl, x, y, k)) for x, y, k in ((-560, 850, .9), (-300, 738, .7))]
      + letters('TOONTOWN', '#ffffff', .3, -3.0, .33, 'r', bold=.14) + [_t('#1f58b8', 'M 236 800 L 300 780 L 318 850 L 226 866 Z'), _t('#f6f7f8', 'M 262 742 C 270 724 300 728 302 752 C 304 778 296 792 280 792 C 262 790 258 764 262 742 Z'), _t('#f39a21', 'M 266 760 C 250 762 244 776 256 784 C 268 786 282 782 284 772 Z'),
      _t('#1f58b8', 'M 254 738 C 258 718 300 714 306 738 L 300 746 L 262 744 Z'), _t('#1c1c1e', ring(274, 754, 4)), _t('#f4f6f8', ring(212, 772, 13)), _t('#f4f6f8', ring(168, 786, 15)), _t('#e23a2a', 'M 344 880 L 350 770 C 356 730 380 712 404 716 L 446 730 L 452 860 Z'), _t('#f4f6f8', 'M 330 770 L 350 756 L 356 800 L 336 806 Z')],
      fin=fin(_TS) + [_p(_TG, 'M 280 740 L 330 690 C 350 640 372 640 384 610 C 400 590 420 640 440 600 C 460 570 480 600 500 590 L 480 760 Z'), _p('#f3cf2f', 'M 372 650 L 392 588 L 412 570 L 412 700 L 440 700 L 462 610 L 470 700 L 440 730 L 372 730 Z'), _p('#f7f8fa', 'M 408 562 L 434 556 L 434 706 L 408 706 Z'), _p('#dd2f2a', 'M 413 568 L 429 564 L 429 702 L 413 702 Z'),
      *[_p('#dd2f2a', ring(*v)) for v in ((452, 528, 8), (468, 530, 8), (460, 545, 9))], _p('#1c1c1e', 'M 360 650 C 372 634 404 634 412 656 C 440 668 448 680 446 710 L 440 716 C 436 690 424 682 410 684 L 396 700 L 366 690 Z'), _p('#f2c9a0', 'M 352 664 C 362 654 392 664 408 684 C 414 706 396 716 376 704 C 362 694 348 684 352 664 Z'), _p('#1c1c1e', ring(354, 654, 7)), _p('#ffffff', ring(378, 652, 7)), _p('#ffffff', ring(391, 656, 7)), _p('#1c1c1e', ring(377, 654, 2.5)), _p('#1c1c1e', ring(390, 658, 2.5)),
      _p('#3f8f35', 'M 380 640 L 386 616 L 410 622 L 410 648 Z'), _p('#a3322b', 'M 366 690 C 378 702 394 706 402 698 C 396 716 374 712 366 690 Z'), _p('#e23a2a', 'M 372 716 L 404 706 L 440 720 L 440 760 L 366 760 Z')])
# Tiana's Bayou Adventure: Tiana up the fin, her yellow jacket and lantern on the body.
_TB, _TT = '#0d3f4c', '#1f9aa0'; _ref = ((435, 1325), (600, 1325), (605, 1095)); _p, _t = pin(_ref), back(600, 1322, 118)
_face, _fb = both(_p, _t, ('#231a18', 'M 494 1262 C 510 1226 580 1206 604 1236 C 614 1270 600 1296 582 1312 L 512 1306 C 490 1296 484 1280 494 1262 Z'), ('#8d5330', 'M 496 1264 C 520 1240 552 1240 562 1256 C 572 1290 552 1318 534 1318 C 514 1316 496 1290 496 1264 Z'), ('#f2c230', 'M 440 1356 C 470 1316 510 1312 540 1322 C 570 1310 606 1316 630 1326 L 624 1350 L 590 1372 L 470 1404 Z'), ('#a32026', 'M 520 1322 L 552 1322 L 566 1352 L 536 1372 Z'))
paint('ASTIA', "Tiana's Bayou Adventure", 'N596AS', 'ASA', base=_TB, eng='#12586a', wl='#12586a', win='#04191f', text=dict(s='Alaska', c='#ffffff', big=1, i=1),
      body=[_t(_TT, _at2('M -60 30 C -50 6 -20 14 -10 0 C 10 -20 40 -8 60 4 C 80 0 96 16 90 30 Z', x, y, k)) for x, y, k in ((-330, 1350, .9), (-190, 1345, .8), (-20, 1340, 1), (120, 1336, .7), (-260, 1440, .9))]
      + [_t(_TT, 'M 376 1300 L 640 1300 L 640 1440 L 372 1450 C 366 1400 390 1360 376 1300 Z'), _t('#f3cf50', 'M 352 1354 L 388 1330 L 372 1370 L 384 1400 L 356 1390 Z'), _t('#f7e9b8', 'M 384 1444 L 402 1378 L 440 1372 L 462 1424 Z')] + _fb[2:] + [_t('#c77a26', 'M 386 1338 L 420 1330 L 424 1370 L 390 1376 Z'), _t('#ffe27a', 'M 392 1346 L 414 1340 L 418 1364 L 396 1368 Z')]
      + letters("TIANA'S", '#f3f7f4', .27, -2.95, .62, 'r', bold=.08) + letters('BAYOU ADVENTURE', '#f3f7f4', .235, -2.95, .88, 'r', bold=.08),
      fin=fin('#35a9bb') + [_p('#0f5260', 'M 400 1345 L 400 1240 C 520 1180 540 1170 560 1160 C 584 1150 600 1172 640 1160 L 640 1345 Z'), _p(_TT, 'M 100 1345 L 420 1270 L 500 1210 L 520 1300 L 640 1290 L 640 1345 Z'), _p('#f7f9f0', 'M 600 1130 C 588 1138 594 1154 608 1152 C 600 1148 596 1140 600 1130 Z')] + _face
      + [_p('#d4386a', 'M 508 1232 C 512 1204 550 1186 570 1204 L 566 1228 L 512 1248 Z'), _p('#fbf3e2', 'M 482 1262 C 500 1238 548 1214 584 1212 C 588 1220 580 1228 570 1232 C 540 1236 510 1252 492 1276 C 484 1276 480 1270 482 1262 Z'), _p('#ffffff', ring(512, 1282, 7)), _p('#ffffff', ring(545, 1272, 7)), _p('#1c1210', ring(513, 1283, 4)), _p('#1c1210', ring(546, 1273, 4)), _p('#ffffff', 'M 526 1302 C 536 1304 546 1298 550 1290 C 552 1302 536 1312 526 1302 Z')])
# West Coast Wonders: orcas along the back half, and one leaping up the fin.
_ODK, _OBL, _OBK, _OW = '#163f86', '#2aa3dc', '#10141d', '#f3f7fa'; _p = pin(((318, 738), (488, 738), (495, 460))); _t = back(488, 738, 132)
def _orca(x, y, k, flip=1):
    """Facing the nose: back, belly, eye patch, fin and fluke."""
    q = lambda c, d: _t(c, _at2(' '.join(v if v.isalpha() else v for v in d.split()), x, y, k))
    return [q(_OBK, 'M -70 14 C -60 -14 -24 -26 0 -22 L 14 -46 L 22 -18 C 46 -12 60 0 74 -4 L 96 -34 L 100 -8 L 118 8 L 84 12 C 60 26 20 30 -20 28 C -46 30 -66 28 -70 14 Z'), q(_OW, 'M -66 18 C -44 20 -30 14 -14 18 C 10 24 30 10 48 8 C 44 24 10 32 -20 29 C -44 31 -60 28 -66 18 Z'), q(_OW, 'M -48 -2 C -40 -10 -28 -8 -26 -2 C -32 2 -42 4 -48 -2 Z'), q(_OBK, 'M -22 18 L -2 20 L 2 48 C -12 44 -20 32 -22 18 Z')]
paint('ASORC', 'West Coast Wonders', 'N932AK', 'ASA', base=_ODK, eng=_ODK, wl='#2f8fd0', win='#0a1f45', text=dict(s='Alaska', c='#ffffff', big=1, i=1),
      body=[_t(_OBL, 'M -330 880 C -300 800 -250 756 -180 752 C -90 748 -40 770 40 764 C 110 758 170 770 230 806 C 300 840 400 830 520 780 L 520 880 Z'), _t('#7fd3f0', 'M -255 822 C -200 764 -120 770 -80 790 C -130 786 -180 796 -240 822 Z')] + _orca(-60, 806, 1.0) + _orca(110, 832, .7) + _orca(258, 812, .95),
      fin=fin('#1f7a4d') + [_p('#0f4f3a', 'M 440 540 L 456 500 L 470 540 L 484 508 L 500 560 L 540 520 L 540 620 L 420 640 L 410 580 Z'), _p('#1f4f8e', 'M 40 760 L 200 700 L 330 660 L 400 596 L 420 640 L 470 640 L 540 610 L 540 760 Z'), _p('#2f74b8', 'M 440 690 L 540 670 L 540 760 L 420 760 Z'), _p('#bfe0f2', 'M 346 720 C 340 690 352 664 366 652 L 374 676 L 388 650 L 396 690 L 384 740 L 352 740 Z'),
      _p(_OBK, 'M 392 744 C 384 690 404 630 452 590 C 470 630 466 690 436 744 Z M 398 660 L 372 640 L 396 636 Z'), _p(_OW, 'M 452 594 C 468 640 462 690 440 738 C 430 716 440 690 440 668 C 440 640 444 614 452 594 Z'), _p(_OW, 'M 428 634 C 436 622 442 620 444 630 C 440 642 432 648 428 634 Z')])
# The two universities: the fin's color comes down around the tail behind a pair of stripes.
def _edge(a): return ['f', f('M', a, -1, 'L', a, 2, 'L3 2 L3 -1 Z')]
def _around(a, c): return ['r', f('M', a, '-.2 C', a - .1, .25, a - .45, .7, a - .95, '1.2 L2 1.2 L2 -.2 Z'), c]
def _school(code, name, tail, base, edge, aft, words, ink, rim, mark, win):
    paint(code, name, tail, 'ASA', base=base, eng=base, wl=base, win=win, text=dict(s='Alaska', c='#ffffff', big=1, i=1, x=-.15),
          body=[_around(-1.42, '#f6f6f8'), _around(-1.32, edge), _around(-1.2, aft)] + [['r', '=' + words, c, .56, -3.35, .62, b, .12, 0] for c, b in ((rim, .2), (ink, .08))[rim == '#fffffe':]],
          fin=fin(base) + [[*_edge(-.1), '#f6f6f8'], [*_edge(.0), edge], [*_edge(.1), aft]] + mark)
_school('ASUW', 'Washington Huskies', 'N662QX', '#472a8c', '#472a8c', '#e8b13a', 'GO DAWGS!', '#e2b04a', '#f8f6f2', letters('W', '#472a8c', .4, .02, .2, bold=.16), '#1f0f4a')
_p = pin(((1290, 335), (1035, 345), (1040, 38)))
_school('ASWSU', 'Washington State Cougars', 'N661QX', '#a81f35', '#a81f35', '#3f454c', 'GO COUGS', '#ffffff', '#fffffe', [_p('#f4f5f7', 'M 1030 294 L 1046 264 L 1066 238 L 1096 222 L 1112 208 L 1122 222 L 1156 232 L 1130 242 C 1112 246 1108 264 1114 284 C 1120 302 1134 302 1142 262 C 1156 290 1144 318 1120 316 L 1108 338 L 1062 332 L 1038 320 L 1046 302 Z'),
      _p('#3f454c', 'M 1060 252 L 1070 246 L 1082 272 L 1086 306 L 1068 280 Z'), _p('#3f454c', 'M 1094 242 L 1120 230 L 1106 250 Z'), _p('#3f454c', 'M 1090 262 L 1098 262 L 1104 312 L 1096 322 Z')], '#4f0c18')
_MO, _MD = '#6d4a35', '#3b271c'; _t = back(15, 0, 100)
paint('ASSEA', 'Seattle Mariners', 'N710AL', 'ASA', eng='#eef2f5', text=dict(s='Alaska', c='#01426a', big=1, i=1, x=-.1),
      body=A['ASA']['body'] + [['r', '=MARINERS', c, .54, x, .6, b, .0, 0] for c, x, b in (('#0c2c56', -3.42, .16), ('#2f8f8f', -3.45, .02))]
      + [_t(_MD, 'M -566 4 C -560 20 -540 26 -526 22 L -494 22 C -478 26 -462 18 -458 2 L -470 12 L -474 2 L -482 14 L -540 14 L -548 2 L -552 12 Z'), _t(_MO, 'M -530 20 C -520 8 -500 8 -492 20 L -494 44 C -486 58 -494 74 -512 74 C -530 74 -536 58 -528 44 Z'), _t(_MO, 'M -534 24 L -550 32 L -530 34 Z M -488 24 L -472 32 L -492 34 Z'), _t('#ffffff', ring(-518, 32, 4)), _t('#ffffff', ring(-504, 32, 4)), _t('#111111', ring(-518, 33, 2)), _t('#111111', ring(-504, 33, 2)), _t(_MD, ring(-518, 58, 2.6)), _t(_MD, ring(-504, 58, 2.6))])
# BlueUnity, for JetBlue's 25 years: its crews, up the fin and along the back.
_ref = ((245, 365), (485, 365), (462, 32)); _p, _t = pin(_ref), back(485, 362, 190); _DK, _RB = '#2b1a1e', '#1f3fa8'
def _crew(q, x, y, k, skin, hair, shirt, style='M -26 4 C -32 -34 26 -42 30 -6 L 24 6 L 16 -14 L -14 -14 L -18 8 Z', *more):
    return [q(shirt, _at2('M -44 140 L -44 86 C -44 54 -30 42 -10 38 L 12 38 C 32 42 44 56 44 86 L 44 140 Z', x, y, k)), q(skin, _at2('M -18 -16 L 18 -16 L 18 14 C 16 28 10 30 8 34 L 8 46 L -8 46 L -8 34 C -14 30 -18 24 -18 10 Z', x, y, k)), q(hair, _at2(style, x, y, k))] + [q(c, _at2(d, x, y, k)) for c, d in more]
_curl = 'M -20 14 C -44 16 -46 -12 -32 -18 C -34 -40 -6 -44 0 -36 C 16 -46 36 -30 28 -8 L 20 -2 L 14 -14 L -12 -12 Z'; _long = 'M -26 -4 C -28 -40 30 -44 34 -6 L 34 44 L 18 44 L 16 -14 L -18 -10 Z'; _bald = 'M -16 10 L 16 10 C 16 30 8 34 0 34 C -10 34 -16 26 -16 10 Z'
paint('JB25', 'BlueUnity', 'N970JB', 'JBU', base='#58c8e6', eng='#1f3fc0', wl='#1f3fc0', win='#175a78', text=dict(s='jetBlue', c='#1c3fae', big=1),
      body=_crew(_t, 25, 448, 1.15, '#f3cf9c', '#f2981f', '#f6d9a0') + _crew(_t, 135, 452, 1.15, '#7a3a2c', '#c9ccd4', '#e9eef2', 'M -26 -4 C -28 -40 30 -44 30 -6 L 18 -14 L -18 -12 Z', ('#8d9099', _bald)) + _crew(_t, 240, 440, 1.25, '#4a2320', _DK, '#22307c', _long) + _crew(_t, 340, 420, 1.3, '#ef7d5a', '#6a2a24', '#c6dd7a')
      + [_t(_RB, 'M 330 500 C 340 440 372 372 420 340 L 640 340 L 640 480 L 330 520 Z'), _t('#f2981f', 'M 456 340 L 520 340 L 530 420 L 480 430 Z'), _t('#ffffff', 'M 476 340 L 486 340 L 498 426 L 488 428 Z')],
      fin=fin('#58c8e6') + _crew(_p, 492, 96, 1.05, '#ef7d5a', _DK, _RB, _long, ('#f4f6f8', 'M -10 62 L 4 62 L 4 82 L -10 82 Z')) + _crew(_p, 425, 186, .95, '#5a2b24', _DK, '#e9eef2', _curl, (_RB, 'M -14 -2 L 26 -6 L 26 8 L -12 10 Z'), (_RB, 'M -4 44 L 6 44 L 8 92 L -8 92 Z'))
      + _crew(_p, 462, 280, .95, '#f7b27a', '#f7b27a', '#f2981f', 'M -18 -10 C -14 -32 14 -32 18 -10 Z', (_DK, _bald), (_RB, 'M -10 44 L 0 60 L 10 44 L 14 92 L -14 92 Z')) + _crew(_p, 376, 308, 1.05, '#f8d9a4', _DK, _RB, _curl))
# Delta's second Team USA plane, and the Braves' badge on the nose of the other.
paint('DLUS2', 'Team USA', 'N411DX', 'DAL',
      body=sweep('#cfeaf7', 'M-9.6 1.2 C-8 .9 -6.9 .5 -6.2 -.2 L-4.9 -.2 C-5.5 .5 -6.4 1 -7.4 1.2 Z') + sweep('#4aa7de', 'M-10 1.2 C-8.4 .92 -7.3 .55 -6.6 -.2 L-5.9 -.2 C-6.6 .6 -7.6 1.05 -8.6 1.2 Z') + sweep('#0b2a5b', 'M-8.2 1.2 C-7.4 1.02 -6.8 .94 -6 .94 L-2.9 .94 L-2.9 1.2 Z') + sweep('#d5202f', 'M-6.6 .96 C-5 .84 -3 .8 -1.9 .52 C-1.3 .4 -.7 .3 -.3 .24 L-.8 .7 L-2.6 1.2 L-6 1.2 Z')
      + letters('TEAM USA', '#0b2a5b', .86, -4.75, .76, 'r', bold=.09) + sweep('#d5202f', 'M-1.75 .28 L-1.35 .14 L-1.35 .19 L-1.75 .33 Z M-1.75 .4 L-1.35 .26 L-1.35 .31 L-1.75 .45 Z') + [o for o in A['DAL']['body'] if o[0] == 't'])
def _sq(d):
    """The badge is drawn in hundredths of the body's height, and a 737-800 is about ten and a half heights long."""
    o, e = [], 0
    for v in d.split():
        if v.isalpha(): o.append(v)
        else: o.append('%.4f' % (.072 + float(v) / 1050) if e % 2 == 0 else '%.3f' % (.62 + float(v) / 100)); e += 1
    return ' '.join(o)
paint('DLATL', 'Braves World Champions', 'N3746H', 'DAL', body=A['DAL']['body'] + [['b', _sq(d), c] for c, d in (('#12265a', 'M -17 -14 L 0 -22 L 17 -14 L 17 12 L 0 24 L -17 12 Z'), ('#d0243a', 'M -16 -17 L 16 -17 L 16 -7 L -16 -7 Z M -18 9 L -8 9 L -8 17 L -18 17 Z M 8 9 L 18 9 L 18 17 L 8 17 Z'), ('#12265a', 'M -30 -7 L 30 -7 L 30 9 L -30 9 Z'), ('#f6f7f9', 'M -27 -4 L 27 -4 L 27 6 L -27 6 Z'), ('#12265a', 'M -20 -4 L -18 -4 L -18 6 L -20 6 Z M -12 -4 L -10 -4 L -10 6 L -12 6 Z M -4 -4 L -2 -4 L -2 6 L -4 6 Z M 4 -4 L 6 -4 L 6 6 L 4 6 Z M 12 -4 L 14 -4 L 14 6 L 12 6 Z M 20 -4 L 22 -4 L 22 6 L 20 6 Z'))])
# Blueprint II: the airplane drawn on itself in thin white lines, seats and all.
_ln = lambda d, w=.012, c='#cfe0fb': ['r', ' '.join('%.3f' % float(v) if not v.isalpha() else v for v in d.split()), c, w]
def _seats(x0, n, y, k=.1):
    return ' '.join('M %.3f %.3f L %.3f %.3f L %.3f %.3f L %.3f %.3f' % (x + .02, y - k, x + .05, y, x + .05 + k * .7, y, x + .05 + k * .5, y + k * .6) for x in (x0 + i * .22 for i in range(n)))
paint('JBBP2', 'Blueprint II', 'N3308J', 'JBU', base='#1746b0', eng='#1746b0', wl='#1746b0', win='#e4edfb', text=dict(s='jetBlue', c='#ffffff', big=1),
      body=[_ln('M -9 .2 L -.4 .2 M -9 .66 L -.6 .66 M -9 .86 L -1.6 .86'), _ln(' '.join('M %.2f -.05 L %.2f .2' % (x, x) for x in (-7.2 + i * .6 for i in range(11)))), _ln(_seats(-5.4, 21, .54), .016), _ln(' '.join('M %.2f .7 L %.2f .7 L %.2f .84 L %.2f .84 Z' % (x, x + .3, x + .3, x) for x in (-4.6 + i * .42 for i in range(8))), .014),
            _ln('M -8.3 .5 L -7.9 .3 L -7.9 .8 M -8.5 .62 L -8.1 .62 M -.9 .1 L -.3 .5 M -1.2 .66 L -.5 .3 M -.4 .1 L -.4 .5'), _ln('M -4.3 .05 L -4.1 .05 L -4.1 .16 L -4.3 .16 Z M -2.5 .04 L -2.3 .04 L -2.3 .16 L -2.5 .16 Z', .02, '#ef8f6a'), _ln('M -3.7 .05 L -3.55 .05 L -3.55 .16 L -3.7 .16 Z M -1.8 .05 L -1.6 .05 L -1.6 .16 L -1.8 .16 Z', .02, '#f3c4d0')],
      fin=fin('#1746b0') + [['f', 'M .08 -1 L .08 2 M .62 -1 L .62 2 M .7 -1 L .7 2', '#cfe0fb', .012], ['f', 'M .08 .25 L .62 .25 M .08 .5 L .62 .5 M .08 .75 L .62 .75 M .08 .25 L .62 .5 M .08 .5 L .62 .75', '#8fb0ea', .01]])
# American's hundredth year: the DC-3's paint on a 777.
_LB = '#cf3227'
paint('AAFLG', 'Flagship', 'N735AT', 'AAL', base='#dfe3e6', eng='#e3e6e9', wl='#e3e6e9', win='#2a3038', text=dict(s='Flagship', c='#262c33', size=.26, i=1, x=3.1),
      body=[['b', 'M .0 .2 C .03 .2 .038 .5 .03 1.2 L -.1 1.2 L -.1 .2 Z', _LB], ['b', 'M .0 .555 L .098 .555 L .094 .635 L .112 .555 L .19 .555 L .182 .635 L .2 .555 L 1 .5 L 1 .53 L .204 .59 L .176 .72 L .184 .59 L .118 .59 L .088 .72 L .094 .59 L 0 .59 Z', _LB],
            ['r', circle(.27, -2.35, .5), '#262c4a'], ['r', circle(.225, -2.35, .5), '#e8ebee'], ['r', 'M -2.35 .34 C -2.28 .3 -2.24 .36 -2.26 .42 L -2.16 .36 L -2.18 .62 L -2.27 .58 L -2.3 .7 L -2.4 .7 L -2.43 .58 L -2.52 .62 L -2.54 .36 L -2.44 .42 C -2.46 .36 -2.42 .32 -2.35 .34 Z', '#262c4a'], ['r', 'M -2.54 .5 L -2.44 .46 L -2.47 .66 Z M -2.16 .5 L -2.26 .46 L -2.23 .66 Z', _LB]]
      + letters('AMERICAN', '#262c33', .15, -2.35, .18, 'r', bold=.08) + letters('AMERICAN AIRLINES', '#262c33', .12, -9.35, .42, 'r', bold=.06),
      fin=fin('#dfe3e6') + [['f', 'M -3 -3 L -.06 -3 L -.06 .02 L .06 .1 L .06 3 L -3 3 Z', '#dfe3e6'], ['f', 'M .03 .06 L .2 .06 L .42 .98 L .06 .98 Z', _LB]])
# Allegiant for America's 250 years: the usual sun, with flag stripes sweeping up behind the wing.
_al = lambda a, b, c: ['r', f('M', -5.55 + a, '-.2 C', -4.9 + a, .35, -4.2 + a, .62 + a, -3, .66 + a, 'C -1.8', .66 + a, -.9, .42 + a, -.2, .06 + a, 'L', -.2, .06 + b, 'C -.9', .42 + b, -1.8, .66 + b, -3, .66 + b, 'C', -4.2 + b, .62 + b, -4.9 + b, .35, -5.55 + b, '-.2 Z'), c]
paint('AA250', 'America 250', 'N256NV', 'AAY', eng='#1455b8',
      body=[['r', 'M -5.4 -.2 C -4.8 .35 -4.2 .62 -3 .66 C -1.8 .66 -.9 .42 -.2 .06 L 2 -.2 Z', '#1a6cc4'], ['r', 'M -4.6 1.2 C -3 1.1 -1.2 .9 -.2 .2 L 2 .2 L 2 1.2 Z', '#1a6cc4'], _al(.0, .1, '#f4f5f6'), _al(.1, .2, '#cf2a30'), _al(.2, .29, '#f4f5f6'), _al(.29, .37, '#cf2a30'), _al(.37, .42, '#f4f5f6')]
      + letters('AMERICA', '#f4f6f8', .27, -3.0, .34, 'r', bold=.04) + letters('SINCE 1776', '#f4f6f8', .15, -3.0, .54, 'r', bold=.04))
# Southwest as it was: Desert Gold from 1971, Canyon Blue from 2001.
def _swold(code, name, tails, top, win, word):
    r, o, w = '#dc2323', '#ee6a1f', '#f3ead2'; e = lambda a, c: ['f', f('M', .36 + a, '-1 L', .36 + a, '2 L4 2 L4 -1 Z'), c]
    paint(code, name, tails, 'SWA', base=top, eng=top, wl=r, win=win, text=None,
          body=[['b', 'M-.02 .56 C.02 .6 .04 .63 .1 .64 L.68 .64 C.76 .63 .8 .5 .84 .2 L.87 -.2 L1.2 -.2 L1.2 1.2 L-.02 1.2 Z', w], ['b', 'M-.02 .6 C.02 .64 .04 .67 .1 .68 L.69 .68 C.775 .67 .81 .5 .85 .2 L.88 -.2 L1.2 -.2 L1.2 1.2 L-.02 1.2 Z', r], ['b', 'M.8 1.2 C.86 .9 .9 .5 .94 -.2 L1.2 -.2 L1.2 1.2 Z', w], ['b', 'M.807 1.2 C.867 .9 .907 .5 .947 -.2 L1.2 -.2 L1.2 1.2 Z', o]],
          fin=fin(top) + [e(.0, w), e(.025, r), e(.36, w), e(.385, o)] + letters('SOUTHWEST', word, .15, -.13, .1, bold=.08, turn=-.93))
_swold('SWGLD', 'Desert Gold', 'N871HK N711HK', '#c69a3e', '#4a3412', '#f6efdc')
_swold('SWCYN', 'Canyon Blue', 'N872CB N714CB', '#3a4fc4', '#121a4a', '#e9b93c')
# Allegiant's two Las Vegas teams: a dark sun, and the team's shield behind the wing.
def _vegas(code, name, tail, base, dark, sun, stripes, shield, **k):
    paint(code, name, tail, 'AAY', base=base, eng=dark, wl=dark, body=[['b', f('M', .47 + a, '-.2 C', .53 + a, .1, .57 + a, .7, .66 + a, '1.2 L1.2 1.2 L1.2 -.2 Z'), c] for a, c in stripes] + shield, fin=fin(dark) + [[*A['AAY']['fin'][1][:2], sun]], **k)
_t = back(0, 0, 100); _VG, _VK = '#b8975a', '#2c3238'
_vegas('AAVGK', 'Vegas Golden Knights', 'N302NV', '#f4f6f8', _VK, '#ffb81c>#f0561f', ((.0, '#ffc21c'), (.02, '#f0661f'), (.04, '#f4f6f8'), (.085, '#b8975a'), (.115, _VK)),
       [_t(_VG, 'M -262 16 L -230 24 L -198 16 L -196 60 C -200 76 -216 84 -230 90 C -244 84 -260 76 -264 60 Z'), _t(_VK, 'M -256 24 L -230 31 L -204 24 L -203 58 C -206 70 -220 78 -230 82 C -240 78 -254 70 -257 58 Z'), _t(_VG, 'M -251 32 C -240 34 -236 36 -230 42 C -224 36 -220 34 -209 32 L -209 58 L -218 66 L -219 46 L -230 74 L -241 46 L -242 66 L -251 58 Z')])
_vegas('AARAI', 'Las Vegas Raiders', 'N328NV', '#b4bbc1', '#101215', '#f4f6f7>#a9b0b6', ((.0, '#f1f3f5'), (.085, '#101215')),
       [_t('#f1f3f5', 'M -266 14 L -230 6 L -194 14 C -190 50 -200 78 -230 94 C -260 78 -270 50 -266 14 Z'), _t('#101215', 'M -261 18 L -230 11 L -199 18 C -196 50 -205 73 -230 88 C -255 73 -264 50 -261 18 Z'), _t('#aab1b7', 'M -246 50 C -246 28 -214 28 -214 50 L -218 54 L -242 54 Z'), _t('#f1f3f5', 'M -242 52 L -218 52 C -217 68 -222 78 -230 80 C -238 78 -243 68 -242 52 Z'), _t('#101215', 'M -240 56 L -232 56 L -234 62 L -239 61 Z M -226 57 L -221 57 L -222 60 Z M -234 71 L -226 71 L -227 73 L -233 73 Z'), _t('#f1f3f5', 'M -256 40 L -250 36 L -238 80 L -242 82 Z M -204 40 L -210 36 L -222 80 L -218 82 Z')] + letters('RAIDERS', '#f1f3f5', .105, -2.3, .27, 'r', bold=.1),
       text=dict(s='allegiant', c='#15181c', big=1, size=.5))
paint('SCOLD', '1994 retro', 'N826SY', 'SCX', base='#f5f6f7', eng='#eef0f2', wl='#eef0f2', win='#3a2a2a', text=dict(s='Sun Country', c='#df3a2c', big=1, size=.46, i=1),
      body=[['b', 'M-.02 .5 C.04 .62 .1 .66 .2 .66 L.62 .6 C.74 .56 .86 .4 1.02 .26 L1.02 .5 C.9 .8 .75 .84 .6 .8 L.2 .78 C.12 .78 .06 .84 -.02 .9 Z', '#f08a24'], ['b', 'M-.02 .56 C.04 .68 .1 .7 .2 .7 L.62 .66 C.74 .6 .8 .1 .86 -.1 L1.02 -.1 L1.02 .62 C.9 .84 .75 .86 .6 .84 L.2 .8 C.12 .8 .06 .9 -.02 1 Z', '#e2392d']],
      fin=[[o[0], o[1], {'#1b3278': '#f5f6f7'}.get(o[2], '#e2392d'), *o[3:]] for o in A['SCX']['fin']])
A['JBU'].update({k: A['JBU3'][k] for k in ('base', 'body', 'fin', 'eng', 'wl', 'win', 'text')})  # What the airline paints most.

# ---- Southwest's states: white, blue or painted over with the flag, and the fin in the airline's colors with its name.
SW, SWR, SWY = '#2a45a8', '#d5152e', '#f9b21b'
_tp = pin(((732, 1610), (889, 1610), (905, 1412)))  # From a photo of N8620H.
_up = lambda c, a, m, b: _tp(c, "M 735 %d L 765 %d Q 850 %d 940 %d L 1100 %d L 1100 1300 L 700 1300 L 700 1500 Z" % (a + 20, a, m, b, b - 60))
_tops = lambda front, middle, line: [_up(line, 1590, 1566, 1494), _up(middle, 1583, 1557, 1484), _up(line, 1579, 1546, 1424), _up(front, 1573, 1538, 1414)]
SWFIN = fin(SW) + _tops(SWY, SWR, '#e6eaef') + letters('Southwest', '#ffffff', .12, -.215, .405)
def state(code, name, tail, **k): paint(code, name, tail, 'SWA', **{**dict(base='#f7f9fb', text=None, eng=W, wl='#cfd6dd', win='#263442', fin=SWFIN), **k})
def soft(points, x=0, y=0, k=1.0, ky=None):
    """A rounded outline through these points."""
    p = [(x + a * k, y + b * (ky or k)) for a, b in zip(points[::2], points[1::2])]; m = [((a + c) / 2, (b + d) / 2) for (a, b), (c, d) in zip(p, p[1:] + p[:1])]
    return f('M', *m[-1]) + ' ' + ' '.join(f('Q', *q, *n) for q, n in zip(p, m)) + ' Z'
_bear = lambda *v: soft(v, .255, .0, .1, .98)
BEAR = _bear(-.02, .4, .06, .3, .2, .26, .27, .1, .36, .06, .42, .17, .55, .12, .75, .0, 1.0, .02, 1.3, .1, 1.7, .06, 2.0, .12, 2.2, .3, 2.26, .52, 2.16, .7, 2.3, .93, 2.24, 1.02, 1.95, 1.02, 2.0, .88, 1.86, .7, 1.8, .74, 1.8, .9, 1.7, 1.02, 1.48, 1.02, 1.56, .88, 1.58, .62, 1.2, .72, 1.02, .66, 1.04, .9, .96, 1.02, .7, 1.02, .78, .9, .74, .62, .62, .6, .5, .88, .4, .99, .18, .97, .32, .84, .42, .56, .34, .5, .2, .56, .02, .54)
FUR = ' '.join(_bear(a, b, a + .22, b - .05, a + .3, b + .05, a + .16, b + .3, a + .08, b + .28, a + .1, b + .1) for a, b in ((.62, .16), (.92, .2), (1.22, .24), (1.52, .22), (1.82, .28), (.78, .5), (1.1, .46), (1.72, .56), (1.98, .56)))
state('SWCA', 'California One', 'N8653A', eng='#1f8a4c',
      body=[['b', "M.5 1.2 C.56 .8 .62 .66 .74 .6 L1.1 .58 L1.1 1.2 Z", '#d3202e'], ['b', "M.24 .92 C.34 .8 .46 .86 .58 .74 L.56 .86 C.46 1 .34 .94 .24 1.06 Z", '#1f8a4c'], ['b', BEAR, '#d98a1e'],
            ['b', FUR, '#8f3f14'], ['b', _bear(-.03, .37, .06, .36, .07, .45, -.02, .46), '#3a2415']] + [['t', star('#d3202e', .3, .1, .42)[0][1].replace('  ', ' '), '#d3202e']])
state('SWFL', 'Florida One', 'N9019R', eng='#2f7a55',
      body=[['b', "M.19 -.2 L.56 -.2 L.56 .0 L.45 .5 L.5 1.2 L.24 1.2 L.22 .5 Z", '#c9202c'], ['b', "M.235 -.2 L.525 -.2 C.54 .3 .53 .8 .51 1.2 L.25 1.2 C.225 .8 .22 .3 .235 -.2 Z", '#e08f1f'],
            ['b', "M.27 -.2 L.49 -.2 C.5 .3 .5 .8 .48 1.2 L.285 1.2 C.262 .8 .262 .3 .27 -.2 Z", '#ffe9a6'], ['b', "M.265 .72 L.5 .72 L.48 1.2 L.285 1.2 Z", '#2f8fb0'], ['b', "M.27 .6 C.32 .54 .36 .7 .4 .72 L.268 .74 Z", '#3c9a4c'],
            ['b', "M.375 .4 L.35 -.2 L.37 -.2 Z M.38 .4 L.375 -.2 L.39 -.2 Z M.385 .4 L.405 -.2 L.42 -.2 Z M.37 .42 L.32 .0 L.31 .1 Z M.39 .42 L.45 .0 L.46 .1 Z", '#f6b73c'],
            ['b', "M.303 .98 L.307 .55 L.3 .4 L.306 .22 L.315 .2 L.322 .36 L.33 .56 L.334 .98 Z", '#2f55b8'], ['b', "M.298 .42 L.306 .22 L.318 .22 L.326 .44 L.322 .56 L.306 .56 Z", '#c64a1f'], ['b', "M.306 .08 L.317 .08 L.318 .2 L.305 .2 Z", '#8a4a2a'],
            ['b', "M.347 .75 L.35 .2 L.354 .2 L.356 .75 Z", '#7a4a22'], ['b', "M.352 .24 L.33 .14 L.345 .1 L.352 .16 L.36 .08 L.375 .16 L.357 .18 L.37 .3 Z", '#2f8a44'], ['b', "M.42 .66 L.47 .66 L.462 .76 L.428 .76 Z M.44 .66 L.44 .4 L.447 .4 L.447 .66 Z M.449 .62 L.449 .42 L.466 .6 Z", '#3a3f48']])

_b = lambda c, *p: ['b', f(*p), c]
_bs = lambda c, x, y, r, tall=9.6: ['b', f("M", " L".join('%.4f %.3f' % (x + v / tall, y + w) for v, w in zip(*[iter(map(float, re.findall(r'-?[\d.]+', star(c, r)[0][1])))] * 2)), "Z"), c]
def stars(c, spots, r, tall=9.6): return [['b', ' '.join(_bs(c, x, y, r, tall)[1] for x, y in spots), c]]
state('SWAZ', 'Arizona One', 'N955WN', base='#d5152e', eng='#d5152e', win='#2a1a2a',
      body=[_b(SWY, "M.12 .3 L.3 -.1 L.36 -.1 L.2 .42 L.42 -.1 L.5 -.1 L.22 .5 L.55 .1 L.6 .16 L.22 .58 Z"),
            _b(SW, "M-.1 -.1 L.13 -.1 C.15 .1 .15 .3 .18 .5 C.26 .56 .33 .55 .39 .72 L.4 1.2 L-.1 1.2 Z"), _b(SWY, "M.56 1.2 L.6 .55 C.66 .38 .72 .4 .8 .62 C.84 .74 .88 .8 .93 .86 L.8 1.2 Z"), _bs('#c4622a', .2, .42, .4)])
_or, _wh = '#cf1f2b', '#f6f7f8'
state('SWMD', 'Maryland One', 'N214WN', base='#16171b',
      body=[_b(_wh, "M-.1 -.1 L.47 -.1 L.43 1.2 L-.1 1.2 Z"), _b(_or, "M-.1 .5 L.17 .5 L.17 1.2 L-.1 1.2 Z"), _b(_or, "M.27 -.1 L.375 -.1 L.375 .5 L.27 .5 Z"),
            _b(_or, "M.105 .3 L.17 .3 L.17 .56 L.105 .56 Z M.185 .08 L.262 .08 L.262 .2 L.185 .2 Z M.185 .46 L.262 .46 L.262 .56 L.185 .56 Z M.2 -.1 L.245 -.1 L.245 .98 L.2 .98 Z"),
            _b(_wh, "M.17 .5 L.275 .5 L.275 .74 L.17 .74 Z M.275 .2 L.36 .2 L.36 .32 L.275 .32 Z M.305 .1 L.33 .1 L.33 .44 L.305 .44 Z"), _b(_or, "M.29 .56 L.35 .56 L.35 .72 L.29 .72 Z M.305 .48 L.335 .48 L.335 .84 L.305 .84 Z"),
            _b('#e3a02f', "M.375 -.1 L.48 -.1 L.44 1.2 L.375 1.2 Z")] +
           [_b('#e3a02f', "M", a, -.1, "C", a + .05, .3, a + .1, .6, a + .2, 1.1, "L", a + .28, 1.1, "C", a + .17, .6, a + .11, .3, a + .08, -.1, "Z") for a in (.34, .5, .66, .82)])
state('SWMO', 'Missouri One', 'N280WN', eng='#d5152e',
      body=[_b('#c8202c', "M-.1 -.1 L.2 -.1 C.2 .2 .18 .36 .12 .4 L-.1 .5 Z"), _b(SW, "M-.1 .8 C.05 .88 .12 .94 .2 .94 L.2 1.2 L-.1 1.2 Z"), _b('#23397f', "M.2 -.1 L.52 -.1 L.52 1.2 L.2 1.2 Z"), _b(_wh, "M.24 -.1 L.48 -.1 L.48 1.2 L.24 1.2 Z"),
            _b('#c8202c', "M.2 .88 L1.1 .7 L1.1 1.3 L.2 1.3 Z")] + [_bs(_wh, x, y, .11) for x in (.22, .5) for y in (.16, .45, .74)] +
           [_b('#4b3120', soft([.247, .5, .252, .22, .272, .0, .298, -.02, .318, .12, .312, .3, .335, .4, .345, .62, .335, 1.02, .255, 1.02])), _b('#4b3120', soft([.473, .5, .468, .22, .448, .0, .422, -.02, .402, .12, .408, .3, .385, .4, .375, .62, .385, 1.02, .465, 1.02])),
            _b('#e8e1cf', "M.322 -.1 L.398 -.1 L.39 .16 L.36 .26 L.33 .16 Z"), _b('#4c8a57', "M.335 -.1 L.385 -.1 L.38 .1 L.36 .17 L.34 .1 Z"), _b('#d9a52e', soft([.36, .22, .4, .3, .418, .58, .4, .86, .36, .95, .32, .86, .302, .58, .32, .3])),
            _b('#2b63ae', "M.357 .33 L.357 .84 C.335 .82 .316 .72 .316 .58 C.316 .44 .335 .35 .357 .33 Z"), _b('#c8202c', "M.363 .33 C.385 .35 .404 .44 .404 .58 C.404 .72 .385 .82 .363 .84 Z")])
_nv = '#1f49a3'
state('SWNV', 'Nevada One', 'N8646B', base=_nv, eng=_nv, win='#10193a',
      body=[_bs('#e6ebf3', .285, .3, .3)] +
           [_b('#4fa05a', "M.2 .02 C.185 .3 .19 .62 .235 .86 C.27 1 .31 .98 .345 .82 L.34 .78 C.31 .9 .275 .92 .243 .8 C.2 .6 .197 .3 .206 .04 Z")] +
           [_b(c, soft([x - .013, y, x, y - .1, x + .013, y, x, y + .1])) for x, y, c in ((.19, .1, '#4fa05a'), (.207, .22, '#e2c437'), (.186, .34, '#4fa05a'), (.206, .48, '#4fa05a'), (.194, .6, '#e2c437'), (.225, .7, '#4fa05a'), (.222, .86, '#4fa05a'), (.26, .84, '#e2c437'), (.29, .97, '#4fa05a'), (.31, .82, '#4fa05a'), (.34, .88, '#e2c437'))] +
           [_b('#f0bb2c', "M.34 -.1 C.37 .1 .385 .25 .4 .5 L.44 .62 L.43 .4 C.41 .2 .4 .1 .385 -.1 Z")])

# ---- American's planes in the colors of the airlines it grew out of. Its own mark stays, small, above the windows.
INK, AAR, AAB = '#3d5a6c', '#c8202f', '#1b2f6b'
SMALL = dict(s='American', c=INK, size=.27, x=.26)
_mark = [['t', "M.24 .1 L.33 .1 C.31 .16 .28 .19 .25 .21 L.15 .21 C.19 .18 .22 .14 .24 .1 Z", '#1f7fc4'], ['t', "M.13 .22 C.2 .24 .2 .3 .17 .33 L.1 .36 L.0 .36 C.03 .3 .07 .25 .13 .22 Z", '#d9202a']]
# Allegiant's SpongeBob, Make-A-Wish and Visit Florida, each behind the wing of its usual paint.
_AB = '#1455b8'; _bend = lambda a, c: ['b', f('M', .43 + a, '-.2 C', .53 + a, .1, .58 + a, .7, .66 + a, '1.2 L1.2 1.2 L1.2 -.2 Z'), c]
paint('AASPB', 'SpongeBob', 'N207NV', 'AAY', eng=_AB, wl='#f0661f',
      body=[_bend(-.02, '#ffe23a'), _bend(.045, '#1c2f9c'), ['r', 'M -4.9 -.2 C -4.3 .1 -3.9 .3 -3.3 .28 L -3.6 -.2 Z', '#2fa6e0'], ['r', 'M -4.4 1.2 C -4 .7 -3.3 .5 -2.6 .62 C -2 .72 -1.7 .8 -1.2 .72 C -1.7 1 -2.4 1.1 -3 1.2 Z', '#1f9a48'], ['r', 'M -3.6 1.2 C -3.2 .86 -2.7 .78 -2 .84 L -2.6 1.2 Z', '#12622f'],
            ['r', 'M -4.05 .98 L -3.98 .72 L -4.2 .6 L -3.95 .56 L -3.85 .3 L -3.72 .56 L -3.46 .52 L -3.62 .72 L -3.5 .98 L -3.78 .86 Z', '#ef6a72'], ['r', circle(.05, -3.87, .6) + ' ' + circle(.05, -3.76, .6), '#ffffff'], ['r', circle(.02, -3.86, .61) + ' ' + circle(.02, -3.76, .61), '#14181d'], ['r', 'M -3.92 .7 L -3.7 .7 L -3.8 .8 Z', '#7a1420'], ['r', 'M -.5 -.2 L 2 -.2 L 2 1.2 L -1.6 1.2 C -1 .9 -.7 .4 -.5 -.2 Z', _AB]]
      + letters('SPONGEBOB', '#e8e230', .36, -1.72, .34, 'r', bold=.11) + letters('MOVIE', '#e8e230', .2, -1.2, .66, 'r', bold=.1),
      fin=A['AAY']['fin'] + [['c', 'M -.2 -.16 L .1 -.2 L .15 .12 L -.13 .16 Z', '#ffe23a'], ['c', 'M -.13 .12 L .15 .08 L .15 .13 L -.13 .17 Z', '#ffffff'], ['c', 'M -.13 .16 L .15 .12 L .16 .19 L -.12 .23 Z', '#9a5a24'], ['c', circle(.052, -.08, -.05) + ' ' + circle(.052, .035, -.065), '#ffffff'], ['c', circle(.022, -.075, -.045) + ' ' + circle(.022, .035, -.06), '#1c6fc4'],
           ['c', 'M -.1 .04 C -.04 .09 .05 .08 .1 .02', '#5a2414', .016], ['c', 'M -.25 -.14 L .16 -.2 L .15 -.24 L .08 -.24 L .06 -.34 L -.17 -.3 L -.16 -.2 L -.26 -.18 Z', '#1a1c22'], ['c', 'M .14 -.02 L .27 -.18 M -.17 .02 L -.27 .12', '#ffe23a', .03], ['c', 'M -.06 .22 L -.05 .32 M .07 .2 L .09 .3', '#ffe23a', .025]])
paint('AAWSH', 'Make-A-Wish', 'N218NV', 'AAY', eng=_AB, wl=_AB,
      body=[_bend(.02, '#8cc4ec'), _bend(.035, '#f4f6f8'), _bend(.055, _AB)] + stars('#2f86d8', ((.415, .2), (.45, .5), (.475, .22)), .11) + stars('#8cc4ec', ((.39, .36), (.435, .36)), .06) + stars('#ffffff', ((.66, .2), (.88, .22)), .07) + letters('Make-A-Wish', '#ffffff', .33, -1.75, .66, 'r', bold=.04))
_card = lambda x, sky, land, *more: [['r', f('M', x, '.14 L', x + .82, '.06 L', x + .86, '.6 L', x + .04, '.68 Z'), '#ffffff'], ['r', f('M', x + .05, '.18 L', x + .78, '.11 L', x + .8, '.4 L', x + .06, '.46 Z'), sky], ['r', f('M', x + .06, '.42 L', x + .8, '.34 L', x + .81, '.56 L', x + .08, '.63 Z'), land], *more]
paint('AAFLA', 'Visit Florida', 'N228NV', 'AAY', eng=_AB, wl=_AB,
      body=[_bend(-.03, '#f0661f'), _bend(-.018, '#f4f6f8'), _bend(-.006, '#ffc21c'), _bend(.006, _AB)] + _card(-4.0, '#8fd0ee', '#2f9fc4', ['r', 'M -3.7 .46 C -3.5 .3 -3.4 .3 -3.3 .42 Z', '#f4f6f8']) + _card(-3.02, '#7cc6ec', '#e9d3a0', ['r', 'M -2.95 .42 L -2.24 .35 L -2.24 .42 L -2.95 .49 Z', '#1fa3b8'])
      + _card(-2.04, '#a9dcf2', '#4a9a3a', ['r', 'M -1.62 .5 L -1.6 .26 L -1.57 .26 L -1.57 .5 Z', '#7a4a22'], ['r', 'M -1.59 .27 L -1.76 .25 L -1.64 .19 L -1.58 .22 L -1.5 .17 L -1.4 .24 Z', '#1f7a34']))
# Sun Country in the University of Minnesota's colors.
_GM, _GY = '#7a0019', '#ffc423'
paint('SCGPH', 'Golden Gophers', 'N809SY', 'SCX', base='#f6f6f4', eng=_GM, wl=_GM, win='#3a2a20', text=dict(s='sun country', c=_GM, big=1, size=.42),
      body=[['b', 'M-.2 -.2 L.3 -.2 C.36 .2 .36 .5 .46 .84 L.6 1.2 L-.2 1.2 Z', _GY], ['b', 'M.845 -.2 C.81 .3 .74 .76 .55 .86 L.36 .92 L.3 1.2 L1.2 1.2 L1.2 -.2 Z', _GY], ['b', 'M.865 -.2 C.83 .4 .76 .82 .57 .92 L.4 .97 L.36 1.2 L1.2 1.2 L1.2 -.2 Z', _GM],
            ['r', 'M -3.81 .14 L -3.43 .14 L -3.25 .4 L -3.07 .14 L -2.69 .14 L -2.69 .3 L -2.76 .3 L -2.76 .58 L -2.69 .58 L -2.69 .74 L -3.05 .74 L -3.05 .58 L -2.98 .58 L -2.98 .38 L -3.25 .74 L -3.52 .38 L -3.52 .58 L -3.45 .58 L -3.45 .74 L -3.81 .74 L -3.81 .58 L -3.74 .58 L -3.74 .3 L -3.81 .3 Z', _GM]],
      fin=[[o[0], o[1], {'#ee5a24': _GY, '#1b3278': _GM}.get(o[2], _GM), *o[3:]] for o in A['SCX']['fin']])
paint('DLUS3', 'Team USA', 'N521DN', 'DAL',
      body=[['r', 'M -9.4 1.2 C -7.5 .98 -5.5 1 -4 .84 C -3 .76 -2 .8 -1.2 .72 L -1.9 1.2 Z', '#0b2a5b'], ['r', 'M -4.4 .16 C -3.8 .06 -3.3 -.06 -3 -.2 L -1.7 -.2 C -2.4 .02 -3.2 .16 -4.4 .24 Z', '#0b2a5b'], ['r', 'M -8 .66 C -6 .6 -3.6 .34 -2 .06 L -1.02 .06 C -.86 .3 -.9 .6 -1.1 .7 C -3 .7 -5 .78 -8 .8 Z', '#cf2030'], ['r', 'M -7.6 .7 C -6 .56 -4.6 .4 -3.4 .2 L -3.4 .25 C -4.6 .46 -6 .62 -7.6 .74 Z', '#f4f6f8']]
      + letters('TEAM USA', '#0b2a5b', .66, -5.5, .56, 'r', bold=.08) + [o for o in A['DAL']['body'] if o[0] == 't'])
def retro(code, name, tail, body, **k): paint(code, name, tail, 'AAL', **{**dict(base='#f4f6f7', eng='#d9dee2', wl='#dfe4e8', text=SMALL, body=body + _mark), **k})
_teal = '#0f7f7a'
retro('AARNO', 'Reno Air', 'N916NN', [_b(_teal, "M.035 .9 C.06 .72 .09 .7 .14 .69 L.76 .62 C.8 .6 .81 .5 .85 -.1 L1.1 -.1 L1.1 1.2 L.8 1.2 L.82 .68 L.77 .68 L.14 .75 C.1 .76 .07 .84 .045 .96 Z")],
      fin=fin('#eef1f3') + [['f', "M-.05 -1 L-.05 .1 L-.02 .3 L.08 .36 L.16 .31 L.24 .36 L.34 .42 L.42 .38 L.5 .44 L.58 .52 L.68 .47 L2 .5 L2 -1 Z", _teal], ['f', "M-.02 .32 L.1 .41 L.2 .31 L.13 .335 L.09 .31 L.05 .34 Z M.26 .38 L.36 .49 L.46 .4 L.4 .42 L.35 .39 L.31 .41 Z M.5 .46 L.6 .57 L.72 .48 L.64 .5 L.59 .47 L.55 .49 Z", '#ffffff']])
retro('AATWA', 'TWA', 'N915NN', [_b(AAR, "M.015 .46 L.2 .36 L.5 .32 L1.02 .32 L1.02 .4 L.9 .62 C.86 .68 .84 .7 .8 .7 L.5 .66 L.25 .5 L.02 .5 Z"), _b('#f4f6f7', "M.015 .47 L.25 .43 L.5 .46 L1.02 .46 L1.02 .5 L.5 .5 L.25 .46 L.015 .49 Z")],
      fin=fin('#f4f6f7') + [['f', "M.03 .12 L1.4 .12 L1.4 .75 L.1 .75 C.05 .75 .04 .72 .04 .68 L-.0 .2 C-.02 .14 0 .12 .03 .12 Z", AAR]] + letters('TWA', '#ffffff', .185, -.045, .15, slant=.22, bold=.13))
retro('AACAL', 'AirCal', 'N917NN', [_b('#f6b22b', "M.02 .34 L.25 .3 L.27 .2 L.81 .2 L.81 .5 L.02 .5 Z"), _b('#ee7428', "M.02 .42 L.25 .4 L.27 .32 L.81 .32 L.81 .6 L.02 .6 Z"), _b('#a5203f', "M.03 .48 L.25 .47 L.27 .42 L.79 .42 L.79 .6 L.03 .7 Z"),
      _b('#5b1c56', "M-.01 .42 L.05 .56 L.25 .62 L.27 .56 L.75 .56 C.79 .5 .8 .2 .85 -.1 L1.1 -.1 L1.1 .45 L.84 .56 L.74 .72 L.27 .72 L.25 .76 L.04 .76 Z")],
      fin=fin('#f4f6f7') + [['f', f("M-3", a - 3 * d, "L3", a + 3 * d, "L3 -2 L-3 -2 Z"), c] for a, d, c in ((.3, .3, '#f6b22b'), (.2, .25, '#ee7428'), (.09, .16, '#a5203f'), (-.02, .1, '#5b1c56'))] + letters('AIRCAL', '#2a2328', .15, -.05, .02, slant=.1, bold=.06, turn=-.62))
_eagle = lambda x, y, k: f("M", x - .5 * k, y - k, "L", x - .1 * k, y - .35 * k, "L", x, y - .5 * k, "L", x + .1 * k, y - .35 * k, "L", x + .5 * k, y - k, "L", x + .3 * k, y + .1 * k, "L", x + .12 * k, y + .3 * k, "L", x + .15 * k, y + .9 * k, "L", x, y + .7 * k, "L", x - .15 * k, y + .9 * k, "L", x - .12 * k, y + .3 * k, "L", x - .3 * k, y + .1 * k, "Z")
paint('AAJET', 'Astrojet', 'N905NN', 'AAL', base='#c2cbd2', eng='#c2cbd2', wl='#d5dbe0', win='#22303c', text=dict(s='AMERICAN AIRLINES', c='#1d2536', size=.24, sp=.12, x=.35),
      body=[_b('#20252c', "M.02 .5 L.13 .5 L.235 .69 L.215 .47 L.96 .47 L1.0 .56 L.255 .565 L.29 .82 L.12 .6 L.02 .53 Z"), _b('#d62a2a', "M.05 .515 L.135 .52 L.255 .74 L.225 .49 L.955 .49 L.99 .545 L.24 .545 L.275 .77 L.125 .58 L.05 .53 Z"), _b('#1a1e25', "M-.01 .4 L.045 .2 L.055 .32 L.03 .42 Z")],
      fin=fin('#ccd3d8') + [['c', circle(.17, -.03, .2), '#ffffff'], ['c', circle(.165, -.03, .2), '#d62a2a', .03], ['c', _eagle(-.03, .18, .07), '#1d2536']] + letters('A', '#1d2536', .11, -.115, .24, bold=.04) + letters('A', '#1d2536', .11, .055, .24, bold=.04) + letters('AMERICAN', '#1d2536', .042, -.03, .31, bold=.02))
paint('AAOLD', 'Classic American', 'N921NN', 'AAL', base='#a3adb7', eng='#bcc4cb', wl='#c9d0d6', win='#1a2130', text=dict(s='American', c='#d8262f', size=.3, x=.6),
      body=[_b('#1f3f94', "M.065 .28 L1.1 .28 L1.1 .43 L.06 .43 Z"), _b('#f3f5f7', "M.06 .43 L1.1 .43 L1.1 .5 L.06 .5 Z"), _b('#cf2430', "M.06 .5 L1.1 .5 L1.1 .64 L.065 .64 Z"), _b('#ccd2d7', "M-.1 -.1 L.045 -.1 C.055 .3 .055 .7 .045 1.2 L-.1 1.2 Z")],
      fin=fin('#bfc6cc') + letters('A', '#ffffff', .34, -.17, .35, bold=.12) + letters('A', '#ffffff', .34, .055, .35, bold=.12) + letters('A', '#1f3f94', .34, -.17, .35, bold=.06) + letters('A', '#cf2430', .34, .055, .35, bold=.06) + [['c', _eagle(-.05, .02, .12), '#ffffff', .02], ['c', _eagle(-.05, .02, .12), '#1f3f94']])
retro('AAUSA', 'US Airways', 'N578UW', [_b('#a51f2d', "M.04 .95 C.07 .66 .1 .62 .16 .62 L.9 .66 L1.1 .6 L1.1 1.3 L.04 1.3 Z"), _b('#f4f6f7', "M.05 .98 C.08 .72 .11 .67 .16 .67 L.9 .7 L1.1 .64 L1.1 1.3 L.05 1.3 Z"), _b('#1c2447', "M.055 1 C.085 .77 .12 .71 .16 .71 L.8 .74 C.86 .76 .9 .82 .92 1.3 L.055 1.3 Z")],
      eng='#1c2447', wl='#1c2447', fin=fin('#1c2447') + [['f', "M-3 .82 L3 .82 L3 3 L-3 3 Z", '#f4f6f7'], ['f', "M-3 .855 L3 .855 L3 3 L-3 3 Z", '#a51f2d']] + [['c', f("M", x, y, "L.17", y, "L", .165, y + .025, "L", x - .005, y + .025, "Z"), '#e6e9ee'] for x, y in ((-.05, -.06), (-.055, -.015), (-.06, .03), (-.17, .075), (-.175, .12), (-.18, .165))] + [['c', "M-.16 -.06 L-.08 -.06 L-.09 .045 L-.17 .045 Z", '#e6e9ee']])
_arrow = lambda x, y, w, h: f("M", x, y, "L", x + w, y + h * .45, "L", x + w * .45, y + h * .45, "L", x + w * .45, y + h, "L", x - w * .45, y + h, "L", x - w * .45, y + h * .45, "L", x - w, y + h * .45, "Z")
paint('AASU2', 'Stand Up To Cancer', 'N162AA', 'AAL', body=[_b('#3d434a' if i % 3 == 1 else '#d8282f', _arrow(.44 + i * .032, .12 + (i % 2) * .16, .024, .62)) for i in range(11)] + A['AAL']['body'])
paint('AAONE', 'oneworld', 'N791AN N796AN N837NN N838NN', 'AAL', text=dict(s='oneworld', parts=[['one', '#2a2a86'], ['world', '#7f7fc0']], big=1, size=.5, x=.1), body=[o for o in A['AAL']['body'] if o[0] == 'r'])
paint('AAEGL', 'Classic American Eagle', 'N760MQ', 'AAL', base='#f4f6f7', eng='#d3d8dc', wl='#eceff2', win='#0f1d45', text=dict(s='American Eagle', c='#1f3f94', size=.23, x=.3),
      body=[_b('#b3bac0', "M-.02 .62 L.1 .66 L.88 .66 C.94 .7 .95 .9 .95 1.2 L-.02 1.2 Z"), _b('#1f3f94', "M.07 .28 L1 .28 L1 .44 L.07 .44 Z"), _b('#cf2430', "M.02 .42 C.05 .52 .08 .55 .12 .55 L.86 .55 C.9 .56 .93 .6 .96 .7 L.93 .95 C.9 .72 .88 .67 .84 .67 L.12 .67 C.07 .66 .04 .6 .015 .5 Z")],
      fin=fin('#f4f6f7') + [['c', "M-.1 -.12 L-.02 -.18 L-.02 .12 L-.13 .22 L-.13 .02 Z", '#cf2430'], ['c', "M-.1 .24 L.02 .13 L.12 .04 L.12 .1 L.08 .1 L.08 .15 L.06 .15 L.06 .2 L.03 .2 L.03 .24 Z", '#1f3f94']])

# ---- More of Southwest's states and American's older airlines.
state('SWCO', 'Colorado One', 'N8690A', eng=SW, body=[_b(SW, "M.075 -.1 L1.1 -.1 L1.1 1.2 L.1 1.2 L.02 .78 L.3 .83 C.5 .86 .66 .8 .78 .55 C.84 .4 .86 .32 .88 .3 L.075 .3 Z"), _b(_wh, "M.0 .3 L.88 .3 C.85 .42 .8 .7 .62 .8 C.5 .86 .3 .84 .02 .78 Z"),
      _b('#d5152e', "M.235 -.1 L.36 -.1 C.35 .1 .37 .25 .375 .32 L.34 .5 L.375 .68 C.37 .8 .36 1 .365 1.2 L.235 1.2 C.225 .8 .225 .3 .235 -.1 Z"), _b(SWY, soft([.262, .52, .27, .3, .3, .2, .33, .3, .34, .5, .33, .74, .3, .84, .27, .74]))])
state('SWTX', 'Lone Star One', 'N8660A', eng=SW, body=[_b(SW, "M-.1 -.1 L.37 -.1 C.39 .3 .37 .7 .4 1.2 L-.1 1.2 Z"), _b('#d5152e', "M.37 -.1 L.52 -.1 C.62 .15 .66 .5 .84 .72 L.95 .8 L.9 1.2 L.4 1.2 C.37 .7 .39 .3 .37 -.1 Z"), _bs(_wh, .275, .52, .56)])
state('SWNM', 'New Mexico One', 'N8655D', base='#fdb913', eng='#fdb913', body=[_b('#d5152e', ' '.join(["M%.3f %.2f L%.3f %.2f L%.3f %.2f L%.3f %.2f Z" % v for x0, x1, ys in ((.13, .37, (.36, .5)), (.15, .35, (.25, .61))) for y in ys for v in [(x0, y, x1, y, x1, y + .07, x0, y + .07)]] +
      ["M%.3f %.2f L%.3f %.2f L%.3f %.2f L%.3f %.2f Z" % (x, a, x + .008, a, x + .008, b, x, b) for x, a, b in ((.227, .1, .85), (.241, -.05, 1.0), (.255, -.05, 1.0), (.269, .1, .85))])), _b('#d5152e', soft([.21, .46, .222, .24, .252, .14, .282, .24, .294, .46, .282, .7, .252, .8, .222, .7])), _b('#fdb913', soft([.224, .46, .232, .32, .252, .25, .272, .32, .28, .46, .272, .61, .252, .68, .232, .61]))])
state('SWTN', 'Tennessee One', 'N8555Z', base='#d5152e', eng='#d5152e', body=[_b(_wh, soft([.225, .5, .24, .12, .3, -.04, .37, .12, .385, .5, .37, .9, .3, 1.06, .24, .9])), _b(SW, soft([.232, .5, .247, .16, .3, .02, .363, .16, .378, .5, .363, .86, .3, 1.0, .247, .86]))] + stars(_wh, ((.272, .34), (.335, .36), (.302, .74)), .25))
_flag = lambda: [_b('#1c2f6e', "M-.1 -.1 L.34 -.1 C.36 .3 .4 .7 .43 1.2 L-.1 1.2 Z")] + stars(_wh, [(.11 + .043 * i + (.02 if j % 2 else 0), .14 + .2 * j) for j in range(5) for i in range(5 + (j > 1) + (j > 3))], .1)
_stripe = lambda y, h: "M.34 %.2f C.5 %.2f .6 %.2f .75 %.2f C.85 %.2f .9 %.2f 1.05 %.2f L1.05 %.2f C.9 %.2f .85 %.2f .75 %.2f C.6 %.2f .5 %.2f .34 %.2f Z" % (y, y - .06, y + .1, y, y - .06, y - .06, y - .1, y - .1 + h, y - .06 + h, y - .06 + h, y + h, y + .1 + h, y - .06 + h, y + h)
for _c, _n, _t in (('SWFR', 'Freedom One', 'N500WR'), ('SWLI', 'Liberty One', 'N8719Q')): state(_c, _n, _t, eng='#1c2f6e', body=[_b('#c8202c', ' '.join(_stripe(v, .12) for v in (-.02, .22, .46, .7, .94)))] + _flag())
state('SWIN', 'Independence One', 'N1776R', base='#1c2f6e', eng='#1c2f6e', win='#0c1636', body=[_b('#d5152e', "M.02 .66 C.2 .6 .4 .72 .6 .78 C.75 .82 .9 .74 1.05 .5 L1.05 1.2 L.02 1.2 Z"), _b(_wh, "M.12 .9 C.3 .78 .45 .95 .62 .98 C.78 1 .9 .9 1.05 .72 L1.05 1.3 L.12 1.3 Z")] + stars(_wh, ((.36, .1), (.42, .24), (.45, .06), (.5, .2), (.55, .08), (.39, .5), (.47, .56), (.57, .6), (.6, .14), (.85, .2)), .07) + [['r', '=1776', '#ffffff', .8, -6.2, .72, .0, .3, 0]],
      fin=fin('#1c2f6e') + _tops('#d5152e', '#f4f6f8', '#f4f6f8') + letters('Southwest', '#ffffff', .12, -.215, .405))
retro('AAPSA', 'PSA', 'N582UW', [_b('#f28c1e', "M-.02 .52 C.03 .38 .06 .37 .1 .37 L.88 .37 C.95 .37 1 .34 1.05 .3 L1.05 .5 L.1 .52 Z"), _b('#e2521d', "M-.02 .56 C.03 .47 .06 .46 .1 .46 L.88 .46 L1.05 .42 L1.05 .56 L.1 .58 Z"), _b('#b3202e', "M-.02 .64 C.03 .56 .06 .55 .1 .55 L.88 .55 L1.05 .5 L1.05 .64 L.1 .66 Z")],
      fin=fin('#f4f6f7') + [['f', "M.0 .0 L.0 .94 L2 .94 L2 .76 L.62 .76 L.14 .0 Z", '#f28c1e'], ['f', "M.14 .0 L.62 .76 L2 .76 L2 .58 L.72 .58 L.28 .0 Z", '#b3202e']] + letters('PSA', '#23262c', .16, .04, .36, slant=.3, bold=.08))
retro('AAAWA', 'America West', 'N580UW', [_b('#0f6f6c', "M-.02 .64 L.1 .7 L.85 .7 C.92 .66 .96 .58 1 .5 L1.1 1.2 L-.02 1.2 Z"), _b('#c8303a', "M.0 .64 L.1 .67 L.86 .67 L.85 .71 L.1 .71 Z")],
      eng='#0f6f6c', wl='#0f6f6c', fin=fin('#0f6f6c') + [['c', circle(.2, .03, -.1), '#d8404a'], ['c', "M-.2 -.0 L-.08 .28 L.0 .1 L.08 .28 L.2 -.06 L.14 -.08 L.08 .1 L.02 -.04 L-.03 -.04 L-.08 .1 L-.14 -.04 Z", '#d8404a'], ['c', "M-.1 -.06 L.02 -.24 L.14 -.06 L.09 -.06 L.02 -.15 L-.05 -.06 Z", '#0f6f6c']])
retro('AAPIE', 'Piedmont', 'N581UW', [_b('#2f8fd6', "M-.02 .56 C.03 .4 .05 .3 .1 .28 L.88 .28 C.93 .3 .96 .36 1.05 .4 L1.05 .62 L.88 .48 L.1 .48 Z"), _b('#c3cad1', "M-.02 .8 L1.05 .8 L1.05 1.2 L-.02 1.2 Z")], fin=fin('#f4f6f7') + [['c', "M-.1 .06 C-.04 .02 -.02 -.1 -.06 -.24 C.02 -.16 .06 -.04 .08 .02 L.16 .0 C.12 .08 .02 .1 -.1 .06 Z", '#1f86c8'], ['c', "M-.16 .14 L.14 .14 L.14 .165 L-.16 .165 Z", '#c8303a'], ['c', "M-.2 .24 L.14 .24 L.14 .27 L-.2 .27 Z M-.22 .31 L.13 .31 L.13 .34 L-.22 .34 Z", '#1f86c8']])
retro('AAALL', 'Allegheny', 'N579UW', [_b('#1d3a66', "M.045 .28 L.9 .28 L.9 .52 L.05 .52 C.045 .44 .045 .36 .045 .28 Z"), _b('#c3cad1', "M-.02 .82 L1.05 .82 L1.05 1.2 L-.02 1.2 Z")], fin=fin('#f4f6f7') + [['c', "M-.14 -.02 L.14 .1 L.05 .1 L.08 .16 L-.04 .08 L-.1 .08 Z M-.1 -.12 L.12 .06 L.02 .02 Z", '#c8202c']] + letters('ALLEGHENY', '#1d3a66', .06, -.04, .27, bold=.03))

# ---- Three more of Southwest's, from side views of the planes.
_diag = lambda c, x0, x1, y0=-.1, y1=1.2, lean=.085: _b(c, "M", x0 - lean * y0, y0, "L", x1 - lean * y0, y0, "L", x1 - lean * y1, y1, "L", x0 - lean * y1, y1, "Z")
def _dots(c, *v): return ['b', ' '.join(f("M", x - rx, y, "C", x - rx, y - ry * 1.33, x + rx, y - ry * 1.33, x + rx, y, "C", x + rx, y + ry * 1.33, x - rx, y + ry * 1.33, x - rx, y, "Z") for x, y, rx, ry in v), c]
def _bloom5(x, y, r=.011): return [(x + r * 1.05 * math.sin(i * 1.2566), y - r * 10 * math.cos(i * 1.2566), r * .72, r * 6.4) for i in range(5)]
_lean = lambda x, y: x + .085 * (.5 - y)
_teeth = lambda c, *rows: ['b', ' '.join(f("M", _lean(x, y), y, "L", _lean(x + .036, y), y, "L", _lean(x, y + .3), y + .3, "Z") for x, n in rows for y in (.0 + n, .33 + n, .66 + n)), c]
state('SWIMU', 'Imua One', 'N8710M', base='#4660d6', eng='#d5202c', wl='#f3f5f8', win='#e8ecf4',
      body=[_dots(_K, *_bloom5(.17, .26), *_bloom5(.125, .78, .013), *_bloom5(.197, .6, .008), *_bloom5(.215, .04, .008)), _diag('#a86fd6', .25, .31), _diag('#17141a', .295, .72), _diag('#e02a2e', .39, .615), _diag('#ee9a1f', .60, .69), _diag('#f4d21f', .69, 1.4),
            _b('#a86fd6', "M", .312, .12, "C", .33, .02, .34, .3, .318, .36, "C", .3, .5, .29, .5, .3, .3, "Z M", .285, .6, "C", .31, .5, .31, .8, .288, .86, "C", .27, .95, .262, .85, .285, .6, "Z"), _bs('#17141a', .245, .5, .2),
            ['b', "M.375 .3 C.35 .1 .322 .4 .34 .56 C.355 .66 .37 .5 .356 .42 M.36 .95 C.332 .72 .31 .98 .325 1.1 M.385 .06 C.36 -.04 .35 .1 .356 .16", '#e02a2e', .009],
            _teeth('#17141a', (.405, .0), (.45, .08), (.495, .0), (.54, .08), (.585, .0)), ['b', "M.63 .1 C.6 .3 .64 .3 .61 .55 C.59 .8 .62 .7 .58 1 M.665 .05 C.64 .25 .67 .3 .64 .5 C.62 .7 .65 .75 .61 1", '#17141a', .007],
            ['b', "M.72 .05 L.728 .2 L.71 .17 M.703 .23 L.711 .38 L.693 .35 M.686 .41 L.694 .56 L.676 .53 M.669 .59 L.677 .74 L.659 .71 M.652 .77 L.66 .92 L.642 .89 M.748 -.1 L.638 1.2 M.698 -.1 L.605 1.2", '#17141a', .006],
            _dots('#17141a', *[(x + a * .013, y + b * .13, .0085, .075) for x, y in ((.785, .25), (.748, .72)) for a, b in ((1, 0), (-1, 0), (0, 1), (0, -1))]), ['b', "M.862 -.1 L.77 1.2", '#17141a', .007],
            ['b', ' '.join(f("M", .85 + i * .013, .14 + i * .03, "L", .79 + i * .024, .95) for i in range(5)) + ' ' + ' '.join(f("M", .875 + i * .02, .1, "L", .925 + i * .02, .5) for i in range(5)), '#17141a', .006]])
state('SWLA', 'Louisiana One', 'N8977G', base='#2747bd', eng='#e8ecf3', wl='#eef1f6', win='#1b2440',
      body=[_b('#141a30', "M-.02 .6 C.05 .55 .09 .1 .15 .1 C.2 .1 .24 .6 .3 1.2 L-.02 1.2 Z"), _b(_wh, "M-.02 .68 C.055 .62 .095 .16 .15 .16 C.195 .16 .23 .64 .288 1.2 L-.02 1.2 Z"), ['b', "M.17 .5 C.19 .62 .215 .86 .222 1.02", '#8d97ad', .002],
            _b('#141a30', "M.24 -.1 L.297 -.1 C.318 .3 .33 .6 .352 1.2 L.288 1.2 C.285 .7 .255 .4 .24 -.1 Z"), _b(_wh, "M.247 -.1 L.292 -.1 C.312 .3 .324 .6 .346 1.2 L.294 1.2 C.291 .7 .262 .4 .247 -.1 Z"),
            _b('#e0a02c', "M.27 .1 C.285 -.04 .304 .04 .3 .2 L.312 .44 L.335 .92 L.328 .94 L.302 .52 C.28 .5 .285 .38 .29 .3 C.275 .32 .262 .24 .27 .1 Z"), _dots('#141a30', (.288, .13, .0028, .028)),
            _b('#141a30', "M.342 -.1 L.375 -.1 C.42 .3 .5 .52 .58 .6 L.6 1.2 L.34 1.2 C.365 .8 .352 .4 .342 -.1 Z"), _b(_wh, "M.348 -.1 L.37 -.1 C.415 .36 .5 .58 .58 .66 L.6 1.2 L.348 1.2 C.371 .8 .358 .4 .348 -.1 Z"),
            _b(_wh, "M.54 .06 C.64 .0 .74 .16 .835 .1 L.828 .42 C.74 .46 .65 .3 .558 .36 L.566 .22 Z"), ['b', "M.58 .2 C.66 .16 .74 .3 .815 .26", '#2747bd', .0045]])
_shield9 = "M.352 .1 C.375 .16 .39 .08 .408 .0 C.426 .08 .441 .16 .464 .1 C.472 .6 .448 .86 .408 1.08 C.368 .86 .344 .6 .352 .1 Z"
state('SWIL', 'Illinois One', 'N8619F', base='#5b1420', eng='#5b1420', wl='#eef1f6', win='#e6dfe0',
      body=[_b('#23295a', "M.55 1.2 C.66 .95 .78 .85 .9 .5 L.9 1.2 Z"), _b(_wh, "M-.02 -.1 L.34 -.1 L.33 .06 L.215 .14 L.225 .3 L.262 .42 L.24 .46 L.285 .62 L.25 .64 L.268 .78 L.232 .78 L.24 .93 L.2 .88 L.19 1.02 L.165 .96 L.14 1.2 L-.02 1.2 Z"),
            ['b', "M.165 .5 L.205 .62 M.17 .66 L.2 .8 M.2 .4 L.235 .54 M.15 .78 L.165 .92", '#8a8f9c', .0025], ['b', "M.075 .34 C.09 .1 .15 .06 .2 .1 M.082 .36 C.1 .3 .098 .5 .092 .6", '#c5202c', .006],
            _b('#e8862a', "M.095 .5 C.115 .4 .135 .5 .137 .66 L.128 .62 C.122 .7 .112 .72 .1 .9 C.09 .8 .085 .62 .095 .5 Z"), ['b', "M.052 .78 C.08 .9 .1 .92 .125 .9", '#c5202c', .005], _b('#20232c', "M.132 .4 L.158 .3 L.154 .44 L.142 .48 Z"),
            _b('#2c8a45', "M.345 .72 C.32 .5 .3 .52 .283 .5 C.29 .66 .31 .8 .345 .84 Z M.345 .86 C.32 .76 .305 .8 .292 .84 C.31 .96 .33 .98 .35 .95 Z M.468 .72 C.49 .5 .505 .54 .52 .52 C.512 .68 .495 .8 .468 .84 Z"),
            ['b', _shield9, '#e9b93a'], ['b', "M.356 .16 C.378 .22 .392 .14 .408 .06 C.424 .14 .438 .22 .46 .16 C.466 .58 .444 .82 .408 1.02 C.372 .82 .35 .58 .356 .16 Z", _wh],
            _b('#2747bd', "M.356 .16 C.378 .22 .392 .14 .408 .06 C.424 .14 .438 .22 .46 .16 L.461 .42 L.355 .42 Z"), _b('#d0242e', *["M %.3f .42 L %.3f .42 L %.3f %.2f L %.3f %.2f Z" % (x, x + .012, .408 + (x + .012 - .408) * .75, y, .408 + (x - .408) * .75, y) for x, y in ((.366, .76), (.389, .88), (.415, .88), (.438, .76))])] +
           [_bs(_wh, x, y, .055) for x, y in ((.37, .3), (.389, .27), (.408, .22), (.427, .27), (.446, .3))] +
           [_b('#e8862a', "M.75 .56 L.82 .42 L.79 .4 L.835 .2 L.82 .0 L.9 -.1 L.96 .2 L.96 .7 L.86 .82 L.875 .66 L.8 .66 L.825 .56 Z"), _b('#f6c24a', "M.82 .5 L.86 .36 L.855 .1 L.96 .1 L.96 .6 L.89 .68 L.9 .54 Z"), _b(_wh, "M.93 -.1 L1.1 -.1 L1.1 1.2 L.87 .9 C.92 .7 .9 .3 .93 -.1 Z")])

# ---- United and Alaska.
paint('UACOA', 'Coastliner', 'N74751 N74753 N74754 N74755 N74756 N94750', 'UAL', body=[o for o in A['UAL']['body'] if o[2] != '#0a33a8'] + [_b('#14285f', "M.615 -.1 L.645 -.1 L.64 1.2 L.61 1.2 Z"), _b('#6cc5ee', "M.645 -.1 L.7 -.1 L.695 1.2 L.64 1.2 Z"), _b('#0a33a8', "M.7 -.1 L.775 -.1 L.77 1.2 L.695 1.2 Z")])
paint('UAUSA', 'Stars and Stripes', 'N78285 N91007', 'UAL', base='#1440b4', win='#0a1c4c', text=dict(s='UNITED', c='#ffffff', big=1, size=.5),
      body=[_b('#ffffff', "M.52 -.1 L.68 -.1 L.6 1.2 L.44 1.2 Z")] + [_b('#c8202c', "M%.3f -.1 L%.3f -.1 L%.3f 1.2 L%.3f 1.2 Z" % (x, x + .024, x - .056, x - .08)) for x in (.535, .582, .629)] + [_b('#1440b4', "M.42 .68 L.7 .68 L.7 1.2 L.42 1.2 Z")] + stars('#dfe8f7', [(.69 + .045 * i + (.02 if j % 2 else 0), .16 + .2 * j) for j in range(4) for i in range(5)], .07, 11.5))
paint('ASKRA', 'Seattle Kraken', 'N933AK', 'ASA',
      body=[_b('#a9dcf0', "M.45 1.2 C.48 .7 .5 .3 .56 -.1 L.7 -.1 L.66 1.2 Z"), _b('#5bb8dc', "M.5 1.2 C.52 .7 .55 .3 .6 -.1 L.75 -.1 L.7 1.2 Z"), _b('#d8262f', "M.6 -.1 L.68 -.1 L.66 .55 L.57 .3 Z"), _b('#0a2747', "M.7 -.1 L1.1 -.1 L1.1 1.2 L.6 1.2 C.63 .8 .64 .3 .7 -.1 Z"), _b('#99d52a', "M.62 1.2 C.74 1.0 .8 .6 .85 -.1 L.868 -.1 C.83 .7 .76 1.05 .66 1.2 Z"),
            ['r', f("M-2.60 .04 C-3.00 -.02 -3.40 .1 -3.40 .4 C-3.40 .7 -2.97 .72 -3.00 .98 C-3.20 .84 -3.45 .86 -3.57 1.04 C-4 1.2 -2.65 1.2 -2.55 .82 C-2.49 .5 -2.95 .42 -2.87 .2 C-2.80 .12 -2.70 .14 -2.45 .22 Z"), '#0b0d12'], ['r', f("M-2.70 .09 C-3.00 .05 -3.30 .16 -3.30 .38 C-3.28 .64 -2.85 .68 -2.87 1.0 C-2.70 .98 -2.65 .8 -2.70 .68 C-2.77 .5 -3.10 .46 -3.03 .24 C-2.97 .12 -2.85 .12 -2.70 .09 Z"), '#6cc5e8'], ['r', f("M-2.87 .13 L-2.77 .2 L-2.85 .22 Z"), '#d8262f']])
paint('ASSTW', 'Star Wars', 'N538AS', 'ASA', base='#0c0f14', eng='#0c0f14', wl='#0c0f14', win='#3a424d', text=dict(s='Alaska', c='#e9edf2', big=1, i=1),
      body=[['r', f("M-3.6 1.3 L-3.2 .72 L-2.7 .6 L-2.3 .3 L-1.8 .42 L-1.2 .1 L.6 .1 L.6 1.3 Z"), '#7f8b88'], ['r', f("M-3.3 1.3 L-2.8 .8 L-2.4 .86 L-2.1 .52 L-1.6 .66 L-1.2 .4 L-.6 .5 L.4 .3 L.4 1.3 Z"), '#4b5653'], ['r', f("M-2.5 .5 L-.5 .74 L-.5 .8 L-2.5 .56 Z"), '#7be04a']],
      fin=fin('#0c0f14') + [['c', ' '.join(circle(.007, x, y) for x, y in ((-.1, .1), (.05, -.2), (.1, .05), (0, -.05), (.12, -.3), (-.05, .25), (.08, .2))), '#dfe5ea']])

# ---- Delta, Star Alliance, and Alaska's tribute to the armed forces.
paint('DLUSA', 'Team USA', 'N531DN', 'DAL', body=[_b('#a01c34', "M-.05 .82 C.2 .86 .3 .7 .36 .3 L.38 -.1 L.6 -.1 L.5 1.2 L-.05 1.2 Z"), _b('#7a1f4c', "M.52 -.1 L.62 -.1 L.57 1.2 L.46 1.2 Z"), _b('#2a8fcb', "M.6 -.1 L.76 -.1 L.68 1.2 L.54 1.2 Z"), _b('#14306e', "M.72 -.1 L1.1 -.1 L1.1 1.2 L.6 1.2 Z")] +
      [_b('#c9d6ea', f("M.74", y, "C.8", y - .1, ".86", y + .06, "1.02", y - .1, "L1.02", y - .075, "C.86", y + .085, ".8", y - .075, ".74", y + .025, "Z")) for y in (.18, .32, .46, .6, .74, .88)] + [['r', '=TEAM USA', '#f7f9fb', .52, -5.1, .43, .06, 0, 0]])
paint('DLLA', 'LA28', 'N522DZ', 'DAL', body=[_b('#f28c1e', "M-.05 .8 C.2 .84 .32 .8 .38 .55 L.5 -.1 L.6 -.1 L.5 1.2 L-.05 1.2 Z"), _b('#d8263c', "M.05 .92 C.28 .94 .36 .8 .42 .5 L.52 -.1 L.66 -.1 L.55 1.2 L.05 1.2 Z"), _b('#9a1f5e', "M.57 -.1 L.72 -.1 L.62 1.2 L.48 1.2 Z"), _b('#1b2a6b', "M.67 -.1 L1.1 -.1 L1.1 1.2 L.3 1.2 C.5 1.0 .6 .7 .67 -.1 Z")] +
      [_b('#1d3f94', "M%.3f .5 L%.3f .5 L%.3f .12 L%.3f .12 Z" % (x, x + .003, x + .004, x + .001) + ' ' + soft([x - .014, .16, x, .02, x + .018, .16, x + .002, .13])) for x in (.4, .43, .46)] + [['r', '=LA28', '#ffffff', .6, -2.9, .62, .09, 0, 0]])
paint('DLPNK', 'Breast Cancer Research Foundation', 'N845MH', 'DAL', body=A['DAL']['body'] + [_b('#e5267e', "M.17 .82 L.215 .82 L.33 .02 L.29 -.02 Z M.27 .06 C.32 -.06 .38 .02 .385 .4 C.385 .7 .37 .85 .35 .85 L.27 .3 L.3 .22 L.345 .58 C.355 .4 .35 .2 .325 .14 L.29 .22 Z"), _b('#f0569b', "M.62 .42 L.7 .1 L.9 -.1 L.96 -.1 L.8 .32 Z")])
def star_alliance(tails, like, name):
    """The same on every member: a black fin, the star made of five, and the airline's own name small."""
    spikes = []
    for i in range(5):
        a = math.radians(72 * i); u, v = math.sin(a), -math.cos(a); q = lambda r, w: (.02 + u * r - v * w, .06 + v * r + u * w)
        spikes += [['c', f("M", *q(.2, 0), "L", *q(.075, .068), "L", *q(.075, -.068), "Z"), '#dfe4e9'], ['c', f("M", *q(.2, 0), "L", *q(.075, -.068), "L", *q(.1, 0), "Z"), '#a9b2bb']]
    o = A[like]; ink = o['text']['c'] if o['text']['c'] != '#ffffff' else '#1d2536'
    paint('STAR' + like, 'Star Alliance', tails, like, base='#f4f6f8', body=[['t', '=' + name, ink, .14 if len(name) > 9 else .19, .42 if len(name) > 9 else .62, .86, .02, 0, 0]], fin=fin('#15181d') + spikes, text=dict(s='STAR ALLIANCE', c='#5a636c', big=1, size=.44, i=1, x=.4))
star_alliance('N26210 N76516', 'UAL', 'UNITED')
paint('ASMIL', 'Honoring Those Who Serve', 'N570AS N651QX N806AK', 'ASA', eng='#1446b8', wl='#1446b8', text=dict(s='Alaska', c='#b9c3cd', big=1, i=1),
      body=[_b('#d5152e', "M.3 1.2 C.42 .8 .5 .5 .58 -.1 L1.1 -.1 L1.1 1.2 Z"), _b(_wh, "M.32 1.2 C.44 .8 .52 .5 .6 -.1 L1.1 -.1 L1.1 1.2 Z"), _b('#1446b8', "M.335 1.2 C.455 .8 .535 .5 .615 -.1 L1.1 -.1 L1.1 1.2 Z"), _b('#1446b8', soft([.075, .42, .087, .3, .099, .42, .087, .54])), ['t', '=HONORING THOSE WHO SERVE', '#1446b8', .15, 1.75, .17, .02, 0, 0]],
      fin=fin('#1446b8') + [[o[0], o[1], '#1446b8' if o[2] == '#01426a' else o[2]] for o in face()])

# ---- Two more from home.
_eye = lambda x, y, k: [_b('#0b2f6e', soft([x - .045 * k, y + .05, x - .03 * k, y - .28 * k, x + .01 * k, y - .38 * k, x + .045 * k, y - .1 * k, x + .03 * k, y + .3 * k, x - .02 * k, y + .32 * k])), _b(_wh, circle_b(x, y, .03 * k)), _b('#2a93d0', circle_b(x, y, .022 * k)), _b(_wh, circle_b(x, y, .013 * k)), _b('#0b2f6e', circle_b(x, y, .008 * k))]
circle_b = lambda x, y, r, tall=9.6: ' '.join('M%.4f %.3f' % (x - r, y) if n < 0 else 'C%.4f %.3f %.4f %.3f %.4f %.3f' % tuple(v for u, w in q for v in (x + u * r, y + w * r * tall)) for n, q in ((-1, ()), (0, ((-1, -.55), (-.55, -1), (0, -1))), (1, ((.55, -1), (1, -.55), (1, 0))), (2, ((1, .55), (.55, 1), (0, 1))), (3, ((-.55, 1), (-1, .55), (-1, 0))))) + ' Z'
_fl = lambda *v: _b(_wh, soft(v))
paint('ASSAL', 'Salmon People', 'N559AS', 'ASA', base='#1f86c8', eng='#1f86c8', wl='#1f86c8', win='#0b2348', text=dict(s='Alaska', c='#ffffff', size=.42, i=1, x=2.75),
      body=[_b('#0b2f6e', "M-.02 -.1 L.1 -.1 C.09 .3 .13 .7 .2 1.2 L-.02 1.2 Z"), _fl(.1, .25, .15, -.02, .3, -.06, .33, .1, .24, .16, .2, .5, .27, .86, .2, 1.04, .13, .8, .11, .5), _fl(.29, .72, .34, .4, .43, .5, .47, .82, .41, .74, .36, .62, .32, .96, .27, 1.02), _b('#0b2f6e', soft([.46, .95, .5, .5, .58, .42, .64, .62, .58, .74, .53, 1.1])), _fl(.5, .92, .54, .62, .6, .6, .57, .8), _fl(.63, .3, .7, .02, .8, .06, .86, .36, .8, .8, .7, .92, .66, .7), _fl(.86, .7, .92, .3, .97, .3, .93, .62)] +
      _eye(.17, .42, 1.15) + _eye(.755, .45, 1.1) + [_b('#c8303a', soft([.245, .3, .262, .22, .28, .32, .262, .42]) + ' ' + soft([.69, .72, .705, .62, .718, .74, .705, .82]))],
      fin=fin('#1f86c8') + [['c', soft(v), '#f4f6f8'] for v in ((-.22, .46, -.12, .2, .0, .02, .06, -.2, .1, -.02, .02, .2, -.06, .42), (.08, .1, .16, -.1, .14, -.32, .24, -.4, .24, -.1, .16, .16), (.02, .4, .1, .24, .16, .3, .1, .46))] + [['c', soft([-.1, .36, .0, .14, .04, .2, -.04, .4]), '#0b2f6e']])
paint('FXPAN', 'Panda Express', 'N868FD', 'FDX', text={**A['FDX']['text'], 'x': 1.0},
      body=A['FDX']['body'] + [_b('#1d2024', soft([.066, .1, .076, .0, .09, .06, .084, .2]) + ' ' + soft([.112, .02, .126, -.06, .138, .06, .126, .16])), _b('#1d2024', soft([.075, .95, .08, .72, .12, .66, .15, .8, .152, 1.02, .11, 1.1])),
            _b('#ffffff', soft([.068, .42, .08, .12, .108, .06, .13, .2, .136, .5, .12, .74, .095, .82, .075, .68])), _b('#1d2024', soft([.078, .42, .084, .3, .092, .38, .085, .54]) + ' ' + soft([.108, .36, .117, .28, .123, .42, .113, .52]) + ' ' + soft([.086, .62, .095, .57, .103, .62, .095, .7])),
            _b('#2f9a45', "M.12 .96 L.16 .6 L.146 .84 L.172 .74 L.15 .94 L.176 .96 L.13 1.06 Z")])

# ---- Abroad.
A['ANA']['fin'] = A['ANA']['fin'] + letters('ANA', '#ffffff', .3, .02, .0, bold=.08, turn=-1.05)
LHB = '#05164d'
paint('LH100', '100 years of Lufthansa', 'D-AIFA D-AIXL D-AIND D-AING', 'DLH', base=LHB, win='#0b1330', wl='#f4f6f8', eng='#f4f6f8', text=dict(s='Lufthansa', c='#05164d', size=.2, x=.45),
      body=[_b(_wh, "M.13 .1 L.3 .08 L.34 -.1 L.66 -.1 L.72 .2 L.66 1.2 L.36 1.2 L.42 .62 L.36 .38 L.13 .42 Z"), ['r', '=100', '#a9b4c4', .78, -3.35, .78, .06, 0, 0]])
paint('TAP79', 'Air Portugal retro', 'CS-TUT', 'TAP', base='#f4f6f8', wl='#f4f6f8', text=dict(s='AIR PORTUGAL', c='#23262c', size=.26, x=.5),
      body=[_b('#1f8a4c', "M-.02 .42 L.05 .48 L.78 .48 C.86 .48 .9 .2 .93 -.1 L.97 -.1 C.95 .3 .9 .56 .8 .56 L-.02 .56 Z"), _b('#d3202e', "M-.02 .55 L.79 .55 C.9 .55 .94 .3 .97 -.1 L1.02 -.1 C1.0 .4 .92 .78 .8 .78 L-.02 .78 Z")],
      fin=fin('#f4f6f8') + [['f', "M.02 -.1 L.2 -.1 L.52 .62 L.36 .62 Z", '#1f8a4c'], ['f', "M.2 -.1 L.62 -.1 L.84 .62 L.52 .62 Z", '#d3202e']] + letters('TAP', '#d3202e', .17, .04, -.2, bold=.12, turn=-1.1))
_mon = lambda x, y, c, belly, ear, k=1.0: [_b(ear, soft([x - .02 * k, y - .3 * k, x - .012 * k, y - .55 * k, x - .003 * k, y - .28 * k]) + ' ' + soft([x + .003 * k, y - .28 * k, x + .012 * k, y - .55 * k, x + .02 * k, y - .3 * k])), _b(c, soft([x - .024 * k, y - .1 * k, x - .017 * k, y - .3 * k, x, y - .36 * k, x + .017 * k, y - .3 * k, x + .024 * k, y - .1 * k, x + .03 * k, y + .22 * k, x, y + .4 * k, x - .03 * k, y + .22 * k])),
      _b(belly, soft([x - .015 * k, y + .15 * k, x, y + .03 * k, x + .015 * k, y + .15 * k, x, y + .34 * k])), _b('#1d2536', soft([x - .012 * k, y - .12 * k, x - .009 * k, y - .18 * k, x - .006 * k, y - .12 * k, x - .009 * k, y - .05 * k]) + ' ' + soft([x + .006 * k, y - .12 * k, x + .009 * k, y - .18 * k, x + .012 * k, y - .12 * k, x + .009 * k, y - .05 * k]))]
paint('NHPOK', 'Pokemon Jet', 'JA56AN', 'ANA', base='#f7f9fb', eng='#f7f9fb', text=dict(s='ANA', c='#13448f', size=.24, i=1, x=.1),
      body=[_b('#3bb2e6', "M.02 .62 C.1 .7 .13 .3 .2 .0 L.22 -.1 L.78 -.1 C.8 .4 .84 .7 .9 1.2 L.02 1.2 Z"), _b('#f6e23c', "M.0 .72 C.1 .88 .3 .86 .5 .92 C.7 .96 .8 .9 .92 .8 L.9 1.2 L.0 1.2 Z"), _b('#ffffff', soft([.24, .2, .28, .04, .33, .2, .29, .32]) + ' ' + soft([.42, .24, .47, .06, .53, .22, .47, .34]) + ' ' + soft([.6, .28, .65, .1, .7, .26, .65, .4]))] +
      _mon(.2, .55, '#2f86b8', '#f1dc9c', '#2f86b8', 1.0) + _mon(.265, .55, '#2a6fb0', '#f5e08a', '#d64545', 1.0) + _mon(.42, .5, '#1f5aa8', '#dfeaf5', '#3b78c4', .8) + _mon(.7, .52, '#fbd52c', '#fbe36a', '#2b2b2b', 1.0) + _mon(.77, .5, '#1f5aa8', '#dfeaf5', '#274f8f', .9))
_or2, _dk = '#f58220', '#1d1f24'
_tiles = [['c', "M-1 .5 L-.12 -.12 L.02 .12 Z", _dk], ['c', "M-.12 -.12 L.1 -.2 L.02 .12 Z", _or2], ['c', "M.1 -.2 L.3 -.05 L.02 .12 Z", '#ffffff'], ['c', "M.1 -.2 L.0 -.35 L.2 -.6 L.3 -.3 Z", _dk], ['c', "M.3 -.3 L.3 -.05 L.1 -.2 Z", '#f9b66b'], ['c', "M.02 .12 L.3 -.05 L.2 .35 Z", _or2], ['c', "M.02 .12 L.2 .35 L-.2 .5 Z", '#ffffff']]
paint('EYMCL', 'McLaren', 'A6-BMI', 'ETD', base=_or2, eng=_or2, wl=_dk, win='#3b2410', text=dict(s='ETIHAD', c=_dk, big=1, size=.46, sp=.08), body=[_b(_dk, "M-.02 .82 C.2 .92 .4 .86 .5 .7 L.6 .3 L.7 .2 L1.05 .1 L1.05 1.2 L-.02 1.2 Z"), _b(_or2, "M.62 .82 C.66 .5 .7 .36 .8 .26 C.77 .5 .74 .62 .68 .7 L.72 .74 Z")], fin=fin('#f9a04a') + _tiles)
paint('RXIND', 'Indigo', 'HZ-RXAK', 'PLAIN', base='#241a5e', eng='#241a5e', wl='#241a5e', win='#0f0b30', text=dict(s='RIYADH AIR', c='#e6e0ff', big=1, size=.42), body=[_b('#7a6bd0', "M.62 1.2 C.62 .7 .66 .45 .72 .4 C.78 .45 .82 .8 .84 1.2 Z"), _b('#9c8fe6', "M.64 1.2 C.655 .8 .68 .6 .72 .52 C.76 .6 .79 .8 .81 1.2 Z")],
      fin=fin('#a99cf0') + [['c', "M-.06 -.2 C.06 -.24 .14 -.18 .12 -.08 C.1 .0 .02 .02 -.03 .02 L.1 .2", '#f4f2ff', .022], ['c', "M-.06 -.2 C-.12 -.05 -.12 .1 -.04 .2", '#f4f2ff', .022]])
_space = lambda x, y, k: [_b('#ef7d22', soft([x - .02 * k, y - .1 * k, x, y - .28 * k, x + .022 * k, y - .1 * k, x + .045 * k, y - .02 * k, x + .025 * k, y + .1 * k, x + .012 * k, y + .3 * k, x - .012 * k, y + .32 * k, x - .02 * k, y + .14 * k, x - .045 * k, y + .2 * k, x - .042 * k, y + .04 * k])), _b('#bfe3f2', soft([x - .014 * k, y - .2 * k, x, y - .36 * k, x + .016 * k, y - .2 * k, x, y - .05 * k])), _b('#f6d9b8', soft([x - .007 * k, y - .19 * k, x + .001, y - .28 * k, x + .01 * k, y - .19 * k, x + .001, y - .1 * k]))]
paint('SNTIN', 'Tintin on the Moon', 'OO-SNJ', 'BEL', base='#1733a0', eng='#1733a0', wl='#0c1024', win='#0d1a50', text=dict(s='brussels', c='#ffffff', size=.34, x=1.1),
      body=[_b('#0c1230', "M.5 -.1 L1.1 -.1 L1.1 1.2 L.42 1.2 Z"), _b('#cdd3d8', soft([.695, .55, .715, .2, .745, .1, .775, .2, .795, .55, .775, .9, .745, 1.0, .715, .9])), _b('#a4adb5', soft([.72, .5, .735, .4, .745, .52, .732, .62]) + ' ' + soft([.755, .74, .768, .66, .776, .76, .764, .84]))] + _space(.225, .46, 1.25) + stars('#ffffff', ((.52, .2), (.58, .75), (.62, .3), (.86, .4), (.9, .15)), .04), fin=[['f', o[1], '#0c1230'] if i == 0 else o for i, o in enumerate(A['BEL']['fin'])])
paint('CMPAN', 'Panama national team', 'HP-9819CMP', 'CMP', base='#cf1a2b', eng='#cf1a2b', wl='#cf1a2b', win='#3a0c12', text=dict(s='CopaAirlines', c='#ffffff', big=1, size=.36),
      body=[_b('#d9b36a', "M.62 1.2 L.67 .7 L.66 .5 L.72 .42 L.75 .1 L.79 .2 L.84 -.1 L.9 .2 L.87 .5 L.84 1.2 Z")], fin=fin('#cf1a2b') + [['c', "M-.1 -.2 L.02 -.24 L.14 -.2 L.14 .05 C.14 .14 .08 .19 .02 .22 C-.04 .19 -.1 .14 -.1 .05 Z", '#e3c27c', .02], ['c', "M.02 -.12 L.05 -.05 L.12 -.08 L.08 .06 L.05 .12 L-.01 .12 L-.04 .06 L-.08 -.08 L-.01 -.05 Z", '#e3c27c']])
paint('ARSEL', 'Argentina national team', 'LV-KAN', 'ARG', base='#f4f6f8', eng='#f4f6f8', wl='#4cb4e6', text=dict(s='Aerolineas Argentinas', c='#ffffff', big=1, size=.34), body=[_b('#4cb4e6', "M-.02 -.1 L.8 -.1 C.7 .3 .55 .55 .3 .6 L-.02 .66 Z")] + [_b('#8fd0ee', "M%.2f -.1 L%.2f -.1 L%.2f .5 L%.2f .5 Z" % (x + .06, x + .09, x + .02, x)) for x in (.6, .66)],
      fin=fin('#f4f6f8') + [['f', "M%.2f -.2 L%.2f -.2 L%.2f 1.2 L%.2f 1.2 Z" % (x, x + .2, x + .2, x), '#4cb4e6'] for x in (-.1, .3, .7)] + letters('10', '#1a1d24', .34, .02, .12, bold=.08))
for _t, _l, _n in (('9V-SCB', 'SIA', 'SINGAPORE AIRLINES'), ('9A-CAS', 'CTN', 'CROATIA AIRLINES'), ('OE-LBY', 'AUA', 'Austrian'), ('EI-EIB', 'ITY', 'ITA AIRWAYS')): star_alliance(_t, _l, _n)

paint('KLORA', 'Orange Pride', 'PH-BVA', 'KLM', base='#f4f6f8', eng='#f4f6f8', text=dict(s='KLM', c='#ffffff', size=.3, x=.6),
      body=[_b('#00a1de', "M.4 -.1 L1.05 -.1 L1.05 .3 L.84 .5 L.5 .56 Z"), _b('#f4f6f8', "M.42 -.1 L.455 -.1 C.5 .1 .55 .35 .62 .56 L.5 .56 Z"), _b('#c8202c', "M.405 -.1 L.425 -.1 C.47 .1 .52 .35 .59 .56 L.56 .56 Z"), _b('#14306e', "M.44 -.1 L.46 -.1 C.505 .1 .56 .35 .63 .56 L.605 .56 Z"), _b('#f26a1b', "M-.02 -.1 L.405 -.1 C.45 .1 .5 .35 .56 .56 L.1 .6 L-.02 .8 Z")])
_koru = [['c', "M-.1 .22 C-.02 .1 .16 .1 .17 -.02 C.17 -.12 .02 -.12 .03 -.03 C.04 .02 .1 .02 .1 -.02", '#f4f6f8', .035], ['c', "M-.02 -.1 C.0 -.24 .2 -.26 .21 -.14 C.21 -.08 .14 -.07 .13 -.12", '#f4f6f8', .03]]
paint('NZBLK', 'All Blacks', 'ZK-NZE', 'PLAIN', base='#111317', eng='#d9dee3', wl='#111317', win='#3b414a', text=dict(s='AIR NEW ZEALAND', c='#f4f6f8', size=.36, x=.3),
      body=[_b('#e8ebee', ' '.join("M%.3f %.2f C%.3f %.2f %.3f %.2f %.3f 1.1 L%.3f 1.1 C%.3f %.2f %.3f %.2f %.3f %.2f Z" % (x, y, x - .012, y + .2, x - .03, y + .4, x - .06, x - .045, x - .012, y + .42, x + .006, y + .22, x + .012, y + .02) for x, y in ((.68, .5), (.71, .4), (.74, .32), (.77, .26), (.8, .2), (.83, .16), (.86, .12), (.89, .1)))), _b('#e8ebee', "M.6 1.1 C.7 .5 .8 .2 .95 -.02 L.95 .06 C.82 .26 .72 .56 .63 1.1 Z")],
      fin=fin('#111317') + _koru)
def _dots():
    """The desert painting on the back, as cracks and dots on red."""
    o = []
    for i in range(13):
        x = .3 + i * .05; o.append("M%.3f %.2f L%.3f %.2f L%.3f %.2f L%.3f %.2f" % (x, .95 - .03 * i, x + .02, .7 - .02 * i, x + .012, .45, x + .035, .2 if i > 4 else .62))
        o.append("M%.3f %.2f L%.3f %.2f L%.3f %.2f" % (x + .02, .7 - .02 * i, x + .045, .78 - .02 * i, x + .062, .62))
        if i > 4: o.append("M%.3f .45 L%.3f .36 L%.3f .5" % (x + .012, x + .035, x + .056))
    return ' '.join(o)
paint('QFYAM', 'Yam Dreaming', 'VH-ZND', 'QFA', body=[_b('#e8763a', "M.24 1.2 L.27 .62 L.38 .5 L.5 .1 L.6 -.1 L.7 -.1 L.62 1.2 Z"), _b('#c22a24', "M.52 1.2 C.55 .7 .58 .3 .66 -.1 L1.05 -.1 L1.05 1.2 Z"), ['b', _dots(), '#fbe3d0', .007]])
paint('LHRET', 'Super Star retro', 'D-AISZ', 'DLH', base='#f4f6f8', eng='#dfe4e8', wl='#f4f6f8', win='#e8ecf2', text=dict(s='LUFTHANSA', c='#1d4aa0', size=.26, i=1, sp=.25, x=1.0),
      body=[_b('#f9b21b', soft([.03, .55, .06, .26, .14, .28, .2, .56, .14, .92, .06, .9])), _b('#1d4aa0', "M.02 .3 C.05 .22 .09 .28 .13 .34 L.95 .34 L.95 .5 L.16 .5 C.12 .55 .1 .7 .13 .88 L.03 .9 Z"), _b('#15181d', "M-.02 .2 L.022 .2 C.034 .5 .034 .7 .025 1 L-.02 1 Z")],
      fin=fin('#f4f6f8') + [['f', "M-3 .56 L3 .5 L3 .84 L-3 .84 Z", '#1d4aa0'], ['f', "M.1 .7 C.3 .5 .8 .5 1.1 .6 L1.1 .78 C.8 .84 .4 .84 .1 .7 Z", '#f9b21b'], ['c', "M-.08 -.14 L.02 -.1 L.14 -.2 L.07 -.09 L.1 -.05 L.0 -.06 Z", '#1d4aa0']])
paint('LXNOS', 'Red Nose', 'HB-JHJ HB-JPE', 'SWR', body=A['SWR']['body'] + [_b('#d8232a', "M-.05 -.1 L.018 -.1 C.026 .4 .026 .8 .018 1.2 L-.05 1.2 Z")])

# LATAM's fin, copied from a photo: two folded ribbons, white and red.
_lt = pin(((285, 1675), (145, 1720), (118, 1440)))
_LTF = fin('#1b0088') + [_lt('#e4e6ea', 'M 20 1400 L 150 1400 L 150 1452 C 110 1466 90 1476 40 1488 Z'), _lt('#ee1c3c', 'M 40 1490 C 90 1478 110 1468 132 1460 L 160 1500 C 140 1500 110 1504 88 1512 L 50 1520 Z'), _lt('#e4e6ea', 'M 95 1508 C 130 1500 150 1498 160 1498 L 190 1546 C 170 1518 140 1508 95 1512 Z'),
                         _lt('#e4e6ea', 'M 80 1582 C 125 1592 150 1602 185 1602 L 330 1690 L 285 1676 C 220 1690 190 1640 128 1642 L 90 1650 Z'), _lt('#ee1c3c', 'M 90 1616 C 130 1602 150 1604 185 1602 L 212 1634 C 190 1630 160 1634 128 1642 L 90 1652 Z')]
A['LAN'].update(fin=_LTF, body=[['r', 'M -.95 -.4 C -1.1 .1 -1.5 .55 -2.1 1.1 L -1.3 1.1 C -.9 .7 -.3 .5 .6 .42 L 3 .3 L 3 -.4 Z', '#1b0088']])
_hp = back(0, 0, 100)
paint('LAHP', 'Harry Potter', 'CC-BGM', 'LAN', body=[
    ['b', 'M.7 -.2 L.88 -.2 L.88 .6 L.7 .6 Z', '#3a6aa8'], ['b', 'M.29 -.2 C.25 .2 .25 .5 .3 .8 C.36 .62 .42 .7 .47 .78 L.6 .8 L.62 -.2 Z', '#2fa8e0>#1f62c4'], ['b', 'M.3 .8 C.3 .4 .33 .15 .4 -.2 L.46 -.2 C.38 .2 .35 .5 .36 .68 Z', '#7fd4f2'],
    ['b', 'M.43 -.2 C.41 .2 .45 .5 .5 .82 L.7 .9 L.72 -.2 Z', '#2b8fae>#4a3b96'], ['b', 'M.5 .3 C.53 .1 .56 .2 .6 -.05 L.72 -.1 L.72 .5 C.63 .4 .56 .62 .5 .3 Z', '#b04ab0'],
    ['b', 'M.52 1.2 L.56 .5 L.6 .42 L.62 .3 L.64 .4 L.68 .36 L.7 .2 L.715 .32 L.74 .3 L.755 .1 L.77 .3 L.86 .3 L.86 1.2 Z', '#191a3a'],
    ['b', 'M.665 -.2 L.8 -.2 L.8 .26 L.77 .3 L.755 .08 L.74 .3 L.715 .3 L.7 .18 L.68 .34 L.665 .3 Z', '#7a3fa8>#e05aa8'], ['b', 'M.78 1.2 C.81 .9 .775 .7 .81 .45 C.79 .3 .83 .1 .81 -.2 L.88 -.2 L.84 .9 L.8 1.2 Z', '#1f5a3a'],
    *A['LAN']['body'], *stars('#ffe9a8', ((.35, .3), (.42, .2), (.47, .45), (.53, .2), (.6, .15), (.645, .22)), .02)] + letters('Harry Potter', '#e8c25a', .27, -3.05, .84, 'r', slant=.1, bold=.02),
    text=dict(s='LATAM', c='#1b0088', big=1, sp=.05, size=.33))
# SAS at 80: blue all over, three crowns' flags in stripes, and an 80 made of rings.
_b80 = '#0f1fae'
def _bar(x, w, c): return ['b', f('M', x, '-.2 L', x + w, '-.2 L', x + w - .006, '1.2 L', x - .006, '1.2 Z'), c]
paint('SAS80', '80 years', 'LN-RKR', 'SAS', base=_b80, eng=_b80, wl='#2f7fe0', win='#dfe6ff', body=[_bar(x, w, c) for x, w, c in ((.325, .012, '#e8432e'), (.337, .006, '#f4f6f8'), (.343, .012, '#e8432e'), (.36, .012, '#1c4fd0'), (.372, .006, '#f2b632'), (.378, .008, '#1c4fd0'), (.39, .012, '#e8432e'), (.402, .005, '#f4f6f8'), (.407, .006, '#16206e'), (.413, .005, '#f4f6f8'), (.418, .012, '#e8432e'))],
      fin=fin(_b80) + [['c', circle(.08, -.1, -.2), '#f7f9fb', .03], ['c', circle(.14, -.12, .05), '#f7f9fb', .034], ['c', 'M .0 -.13 C .08 -.2 .28 -.18 .28 .04 C .28 .22 .14 .28 .02 .22', '#f7f9fb', .034]] + letters('Celebrating', '#f7f9fb', .07, .2, -.33, slant=.1), text=dict(s='SAS', c='#f7f9fb', big=1, size=.72, i=1))
# Cathay Pacific as it looked from the 1970s, on its first A350 repainted for the 80 years.
_g = '#0f8f55'; _cx = pin(((222, 1662), (415, 1680), (432, 1455)))
paint('CPA80', '80 years, 1970s colors', 'B-LRJ', 'CPA', base='#f7f9fb', eng='#f7f9fb', wl=_g, win='#24443a', text=dict(s='CATHAY PACIFIC', c='#d6262e', big=1, size=.2, y=-.42),
      body=[['b', 'M-.05 .2 C.03 .2 .05 .52 .1 .53 L.7 .5 L1.02 .22 L1.02 .34 L.7 .64 L.12 .7 C.08 .72 .06 .95 .02 1.1 L-.05 1.1 Z', _g]] + [['b', f('M', x - .02, '.28 L', x + .02, '.28 L', x + .02, '.72 L', x - .02, '.72 Z'), '#f7f9fb'] for x in (.735, .765)] + letters('80', _g, .66, -2.62, .74, 'r', bold=.02),
      fin=fin('#f7f9fb') + [_cx(_g, 'M 300 1400 L 600 1400 L 600 1527 L 300 1527 Z'), _cx(_g, 'M 300 1548 L 600 1548 L 600 1586 L 200 1586 Z'), _cx(_g, 'M 150 1612 L 600 1612 L 600 1720 L 100 1720 Z')])
# Starlux with Hajime Sorayama: chrome all over, and the gold twin.
def _chrome(code, name, tails, hi, mid, lo, word):
    paint(code, name, tails, 'SJX', base=mid, eng=mid, wl=mid, win='#2a2d31', text=dict(s='STARLUX  AIRSORAYAMA', c=word, size=.2, sp=.06, big=1),
          body=[['b', 'M-.1 .1 L1.1 .1 L1.1 .3 L-.1 .3 Z', hi], ['b', 'M-.1 .62 L1.1 .55 L1.1 .7 L-.1 .8 Z', lo], ['b', 'M-.1 .8 L1.1 .7 L1.1 .78 L-.1 .9 Z', hi]], fin=fin(f'{hi}>{lo}') + [[o[0], o[1], '#f4f6f8'] for o in A['SJX']['fin'][1:]])
_chrome('SJXAG', 'Airsorayama Silver', 'B-58553', '#d9dde1', '#a4aab0', '#6b7178', '#f7f9fb')
# Emirates since 2023: the flag flows down the fin and along the body, red wingtips.
_ek, _eb = pin(((245, 185), (370, 198), (405, 15))), back(370, 185, 84)
A['UAE'].update(fin=fin('#f7f9fb') + [_ek('#d71a2b', 'M 150 262 C 200 225 235 180 262 160 C 290 130 320 105 345 88 C 335 125 310 150 288 172 C 262 200 235 225 195 262 Z'), _ek('#0f9d4a', 'M 415 8 L 470 8 L 446 46 C 425 72 400 62 380 82 C 360 98 350 106 332 114 C 340 90 352 78 372 62 C 398 46 408 30 415 8 Z'),
    _ek('#16181a', 'M 352 122 C 372 104 392 98 424 72 L 405 122 C 388 142 365 140 338 160 Z'), _ek('#16181a', 'M 306 162 C 316 154 326 152 340 148 C 330 172 318 184 308 198 L 250 205 C 270 190 292 178 306 162 Z')],
    body=[_eb('#d71a2b', 'M 128 268 C 180 235 215 205 244 176 L 262 160 L 330 160 C 280 176 240 225 195 268 Z')], wl='#d71a2b')
# Qatar's oryx, China Airlines' plum blossom: both fins copied from photos.
_qr = pin(((845, 965), (980, 980), (1010, 805)))
_oryx = lambda c, bg: [_qr(c, 'M 888 962 C 874 930 886 902 912 892 C 940 880 985 862 1040 824 L 1040 834 C 1015 852 990 868 968 882 L 1034 846 L 1034 856 L 985 884 L 1034 866 L 1034 876 L 1000 892 L 996 940 L 978 986 L 952 966 C 930 958 912 954 888 962 Z'), _qr(bg, 'M 916 950 C 914 928 924 912 934 898 C 946 906 948 926 940 944 C 934 954 926 956 916 950 Z')]
A['QTR'].update(fin=fin('#d3d7dc') + _oryx('#5c0632', '#d3d7dc'))
_ci = pin(((880, 597), (1010, 605), (1000, 452)))
_five = lambda r, k, a0=0: ' '.join(ring(973 + r * math.sin(a0 + i * 1.2566), 552 - r * math.cos(a0 + i * 1.2566), k) for i in range(5))
A['CAL'].update(fin=fin('#c9b8e8>#f7f9fb') + [_ci('#e2536f', _five(29, 23)), _ci('#f7b9c2', _five(29, 20.5)), _ci('#fbdde0', _five(36, 9)), _ci('#d6284c', _five(15, 3.4, .63) + ' ' + _five(19, 3.2)), _ci('#d6284c', ring(973, 552, 7))])
_ov = lambda c, *v: _b(c, ' '.join(f('M', x - rx, y, 'C', x - rx, y - ry * 1.33, x + rx, y - ry * 1.33, x + rx, y, 'C', x + rx, y + ry * 1.33, x - rx, y + ry * 1.33, x - rx, y, 'Z') for x, y, rx, ry in zip(*[iter(v)] * 4)))
_face = lambda x, y, k=1: [_ov('#1d2536', x - .011 * k, y, .0034 * k, .045 * k, x + .011 * k, y, .0034 * k, .045 * k)]
_pika = lambda x, y, k=1: [_b('#fbd52c', soft([x - .026 * k, y - .2 * k, x - .042 * k, y - .62 * k, x - .01 * k, y - .3 * k]) + ' ' + soft([x + .026 * k, y - .2 * k, x + .042 * k, y - .62 * k, x + .01 * k, y - .3 * k])), _ov('#fbd52c', x, y, .03 * k, .27 * k, x, y + .3 * k, .027 * k, .26 * k), *_face(x, y - .04 * k, k), _ov('#e5392f', x - .02 * k, y + .08 * k, .006 * k, .055 * k, x + .02 * k, y + .08 * k, .006 * k, .055 * k),
      _ov('#2b2b2b', x - .0395 * k, y - .53 * k, .004 * k, .07 * k, x + .0395 * k, y - .53 * k, .004 * k, .07 * k)]
paint('CIPIK', 'Pikachu Jet', 'B-18101', 'CAL', base='#aaa9ea', eng='#f1f2f7', wl='#f7f9fb', win='#4b4a78', text=dict(s='CHINA AIRLINES', c='#ffffff', big=1, size=.2, x=2.6),
      body=[_b('#f0866a>#f3b04a', "M-.02 .66 L.8 .66 C.88 .66 .92 .6 1.02 .3 L1.05 1.2 L-.02 1.2 Z"), *stars('#ffffff', ((.13, .72), (.42, .62), (.5, .3), (.86, .5), (.7, .2), (.92, .35)), .045), _ov('#e23b3b', .205, .3, .024, .22), _b('#35b7c4', "M.225 .02 L.28 .02 L.28 .3 L.225 .3 Z"), _ov('#d8274e', .3, .22, .026, .22), _ov('#f7d02c', .325, .48, .026, .24), *_pika(.245, .56),
            _ov('#f9c9d6', .368, .58, .031, .3), _ov('#ffffff', .357, .55, .009, .1, .379, .55, .009, .1), _ov('#2f86b8', .357, .56, .0055, .07, .379, .56, .0055, .07), _ov('#2b7f95', .6, .5, .055, .46), _ov('#f3ead2', .597, .58, .042, .34), *_face(.592, .42, 1.6), _ov('#f7c6d3', .7, .4, .028, .27), *_face(.7, .38),
            _ov('#f07d6a', .8, .56, .034, .3, .84, .66, .036, .24), _ov('#f9e2c4', .782, .68, .017, .13), *_face(.79, .46, 1.1), _ov('#58b9dc', .85, .5, .014, .1), _ov('#ffffff', .86, .68, .026, .1)])
_mr, _nv, _or3 = '#8a1538', '#1d2740', '#f04e23'
paint('QRF1', 'Formula 1', 'A7-BEL', 'QTR', base='#dcdcd6', text=dict(s='QATAR', c='#7a1232', big=1, size=.5, sp=.05),
      body=[_b(_mr, "M.12 .8 C.17 .9 .2 .62 .24 .74 C.27 .84 .29 .7 .31 .62 L.31 1.0 L.12 1.0 Z"), _b(_nv, "M.12 .88 C.17 .96 .2 .72 .24 .84 C.27 .92 .29 .8 .33 .74 L.33 1.0 L.12 1.0 Z"), _b(_mr, "M.325 .42 L.45 .38 L.45 .5 L.4 .7 L.31 .74 Z"), _ov(_nv, .316, .5, .016, .15), _ov('#c9d2dc', .311, .47, .008, .05),
            _b(_or3, "M.645 .62 L.668 .36 C.674 .3 .68 .27 .69 .27 L.782 .27 L.774 .37 L.7 .37 C.692 .37 .688 .39 .685 .43 L.666 .62 Z M.692 .45 L.766 .45 L.759 .54 L.7 .54 L.692 .62 L.673 .62 L.684 .49 C.686 .46 .688 .45 .692 .45 Z M.79 .27 L.812 .27 L.781 .62 L.759 .62 Z")])
paint('QRF1B', 'Formula 1 by Swizz Beatz', 'A7-BEG', 'QTR', base=_mr, eng=_nv, wl=_nv, win='#f0e6ea', text=dict(s='QATAR', c='#ffffff', big=1, size=.46, sp=.05),
      body=[_b(_nv, "M.27 -.2 L.72 -.2 L.6 .46 L.42 .42 C.36 .4 .31 .2 .27 -.2 Z"), _b(_nv, "M-.02 .86 L.6 .84 L.6 1.2 L-.02 1.2 Z"), _b('#f4f6f8', "M.62 .3 L.74 .3 L.68 .8 L.52 .92 L.56 .55 Z M.77 -.1 L.84 -.1 L.79 .7 L.7 1.0 L.72 .7 Z M.7 .02 L.745 .02 L.74 .18 L.66 .18 Z"), _b(_nv, "M.57 .64 L.7 .56 L.695 .63 L.565 .72 Z")],
      fin=fin(_nv) + _oryx('#f4f6f8', _nv))
paint('EKWIM', 'Wimbledon', 'A6-EOE', 'UAE', body=[_b('#4b2a6e>#14603c', "M.42 -.2 L.82 -.2 L.72 .6 L.45 .6 C.42 .6 .41 .5 .41 .4 Z"), _b('#14603c', "M.62 -.2 L.82 -.2 L.72 .6 L.56 .6 C.6 .4 .62 .1 .62 -.2 Z"), _ov('#e8efe6', .52, .2, .009, .09, .535, .4, .012, .14, .6, .3, .008, .08), _ov('#d6e34a', .575, .16, .006, .055)] + A['UAE']['body'])
_bow = lambda x, y, c: [_b(c, f('M', x, y, 'L', x - .013, y - .13, 'L', x - .013, y + .13, 'Z M', x, y, 'L', x + .013, y - .13, 'L', x + .013, y + .13, 'Z'))]
_hrt = lambda x, y, c, k=1: _b(c, f('M', x, y + .16 * k, 'C', x - .03 * k, y, x - .014 * k, y - .22 * k, x, y - .07 * k, 'C', x + .014 * k, y - .22 * k, x + .03 * k, y, x, y + .16 * k, 'Z'))
_kit = lambda x, y, ear, face='#ffffff', k=1: [_b(ear, f('M', x - .03 * k, y, 'L', x - .031 * k, y - .42 * k, 'L', x - .008 * k, y - .27 * k, 'L', x + .008 * k, y - .27 * k, 'L', x + .031 * k, y - .42 * k, 'L', x + .03 * k, y, 'Z')), _ov(ear, x, y, .033 * k, .3 * k), _ov(face, x, y + .05 * k, .028 * k, .22 * k), *_face(x, y + .05 * k, 1.3 * k), _ov('#f4b52c', x, y + .12 * k, .003 * k, .028 * k)]
paint('EVKIT', 'Hello Kitty and friends', 'B-16740', 'EVA', base='#f7f9fb', eng='#f7f9fb', wl='#f7f9fb', win='#5a6470', text=dict(s='EVA AIR', c='#1ea04a', big=1, size=.26, x=3.0),
      body=[_b('#d84a9b', "M.07 .78 C.2 .74 .4 .84 .6 .76 C.75 .7 .85 .7 .95 .5 L.95 1.2 L.05 1.2 Z"), _b('#7a4fb0', "M.05 .9 C.2 .84 .4 .94 .6 .88 C.75 .84 .85 .8 .97 .6 L.97 1.2 L.05 1.2 Z"), _hrt(.095, .45, '#7fd0ec'), *_kit(.15, .48, '#e9edf2'), *_kit(.225, .46, '#a98be0', k=1.1), _b('#f6c92c', soft([.265, .74, .28, .5, .3, .62, .29, .84])), _hrt(.32, .62, '#7fd0ec'), _hrt(.36, .6, '#ee4b9c'), _ov('#ee4b9c', .33, .86, .02, .09),
            _ov('#f6d64a', .565, .5, .032, .3), _ov('#8a5a2c', .565, .24, .012, .07), *_face(.565, .5, 1.3), *_kit(.635, .48, '#ffffff'), *_bow(.652, .2, '#e5243b'), _hrt(.69, .4, '#ee4b9c'), *_kit(.75, .46, '#f27ba8'), _hrt(.8, .5, '#7fd0ec'), _hrt(.835, .4, '#f6c92c', .8)])
_ev = '#0c8a47'
A['EVA'].update(eng=_ev, fin=fin(_ev) + [['c', circle(.2, .03, -.02), '#f36f21'], ['c', circle(.175, .03, -.02), '#fbf3df'], ['c', 'M .03 -.12 L .13 -.02 L .03 .08 L -.07 -.02 Z', _ev]], body=[[o[0], o[1], _ev if o[2] == '#00573d' else o[2]] for o in A['EVA']['body']])
A['EVKIT']['fin'] = A['EVA']['fin']

# ---- Fourth batch
paint('Y4SUP', 'Superman', 'N542VL', 'VOI', text=dict(s='volaris', c='#e5401f', big=1),
      body=letters('SUPERMAN', '#8a8f98', .12, -7.2, .86, 'r') + [['r', 'M -4.7 .5 C -4.3 .2 -4 .5 -3.7 .16 C -3.6 .4 -3.9 .62 -4.2 .6 C -4.4 .6 -4.5 .74 -4.7 .5 Z', '#d42a2a'], ['r', 'M -3.3 .14 L -2.5 .14 L -2.28 .38 L -2.9 .96 L -3.52 .38 Z', '#c8202a'], ['r', 'M -3.25 .22 L -2.55 .22 L -2.41 .38 L -2.9 .84 L -3.39 .38 Z', '#ffcf2e'],
            ['r', 'M -2.6 .24 L -2.62 .4 L -2.72 .4 C -2.75 .3 -3.05 .28 -3.06 .37 C -3.06 .46 -2.62 .42 -2.62 .56 C -2.64 .66 -2.78 .74 -2.9 .82 L -3.12 .6 L -3.06 .52 C -2.98 .62 -2.82 .62 -2.82 .56 C -2.84 .5 -3.26 .54 -3.26 .38 C -3.24 .24 -2.9 .2 -2.72 .27 Z', '#c8202a']])
paint('EVPTY', 'Sanrio party', 'B-16333', 'EVA', base='#f7f9fb', eng='#f1f3f5', wl='#1ea04a', win='#5a6470', text=dict(s='EVA AIR', c='#1ea04a', big=1, size=.3, x=3.3),
      body=[_b(c, ' '.join(f('M', x, .04, 'L', x + .014, .05, 'L', x + .006, .16, 'Z') for x in xs)) for c, xs in (('#ee4b9c', (.1, .16, .6, .68, .76)), ('#7fd0ec', (.12, .62, .7, .78)), ('#f6c92c', (.14, .19, .64, .72, .8)))]
      + [*_kit(.155, .5, '#d5dae0', k=1.15), *_bow(.172, .22, '#e5243b'), _ov('#f0661f', .125, .72, .012, .1, .15, .9, .012, .08), _ov('#2f86d8', .11, .66, .009, .08, .178, .88, .01, .08), _ov('#f3e27a', .215, .55, .034, .34, .19, .42, .01, .14, .24, .42, .01, .14), _ov('#8a5a2c', .215, .22, .011, .06), *_face(.215, .48, 1.2),
         _b('#16181c', soft([.25, .3, .262, .12, .272, .28, .28, .08, .288, .28, .3, .12, .31, .3, .318, .6, .3, .92, .262, .92, .244, .6])), _ov('#ffffff', .27, .42, .009, .1, .292, .42, .009, .1), _ov('#16181c', .272, .44, .003, .035, .29, .44, .003, .035), _ov('#f4b52c', .281, .56, .008, .05), _hrt(.33, .3, '#ee4b9c', .8),
         _ov('#ee5f98', .6, .46, .036, .36), _ov('#fbe0cc', .6, .6, .026, .2), *_face(.6, .6, 1.2), _b('#ffd43a', 'M.655 .2 L.672 -.02 L.689 .2 Z'), _ov('#2f9bd8', .672, .4, .034, .3), _ov('#fbe0cc', .672, .56, .026, .2), *_face(.672, .56, 1.2), _ov('#5ab84a', .738, .62, .028, .24, .724, .36, .013, .12, .752, .36, .013, .12), _ov('#ffffff', .724, .36, .009, .085, .752, .36, .009, .085), _ov('#16181c', .725, .37, .003, .03, .751, .37, .003, .03), _ov('#ee5f98', .725, .66, .005, .03, .751, .66, .005, .03),
         _ov('#f6c92c', .81, .38, .018, .17), _ov('#ffffff', .81, .38, .01, .09), *stars('#1ea04a', ((.56, .82), (.785, .72)), .13), *stars('#7a4fb0', ((.635, .9),), .12)])
_gr, _gd = '#55b83c', '#1f8a3c'
_leaf = lambda x, y, k, c: _b(c, soft([-.03, .1, -.02, -.25, .012, -.3, .034, -.05, .016, .25, -.016, .28], x, y, k))
paint('NHGRN', 'Green Pokémon Jet', 'JA923A', 'ANA', eng='#f6f7f4', wl='#f6f7f4', win='#46584a', text=None,
      body=[_b(_gr, "M.05 .82 C.16 .8 .3 .92 .42 .98 L.42 1.2 L.03 1.2 Z"), *[_leaf(x, y, k, c) for x, y, k, c in ((.13, .3, .9, '#9ad04a'), (.3, .1, 1, _gr), (.42, .16, 1.1, _gd), (.55, .08, 1, _gr), (.64, .1, .8, '#9ad04a'), (.36, .62, .8, '#9ad04a'), (.47, .52, .8, _gr), (.7, .84, .8, _gr))],
            _b('#2f9a50', soft([.1, .3, .16, .08, .3, .26, .4, .1, .52, .34, .62, .2, .64, .34, .54, .56, .42, .34, .3, .52, .17, .32, .12, .5])), _b('#f1dd4a', "M.15 .22 L.165 .22 L.165 .3 L.15 .3 Z M.3 .34 L.315 .34 L.315 .42 L.3 .42 Z M.42 .2 L.435 .2 L.435 .28 L.42 .28 Z M.52 .4 L.535 .4 L.535 .48 L.52 .48 Z"),
            _ov('#7cc4a4', .215, .56, .03, .28), _ov('#4a9a78', .205, .36, .01, .06), *_face(.215, .5, 1.3), _ov('#c5dc6a', .155, .6, .026, .24), _leaf(.17, .24, .5, _gd), *_face(.153, .56, 1.2), *_pika(.275, .62, 1), _ov('#f4efd8', .53, .66, .028, .22), _ov('#5aa84a', .53, .5, .026, .1), *_face(.53, .64, 1.1), _ov('#e9c23a', .6, .64, .024, .24), _leaf(.6, .3, .55, _gr), *_face(.6, .6, 1),
            *_pika(.755, .58, 1.15), _ov('#a9d36a', .81, .56, .026, .28), _leaf(.82, .22, .5, _gd), *_face(.81, .5, 1.1)] + letters('POKEMON', '#e8b21c', .13, -.55, .45, 'r', bold=.1))
_mc = '#6fb7ea'
_tri = lambda x0, y0, x1, y1, x2, y2: f('M', x0, y0, 'L', x1, y1, 'L', x2, y2, 'Z')
paint('EYMCI', 'Manchester City', 'A6-BND', 'ETD', base=_mc, eng=_mc, wl='#2f6fd0', win='#234a7a', text=dict(s='ETIHAD', c='#f6f9fc', size=.27, sp=.06, x=.9),
      body=letters('MANCHESTER CITY', '#f6f9fc', .27, -4.3, .3, 'r') + [['r', 'M -2.5 1.2 L -1.2 -.2 L 2 -.2 L 2 1.2 Z', '#4a90dc'], ['r', _tri(-2.5, 1.2, -1.75, .39, -1.3, 1.2), '#8cc8f0'], ['r', _tri(-1.2, -.2, -.3, .5, -.2, -.2) + ' ' + _tri(-1.3, 1.2, -.6, .5, -.2, 1.2), '#2b62c4'], ['r', _tri(-1.75, .39, -1.0, .1, -.9, .8), '#6fb0ea'], ['r', _tri(-.3, .5, .5, .1, .4, 1.1), '#1d4aa0'],
            _ov('#f4f7fa', .379, .2, .012, .12), _ov('#4aa0dc', .379, .2, .0095, .095), _ov('#1d3a6a', .379, .2, .005, .05)],
      fin=fin('#4a90dc') + [['c', ' '.join(_tri(*v) for v in q), c] for c, q in (('#1f4fb4', ((-.6, .5, -.3, .1, -.15, .5), (-.05, .1, .2, -.1, .2, .25), (-.1, -.2, .1, -.45, .22, -.2), (.1, -.5, .45, -.5, .3, -.28))), ('#a9d6f5', ((-.3, .1, -.05, .1, -.15, .5), (.2, .25, .2, -.1, .42, .2), (-.1, -.2, .22, -.2, .1, .0), (.3, -.28, .45, -.5, .4, .0))), ('#7cbcee', ((-.15, .5, -.05, .1, .2, .5), (-.25, -.0, -.1, -.2, -.05, .1))), ('#2f74d0', ((.2, .5, .2, .25, .42, .2), (.22, -.2, .4, -.05, .2, -.1))))])

# ---- More from the US: Alaska, Southwest, Delta, American, Hawaiian and JetBlue.
def _bust(c, x, y, k=1.0):
    """A head and shoulders seen from the side, down to the belly."""
    return ['r', f('M', x - .75 * k, 1.3, 'C', x - .7 * k, y + .75 * k, x - .4 * k, y + .62 * k, x - .2 * k, y + .55 * k, 'C', x - .42 * k, y + .35 * k, x - .42 * k, y - .05 * k, x - .1 * k, y - .12 * k, 'C', x + .3 * k, y - .18 * k, x + .42 * k, y + .2 * k, x + .26 * k, y + .48 * k, 'C', x + .5 * k, y + .6 * k, x + .75 * k, y + .75 * k, x + .85 * k, '1.3 Z'), c]
_uk = '#17181c'
paint('ASUNC', 'Our Commitment', 'N492AS', 'ASA', base=_uk, eng=_uk, wl=_uk, win='#7d7a78', text=None,
      body=[['r', 'M-2.6 1.3 C-2.4 .7 -2.2 .2 -2.0 -.2 L.9 -.2 L.3 .3 C-.4 .7 -.9 1 -1.2 1.3 Z', '#6e2a1b'], _bust('#f0a02a', -5.55, .12, 1.05), _bust('#c7461f', -4.7, .02, 1.15), _bust('#8e2f1c', -3.9, .2, 1.0), _bust('#e8792a', -3.1, .1, 1.1), _bust('#d85a20', -2.2, .16, 1.05)]
      + letters('THE TIME IS ALWAYS RIGHT TO', '#f0a02a', .14, -7.75, .2, 'r', bold=.03) + letters('DO WHAT', W, .3, -7.85, .5, 'r', bold=.1) + letters('IS RIGHT.', W, .32, -7.6, .82, 'r', bold=.1),
      fin=fin('#2a2a2e') + letters('Alaska', '#a79a92', .32, .07, .08, slant=.15, bold=.05, turn=-1.15))
_bl = lambda c, *v: ['r', soft(v), c]
paint('ASTS5', 'Toy Story 5', 'N659QX', 'ASA',
      body=A['ASA']['body'] + [_bl('#d6262e', -3.75, .55, -3.6, .25, -3.4, .28, -3.35, .6, -3.5, .85), _bl('#7a4a24', -3.82, .26, -3.55, .06, -3.28, .24, -3.55, .33), _bl('#f1c9a0', -3.66, .3, -3.55, .22, -3.44, .3, -3.55, .46), _bl('#2f5fb0', -3.66, .8, -3.5, .72, -3.36, .8, -3.4, 1.08, -3.62, 1.08),
            _bl('#8a5528', -4.5, .7, -4.35, .3, -4.15, .2, -4.02, .4, -4.1, .86, -4.32, .95), _bl('#5a3315', -4.4, .3, -4.3, .1, -4.2, .22, -4.28, .5), _bl('#d6262e', -5.0, .3, -4.78, .06, -4.55, .28, -4.78, .36), _bl('#f1c9a0', -4.9, .34, -4.78, .26, -4.66, .34, -4.78, .52), _bl('#f4f6f8', -4.98, .62, -4.78, .5, -4.6, .64, -4.64, 1.0, -4.92, 1.0), _bl('#c8323c', -4.84, .56, -4.74, .5, -4.66, .62, -4.72, .8),
            _bl('#ffffff', -3.0, .5, -2.8, .22, -2.55, .3, -2.5, .66, -2.75, .84), _bl('#7ac143', -2.92, .52, -2.76, .42, -2.62, .54, -2.76, .66), _bl('#6a3f98', -2.82, .3, -2.7, .14, -2.58, .28, -2.7, .4),
            _bl('#3fae49', -2.42, .5, -2.3, .3, -2.1, .3, -1.98, .5, -2.05, .78, -2.35, .78), ['r', ring(-2.29, .36, .075) + ' ' + ring(-2.1, .36, .075), '#ffffff'], ['r', ring(-2.28, .36, .035) + ' ' + ring(-2.1, .36, .035), '#14181d']])
_ho, _hr, _hy = '#ee5a24', '#c4232b', '#f6a41f'
paint('ASHOR', 'Horizon Air retro', 'N652MK', 'ASA', base='#f8f7f3', eng='#eef0f1', wl='#eef0f1', text=dict(s='Alaska', c='#14305a', big=1, i=1, size=.6, x=.0),
      body=[['b', f('M-.02', y, 'C.03', y - .14, '.07', y - .2, '.12', y - .2, 'L.82', y - .2, 'C.9', y - .24, '.96', y - .34, '1.02', y - .5, 'L1.02', y - .5 + h, 'C.96', y - .34 + h, '.9', y - .24 + h, '.82', y - .2 + h, 'L.12', y - .2 + h, 'C.07', y - .2 + h, '.03', y - .14 + h, '-.02', y + h, 'Z'), c] for y, h, c in ((.74, .1, _hy), (.83, .13, _ho), (.95, .13, _hr))] + letters('HORIZON AIR', W, .13, -6.75, .74, 'r', bold=.03),
      fin=[['c', circle(.27, .07, -.04), '#f04e23']])
_hrt = lambda x, y, k: f('M', x, y + .5 * k, 'C', x - .2 * k, y + .3 * k, x - .55 * k, y + .05 * k, x - .5 * k, y - .22 * k, 'C', x - .44 * k, y - .52 * k, x - .1 * k, y - .5 * k, x, y - .24 * k, 'C', x + .1 * k, y - .5 * k, x + .44 * k, y - .52 * k, x + .5 * k, y - .22 * k, 'C', x + .55 * k, y + .05 * k, x + .2 * k, y + .3 * k, x, y + .5 * k, 'Z')
paint('SWTCR', 'Triple Crown One', 'N8681M', 'SWA', text=None, eng='#304cb2',
      body=A['SWA']['body'] + [['r', f('M', -6.95 + a, .3, 'C', -6.5 + a, .1, -6.0 + a, 0, -5.6 + a * 1.5, -.12, 'L', -5.25 + a * 1.5, -.12, 'C', -5.9 + a, .12, -6.3 + a, .24, -6.68 + a, .5, 'Z'), c] for a, c in ((.0, SWY), (.16, '#e6eaef'), (.28, SWR))]
      + [['r', _hrt(-7.0, .56, .78), '#e6eaef'], ['r', _hrt(-7.0, .56, .7), SWR], ['r', 'M-7.12 .3 L-6.98 .24 L-6.84 .36 L-6.9 .46 L-6.98 .42 L-6.92 .84 L-7.02 .84 L-7.1 .5 Z', SWY]] + letters('Southwest', W, .22, -1.0, .24, 'r', bold=.05))
_dn, _db, _dl = '#0b2a5b', '#2263ad', '#7fb2e0'
paint('DL100', 'Delta 100 Years', 'N527DN N589DT', 'DAL', eng=_dn, wl=_dn, text=dict(s='DELTA', c=_dn, sp=.1, size=.2, x=-.2),
      body=[['r', f('M', a, '1.3 C', a + 1.0, .95, a + 1.7, .4, a + 2.1, '-.2 L', a + 2.1 + w, '-.2 C', a + 1.7 + w, .5, a + 1.0 + w, 1.0, a + w, '1.3 Z'), c] for a, w, c in ((-6.1, .5, _dn), (-5.4, .28, _dl), (-5.0, .5, _db))]
      + letters('100', _dn, .62, -7.35, .66, 'r', bold=.07) + letters('YEARS', _dn, .16, -7.35, .88, 'r', bold=.03) + [['r', 'M-1.5 1.3 C-1.0 1 -.6 .6 -.4 -.2 L1.5 -.2 L1.5 1.3 Z', _dn]],
      fin=fin(_dn) + [['f', 'M-1 -.2 L.55 -.2 L.18 .5 L.42 1.2 L-1 1.2 Z', _db], ['f', 'M-1 .1 L.32 .24 L.18 .5 L.0 .42 L-1 .3 Z', '#f4f7fa'], ['f', 'M.18 .5 L.42 1.2 L.1 1.2 L.0 .7 Z', _dl]])
_sk = '#10296a'
_wisp = lambda *n: ['r', f('M', n[0], n[1], 'C', *n[2:8], 'C', n[4] + n[8], n[5] + n[9], n[2] + n[8], n[3] + n[9], n[0], n[1], 'Z'), _sk]
paint('DLSKY', 'SkyTeam', 'N3761R', 'DAL', base='#e3e7eb', eng='#e3e7eb', wl=_sk, text=dict(s='SKYTEAM', c=_sk, sp=.06, size=.3, x=.1),
      body=letters('DELTA', _sk, .17, -7.0, .66, 'r', bold=.03) + [_wisp(-4.6, 1.0, -3.6, 1.0, -2.8, .1, -1.6, .16, .1, .16), _wisp(-3.9, 1.1, -3.1, 1.1, -2.4, .3, -1.3, .36, .1, .16), _wisp(-3.2, .16, -2.8, .3, -2.9, .9, -2.4, 1.14, .16, -.06), _wisp(-2.7, .0, -2.3, .3, -2.4, .7, -1.9, .96, .16, -.06), ['r', 'M-1.9 .3 C-1.4 .2 -.9 .1 -.5 -.2 L1.5 -.2 L1.5 .5 C.3 .5 -.6 .5 -1.9 .3 Z', _sk]],
      fin=fin(_sk) + [['c', circle(.17, .03, .0), '#e3e7eb', .018], ['c', 'M-.1 .1 C-.02 -.02 .04 -.1 .15 -.1 C.08 -.04 .03 .04 -.04 .13 Z M-.08 -.04 C.0 -.02 .06 .06 .12 .1 L.08 .13 C.02 .07 -.04 .02 -.1 .02 Z', '#e3e7eb']] + letters('SKYTEAM', '#e3e7eb', .075, .09, -.27, bold=.02))
paint('AA100', 'American 100 Years', 'N840NN', 'AAL', text=dict(A['AAL']['text'], x=1.35), body=[o for o in A['AAL']['body'] if o[0] != 't']
      + letters('1', '#93a0ab', .62, -8.05, .72, 'r', bold=.06) + [['r', 'M-7.86 .74 C-7.86 .4 -7.7 .16 -7.44 .1 C-7.5 .36 -7.62 .6 -7.86 .74 Z', '#1f7fc4'], ['r', 'M-7.76 .76 C-7.56 .62 -7.42 .4 -7.36 .16 C-7.2 .4 -7.3 .76 -7.76 .76 Z', '#d9202a']] + letters('0', '#93a0ab', .62, -6.98, .72, 'r', bold=.06))
paint('AAE25', 'America 250', 'N341MB', 'AAL', body=A['AAL']['body'] + letters('250', '#1f4fb0', .62, -2.7, .84, 'r', bold=.16) + letters('250', '#f4f6f8', .62, -2.7, .84, 'r', bold=.08) + letters('250', '#d9202a', .62, -2.72, .83, 'r', bold=.03))
paint('HAONE', 'oneworld', 'N375HA', 'HAL', text=dict(s='oneworld', parts=[['one', '#2a2a86'], ['world', '#5a5aa6']], big=1, size=.42), body=A['HAL']['body'] + letters('Aloha a puni ka honua', '#8b93a8', .13, -7.2, .78, 'r', slant=.15, bold=.01))
_q = lambda c, *v: ['r', soft(v), c]
paint('JBQUI', 'Quisqueya la Bluebella', 'N599JB', 'JBU', wl='#d9264a',
      body=[['r', 'M-4.6 1.3 C-4.9 .8 -4.7 .2 -4.2 -.2 L2 -.2 L2 1.3 Z', '#7a2f8f'], _q('#f39a1f', -4.7, .6, -4.3, .0, -3.7, .1, -3.6, .7, -4.1, 1.05), _q('#ffd23f', -4.4, .5, -4.1, .18, -3.8, .35, -3.95, .75), _q('#e2273c', -4.12, .5, -4.0, .36, -3.88, .5, -4.0, .66), _q('#e2273c', -3.6, .9, -3.4, .1, -3.0, -.1, -2.8, .5, -3.1, 1.2), _q('#ffffff', -3.35, .55, -3.18, .2, -3.0, .5, -3.15, .9),
            _q('#25a9c9', -2.95, 1.1, -2.7, .55, -2.3, .7, -2.35, 1.2), _q('#f39a1f', -2.85, .2, -2.5, -.1, -2.15, .1, -2.4, .45), _q('#3aa648', -2.3, .8, -2.05, .3, -1.7, .4, -1.75, .95), _q('#ffd23f', -2.05, .6, -1.9, .46, -1.8, .66, -1.95, .76), _q('#ffffff', -1.75, .3, -1.35, -.05, -1.0, .25, -1.35, .55), ['r', 'M-1.65 .26 L-1.1 .16 L-1.1 .22 L-1.65 .32 Z M-1.6 .38 L-1.15 .32 L-1.15 .38 L-1.6 .44 Z', '#1f3fae'],
            _q('#e2273c', -1.6, .85, -1.2, .5, -.8, .6, -1.1, .95), _q('#f39a1f', -.95, .4, -.6, .05, -.2, .2, -.5, .6), _q('#25a9c9', -.5, .75, -.1, .45, .4, .4, .0, .8), _q('#e85a9a', .0, .3, .3, .1, .8, .2, .5, .45)]
      + [['r', d, c, w] for d, c, w in (('M-4.5 1.1 C-4 .9 -3.8 1.2 -3.3 1.05 M-2.7 .5 C-2.4 .6 -2.3 .4 -2.0 .24 M-1.0 .98 C-.7 .8 -.4 .9 -.1 .84', '#ffffff', .05), ('M-3.75 .0 C-3.6 .2 -3.65 .6 -3.8 .9 M-2.55 .95 C-2.4 .8 -2.2 1.0 -1.7 1.02 M-.9 .7 C-.6 .64 -.3 .74 .3 .6', '#1f3fae', .06), ('M-4.6 .3 C-4.4 .1 -4.2 -.05 -3.9 -.02 M-1.9 .12 C-1.8 .2 -1.7 .1 -1.55 .0', '#e85a9a', .06), ('M-3.18 .36 L-3.18 .74 M-3.26 .5 L-3.1 .5 M-3.26 .6 L-3.1 .6', '#1a1c22', .025))],
      fin=fin('#1f3fae') + [['f', 'M-1 .62 L2 .48 L2 .78 L-1 .92 Z', '#f6f8fa'], ['f', 'M.55 -.1 L2 -.1 L2 .56 L.72 .6 C.8 .36 .72 .1 .55 -.1 Z', '#e2273c'], ['c', 'M-.26 .24 C-.12 .1 -.04 -.04 .1 -.12 L.06 .0 L.18 -.04 L.08 .1 L.2 .1 C.08 .22 -.06 .24 -.14 .32 Z', '#f08aa8'], ['c', 'M-.3 .42 C-.1 .34 .1 .38 .3 .26 L.32 .36 C.1 .48 -.1 .44 -.3 .52 Z', '#25a9c9']])

# ---- Seventh batch
paint('ASONE', 'oneworld', 'N491AS', 'ASA', text=None, body=A['ASA']['body'] + letters('one', '#1d2a7a', .62, -7.15, .56, 'r', bold=.07) + letters('world', '#4a4a9a', .62, -5.82, .56, 'r', bold=.0))
_viv = letters('VIVA', '#27a844', .46, -6.75, .5, 'r', slant=.12, bold=.14) + letters('aerobus', '#e0312a', .15, -6.45, .72, 'r', bold=.03)
_vk, _vs = '#111215', '#b9bdc2'
paint('VBRAI', 'Las Vegas Raiders', 'XA-VAK', 'VIV', base='#f7f8f9', eng='#f7f8f9', wl=_vk, win='#3b4048', text=None,
      body=[_b(_vk, "M.66 1.2 L.69 .78 L.715 .86 L.735 .4 L.755 .5 L.775 .12 L.79 .24 L.81 -.2 L1.05 -.2 L1.05 1.2 Z"), _b(_vs, "M.64 1.2 L.67 .86 L.675 1.2 Z M.7 .62 L.712 .3 L.72 .5 Z M.745 .3 L.765 -.05 L.768 .1 Z")] + _viv
           + letters('RAIDERS', _vs, .66, -3.63, .62, 'r', bold=.2) + letters('RAIDERS', _vk, .66, -3.67, .6, 'r', bold=.13),
      fin=fin(_vk) + [['c', 'M -.13 -.2 L .2 -.2 L .2 .06 C .2 .2 .1 .28 .035 .32 C -.03 .28 -.13 .2 -.13 .06 Z', '#d7dade'], ['c', 'M -.09 -.02 C -.09 -.2 .16 -.2 .16 -.02 L .15 .1 C .14 .18 .08 .24 .035 .26 C -.01 .24 -.07 .18 -.08 .1 Z', '#f7f8f9'],
                      ['c', 'M -.1 -.04 C -.1 -.22 .17 -.22 .17 -.04 Z', '#23262b'], ['c', 'M -.09 -.03 L .16 .0 L .16 .03 L .07 .025 C .07 .08 -.02 .08 -.03 .015 L -.09 .0 Z', _vk], ['c', circle(.017, .1, .055), _vk], ['c', 'M -.02 .15 L .09 .15 M .0 .2 L .07 .2', '#23262b', .018]])
_cab, _cay, _car = '#173a8c', '#f5ea7a', '#e0263c'
paint('VBAME', 'Club America', 'XA-VAO', 'VIV', base='#f8f8f4', eng='#e8402c', wl='#e8402c', win='#3b4048', text=None,
      body=[_b('#f8f8f4>' + _cay, "M.3 -.2 L.9 -.2 L.9 1.2 L.24 1.2 Z"), _b(_car, "M.7 1.2 C.735 .8 .745 .4 .765 -.2 L1.05 -.2 L1.05 1.2 Z"), _b('#ee6f9c', "M.7 1.2 C.735 .8 .745 .4 .765 -.2 L.775 -.2 C.757 .4 .75 .8 .718 1.2 Z"), _b(_cab, "M.76 1.2 C.8 .8 .81 .4 .8 -.2 L1.05 -.2 L1.05 1.2 Z")] + _viv
           + letters('CLUB AMÉRICA', _cab, .47, -3.75, .56, 'r', bold=.14),
      fin=fin(_cab) + [['c', circle(.215, .03, .02), '#f3ecc8'], ['c', circle(.18, .03, .02), _cab], ['c', circle(.165, .03, .02), '#f3ecc8'], ['c', 'M .03 -.145 L .03 .185 M -.135 .02 L .195 .02', _cab, .022]] + letters('C', _car, .17, -.045, .08, bold=.16) + letters('A', _car, .17, .11, .08, bold=.16))
_blob = lambda c, e, x, y, k=1: [_ov(c, x, y, .03 * k, .3 * k, x, y + .3 * k, .034 * k, .22 * k), *_face(x, y - .06 * k, 1.1 * k), _ov(e, x, y + .32 * k, .018 * k, .15 * k)]
paint('NHPIK', 'Pikachu Jet', 'JA894A', 'ANA', base='#f7f9fb', eng='#f7f9fb', text=dict(s='ANA', c='#13448f', size=.2, i=1, x=4.0),
      body=[_b('#1c4fa8', "M.8 .3 L.9 .2 L1.05 .1 L1.05 1.2 L.74 1.2 Z"), _b('#2f9a4c', "M.09 .16 C.14 .3 .16 .0 .22 -.2 L.44 -.2 C.43 .2 .4 .6 .32 1.2 L.12 1.2 C.15 .8 .13 .5 .09 .16 Z"), _b('#f6d92f', "M.09 .3 C.13 .1 .16 -.05 .2 -.05 C.27 .0 .25 .35 .2 .55 C.16 .7 .12 .56 .09 .3 Z M.3 .1 C.34 -.1 .4 .0 .4 .3 C.4 .6 .34 .8 .31 .6 Z"), _b('#35b2e8', "M.46 -.2 L.56 -.2 C.55 .3 .6 .5 .66 .5 L.72 1.2 L.5 1.2 C.5 .7 .44 .4 .46 -.2 Z"), _b('#f08a2c', "M.56 .9 C.6 .5 .64 .25 .69 .16 L.71 .4 L.75 .3 C.74 .7 .69 1.0 .62 1.2 L.55 1.2 Z"), _b('#c93a34', "M.6 .0 L.66 -.1 L.665 .22 L.62 .32 Z"),
            *_blob('#7cc36a', '#f3e9b8', .14, .56, .95), *_pika(.255, .52), *_blob('#f08a2c', '#f7e0a6', .335, .5), *_blob('#e9573e', '#f7e0a6', .505, .45, .9), *_blob('#4f9be0', '#f3e9b8', .755, .46, .95), *_pika(.81, .56, .85), _b('#2b2b3a', soft([.052, .5, .06, .38, .066, .5, .072, .4, .08, .5, .073, .6, .066, .56, .059, .62]))])
A['NHPIK']['eng'] = '#f7f9fb'
_fox, _bun, _snk = '#e4762c', '#9aa0ab', '#3f7fae'
paint('CIZOO', 'Zootopia 2', 'B-18055', 'CAL', text=dict(s='CHINA AIRLINES', c='#1c2f7c', big=1, size=.24, x=.9),
      body=A['CAL']['body'] + [_ov(_bun, .125, .5, .017, .2), _b(_bun, soft([.114, .4, .108, .05, .116, .0, .121, .36]) + ' ' + soft([.127, .36, .13, .0, .138, .04, .135, .4])), _ov('#e9ebee', .125, .57, .01, .1), *_face(.125, .46, .8), _b('#26407c', "M.112 .7 L.138 .7 L.142 .98 L.108 .98 Z"), _b(_fox, "M.147 .22 L.158 .34 L.172 .34 L.183 .22 L.184 .52 L.165 .74 L.146 .52 Z"), _ov('#f6e3c6', .165, .6, .01, .1), *_face(.165, .46, .8), _b('#3f8a54', "M.15 .72 L.18 .72 L.186 1.0 L.144 1.0 Z"), ['b', "M.2 .92 C.215 .5 .19 .5 .197 .26", _snk, .02], _ov(_snk, .199, .24, .01, .08),
            _ov('#5c5f68', .665, .46, .018, .22), _ov('#c9ccd2', .665, .54, .01, .1), _b('#5c5f68', "M.647 .36 L.652 .12 L.662 .28 Z M.683 .36 L.678 .12 L.668 .28 Z"), _ov('#5c5f68', .665, .84, .018, .16), _ov('#7a5a44', .72, .52, .018, .2, .72, .84, .02, .16), _ov('#e6d3bd', .72, .6, .01, .08), *_face(.72, .46, .8)] + letters('ZOOTOPIA 2', '#2fa35c', .2, -2.55, .32, 'r', bold=.1))
paint('LAHPB', 'Harry Potter', 'PR-MYA', 'LAN', body=[
    ['b', 'M.46 .95 C.5 .75 .47 .5 .5 .3 C.52 .0 .56 .05 .6 -.2 L.86 -.2 L.8 1.1 L.5 1.1 Z', '#2f8fd0>#7a3fa8'], ['b', 'M.49 .5 C.54 .2 .6 .3 .64 -.05 L.7 -.05 C.67 .5 .6 .7 .52 .82 Z', '#7fd4f2'], ['b', 'M.6 .75 C.63 .45 .66 .6 .69 .35 L.76 .3 L.77 .8 C.7 .9 .65 .9 .6 .75 Z', '#e05aa8'], ['b', 'M.76 -.2 L.88 -.2 L.84 .6 L.75 .5 Z', '#3a2f7c'],
    ['b', 'M.6 1.2 L.62 .82 L.63 .6 L.638 .8 L.65 .74 L.658 .5 L.667 .74 L.68 .74 L.69 .58 L.7 .8 L.72 .86 L.72 1.2 Z', '#20204a'], ['b', 'M.71 1.2 L.735 .62 L.75 .9 L.77 .5 L.79 .85 L.81 .6 L.82 1.2 Z', '#1f5a3a'],
    *A['LAN']['body'], *stars('#ffe9a8', ((.54, .25), (.6, .14), (.69, .2), (.74, .4)), .02)] + letters('Harry Potter', '#e8c25a', .25, -2.05, .3, 'r', slant=.1, bold=.02), text=dict(s='LATAM', c='#1b0088', big=1, sp=.05, size=.33))
_trk = lambda x, y, r: ['b', ' '.join('M%.4f %.3f L%.4f %.3f L%.4f %.3f L%.4f %.3f Z' % sum((((x + q * r / 9.5 * math.sin(i * .7854 + a)), y - q * r * math.cos(i * .7854 + a)) for q, a in ((.18, 0), (.62, -.3), (1, 0), (.62, .3))), ()) for i in range(8)), '#d9202c']
paint('TKTEA', 'Team Turkiye', 'TC-JNB', 'THY', base='#f7f8fa', eng='#f7f8fa', wl='#e30a17', body=[_b('#e30a17', "M.655 1.2 C.69 .8 .7 .3 .7 -.2 L1.05 -.2 L1.05 1.2 Z"), _ov('#f7f8fa', .665, .42, .03, .36), _trk(.665, .42, .48), _ov('#d9202c', .665, .42, .006, .06)] + letters('TÜRKİYE', '#f7f8fa', .2, -1.55, .36, 'r', bold=.1))

# Icelandair's stripe comes in five colors, one for each tail; sky blue is the default.
for _c, _n, _tl, _h in (('ICEYE', 'Yellow stripe', 'TF-ICY TF-ICU', '#f6c70e'), ('ICEMA', 'Magenta stripe', 'TF-ICD TF-ICO', '#e6197f'), ('ICEGR', 'Green stripe', 'TF-ICP TF-ICB', '#2ecb71'), ('ICEMI', 'Mint stripe', 'TF-ICA', '#8fe3cf')):
    paint(_c, _n, _tl, 'ICE', **{q: [[o[0], o[1], _h if o[2] == '#5cc4ee' else o[2], *o[3:]] for o in A['ICE'][q]] for q in ('body', 'fin')})
# Azul's five Disney planes: the character on a white fin, the clothes on the body.
_ink, _skin = '#17181c', '#f7d9b4'
_kc = lambda c, d, *w: ['c', d, c, *w]
def _toon(top, trousers, shoes, beak=0, extra=()):
    """A figure on the fin: shoes, trousers, top, arms, head."""
    return [_kc(shoes, 'M -.2 .43 C -.2 .33 -.04 .33 -.02 .43 Z M .06 .43 C .07 .33 .25 .33 .24 .43 Z'), _kc(_ink if not beak else '#f39a21', 'M -.07 .35 L -.04 .26 M .12 .35 L .09 .26', .03), _kc(top, 'M -.06 .0 L .12 .0 C .17 .1 .17 .18 .15 .22 L -.09 .22 C -.11 .16 -.1 .08 -.06 .0 Z'), _kc(trousers, 'M -.11 .13 L .17 .13 L .18 .29 L .05 .3 L .03 .24 L .0 .3 L -.13 .28 Z'),
            _kc(top, 'M -.05 .05 L -.18 .13 M .12 .05 L .23 -.04', .035), _kc('#ffffff', circle(.045, -.2, .14)), _kc('#ffffff', circle(.045, .25, -.06)), *extra]
def _ears(bow=None):
    o = [_kc(_ink, circle(.095, -.09, -.31) + ' ' + circle(.095, .2, -.29) + ' ' + circle(.135, .05, -.15)), _kc(_skin, circle(.062, .0, -.17) + ' ' + circle(.062, .08, -.17) + ' M -.09 -.09 C -.07 -.17 .15 -.17 .15 -.09 C .12 .0 -.05 .0 -.09 -.09 Z'), _kc(_ink, circle(.02, .01, -.17) + ' ' + circle(.02, .075, -.17) + ' M -.0 -.1 C .0 -.13 .07 -.13 .07 -.1 C .06 -.08 .01 -.08 .0 -.1 Z'), _kc('#c8202c', 'M -.03 -.06 C .02 -.02 .08 -.02 .11 -.06', .018)]
    return o + ([_kc(bow, 'M .05 -.3 L -.08 -.38 L -.08 -.23 Z M .05 -.3 L .18 -.38 L .18 -.23 Z')] if bow else [])
def _duck(cap, lash=0):
    o = [_kc('#ffffff', circle(.14, .04, -.17)), _kc('#cfd6de', circle(.14, .04, -.17), .012), _kc('#7cc4ee', circle(.03, -.0, -.2) + ' ' + circle(.03, .075, -.2)), _kc(_ink, circle(.016, .0, -.19) + ' ' + circle(.016, .075, -.19)), _kc('#f8b51e', 'M -.12 -.1 C -.05 -.16 .1 -.16 .16 -.11 C .13 -.02 -.06 -.0 -.12 -.1 Z')]
    return o + ([_kc(cap, 'M .04 -.31 L -.09 -.39 L -.09 -.25 Z M .04 -.31 L .17 -.39 L .17 -.25 Z')] if lash else [_kc(cap, 'M -.09 -.28 C -.1 -.4 .18 -.4 .17 -.28 Z')])
_goof = [_kc(_ink, 'M -.06 -.24 C -.12 -.1 -.13 .02 -.09 .03 C -.05 .0 -.03 -.1 -.02 -.2 Z M .13 -.24 C .19 -.12 .2 .0 .16 .02 C .12 .0 .1 -.1 .09 -.2 Z ' + circle(.095, .04, -.19)), _kc(_skin, 'M -.12 -.1 C -.08 -.2 .08 -.18 .11 -.1 C .1 -.02 -.08 -.0 -.12 -.1 Z'), _kc('#ffffff', circle(.034, .01, -.21) + ' ' + circle(.034, .075, -.21)), _kc(_ink, circle(.014, .01, -.2) + ' ' + circle(.014, .075, -.2) + ' ' + circle(.03, -.1, -.13)), _kc('#7fb83a', 'M -.03 -.28 L .0 -.43 L .13 -.41 L .13 -.27 Z')]
_wdw = lambda c: letters('Walt Disney World', c, .24, -2.35, .62, 'r', slant=.15, bold=.01)
def _span(c, a, b): return ['b', f('M', a + .012, '-.2 L', b + .012, '-.2 L', b - .012, '1.2 L', a - .012, '1.2 Z'), c]
def _disney(code, name, tail, bands, eng, wl, word, script, more, figure, nose=()):
    paint(code, name, tail, 'AZU', base='#f7f8fa', eng=eng, wl=wl, win='#2b3038', text=dict(s='Azul', c=word, big=1, size=.62, x=.1), body=[_span(*b) for b in bands] + list(more) + _wdw(script) + list(nose), fin=fin('#f7f8fa') + figure)
_beak = [_b('#f8b51e', 'M-.02 .5 L.05 .48 C.085 .52 .09 .62 .07 .68 L-.02 .74 Z'), _b('#9a5b12', 'M.0 .62 C.03 .66 .06 .64 .08 .57 L.08 .585 C.06 .66 .03 .685 .0 .64 Z')]
_grin = [_b(_ink, 'M.012 .66 C.03 .72 .05 .7 .064 .6 L.067 .61 C.053 .73 .03 .76 .012 .69 Z')]
_disney('AZMIC', 'Mickey Mouse', 'PR-YSH', ((_ink, .1, .3), ('#d5202b', .3, .56), ('#f7c017', .56, .78)), '#d5202b', '#d5202b', '#ffffff', _ink, [_ov('#f7c017', .44, .16, .03, .17)], _toon(_ink, '#d5202b', '#f7c017', extra=[_kc('#ffffff', circle(.02, -.02, .19) + ' ' + circle(.02, .08, .19))]) + _ears(), _grin)
_dots2 = [_ov('#ffffff', *sum(((.14 + i * .032, (.15, .5, .85)[(i * 2) % 3], .0075, .075) for i in range(21)), ()))]
_disney('AZMIN', 'Minnie Mouse', 'PR-YJF', (('#d5202b', .1, .8),), '#d5202b', '#d5202b', _ink, _ink, _dots2, _toon('#d5202b', '#d5202b', '#f7c017', extra=[_kc('#ffffff', circle(.016, -.05, .2) + ' ' + circle(.016, .03, .24) + ' ' + circle(.016, .1, .19))]) + _ears('#d5202b'), _grin)
_disney('AZDON', 'Donald Duck', 'PR-YSI', (('#f7c017', .11, .25), ('#d5202b', .25, .29), ('#2a76d2', .29, .56)), '#2a76d2', '#2a76d2', _ink, _ink, [], _toon('#2a5fc0', '#ffffff', '#f39a21', 1, [_kc('#d5202b', 'M .03 .03 L -.06 -.02 L -.06 .08 Z M .03 .03 L .12 -.02 L .12 .08 Z')]) + _duck('#2a5fc0'), _beak)
_flor = lambda x, y: [_ov('#ffffff', *sum(((x + .011 * math.sin(i * 1.0472), y - .1 * math.cos(i * 1.0472), .0062, .06) for i in range(6)), ())), _ov('#f7c017', x, y, .005, .05)]
_disney('AZDAI', 'Daisy Duck', 'PR-YSK', (('#ee8cc4', .13, .57),), '#ee8cc4', '#ee8cc4', _ink, _ink, sum((_flor(*v) for v in ((.16, .25), (.2, .75), (.32, .2), (.36, .72), (.42, .3), (.47, .7), (.52, .3), (.55, .8))), []), _toon('#b77bd4', '#ffffff', '#f39a21', 1) + _duck('#ee5fae', 1), _beak)
_disney('AZGOO', 'Goofy', 'PR-YSR', (('#f58a1f', .1, .3), (_ink, .3, .4), ('#22a5dc', .4, .8)), '#c4d62c', '#22a5dc', '#ffffff', _ink, [_b('#ffffff', 'M.372 .16 L.38 .16 L.38 .36 L.372 .36 Z M.386 .16 L.394 .16 L.394 .36 L.386 .36 Z')], _toon('#f58a1f', '#2a76d2', '#8a5a2c') + _goof, _grin)
# Scoot's Pikachu jet.
A['TGW']['fin'] = fin('#ffd400') + letters('scoot', '#ffffff', .3, .04, .02, bold=.1, turn=-1.05)
paint('TRPIK', 'Pokemon Air Adventures', '9V-OJJ', 'TGW', base='#f7f8f9', eng='#f7f8f9', wl='#ffd400', text=None,
      body=[_b('#ffd400', "M.8 1.2 C.86 .8 .88 .3 .9 -.2 L1.05 -.2 L1.05 1.2 Z"), _b('#f7a823', "M.12 -.2 C.2 .3 .16 .7 .24 1.2 L.29 1.2 C.24 .7 .27 .3 .2 -.2 Z"), _b('#e5393f', soft([.17, .16, .2, -.05, .23, .16, .2, .36])), _b('#6cc24a', soft([.25, .85, .3, .6, .36, .86, .3, 1.1])), _b('#2f8fd8', "M.55 .9 C.6 .6 .66 .8 .7 .5 L.72 .72 C.68 1.0 .62 .9 .57 1.1 Z M.32 .1 C.36 -.05 .4 .1 .42 .0 L.42 .14 C.39 .24 .36 .1 .33 .22 Z"), *stars('#f7a823', ((.08, .7), (.105, .3), (.47, .2), (.52, .7), (.8, .3), (.84, .6)), .06),
            *_blob('#58b9a5', '#e9f2d8', .165, .6, .7), *_pika(.235, .5), *_blob('#e9573e', '#f7e0a6', .305, .45, .8), *_blob('#5f9fe0', '#f3e9b8', .375, .5, .8), *_blob('#9b6fc4', '#e9d8f2', .56, .42, .75), *_blob('#e98fb4', '#ffffff', .635, .4, .75), *_pika(.7, .5, .9), *_blob('#7cc36a', '#f3e9b8', .77, .55, .7)])
# Norwegian: a red tip, and one of its tail heroes in gray on every fin.
_hero = lambda k=1: [['c', 'M -.2 .5 C -.2 .24 -.08 .2 -.03 .16 L -.04 .08 C -.13 .0 -.13 -.18 .03 -.2 C .18 -.2 .2 -.02 .12 .08 L .12 .16 C .22 .2 .32 .26 .34 .5 Z', '#8b939d'], ['c', 'M -.1 -.08 C -.12 -.24 .2 -.28 .18 -.03 L .15 -.04 C .14 -.12 .02 -.14 -.05 -.12 L -.08 .0 Z', '#2a2e35'], ['c', 'M -.2 .5 C -.2 .26 -.1 .22 -.03 .17 L .04 .26 L .12 .17 C .22 .21 .32 .26 .34 .5 Z', '#2a2e35'], ['c', 'M -.045 -.04 L .01 -.04 M .055 -.04 L .11 -.04', '#2a2e35', .018]]
A['NOZ']['fin'] = fin('#f7f8fa') + _hero() + bands('#d81939', a=.86, b=1)
paint('DYFRE', 'Freddie Mercury', 'LN-ENP', 'NOZ', body=A['NOZ']['body'], fin=fin('#f7f8fa') + bands('#23408f', '#7f9ad0', a=0, b=.4) + _hero() + [['c', 'M -.02 .025 C .02 -.01 .06 -.01 .09 .025 L .09 .05 C .06 .03 .02 .03 -.02 .05 Z', '#17181c']] + bands('#d81939', a=.86, b=1))

# ---- Eighth batch
# Etihad's facets: cream, gold, amber and brown.
A['ETD']['fin'] = fin('#f3efe6') + [['c', d, c] for d, c in (('M -.7 .6 L -.12 -.1 L .02 .3 L -.3 .6 Z', '#e4d3a8'), ('M -.12 -.1 L .12 -.42 L .22 -.02 L .02 .3 Z', '#d9a441'), ('M .12 -.42 L .3 -.7 L .5 -.7 L .22 -.02 Z', '#b9762a'), ('M .5 -.7 L .42 .1 L .22 -.02 Z', '#7a4a22'), ('M .22 -.02 L .42 .1 L .2 .5 L .02 .3 Z', '#5d3a1e'), ('M .42 .1 L .36 .7 L .2 .5 Z', '#cf9a3a'), ('M .02 .3 L .2 .5 L .1 .8 L -.12 .6 Z', '#c9a96a'))]
_ball = lambda c, x: [_ov(c, x, .42, .034, .4), _ov('#ffffff', x, .4, .018, .17), _ov(c, x, .4, .015, .14), _b('#ffffff', f('M', x - .016, .62, 'L', x + .016, .62, 'L', x + .016, .66, 'L', x - .016, .66, 'Z'))]
paint('EKGS', 'Grand Slam tennis', 'A6-EUH', 'UAE', text=None, body=A['UAE']['body'] + letters('GRAND SLAM', '#23262b', .17, -6.55, .3, 'r', bold=.12) + letters('TENNIS', '#23262b', .17, -6.55, .47, 'r', bold=.12)
      + _ball('#2148b8', .3) + _ball('#2f8a4a', .37) + [_b('#6b2f8f', "M.365 .8 C.385 .82 .403 .65 .404 .42 L.404 .3 C.4 .5 .385 .68 .365 .8 Z")] + _ball('#d9572b', .44) + _ball('#1f9fc4', .51))
paint('EKNBA', 'NBA', 'A6-EOD', 'UAE', eng='#d3222a', win='#0f1d55', text=None,
      body=[_b('#20399c', "M-.02 -.2 L.72 -.2 C.7 .3 .64 .8 .56 1.2 L-.02 1.2 Z")] + letters('Emirates', '#ffffff', .62, -5.6, .5, 'r', bold=.13) + letters('Emirates', '#d3222a', .62, -5.6, .5, 'r', bold=.03)
      + [_b('#ffffff', "M.545 .04 L.58 .04 L.58 .66 L.545 .66 Z"), _b('#1d428a', "M.548 .07 L.5625 .07 L.5625 .63 L.548 .63 Z"), _b('#c8102e', "M.5625 .07 L.577 .07 L.577 .63 L.5625 .63 Z"), _b('#ffffff', "M.56 .12 L.567 .12 L.567 .2 L.572 .3 L.568 .4 L.574 .6 L.569 .6 L.563 .44 L.556 .6 L.551 .6 L.558 .36 L.553 .26 Z")] + A['UAE']['body'])
paint('QRPSG', 'Paris Saint-Germain', 'A7-BEK', 'QTR', body=A['QTR']['body'] + [_ov('#0b2a63', .44, .36, .014, .17), _ov('#d9232e', .44, .36, .007, .09), _b('#ffffff', "M.439 .3 L.441 .3 L.444 .46 L.436 .46 Z"),
      _b('#1a2f5c', "M.66 .62 L.675 .5 L.7 .52 L.72 .4 L.75 .42 L.757 .56 L.735 .66 L.715 .82 L.7 1.0 L.69 .98 L.7 .78 L.69 .68 L.672 .78 L.655 .92 L.648 .88 Z"), _b('#d9232e', "M.72 .4 L.735 .41 L.735 .66 L.72 .7 Z"), _b('#1a2f5c', "M.75 .44 L.785 .34 L.788 .4 L.757 .53 Z"), _ov('#a87350', .757, .33, .009, .09), _ov('#23262b', .757, .29, .009, .06)])
_bat = lambda x, y: [_b('#23262b', f('M', x - .02, y - .3, 'L', x - .014, y - .18, 'L', x + .014, y - .18, 'L', x + .02, y - .3, 'L', x + .024, y + .05, 'L', x - .024, y + .05, 'Z')), _ov('#e8bd96', x, y + .06, .014, .1), _b('#23262b', f('M', x - .05, 1.1, 'L', x - .028, y + .16, 'L', x + .028, y + .16, 'L', x + .05, 1.1, 'Z')), _ov('#f3c32f', x, y + .34, .012, .07)]
_sup = lambda x, y, hair, suit, cape: [_b(cape, f('M', x - .06, 1.1, 'L', x - .026, y + .1, 'L', x + .026, y + .1, 'L', x + .06, 1.1, 'Z')), _b(suit, f('M', x - .03, 1.1, 'L', x - .024, y + .16, 'L', x + .024, y + .16, 'L', x + .03, 1.1, 'Z')), _ov(hair, x, y - .06, .02, .21), _ov('#f0c8a2', x, y + .02, .015, .15), *_face(x, y, .7)]
_tune = lambda c, m, x, y, k=1: [_b(c, soft([x - .018 * k, y - .1 * k, x - .024 * k, y - .6 * k, x - .01 * k, y - .62 * k, x - .005 * k, y - .15 * k]) + ' ' + soft([x + .005 * k, y - .15 * k, x + .01 * k, y - .62 * k, x + .024 * k, y - .6 * k, x + .018 * k, y - .1 * k])), _ov(c, x, y, .024 * k, .22 * k, x, y + .42 * k, .026 * k, .28 * k), _ov(m, x, y + .07 * k, .017 * k, .11 * k), *_face(x, y - .05 * k, .9 * k)]
paint('EYWB', 'Warner Bros. World', 'A6-BMA', 'ETD', eng='#f1eee6', text=dict(s='ETIHAD', c='#bd8b13', big=1, size=.3, sp=.06, y=-.3, x=.6), body=A['ETD']['body'] + [_b('#2f7fc4', "M.1 .9 C.16 .62 .24 .9 .33 .6 L.36 1.2 L.1 1.2 Z"), *_tune('#8d929a', '#ffffff', .16, .66, .62), *_tune('#d9762b', '#f6d9b0', .215, .68, .6), *_tune('#17181c', '#ffffff', .27, .67, .6),
      _b('#27408f', "M.52 .9 C.6 .5 .7 .8 .8 .2 L.86 .2 C.84 .8 .76 1.2 .7 1.2 L.52 1.2 Z"), *_bat(.6, .5), *_sup(.68, .44, '#17181c', '#2454b8', '#c8202c'), *_sup(.755, .42, '#5a2f1c', '#b51f2a', '#27408f')])
_paw = lambda x, y, k=1: ['c', ' '.join(circle(r * k, x + a * k, y + b * k) for a, b, r in ((0, .02, .034), (-.045, -.025, .017), (-.016, -.05, .017), (.018, -.05, .017), (.047, -.022, .017))), '#7cc0ea']
_dog = lambda c, m, d, x, y, k=1: [_b(d, f('M', x - .022 * k, y, 'L', x - .024 * k, y - .42 * k, 'L', x - .007 * k, y - .2 * k, 'L', x + .007 * k, y - .2 * k, 'L', x + .024 * k, y - .42 * k, 'L', x + .022 * k, y, 'Z')), _ov(c, x, y, .024 * k, .24 * k, x, y + .4 * k, .022 * k, .26 * k), _ov(m, x, y + .09 * k, .016 * k, .12 * k, x, y + .44 * k, .012 * k, .17 * k), *_face(x, y - .06 * k, .9 * k), _ov('#17181c', x, y + .05 * k, .005 * k, .035 * k)]
paint('QFBLU', 'Bluey', 'VH-OQK', 'QFA', body=[_b('#8fd0ee', "M.2 1.2 C.26 .7 .34 .9 .4 .5 C.48 .2 .54 .3 .6 -.2 L1.05 -.2 L1.05 1.2 Z"), _b('#7ac143', "M.5 1.2 C.56 .8 .66 .95 .74 .78 L.84 .74 L.8 1.2 Z"), _ov('#ffffff', .62, .2, .03, .09, .645, .16, .02, .08, .8, .2, .022, .07)] + letters('Bluey', '#3f8fd0', .36, -4.75, .44, 'r', bold=.12)
      + _dog('#6db3e2', '#cfe6f5', '#1f3f78', .5, .5) + _dog('#e58a3c', '#f8dfb0', '#b5541f', .55, .55, .9) + _dog('#e9c878', '#fbf0cf', '#c99a48', .69, .52, .85) + _dog('#2f5fa8', '#a8c8e8', '#17305c', .745, .48, .95) + A['QFA']['body'],
      fin=A['QFA']['fin'] + [_paw(.24, -.38), _paw(.12, -.2, .8), _paw(.02, .3, .8)])

_xmas = lambda x, y, k: sum((_dog(c, q, d, x + i * .033 * k, y, k * .75) for i, (c, q, d) in enumerate((('#6db3e2', '#cfe6f5', '#1f3f78'), ('#2f5fa8', '#a8c8e8', '#17305c'), ('#e9c878', '#fbf0cf', '#c99a48'), ('#e58a3c', '#f8dfb0', '#b5541f')))), []) + [_b('#c8202c', f('M', x + (i * .033 - .02) * k, y + .4 * k, 'L', x + (i * .033 + .02) * k, y + .4 * k, 'L', x + (i * .033 + .02) * k, y + .52 * k, 'L', x + (i * .033 - .02) * k, y + .52 * k, 'Z')) for i in range(4)]
paint('QFBLD', 'Bluey holidays', 'VH-84E', 'QFA', text=dict(s='QANTASLINK', c='#1b1b1b', big=1, size=.24, y=-.3, x=.5), body=_xmas(.19, .62, .8) + A['QFA']['body'])
paint('QFBLF', 'Bluey holidays, Qantas Freight', 'VH-XF5', 'QFA', text=None, body=letters('Bluey', '#7cc6ea', .5, -7.0, .52, 'r', bold=.16) + letters('FREIGHT', '#e0101f', .5, -5.35, .52, 'r', bold=.04) + _xmas(.29, .74, .7) + A['QFA']['body'])
def _mouse(x, y, k, hat, bow=None):
    o = [_ov('#17181c', x - .026 * k, y - .26 * k, .017 * k, .16 * k, x + .026 * k, y - .26 * k, .017 * k, .16 * k, x, y, .028 * k, .26 * k), _ov('#f7d9b4', x, y + .08 * k, .023 * k, .15 * k, x - .008 * k, y - .03 * k, .011 * k, .13 * k, x + .008 * k, y - .03 * k, .011 * k, .13 * k), *_face(x, y - .02 * k, .8 * k), _ov('#17181c', x, y + .07 * k, .007 * k, .035 * k), _b(hat, f('M', x - .034 * k, 1.0, 'L', x - .02 * k, y + .25 * k, 'L', x + .02 * k, y + .25 * k, 'L', x + .034 * k, 1.0, 'Z'))]
    return o + ([_b(bow, f('M', x, y - .27 * k, 'L', x - .018 * k, y - .4 * k, 'L', x - .018 * k, y - .14 * k, 'Z M', x, y - .27 * k, 'L', x + .018 * k, y - .4 * k, 'L', x + .018 * k, y - .14 * k, 'Z'))] if bow else [_b(hat, f('M', x - .014 * k, y - .22 * k, 'L', x, y - .5 * k, 'L', x + .014 * k, y - .22 * k, 'Z'))])
_jb = '#1c9fb5'
paint('JLDSE', 'Jubilee Express', 'JA339J', 'JAL', text=dict(s='JAPAN AIRLINES', c='#111111', big=1, size=.13, y=-.36, x=-.55),
      body=[_b(_jb + '>#0f6f8c', "M.27 -.2 L.76 -.2 C.79 .2 .79 .8 .76 1.2 L.25 1.2 C.225 .8 .235 .3 .27 -.2 Z"), _b('#5fd0dc', "M.25 .9 C.4 .7 .5 1.0 .62 .84 C.7 .76 .74 .9 .775 .8 L.76 1.2 L.25 1.2 Z"), *_mouse(.285, .46, 1.25, '#2c5fb8'), *_mouse(.36, .5, 1.1, '#b46fc4', '#e98fc4'), _ov('#f7f8fa', .42, .5, .02, .2), _ov('#f8b51e', .42, .58, .014, .06), *_face(.42, .44, .7), _ov('#e8a03c', .465, .5, .02, .2, .465, .8, .022, .16), *_face(.465, .46, .7),
            *stars('#ffffff', ((.52, .2), (.56, .55), (.6, .25), (.64, .6), (.5, .75)), .03)] + letters('Sparkling Jubilee', '#ffffff', .13, -3.95, .24, 'r', slant=.1) + letters('25', '#ffffff', .52, -2.35, .58, 'r', bold=.03))

# ---- Condor, Eurowings, Air France, ITA and Garuda, from photos.
_k9 = '#15171b'
_adler = 'M-.03 -.17 L.03 -.185 L.045 -.15 L.02 -.12 L.03 -.08 L.08 -.15 L.15 -.14 L.12 -.1 L.165 -.08 L.12 -.055 L.155 -.02 L.11 -.015 L.13 .03 L.08 .015 L.085 .055 L.03 .03 L.035 .07 L.09 .09 L.1 .13 L.06 .115 L.03 .11 L.06 .17 L0 .145 L-.06 .17 L-.03 .11 L-.06 .115 L-.1 .13 L-.09 .09 L-.035 .07 L-.03 .03 L-.085 .055 L-.08 .015 L-.13 .03 L-.11 -.015 L-.155 -.02 L-.12 -.055 L-.165 -.08 L-.12 -.1 L-.15 -.14 L-.08 -.15 L-.03 -.08 L-.02 -.12 L-.07 -.14 Z'
paint('CFSGE', 'Eintracht Frankfurt', 'D-ASGE', 'CFG', base='#f7f8fa', eng='#f1f2f4', wl='#f1f2f4', win='#3a3f47', text=dict(s='condor', parts=[['con', '#15171b'], ['dor', '#f7f8fa']], big=1, size=.235, x=1.07, y=.62),
      body=[_b(_k9, 'M-.2 -.2 L.035 -.2 L.035 1.2 L-.2 1.2 Z')] + [_b(_k9, f('M', x, '-.2 L', x + .043, '-.2 L', x + .043, '1.2 L', x, '1.2 Z')) for x in (.085, .172, .259, .346, .433, .52, .607, .694, .781, .868)],
      fin=fin('#f7f8fa') + [['c', 'M.2 -2 L3 -2 L3 3 L.2 3 Z', _k9], ['c', ring(0, 0, .225), '#e1111c'], ['c', ring(0, 0, .203), '#f7f8fa'], ['c', _adler, '#e1111c']])
_yb = '#fde100'
paint('EWBVB', 'Borussia Dortmund', 'D-AEWM', 'EWG', base=_k9, eng='#e9ebee', wl=_yb, win='#4a4d54', text=dict(s='Eurowings', c='#ffffff', big=1, size=.3, x=.7),
      body=[_ov('#2b2e35', x, .55, .022, .3) for x in (.2, .3, .36, .5, .56, .86)] + [_ov('#3a3d45', x, .28, .011, .11) for x in (.2, .3, .36, .5, .56, .86)] + letters('MANNSCHAFTSAIRBUS', _yb, .13, -6.15, .62, 'r', bold=.04)
      + letters('BORUSSIA', _yb, .27, -2.6, .36, 'r', bold=.09) + letters('DORTMUND', _yb, .27, -2.55, .66, 'r', bold=.09),
      fin=fin(_yb) + [['f', 'M-3 .52 L3 .2 L3 .34 L-3 .66 Z', _k9], ['f', 'M-3 .8 L3 .48 L3 3 L-3 3 Z', _k9], ['c', ring(.02, -.08, .2), _k9], ['c', ring(.02, -.08, .175), _yb]] + letters('BVB', _k9, .15, .02, -.05, bold=.1) + letters('09', _k9, .12, .02, .06, bold=.1))
paint('AFJON', 'JonOne', 'F-GSQI', 'AFR', body=[_b('#e6402a', 'M.725 .12 L.782 .12 C.776 .3 .768 .42 .757 .52 L.713 .4 Z'), _b('#f7f9fb', 'M.713 .4 L.757 .52 C.752 .58 .748 .62 .744 .66 L.701 .6 Z'), _b('#1f86d6', 'M.705 .5 L.752 .6 C.742 .76 .725 .88 .69 .96 L.655 .96 C.685 .86 .697 .7 .705 .5 Z'),
      *[_b(c, f('M', x, y, 'L', x + .012, y - .1, 'L', x + .016, y - .02, 'L', x + .004, y + .09, 'Z')) for c, x, y in (('#f3b23a', .735, .3), ('#8f1d2a', .755, .28), ('#f7f9fb', .744, .4), ('#0b2f7a', .72, .74), ('#7cc8ee', .705, .86), ('#0b2f7a', .69, .9), ('#f7f9fb', .73, .66))]])
_ice, _sh = '#eef5fb', '#9fc3e6'
def _peaks(c, y, *p): return _b(c, f('M', p[0], 1.02) + ' ' + ' '.join(f('L', a, b + y) for a, b in zip(p[1::2], p[2::2])) + ' Z')
paint('ITOLY', 'Winter Games', 'EI-DSY', 'ITY', body=[_b('#0d4f9f', 'M-.02 .86 L.9 .86 L.9 1.2 L-.02 1.2 Z'), _b(_sh, 'M.07 .9 L.11 .62 L.14 .74 L.19 .5 L.24 .74 L.29 .56 L.35 .8 L.42 .6 L.47 .72 L.54 .46 L.6 .7 L.66 .42 L.72 .62 L.78 .3 L.84 .6 L.88 .5 L.9 .92 Z'),
      _b(_ice, 'M.07 .9 L.11 .62 L.122 .76 L.15 .78 L.19 .5 L.2 .7 L.23 .84 L.29 .56 L.3 .74 L.34 .88 L.42 .6 L.43 .76 L.48 .84 L.54 .46 L.552 .66 L.6 .82 L.66 .42 L.672 .62 L.72 .78 L.78 .3 L.792 .54 L.84 .74 L.88 .5 L.885 .9 Z')],
      fin=[['r', 'M-1.2 .1 L-.75 -.5 L-.6 -.3 L-.35 -.75 L-.15 -.3 L.0 -.4 L.3 .1 Z', _ice]] + [q for q in A['ITY']['fin'][1:]] + [['c', 'M-.12 -.2 C-.06 -.26 .0 -.24 .0 -.18 L.06 -.1 L-.02 -.04 L.05 .06 L-.02 .12 L-.08 .02 L-.12 -.06 Z M-.22 .2 L.1 .06 L.11 .09 L-.21 .23 Z', '#0b2c66'], ['c', ring(-.01, -.28, .035), '#0b2c66']])
A['ITOLY']['fin'] = fin('#0a5fb4') + A['ITOLY']['fin']
_tl, _tm = '#2fb5b0', '#8fdcd6'
_waves = [_b(_tm, 'M-.02 1.2 L-.02 .92 C.1 .66 .2 .86 .32 .72 C.42 .6 .5 .82 .6 .68 C.7 .5 .78 .4 .95 .3 L1.05 1.2 Z'), _b(_tl, 'M.02 1.2 C.1 .74 .2 .98 .34 .8 C.42 .7 .5 .92 .62 .78 C.72 .64 .8 .55 .98 .42 L1.05 1.2 Z')]
_swirl = lambda x, y, r: ['b', f('M', x - r * .1, y, 'C', x - r * .1, y - r, x + r * .13, y - r, x + r * .13, y - r * .1, 'C', x + r * .13, y + r * .4, x + r * .02, y + r * .4, x + r * .02, y), _tm, .012]
paint('GIPIK', 'Pikachu Jet', 'PK-GPY', 'GIA', body=_waves + [_swirl(*v) for v in ((.36, .9, .16), (.5, .96, .14), (.62, .9, .2), (.76, .78, .22), (.86, .7, .22))] + [*_pika(.2, .55, 1.1), *_pika(.71, .55, 1.1)] + letters('POKEMON', '#f2b51c', .15, -9.75, .42, 'r', bold=.1),
      text={**A['GIA']['text'], 'size': .27, 'x': 1.5, 'y': .3})
paint('GIPKM', 'Pokemon', 'PK-GMU', 'GIA', body=_waves + [_swirl(*v) for v in ((.36, .9, .16), (.5, .94, .14), (.86, .7, .2))]
      + [_ov('#8a63c4', .145, .62, .03, .24), _ov('#f3dfae', .143, .56, .02, .14), *_face(.143, .5, 1.1), _ov('#d62a34', .215, .42, .04, .16), _ov('#d62a34', .215, .56, .05, .12), *[_ov('#ffffff', x, y, .006, .04) for x, y in ((.195, .38), (.215, .32), (.235, .42), (.215, .5))], _ov('#3a63b8', .215, .76, .022, .16), *_face(.215, .7, 1),
         _b('#5a50b0', soft([.565, .3, .595, .1, .62, .3, .62, .5, .595, .56, .57, .46])), _ov('#f4f1fa', .6, .26, .014, .12), _ov('#f4f1fa', .605, .44, .01, .07), _ov('#e14a5c', .624, .42, .008, .06), *_blob('#e9573e', '#f7e0a6', .66, .55, .85), *_pika(.72, .54, 1.05), _ov('#e0263c', .775, .5, .022, .2), _b('#ffffff', 'M.753 .5 L.797 .5 C.797 .64 .79 .7 .775 .7 C.76 .7 .753 .64 .753 .5 Z'), _ov('#8ac53f', .815, .52, .02, .18), _ov('#f7c92c', .845, .46, .016, .15)]
      + letters('POKEMON', '#f2b51c', .13, -1.75, .2, 'r', bold=.1), text={**A['GIA']['text'], 'size': .25, 'x': 1.75, 'y': .3})

# ---- Qatar's Champions League and ANA's Eevee jet, from photos.
_ub, _ubd, _um = '#1c49c2', '#12237a', '#7a1238'
paint('QRUCL', 'UEFA Champions League', 'A7-BED', 'QTR', base=_ub, eng='#dfe2e6', win='#0c1a52', text=dict(s='QATAR', c='#ffffff', big=1, size=.55, x=1.0),
      body=[_b(_ubd, 'M.42 -.2 L.8 -.2 L.8 1.2 L.34 1.2 Z'), _b('#2f7ff0', 'M.46 1.2 C.5 .5 .6 .2 .72 .12 C.66 .4 .7 .8 .74 1.2 Z'), _b('#59b4ff', 'M.53 1.2 C.56 .8 .6 .5 .69 .3 C.64 .6 .66 .9 .68 1.2 Z'), _b(_um, 'M.8 -.2 L1.05 -.2 L1.05 1.2 L.765 1.2 Z'),
            *stars('#ffffff', ((.115, .36), (.128, .52), (.102, .52), (.122, .7), (.108, .7)), .05), *stars('#bfe0ff', ((.6, .3), (.64, .55), (.57, .6), (.71, .7)), .04)] + letters('CHAMPIONS', '#ffffff', .1, -1.35, .4, 'r', bold=.06) + letters('LEAGUE', '#ffffff', .1, -1.35, .54, 'r', bold=.06))
def _eevee(x, y, c, ear, k=1.0, ruff='#f3e6c4'):
    """A small fox: long ears, a ruff, a tail."""
    d = lambda *v: soft([x + k * a if i % 2 == 0 else y + k * a for i, a in enumerate(v)])
    return [_b(c, d(.02, .1, .05, -.1, .06, .12, .045, .3, .025, .3)), _ov(c, x + .012 * k, y + .22 * k, .02 * k, .16 * k), _b(ear, d(-.024, -.05, -.036, -.42, -.012, -.16)), _b(ear, d(.004, -.08, .024, -.44, .02, -.06)), _ov(ruff, x, y + .13 * k, .018 * k, .1 * k), _ov(c, x - .002, y, .021 * k, .16 * k), *_face(x - .002, y - .02, .9 * k)]
paint('NHEEV', 'Eevee Jet', 'JA784A', 'ANA', base='#f7f9fb', body=[q for v in ((.09, .55, '#b9793f', '#7a4a22', 1.1), (.155, .5, '#3fa3d8', '#2b6fae', 1), (.22, .52, '#f0a83c', '#d9622a', 1.05), (.285, .5, '#f6d13a', '#e0b11f', 1), (.35, .52, '#d9a6d8', '#9a63b5', 1), (.62, .5, '#3a3a46', '#d9b23a', 1), (.685, .52, '#8fc06a', '#5b8f3c', 1), (.75, .5, '#8fd6ea', '#4a9cc8', 1), (.815, .5, '#f3b6cf', '#e07fa8', .95)) for q in _eevee(*v)])

# ---- JetBlue's Super Mario and Puerto Rico jets and China Eastern's Toy Story, from photos.
_mr, _my, _mo, _mb = '#d8262c', '#f7c62a', '#ee7a24', '#2aa0dc'
def _token(x, y, back_, *inside): return [_ov('#f3b81f', x, y, .0285, .285), _ov(back_, x, y, .0245, .245), *inside]
def _hat(x, y, c, skin='#f3c69a'):
    """A face under a cap."""
    return [_ov(skin, x, y + .04, .016, .15), _b(c, f('M', x - .019, y - .02, 'C', x - .017, y - .22, x + .017, y - .22, x + .019, y - .02, 'Z')), _ov('#ffffff', x, y - .1, .005, .045), *_face(x, y + .02, .6), _b('#3a2214', f('M', x - .011, y + .1, 'C', x - .006, y + .06, x + .006, y + .06, x + .011, y + .1, 'L', x + .006, y + .13, 'L', x - .006, y + .13, 'Z'))]
paint('JBMAR', 'Super Mario', 'N561JB', 'JBU', base=_mb, eng=_mr, wl=_mr, win='#12507a', text=dict(s='jetBlue', c='#ffffff', big=1),
      body=[_b(_mr, 'M-.02 .93 L.3 .95 C.55 .95 .72 .84 .85 .62 C.92 .5 .97 .34 1.05 .1 L1.05 1.2 L-.02 1.2 Z'), _b(_mo, 'M-.02 .87 L.3 .89 C.55 .89 .7 .78 .83 .56 C.9 .44 .95 .28 1.05 .0 L1.05 .1 C.97 .34 .92 .5 .85 .62 C.72 .84 .55 .95 .3 .95 L-.02 .93 Z'), _b(_my, 'M-.02 .83 L.3 .85 C.55 .85 .69 .74 .82 .52 C.89 .4 .94 .24 1.05 -.06 L1.05 .0 C.95 .28 .9 .44 .83 .56 C.7 .78 .55 .89 .3 .89 L-.02 .87 Z'),
            *_token(.4400, .42, '#8fd0f0', *_hat(.4400, .42, _mr)), *_token(.4980, .42, '#bfe6a8', *_hat(.4980, .42, '#2f9a44')), *_token(.5560, .42, '#f6b3cf', _ov('#f2cc55', .5560, .41, .018, .18), _ov('#f8d8bd', .5560, .45, .012, .12), *_face(.5560, .43, .55), _b('#f3b81f', 'M.5470 .27 L.5470 .17 L.5520 .23 L.5560 .16 L.5600 .23 L.5650 .17 L.5650 .27 Z')),
            *_token(.6140, .42, '#f7e07a', _ov('#4fae3f', .6140, .42, .018, .17), _ov('#ffffff', .6110, .52, .012, .08), _ov('#ffffff', .6070, .33, .005, .07, .6180, .33, .005, .07), *_face(.6125, .34, .5)), *_token(.6720, .42, '#a9d8f2', _ov('#f8e3cf', .6720, .5, .013, .12), _ov('#ffffff', .6720, .34, .02, .15), _ov(_mr, .6720, .3, .007, .07, .6590, .38, .004, .05, .6850, .38, .004, .05), *_face(.6720, .49, .5)),
            *_token(.7300, .42, '#f3a54a', _ov('#7a4522', .7300, .4, .019, .19), _ov('#eac08c', .7300, .5, .014, .1), *_face(.7300, .38, .6)), *_token(.7880, .38, '#5a4a8a', _ov('#e9a23a', .7880, .4, .018, .17), _ov('#e8481f', .7880, .24, .014, .07), _ov('#f7e7c4', .7880, .48, .013, .08), *_face(.7880, .36, .6))],
      fin=fin(_mr) + [['c', 'M-.9 .5 L.7 .34 L.7 .38 L-.9 .54 Z M-.9 .58 L.7 .42 L.7 .47 L-.9 .63 Z', _my], *star(_my, .11, -.02, .38)] + [q for i, w in enumerate(('SUPER', 'MARIO')) for q in letters(w, '#17305f', (.11, .155)[i], -.02, -.14 + i * .19, bold=.3) + letters(w, ('#ffffff', _my)[i], (.11, .155)[i], -.02, -.14 + i * .19, bold=.08)])
_fr = ('#e2402c', '#f59a23', '#f7cf2e', '#7a2d8c', '#3aa845', '#f06a4a', '#1fa5b8')
paint('JBISL', 'Isla de Bluencanto', 'N657JB', 'JBU', base='#1d3fc4', eng='#1d3fc4', wl='#1d3fc4', win='#0a1f5c', text=dict(s='jetBlue', c='#ffffff', big=1),
      body=[_b('#1fa5b8', 'M.42 1.2 C.44 .9 .4 .7 .44 .5 C.46 .3 .5 .1 .5 -.2 L1.05 -.2 L1.05 1.2 Z')] + [_ov(_fr[(i * 3 + j * 2) % 7], .455 + i * .044 + (j % 2) * .02, .06 + j * .23, .026, .17) for i in range(12) for j in range(5) if i or j > 1]
      + [_b(c, f('M', x, y - .2, 'C', x + .02, y - .1, x + .026, y + .14, x + .004, y + .3, 'C', x + .012, y + .1, x + .008, y - .06, x, y - .2, 'Z')) for x, y, c in ((.63, .5, '#f7cf2e'), (.65, .52, '#f3b81f'), (.67, .54, '#f7cf2e'), (.8, .36, '#9fd6c8'), (.86, .5, '#3aa845'), (.92, .4, '#1d3fc4'))],
      fin=fin('#2fc0cc') + [['c', f('M', x, y, 'L', x + .34, y - .22, 'L', x + .36, y - .14, 'Z'), c] for x, y, c in ((-.62, .34, '#1d3fc4'), (-.4, .1, '#1779b8'), (-.24, -.14, '#1d3fc4'), (-.06, -.32, '#1779b8'), (-.5, .52, '#3aa845'), (-.08, .3, '#1d3fc4'), (.02, .06, '#1779b8'), (.12, .52, '#3aa845'))]
      + [['c', soft([-.02, -.1, .1, -.2, .2, -.08, .16, .12, .02, .24, -.1, .3, -.02, .08]), '#f7cf2e'], ['c', soft([.02, .02, .14, .0, .12, .18, -.02, .26]), '#e2402c'], ['c', circle(.022, .13, -.1), '#17181c']])
_cl = '#eef9fd'
paint('MUTOY', 'Toy Story', 'B-5976', 'CES', base='#86d0ec', eng='#f1f4f6', wl='#f1f4f6', win='#2a5f78', text={**A['CES']['text'], 'size': .22, 'x': 2.7},
      body=[_ov(_cl, x, y, rx, ry) for x, y, rx, ry in ((.08, .86, .05, .12), (.42, .9, .07, .12), (.62, .78, .05, .1), (.88, .52, .05, .14), (.52, .72, .03, .1))]
      + [_ov('#f4f6f8', .185, .62, .034, .34), _b('#7ac142', 'M.158 .56 L.212 .56 L.206 .78 L.164 .78 Z'), _ov('#6a3f9a', .185, .36, .017, .2), _ov('#f6cfa6', .184, .37, .012, .14), *_face(.184, .34, .6), _ov('#d8262c', .176, .66, .004, .04), _ov('#f4f6f8', .222, .5, .016, .16), _ov('#7ac142', .15, .84, .016, .1)]
      + [q for x, y in ((.255, .56), (.29, .66), (.12, .6)) for q in (_ov('#2f6fc4', x, y + .22, .013, .16), _ov('#8fd14f', x, y, .015, .15), _ov('#ffffff', x - .007, y - .03, .0045, .05, x, y - .05, .0045, .05, x + .007, y - .03, .0045, .05), _ov('#17181c', x - .007, y - .03, .002, .02, x, y - .05, .002, .02, x + .007, y - .03, .002, .02))]
      + [_b('#3a63b8', 'M.735 .78 L.79 .78 L.81 1.02 L.785 1.02 L.765 .88 L.745 1.02 L.72 1.02 Z'), _ov('#f3c62f', .763, .64, .02, .22), _b('#5a3820', 'M.752 .46 L.76 .48 L.756 .84 L.744 .84 Z M.774 .48 L.782 .46 L.786 .84 L.774 .84 Z'), _ov('#f6cfa6', .765, .34, .012, .14), *_face(.765, .32, .6), _b('#8a5a32', 'M.738 .26 C.75 .22 .752 .22 .754 .1 C.76 .04 .77 .04 .776 .1 C.778 .22 .78 .22 .792 .26 C.78 .32 .75 .32 .738 .26 Z'), _b('#d8262c', 'M.756 .46 L.774 .46 L.768 .54 L.762 .54 Z')],
      fin=fin('#d6eef7') + A['CES']['fin'][1:])

# ---- The government's own: Air Force One and Two in the classic paint and the new one, the doomsday plane and Marine One, from photos.
def _usa(x, y, w, h, wave=0.0, lean=0.0):
    """The flag on a fin, its corner at x y; stars toward the nose."""
    r, bl = '#c22635', '#22356f'; at = lambda u, v: (x + u * w - lean * v * h, y + v * h + wave * h * (.5 * u + .5 * u * u * u - 1.1 * u * u + .1) * 2.2)
    def part(u0, u1, v0, v1, c, n=6):
        t = [at(u0 + (u1 - u0) * i / n, v0) for i in range(n + 1)] + [at(u1 - (u1 - u0) * i / n, v1) for i in range(n + 1)]
        return ['c', 'M' + ' L'.join('%.3f %.3f' % q for q in t) + ' Z', c]
    dots = [q for j in range(3) for i in range(4) for q in [at(.05 + .1 * i, .1 + .17 * j)]]
    return [part(0, 1, 0, 1, '#f7f9fb')] + [part(0, 1, k / 7, (k + 1) / 7, r) for k in (0, 2, 4, 6)] + [part(0, .42, 0, 4 / 7, bl, 3)] + [['c', circle(.011 * w / .5, *q), '#f7f9fb'] for q in dots]
_sb, _lb, _gd, _nv, _rd = '#2d5fa5', '#8cc4e6', '#d9b15a', '#14204a', '#b8202f'
_usaw = lambda c, size, x, y: letters('UNITED STATES OF AMERICA', c, size, x, y, 'b', bold=.03)
_seal = lambda x, y: [_ov('#d9b15a', x, y, .0115, .11), _ov('#22356f', x, y, .0095, .09), _ov('#f4f1e2', x, y, .0045, .05)]
paint('USAF1', 'Air Force One', '82-8000 92-9000'.split(), 'GREY', base='#f4f7f9', eng='#5fa9d6', wl='#f4f7f9', win='#2b3642', text=dict(s='UNITED STATES OF AMERICA', c='#22335c', size=.25, sp=.05),
      body=[_b('#c9d2d9', 'M-.02 .84 L.62 .84 L1.05 .4 L1.05 1.4 L-.02 1.4 Z'), _b(_lb, 'M-.1 -.6 L.2 -.6 L.13 .3 C.3 .52 .6 .58 .8 .42 L1.05 .1 L1.05 .2 C.86 .56 .7 .8 .5 .86 L.2 .92 C.1 .92 .03 .9 -.1 .86 Z'),
            _b(_sb, 'M-.1 -.6 L.34 -.6 L.34 -.02 C.26 .0 .2 .06 .16 .2 C.12 .36 .09 .44 .05 .47 L-.1 .5 Z')] + _seal(.165, .7),
      fin=fin('#f4f7f9') + [['f', 'M-3 -1 L.16 -1 L.24 1.2 L-3 1.2 Z', _sb], ['f', 'M.16 -1 L.24 -1 L.3 1.2 L.24 1.2 Z', _gd]] + _usa(-.02, -.3, .42, .24))
_new = lambda gold=.0: [_b(_gd, 'M-.05 .43 L.7 .43 C.84 .43 .95 .3 1.05 .12 L1.05 1.4 L-.05 1.4 Z'), _b(_rd, 'M-.05 .47 L.7 .47 C.84 .47 .95 .34 1.05 .16 L1.05 1.4 L-.05 1.4 Z'), _b(_gd, 'M-.05 .6 L.7 .6 C.84 .6 .95 .47 1.05 .29 L1.05 1.4 L-.05 1.4 Z'), _b(_nv, 'M-.05 .64 L.7 .64 C.84 .64 .95 .51 1.05 .33 L1.05 1.4 L-.05 1.4 Z')]
paint('USAFN', 'Air Force One', '25-3300 N7478D'.split(), 'GREY', base='#f7f9fb', eng=_nv, wl='#f7f9fb', win='#2b3642', text=dict(s='UNITED STATES OF AMERICA', c=_nv, size=.25, sp=.05),
      body=_new() + _seal(.165, .78), fin=fin('#f7f9fb') + _usa(-.24, -.34, .62, .44, wave=.7, lean=.35))
paint('USAF2', 'Air Force Two', ['99-0003'], 'GREY', base='#f7f9fb', eng='#f7f9fb', wl='#f7f9fb', win='#2b3642', text=dict(s='UNITED STATES OF AMERICA', c=_nv, size=.24, sp=.02),
      body=_new() + [_b('#dfe5ea', 'M.05 .93 L.9 .93 L.9 1.3 L.05 1.3 Z')], fin=fin('#f7f9fb') + _usa(-.24, -.34, .62, .44, wave=.7, lean=.35))
paint('USVIP', 'US government', ['98-0001', '98-0002', '99-0004', '09-0015', '09-0016', '09-0017', '01-0015', '01-0040', '01-0041', '02-0042', '02-0201', '02-0202', '02-0203', '05-0730', '05-0932', '05-4613'], 'GREY', base='#f7f9fb', eng='#2f86c4', wl='#f7f9fb', win='#2b3642', text=dict(s='UNITED STATES OF AMERICA', c='#22335c', size=.24, sp=.02),
      body=[_b(_gd, 'M-.1 .36 C.1 .56 .4 .62 .7 .62 C.84 .62 .95 .46 1.05 .3 L1.05 1.4 L-.1 1.4 Z'), _b('#2f86c4', 'M-.1 .4 C.1 .6 .4 .66 .7 .66 C.84 .66 .95 .5 1.05 .34 L1.05 1.4 L-.1 1.4 Z')],
      fin=fin('#f7f9fb') + [['f', 'M-3 -1 L.2 -1 L.2 1.2 L-3 1.2 Z', '#2f86c4'], ['f', 'M.2 -1 L.26 -1 L.26 1.2 L.2 1.2 Z', _gd]] + _usa(-.02, -.28, .4, .23))
paint('USE4B', 'Nightwatch', '73-1676 73-1677 74-0787 75-0125'.split(), 'GREY', base='#f4f6f8', eng='#d5dbe0', wl='#f4f6f8', win='#2b3642', cargo=1, text=dict(s='UNITED STATES OF AMERICA', c='#22335c', size=.25, sp=.05),
      body=[_b('#1d3f7a', 'M-.05 .5 L.8 .5 L1.05 .3 L1.05 .4 L.8 .62 L-.05 .62 Z'), _b('#b9c2ca', 'M-.05 .84 L.8 .84 L1.05 .6 L1.05 1.4 L-.05 1.4 Z')], fin=fin('#f4f6f8') + _usa(-.14, -.3, .44, .25))
paint('USVIG', 'US government', ['97-0400', '97-0401', '99-0402', '99-0404', '01-0028', '01-0029', '01-0030', '01-0065', '01-0076', '06-0500', '09-0525', '11-0550', '18-1942', '18-1947', '20-1941', '20-1949'], 'GREY', base='#f7f9fb', eng='#2f86c4', wl='#f7f9fb', win='#2b3642', text=None, body=A['USVIP']['body'] + letters('UNITED STATES OF AMERICA', '#22335c', .15, -5.6, .24, 'r', bold=.04), fin=A['USVIP']['fin'])
_mg, _mw = '#2c3b2b', '#f4f6f7'
paint('USMC1', 'Marine One', [str(n) for r in ((159350, 159361), (163259, 163268), (169177, 169200)) for n in range(*r)], 'GREY', base=_mg, eng=_mw, wl=_mg, win='#131a16', text=None,
      body=[_b(_mw, 'M.13 -3 L.72 -3 L.7 .18 L.6 .24 L.16 .24 L.13 .2 Z')] + letters('UNITED STATES OF AMERICA', '#f4f6f7', .13, -3.3, .68, 'r', bold=.03), fin=fin(_mg))

# ---- United's mountains, JSX, Korean Air's day one and others, from photos of December 2026.
_poly = lambda c, *v: _b(c, 'M' + ' L'.join('%.3f %.3f' % q for q in zip(v[::2], v[1::2])) + ' Z')
def _hills(c, y0, *v): return _b(c, f('M', v[0], y0, 'L') + ' L'.join('%.3f %.3f' % q for q in zip(v[::2], v[1::2])) + f(' L', v[-2], y0, 'Z'))
def _firs(c, *v): return ['b', ' '.join(f('M', x, y, 'L', x + .007 * k, y + .26 * k, 'L', x - .007 * k, y + .26 * k, 'Z') for x, y, k in zip(v[::3], v[1::3], v[2::3])), c]
paint('UAMTN', 'Mountain Ascent', 'N645SY', 'UAL', body=A['UAL']['body'] + [_b('#8fd6ea', 'M.475 .62 C.56 .5 .62 .34 .7 .16 C.74 .06 .78 -.02 .84 -.2 L1.05 -.2 L1.05 1.3 L.6 1.3 C.55 1.06 .52 .8 .475 .62 Z'),
      _hills('#3d86ad', 1.2, .52, .74, .56, .5, .585, .6, .62, .36, .65, .56, .69, .34, .72, .5, .76, .24, .8, .44, .85, .2, .9, .4, 1.0, .3),
      _poly('#f4f9fc', .56, .5, .57, .545, .562, .6, .553, .57, .547, .58), _poly('#f4f9fc', .62, .36, .632, .43, .624, .5, .614, .45, .606, .48), _poly('#f4f9fc', .69, .34, .702, .4, .694, .47, .684, .42, .677, .44), _poly('#f4f9fc', .76, .24, .775, .33, .764, .41, .753, .35, .743, .39), _poly('#f4f9fc', .85, .2, .867, .28, .855, .37, .842, .31, .833, .33),
      _b('#2aa58a', 'M.55 1.0 C.62 .72 .7 .78 .76 .66 C.82 .56 .9 .58 1.05 .4 L1.05 1.3 L.6 1.3 Z'), _firs('#175a5a', .585, .7, 1, .6, .66, 1.2, .617, .72, 1, .66, .6, 1.3, .675, .64, 1, .73, .54, 1.3, .745, .6, 1, .8, .46, 1.3, .817, .5, 1.1, .87, .4, 1.2)])
_jx = '#c8202c'
paint('JSJON', 'Jonas Brothers', 'N956JX', 'JSX', base='#f4f6f8', eng='#eef1f4', wl=_jx, win='#30353c', text=None,
      body=[_b(_jx, 'M-.05 .7 C.08 .86 .3 .9 .6 .88 C.76 .88 .9 .7 1.05 .4 L1.05 1.3 L-.05 1.3 Z'), _b('#15171c', 'M.13 -.2 L1.05 -.2 L1.05 .42 C.92 .64 .8 .8 .62 .82 L.2 .8 C.16 .6 .14 .3 .13 -.2 Z')]
      + [q for x in (.185, .235, .285) for q in (_ov('#8f1822', x, .5, .02, .4), _ov('#e6b597', x, .38, .009, .13), _b('#2a1c16', soft([x - .01, .34, x, .2, x + .01, .34, x, .29])), _b('#23262d', soft([x - .018, .8, x - .014, .56, x, .5, x + .014, .56, x + .018, .8])))] + letters('JONAS BROTHERS', '#f4f6f8', .34, -5.95, .56, 'r', bold=.03),
      fin=fin('#15171c') + [['c', _heart(.02, .02, .13), '#f4f6f8'], ['c', _heart(.02, .02, .09), '#15171c']] + [['c', 'M.0 -.1 L.02 -.22 M-.03 -.08 L-.08 -.2 M.05 -.1 L.11 -.19 M-.04 .04 L.05 .0 L.0 .1', '#f4f6f8', .025]])
paint('JSRET', '1950s colors', 'N960JX', 'JSX', base='#f4f6f8', eng='#f4f6f8', wl='#f4f6f8', win='#30353c', text=dict(s='FLY JSX AIR', c='#20242b', size=.2, sp=.12, x=1.2, y=.12),
      body=[_b(_jx, 'M.0 .5 C.05 .36 .12 .26 .2 .26 L.8 .26 C.9 .26 .96 .26 1.05 .26 L1.05 .36 C.95 .42 .88 .48 .8 .48 L.2 .48 C.1 .48 .05 .5 .0 .5 Z'), _b('#8f979f', 'M.02 .56 L.8 .53 C.88 .52 .95 .44 1.05 .4 L1.05 .43 C.95 .48 .88 .56 .8 .58 L.02 .6 Z'), _b('#c9d0d6', 'M.0 .8 L.75 .8 C.86 .8 .95 .6 1.05 .45 L1.05 1.3 L.0 1.3 Z')],
      fin=fin(_jx) + letters('X', '#f4f6f8', .5, .05, .2, bold=.0))
paint('JS250', 'Freedom 250', 'N940JX', 'JSX', base='#1c2f86', eng='#1c2f86', wl=_jx, win='#0e1846', text=None,
      body=[_b(c, f('M', .34, a + .32, 'C', .45, a + .1, .6, a - .02, .78, a - .1, 'L 1.05', a - .42, 'L 1.05', a - .3, 'L .8', a + .04, 'C', .64, a + .1, .48, a + .2, .4, a + .42, 'Z')) for a, c in ((.62, '#f4f6f8'), (.73, _jx), (.84, '#f4f6f8'), (.95, _jx), (1.06, '#f4f6f8'), (1.17, _jx))] + letters('Freedom', '#f4f6f8', .26, -9.35, .54, 'r', bold=.02) + letters('250', '#d9b15a', .3, -8.5, .54, 'r', bold=.02),
      fin=fin('#1c2f86') + [['f', f('M-2', a, 'L3', a - .1, 'L3', a, 'L-2', a + .1, 'Z'), c] for a, c in ((.0, _jx), (.1, '#f4f6f8'), (.2, _jx))] + [q for i in range(11) for q in star('#f4f6f8', .035, .04 + .17 * math.sin(i * .5712), .1 - .17 * math.cos(i * .5712))] + star('#f4f6f8', .08, .04, .1))
paint('JSPET', 'Where the pets go', 'N955JX', 'JSX', base='#1d4a8f', eng='#eef1f4', wl='#eef1f4', win='#0f2c58', text=None,
      body=[_b('#eef1f4', 'M-.05 -.2 L.09 -.2 C.1 .3 .12 .7 .16 1.3 L-.05 1.3 Z'), _b('#35b04a', 'M.09 -.2 L.24 -.2 C.2 .3 .23 .7 .28 1.3 L.16 1.3 C.12 .7 .1 .3 .09 -.2 Z'), _b('#5cc6e2', 'M.24 -.2 L.275 -.2 C.235 .3 .265 .7 .315 1.3 L.28 1.3 C.23 .7 .2 .3 .24 -.2 Z'), _poly('#f6c528', .135, .16, .168, .5, .135, .84, .102, .5), _ov('#17181c', .135, .56, .009, .08), _ov('#17181c', .126, .42, .0035, .045, .1325, .37, .0035, .045, .139, .37, .0035, .045, .145, .42, .0035, .045)]
      + letters('where the pets', '#f4f6f8', .3, -6.85, .6, 'r', bold=.03) + letters('GO', '#7ddb4f', .34, -5.22, .58, 'r', bold=.03),
      fin=fin('#1d4a8f') + [['c', soft([-.16, .34, -.1, .02, -.12, -.18, .02, -.3, .16, -.2, .16, .0, .22, .34]), '#c98f56'], ['c', soft([-.12, -.2, -.2, -.02, -.12, .1, -.06, -.1]), '#7a4a26'], ['c', soft([.14, -.22, .24, -.04, .17, .08, .1, -.1]), '#7a4a26'], ['c', soft([-.06, -.02, .02, -.1, .1, -.02, .02, .1]), '#f3e2c8'], ['c', circle(.03, .02, -.05) + ' ' + circle(.022, -.04, -.15) + ' ' + circle(.022, .08, -.15), '#17181c']])
A['VLG'].update(eng='#ffcc00', fin=fin('#eef0f2') + [['c', ' '.join(circle(.012 + .013 * (j / 9), -1.0 + i * .13 + (j % 2) * .065, -.42 + j * .115) for j in range(10) for i in range(12)), '#a9b0b6'], ['c', circle(.028, .02, -.2), '#ffcc00']],
      body=[['r', ' '.join(circle(.018 + .012 * (2 + x), x, y) for x, y in ((-1.6, .5), (-1.4, .36), (-1.4, .64), (-1.2, .22), (-1.2, .5), (-1.0, .08), (-1.0, .36), (-.8, .22), (-.6, .1), (-.6, .36), (-.4, .22))), '#a9b0b6']])
_eb = lambda x, y, hair, coat: [_ov(hair, x, y - .02, .0165, .17), _ov('#eab899', x, y, .011, .125), *_face(x, y - .02, .55), _b(coat, soft([x - .03, .86, x - .022, y + .2, x, y + .13, x + .022, y + .2, x + .03, .86, x, .9]))]
paint('VYEIP', 'Emily in Paris', 'EC-KDG', 'VLG', body=[_b('#d9737a', 'M.18 -.2 L.8 -.2 L.8 1.3 L.18 1.3 Z'), _b('#8f3f63', 'M.18 -.2 L.26 -.2 C.24 .2 .26 .6 .3 1.3 L.18 1.3 Z'), _b('#e8a07a', 'M.45 -.2 L.7 -.2 L.72 .4 C.6 .5 .5 .4 .4 .5 Z'), _b('#2e2458', 'M.18 .82 C.35 .74 .5 .84 .62 .7 C.7 .6 .76 .5 .83 .3 L.83 1.3 L.18 1.3 Z'),
      _b('#4d2f5e', 'M.735 -.2 L.745 -.2 C.747 .2 .757 .5 .775 .8 L.758 .8 C.75 .66 .73 .66 .722 .8 L.705 .8 C.723 .5 .733 .2 .735 -.2 Z')] + _eb(.415, .4, '#3a2119', '#c8283a') + _eb(.46, .36, '#6a3d22', '#f2c5cf') + _eb(.505, .34, '#1f1a1c', '#3a5fa8') + _eb(.55, .32, '#c98f45', '#2b2b33') + _eb(.595, .34, '#3a2a20', '#d9b08a')
      + letters('EMILY', '#ffffff', .24, -5.85, .32, 'r', bold=.03) + letters('IN PARIS', '#ffffff', .24, -5.85, .68, 'r', bold=.03), text=None)
# Asiana became part of Korean Air on 17 December 2026: its aircraft fly as Korean Air, most of them still in their old paint. By registered owner.
paint('KEOZ', 'Asiana', '''HL7578 HL7579 HL7625 HL7626 HL7634 HL7635 HL7640 HL7641 HL7700 HL7732 HL7739 HL7740 HL7741 HL7746 HL7747 HL7754 HL7755 HL7756 HL7771 HL7775 HL7791 HL7792 HL7793 HL7794 HL7795 HL8004 HL8018 HL8038 HL8039 HL8059 HL8060 HL8071 HL8074 HL8078 HL8079 HL8254 HL8256 HL8257 HL8258 HL8259 HL8265 HL8277 HL8278 HL8279 HL8282 HL8284 HL8286 HL8293 HL8308 HL8356 HL8359 HL8360 HL8361 HL8362 HL8364 HL8371 HL8381 HL8382 HL8383 HL8398 HL8399 HL8510 HL8511 HL8521 HL8522 HL8533 HL8534''', 'AAR')
_mid, _sil = '#111b46', '#dfe4ea'
paint('KEBFM', 'Bound for More', 'HL8041', 'KAL', base=_mid, eng=_mid, wl=_mid, win='#070c22', text=dict(s='KOREAN', c=_sil, big=1, size=.5, x=1.1),
      body=[_b('#1f3f9f', 'M.25 1.3 C.4 .7 .52 .9 .62 .62 C.72 .36 .82 .3 1.05 -.1 L1.05 .4 C.88 .7 .76 .72 .66 .94 L.6 1.3 Z'), _b('#2f7fe0', 'M.36 1.3 C.46 .92 .56 .98 .65 .74 C.75 .5 .85 .46 1.05 .12 L1.05 .22 C.87 .56 .77 .6 .67 .84 L.56 1.3 Z')]
      + [['b', ' '.join(circle_b(.3 + (i * .0713) % .68, .06 + (i * .377) % .84, .0014 + .0008 * (i % 3), 11.9) for i in range(48)), '#cfe2ff']],
      fin=fin(_mid) + [['f', 'M-3 .9 C-.4 .7 .2 .4 .6 -.1 L.9 -.1 C.5 .6 .1 1.0 -3 1.3 Z', '#1f3f9f'], ['c', circle(.2, .04, .0), _sil, .035], ['c', 'M.04 -.2 C-.1 -.18 -.1 .0 .04 .0 C.18 .0 .18 .18 .04 .2', _sil, .04]])
_cp, _cr = '#1b458f', '#c4122e'
paint('XQCPL', 'Crystal Palace', 'TC-SMF', 'SXS', base='#f7f9fb', eng=_cp, wl=_cp, text=dict(s='SunExpress', c='#0b2f73', size=.26, x=1.3, y=.4),
      body=[_b(_cp, 'M-.02 .84 L.8 .86 C.9 .8 .95 .7 1.05 .6 L1.05 1.3 L-.02 1.3 Z'), _b(_cp, soft([.77, .2, .8, .06, .86, .0, .95, .06, 1.02, .3, .9, .74, .81, .8, .84, .55])), _b('#f7f9fb', soft([.775, .3, .8, .14, .84, .16, .85, .34, .825, .46, .8, .44])), _b('#f2b632', 'M.8 .24 C.782 .28 .774 .38 .779 .52 C.785 .44 .794 .42 .812 .42 Z'), _ov('#17181c', .82, .25, .0035, .04), _b(_cr, soft([.8, .84, .83, .66, .88, .6, .97, .5, .92, .74, .85, .94]))]
      + letters('SOUTH LONDON & PROUD', _cr, .17, -3.8, .27, 'r', bold=.02),
      fin=fin(_cp) + [['f', f('M', a, 1.15, 'C', a + .1, .7, a + .3, .3, a + .62, -.1, 'C', a + .4, .4, a + .28, .8, a + .16, 1.15, 'Z'), c] for a, c in ((-.5, '#f7f9fb'), (-.1, '#f7f9fb'), (.28, _cr), (.62, '#f7f9fb'))])
_ck = lambda x, y, c='#fbfaf7', ears=0, k=1.0: ([_ov(q, x + d * k, y - .3 * k, r * k, .17 * k) for d in (-.008, .008) for q, r in (('#6b5a50', .0055), (c, .0035))] if ears else [_ov('#6b5a50', x - .014 * k, y - .17 * k, .007 * k, .07 * k, x + .014 * k, y - .17 * k, .007 * k, .07 * k)]) + [_ov('#6b5a50', x, y, .0245 * k, .235 * k), _ov(c, x, y, .022 * k, .212 * k), *_face(x, y, .75 * k)]
_fw = lambda x, y, c: [_ov(c, *[v for q in _bloom5(x, y, .006) for v in q]), _ov('#f7d25a', x, y, .003, .03)]
paint('NHCHI', 'Chiikawa Jet', 'JA609A', 'ANA', base='#f7f9fb', body=_ck(.17, .62) + _ck(.23, .6, '#cfe3f5') + _ck(.29, .62, '#efd3a0', 1) + _ck(.64, .58, '#efd3a0', 1) + _ck(.71, .56, '#cfe3f5') + _ck(.8, .5, '#c99a63')
      + [q for x, y, c in ((.13, .7, '#3f7fd0'), (.2, .9, '#7db4e6'), (.335, .55, '#3f7fd0'), (.37, .78, '#7db4e6'), (.47, .74, '#e58a3a'), (.57, .38, '#d9502f'), (.59, .76, '#f0b03a'), (.68, .8, '#d9502f'), (.755, .74, '#e58a3a'), (.85, .6, '#f0b03a')) for q in _fw(x, y, c)],
      text=dict(s='ANA', c='#13448f', size=.24, i=1, x=1.5, y=.02))
_mq = '#6d1238'
paint('QRAER', 'Aerospace Delivered', 'A7-BTL', 'QTR', base=_mq, eng=_mq, wl=_mq, cargo=1, win='#3d0820', text=dict(s='QATAR CARGO', c='#f4f1ee', big=1, size=.4, x=1.4),
      body=[_b('#c6ccd2', 'M.655 .3 L.675 .2 L.74 .18 L.78 .3 L.82 .34 L.84 .5 L.8 .62 L.74 .74 L.675 .72 L.655 .6 Z'), _b('#8d959d', 'M.655 .3 L.675 .2 L.675 .72 L.655 .6 Z M.7 .2 L.708 .2 L.708 .73 L.7 .73 Z M.742 .2 L.75 .22 L.75 .72 L.742 .73 Z'), _b('#5d666f', 'M.78 .34 L.82 .37 L.82 .55 L.78 .6 Z M.68 .56 L.74 .56 L.74 .66 L.68 .66 Z'), _b('#eef1f4', 'M.68 .26 L.736 .25 L.736 .32 L.68 .33 Z')]
      + letters('AEROSPACE', '#f4f1ee', .12, -3.75, .13, 'r', bold=.01) + letters('DELIVERED', '#f4f1ee', .12, -3.75, .25, 'r', bold=.01), fin=fin(_mq) + _oryx('#f4f1ee', _mq))
_tq = '#1f9a94'
def _doodle(i, x, y):
    """What children draw, as thin lines: a person, a house, a star, a cloud."""
    d = (circle(.05, x, y - .12) + ' ' + f('M', x, y - .07, 'L', x, y + .06, 'L', x - .05, y + .15, 'M', x, y + .06, 'L', x + .05, y + .15, 'M', x - .07, y - .01, 'L', x + .07, y - .01), f('M', x - .1, y + .13, 'L', x - .1, y - .03, 'L', x, y - .15, 'L', x + .1, y - .03, 'L', x + .1, y + .13, 'Z M', x - .02, y + .13, 'L', x - .02, y + .03, 'L', x + .04, y + .03, 'L', x + .04, y + .13),
         star('', .13, x, y)[0][1], f('M', x - .14, y + .07, 'C', x - .2, y - .06, x - .06, y - .12, x - .03, y - .04, 'C', x, y - .14, x + .16, y - .1, x + .13, y + .07, 'Z'))[i % 4]
    return ['r', d, _tq, .022]
paint('WSMAW', 'Make-A-Wish', 'C-GWJN', 'WJA', text=None, body=A['WJA']['body'] + letters('WESTJET', '#16264f', .42, -6.65, .36, 'r', bold=.03)
      + [_b('#2747a0', 'M.118 .62 L.158 .58 L.158 .76 L.118 .78 Z'), _b('#ffffff', 'M.124 .66 L.152 .64 L.152 .69 L.124 .71 Z')] + [_doodle(i, -6.65 + i * .32, .7 + .05 * (i % 2)) for i in range(5)] + [_doodle(i, -4.75 + i * .36, .18 + .03 * (i % 2)) for i in range(9)] + [_doodle(i + 2, -4.1 + i * .37, .68 + .04 * (i % 2)) for i in range(7)])
paint('ZTSAN', "Santa's Lapland", 'G-POWU', 'PLAIN', base='#f7f9fb', eng='#f7f9fb', wl='#f7f9fb', text=dict(s="SANTA'S LAPLAND", c='#d2203c', size=.34, sp=.03, x=1.6, y=.18), body=letters('A CHRISTMAS', '#d2203c', .13, -2.9, .17, 'r', bold=.03) + letters('LIKE NO OTHER', '#d2203c', .13, -2.9, .32, 'r', bold=.03),
      fin=fin('#4a3f8f>#d2203c') + [['c', circle(.17, .06, .08), '#e0263c'], ['c', circle(.17, .06, .08), '#f7d9dc', .014]] + letters('S', '#ffffff', .24, .06, .16, bold=.03) + [['c', 'M.05 -.09 L.05 -.16 M.02 -.16 L.08 -.16', '#f7d9dc', .02]])
paint('EKRUG', 'Rugby World Cup 2027', 'A6-EVH', 'UAE', body=A['UAE']['body'] + [_b('#e2452f', 'M.485 .0 L.735 .04 C.72 .3 .73 .5 .75 .66 L.7 .72 C.62 .7 .55 .7 .5 .62 C.48 .4 .48 .2 .485 .0 Z'), _ov('#f7f3ea', .705, .26, .026, .25), _ov('#1c9a9f', .694, .18, .008, .12, .717, .36, .008, .12), _ov('#e2452f', .705, .26, .008, .08)]
      + letters('RUGBY', '#f7f3ea', .11, -3.6, .15, 'r', bold=.01) + letters('WORLD CUP', '#f7f3ea', .11, -3.6, .27, 'r', bold=.01) + letters('AUSTRALIA 2027', '#f7f3ea', .08, -3.6, .35, 'r', bold=.0))

# ---- New since September 2026, from photos.
_fg, _fl = '#1c7a3c', '#9fd24a'
paint('DAHFX', 'Desert fox', '7T-VLA 7T-VLB', 'DAH', base='#f7f9fb', eng='#c8202c', wl=_fg, text=dict(s='AIR ALGERIE', c='#c8202c', size=.26, x=3.1, y=.12),
      body=[_b(_fl, 'M-.05 -.2 L.17 -.2 C.16 .1 .12 .35 .03 .52 L-.05 .55 Z'), _b(_fg, 'M-.05 .55 L.03 .52 C.12 .35 .16 .1 .17 -.2 L.3 -.2 C.29 .3 .24 .9 .16 1.3 L-.05 1.3 Z'), _b('#c8202c', 'M.3 -.2 L.335 -.2 C.33 .3 .29 .8 .22 1.3 L.16 1.3 C.24 .9 .29 .3 .3 -.2 Z')]
      + [_b(_fg, ' '.join('M%.3f 1.3 C%.3f 1.0 %.3f .8 %.3f %.2f C%.3f .9 %.3f 1.0 %.3f 1.3 Z' % (x, x + .008, x + .026, x + .046, y, x + .05, x + .055, x + .06) for x, y in ((.46, .72), (.5, .6), (.54, .7), (.62, .62), (.66, .5), (.7, .6), (.78, .42), (.82, .28), (.86, .36), (.92, .1), (.95, -.02))))],
      fin=fin('#dcebb4') + [['f', 'M-3 .7 L-.2 .86 L.1 .7 L.4 .88 L.7 .68 L3 .8 L3 2 L-3 2 Z', _fg], ['f', 'M-3 -1 L3 -1 L3 .12 L.7 .02 L.4 .14 L.2 .02 L-3 .1 Z', _fg],
      ['c', soft([-.17, -.02, -.2, -.36, -.03, -.14]) + ' ' + soft([.17, -.02, .2, -.36, .03, -.14]), '#3f9a3e'], ['c', soft([-.13, -.06, -.16, -.27, -.05, -.13]) + ' ' + soft([.13, -.06, .16, -.27, .05, -.13]), '#14552b'],
      ['c', soft([0, -.17, .13, -.12, .19, .05, .1, .2, 0, .32, -.1, .2, -.19, .05, -.13, -.12]), '#6cb83d'], ['c', soft([-.17, .06, -.07, .08, -.015, .24, -.08, .23]) + ' ' + soft([.17, .06, .07, .08, .015, .24, .08, .23]), '#f4f8e6'], ['c', soft([0, -.12, .03, .05, 0, .2, -.03, .05]), '#c8e58a'],
      ['c', circle(.026, -.08, .03) + ' ' + circle(.026, .08, .03), '#12331d'], ['c', circle(.03, 0, .26), '#12331d']])
_kn, _kd = '#5fb9e4', '#0c2a5c'
paint('KENEW', 'New look', 'HL8092 HL8515', 'KAL', base=_kn, eng='#eef1f4', wl=_kn, win='#1d4a63', text=dict(s='KOREAN', c=_kd, big=1, size=.52, x=1.1), body=[_b('#eef0ee', 'M-.05 .8 C.1 .74 .3 .72 .6 .72 C.78 .72 .9 .6 1.05 .42 L1.05 1.3 L-.05 1.3 Z')],
      fin=fin('#7cc9ea') + [['c', 'M.02 -.2 C-.2 -.2 -.24 .1 -.06 .1 C.08 .1 .02 -.06 .14 -.04 C.26 -.02 .2 .22 .0 .22', _kd, .05]])
_cy, _cb = '#ffd21f', '#1c4f9e'
def _girl(x, y, k=1.0): return [_b('#2a2440', soft([x - .03 * k, y - .12 * k, x - .006 * k, y - .24 * k, x + .03 * k, y - .12 * k, x + .07 * k, y - .16 * k, x + .1 * k, y - .02 * k, x + .04 * k, y + .08 * k])), _ov('#f2c39c', x, y, .018 * k, .17 * k), *_face(x - .003, y - .01, .6 * k), _b('#f2c39c', soft([x + .02 * k, y + .1 * k, x + .06 * k, y + .06 * k, x + .13 * k, y + .22 * k, x + .06 * k, y + .32 * k])),
      _b('#e8533f', soft([x + .06 * k, y + .08 * k, x + .13 * k, y + .1 * k, x + .17 * k, y + .3 * k, x + .08 * k, y + .34 * k])), _b('#f2c39c', soft([x - .1 * k, y + .22 * k, x - .02 * k, y + .2 * k, x + .05 * k, y + .14 * k, x + .03 * k, y + .24 * k, x - .06 * k, y + .3 * k]))]
paint('CEBDR', 'Dreamer Plane', 'RP-C4137 RP-C3915', 'CEB', base='#2ba9dc', eng='#f4f6f8', wl=_cy, win='#134a78', text=None,
      body=[_b('#eef4f8', 'M-.05 -.2 L.02 -.2 L.02 1.3 L-.05 1.3 Z'), _b(_cy, 'M.06 1.3 C.14 .7 .24 1.05 .34 .84 C.46 .6 .56 1.0 .68 .72 C.78 .5 .86 .6 1.05 .2 L1.05 1.3 Z'), _b('#35a457', 'M.3 1.3 C.36 .86 .42 .92 .5 .82 C.54 .95 .56 1.05 .6 1.3 Z M.66 1.3 C.72 .8 .78 .86 .84 .66 C.86 .9 .86 1.1 .86 1.3 Z'), _b(_cb, soft([.17, .1, .24, .02, .33, .04, .4, .2, .39, .5, .31, .62, .21, .6, .165, .4])),
      _b('#ffffff', soft([.46, .2, .49, .08, .52, .14, .55, .06, .58, .2, .55, .28, .48, .28]) + ' ' + soft([.88, .02, .9, -.06, .93, .0, .95, .08, .9, .12]))] + letters('cebu pacific', _cy, .3, -7.5, .44, 'r', bold=.03) + _girl(.66, .34) + stars('#fff3b0', ((.44, .4), (.6, .12), (.62, .5), (.84, .3), (.13, .2), (.12, .62)), .05),
      fin=fin(_cy) + [['f', 'M-3 .9 C-.2 .7 .3 .3 .8 -.2 L1.2 -.2 C.9 .4 .4 .9 -3 1.4 Z', '#f7f9fb'], ['f', 'M-3 1.1 C0 1.0 .5 .7 1.2 .1 L1.2 .4 C.8 .9 .2 1.2 -3 1.5 Z', '#2ba9dc']])
_tl = '#16b3b0'
paint('GBCHK', 'Checkers Sixty60', 'ZS-GAC', 'PLAIN', base=_tl, eng='#f7f9fb', wl='#f7f9fb', win='#0d5f5e', text=None, body=[_b('#f1efe6', 'M-.05 -.2 L.1 -.2 C.13 .2 .15 .5 .22 .74 C.4 .9 .7 .9 1.05 .5 L1.05 1.3 L-.05 1.3 Z')] + letters('lift', W, .62, -6.4, .62, 'r', slant=.25, bold=.02)
      + letters('Checkers', W, .17, -2.1, .2, 'r', bold=.02) + letters('SIXTY60', W, .3, -2.0, .54, 'r', bold=.02) + [['r', circle(.09, -5.05, .42) + ' ' + circle(.09, -4.75, .42) + ' M-5.05 .42 L-4.96 .24 L-4.8 .24 L-4.75 .42 M-4.96 .24 L-4.88 .4 L-5.05 .42', '#17191c', .03], ['r', circle(.055, -4.93, .0), '#17191c'], ['r', 'M-5.0 .06 L-4.88 .06 L-4.84 .26 L-4.98 .26 Z', '#1f8f8c']],
      fin=fin(_tl) + letters('l.', W, .7, .04, .26, slant=.25, bold=.02))
_ar = '#c4122e'
def _player(x, shirt, skin='#8a5a3c', hair='#1d1a1a', y=.24): return [_b(shirt, soft([x - .024, .8, x - .02, y + .2, x, y + .14, x + .02, y + .2, x + .024, .8])), _ov(skin, x, y, .0095, .11), _b(hair, soft([x - .0105, y, x - .008, y - .13, x + .008, y - .13, x + .0105, y, x, y - .06]))]
paint('VYATH', 'Athletic Club', 'EC-MVD', 'VLG', text=None, body=[_b(_ar, 'M.16 -.2 L.29 -.2 L.27 1.3 L.15 1.3 Z M.56 -.2 L.75 -.2 L.74 1.3 L.55 1.3 Z'), _b('#e9ecef', 'M.29 -.2 L.31 -.2 L.29 1.3 L.27 1.3 Z')] + letters('vueling', W, .18, -6.72, .28, 'r', bold=.02) + letters('ATHLETIC', W, .16, -2.6, .24, 'r', bold=.02) + letters('CLUB', W, .16, -2.6, .72, 'r', bold=.02)
      + _player(.4, _ar) + _player(.44, _ar, '#e3b08e', '#3a2a20', .2) + _player(.48, _ar, '#e3b08e', '#1d1a1a') + _player(.52, _ar, y=.2) + [['r', 'M-1.98 .12 L-1.62 .12 L-1.62 .4 C-1.62 .62 -1.72 .7 -1.8 .76 C-1.88 .7 -1.98 .62 -1.98 .4 Z', W], ['r', 'M-1.93 .17 L-1.89 .17 L-1.89 .58 L-1.93 .5 Z M-1.83 .17 L-1.78 .17 L-1.78 .68 L-1.83 .66 Z M-1.71 .17 L-1.67 .17 L-1.67 .5 L-1.71 .58 Z', _ar]])
_bg, _bl = '#8a1846', '#1d2f7c'
paint('VYBAR', 'Dream Play Fly', 'EC-MBS', 'VLG', base=_bg, win='#3a0a20', text=None, body=[_b('#f7f9fb', 'M-.05 -.2 L.1 -.2 C.11 .4 .13 .9 .16 1.3 L-.05 1.3 Z'), _b(_bl, 'M.1 -.2 L.34 -.2 C.3 .3 .34 .8 .4 1.3 L.16 1.3 C.13 .9 .11 .4 .1 -.2 Z'), _b('#4f2262', 'M.34 -.2 L.38 -.2 C.34 .3 .38 .8 .44 1.3 L.4 1.3 C.34 .8 .3 .3 .34 -.2 Z')]
      + letters('DREAM.PLAY.FLY.', '#fbd320', .3, -4.55, .42, 'r', bold=.04) + [['r', 'M-6.4 .14 L-6.06 .14 L-6.04 .42 C-6.06 .6 -6.16 .66 -6.23 .7 C-6.3 .66 -6.4 .6 -6.42 .42 Z', '#f3c62f'], ['r', 'M-6.36 .18 L-6.24 .18 L-6.24 .36 L-6.38 .36 Z', W], ['r', 'M-6.22 .18 L-6.1 .18 L-6.08 .36 L-6.22 .36 Z', _ar], ['r', 'M-6.36 .4 L-6.1 .4 L-6.12 .54 L-6.23 .64 L-6.34 .54 Z', '#2348a0'], ['r', 'M-6.27 .4 L-6.19 .4 L-6.19 .62 L-6.23 .65 L-6.27 .62 Z', _bg]],
      fin=fin(_bg) + letters('vueling', W, .13, .08, -.02, bold=.02) + [['c', 'M-.02 .06 L.18 .06 L.18 .2 L.08 .32 L-.02 .2 Z', '#f3c62f'], ['c', 'M.0 .16 L.16 .16 L.08 .28 Z', '#2348a0']])
_ty = '#f7a51c'
paint('TTNAT', 'National Treasures', 'B-50033', 'TTW', text=dict(s='tigerair', c='#2a2a2c', size=.26, x=2.7, y=.18),
      body=[_b('#8fd0e8', 'M.27 1.3 L.3 .74 L.33 .56 L.35 .7 L.38 .5 L.41 .72 L.44 1.3 Z M.6 .9 L.64 .5 L.665 .62 L.7 .36 L.73 .58 L.76 .46 L.8 .8 L.8 .96 Z'), _b('#4f9fc4', 'M.3 .9 L.33 .7 L.35 .8 L.38 .66 L.41 .9 Z M.64 .8 L.7 .52 L.76 .78 Z'),
      _b(_ty, soft([.15, .46, .17, .32, .22, .36, .25, .5, .25, .8, .22, .86, .16, .8])), _b('#17181c', 'M.165 .44 L.18 .42 L.19 .74 L.178 .76 Z M.196 .42 L.21 .42 L.214 .76 L.202 .78 Z M.226 .46 L.236 .48 L.236 .76 L.228 .78 Z'), _ov('#f6ead2', .152, .52, .017, .17), *_face(.152, .5, .7), _b(_ty, soft([.138, .4, .139, .26, .149, .36]) + ' ' + soft([.155, .36, .165, .26, .166, .4])),
      _b('#b0453a', 'M.61 .74 L.7 .74 L.69 .66 L.72 .62 L.655 .46 L.59 .62 L.62 .66 Z'), _b('#f3dfb4', 'M.62 .88 L.69 .88 L.69 .74 L.62 .74 Z M.82 .74 L.86 .74 L.86 .4 L.82 .4 Z'), _b('#d9782e', soft([.79, .42, .84, .2, .89, .42]))] + letters('Taiwan', _ty, .22, -2.7, .22, 'r', slant=.15, bold=.03))
_er, _et = '#e02a35', '#25b5dc'
paint('ERNEW', 'New look', 'HL8764', 'ESR', eng=_er, wl=_er, text=dict(s='eastar', c=_er, size=.32, x=1.4, y=.3), body=[_b(_er, 'M1.05 -.2 L.84 -.2 C.83 .3 .78 .7 .68 1.3 L1.05 1.3 Z')] + [['r', star('', .1, -5.32, .22)[0][1], _et]],
      fin=fin(_er) + [['f', 'M-.2 -.2 L.55 -.2 L.2 .56 L-.4 .8 Z', _et], ['f', 'M.55 -.2 L1.3 -.2 L1.3 .2 L.44 .1 Z', '#1b87c9']] + letters('eastar', W, .13, .0, .1, bold=.03))
A['TWB'].update(fin=fin('#d8232e') + [['c', 'M-.05 -.24 L.05 -.24 L.05 -.1 L.13 -.1 L.13 -.02 L.05 -.02 L.05 .14 C.05 .19 .08 .2 .14 .18 L.14 .26 C.02 .3 -.05 .26 -.05 .15 L-.05 -.02 L-.11 -.02 L-.11 -.1 L-.05 -.1 Z', W], ['c', soft([.12, -.12, .15, -.24, .23, -.22, .2, -.1]), '#7cc242']], wl='#d8232e',
      body=[_b('#d8232e', 'M.5 -.2 C.62 .02 .74 .12 .9 .2 L1.05 .24 L1.05 -.2 Z')])
paint('TRNTY', 'Trinity Airways', 'HL8514', 'TWB', text=dict(s='TRINITY', c='#2a2a2e', big=1, size=.24, x=1.5, y=.28))
_sk, _sp = '#f2a02e', '#6b3fa0'
paint('JSSCO', 'Scottsdale', 'N912JX', 'JSX', base='#f4f6f8', eng='#f4f6f8', wl='#f4f6f8', win='#5a3a16', text=None,
      body=[_b(_sk, 'M.14 -.2 L1.05 -.2 L1.05 1.3 L.2 1.3 C.17 .8 .15 .3 .14 -.2 Z'), _hills('#a566b8', 1.3, .17, .62, .2, .4, .23, .56, .28, .3, .32, .54, .37, .38, .42, .6, .48, .34, .53, .56, .6, .36, .66, .56, .72, .34, .8, .5, .9, .2, 1.05, .1), _hills(_sp, 1.3, .18, .74, .24, .6, .3, .72, .36, .56, .44, .74, .52, .58, .6, .74, .7, .56, .8, .66, .92, .4, 1.05, .3),
      _b('#2f9e58', 'M.18 .86 C.3 .74 .42 .9 .56 .8 C.7 .74 .84 .8 1.05 .5 L1.05 1.3 L.2 1.3 Z'), _b('#165c3c', ' '.join(f('M', x + a, y + t, 'L', x + b, y + t, 'L', x + b, y + e, 'L', x + a, y + e, 'Z') for x, y in ((.21, .4), (.31, .46), (.44, .42), (.6, .3), (.76, .28)) for a, b, t, e in ((-.0035, .0035, .0, .5), (-.014, -.009, .1, .3), (-.014, .0, .26, .32), (.009, .014, .14, .36), (.0, .014, .32, .38)))), _b('#c8202c', 'M-.05 -.2 L.02 -.2 L.02 1.3 L-.05 1.3 Z')],
      fin=fin(_sk) + [['f', 'M-3 .3 L-.2 .42 L.2 .28 L.6 .46 L3 .3 L3 -1 L-3 -1 Z', _sp], ['f', 'M-3 .1 L.2 .18 L3 .1 L3 -1 L-3 -1 Z', '#2f9e58'], ['c', circle(.1, .06, -.1), '#ffd95a']])
def _paw(c, x, y, k): return [['r', ' '.join([soft([x - .1 * k, y + .08 * k, x, y - .03 * k, x + .1 * k, y + .08 * k, x + .05 * k, y + .14 * k, x - .05 * k, y + .14 * k])] + [circle(.035 * k, x + a * k, y + b * k) for a, b in ((-.12, -.03), (-.045, -.1), (.045, -.1), (.12, -.03))]), c]]
_pup = lambda fur: [['c', soft([-.13, .2, -.11, -.06, 0, -.16, .13, -.06, .15, .2, .1, .4, -.08, .4]), fur], ['c', soft([-.1, -.12, -.16, -.26, -.03, -.17]) + ' ' + soft([.1, -.12, .18, -.24, .04, -.17]), fur], ['c', soft([0, -.04, .05, .06, 0, .14, -.05, .06]), '#fbf3e6'], ['c', circle(.018, -.045, -.04) + ' ' + circle(.018, .055, -.04) + ' ' + circle(.022, .0, .03), '#17181c']]
paint('JSVAN', 'Vanderpump', 'N263JX', 'JSX', base='#f4f6f8', eng='#f4f6f8', wl='#f4f6f8', win='#30353c', text=None, body=[_b(_jx, 'M-.05 -.2 L.02 -.2 C.02 .5 .06 .84 .2 .88 L.7 .88 C.85 .86 .95 .6 1.05 .4 L1.05 1.3 L-.05 1.3 Z')] + letters('VANDERPUMP', '#6b5a4a', .2, -6.55, .32, 'r', bold=.0),
      fin=fin('#17181c') + [['f', 'M-3 .12 L3 .12 L3 -1 L-3 -1 Z', _jx]] + _pup('#c98f56'))
_pk2 = '#e8318f'
paint('JSVDG', 'Vanderpump Dogs', 'N261JX', 'JSX', base='#f4f6f8', eng='#f4f6f8', wl='#f4f6f8', win='#30353c', text=None, body=[_b(_jx, 'M-.05 -.2 L.02 -.2 L.02 1.3 L-.05 1.3 Z')] + letters('VANDERPUMP DOGS', _pk2, .24, -7.0, .3, 'r', bold=.03) + _paw(_pk2, -4.75, .28, 1.3) + _paw(_pk2, -4.35, .5, 1.3) + _paw(_pk2, -5.2, .6, 1.2) + _paw(_pk2, -3.95, .24, 1.2), fin=fin(_pk2) + _pup('#d9d4cc'))
# The Navy's TH-73A, which every Navy, Marine and Coast Guard helicopter pilot now learns on.
paint('NAVTR', 'Navy trainer', '''N703SH N705SH N706SH N808ST N810ST N811ST N823ST N826ST N828ST N829ST N830ST N831ST N832ST N835ST N836ST N837ST N839ST N843ST N845ST N846ST N847ST N848ST N849ST N852ST N853ST N854ST N859ST N860ST N861ST N863ST N869ST N882ST N883ST N902JA N903JA N903ST N906JA N908ST N909JA N909ST N913JA N915JA N915ST N918JA N919ST N920JA N922JA N924ST N925ST N926ST N930JA N932JA N933JA N934JA N934ST N935JA N935ST N936JA N936ST N937JA N939JA N940JA N941ST N942JA N944JA N944ST N945ST N946JA N946ST N947JA N947ST N948ST N949ST N952ST N953JA N955ST N956JA N956ST N958JA N959ST N959TG N960TG N961ST N961TG N962ST N962TG N963ST N963TG N964ST N964TG N965TG N966TG N967ST N968ST N968TG N969ST N970TG N972ST N972TG N973ST N973TG N974ST N974TG N975ST N976ST N976TG N977TG N978ST N978TG N979ST N979TG N980TG N981ST N981TG N982TG N983ST N983TG N984ST N984TG N985ST N986TG N987TG N988TG N991ST N991TG N993ST N994ST N995ST''', 'PLAIN', base='#f4f6f8', eng='#e23a22', wl='#17191c', text=None,
      body=[_b('#e23a22', 'M-.2 -3 L.36 -3 L.4 .1 C.5 .3 .52 .5 .5 .62 L.12 .72 C.04 .74 0 .7 -.2 .7 Z M.4 -3 L.7 -3 C.68 .1 .6 .3 .5 .34 L.4 .1 Z'), _b('#17191c', 'M-.2 -.2 L.1 -.2 L.1 .3 C.06 .4 0 .5 -.2 .56 Z')] + letters('NAVY', '#17191c', .13, -1.95, .4, 'r', bold=.03) + [_b('#1d2f6e', soft([.44, .82, .455, .72, .47, .82, .455, .92])), _bs(W, .455, .82, .06)],
      fin=fin('#f4f6f8') + [['f', 'M-3 -.1 L3 -.1 L3 .16 L-3 .16 Z M-3 .3 L3 .3 L3 .44 L-3 .44 Z', '#e23a22']])
# ---- Cargo airlines that were still plain.
A['CSS'].update(body=[_b('#e0262e', 'M.12 1.02 C.4 .86 .55 .72 .7 .52 C.82 .36 .92 .22 1.05 .1 L1.05 .4 L.6 1.1 Z')] + [_b('#17191c', f('M', .3 + i * .07, 1.02 + i * .0, 'C', .5 + i * .04, .92, .66 + i * .04, .66 + i * .06, 1.05, .14 + i * .12, 'L 1.05', .2 + i * .12, 'C', .7 + i * .04, .74 + i * .06, .56 + i * .04, .96, .4 + i * .07, 1.02, 'Z')) for i in range(3)] + [_b('#17191c', 'M.55 1.3 C.7 .96 .84 .7 1.05 .4 L1.05 1.3 Z')])
A['SWT'].update(fin=fin(W) + [['f', 'M-3 -.6 L-.1 -.6 C.1 .2 .1 .6 -.25 1.3 L-3 1.3 Z', '#23418f'], ['f', 'M-.1 -.6 L.26 -.6 C.44 .2 .4 .7 -.02 1.3 L-.25 1.3 C.1 .6 .1 .2 -.1 -.6 Z', '#c8202c']])

# ---- Blimps and airships. All of them fly under the type code SHIP, so they share one shape; the paint goes by the tail number.
_gb, _gy, _gs = '#233a8c', '#ffd400', '#c3c8ce'
def _band(c, t, b, edge=None, w=.035):
    """A band along the hull: t and b are its upper and lower edge at the nose, in the middle and at the tail, in parts of the hull's height."""
    o = [['b', f('M-.05', t[0], 'C.1', t[0], '.2', t[1], '.42', t[1], 'C.66', t[1], '.86', t[2], '1.05', t[2], 'L1.05', b[2], 'C.86', b[2], '.66', b[1], '.42', b[1], 'C.2', b[1], '.1', b[0], '-.05', b[0], 'Z'), c]]
    if not edge: return o
    return _band(edge, [v - w for v in t], [v + w for v in b]) + o
_foot = [['r', 'M-2.84 .76 C-2.78 .66 -2.74 .6 -2.72 .5 C-2.71 .44 -2.7 .4 -2.66 .36 L-2.56 .4 C-2.56 .46 -2.55 .5 -2.52 .54 L-2.55 .62 C-2.6 .62 -2.63 .6 -2.65 .58 C-2.68 .66 -2.72 .72 -2.79 .79 Z M-2.66 .38 C-2.66 .28 -2.56 .18 -2.36 .15 L-2.4 .21 L-2.32 .21 L-2.38 .27 L-2.32 .28 L-2.39 .33 L-2.35 .35 C-2.42 .43 -2.5 .45 -2.56 .42 Z', _gy]]
_goodyear = letters('GOOD', _gy, .34, -3.34, .57, 'r', slant=.22, bold=.055) + _foot + letters('YEAR', _gy, .34, -1.93, .57, 'r', slant=.22, bold=.055)
paint('GDYR', 'Goodyear', 'N1A N2A N4A N10A', 'PLAIN', reg=[_gb, 'fin'], base=_gs, eng='#d9dde2', wl=_gy, win=_gb, text=None, body=_band(_gb, (.3, .22, .42), (.72, .68, .62), _gy) + _goodyear, fin=fin(_gy))
paint('GDYE', 'Goodyear Europe', 'D-LZFN', 'PLAIN', base='#f3f4f2', eng='#eef1f4', wl='#eef1f4', win=_gb, text=None,
      body=_band(_gb, (.1, .2, .42), (1.1, .72, .62), _gy) + [_b(_gy, 'M-.05 .44 C.02 .46 .06 .56 .15 .98 L.13 1.2 L-.05 1.2 Z')] + _goodyear, fin=fin('#f3f4f2'))
_vp = 'M-3.72 .24 C-3.66 .34 -3.6 .5 -3.56 .66 C-3.5 .46 -3.42 .28 -3.32 .16 M-3.28 .4 L-3.32 .64 M-3.0 .42 C-3.12 .36 -3.2 .48 -3.18 .58 C-3.16 .68 -3.04 .66 -2.98 .58 M-2.88 .52 C-2.76 .52 -2.72 .4 -2.8 .38 C-2.9 .38 -2.94 .52 -2.9 .6 C-2.86 .68 -2.76 .64 -2.7 .56 M-2.26 .36 C-2.38 .26 -2.52 .4 -2.5 .54 C-2.48 .68 -2.34 .66 -2.26 .56 M-2.12 .4 L-2.16 .64 M-1.9 .22 L-1.98 .58 C-1.98 .66 -1.9 .64 -1.86 .6 M-2.04 .38 L-1.8 .34 M-1.74 .38 C-1.78 .5 -1.74 .6 -1.66 .54 C-1.6 .5 -1.56 .42 -1.54 .36 M-1.54 .36 C-1.56 .56 -1.62 .76 -1.74 .84'
paint('GDYV', 'Vice City', 'N3A', 'PLAIN', reg=[_gb, 'fin'], base=_gs, eng='#d9dde2', wl=_gy, win='#17181c', text=None,
      body=_band('#17181c', (-.2, .14, .4), (.8, .74, .62)) + [['r', _vp, '#ffffff', .13], ['r', circle(.07, -3.22, .24) + ' ' + circle(.07, -2.06, .24), '#ffffff'], ['r', _vp, '#f0569b', .08], ['r', circle(.045, -3.22, .24) + ' ' + circle(.045, -2.06, .24), '#f0569b']] + letters('GOODYEAR', W, .17, -.95, .55, 'r', slant=.22, bold=.04)
      + [['r', 'M-4.62 .4 L-4.5 .4 L-4.42 .56 L-4.34 .4 L-4.1 .4 L-4.1 .68 L-4.22 .68 L-4.22 .52 L-4.36 .72 L-4.46 .72 Z', '#e9e2b4']], fin=fin(_gy))
paint('ZFNGM', 'ZF Next Generation Mobility', 'D-LZNT', 'PLAIN', base='#f4f6f7', eng='#eef1f4', wl='#eef1f4', win='#1a4f9c', text=None,
      body=[_b('#1b66bd', 'M-.05 .24 C.12 .2 .4 .16 .62 .26 C.78 .32 .9 .44 1.05 .5 C.86 .62 .66 .72 .46 .74 C.26 .76 .1 .74 -.05 .72 Z'), ['r', circle(.21, -3.75, .46), W, .035]] + letters('ZF', W, .24, -3.75, .55, 'r', bold=.05) + letters('Next Generation Mobility.', W, .2, -2.1, .52, 'r', bold=.02)
      + [['r', 'M-2.3 .66 L-1.72 .62 L-1.72 .84 L-2.3 .88 Z', '#d8232e']] + letters('NOW.', W, .17, -2.01, .82, 'r', bold=.03), fin=fin('#f4f6f7'))
paint('ZEPN', 'Zeppelin NT', 'D-LZBW', 'PLAIN', base='#e3e7ea', eng='#eef1f4', wl='#eef1f4', win='#1b3d6d', text=None, body=_band('#1b3d6d', (.5, .72, .56), (.53, .75, .585)) + letters('ZEPPELIN', '#1b3d6d', .34, -2.7, .56, 'r', bold=.05), fin=fin('#f4f6f7'))
paint('PATHF', 'Pathfinder 1', 'N125LT', 'PLAIN', base='#dfe3e6', eng='#c3cad1', wl='#eef1f4', win='#5c6773', text=None, body=[['r', ' '.join('M%.2f -.2 L%.2f 1.2' % (x, x) for x in [-4.4 + i * .5 for i in range(8)]), '#c9d0d6', .02]] + letters('LTA', '#3a5a78', .2, -3.5, .5, 'r', bold=.04), fin=fin('#eef1f4'))
paint('A7CN', 'AVIC AS700', 'B-92EK', 'PLAIN', base='#f4f6f7', eng='#eef1f4', wl='#eef1f4', win='#173f7a', text=None,
      body=[_b('#173f7a', 'M.02 .66 C.2 .9 .5 .92 .74 .72 C.86 .62 .94 .54 1.05 .5 L1.05 .56 C.9 .64 .8 .8 .62 .9 C.4 1.0 .16 .94 .02 .66 Z'), _b('#d3242f', 'M.1 .9 C.34 1.06 .6 1.0 .8 .78 C.9 .68 .96 .62 1.05 .6 L1.05 .64 C.94 .7 .88 .8 .76 .9 C.56 1.06 .3 1.1 .1 .9 Z')] + letters('AS700', '#173f7a', .36, -2.7, .56, 'r', slant=.15, bold=.05), fin=fin('#f4f6f7') + [['f', 'M-3 .3 L3 .3 L3 .44 L-3 .44 Z', '#d3242f']])
paint('BLNVY', 'U.S. Navy', 'N157LG', 'PLAIN', base='#c5cbd1', eng='#aab2ba', wl='#c5cbd1', win='#2c3440', text=None, body=letters('U.S. NAVY', '#1c2f5c', .36, -2.85, .54, 'r', bold=.05) + [['r', circle(.15, -1.4, .42), '#1c2f5c'], ['r', star(W, .14, -1.4, .42)[0][1], W]], fin=fin('#c5cbd1'))

for _p in ('GDYR', 'GDYV'): A[_p]['top'] = {'wing': _gy}  # The fins at the tail.

# ---- Outsize freighters
def _beluga(code, name, band, words, top):
    air(code, '', name, None, [['r', band, '#0b3a94'], *words], fin('#0b3a94') + [
        ['c', 'M-.3 .3 C-.12 .26 .08 .1 .2 -.1 L.24 -.02 C.12 .18 -.06 .32 -.26 .37 Z M-.2 .12 C-.04 .08 .1 -.06 .2 -.24 L.25 -.17 C.14 .02 0 .15 -.15 .19 Z', '#3f9ad6'],
        ['c', 'M-.4 .46 C-.2 .44 0 .32 .14 .1 L.19 .18 C.06 .38 -.12 .5 -.32 .54 Z M-.08 -.08 C.04 -.12 .14 -.22 .22 -.38 L.26 -.3 C.18 -.14 .08 -.05 -.04 -.01 Z', '#8fcdf0']])
    A[code]['top'] = dict(hull=['#f7f9fb'] * top + ['#0b3a94'] * (10 - top), fin='#0b3a94')
_beluga('BELUG', 'Airbus Beluga', 'M-.62 1.3 L.0 -.1 L.6 -.1 L.6 .8 L.05 .74 L-.35 1.3 Z', letters('AIRBUS', '#3f7fc4', .33, -3.05, .58, 'r', bold=.09) + letters('BELUGA', '#14296b', .24, -1.88, .5, 'r', bold=.07), 8)
_beluga('BELXL', 'Airbus BelugaXL', 'M-.78 1.3 L.1 -.1 L.9 -.1 L.9 .6 L.35 .8 L-.35 1.3 Z', [['r', 'M-1.95 .05 L-1.55 .12 L-1.2 .75 L-1.42 .75 L-1.75 .3 Z M-1.2 .02 L-.95 .08 L-1.6 .98 L-2.05 .98 Z M-1.12 .3 L-.92 .3 L-.95 .78 L-.5 .8 L-.52 .97 L-1.16 .95 Z', '#a9b1bb']]
        + letters('AIRBUS', '#5d7fc0', .27, -2.85, .5, 'r', bold=.09) + letters('BELUGA', '#2b3350', .19, -1.92, .43, 'r', bold=.07), 8)
air('ADB', '', 'Antonov Airlines', None, [['b', 'M-.02 .56 C.06 .6 .3 .62 .5 .7 C.7 .74 .85 .6 1 .3 L1 .36 C.86 .66 .7 .82 .5 .79 C.3 .74 .12 .72 -.02 .78 Z', '#f7d116'], ['b', 'M-.02 .74 C.12 .7 .3 .72 .5 .78 C.7 .82 .86 .68 1 .4 L1 .44 C.86 .74 .7 .9 .5 .88 L-.02 .88 Z', '#23318a'],
                                          ['b', 'M-.02 .87 L.5 .87 C.6 .88 .7 .88 .75 .85 L.7 1.2 L-.02 1.2 Z', '#8d959e']],
    [['r', 'M-.34 .1 C-.05 -.2 .08 -.5 .14 -.95 L.6 -.95 L.4 .1 Z', '#23318a'], ['r', 'M-.14 .1 C.0 -.05 .07 -.2 .1 -.42 L.5 -.42 L.4 .1 Z', '#f7d116']] + letters('ANTONOV', '#23318a', .17, -.02, .06, bold=.07, turn=-.9))

# From above: where words or figures on the side would be taken for the color of the roof.
_w, _r, _b2 = '#f7f9fb', '#c8202c', '#2a45a8'
for _c, _h in dict(
        ASUNC=['#17181c'], ASTS5=[_w] * 9 + ['#01426a'], DL100=[_w] * 9 + ['#0b2a5b'], AAE25=['#dbe4ea'], AA100=['#dbe4ea'],
        SWCA=[_w], SWFL=[_w, _w, '#e09a2a', '#fbe3a0', '#fbe3a0', '#e09a2a', _w, _w, _w, _w], SWMO=[_r, _r, _b2, '#5a3a22', _w, '#5a3a22', _b2, _w, _w, _w],
        SWNM=['#fdb913'], SWTN=['#d5152e'], SWCO=[_w] + [_b2] * 9, SWIL=['#5b1420'], AASPB=[_w] * 5 + ['#ffe23a'] + ['#1c2f9c'] * 4,
        EVKIT=[_w], EVPTY=[_w], CIPIK=['#aaa9ea'], NHGRN=[_w, '#8fd06a', '#8fd06a', _w, '#4fa04a', _w, '#8fd06a', '#8fd06a', _w, _w],
        NHPOK=[_w, _w] + ['#3bb2e6'] * 6 + [_w, _w], Y4SUP=[_w], ASSEA=[_w] * 8 + ['#01426a'] * 2, JBHUM=[_w], DLPNK=[_w], DLUS2=[_w],
        DLUS3=[_w] * 5 + ['#d5203a'] * 3 + [_w, '#0b2a5b'], SNTIN=['#1733a0'] * 5 + ['#0c1230'] * 5, AASU2=['#dbe4ea'],
        NAS15=[_w], NAS18=[_w], NASU2=[_w],
        ASONE=[_w] * 8 + ['#01426a'] * 2, VBRAI=[_w] * 7 + ['#111215'] * 3, VBAME=[_w] * 3 + ['#f5ea7a'] * 4 + ['#e0263c', '#173a8c', '#173a8c'], CIZOO=[_w], TKTEA=[_w] * 7 + ['#e30a17'] * 3,
        NHPIK=[_w, '#f6d92f', '#2f9a4c', '#f6d92f', _w, '#35b2e8', '#f08a2c', _w, '#1c4fa8', '#1c4fa8'], TRPIK=[_w, '#f7a823', '#fbd52c', '#e9573e', _w, '#9b6fc4', '#fbd52c', _w, '#ffd400', '#ffd400'],
        EKGS=[_w] * 7 + ['#d71a2b', _w, _w], EKNBA=['#20399c'] * 6 + ['#d71a2b', '#d71a2b', _w, _w], QRPSG=['#dfe2e6'], EYWB=['#eee9df'], QFBLU=[_w] * 5 + ['#8fd0ee'] * 3 + ['#e0001b'] * 2, QFBLD=[_w] * 8 + ['#e0001b'] * 2, QFBLF=[_w] * 8 + ['#e0001b'] * 2, JLDSE=[_w, _w] + ['#1c9fb5'] * 6 + [_w, _w],
        AZMIC=[_w, '#17181c', '#17181c', '#d5202b', '#d5202b', '#f7c017', '#f7c017', '#f7c017', _w, _w], AZDAI=[_w] + ['#ee8cc4'] * 5 + [_w] * 4,
        CFSGE=[_k9, _w] * 5, EWBVB=[_k9], AFJON=[_w], ITOLY=['#0a63bd'], GIPIK=[_w], GIPKM=[_w],
        JBMAR=[_mb], JBISL=['#1d3fc4'] * 5 + ['#e2402c', '#f7cf2e', '#1fa5b8', '#f59a23', '#1fa5b8'], MUTOY=['#a9dff2'],
        USAF1=[_sb] * 3 + ['#f4f7f9'] * 7, USAFN=['#f7f9fb'], USAF2=['#f7f9fb'], USVIP=['#f7f9fb'], USVIG=['#f7f9fb'], USE4B=['#f4f6f8'], USMC1=[_mw],
        GDYR=[_gb] * 3 + [_gs] * 7, GDYE=[_gb] * 3 + ['#f3f4f2'] * 7, GDYV=['#17181c'] * 7 + [_gs] * 3, ZFNGM=['#1b66bd'] * 3 + [_w] * 7,
        DAHFX=[_fl, _fg, '#c8202c'] + [_w] * 5 + [_fg] * 2, KENEW=[_kn], CEBDR=['#2ba9dc'], GBCHK=['#f1efe6'] + [_tl] * 9, VYATH=[_w, _w, _ar] + [_w] * 3 + [_ar] * 2 + [_w] * 2, VYBAR=[_w, _bl, _bl] + [_bg] * 7, TTNAT=[_w], ERNEW=[_w] * 8 + [_er] * 2, TWB=[_w] * 6 + ['#d8232e'] * 4, TRNTY=[_w] * 6 + ['#d8232e'] * 4, JSSCO=[_w] + [_sk] * 9, JSVAN=[_w], JSVDG=[_w], CSS=[_w] * 7 + ['#17191c'] * 3, SRR=[_w], SWT=[_w], AAH=[_w], NAVTR=['#17191c'] + ['#e23a22'] * 5 + [_w] * 4,
        UAMTN=[_w] * 6 + ['#8fd6ea'] * 4, JSJON=[_w] + ['#15171c'] * 9, JSRET=[_w], JS250=['#1c2f86'], JSPET=[_w, '#35b04a'] + ['#1d4a8f'] * 8, VYEIP=[_w, _w] + ['#d9737a'] * 6 + [_w, _w], KEBFM=[_mid], XQCPL=[_w] * 8 + [_cp] * 2, NHCHI=[_w], QRAER=[_mq], WSMAW=[_w] * 9 + ['#0b2f52'], ZTSAN=[_w], EKRUG=[_w] * 5 + ['#e2452f'] * 2 + [_w] * 3,
        QRUCL=[_ub] * 5 + [_ubd] * 3 + [_um] * 2, NHEEV=[_w]).items():
    A[_c]['top'] = {**A[_c].get('top', {}), 'hull': _h}
for _c in ('AZMIC', 'AZMIN', 'AZDON', 'AZDAI', 'AZGOO', 'NOZ', 'DYFRE'): A[_c]['top'] = {**A[_c].get('top', {}), 'fin': _w}
