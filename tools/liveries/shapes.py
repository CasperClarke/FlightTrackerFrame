"""Side views of aircraft, nose left, 1000 units long, worked out from each type's real measurements.

A shape is a list of steps that Livery.java and preview.py both play back:
  fin | body | text                      the livery's own painting, clipped to that part
  eng path x0 y0 x1 y1 prop              an engine in the livery's color; prop = 1 leaves out the jet's intake ring and nozzle
  wl path                                a winglet in the livery's color
  p path color | s path color width      plain fill, plain line
  g path color color y0 y1               fill shaded from top to bottom
  win x0 x1 y step w h                   a row of windows
"""

def n(v): return ('%.1f' % v).rstrip('0').rstrip('.')

def P(s, *a):
    """Path text with {} for numbers."""
    return s.format(*[n(v) for v in a])

def moved(path, fx, fy):
    """The path with x and y each put through a function. Absolute M L C Q Z only."""
    out, xy = [], 0
    for t in path.replace(',', ' ').split():
        if t[0].isalpha():
            out.append(t[0]); t = t[1:]
            if not t: continue
        out.append(n((fy if xy else fx)(float(t)))); xy ^= 1
    return ' '.join(out)

WING = "M372 240 C420 226 480 222 520 222 L664 196 L690 196 C672 212 640 232 604 244 C540 254 420 252 372 240 Z"
ENGINE = "M332 262 C332 244 346 238 372 237 C410 236 446 240 474 250 L486 262 L474 274 C446 285 410 288 372 287 C346 286 332 280 332 262 Z"
LIGHT, MID, DARK = '#e3e9ef', '#aeb8c4', '#747f8c'
GLASS = '#111b27'

def engine(x, y, long, wide):
    path = moved(ENGINE, lambda v: x + (v - 332) / 154 * long, lambda v: y + (v - 262) / 51 * wide)
    return ['eng', path, x, y - wide / 2, x + long, y + wide / 2]

def nacelle(x, y, long, wide):
    """A propeller engine's housing, tapering to the back, with its exhaust pipe."""
    path = moved("M0 -22 C6 -40 18 -50 36 -50 L56 -48 C76 -42 90 -20 100 0 C86 26 72 46 54 50 L26 50 C10 48 2 36 0 22 Z", lambda v: x + v / 100 * long, lambda v: y + v / 100 * wide)
    return [['eng', path, x, y - wide / 2, x + long, y + wide / 2, 1], ['s', path, '#4a1c2733', 1.4],
            ['p', P("M{} {} L{} {} L{} {} L{} {} Z", x + long * .26, y + wide * .12, x + long * .42, y + wide * .16, x + long * .42, y + wide * .3, x + long * .28, y + wide * .27), '#5c6570']]

def prop(x, y, r, h):
    """Blades seen from the side, in a gray that shows on white paint and on the dark card alike, and the spinner.
    x, y is the center of the flat face it sits on, h half that face's height, so the spinner carries on its lines."""
    w = max(3.4, r * .075); o = []; b = x - h * .5
    for k in (-1, 1):
        o.append(['p', P("M{} {} C{} {} {} {} {} {} L{} {} C{} {} {} {} {} {} Z", b - w * .45, y, b - w * 1.1, y + k * r * .35, b - w * .9, y + k * r * .8, b - w * .3, y + k * r, b + w * .35, y + k * r, b + w * 1.0, y + k * r * .7, b + w * .9, y + k * r * .3, b + w * .45, y), '#8f9ba8'])
        o.append(['p', P("M{} {} L{} {} L{} {} L{} {} Z", b - w * .52, y + k * r * .9, b - w * .3, y + k * r, b + w * .35, y + k * r, b + w * .6, y + k * r * .9), '#e9edf1'])
    o.append(['g', P("M{} {} C{} {} {} {} {} {} C{} {} {} {} {} {} Z", x + .6, y - h, x - h * .8, y - h * .9, x - h * 1.6, y - h * .4, x - h * 1.6, y, x - h * 1.6, y + h * .4, x - h * .8, y + h * .9, x + .6, y + h), '#dbe1e7', '#737f8c', y - h, y + h])
    return o

def jet(L, D, fin, chord, tip, nose='boeing', cockpit=1.0, wing=(.375, .32), rise=.55, winglet='up', engines=(), rear=None, tee=False, windows=(1.75, 2.0, .14),
        dorsal=.6, high=False, decks=1, props=(), center=False, spin=0, cone=2.8, tall=1.0):
    """Lengths in meters. wing: where it joins and how far back it reaches, as parts of the length. engines: (front, below the belly, long, wide)."""
    x0, xe = 15.0 + (18 if spin else 0), 985.0; U = xe - x0  # Room for the spinner in front.
    s = U / L; d = D * s
    top = fin * s + 12 + (8 if tee else 0)
    X = lambda v: x0 + v * d
    Y = lambda v: top + v * d
    low = Y(1); T = xe - cone * d
    if nose == 'boeing':
        front = P("M{} {} C{} {} {} {} {} {} C{} {} {} {} {} {}", X(0), Y(.63), X(.04), Y(.47), X(.32), Y(.31), X(.66), Y(.19), X(.92), Y(.06), X(1.22), Y(0), X(1.66), Y(0))
        chin = P("C{} {} {} {} {} {} Z", X(.72), Y(1), X(.08), Y(.89), X(0), Y(.63)); jaw = 1.56
    elif nose == 'round':
        front = P("M{} {} C{} {} {} {} {} {} C{} {} {} {} {} {}", X(0), Y(.6), X(.02), Y(.42), X(.2), Y(.27), X(.46), Y(.15), X(.7), Y(.04), X(1), Y(0), X(1.4), Y(0))
        chin = P("C{} {} {} {} {} {} Z", X(.6), Y(1), X(.04), Y(.88), X(0), Y(.6)); jaw = 1.4
    else:  # sharp, for small jets
        front = P("M{} {} C{} {} {} {} {} {} C{} {} {} {} {} {}", X(0), Y(.7), X(.25), Y(.52), X(.7), Y(.42), X(1.05), Y(.33), X(1.35), Y(.1), X(1.7), Y(0), X(2.2), Y(0))
        chin = P("C{} {} {} {} {} {} Z", X(1.1), Y(1), X(.3), Y(.92), X(0), Y(.7)); jaw = 2.0
    if spin:  # A nose with a propeller ends in a flat face, as high as the spinner.
        front = P("M{} {} C{} {} {} {} {} {} C{} {} {} {} {} {}", X(0), Y(.51), X(.12), Y(.45), X(.6), Y(.39), X(1.05), Y(.33), X(1.35), Y(.1), X(1.7), Y(0), X(2.2), Y(0))
        chin = P("C{} {} {} {} {} {} Z", X(1.1), Y(1), X(.3), Y(.98), X(0), Y(.81))
    body = (front + P(" L{} {} C{} {} {} {} {} {} C{} {} {} {} {} {}", T, Y(0), T + .37 * cone * d, Y(0), T + .71 * cone * d, Y(.1), xe - .13 * d, Y(.22), xe, Y(.25), xe, Y(.34), xe - .12 * d, Y(.37))
            + P(" C{} {} {} {} {} {} L{} {} ", T + .72 * cone * d, Y(.54), T + .36 * cone * d, Y(1), T - .04 * cone * d, Y(1), X(jaw), Y(1)) + chin)
    # Fin: front and back of its foot, then of its tip.
    te = xe - (.42 * d if not tee else .55 * d); le = te - chord * s
    tipe = xe - (2 if not tee else 20); tipl = tipe - tip * s; ft = top - fin * s
    if tee: te = min(te, tipe - 8)
    foot = Y(.14)
    lx = lambda y: tipl + (le - tipl) * (y - ft) / (foot - ft)
    r = min(8, tip * s * .3)
    fp = P("M{} {} C{} {} {} {} {} {} L{} {} Q{} {} {} {} L{} {} Q{} {} {} {} L{} {} L{} {} Z", le - dorsal * d, Y(.01), le - dorsal * d * .45, Y(-.02), lx(Y(-.12)) - 2, Y(-.08), lx(Y(-.24)), Y(-.24),
           lx(ft + r), ft + r, tipl + r * .2, ft, tipl + r * 1.4, ft, tipe - r, ft, tipe, ft, tipe - 1, ft + r, te, Y(.22), le, Y(.16))
    steps = []
    if center:  # The third engine of an MD-11, through the fin.
        ex, ew = xe - 1.95 * d, .5 * d
        steps.append(['fin']); steps.append(engine(ex, top - .2 * d, 1.95 * d, ew))
    else: steps.append(['fin'])
    steps.append(['s', P("M{} {} L{} {}", tipe - tip * s * .34, ft, te - chord * s * .28, Y(.1)), '#38000000', 1.3])
    steps.append(['body'])
    wx, ww = x0 + wing[0] * U, wing[1] * U; up = rise * d
    if not high and not props and not spin: steps.append(['p', P("M{} {} C{} {} {} {} {} {} L{} {} C{} {} {} {} {} {} Z", wx, low - .02 * d, wx + ww * .3, low - .2 * d, wx + ww * .6, low - .2 * d, wx + ww * .95, low - up * .7, wx + ww * 1.02, low - up * .62, wx + ww * .9, low - .1 * d, wx + ww * .8, low, wx + ww * .5, low), '#2006101c'])
    dw, dh = .17 * d * tall, .43 * d * tall
    doors = [X(1.32 if nose != 'sharp' else 2.15), xe - 1.8 * d] if D > 2.4 else [X(2.15)]
    for x in doors: steps.append(['s', P("M{} {} L{} {} L{} {} L{} {} Z", x, Y(.25), x + dw, Y(.25), x + dw, Y(.25) + dh, x, Y(.25) + dh), '#663a4757', 1.2])
    a, b, step = windows
    if step: steps.append(['win', X(a), xe - b * d, Y(.33), step * d, .062 * d * tall if D < 5 else .05 * d, .1 * d * tall if D < 5 else .075 * d])
    if decks == 2: steps.append(['win', X(a + .2), xe - (b + .5) * d, Y(.1), step * d, .05 * d, .07 * d])
    # Cockpit.
    k = cockpit
    cx, cy = {'boeing': (.92, .19), 'round': (.8, .15), 'sharp': (1.62, .17)}[nose]
    if decks == 2: cx, cy = .62, .33
    C = lambda u, v: (X(cx + u * k), Y(cy + v * k))
    steps.append(['p', P("M{} {} L{} {} L{} {} L{} {} L{} {} Q{} {} {} {} Z", *C(-.46, .1), *C(-.18, -.02), *C(.12, -.035), *C(.17, .115), *C(-.38, .175), *C(-.51, .165), *C(-.46, .1)), GLASS])
    steps.append(['s', P("M{} {} L{} {} M{} {} L{} {}", *C(-.19, -.01), *C(-.15, .145), *C(-.01, -.025), *C(.03, .13)), '#dde6ecf2', max(1, 2.2 * k * d / 100)])
    steps.append(['text'])
    # Tailplane.
    if tee:
        h = tip * s
        steps.append(['g', P("M{} {} C{} {} {} {} {} {} L{} {} Q{} {} {} {} L{} {} Z", tipl - h * .15, ft + 4, tipl + h * .1, ft - 5, tipl + h * .5, ft - 7, tipe, ft - 5, tipe + 16, ft, tipe + 18, ft + 4, tipe + 10, ft + 5, tipe - 10, ft + 6), LIGHT, MID, ft - 6, ft + 6])
    else:
        z = 1.5 * d if D < 5 else 1.35 * d
        steps.append(['g', P("M{} {} C{} {} {} {} {} {} L{} {} Q{} {} {} {} L{} {} Z", xe - z, Y(.36), xe - z * .85, Y(.27), xe - z * .6, Y(.24), xe - z * .45, Y(.27), xe - 1, Y(.43), xe + 5, Y(.48), xe - 5, Y(.49), xe - z * .33, Y(.49)), LIGHT, MID, Y(.25), Y(.49)])
    if rear:
        fx, el, ew, ey = rear
        ex, ey = x0 + fx * U, Y(ey)
        steps.append(engine(ex, ey, el * s, ew * s))
    # Wing and engines.
    wy = (low if not high else Y(.1))
    W = moved(WING, lambda v: wx + (v - 372) / 318 * ww, lambda v: wy + ((v - 250) / 54 * up if v < 250 else (v - 250) / 100 * d * .6))
    if high:
        c = ww
        W = P("M{} {} C{} {} {} {} {} {} L{} {} C{} {} {} {} {} {} Z", wx, Y(.06), wx + c * .06, Y(-.1), wx + c * .3, Y(-.13), wx + c * .6, Y(-.09), wx + c, Y(.02), wx + c * .8, Y(.1), wx + c * .3, Y(.12), wx, Y(.06))
        steps.append(['g', W, LIGHT, DARK, Y(-.12), Y(.12)])
    for fx, down, el, ew in engines:
        ex, ey = x0 + fx * U, (low + down * d if not high else Y(.1) + down * d)
        steps.append(['p', P("M{} {} L{} {} L{} {} L{} {} Z", ex + el * s * .4, ey - ew * s * .4, ex + el * s * 1.25, ey - ew * s * .75, ex + el * s * 1.4, ey - ew * s * .5, ex + el * s * .75, ey), '#8a95a2'])
        steps.append(engine(ex, ey, el * s, ew * s))
    if (props or spin) and not high:  # A straight wing seen from its tip, slightly raised.
        steps.append(['g', P("M{} {} C{} {} {} {} {} {} L{} {} C{} {} {} {} {} {} L{} {} C{} {} {} {} {} {} Z", wx, low - .03 * d, wx + ww * .05, low - .1 * d, wx + ww * .1, low - up * .8, wx + ww * .2, low - up, wx + ww * .78, low - up * .93,
                       wx + ww * .86, low - up * .9, wx + ww * .9, low - up * .6, wx + ww * 1.05, low - .05 * d, wx + ww * .7, low + .03 * d, wx + ww * .8, low + .02 * d, wx + ww * .2, low + .05 * d, wx, low - .03 * d), '#eef2f6', DARK, low - up, low + .04 * d])
    for fx, up_, el, ew, pr in props:
        ex, ey = x0 + fx * U, Y(up_)
        steps += nacelle(ex, ey, el * s, ew * s) + prop(ex, ey, pr * s, ew * s * .22)
    if not high and not props and not spin:
        steps.append(['g', W, '#dfe5ec', DARK, low - up, low + 2])
        steps.append(['s', moved("M372 240 C420 226 480 222 520 222 L664 196", lambda v: wx + (v - 372) / 318 * ww, lambda v: wy + (v - 250) / 54 * up), '#bfffffff', 1.6])
        tx, ty, t = wx + ww, low - up, d / 100
        q = {'up': "M-30 1 C-14 -6 -4 -26 6 -68 L18 -68 C16 -36 12 -12 0 1 Z", 'small': "M-26 1 C-12 -2 -4 -10 4 -30 L13 -30 C11 -14 8 -4 0 1 Z", 'fence': "M-22 0 L-2 -20 L8 -20 L3 0 L8 13 L0 13 Z"}.get(winglet)
        if q: steps.append(['wl', moved(q, lambda v: tx + v * t, lambda v: ty + v * t)])
    if spin: steps += prop(x0, Y(.66), spin * s, .15 * d)
    H = max(low + 6, *[Y(p[1]) + p[4] * s + 6 for p in props], Y(.66) + spin * s + 6 if spin else 0, max([low + (e[1] * d + e[3] * s / 2) + 6 for e in engines] if engines and not high else [0]))
    big = {'h': round(H), 'body': body, 'fin': fp, 'steps': steps,
           # Frames the liveries are painted in: the body, the fin along its slant, the fin upright, and the tail end.
           'b': [x0, top, U, d], 'f': [le, foot, te, foot, tipl, ft], 'c': [(le + te + tipl + tipe) / 4 + (te - le) * .04, (foot + ft) / 2, foot - ft],
           'r': [te, top, d], 't': [X(1.82 if nose != 'sharp' else 2.6), Y(0 if not decks == 2 else .1), d, (wx + ww * .2)]}
    if props and high: big['t'][3] = x0 + props[0][0] * U - d * .75  # Clear of the propeller.
    if decks == 2: big['t'] = [X(1.75), Y(.14), d * .6, wx + ww * .3]
    return big

def small(kind):
    """Drawn by hand. Private aircraft are in private.py."""
    if kind == 'fighter':
        body = "M12 174 C60 160 130 148 196 142 L340 132 C430 128 560 134 700 142 L936 152 L942 190 L820 206 C700 214 520 214 400 212 C300 210 180 202 100 190 C60 184 30 180 12 174 Z"
        fin = "M676 146 C700 142 716 134 730 118 L806 36 Q812 30 820 30 L872 30 Q880 30 878 38 L864 154 L676 150 Z"
        st = [['fin'], ['s', "M838 30 L822 146", '#38000000', 1.3], ['body'], ['p', "M192 143 C226 114 266 101 300 101 C352 101 402 118 446 134 C360 140 270 147 192 143 Z", GLASS], ['p', "M232 124 C258 110 284 106 304 107 C270 114 250 122 238 134 Z", '#40cfe0ee'], ['s', "M284 102 L294 143", '#8b959e', 4],
              ['s', "M102 157 L104 190 M640 140 L646 212 M760 146 L764 210", '#40101820', 1.3], ['p', "M372 168 L540 170 L700 184 L640 211 L396 212 Z", '#22101820'], ['p', "M362 166 L380 167 L400 212 L384 211 Z", '#20262d'],
              ['g', "M250 160 C320 152 400 154 470 162 L700 172 L716 178 L500 180 C400 176 310 170 250 160 Z", '#bac4cd', '#5f6a75', 154, 180], ['p', "M560 178 L742 176 L752 179 L742 183 L560 184 Z", '#5a6570'],
              ['g', "M808 174 L890 166 L964 172 L958 179 L840 182 Z", '#bac4cd', '#5f6a75', 166, 182], ['p', "M932 152 L980 159 L980 184 L938 190 Z", '#3b434c'], ['s', "M948 155 L950 188 M964 157 L965 186", '#66aab4be', 1.3]]
        return dict(h=222, body=body, fin=fin, steps=st, b=[12, 128, 930, 86], f=[712, 146, 864, 146, 810, 30], c=[816, 88, 116], r=[864, 138, 80], t=[430, 150, 60, 640])

A3 = dict(nose='round', cockpit=.95)
def narrow(L, **k):
    a = dict(D=3.95, fin=5.9, chord=5.8, tip=2.0, wing=(.36, .30), engines=[(.315, .1, 4.6, 2.2)], **A3); a.update(k); return jet(L, a.pop('D'), a.pop('fin'), a.pop('chord'), a.pop('tip'), **a)
def b737(L, **k):
    a = dict(wing=(.367, .32), engines=[(.327, .12, 6.2 * L / 39.5, 2.05)]); a.update(k); return jet(L, 3.95, 5.6, 5.9, 2.5, **a)
def wide(L, D, **k):
    a = dict(fin=9.2, chord=8.6, tip=3.2, cockpit=.62, wing=(.355, .33), rise=.62, winglet='none', windows=(1.6, 2.1, .1), engines=[(.315, .1, 7.2, 3.5)], cone=2.7, tall=.8); a.update(k)
    return jet(L, D, a.pop('fin'), a.pop('chord'), a.pop('tip'), **a)
def tjet(L, D, **k):
    a = dict(fin=4.0, chord=4.0, tip=2.6, tee=True, wing=(.42, .27), rise=.35, winglet='up', dorsal=.5); a.update(k); return jet(L, D, a.pop('fin'), a.pop('chord'), a.pop('tip'), **a)

SHAPES = {
 'b737': lambda: b737(33.6), 'b738': lambda: b737(39.5), 'b739': lambda: b737(42.6),
 'b733': lambda: b737(33.4, winglet='none', engines=[(.32, .1, 4.6, 1.8)]),
 'a319': lambda: narrow(33.8), 'a320': lambda: narrow(37.6), 'a321': lambda: narrow(44.5),
 'bcs': lambda: narrow(38.0, D=3.6, engines=[(.33, .12, 4.4, 2.2)], fin=5.8),
 'e75': lambda: narrow(31.7, D=3.2, fin=5.0, chord=4.7, tip=1.9, engines=[(.33, .12, 3.9, 1.7)]), 'e190': lambda: narrow(37.5, D=3.2, fin=5.4, chord=5.0, tip=2.0, engines=[(.325, .13, 4.5, 2.0)]),
 'b752': lambda: jet(47.3, 3.95, 7.4, 7.2, 2.9, wing=(.34, .33), rise=.6, engines=[(.30, .16, 6.2, 2.5)], cone=3.4),
 'b763': lambda: wide(54.9, 5.2, nose='boeing', cockpit=.75, fin=8.4, chord=8.2, tip=3.0, engines=[(.315, .14, 6.6, 2.9)]),
 'b772': lambda: wide(63.7, 6.2, nose='boeing', cockpit=.62, engines=[(.315, .12, 7.4, 3.9)]), 'b77w': lambda: wide(73.9, 6.2, nose='boeing', cockpit=.62, engines=[(.325, .12, 7.6, 4.0)]),
 'b788': lambda: wide(56.7, 5.9, fin=8.6, chord=7.6, tip=2.6, engines=[(.32, .12, 6.8, 3.7)]), 'b789': lambda: wide(64.5, 5.9, fin=8.6, chord=7.6, tip=2.6, engines=[(.325, .12, 6.8, 3.7)]),
 'a332': lambda: wide(58.8, 5.64, winglet='small', fin=9.0, engines=[(.31, .1, 6.8, 3.1)]), 'a333': lambda: wide(63.7, 5.64, winglet='small', fin=8.4, engines=[(.325, .1, 6.8, 3.1)]),
 'a359': lambda: wide(66.8, 6.0, winglet='up', fin=9.0, engines=[(.32, .1, 7.2, 3.7)]), 'a35k': lambda: wide(73.8, 6.0, winglet='up', fin=9.0, engines=[(.33, .1, 7.4, 3.8)]),
 'a346': lambda: wide(68, 5.64, winglet='small', fin=8.8, engines=[(.33, .08, 5.6, 2.7), (.42, -.02, 5.6, 2.7)]),
 'b707': lambda: jet(45, 3.8, 6.6, 5.6, 2.4, wing=(.33, .36), rise=.5, winglet='none', engines=[(.31, .1, 4.4, 1.9), (.41, .0, 4.4, 1.9)]),
 'a388': lambda: wide(72.7, 8.4, winglet='fence', fin=11.5, chord=11, tip=4.6, cockpit=.45, decks=2, wing=(.32, .36), rise=.5, windows=(1.35, 1.7, .075), engines=[(.31, .04, 6.6, 3.7), (.43, -.08, 6.6, 3.7)], cone=2.2),
 'md11': lambda: wide(59, 6.0, winglet='up', nose='boeing', cockpit=.6, fin=8.6, chord=7.0, tip=3.0, center=True, engines=[(.33, .1, 6.2, 3.1)]),
 'crj2': lambda: tjet(26.8, 2.7, rear=(.685, 3.6, 1.35, .22), wing=(.40, .25)), 'crj9': lambda: tjet(35.0, 2.7, rear=(.71, 4.2, 1.55, .22), wing=(.42, .24)),
 'e145': lambda: tjet(29.9, 2.3, nose='sharp', rear=(.70, 4.3, 1.45, .25), winglet='small', wing=(.45, .24), windows=(3.2, 4.4, .33)),
 'md80': lambda: tjet(43, 3.4, fin=5.0, chord=4.8, tip=3.4, rear=(.71, 6.1, 1.6, .3), winglet='none', wing=(.47, .24)), 'b712': lambda: tjet(37.8, 3.4, fin=5.0, chord=4.8, tip=3.4, rear=(.69, 5.0, 1.8, .3), winglet='none', wing=(.44, .25)),
 'atr': lambda: tjet(27.2, 2.75, fin=4.6, chord=4.2, tip=2.4, dorsal=2.2, wing=(.40, .11), high=True, winglet='none', props=[(.34, .06, 4.6, 1.1, 1.95)], cone=3.2),
 'dh8': lambda: tjet(32.8, 2.75, fin=4.8, chord=4.6, tip=2.8, dorsal=1.6, wing=(.42, .11), high=True, winglet='none', props=[(.345, .1, 6.6, 1.2, 2.05)], cone=3.4),
 'saab': lambda: jet(19.7, 2.4, 4.2, 3.4, 1.4, nose='sharp', dorsal=1.8, wing=(.38, .16), rise=.22, winglet='none', props=[(.29, .78, 4.4, 1.0, 1.65)], windows=(3.0, 2.8, .33)),
 'fighter': lambda: small('fighter'),
 'c130': lambda: jet(29.8, 4.2, 7.0, 6.0, 2.6, nose='round', cockpit=.8, dorsal=1.2, wing=(.34, .13), high=True, winglet='none', props=[(.27, .0, 4.4, 1.0, 2.05), (.30, .06, 4.4, 1.0, 2.05)], windows=(0, 0, 0), cone=2.9),
 'c17': lambda: jet(53, 6.8, 7.2, 7.6, 5.6, nose='round', cockpit=.55, tee=True, wing=(.33, .30), high=True, winglet='none', engines=[(.32, .16, 5.8, 2.6), (.43, .14, 5.8, 2.6)], windows=(0, 0, 0), dorsal=.6, cone=2.9),
}
