"""Private and corporate aircraft, nose left, 1000 units long, drawn from photos and published measurements.

Everything here is in meters: x back from the nose, y up from the ground (or from the belly, when the wheels are up).
See shapes.py for the steps the drawings are made of.
"""
import re
from shapes import P, moved, prop, engine, GLASS, LIGHT, MID, DARK
TIRE, HUB, STRUT, EDGE = '#1b232c', '#c3ccd5', '#9aa5b1', '#663a4757'

class Draw:
    """Collects steps, turning meters into the 1000 units."""
    def __init__(self, long, tall, before=0.0):
        """before: room in front of the nose, for a spinner or rotor."""
        self.s = 976 / (long + before); self.long, self.tall, self.before = long, tall, before; self.steps = []
        self.h = round(tall * self.s + 14)
    def x(self, v): return 12 + (v + self.before) * self.s
    def y(self, v): return 7 + (self.tall - v) * self.s
    def path(self, d): return moved(d, self.x, self.y)
    def add(self, *step): self.steps.append(list(step)); return self
    def p(self, d, color): return self.add('p', self.path(d), color)
    def line(self, d, color=EDGE, wide=1.3): return self.add('s', self.path(d), color, wide)
    def g(self, d, c1, c2, y1, y2): return self.add('g', self.path(d), c1, c2, self.y(y1), self.y(y2))
    def glass(self, *ds):
        for d in ds: self.p(d, GLASS); self.line(d, '#55dfe7ee', 1.1)
        return self
    def circle(self, x, y, r, c):
        k = r * .552
        return self.p('M%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f Z' % (x - r, y, x - r, y + k, x - k, y + r, x, y + r, x + k, y + r, x + r, y + k, x + r, y, x + r, y - k, x + k, y - r, x, y - r, x - k, y - r, x - r, y - k, x - r, y), c)
    def ovals(self, x0, x1, n, y, wide, high):
        for i in range(n):
            x = x0 + (x1 - x0) * i / (n - 1); a, b = wide / 2, high / 2; k = .552
            d = 'M%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f Z' % (x - a, y, x - a, y + b * k, x - a * k, y + b, x, y + b, x + a * k, y + b, x + a, y + b * k, x + a, y, x + a, y - b * k, x + a * k, y - b, x, y - b, x - a * k, y - b, x - a, y - b * k, x - a, y)
            self.p(d, '#1d2834'); self.line(d, '#66b9c4cf', 1.1)
        return self
    def wheel(self, x, r, leg=None, pants=False):
        """leg: where the strut meets the body."""
        if leg: self.line('M%.3f %.3f L%.3f %.3f' % (leg[0], leg[1], x, r), STRUT, max(3, .07 * self.s))
        self.circle(x, r, r, TIRE)
        if pants: self.g('M%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f Z' % (x - r * 1.9, r * 1.0, x - r * 1.8, r * 2.0, x - r * .6, r * 2.35, x + r * .3, r * 2.3, x + r * 1.4, r * 2.2, x + r * 2.6, r * 1.6, x + r * 3.1, r * 1.1, x + r * 2.0, r * .6, x - r * 1.5, r * .4, x - r * 1.9, r * 1.0), '#f7f9fb', '#aab4bf', r * 2.3, r * .5)
        else: self.circle(x, r, r * .42, HUB)
        return self
    def prop(self, x, y, r, h): self.steps += prop(self.x(x), self.y(y), r * self.s, h * self.s); return self
    def done(self, body, fin, box, foot, tip, reg, nf=None):
        """box: x0 x1 y0 y1 of the body's sides. foot: the fin's front x, back x and y. tip: front x and y. reg: where the tail number goes: middle x, y, height.
        nf: the same for a number on the fin, and its slant."""
        X, Y, s = self.x, self.y, self.s; x0, x1, y0, y1 = box; d = (y1 - y0) * s; back = foot[1]
        more = dict(nf=[X(nf[0]), Y(nf[1]), nf[2] * s, nf[3]]) if nf else {}
        return dict(more, h=self.h, body=self.path(body), fin=self.path(fin), steps=self.steps, b=[X(x0), Y(y1), (x1 - x0) * s, d], f=[X(foot[0]), Y(foot[2]), X(back), Y(foot[2]), X(tip[0]), Y(tip[1])],
                    c=[(X(foot[0]) + X(back) + 2 * X(tip[0] + .3 * (back - foot[0]))) / 4, (Y(foot[2]) + Y(tip[1])) / 2, (tip[1] - foot[2]) * s], r=[X(back), Y(y1), d],
                    t=[X(reg[0]) - d * .9, Y(reg[1]) - d * .1, d * .5, X(x1)], n=[X(reg[0]), Y(reg[1]), reg[2] * s])

# ------------------------------------------------------------ corporate jets

def jet(L, D, nose=2.6, screen=(.98, 2.35), door=None, windows=(6, 13, 9, .38, .5), engine_=(12.6, 4.3, 1.25, .62), fin=(14.6, 17.6, 3.6), tip=(17.3, 18.9), wing=(7.4, 5.0, 15.2), winglet=1.0, tail='t', body_end=None, third=False, droop=.22, belly=.12, square=False, tailcone=6.2, rise=.62, scoop=False):
    """L length over all, D height of the body. screen: where the windshield starts and the roof line begins. windows: first, last, how many, wide, high.
    engine_: front, long, wide, height of its middle as a part of D. fin: front and back of its foot, height above the body. tip: front and back.
    wing: front of the root, chord there, back of the tip. rise: how far the tip stands above the root."""
    low = .16; H = low + D + fin[2] + .12; end = body_end or L - 1.2
    a = Draw(L, H); top = low + D; F = lambda s, *v: s % v
    n0 = low + D * droop
    s0, s1 = screen
    front = F('M0 %.3f C%.3f %.3f %.3f %.3f %.3f %.3f L%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f', n0, .1, n0 + D * .16, s0 * .55, low + D * .5, s0, low + D * .62, s0 + (s1 - s0) * .62, low + D * .9, s0 + (s1 - s0) * .8, top - D * .015, s1, top, s1 + .7, top)
    t0 = end - tailcone
    body = front + F(' L%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f Q%.3f %.3f %.3f %.3f L%.3f %.3f', t0 + tailcone * .45, top, t0 + tailcone * .75, top, t0 + tailcone * .9, top - D * .1, end - .06, low + D * .82, end, low + D * .78, end, low + D * .7, end - .08, low + D * .62)
    body += F(' C%.3f %.3f %.3f %.3f %.3f %.3f L%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f Z', t0 + tailcone * .7, low + D * .5, t0 + tailcone * .35, low + D * .03, t0 - .3, low, nose, low, nose * .5, low, .12, low + D * .04, 0, n0)
    fx0, fx1, fh = fin; ft = top + fh; tx0, tx1 = tip
    f = F('M%.3f %.3f ', fx0 - 1.3, top - .1)
    f += F('L%.3f %.3f Q%.3f %.3f %.3f %.3f L%.3f %.3f ', fx0 - 1.15, top + .3, fx0 - 1.05, top + .36, fx0 - .5, top + .32, fx0, top + .36) if scoop else F('C%.3f %.3f %.3f %.3f %.3f %.3f ', fx0 - .8, top + .02, fx0 - .3, top + .08, fx0, top + .36)
    if tail == 't':
        f += F('L%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f ', tx0 - .12, ft - .55, tx0 + .05, ft - .16, tx0 + .2, ft, tx0 + .6, ft)
        f += F('C%.3f %.3f %.3f %.3f %.3f %.3f L%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f ', tx1 - .2, ft, tx1 + .5, ft - .2, tx1 + .9, ft - .36, tx1 + .88, ft - .46, tx1 + .4, ft - .5, tx1, ft - .56, tx1 - .16, ft - .62)
    else: f += F('L%.3f %.3f Q%.3f %.3f %.3f %.3f L%.3f %.3f Q%.3f %.3f %.3f %.3f ', tx0 - .06, ft - .2, tx0 + .02, ft, tx0 + .25, ft, tx1 - .1, ft, tx1, ft, tx1 - .02, ft - .15)
    f += F('L%.3f %.3f L%.3f %.3f Z', fx1, top - D * .22, fx0, top - D * .22)
    if third:  # The middle engine of a Falcon: its intake in front of the fin, its nozzle at the end.
        a.p(F('M%.3f %.3f L%.3f %.3f L%.3f %.3f L%.3f %.3f Z', end - .5, low + D * .86, end + .45, low + D * .82, end + .45, low + D * .52, end - .5, low + D * .5), '#5c6570')
    a.add('fin')
    hinge = tx1 - (tx1 - tx0) * .3
    a.line(F('M%.3f %.3f L%.3f %.3f', hinge, ft - .6, fx1 - (fx1 - fx0) * .27, top + .02), '#38000000')
    a.add('body')
    if third:
        a.add('eng', a.path(F('M%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f L%.3f %.3f L%.3f %.3f Z', fx0 - 1.9, top + .02, fx0 - 1.95, top + .5, fx0 - 1.8, top + .72, fx0 - 1.4, top + .72, fx0 + .6, top + .62, fx0 + 1.2, top - .05)), a.x(fx0 - 1.9), a.y(top + .72), a.x(fx0 + 1.2), a.y(top - .05), 1)
        a.p(F('M%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f Z', fx0 - 1.9, top + .06, fx0 - 1.98, top + .5, fx0 - 1.85, top + .7, fx0 - 1.72, top + .7, fx0 - 1.62, top + .6, fx0 - 1.62, top + .2, fx0 - 1.75, top + .06), '#27313c')
    # Belly fairing over the wing's root.
    wx, wc, wt = wing
    a.p(F('M%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f L%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f Z', wx - .9, low + .02, wx + .2, low + D * .2, wx + 1.2, low + D * .24, wx + wc * .7, low + D * .24, wx + wc * 1.0, low + D * .2, wx + wc * 1.3, low + D * .12, wx + wc * 1.25, low - .02, wx + wc * 1.5, low + .02), '#16101820')
    # Door.
    dx, dw = door or (s1 + 1.0, .92)
    a.line(F('M%.3f %.3f Q%.3f %.3f %.3f %.3f L%.3f %.3f Q%.3f %.3f %.3f %.3f L%.3f %.3f L%.3f %.3f Z', dx, low + D * .86, dx, low + D * .93, dx + .12, low + D * .93, dx + dw - .12, low + D * .93, dx + dw, low + D * .93, dx + dw, low + D * .86, dx + dw, low + D * .16, dx, low + D * .16), '#80384554', 1.4)
    a.ovals(windows[0], windows[1], windows[2], low + D * .66, windows[3], windows[4])
    # Windshield and side windows, split by the post between them.
    u = s0; v = s1; Yy = lambda q: low + D * q; w = v - u
    a.glass(F('M%.3f %.3f L%.3f %.3f L%.3f %.3f L%.3f %.3f Z', u + .05, Yy(.63), u + w * .6, Yy(.875), u + w * .86, Yy(.875), u + w * .62, Yy(.645)),
            F('M%.3f %.3f L%.3f %.3f L%.3f %.3f Q%.3f %.3f %.3f %.3f L%.3f %.3f Z', u + w * .7, Yy(.65), u + w * .94, Yy(.87), u + w * 1.22, Yy(.86), u + w * 1.34, Yy(.8), u + w * 1.36, Yy(.68), u + w * .74, Yy(.65)))
    # Tailplane.
    if tail == 't': a.g(F('M%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f L%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f Z', tx0 + .35, ft - .34, tx0 + .7, ft - .16, tx0 + 1.3, ft - .16, tx1 + .5, ft - .2, min(L - .02, tx1 + 1.6), ft - .2, tx1 + .7, ft - .36, tx0 + 1.2, ft - .44, tx0 + .35, ft - .34), '#ffffff', '#8b97a4', ft - .14, ft - .44)
    else:
        q = top - D * .16 if tail == 'low' else top + fh * .36; e = min(L - .02, fx1 + 1.5)
        a.g(F('M%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f L%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f Z', fx0 + .5, q, fx0 + 1.0, q + .16, fx0 + 1.6, q + .18, fx1 + .3, q + .22, e, q + .24, fx1 + .6, q + .06, fx0 + 1.6, q - .08, fx0 + .5, q), '#ffffff', '#8b97a4', q + .2, q - .1)
    # Engine and its pylon.
    ex, el, ew, ey = engine_; ey = low + D * ey; r = ew / 2
    nac = F('M%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f L%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f Z', ex, ey + r * .82, ex + .06, ey + r, ex + .25, ey + r * 1.02, ex + .7, ey + r * 1.03, ex + el * .55, ey + r * 1.03, ex + el * .8, ey + r * .85, ex + el, ey + r * .5, ex + el, ey - r * .42, ex + el * .8, ey - r * .86, ex + el * .5, ey - r * 1.03, ex + .5, ey - r * 1.0, ex + .2, ey - r, ex + .05, ey - r * .95, ex, ey - r * .82)
    a.p(F('M%.3f %.3f L%.3f %.3f L%.3f %.3f L%.3f %.3f Z', ex + el * .98, ey + r * .4, ex + el + .3, ey + r * .3, ex + el + .3, ey - r * .24, ex + el * .98, ey - r * .34), '#5c6570')
    a.add('eng', a.path(nac), a.x(ex), a.y(ey + r), a.x(ex + el), a.y(ey - r), 1)
    a.p(F('M%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f L%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f Z', ex, ey + r * .82, ex + .04, ey + r, ex + .12, ey + r, ex + .2, ey + r * 1.0, ex + .2, ey - r * 1.0, ex + .12, ey - r, ex + .04, ey - r, ex, ey - r * .82), '#dfe5eb')
    a.line(nac, '#38303c4a', 1.2)
    a.line(F('M%.3f %.3f L%.3f %.3f M%.3f %.3f L%.3f %.3f', ex + el * .34, ey + r, ex + el * .34, ey - r, ex + el * .74, ey + r * .92, ex + el * .74, ey - r * .9), '#38101820')
    # Wing, swept back and up towards the near tip.
    y0, y1 = low + D * .1, low + D * .1 + rise; wl = winglet
    a.g(F('M%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f L%.3f %.3f L%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f Z', wx, y0, wx + .5, y0 + .16, wx + 1.4, y0 + .22, wx + 2.4, y0 + .3, wt - 1.15, y1 + .05, wt, y1, wt - 1.6, y1 - .24 if wl else y1 - .12, wx + wc + .5, y0 - .02, wx + wc, y0 - .1, wx + wc * .7, y0 - .24, wx + .5, y0 - .2, wx, y0), '#dbe1e8', '#5f6b78', y1, y0 - .2)
    a.line(F('M%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f L%.3f %.3f', wx, y0, wx + .5, y0 + .16, wx + 1.4, y0 + .22, wx + 2.4, y0 + .3, wt - 1.15, y1 + .05), '#ccffffff', 1.8)
    if wl: a.add('wl', a.path(F('M%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f L%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f Z', wt - 1.2, y1 + .04, wt - .7, y1 + .12, wt - .45, y1 + wl * .4, wt + wl * .12, y1 + wl, wt + wl * .12 + .3, y1 + wl, wt + .22, y1 + wl * .5, wt + .16, y1 + .1, wt, y1)))
    a.add('text').add('reg')
    return a.done(body, f, (0, end, low, top), (fx0 - .3, fx1, top), (tx0, ft), (ex + el * .52, ey, ew * .3), nf=(fx0 * .42 + fx1 * .58 + fh * .1, top + fh * .3, fh * .125, .2))


# ------------------------------------------------------------ propeller aircraft

def cessna(L=8.28, long=0, window=True, gear='nose', cowl=1.72):
    """172, 182, 206 and the like: high wing on a strut, fixed wheels."""
    a = Draw(L, 2.75, .05); e = L - 8.28; top = 2.27; t = L - 8.28
    body = ('M.32 1.62 C.36 1.72 .5 1.76 .7 1.78 L1.72 1.86 L2.42 2.24 Q2.5 2.28 2.65 2.28 L%.3f 2.28 C%.3f 2.26 %.3f 2.02 %.3f 1.95 L%.3f 1.68 L%.3f 1.62 L%.3f 1.36 L%.3f 1.3 C%.3f 1.05 %.3f .86 %.3f .84 L1.6 .82 C1.2 .82 .7 .9 .42 1.0 C.34 1.04 .32 1.2 .32 1.3 Z'
            % (3.9 + t, 4.3 + t, 4.7 + t, 5.1 + t, 7.3 + t, 8.0 + t, 7.95 + t, 7.4 + t, 6.0 + t, 5.0 + t, 4.0 + t))
    fin = 'M%.3f 1.9 C%.3f 1.95 %.3f 2.0 %.3f 2.1 L%.3f 2.66 Q%.3f 2.72 %.3f 2.72 L%.3f 2.72 Q%.3f 2.72 %.3f 2.64 L%.3f 1.3 L%.3f 1.5 Z' % tuple(v + t for v in (5.9, 6.4, 6.7, 6.95, 7.5, 7.56, 7.66, 8.14, 8.24, 8.22, 7.93, 6.4))
    a.add('fin').line('M%.3f 2.72 L%.3f 1.6' % (7.86 + t, 7.42 + t), '#38000000').add('body')
    a.glass('M1.84 1.88 L2.44 2.2 L2.62 2.2 L2.56 1.86 Z', 'M2.7 2.18 L3.52 2.18 L3.52 1.8 L2.66 1.82 Z', 'M3.62 2.18 L%.3f 2.16 L%.3f 1.86 L3.62 1.81 Z' % (4.2 + t, 4.5 + t))
    if window: a.glass('M%.3f 2.14 C%.3f 2.08 %.3f 2.0 %.3f 1.95 L%.3f 1.9 Z' % (4.34 + t, 4.5 + t, 4.7 + t, 4.92 + t, 4.6 + t))
    a.line('M2.62 1.84 L2.62 1.05 L3.4 1.0 L3.56 1.3 L3.56 1.8').line('M1.62 1.84 L1.66 .84')
    a.p('M.34 1.5 L.5 1.52 L.5 1.24 L.34 1.24 Z', '#27313c').add('text').add('reg')
    a.g('M%.3f 1.62 C%.3f 1.7 %.3f 1.7 %.3f 1.64 L%.3f 1.58 L%.3f 1.56 Z' % tuple(v + t for v in (6.75, 6.95, 7.3, 8.1, 8.1, 6.95)), '#ffffff', '#8b97a4', 1.7, 1.55)
    a.line('M2.75 .98 L2.98 2.26', '#dfe5eb', 7).line('M2.8 .98 L3.03 2.26', '#55000000', 1)
    a.g('M2.32 2.36 C2.36 2.5 2.6 2.54 2.9 2.54 C3.3 2.54 3.7 2.44 3.98 2.32 L3.98 2.28 C3.4 2.26 2.7 2.24 2.45 2.27 Q2.32 2.29 2.32 2.36 Z', '#ffffff', '#93a0ad', 2.54, 2.24)
    if gear == 'nose': a.wheel(1.28, .2, (1.2, .86), True).wheel(3.35, .22, (3.1, .88), True)
    else: a.wheel(1.75, .3, (2.05, .86)).circle(7.75 + t, 1.16, .1, TIRE)
    a.prop(.32, 1.45, .95, .16)
    return a.done(body, fin, (.3, 8.0 + t, .82, 2.28), (6.7 + t, 8.0 + t, 1.75), (7.5 + t, 2.72), (6.15 + t, 1.6, .24))

def caravan():
    a = Draw(11.5, 4.35, .05)
    body = 'M.45 2.42 C.6 2.56 1.0 2.62 1.5 2.66 L2.45 2.78 L3.05 3.28 Q3.15 3.36 3.35 3.36 L7.3 3.36 C8.4 3.32 9.6 3.0 10.9 2.78 L11.1 2.5 C10.2 2.2 8.8 1.7 7.4 1.48 L2.0 1.44 C1.3 1.46 .7 1.7 .5 1.95 C.44 2.05 .42 2.3 .45 2.42 Z'
    fin = 'M7.6 3.2 C8.6 3.22 9.1 3.26 9.35 3.5 L10.1 4.24 Q10.16 4.3 10.3 4.3 L11.2 4.3 Q11.34 4.3 11.34 4.2 L11.1 2.5 L9.2 2.7 Z'
    a.p('M2.6 1.5 C2.9 1.14 3.3 1.06 3.8 1.06 L6.6 1.08 C7.2 1.12 7.7 1.36 7.9 1.56 Z', '#cdd5dd')
    a.add('fin').line('M10.75 4.3 L10.4 2.8', '#38000000').add('body')
    a.glass('M2.62 2.8 L3.12 3.24 L3.36 3.24 L3.3 2.78 Z', 'M3.46 3.22 L4.2 3.22 L4.2 2.74 L3.42 2.76 Z')
    for i in range(6): x = 4.42 + i * .54; a.glass('M%.3f 3.1 L%.3f 3.1 L%.3f 2.72 L%.3f 2.72 Z' % (x, x + .34, x + .34, x))
    a.line('M3.38 2.74 L3.4 1.6 L4.24 1.6 L4.24 2.72').line('M6.3 3.2 L6.3 1.6 L7.5 1.62 L7.5 3.2')
    a.p('M1.0 1.66 L1.5 1.5 L1.62 1.6 L1.1 1.78 Z', '#5c6570').add('text').add('reg')
    a.g('M9.3 2.72 C9.6 2.86 10.2 2.86 11.0 2.8 L11.0 2.7 L9.6 2.64 Z', '#ffffff', '#8b97a4', 2.86, 2.64)
    a.line('M3.9 1.55 L4.3 3.34', '#dfe5eb', 8).line('M3.95 1.55 L4.35 3.34', '#55000000', 1)
    a.g('M3.4 3.46 C3.44 3.64 3.8 3.7 4.2 3.7 C4.7 3.7 5.2 3.56 5.5 3.42 L5.5 3.36 C4.8 3.34 3.9 3.32 3.55 3.35 Q3.4 3.38 3.4 3.46 Z', '#ffffff', '#93a0ad', 3.7, 3.32)
    a.wheel(1.7, .3, (1.75, 1.48)).wheel(5.25, .36, (4.8, 1.1)).prop(.45, 2.18, 1.32, .24)
    return a.done(body, fin, (.42, 11.1, 1.44, 3.36), (9.1, 11.1, 2.9), (10.1, 4.3), (8.7, 2.5, .34))

def cub(L=6.8):
    """Fabric taildraggers: Piper Cub, Super Cub, Citabria, Husky."""
    a = Draw(L, 2.25, .05)
    body = 'M.3 1.5 C.4 1.58 .6 1.6 .9 1.62 L1.35 1.66 L1.75 1.98 L3.0 2.0 C3.6 1.94 4.4 1.76 5.0 1.66 L6.3 1.46 L6.6 1.2 L6.3 1.12 L4.0 .84 L1.6 .72 C1.1 .74 .6 .84 .4 .98 C.3 1.05 .28 1.35 .3 1.5 Z'
    fin = 'M5.3 1.58 C5.5 1.62 5.62 1.7 5.72 1.86 C5.86 2.1 6.08 2.2 6.3 2.2 C6.6 2.2 6.76 2.0 6.77 1.75 C6.78 1.5 6.74 1.26 6.6 1.14 L6.2 1.14 Z'
    a.add('fin').line('M6.18 2.18 L6.2 1.2', '#38000000').add('body')
    a.glass('M1.44 1.68 L1.78 1.92 L1.94 1.93 L1.92 1.58 L1.46 1.58 Z', 'M2.02 1.93 L2.6 1.93 L2.6 1.5 L2.0 1.56 Z', 'M2.68 1.93 L3.1 1.92 L3.5 1.82 L3.3 1.5 L2.68 1.5 Z')
    a.line('M1.98 1.56 L2.0 .84 L2.62 .86 L2.64 1.5')
    for x in (.62, .88): a.g('M%.3f 1.42 L%.3f 1.42 L%.3f 1.18 L%.3f 1.18 Z' % (x, x + .17, x + .17, x), '#7d8893', '#39434d', 1.42, 1.18)
    a.add('reg').g('M5.55 1.42 C5.7 1.48 6.2 1.48 6.65 1.42 L6.65 1.36 L5.7 1.35 Z', '#ffffff', '#8b97a4', 1.48, 1.35)
    a.line('M1.95 .78 L2.0 1.96', '#dfe5eb', 5).line('M2.0 .78 L2.5 1.96', '#dfe5eb', 5)
    a.g('M1.5 2.06 C1.54 2.16 1.75 2.18 2.0 2.18 C2.4 2.18 2.8 2.1 3.05 2.02 L3.05 1.99 C2.5 1.97 1.8 1.97 1.6 1.99 Q1.5 2.01 1.5 2.06 Z', '#ffffff', '#93a0ad', 2.18, 1.97)
    a.wheel(1.35, .29, (1.7, .78)).circle(6.45, .98, .1, TIRE).prop(.3, 1.28, .92, .13)
    return a.done(body, fin, (.28, 6.6, .72, 2.0), (5.5, 6.6, 1.5), (5.9, 2.2), (4.75, 1.2, .26))

def lowwing(L=7.25, kind='piper'):
    """Cherokee and Archer (fixed wheels), Bonanza and Mooney (wheels up), Cirrus (wheel covers)."""
    k = L / 7.25; fixed = kind in ('piper', 'cirrus'); up = 0 if fixed else -.3
    a = Draw(L, 2.45 + up, .05); S = lambda d: moved(d, lambda v: v * k, lambda v: v + up)
    if kind == 'cirrus':
        body = 'M.3 1.4 C.45 1.55 .9 1.6 1.4 1.63 C1.9 1.8 2.4 2.0 2.9 2.02 C3.5 2.02 4.0 1.8 4.6 1.6 L6.7 1.36 L7.05 1.3 L7.05 1.14 C6.4 1.0 5.2 .8 4.4 .72 C3.4 .62 1.8 .6 1.1 .72 C.7 .8 .4 .95 .32 1.05 Z'
        glass = ['M1.52 1.62 C1.9 1.78 2.15 1.88 2.34 1.92 L2.3 1.58 Z', 'M2.44 1.93 C2.8 1.97 3.15 1.95 3.4 1.88 L3.42 1.54 L2.4 1.57 Z', 'M3.52 1.85 C3.85 1.76 4.1 1.66 4.28 1.6 L3.54 1.53 Z']
        fin = 'M5.3 1.45 C5.8 1.46 6.05 1.5 6.2 1.62 L6.62 2.3 Q6.66 2.38 6.76 2.38 L7.12 2.38 Q7.22 2.38 7.21 2.28 L7.05 1.14 L5.8 1.2 Z'; ft = 2.38
    elif kind == 'piper':
        body = 'M.3 1.42 C.4 1.5 .6 1.52 .9 1.53 L1.7 1.56 L2.3 1.92 Q2.5 2.0 2.8 2.0 L3.3 1.98 C3.8 1.92 4.3 1.68 4.8 1.56 L6.7 1.34 L6.95 1.28 L6.9 1.1 C6.2 1.0 5.0 .78 4.2 .7 L1.1 .7 C.7 .74 .4 .86 .32 1.0 Z'
        glass = ['M1.82 1.57 L2.32 1.87 L2.48 1.91 L2.46 1.56 Z', 'M2.56 1.92 L3.1 1.92 L3.12 1.53 L2.54 1.55 Z', 'M3.2 1.91 L3.42 1.87 C3.65 1.8 3.85 1.7 4.05 1.6 L3.95 1.52 L3.2 1.53 Z']
        fin = 'M5.2 1.5 C5.7 1.5 5.95 1.52 6.1 1.64 L6.5 2.18 Q6.55 2.25 6.65 2.25 L7.0 2.25 Q7.1 2.25 7.1 2.16 L6.93 1.1 L5.7 1.2 Z'; ft = 2.25
    elif kind == 'mooney':
        body = 'M.3 1.4 C.45 1.5 .8 1.55 1.3 1.57 C1.7 1.74 2.2 1.94 2.7 1.95 C3.3 1.94 3.9 1.72 4.5 1.56 L6.6 1.34 L6.9 1.26 L6.86 1.12 C6.0 1.0 5.0 .84 4.2 .76 L1.2 .72 C.7 .76 .4 .9 .32 1.04 Z'
        glass = ['M1.46 1.58 C1.8 1.73 2.05 1.83 2.28 1.87 L2.26 1.54 Z', 'M2.37 1.88 L3.02 1.86 L3.05 1.5 L2.35 1.53 Z', 'M3.12 1.84 C3.45 1.77 3.75 1.66 3.98 1.57 L3.14 1.49 Z']
        fin = 'M5.5 1.4 L6.24 1.42 L6.3 2.26 Q6.3 2.34 6.4 2.34 L6.72 2.34 Q6.8 2.34 6.83 2.27 L7.14 1.3 L6.86 1.12 L5.8 1.2 Z'; ft = 2.34
    else:  # Bonanza
        body = 'M.3 1.42 C.4 1.54 .7 1.58 1.0 1.6 L1.6 1.64 L2.2 1.96 Q2.4 2.04 2.7 2.04 L3.5 2.0 C4.0 1.94 4.5 1.76 5.0 1.62 L6.8 1.4 L7.0 1.3 L6.94 1.18 C6.2 1.04 5.2 .84 4.4 .74 L1.1 .74 C.7 .78 .4 .9 .32 1.04 Z'
        glass = ['M1.74 1.66 L2.24 1.92 L2.4 1.95 L2.38 1.62 Z', 'M2.48 1.96 L3.06 1.95 L3.08 1.59 L2.47 1.61 Z', 'M3.16 1.95 L3.56 1.91 L3.62 1.58 L3.16 1.59 Z', 'M3.68 1.89 C3.9 1.84 4.1 1.76 4.28 1.68 L4.2 1.58 L3.72 1.58 Z']
        fin = ('M5.35 1.5 C5.7 1.5 5.95 1.54 6.1 1.66 L6.5 2.24 Q6.55 2.32 6.65 2.32 L7.0 2.32 Q7.1 2.32 7.1 2.23 L6.96 1.18 L5.8 1.2 Z' if kind == 'bonanza' else
               'M5.5 1.42 L5.75 1.48 L6.45 2.12 Q6.5 2.16 6.6 2.16 L7.06 2.12 Q7.14 2.1 7.12 2.03 L6.96 1.3 L5.8 1.2 Z'); ft = 2.32 if kind == 'bonanza' else 2.16
    a.add('fin')
    if kind != 'vtail': a.line(S('M6.84 %.3f L6.55 1.4' % ft), '#38000000')
    else: a.line(S('M6.86 2.12 L6.5 1.36'), '#48000000')
    a.add('body').glass(*[S(d) for d in glass])
    a.line(S('M2.42 1.56 L2.44 .98 L3.2 .94 L3.3 1.5')).line(S('M1.45 1.56 L1.5 .72'))
    a.p(S('M.33 1.34 L.52 1.36 L.5 1.12 L.34 1.12 Z'), '#27313c').add('text').add('reg')
    if kind != 'vtail': a.g(S('M6.0 1.3 C6.2 1.37 6.5 1.38 7.1 1.32 L7.1 1.26 L6.2 1.23 Z'), '#ffffff', '#8b97a4', 1.38 + up, 1.23 + up)
    if fixed: a.wheel(1.2 * k, .19, (1.15 * k, .74), True).wheel(3.0 * k, .2, (2.95 * k, .8), True)
    a.g(S('M1.95 .82 C2.0 .94 2.3 1.0 2.7 1.02 C3.1 1.04 3.4 1.02 3.7 .96 L3.75 .92 C3.4 .8 2.9 .72 2.4 .72 Q2.0 .72 1.95 .82 Z'), '#ffffff', '#6d7986', 1.03 + up, .72 + up)
    a.line(S('M1.96 .84 C2.0 .94 2.3 1.0 2.7 1.02 C3.1 1.04 3.4 1.02 3.7 .96'), '#ccffffff', 1.6)
    a.prop(.3 * k, 1.24 + up, .94, .15)
    return a.done(S(body), S(fin), (.3 * k, 7.0 * k, .7 + up, 2.0 + up), (5.8 * k, 6.95 * k, 1.42 + up), (6.45 * k, ft + up), (5.05 * k, 1.12 + up, .23))

def twin():
    """Baron, Seneca, Cessna 310 and the like, wheels up."""
    a = Draw(9.1, 2.6)
    body = 'M0 .92 C.1 1.08 .6 1.2 1.2 1.28 L2.0 1.36 L2.7 1.74 Q2.9 1.82 3.2 1.82 L4.6 1.78 C5.4 1.68 6.2 1.48 7.0 1.38 L8.4 1.2 L8.7 1.1 L8.6 .94 C7.6 .8 6.2 .5 5.2 .38 L2.0 .36 C1.2 .4 .4 .62 .1 .78 C0 .84 0 .88 0 .92 Z'
    fin = 'M6.4 1.36 C7.0 1.36 7.4 1.42 7.65 1.6 L8.3 2.42 Q8.36 2.5 8.48 2.5 L8.95 2.5 Q9.06 2.5 9.05 2.4 L8.66 .96 L7.2 1.0 Z'
    a.add('fin').line('M8.72 2.5 L8.2 1.2', '#38000000').add('body')
    a.glass('M2.14 1.38 L2.74 1.68 L2.94 1.73 L2.9 1.36 Z', 'M3.04 1.74 L3.62 1.74 L3.62 1.34 L3.0 1.35 Z', 'M3.74 1.73 L4.34 1.71 L4.34 1.34 L3.74 1.34 Z', 'M4.46 1.7 C4.8 1.66 5.1 1.58 5.4 1.5 L5.3 1.36 L4.46 1.34 Z')
    a.line('M4.4 1.3 L4.4 .6 L5.3 .66 L5.34 1.32').add('text').add('reg')
    a.g('M7.5 1.12 C7.8 1.22 8.3 1.22 9.0 1.16 L9.0 1.08 L7.8 1.04 Z', '#ffffff', '#8b97a4', 1.22, 1.04)
    a.g('M2.3 .56 C2.4 .72 2.8 .78 3.3 .8 C3.8 .82 4.2 .8 4.6 .72 C4.2 .52 3.5 .42 2.9 .42 Q2.4 .44 2.3 .56 Z', '#ffffff', '#6d7986', .82, .42)
    a.add('eng', a.path('M1.62 .92 C1.68 1.06 1.9 1.12 2.3 1.13 C3.0 1.12 3.7 .98 4.4 .72 C3.8 .58 3.0 .5 2.3 .5 C1.9 .52 1.66 .6 1.62 .72 Z'), a.x(1.62), a.y(1.13), a.x(4.4), a.y(.5), 1)
    a.p('M1.64 .8 L1.8 .82 L1.8 .64 L1.66 .66 Z', '#27313c').line('M2.5 1.13 L2.52 .5', '#40101820').line('M1.62 .92 C1.68 1.06 1.9 1.12 2.3 1.13 C3.0 1.12 3.7 .98 4.4 .72 C3.8 .58 3.0 .5 2.3 .5', '#50303c4a', 1.4).prop(1.62, .84, .98, .13)
    return a.done(body, fin, (0, 8.7, .36, 1.82), (7.4, 8.66, 1.36), (8.25, 2.5), (6.3, .98, .26))

def single_turbine(L=14.4, tee=True):
    """PC-12 (T-tail, cargo door) and the TBM and Malibu family."""
    k = L / 14.4; a = Draw(L, 3.95 * (k if tee else k * 1.0), .05); S = lambda d: moved(d, lambda v: v * k, lambda v: v * k)
    body = 'M.55 1.62 C.9 1.78 1.6 1.86 2.3 1.9 L3.0 2.0 L3.8 2.44 Q4.0 2.52 4.3 2.52 L9.0 2.5 C10.2 2.44 11.4 2.2 12.4 2.02 L13.2 1.9 L13.3 1.7 C12.0 1.4 10.2 .8 8.8 .58 L2.6 .54 C1.6 .6 .9 .84 .62 1.06 C.52 1.16 .5 1.5 .55 1.62 Z'
    if tee: fin = 'M8.8 2.46 C10.0 2.46 10.8 2.52 11.2 2.76 L12.24 3.66 C12.36 3.8 12.5 3.86 12.76 3.86 L13.9 3.78 L13.94 3.62 L13.6 3.56 L13.3 1.7 L11.0 1.9 Z'
    else: fin = 'M9.4 2.4 C10.6 2.4 11.4 2.5 11.7 2.72 L12.7 3.76 Q12.8 3.86 12.96 3.86 L13.7 3.86 Q13.88 3.86 13.86 3.7 L13.3 1.7 L11.0 1.9 Z'
    a.add('fin').line(S('M13.2 %.2f L12.6 1.95' % (3.56 if tee else 3.86)), '#38000000').add('body')
    a.glass(S('M3.16 2.02 L3.84 2.38 L4.08 2.41 L4.0 1.98 Z'), S('M4.18 2.41 L4.7 2.4 L4.78 1.96 L4.1 1.98 Z'))
    for i in range(9 if tee else 4): x = (5.55 if tee else 5.3) + i * (.52 if tee else .8); w = .3 if tee else .5; a.glass(S('M%.3f 2.2 L%.3f 2.2 L%.3f 1.8 L%.3f 1.8 Z' % (x, x + w, x + w, x)))
    a.line(S('M4.86 2.3 L4.86 .9 L5.44 .9 L5.44 2.3 Z') if tee else S('M7.7 2.36 L7.7 .9 L8.7 .92 L8.7 2.36 Z'))
    if tee: a.line(S('M8.52 2.36 L8.52 .86 L10.0 1.0 L10.0 2.34 Z'))
    a.g(S('M1.3 1.2 C1.5 1.3 1.9 1.3 2.2 1.2 L2.1 1.02 L1.4 1.04 Z'), '#8a95a1', '#3b444e', 1.3 * k, 1.0 * k).p(S('M.62 1.0 L1.1 .82 L1.16 .98 L.62 1.18 Z'), '#27313c').add('text').add('reg')
    if tee: a.g(S('M12.3 3.74 C12.6 3.86 13.2 3.88 14.3 3.84 L14.3 3.78 L12.9 3.64 Z'), '#ffffff', '#8b97a4', 3.88 * k, 3.64 * k)
    else: a.g(S('M11.8 1.98 C12.2 2.1 12.9 2.12 14.1 2.04 L14.1 1.94 L12.4 1.88 Z'), '#ffffff', '#8b97a4', 2.12 * k, 1.88 * k)
    a.g(S('M4.9 .78 C5.0 .98 5.6 1.06 6.3 1.08 C7.0 1.08 7.6 1.02 8.1 .9 C7.4 .68 6.4 .56 5.7 .56 Q5.0 .58 4.9 .78 Z'), '#ffffff', '#6d7986', 1.08 * k, .56 * k)
    a.line(S('M4.92 .8 C5.0 .98 5.6 1.06 6.3 1.08 C7.0 1.08 7.6 1.02 8.1 .9'), '#ccffffff', 1.6).prop(.55 * k, 1.36 * k, 1.3 if tee else 1.15, .3 * k)
    return a.done(S(body), S(fin), (.5 * k, 13.3 * k, .54 * k, 2.52 * k), (11.0 * k, 13.3 * k, 2.2 * k), (12.3 * k, 3.86 * k), (10.9 * k, 1.62 * k, .36 * k))

def pilatus():
    """PC-12, from a photo of NASA's N606NA."""
    a = Trace(190, 1254, 448, 684)
    body = 'M226 568 C250 563 280 561 310 560 L376 556 L436 524 Q446 519 470 519 L640 526 C720 532 830 544 900 552 L1000 572 L1070 588 L1165 578 L1140 636 L1050 640 C1000 645 940 654 900 660 C860 668 820 677 780 678 C730 679 690 674 650 668 L500 655 L340 646 C310 642 290 636 272 628 L238 610 Q226 604 226 590 Z'
    fin_ = 'M872 549 C920 541 990 538 1040 531 C1060 528 1068 516 1074 504 L1092 468 L1218 470 L1165 578 L1140 636 L1080 640 L1056 588 Z'
    a.add('fin').line('M1182 472 L1096 604 L1080 636', '#40000000').add('body')
    a.glass('M381 556 L398 545 L402 562 L386 563 Z', 'M401 543 L424 536 L438 536 L440 562 Q424 568 406 566 Z')
    a.round_windows(510, 56.5, 5, 571, 21, 30).line('M548 548 Q548 543 554 543 L590 545 Q596 546 595 552 L588 594 Q587 600 581 600 L556 598 Q550 598 550 592 Z').line('M795 548 L795 640 L892 636 L892 556', '#38303c4a')
    a.p('M246 584 C256 578 270 578 280 586 C270 592 256 592 246 584 Z M278 602 C284 598 300 598 318 600 L318 622 C300 624 282 616 278 602 Z', '#27313c').add('text').add('reg')
    a.p('M850 656 L1000 655 L1020 640 L930 648 Z', '#c3cbd3')
    a.g('M1074 459 Q1080 452 1096 451 L1180 453 L1254 466 L1210 475 L1110 474 Q1080 468 1074 459 Z', '#ffffff', '#8b97a4', 451, 475)
    a.wing('M424 652 C434 636 470 628 520 624 L650 612 C672 606 676 590 682 574 L692 574 C692 594 690 612 676 622 C650 640 600 656 540 664 C500 668 430 664 424 652 Z', 'M424 652 C434 636 470 628 520 624 L650 612 C672 606 676 590 682 574', 610, 664)
    a.prop(226, 580, 88, 28)
    return a.done(body, fin_, (226, 1160, 519, 680), (1056, 1160, 590), (1092, 468), (850, 604, 26))

def king(more=0, small=False):
    """King Air 200, from a photo of NASA's N7NA. more: how much longer the cabin of a 350 is. small: the 90 and 100, with a plain tail and fewer windows."""
    a = Trace(0, 1242 + more if not small else 1200 + more, 126 if not small else 96, 505)
    S = lambda d: moved(d, lambda v: v + (more if v > 610 else 0), lambda v: v)
    body = S('M2 396 C20 374 70 354 150 342 C220 334 290 332 326 331 L352 304 Q360 296 376 296 L720 298 C830 302 940 318 1010 329 L1104 347 L1060 366 L1022 398 L900 409 C840 420 780 446 700 452 L250 452 C160 450 60 432 14 410 Q-2 403 2 396 Z')
    if small: fin_ = S('M720 302 C800 296 860 286 910 268 L1040 104 Q1048 96 1060 96 L1138 98 Q1146 100 1144 110 L1104 347 L1050 380 L960 330 Z')
    else: fin_ = S('M700 303 C780 293 870 284 952 272 L1058 148 L1196 150 L1104 347 L1040 372 L980 332 Z')
    a.add('fin').line(S('M1132 152 L1016 330') if not small else S('M1092 98 L1024 330'), '#40000000').line(S('M1016 332 L996 396'), '#40000000').add('body')
    a.glass('M330 334 L356 306 L360 334 Z', 'M364 336 L366 312 Q376 306 388 312 L390 332 Q380 338 364 336 Z')
    n = 4 if small else 5
    a.round_windows(454, 37, n, 328, 27, 31)
    if more: a.round_windows(454 + 37 * n, 37, round(more / 37), 328, 27, 31)
    a.round_windows(742 + more, 40, 1, 334, 30, 25).line(S('M654 306 Q656 302 662 302 L710 304 Q716 304 715 310 L693 426 Q692 432 686 432 L634 430 Q627 430 628 422 Z'), '#803a4757', 2.2)
    a.p(S('M830 404 L1000 384 L960 400 L836 414 Z'), '#c3cbd3').add('text').add('reg')
    if small: a.g(S('M960 338 Q966 328 990 326 L1180 318 L1200 322 L1130 340 L1000 346 Q966 346 960 338 Z'), '#ffffff', '#8b97a4', 318, 346)
    else: a.g(S('M1032 139 Q1040 131 1060 130 L1180 127 L1240 132 L1200 146 L1070 151 Q1040 148 1032 139 Z'), '#ffffff', '#8b97a4', 127, 151)
    a.wing('M400 440 C410 420 450 410 520 406 L640 392 L652 396 L640 408 C600 430 560 446 500 456 C450 460 404 452 400 440 Z', 'M400 440 C410 420 450 410 520 406 L640 392', 392, 458)
    d = 'M252 366 C264 352 300 346 340 346 C440 346 540 366 640 398 C560 424 480 438 390 438 C320 438 262 428 254 412 Z'
    a.add('eng', a.path(d), a.x(252), a.y(346), a.x(640), a.y(438), 1)
    a.p('M262 408 C274 398 296 398 306 404 L304 424 C286 424 268 418 262 408 Z', '#27313c').g('M310 366 L352 362 Q362 364 360 374 L316 384 Z', '#9aa4ae', '#3b444e', 362, 384).line('M392 347 L394 438', '#40101820').line(d, '#50303c4a', 1.4).prop(252, 388, 118, 22)
    return a.done(body, fin_, (0, 1104 + more, 296, 452), (980 + more, 1104 + more, 336), ((1058 if not small else 1040) + more, 148 if not small else 96), (840 + more, 374, 24))

# ------------------------------------------------------------ helicopters

def blades(a, x, y, back, front):
    a.p('M%.3f %.3f L%.3f %.3f L%.3f %.3f L%.3f %.3f L%.3f %.3f Z' % (front, y - .06, x, y + .05, back, y - .06, back, y - .1, x, y - .02), '#d0cfd8e1')
    return a.p('M%.3f %.3f L%.3f %.3f L%.3f %.3f L%.3f %.3f Z' % (x - .22, y + .08, x + .22, y + .08, x + .16, y - .1, x - .16, y - .1), '#5c6773')

def tailrotor(a, x, y, r): return a.circle(x, y, r, '#40d5dde6').line('M%.3f %.3f L%.3f %.3f' % (x - r * .34, y + r * .94, x + r * .34, y - r * .94), '#c8d1da', 5).circle(x, y, r * .12, '#7a8592')

def skids(a, x0, x1, legs, top, y=.08):
    for u, v in legs: a.line('M%.3f %.3f L%.3f %.3f' % (u, top, v, y), '#8a95a2', 6)
    return a.line('M%.3f %.3f Q%.3f %.3f %.3f %.3f L%.3f %.3f' % (x0 - .22, y + .2, x0 - .12, y, x0 + .1, y, x1, y), '#8a95a2', 7)

def robinson():
    a = Draw(9.1, 3.3, 2.2)
    body = 'M.05 1.3 C.1 1.7 .7 2.18 1.3 2.24 L2.6 2.24 C3.0 2.2 3.4 1.9 3.8 1.66 L6.6 1.6 L6.6 1.42 L3.7 1.26 C3.4 .9 3.0 .66 2.6 .6 L1.0 .58 C.5 .64 .02 .96 .05 1.3 Z'
    fin = 'M6.1 1.5 L6.55 2.16 L6.85 2.16 L6.66 1.5 L6.8 .86 L6.5 .86 Z'
    a.p('M1.75 2.2 L1.95 2.98 L2.2 2.98 L2.7 2.2 Z', '#dfe5eb')
    a.add('fin').add('body').glass('M.18 1.42 C.4 1.76 .8 2.06 1.2 2.13 L1.16 1.22 C.8 1.18 .3 1.2 .18 1.42 Z', 'M1.28 2.14 L1.94 2.14 L1.98 1.24 L1.24 1.24 Z', 'M2.06 2.14 L2.6 2.12 C2.8 2.0 2.95 1.8 3.02 1.6 L2.9 1.24 L2.08 1.24 Z')
    a.line('M1.22 2.14 L1.2 .7 M2.02 2.14 L2.02 .66 M2.96 1.24 L2.9 .8').p('M2.9 1.2 L3.5 1.28 L3.5 1.06 L3.0 .8 Z', '#4a5561').add('text').add('reg')
    skids(a, .5, 3.2, [(1.1, .95), (2.6, 2.75)], .62); tailrotor(a, 6.62, 1.52, .74); blades(a, 2.07, 3.1, 6.9, -2.15)
    return a.done(body, fin, (0, 6.6, .58, 2.24), (6.1, 6.7, 1.5), (6.55, 2.16), (4.9, 1.45, .16))

def bell(L=9.6):
    """Bell 206 and 407, and with a longer tail the Airbus H125."""
    a = Draw(L + .3, 3.35, .9); t = L - 9.6
    body = 'M.02 1.2 C.1 1.5 .6 1.78 1.0 2.0 C1.4 2.26 1.66 2.34 1.9 2.36 C2.1 2.7 2.4 2.82 2.8 2.84 L4.0 2.8 C4.5 2.72 4.75 2.3 5.1 1.93 L%.3f 1.76 L%.3f 1.56 L5.0 1.4 C4.6 1.0 4.0 .72 3.5 .66 L1.2 .62 C.6 .66 0 .9 .02 1.2 Z' % (9.0 + t, 9.0 + t)
    fin = 'M%.3f 1.7 L%.3f 2.56 L%.3f 2.56 L%.3f 1.66 L%.3f .8 L%.3f .8 Z' % tuple(v + t for v in (8.2, 8.95, 9.35, 8.95, 9.15, 8.85))
    a.p('M2.55 2.8 L2.62 3.1 L2.86 3.1 L2.95 2.8 Z', '#5c6773').add('fin').add('body').p('M4.0 2.62 L4.5 2.7 L4.56 2.54 L4.1 2.46 Z', '#4a5561').line('M1.95 2.37 L3.6 2.36 C4.0 2.3 4.4 2.0 4.9 1.94', '#803a4757').glass('M.2 1.3 C.5 1.6 1.0 1.92 1.36 2.14 L1.42 1.36 C1.0 1.2 .4 1.16 .2 1.3 Z', 'M1.5 2.18 C1.7 2.24 1.9 2.26 2.1 2.26 L2.12 1.46 L1.5 1.44 Z', 'M2.26 2.24 L2.96 2.24 L2.96 1.5 L2.26 1.48 Z', 'M3.08 2.24 L3.6 2.22 C3.75 2.1 3.85 1.9 3.9 1.7 L3.8 1.5 L3.08 1.5 Z')
    a.line('M1.45 2.16 L1.45 .72 M2.18 2.26 L2.2 .7 M3.02 2.26 L3.02 .72 M3.9 1.6 L3.8 .82').g('M%.3f 1.72 C%.3f 1.8 %.3f 1.8 %.3f 1.74 L%.3f 1.66 L%.3f 1.64 Z' % tuple(v + t for v in (6.9, 7.1, 7.5, 7.7, 7.7, 7.0)), '#ffffff', '#8b97a4', 1.8, 1.64).add('text').add('reg')
    skids(a, .8, 3.9, [(1.5, 1.35), (3.3, 3.45)], .66); tailrotor(a, 9.0 + t, 1.72, .82); blades(a, 2.74, 3.16, 7.8, -.85)
    return a.done(body, fin, (0, 9.0 + t, .62, 2.36), (8.3 + t, 9.0 + t, 1.7), (8.95 + t, 2.56), (6.0, 1.5, .2))

def twin_helicopter(L=10.2, fenestron=True):
    """EC135 and EC145 with their shrouded tail rotor; also stands in for other twins."""
    a = Draw(L + (.1 if fenestron else -1.3), 3.5 if fenestron else 3.95, .5)
    body = 'M.02 1.3 C.1 1.6 .6 1.96 1.0 2.16 C1.4 2.4 1.55 2.44 1.7 2.45 C1.9 2.8 2.3 2.94 2.8 2.96 L4.4 2.92 C5.2 2.84 5.7 2.5 6.0 2.18 L9.0 1.94 L9.0 1.6 L6.0 1.72 C5.4 1.5 5.0 1.0 4.6 .76 L1.2 .66 C.6 .7 0 .96 .02 1.3 Z'
    fin = 'M7.9 1.96 L8.6 2.3 L9.35 3.2 L9.8 3.2 L9.72 2.2 C10.1 1.9 10.1 1.2 9.6 1.0 L9.2 .72 L8.9 1.1 L8.5 1.6 Z'
    a.p('M2.75 2.94 L2.82 3.24 L3.1 3.24 L3.2 2.94 Z', '#5c6773').add('fin').add('body').p('M4.5 2.78 L5.1 2.8 L5.2 2.58 L4.6 2.54 Z', '#4a5561').line('M1.75 2.46 L4.4 2.46 C5.0 2.4 5.4 2.26 5.9 2.2', '#803a4757').glass('M.22 1.42 C.5 1.74 1.0 2.06 1.36 2.26 L1.5 1.2 C1.1 1.08 .4 1.14 .22 1.42 Z', 'M1.56 2.32 C1.75 2.36 1.95 2.37 2.2 2.37 L2.24 1.4 L1.62 1.36 Z', 'M2.38 2.36 L3.2 2.36 L3.2 1.5 L2.38 1.5 Z', 'M3.34 2.36 L4.2 2.34 L4.4 1.9 L4.2 1.5 L3.34 1.5 Z')
    a.line('M2.3 2.38 L2.32 .76 M3.27 2.38 L3.27 .78 M4.5 2.0 L4.4 .9').add('text').add('reg')
    if fenestron: a.circle(9.36, 1.58, .5, '#1f2933').circle(9.36, 1.58, .13, '#aab4bf').line('M9.36 2.06 L9.36 1.1 M8.88 1.58 L9.84 1.58 M9.02 1.92 L9.7 1.24 M9.02 1.24 L9.7 1.92', '#7a8592', 2)
    else: tailrotor(a, 9.5, 2.95, .9)
    skids(a, .8, 4.3, [(1.6, 1.45), (3.7, 3.85)], .74); blades(a, 2.96, 3.3, 8.0, -.45)
    return a.done(body, fin, (0, 9.6, .66, 2.46), (8.3, 9.2, 1.95), (9.35, 3.2), (6.9, 1.78, .22))

H135 = (-18, 1092, 178, 536)
def h135():
    """The H135, from a photo of NASA's N442NA."""
    a = Trace(-62, 1338, 58, 640)
    body = 'M-18 408 C-10 385 20 352 60 325 C100 300 150 284 200 270 L300 238 L350 220 C370 206 385 188 420 183 C470 177 530 178 562 180 L590 222 L690 248 C730 254 770 270 792 289 L1090 306 L1092 352 L810 368 C770 372 730 395 700 422 L620 500 Q600 526 570 530 C480 538 340 536 230 526 C160 518 100 490 60 456 L6 436 Q-20 424 -18 408 Z'
    fin_ = 'M1074 305 C1110 280 1138 244 1154 216 L1236 66 Q1240 58 1250 58 L1326 66 Q1336 68 1333 78 L1286 224 C1306 250 1332 290 1333 318 C1332 352 1310 385 1280 405 C1256 422 1216 430 1184 418 C1150 404 1120 384 1088 353 Z'
    a.p('M402 136 C410 116 430 112 452 112 C478 112 496 118 504 134 L500 142 L406 142 Z', '#e4e9ee').p('M408 140 L498 140 L490 162 L468 168 L468 184 L436 184 L436 168 L414 160 Z', '#4a5561')
    a.p('M-62 172 L420 142 L420 152 L-62 176 Z M484 142 L1190 178 L1190 183 L484 152 Z', '#c4cdd5').p('M676 151 L752 155 L752 163 L676 160 Z M888 161 L968 165 L968 172 L888 170 Z', '#e08a2c')
    a.add('fin').line('M1168 216 L1284 224', '#30000000', 1.4).add('body')
    a.glass('M26 398 C40 350 110 306 180 290 L262 280 L284 286 C240 300 212 330 188 366 C168 398 150 430 118 434 C80 436 40 432 28 420 Z', 'M176 420 C190 380 216 340 252 322 L302 316 L302 410 Z', 'M322 316 L426 316 Q434 317 434 326 L432 400 L326 410 L318 406 Z', 'M478 326 L536 332 L510 396 L476 394 Z', 'M22 446 L132 442 L104 488 C74 484 44 466 22 446 Z')
    a.line('M190 384 L302 372 M214 350 L302 344', '#dfe5ea', 3).line('M312 308 L308 492 L440 494 M446 312 L440 494 M446 428 L588 430', '#60303c4a', 1.6).line('M190 292 C240 268 300 262 350 236 M584 222 L600 330 L700 372', '#30303c4a', 1.4)
    a.p('M606 238 L652 244 L656 346 L612 326 Z', '#4c4440').p('M714 262 C740 260 764 276 772 298 L760 304 C736 304 716 290 714 262 Z', '#3a3f46').circle(719, 341, 16, '#8a95a0').circle(752, 341, 14, '#8a95a0').add('text').add('reg')
    a.circle(1210, 320, 66, '#1f2933').line('M1210 256 L1210 384 M1146 320 L1274 320 M1165 275 L1255 365 M1165 365 L1255 275 M1186 260 L1234 380 M1186 380 L1234 260', '#c3ccd4', 2.4).circle(1210, 320, 17, '#e4e9ee')
    a.g('M1004 342 Q1012 336 1040 338 L1180 352 L1180 358 L1060 358 Q1016 354 1004 342 Z M1028 356 L1054 358 L1062 402 L1042 402 Z', '#ffffff', '#9aa5b0', 336, 402)
    a.line('M262 530 L268 622 M546 530 L560 614', '#7c8792', 8).line('M196 616 Q204 628 226 628 L644 614', '#7c8792', 9).line('M214 536 L586 536', '#7c8792', 6)
    return a.done(body, fin_, H135, (1082, 1290, 305), (1240, 58), (912, 339, 33), (1238, 160, 24, 0))

# ------------------------------------------------------------ the G280, traced

def level(x, y):
    """A point of a side photo of N565AB (1920 wide), with the lens's slant taken out: roof at 440, belly at 665."""
    roof, belly = 468.8 - .04 * x, 656 + .0123 * x; k = 225 / (belly - roof)
    return x, 440 + (y - roof) * k
def traced(d):
    """A path in photo points, turned into the 1000 units."""
    o, have = [], []
    for w in d.split():
        if w[0].isalpha(): o.append(w[0]); w = w[1:]
        if not w: continue
        have.append(float(w))
        if len(have) == 2: x, y = level(*have); o.append('%.1f %.1f' % (12 + (x - 12) * .523, 8 + (y - 158) * .523)); have = []
    return ' '.join(o)
def g280():
    s = []; T = traced; at = lambda x, y: [float(v) for v in T('M%s %s' % (x, y)).split()[1:]]
    p = lambda d, c: s.append(['p', T(d), c]); l = lambda d, c=EDGE, w=1.3: s.append(['s', T(d), c, w])
    g = lambda d, a, b, y0, y1, x: s.append(['g', T(d), a, b, at(x, y0)[1], at(x, y1)[1]])
    body = T('M12 632 C24 606 64 582 110 562 C135 552 156 544 175 535 L246 490 C278 472 316 462 372 454 L700 440.8 L1100 424.8 L1400 416 C1480 418 1560 426 1630 430 Q1643 434 1644 446 L1644 474 Q1640 482 1628 486 C1580 502 1500 526 1440 545 C1360 570 1280 592 1200 616 C1130 640 1080 660 1000 667 L700 664 L320 660 C250 660 180 661 130 659 C70 656 22 650 12 632 Z')
    fin = T('M1240 440 L1301 417 L1299 397 L1312 391 L1360 383 Q1382 378 1396 358 L1526 172 C1538 152 1552 141 1582 140 L1640 141 C1700 146 1756 154 1804 166 L1813 178 L1800 191 L1742 210 L1706 222 L1634 402 L1636 445 L1400 450 Z')
    s.append(['fin']); l('M1622 241 L1700 241 M1622 241 L1610 262 L1528 408 L1552 428', '#48303c4a', 1.1); s.append(['reg']); s.append(['body'])
    # Where the wing's fairing swells out of the belly.
    p('M452 640 C560 620 660 590 760 582 C900 576 1040 580 1160 584 C1240 588 1260 596 1200 616 C1130 640 1080 660 1000 667 L700 664 L452 662 Z', '#0c101820')
    l('M452 642 C560 622 660 592 760 584', '#22101820', 1.4)
    l('M364 492 Q364 480 376 480 L436 479 Q447 479 447 490 L450 634 Q450 643 440 644 L380 648 Q371 648 371 638 Z', '#50584a38', 1.5)
    for x, y in ((489, 528), (557, 525), (625, 522), (692, 519), (759, 516), (826, 512.5), (892, 509), (958, 506), (1023, 503)):
        a, b, k = 13.5, 16.5, .552; d = ' '.join(str(round(v, 1)) for v in (x - a, y, x - a, y - b * k, x - a * k, y - b, x, y - b, x + a * k, y - b, x + a, y - b * k, x + a, y, x + a, y + b * k, x + a * k, y + b, x, y + b, x - a * k, y + b, x - a, y + b * k, x - a, y))
        d = d.split(); d = 'M%s %s ' % tuple(d[:2]) + ' '.join('C' + ' '.join(d[2 + 6 * i:8 + 6 * i]) for i in range(4)) + ' Z'
        p(d, '#4a545e'); l(d, '#88283038', 1.2); p('M%s %s L%s %s L%s %s L%s %s Z' % (x - 9, y + 2, x - 4, y - 11, x + 3, y - 12, x - 4, y + 7), '#30ffffff')
    p('M168 541 L240 489 L344 486 L346 531 L300 533 Z', '#c4ccd4')
    for d in ('M178 536 Q206 508 242 496 L273 494 L247 530 Z', 'M269 528 L292 494 L334 492 L338 524 Z'): p(d, GLASS)
    p('M196 530 L238 502 L252 500 L226 531 Z', '#38a9c0cc'); p('M286 526 L304 497 L318 496 L302 525 Z', '#30a9c0cc')
    # Tailplane, on the fin's housing.
    p('M1562 196 C1580 204 1680 198 1740 182 L1700 200 L1600 208 Z', '#1a101820')
    g('M1556 189 C1570 182 1640 172 1716 160 C1770 152 1830 147 1868 146 L1868 148 C1830 158 1770 170 1716 180 C1650 192 1580 198 1556 189 Z', '#ffffff', '#98a3ae', 160, 196, 1650)
    # Engine.
    nac = T('M1174 452 C1175 436 1181 428 1192 426 C1240 419 1320 419 1400 424 C1450 428 1490 436 1503 448 L1508 488 C1480 512 1430 530 1370 540 C1310 547 1240 545 1200 538 C1184 532 1175 516 1174 500 Z')
    x0, y0 = at(1174, 420); x1, y1 = at(1508, 545)
    p('M1500 452 L1514 458 L1516 482 L1504 488 Z', '#6a737c')
    s.append(['eng', nac, x0, y0, x1, y1, 1]); s.append(['s', nac, '#40303c4a', 1.2])
    p('M1174 452 C1175 436 1181 428 1192 431 C1197 450 1197 512 1192 529 C1181 528 1174 512 1174 500 Z', '#c9d1d8'); p('M1176 456 C1177 444 1181 437 1186 438 C1190 456 1190 508 1187 520 C1181 520 1177 508 1176 498 Z', '#2b3138')
    l('M1236 422 L1236 543 M1405 425 L1405 534', '#28101820', 1.1)
    # Wing, polished in front, and its winglet.
    g('M735 632 C733 618 744 609 768 609 C800 610 1000 607 1180 598 L1306 590 L1312 602 C1260 612 1200 630 1130 640 C1080 648 1020 652 960 654 C880 656 800 652 760 650 C742 648 736 642 735 632 Z', '#eef2f5', '#59636e', 594, 652, 1000)
    g('M735 632 C733 618 744 609 768 609 C800 610 1000 607 1180 598 L1306 590 L1307 594 L1180 604 C1000 616 860 624 790 628 C772 630 764 640 760 650 C742 648 736 642 735 632 Z', '#ffffff', '#8b96a1', 606, 640, 760)
    s.append(['wl', T('M1298 598 C1330 588 1358 566 1384 540 L1440 482 L1463 479 C1448 512 1428 556 1408 586 L1312 602 Z')])
    l('M1298 598 C1330 588 1358 566 1384 540 L1440 482 L1463 479 C1448 512 1428 556 1408 586 L1312 602', '#70404c58', 1.2)
    x, y = at(1492, 353); r = at(1632, 430)
    return dict(h=276, body=body, fin=fin, steps=s, b=[12, 8 + 282 * .523, 1631 * .523, 225 * .523], f=[*at(1330, 430), *at(1632, 430), *at(1526, 160)], c=[*at(1550, 285), 145], r=[r[0], r[1], 117.7], t=[330, 200, 60, 600], n=[*at(1340, 484), 20], nf=[x, y, 22, .22])

# ------------------------------------------------------------ traced from photos and drawings

class Trace(Draw):
    """For copying a picture: every point is where it is in that picture, so y grows downwards. x0 x1: nose and tail. top bottom: all there is to see."""
    def __init__(self, x0, x1, top, bottom):
        self.s = 976 / (x1 - x0); self.x0, self.top = x0, top; self.h = round(14 + (bottom - top) * self.s); self.steps = []
    def x(self, v): return 12 + (v - self.x0) * self.s
    def y(self, v): return 7 + (v - self.top) * self.s
    def shaded(self, d, c1, c2, y0, y1): return self.g(d, c1, c2, y0, y1)
    def wing(self, d, edge, y0, y1): return self.g(d, '#e6ebf0', '#5f6b78', y0, y1).line(edge, '#ccffffff', 1.6)
    def tailplane(self, d, y0, y1): return self.g(d, '#ffffff', '#8b97a4', y0, y1)
    def winglet(self, d): return self.add('wl', self.path(d)).line(d, '#50404c58', 1.1)
    def jet_engine(self, d, x0, y0, x1, y1, lip, panels=()):
        """lip: how wide the bare metal ring in front is."""
        m = (y0 + y1) / 2; r = (y1 - y0) / 2; f = '%.2f '.__mod__
        self.p('M' + f(x1 - lip) + f(m - r * .42) + 'L' + f(x1 + lip * .7) + f(m - r * .3) + 'L' + f(x1 + lip * .7) + f(m + r * .3) + 'L' + f(x1 - lip) + f(m + r * .42) + 'Z', '#5c6570')
        self.add('eng', self.path(d), self.x(x0), self.y(y0), self.x(x1), self.y(y1), 1)
        k = lambda v, q, e=1: f(x0 + lip * v) + f(m + r * q * e)
        self.p('M' + k(0, -.6) + 'C' + k(.1, -.85) + k(.4, -.93) + k(1, -.95) + 'L' + k(1, .95) + 'C' + k(.4, .93) + k(.1, .85) + k(0, .6) + 'Z', '#d3dae1')
        self.p('M' + k(.05, -.55) + 'C' + k(.2, -.8) + k(.4, -.82) + k(.5, -.8) + 'C' + k(.75, -.4) + k(.75, .4) + k(.5, .8) + 'C' + k(.4, .82) + k(.2, .8) + k(.05, .55) + 'Z', '#27313c')
        self.line(d, '#40303c4a', 1.2)
        for v in panels: self.line('M' + f(v) + f(y0 + r * .06) + 'L' + f(v) + f(y1 - r * .06), '#30101820', 1.1)
        return self
    def round_windows(self, first, step, n, y, wide, high):
        """first: the middle of the first one."""
        w, h = wide / 2, high / 2; f = '%.2f '.__mod__
        for i in range(n):
            x = first + i * step
            self.p('M' + f(x) + f(y - h) + 'C' + f(x + w * 1.1) + f(y - h) + f(x + w * 1.1) + f(y + h) + f(x) + f(y + h) + 'C' + f(x - w * 1.1) + f(y + h) + f(x - w * 1.1) + f(y - h) + f(x) + f(y - h) + 'Z', '#24303d')
        return self
    def done(self, body, fin, box, foot, tip, reg, nf=None):
        """box: x0 x1 and top and bottom of the body's sides. foot: the fin's front x, back x and y. tip: front x and y. reg, nf: as in Draw."""
        X, Y, s = self.x, self.y, self.s; x0, x1, y0, y1 = box; d = (y1 - y0) * s
        more = dict(nf=[X(nf[0]), Y(nf[1]), nf[2] * s, nf[3]]) if nf else {}
        return dict(more, h=self.h, body=self.path(body), fin=self.path(fin), steps=self.steps, b=[X(x0), Y(y0), X(x1) - X(x0), d], f=[X(foot[0]), Y(foot[2]), X(foot[1]), Y(foot[2]), X(tip[0]), Y(tip[1])],
                    c=[(X(foot[0]) + X(foot[1]) + 2 * X(tip[0] + .3 * (foot[1] - foot[0]))) / 4, (Y(foot[2]) + Y(tip[1])) / 2, (foot[2] - tip[1]) * s], r=[X(foot[1]), Y(y0), d],
                    t=[X(reg[0]) - d * .9, Y(reg[1]) - d * .1, d * .5, X(x1)], n=[X(reg[0]), Y(reg[1]), reg[2] * s])

def global_():
    """Global 7500, from a three-view drawing."""
    a = Trace(17, 943, 283, 477)
    body = 'M17 441 C18 436 22 433 27 430 L60 412 L82 397 C95 389 112 384 133 384 L620 384 L740 388 C780 394 820 402 831 408 Q836 413 829 418 C815 423 790 428 745 435 L640 455 C620 458 600 466 580 470 C555 475 530 477 500 477 L345 477 C310 475 285 468 265 459 L100 459 C60 457 35 452 21 446 Q17 444 17 441 Z'
    fin = 'M640 385 L662 384 L662 378 C690 376 705 370 718 359 L770 313 C785 297 795 283 818 283 C840 283 865 288 886 296 L885 304 C875 307 868 311 862 316 L806 405 L700 400 Z'
    a.add('fin').line('M823 322 L765 394', '#30000000').add('body')
    a.p('M265 459 C268 446 290 434 330 432 L520 432 C560 434 600 440 640 455 C620 458 600 466 580 470 C555 475 530 477 500 477 L345 477 C310 475 285 468 265 459 Z', '#0e101820')
    a.line('M134 397 Q134 393 138 393 L155 393 Q159 393 159 397 L159 446 Q159 450 155 450 L138 450 Q134 450 134 446 Z', '#70384554', 1.2)
    a.round_windows(183.5, 25, 14, 411.5, 10, 15).glass('M60 413 L82 400.5 L89 400.5 L79 413 Z', 'M83 413 L92 400.5 L109 400.5 L105 413 Z')
    a.tailplane('M785 304 C800 301 830 301 860 303 L942 315 C943 317 941 318 930 318 C900 318 870 317 850 314 C820 311 800 309 785 304 Z', 301, 318)
    a.jet_engine('M619 390 Q620 385 626 384 C650 382 670 382 690 383 C715 385 735 391 743 394 L741 429 C710 434 660 435 626 434 Q620 434 619 428 C617 415 617 402 619 390 Z', 618, 382, 743, 435, 9, (650, 712))
    a.wing('M328 452 C333 443 350 444 375 445 C450 446 540 441 612 437 L640 428 L664 434 L612 441 C560 448 540 456 500 468 C440 471 370 467 328 452 Z', 'M328 452 C333 443 350 444 375 445 C450 446 540 441 612 437', 440, 470)
    a.winglet('M606 438 C640 432 660 412 680 398 L691 398 C686 410 676 425 664 433 L612 441 Z').add('text').add('reg')
    return a.done(body, fin, (17, 832, 384, 459), (690, 806, 384), (785, 283), (684, 408, 15), (770, 358, 15, .3))

class Long(Trace):
    """The same picture for a longer or shorter relative: warp has pairs, where a point is in the picture and where it goes. Between them everything moves evenly."""
    def __init__(self, x0, x1, top, bottom, warp=()): self.warp = sorted(warp) or [(0, 0)]; Trace.__init__(self, self.to(x0), self.to(x1), top, bottom)
    def to(self, v):
        w = self.warp
        if v <= w[0][0]: return v + w[0][1] - w[0][0]
        for (a, p), (b, q) in zip(w, w[1:]):
            if v <= b: return p + (v - a) * (q - p) / (b - a)
        return v + w[-1][1] - w[-1][0]
    def x(self, v): return Trace.x(self, self.to(v))
    def windows(self, first, step, n, y, wide, high):
        """These are where they end up, not where they are in the picture."""
        w, self.warp = self.warp, [(0, 0)]; self.round_windows(first, step, n, y, wide, high); self.warp = w; return self

def biz(size, body, fin, door, windows, glass, tail, engine_, wing_, winglet, frames, warp=(), hinge=None, belly=None, square=None, low=False):
    """A business jet, every part copied from one side view. door: x0 x1 y0 y1. low: its tailplane sits on the fin, not on top."""
    a = Long(*size, warp); a.add('fin')
    if hinge: a.line(hinge, '#30000000')
    a.add('body')
    if belly: a.p(belly, '#0e101820')
    x0, x1, y0, y1 = door
    a.line('M%s %s Q%s %s %s %s L%s %s Q%s %s %s %s L%s %s Q%s %s %s %s L%s %s Q%s %s %s %s Z' % (x0, y0 + 2, x0, y0, x0 + 2, y0, x1 - 2, y0, x1, y0, x1, y0 + 2, x1, y1 - 2, x1, y1, x1 - 2, y1, x0 + 2, y1, x0, y1, x0, y1 - 2), '#70384554', 1.2)
    if square:  # The Astra's windows have corners.
        first, step, n, y, w, h = windows
        for k in range(n):
            x = first + k * step - w / 2; t = y - h / 2
            a.p('M%.2f %.2f L%.2f %.2f Q%.2f %.2f %.2f %.2f L%.2f %.2f Q%.2f %.2f %.2f %.2f L%.2f %.2f Q%.2f %.2f %.2f %.2f L%.2f %.2f Q%.2f %.2f %.2f %.2f Z' % (x + 2, t, x + w - 2, t, x + w, t, x + w, t + 2, x + w, t + h - 2, x + w, t + h, x + w - 2, t + h, x + 2, t + h, x, t + h, x, t + h - 2, x, t + 2, x, t, x + 2, t), '#24303d')
    else: a.windows(*windows)
    a.glass(*glass)
    if not low: a.tailplane(*tail)
    a.jet_engine(*engine_)
    if low: a.tailplane(*tail)
    a.wing(*wing_)
    if winglet: a.winglet(winglet)
    a.add('text').add('reg')
    return a.done(body, fin, *frames)

def astra():
    """Astra SPX, sold as the Gulfstream G100: straight-topped nose, square windows, tailplane low on the fin."""
    return biz((898, 1452, 197, 346), 'M898 321 C900 317 906 313 925 307 L966 301 C974 294 980 288 988 285 C996 282 1003 281 1012 281 L1280 281 L1372 280 L1431 281 L1432 288 Q1431 295 1420 299 L1380 308 L1320 320 L1280 328 L1258 334 C1242 341 1220 345 1200 345 L1160 345 C1130 345 1110 341 1098 339 L980 336 L925 332 C910 330 898 326 898 321 Z',
        'M1352 281 L1354 275 L1418 204 Q1423 198 1428 198 L1447 198 Q1452 199 1451 204 L1433 262 L1431 292 L1360 292 Z', (1025, 1046, 287, 333), (1062.5, 22.2, 5, 299.5, 9, 11),
        ('M968 303 L982 290 L998 287 L992 303 Z', 'M1002 295 L1014 293 L1014 304 L999 304 Z'), ('M1368 268 C1372 265 1380 265 1400 265 L1449 265.5 C1452 267 1449 268 1440 268.5 L1400 270.5 C1380 271 1370 271 1368 268 Z', 265, 271),
        ('M1281 281 Q1282 273 1290 271 C1305 269 1325 272 1345 276 L1363 279 L1363 294 C1350 298 1320 301 1300 301 C1288 300 1281 298 1280 293 Z', 1280, 270, 1363, 301, 6, (1301, 1342)),
        ('M1099 334 C1106 326 1125 323 1160 323 C1200 324 1230 330 1258 332 L1277 330 L1266 336 C1240 342 1200 345 1160 344 C1125 343 1097 341 1099 334 Z', 'M1099 334 C1106 326 1125 323 1160 323 C1200 324 1230 330 1258 332', 323, 345), 'M1260 332.5 L1266 326 L1274 312 L1282 312 L1277 330 L1268 335 Z',
        ((898, 1432, 281, 337), (1354, 1431, 281), (1421, 200), (1322, 286, 9), (1412, 238, 9, .25)), hinge='M1434 204 L1412 260', square=True, low=True, belly='M1098 339 C1110 328 1130 323 1160 323 C1210 324 1240 332 1258 334 C1242 341 1220 345 1200 345 L1160 345 C1130 345 1110 341 1098 339 Z')

def g150():
    """Gulfstream G150: the Astra's tail and wing with a wider, rounder cabin and a pointed nose."""
    return biz((915, 1440, 201, 354), 'M915 336 C916 332 921 328 934 320 L967 310 L989 294 C998 288 1008 285 1022 285 L1262 284 L1345 284 L1407 288 Q1412 293 1407 301 Q1403 305 1396 306 L1360 314 L1300 326 L1240 340 C1222 346 1190 353 1160 353 C1130 353 1090 348 1060 343 L940 343 C926 342 915 341 915 336 Z',
        'M1337 285 L1339 280 L1398 206 Q1401 202 1406 202 L1424 202 Q1428 203 1427 207 L1410 264 L1408 296 L1348 296 Z', (1022, 1042, 295, 338), (1057, 20.6, 5, 307.5, 8.5, 11),
        ('M969 309.5 L989 294 L1000 294 L989 309.5 Z', 'M992 309.5 L1003 294 L1015 294 L1015 310 Z'), ('M1354 273 C1358 270.5 1370 270.5 1400 271 L1439 272.5 C1430 274.5 1400 275.5 1380 276 C1362 276 1355 275 1354 273 Z', 270, 276),
        ('M1264 282 Q1265 276 1272 275 L1300 275 C1320 276 1335 279 1343 283 L1343 301 C1330 305 1310 307 1295 307 C1280 306 1266 303 1264 297 Z', 1264, 275, 1343, 307, 6, (1284, 1326)),
        ('M1097 341 C1104 329 1130 325 1155 325 C1190 326 1220 334 1243 335.5 L1259 335 L1250 341 C1225 349 1190 353 1155 352.5 C1121 351 1096 348 1097 341 Z', 'M1097 341 C1104 329 1130 325 1155 325 C1190 326 1220 334 1243 335.5', 325, 353), 'M1240 336 L1247 330 L1255 319 L1262 319 L1259 335 L1250 341 Z',
        ((915, 1410, 285, 343), (1339, 1408, 283), (1400, 204), (1303, 292, 9), (1390, 240, 9, .25)), hinge='M1412 208 L1388 266', low=True)

def g200():
    """Gulfstream G200, once the Galaxy: seven windows, a scoop ahead of the fin, the tailplane a third of the way up."""
    return biz((916, 1437, 145, 300), 'M916 275 C917 269 924 264 941 257 L962 248 L978 236 C988 229 1000 225.5 1020 225.5 L1290 226 C1310 228 1330 231 1350 232 L1396 234 Q1404 238 1403 246 Q1401 252 1392 255 L1360 262 L1300 277 L1260 287 C1235 294 1210 299 1185 299 C1150 299 1110 294 1070 289 C1055 287 1040 286 1020 286 L960 285 C935 283 916 281 916 275 Z',
        'M1304 236 L1305 222 L1325 218 C1332 215 1336 211 1340 205 L1382 152 Q1387 146 1395 146 L1430 146 Q1433 147 1432 150 L1409 205 L1399 240 L1330 236 Z', (1014, 1038, 234, 281), (1050, 19.8, 7, 248.7, 10, 12.5),
        ('M963 247.5 L980 236.5 L992 236.5 L982 247.5 Z', 'M985 247.5 L995 236.5 L1007 236.5 L1008 247.5 Z'), ('M1350 210 C1356 207 1370 207 1400 207 L1433 207.5 C1437 209 1434 211 1425 211 L1390 213 C1365 213 1352 213 1350 210 Z', 207, 213),
        ('M1253 232 Q1255 226 1262 226 L1290 226 C1310 227 1335 232 1348 237 L1348 253 C1330 257 1305 263 1285 264 C1265 264 1254 262 1252 256 Z', 1252, 226, 1348, 264, 7, (1266, 1320)),
        ('M1122 286 C1126 279 1140 277 1165 276 L1200 279 L1240 280 L1262 279 L1254 287 C1230 294 1205 298.5 1170 298.5 C1140 297 1121 293 1122 286 Z', 'M1122 286 C1126 279 1140 277 1165 276 L1200 279 L1240 280', 276, 298), 'M1238 280.5 C1250 278 1260 272 1270 258 L1280 246 L1290 245 L1283 262 L1274 276 L1262 284 L1254 287 Z',
        ((916, 1404, 226, 286), (1325, 1399, 228), (1385, 147), (1302, 246, 10), (1385, 182, 10, .3)), hinge='M1412 153 L1376 204 M1370 214 L1364 232', low=True, belly='M1040 286 C1080 280 1120 277 1165 276 L1262 281 L1260 287 C1235 294 1210 299 1185 299 C1150 299 1110 294 1070 289 Z')

def g1():
    """Gulfstream I, the turboprop, from a three-view drawing and photos of N183PA and N789G."""
    a = Trace(462, 926, 284, 445)
    body = 'M462 408 C465 402 472 397 480 392.5 L494 387 L503 385 L518 373.5 Q526 367.5 540 367 L772 366 L850 371 L905 379 L914 384 Q914 388 908 389 L860 398 L800 412 C775 418 750 422 725 422 L505 422 C488 421 472 416 465 412 Q462 410 462 408 Z'
    fin_ = 'M768 366.5 C800 365 822 363 838 360 Q845 358 849 352 L888 295 C892 288 898 285.5 906 285 L918 284 Q921.5 284 921 288 L911 380 L880 384 L840 374 Z'
    a.add('fin').line('M908 296 L888 378', '#38000000').add('body')
    a.glass('M505 385 L519 374.5 L525 374 L518 385 Z', 'M520.5 385 L527 374 L531 374 L530 385 Z', 'M532.5 385 L533.5 374 L540 374 Q541.5 374 541.5 376 L541.5 385 Z')
    a.line('M546 374 Q546 372 548 372 L564 372 Q566 372 566 374 L566 409 Q566 411 564 411 L548 411 Q546 411 546 409 Z', '#70384554', 1.4)
    a.line('M494 387 L494 421', '#28303c4a').round_windows(620, 29.5, 5, 389, 21, 14.5).add('text').add('reg')
    a.tailplane('M848 387 Q849 383.5 858 382.5 L922 377 Q926 377 925 379.5 L900 386 L866 390 Q850 391 848 387 Z', 377, 391)
    a.wing('M612 410 C616 404 632 402 650 402 L724 405 Q729 406 724 408 L676 417 C650 421 618 418 612 410 Z', 'M612 410 C616 404 632 402 650 402 L724 405', 402, 420)
    d = 'M573 391 C580 387.5 592 386.5 606 386.5 C630 387 655 394 684 405 C672 414 660 421 646 425 C634 428 622 426 614 419 L604 414 L575 413 Q572 402 573 391 Z'
    a.add('eng', a.path(d), a.x(573), a.y(386.5), a.x(684), a.y(426), 1)
    a.p('M574 412.5 L584 410.5 L588 414 L604 415 L600 418 L584 417.5 Z', '#27313c').line('M604 387 L604 414', '#40101820').line('M588 388 L588 410', '#28101820').p('M612 397 L624 398 L624 402 L612 401 Z', '#5c6570').line(d, '#50303c4a', 1.4)
    a.prop(573, 401, 41, 8.5)
    return a.done(body, fin_, (462, 912, 366, 422), (838, 911, 370), (896, 285), (800, 392, 10))

def g3(two=False):
    """Gulfstream III; two: the Gulfstream II, shorter in the nose and cabin and with plain wing tips."""
    warp = [(899, 916), (945, 953), (1020, 1028), (1028, 1028)] if two else ()
    return biz((899, 1450, 167, 305), 'M899 278 C900 272 906 268 922 263 L941 257 L955 246 C963 240 970 237 984 237 L1180 239 L1230 241 L1300 246 L1360 250 L1375 254 Q1378 257 1371 262 L1340 272 L1300 283 L1240 295 C1215 300 1190 304 1160 304 L1125 303 C1100 301 1080 293 1060 293 L950 293 C930 291 899 284 899 278 Z',
        'M1230 243 C1250 240 1270 239 1282 237 C1293 234 1300 227 1306 220 L1338 176 C1342 170 1347 168 1355 168 L1400 169 C1420 170 1440 172 1450 173 L1425 174.5 C1410 175 1398 175 1395 179 L1376 234 L1371 256 L1300 250 Z', (998, 1016, 246, 280), (1037, 25.1, 5, 263.5, 15, 12.5),
        ('M941 257 L956 245.5 L964 245.5 L955 257 Z', 'M957 257 L967 245.5 L974 245.5 L974 257 Z'), ('M1352 170.5 C1380 168.5 1420 170 1450 173 C1420 175.5 1380 175 1352 173.5 Z', 169, 175),
        ('M1165 252 Q1166 246 1171 245 L1200 245 C1215 246 1225 248 1239 251 L1239 261 L1228 263 C1215 265 1190 267 1172 267 Q1166 266 1165 261 Z', 1165, 245, 1239, 267, 5, (1182, 1226)),
        ('M1128 298 C1129 292 1140 291 1160 290.5 L1200 290 L1223 290 L1240 288 L1232 295 C1200 301 1165 304 1145 303 C1132 302 1127 301 1128 298 Z', 'M1128 298 C1129 292 1140 291 1160 290.5 L1200 290 L1223 290', 290, 304) if not two else
        ('M1128 298 C1129 292 1140 291 1160 290 L1200 286 L1262 277 Q1266 278 1262 281 L1232 293 C1200 300 1165 304 1145 303 C1132 302 1127 301 1128 298 Z', 'M1128 298 C1129 292 1140 291 1160 290 L1200 286 L1262 277', 278, 304), None if two else 'M1220 291 C1228 287 1233 277 1240 262 L1244 254 L1252 254 L1247 272 L1240 291 L1232 295 Z',
        ((899, 1377, 239, 293), (1292, 1373, 240), (1341, 170), (1202, 256, 7.5), (1350, 205, 11, .3)), warp, hinge='M1378 176 L1352 246', belly='M1060 293 L1240 293 C1215 300 1190 304 1160 304 L1125 303 C1100 301 1080 294 1060 293 Z')

def g4():
    """Gulfstream IV, G300 to G450: six windows, fat engines, winglets."""
    return biz((914, 1438, 160, 284), 'M914 259 C916 254 923 250 940 244 L953 240 L968 229 C975 224.5 982 223 994 223 L1185 224.5 L1240 226 L1300 231 L1360 236 Q1370 239 1362 245 L1300 261 L1240 274 C1220 278 1190 283 1160 283 L1125 283 C1105 281 1090 273 1070 273 L955 272 C935 270 914 264 914 259 Z',
        'M1236 228 C1255 224 1270 224 1281 221 C1290 218 1296 212 1302 206 L1336 166 C1340 162 1346 161 1355 161 L1395 162 C1415 164 1430 165 1438 166 L1415 168 C1400 170 1388 170 1385 173 L1369 220 L1363 240 L1300 235 Z', (1002, 1018, 230, 261), (1037, 22.1, 6, 246, 13.5, 11.5),
        ('M953 240.5 L968 230 L976 230 L967 240.5 Z', 'M969 240.5 L979 230 L984 230 L985 240.5 Z'), ('M1345 163.5 C1370 162 1405 163.5 1438 166 C1410 168.5 1370 168 1345 167 Z', 162, 168),
        ('M1185 230 Q1186 223 1192 222 L1215 221.5 C1240 222 1262 225 1276 229 L1276 249 C1260 253 1225 256 1200 255.5 Q1187 255 1186 250 Z', 1185, 221.5, 1276, 255.5, 6, (1202, 1256)),
        ('M1132 276 C1134 271 1145 269.5 1165 270 L1200 270 L1222 271 L1240 270 L1229 276 C1200 281 1165 283 1148 282 C1136 281 1131 279 1132 276 Z', 'M1132 276 C1134 271 1145 269.5 1165 270 L1200 270 L1222 271', 270, 283), 'M1218 271 C1228 268 1233 260 1240 246 L1244 238 L1251 238 L1247 252 L1240 270 L1229 276 Z',
        ((914, 1368, 224, 273), (1290, 1364, 225), (1339, 162), (1230, 238, 10), (1343, 195, 10, .3)), hinge='M1372 170 L1342 232', belly='M1070 273 L1240 273 C1220 278 1190 283 1160 283 L1125 283 C1105 281 1090 274 1070 273 Z')

def g5():
    """Gulfstream V, G500 and G550 of the older line: seven windows."""
    return biz((935, 1435, 160, 266), 'M935 247 C937 242 945 238 960 232 L967 229 L978 221 C984 217.5 990 216 1000 216 L1200 215 L1250 216 L1320 224 L1365 228 Q1379 232 1370 236.5 L1340 242 L1300 250 L1260 257 C1230 262 1200 264.5 1170 264.5 L1150 264.5 C1125 264 1105 257 1090 256.5 L980 256 C955 255 935 252 935 247 Z',
        'M1270 218 C1290 212 1308 211 1316 206 C1322 202 1326 196 1330 190 L1342 172 C1343 165 1346 161 1354 161 L1390 162 C1410 163 1425 163.5 1434 164 L1410 166 C1400 167 1396 168 1394 172 L1380 210 L1371 232 L1320 227 Z', (1010, 1025, 223, 250), (1042, 21.2, 7, 234, 12, 9),
        ('M965 230 L976 223.5 L982 223.5 L974 230 Z', 'M976 230 L985 223.5 L988 223.5 L988 230 Z'), ('M1352 163 C1380 161.5 1410 162.5 1434 164 C1410 166.5 1380 167 1352 166 Z', 162, 167),
        ('M1238 218 Q1239 212 1245 211 C1265 209 1295 211 1310 214 L1323 218 L1323 234 C1300 239 1265 240 1250 239.5 Q1239 239 1238 233 Z', 1238, 210, 1323, 240, 6, (1254, 1304)),
        ('M1120 257 C1122 252 1135 253 1160 254 L1220 252 L1250 249 L1274 249 L1232 257 C1200 262 1165 264.5 1140 263 C1125 262 1119 260 1120 257 Z', 'M1120 257 C1122 252 1135 253 1160 254 L1220 252 L1250 249', 249, 264), 'M1246 249.5 C1260 245 1268 234 1280 221 L1287 221 L1284 235 L1277 249 L1258 253 Z',
        ((935, 1375, 216, 256), (1310, 1374, 214), (1343, 162), (1280, 225, 9), (1355, 190, 9, .3)), hinge='M1382 168 L1352 226', belly='M1090 256.5 C1130 244 1200 243 1250 250 L1260 257 C1230 262 1200 264.5 1170 264.5 L1150 264.5 C1125 264 1105 258 1090 256.5 Z')

def g650(seven=False):
    """Gulfstream G650 and G800, eight wide windows; seven: the G700, ten feet longer and with ten."""
    return biz((927, 1447, 163, 277), 'M927 253 C929 248 940 244 958 237 L969 228.5 C978 223.5 988 222 1000 222 L1240 222 L1320 227 L1375 234 Q1380 236 1377 241 L1340 249 L1300 257 L1240 269 C1215 274 1190 276 1160 276 C1130 276 1100 274 1080 270 C1060 266 1040 266 1030 266 L975 264 C945 262 927 257 927 253 Z',
        'M1280 224 C1300 217 1314 216 1320 211 C1326 205 1332 195 1342 182 L1347 172 C1350 166 1354 164.5 1365 164.5 C1385 165 1400 168 1412 170 L1447 172 L1415 175 C1407 177 1402 178 1400 181 L1380 230 L1376 238 L1320 231 Z', (1003, 1017, 227, 259), (1041, 23, 10, 239.5, 13.5, 9.8) if seven else (1038, 22.5, 8, 239.5, 13.5, 9.8),
        ('M957 238 L972 229.5 L980 229.5 L969 238 Z', 'M971 238 L983 229.5 L992 229.5 L986 237.5 Z'), ('M1352 177 C1360 174 1385 173 1410 173 L1447 172.5 L1420 175 C1400 177 1370 178.5 1352 177 Z', 173, 178),
        ('M1243 224 Q1244 218 1250 217 C1265 216 1285 217 1300 219 L1328 225 L1328 240 C1310 245 1285 247.5 1262 247 Q1244 246 1243 240 Z', 1243, 216, 1328, 247, 6, (1256, 1302)),
        ('M1089 264 C1090 260 1100 258.5 1115 259 L1200 257 L1260 252 L1286 249 L1307 249 L1280 256 C1230 268 1190 273 1150 273 C1115 273 1089 270 1089 264 Z', 'M1089 264 C1090 260 1100 258.5 1115 259 L1200 257 L1260 252 L1286 249', 250, 273), 'M1282 249.5 C1298 243 1310 230 1325 219 L1333 218 L1322 232 L1307 249 L1288 254 Z',
        ((927, 1379, 222, 265), (1318, 1377, 218), (1349, 166), (1286, 232, 9), (1360, 195, 9, .3)), [(1060, 1060), (1240, 1293)] if seven else (), hinge='M1384 181 L1356 230', belly='M1030 266 C1060 258 1120 252 1200 256 L1300 257 L1240 269 C1215 274 1190 276 1160 276 C1130 276 1100 274 1080 270 C1060 266 1040 266 1030 266 Z')

def g7(windows=(186, 30.5, 7), more=0):
    """The newer G400, G500 and G600, from a three-view drawing of the G500. more: how much longer than that one."""
    return biz((10, 731, 16, 171), 'M10 143 C12 139 20 135 40 127 L53 120 L70 107 C80 101 88 100 95 100 L450 100 L574 107 L620 112 L648 117 Q652 121 647 126 L560 146 L470 160 C440 166 400 171 320 171 C290 171 275 164 262 160 C250 158 240 158 230 158 L110 158 C80 158 60 155 40 153 L13 148 Q10 146 10 143 Z',
        'M500 102 L515 93 C545 92 560 90 570 82 L598 45 L600 36 C600 24 606 16 620 16 C650 16 690 18 711 23 L712 29 L681 32 L645 119 L540 112 Z', (132, 156, 107, 151), (*windows, 125, 17, 13),
        ('M54 119.5 L71 108 L79 108 L67 119.5 Z', 'M71 119.5 L82 108 L88 108 L88 119.5 Z'), ('M613 27.5 C616 24 640 24 700 25.5 L731 27 L712 29.5 C680 31 650 31 630 30.5 Q615 30 613 27.5 Z', 24, 31),
        ('M449 98 Q450 94 456 93 C480 88 520 89 550 94 L574 100 L574 123 C545 132 500 138 470 136 L455 134 Q449 132 449 125 Z', 448, 90, 574, 137, 8, (478, 548)),
        ('M276 160 C274 154 280 151 290 151 L400 151.5 L466 149.5 L498 152 C460 157 420 163 380 166 C340 168.5 285 168 276 160 Z', 'M276 160 C274 154 280 151 290 151 L400 151.5 L466 149.5', 149, 167), 'M460 151 C480 146 495 125 508 108 L518 107 L498 152 L470 156 Z',
        ((10, 650, 100, 158), (575, 646, 103), (603, 16), (505, 114, 13), (612, 74, 13, .35)), [(180, 180), (440, 440 + more)] if more else (), hinge='M658 35 L618 108', belly='M234 158 C234 146 250 136 275 134 L385 134 C420 136 450 142 470 152 L470 160 C440 166 400 171 320 171 C290 171 275 164 262 160 C250 158 240 158 234 158 Z')

def challenger():
    """Challenger 300 and 350, from a photo of N535FX."""
    a = Trace(70, 911, 178, 392)
    body = 'M70 357 C74 349 85 343 100 337 L135 317 L165 296 C180 287 200 283 225 283 L560 281 L700 288 L816 303 L819 308 L818 321 C800 326 780 332 760 336 L700 352 C670 362 630 378 590 386 C540 392 400 392 330 382 C310 378 300 376 285 376 L150 376 C120 374 90 370 78 366 Q70 362 70 357 Z'
    fin = 'M650 284 L652 276 C670 272 690 272 702 268 L757 224 C768 206 775 190 785 183 C795 178 830 178 850 182 L902 194 L900 205 C885 208 870 211 862 217 L808 302 L740 297 L690 291 Z'
    a.add('fin').line('M836 208 L772 296', '#38000000').add('body')
    a.p('M285 376 C310 356 350 350 400 352 L560 352 C600 354 620 366 640 370 C620 380 600 385 590 386 C540 392 400 392 330 382 C310 378 300 376 285 376 Z', '#0e101820')
    a.line('M221 294 Q221 290 225 290 L248 290 Q252 290 252 294 L252 363 Q252 367 248 367 L225 367 Q221 367 221 363 Z', '#70384554', 1.2)
    a.round_windows(292, 33.4, 6, 314.5, 12, 17).glass('M134 316 L161 298 L170 298 L156 313 Z', 'M160 312.5 L173 298 L194 298 L193 307 Z')
    a.tailplane('M780 200 C800 195 840 191 868 190 L910 189 C905 193 870 196 850 199 C820 204 795 206 780 203 Z', 189, 205)
    a.jet_engine('M568 284 Q569 279 575 278 C600 274 640 276 670 283 C690 287 705 291 714 296 L713 316 C690 325 650 329 600 329 L575 328 Q569 326 568 320 C566 308 566 296 568 284 Z', 567, 275, 714, 329, 10, (606, 672))
    a.wing('M379 376 C378 369 383 366 394 364 C440 353 490 342 540 334 L592 324 L612 315 L604 326 C590 340 560 354 536 364 C500 379 440 385 400 384 Q382 383 379 376 Z', 'M379 376 C378 369 383 366 394 364 C440 353 490 342 540 334 L592 324', 325, 384)
    a.winglet('M578 327 C594 318 602 288 615 268 L627 267 C622 284 618 300 612 316 L604 326 Z').add('text').add('reg')
    return a.done(body, fin, (70, 819, 281, 376), (690, 808, 290), (775, 178), (650, 302, 15), (757, 250, 15, .3))

def latitude():
    """Citation Latitude and Sovereign, from a photo of N563QS."""
    a = Trace(50, 926, 133, 392)
    body = 'M50 347 C54 338 70 332 90 326 L136 311 L160 294 C175 280 200 272 225 270 C300 265 420 267 520 268 L700 273 L800 283 L884 293 Q888 298 885 310 C860 320 830 328 800 336 L700 360 C660 372 620 383 590 387 C540 392 440 392 380 380 C340 372 300 372 270 372 L180 368 C120 366 80 364 62 360 Q50 354 50 347 Z'
    fin = 'M680 277 L687 263 C700 261 715 263 726 259 L750 240 L836 142 Q843 133 855 133 L913 133 Q921 133 920 141 L881 294 L760 290 Z'
    a.p('M740 342 L792 326 L801 351 L775 358 L704 342 Z', '#c3ccd5')
    a.add('fin').line('M893 134 L842 238 M838 254 L818 288', '#38000000').add('body')
    a.p('M360 376 C380 358 420 356 470 358 L560 366 C600 372 620 378 610 383 C540 392 440 392 380 380 Z', '#0e101820')
    a.line('M243 285 Q243 280 248 280 L275 280 Q280 280 280 285 L280 356 Q280 361 275 361 L248 361 Q243 361 243 356 Z', '#70384554', 1.2)
    a.round_windows(310, 29.4, 5, 309, 13, 20).glass('M137 310 L164 291 L174 289 L160 309 Z', 'M164 309 L179 289 L198 290 Q200 299 193 307 Z')
    a.tailplane('M768 246 C780 241 800 240 840 241 L926 239 L924 243 C900 247 880 249 860 251 C820 254 785 253 768 246 Z', 239, 253)
    a.jet_engine('M549 300 C550 288 560 285 580 285 C620 284 660 290 690 299 L708 308 L705 327 C690 336 650 344 600 345 C570 345 550 340 549 325 Z', 548, 284, 708, 345, 10, (584, 676))
    a.wing('M401 378 C403 367 420 364 445 365 L500 371 L578 384 C560 390 530 391 500 391 C450 391 405 388 401 378 Z', 'M401 378 C403 367 420 364 445 365 L500 371', 364, 391)
    a.winglet('M455 368 C470 362 476 354 484 353 L498 352 C500 362 504 370 507 377 L470 378 Z').add('text').add('reg')
    return a.done(body, fin, (50, 886, 268, 372), (740, 881, 276), (843, 133), (617, 316, 17), (822, 212, 17, .3))

def skylane():
    """Cessna 172, 182 and 206, from the maker's three-view drawing of the 182."""
    a = Trace(101, 725, 20, 250)
    body = 'M133 156 C150 148 175 140 198 137 L208 134 L255 104 L362 116 L420 133 L674 135 L672 152 Q668 157 655 159 L345 212 L230 213 C200 213 165 209 143 198 Q130 180 133 156 Z'
    fin = 'M500 135 L500 133 C545 125 575 110 595 92 L664 25 Q668 21 676 21 L719 25 Q725 26 723 31 L674 138 L600 146 Z'
    a.line('M313 208 L312 226', '#aab4bf', 7).line('M197 210 L189 232', '#aab4bf', 5)
    a.add('fin').line('M692 24 L690 35 L678 36 L636 133', '#48000000').add('body')
    a.glass('M208 137 L250 108 L257 118 L252 148 L240 150 L232 140 Z', 'M264 123 L318 123 Q322 123 322 127 L323 146 Q323 150 319 150 L260 152 Z', 'M329 127 L362 127 C374 129 383 135 387 143 L383 146 L336 150 Q330 150 329 146 Z', 'M369 119 L379 121 L414 132 L396 132 Z')
    a.line('M262 122 L254 200 L322 200 L325 122 M372 155 Q372 151 376 151 L401 151 Q405 151 405 155 L405 188 Q405 192 401 192 L376 192 Q372 192 372 188 Z M200 138 L200 210 M146 153 L144 198', '#50384554', 1.1)
    a.p('M134 160 L142 160 L142 172 L134 174 Z', '#27313c').p('M181 190 L195 190 L195 198 L183 198 Z', '#40303c4a')
    a.add('text').add('reg').tailplane('M579 142 C600 135 640 134 675 137 L676 140 C640 146 600 148 579 142 Z', 134, 147)
    a.g('M258 116 L269 116 L261 206 L249 206 Z', '#ffffff', '#a3aeba', 116, 206)
    a.g('M254 104 C258 97 275 95 300 97 C325 99 345 105 366 114 L368 119 C340 117 320 112 300 109 C280 107 262 107 254 104 Z', '#ffffff', '#8d99a6', 96, 118).line('M254 104 C258 97 275 95 300 97 C325 99 345 105 366 114', '#ccffffff', 1.5)
    a.circle(188, 245, 11, TIRE).circle(311, 233, 12, TIRE)
    a.g('M161 240 C165 228 185 225 205 228 C215 231 222 236 222 239 C210 247 170 250 161 240 Z', '#ffffff', '#a3aeba', 226, 247).g('M277 222 C285 211 300 209 315 210 C335 211 352 216 357 221 C345 232 290 236 277 222 Z', '#ffffff', '#a3aeba', 209, 233)
    a.prop(133, 168, 76, 11)
    return a.done(body, fin, (133, 674, 104, 212), (560, 674, 135), (662, 21), (455, 166, 19))

def baron():
    """Baron and other piston twins, from the maker's three-view drawing. Wheels up."""
    a = Trace(104, 828, 878, 1130)
    body = 'M104 1055 C105 1047 110 1043 118 1040 C140 1030 165 1022 195 1016 L284 1007 L328 974 C345 970 370 970 392 972 C430 976 465 981 500 986 L675 1006 L787 1016 C782 1030 765 1038 740 1044 L470 1086 C420 1092 330 1096 250 1092 C190 1088 140 1078 115 1068 Q104 1062 104 1055 Z'
    fin = 'M480 985 L510 983 L645 983 C662 982 675 975 685 965 L752 885 Q757 880 765 880 L820 878 Q828 878 827 884 L786 1022 L675 1012 Z'
    a.add('fin').line('M764 880 L764 890 L776 891 L734 1010', '#48000000').add('body')
    a.glass('M288 1006 L330 976 L340 976 L311 1002 Z', 'M314 1004 L346 980 L373 978 Q379 978 379 983 L379 1014 Q379 1019 374 1019 L336 1020 L330 1005 Z', 'M386 986 Q386 981 391 981 L426 984 Q431 985 431 990 L431 1014 Q431 1019 426 1019 L391 1019 Q386 1019 386 1014 Z', 'M441 993 Q441 987 447 988 L500 997 Q513 999 513 1004 L510 1011 Q507 1018 500 1018 L446 1018 Q441 1018 441 1013 Z')
    a.line('M188 1019 L188 1089 M382 976 L382 1026 M436 980 L436 1080', '#50384554', 1.1).p('M118 1058 L142 1062 L141 1067 L122 1064 Z', '#60303c4a')
    a.add('text').add('reg').tailplane('M666 1018 C690 1013 720 1013 740 1014 L786 1017 C750 1023 700 1023 666 1018 Z', 1013, 1023)
    a.wing('M268 1074 C290 1070 300 1050 315 1036 C330 1029 350 1030 392 1031 L424 1060 L460 1086 C400 1091 320 1091 268 1074 Z', 'M300 1052 C305 1044 310 1040 315 1036 C330 1029 350 1030 392 1031', 1029, 1090)
    n = 'M218 1029 L292 1027 C314 1032 314 1040 302 1053 L286 1071 L228 1070 Q213 1068 212 1060 L210 1036 Q211 1030 218 1029 Z'
    a.add('eng', a.path(n), a.x(210), a.y(1027), a.x(312), a.y(1071), 1).line(n, '#50303c4a', 1.4).p('M212 1052 L222 1053 L224 1064 L214 1063 Z', '#27313c').p('M272 1064 L292 1067 L296 1061 L276 1058 Z', '#5c6570')
    a.prop(210, 1047, 81, 13)
    return a.done(body, fin, (104, 787, 971, 1094), (650, 786, 1008), (757, 879), (560, 1040, 22))

# The 747's nose, from a side photo of NASA's N911NA; its wing, engines and tailplane from one of N747NA; the rest from a drawing of the Dreamlifter, which sets the scale.
NOSE = 'M27 130 C27 126 29 124.5 34.7 121.7 L45.8 115.6 L58 109.6 L63 107 C67 104.5 72 102.2 80 100.8 {} C76 157 58 148.5 45.8 143.4 C40 141 35 137.8 32 135.5 Q27 132.5 27 130 Z'

def jumbo_front(a, dash8=False):
    """Cockpit windows and the line around the nose."""
    return (a.glass('M62.2 108 L69.3 104.3 L70.6 104.1 L68.4 107.7 L62.8 108.4 Z', 'M69.4 107.6 L71.7 103.9 L73.9 103.7 L73.4 107.1 Z', 'M74.4 107 L74.8 103.6 L78.2 103.3 L78.4 106.6 Z')
            .line('M34.5 121.8 C35.4 126 35.4 133 34.5 137.3', '#38384554', 1))

def jumbo_wing(a, dash8=False, winglet=False):
    """Seen from the side the engines hang in front of the wing, the outer one farther back and higher."""
    e = 1.12 if dash8 else 1
    a.tailplane('M462 126 C468 122 478 120 490 118.5 L552 107.5 L560 107 C561 108.5 558 110 553 112 L524 122.5 C510 126.5 490 129.5 474 129.5 Q463 129.5 462 126 Z', 106, 130)
    a.p('M150 153.5 C160 147 178 143.5 200 143 L300 141 C318 142 334 147 344 152 C338 156 325 158.8 305 159 L190 159 C170 159 154 157.5 150 153.5 Z', '#16101820')
    a.g('M174 147.5 C178 143.5 192 140.5 215 137 L296 127.5 L386 121 L392 121.5 L389 124 L345 131 C330 134 320 138 309 144.5 C300 148.5 280 150 262 150 L205 150.5 C190 150.5 176 150 174 147.5 Z', '#dfe5ea', '#76828f', 121, 151)
    a.line('M174 147.5 C178 143.5 192 140.5 215 137 L296 127.5 L386 121', '#ccffffff', 1.8).line('M205 150 C250 149.5 285 148 305 143 L345 131', '#40303c4a', 1)
    if winglet: a.winglet('M376 121.8 C383 121 387 116 392 107 L396 107 C394.5 114 392 120 389 124 Z')
    for x, y, d in ((187, 154.5, 141.5), (251, 146.5, 134)):
        f = '%.2f '.__mod__; X = lambda v: f(x + v * e); Y = lambda v: f(y + v * e)
        a.p('M' + X(12) + Y(-8) + 'L' + X(30) + f(d - .5) + 'L' + X(62) + f(d + 2) + 'L' + X(54) + Y(-4) + 'Z', '#a9b4bf')
        a.p('M' + X(50) + Y(-3.4) + 'L' + X(61) + Y(0) + 'L' + X(50) + Y(3.4) + 'Z', '#4a535e')
        a.g('M' + X(22) + Y(-7.6) + 'L' + X(40) + Y(-6.4) + 'L' + X(53) + Y(-3.9) + 'L' + X(53) + Y(3.9) + 'L' + X(40) + Y(6.4) + 'L' + X(22) + Y(7.6) + 'Z', '#e3e7ea', '#69737e', y - 8 * e, y + 8 * e)
        a.line('M' + X(41) + Y(-6) + 'L' + X(41) + Y(6), '#50303c4a', 1)
        d = 'M' + X(0) + Y(-8.6) + 'C' + X(1.5) + Y(-10.4) + X(5) + Y(-10.9) + X(10) + Y(-10.8) + 'C' + X(19) + Y(-10.6) + X(26) + Y(-9.7) + X(31) + Y(-8.6) + 'L' + X(31) + Y(8.6) + 'C' + X(26) + Y(9.7) + X(19) + Y(10.4) + X(10) + Y(10.4) + 'C' + X(5) + Y(10.4) + X(1.5) + Y(10) + X(0) + Y(8.6) + 'C' + X(-1) + Y(4) + X(-1) + Y(-4) + X(0) + Y(-8.6) + 'Z'
        a.add('eng', a.path(d), a.x(x), a.y(y - 10.8 * e), a.x(x + 31 * e), a.y(y + 10.4 * e), 1)
        a.p('M' + X(0) + Y(-8.6) + 'C' + X(.8) + Y(-9.8) + X(2) + Y(-10.3) + X(3.4) + Y(-10.6) + 'C' + X(2.4) + Y(-4) + X(2.4) + Y(4) + X(3.4) + Y(10.2) + 'C' + X(2) + Y(10) + X(.8) + Y(9.6) + X(0) + Y(8.6) + 'C' + X(-1) + Y(4) + X(-1) + Y(-4) + X(0) + Y(-8.6) + 'Z', '#cfd7de')
        a.line(d, '#38303c4a', 1).line('M' + X(17) + Y(-10.3) + 'L' + X(17) + Y(10), '#28303c4a', 1)
    return a

def dreamlifter():
    """Boeing's 747 Large Cargo Freighter."""
    a = Trace(27, 562, 26, 169)
    body = NOSE.format('C90 100 98 101 104 101 C114 95 120 88 140 88 L362 88 C380 88 395 90 410 94 L470 107 C500 110 525 108 537 110 Q541 113 537 118 C530 124 500 132 470 139 L388 157 L126 157')
    fin = 'M436 100 L450 101 L537 27 L557 26 L526 118 L456 114 Z'
    a.add('fin').line('M543 42 L551 42 M541 42 L506 106', '#38000000').add('body')
    a.line('M388 88.6 L388 156.4', '#50384554', 1.2).line('M104 101 C101 107 101 113 105 118', '#40384554', 1.2).line('M101 116 L110 116 L110 132 L101 132 Z', '#70384554', 1.1)
    a.add('win', a.x(37), a.x(98), a.y(124), 4 * a.s, 1.7 * a.s, 2.7 * a.s)
    jumbo_front(a).add('text').add('reg'); jumbo_wing(a)
    o = a.done(body, fin, (27, 541, 88, 157), (450, 526, 103), (537, 27), (440, 124, 7)); o['t'] = [a.x(128), a.y(88), 69 * a.s, a.x(385)]
    return o

def jumbo(dash8=False, freighter=False, classic=False):
    """747-400 and 747-8, and the classic 747-200 with its short upper deck and plain wing tips. A freighter's upper deck is short."""
    m, n = (30, 41) if dash8 else (0, 0)  # How much longer it is in front of the wing, and in all.
    a = Trace(27, 562 + n, 24, 171)
    def at(v): return v + (m if v > 170 else 0) + (n - m if v > 400 else 0)
    a.x = lambda v, f=a.x: f(at(v))
    h = 205 if dash8 else 214  # Where the long upper deck ends. The short one is on NASA's N911NA too, and slopes down so gently that it reaches past the wing's front.
    hump = f'L144 100 C166 100.4 {169 if dash8 else 184} 108.4 {189 if dash8 else 217} 109' if freighter or classic else f'L{h - 22} 100 C{h - 4} 100 {h + 8} 109 {h + 34} 109'
    body = NOSE.format(f'C90 100 98 100 104 100 {hump} L430 109 L475 109.5 C505 110 525 109 537 111 Q541 114 537 119 C530 125 500 133 470 141 C440 150 415 157 392 157 L126 157')
    fin = 'M432 109.5 C442 108 448 106 453 102 L538 29 L557 28 L526 119 L456 116 Z'
    a.add('fin').line('M543 44 L551 44 M541 44 L506 108', '#38000000').add('body')
    for x in (101, 158, 262, 336, 424):
        if x == 101 or not freighter: a.line(f'M{x} 116.5 L{x + 7} 116.5 L{x + 7} 132 L{x} 132 Z', '#70384554', 1.1)
    if freighter: a.line('M402 118 L426 118 L426 142 L402 142 Z', '#60384554', 1.2).line('M56 111 C60 121 60 140 55 147', '#50384554', 1.1).p('M88 104 L90 104 L90 107 L88 107 Z M96 104 L98 104 L98 107 L96 107 Z', '#263442')
    else: a.add('win', a.x(88), a.x(142 if classic else h - 10), a.y(105.5), 3.6 * a.s, 1.7 * a.s, 2.6 * a.s)
    a.add('win', a.x(37), a.x(436), a.y(124), 3.6 * a.s, 1.7 * a.s, 2.8 * a.s)
    jumbo_front(a).add('text').add('reg'); jumbo_wing(a, dash8, not dash8 and not classic)
    o = a.done(body, fin, (27, 541, 100, 157), (450, 526, 109), (538, 28.5), (440, 124, 7)); o['r'] = [a.x(526), a.y(109), 48 * a.s]; o['t'] = [a.x(114), a.y(103.5 if freighter or classic else 109), 48 * a.s, a.x(300)]
    return o

def bonanza():
    """A36 Bonanza, from the maker's three-view drawing. Wheels up."""
    a = Trace(145, 835, 1122, 1362)
    body = 'M182 1258 C200 1253 240 1248 275 1243 L340 1206 C380 1202 420 1204 460 1208 L600 1220 L700 1229 L811 1242 C819 1248 817 1262 806 1270 L790 1274 L540 1318 C500 1326 460 1328 430 1329 L285 1330 C230 1328 200 1322 186 1304 Q180 1280 182 1258 Z'
    fin = 'M592 1221 L690 1220 C706 1218 716 1210 724 1197 L764 1134 Q771 1123 782 1124 L826 1130 Q832 1131 831 1138 L812 1246 L690 1236 Z'
    a.add('fin').line('M782 1133 L806 1135 L776 1238', '#48000000').add('body')
    a.glass('M277 1243 L338 1209 L346 1209 L308 1247 Z', 'M316 1252 L319 1244 L348 1213 Q352 1210 358 1210 L388 1210 Q392 1210 392 1215 L392 1247 Q392 1252 387 1252 Z', 'M396 1216 Q396 1211 401 1211 L440 1215 Q445 1216 445 1221 L445 1247 Q445 1252 440 1252 L401 1252 Q396 1252 396 1247 Z',
            'M458 1223 Q458 1218 463 1218 L490 1221 Q494 1222 494 1226 L494 1246 Q494 1251 489 1251 L463 1251 Q458 1251 458 1246 Z', 'M506 1230 Q506 1226 511 1227 L541 1230 Q545 1231 545 1235 L545 1246 Q545 1250 540 1250 L511 1250 Q506 1250 506 1246 Z')
    a.line('M394 1208 L394 1300 L452 1302 L452 1212 M452 1252 L452 1302 L552 1303 L552 1224 M272 1244 L272 1276 L190 1276', '#50384554', 1.1).p('M201 1283 L235 1283 L235 1301 L201 1299 Z', '#40303c4a').p('M183 1262 L192 1264 L192 1276 L183 1278 Z', '#27313c')
    a.add('text').add('reg').tailplane('M718 1246 C735 1240 770 1240 806 1242 L816 1245 L806 1248 C770 1251 735 1250 718 1246 Z', 1240, 1251)
    a.wing('M303 1307 C318 1300 325 1288 335 1278 C345 1268 360 1265 375 1265 L425 1270 C450 1286 470 1302 492 1318 L460 1321 C400 1319 340 1313 303 1307 Z', 'M303 1307 C318 1300 325 1288 335 1278 C345 1268 360 1265 375 1265 L425 1270', 1264, 1322)
    a.prop(181, 1271, 88, 15)
    return a.done(body, fin, (182, 816, 1204, 1330), (690, 812, 1226), (768, 1123), (600, 1268, 22))

def untilt(d, k):
    """Turns a path that was copied from a picture of a climbing plane level. k: how much lower the tail is, per step to the right."""
    v = re.findall(r'[A-Za-z]|-?[\d.]+', d); out, x = [], None
    for t in v:
        if t.isalpha(): out.append(t); x = None
        elif x is None: x = float(t); out.append(t)
        else: out.append('%.1f' % (float(t) - k * x)); x = None
    return ' '.join(out)

def beluga(xl=False):
    """Airbus' Beluga ST, from a photo of number 1, and BelugaXL, from one of number 6 landing."""
    k = .076 if xl else .034; T = lambda d: untilt(d, k)
    a = Trace(20, 1695, -77, 345) if xl else Trace(20, 1545, -25, 352)
    if xl:
        body = 'M25 285 C32 270 50 262 78 248 C95 225 130 180 160 145 C190 105 235 62 320 58 C400 60 480 72 560 80 L900 118 L1050 140 C1120 155 1180 178 1250 183 L1330 200 L1500 262 L1590 300 L1590 345 L1430 356 C1400 375 1300 400 1230 408 L1145 412 L900 398 L700 372 L525 350 L400 336 L100 329 C60 325 25 305 25 285 Z'
        fin_ = 'M1250 183 L1310 178 L1450 155 L1582 47 L1648 54 L1580 205 L1500 262 L1470 285 L1340 240 Z'
        far, plane_ = 'M1210 397 L1385 384 L1390 390 L1230 409 Z', 'M1420 345 C1440 318 1470 314 1495 324 L1592 308 L1590 320 L1500 345 L1430 362 Z'
        end = 'M1612 212 L1683 205 L1690 318 L1590 332 L1600 285 Z'
    else:
        body = 'M28 312 C34 300 50 290 72 276 L88 262 L103 250 C112 222 135 190 160 160 C190 125 230 85 280 72 C310 66 350 70 400 75 L700 92 L870 108 C950 118 1010 140 1080 165 C1130 185 1180 205 1240 228 L1400 272 C1432 280 1436 290 1425 297 L1230 345 C1180 360 1120 372 1040 379 L900 380 L700 368 L400 343 L150 352 C90 350 50 340 35 322 Z'
        fin_ = 'M1095 170 L1258 150 L1395 26 L1458 30 L1388 195 L1330 245 L1318 262 L1200 218 Z'
        far, plane_ = 'M1375 190 L1386 200 L1388 245 L1340 250 L1335 240 Z', 'M1275 292 C1280 280 1300 272 1345 282 L1446 252 L1450 264 L1360 290 L1300 302 Z'
        end = 'M1470 158 L1527 153 L1536 258 Q1536 266 1526 266 L1450 266 L1444 254 Z'
    a.g(T(far), '#c9d1d9', '#aab4be', 200, 400).add('fin').line(T('M1604 52 L1530 215' if xl else 'M1428 28 L1345 215'), '#38000000').add('body')
    a.line(T('M345 236 C400 248 470 262 560 270 M300 60 C340 140 350 220 325 240' if xl else 'M103 252 C150 268 210 268 245 256 L330 245 C345 190 345 120 335 71'), '#38384554', 1.3)
    if xl:
        a.p(T('M76 250 L104 251 L108 258 C180 266 250 258 330 232 L340 242 C270 272 190 283 107 271 L82 264 Z'), '#1d2733').line(T('M88 251 L90 266 M106 252 L108 270'), '#aab4be', 1.2)
        a.line(T('M326 230 L334 228 L342 243'), '#1d2733', 3).line(T('M372 230 C390 210 410 210 445 236 L456 242 M400 210 L418 207'), '#1d2733', 3.4)
    else: a.glass(T('M70 281 L84 270 L94 270 L92 284 Z'), T('M97 270 L120 270 L126 285 L96 284 Z')).line(T('M88 299 L123 299'), '#1d2733', 2)
    a.line(T('M1190 330 L1230 332' if xl else 'M415 274 L425 274 M441 275 L453 275'), '#60303c4a', 4).add('text').add('reg')
    a.g(T(plane_), '#f4f6f8', '#87929e', 200, 300).g(T(end), '#ffffff', '#c4ccd4', 80, 290).line(T(end), '#60303c4a', 1.2)
    if xl:
        a.wing(T('M590 298 C680 300 730 292 780 280 L1000 245 L1095 222 L1172 200 L1165 222 L1000 262 L930 322 L800 345 L720 330 L660 306 Z'), T('M590 298 C680 300 730 292 780 280 L1000 245 L1095 222 L1172 200'), 130, 290)
        a.winglet(T('M1095 223 C1120 215 1135 200 1150 186 L1178 186 L1166 222 Z'))
        a.jet_engine(T('M530 312 C560 302 640 302 690 312 L714 330 L706 380 C650 394 580 394 534 388 Q522 350 530 312 Z'), 527, 268, 714, 344, 14, (600,))
    else:
        a.wing(T('M600 280 C690 280 730 272 780 258 L1000 205 L1085 192 L1096 205 L960 255 L860 300 L820 325 L740 318 L690 298 Z'), T('M600 280 C690 280 730 272 780 258 L1000 205 L1085 192'), 160, 300)
        a.jet_engine(T('M536 286 C570 278 630 280 655 288 L662 350 C620 358 570 358 540 354 Q528 320 536 286 Z'), 534, 262, 662, 336, 12, (585,))
        a.p(T('M660 296 L720 316 L722 334 L664 346 Z'), '#4c5661').winglet(T('M1068 190 L1098 188 L1098 208 L1086 204 Z'))
    if xl: return a.done(T(body), T(fin_), (25, 1590, 40, 322), (1330, 1530, 110), (1582, -73), (1060, 240, 14))
    return a.done(T(body), T(fin_), (28, 1430, 62, 340), (1215, 1360, 182), (1395, -21), (1010, 282, 12))

# ------------------------------------------------------------ common small aircraft, each from a side view

def feet(a, *wheels):
    """Wheels in a picture's own numbers: x, y, radius, and where the leg meets the body."""
    for x, y, r, lx, ly in wheels: a.line('M%s %s L%s %s' % (lx, ly, x, y), STRUT, max(4, 7 * a.s)).circle(x, y, r, TIRE).circle(x, y, r * .42, HUB)
    return a

def pants(a, x, y, long, high):
    """A wheel in its cover."""
    a.circle(x, y + high * .25, high * .42, TIRE)
    return a.g('M%.1f %.1f C%.1f %.1f %.1f %.1f %.1f %.1f L%.1f %.1f C%.1f %.1f %.1f %.1f %.1f %.1f Z' % (x - long * .45, y, x - long * .4, y - high * .6, x, y - high * .6, x + long * .1, y - high * .4,
                x + long * .55, y + high * .05, x + long * .3, y + high * .4, x - long * .4, y + high * .4, x - long * .45, y), '#ffffff', '#93a0ad', y - high * .5, y + high * .4)

def two_seater():
    """Cessna 150 and 152."""
    a = Trace(20, 962, 12, 345)
    body = 'M56 167 C100 162 150 163 180 164 L222 128 L250 108 L400 108 L445 128 C465 140 475 158 487 171 L775 154 L902 190 L890 214 L830 232 L420 270 L215 268 L110 252 C85 245 65 215 58 206 Z'
    fin = 'M735 160 L772 153 C790 148 800 135 812 118 L868 26 Q874 18 884 18 L955 28 L935 95 L893 216 L850 222 L790 200 Z'
    a.add('fin').line('M922 24 L845 200', '#38000000').add('body').p('M22 188 L57 168 L59 206 Z', '#c8d0d8')
    a.glass('M182 163 L222 126 L236 124 L254 126 L246 152 Z', 'M268 136 L357 134 L359 178 L262 188 Z', 'M366 134 L443 130 C463 142 474 158 482 170 L370 178 Z')
    a.line('M260 132 L256 236 L356 230 L362 132 M166 164 L172 254', '#50384554', 1.2).add('text').add('reg')
    a.g('M748 206 C770 196 810 196 884 200 L890 206 L820 214 Z', '#ffffff', '#8b97a4', 196, 214)
    a.line('M243 244 L262 124', '#dfe5eb', 9 * a.s).line('M249 244 L268 124', '#55000000', 1)
    a.g('M228 112 C230 100 250 96 275 96 L350 102 C400 108 440 120 455 129 L440 131 L300 128 L245 124 Q230 120 228 112 Z', '#ffffff', '#93a0ad', 96, 131)
    feet(a, (128, 318, 21, 150, 258), (318, 317, 25, 345, 264)).prop(46, 187, 100, 16)
    return a.done(body, fin, (56, 900, 108, 270), (765, 892, 164), (868, 18), (610, 204, 24))

def seminole():
    """T-tailed twins: Piper Seminole, Beech Duchess, Diamond DA42 and DA62. Wheels up."""
    a = Trace(176, 838, 238, 470)
    body = 'M178 392 C182 380 215 362 260 352 L310 345 L345 322 C360 313 400 313 440 314 C520 316 570 330 620 342 L700 343 L805 352 L800 380 L750 395 L560 428 L380 428 L300 420 C240 415 190 408 178 392 Z'
    fin = 'M680 344 C705 338 716 320 728 300 L757 258 L772 250 L828 262 L805 352 L798 385 L755 395 L735 352 Z'
    a.add('fin').line('M806 266 L765 390', '#38000000').add('body')
    a.glass('M312 346 L346 323 L366 318 L354 356 L330 358 Z', 'M372 320 L424 318 L431 360 L362 360 Z', 'M440 321 L479 326 L484 361 L442 361 Z', 'M493 338 L526 350 L524 360 L493 360 Z')
    a.line('M434 318 L438 408 M368 320 L356 362', '#50384554', 1.2).add('text').add('reg')
    a.g('M748 260 C750 247 770 242 800 244 L836 257 L830 267 L795 264 Z', '#ffffff', '#8b97a4', 242, 267)
    n = 'M254 384 C260 370 290 362 320 364 L420 370 L500 384 L470 412 L380 414 L300 400 Q262 396 254 384 Z'
    a.add('eng', a.path(n), a.x(254), a.y(362), a.x(500), a.y(414), 1).line(n, '#50303c4a', 1.3).p('M256 386 L272 390 L274 396 L260 392 Z', '#27313c')
    a.wing('M378 412 C382 388 395 374 440 371 L480 376 L522 410 C500 424 420 429 385 424 Z', 'M378 412 C382 388 395 374 440 371 L480 376', 371, 428).prop(252, 382, 74, 12)
    return a.done(body, fin, (178, 804, 314, 428), (695, 804, 346), (765, 252), (610, 395, 18))

def navajo():
    """Piston and turboprop twins with a cabin: Navajo and Cheyenne, Cessna 340 to 441. Wheels up."""
    a = Trace(173, 842, 216, 482)
    body = 'M175 404 C185 386 240 370 305 361 L345 338 C360 329 400 326 440 326 L620 326 L700 331 L806 358 L800 373 L720 396 L640 420 C600 432 560 436 500 436 L300 436 C230 432 185 420 175 404 Z'
    fin = 'M680 331 C705 328 716 312 728 297 L787 226 Q792 220 802 220 L838 222 L820 290 L803 364 L770 362 L735 346 Z'
    a.add('fin').line('M824 224 L782 362', '#38000000').add('body')
    a.glass('M310 367 L348 341 L364 336 L352 374 Z', *['M%d 345 Q%d 339 %d 339 L%d 339 Q%d 339 %d 345 L%d 365 Q%d 371 %d 371 L%d 371 Q%d 371 %d 365 Z' % (x, x, x + 6, x + w - 6, x + w, x + w, x + w, x + w, x + w - 6, x + 6, x, x)
                                                                 for x, w in ((370, 26), (402, 30), (446, 38), (500, 38), (556, 30))], 'M607 345 L618 344 L632 354 L618 366 L607 365 Z')
    a.line('M546 334 L546 418 L592 414 L592 334 Z', '#50384554', 1.2).add('text').add('reg')
    a.g('M716 364 C735 353 780 353 808 357 L808 364 L760 373 Z', '#ffffff', '#8b97a4', 353, 373)
    n = 'M268 404 C275 388 320 384 380 386 L500 394 L560 408 L500 426 L400 430 L290 424 Q268 420 268 404 Z'
    a.add('eng', a.path(n), a.x(268), a.y(384), a.x(560), a.y(430), 1).line(n, '#50303c4a', 1.3).p('M270 408 L288 412 L290 420 L274 416 Z', '#27313c')
    a.wing('M388 422 C394 397 410 387 450 386 L490 392 L552 412 L500 426 Z', 'M388 422 C394 397 410 387 450 386 L490 392 L552 412', 386, 426).prop(270, 403, 68, 13)
    return a.done(body, fin, (175, 804, 326, 436), (700, 803, 338), (790, 220), (655, 400, 15))

def praetor():
    """Embraer's Legacy 450 and 500, Praetor 500 and 600."""
    a = Trace(131, 884, 308, 548)
    body = 'M133 498 C138 480 165 470 200 460 L225 440 C240 431 260 430 290 429 L640 424 L720 435 L808 435 C815 448 800 466 775 469 L640 506 L560 528 C480 540 400 535 350 519 L250 518 C190 518 140 520 133 498 Z'
    fin = 'M612 425 C660 418 700 395 720 370 C738 350 745 330 752 319 Q758 313 770 313 L868 313 C882 317 878 330 870 335 L845 338 C835 345 828 365 818 390 L796 440 L700 445 Z'
    a.add('fin').line('M822 340 L776 436', '#38000000').add('body').p('M330 520 C380 500 520 500 580 520 L540 532 C470 540 390 536 330 520 Z', '#18101820')
    a.glass('M203 461 L223 447 L242 446 L239 461 Z', 'M246 446 L262 446 L262 460 L243 461 Z').line('M288 436 Q288 432 292 432 L312 432 Q316 432 316 436 L316 498 L288 498 Z', '#803a4757', 1.3)
    for x in (333, 365, 393, 420, 448, 473, 512): a.round_windows(x, 1, 1, 457, 13, 15)
    a.add('text')
    a.g('M766 322 C790 314 840 312 880 317 L880 322 L840 332 L772 331 Z', '#ffffff', '#8b97a4', 312, 332)
    a.jet_engine('M598 430 C640 426 700 432 738 440 L736 468 L700 478 L610 476 Q594 476 594 466 L594 440 Q594 431 598 430 Z', 595, 429, 736, 477, 9, (680, 690)).add('reg')
    a.wing('M405 512 C412 501 440 496 500 492 L640 479 L664 462 L672 462 L655 486 L560 510 L450 522 Q410 520 405 512 Z', 'M405 512 C412 501 440 496 500 492 L640 479', 470, 522).winglet('M630 480 C645 476 655 468 664 460 L672 462 L656 488 L640 488 Z')
    return a.done(body, fin, (133, 806, 429, 519), (650, 800, 431), (756, 313), (655, 455, 13))

def hawker():
    """Hawker 700 to 900, once the British Aerospace 125."""
    a = Trace(20, 988, 34, 345)
    body = 'M22 262 C30 245 90 230 112 215 C130 195 150 185 172 178 C220 172 350 172 500 172 L600 176 L720 200 L842 226 C860 233 856 246 840 251 L700 290 L560 318 C480 322 430 318 410 308 L330 296 L150 290 C80 288 30 285 22 262 Z'
    fin = 'M592 174 L595 161 L690 160 C720 155 760 130 800 100 L860 56 Q880 38 905 38 L980 38 L945 92 L905 130 L850 228 L700 204 Z'
    a.add('fin').line('M946 42 L820 214', '#38000000').add('body').p('M400 306 C450 282 600 280 690 292 L560 318 C480 322 430 318 400 306 Z', '#18101820')
    a.glass('M118 215 L158 189 L164 213 L150 220 Z', 'M168 187 L208 186 Q213 186 213 191 L213 212 L170 214 Z').round_windows(342, 34.8, 6, 212, 17, 23)
    a.line('M234 214 Q234 202 254 202 Q276 202 276 214 L276 276 Q276 282 270 282 L240 282 Q234 282 234 276 Z', '#803a4757', 1.3).add('text')
    a.g('M806 98 C830 88 880 87 985 91 L987 96 L940 107 L880 106 Z', '#ffffff', '#8b97a4', 87, 107)
    a.jet_engine('M606 214 C630 205 690 206 730 212 L778 226 L778 266 L700 285 L612 282 Q602 250 606 214 Z', 604, 208, 776, 283, 14, (700,)).add('reg')
    a.wing('M400 300 C410 286 450 278 500 272 L628 254 L652 253 L640 268 L560 290 L450 307 Q405 308 400 300 Z', 'M400 300 C410 286 450 278 500 272 L628 254 L652 253', 253, 307)
    return a.done(body, fin, (22, 850, 172, 296), (700, 848, 190), (872, 40), (690, 247, 18))

def vision():
    """Cirrus Vision Jet: one engine on its back and a tail like a V."""
    a = Trace(22, 984, 200, 530)
    body = 'M24 420 C30 400 80 380 160 360 C200 320 260 292 330 288 C420 285 500 310 620 340 L800 350 L905 372 L962 398 L700 448 L560 470 C480 480 400 478 320 470 L150 460 C60 455 24 440 24 420 Z'
    fin = 'M805 352 C840 344 855 322 865 300 L898 220 Q904 204 922 204 L980 204 L978 240 L950 330 L935 372 L850 386 Z'
    a.add('fin').line('M958 208 L912 372', '#38000000').add('body')
    a.glass('M178 355 C200 330 230 312 280 312 C292 318 288 345 280 358 C250 366 210 366 178 355 Z').round_windows(330, 1, 1, 339, 48, 50).round_windows(400, 1, 1, 338, 42, 48).round_windows(467, 1, 1, 343, 34, 40)
    a.line('M308 312 Q312 304 330 304 L362 306 Q372 308 370 320 L362 420 L300 424 Z', '#803a4757', 1.3).add('text').add('reg')
    a.jet_engine('M520 266 C545 262 620 276 680 290 L755 312 L752 338 L680 340 L600 326 L526 306 Q514 286 520 266 Z', 518, 266, 754, 336, 14, ())
    a.g('M850 398 L950 372 L972 372 C982 384 982 400 974 410 L955 420 L900 411 Z', '#ffffff', '#8b97a4', 372, 420)
    a.wing('M368 458 C378 422 400 406 450 403 L510 402 C530 412 545 440 558 468 L470 480 L400 477 Z', 'M368 458 C378 422 400 406 450 403 L510 402', 402, 480)
    return feet(a, (139, 510, 17, 142, 462), (478, 508, 20, 452, 474)).done(body, fin, (24, 960, 288, 476), (825, 948, 358), (905, 204), (690, 412, 20))

def diamond():
    """Diamond DA40 and DA20: a slim tail boom and a T-tail."""
    a = Trace(20, 988, 214, 470)
    body = 'M52 304 C65 294 90 291 120 290 L190 291 C215 275 250 257 300 254 C360 250 420 255 460 275 C510 305 550 335 610 345 L780 343 L875 330 L882 386 L740 390 L520 372 L380 384 L250 388 L170 378 C120 360 90 345 70 334 L52 330 Z'
    fin = 'M740 346 C800 336 816 310 832 275 L850 228 Q854 218 868 218 L976 221 L968 345 L890 350 L882 394 L780 386 Z'
    a.add('fin').line('M930 224 L884 350', '#38000000').add('body').p('M22 317 L53 303 L53 331 Z', '#c8d0d8')
    a.glass('M196 293 C214 278 226 270 240 267 L228 300 L205 304 Z', 'M246 265 C280 256 320 255 345 257 L336 300 L237 303 Z', 'M353 257 C410 257 450 275 487 302 C470 313 400 311 344 305 Z').p('M88 304 L130 306 L128 314 L92 312 Z', '#27313c')
    a.line('M200 306 C300 316 420 318 500 310', '#50384554', 1.2).add('text').add('reg')
    a.g('M860 232 C868 219 900 215 986 221 L986 229 L900 237 Z', '#ffffff', '#8b97a4', 215, 237)
    a.line('M150 372 L108 430', '#dfe5eb', 10 * a.s).line('M325 380 L325 430', '#c3cbd3', 16 * a.s)
    pants(a, 130, 440, 92, 34); pants(a, 330, 436, 100, 40)
    a.wing('M268 352 C280 338 330 333 365 338 L446 398 L330 380 Q275 370 268 352 Z', 'M268 352 C280 338 330 333 365 338 L446 398', 333, 398).prop(48, 317, 90, 16)
    return a.done(body, fin, (52, 930, 254, 388), (785, 960, 346), (854, 218), (620, 365, 20))

def vans():
    """Van's RV kitplanes: a bubble canopy and a tail wheel."""
    a = Trace(50, 962, 322, 666)
    body = 'M90 434 C120 430 160 431 200 434 L290 437 C320 420 350 410 385 410 C440 412 490 440 540 455 L760 532 L870 545 L950 590 L955 621 L860 620 L500 590 L300 556 L220 548 C180 540 140 520 110 480 L88 466 Z'
    fin = 'M760 534 C785 530 800 500 815 460 L848 404 Q854 397 870 398 L950 428 L953 622 L850 602 Z'
    a.add('fin').line('M896 412 L868 612', '#38000000').add('body').p('M55 446 C65 436 80 434 91 433 L89 467 C75 462 62 455 55 446 Z', '#c8d0d8')
    a.glass('M290 438 C320 421 340 412 372 411 L360 460 L345 458 Z', 'M380 411 C430 412 490 440 532 457 L490 488 L373 463 Z').add('text').add('reg')
    a.line('M240 440 L232 546 M545 460 L540 592', '#50384554', 1.2)
    a.g('M768 552 L800 550 L922 578 L880 583 L790 562 Z', '#ffffff', '#8b97a4', 550, 583)
    a.line('M240 548 L262 612', '#dfe5eb', 11 * a.s); pants(a, 272, 630, 130, 46)
    a.line('M868 621 L940 648', '#8a95a2', 4).circle(946, 650, 10, TIRE)
    a.wing('M275 532 C300 520 350 522 400 536 L500 556 L496 590 L300 556 Q276 550 275 532 Z', 'M275 532 C300 520 350 522 400 536 L500 556', 520, 590).prop(92, 450, 126, 22)
    return a.done(body, fin, (90, 952, 410, 600), (770, 953, 540), (852, 398), (645, 548, 32))

def blackhawk():
    """Sikorsky's UH-60 and S-70."""
    a = Trace(148, 868, 100, 332)
    body = 'M217 278 C220 262 235 240 257 227 L290 220 L300 202 C330 194 360 194 384 186 L440 184 L480 192 L502 208 L600 230 L735 250 L790 270 L800 286 L700 292 L600 296 L500 319 L300 323 L235 316 C220 305 215 290 217 278 Z'
    fin = 'M725 250 L765 182 L798 160 L830 170 L802 216 L786 256 L800 286 L735 274 Z'
    a.p('M393 188 L399 170 L412 170 L418 188 Z', '#5c6773').add('fin').add('body')
    a.p('M300 206 L388 196 L470 194 L522 214 L430 226 L300 222 Z', '#28101820').p('M470 196 L500 208 L494 222 L466 216 Z', '#27313c')
    a.glass('M230 264 L262 233 L284 233 L281 268 L245 274 Z', 'M292 236 L320 236 L320 266 L290 268 Z').line('M328 230 L328 312 L416 312 L416 230 Z', '#803a4757', 1.3)
    a.glass('M338 240 L364 240 L364 268 L338 268 Z', 'M376 240 L408 240 L408 268 L376 268 Z').add('text').add('reg')
    a.g('M742 270 L806 254 L810 262 L752 279 Z', '#ffffff', '#8b97a4', 254, 279)
    feet(a, (352, 316, 15, 330, 296), (705, 316, 11, 680, 290))
    a.p('M150 191 L405 170 L712 153 L712 156 L405 177 L150 194 Z', '#d0cfd8e1').circle(803, 160, 56, '#40d5dde6').line('M750 160 L856 160 M803 107 L803 213', '#c8d1da', 5).circle(803, 160, 7, '#7a8592')
    return a.done(body, fin, (217, 798, 200, 320), (728, 798, 252), (785, 166), (620, 262, 16))

def utility(sky=False):
    """High-winged working twins on fixed wheels: the Twin Otter, and the Cessna SkyCourier with its T-tail."""
    L = 16.8 if sky else 15.8
    a = Draw(L, 6.1 if sky else 5.95)
    if sky:
        body = 'M.05 1.95 C.2 2.25 .9 2.55 1.6 2.66 L2.35 3.34 Q2.5 3.46 2.8 3.46 L10.4 3.46 L15.4 3.3 L15.6 3.0 L10.8 1.2 Q10.4 1.06 10.0 1.06 L1.6 1.06 C.7 1.1 .0 1.5 .05 1.95 Z'
        fin = 'M11.0 3.4 C12.4 3.46 13.0 3.7 13.6 4.4 L14.7 5.8 L16.5 5.8 L15.75 3.0 L14.6 2.7 Z'
    else:
        body = 'M.05 1.9 C.3 2.15 1.2 2.4 1.9 2.5 L2.7 3.12 Q2.9 3.24 3.2 3.24 L8.8 3.22 L14.9 3.02 L15.1 2.75 L9.6 1.32 Q9.2 1.22 8.8 1.22 L1.9 1.22 C.9 1.26 0 1.55 .05 1.9 Z'
        fin = 'M11.0 3.1 C12.0 3.14 12.5 3.3 12.9 3.8 L14.0 5.75 Q14.1 5.9 14.3 5.9 L15.4 5.9 Q15.6 5.9 15.6 5.7 L15.25 2.75 L14.0 2.5 Z'
    a.add('fin').line('M15.6 5.8 L15.0 2.9' if sky else 'M14.75 5.85 L14.4 2.8', '#38000000').add('body')
    if sky:
        a.glass('M1.72 2.64 L2.4 3.26 L2.72 3.28 L2.66 2.6 Z', 'M2.82 3.28 L3.4 3.28 L3.4 2.6 L2.78 2.6 Z').ovals(4.6, 9.6, 8, 2.72, .3, .44)
        a.line('M8.0 3.3 L8.0 1.24 L10.2 1.24 L10.2 3.3').line('M3.5 3.3 L3.5 1.2')
    else:
        a.glass('M1.98 2.46 L2.74 3.06 L3.0 3.08 L2.94 2.42 Z', 'M3.1 3.08 L3.75 3.08 L3.75 2.42 L3.06 2.42 Z')
        for i in range(7): x = 4.35 + i * .73; a.glass('M%.2f 2.94 L%.2f 2.94 L%.2f 2.5 L%.2f 2.5 Z' % (x, x + .44, x + .44, x))
        a.line('M3.86 3.1 L3.86 1.4').line('M8.3 3.1 L8.3 1.42 L9.55 1.6 L9.55 3.1')
    a.add('text').add('reg')
    if sky: a.g('M14.5 5.86 C14.6 6.06 15.0 6.1 15.4 6.08 L16.75 5.92 L16.75 5.82 L15.2 5.74 Z', '#ffffff', '#8b97a4', 6.1, 5.74)
    else: a.g('M12.9 3.42 C13.0 3.56 13.6 3.58 14.2 3.52 L15.5 3.42 L15.5 3.34 L13.6 3.28 Z', '#ffffff', '#8b97a4', 3.58, 3.28)
    top = 3.46 if sky else 3.24
    a.line('M%.2f 1.3 L6.2 %.2f' % (5.7, top), '#dfe5eb', 9).line('M%.2f 1.3 L6.27 %.2f' % (5.77, top), '#55000000', 1)
    a.g('M4.6 %.2f C4.64 %.2f 5.1 %.2f 5.7 %.2f L7.3 %.2f L7.3 %.2f L5.2 %.2f Z' % (top + .1, top + .32, top + .36, top + .34, top + .1, top, top - .02), '#ffffff', '#93a0ad', top + .36, top - .02)
    n = 'M3.12 %.2f C3.3 %.2f 3.9 %.2f 4.6 %.2f L6.6 %.2f L6.2 %.2f L4.2 %.2f C3.5 %.2f 3.1 %.2f 3.12 %.2f Z' % tuple(top + d for d in (-.1, .2, .26, .24, .06, -.14, -.52, -.5, -.36, -.1))
    a.add('eng', a.path(n), a.x(3.1), a.y(top + .26), a.x(6.6), a.y(top - .52), 1).line(a and n, '#50303c4a').p('M3.5 %.2f L4.0 %.2f L4.0 %.2f L3.6 %.2f Z' % (top - .34, top - .36, top - .46, top - .45), '#27313c')
    a.wheel(1.6, .36, (1.6, 1.24)).wheel(6.3, .46, (6.0, 1.24)).prop(3.05, top - .1, 1.38 if sky else 1.28, .34)
    return a.done(body, fin, (.05, 15.3, 1.06, 3.46) if sky else (.05, 15.0, 1.22, 3.24), (11.6, 15.6, 3.3) if sky else (11.6, 15.2, 3.05), (14.7, 5.8) if sky else (14.0, 5.9), (11.4, 2.5, .4))

def pc24():
    """Pilatus PC-24, from the maker's own side view. Wheels up."""
    a = Trace(56, 1040, 12, 300)
    body = 'M58 240 C62 226 90 212 120 201 L160 190 L212 162 C222 156 236 151 260 150 L640 150 C720 152 800 160 860 168 L930 172 C940 176 940 184 934 190 L905 222 L830 226 L735 238 L640 268 L590 280 L440 282 C420 276 400 268 370 262 L330 254 L150 252 C110 250 60 252 58 240 Z'
    fin = 'M672 152 L678 141 L790 133 C820 118 850 80 872 50 L890 30 Q896 22 910 22 L986 24 L966 90 L938 172 L934 190 L800 172 Z'
    a.add('fin').line('M948 38 L884 160', '#38000000').add('body').p('M425 266 C450 252 560 246 640 268 L590 280 L440 282 Z', '#18101820')
    a.glass('M160 190 L208 165 L222 164 L214 191 Z', 'M218 191 L226 164 L258 168 L250 191 Z')
    a.line('M291 166 Q291 162 295 162 L323 162 Q327 162 327 166 L327 238 Q327 242 323 242 L295 242 Q291 242 291 238 Z', '#803a4757', 1.3)
    for x in (367, 410, 453, 500, 538, 575): a.round_windows(x, 1, 1, 184, 17, 23)
    a.add('text')
    a.g('M886 36 C900 20 960 16 1024 26 L1032 32 L960 40 Z', '#ffffff', '#8b97a4', 18, 40)
    a.jet_engine('M682 154 C700 149 770 152 830 160 L826 186 L760 196 L690 196 Q678 180 682 154 Z', 681, 151, 830, 196, 10, (780,)).add('reg')
    a.wing('M428 262 C440 252 480 246 530 240 L590 227 L600 230 L586 246 L520 270 L450 276 Q428 272 428 262 Z', 'M428 262 C440 252 480 246 530 240 L590 227', 227, 276)
    return a.done(body, fin, (58, 930, 150, 268), (740, 940, 165), (890, 26), (752, 175, 13))

def hondajet():
    """HondaJet: its engines stand on posts above the wing."""
    a = Trace(0, 1130, 4, 292)
    body = 'M2 243 C40 232 90 214 135 194 L205 150 C225 142 250 140 300 139 L600 141 C700 144 780 150 850 146 L975 158 C978 166 972 176 962 184 L900 208 L800 232 L690 262 L600 280 C540 292 440 290 400 280 L200 284 C120 284 20 262 2 243 Z'
    fin = 'M820 150 C850 138 868 122 884 104 L952 30 Q962 18 980 18 L1054 18 L1020 90 L974 160 L966 182 L880 178 Z'
    a.add('fin').line('M1018 30 L928 150', '#38000000').add('body').p('M400 280 C440 262 600 258 690 262 L600 280 C540 292 440 290 400 280 Z', '#18101820')
    a.glass('M136 194 L190 158 L218 148 L186 190 Z', 'M190 192 L222 150 L262 152 C258 170 236 188 204 194 Z')
    a.line('M287 160 Q287 154 293 154 L324 154 Q330 154 330 160 L330 240 Q330 246 324 246 L293 246 Q287 246 287 240 Z', '#803a4757', 1.3).round_windows(359, 43.3, 4, 180, 22, 35).add('text')
    a.g('M955 18 C975 6 1040 4 1126 14 L1126 20 L1050 24 L960 24 Z', '#ffffff', '#8b97a4', 4, 24)
    a.g('M650 188 L735 186 L700 254 L612 252 Z', '#f4f6f8', '#aab4bf', 186, 254)
    a.jet_engine('M594 130 C620 122 700 124 775 138 L806 146 L804 176 L775 182 C720 194 640 196 600 190 Q584 160 594 130 Z', 590, 128, 806, 192, 13, (770,)).add('reg')
    a.wing('M484 262 C500 252 560 248 640 250 L765 256 L800 262 L760 268 L560 272 Q486 272 484 262 Z', 'M484 262 C500 252 560 248 640 250 L765 256', 248, 272).winglet('M765 264 C785 256 800 230 812 212 L834 210 L812 262 L790 268 Z')
    return a.done(body, fin, (2, 965, 140, 284), (840, 970, 156), (955, 24), (684, 160, 15))

def astar():
    """Airbus AS350 and AS355, now the H125."""
    a = Trace(48, 1148, 55, 338)
    body = 'M232 240 C234 222 250 208 272 196 L338 150 C350 144 366 142 384 141 L432 140 C438 124 446 117 460 116 L600 116 C616 118 624 126 628 144 L636 172 L720 172 L1050 180 L1122 196 L1120 202 L1000 212 L740 238 L640 252 L560 274 C500 284 430 284 360 278 C310 272 262 264 240 252 Z'
    fin = 'M1050 184 L1114 70 L1146 80 L1096 192 L1090 262 L1066 262 L1044 208 Z'
    a.p('M488 118 L494 74 L520 74 L526 118 Z', '#5c6773').add('fin').add('body')
    a.p('M430 144 L446 124 L540 120 L540 156 L440 150 Z M632 142 L664 138 L672 146 L670 162 L640 164 Z', '#28101820')
    a.glass('M268 212 L334 160 L332 176 L298 216 Z', 'M334 170 L346 164 L376 164 L366 212 L312 214 Z', 'M250 238 C254 228 270 226 292 230 L280 260 C262 260 250 250 250 238 Z', 'M312 222 L356 222 L356 244 L348 248 L304 248 Z', 'M392 166 L446 168 L448 204 L436 212 L382 210 Z')
    a.line('M378 160 L358 278 M452 160 L460 196 L438 274', '#803a4757', 1.3).add('text').add('reg')
    a.g('M890 196 L944 198 L944 210 L896 208 Z', '#ffffff', '#8b97a4', 196, 210)
    for x in (438, 562): a.line('M%d 276 L%d 326' % (x, x), '#8a95a2', 6)
    a.line('M322 296 Q336 318 378 328 L600 328', '#8a95a2', 7)
    a.p('M48 97 L506 74 L766 60 L766 63 L506 81 L48 100 Z', '#d0cfd8e1').circle(1026, 186, 78, '#40d5dde6').line('M1036 110 L1016 262', '#c8d1da', 5).circle(1026, 186, 8, '#7a8592')
    return a.done(body, fin, (240, 1122, 140, 280), (1052, 1098, 184), (1112, 72), (870, 194, 24))

def aw139():
    """Leonardo's AW139 with its sisters, and near enough for Sikorsky's S-76. Wheels up."""
    a = Trace(56, 1162, 34, 378)
    body = 'M120 344 C122 332 160 312 210 298 L274 246 L306 230 L372 206 L414 168 C440 160 480 158 520 162 L620 176 L712 196 L734 212 L950 218 L1000 214 L1066 240 L1060 252 L990 274 L736 314 L622 358 L600 368 L320 370 C240 368 170 362 128 354 Z'
    fin = 'M946 222 L1052 122 C1062 112 1100 112 1122 134 L1050 246 L1066 246 L1060 256 L990 262 L960 240 Z'
    a.p('M444 164 L438 124 L490 124 L488 164 Z', '#5c6773').add('fin').add('body')
    a.p('M372 208 L416 172 L520 170 L720 206 L722 232 L320 232 Z', '#1a101820').p('M560 186 L594 188 L594 224 L560 224 Z M676 198 L712 204 L714 222 L676 224 Z', '#27313c')
    a.glass('M214 302 L276 252 L280 256 L264 310 L244 312 Z', 'M290 236 L322 232 L318 244 L284 246 Z', 'M294 264 L316 262 L316 316 L278 316 Z', 'M206 350 L222 338 L246 338 L238 366 L208 362 Z', 'M268 330 L312 330 L312 346 L264 346 Z',
            'M340 264 L370 264 Q374 264 374 270 L374 310 Q374 316 368 316 L340 316 Q334 316 334 310 L334 270 Q334 264 340 264 Z', 'M400 264 L436 264 Q442 264 442 270 L442 310 Q442 316 436 316 L400 316 Q394 316 394 310 L394 270 Q394 264 400 264 Z', 'M472 264 L496 264 Q502 264 502 270 L502 310 Q502 316 496 316 L472 316 Q466 316 466 310 L466 270 Q466 264 472 264 Z')
    a.line('M326 236 L326 368 M382 252 L382 354 L510 354 L510 252 Z', '#803a4757', 1.3).add('text').add('reg')
    a.g('M744 238 L976 238 L976 248 L760 248 Z', '#ffffff', '#8b97a4', 238, 248)
    a.p('M56 184 L464 138 L960 72 L960 76 L464 147 L56 188 Z', '#d0cfd8e1').circle(1072, 134, 92, '#40d5dde6').line('M1044 46 L1100 222 M1160 100 L984 168', '#c8d1da', 5).circle(1072, 134, 10, '#7a8592')
    return a.done(body, fin, (120, 1066, 200, 370), (948, 1056, 222), (1056, 120), (650, 300, 26))

def tecnam():
    """Tecnam P2006T, a small twin with its engines under a high wing. Wheels up."""
    a = Trace(18, 1174, 56, 372)
    body = 'M18 328 C20 308 50 288 100 272 L250 206 L340 186 L560 190 L720 224 L880 244 L1140 250 L1130 290 L1060 304 L560 368 L200 368 L90 358 C50 354 18 344 18 328 Z'
    fin = 'M880 244 C930 244 960 220 986 190 L1066 82 C1080 64 1096 58 1112 58 L1174 58 L1140 248 L1130 280 L1060 282 L960 262 Z'
    a.add('fin').line('M1126 100 L1088 246', '#38000000').add('body')
    a.glass('M168 250 L250 208 L286 204 C284 230 268 252 246 254 Z', 'M264 280 C276 244 290 230 306 228 L326 228 Q332 228 332 236 L332 280 Z', 'M384 262 L386 250 L458 248 L460 262 Q440 270 400 270 Z', 'M486 236 L520 230 Q528 262 504 266 Q486 262 486 236 Z')
    a.line('M154 262 L154 336 M250 256 L252 340 L344 340 L346 230', '#50384554', 1.2).add('text').add('reg')
    n = 'M364 200 C380 188 420 186 470 192 L600 204 L560 224 L420 254 C396 258 384 250 380 236 Q362 220 364 200 Z'
    a.add('eng', a.path(n), a.x(364), a.y(186), a.x(600), a.y(256), 1).line(n, '#50303c4a', 1.3)
    a.g('M340 188 C350 176 400 176 460 174 C480 168 494 150 504 130 L548 106 L532 188 L600 204 L420 200 Z', '#ffffff', '#93a0ad', 110, 204)
    a.g('M1050 288 L1112 262 L1128 270 L1118 288 L1060 300 Z', '#ffffff', '#8b97a4', 262, 300).p('M320 200 L368 176 L380 196 L366 208 Z', '#c8d0d8').prop(362, 192, 96, 10)
    return a.done(body, fin, (18, 1140, 200, 368), (900, 1136, 246), (1080, 66), (700, 300, 26))

# ------------------------------------------------------------ vintage, aerobatic and farm aircraft, and gliders

def biplane(small=False):
    """Boeing Stearman, from its side drawing; small: Pitts Special. The wings take the paint's wing color."""
    a = Draw(7.7, 3.0, .1); w = lambda d, y0, y1: a.add('wl', a.path(d)).line(d, '#50303c4a', 1.2)
    # The wing and struts on the far side, then the fuselage.
    a.line('M1.75 1.2 L1.55 .34 L2.2 1.1', '#87929e', 6)
    if small:
        body = 'M.3 1.98 C.7 2.1 1.4 2.12 2.2 2.16 L3.0 2.26 L4.7 2.3 C5.3 2.2 6.2 1.94 7.0 1.78 L7.2 1.5 L6.6 1.34 L4.0 1.04 L1.4 .96 C.8 1.0 .5 1.1 .34 1.26 Z'
    else:
        body = 'M.66 2.02 L1.4 2.08 L2.6 2.14 L4.6 2.14 C5.3 2.06 6.3 1.88 7.0 1.78 L7.2 1.5 L6.6 1.36 L4.0 1.02 L1.5 .96 L.7 1.1 Z'
    fin = 'M6.1 1.84 C6.45 1.92 6.55 2.3 6.82 2.5 C7.05 2.66 7.42 2.62 7.56 2.3 C7.7 1.95 7.55 1.52 7.2 1.4 L6.8 1.44 Z'
    a.add('fin').line('M6.98 2.56 L6.94 1.44', '#38000000')
    if not small:
        a.p('M.26 1.98 L.72 2.06 L.72 1.06 L.26 1.12 Z', '#2c343d')
        for i in range(5): y = 1.17 + i * .19; a.g('M.22 %.3f L.6 %.3f L.6 %.3f L.22 %.3f Z' % (y + .15, y + .17, y, y + .02), '#98a3ae', '#3b454f', y + .17, y)
    a.add('body')
    if small: a.glass('M2.95 2.22 C3.2 2.56 3.7 2.68 4.1 2.6 C4.5 2.52 4.75 2.4 4.95 2.26 Z').p('M.42 1.86 L.62 1.9 L.62 1.5 L.42 1.5 Z', '#27313c')
    else:
        for x in (2.75, 3.75): a.p('M%.3f 2.14 L%.3f 2.14 C%.3f 1.98 %.3f 1.98 %.3f 2.14 Z' % (x, x + .7, x + .6, x + .1, x), '#3a2a20').glass('M%.3f 2.12 L%.3f 2.42 L%.3f 2.42 L%.3f 2.12 Z' % (x - .1, x + .06, x + .14, x + .1))
    a.line('M.9 1.95 L1.0 1.06 M2.2 2.12 L2.3 1.0', '#50384554', 1.2).add('text').add('reg')
    a.g('M6.0 1.72 C6.2 1.84 6.8 1.84 7.3 1.76 L7.3 1.68 L6.2 1.64 Z', '#ffffff', '#8b97a4', 1.84, 1.64)
    up, lo = ('M1.42 2.62 C1.46 2.78 1.8 2.84 2.2 2.82 C2.6 2.8 2.9 2.74 3.1 2.66 L3.1 2.6 C2.6 2.56 1.8 2.54 1.5 2.55 Q1.4 2.57 1.42 2.62 Z', 'M2.1 1.0 C2.14 1.14 2.5 1.2 2.9 1.18 C3.3 1.16 3.6 1.08 3.8 1.0 L3.8 .94 C3.3 .9 2.5 .9 2.2 .91 Q2.08 .94 2.1 1.0 Z')
    a.line('M1.7 2.56 L2.4 1.16 M2.75 2.6 L3.35 1.14 M2.75 2.6 L2.4 1.16 M1.75 2.56 L1.95 2.1 M2.6 2.6 L2.5 2.12', '#dfe5eb', 5).line('M1.7 2.56 L2.4 1.16 M2.75 2.6 L3.35 1.14', '#50303c4a', 1.2)
    w(up, 2.82, 2.55); w(lo, 1.18, .9)
    if small: a.wheel(1.6, .27, (1.95, 1.0), True)
    else: a.wheel(1.55, .34, (1.95, 1.0))
    a.line('M6.85 1.42 L7.1 1.2', '#87929e', 5).circle(7.12, 1.12, .11, TIRE).prop(.24, 1.56, 1.2 if not small else 1.02, .1 if not small else .2)
    return a.done(body, fin, (.3 if small else .66, 7.2, .96, 2.14), (6.2, 7.2, 1.78), (6.85, 2.55), (5.2, 1.52, .32))

def cropduster():
    """Air Tractor AT-802, from its side drawing; also for the other turbine farm aircraft."""
    a = Draw(10.9, 4.05, .1)
    body = 'M.62 2.86 C1.4 3.02 2.6 3.1 4.3 3.24 L4.95 3.84 Q5.05 3.92 5.25 3.92 L5.8 3.88 C6.2 3.8 6.5 3.6 7.0 3.4 L10.1 2.86 L10.2 2.2 L8.4 1.84 L6.0 1.5 L3.2 1.42 L1.6 1.86 C1.1 2.0 .74 2.16 .62 2.3 Z'
    fin = 'M8.6 3.1 C9.0 3.1 9.2 3.2 9.36 3.44 L9.84 3.98 L10.84 3.98 L10.72 2.2 L10.0 2.1 L9.3 2.4 Z'
    a.add('fin').line('M10.3 3.98 L10.18 2.2', '#38000000').add('body')
    a.glass('M4.5 3.26 L5.0 3.76 L5.1 3.78 L5.06 3.2 Z', 'M5.18 3.8 L5.72 3.78 L5.76 3.2 L5.16 3.2 Z', 'M5.84 3.76 C6.1 3.7 6.4 3.52 6.7 3.38 L5.88 3.24 Z')
    a.line('M1.8 3.02 L1.86 1.84 M4.2 3.22 L4.3 1.46 M5.1 3.18 L5.16 1.5 M5.8 3.2 L6.0 1.52', '#50384554', 1.2)
    a.p('M1.3 2.5 L2.7 2.42 Q2.86 2.42 2.84 2.3 L2.8 2.22 L1.3 2.3 Z', '#5c6570').p('M.66 2.44 L.9 2.46 L.9 2.24 L.66 2.3 Z', '#27313c').add('text').add('reg')
    a.g('M9.0 2.86 C9.3 2.98 10.0 2.98 10.7 2.9 L10.7 2.8 L9.3 2.76 Z', '#ffffff', '#8b97a4', 2.98, 2.76)
    a.line('M3.0 1.6 L2.6 .5', '#9aa5b1', 9)
    a.add('wl', a.path('M2.7 1.62 C2.76 1.82 3.3 1.9 3.9 1.88 C4.6 1.86 5.2 1.7 5.6 1.56 L5.6 1.48 C4.8 1.44 3.4 1.42 2.9 1.44 Q2.68 1.5 2.7 1.62 Z')).line('M2.7 1.62 C2.76 1.82 3.3 1.9 3.9 1.88 C4.6 1.86 5.2 1.7 5.6 1.56 L5.6 1.48 C4.8 1.44 3.4 1.42 2.9 1.44 Q2.68 1.5 2.7 1.62 Z', '#50303c4a', 1.2)
    a.line('M3.2 1.34 L5.9 1.3', '#87929e', 4).wheel(2.6, .43)
    a.line('M9.9 2.14 L10.2 1.7', '#87929e', 6).circle(10.24, 1.56, .17, TIRE).prop(.62, 2.56, 1.45, .28)
    return a.done(body, fin, (.62, 10.2, 1.42, 3.24), (8.9, 10.2, 2.9), (9.84, 3.98), (7.9, 2.3, .42))

def aerobat():
    """Extra 300 and the like, from its side drawing."""
    a = Draw(6.95, 2.35, .1)
    body = 'M.42 1.5 C.8 1.62 1.4 1.68 2.1 1.7 C2.6 1.98 3.1 2.08 3.6 2.02 C4.1 1.94 4.5 1.72 4.9 1.62 L6.3 1.42 L6.55 1.3 L6.5 1.08 L5.4 .96 C4.2 .82 2.6 .72 1.4 .76 C.9 .8 .5 .96 .42 1.14 Z'
    fin = 'M5.5 1.5 C5.75 1.5 5.86 1.6 5.92 1.76 L6.1 2.24 Q6.13 2.3 6.22 2.3 L6.7 2.3 Q6.8 2.3 6.8 2.2 L6.86 1.0 Q6.84 .92 6.7 .94 L6.46 1.04 L5.8 1.16 Z'
    a.add('fin').line('M6.32 2.3 L6.34 1.04', '#38000000').add('body')
    a.glass('M2.16 1.7 C2.6 1.94 3.1 2.02 3.56 1.96 C4.0 1.88 4.4 1.72 4.72 1.62 C4.0 1.58 2.9 1.6 2.16 1.7 Z').line('M3.1 1.99 L3.06 1.62', '#90dfe7ee', 3)
    a.line('M1.75 1.68 L1.8 .76 M4.9 1.6 L4.8 .92', '#50384554', 1.2).p('M.46 1.22 L.62 1.24 L.62 1.02 L.5 1.04 Z', '#27313c').add('text').add('reg')
    a.g('M5.5 1.34 C5.7 1.42 6.2 1.42 6.62 1.36 L6.62 1.3 L5.7 1.28 Z', '#ffffff', '#8b97a4', 1.42, 1.28)
    d = 'M1.86 1.14 C1.9 1.26 2.3 1.32 2.7 1.3 C3.1 1.28 3.5 1.2 3.7 1.12 L3.7 1.08 C3.2 1.04 2.4 1.02 2.0 1.04 Q1.84 1.07 1.86 1.14 Z'
    a.line('M1.95 .8 L1.62 .4', '#dfe5eb', 6).add('wl', a.path(d)).line(d, '#50303c4a', 1.2).wheel(1.6, .19, None, True)
    a.line('M6.3 1.02 L6.62 .72', '#87929e', 4).circle(6.64, .66, .08, TIRE).prop(.42, 1.32, .98, .18)
    return a.done(body, fin, (.42, 6.55, .74, 1.72), (5.6, 6.55, 1.45), (6.1, 2.3), (4.95, 1.18, .28))

def skymaster():
    """Cessna 337: a propeller at each end of the cabin and two tail booms. Wheels up."""
    a = Draw(9.07, 2.6, .05)
    body = 'M.36 1.06 C.5 1.16 .9 1.2 1.5 1.24 L2.05 1.66 Q2.2 1.76 2.4 1.76 L4.3 1.78 C4.9 1.76 5.3 1.6 5.7 1.34 L5.84 1.1 L5.78 .8 C5.2 .4 4.4 .1 3.6 .06 L1.5 .04 C.9 .08 .5 .26 .4 .52 Z'
    boom = ' M3.3 1.7 L4.6 1.72 L8.3 1.6 L8.4 1.42 L8.2 1.36 L4.6 1.5 L3.3 1.56 Z'
    fin = 'M7.1 1.62 C7.5 1.66 7.6 1.74 7.75 1.92 L8.3 2.5 Q8.36 2.56 8.46 2.56 L8.96 2.56 Q9.04 2.56 9.02 2.46 L8.62 1.4 L8.5 1.0 Q8.46 .94 8.36 .96 L7.9 1.3 L7.3 1.4 Z'
    a.add('fin').line('M8.62 2.54 L8.26 1.2', '#38000000').add('body').line(boom.strip(), '#38303c4a', 1.2)
    a.glass('M1.64 1.26 L2.08 1.6 L2.24 1.64 L2.2 1.2 Z', 'M2.34 1.64 L3.0 1.64 L3.02 1.14 L2.3 1.16 Z', 'M3.12 1.6 L3.7 1.58 L3.74 1.12 L3.12 1.14 Z', 'M3.84 1.46 L4.3 1.44 C4.46 1.36 4.5 1.24 4.52 1.12 L3.84 1.12 Z')
    a.line('M2.28 1.14 L2.3 .3 L3.04 .28 L3.06 1.12 M1.5 1.22 L1.54 .06 M4.8 1.66 L4.9 .26', '#50384554', 1.2).p('M.42 .92 L.6 .94 L.6 .62 L.44 .64 Z', '#27313c').p('M4.3 1.78 L4.4 2.0 L5.0 1.96 L5.1 1.7 Z', '#c8d0d8').add('text').add('reg')
    a.line('M2.45 .3 L2.75 1.72', '#dfe5eb', 7).line('M2.5 .3 L2.8 1.72', '#55000000', 1)
    a.g('M2.3 1.84 C2.34 1.98 2.6 2.02 2.95 2.02 C3.4 2.02 3.9 1.92 4.2 1.8 L4.2 1.76 C3.6 1.74 2.8 1.72 2.45 1.75 Q2.3 1.77 2.3 1.84 Z', '#ffffff', '#93a0ad', 2.02, 1.72)
    a.g('M7.8 1.5 C8.0 1.56 8.6 1.56 9.0 1.5 L9.0 1.44 L8.0 1.42 Z', '#ffffff', '#8b97a4', 1.56, 1.42)
    a.prop(.36, .8, .97, .2)
    x, y, h = a.x(5.82), a.y(.96), .16 * a.s; a.steps += prop(x + h, y, .97 * a.s, h)[:-1]  # The rear one, its spinner pointing back.
    a.steps.append(['g', P('M{} {} C{} {} {} {} {} {} C{} {} {} {} {} {} Z', x - .6, y - h, x + h * .8, y - h * .9, x + h * 1.6, y - h * .4, x + h * 1.6, y, x + h * 1.6, y + h * .4, x + h * .8, y + h * .9, x - .6, y + h), '#dbe1e7', '#737f8c', y - h, y + h])
    r = a.done(body + boom, fin, (.36, 5.84, .04, 1.76), (7.5, 8.4, 1.6), (8.3, 2.56), (4.7, .62, .26))
    return r

def ercoupe():
    """Ercoupe: a bubble canopy, a low wing and two round fins."""
    a = Draw(6.35, 1.95, .08)
    body = 'M.34 1.36 C.5 1.44 .9 1.48 1.7 1.52 C2.0 1.78 2.3 1.88 2.6 1.88 C2.95 1.88 3.2 1.72 3.5 1.54 L5.8 1.34 L5.95 1.22 L5.8 1.1 L3.4 .7 L1.4 .62 C.8 .66 .42 .8 .36 1.0 Z'
    fin = 'M5.5 1.2 C5.5 1.6 5.62 1.86 5.86 1.88 C6.12 1.88 6.3 1.6 6.3 1.24 C6.3 .9 6.14 .68 5.9 .68 C5.66 .7 5.5 .9 5.5 1.2 Z'
    a.add('body').add('fin').line('M5.98 1.86 L5.98 .7', '#38000000')
    a.glass('M1.76 1.52 C2.0 1.74 2.14 1.8 2.3 1.83 L2.28 1.46 Z', 'M2.38 1.84 C2.7 1.86 2.96 1.78 3.14 1.62 L3.3 1.48 L2.36 1.46 Z')
    a.line('M1.56 1.5 L1.6 .64 M2.2 1.44 L2.3 .7 M3.3 1.46 L3.3 .72', '#50384554', 1.2)
    for x in (.62, .84): a.line('M%.3f 1.3 L%.3f 1.16' % (x, x + .02), '#70101820', 4)
    a.add('text').add('reg').line('M1.42 .72 L1.3 .3', '#9aa5b1', 6)
    d = 'M1.7 .84 C1.76 .98 2.1 1.02 2.5 1.0 C2.9 .98 3.3 .9 3.5 .82 L3.5 .78 C3.0 .72 2.2 .7 1.85 .73 Q1.68 .77 1.7 .84 Z'
    a.add('wl', a.path(d)).line(d, '#50303c4a', 1.2).wheel(1.24, .2, (1.3, .7)).wheel(2.75, .22, (2.7, .76)).prop(.34, 1.18, .9, .14)
    return a.done(body, fin, (.34, 5.95, .62, 1.54), (5.6, 6.2, .72), (5.75, 1.88), (4.55, 1.12, .24))

def glider():
    """Schleicher ASK 21, a two-seat glider, from its three-view drawing."""
    a = Draw(8.35, 1.72)
    body = 'M.0 .52 C.06 .66 .4 .84 .9 .96 C1.5 1.14 2.1 1.2 2.7 1.18 C3.4 1.16 3.9 1.0 4.5 .86 L7.4 .74 L7.7 .6 L7.4 .48 L5.2 .52 C4.4 .5 3.6 .26 2.8 .14 C2.0 .04 1.2 .12 .6 .28 C.2 .38 .0 .44 .0 .52 Z'
    fin = 'M6.7 .76 C7.05 .78 7.16 .84 7.22 .98 L7.54 1.56 L8.2 1.56 L8.22 1.5 L8.12 .34 L7.9 .3 L7.4 .5 Z'
    a.add('fin').line('M7.92 1.56 L7.74 .36', '#38000000').add('body')
    a.glass('M.62 .84 C1.0 1.0 1.4 1.1 1.66 1.12 L1.62 .74 C1.2 .7 .86 .74 .62 .84 Z', 'M1.72 1.13 C2.1 1.17 2.5 1.16 2.86 1.1 L2.96 .92 L2.7 .78 L1.7 .75 Z')
    a.add('text').add('reg')
    a.g('M7.36 1.58 C7.5 1.66 7.9 1.66 8.32 1.6 L8.32 1.56 L7.5 1.54 Z', '#ffffff', '#8b97a4', 1.66, 1.54)
    d = 'M2.84 .98 C2.9 1.1 3.2 1.14 3.5 1.12 C3.8 1.1 4.0 1.04 4.14 .98 L4.14 .95 C3.8 .9 3.2 .9 2.96 .92 Q2.82 .94 2.84 .98 Z'
    a.g(d, '#ffffff', '#93a0ad', 1.14, .9).line(d, '#50303c4a', 1.1).circle(3.4, .14, .14, TIRE).circle(1.1, .1, .09, TIRE).circle(7.86, .3, .07, TIRE)
    return a.done(body, fin, (0, 7.7, .06, 1.18), (6.9, 7.8, .76), (7.54, 1.56), (5.75, .56, .2))

# ------------------------------------------------------------ classics and warbirds, from side drawings. Wheels up.

def _wing(a, d, tip=None):
    """A wing in the paint's wing color, or the usual gray."""
    return a.g(d, '#eef2f5', '#7f8b97', *tip).line(d, '#50303c4a', 1.2)
def _radial(a, x, y, r, long, tail, prop_r):
    """A round engine in front of its nacelle. x: its front; tail: how much further the nacelle runs to a point."""
    n = 'M%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f L%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f L%.3f %.3f C%.3f %.3f %.3f %.3f %.3f %.3f Z' % (
        x, y + r * .8, x + r * .1, y + r, x + r * .3, y + r, x + r * .5, y + r, x + long, y + r * .9, x + long + tail * .5, y + r * .8, x + long + tail * .8, y + r * .4, x + long + tail, y,
        x + long + tail * .7, y - r * .7, x + long + tail * .3, y - r * .95, x + long, y - r * .95, x + r * .5, y - r, x + r * .3, y - r, x + r * .1, y - r, x, y - r * .8)
    a.add('eng', a.path(n), a.x(x), a.y(y + r), a.x(x + long + tail), a.y(y - r), 1).line(n, '#50303c4a', 1.2)
    a.p('M%.3f %.3f L%.3f %.3f L%.3f %.3f L%.3f %.3f Z' % (x, y + r * .8, x + r * .14, y + r * .84, x + r * .14, y - r * .84, x, y - r * .8), '#2c343d')
    return a.line('M%.3f %.3f L%.3f %.3f' % (x + r * 1.5, y + r * .97, x + r * 1.5, y - r * .97), '#50303c4a', 1.4).prop(x, y, prop_r, r * .24)

def dc3():
    a = Draw(19.65, 5.5)
    body = 'M0 1.7 C.02 2.2 .5 2.5 1.1 2.66 L1.75 3.06 C2.1 3.2 2.6 3.24 3.2 3.24 L11.0 3.22 C13.5 3.14 16.0 2.8 18.4 2.4 L19.5 2.16 L19.4 1.98 C17.0 1.56 14.0 .9 11.5 .72 L3.4 .7 C1.6 .74 .1 1.1 0 1.7 Z'
    fin = 'M13.6 2.98 C14.8 2.96 15.5 3.06 15.9 3.5 L16.9 5.0 C17.1 5.34 17.4 5.44 17.7 5.44 C18.2 5.44 18.44 5.2 18.5 4.8 L18.9 2.3 L18.2 2.0 L16.2 2.4 Z'
    a.add('fin').line('M17.62 5.44 L17.5 2.3', '#38000000').add('body')
    a.glass('M1.14 2.62 L1.72 2.98 L1.96 3.02 L1.9 2.56 Z', 'M2.02 3.04 L2.5 3.08 L2.5 2.56 L1.98 2.56 Z')
    for i in range(7): x = 4.1 + i * 1.14; a.glass('M%.3f 2.6 L%.3f 2.6 L%.3f 2.14 L%.3f 2.14 Z' % (x, x + .56, x + .56, x))
    a.line('M12.5 2.86 L12.5 1.06 L13.7 1.2 L13.7 2.8 Z M3.0 3.2 L3.0 .76', '#50384554', 1.2).add('text').add('reg')
    a.line('M17.7 1.76 L18.1 1.26', '#87929e', 6).circle(18.14, 1.12, .24, TIRE)
    a.g('M15.9 2.5 C16.4 2.66 17.8 2.68 19.2 2.5 L19.2 2.4 L16.6 2.34 Z', '#ffffff', '#8b97a4', 2.68, 2.34)
    _wing(a, 'M4.6 1.02 C4.9 1.4 6.2 1.62 7.4 1.72 L9.6 1.94 L9.9 1.84 L9.2 1.36 L8.6 .9 L5.2 .82 Q4.6 .86 4.6 1.02 Z', (1.94, .82))
    a.circle(4.75, .62, .56, TIRE).circle(4.75, .62, .22, HUB)
    _radial(a, 2.5, 1.2, .74, 1.5, 3.2, 1.75)
    return a.done(body, fin, (0, 19.4, .7, 3.24), (15.0, 18.7, 2.8), (17.0, 5.44), (15.2, 2.0, .5))

def beech18():
    a = Draw(10.7, 3.05)
    body = 'M0 1.3 C.1 1.52 .7 1.72 1.5 1.9 L2.15 2.4 C2.4 2.54 2.8 2.58 3.3 2.58 L5.6 2.5 C7.2 2.4 8.8 2.1 10.0 1.84 L10.4 1.7 L10.3 1.52 C8.8 1.3 7.2 .84 6.0 .74 L2.4 .72 C1.1 .78 .05 .96 0 1.3 Z'
    fin = 'M9.35 1.75 C9.35 2.4 9.55 2.96 9.95 2.98 C10.4 3.0 10.66 2.5 10.66 1.85 C10.66 1.2 10.4 .9 10.0 .92 C9.6 .94 9.35 1.25 9.35 1.75 Z'
    a.add('body').add('fin').line('M10.1 2.96 L10.12 .94', '#38000000')
    a.glass('M1.56 1.9 L2.14 2.34 L2.34 2.38 L2.28 1.84 Z', 'M2.4 2.4 L3.1 2.42 L3.14 1.82 L2.36 1.84 Z')
    for i in range(3): x = 3.6 + i * .78; a.glass('M%.3f 2.3 L%.3f 2.3 L%.3f 1.82 L%.3f 1.82 Z' % (x, x + .56, x + .56, x))
    a.line('M6.1 2.34 L6.1 .94 L6.8 1.02 L6.8 2.28 Z', '#50384554', 1.2).add('text').add('reg')
    a.g('M8.9 1.84 C9.2 1.96 9.8 1.96 10.3 1.86 L10.3 1.78 L9.2 1.74 Z', '#ffffff', '#8b97a4', 1.96, 1.74)
    _wing(a, 'M2.6 .96 C2.8 1.2 3.6 1.32 4.4 1.36 L5.6 1.42 L5.7 1.34 L5.2 1.06 L4.9 .84 L2.9 .8 Q2.6 .84 2.6 .96 Z', (1.42, .8))
    a.line('M8.8 1.3 L9.0 .92', '#87929e', 5).circle(9.02, .84, .14, TIRE)
    _radial(a, 1.35, 1.08, .56, 1.0, 1.9, 1.2)
    return a.done(body, fin, (0, 10.4, .72, 2.58), (9.4, 10.5, 1.8), (9.8, 2.98), (7.7, 1.6, .32))

def mustang():
    a = Draw(9.83, 3.5, .1)
    body = 'M.52 2.0 C1.2 2.16 2.4 2.24 3.4 2.3 L3.9 2.3 C4.1 2.62 4.5 2.78 4.9 2.76 C5.4 2.72 5.8 2.42 6.4 2.24 L8.9 1.9 L9.2 1.7 L9.1 1.5 L7.4 1.14 L6.3 .94 L6.1 .6 C5.6 .42 4.9 .46 4.5 .68 L4.1 .96 L1.6 1.16 C1.0 1.26 .6 1.42 .52 1.56 Z'
    fin = 'M6.9 2.14 C7.6 2.12 7.9 2.2 8.05 2.4 L8.4 2.86 Q8.46 2.92 8.56 2.92 L9.2 2.92 Q9.32 2.92 9.36 2.8 L9.78 1.6 Q9.8 1.46 9.66 1.42 L9.1 1.36 L8.2 1.6 Z'
    a.add('fin').line('M8.94 2.92 L8.98 1.44', '#38000000').add('body')
    a.glass('M3.84 2.3 L4.14 2.62 L4.26 2.66 L4.22 2.28 Z', 'M4.32 2.68 C4.7 2.76 5.2 2.68 5.7 2.32 L4.3 2.28 Z').line('M5.5 2.28 L5.7 .76 M3.3 2.26 L3.4 1.04', '#50384554', 1.2)
    a.p('M4.3 .86 L4.54 .7 L4.5 .98 L4.3 1.04 Z', '#27313c').line('M1.2 1.94 L2.5 1.98', '#80202830', 5).add('text').add('reg')
    a.g('M8.0 1.86 C8.3 1.98 8.8 1.98 9.4 1.9 L9.4 1.82 L8.3 1.76 Z', '#ffffff', '#8b97a4', 1.98, 1.76)
    _wing(a, 'M2.5 1.22 C2.7 1.42 3.6 1.5 4.3 1.5 L5.6 1.46 L5.7 1.38 L5.0 1.18 L2.8 1.08 Q2.46 1.12 2.5 1.22 Z', (1.5, 1.08))
    a.prop(.52, 1.78, 1.68, .24)
    return a.done(body, fin, (.52, 9.2, .96, 2.3), (7.9, 9.3, 1.95), (8.4, 2.92), (7.05, 1.62, .34))

def texan():
    a = Draw(8.84, 2.85, .1)
    body = 'M1.3 2.02 L2.3 2.1 L2.6 2.44 Q2.7 2.52 2.9 2.52 L4.9 2.5 C5.3 2.44 5.5 2.24 6.0 2.1 L7.8 1.8 L8.1 1.6 L7.9 1.4 C6.6 1.1 5.4 .82 4.4 .76 L2.3 .74 L1.3 .86 Z'
    fin = 'M6.7 1.98 C7.0 2.0 7.1 2.1 7.24 2.36 C7.4 2.7 7.6 2.82 7.86 2.82 C8.3 2.8 8.6 2.4 8.74 1.9 C8.82 1.6 8.7 1.4 8.4 1.36 L7.8 1.4 Z'
    a.add('fin').line('M7.84 2.82 L7.9 1.4', '#38000000').add('body')
    a.glass('M2.36 2.1 L2.64 2.42 L2.9 2.45 L2.9 2.08 Z', 'M2.98 2.45 L3.7 2.45 L3.7 2.08 L2.98 2.08 Z', 'M3.78 2.45 L4.4 2.44 L4.4 2.08 L3.78 2.08 Z', 'M4.48 2.44 L4.9 2.43 C5.2 2.36 5.4 2.22 5.6 2.12 L4.48 2.08 Z')
    a.line('M3.34 2.46 L3.34 2.08 M4.1 2.46 L4.1 2.08', '#90dfe7ee', 2.5).line('M2.0 2.06 L2.0 .78 M5.0 2.06 L5.1 .86', '#50384554', 1.2).add('text').add('reg')
    a.g('M7.0 1.74 C7.2 1.84 7.8 1.84 8.3 1.78 L8.3 1.7 L7.3 1.66 Z', '#ffffff', '#8b97a4', 1.84, 1.66)
    _wing(a, 'M1.9 .96 C2.0 1.16 2.8 1.22 3.4 1.22 L4.8 1.16 L4.8 1.08 L4.0 .84 L2.1 .8 Q1.86 .84 1.9 .96 Z', (1.22, .8))
    a.line('M7.5 1.3 L7.7 1.0', '#87929e', 5).circle(7.74, .92, .15, TIRE)
    n = 'M.38 1.9 C.44 2.06 .6 2.08 .8 2.08 L1.42 2.06 L1.42 .84 L.8 .8 C.6 .8 .44 .84 .38 1.0 Z'
    a.add('eng', a.path(n), a.x(.38), a.y(2.08), a.x(1.42), a.y(.8), 1).line(n, '#50303c4a', 1.2).p('M.38 1.9 L.5 1.94 L.5 .96 L.38 1.0 Z', '#2c343d').prop(.38, 1.44, 1.32, .14)
    return a.done(body, fin, (.4, 8.0, .74, 2.1), (6.9, 8.4, 1.85), (7.5, 2.82), (6.1, 1.5, .32))

def albatros():
    """Aero L-39, a jet trainer."""
    a = Draw(12.13, 3.9)
    body = 'M0 1.36 C.8 1.62 1.8 1.86 2.7 2.0 C3.2 2.44 3.9 2.62 4.6 2.62 C5.6 2.6 6.2 2.36 6.9 2.24 L9.0 2.14 L10.9 2.0 L11.0 1.36 L9.4 1.0 C8.0 .76 6.0 .66 4.4 .7 C2.6 .76 .8 1.02 0 1.24 Z'
    fin = 'M8.4 2.16 C9.0 2.18 9.3 2.3 9.55 2.6 L10.5 3.78 Q10.58 3.86 10.7 3.86 L11.7 3.86 Q11.82 3.86 11.8 3.74 L11.36 1.9 L10.8 1.6 L9.6 1.9 Z'
    a.p('M10.9 1.92 L11.3 1.86 L11.3 1.46 L10.9 1.42 Z', '#5c6570').add('fin').line('M11.24 3.86 L10.92 2.0', '#38000000').add('body')
    a.glass('M2.74 1.98 C3.0 2.24 3.3 2.4 3.6 2.48 L3.6 1.92 Z', 'M3.68 2.5 C4.0 2.57 4.3 2.57 4.6 2.56 L4.6 1.92 L3.68 1.92 Z', 'M4.7 2.56 C5.3 2.52 5.7 2.36 6.0 2.2 L5.9 1.94 L4.7 1.92 Z')
    a.p('M5.96 2.04 C6.2 2.1 6.4 2.1 6.56 2.08 L6.5 1.34 C6.3 1.34 6.1 1.42 5.96 1.56 Z', '#1c252f').line('M6.56 2.08 L6.5 1.34', '#dfe5eb', 3).line('M8.7 2.12 L8.8 .92 M2.3 1.9 L2.4 .8', '#50384554', 1.2).add('text').add('reg')
    a.g('M10.0 1.9 C10.3 2.02 11.0 2.04 12.0 1.96 L12.0 1.88 L10.4 1.82 Z', '#ffffff', '#8b97a4', 2.04, 1.82)
    _wing(a, 'M4.4 .84 C4.7 1.0 5.6 1.06 6.4 1.06 L7.6 1.02 L7.6 .94 L6.8 .82 L4.7 .74 Q4.36 .76 4.4 .84 Z', (1.06, .74))
    w = 'M4.9 .98 C5.2 1.12 5.6 1.14 6.4 1.12 C7.2 1.1 7.8 1.0 8.1 .96 C7.6 .82 7.0 .8 6.4 .8 C5.6 .8 5.2 .84 4.9 .98 Z'
    a.add('wl', a.path(w)).line(w, '#50303c4a', 1.1)
    return a.done(body, fin, (0, 11.0, .7, 2.2), (9.1, 11.2, 2.1), (10.4, 3.86), (7.7, 1.62, .4))

def mu2():
    a = Draw(12.01, 3.75)
    body = 'M0 .9 C.4 1.24 1.2 1.5 2.0 1.68 L2.8 2.26 C3.0 2.38 3.3 2.42 3.7 2.42 L8.2 2.36 C9.4 2.26 10.4 2.04 11.3 1.86 L11.7 1.7 L11.6 1.54 C10.4 1.3 9.0 .8 7.8 .54 L2.2 .48 C1.0 .52 .1 .64 0 .9 Z'
    fin = 'M8.5 2.3 C9.0 2.28 9.4 2.34 9.7 2.64 L10.5 3.62 Q10.6 3.7 10.74 3.7 L11.6 3.7 Q11.74 3.7 11.72 3.58 L11.5 1.6 L10.2 1.8 Z'
    a.add('fin').line('M11.2 3.7 L11.0 1.8', '#38000000').add('body')
    a.glass('M2.1 1.68 L2.8 2.18 L3.04 2.24 L2.96 1.62 Z', 'M3.12 2.24 L3.6 2.24 L3.62 1.66 L3.06 1.64 Z')
    a.ovals(4.4, 7.4, 5, 1.7, .4, .44).line('M7.7 2.24 L7.7 .7 L8.5 .86 L8.5 2.2 Z', '#50384554', 1.2).add('text').add('reg')
    a.g('M9.8 1.94 C10.1 2.06 10.9 2.06 11.9 1.98 L11.9 1.9 L10.3 1.86 Z', '#ffffff', '#8b97a4', 2.06, 1.86)
    a.g('M4.4 .98 C5.0 1.1 6.6 1.1 7.4 .92 L7.6 .7 L7.0 .42 L4.8 .42 C4.4 .5 4.2 .8 4.4 .98 Z', '#f4f6f8', '#8b97a4', 1.1, .42)
    _wing(a, 'M3.7 2.5 C3.8 2.68 4.6 2.74 5.2 2.74 L6.6 2.62 L6.6 2.54 L6.0 2.4 L3.9 2.4 Q3.66 2.42 3.7 2.5 Z', (2.74, 2.4))
    n = 'M2.5 2.34 C2.7 2.5 3.2 2.54 3.8 2.54 L5.6 2.5 L6.2 2.36 L5.4 2.06 C4.4 1.86 3.2 1.86 2.6 2.02 Z'
    a.add('eng', a.path(n), a.x(2.5), a.y(2.54), a.x(6.2), a.y(1.86), 1).line(n, '#50303c4a', 1.2).p('M2.54 2.06 L2.86 2.04 L2.84 1.94 L2.56 1.98 Z', '#27313c').prop(2.5, 2.2, 1.24, .17)
    t = 'M4.0 2.66 C4.4 2.84 5.0 2.86 5.6 2.82 C6.2 2.78 6.6 2.7 6.9 2.64 C6.4 2.52 5.8 2.48 5.2 2.48 C4.6 2.48 4.2 2.54 4.0 2.66 Z'
    a.add('wl', a.path(t)).line(t, '#50303c4a', 1.1)
    return a.done(body, fin, (0, 11.7, .48, 2.42), (9.1, 11.5, 2.2), (10.5, 3.7), (9.5, 1.62, .4))

def avanti():
    """Piaggio P180: a small wing at the nose, propellers behind the main one."""
    a = Draw(14.41, 3.4)
    body = 'M0 .92 C.6 1.16 1.3 1.44 1.9 1.72 C2.7 2.1 3.6 2.3 4.8 2.32 L7.6 2.3 C9.4 2.22 11.4 1.96 13.0 1.66 L13.3 1.5 L13.1 1.36 C11.4 1.06 9.6 .62 8.0 .54 L3.2 .54 C1.6 .58 .2 .72 0 .92 Z'
    fin = 'M10.3 2.06 C10.8 2.08 11.2 2.2 11.5 2.5 L12.2 3.16 Q12.3 3.24 12.44 3.24 L13.9 3.24 L13.86 3.08 L13.3 2.8 L12.9 1.4 L11.6 1.6 Z'
    a.add('fin').line('M13.0 3.22 L12.6 1.6', '#38000000').add('body')
    a.glass('M1.8 1.66 C2.2 1.86 2.6 2.02 3.0 2.1 L3.0 1.6 C2.6 1.56 2.1 1.56 1.8 1.66 Z')
    a.ovals(4.5, 8.3, 7, 1.66, .3, .4).line('M3.4 2.1 L3.4 .8 L4.1 .8 L4.1 2.14 Z', '#50384554', 1.2).add('text').add('reg')
    a.g('M.8 .94 C1.0 1.06 1.4 1.06 1.9 .98 L1.9 .9 L1.0 .86 Z', '#ffffff', '#8b97a4', 1.06, .86)
    a.g('M12.0 3.3 C12.3 3.4 13.2 3.4 14.38 3.28 L14.38 3.22 L12.4 3.18 Z', '#ffffff', '#8b97a4', 3.4, 3.18).g('M11.4 1.2 L12.8 .92 L13.0 1.0 L12.6 1.3 Z', '#ffffff', '#8b97a4', 1.3, .92)
    _wing(a, 'M7.6 1.3 C7.8 1.46 8.6 1.5 9.2 1.48 L10.0 1.42 L10.0 1.36 L9.4 1.26 L7.8 1.2 Q7.56 1.22 7.6 1.3 Z', (1.5, 1.2))
    n = 'M6.5 1.36 C6.6 1.62 7.0 1.7 7.6 1.72 L9.2 1.68 L10.0 1.54 L10.0 1.2 L9.0 1.02 C8.0 .96 7.0 1.0 6.6 1.12 Z'
    a.add('eng', a.path(n), a.x(6.5), a.y(1.72), a.x(10.0), a.y(.96), 1).line(n, '#50303c4a', 1.2).p('M6.5 1.36 L6.62 1.44 L6.7 1.12 L6.6 1.12 Z', '#27313c')
    pusher(a, 10.0, 1.37, 1.08, .17)
    return a.done(body, fin, (0, 13.3, .54, 2.32), (11.0, 12.9, 2.0), (12.2, 3.24), (11.1, 1.52, .3))

def pusher(a, x, y, r, h):
    """A propeller behind what drives it, its spinner pointing back."""
    x, y, h = a.x(x), a.y(y), h * a.s; a.steps += prop(x + h, y, r * a.s, h)[:-1]
    a.steps.append(['g', P('M{} {} C{} {} {} {} {} {} C{} {} {} {} {} {} Z', x - .6, y - h, x + h * .8, y - h * .9, x + h * 1.6, y - h * .4, x + h * 1.6, y, x + h * 1.6, y + h * .4, x + h * .8, y + h * .9, x - .6, y + h), '#dbe1e7', '#737f8c', y - h, y + h])

def longez():
    """Rutan's Long-EZ and its relatives: a small wing at the nose, fins at the tips of the main one."""
    a = Draw(5.15, 2.4)
    body = 'M0 .98 C.3 1.16 .8 1.34 1.2 1.42 C1.5 1.66 1.9 1.74 2.3 1.72 C2.8 1.68 3.2 1.56 3.7 1.5 L4.06 1.4 L4.1 1.06 L3.8 .8 C3.0 .6 1.8 .6 1.1 .68 C.5 .76 .1 .86 0 .98 Z'
    fin = 'M3.9 .98 L4.3 1.1 L4.72 2.3 Q4.76 2.36 4.84 2.36 L5.06 2.36 Q5.14 2.36 5.12 2.28 L4.86 .98 L4.6 .72 L4.4 .74 Z'
    a.line('M.6 .8 L.56 .3', '#9aa5b1', 6).circle(.55, .16, .15, TIRE).add('body')
    a.glass('M1.28 1.42 C1.6 1.62 1.9 1.68 2.1 1.67 L2.08 1.36 Z', 'M2.16 1.67 C2.5 1.66 2.8 1.58 3.04 1.48 L2.9 1.34 L2.16 1.35 Z').add('text').add('reg')
    a.g('M.5 1.2 C.56 1.28 .8 1.28 1.02 1.22 L1.02 1.17 L.6 1.14 Z', '#ffffff', '#8b97a4', 1.28, 1.14).line('M2.6 .7 L2.9 .3', '#dfe5eb', 7).wheel(2.95, .17, None, True)
    pusher(a, 4.08, 1.22, .82, .12); a.steps.append(['fin'])
    _wing(a, 'M2.3 1.0 C2.5 1.12 3.2 1.14 3.8 1.08 L4.7 .92 L4.7 .84 L3.8 .84 L2.5 .9 Q2.26 .94 2.3 1.0 Z', (1.14, .84))
    return a.done(body, fin, (0, 4.1, .62, 1.72), (4.2, 4.86, 1.0), (4.72, 2.36), (3.35, 1.2, .2))

def balloon():
    """A hot air balloon. As wide as the card has room for its height."""
    a = Draw(36, 21, 0); X = 18
    k = lambda d: re.sub(r'(-?[\d.]+) (-?[\d.]+)', lambda m: '%.3f %.3f' % (X + float(m[1]), float(m[2])), d)
    body = k('M0 20.9 C5.0 20.9 8.6 17.6 8.6 13.4 C8.6 9.6 5.4 7.2 2.0 4.2 L-2.0 4.2 C-5.4 7.2 -8.6 9.6 -8.6 13.4 C-8.6 17.6 -5.0 20.9 0 20.9 Z')
    a.add('body').line(k('M0 20.9 C-3.4 19.4 -3.8 9.4 -.7 4.2 M0 20.9 C3.4 19.4 3.8 9.4 .7 4.2 M0 20.9 C-8.0 18.6 -6.4 10.0 -1.5 4.2 M0 20.9 C8.0 18.6 6.4 10.0 1.5 4.2'), '#38101820', 1.6)
    a.line(k('M-1.9 4.2 L-.9 1.9 M1.9 4.2 L.9 1.9 M-.6 4.2 L-.5 1.9 M.6 4.2 L.5 1.9'), '#c8d1d9', 2).p(k('M-1.0 1.9 L1.0 1.9 L.9 .2 L-.9 .2 Z'), '#8a5a32').line(k('M-1.05 1.86 L1.05 1.86'), '#5a3820', 5).line(k('M-.95 1.3 L.95 1.3 M-.92 .75 L.92 .75'), '#6b4424', 2).p(k('M-.4 3.0 L0 4.1 L.4 3.0 Z'), '#f6a821')
    return a.done(body, k('M-.1 12.0 L.1 12.0 L.1 11.9 Z'), (X - 8.6, X + 8.6, 4.2, 20.9), (X - .1, X + .1, 11.9), (X, 12.0), (X, 6.0, .1))

def huey():
    """Bell's UH-1, 205, 212 and 412 on skids."""
    a = Draw(13.7, 4.75, 2.6)
    body = 'M.02 1.42 C.1 1.75 .5 1.98 .95 2.1 L1.6 2.72 C1.8 2.86 2.1 2.9 2.5 2.92 L2.9 2.96 C3.1 3.4 3.4 3.52 3.9 3.54 L5.4 3.5 C6.0 3.4 6.4 3.2 6.9 2.94 L11.6 2.72 L12.0 2.72 L11.9 2.3 L6.9 1.72 C6.3 1.4 5.9 .92 5.3 .72 L1.3 .7 C.6 .78 .0 1.06 .02 1.42 Z'
    fin = 'M11.0 2.62 L11.7 2.8 L12.85 4.5 L13.5 4.42 L12.5 2.44 L11.6 2.24 Z'
    a.p('M3.95 3.5 L4.02 4.1 L4.3 4.1 L4.4 3.5 Z', '#5c6773').add('fin').add('body')
    a.p('M3.2 3.3 L3.7 3.36 L3.7 3.06 L3.1 3.02 Z M5.5 3.44 L6.3 3.3 L6.3 3.0 L5.5 3.06 Z', '#38424d').line('M2.6 2.93 L5.9 2.94 C6.5 2.9 7 2.8 7.6 2.76', '#803a4757')
    a.glass('M1.0 2.08 L1.62 2.66 L1.9 2.74 L1.78 1.96 L1.2 1.88 Z', 'M.24 1.5 L.86 1.6 L.92 1.12 L.5 1.1 Z', 'M2.02 2.74 L2.66 2.76 L2.66 1.86 L1.94 1.92 Z', 'M2.92 2.62 L3.36 2.62 L3.36 1.94 L2.92 1.94 Z', 'M3.62 2.64 L4.3 2.64 L4.3 1.94 L3.62 1.94 Z', 'M4.46 2.64 L5.14 2.62 L5.14 1.94 L4.46 1.94 Z')
    a.line('M1.96 2.8 L1.8 .74 M2.78 2.86 L2.78 .74 M3.48 2.8 L3.48 .76 L5.3 .76 L5.3 2.8 Z', '#803a4757').add('text').add('reg')
    a.g('M9.3 2.46 L10.5 2.52 L10.5 2.42 L9.4 2.34 Z', '#ffffff', '#8b97a4', 2.52, 2.34)
    skids(a, 1.0, 5.0, [(1.9, 1.75), (4.4, 4.55)], .74); tailrotor(a, 13.0, 4.0, .74); blades(a, 4.16, 4.22, 11.4, -2.5)
    return a.done(body, fin, (0, 11.9, .7, 2.94), (11.4, 12.4, 2.7), (12.85, 4.5), (8.3, 2.28, .3))

def s92():
    """Sikorsky's S-92, near enough for the S-61, the Super Puma and other big ones on wheels."""
    a = Draw(17.6, 5.3, 1.6)
    body = 'M.02 1.45 C.1 1.8 .6 2.1 1.2 2.34 L1.95 2.9 C2.3 3.12 2.7 3.2 3.2 3.22 L3.9 3.3 C4.2 3.9 4.7 4.12 5.4 4.14 L8.2 4.06 C9.2 3.9 9.8 3.5 10.6 3.22 L15.2 2.9 L15.6 2.5 L15.3 2.2 L12.0 1.72 C11.2 1.2 10.6 .84 9.8 .76 L1.7 .72 C.8 .78 .0 1.05 .02 1.45 Z'
    fin = 'M14.3 2.8 C14.8 2.9 15.0 3.1 15.3 3.5 L16.6 5.1 L17.5 5.14 L16.5 3.0 L15.7 2.2 L14.8 2.1 Z'
    a.p('M6.2 4.1 L6.28 4.6 L6.72 4.6 L6.8 4.1 Z', '#5c6773').add('fin').add('body')
    a.p('M4.5 3.86 L5.2 3.94 L5.2 3.5 L4.4 3.46 Z M8.4 3.98 L9.2 3.76 L9.2 3.4 L8.4 3.46 Z', '#38424d').line('M3.6 3.26 L9.8 3.3 L11.4 3.1', '#803a4757')
    a.glass('M1.3 2.34 L2.0 2.84 L2.3 2.92 L2.2 2.2 L1.6 2.1 Z', 'M2.42 2.94 L3.1 2.96 L3.1 2.16 L2.34 2.18 Z', 'M.5 1.5 L1.1 1.6 L1.16 1.2 L.7 1.16 Z')
    for i in range(6): x = 4.0 + i * .95; a.glass('M%.2f 2.72 L%.2f 2.72 L%.2f 2.14 L%.2f 2.14 Z' % (x, x + .6, x + .6, x))
    a.line('M3.5 3.0 L3.5 .82 L4.75 .82 L4.75 3.0 Z', '#803a4757').add('text').add('reg')
    a.p('M7.0 1.5 C7.1 1.62 7.4 1.66 7.8 1.66 L10.3 1.6 L10.9 1.4 L10.2 .84 L7.6 .8 Q6.9 .84 7.0 1.5 Z', '#20ffffff').p('M6.98 1.1 L10.55 1.1 L10.2 .84 L7.6 .8 Q7.0 .84 6.98 1.1 Z', '#28101820').line('M7.0 1.5 C7.1 1.62 7.4 1.66 7.8 1.66 L10.3 1.6 L10.9 1.4 L10.2 .84 L7.6 .8 Q6.9 .84 7.0 1.5 Z', '#40303c4a', 1.2)
    a.g('M15.9 4.0 L17.5 4.16 L17.5 4.04 L16.1 3.84 Z', '#ffffff', '#8b97a4', 4.16, 3.84)
    a.wheel(2.3, .3, (2.3, .8)).wheel(9.1, .36, (9.1, .86)); tailrotor(a, 16.9, 4.35, .93); blades(a, 6.5, 4.72, 15.0, -1.5)
    return a.done(body, fin, (0, 15.4, .74, 3.24), (14.7, 15.8, 2.8), (16.6, 5.1), (12.3, 2.5, .34))

def chinook():
    """Boeing's CH-47 and 234 and their smaller cousin the CH-46: two rotors, the rear one on a tower."""
    a = Draw(19.0, 6.4, 3.0)
    body = 'M.02 1.7 C.1 2.1 .5 2.5 .9 2.9 L1.3 3.7 C1.5 4.1 1.9 4.24 2.5 4.24 L3.4 4.2 C4.0 4.1 4.2 3.6 4.7 3.44 L12.2 3.42 L15.0 3.2 L15.3 2.7 L13.7 1.5 C13.2 1.06 12.8 .8 12.2 .76 L1.6 .78 C.7 .84 .0 1.2 .02 1.7 Z'
    fin = 'M9.7 3.3 C10.6 3.4 10.9 3.7 11.1 4.3 L11.5 5.3 C11.7 5.64 12.2 5.72 12.8 5.72 L14.2 5.7 C14.8 5.6 15.1 5.3 15.2 4.9 L15.5 3.3 L15.0 2.6 L11.0 2.9 Z'
    a.p('M2.45 4.2 L2.5 4.66 L2.9 4.66 L2.95 4.2 Z M13.2 5.7 L13.26 6.1 L13.66 6.1 L13.7 5.7 Z', '#5c6773').add('fin').add('body')
    a.glass('M.62 2.42 L1.0 2.98 L1.6 3.0 L1.5 2.26 L.9 2.2 Z', 'M1.74 3.0 L2.4 3.0 L2.4 2.2 L1.64 2.24 Z', 'M.2 1.8 L.8 1.9 L.86 1.4 L.4 1.36 Z').ovals(4.4, 10.6, 5, 2.5, .42, .42)
    a.line('M2.7 3.1 L2.7 1.0 L3.6 1.0 L3.6 3.1 Z', '#803a4757').line('M4.4 3.36 L11.6 3.36', '#803a4757').add('text').add('reg')
    n = 'M4.5 1.5 L12.4 1.46 L12.9 1.2 L12.2 .8 L4.6 .8 L4.3 1.1 Z'
    a.p(n, '#20ffffff').p('M4.35 1.0 L12.6 1.0 L12.2 .8 L4.6 .8 Z', '#30101820').line(n, '#50303c4a', 1.2)
    e = 'M11.2 4.36 C11.24 4.66 11.5 4.74 11.9 4.74 L13.6 4.66 L13.9 4.34 L13.6 4.02 L11.9 3.96 C11.4 3.96 11.2 4.1 11.2 4.36 Z'
    a.add('eng', a.path(e), a.x(11.2), a.y(4.74), a.x(13.9), a.y(3.96), 1).line(e, '#50303c4a', 1.2).p('M11.2 4.36 C11.22 4.6 11.32 4.66 11.5 4.7 L11.5 4.0 C11.3 4.04 11.22 4.12 11.2 4.36 Z', '#4a5561')
    a.wheel(4.1, .34, (4.1, .85)).wheel(11.6, .34, (11.6, .85))
    blades(a, 13.46, 6.16, 18.8, 8.1); blades(a, 2.7, 4.74, 10.6, -2.95)
    return a.done(body, fin, (0, 15.2, .76, 3.42), (10.6, 15.2, 3.4), (11.5, 5.72), (8.4, 1.86, .4))

def icon():
    """Icon's A5: a boat hull, a high wing, the propeller behind it. Near enough for the Searey."""
    a = Draw(7.0, 2.6)
    body = 'M0 1.0 C.5 1.24 1.1 1.4 1.6 1.5 C2.0 1.86 2.4 2.0 2.9 2.02 L3.7 1.96 C4.2 1.8 4.4 1.4 4.8 1.26 L6.3 1.12 L6.4 .96 L4.6 .62 L3.7 .4 L1.5 .42 C.8 .5 .2 .76 0 1.0 Z'
    fin = 'M5.2 1.16 C5.6 1.2 5.8 1.4 5.95 1.7 L6.25 2.34 Q6.3 2.42 6.4 2.42 L6.95 2.44 L6.6 1.0 L5.9 .9 Z'
    a.add('fin').line('M6.72 2.42 L6.4 1.02', '#38000000').add('body')
    a.glass('M1.66 1.5 C2.0 1.78 2.3 1.9 2.66 1.94 L2.66 1.32 L1.7 1.36 Z', 'M2.76 1.94 L3.2 1.92 C3.5 1.8 3.6 1.6 3.66 1.4 L2.76 1.32 Z')
    a.line('M.3 .94 C1.4 1.0 3.0 .96 4.8 1.0', '#50384554', 1.4).add('text').add('reg')
    a.g('M2.1 .72 C2.3 .84 3.4 .86 4.1 .76 L4.0 .62 L2.4 .58 Z', '#ffffff', '#8b97a4', .86, .58).line('M2.1 .72 C2.3 .84 3.4 .86 4.1 .76 L4.0 .62 L2.4 .58 Z', '#50303c4a', 1.1)
    a.wheel(.95, .15, (.95, .6)).wheel(3.0, .17, (2.9, .62))
    n = 'M2.7 2.06 C2.8 2.3 3.2 2.4 3.7 2.38 L4.3 2.24 L4.3 2.02 L3.8 1.84 L2.9 1.9 Z'
    a.add('eng', a.path(n), a.x(2.7), a.y(2.4), a.x(4.3), a.y(1.84), 1).line(n, '#50303c4a', 1.2)
    pusher(a, 4.3, 2.0, .56, .1); a.g('M6.0 2.5 L6.95 2.5 L6.98 2.42 L6.1 2.38 Z', '#ffffff', '#8b97a4', 2.5, 2.38)
    _wing(a, 'M2.5 1.98 C2.7 2.12 3.2 2.14 3.6 2.08 L4.2 1.96 L4.1 1.9 L2.8 1.9 Q2.48 1.9 2.5 1.98 Z', (2.14, 1.9))
    return a.done(body, fin, (0, 6.3, .4, 1.5), (5.6, 6.5, 1.14), (6.25, 2.42), (5.0, .92, .2))

def lake():
    """The Lake amphibians: the engine stands on a pylon and pushes."""
    a = Draw(7.9, 3.42)
    body = 'M0 1.16 C.3 1.36 .9 1.42 1.5 1.46 L2.0 1.84 C2.2 1.96 2.4 2.0 2.7 2.0 L3.2 1.98 C3.6 1.9 3.8 1.62 4.3 1.5 L7.0 1.3 L7.1 1.1 L5.0 .72 L3.9 .46 L1.7 .5 C.9 .62 .2 .86 0 1.16 Z'
    fin = 'M6.0 1.34 L6.35 1.44 L6.95 2.7 Q7.0 2.78 7.1 2.78 L7.72 2.78 L7.3 1.1 L6.8 1.04 Z'
    a.add('fin').line('M7.4 2.76 L7.0 1.14', '#38000000').add('body')
    a.glass('M1.56 1.46 L2.02 1.8 L2.24 1.88 L2.2 1.42 Z', 'M2.32 1.9 L2.9 1.9 L2.92 1.42 L2.3 1.42 Z', 'M3.02 1.88 L3.3 1.84 C3.5 1.74 3.6 1.6 3.68 1.46 L3.02 1.42 Z')
    a.line('M.2 1.06 C1.6 1.1 3.4 1.06 5.0 1.0', '#50384554', 1.4).add('text').add('reg')
    a.p('M3.0 1.96 L3.3 2.36 L3.9 2.36 L3.7 1.7 Z', '#c8d0d8').line('M3.0 1.96 L3.3 2.36 M3.7 1.7 L3.9 2.36', '#50303c4a', 1.2)
    n = 'M2.7 2.46 C2.74 2.66 3.0 2.76 3.4 2.76 L4.1 2.66 L4.4 2.54 L4.4 2.38 L3.9 2.26 L3.0 2.22 Q2.7 2.28 2.7 2.46 Z'
    a.add('eng', a.path(n), a.x(2.7), a.y(2.76), a.x(4.4), a.y(2.22), 1).line(n, '#50303c4a', 1.2).p('M2.7 2.46 L2.8 2.62 L2.86 2.62 L2.86 2.28 L2.8 2.28 Z', '#27313c')
    pusher(a, 4.4, 2.46, .92, .12)
    a.g('M6.5 1.9 L7.6 1.98 L7.6 1.9 L6.6 1.82 Z', '#ffffff', '#8b97a4', 1.98, 1.82)
    a.wheel(.95, .17, (.95, .7)).wheel(3.5, .22, (3.4, .7))
    _wing(a, 'M2.6 1.02 C2.8 1.18 3.4 1.2 4.0 1.14 L4.7 1.04 L4.7 .98 L4.0 .92 L2.9 .92 Q2.56 .94 2.6 1.02 Z', (1.2, .92))
    return a.done(body, fin, (0, 7.1, .48, 1.5), (6.3, 7.1, 1.36), (6.95, 2.78), (5.55, 1.12, .2))

def gyro():
    """A gyrocopter: an open pod, an engine behind it, a rotor nobody drives."""
    a = Draw(5.1, 2.85, .9)
    body = 'M0 .72 C.4 1.0 .9 1.14 1.3 1.2 L1.9 1.16 L2.4 1.5 C2.6 1.6 2.8 1.6 2.95 1.5 L3.1 1.0 L2.9 .56 L1.6 .42 C.9 .42 .3 .52 0 .72 Z'
    fin = 'M3.95 .74 L4.1 1.4 Q4.14 1.5 4.24 1.52 L4.9 1.6 L5.05 .72 L4.7 .54 L4.1 .54 Z'
    a.line('M2.8 .6 L4.2 .5 L4.9 .56', '#8a95a2', 7).add('fin').line('M4.6 1.56 L4.6 .58', '#38000000')
    a.p('M2.5 1.4 L2.42 2.55 L2.6 2.6 L2.86 1.4 Z', '#c8d0d8').line('M2.5 1.4 L2.42 2.55 L2.6 2.6 L2.86 1.4 Z', '#50303c4a', 1.2)
    a.p('M2.7 1.3 L3.3 1.26 L3.34 .84 L2.9 .8 Z', '#4a5561').circle(3.06, 1.05, .12, '#c4202e')
    a.p('M1.5 1.12 L1.7 1.5 L1.92 1.5 L1.98 1.1 Z', '#27313c').circle(1.72, 1.66, .14, '#e9edf1').add('body').p('M.98 1.12 L1.26 1.6 L1.36 1.6 L1.42 1.18 Z', '#a0b9cbd8').line('M.98 1.12 L1.26 1.6', '#dfe7ee', 1.4).add('text').add('reg')
    pusher(a, 3.36, 1.1, .8, .07)
    a.wheel(.7, .17, (.8, .5)).wheel(2.4, .2, (2.3, .5)); blades(a, 2.5, 2.68, 5.0, -.85)
    return a.done(body, fin, (0, 3.1, .42, 1.2), (4.0, 4.9, .74), (4.1, 1.52), (4.42, .94, .14))

def bell47():
    """The Bell 47, and Hiller's UH-12: a bubble, a tank on each side, a tail like a crane's arm."""
    a = Draw(9.7, 3.15, 1.3)
    body = 'M.05 1.3 C.05 1.9 .6 2.3 1.2 2.3 C1.6 2.3 1.9 2.2 2.0 2.0 L2.9 1.96 L3.0 1.1 L2.5 .7 L1.0 .66 C.5 .74 .05 .96 .05 1.3 Z'
    fin = 'M8.2 1.16 L9.0 .7 L9.3 .74 L9.16 1.2 L8.4 1.5 Z'
    a.line('M2.7 1.9 L8.8 1.72 L8.8 1.5 L2.7 .92', '#8a95a2', 3.4)
    n = 9; top = lambda x: 1.9 - .18 * (x - 2.7) / 6.1; low = lambda x: .92 + .58 * (x - 2.7) / 6.1
    xs = [2.9 + i * .62 for i in range(n + 1)]
    a.line(' '.join('%s%.2f %.2f' % ('M' if i == 0 else 'L', x, top(x) if i % 2 == 0 else low(x)) for i, x in enumerate(xs)), '#a3adb8', 2)
    a.add('fin').p('M2.45 1.9 L2.55 2.72 L2.75 2.72 L2.85 1.9 Z', '#5c6773').add('body')
    a.p('M.12 1.34 C.12 1.86 .62 2.24 1.2 2.24 C1.6 2.24 1.84 2.14 1.92 1.9 L1.94 1.1 L1.5 .98 L.6 .98 C.3 1.04 .12 1.16 .12 1.34 Z', '#c89fb6c4').p('M1.24 1.0 L1.3 1.6 L1.5 1.7 L1.6 1.02 Z', '#50101820').line('M.5 1.9 C.8 2.14 1.1 2.18 1.4 2.16 M1.14 2.24 L1.0 1.0', '#a0ffffff', 1.6)
    a.g('M2.2 2.2 C2.3 2.44 3.1 2.44 3.3 2.24 C3.4 2.04 3.2 1.96 2.8 1.96 C2.4 1.96 2.14 2.0 2.2 2.2 Z', '#ffffff', '#93a0ad', 2.44, 1.96).line('M2.2 2.2 C2.3 2.44 3.1 2.44 3.3 2.24 C3.4 2.04 3.2 1.96 2.8 1.96 C2.4 1.96 2.14 2.0 2.2 2.2 Z', '#50303c4a', 1.2)
    a.p('M2.1 1.7 L2.8 1.7 L2.86 1.1 L2.2 1.1 Z', '#4a5561').add('text').add('reg')
    skids(a, .5, 3.4, [(1.2, 1.0), (2.6, 2.75)], .7); tailrotor(a, 8.9, 1.62, .84); blades(a, 2.65, 2.82, 7.9, -1.25)
    return a.done(body, fin, (0, 3.0, .66, 2.1), (8.4, 9.2, 1.3), (8.5, 1.5), (5.6, 1.5, .01))

def goose():
    """Grumman's flying boats, the Goose, Widgeon and Mallard: a deep hull, the engines on a high wing. Wheels up."""
    a = Draw(11.7, 4.75)
    body = 'M0 1.35 C.05 1.75 .5 2.0 1.2 2.12 L1.75 2.62 C2.1 2.82 2.6 2.9 3.3 2.9 L6.0 2.86 C7.6 2.74 9.2 2.42 10.6 2.2 L11.5 2.06 L11.4 1.86 C9.6 1.42 8.2 .96 6.6 .8 L5.9 .3 L2.0 .3 C1.0 .5 .1 .86 0 1.35 Z'
    fin = 'M7.9 2.62 C8.7 2.64 9.1 2.9 9.4 3.4 L10.0 4.3 C10.2 4.56 10.5 4.66 10.8 4.64 C11.3 4.56 11.6 4.1 11.66 3.4 L11.6 2.0 L10.6 1.94 L9.2 2.2 Z'
    a.add('fin').line('M10.66 4.64 L10.5 2.1', '#38000000').add('body')
    a.glass('M1.24 2.12 L1.74 2.56 L2.0 2.66 L1.96 2.04 Z', 'M2.08 2.7 L2.7 2.78 L2.7 2.04 L2.06 2.04 Z')
    for x in (3.5, 4.5, 5.5): a.glass('M%.2f 2.36 L%.2f 2.36 L%.2f 1.86 L%.2f 1.86 Z' % (x, x + .6, x + .6, x))
    a.line('M.1 1.2 C1.6 1.16 4.6 1.1 6.6 1.16', '#50384554', 1.4).line('M6.4 2.6 L6.4 1.5 L7.1 1.56 L7.1 2.5 Z', '#50384554', 1.2).circle(3.95, .98, .4, TIRE).add('text').add('reg')
    a.g('M9.3 2.5 C9.8 2.66 11.0 2.66 11.6 2.5 L11.6 2.42 L9.8 2.36 Z', '#ffffff', '#8b97a4', 2.66, 2.36)
    f = 'M3.6 .62 C3.8 .82 4.3 .9 4.8 .86 L6.1 .7 L6.1 .6 L5.4 .4 L4.0 .36 Q3.6 .42 3.6 .62 Z'
    a.line('M4.3 .8 L4.2 2.8 M5.0 .8 L5.1 2.8', '#a3adb8', 4).g(f, '#ffffff', '#93a0ad', .9, .36).line(f, '#50303c4a', 1.2)
    _wing(a, 'M2.9 2.94 C3.1 3.14 4.0 3.2 4.8 3.12 L5.9 2.96 L5.9 2.88 L4.8 2.8 L3.2 2.8 Q2.88 2.84 2.9 2.94 Z', (3.2, 2.8))
    _radial(a, 1.7, 3.05, .58, 1.0, 1.7, 1.25)
    return a.done(body, fin, (0, 11.5, .3, 2.9), (8.9, 11.4, 2.5), (10.2, 4.64), (8.3, 1.72, .32))

def cornell():
    """Fairchild's PT-19 and Ryan's PT-22: two open cockpits over a low wing, wheels always down."""
    a = Draw(8.5, 3.0, .15)
    body = 'M.3 1.5 C.5 1.72 1.0 1.84 1.6 1.9 L2.6 1.98 L4.9 1.94 C6.2 1.84 7.4 1.66 8.1 1.5 L8.2 1.36 L6.0 .94 C4.6 .7 3.2 .62 2.0 .66 L.9 .84 C.5 .94 .3 1.2 .3 1.5 Z'
    fin = 'M6.4 1.76 C6.9 1.8 7.1 2.0 7.3 2.3 C7.5 2.6 7.7 2.7 7.95 2.68 C8.3 2.6 8.45 2.3 8.45 1.9 L8.3 1.36 L7.6 1.3 Z'
    a.circle(3.35, 2.2, .15, '#5a4632').circle(4.55, 2.18, .15, '#5a4632').p('M3.15 1.94 L3.24 2.1 L3.5 2.1 L3.6 1.94 Z M4.35 1.92 L4.44 2.08 L4.7 2.08 L4.8 1.92 Z', '#27313c')
    a.add('fin').line('M7.76 2.68 L7.7 1.3', '#38000000').line('M3.0 1.96 L3.7 2.62 M3.9 1.96 L3.7 2.62', '#5c6773', 3).add('body')
    a.p('M2.76 1.96 L3.06 2.26 L3.12 2.26 L3.1 1.96 Z M3.98 1.94 L4.26 2.24 L4.32 2.24 L4.3 1.94 Z', '#a0b9cbd8').line('M1.8 1.9 L1.8 .7 M2.6 1.96 L2.6 .68', '#50384554', 1.2).add('text').add('reg')
    a.g('M7.1 1.64 C7.4 1.74 8.0 1.74 8.4 1.62 L8.4 1.56 L7.4 1.52 Z', '#ffffff', '#8b97a4', 1.74, 1.52)
    a.line('M7.7 1.2 L7.95 .72', '#87929e', 5).circle(8.0, .6, .13, TIRE).wheel(2.1, .34, (2.3, .9)).prop(.3, 1.3, 1.1, .16)
    d = 'M2.0 .9 C2.2 1.08 3.0 1.12 3.7 1.06 L4.6 .92 L4.6 .84 L3.6 .78 L2.3 .78 Q1.96 .8 2.0 .9 Z'; a.add('wl', a.path(d)).line(d, '#50303c4a', 1.2)
    return a.done(body, fin, (.3, 8.2, .66, 1.98), (6.9, 8.3, 1.72), (7.6, 2.68), (5.75, 1.34, .26))

def b429():
    """Bell's 429 on skids, near enough for the 222, 230 and 430."""
    a = Draw(12.45, 4.2, 1.6)
    body = 'M0 1.2 C.2 1.5 .7 1.74 1.1 2.0 C1.6 2.4 2.0 2.56 2.5 2.62 L2.9 2.7 C3.2 3.02 3.5 3.12 4.0 3.12 L5.4 3.06 C6.0 2.96 6.3 2.66 6.8 2.46 L11.2 2.24 L11.3 2.0 L7.0 1.76 C6.4 1.5 5.9 .92 5.2 .72 L1.3 .7 C.6 .74 .0 .92 0 1.2 Z'
    fin = 'M10.4 2.2 L10.9 2.3 L11.5 3.5 L11.95 3.5 L11.5 2.2 L11.85 1.3 L11.4 1.3 L10.8 2.0 Z'
    a.p('M3.95 3.1 L4.02 3.55 L4.3 3.55 L4.4 3.1 Z', '#5c6773').add('fin').add('body')
    a.p('M3.3 2.94 L3.8 3.0 L3.8 2.74 L3.2 2.7 Z M5.3 3.04 L6.0 2.9 L6.0 2.66 L5.3 2.7 Z', '#38424d').line('M2.6 2.64 L5.9 2.6 C6.4 2.54 6.8 2.4 7.4 2.36', '#803a4757')
    a.glass('M.9 1.8 C1.3 2.14 1.7 2.38 2.1 2.46 L2.0 1.5 C1.6 1.46 1.1 1.56 .9 1.8 Z', 'M2.24 2.48 L2.9 2.5 L2.9 1.52 L2.16 1.5 Z', 'M3.14 2.44 L3.86 2.44 L3.86 1.6 L3.14 1.6 Z', 'M4.06 2.44 L4.8 2.42 L4.96 2.0 L4.8 1.6 L4.06 1.6 Z')
    a.line('M2.12 2.5 L2.08 .74 M3.02 2.54 L3.02 .74 M3.96 2.5 L3.96 .74 M5.06 2.4 L5.06 .8', '#803a4757').add('text').add('reg')
    a.g('M8.8 2.14 L10.0 2.2 L10.0 2.1 L8.9 2.04 Z', '#ffffff', '#8b97a4', 2.2, 2.04).p('M9.7 2.36 L9.96 2.36 L9.86 1.7 L9.72 1.7 Z', '#dfe5eb')
    skids(a, .9, 4.7, [(1.8, 1.65), (4.1, 4.25)], .74); tailrotor(a, 11.6, 2.66, .8); blades(a, 4.16, 3.7, 9.6, -1.5)
    return a.done(body, fin, (0, 11.3, .7, 2.66), (10.6, 11.4, 2.2), (11.5, 3.5), (7.7, 2.0, .22))

def a109():
    """Leonardo's A109 and AW119: a long nose, wheels or skids. Wheels up."""
    a = Draw(11.5, 3.75, 1.5)
    body = 'M0 .82 C.3 1.06 .9 1.22 1.4 1.42 C1.9 1.8 2.3 2.06 2.8 2.12 L3.3 2.2 C3.5 2.6 3.8 2.76 4.3 2.76 L5.7 2.7 C6.4 2.56 6.8 2.2 7.4 2.06 L10.7 1.84 L10.8 1.6 L7.4 1.1 C6.8 .7 6.2 .36 5.4 .3 L1.7 .3 C.8 .36 .0 .56 0 .82 Z'
    fin = 'M9.6 1.86 L10.2 1.96 L10.95 3.0 L11.4 3.0 L10.95 1.8 L11.05 .9 L10.6 .9 L10.1 1.5 Z'
    a.p('M4.3 2.74 L4.38 3.2 L4.66 3.2 L4.74 2.74 Z', '#5c6773').add('fin').add('body')
    a.p('M3.7 2.6 L4.2 2.66 L4.2 2.4 L3.6 2.36 Z M5.6 2.66 L6.3 2.5 L6.3 2.26 L5.6 2.32 Z', '#38424d').line('M2.9 2.14 L6.2 2.18 C6.8 2.12 7.2 2.04 7.8 1.98', '#803a4757')
    a.glass('M1.24 1.34 C1.6 1.68 2.0 1.92 2.4 2.0 L2.3 1.18 C1.9 1.12 1.5 1.16 1.24 1.34 Z', 'M2.54 2.02 L3.14 2.04 L3.14 1.2 L2.46 1.18 Z', 'M3.36 1.98 L4.1 1.98 L4.1 1.26 L3.36 1.26 Z', 'M4.3 1.98 L5.0 1.98 L5.0 1.26 L4.3 1.26 Z', 'M5.2 1.96 L5.7 1.92 L5.9 1.6 L5.6 1.28 L5.2 1.28 Z')
    a.line('M2.42 2.06 L2.36 .34 M3.24 2.1 L3.24 .34 M5.1 2.08 L5.1 .4', '#803a4757').add('text').add('reg')
    a.g('M8.3 1.72 L9.5 1.8 L9.5 1.7 L8.4 1.62 Z', '#ffffff', '#8b97a4', 1.8, 1.62)
    tailrotor(a, 10.7, 2.1, .82); blades(a, 4.52, 3.32, 10.0, -1.4)
    return a.done(body, fin, (0, 10.8, .3, 2.14), (9.9, 10.9, 1.84), (10.95, 3.0), (7.7, 1.54, .22))

def c310():
    """Cessna's 310 and 320: a long nose, a swept fin, and a slanted fuel tank at the wing's tip. Wheels up."""
    a = Draw(9.74, 3.0)
    body = 'M0 1.02 C.1 1.22 .7 1.4 1.4 1.52 L2.5 1.66 L3.1 2.1 C3.4 2.24 3.8 2.26 4.3 2.24 C5.2 2.2 5.8 2.0 6.4 1.84 L9.0 1.52 L9.3 1.4 L9.2 1.24 C7.6 1.0 6.4 .7 5.2 .6 L2.0 .6 C.9 .64 .1 .8 0 1.02 Z'
    fin = 'M6.5 1.78 C7.2 1.8 7.6 1.9 7.9 2.16 L8.7 2.9 Q8.8 2.98 8.94 2.98 L9.6 2.98 Q9.74 2.98 9.72 2.86 L9.3 1.3 L8.4 1.3 Z'
    a.add('fin').line('M9.3 2.98 L8.9 1.36', '#38000000').add('body')
    a.glass('M2.62 1.68 L3.14 2.06 L3.3 2.1 L3.24 1.62 Z', 'M3.38 2.12 L4.1 2.14 L4.14 1.6 L3.34 1.6 Z', 'M4.26 2.14 L4.9 2.1 L4.98 1.62 L4.28 1.6 Z', 'M5.08 2.06 C5.4 2.0 5.6 1.9 5.76 1.7 L5.12 1.62 Z')
    a.line('M1.5 1.5 L1.5 .66 M4.2 2.2 L4.2 .8 M3.3 1.6 L3.3 .8', '#50384554', 1.1).add('text').add('reg')
    a.g('M7.8 1.6 C8.1 1.72 8.8 1.72 9.5 1.58 L9.5 1.5 L8.2 1.46 Z', '#ffffff', '#8b97a4', 1.72, 1.46)
    n = 'M1.75 1.12 L3.3 1.16 C3.9 1.12 4.4 1.02 4.8 .9 L4.3 .7 L2.0 .62 Q1.7 .66 1.7 .88 Z'
    a.add('eng', a.path(n), a.x(1.7), a.y(1.16), a.x(4.8), a.y(.62), 1).line(n, '#50303c4a', 1.3).p('M1.72 .84 L1.9 .84 L1.92 .7 L1.76 .7 Z', '#27313c')
    a.g('M2.9 .84 C3.1 .98 3.8 1.02 4.5 .98 L4.9 .9 L4.8 .82 L3.2 .74 Z', '#e6ebf0', '#7d8996', 1.02, .74)
    t = 'M2.3 1.16 C2.6 1.3 3.2 1.36 3.9 1.34 L5.2 1.3 L5.5 1.38 L5.42 1.2 C4.8 1.04 4.0 .96 3.2 .98 C2.7 1.0 2.4 1.06 2.3 1.16 Z'
    a.add('wl', a.path(t)).line(t, '#50303c4a', 1.3)
    a.prop(1.66, .88, .97, .16)
    return a.done(body, fin, (0, 9.2, .6, 2.2), (7.6, 9.3, 1.7), (8.8, 2.98), (6.5, 1.26, .27))

def drone():
    """A delivery drone: a body on skids under four small rotors, with a box."""
    a = Draw(1.5, .74)
    body = 'M.44 .46 C.46 .58 .56 .62 .7 .62 L.84 .62 C.98 .62 1.06 .56 1.06 .46 C1.06 .38 .98 .36 .9 .36 L.58 .36 C.5 .36 .44 .38 .44 .46 Z'
    fin = 'M.7 .6 L.74 .7 L.82 .7 L.84 .6 Z'
    for x in (.24, .54, .96, 1.26): a.line('M.75 .54 L%.2f .58' % x, '#7d8894', 7 if x in (.24, 1.26) else 4)
    a.line('M.56 .38 L.46 .03 M.94 .38 L1.04 .03 M.36 .03 L.6 .03 M.9 .03 L1.14 .03', '#5c6773', 5)
    a.p('M.6 .35 L.9 .35 L.9 .1 L.6 .1 Z', '#b98a56').line('M.6 .35 L.9 .35 L.9 .1 L.6 .1 Z M.75 .35 L.75 .1', '#6b4a28', 1.4)
    a.add('fin').add('body').add('text').add('reg').circle(.5, .45, .03, '#1d2834').line('M.6 .5 L.94 .5', '#40303c4a', 1.4)
    for x in (.24, .54, .96, 1.26):
        k = 1 if x in (.24, 1.26) else .8
        a.p('M%.3f .62 L%.3f .62 L%.3f .54 L%.3f .54 Z' % (x - .03, x + .03, x + .036, x - .036), '#38424d').line('M%.3f .65 L%.3f .65' % (x - .2 * k, x + .2 * k), '#90e6ebf0', 4).line('M%.3f .65 L%.3f .65' % (x - .2 * k, x + .2 * k), '#c0303c4a', 1.4)
    return a.done(body, fin, (.44, 1.06, .36, .62), (.7, .84, .62), (.74, .7), (.75, .43, .06))

def joby():
    """Joby's electric air taxi, flying as an airplane: six big propellers, four on the wing and two on the V tail."""
    a = Draw(7.3, 4.0, .1)
    body = 'M0 1.1 C.1 1.36 .7 1.74 1.4 2.0 C2.0 2.2 2.7 2.26 3.3 2.2 C4.2 2.1 5.4 2.0 6.5 2.06 L6.7 1.84 C5.6 1.4 4.6 .98 3.6 .74 C2.6 .54 1.2 .54 .5 .74 C.1 .86 0 .96 0 1.1 Z'
    fin = 'M5.4 2.0 L6.3 3.34 Q6.4 3.44 6.56 3.44 L7.1 3.42 L6.7 1.9 L5.6 1.7 Z'
    a.add('body').glass('M.62 1.5 C1.1 1.84 1.8 2.08 2.3 2.1 L2.2 1.2 C1.6 1.1 .9 1.14 .62 1.5 Z', 'M2.44 2.1 C2.9 2.12 3.4 2.02 3.8 1.86 C3.6 1.4 3.2 1.22 2.44 1.2 Z')
    a.line('M2.36 2.12 L2.3 .66 M3.9 1.9 L3.7 .82', '#50384554', 1.2).add('text').add('reg').add('fin').line('M6.8 3.4 L6.4 2.0', '#38000000')
    e = 'M5.3 3.3 C5.6 3.5 6.3 3.54 7.0 3.42 L7.2 3.3 L6.6 3.12 L5.4 3.1 Z'; a.g(e, '#f7f9fb', '#aab4bf', 3.5, 3.1).line(e, '#50303c4a', 1.2)
    a.g('M2.2 2.26 C2.5 2.44 3.2 2.44 3.9 2.3 L4.1 2.2 L3.7 2.12 L2.3 2.1 Z', '#ffffff', '#8b97a4', 2.44, 2.1)
    n = 'M1.3 2.56 C1.6 2.8 2.4 2.84 3.2 2.66 L3.9 2.46 L3.4 2.24 L1.4 2.26 Z'; a.add('eng', a.path(n), a.x(1.3), a.y(2.8), a.x(3.9), a.y(2.24), 1).line(n, '#50303c4a', 1.2)
    a.wheel(1.1, .2, (1.3, .7)).wheel(3.5, .22, (3.3, .8))
    a.prop(5.28, 3.24, .62, .16).prop(1.28, 2.42, 1.4, .2)
    return a.done(body, fin, (0, 6.7, .58, 2.2), (5.4, 6.8, 1.9), (6.3, 3.44), (4.9, 1.66, .24))

def airship():
    """An airship after the Zeppelin NT, Goodyear's too: a long hull, the cabin under its front third, a propeller on each side and one at the tail."""
    a = Draw(77.2, 19.2)
    body = 'M0 10.3 C.5 13.6 8 17.5 28 17.5 C46 17.5 62 14.4 75 10.9 L75 9.7 C62 6.2 46 3.3 28 3.3 C8 3.3 .5 7.0 0 10.3 Z'
    low = 'M57.6 9.5 L66.4 4.9 L71.2 5.0 L70.6 9.6 Z'
    fin = 'M58.5 14.4 L65.6 19.0 L70.4 19.0 L70.4 11.6 L64 12.9 Z ' + low
    cabin = 'M14.6 3.0 C14.3 1.9 15.0 1.0 16.4 .9 L24.4 .9 C25.6 1.0 26.2 1.8 26.0 3.9 L15.6 4.9 Z'
    a.p(cabin, '#e9edf1').p('M14.6 1.7 L26.0 1.7 L25.4 1.0 L16.0 .9 Z', '#30101820')
    a.p('M14.62 2.9 C14.6 2.3 14.9 1.9 15.3 1.8 L16.6 1.8 L16.6 3.1 Z', '#1d2834')
    for i in range(6): a.p('M%.2f 3.1 L%.2f 3.1 L%.2f 1.9 L%.2f 1.9 Z' % (17.0 + i * 1.4, 18.1 + i * 1.4, 18.1 + i * 1.4, 17.0 + i * 1.4), '#1d2834')
    a.line('M21.6 1.0 L21.6 .5', '#5c6773', 3).circle(21.6, .42, .42, '#1d2834')
    a.add('body').line('M3.2 14.0 C16 15.2 50 14.6 71 11.4 M3.2 6.6 C16 5.6 50 6.2 71 9.2', '#20101820', 1.2)
    a.add('text').add('fin').add('reg').line(low + ' M67.6 18.8 L67.6 12.3 M68.6 5.1 L68.2 9.5', '#50303c4a', 1.1)
    a.p('M74.4 11.2 L76.2 11.0 L76.2 9.6 L74.4 9.4 Z', '#5c6773').line('M76.7 12.2 L76.7 8.4', '#e0dfe6ec', 3).line('M76.7 12.2 L76.7 8.4', '#80303c4a', 1)
    n = 'M27.4 5.6 C27.6 6.2 28.4 6.4 29.6 6.3 L31.6 6.0 L31.6 5.3 L29.4 4.9 C28.2 4.8 27.5 5.0 27.4 5.6 Z'
    a.add('eng', a.path(n), a.x(27.4), a.y(6.4), a.x(31.6), a.y(4.8), 1).line(n, '#60303c4a', 1.2).prop(27.3, 5.6, 1.5, .4)
    return a.done(body, fin, (0, 75, 3.3, 17.5), (58.5, 70.4, 11.0), (65.6, 19.0), (64, 7.4, .1), nf=(67.2, 16.0, 1.6, 0))

def trike():
    """An ultralight that hangs under a cloth wing and is steered by shifting weight."""
    a = Draw(5.2, 3.6, .1)
    body = 'M0 .74 C.2 1.0 .6 1.12 .95 1.16 L1.2 .98 L2.4 .92 C2.7 .86 2.7 .62 2.4 .54 L.7 .48 C.3 .5 .0 .58 0 .74 Z'
    fin = 'M.7 3.16 C1.0 3.4 1.6 3.52 2.3 3.5 L4.9 2.98 L5.1 2.9 L4.2 2.92 L2.0 3.0 Z'
    a.add('fin').line(fin, '#50303c4a', 1.3).line('M2.0 3.5 L2.2 3.0 M3.0 3.36 L3.1 2.96 M3.9 3.18 L3.96 2.94', '#30000000', 1.1)
    a.line('M2.3 .86 L2.2 3.0 M.9 1.1 L2.2 2.9 M1.1 1.9 L2.2 3.0 L4.6 2.96 L1.1 1.9', '#8a95a2', 3)
    a.p('M1.3 1.0 L1.24 1.5 L1.5 1.7 L1.72 1.5 L1.8 1.0 Z M1.9 1.0 L1.86 1.7 L2.12 1.84 L2.3 1.6 L2.3 1.0 Z', '#27313c').circle(1.44, 1.84, .16, '#e9edf1').circle(2.08, 1.98, .16, '#c4202e').line('M1.4 1.5 L1.0 1.86', '#27313c', 6)
    a.add('body').p('M.6 1.1 L.86 1.5 L.96 1.5 L1.0 1.12 Z', '#a0b9cbd8').add('text').add('reg')
    a.p('M2.4 1.4 L2.96 1.36 L2.96 .92 L2.4 .9 Z', '#4a5561'); pusher(a, 3.02, 1.16, .84, .08)
    a.wheel(.5, .2, (.7, .6), True).wheel(2.36, .22, (2.2, .6), True)
    return a.done(body, fin, (0, 2.7, .48, 1.16), (.9, 4.9, 3.0), (1.4, 3.5), (1.5, .72, .16))

def parachute():
    """A powered parachute: a cart with a fan, under a canopy."""
    a = Draw(7.6, 6.7)
    body = 'M2.4 .78 C2.6 1.0 2.9 1.1 3.2 1.1 L4.4 1.02 C4.6 .96 4.6 .7 4.4 .62 L2.9 .54 C2.6 .56 2.4 .64 2.4 .78 Z'
    fin = 'M.2 5.5 C.4 6.2 1.6 6.6 3.2 6.6 C5.0 6.56 6.6 6.1 7.4 5.4 L7.3 5.24 C5.8 5.5 3.6 5.6 1.8 5.46 L.4 5.2 Q.1 5.26 .2 5.5 Z'
    for x, y in ((.6, 5.24), (1.9, 5.46), (3.4, 5.54), (5.0, 5.5), (6.9, 5.3)): a.line('M%.2f %.2f L3.9 1.9' % (x, y), '#70a3adb8', 1.2)
    a.add('fin').line('M1.6 6.32 L1.7 5.46 M3.0 6.6 L3.0 5.54 M4.5 6.46 L4.4 5.52 M5.9 6.1 L5.8 5.44', '#40000000', 1.4)
    a.line('M2.9 1.0 L3.9 1.9 L4.5 .9 M3.9 1.9 L3.9 .9', '#8a95a2', 3)
    a.p('M3.0 1.0 L3.0 1.44 L3.2 1.6 L3.4 1.44 L3.44 1.0 Z M3.6 1.0 L3.6 1.6 L3.8 1.74 L4.0 1.56 L4.0 1.0 Z', '#27313c').circle(3.18, 1.72, .15, '#e9edf1').circle(3.8, 1.88, .15, '#c4202e')
    a.add('body').add('text').add('reg').p('M4.1 1.4 L4.6 1.4 L4.6 .96 L4.1 .96 Z', '#4a5561').p('M4.66 2.1 L4.84 2.1 L4.84 .44 L4.66 .44 Z', '#30a3adb8').line('M4.66 2.1 L4.84 2.1 L4.84 .44 L4.66 .44 Z', '#8a95a2', 2)
    pusher(a, 4.7, 1.27, .74, .07); a.wheel(2.7, .22, (2.9, .6)).wheel(4.3, .24, (4.3, .6))
    return a.done(body, fin, (2.4, 4.6, .54, 1.1), (.3, 7.3, 5.4), (1.2, 6.6), (3.6, .8, .01))

def apache():
    """Boeing's AH-64: two cockpits one above the other, short wings, a gun under the nose, the engines outside."""
    a = Draw(15.0, 4.6, 1.6)
    body = 'M.1 1.5 C.1 1.8 .4 1.94 .8 2.0 L1.7 2.56 L2.6 2.7 L3.1 3.1 L4.3 3.3 L7.0 3.24 C7.6 3.1 7.8 2.6 8.4 2.4 L12.2 2.1 L13.1 1.8 L12.0 1.36 L8.2 1.2 C7.6 1.0 7.0 .92 6.4 .92 L2.0 .96 C1.4 1.0 .9 1.14 .8 1.24 Z'
    fin = 'M10.7 1.9 L11.7 2.1 L12.5 3.9 Q12.56 4.0 12.7 4.0 L13.4 4.0 L12.9 1.7 L12.0 1.36 Z'
    a.p('M4.95 3.2 L5.0 3.86 L5.3 3.86 L5.36 3.2 Z', '#5c6773').add('fin').add('body')
    a.glass('M.96 2.02 L1.72 2.5 L2.5 2.6 L2.5 1.9 L1.1 1.86 Z', 'M2.62 2.66 L3.14 3.04 L3.9 3.16 L4.1 2.4 L2.64 2.34 Z').line('M1.7 2.5 L1.7 1.9 M3.3 3.06 L3.3 2.38', '#5c6773', 2)
    a.p('M.1 1.5 C0 1.7 .2 1.9 .5 1.9 L.8 1.8 L.8 1.36 L.4 1.3 Z', '#27313c').line('M2.2 .8 L.9 .66', '#27313c', 4).p('M1.9 .98 L2.6 .98 L2.5 .72 L2.0 .72 Z', '#3b434c')
    a.line('M4.5 2.2 L7.4 2.2', '#40101820').add('text').add('reg')
    e = 'M4.5 3.0 C4.6 3.16 5.0 3.2 5.5 3.18 L7.0 3.04 L7.3 2.8 L7.0 2.5 L4.9 2.46 C4.6 2.5 4.46 2.7 4.5 3.0 Z'
    a.add('eng', a.path(e), a.x(4.5), a.y(3.2), a.x(7.3), a.y(2.46), 1).line(e, '#50303c4a', 1.2).p('M4.5 3.0 C4.6 3.12 4.7 3.16 4.86 3.17 L4.86 2.47 C4.6 2.52 4.48 2.7 4.5 3.0 Z', '#27313c')
    a.p('M4.9 1.98 L6.3 1.94 L6.3 1.78 L4.9 1.76 Z', '#3b434c').p('M4.5 1.62 L6.4 1.62 L6.5 1.42 L6.4 1.24 L4.5 1.24 L4.3 1.42 Z', '#59646f').circle(4.52, 1.43, .1, '#27313c').line('M5.6 1.78 L5.6 1.6', '#3b434c', 5)
    a.g('M11.8 1.7 L13.3 1.7 L13.2 1.56 L12.0 1.56 Z', '#ffffff', '#8b97a4', 1.7, 1.56)
    a.wheel(2.9, .38, (3.9, 1.1)).wheel(12.3, .24, (12.1, 1.4)); tailrotor(a, 12.95, 3.5, 1.4 * .75); blades(a, 5.15, 3.94, 12.3, -1.55)
    return a.done(body, fin, (0, 13.0, .92, 3.24), (11.2, 12.9, 2.0), (12.5, 4.0), (9.6, 1.76, .3))

def osprey():
    """Bell and Boeing's V-22, flying as an airplane: the engines and their big propellers at the wing's tips."""
    a = Draw(17.5, 7.4)
    body = 'M0 2.5 C.05 2.9 .6 3.2 1.2 3.4 L1.9 3.96 C2.3 4.2 2.8 4.26 3.4 4.26 L11.4 4.24 C12.8 4.2 14.2 4.1 16.2 3.96 L16.4 3.6 L15.6 3.3 L12.4 2.1 C11.8 1.9 11.4 1.86 10.8 1.86 L1.8 1.86 C.7 1.9 .05 2.1 0 2.5 Z'
    fin = 'M14.2 5.1 L14.8 5.9 Q14.9 6.04 15.1 6.04 L16.9 6.0 Q17.06 6.0 17.04 5.84 L16.6 3.1 L14.5 3.0 L13.9 3.9 Z'
    a.add('body').glass('M1.28 3.44 L1.92 3.92 L2.3 4.0 L2.2 3.34 Z', 'M2.4 4.02 L3.1 4.02 L3.1 3.3 L2.32 3.3 Z').line('M.2 2.7 L-.0 2.7 M3.6 3.9 L3.6 2.2 L4.6 2.2 L4.6 3.9 Z M12.0 4.2 L15.6 3.36', '#50384554', 1.3)
    for x in (6.0, 7.6, 9.2): a.ovals(x, x + .8, 2, 3.34, .3, .3)
    s = 'M5.2 2.7 C5.6 2.9 6.6 2.9 8.6 2.86 L10.2 2.7 L10.0 2.0 L5.6 1.94 Q5.2 2.2 5.2 2.7 Z'
    a.p(s, '#28101820').line(s, '#50303c4a', 1.2).add('text').add('reg').add('fin').line('M16.2 6.0 L15.9 3.2', '#38000000')
    a.p('M5.9 4.2 C6.2 4.7 7.0 4.84 7.8 4.8 L9.4 4.5 L9.6 4.2 Z', '#6b7682')
    n = 'M4.0 4.7 C4.1 5.16 4.7 5.34 5.4 5.34 L8.2 5.24 L9.5 4.98 L9.7 4.6 L9.2 4.2 L6.0 3.9 C4.8 3.9 4.0 4.2 4.0 4.7 Z'
    a.add('eng', a.path(n), a.x(4.0), a.y(5.34), a.x(9.7), a.y(3.9), 1).line(n, '#50303c4a', 1.4).line('M5.3 5.32 L5.2 3.98 M7.9 5.24 L7.9 4.06', '#40303c4a', 1.2).p('M9.2 4.96 L9.7 4.86 L9.7 4.44 L9.2 4.3 Z', '#4a535e').p('M4.5 4.2 L5.3 4.14 L5.4 3.98 L4.8 4.02 Z', '#27313c')
    a.prop(3.98, 4.7, 2.66, .56)
    return a.done(body, fin, (0, 16.3, 1.86, 4.26), (14.2, 16.7, 3.9), (15.0, 6.04), (12.9, 3.3, .34))

def mitchell():
    """The B-25 of 1940, as flown at air shows: glass in the nose, a turret, two fins. Wheels up."""
    a = Draw(16.1, 4.7)
    body = 'M0 1.7 C.05 2.1 .6 2.4 1.3 2.56 L2.3 2.7 L3.0 3.3 C3.3 3.46 3.8 3.5 4.4 3.46 L10.6 3.24 L14.4 3.0 L15.5 2.8 C15.9 2.66 15.9 2.2 15.5 2.1 L13.6 1.9 L9.4 1.2 L7.4 .98 L2.4 .98 C.9 1.04 .05 1.24 0 1.7 Z'
    fin = 'M12.9 2.6 C13.0 3.5 13.4 4.3 14.0 4.5 L15.0 4.56 C15.5 4.5 15.6 4.1 15.6 3.5 L15.5 2.0 C15.4 1.5 15.0 1.3 14.4 1.36 C13.5 1.5 12.9 1.9 12.9 2.6 Z'
    a.add('body').glass('M.04 1.8 C.1 2.1 .6 2.36 1.3 2.52 L1.3 1.2 C.6 1.2 .06 1.4 .04 1.7 Z', 'M2.4 2.76 L3.04 3.26 L3.3 3.32 L3.24 2.66 Z', 'M3.4 3.34 L4.3 3.34 L4.3 2.66 L3.34 2.66 Z').line('M.5 2.26 L.5 1.24 M.9 2.42 L.9 1.2 M.06 1.8 L1.3 1.84', '#c0ced6de', 2)
    a.p('M5.3 3.42 C5.4 3.86 5.8 4.0 6.1 4.0 C6.5 4.0 6.8 3.8 6.9 3.36 Z', GLASS).line('M5.3 3.42 C5.4 3.86 5.8 4.0 6.1 4.0 C6.5 4.0 6.8 3.8 6.9 3.36', '#c0ced6de', 1.6).line('M5.6 3.7 L4.7 3.8', '#27313c', 3)
    a.glass('M9.4 2.7 L10.3 2.64 L10.3 2.2 L9.4 2.24 Z').add('text').add('reg').add('fin').line('M14.7 4.54 L14.6 1.38', '#38000000').line(fin, '#50303c4a', 1.2)
    _wing(a, 'M4.4 2.0 C4.7 2.24 5.8 2.3 6.8 2.24 L8.8 2.0 L8.8 1.86 L7.0 1.7 L5.0 1.7 Q4.3 1.76 4.4 2.0 Z', (2.3, 1.7))
    _radial(a, 3.0, 1.66, .8, 1.5, 4.4, 1.92)
    return a.done(body, fin, (0, 15.8, .98, 3.46), (13.0, 15.5, 2.3), (13.8, 4.5), (11.6, 2.36, .5))

def warthog():
    """The A-10: a gun in the nose, a straight wing, two big engines high at the back, two fins."""
    a = Draw(16.2, 4.0)
    body = 'M0 1.5 C.5 1.76 1.2 1.94 1.9 2.1 C2.5 2.62 3.2 2.86 4.0 2.84 C4.6 2.8 5.0 2.56 5.6 2.5 L11.0 2.4 L15.4 2.1 L16.0 1.9 L15.6 1.74 L11.0 1.0 L9.0 .84 L1.8 .86 C.8 .94 .1 1.1 0 1.5 Z'
    fin = 'M13.2 2.0 L13.9 3.6 Q14.0 3.86 14.3 3.86 L15.7 3.86 Q15.9 3.86 15.9 3.66 L15.9 1.5 Q15.9 1.3 15.6 1.3 L14.2 1.34 Z'
    a.line('M-.0 1.22 L.7 1.22', '#27313c', 6).add('body').glass('M1.96 2.12 C2.5 2.6 3.2 2.82 3.9 2.8 C4.4 2.76 4.7 2.6 5.0 2.42 L3.6 2.14 Z').line('M2.7 2.62 L2.86 2.12 M4.0 2.8 L4.1 2.2', '#6f7a86', 2.4)
    a.line('M5.2 2.4 L5.2 .92 M11.2 2.36 L11.2 1.06', '#50384554', 1.2).add('text').add('reg')
    e = 'M8.9 2.9 C8.9 3.3 9.1 3.5 9.5 3.52 L11.6 3.46 L12.5 3.24 L12.5 2.6 L11.6 2.3 L9.5 2.24 C9.1 2.28 8.9 2.5 8.9 2.9 Z'
    a.add('eng', a.path(e), a.x(8.9), a.y(3.52), a.x(12.5), a.y(2.24), 1).line(e, '#50303c4a', 1.4).p('M8.9 2.9 C8.92 3.26 9.06 3.42 9.24 3.48 L9.24 2.28 C9.06 2.34 8.92 2.54 8.9 2.9 Z', '#27313c').p('M12.44 3.2 L13.0 3.08 L13.0 2.74 L12.44 2.62 Z', '#4a535e')
    _wing(a, 'M5.8 1.24 C6.0 1.5 7.0 1.6 8.0 1.54 L9.2 1.36 L9.2 1.22 L8.0 1.1 L6.2 1.06 Q5.7 1.1 5.8 1.24 Z', (1.6, 1.06))
    g = 'M5.3 1.0 C5.5 1.24 6.0 1.3 6.6 1.26 L8.6 1.14 L8.8 .9 L8.4 .7 L5.8 .66 C5.4 .7 5.2 .84 5.3 1.0 Z'
    a.g(g, '#c2cad2', '#6d7884', 1.3, .66).line(g, '#50303c4a', 1.2).add('fin').line('M15.2 3.84 L15.1 1.36', '#38000000').line(fin, '#50303c4a', 1.2)
    return a.done(body, fin, (0, 15.8, .84, 2.5), (13.5, 15.9, 2.1), (14.1, 3.86), (12.4, 1.76, .3))

PRIVATE = {
 'c310': c310, 'trike': trike, 'airship': airship, 'drone': drone, 'joby': joby, 'parachute': parachute, 'apache': apache, 'osprey': osprey, 'mitchell': mitchell, 'warthog': warthog,
 'goose': goose, 'cornell': cornell, 'b429': b429, 'a109': a109,
 'huey': huey, 's92': s92, 'chinook': chinook, 'icon': icon, 'lake': lake, 'gyro': gyro, 'bell47': bell47,
 'dc3': dc3, 'beech18': beech18, 'mustang': mustang, 'texan': texan, 'albatros': albatros, 'mu2': mu2, 'avanti': avanti, 'longez': longez, 'balloon': balloon,
 'biplane': biplane, 'pitts': lambda: biplane(True), 'cropduster': cropduster, 'aerobat': aerobat, 'skymaster': skymaster, 'ercoupe': ercoupe, 'glider': glider,
 'as350': astar, 'aw139': aw139, 'tecnam': tecnam,
 'c150': two_seater, 'seminole': seminole, 'navajo': navajo, 'praetor': praetor, 'hawker': hawker, 'vision': vision, 'diamond': diamond, 'rv': vans, 'h60': blackhawk, 'pc24': pc24, 'hondajet': hondajet, 'otter': utility, 'courier': lambda: utility(True),
 'g1': g1,
 'g280': g280,
 'g100': astra, 'g150': g150, 'g200': g200, 'g2': lambda: g3(True), 'g3': g3, 'g4': g4, 'g5': g5, 'g650': g650, 'g700': lambda: g650(True),
 'g400': lambda: g7((182, 35, 5), -38), 'g500': g7, 'g600': lambda: g7((198, 34.8, 7), 39),
 'global': global_,
 'cl60': lambda: jet(20.9, 2.7, nose=3.0, screen=(1.35, 2.5), door=(3.3, .95), windows=(5.2, 11.8, 6, .42, .5), engine_=(12.6, 4.1, 1.5, .72), fin=(15.6, 18.2, 2.9), tip=(17.2, 18.8), wing=(6.8, 5.4, 14.6), winglet=1.2, body_end=18.9, tailcone=5.6),
 'cl30': challenger,
 'citation': lambda: jet(19.3, 2.05, nose=2.9, screen=(1.35, 2.5), door=(3.1, .8), windows=(4.6, 10.4, 7, .4, .46), engine_=(11.9, 3.9, 1.2, .72), fin=(14.0, 16.6, 3.1), tip=(16.2, 17.7), wing=(7.0, 4.6, 13.2), winglet=1.0, body_end=17.2, tailcone=5.4, rise=.5),
 'latitude': latitude,
 'cj': lambda: jet(14.5, 1.65, nose=2.5, screen=(1.5, 2.5), door=(3.0, .62), windows=(4.2, 7.3, 5, .34, .36), engine_=(8.1, 2.5, .85, .8), fin=(10.0, 12.1, 2.5), tip=(11.8, 12.9), wing=(5.2, 3.0, 8.6), winglet=0, body_end=12.9, tailcone=4.4, rise=.42),
 'xls': lambda: jet(16.0, 1.85, nose=2.6, screen=(1.4, 2.5), door=(3.1, .68), windows=(4.5, 8.7, 6, .38, .42), engine_=(9.3, 3.2, 1.05, .74), fin=(11.6, 14.0, 2.7), tip=(13.0, 14.6), tail='low', wing=(5.8, 3.6, 10.2), winglet=0, body_end=14.8, tailcone=4.8, rise=.46),
 'phenom': lambda: jet(15.9, 1.85, nose=2.5, screen=(1.3, 2.4), door=(2.9, .72), windows=(4.3, 8.4, 6, .42, .46), engine_=(9.3, 3.0, 1.1, .74), fin=(11.4, 13.6, 2.6), tip=(13.2, 14.4), wing=(5.9, 3.6, 10.6), winglet=1.0, body_end=14.2, tailcone=4.6, rise=.46),
 'lear': lambda: jet(17.0, 1.7, nose=3.2, screen=(1.9, 3.0), door=(3.4, .66), windows=(4.8, 8.8, 6, .36, .38), engine_=(10.0, 3.2, 1.0, .82), fin=(12.6, 14.8, 2.4), tip=(14.2, 15.5), wing=(6.4, 3.6, 11.2), winglet=1.0, body_end=15.3, tailcone=5.0, droop=.3, rise=.42),
 'falcon': lambda: jet(20.2, 2.4, nose=3.0, screen=(1.45, 2.7), door=(3.4, .85), windows=(5.0, 11.4, 9, .38, .46), engine_=(12.6, 3.6, 1.2, .74), fin=(14.8, 17.6, 3.2), tip=(17.2, 18.8), tail='mid', wing=(7.0, 5.2, 14.6), winglet=1.1, body_end=18.4, tailcone=6.0),
 'falcon3': lambda: jet(23.4, 2.4, nose=3.0, screen=(1.45, 2.7), door=(3.4, .85), windows=(5.0, 14.0, 12, .38, .46), engine_=(14.9, 3.6, 1.2, .74), fin=(18.4, 21.2, 3.0), tip=(20.6, 22.2), tail='mid', third=True, wing=(8.4, 6.0, 17.2), winglet=1.2, body_end=21.4, tailcone=6.0),
 'c172': skylane, 'c206': skylane, 'taildragger': lambda: cessna(8.0, window=False, gear='tail'), 'caravan': caravan, 'cub': cub,
 'pa28': lowwing, 'bonanza': bonanza, 'vtail': lambda: lowwing(8.0, 'vtail'), 'mooney': lambda: lowwing(7.9, 'mooney'), 'cirrus': lambda: lowwing(7.92, 'cirrus'),
 'baron': baron, 'kingair': king, 'king350': lambda: king(74), 'king90': lambda: king(-30, True), 'pc12': pilatus, 'tbm': lambda: single_turbine(10.7, False),
 'r44': robinson, 'b407': bell, 'ec35': h135, 'twinheli': lambda: twin_helicopter(12.0, False),
}

# The jumbos' drawings are here because they share the Dreamlifter's. One with an f is the freighter.
JUMBOS = {'b742': lambda: jumbo(classic=True), 'b742f': lambda: jumbo(freighter=True, classic=True), 'b744': jumbo, 'b744f': lambda: jumbo(freighter=True), 'b748': lambda: jumbo(True), 'b748f': lambda: jumbo(True, True), 'dreamlifter': dreamlifter, 'beluga': beluga, 'belugaxl': lambda: beluga(True)}
