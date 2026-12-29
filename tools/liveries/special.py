"""Special liveries, by tail number, each drawn from photos of the aircraft. Frames as in airlines.py; r counts in body heights from the back of the fin's foot."""
import os, json, re
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from airlines import air, fin, disc, circle, star, A, W, B, f, BIG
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
paint('JBU3', 'Spotlight', _fleet['Spotlight livery'], 'JBU', **{**NEW, 'wl': '#f09a4a'},
      body=[['r', circle(.78, -2.55, .4), '#eef4fa']] + sweep(AQUA, "M-2.0 -.1 C-2.5 .4 -2.5 .8 -2.3 1.2 L-.8 1.2 C-1.2 .7 -1.1 .2 -.9 -.1 Z") + [['r', circle(.48, -2.12, .62), JB], ['r', circle(.42, -.72, .68), '#eef4fa']],
      fin=fin(AQUA) + [['c', circle(.44, -.12, .32), '#f0a860'], ['c', circle(.42, -.12, .33), JB], ['c', circle(.3, .22, .55), AQUA]])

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

# ---- Southwest's states: white, blue or painted over with the flag, and the fin in the airline's colors with its name.
SW, SWR, SWY = '#2a45a8', '#d5152e', '#f9b21b'
_up = lambda a, m, n, b, c: ['f', f("M-3", a - .1, "L0", a, "C.4", m, ".8", n, "1", b, "L1.4", b + .3, "L1.4 3 L-3 3 Z"), c]
SWFIN = fin(SW) + [_up(.17, .23, .37, .54, '#e6eaef'), _up(.2, .26, .4, .575, SWR), _up(.29, .38, .6, .88, '#e6eaef'), _up(.32, .41, .63, .92, SWY)] + letters('Southwest', '#ffffff', .128, -.25, .4)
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
