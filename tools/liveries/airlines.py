"""The liveries: simplified, painted by eye. Frames (see shapes.py): b body, f along the fin's slant, c fin upright, r tail end."""
import math
W, SIL, GREY, BLACK = '#f7f9fb', '#e4e8ed', '#b9c3ce', '#15181c'
def f(*a): return ' '.join('%.3f' % v if not isinstance(v, str) else v for v in a)

# ---- body
def belly(c, y=.84, rise=.26): return ['b', f"M0", f(y), f"C .2", f(y + .02), ".56", f(y + .05), ".7", f(y - .01), "C .8", f(y - .1), ".9", f(rise + .2), "1", f(rise), "L1 1.2 L0 1.2 Z"]
def _j(o, c): return [o[0], ' '.join(o[1:]), c]
def B(c, y=.84, rise=.26): return [_j(belly(c, y, rise), c)]
def half(c, y=.55): return [['b', f("M0", y, "L1", y, "L1 1.2 L0 1.2 Z"), c]]
def stripe(c, y, h): return [['b', f("M0", y, "L1", y - .1, "L1", y - .1 + h, "L0", y + h, "Z"), c]]
def cheat(*cs, y=.33, h=.12): return [['b', f("M0", y + i * h, "L1", y + i * h, "L1", y + (i + 1) * h, "L0", y + (i + 1) * h, "Z"), c] for i, c in enumerate(cs)]
def tail(*cs, at=-2.0, w=.35, lean=1.1):
    """The fin's color carried down over the tail end, edged with further colors, outermost first."""
    o = []
    for i, c in enumerate(cs):
        x = at + i * w
        o.append(['r', f("M", x + lean, -.4, "C", x + lean * .75, .3, x + .35, .8, x - .3, 1.3, "L 4 1.3 L 4 -.4 Z"), c])
    return o
def swoop(c, at=-4.2, y=1.05): return [['r', f("M", at, y, "C", at + 1.6, y - .05, -1.6, .75, -.9, -.3, "L 3 -.3 L 3 1.4 L", at, "1.4 Z"), c]]
def nose(c, x=.1): return [['b', f("M-1 -1 L", x + .02, -1, "C", x + .03, .3, x, .7, x - .03, 2, "L-1 2 Z"), c]]
def all_(c): return [['b', "M-1 -1 L2 -1 L2 2 L-1 2 Z", c]]

# ---- fin
FULL = "M-3 -1 L3 -1 L3 2 L-3 2 Z"
def fin(c): return [['f', FULL, c]]
def bands(*cs, a=0.0, b=1.0, slope=0):
    """From the foot (0) to the tip (1)."""
    h = (b - a) / len(cs); return [['f', f("M-3", a + i * h - 3 * slope - (9 if i == 0 and a == 0 else 0), "L3", a + i * h + 3 * slope - (9 if i == 0 and a == 0 else 0), "L3", a + (i + 1) * h + 3 * slope + (9 if i == len(cs) - 1 and b == 1 else .01), "L-3", a + (i + 1) * h - 3 * slope + (9 if i == len(cs) - 1 and b == 1 else .01), "Z"), c] for i, c in enumerate(cs)]
def bars(*cs, a=-.05, b=1.0):
    """From the front edge to the back one."""
    h = (b - a) / len(cs); return [['f', f("M", a + i * h - (3 if i == 0 else 0), "-1 L", a + (i + 1) * h + (3 if i == len(cs) - 1 else .01), "-1 L", a + (i + 1) * h + (3 if i == len(cs) - 1 else .01), "2 L", a + i * h - (3 if i == 0 else 0), "2 Z"), c] for i, c in enumerate(cs)]
def diag(*cs, x=-.25, w=.26, lean=.55):
    """Upright bands across the fin, leaning; the last one fills the rest."""
    return [['c', f("M", x + i * w - lean, ".9 L", x + i * w + lean, "-.9 L 3 -.9 L 3 .9 Z"), c] for i, c in enumerate(cs)]
def circle(r, x=0, y=0): return f("M", x - r, y, "C", x - r, y - r * .552, x - r * .552, y - r, x, y - r, "C", x + r * .552, y - r, x + r, y - r * .552, x + r, y, "C", x + r, y + r * .552, x + r * .552, y + r, x, y + r, "C", x - r * .552, y + r, x - r, y + r * .552, x - r, y, "Z")
def disc(c, r=.2, x=0, y=0): return [['c', circle(r, x, y), c]]
def ring(c, r=.2, w=.03, x=0, y=0): return [['c', circle(r, x, y), c, w]]
def poly(pts, c): return [['c', 'M' + ' L'.join(f(*p) for p in pts) + ' Z', c]]
def star(c, r=.18, x=0, y=0, n=5, k=.42, turn=0): return poly([(x + (r if i % 2 == 0 else r * k) * math.sin(math.pi * i / n + turn), y - (r if i % 2 == 0 else r * k) * math.cos(math.pi * i / n + turn)) for i in range(2 * n)], c)
def moon(c, back, r=.2, x=0, y=0): return disc(c, r, x, y) + disc(back, r * .8, x + r * .32, y)
def petals(c, n=5, r=.2, x=0, y=0, w=.42):
    o = ''
    for i in range(n):
        t = 2 * math.pi * i / n; q = lambda u, v: (x + u * math.cos(t) - v * math.sin(t), y + u * math.sin(t) + v * math.cos(t))
        o += f("M", x, y, "C", *q(r * .3, -r * w), *q(r * .9, -r * w), *q(r, 0), "C", *q(r * .9, r * w), *q(r * .3, r * w), x, y, "Z ")
    return [['c', o.strip(), c]]
def fan(c, n=5, r=.26, x=0, y=.12, spread=1.9):  # A lotus or a crown of leaves, opening upwards.
    o = ''
    for i in range(n):
        t = -math.pi / 2 + (i - (n - 1) / 2) * spread / (n - 1); q = lambda u, v: (x + u * math.cos(t) - v * math.sin(t), y + u * math.sin(t) + v * math.cos(t))
        o += f("M", x, y, "C", *q(r * .4, -r * .22), *q(r * .8, -r * .18), *q(r, 0), "C", *q(r * .8, r * .18), *q(r * .4, r * .22), x, y, "Z ")
    return [['c', o.strip(), c]]
def bird(c, k=1.0, x=0, y=0):
    q = lambda *a: ' '.join('%.3f' % ((x if i % 2 == 0 else y) + v * k) for i, v in enumerate(a))
    return [['c', "M" + q(-.24, .02) + " C" + q(-.1, -.02, -.02, -.1, .04, -.24) + " C" + q(.08, -.12, .08, -.04, .06, .02) + " C" + q(.14, .02, .22, .06, .28, .14) + " C" + q(.16, .1, .08, .12, .0, .12) + " C" + q(-.06, .12, -.12, .08, -.24, .02) + " Z", c]]
def flick(c, x=0, y=0, k=1.0):  # A rising brush stroke.
    q = lambda *a: ' '.join('%.3f' % ((x if i % 2 == 0 else y) + v * k) for i, v in enumerate(a))
    return [['c', "M" + q(-.32, .3) + " C" + q(-.1, .24, .12, .04, .26, -.34) + " C" + q(.28, .02, .1, .28, -.32, .3) + " Z", c]]
def leaf(c, k=.24, x=0, y=0):
    p = [(0, -1), (.17, -.66), (.4, -.78), (.33, -.3), (.55, -.52), (.62, -.36), (.95, -.4), (.82, -.12), (.95, 0), (.5, .36), (.55, .52), (.06, .44), (.08, .95)]
    return poly([(x + a * k, y + b * k) for a, b in p] + [(x - a * k, y + b * k) for a, b in reversed(p)], c)
def shamrock(c, k=.1): return disc(c, k, 0, -k * 1.0) + disc(c, k, -k * 1.05, k * .5) + disc(c, k, k * 1.05, k * .5) + poly([(-.015, 0), (.015, 0), (.05, k * 2.7), (.015, k * 2.7)], c)
def roo(c, k=1.0): return [['c', "M-.34 .2 C-.2 .06 -.1 -.04 .02 -.1 L.02 -.2 L.08 -.14 L.2 -.16 L.12 -.08 C.12 .02 .1 .08 .2 .2 L.12 .22 C.04 .16 0 .12 -.04 .12 C-.14 .12 -.24 .16 -.34 .2 Z", c]]
def crane(c, k=1.0):
    q = lambda *a: ' '.join('%.3f' % (v * k) for v in a)
    return [['c', "M" + q(-.15, .1) + " L" + q(.13, -.14) + " M" + q(-.15, .04) + " L" + q(.05, -.15) + " M" + q(-.12, .14) + " L" + q(.17, -.08) + " L" + q(.05, .13), c, .028 * k]]
def arcs(c, n=4, w=.014): return [['c', ' '.join(f("M", -.9, -.36 + i * .24, "Q 0", -.36 + i * .24 - .1 + i * .06, .9, -.36 + i * .24) for i in range(n)) + ' ' + ' '.join(f("M", .34 - r * .1, -.7, "Q", .34 - r, 0, .34 - r * .1, .7) for r in (.1, .3, .52, .76)), c, w]]
def wave(c, y=.5, a=.12): return [['f', f("M-3", y, "C -.6", y + a * 2, ".3", y - a * 2, "3", y + a * 2, "L3 -2 L-3 -2 Z"), c]]
def cross(c, w=.075, r=.2): return poly([(-w, -r), (w, -r), (w, -w), (r, -w), (r, w), (w, w), (w, r), (-w, r), (-w, w), (-r, w), (-r, -w), (-w, -w)], c)
def heart(c, k=.14, y=.02): return [['c', f("M0", y + k, "C", -k * 1.6, y - k * .1, -k * .9, y - k * 1.1, "0", y - k * .4, "C", k * .9, y - k * 1.1, k * 1.6, y - k * .1, "0", y + k, "Z"), c]]
def tri(c, a, b, d): return poly([a, b, d], c)

A = {}
def air(code, iata, name, text, body, fin_, eng=None, wl=None, also='', base=W, **k):
    """also: other callsigns that fly in the same paint."""
    t = text if isinstance(text, dict) else (dict(s=text[0], c=text[1], **(text[2] if len(text) > 2 else {})) if text else None)
    A[code] = dict(iata=iata, name=name, also=also.split(), base=base, body=body, fin=fin_, eng=eng or base, wl=wl or '#d5dce4', text=t, **k)
BIG = dict(big=1)
def two(*p, **k): return dict(s=''.join(a for a, _ in p), parts=list(p), **k)

# ==== United States
RED, BLUE = '#d9202a', '#1b3f94'
def _aa():
    """American's flag, from photos of N873NN: blue bands in front, red ones behind, on silver. Heights from the foot (0) to the tip (1)."""
    edge = lambda y: .575 - .42 * y
    band = lambda y0, y1, c, x=None: ['f', f("M", edge(y0) if x is None else x, y0, "L3", y0, "L3", y1, "L", edge(y1) if x is None else x, y1, "Z"), c]
    field = lambda y0, y1: [['f', f("M.03", y0, "L", edge(y0), y0, "L", edge(y1), y1, "L.03", y1, "Z"), BLUE], ['f', f("M.03", y0 + (y1 - y0) * .55, "L", edge(y0) - .05, y0 + (y1 - y0) * .55, "L", edge(y1) - .12, y1 - .012, "L.03", y1 - .012, "Z"), '#2c62b8']]
    o = [['f', "M-3 -1 L3 -1 L3 2 L-3 2 Z", '#d5dee5'], band(-.02, .04, '#f2f5f7', .03), band(.05, .15, RED, .02), band(.16, .2, '#f2f5f7', .04), band(.2, .235, '#b4c1cb', .04)]
    for i in range(3): y = .245 + i * .222; o += [band(y, y + .115, RED), band(y + .125, y + .16, '#eef2f5'), band(y + .16, y + .185, '#b4c1cb'), band(y + .185, y + .212, '#eef2f5')]
    o += [band(.91, 3, RED)]
    for i in range(6): y = .262 + i * .108; o += field(y, y + .09)
    return o + field(.915, 1.02)
air('AAL', 'AA', 'American', ('American', '#2f5d7a', dict(size=.5, big=1, x=.52)),
    [['r', "M-1.28 .33 L.6 .33 L.6 .57 L-1.44 .57 Z", RED], ['r', "M-1.46 .6 L.5 .6 L.5 .66 L-1.5 .66 Z", '#eef2f5'], ['r', "M-1.52 .7 L.5 .7 L.5 .78 L-1.58 .78 Z", '#b4c1cb'],
     ['t', "M.35 .1 L.47 .1 C.45 .17 .42 .21 .38 .25 L.26 .25 C.3 .21 .33 .16 .35 .1 Z", '#1f7fc4'], ['t', "M.2 .3 C.26 .34 .29 .39 .27 .44 C.25 .5 .2 .54 .16 .56 L.02 .56 C.06 .46 .12 .36 .2 .3 Z", RED], ['t', "M.33 .28 C.34 .36 .32 .44 .27 .5 C.31 .42 .3 .34 .24 .29 Z", '#ffffff']],
    _aa(), '#c9d1d8', '#d3dbe2', 'ENY JIA PDT', base='#dbe4ea')
def _widget():
    """Delta's tail, copied from a photo of a 737-900: a blue fin with four red faces, light above and dark below."""
    def q(c, *v): return ['f', f("M", *(('%.3f' % ((x + 5 - (1288 - y) / 462 * 343) / 340)) if n == 0 else '%.3f' % ((1288 - y) / 462) for x, y in zip(v[::2], v[1::2]) for n in (0, 1)), "Z"), c]
    light, dark = '#e01933', '#991932'
    return fin('#0b2a5b') + [q(light, 250, 945, 470, 945, 452, 988, 258, 1095, 165, 1045), q(dark, 165, 1045, 258, 1095, 235, 1300, 195, 1300, 122, 1125), q(light, 300, 1118, 450, 1037, 450, 1180), q(dark, 300, 1118, 450, 1180, 450, 1300, 274, 1300)]
air('DAL', 'DL', 'Delta', ('DELTA', '#0b2a5b', dict(sp=.1, x=.3)), B('#0b2a5b') + [['t', "M.1 .06 L.155 .17 L.1 .2 L.045 .17 Z", '#e01933'], ['t', "M.038 .185 L.093 .215 L0 .275 Z M.162 .185 L.107 .215 L.2 .275 Z", '#991932']], _widget(), '#0b2a5b', '#0b2a5b', 'EDV')
def _globe(sky, sea, land):
    """United's tail, copied from a photo of a 737-800: the globe, with its light meridians cut by thin parallels."""
    def g(x, y): v = (775 - y) / 477; return '%.3f %.3f' % ((x - 124 - v * 386) / 367, v)
    def bar(a, b, d, w0, w1): return "M" + g(*a) + " Q" + g(*b) + " " + g(*d) + " L" + g(d[0] + w1, d[1]) + " Q" + g(b[0] + (w0 + w1) * .6, b[1]) + " " + g(a[0] + w0, a[1]) + " Z"
    def cut(a, b, d, w): return "M" + g(*a) + " Q" + g(*b) + " " + g(*d) + " L" + g(d[0], d[1] + w) + " Q" + g(b[0], b[1] + w) + " " + g(a[0], a[1] + w) + " Z"
    ball = lambda k: "M" + g(330, 455 - k) + " Q" + g(500 + k, 470 - k) + " " + g(545 + k, 650) + " L" + g(560, 900) + " L" + g(-100, 900) + " L" + g(200, 560) + " Z"
    bars = ' '.join(bar(*v) for v in (((345, 505), (205, 620), (170, 790), 8, 34), ((362, 495), (262, 600), (252, 790), 8, 36), ((378, 488), (335, 600), (340, 790), 9, 36), ((392, 482), (400, 590), (420, 790), 9, 34), ((405, 476), (456, 570), (488, 790), 9, 30), ((418, 472), (500, 540), (528, 700), 8, 24)))
    return fin(sky) + [['f', ball(9), land], ['f', ball(0), sea], ['f', bars, land], ['f', ' '.join(cut(*v) for v in (((290, 560), (400, 590), (455, 480), 7), ((210, 665), (420, 690), (505, 545), 8), ((250, 790), (470, 760), (545, 640), 9))), sea], ['f', "M-9 -2 L-.02 -2 L-.02 .4 L-9 .4 Z", W]]
air('UAL', 'UA', 'United', ('UNITED', '#0a33a8', dict(big=1, size=.5)), B(GREY, .8, .44) + [['b', "M.0 .72 C.05 .8 .1 .8 .2 .8 L.7 .8 L.7 .825 L.2 .825 C.1 .825 .05 .83 .0 .75 Z", '#5d6a7a']], _globe('#0b3fb0>#35b4ea', '#0a2f9a', '#7fd0f4'), '#0a33a8', '#0a33a8', 'GJS UCA ASH AWI')
def _heart():
    """Southwest's tail, copied from a photo of N8642E: yellow, red, then blue again, with silver lines between."""
    k = lambda px, py: ('%.3f' % ((px - 1302) / 137), '%.3f' % ((py - 55) / 137))
    def edge(c, a, b, m, d, e, dx=0): return ['r', f("M", *k(a[0] + dx, a[1]), "C", *k(b[0] + dx, b[1]), *k(m[0] + dx, m[1]), *k(d[0] + dx, d[1]), "L", *k(e[0] + dx, e[1]), "L 3 1.6 L 3 -.3 Z"), c]
    o = []
    for c, *p in (('#ffb81c', (1075, 20), (1052, 105), (1000, 160), (905, 188), (860, 200)), ('#d5152e', (1160, 20), (1134, 105), (1080, 155), (975, 186), (930, 200)), ('#304cb2', (1275, 20), (1235, 100), (1165, 158), (1060, 183), (1010, 200))): o += [edge('#d3d9e3', *p, dx=-6), edge(c, *p, dx=6)]
    b = lambda c, *q: ['f', f("M", *q[0], "Q", *q[1], *q[2], "L3", q[2][1], "L3 -1 Z"), c]
    return o, fin('#304cb2') + [b('#d3d9e3', (-.24, -.1), (-.2, .3), (-.3, 2)), b('#ffb81c', (-.18, -.1), (-.14, .3), (-.24, 2)), b('#d3d9e3', (.2, -.1), (.25, .3), (.05, 1.1)), b('#d5152e', (.26, -.1), (.31, .3), (.1, 1.1)), b('#d3d9e3', (.72, -.1), (.82, .1), (.92, .4)), b('#304cb2', (.78, -.1), (.88, .1), (.98, .4))]
air('SWA', 'WN', 'Southwest', ('Southwest', '#ffffff', dict(big=1, size=.55)), *_heart(), '#304cb2', '#d5152e', base='#304cb2', win='#10193a')
air('JBU', 'B6', 'JetBlue', ('jetBlue', '#ffffff', BIG), [], fin('#0a2f8f') + sum([disc('#4f9be8', .035, x * .13 - .3, y * .13 - .36) for x in range(6) for y in range(6) if (x + y) % 2 == 0], []), '#0a2f8f', '#4f9be8', base='#0b3aa5', win='#071a4a')
def face(c='#f7f9fb', x=.0, y=-.08, k=1.0):
    """The man on Alaska's tail, with his fur hood, in as few strokes as still read as him."""
    q = lambda c, d, *w: ['c', ' '.join(_at(d, x, y, k)), c, *w]
    return [q(c, "M -.12 -.2 C -.04 -.27 .1 -.26 .16 -.17 C .21 -.09 .2 .06 .15 .16 C .12 .22 .06 .27 .01 .27 C -.06 .27 -.1 .2 -.12 .13 C -.17 .1 -.18 .0 -.17 -.07 C -.17 -.13 -.15 -.17 -.12 -.2 Z"),
            q(NAVY_ASA, "M -.1 -.14 C -.03 -.19 .07 -.19 .12 -.12 L .13 -.03 C .1 -.07 .06 -.08 .03 -.06 L -.03 -.06 C -.06 -.08 -.09 -.07 -.12 -.04 Z"), q(NAVY_ASA, "M -.1 -.01 L -.03 -.015 L -.05 .015 Z M .03 -.015 L .1 -.01 L .06 .015 Z"),
            q(NAVY_ASA, "M -.02 .0 L -.035 .07 L .03 .07 L .01 .06 L -.01 .055 Z"), q(NAVY_ASA, "M -.07 .1 C -.03 .085 .03 .085 .08 .1 C .04 .14 -.03 .14 -.07 .1 Z"), q(NAVY_ASA, "M -.06 .17 C -.02 .2 .04 .2 .08 .17 L .05 .23 L -.02 .23 Z"), q(NAVY_ASA, "M .13 .0 C .12 .08 .1 .13 .08 .17 L .12 .14 C .15 .1 .16 .04 .15 -.02 Z")]
NAVY_ASA = '#01426a'
def _at(d, x, y, k):
    o = []; n = 0
    for t in d.split():
        if t.isalpha(): o.append(t)
        else: o.append('%.3f' % (float(t) * k + (y if n % 2 else x))); n += 1
    return o
air('ASA', 'AS', 'Alaska', ('Alaska', '#01426a', dict(big=1, i=1)), swoop('#00a7c7', -4.4) + swoop('#8bd12b', -4.0) + swoop('#01426a', -3.7), fin('#01426a') + flick('#00a7c7', .05, .1, 1.1) + flick('#8bd12b', .2, .2, .8) + face(), '#01426a', '#01426a', 'QXE')
def _pualani():
    """Hawaiian's tail, copied from a photo of N228HA: Pualani, a red hibiscus in her hair, purple below and magenta above."""
    g = lambda *a: 'M' + ' L'.join('%.3f %.3f' % ((a[i] - 607) / 199, (a[i + 1] - 865) / 199) for i in range(0, len(a), 2)) + ' Z'
    e = lambda r, x, y: circle(r / 199, (x - 607) / 199, (y - 865) / 199)
    skin = g(612, 838, 598, 838, 584, 850, 578, 866, 576, 886, 566, 906, 572, 912, 569, 919, 573, 925, 569, 933, 573, 943, 590, 946, 604, 950, 612, 966, 613, 1040, 640, 1040, 636, 960, 638, 900, 634, 862)
    hair = g(580, 856, 590, 832, 606, 814, 630, 806, 655, 812, 672, 840, 672, 1040, 630, 1040, 640, 900, 628, 866, 606, 848)
    return fin('#40208a>#c2186c') + [['c', hair, '#35187a'], ['c', skin, '#f6f4f7'], ['c', g(579, 869, 589, 865, 594, 870, 586, 875) + ' ' + g(578, 858, 588, 855, 598, 860, 588, 859), '#35187a'], ['c', g(569, 919, 581, 923, 570, 929), '#c2186c'],
        ['c', ' '.join(e(*v) for v in ((15, 636, 836), (15, 657, 826), (16, 668, 848), (15, 648, 862), (13, 634, 852))), '#f0503c'], ['c', e(5, 652, 846), '#8f1d3a']]
def _petal(c, x0, y0, x1, y1, w):
    mx, my, dx, dy = (x0 + x1) / 2, (y0 + y1) / 2, (y1 - y0) * w, (x0 - x1) * w
    return ['r', f("M", x0, y0, "Q", mx + dx, my + dy, x1, y1, "Q", mx - dx, my - dy, x0, y0, "Z"), c]
def _bloom(c, x, y, r): return ['b', ' '.join(f("M", x, y, "Q", x + r * .1 * math.cos(t - .5), y + r * math.sin(t - .5), x + r * .1 * math.cos(t), y + r * math.sin(t), "Q", x + r * .1 * math.cos(t + .5), y + r * math.sin(t + .5), x, y, "Z") for t in (math.pi * (.95 + i * .275) for i in range(5))), c]
air('HAL', 'HA', 'Hawaiian', ('HAWAIIAN', '#40208a', dict(big=1, size=.36)),
    [_bloom('#d3d6da', .37, .62, .62), _bloom('#dcdfe3', .47, .85, .72), _bloom('#d3d6da', .56, .95, .5), ['r', "M-1.2 -.4 C-1.25 .3 -1.4 .7 -1.9 1.3 L4 1.3 L4 -.4 Z", '#40208a'],
     _petal('#b02a90', -.95, .62, -1.62, .02, .3), _petal('#b02a90', -.9, .6, -.72, -.02, .3), _petal('#d81b60', -1.1, .7, -1.95, .28, .28), _petal('#c4246f', -1.1, .74, -2.1, .72, .2), _petal('#e0245e', -1.0, .62, -1.12, .1, .24), _petal('#d81b60', -.95, .66, -.62, .2, .3)], _pualani(), W, W)
air('NKS', 'NK', 'Spirit', ('spirit', '#111111', BIG), [], fin('#ffec00'), '#ffec00', '#111111', base='#ffec00')
# Frontier: every tail carries another animal, so the regular paint shows the sky and the pale foreground they all share.
air('FFT', 'F9', 'Frontier', ('FRONTIER', '#00623b', dict(big=1, size=.56, i=1)),
    [['b', "M.86 1.2 L1.02 -.2 L1.2 -.2 L1.2 1.2 Z", '#c3d5e6'], ['b', "M.9 1.2 L1.06 -.2 L1.2 -.2 L1.2 1.2 Z", '#dfe8f0'], ['b', "M.12 .6 L.155 .6 L.15 .635 L.78 .635 L.775 .69 L.72 .69 L.715 .66 L.13 .66 Z", '#1b7fb5']],
    fin('#dfe8f0>#0a6fc2') + [['f', "M-1 -.3 L-1 .3 C.1 .34 .25 .24 .5 .26 C.7 .28 .8 .2 1.2 .22 L1.2 -.3 Z", '#dfe8f0']], '#00623b', '#1b7fb5')
def _sun():
    """Allegiant's tail, copied from a side view of an A320: a sun rising from the back of the fin's foot."""
    p = [(900, 1545), (940, 1523), (1078, 1482), (985, 1437), (1118, 1428), (1040, 1362), (1132, 1394), (1088, 1300), (1168, 1362), (1155, 1228), (1222, 1338), (1240, 1198), (1274, 1338), (1328, 1205), (1348, 1290), (1420, 1310), (1420, 1545)]
    v = lambda y: (1530 - y) / 412
    return fin('#1455b8') + [['f', 'M' + ' L'.join(f((x - 906 - v(y) * 348) / 377, v(y)) for x, y in p) + ' Z', '#ffc21c>#f0561f']]
air('AAY', 'G4', 'Allegiant', ('allegiant', '#1455b8', dict(big=1, size=.5)),
    [['b', "M.43 -.2 C.53 .1 .58 .7 .66 1.2 L1.2 1.2 L1.2 -.2 Z", '#ffc21c'], ['b', "M.445 -.2 C.545 .1 .6 .7 .68 1.2 L1.2 1.2 L1.2 -.2 Z", '#f0661f'], ['b', "M.5 -.2 C.6 .1 .65 .7 .73 1.2 L1.2 1.2 L1.2 -.2 Z", '#ffc21c'], ['b', "M.515 -.2 C.615 .1 .665 .7 .745 1.2 L1.2 1.2 L1.2 -.2 Z", '#1455b8']], _sun(), '#1455b8', '#1455b8')
def _letter_s():
    """Sun Country's tail, copied from a photo of a 737-800: a sun around a blue S, blue at the tip and in the front corner."""
    ray = lambda t: f("M", -.04 + .3 * math.cos(t - .16), .14 + .31 * math.sin(t - .16), "L", -.04 + .43 * math.cos(t), .14 + .47 * math.sin(t), "L", -.04 + .3 * math.cos(t + .16), .14 + .31 * math.sin(t + .16), "Z")
    n = '#1b3278'
    return fin('#ee5a24') + poly([(-1, -.7), (1, -.7), (1, -.28), (.35, -.31), (.05, -.4), (-1, -.4)], n) + poly([(-1.5, .3), (-.56, .3), (-.41, .49), (-.41, .9), (-1.5, .9)], n) + [['c', ' '.join(ray(math.pi * (.06 + i / 6)) for i in range(12)), n], ['c', '=S', n, .66, -.04, .37, .05, 0, 0]]
air('SCX', 'SY', 'Sun Country', ('sun country', '#ffffff', dict(big=1, size=.42)),
    [['b', "M-.2 -.2 L.43 -.2 C.48 .15 .4 .75 .6 1.2 L-.2 1.2 Z", '#ee5a24'], ['b', "M.825 -.2 C.795 .3 .72 .8 .45 .93 L.45 1.2 L1.2 1.2 L1.2 -.2 Z", '#ee5a24'], ['b', "M.845 -.2 C.815 .4 .74 .87 .5 1 L.5 1.2 L1.2 1.2 L1.2 -.2 Z", '#1b3278']], _letter_s(), '#1b3278', '#1b3278')
def _tick(frame, x0, y0, k):
    """Breeze's check mark, copied from a side view of an A220: it starts on the tail end and rises over the fin."""
    q = lambda *a: ' '.join('%.3f' % ((v - (y0 if i % 2 else x0)) / k) for i, v in enumerate(a))
    return [frame, "M" + q(800, 372) + " C" + q(880, 380, 940, 410, 975, 440) + " L" + q(1130, 290) + " C" + q(1200, 220, 1270, 196, 1355, 195) + " L" + q(980, 545) + " Z", '#c9dcf8']
air('MXY', 'MX', 'Breeze', ('Breeze', '#0a1f9a', dict(big=1, size=.42)),
    [['b', "M.6 -.2 L.75 1.2 L1.2 1.2 L1.2 -.2 Z", '#0c22ac'], _tick('r', 1310, 375, 195)], fin('#0c22ac') + [_tick('c', 1275, 226, 308)], '#0a1a80', '#0a1a80', base='#1c79e6', win='#dfe9f5')
air('VXP', 'XP', 'Avelo', ('avelo', '#4b2e83', BIG), tail('#f9c22e', '#00a5a8', '#4b2e83', w=.28), fin('#4b2e83') + diag('#00a5a8', '#f9c22e', x=.05, w=.2), '#4b2e83', '#4b2e83')
air('FDX', 'FX', 'FedEx', two(('Fed', '#4d148c'), ('Ex', '#ff6200'), big=1, size=.66), tail('#4d148c', at=-2.6), fin('#4d148c') + [['c', '=Fed', '#ffffff', .165, -.15, .15, .03, 0, 0], ['c', '=Ex', '#ff6200', .165, .05, .15, .03, 0, 0]], W, W, cargo=1)
def _shield(r, y=.14, x=-.02):
    g = lambda *a: ' '.join('%.3f' % ((x if i % 2 == 0 else y) + v * r) for i, v in enumerate(a))
    return "M" + g(-1, -.85) + " C" + g(-.5, -1.12, .5, -1.12, 1, -.85) + " L" + g(1, .2) + " C" + g(1, .75, .45, .85, 0, 1.12) + " C" + g(-.45, .85, -1, .75, -1, .2) + " Z"
air('UPS', '5X', 'UPS', ('Worldwide Services', '#3a2418', dict(size=.24)),
    [['b', "M.44 -.2 L.44 .03 C.6 .06 .71 .36 .775 1.2 L1.2 1.2 L1.2 -.2 Z", '#f5a100'], ['b', "M.44 -.2 L.44 .015 C.62 .03 .745 .3 .815 1.2 L1.2 1.2 L1.2 -.2 Z", '#33201a']],
    fin('#33201a') + [['c', _shield(.24), '#e8a91c'], ['c', "M-.23 -.01 C-.12 -.03 .08 -.06 .19 -.05 L.19 .19 C.19 .3 .08 .32 -.02 .38 C-.12 .32 -.23 .3 -.23 .19 Z", '#33201a'], ['c', '=ups', '#e8a91c', .25, -.02, .2, .035, 0, 0]], W, W, cargo=1)
# Atlas holding up the world, traced from a photo of N862GT's tail, and the blue running down to the belly in front of it.
def world(c):
    q = lambda *a: ' '.join('%.3f' % v for v in atlas(*a))
    lines = ["M" + q(170, 1440) + " L" + q(172, 1465) + " C" + q(180, 1500, 215, 1560, 250, 1590) + " C" + q(290, 1618, 330, 1628, 372, 1640),
             "M" + q(228, 1430) + " C" + q(236, 1500, 252, 1545, 292, 1592), "M" + q(304, 1470) + " C" + q(312, 1520, 330, 1560, 366, 1604), "M" + q(384, 1520) + " C" + q(388, 1550, 394, 1580, 400, 1606),
             "M" + q(200, 1540) + " C" + q(230, 1505, 270, 1485, 330, 1482), "M" + q(246, 1588) + " C" + q(285, 1550, 330, 1530, 400, 1530), "M" + q(318, 1602) + " C" + q(350, 1572, 400, 1558, 466, 1574)]
    man = "M" + q(379, 1705) + " L" + q(384, 1655) + " C" + q(372, 1642, 350, 1632, 322, 1624) + " L" + q(326, 1612) + " C" + q(350, 1618, 365, 1620, 378, 1622) + " C" + q(374, 1600, 404, 1596, 410, 1614) + " C" + q(425, 1602, 436, 1590, 444, 1570) + " L" + q(458, 1574) + " C" + q(452, 1600, 436, 1620, 418, 1632) + " C" + q(414, 1650, 416, 1680, 420, 1703) + " L" + q(404, 1706) + " L" + q(400, 1664) + " L" + q(396, 1705) + " Z"
    return [['c', d, c, .024] for d in lines] + [['c', man, c]]
def atlas(*a):
    """From the photo, which shows the other side and climbs, to the fin's frame, by three corners of the fin."""
    o = []
    for x, y in zip(a[::2], a[1::2]):
        det = (600 - 155) * (1720 - 1465) - (310 - 155) * (1655 - 1465); u = ((x - 155) * (1720 - 1465) - (310 - 155) * (y - 1465)) / det; v = ((600 - 155) * (y - 1465) - (x - 155) * (1655 - 1465)) / det
        o += [.405 + u * -1.292 + v * -.385, -.506 + u * .919 + v * 1.13]
    return o
SWEEP = [['b', "M.96 -.4 L.835 .06 C.79 .36 .7 .72 .59 1.02 L.59 1.3 L1.2 1.3 L1.2 -.2 Z", '#232f7c']]
ANCHOR = [['t', circle(.24, 2.82, .4), '#232f7c', .04], ['t', circle(.033, 2.82, .255), '#232f7c', .028], ['t', "M2.82 .29 L2.82 .565 M2.745 .345 L2.895 .345 M2.69 .45 C2.7 .59 2.94 .59 2.95 .45", '#232f7c', .038]]
air('GTI', '5Y', 'Atlas Air', dict(s='ATLAS AIR', c='#232f7c', parts=[['ATLAS ', '#232f7c'], ['AIR', '#eea02a']], big=1, size=.55, i=1), SWEEP, fin('#232f7c') + world('#f3a42e'), '#232f7c', '#232f7c', cargo=1)
air('GTIW', '', 'Atlas Air', None, [], fin(W), W, W, cargo=1)
air('GTIKN', '', 'Atlas Air', ('KUEHNE+NAGEL', '#232f7c', dict(big=1, size=.3)), SWEEP + ANCHOR, fin('#232f7c') + world('#f3a42e'), '#232f7c', '#232f7c', cargo=1)
air('CKS', 'K4', 'Kalitta Air', ('Kalitta Air', '#b01e2e', dict(big=1, size=.4)), cheat('#b01e2e', '#d9a441', y=.62, h=.07), fin(W) + bands('#b01e2e', '#d9a441', a=.3, b=.62, slope=.05), W, '#b01e2e', cargo=1)
air('PRIME', '', 'Prime Air', ('Prime Air', '#17a4cf', dict(big=1, size=.56, i=1)),
    [['b', "M.8 -.2 C.77 .4 .66 .8 .42 .93 L.42 1.2 L1.2 1.2 L1.2 -.2 Z", '#17a4cf'], ['b', "M.835 -.2 C.805 .5 .7 .9 .5 1.02 L.5 1.2 L1.2 1.2 L1.2 -.2 Z", '#4a5054']],
    fin('#4a5054') + [['c', "M-.36 .2 C-.24 .33 -.06 .35 .08 .25", '#ffffff', .035], ['c', "M.0 .2 L.12 .21 L.09 .32", '#ffffff', .03]], W, '#17a4cf', cargo=1)
air('ATN', '8C', 'Air Transport International', None, [], fin('#1f3f7a') + flick('#c9302c'), W, cargo=1)
air('ABX', 'GB', 'ABX Air', ('ABX AIR', '#1f3f7a'), [], fin(W) + flick('#1f3f7a'), W, cargo=1)
air('NCR', 'N8', 'National Airlines', ('National', '#13294b', BIG), B('#13294b'), fin('#13294b') + star('#d8b25c', .2), W, '#13294b')
air('OAE', 'OY', 'Omni Air', ('OMNI AIR INTERNATIONAL', '#0b2a5b'), stripe('#c8102e', .82, .05), fin('#0b2a5b') + disc('#c8102e', .16), W)
air('SIL', '3M', 'Silver Airways', ('SILVER', '#6b2c91', dict(sp=.1)), [], fin('#d6338f') + flick('#6b2c91'), W, '#6b2c91')
air('KAP', '9K', 'Cape Air', ('CAPE AIR', '#0b3a75'), stripe('#f2a900', .7, .06), fin('#0b3a75') + disc('#f2a900', .15), W)
air('JSX', 'XE', 'JSX', ('JSX', '#c8102e', BIG), stripe('#1b1e23', .74, .3), fin('#1b1e23') + tri('#c8102e', (-.5, .5), (.35, -.5), (.35, .1)), '#1b1e23')

# ==== Canada, Mexico and south
air('ACA', 'AC', 'Air Canada', ('AIR CANADA', BLACK, dict(big=1, size=.4)), B(BLACK, .86, .3), fin(BLACK) + ring('#e01933', .24, .035) + leaf('#e01933', .18), W, BLACK, 'JZA')
air('ROU', 'RV', 'Air Canada Rouge', ('rouge', '#a6192e', BIG), B('#a6192e', .86, .3), fin('#a6192e') + ring(W, .24, .03) + leaf(W, .18), W, '#a6192e')
air('WJA', 'WS', 'WestJet', ('WESTJET', '#0b2f52', dict(big=1, size=.42)), tail('#00a5a5', '#0b2f52'), fin('#0b2f52') + diag('#00a5a5', '#5ac7c0', x=.02, w=.24), '#0b2f52', '#00a5a5', 'WEN')
air('POE', 'PD', 'Porter', ('porter', '#13294b', BIG), [], fin('#13294b') + disc('#5e7ea6', .17) + disc('#13294b', .09), '#13294b', '#13294b')
air('TSC', 'TS', 'Air Transat', ('air transat', '#003c71', dict(big=1, size=.42)), tail('#00a3e0', '#003c71'), fin('#003c71') + star('#00a3e0', .24), '#003c71', '#00a3e0')
air('FLE', 'F8', 'Flair', ('flair', '#111111', BIG), tail('#b5e500', '#111111'), fin('#111111') + flick('#b5e500', 0, 0, 1.2), '#111111', '#b5e500')
air('CJT', 'W8', 'Cargojet', ('CARGOJET', '#13294b', dict(big=1, size=.42)), [], fin('#13294b') + flick('#d9a441', 0, 0, 1.1), W, cargo=1)
air('AMX', 'AM', 'Aeromexico', ('AEROMEXICO', '#0b2343', dict(big=1, size=.36)), swoop('#c8102e', -3.9) + swoop('#0b2343', -3.5), fin('#0b2343') + disc('#c8102e', .2) + bird(W, .7), '#0b2343', '#0b2343', 'SLI')
def _pixels():
    """Volaris: a four-pointed star of colored squares."""
    q = {'#f3eef6': (0, 0), '#e6007e': (0, -1), '#f06ab0': (-1, 0), '#b58fd8': (1, 0), '#8cc63f': (0, 1), '#a6228e': (0, -2, 1, -1), '#6a2a8a': (-1, -1, 0, -3), '#00a0df': (2, 0, 1, 1), '#d5e04a': (-1, 1), '#3f9a3a': (0, 2, -2, 0), '#1f5fa8': (3, 0)}
    return [['c', ' '.join(f('M', a * .115 - .02, b * .115, 'L', a * .115 + .09, b * .115, 'L', a * .115 + .09, b * .115 + .11, 'L', a * .115 - .02, b * .115 + .11, 'Z') for a, b in zip(v[::2], v[1::2])), c] for c, v in q.items()]
air('VOI', 'Y4', 'Volaris', ('volaris', '#111111', BIG), [], fin('#111111') + _pixels(), '#a6228e', '#111111')
air('VIV', 'VB', 'Viva', ('viva', '#ffffff', BIG), tail('#ffffff', '#00a94f', w=.2), fin('#00a94f') + flick('#ffffff', 0, 0, 1.1), '#00a94f', '#ffffff', base='#0aa64c', win='#04421f')
air('AVA', 'AV', 'Avianca', ('avianca', '#e01e2b', BIG), tail('#ff6a5a', '#e01e2b', '#a3101c', w=.4), fin('#e01e2b') + bird(W, 1.1), W, '#e01e2b', 'TAI LRC')
air('CMP', 'CM', 'Copa', ('CopaAirlines', '#0b3a75', dict(big=1, size=.42)), stripe('#c79a3a', .72, .03) + B(GREY, .76, .5), fin('#0b3a75') + ring('#c79a3a', .24, .02) + arcs('#c79a3a', 4, .012), W, '#0b3a75')
air('LAN', 'LA', 'LATAM', ('LATAM', '#1b0088', dict(big=1, sp=.05)), tail('#e8114b', '#1b0088', w=.25), fin('#1b0088') + poly([(-.3, .3), (.05, -.3), (.12, .1)], '#e8114b') + poly([(.05, -.3), (.4, .2), (.12, .1)], '#b0103f'), '#1b0088', '#e8114b', 'TAM LPE LNE LXP')
air('GLO', 'G3', 'GOL', ('GOL', '#ff7020', BIG), [], fin('#ff7020') + ring(W, .15, .05, -.08, 0) + ring(W, .15, .05, .1, 0), W, '#ff7020')
air('AZU', 'AD', 'Azul', ('Azul', '#ffffff', BIG), [], fin('#0a2a66') + poly([(-.2, -.1), (.2, -.2), (.16, .22), (-.1, .26)], '#5ab4e5') + poly([(-.02, -.02), (.2, -.2), (.16, .22)], '#8cc63f'), '#0a2a66', '#5ab4e5', base='#0d2f73', win='#061536')
air('ARG', 'AR', 'Aerolineas Argentinas', ('Aerolineas Argentinas', '#0a4f8f'), swoop('#74bfe8', -4.6) + swoop('#0a4f8f', -3.6), fin('#0a4f8f') + bird(W, 1.1), '#74bfe8', '#0a4f8f')
air('JAT', 'JA', 'JetSMART', ('JetSMART', '#0b2f5b', dict(big=1, size=.42)), tail('#e4002b', '#0b2f5b'), fin('#0b2f5b') + star('#e4002b', .2), '#0b2f5b', '#e4002b', 'JES')
air('SKU', 'H2', 'SKY', ('SKY', '#6c2bd9', BIG), tail('#c44fe0', '#6c2bd9'), fin('#6c2bd9') + flick('#ff5fa2'), '#6c2bd9', '#c44fe0')
air('BWA', 'BW', 'Caribbean', ('Caribbean', '#5b2a86', BIG), [], fin('#5b2a86') + bird('#00a5b5', 1.2) + bird('#f04e98', .7, .06, -.06), W, '#5b2a86')
air('BHS', 'UP', 'Bahamasair', ('bahamasair', '#0099a8', BIG), [], fin('#0099a8') + tri('#ffd200', (-.4, .5), (.35, -.5), (.35, .3)) + tri('#111111', (.1, .5), (.45, -.3), (.45, .5)), W)
air('CAY', 'KX', 'Cayman Airways', ('Cayman Airways', '#c8102e', dict(size=.3)), cheat('#c8102e', y=.62, h=.06) + cheat('#0b3a75', y=.7, h=.06), fin('#0b3a75') + disc(W, .18) + disc('#0a8a4a', .13), W)

# ==== Europe
air('BAW', 'BA', 'British Airways', ('BRITISH AIRWAYS', '#0b2a63'), B('#0b2a63'), fin('#0b2a63') + [['c', "M-.9 .12 C-.3 .2 .1 -.02 .6 -.34 L.6 -.12 C.1 .16 -.3 .34 -.9 .3 Z", W], ['c', "M-.9 .17 C-.3 .24 .1 .03 .6 -.28 L.6 -.18 C.1 .11 -.3 .3 -.9 .25 Z", '#d0122b'], ['c', "M-.5 -.6 C-.1 -.38 .3 -.4 .7 -.62 L.7 -.44 C.3 -.3 -.05 -.28 -.5 -.44 Z", '#d0122b']], '#0b2a63', '#0b2a63', 'CFE SHT EFW')
air('VIR', 'VS', 'Virgin Atlantic', ('virgin atlantic', '#5b2182', dict(big=1, size=.42)), [], fin('#d0103a') + flick(W, 0, 0, .9), '#d0103a', '#d0103a', 'VGI', base='#eceff3')
air('EZY', 'U2', 'easyJet', ('easyJet', '#ff6600', BIG), tail('#ff6600', at=-2.7), fin('#ff6600'), W, '#ff6600')
air('EJU', 'EC', 'easyJet Europe', ('easyJet', '#ff6600', BIG), tail('#ff6600', at=-2.7), fin('#ff6600'), W, '#ff6600')
air('EZS', 'DS', 'easyJet Switzerland', ('easyJet', '#ff6600', BIG), tail('#ff6600', at=-2.7), fin('#ff6600'), W, '#ff6600')
air('RYR', 'FR', 'Ryanair', ('RYANAIR', '#0b2a78', dict(big=1, size=.42)), B('#0b2a78') + stripe('#f4c300', .8, .03), fin('#0b2a78') + [['c', "M-.1 .3 C.12 .1 .1 -.1 .0 -.3 C.2 -.14 .26 .14 .04 .32 Z", '#f4c300'], ['c', "M-.1 .3 C-.02 .12 -.06 0 -.14 -.08 C.02 -.02 .08 .16 -.1 .3 Z", '#f4c300']], '#0b2a78', '#0b2a78', 'RUK MAY RYS LDM')
air('EXS', 'LS', 'Jet2', ('Jet2.com', '#e31b23', BIG), [], fin('#e31b23') + tri('#f5a800', (-.7, .55), (.3, -.6), (-.1, .55)), '#e31b23', '#e31b23', base='#dfe4e9')
air('TOM', 'BY', 'TUI', ('TUI', '#d40e14', BIG), swoop('#70cbf4', -5) , fin('#70cbf4') + [['c', "M-.2 -.12 L.2 -.12 M0 -.12 C-.06 .06 -.2 .1 -.2 .02 M0 -.1 C-.02 .2 .2 .2 .2 .0", '#d40e14', .06]], '#70cbf4', '#70cbf4', 'TUI TFL TFA JAF BLX')
air('DLH', 'LH', 'Lufthansa', ('Lufthansa', '#05164d', dict(big=1, size=.44)), tail('#05164d', at=-1.5, lean=.7), fin('#05164d') + ring(W, .2, .018) + crane(W), W, '#05164d', 'CLH CIB LHX')
air('GEC', 'LH', 'Lufthansa Cargo', ('Lufthansa Cargo', '#05164d', dict(big=1, size=.4)), tail('#05164d', at=-1.5, lean=.7), fin('#05164d') + ring(W, .2, .018) + crane(W), W, '#05164d', cargo=1)
air('OCN', '4Y', 'Discover', ('Discover', '#0b2a4a', BIG), swoop('#ffb000', -4.5) + swoop('#0b2a4a', -3.6), fin('#0b2a4a') + disc('#ffb000', .16), W, '#ffb000')
air('EWG', 'EW', 'Eurowings', ('Eurowings', '#97004d', dict(big=1, size=.42)), tail('#5fc3e8', '#97004d', w=.4), fin('#97004d') + tri('#5fc3e8', (-.6, .6), (.35, -.55), (.35, -.1)), W, '#97004d', 'EWE GWI EWL')
air('CFG', 'DE', 'Condor', ('Condor', '#111111', BIG), [['b', f("M", i * .0834, "-1 L", i * .0834 + .0417, "-1 L", i * .0834 + .0417, "2 L", i * .0834, "2 Z"), '#f4b63f'] for i in range(12)], bars('#f4b63f', W, '#f4b63f', W, '#f4b63f', W), '#f4b63f', '#f4b63f')
air('AUA', 'OS', 'Austrian', ('Austrian', '#d81e05', BIG), B('#d81e05', .9, .45), fin(W) + bands('#d81e05', W, '#d81e05', a=.12, b=1.0), '#d81e05', '#d81e05')
air('SWR', 'LX', 'SWISS', ('SWISS', '#d8232a', BIG), [], fin('#d8232a') + cross(W), W, '#d8232a')
air('EDW', 'WK', 'Edelweiss', ('Edelweiss', '#c8102e', BIG), [], fin('#c8102e') + petals(W, 8, .22) + disc('#f4c300', .06), W, '#c8102e')
air('OAW', '2L', 'Helvetic', ('helvetic', '#c8102e', BIG), [], fin('#c8102e') + cross(W, .05, .16), W)
air('BEL', 'SN', 'Brussels Airlines', ('brussels airlines', '#0b1f45', dict(big=1, size=.38)), [], fin(W) + sum([disc('#e4002b', .03 + .011 * (3 - abs(i - 3)), -.2 + i * .07, .22 - i * .08 + (j - 1) * .13) for i in range(7) for j in range(3)], []), W, '#e4002b')
air('KLM', 'KL', 'KLM', ('KLM', '#ffffff', dict(size=.3)), all_('#00a1de') + half(W, .5) + cheat('#0b2a5b', y=.46, h=.06), fin(W) + disc('#00a1de', .05, 0, -.17) + [['c', "M-.17 -.04 L.17 -.04 M-.17 .04 L.17 .04", '#00a1de', .045]], '#00a1de', '#00a1de', 'KLC')
air('AFR', 'AF', 'Air France', ('AIRFRANCE', '#0b1f4b', dict(big=1, size=.4)), [], fin(W) + diag('#0b1f4b', x=-.62, w=.1, lean=.5) + diag(W, x=-.34, w=.1, lean=.5) + sum([diag(c, x=x, lean=.5) for c, x in (('#0b1f4b', -.28), (W, -.18), ('#e1000f', -.06), (W, .06), ('#e1000f', .14), (W, .2), ('#e1000f', .26))], []), W, '#0b1f4b', 'HOP')
air('TRA', 'HV', 'Transavia', ('transavia', '#00a651', BIG), tail('#7ed957', '#00a651'), fin('#00a651') + flick(W, 0, 0, .9), '#00a651', '#00a651')
air('TVF', 'TO', 'Transavia France', ('transavia', '#00a651', BIG), tail('#7ed957', '#00a651'), fin('#00a651') + flick(W, 0, 0, .9), '#00a651', '#00a651')
air('CRL', 'SS', 'Corsair', ('CORSAIR', '#0b3a75', BIG), [], fin('#0b3a75') + flick('#2bb5c9'), W); air('CCM', 'XK', 'Air Corsica', ('AIR CORSICA', '#0b3a75', dict(size=.3)), [], fin('#0b3a75') + disc(W, .16), W); air('FBU', 'BF', 'French Bee', ('french bee', '#0b2a5b', BIG), [], fin('#0072ce') + ring('#ffd200', .15, .05), W)
air('IBE', 'IB', 'Iberia', ('IBERIA', '#d7192d', BIG), [], fin('#d7192d') + tri('#f8b500', (-.8, .6), (.15, -.6), (-.12, .6)), W, '#d7192d', 'ANE IBS')
air('VLG', 'VY', 'Vueling', ('vueling', '#4d4d4d', BIG), tail('#ffcc00', at=-2.6), fin('#ffcc00') + sum([disc('#4d4d4d', .025, x, y) for x, y in ((-.05, .1), (.05, 0), (.13, -.12))], []), '#ffcc00', '#ffcc00')
air('AEA', 'UX', 'Air Europa', ('AirEuropa', '#0b3a8c', BIG), B('#0b3a8c'), fin('#0b3a8c') + flick('#5ab4e5', 0, 0, 1.2) + tri('#e4002b', (-.3, .36), (.1, .1), (-.02, .38)), '#0b3a8c', '#0b3a8c')
air('VOE', 'V7', 'Volotea', ('volotea', '#6d2c3e', BIG), [], fin(W) + bands('#6d2c3e', W, '#e8a0b0', W, '#6d2c3e', W, '#e8a0b0', W), W, '#6d2c3e')
air('BBN', 'NT', 'Binter', ('Binter', '#00843d', BIG), [], fin('#00843d') + bird(W, 1.0), W, 'x'); A['BBN']['wl'] = '#00843d'
air('TAP', 'TP', 'TAP Air Portugal', ('TAP', '#e4002b', dict(big=1, i=1)), [], fin('#e4002b') + tri('#00843d', (-.9, .7), (.32, -.5), (.05, .7)) + diag('#e4002b', x=.22), W, '#00843d', 'PGA')
air('ITY', 'AZ', 'ITA Airways', ('ITA AIRWAYS', '#ffffff', dict(big=1, size=.42)), [], fin('#0a5fb4') + bands('#009246', W, '#ce2b37', a=.05, b=.3, slope=.06), '#0a5fb4', '#ffffff', base='#0a63bd', win='#052c55')
air('NOS', 'NO', 'Neos', ('neos', '#0b3a75', BIG), [], fin('#0b3a75') + ring('#f7941d', .16, .05), W); air('DLA', 'EN', 'Air Dolomiti', ('Air Dolomiti', '#0b2a5b', dict(size=.3)), [], fin('#0b2a5b') + ring(W, .18, .02) + crane(W, .9), W)
air('SAS', 'SK', 'SAS', ('SAS', '#0b1a8c', BIG), swoop('#0b1a8c', -5.2, 1.1), fin('#0b1a8c') + diag('#1c2fb0', x=.2), '#0b1a8c', '#0b1a8c', 'SZS CNO', base='#eef1f4')
air('NOZ', 'DY', 'Norwegian', ('norwegian.com', '#ffffff', dict(big=1, size=.2, x=-.78, y=.12)), nose('#d81939', .235), fin(W) + bands('#d81939', W, '#0b2343', a=.05, b=.42) + disc('#0b2343', .13, .06, -.2), W, '#d81939', 'NAX NSZ IBK NRS')
air('NBT', 'N0', 'Norse', ('norse', '#0b2a4a', BIG), [], fin('#0b2a4a') + flick('#d7a35a', 0, 0, 1.1), W, '', 'UBT'); A['NBT']['wl'] = '#0b2a4a'
air('FIN', 'AY', 'Finnair', ('FINNAIR', '#0b1560', dict(big=1, size=.46)), [], fin(W) + poly([(-.3, .3), (.02, -.28), (.2, -.28), (.1, -.1), (.02, -.1), (-.04, .02), (.1, .02), (.04, .14), (-.1, .14), (-.18, .3)], '#0b1560'), W, '#0b1560')
air('ICE', 'FI', 'Icelandair', ('ICELANDAIR', '#1d2a8c', dict(big=1, size=.62)), tail('#5cc4ee', '#1d2380', at=-1.75, w=.42), fin('#1d2380') + [['f', "M-3 -1 L.2 -1 L.2 2 L-3 2 Z", '#5cc4ee'], ['c', "M-.07 -.14 C.04 -.22 .12 -.1 .26 -.17 L.23 -.05 C.1 .0 .03 -.11 -.09 -.03 Z M-.1 .03 C.0 -.05 .07 .05 .17 .0 L.14 .11 C.05 .15 .0 .05 -.11 .15 Z", W]], '#1d2380', '#1d2380')
air('WZZ', 'W6', 'Wizz Air', ('WIZZ', '#ffffff', dict(big=1, sp=.05)), all_('#c6007e') + [['b', "M-1 -1 L.36 -1 C.44 .3 .5 .7 .58 2 L-1 2 Z", W]] + [['b', "M.36 -1 C.44 .3 .5 .7 .58 2 L.62 2 C.54 .7 .48 .3 .4 -1 Z", '#1c1c7a']], fin('#c6007e') + diag('#1c1c7a', x=.2), '#c6007e', '#1c1c7a', 'WMT WAZ')
A['WZZ']['text']['c'] = '#c6007e'
A['WUK'] = dict(A['WZZ'], iata='W9', name='Wizz Air UK', also=[])
air('LOT', 'LO', 'LOT Polish', ('LOT', '#11397e', BIG), stripe('#11397e', .72, .05), fin('#11397e') + ring(W, .2, .022) + crane(W, .95), W, '#11397e')
air('ENT', 'E4', 'Enter Air', ('enter air', '#0b2a5b', BIG), [], fin('#0b2a5b') + flick('#f7941d', 0, 0, 1.1), W); air('CSA', 'OK', 'Czech Airlines', ('CZECH AIRLINES', '#0b3a75', dict(size=.3)), [], fin(W) + diag('#0b3a75', '#5ab4e5', '#e4002b', W, x=-.2, w=.16), W); air('TVS', 'QS', 'Smartwings', ('Smartwings', '#f36f21', BIG), [], fin('#f36f21') + flick(W), W, '#f36f21', 'TVP TVQ')
air('ROT', 'RO', 'TAROM', ('TAROM', '#0b3a75', BIG), [], fin('#0b3a75') + ring(W, .18, .02) + bird(W, .6), W); air('AFL', 'SU', 'Aeroflot', ('AEROFLOT', '#0b2a7a', dict(big=1, size=.4)), B('#0b2a7a', .84), fin('#0b2a7a') + bands(W, '#1c5cc4', '#d52b1e', a=.12, b=.5, slope=.12), '#0b2a7a', '#f36f21', base='#dfe4ea')
air('SBI', 'S7', 'S7', ('S7', '#ffffff', BIG), [], fin('#bed600') + disc(W, .16) + disc('#bed600', .08), '#bed600', '#bed600', base='#b5d000', win='#48550a')
air('AEE', 'A3', 'Aegean', ('AEGEAN', '#0b2f5b', BIG), [], fin('#0b2f5b') + bird(W, 1.0) + disc('#f36f21', .05, .14, -.2), W, '#0b2f5b'); air('OAL', 'OA', 'Olympic Air', ('OLYMPIC', '#0b3a8c', BIG), [], fin('#0b3a8c') + sum([ring(c, .07, .02, x, y) for c, x, y in (('#5ab4e5', -.14, -.05), ('#ffd200', -.05, .05), (W, .04, -.05), ('#8cc63f', .13, .05), ('#e4002b', .22, -.05))], []), W)
air('THY', 'TK', 'Turkish Airlines', ('TURKISH AIRLINES', '#1b3f8b', dict(big=1, size=.32)), swoop('#d3d9e0', -5), fin('#e30a17') + ring(W, .2, .022) + [['c', "M-.17 .08 C-.02 .06 .08 -.02 .16 -.14 C.12 .02 .02 .12 -.13 .13 Z", W]], W, '#e30a17', 'TKJ')
air('PGT', 'PC', 'Pegasus', ('flypgs.com', '#e4002b', BIG), [], fin('#ffcf00') + flick('#e4002b', 0, 0, 1.1), W, '#e4002b'); air('SXS', 'XQ', 'SunExpress', ('SunExpress', '#003a70', BIG), [], fin('#003a70') + disc('#ff8200', .2) + disc('#ffc72c', .12), W, '#ff8200'); air('CAI', 'XC', 'Corendon', ('corendon', '#e4002b', BIG), [], fin('#e4002b') + flick(W), W, '#e4002b', 'CND CXI')
air('EIN', 'EI', 'Aer Lingus', ('Aer Lingus', '#00655e', dict(big=1, size=.42)), B('#00838a', .88, .4), fin('#00655e') + shamrock(W), '#00655e', '#00655e', 'EAI EUK')
air('BTI', 'BT', 'airBaltic', ('airBaltic', '#0b2a5b', BIG), tail('#c5e000', at=-2.6), fin('#c5e000'), '#c5e000', '#c5e000'); air('LGL', 'LG', 'Luxair', ('LUXAIR', '#0b2a4a', dict(big=1, sp=.08)), [], fin('#0b2a4a') + flick('#5ab4e5') + tri('#e4002b', (-.2, .34), (.1, .1), (.1, .3)), W); air('CTN', 'OU', 'Croatia Airlines', ('CROATIA AIRLINES', '#0b3a8c', dict(size=.3)), [], fin('#0b3a8c') + sum([poly([(-.18 + i * .09, -.1 + j * .09), (-.09 + i * .09, -.1 + j * .09), (-.09 + i * .09, -.01 + j * .09), (-.18 + i * .09, -.01 + j * .09)], '#e4002b' if (i + j) % 2 == 0 else W) for i in range(4) for j in range(3)], []), W)
air('ASL', 'JU', 'Air Serbia', ('AirSERBIA', '#0b2a5b', BIG), [], fin('#0b2a5b') + diag('#c8102e', '#0b2a5b', x=.05, w=.14) + star(W, .1, -.1, .1), W); air('BUC', 'FB', 'Bulgaria Air', ('Bulgaria Air', '#c8102e', BIG), [], fin(W) + bands('#c8102e', '#00843d', W, a=.1, b=1.0), W, '', 'LZB'); A['BUC']['wl'] = '#c8102e'
air('BCS', 'QY', 'DHL', ('DHL', '#d40511', dict(big=1, size=.7, i=1)), half('#ffcc00', -2), fin('#ffcc00') + [['c', "M-.4 .0 L.4 .0 M-.4 .06 L.4 .06", '#d40511', .025]], '#ffcc00', '#d40511', 'DHK DHL DAE DHX BOX DHA', base='#ffcc00', cargo=1); air('CLX', 'CV', 'Cargolux', ('cargolux', '#0b2a4a', BIG), [], fin(W) + poly([(-.2, -.05), (.0, -.2), (.2, -.05), (.0, .1)], '#e4002b') + poly([(-.2, -.05), (.0, .1), (.0, .3), (-.2, .15)], '#5ab4e5') + poly([(.2, -.05), (.0, .1), (.0, .3), (.2, .15)], '#0b2a4a'), W, '#e4002b', 'ICV', cargo=1); air('TAY', '3V', 'ASL Airlines', ('ASL', '#0b2a5b', BIG), [], fin('#0b2a5b') + tri('#f7941d', (-.4, .4), (.3, -.4), (.3, .0)), W, '', 'ABR FPO', cargo=1); A['TAY']['wl'] = '#0b2a5b'
air('WIF', 'WF', 'Widerøe', ('WIDEROE', '#00703c', dict(big=1, size=.44)), B('#00703c', .8, .3), fin('#00703c') + tri(W, (-.3, .2), (.1, -.24), (.24, .1)), W, '#00703c'); air('LOG', 'LM', 'Loganair', ('Loganair', '#13294b', BIG), [], fin('#13294b') + [['c', "M-.7 -.2 L.7 -.2 M-.7 .15 L.7 .15 M-.12 -.7 L-.12 .7 M.16 -.7 L.16 .7", '#c8102e', .05], ['c', "M-.7 -.03 L.7 -.03 M.02 -.7 L.02 .7", '#d8dde3', .012]], W, '#13294b'); air('AUR', 'GR', 'Aurigny', ('AURIGNY', '#0b2a4a', dict(size=.3)), [], fin('#ffcd00') + cross('#c8102e', .04, .2), W)
air('KZR', 'KC', 'Air Astana', ('air astana', '#00667a', BIG), [], fin('#00667a') + ring('#c79a3a', .19, .03) + star('#c79a3a', .11, 0, 0, 8, .6), W, '#c79a3a'); air('UZB', 'HY', 'Uzbekistan Airways', ('UZBEKISTAN', '#0072bc', BIG), B('#0a8a4a', .88), fin('#0072bc') + ring('#ffd200', .19, .025) + bird('#ffd200', .6), W); air('AHY', 'J2', 'Azerbaijan Airlines', ('AZAL', '#0b2a5b', BIG), [], fin('#0b3f8c') + star(W, .2, 0, 0, 8, .6), W); air('AUI', 'PS', 'Ukraine International', ('UIA', '#0b3a8c', BIG), [], fin('#0b3a8c') + flick('#ffd500', 0, 0, 1.2), W)

# ==== Middle East and Africa
air('UAE', 'EK', 'Emirates', ('Emirates', '#c79a3a', BIG), [], fin('#ffffff') + [['f', "M-3 .0 C-.4 .5 .5 .35 3 1.3 L3 -3 L-3 -3 Z", '#00793f'], ['f', "M-3 .32 C-.4 .72 .5 .62 3 1.6 L3 1.22 C.5 .3 -.4 .45 -3 .0 Z", '#ffffff'], ['c', "M.12 -.7 L.7 -.7 L.7 .8 L-.05 .8 C.1 .2 .16 -.2 .12 -.7 Z", '#111111'], ['c', "M-.6 -.7 L.13 -.7 C.16 -.4 .14 -.2 .1 -.02 C-.1 -.18 -.3 -.22 -.6 -.2 Z", '#d71a21']], W, '#d71a21')
air('ETD', 'EY', 'Etihad', ('ETIHAD', '#bd8b13', dict(big=1, sp=.06)), [], fin('#cdb57f') + poly([(-.5, .6), (.0, -.1), (.1, .6)], '#e3d3aa') + poly([(.0, -.1), (.5, -.6), (.4, .3)], '#a98a45') + poly([(-.1, .1), (.2, -.4), (.3, .4)], '#7d6330'), '#cdb57f', '#bd8b13', base='#eee9df')
air('QTR', 'QR', 'Qatar Airways', ('QATAR', '#5c0632', dict(big=1, sp=.06)), [], fin('#d3d7dc') + [['c', "M-.1 .3 C-.2 .1 -.12 -.1 -.2 -.3 C-.02 -.16 .02 -.1 .04 .0 C.1 -.12 .18 -.2 .3 -.26 C.18 -.08 .16 .08 .08 .16 L.02 .3 Z", '#5c0632']], '#d3d7dc', '#5c0632', base='#dfe2e6')
air('SVA', 'SV', 'Saudia', ('SAUDIA', '#00573d', BIG), tail('#c79a3a', '#00573d', w=.18), fin('#00573d') + [['c', "M-.16 .2 L.16 .02 M.16 .2 L-.16 .02 M0 .16 L0 -.12", '#d9c27a', .03]] + fan('#d9c27a', 5, .16, 0, -.04), '#00573d', '#00573d', base='#ece6d8'); air('FDB', 'FZ', 'flydubai', ('flydubai', '#0067b1', BIG), tail('#f7941d', '#0067b1', w=.25), fin('#0067b1') + flick('#f7941d', 0, 0, 1.0), W, '#f7941d'); air('GFA', 'GF', 'Gulf Air', ('GULF AIR', '#8b6f3e', BIG), [], fin('#8b6f3e') + bird('#f0e4c8', 1.2), W, '#8b6f3e'); air('OMA', 'WY', 'Oman Air', ('OMAN AIR', '#007a8a', BIG), swoop('#c79a3a', -4.2) + swoop('#007a8a', -3.8), fin('#007a8a') + flick('#d9c27a', 0, 0, 1.1), W, '#007a8a')
air('KAC', 'KU', 'Kuwait Airways', ('KUWAIT', '#0a5fb4', BIG), [], fin('#0a5fb4') + bird(W, 1.2), W, '#0a5fb4'); air('RJA', 'RJ', 'Royal Jordanian', ('ROYAL JORDANIAN', '#c79a3a', dict(size=.3)), B('#3a3a42', .7, .1), fin('#3a3a42') + star('#c79a3a', .12, 0, -.12, 7, .5) + bands('#c8102e', a=0, b=.12), '#3a3a42', '#c79a3a', base='#e9e6df'); air('MEA', 'ME', 'Middle East Airlines', ('MEA', '#c8102e', BIG), stripe('#c8102e', .8, .05), fin(W) + poly([(0, -.3), (.2, .16), (-.2, .16)], '#00843d') + poly([(-.03, .16), (.03, .16), (.03, .26), (-.03, .26)], '#00843d'), W, '#c8102e'); air('ELY', 'LY', 'EL AL', ('EL AL', '#0b3a8c', BIG), stripe('#c5ccd4', .74, .05) + stripe('#0b3a8c', .8, .04), fin(W) + bands('#0b3a8c', a=.72, b=.86) + bands('#0b3a8c', a=.12, b=.26) + poly([(0, -.14), (.13, .08), (-.13, .08)], '#0b3a8c') + poly([(0, .15), (.13, -.07), (-.13, -.07)], '#0b3a8c'), W, '#0b3a8c'); air('ABY', 'G9', 'Air Arabia', ('airarabia', '#d0103a', BIG), [], fin('#d0103a') + bird(W, 1.1), W, '#d0103a', 'ABP MAC'); air('KNE', 'XY', 'flynas', ('flynas', '#00a5a0', BIG), [], fin('#00a5a0') + flick('#7a2a8c', 0, 0, 1.1), W, '#7a2a8c'); air('FAD', 'F3', 'flyadeal', ('flyadeal', '#5a2d82', BIG), [], fin('#5a2d82') + flick('#c5e000', 0, 0, 1.1), W, '#c5e000'); air('RXI', 'RX', 'Riyadh Air', ('RIYADH AIR', '#ffffff', dict(big=1, size=.4)), [], fin('#3d2a7d') + flick('#8f7ae0', 0, 0, 1.2), '#3d2a7d', '#8f7ae0', base='#4c3896', win='#1c1240')
air('JZR', 'J9', 'Jazeera', ('Jazeera', '#0b4da2', BIG), [], fin('#0b4da2') + disc(W, .15), W)
air('ETH', 'ET', 'Ethiopian', ('Ethiopian', '#00843d', BIG), [], fin('#00843d') + [['c', "M-.7 .6 C-.1 .4 .1 .1 .1 -.7 L.34 -.7 C.36 0 .2 .4 -.3 .7 Z", '#ffd200'], ['c', "M-.3 .7 C.2 .4 .36 0 .34 -.7 L.8 -.7 L.8 .7 Z", '#d52b1e']], W, '#ffd200'); air('KQA', 'KQ', 'Kenya Airways', ('Kenya Airways', '#c8102e', dict(big=1, size=.4)), cheat('#111111', '#c8102e', '#00843d', y=.66, h=.05), fin('#c8102e') + ring(W, .16, .04), W, '#c8102e'); air('SAA', 'SA', 'South African', ('SOUTH AFRICAN', '#0b2a7a', dict(big=1, size=.36)), [], fin('#0b2a7a') + tri('#e03c31', (-.9, -.7), (.6, -.7), (.5, -.12)) + poly([(-.7, .3), (.5, -.12), (.6, .1), (-.7, .5)], '#ffb81c') + poly([(-.7, .1), (.5, -.2), (.5, -.08), (-.7, .32)], W), W, '#ffb81c')
air('SFR', 'FA', 'FlySafair', ('FlySafair', '#0b2a7a', BIG), [], fin('#0b2a7a') + heart('#e4002b', .17), W); air('MSR', 'MS', 'EgyptAir', ('EGYPTAIR', '#0b2f5b', BIG), B('#0b2f5b', .9), fin('#0b2f5b') + bird('#c79a3a', 1.1), W, '#0b2f5b'); air('RAM', 'AT', 'Royal Air Maroc', ('royal air maroc', '#b5121b', dict(big=1, size=.4)), [], fin(W) + bands('#00753a', '#b5121b', a=.0, b=.24) + star('#b5121b', .2, 0, -.1), W, '#b5121b'); air('DAH', 'AH', 'Air Algerie', ('AIR ALGERIE', '#d52b1e', dict(size=.3)), stripe('#d52b1e', .74, .06), fin(W) + bird('#d52b1e', 1.2), W); air('TAR', 'TU', 'Tunisair', ('TUNISAIR', '#d52b1e', BIG), [], fin(W) + bird('#d52b1e', 1.2) + bands('#d52b1e', a=0, b=.12), W); air('RWD', 'WB', 'RwandAir', ('RwandAir', '#0b3f8c', BIG), [], fin('#0b3f8c') + flick('#ffd200') + flick('#00843d', .1, .14, .8), W)

# ==== Asia and the Pacific
air('SIA', 'SQ', 'Singapore Airlines', ('SINGAPORE AIRLINES', '#0b2343', dict(size=.3)), cheat('#0b2343', y=.52, h=.05) + cheat('#d9a441', y=.6, h=.03), fin('#0b2343') + [['c', "M-.24 .16 C-.1 .1 -.02 0 .0 -.24 C.06 -.1 .14 -.06 .28 -.12 C.16 .04 .02 .16 -.24 .16 Z", '#d9a441']], W, '#0b2343', 'SQC'); air('TGW', 'TR', 'Scoot', ('scoot', '#111111', BIG), B('#ffe600', .7, .0), fin('#ffe600') + disc('#111111', .15) + disc('#ffe600', .08), '#ffe600', '#111111'); air('MAS', 'MH', 'Malaysia Airlines', ('malaysia', '#0b2a7a', BIG), swoop('#d52b1e', -4.2) + swoop('#0b2a7a', -3.7), fin(W) + [['c', "M-.3 .22 L.0 -.2 L.04 .06 Z", '#0b2a7a'], ['c', "M.3 .22 L.02 -.2 L.0 .06 Z", '#d52b1e']], W, '#0b2a7a')
air('AXM', 'AK', 'AirAsia', ('AirAsia', '#ffffff', BIG), [], fin('#e4002b') + disc(W, .17) + disc('#e4002b', .13), '#e4002b', '#ffffff', 'XAX AIQ AWQ APG TAX IAD KTC', base='#e4002b', win='#5a0012'); air('MXD', 'OD', 'Batik Air', ('batik air', '#8c1d1d', BIG), [], fin('#8c1d1d') + petals('#e0b070', 6, .22), W, '', 'BTK'); A['MXD']['wl'] = '#8c1d1d'; air('LNI', 'JT', 'Lion Air', ('Lion air', '#d52b1e', BIG), [], fin('#d52b1e') + disc(W, .16) + star('#d52b1e', .14, 0, 0, 9, .6), W, '#d52b1e', 'TLM'); air('THA', 'TG', 'Thai Airways', ('THAI', '#4b2a7d', BIG), cheat('#4b2a7d', y=.78, h=.06) + cheat('#d9a441', y=.86, h=.03), fin('#4b2a7d') + [['c', "M-.3 .2 C-.24 -.06 -.06 -.22 .1 -.22 C.02 -.1 .06 .02 .28 .08 C.1 .14 -.1 .1 -.3 .2 Z", '#d6338f']] + disc('#d9a441', .06, .02, -.02), '#4b2a7d', '#d6338f', 'THD'); air('GIA', 'GA', 'Garuda Indonesia', ('Garuda Indonesia', '#0b3a5b', dict(big=1, size=.38)), [], fin('#1560ad') + [['f', 'M-3 .98 L3 .5 L3 .8 L-3 1.3 Z', '#0b3f8a'], ['f', 'M-3 .78 L3 .1 L3 .34 L-3 1.0 Z', '#2f9bd8'], ['f', 'M-3 .52 L3 -.3 L3 -.06 L-3 .68 Z', '#0b3f8a'], ['f', 'M-3 .3 L3 -.62 L3 -.44 L-3 .44 Z', '#2f9bd8']], W, '#1560ad'); air('CTV', 'QG', 'Citilink', ('citilink', '#00843d', BIG), [], fin('#00843d') + flick('#8cc63f', 0, 0, 1.2), W)
air('AAH', 'KH', 'Aloha Air Cargo', ('ALOHA', '#1f7a3c', dict(big=1, size=.5)), [['r', 'M-1.9 -.2 L-1.0 -.2 C-.9 .1 -1.2 .16 -1.7 .1 Z', '#f08a24'], ['r', '=AIR CARGO', '#e07b24', .19, -6.0, .84, .03, 0, 0]], fin('#1fa04a') + [['c', ' '.join(f("M", -.1 + i * .06, .3, "C", -.08 + i * .06, .0, .0 + i * .06, -.2, .16 + i * .05, -.4) for i in range(5)), '#6fcb86', .012]], W, '#1fa04a')
air('CSS', 'O3', 'SF Airlines', ('SF AIRLINES', '#17191c', dict(size=.24)), [], fin('#17191c') + disc(W, .2) + [['c', '=SF', '#17191c', .22, 0, .08, .05, .1, 0]], '#17191c', '#17191c')
air('SRR', 'DJ', 'Star Air', ('STAR AIR', '#14375e', dict(size=.3)), B('#1c74bb', .82, .3), fin('#1c74bb') + star(W, .24, 0, 0, 7, .3), '#1c74bb', '#1c74bb'); air('SWT', 'WT', 'Swiftair', two(('swift', '#c8202c'), ('air', '#8a96a8'), size=.4), [], [], W, W)
air('PAL', 'PR', 'Philippine Airlines', ('Philippines', '#0b2a7a', BIG), [], fin(W) + tri('#0b2a7a', (-.9, .7), (.1, -.6), (.4, -.6)) + poly([(-.9, .7), (.4, -.6), (.6, -.6), (.6, .7)], '#d52b1e') + star('#ffd200', .15, .08, .08, 8, .45), W, '#0b2a7a', 'GAP'); air('CEB', '5J', 'Cebu Pacific', ('cebu pacific', '#0072bc', dict(big=1, size=.42)), tail('#ffd200', '#0072bc', w=.3), fin('#0072bc') + flick('#ffd200', 0, 0, 1.2), '#ffd200', '#0072bc'); air('HVN', 'VN', 'Vietnam Airlines', ('Vietnam Airlines', '#ffffff', dict(big=1, size=.38)), B('#dfe6ea', .8, .5), fin('#00607a') + fan('#d9a441', 7, .3), '#00607a', '#d9a441', base='#006885', win='#002c3a'); air('VJC', 'VJ', 'VietJet', ('Vietjet Air', '#e4002b', dict(big=1, size=.42)), [], fin('#e4002b') + flick('#ffd200', 0, 0, 1.1), W, '#ffd200', 'TVJ'); air('BAV', 'QH', 'Bamboo Airways', ('BAMBOO', '#00843d', BIG), [], fin('#0b4f8c') + flick('#8cc63f', 0, 0, 1.2), W)
air('CPA', 'CX', 'Cathay Pacific', ('CATHAY PACIFIC', '#00564f', dict(big=1, size=.36)), stripe('#b8c4c2', .8, .3), fin('#00645a') + [['c', "M-.44 .16 C-.1 .1 .2 -.08 .4 -.42 C.36 -.1 .3 .0 .24 .08 L.4 .1 C.1 .16 -.1 .2 -.44 .16 Z", W]], W, '#00645a'); air('HKE', 'UO', 'HK Express', ('hkexpress', '#6b2c91', BIG), [], fin('#6b2c91') + flick('#e6007e'), W); air('CRK', 'HX', 'Hong Kong Airlines', ('HONG KONG AIRLINES', '#c8102e', dict(size=.3)), [], fin('#c8102e') + petals(W, 5, .2), W)
air('CCA', 'CA', 'Air China', ('AIR CHINA', '#0b2343', dict(size=.3)), cheat('#0b2a63', y=.56, h=.06), fin(W) + [['c', "M-.18 .16 C-.24 -.06 -.06 -.22 .06 -.16 C.02 -.04 .1 .0 .2 -.06 C.16 .1 .04 .06 -.02 .12 C-.06 .18 -.12 .2 -.18 .16 Z", '#d52b1e']], W, '#d52b1e', 'CAO'); air('CES', 'MU', 'China Eastern', ('CHINA EASTERN', '#0b2a63', dict(size=.3)), [], fin(W) + [['c', "M-.36 -.06 C-.2 -.3 .06 -.36 .3 -.3 C.16 -.24 .1 -.16 .1 -.06 C.02 -.16 -.16 -.16 -.36 -.06 Z", '#d9213b'], ['c', "M-.3 .06 C-.12 -.08 .04 -.08 .13 .04 C.2 -.02 .26 -.12 .28 -.22 C.34 -.02 .26 .18 .1 .28 C.12 .2 .1 .14 .06 .1 C-.02 .2 -.14 .26 -.28 .26 C-.16 .2 -.08 .12 -.04 .04 C-.12 .0 -.2 .02 -.3 .06 Z", '#1c3a8c']], W, '#d52b1e', 'CSH'); air('CSN', 'CZ', 'China Southern', ('CHINA SOUTHERN', '#0b3f8c', dict(size=.3)), cheat('#0b6fc4', y=.6, h=.08), fin('#0b6fc4') + petals('#e4002b', 5, .22), W, '#0b6fc4'); air('CHH', 'HU', 'Hainan Airlines', ('HAINAN', '#c8102e', BIG), swoop('#ffc72c', -4.6) + swoop('#d52b1e', -3.8), fin('#d52b1e') + flick('#ffc72c', 0, 0, 1.2), '#d52b1e', '#d52b1e'); air('CSC', '3U', 'Sichuan Airlines', ('SICHUAN AIRLINES', '#d52b1e', dict(size=.3)), [], fin('#d52b1e') + disc(W, .16) + bird('#d52b1e', .6), W); air('CSZ', 'ZH', 'Shenzhen Airlines', ('SHENZHEN AIRLINES', '#d52b1e', dict(size=.3)), stripe('#c79a3a', .74, .04), fin('#d52b1e') + bird('#ffc72c', 1.1), W); air('CXA', 'MF', 'Xiamen Airlines', ('XIAMENAIR', '#0b4da2', dict(size=.32)), swoop('#5ab4e5', -4.4) + swoop('#0b4da2', -3.7), fin('#0b4da2') + bird(W, 1.2), W); air('CQH', '9C', 'Spring Airlines', ('SPRING AIRLINES', '#00843d', dict(size=.3)), [], fin('#00a651') + ring(W, .1, .035, -.09, .04) + ring(W, .1, .035, .09, .04) + ring(W, .1, .035, 0, -.1), W, '#00a651', 'SJO'); air('DKH', 'HO', 'Juneyao Air', ('JUNEYAO AIR', '#8c1d2e', dict(size=.3)), [], fin('#8c1d2e') + disc('#d9a441', .17) + bird('#8c1d2e', .6), W)
air('JAL', 'JL', 'Japan Airlines', ('JAPAN AIRLINES', '#111111', dict(big=1, size=.36)), [], fin(W) + disc('#c8102e', .24) + [['c', "M-.02 .17 C-.17 .08 -.17 -.1 -.04 -.18 C-.09 -.05 -.06 .04 .0 .08 C.06 .04 .09 -.05 .04 -.18 C.17 -.1 .17 .08 .02 .17 Z", W]], W, W, 'JTA JLJ JAC'); air('ANA', 'NH', 'ANA', ('ANA', '#13448f', dict(size=.34, i=1)), cheat('#13448f', y=.52, h=.1) + cheat('#5ab4e5', y=.62, h=.05) + B(GREY, .72, .55), fin('#13448f') + tri('#5ab4e5', (.05, .8), (.7, -.7), (.7, .8)), W, '#13448f', 'AKX'); air('SKY', 'BC', 'Skymark', ('SKYMARK', '#0b2a7a', dict(size=.3)), [], fin('#0b2a7a') + star('#ffd200', .22), W, '#ffd200'); air('APJ', 'MM', 'Peach', ('peach', '#c4007a', BIG), swoop('#d64fa8', -5.4) + swoop('#a0006e', -4.0), fin('#c4007a') + disc('#f7a8d8', .14), '#c4007a', '#a0006e'); air('JJP', 'GK', 'Jetstar Japan', ('Jetstar', '#111111', BIG), [], fin('#111111') + star('#ff5a00', .22), '#ff5a00', '#ff5a00'); air('SFJ', '7G', 'StarFlyer', ('STARFLYER', '#ffffff', BIG), half(W, .7), fin('#111111') + star(W, .2, 0, 0, 4, .3), '#111111', '#111111', base='#16181b'); air('ADO', 'HD', 'Air Do', ('AIR DO', '#0b4da2', BIG), stripe('#ffd200', .66, .05), fin('#00a1de') + bands('#ffd200', a=.4, b=.55), W); air('SNJ', '6J', 'Solaseed', ('Solaseed Air', '#5b8c2a', dict(big=1, size=.42)), [], fin('#8cc63f') + flick(W), W); air('NCA', 'KZ', 'Nippon Cargo', ('NCA', '#0b3a8c', BIG), [], fin('#0b3a8c') + diag('#5ab4e5', x=.1), W, cargo=1)
air('KAL', 'KE', 'Korean Air', ('KOREAN AIR', '#0b2a63', dict(big=1, size=.42)), half('#dfe4ea', .62), fin('#6fb8de') + disc(W, .22) + [['c', "M-.18 .0 C-.18 -.24 .18 -.24 .18 .0 C.08 -.1 -.06 .1 -.18 .0 Z", '#d52b1e'], ['c', "M.18 .0 C.18 .24 -.18 .24 -.18 .0 C-.06 .1 .08 -.1 .18 .0 Z", '#0b3a8c']], '#6fb8de', '#6fb8de', base='#86c5e4', win='#1d4a63'); air('AAR', 'OZ', 'Asiana', ('ASIANA AIRLINES', '#4b4f55', dict(size=.3)), swoop('#d8cfb0', -4.4), fin(W) + bars('#d52b1e', '#ffc72c', '#0b5fa8', '#7a868f', a=-.05, b=1.0), W, '#d52b1e', 'ABL ASV'); air('JNA', 'LJ', 'Jin Air', ('JINAIR', '#7a2a8c', BIG), [], fin('#c5d800') + bird('#7a2a8c', 1.2), W, '#c5d800'); air('JJA', '7C', 'Jeju Air', ('JEJUair', '#ff6600', BIG), tail('#ff6600', at=-2.4), fin('#ff6600') + flick(W), '#ff6600', '#ff6600'); air('TWB', 'TW', "T'way", ("t'way", '#d52b1e', BIG), [], fin('#d52b1e') + disc(W, .1) + ring(W, .18, .03), W, '#00843d'); air('ESR', 'ZE', 'Eastar', ('EASTAR JET', '#d52b1e', dict(big=1, size=.42)), [], fin('#d52b1e') + star(W, .2), W); air('APZ', 'YP', 'Air Premia', ('air premia', '#0b2a4a', BIG), [], fin('#0b2a4a') + flick('#ffa06a'), W)
air('EVA', 'BR', 'EVA Air', ('EVA AIR', '#00573d', BIG), B('#00573d', .74, .1) + stripe('#f36f21', .72, .025), fin('#00573d') + ring('#f7941d', .17, .025) + poly([(-.05, -.14), (.05, -.14), (.05, .14), (-.05, .14)], '#f7941d') + poly([(-.14, -.05), (.14, -.05), (.14, .05), (-.14, .05)], '#f7941d'), '#00573d', '#f36f21', 'UIA'); air('CAL', 'CI', 'China Airlines', ('CHINA AIRLINES', '#13357a', dict(big=1, size=.36)), stripe('#d8b9d8', .8, .3), fin('#e6d5ee') + petals('#c4308a', 5, .24) + disc('#f7dcea', .06), '#d9cfe6', '#c4308a', 'MDA'); air('SJX', 'JX', 'STARLUX', ('STARLUX', '#ffffff', dict(size=.34, sp=.12)), [], fin('#2f3338') + star('#d9a97a', .24, 0, 0, 8, .3), '#2f3338', '#d9a97a', base='#3b3f45', win='#d9c7a8'); air('TTW', 'IT', 'Tigerair Taiwan', ('tigerair', '#f7941d', BIG), [], fin(W) + diag('#f7941d', W, '#f7941d', W, '#f7941d', x=-.3, w=.14), W, '#f7941d')
air('AIC', 'AI', 'Air India', ('AIR INDIA', '#c8102e', dict(big=1, size=.42)), B('#c8102e', .82, .1), fin('#c8102e') + poly([(-.5, .6), (.0, -.3), (.1, .1)], '#7a1246') + poly([(.0, -.3), (.4, -.6), (.3, .3)], '#e0a03a') + poly([(-.1, .3), (.2, -.2), (.4, .5)], '#5a1a5e'), '#c8102e', '#e0a03a'); air('AXB', 'IX', 'Air India Express', ('Air India Express', '#ffffff', dict(big=1, size=.34)), tail('#00a5a5', '#ff5a1f', w=.4), fin('#ff5a1f') + diag('#00a5a5', x=.12), '#ff5a1f', '#00a5a5', base='#ff6a2a', win='#6b2408'); air('IGO', '6E', 'IndiGo', ('IndiGo', '#ffffff', BIG), all_('#1a2a8c') + half(W, .6) , fin('#1a2a8c') + [['c', "M-.24 .1 L.22 -.16 L.06 .2 L.0 .06 Z", W]], '#1a2a8c', '#1a2a8c', win='#0a1240'); air('SEJ', 'SG', 'SpiceJet', ('SpiceJet', '#c8102e', BIG), tail('#ffc72c', '#c8102e'), fin('#c8102e') + sum([disc('#ffc72c', .03, -.15 + i * .1, .15 - i * .1) for i in range(4)], []), '#c8102e', '#c8102e'); air('AKJ', 'QP', 'Akasa Air', ('Akasa', '#5a2d82', BIG), swoop('#ff6a13', -3.6), fin('#ff6a13') + tri('#5a2d82', (-.6, .6), (.3, -.5), (.3, .6)), W, '#ff6a13')
air('PIA', 'PK', 'Pakistan International', ('PIA', '#00573d', dict(big=1, i=1)), [], fin('#00573d') + moon(W, '#00573d', .18) + star(W, .06, .12, -.06), W, '#00573d'); air('BBC', 'BG', 'Biman Bangladesh', ('BIMAN', '#00704a', BIG), swoop('#c8102e', -4.0) + swoop('#00704a', -3.5), fin(W) + disc('#c8102e', .2) + bird(W, .7), W); air('ALK', 'UL', 'SriLankan', ('SriLankan', '#0b3a7a', BIG), [], fin('#0b3a7a') + flick('#c8102e', .02, 0, 1.2) + flick('#00a5a0', .14, .12, .9), W); air('MGL', 'OM', 'MIAT Mongolian', ('MONGOLIAN AIRLINES', '#0b3a8c', dict(size=.3)), [], fin('#0b3a8c') + bird('#d9a441', 1.0), W)
air('QFA', 'QF', 'Qantas', ('QANTAS', '#e0001b', dict(big=1, size=.46)), tail('#d9dde1', '#a30014', '#e0001b', at=-2.1, w=.14), fin('#e0001b') + roo(W), W, '#e0001b', 'QLK QJE'); A['QFA']['text']['c'] = '#1b1b1b'; air('JST', 'JQ', 'Jetstar', ('Jetstar', '#111111', BIG), tail('#ff5a00', '#111111'), fin('#111111') + star('#ff5a00', .24), '#ff5a00', '#ff5a00', 'JSA', base='#e6e9ec'); air('VOZ', 'VA', 'Virgin Australia', ('virgin australia', '#5b2182', dict(big=1, size=.4)), [], fin('#e0001b') + flick(W, 0, 0, .9), W, '#e0001b'); air('RXA', 'ZL', 'Rex', ('REX', '#0b3a5b', BIG), [], fin('#0b3a5b') + flick('#f7941d'), W); air('ANZ', 'NZ', 'Air New Zealand', ('AIR NEW ZEALAND', '#111111', dict(big=1, size=.36)), tail('#111111', at=-2.8, lean=1.8), fin('#111111') + [['c', "M.06 .2 C-.2 .2 -.24 -.16 .04 -.18 C.22 -.18 .22 .06 .06 .06 C-.04 .06 -.04 -.06 .04 -.06", W, .04]], W, '#111111'); air('FJI', 'FJ', 'Fiji Airways', ('FIJI AIRWAYS', '#5b3a1e', dict(big=1, size=.42)), [], fin('#5b3a1e') + ring('#efe2cf', .2, .03) + star('#efe2cf', .17, 0, 0, 8, .5), W, '#5b3a1e'); air('THT', 'TN', 'Air Tahiti Nui', ('AIR TAHITI NUI', '#0b4da2', dict(big=1, size=.36)), swoop('#00a5c4', -4.6) + swoop('#0b4da2', -3.6), fin('#0b4da2') + petals(W, 6, .22) + disc('#ffd200', .06), W, '#c8102e')

# ==== Not airlines
MIL = '#8b959e'
air('PLAIN', '', '', None, [], [], W)
air('GREY', '', 'Military', None, [], [], '#7f8992', '#7f8992', base=MIL, win='#2a3137')
air('USCG', '', 'US Coast Guard', ('U.S. COAST GUARD', '#13294b', dict(size=.16, x=.9)), [['b', "M.2 -1 L.27 -1 L.23 2 L.16 2 Z", '#d8412f'], ['b', "M.28 -1 L.295 -1 L.255 2 L.24 2 Z", '#0b3a75']], [], W, W)

# Flight number codes of sister airlines that share the paint but not the code. '' when it isn't certain.
OWN = dict(RUK='RK', MAY='AL', RYS='RR', LDM='OE', WMT='W4', WAZ='5W', TUI='X3', TFL='OR', TFA='BY', JAF='TB', BLX='6B', XAX='D7', AIQ='FD', AWQ='QZ', APG='Z2', TAX='XJ', IAD='I5', KTC='KT', TLM='SL', BTK='ID',
           JTA='NU', JAC='JC', ABL='BX', ASV='RS', UIA='B7', MDA='AE', JSA='3K', CSH='FM', SJO='IJ', THD='WE', GAP='2P', IBS='I2', NSZ='D8', IBK='D8', NRS='', TKJ='VF', ICV='C8', LZB='FB', ABP='E5', MAC='3O', TVP='QS', TVQ='QS',
           CND='CD', CXI='XR', EAI='EI', EUK='', DHK='D0', DHL='', DAE='D5', DHX='ES', BOX='3S', DHA='', SQC='SQ', TVJ='VZ', ABR='AG', FPO='5O', UBT='Z0', TJT='', VGI='VS', JES='', EWE='', GWI='4U', EWL='', LHX='', CIB='DE', EFW='BA')
