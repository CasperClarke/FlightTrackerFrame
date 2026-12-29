"""Special liveries, by tail number, each drawn from photos of the aircraft. Frames as in airlines.py; r counts in body heights from the back of the fin's foot."""
import os, json
from fontTools.ttLib import TTFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from airlines import air, fin, disc, circle, star, A, W, B, f, BIG
HERE = os.path.dirname(os.path.abspath(__file__))
_font = TTFont(os.path.join(HERE, '..', '..', 'assets', 'Figtree-Medium.ttf')); _glyphs, _cmap = _font.getGlyphSet(), _font.getBestCmap()
def letters(s, c, size, x, y, frame='c', slant=0.0, bold=.05, turn=None):
    """Words as a path, where the paint's one line of lettering isn't enough: centered on x, with their feet at y."""
    k = size / _font['head'].unitsPerEm; wide = sum(_glyphs[_cmap[ord(q)]].width for q in s) * k; at = x - wide / 2
    pen = SVGPathPen(_glyphs, ntos=lambda v: ('%.3f' % v).rstrip('0').rstrip('.'))
    for q in s:
        g = _glyphs[_cmap[ord(q)]]; g.draw(TransformPen(pen, (k, 0, k * slant, -k, at, y))); at += g.width * k
    d = plain(pen.getCommands())
    return [[frame, d, c]] + ([[frame, d, c, round(size * bold, 4)]] if bold else [])
def plain(d):
    """Spells H and V out as L, which is all the app reads."""
    import re
    o, x, y = [], '0', '0'
    for a, v in re.findall(r'([MLHVQCZ])([^MLHVQCZ]*)', d):
        n = re.findall(r'-?[\d.]+', v)
        if a == 'H': x = n[0]; o.append('L%s %s' % (x, y)); continue
        if a == 'V': y = n[0]; o.append('L%s %s' % (x, y)); continue
        if n: x, y = n[-2:]
        o.append(a + ' '.join(n))
    return ' '.join(o)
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
