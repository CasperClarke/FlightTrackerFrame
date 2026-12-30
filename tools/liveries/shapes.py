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

# Noses, in fuselage heights back from the tip and down from the roof (777, 737 and A220 measured on photos of N577NA, N9019R and N3272J, 757, 767, 787, A320, A330, A350, E175 and CRJ-900 on side views of airliners in UPS, FedEx, United, Allegiant and Delta colors, the others by eye): the top as Bezier pieces from the tip on,
# the bottom back to the tip, the cockpit windows, the lines between them, and where the door is.
NOSES = {
 '777': ([0, .59, .01, .54, .08, .49, .19, .445, .3, .375, .38, .315, .48, .26, .64, .165, .9, .05, 1.2, .015, 1.35, .003, 1.5, 0, 1.66, 0], [1.3, 1, .95, 1, .5, .9, .28, .8, .12, .73, 0, .68, 0, .59],
         [.165, .475, .25, .395, .425, .385, .44, .52, .33, .505, .19, .495], [.275, .392, .29, .5, .355, .388, .37, .51], .96),
 '787': ([0, .75, 0, .68, .05, .6, .13, .52, .2, .45, .26, .39, .33, .335, .47, .24, .62, .16, .85, .08, 1.15, .01, 1.45, 0, 1.75, 0], [1.3, 1, .85, 1, .45, .97, .22, .92, .07, .88, 0, .83, 0, .75],
         [.27, .445, .38, .345, .52, .325, .59, .35, .58, .44, .42, .46], [.4, .342, .43, .458, .49, .329, .505, .45], 1.15),
 'a350': ([0, .7, 0, .6, .03, .52, .09, .45, .14, .39, .2, .34, .27, .28, .4, .185, .54, .11, .7, .065, .95, .01, 1.15, 0, 1.4, 0], [1.1, 1, .7, 1, .35, .98, .17, .93, .05, .87, 0, .8, 0, .7],
          [.18, .42, .3, .32, .46, .3, .53, .33, .52, .43, .32, .46], None, .97),
 'a330': ([0, .62, 0, .54, .03, .47, .09, .39, .14, .33, .2, .28, .27, .24, .4, .165, .55, .105, .72, .06, .95, .01, 1.15, 0, 1.4, 0], [1.35, 1, .95, 1, .55, .95, .28, .87, .08, .8, 0, .73, 0, .62],
          [.16, .36, .27, .275, .43, .255, .5, .275, .49, .375, .3, .385], [.29, .272, .3, .383, .37, .262, .38, .38], .9),
 'a380': ([0, .68, .01, .6, .05, .53, .12, .47, .22, .38, .36, .24, .52, .14, .7, .04, .9, 0, 1.15, 0, 1.2, 0, 1.25, 0, 1.3, 0], [1.1, 1, .75, 1, .36, .95, .18, .88, .06, .83, 0, .77, 0, .68],
          [.125, .505, .19, .445, .32, .435, .345, .47, .335, .515, .19, .525], [.21, .443, .22, .522, .27, .439, .28, .52], .8),
 'airbus': ([0, .67, 0, .59, .02, .53, .06, .48, .12, .41, .19, .36, .27, .31, .42, .2, .55, .14, .7, .085, .95, .01, 1.15, 0, 1.45, 0], [1.2, 1, .75, 1, .4, .99, .22, .91, .08, .86, 0, .78, 0, .67],
            [.36, .385, .5, .285, .74, .275, .82, .3, .81, .395, .47, .4], [.52, .284, .54, .4, .65, .279, .665, .398], 1.15),
 'ejet': ([0, .745, .02, .69, .07, .64, .15, .59, .23, .53, .3, .48, .38, .43, .5, .35, .56, .29, .68, .21, .85, .1, 1.05, 0, 1.4, 0], [1.3, 1, .8, 1, .5, .96, .29, .92, .12, .89, 0, .83, 0, .745],
          [.54, .36, .7, .215, .95, .19, 1.03, .22, 1.03, .37, .75, .385], [.73, .212, .76, .383, .88, .197, .9, .377], 1.5),
 'crj': ([0, .78, .02, .73, .1, .66, .2, .59, .3, .51, .38, .46, .47, .4, .6, .31, .7, .25, .82, .19, 1.0, .09, 1.2, 0, 1.55, 0], [1.2, 1, .85, 1, .55, .975, .4, .945, .2, .9, .02, .87, 0, .78],
         [.6, .35, .83, .21, 1.15, .19, 1.25, .22, 1.25, .37, .93, .385], [.87, .207, .91, .383, 1.07, .195, 1.09, .378], 1.5),
 '767': ([0, .55, 0, .47, .04, .41, .11, .34, .17, .28, .24, .25, .32, .21, .42, .15, .55, .1, .7, .06, .85, .02, .97, 0, 1.15, 0], [1.1, 1, .75, 1, .4, .94, .2, .83, .06, .76, 0, .66, 0, .55],
         [.185, .365, .3, .28, .5, .262, .59, .28, .58, .39, .38, .385], [.3, .28, .315, .385, .44, .267, .455, .385], 1.05),
 '757': ([0, .6, .02, .53, .1, .49, .2, .44, .27, .39, .32, .34, .36, .3, .43, .23, .5, .19, .58, .15, .74, .06, .92, 0, 1.2, 0], [1.1, 1, .7, 1, .4, .94, .22, .86, .08, .8, 0, .7, 0, .6],
         [.345, .385, .45, .275, .67, .245, .74, .265, .73, .375, .5, .4], [.5, .268, .52, .395, .61, .253, .63, .38], 1.05),
 '737': ([0, .6, .01, .53, .1, .47, .2, .42, .3, .37, .38, .34, .46, .28, .58, .18, .7, .11, .85, .06, 1.0, .01, 1.15, 0, 1.4, 0], [1.3, 1, .9, 1, .48, .94, .25, .85, .1, .78, 0, .71, 0, .6],
         [.41, .37, .5, .265, .74, .215, .83, .25, .81, .39, .57, .42], [.56, .245, .59, .415, .68, .225, .7, .4], 1.2),
 'a220': ([0, .72, .02, .66, .1, .6, .22, .53, .34, .45, .42, .39, .55, .3, .68, .2, .8, .12, .95, .07, 1.1, .02, 1.25, 0, 1.45, 0], [1.0, 1, .7, 1, .42, .93, .25, .87, .1, .82, 0, .79, 0, .72],
          [.44, .4, .62, .275, .86, .17, .95, .2, .93, .335, .64, .37], [.67, .25, .7, .36, .8, .2, .82, .345], 1.2),
}
def cowling(x, y, long, wide, full):
    """A jet engine under a wing: x, y the middle of its front. full: the cover hides the hot part behind it, as on a Trent 700."""
    q = lambda u, v: (x + u * long, y + v * wide); c = .84 if full else .64
    path = P("M{} {} C{} {} {} {} {} {} C{} {} {} {} {} {} L{} {} C{} {} {} {} {} {} C{} {} {} {} {} {} C{} {} {} {} {} {} Z", *q(0, -.4), *q(.03, -.48), *q(.1, -.505), *q(.2, -.5), *q(.4 * c / .64, -.49), *q(.52 * c / .64, -.45), *q(c, -.38 if not full else -.3),
             *q(c, .36 if not full else .28), *q(.52 * c / .64, .44), *q(.4 * c / .64, .485), *q(.2, .485), *q(.1, .485), *q(.03, .465), *q(0, .4), *q(-.02, .2), *q(-.02, -.2), *q(0, -.4))
    lip = P("M{} {} C{} {} {} {} {} {} C{} {} {} {} {} {} C{} {} {} {} {} {} C{} {} {} {} {} {} Z", *q(0, -.4), *q(.015, -.45), *q(.04, -.48), *q(.068, -.492), *q(.048, -.2), *q(.048, .2), *q(.068, .474), *q(.04, .465), *q(.015, .44), *q(0, .4), *q(-.02, .2), *q(-.02, -.2), *q(0, -.4))
    o = [['p', P("M{} {} L{} {} L{} {} Z", *q(.86, -.14), *q(1.02, .0), *q(.86, .14)), '#4a535e']]
    if not full: o.append(['g', P("M{} {} L{} {} L{} {} L{} {} L{} {} L{} {} Z", *q(.5, -.34), *q(.76, -.28), *q(.92, -.17), *q(.92, .17), *q(.76, .27), *q(.5, .34)), '#d9dee3', '#626c77', y - .35 * wide, y + .35 * wide])
    return o + [['eng', path, x, y - wide * .5, x + long * c, y + wide * .49, 1], ['p', lip, '#cfd7de'], ['s', path, '#38303c4a', 1], ['s', P("M{} {} L{} {}", *q(c * .55, -.485), *q(c * .55, .475)), '#28303c4a', 1]]

def jet(L, D, fin, chord, tip, nose='boeing', cockpit=1.0, wing=(.375, .32), rise=.55, winglet='up', engines=(), rear=None, tee=False, windows=(1.75, 2.0, .14),
        dorsal=.6, high=False, decks=1, props=(), center=False, spin=0, cone=2.8, tall=1.0, nx=1.0, full=False, z=1.55, foot=.42, over=0, ramp=None, behind=0, aft=0):
    """Lengths in meters. wing: where it joins and how far back it reaches, as parts of the length. engines: (front, below the belly, long, wide).
    foot, over: how far the back of the fin's foot and of its tip stand before the end of the tail, in body heights. ramp: a straight run up to the fin, (its length, its height).
    behind: how far a swept T-tail reaches past the end of the body, in meters. aft: no last door, and the windows end this many body heights before the end."""
    x0 = 15.0 + (18 if spin else 0); s = (985 - x0) / (L + behind); U = L * s; xe = x0 + U; d = D * s  # Room for the spinner in front.
    top = fin * s + 12 + (8 if tee else 0)
    X = lambda v: x0 + v * d
    Y = lambda v: top + v * d
    low = Y(1); T = xe - cone * d
    new = nose in NOSES
    if new:
        top_, under, glass, bars, door = NOSES[nose]; nose_ = lambda v: [Y(w) if i % 2 else X(w * nx) for i, w in enumerate(v)]
        front = P("M{} {}" + " C{} {} {} {} {} {}" * 4, *nose_(top_)); chin = P("C{} {} {} {} {} {} C{} {} {} {} {} {} Z", *nose_(under[2:])); jaw = under[0] * nx
    elif nose == 'boeing':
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
    te = xe - (foot * d if not tee or behind else .55 * d); le = te - chord * s
    tipe = xe - (2 + over * d if not tee or behind else 20); tipl = tipe - tip * s; ft = top - fin * s
    if tee and not behind: te = min(te, tipe - 8)
    foot, g = Y(.14), .4 * dorsal
    lx = lambda y: tipl + (le - tipl) * (y - ft) / (foot - ft)
    r = min(8, tip * s * .3)
    fp = P("M{} {} C{} {} {} {} {} {} L{} {} Q{} {} {} {} L{} {} Q{} {} {} {} L{} {} L{} {} Z", le - dorsal * d, Y(.01), le - dorsal * d * .45, Y(-.02), lx(Y(-g / 2)) - 2, Y(-g / 3), lx(Y(-g)), Y(-g),
           lx(ft + r), ft + r, tipl + r * .2, ft, tipl + r * 1.4, ft, tipe - r, ft, tipe, ft, tipe - 1, ft + r, te, Y(.22), le, Y(.16))
    if ramp: a, b = ramp; fp = P("M{} {} L{} {} L{} {} ", le - a * d, Y(.02), lx(Y(-b)) - 5, Y(-b) + 2, lx(Y(-b)) + 1, Y(-b) - 6) + fp[fp.index('L'):].split(' ', 2)[2]
    steps = []
    if center:  # The third engine of an MD-11, through the fin.
        ex, ew = xe - 1.95 * d, .5 * d
        steps.append(['fin']); steps.append(engine(ex, top - .2 * d, 1.95 * d, ew))
    else: steps.append(['fin'])
    steps.append(['s', P("M{} {} L{} {}", tipe - tip * s * .34, ft, te - chord * s * .28, Y(.1)), '#38000000', 1.3])
    steps.append(['body'])
    wx, ww = x0 + wing[0] * U, wing[1] * U; up = rise * d
    if not high and not props and not spin: steps.append(['p', P("M{} {} C{} {} {} {} {} {} L{} {} C{} {} {} {} {} {} Z", wx - .4 * d, low - .02 * d, wx, low - .2 * d, wx + ww * .2, low - .28 * d, wx + ww * .45, low - .3 * d, wx + ww * .62, low - .27 * d, wx + ww * .72, low - .2 * d, wx + ww * .82, low - .04 * d, wx + ww * .5, low + 2), '#2006101c'])
    dw, dh = .17 * d * tall, .43 * d * tall
    doors = [X(1.32 if nose != 'sharp' else 2.15), xe - 1.8 * d] if D > 2.4 else [X(2.15)]
    if new:  # The last door stands where the tail starts to narrow; wide planes have two more, before and behind the wing.
        end = aft or (2.2 if D > 5 else 1.95); doors = [X(door * nx), xe - end * d][:1 if aft else 2]; windows = (windows[0], end + .2, windows[2])
        if D > 5: doors += [wx - .75 * d, wx + .72 * ww]
    for x in doors: steps.append(['s', P("M{} {} L{} {} L{} {} L{} {} Z", x, Y(.25), x + dw, Y(.25), x + dw, Y(.25) + dh, x, Y(.25) + dh), '#663a4757', 1.2])
    a, b, step = windows
    if step: steps.append(['win', X(a), xe - b * d, Y(.34 if D < 5 else .45), step * d, .062 * d * tall if D < 5 else .05 * d, .1 * d * tall if D < 5 else .075 * d])
    if decks == 2: steps.append(['win', X(a + .2), xe - (b + .5) * d, Y(.1), step * d, .05 * d, .07 * d])
    # Cockpit.
    k = cockpit
    if new: steps.append(['p', P("M{} {}" + " L{} {}" * (len(glass) // 2 - 1) + " Z", *nose_(glass)), GLASS])
    if new and bars: steps.append(['s', P("M{} {} L{} {} M{} {} L{} {}", *nose_(bars)), '#dde6ecf2', max(1, .016 * d)])
    cx, cy = {'boeing': (.92, .19), 'round': (.8, .15), 'sharp': (1.62, .17)}.get(nose, (0, 0))
    C = lambda u, v: (X(cx + u * k), Y(cy + v * k))
    if not new: steps.append(['p', P("M{} {} L{} {} L{} {} L{} {} L{} {} Q{} {} {} {} Z", *C(-.46, .1), *C(-.18, -.02), *C(.12, -.035), *C(.17, .115), *C(-.38, .175), *C(-.51, .165), *C(-.46, .1)), GLASS])
    if not new: steps.append(['s', P("M{} {} L{} {} M{} {} L{} {}", *C(-.19, -.01), *C(-.15, .145), *C(-.01, -.025), *C(.03, .13)), '#dde6ecf2', max(1, 2.2 * k * d / 100)])
    steps += [['text'], ['reg']]
    # Tailplane.
    if behind:
        q = lambda u, v: (tipl + u * (985 - tipl), ft + v * d)
        steps.append(['g', P("M{} {} C{} {} {} {} {} {} C{} {} {} {} {} {} L{} {} L{} {} C{} {} {} {} {} {} Z", *q(.0, .06), *q(.1, -.07), *q(.22, -.1), *q(.36, -.09), *q(.6, -.07), *q(.75, -.02), *q(.86, .05), *q(1, .1), *q(.8, .14), *q(.5, .17), *q(.2, .16), *q(.0, .06)), LIGHT, MID, ft - 6, ft + .17 * d])
    elif tee:
        h = tip * s
        steps.append(['g', P("M{} {} C{} {} {} {} {} {} L{} {} Q{} {} {} {} L{} {} Z", tipl - h * .15, ft + 4, tipl + h * .1, ft - 5, tipl + h * .5, ft - 7, tipe, ft - 5, tipe + 16, ft, tipe + 18, ft + 4, tipe + 10, ft + 5, tipe - 10, ft + 6), LIGHT, MID, ft - 6, ft + 6])
    else:  # Swept back and up, reaching the end of the tail.
        q = lambda u, v: (xe - z * d + u * (z * d + 4), Y(.36) + v * d)
        steps.append(['g', P("M{} {} C{} {} {} {} {} {} L{} {} Q{} {} {} {} L{} {} C{} {} {} {} {} {} Q{} {} {} {} Z", *q(0, 0), *q(.06, -.05), *q(.16, -.08), *q(.29, -.1), *q(.91, -.235), *q(1.02, -.25), *q(.93, -.185), *q(.64, -.045), *q(.5, .01), *q(.28, .045), *q(.12, .045), *q(.01, .045), *q(0, 0)), '#f4f6f8', '#8b97a4', Y(.1), Y(.41)])
    if rear:
        fx, el, ew, ey = rear
        ex, ey = x0 + fx * U, Y(ey)
        steps.append(engine(ex, ey, el * s, ew * s))
    # Wing and engines.
    wy = (low if not high else Y(.1))
    if high:
        c = ww
        W = P("M{} {} C{} {} {} {} {} {} L{} {} C{} {} {} {} {} {} Z", wx, Y(.06), wx + c * .06, Y(-.1), wx + c * .3, Y(-.13), wx + c * .6, Y(-.09), wx + c, Y(.02), wx + c * .8, Y(.1), wx + c * .3, Y(.12), wx, Y(.06))
        steps.append(['g', W, LIGHT, DARK, Y(-.12), Y(.12)])
    if not high and not props and not spin:  # Its root low on the body and its tip up beside the windows, as seen from level with it.
        w = lambda path: moved(path, lambda v: wx + (v - 174) / 218 * ww, lambda v: Y(.84) + (v - 147.5) / 26.5 * up)
        steps.append(['g', w("M174 147.5 C178 143.5 192 140.5 215 137 L296 127.5 L386 121 L392 121.5 L389 124 L345 131 C330 134 320 138 309 144.5 C300 148.5 280 150 262 150 L205 150.5 C190 150.5 176 150 174 147.5 Z"), '#dfe5ea', '#76828f', Y(.84) - up, Y(.9)])
        steps.append(['s', w("M174 147.5 C178 143.5 192 140.5 215 137 L296 127.5 L386 121"), '#ccffffff', 1.7]); steps.append(['s', w("M205 150 C250 149.5 285 148 305 143 L345 131"), '#40303c4a', 1])
        tx, ty, t = wx + ww * .985, Y(.84) - up * .93, d / 100
        q = {'up': "M-24 5 C-10 2 -2 -12 6 -52 L15 -52 C14 -28 10 -6 -3 7 Z", 'split': "M-30 6 C-14 2 -6 -14 4 -62 L13 -62 C14 -40 12 -16 6 2 L10 5 L16 22 L8 20 L-8 9 Z", 'raked': "M-46 9 C-24 4 -8 -8 14 -36 L22 -36 C16 -18 6 0 -10 10 L-30 13 Z",
             'small': "M-20 4 C-8 1 0 -8 7 -26 L15 -26 C13 -12 8 0 -2 6 Z", 'fence': "M-16 2 L2 -13 L10 -13 L5 2 L10 13 L3 13 Z"}.get(winglet)
        if q: steps.append(['wl', moved(q, lambda v: tx + v * t, lambda v: ty + v * t)]); steps.append(['s', moved(q, lambda v: tx + v * t, lambda v: ty + v * t), '#50404c58', 1])
        for fx, down, el, ew in engines:
            ex, ey = x0 + fx * U, low + down * d; lead = lambda x: Y(.84) - up * max(.1, min(1, (x - wx) / ww)) * 1.02 + .03 * d
            steps.append(['p', P("M{} {} L{} {} L{} {} L{} {} Z", ex + el * s * .22, ey - ew * s * .4, max(wx + .1 * ww, ex + el * s * .55), lead(ex + el * s * .55), ex + el * s * 1.05, lead(ex + el * s * 1.05) + .1 * d, ex + el * s * .9, ey - ew * s * .1), '#a9b4bf'])
            steps += cowling(ex, ey, el * s, ew * s, full)
    for fx, down, el, ew in engines if high else ():
        ex, ey = x0 + fx * U, (low + down * d if not high else Y(.1) + down * d)
        steps.append(['p', P("M{} {} L{} {} L{} {} L{} {} Z", ex + el * s * .4, ey - ew * s * .4, ex + el * s * 1.25, ey - ew * s * .75, ex + el * s * 1.4, ey - ew * s * .5, ex + el * s * .75, ey), '#8a95a2'])
        steps.append(engine(ex, ey, el * s, ew * s))
    if (props or spin) and not high:  # A straight wing seen from its tip, slightly raised.
        steps.append(['g', P("M{} {} C{} {} {} {} {} {} L{} {} C{} {} {} {} {} {} L{} {} C{} {} {} {} {} {} Z", wx, low - .03 * d, wx + ww * .05, low - .1 * d, wx + ww * .1, low - up * .8, wx + ww * .2, low - up, wx + ww * .78, low - up * .93,
                       wx + ww * .86, low - up * .9, wx + ww * .9, low - up * .6, wx + ww * 1.05, low - .05 * d, wx + ww * .7, low + .03 * d, wx + ww * .8, low + .02 * d, wx + ww * .2, low + .05 * d, wx, low - .03 * d), '#eef2f6', DARK, low - up, low + .04 * d])
    for fx, up_, el, ew, pr in props:
        ex, ey = x0 + fx * U, Y(up_)
        steps += nacelle(ex, ey, el * s, ew * s) + prop(ex, ey, pr * s, ew * s * .22)
    if spin: steps += prop(x0, Y(.66), spin * s, .15 * d)
    H = max(low + 6, *[Y(p[1]) + p[4] * s + 6 for p in props], Y(.66) + spin * s + 6 if spin else 0, max([low + (e[1] * d + e[3] * s / 2) + 6 for e in engines] if engines and not high else [0]))
    big = {'h': round(H), 'body': body, 'fin': fp, 'steps': steps,
           # Frames the liveries are painted in: the body, the fin along its slant, the fin upright, and the tail end.
           'b': [x0, top, U, d], 'f': [le, foot, te, foot, tipl, ft], 'c': [(le + te + tipl + tipe) / 4 + (te - le) * .04, (foot + ft) / 2, foot - ft],
           'r': [te, top, d], 'n': [xe - (1.72 if D > 5 else 1.5) * d, Y(.42), .13 * d], 't': [X(1.82 if nose != 'sharp' else 2.6), Y(0 if not decks == 2 else .1), d, (wx + ww * .2 - (.4 * d if D > 5 else 0))]}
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

def narrow(L, **k):
    a = dict(D=3.95, fin=5.9, chord=5.8, tip=2.0, nose='airbus', dorsal=.3, wing=(.348, .25), engines=[(.298, .01, 5.0, 2.35)], z=1.5, foot=.55, over=.18); a.update(k); return jet(L, a.pop('D'), a.pop('fin'), a.pop('chord'), a.pop('tip'), **a)
def b737(L, **k):
    a = dict(nose='737', wing=(.375, .275), engines=[(.327, -.03, 5.4, 2.1)], z=1.6, ramp=(.7, .32), winglet='split', foot=.4); a.update(k); return jet(L, 3.95, 7.0, 5.9, 1.9, **a)
def wide(L, D, **k):
    a = dict(fin=9.2, chord=8.6, tip=3.2, nose='a330', wing=(.35, .33), rise=.6, winglet='none', windows=(1.35, 2.1, .1), engines=[(.315, 0, 7.6, 3.6)], cone=2.8, tall=.8); a.update(k)
    return jet(L, D, a.pop('fin'), a.pop('chord'), a.pop('tip'), **a)
def tjet(L, D, **k):
    a = dict(fin=4.0, chord=4.0, tip=2.6, tee=True, nose='737', nx=1.2, wing=(.42, .27), rise=.4, winglet='up', dorsal=.5); a.update(k); return jet(L, D, a.pop('fin'), a.pop('chord'), a.pop('tip'), **a)

def trijet():
    """The 727: the middle engine breathes through a duct at the fin's foot and blows out under the tail."""
    a = tjet(46.7, 3.76, fin=5.4, chord=5.4, tip=3.8, rear=(.69, 6.0, 1.6, .3), winglet='none', wing=(.40, .27))
    x, y, w, d = a['b']; f0 = a['f'][0]; e = x + w
    X = lambda v: f0 + v * d; Y = lambda v: y + v * d
    duct = P('M{} {} C{} {} {} {} {} {} L{} {} L{} {} Z', X(-1.0), Y(.06), X(-1.04), Y(-.3), X(-.98), Y(-.42), X(-.72), Y(-.42), X(.5), Y(-.3), X(1.0), Y(.08))
    i = a['steps'].index(['body'])
    a['steps'][i:i] = [['p', P('M{} {} L{} {} L{} {} L{} {} Z', e - .5 * d, Y(.14), e + .1 * d, Y(.22), e + .1 * d, Y(.52), e - .5 * d, Y(.5)), '#5c6570']]
    a['steps'][i + 2:i + 2] = [['eng', duct, X(-1.0), Y(-.42), X(1.0), Y(.08), 1], ['s', duct, '#40303c4a', 1.1], ['p', P('M{} {} C{} {} {} {} {} {} L{} {} L{} {} Z', X(-1.0), Y(.04), X(-1.04), Y(-.28), X(-.98), Y(-.4), X(-.86), Y(-.4), X(-.8), Y(-.3), X(-.84), Y(.04)), '#27313c']]
    return a

def orion():
    """P-3, from a photo of NASA's N426NA and its measurements: straight wing, four propellers, and the long boom behind the tail."""
    a = jet(33.2, 3.45, 6.4, 5.4, 2.0, nose='737', wing=(.33, .15), rise=.2, winglet='none', props=[(.3, .62, 6.0, 1.25, 2.05), (.355, .5, 6.0, 1.25, 2.05)], windows=(0, 0, 0), dorsal=1.6, cone=3.4, foot=.75, over=.1)
    x, y, w, d = a['b']; k = .915  # Everything a little smaller, to leave room for the boom.
    q = lambda v: v * k + 8
    def small(t):
        t = list(t)
        if t[0] in 'psg' or t[0] in ('wl', 'eng'): t[1] = moved(t[1], q, lambda v: v * k)
        if t[0] == 'g': t[4], t[5] = t[4] * k, t[5] * k
        if t[0] == 'eng': t[2:6] = [q(t[2]), t[3] * k, q(t[4]), t[5] * k]
        return t
    e, m = q(x + w), (y + .3 * d) * k
    a['steps'] = [['g', P('M{} {} L{} {} Q{} {} {} {} Q{} {} {} {} L{} {} Z', e - 40, m - 9, 975, m - 5, 988, m - 4, 988, m, 988, m + 4, 975, m + 5, e - 40, m + 9), '#eef2f6', '#8b97a4', m - 9, m + 9]] + [small(t) for t in a['steps']]
    for i in ('body', 'fin'): a[i] = moved(a[i], q, lambda v: v * k)
    a['b'] = [q(x), y * k, w * k, d * k]; a['f'] = [q(v) if i % 2 == 0 else v * k for i, v in enumerate(a['f'])]
    for i in 'crnt': v = a[i]; a[i] = [q(v[0]), v[1] * k, v[2] * k] + [q(u) for u in v[3:]]
    a['n'][0] -= 1.2 * d; a['n'][1] -= .16 * d; a['h'] = round(a['h'] * k); return a

# Where a wing starts: from the wheels, which stand just behind the balance point, the wing's mean width, its sweep and its span.
SHAPES = {
 'b737': lambda: b737(33.6, wing=(.352, .31), engines=[(.292, -.01, 5.2, 2.15)]), 'b738': lambda: b737(39.5), 'b739': lambda: b737(42.1, wing=(.39, .25), engines=[(.34, -.01, 5.2, 2.15)]),
 'b38m': lambda: b737(39.5, engines=[(.318, -.05, 5.6, 2.45)]), 'b39m': lambda: b737(42.1, wing=(.39, .25), engines=[(.332, -.05, 5.6, 2.45)]),
 'b733': lambda: b737(33.4, winglet='none', wing=(.355, .3), engines=[(.3, .0, 4.8, 1.9)]),
 'a319': lambda: narrow(33.8, wing=(.34, .278), engines=[(.283, .01, 5.0, 2.35)]), 'a320': lambda: narrow(37.6), 'a321': lambda: narrow(44.5, wing=(.387, .215), engines=[(.344, .01, 5.0, 2.35)]),
 'bcs': lambda: narrow(38.7, D=3.6, nose='a220', wing=(.345, .28), engines=[(.262, .02, 5.0, 2.45)], fin=6.1, chord=4.7, tip=1.7, foot=1.02, over=.42, dorsal=.7, cone=3.5, winglet='raked', rise=.42, z=1.65),
 'e75': lambda: narrow(31.7, D=3.2, nose='ejet', fin=5.2, chord=4.5, tip=1.6, foot=.55, over=.14, ramp=(.75, .3), wing=(.385, .235), engines=[(.342, .02, 4.2, 1.75)]), 'e190': lambda: narrow(36.2, D=3.2, nose='ejet', fin=5.6, chord=4.8, tip=1.7, foot=.55, over=.14, ramp=(.75, .3), wing=(.37, .225), engines=[(.325, .03, 4.9, 2.0)]),
 'b752': lambda: jet(47.3, 3.95, 7.4, 7.2, 2.9, nose='757', wing=(.365, .245), rise=.6, engines=[(.32, .08, 6.4, 2.6)], cone=3.4, z=1.75, dorsal=.25, foot=.65, over=-.09),
 'b763': lambda: wide(54.9, 5.2, nose='767', fin=8.6, chord=7.6, tip=2.9, dorsal=.25, foot=.65, over=.04, wing=(.365, .315), engines=[(.33, .03, 7.0, 2.9)]),
 'b772': lambda: wide(63.7, 6.2, nose='777', wing=(.348, .325), engines=[(.33, .0, 8.6, 4.0)], cone=3.1, z=1.5), 'b77w': lambda: wide(73.9, 6.2, nose='777', wing=(.373, .305), engines=[(.352, .0, 8.8, 4.1)], cone=3.1, z=1.5),
 'b788': lambda: wide(56.7, 5.9, nose='787', fin=9.0, chord=7.3, tip=2.6, dorsal=.2, foot=.72, over=.1, rise=.7, wing=(.342, .37), engines=[(.315, .0, 7.6, 3.7)]), 'b789': lambda: wide(62.8, 5.9, nose='787', fin=9.0, chord=7.3, tip=2.6, dorsal=.2, foot=.72, over=.1, rise=.7, wing=(.357, .34), engines=[(.332, .0, 7.6, 3.7)]),
 'a332': lambda: wide(58.8, 5.64, winglet='small', fin=9.0, chord=8.0, tip=3.0, dorsal=.35, foot=.58, over=-.03, wing=(.335, .325), engines=[(.305, .0, 7.0, 3.1)], full=True), 'a333': lambda: wide(63.7, 5.64, winglet='small', fin=8.6, chord=8.0, tip=3.0, dorsal=.35, foot=.58, over=-.03, wing=(.36, .3), engines=[(.332, .0, 7.0, 3.1)], full=True),
 'a359': lambda: wide(66.8, 6.0, winglet='raked', nose='a350', fin=9.2, chord=7.2, tip=3.1, dorsal=.2, foot=.58, over=-.05, wing=(.34, .325), engines=[(.318, .0, 7.8, 3.8)]), 'a35k': lambda: wide(73.8, 6.0, winglet='raked', nose='a350', fin=9.2, chord=7.2, tip=3.1, dorsal=.2, foot=.58, over=-.05, wing=(.36, .3), engines=[(.34, .0, 8.0, 3.9)]),
 'a346': lambda: wide(68, 5.64, winglet='small', fin=8.8, wing=(.35, .3), engines=[(.335, .06, 5.8, 2.7), (.425, -.12, 5.8, 2.7)], full=True),
 'b707': lambda: jet(45, 3.8, 6.6, 5.6, 2.4, nose='737', wing=(.32, .37), rise=.55, winglet='none', engines=[(.32, .06, 4.8, 1.9), (.44, -.12, 4.8, 1.9)]),
 'a388': lambda: wide(72.7, 8.4, nose='a380', winglet='fence', fin=13.0, chord=11.6, tip=4.8, decks=2, wing=(.31, .38), rise=.55, windows=(1.0, 1.7, .075), engines=[(.315, .02, 7.2, 3.7), (.43, -.12, 7.2, 3.7)], cone=2.2, z=1.3),
 'md11': lambda: wide(59, 6.0, winglet='up', nose='777', nx=1.1, fin=8.6, chord=7.0, tip=3.0, center=True, wing=(.36, .3), engines=[(.33, .02, 6.6, 3.1)]),
 'crj2': lambda: tjet(24.2, 2.7, nose='crj', nx=1, fin=3.2, chord=3.0, tip=2.1, foot=.25, over=-.23, behind=2.6, aft=3.3, dorsal=.55, rear=(.70, 3.5, 1.35, .24), wing=(.40, .26)),
 'crj7': lambda: tjet(29.8, 2.7, nose='crj', nx=1, fin=3.3, chord=3.0, tip=2.1, foot=.25, over=-.23, behind=2.7, aft=3.3, dorsal=.55, rear=(.74, 4.0, 1.45, .24), wing=(.41, .27)),
 'crj9': lambda: tjet(33.6, 2.7, nose='crj', nx=1, fin=3.3, chord=3.0, tip=2.1, foot=.25, over=-.23, behind=2.7, aft=3.3, dorsal=.55, rear=(.76, 4.0, 1.45, .24), wing=(.425, .25)),
 'e145': lambda: tjet(29.9, 2.3, nose='sharp', rear=(.70, 4.3, 1.45, .25), winglet='small', wing=(.45, .24), windows=(3.2, 4.4, .33)),
 'md80': lambda: tjet(43, 3.4, fin=5.0, chord=4.8, tip=3.4, rear=(.71, 6.1, 1.6, .3), winglet='none', wing=(.47, .24)), 'b712': lambda: tjet(37.8, 3.4, fin=5.0, chord=4.8, tip=3.4, rear=(.69, 5.0, 1.8, .3), winglet='none', wing=(.44, .25)),
 'atr': lambda: tjet(27.2, 2.75, nose='boeing', nx=1, fin=4.6, chord=4.2, tip=2.4, dorsal=2.2, wing=(.40, .11), high=True, winglet='none', props=[(.34, .06, 4.6, 1.1, 1.95)], cone=3.2),
 'dh8': lambda: tjet(32.8, 2.75, nose='boeing', nx=1, fin=4.8, chord=4.6, tip=2.8, dorsal=1.6, wing=(.42, .11), high=True, winglet='none', props=[(.345, .1, 6.6, 1.2, 2.05)], cone=3.4),
 'saab': lambda: jet(19.7, 2.4, 4.2, 3.4, 1.4, nose='sharp', dorsal=1.8, wing=(.38, .16), rise=.22, winglet='none', props=[(.29, .78, 4.4, 1.0, 1.65)], windows=(3.0, 2.8, .33)),
 'b727': lambda: trijet(),
 'bae146': lambda: tjet(28.6, 3.56, nx=1.1, fin=4.7, chord=4.2, tip=3.0, wing=(.34, .16), high=True, winglet='none', engines=[(.30, .22, 2.8, 1.45), (.385, .2, 2.8, 1.45)], cone=3.0),
 'c295': lambda: jet(24.5, 2.9, 4.8, 4.2, 2.2, nose='boeing', dorsal=1.5, wing=(.36, .13), high=True, winglet='none', props=[(.29, .02, 4.6, 1.0, 1.95)], windows=(2.6, 3.6, .5), cone=3.6),
 'b52': lambda: jet(48.5, 3.6, 7.6, 7.4, 3.8, nose='round', cockpit=.9, wing=(.26, .34), high=True, winglet='none', engines=[(.25, .32, 5.4, 1.5), (.39, .26, 5.4, 1.5)], windows=(0, 0, 0), dorsal=.6, cone=3.0),
 'fighter': lambda: small('fighter'),
 'p3': lambda: orion(),
 'c130': lambda: jet(29.8, 4.2, 7.0, 6.0, 2.6, nose='round', cockpit=.8, dorsal=1.2, wing=(.34, .13), high=True, winglet='none', props=[(.27, .0, 4.4, 1.0, 2.05), (.30, .06, 4.4, 1.0, 2.05)], windows=(0, 0, 0), cone=2.9),
 # Outsize and military transports. Measurements are the published ones.
 'an124': lambda: jet(69, 7.8, 11.2, 10.4, 5.2, nose='round', cockpit=.55, wing=(.27, .32), high=True, winglet='none', engines=[(.265, .2, 6.6, 3.0), (.37, .16, 6.6, 3.0)], windows=(0, 0, 0), dorsal=1.2, cone=3.2),
 'c5': lambda: jet(75, 8.4, 9.6, 10.0, 7.6, nose='round', cockpit=.5, tee=True, wing=(.28, .29), high=True, winglet='none', engines=[(.285, .2, 7.0, 3.0), (.385, .16, 7.0, 3.0)], windows=(0, 0, 0), dorsal=.8, cone=3.3),
 'il76': lambda: jet(46.6, 5.6, 8.4, 7.4, 5.4, nose='round', cockpit=.65, tee=True, wing=(.29, .27), high=True, winglet='none', engines=[(.27, .2, 5.6, 2.0), (.36, .16, 5.6, 2.0)], windows=(0, 0, 0), dorsal=1.0, cone=3.2),
 'a400': lambda: jet(45.1, 5.8, 8.4, 7.4, 5.2, nose='round', cockpit=.6, tee=True, wing=(.33, .18), high=True, winglet='none', props=[(.265, .04, 5.6, 1.5, 2.65), (.305, .1, 5.6, 1.5, 2.65)], windows=(0, 0, 0), dorsal=1.0, cone=3.1),
 'kc390': lambda: jet(35.2, 4.6, 7.2, 6.6, 4.8, nose='round', cockpit=.7, tee=True, wing=(.33, .25), high=True, winglet='none', engines=[(.31, .2, 5.2, 2.4)], windows=(0, 0, 0), dorsal=.9, cone=3.0),
 'c17': lambda: jet(53, 6.8, 7.2, 7.6, 5.6, nose='round', cockpit=.55, tee=True, wing=(.33, .30), high=True, winglet='none', engines=[(.32, .16, 5.8, 2.6), (.43, .14, 5.8, 2.6)], windows=(0, 0, 0), dorsal=.6, cone=2.9),
}
