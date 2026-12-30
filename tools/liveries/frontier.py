"""Frontier's tails: every plane carries an animal with a name of its own. Real ones are photos, these are simple portraits,
shared by animals that look alike; the name on the card is the plane's own. Tails and names: planecaptures.com, seen 2026-12-29."""
import math, re
from airlines import A, f, fin
from special import soft, paint

# Drawn around 0 0 with the head about 1 in radius; put() moves a portrait onto the fin.
def el(x, y, rx, ry=None, turn=0):
    ry = ry or rx; k = .552; c, s = math.cos(turn), math.sin(turn); q = lambda u, v: (x + u * rx * c - v * ry * s, y + u * rx * s + v * ry * c)
    return f('M', *q(-1, 0), 'C', *q(-1, -k), *q(-k, -1), *q(0, -1), 'C', *q(k, -1), *q(1, -k), *q(1, 0), 'C', *q(1, k), *q(k, 1), *q(0, 1), 'C', *q(-k, 1), *q(-1, k), *q(-1, 0), 'Z')
def so(*v): return soft(v)
def po(*v): return 'M' + ' L'.join(f(v[i], v[i + 1]) for i in range(0, len(v), 2)) + ' Z'
def li(*v): return 'M' + ' L'.join(f(v[i], v[i + 1]) for i in range(0, len(v), 2))
def both(fn, *v, **k):
    """The same on the left and on the right."""
    return fn(*v, **k) + ' ' + fn(*[-a if i % 2 == 0 and not (fn is el and i > 1) else a for i, a in enumerate(v[:4 if fn is el else None])] + ([-v[4]] if fn is el and len(v) > 4 else []), **k)
def put(items, x=.02, y=-.06, k=.2):
    def go(path):
        n = [0]
        def one(m): n[0] += 1; return ('%.3f' % (float(m[0]) * k + (x if n[0] % 2 else y))).rstrip('0').rstrip('.')
        return re.sub(r'-?(?:\d+\.?\d*|\.\d+)', one, path)
    return [['c', go(p), c] + ([w[0] * k] if w else []) for p, c, *w in items]
K, WH = '#191a1e', '#f8f6f1'
def chest(c, wide=1.0): return (f('M', -.7, .3, 'C', -1.3 * wide, 1.1, -2.4 * wide, 1.9, -3.2 * wide, 3.6, 'L 2.4 3.6 L 1.2 1.2 L .75 .3 Z'), c)
def eyes(x=.36, y=-.12, r=.1, c=K, iris=None): return ([(both(el, x, y, r * 1.35, r * 1.35), iris)] if iris else []) + [(both(el, x, y, r if not iris else r * .7, r if not iris else r * .85), c)]
def snout(y=.38, c=K, w=.17): return [(so(-w, y - .08, w, y - .08, w * .9, y + .06, 0, y + .16, -w * .9, y + .06), c), (li(0, y + .1, 0, y + .28), c, .05)]

def cat(fur, light, dark, spots=False, tufts=False):
    o = [chest(fur), (both(po, -.95, -.15, -.88, -1.12, -.3, -.75), fur), (both(po, -.82, -.45, -.79, -.93, -.48, -.7), light)]
    if tufts: o += [(both(po, -.95, -.95, -.98, -1.5, -.76, -1.02), K), (both(po, -.8, .2, -1.15, .95, -.3, .85), light)]
    o += [(so(-.95, -.45, -.4, -.9, .4, -.9, .95, -.45, .95, .35, .45, .95, -.45, .95, -.95, .35), fur), (both(el, .22, .45, .33, .27) + ' ' + el(0, .72, .3, .2), light), (both(el, .37, -.22, .2, .12), light)]
    if spots: o += [(' '.join(el(x, y, .09, .07) for x, y in ((-.3, -.62), (0, -.7), (.3, -.62), (-.12, -.45), (.14, -.45), (-.72, .1), (.72, .1), (-.7, .42), (.7, .42), (-.9, 1.3), (-.45, 1.45), (0, 1.3), (.45, 1.5), (.9, 1.6), (-1.3, 1.9), (-.75, 2.0), (-.2, 1.95), (.35, 2.1), (.95, 2.3), (-1.7, 2.6), (-1.1, 2.6), (-.5, 2.6), (.1, 2.7))), dark)]
    else: o += [(li(-.15, -.8, -.12, -.5) + ' ' + li(.15, -.8, .12, -.5) + ' ' + li(-.85, .2, -.6, .25) + ' ' + li(.85, .2, .6, .25), dark, .06)]
    return o + eyes(.37, -.14, .11, iris='#d9b13a') + snout(.26, '#a8605a')
def dog(fur, light, dark='#2a2522', ear=None):
    return [chest(fur), (po(-.55, .7, .55, .7, .9, 2.2, .1, 3.4, -1.0, 2.2), light), (both(po, -.95, -.2, -.85, -1.35, -.2, -.7), ear or fur), (both(po, -.78, -.55, -.75, -1.08, -.42, -.7), dark),
            (so(-.95, -.4, -.4, -.85, .4, -.85, .95, -.4, 1.1, .3, .4, .75, .2, 1.0, -.2, 1.0, -.4, .75, -1.1, .3), fur), (both(po, -.1, .25, -1.02, .22, -.6, .62, -.25, .95, -.1, .9), light), (both(el, .32, -.33, .15, .09), light)] + eyes(.38, -.08, .1, iris='#c98f2b') + snout(.66, dark, .17)
def bear(fur, muzzle, inner):
    return [chest(fur, 1.1), (both(el, .72, -.72, .3), fur), (both(el, .72, -.7, .16), inner), (so(-1.0, -.4, -.4, -.95, .4, -.95, 1.0, -.4, 1.0, .4, .5, .9, -.5, .9, -1.0, .4), fur), (el(0, .4, .46, .4), muzzle)] + eyes(.38, -.12, .09) + snout(.24, K, .2)
def _antler(k=1.0): return ' '.join(li(*[(-a if m else a) * (k if i % 2 == 0 else 1) for i, a in enumerate(v)]) if False else li(*[a * m if i % 2 == 0 else a for i, a in enumerate(v)]) for m in (1, -1) for v in ((.3, -.75, .55, -1.3, .95, -1.6, 1.0, -2.1), (.55, -1.3, .45, -1.85), (.95, -1.6, 1.4, -1.8), (.42, -1.02, .8, -1.1)))
def deer(fur, light, horns='', spots=False, nose=K, neck=None):
    o = [chest(neck or fur), (po(-.4, .9, .4, .9, .6, 2.2, 0, 3.0, -.8, 2.2), light)]
    if spots: o += [(' '.join(el(x, y, .1, .08) for x, y in ((-1.0, 1.7), (-1.3, 2.2), (-.9, 2.3), (-1.5, 2.8), (.9, 1.7), (1.1, 2.3))), WH)]
    if horns == 'antlers': o += [(_antler(), '#a88a62', .15)]
    if horns == 'big': o += [(_antler(), '#8a6a45', .24)]
    if horns == 'prongs': o += [(' '.join(li(*[a * m if i % 2 == 0 else a for i, a in enumerate(v)]) for m in (1, -1) for v in ((.32, -.75, .5, -1.4, .3, -1.75), (.45, -1.2, .8, -1.45))), '#2b2623', .17)]
    return o + [(both(el, .95, -.62, .45, .2, -.45), fur), (both(el, .95, -.6, .3, .1, -.45), light), (so(-.62, -.65, 0, -.95, .62, -.65, .62, -.1, .38, .75, .3, 1.0, -.3, 1.0, -.38, .75, -.62, -.1), fur), (el(0, .8, .3, .26) + ' ' + both(el, .4, -.2, .16, .12), light)] + eyes(.42, -.18, .11) + [(so(-.2, .6, .2, .6, .16, .8, 0, .9, -.16, .8), nose)]
def ram(fur, light, horn):
    return [chest(fur, 1.1), (' '.join('M%s C%s' % (f(m * .25, -.8), f(m * 1.1, -1.5, m * 1.9, -.5, m * 1.35, .25)) + ' C%s' % f(m * 1.1, .6, m * .75, .5, m * .8, .15) for m in (1, -1)), horn, .4), (so(-.55, -.7, .55, -.7, .6, -.1, .4, .8, -.4, .8, -.6, -.1), fur), (el(0, .65, .36, .3), light)] + eyes(.4, -.15, .09) + snout(.55, K, .16)
def goat():
    return [chest(WH, 1.1), (both(po, .15, -.75, .35, -1.75, .42, -.7), K), (both(el, .85, -.45, .35, .15, -.3), '#e4dfd2'), (so(-.6, -.75, .6, -.75, .6, -.1, .4, .85, -.4, .85, -.6, -.1), WH), (po(-.35, .8, .35, .8, .0, 1.7), '#e9e4d8')] + eyes(.36, -.15, .09) + snout(.55, K, .18)
def masked(fur, light, mask, ears=.26, nose=K, long=0):
    return [chest(fur), (both(el, .72, -.7, ears), fur), (both(el, .72, -.68, ears * .55), light), (so(-1.0, -.35, -.4, -.88, .4, -.88, 1.0, -.35, 1.0, .3, .4, .75, 0, 1.05, -.4, .75, -1.0, .3), fur), (both(so, -.1, -.5, -.6, -.55, -.95, -.2, -.5, .0, -.15, -.1), light), (both(so, .08, -.2, .5, -.38, .95, .05, .8, .35, .4, .2), mask), (el(0, .55 + long, .34, .32 + long), light)] + eyes(.4, -.06, .1, c=WH) + eyes(.4, -.06, .07) + snout(.42 + long, nose, .15)
def badger():
    return [chest('#77716a'), (both(el, .75, -.6, .2), K), (so(-.95, -.35, -.35, -.85, .35, -.85, .95, -.35, .9, .3, .35, 1.0, -.35, 1.0, -.9, .3), WH), (both(so, .2, -.8, .55, -.75, .72, -.1, .4, .6, .2, .6, .3, -.1), K)] + eyes(.45, -.08, .09, c=WH) + eyes(.45, -.08, .05) + snout(.65, K, .17)
def small(fur, light, dark=None, stripe=None):
    o = [chest(fur, .9), (el(0, 1.9, .7, 1.2), light), (both(el, .72, -.55, .2), fur), (so(-.88, -.4, -.35, -.85, .35, -.85, .88, -.4, .95, .35, .45, .85, -.45, .85, -.95, .35), fur)]
    if stripe: o += [(both(so, .15, -.35, .6, -.45, .9, .0, .5, -.05), light), (li(-.3, -.05, -.9, .12) + ' ' + li(.3, -.05, .9, .12) + ' ' + li(0, -.85, 0, -.3), stripe, .1)]
    return o + [(both(el, .22, .42, .32, .24), light)] + eyes(.4, -.12, .11) + snout(.22, dark or K, .15)
def rabbit(fur, light):
    return [chest(fur, .8), (both(el, .42, -1.45, .26, .85, .15), fur), (both(el, .42, -1.4, .13, .62, .15), '#d9a39a'), (so(-.75, -.45, 0, -.9, .75, -.45, .85, .3, .4, .8, -.4, .8, -.85, .3), fur), (both(el, .2, .42, .28, .22), light)] + eyes(.48, -.12, .13) + snout(.25, '#8c5a52', .1)
def bison():
    return [chest('#4a3325', 1.4), (both(lambda *v: 'M%s C%s' % (f(*v[:2]), f(*v[2:])), .8, -.5, 1.5, -.5, 1.5, -1.0, 1.35, -1.3), '#d8cdb8', .2), (so(-1.1, -.6, -.4, -1.25, .4, -1.25, 1.1, -.6, .9, .3, .5, 1.1, 0, 1.5, -.5, 1.1, -.9, .3), '#3a271c'), (so(-.5, .0, .5, .0, .5, .7, .3, 1.0, -.3, 1.0, -.5, .7), '#5b4030')] + eyes(.55, -.05, .09) + snout(.65, K, .28)
def steer():
    return [chest('#a8562f'), (both(lambda *v: 'M%s C%s' % (f(*v[:2]), f(*v[2:])), .4, -.7, 1.3, -.4, 1.9, -.7, 2.2, -1.5), '#e6dcc6', .22), (both(el, .9, -.35, .4, .15, .2), '#8f4726'), (so(-.6, -.8, .6, -.8, .6, -.1, .4, 1.0, -.4, 1.0, -.6, -.1), '#a8562f'), (so(-.2, -.8, .2, -.8, .25, .2, .4, .9, -.4, .9, -.25, .2), WH)] + eyes(.42, -.2, .09) + snout(.75, '#6d4a43', .24)
def moose():
    return [chest('#4b3526', 1.2), (both(so, .35, -.7, 1.0, -.9, 1.3, -1.7, 1.7, -1.3, 2.1, -1.6, 2.1, -1.0, 1.6, -.5, .9, -.45), '#b79a6d'), (both(el, .7, -.45, .3, .13, -.3), '#4b3526'), (so(-.5, -.75, .5, -.75, .45, .1, .55, .9, .35, 1.35, -.35, 1.35, -.55, .9, -.45, .1), '#5f4532'), (el(0, 1.0, .42, .35), '#7a5e49')] + eyes(.36, -.2, .08) + [(both(el, .18, .9, .08, .06), K)]
def horse(fur='#7c4524', mane='#2a1b14'):
    return [(so(-.2, -.6, .5, -.9, 1.2, -.1, 1.9, 1.6, 2.6, 3.8, -2.6, 3.8, -1.2, 2.2, -.2, 1.0), mane), (so(-.1, -.7, .4, -.6, .9, .6, 1.5, 2.2, 2.0, 3.8, -2.4, 3.8, -.9, 2.0, -.3, .9), fur), (po(.0, -.6, .1, -1.35, .42, -.6), fur), (so(-.3, -.75, .35, -.75, .45, .0, -.2, .5, -.9, 1.0, -1.25, 1.1, -1.45, .8, -1.1, .3), fur), (so(-.25, -.6, -.1, -.6, -.7, .4, -1.2, .85, -1.25, .65), WH), (el(-1.22, .85, .06), K), (el(-.2, -.2, .09, .08), K)]
def seal(fur, light, tusks=False):
    o = [chest(fur, .8), (so(-.85, -.3, -.4, -.85, .4, -.85, .85, -.3, .9, .5, .4, .95, -.4, .95, -.9, .5), fur), (both(el, .22, .45, .33, .25), light)]
    if tusks: o += [(both(po, .15, .6, .3, 1.7, .4, .6), WH)]
    return o + eyes(.4, -.12, .15) + snout(.24, K, .17) + [(both(li, .4, .42, .95, .32) + ' ' + both(li, .4, .5, .95, .6), light, .03)]
def manatee():
    return [(so(-1.2, -.3, -.3, -1.0, .9, -.8, 2.2, .3, 3.0, 2.0, 2.0, 3.8, -2.2, 3.8, -.9, 1.8, -1.4, .9), '#7d8790'), (so(-1.45, .2, -.9, -.1, -.4, .5, -.7, 1.0, -1.4, .95), '#98a2ab'), (both(lambda x, y, r: el(x - .98, y, r), .14, .32, .05) + ' ' + el(-.25, -.05, .08), K), (so(-.2, 1.2, .5, 1.4, -.2, 2.6, -1.1, 3.0, -.9, 2.2), '#667079')]
def fish(top, low, kind='shark'):
    o = [(so(-1.7, -.5, -.7, -1.15, .8, -.7, 1.9, .9, 2.4, 2.3, 1.9, 2.2, .9, 1.4, -.4, .8, -1.5, .3), top), (so(-1.65, -.3, -.7, -.1, .4, .5, 1.5, 1.7, .7, 1.4, -.5, .85, -1.45, .35), low), (po(.15, -.9, 1.0, -2.0, 1.15, -.25), top), (po(-.5, .5, -1.3, 1.9, .3, .95), top), (po(1.9, 1.8, 3.1, 1.6, 2.2, 2.4, 2.0, 3.7, 1.6, 2.1), top)]
    if kind == 'orca': o += [(el(-.85, -.45, .3, .15, .4), WH)]
    if kind == 'hammer': o += [(so(-1.75, -1.2, -1.45, -1.2, -1.35, .7, -1.65, .8, -1.95, -.2), top)]
    if kind == 'dolphin': o += [(so(-1.5, -.5, -2.2, -.2, -2.2, .05, -1.4, .15), top)]
    if kind == 'whale': o = [i for n, i in enumerate(o) if n != 2] + [(li(-1.65, .1, -1.1, .15), '#9aa8b2', .06)]
    if kind in ('shark', 'hammer'): o += [(li(-.55, -.45, -.65, .05) + ' ' + li(-.35, -.4, -.45, .15) + ' ' + li(-.15, -.33, -.25, .25), '#39454f', .06)]
    if kind == 'spots': o += [(' '.join(el(x, y, .09) for x, y in ((-.9, -.6), (-.5, -.8), (-.4, -.45), (0, -.6), (.1, -.2), (.5, -.35), (.6, .1), (1.0, .15), (1.1, .6), (1.5, .8), (1.6, 1.3))), WH)]
    return o + [(el(-1.15, -.2, .09), K)]
def ray():
    return [(li(.3, .9, 1.2, 2.2, 1.6, 3.6), '#2c4a5e', .1), (so(-.4, -1.3, .4, -1.0, 2.2, -.6, 1.2, .5, .4, 1.2, -.5, .9, -1.9, 1.4, -1.2, .1), '#2c4a5e'), (' '.join(el(x, y, .1) for x, y in ((-.9, .6), (-.4, .2), (.1, -.3), (.5, .1), (.9, -.2), (.1, .5), (-.4, -.4), (1.3, -.3))), WH)]
def turtle(skin='#5f7d4a', shell='#4c5a2e', lines='#a9a56a'):
    return [(so(-.7, .8, -1.9, 1.3, -2.4, 2.7, -1.3, 2.3, -.3, 1.6) + ' ' + so(1.2, 1.2, 2.2, 1.9, 1.7, 2.7, 1.0, 2.0), skin), (so(-.9, .3, .3, -.5, 1.6, .2, 2.0, 1.5, .8, 2.0, -.6, 1.5), shell), (li(-.5, .5, .3, .4, 1.0, .1) + ' ' + li(.3, .4, .5, 1.1, 1.8, 1.1) + ' ' + li(.5, 1.1, -.2, 1.4), lines, .08), (so(-1.9, -.6, -1.2, -1.05, -.5, -.6, -.3, .4, -.9, .5, -1.7, .1), skin), (el(-1.3, -.45, .1), K), (li(-1.85, -.15, -1.4, -.1), K, .05)]
def eagle(head, body, beak='#f0b323', brow=None, crest=False):
    o = [(so(-.6, .5, .6, .2, 1.4, 1.4, 2.2, 3.8, -2.6, 3.8, -1.3, 1.8), body)]
    if crest: o += [(po(.2, -.8, 1.1, -1.5, .8, -.3, 1.4, -.5, .7, .3), brow or head)]
    return o + [(so(-.7, -.6, 0, -1.0, .75, -.7, 1.0, .1, 1.1, 1.3, .3, 1.2, -.2, 1.5, -.6, .9, -.7, .3), head), (so(-.55, -.35, -1.3, -.4, -1.75, .1, -1.6, .75, -1.3, .3, -.55, .3), beak), (li(-.75, -.42, -.1, -.3), brow or K, .12), (el(-.28, -.12, .15), '#f3d34a'), (el(-.3, -.12, .08), K), (li(-.6, .1, -1.2, .12), '#8a5f12', .05)]
def owl(body, face, spots, iris='#f3c62f', horns=False):
    o = [(so(-.9, .2, .9, .2, 1.5, 1.8, 1.8, 3.8, -2.4, 3.8, -1.5, 1.8), body)]
    if horns: o += [(both(po, .3, -.8, .95, -1.45, .95, -.5), body)]
    return o + [(so(-1.05, -.5, -.5, -1.05, .5, -1.05, 1.05, -.5, 1.0, .5, .4, .95, -.4, .95, -1.0, .5), body), (both(el, .42, .0, .5, .58), face), (both(el, .4, -.05, .27), iris), (both(el, .38, -.05, .15), K), (po(-.15, .1, .15, .1, 0, .55), '#e8c15a'), (' '.join(el(x, y, .13, .09) for x, y in ((-.7, 1.5), (0, 1.4), (.7, 1.5), (-.35, 1.95), (.4, 2.0), (-1.1, 2.1), (1.1, 2.2), (0, 2.5), (-.8, 2.7), (.8, 2.8))), spots)]
def perched(back, breast, head, beak=K, crest=None, mask=None, wing=None, tall=0, long=.45):
    o = [(po(.8, 1.2, 1.7, 3.5, 1.2, 3.7, .2, 1.8), wing or back), (so(-.6, .3, .5, .0, 1.2, 1.0, 1.1, 2.1, .2, 2.5, -.8, 2.0, -1.0, 1.0), back), (so(-.7, .3, -.1, .5, .2, 1.4, .1, 2.4, -.7, 2.1, -1.05, 1.2), breast), (so(.3, .7, 1.0, .8, 1.4, 2.0, 1.3, 2.7, .6, 2.0), wing or back)]
    if crest: o += [(po(-.5, -.5, .75, -1.35, .7, -.1), crest)]
    o += [(po(-.55, -.3, -.75 - long, .0, -.55, .15), beak), (el(-.05, -.1, .68, .62), head)]
    if mask: o += [(so(-.7, -.25, -.2, -.3, .1, .0, -.3, .35, -.7, .25), mask)]
    return o + [(el(-.3, -.2, .1), K), (el(-.33, -.23, .03), WH), (li(-1.8, 2.5, 2.0, 2.75), '#6b5240', .17)]
def wader(c, legs, beak, tip=K, crown=None, wing=None):
    return [('M-.75 -.45 C.5 -1.1 .3 .3 -.2 .9 C-.6 1.5 -.1 1.7 .3 1.7', c, .36), (so(-.5, 1.5, .5, 1.0, 1.7, 1.6, 2.1, 2.7, .7, 2.9, -.4, 2.4), c), (so(.4, 1.5, 1.6, 1.7, 2.2, 2.9, .9, 2.4), wing or c), (li(.5, 2.7, .4, 4.4) + ' ' + li(.9, 2.7, 1.0, 4.4), legs, .12), (el(-.6, -.55, .38, .32), c), (po(-.85, -.7, -1.7, -.25, -.85, -.35), beak), (po(-1.4, -.45, -1.75, -.2, -1.35, -.33), tip)] + ([(so(-.9, -.75, -.4, -.95, .2, -.6, -.4, -.65), crown)] if crown else []) + [(el(-.68, -.58, .07), K)]
def swan(): return [('M-.8 -.7 C.4 -1.6 .5 -.2 .0 .7 C-.4 1.5 -.1 2.0 .4 2.1', WH, .42), (so(-.7, 1.8, .3, 1.5, 1.4, 1.0, 2.4, 1.2, 2.2, 2.5, 1.2, 3.0, -.3, 2.9), WH), (so(.4, 1.8, 1.4, 1.4, 2.4, 1.5, 1.4, 2.4), '#dfe5ea'), (el(-.65, -.8, .36, .3), WH), (po(-.85, -.95, -1.55, -.5, -.85, -.55), '#ee8a2a'), (el(-.72, -.85, .07), K)]
def pelican(c=WH, wing='#d9dde0'): return [('M-.5 -.6 C.7 -.9 .5 .4 .1 1.1', c, .42), (so(-.5, 1.2, .5, .6, 1.6, 1.2, 2.2, 2.7, .7, 3.0, -.5, 2.4), c), (so(.4, 1.2, 1.5, 1.4, 2.1, 2.8, .9, 2.3), wing), (el(-.35, -.6, .4, .35), c), (so(-.6, -.75, -2.0, .6, -1.9, .8, -.9, 1.1, -.3, .1), '#f2a13a'), (li(-.7, -.6, -1.9, .65), '#c9701d', .07), (el(-.42, -.68, .07), K)]
def duck(head, body, beak, ring=None, cheek=None): return [(so(-1.1, 1.3, .2, 1.0, 1.6, 1.0, 2.4, 1.6, 1.9, 2.8, 0, 3.0, -1.1, 2.4), body), (so(-.5, .2, .4, .2, .6, 1.4, -.8, 1.6), head), (so(-.75, .0, 0, -.75, .65, -.1, .4, .55, -.4, .6), head)] + ([(li(-.72, 1.1, .55, 1.0), ring, .17)] if ring else []) + ([(el(-.15, .1, .3, .22), cheek)] if cheek else []) + [(so(-.6, -.1, -1.5, .15, -1.5, .35, -.55, .35), beak), (el(-.25, -.15, .09), K)]
def puffin(): return [(so(-.8, .4, .8, .4, 1.3, 1.8, 1.4, 3.8, -1.9, 3.8, -1.3, 1.8), K), (so(-.8, .9, .2, .9, .3, 2.4, -.1, 3.6, -1.4, 3.6, -1.2, 1.9), WH), (el(0, -.05, .85, .8), K), (so(-.75, -.4, .1, -.55, .45, .0, .1, .5, -.65, .4), WH), (so(-.6, -.5, -1.3, -.3, -1.5, .15, -1.2, .4, -.6, .45), '#ee6a25'), (so(-.65, -.45, -.95, -.38, -.9, .4, -.62, .42), '#4a5b73'), (el(-.2, -.1, .1), K)]
def penguins():
    one = lambda x, y, k: [(el(x, y + 1.6 * k, .75 * k, 1.5 * k) + ' ' + el(x, y, .5 * k), K), (el(x - .1 * k, y + 1.75 * k, .5 * k, 1.2 * k), WH), (el(x + .22 * k, y + .15 * k, .14 * k, .22 * k), '#f0a92e'), (po(x - .4 * k, y - .1 * k, x - .95 * k, y + .08 * k, x - .4 * k, y + .12 * k), '#d8762a'), (el(x - .15 * k, y - .1 * k, .06 * k), WH)]
    return one(.7, .1, .95) + one(-.35, .7, .95) + one(-1.3, 1.6, .8)
def parrot(c, face, wing): return [(so(-.6, .4, .8, .3, 1.4, 1.6, 1.8, 3.8, .4, 3.4, -1.1, 2.4, -1.0, 1.2), c), (so(.2, 1.1, 1.2, 1.2, 1.8, 3.4, .8, 2.6), wing), (el(0, -.1, .85, .8), c), (so(-.75, -.3, -.1, -.35, .0, .15, -.5, .4), face), (so(-.65, -.45, -1.3, -.3, -1.35, .55, -1.05, .35, -.6, .4), '#3a3633'), (el(-.28, -.15, .1), K)]
def frog(c, belly, eye='#d8402c'): return [(so(-1.3, .8, 1.3, .8, 2.0, 2.4, 1.6, 3.8, -2.2, 3.8, -2.2, 2.4), c), (el(0, 2.2, .95, 1.1), belly), (both(el, .7, -.55, .42), c), (so(-1.3, -.1, -.6, -.55, .6, -.55, 1.3, -.1, 1.15, .7, 0, 1.05, -1.15, .7), c), (both(el, .72, -.58, .28), eye), (both(el, .72, -.58, .08, .22), K), ('M-1.0 .35 C-.4 .7 .4 .7 1.0 .35', K, .06)]
def lizard(c, mark, spikes=False, bands=False):
    o = [(so(-1.7, -.1, -1.2, -.75, -.3, -.7, .5, .0, 1.4, .9, 2.0, 2.2, 1.6, 3.8, -.8, 3.8, -.6, 2.0, -.9, .8, -1.6, .4), c)]
    if spikes: o += [(' '.join(po(x, y, x + .35, y - .4, x + .4, y + .35) for x, y in ((-.5, -.65), (0, -.3), (.5, .1), (.95, .6), (1.4, 1.2))), mark)]
    if bands: o += [(' '.join('M%s C%s' % (f(x, y), f(x - .3, y + .4, x - .7, y + .6, x - .9, y + 1.0)) for x, y in ((.1, -.3), (.9, .5), (1.5, 1.4), (1.8, 2.3))), mark, .26)]
    return o + [(el(-1.0, -.3, .13), '#f0c445'), (el(-1.0, -.3, .06, .12), K), (li(-1.65, .1, -.85, .2), K, .05)]
def gator(): return [(so(-2.6, .4, -1.2, .0, -.6, -.7, .3, -.6, 1.4, .4, 2.0, 2.0, 1.6, 3.8, -1.0, 3.8, -.6, 1.6, -1.4, .95, -2.6, .85), '#4b5a38'), (' '.join(po(x, .55, x + .1, .85, x + .2, .55) for x in (-2.4, -2.1, -1.8, -1.5, -1.2)), WH), (li(-2.5, .58, -.9, .52), '#2e3a22', .06), (el(-.45, -.35, .16), '#e0c23a'), (el(-.45, -.35, .06, .15), K), (' '.join(po(x, y, x + .15, y - .35, x + .4, y + .3) for x, y in ((.3, -.5), (.75, -.1), (1.15, .4), (1.5, 1.0))), '#36432a')]
def axolotl(): return [(' '.join(li(m * .8, y, m * 1.6, y - .5 + i * .35) for m in (1, -1) for i, y in enumerate((-.35, 0, .3))), '#d9486e', .24), (so(-.5, .7, .5, .7, 1.2, 2.2, 1.3, 3.8, -1.3, 3.8, -1.2, 2.2), '#f3b6c0'), (so(-1.05, -.3, -.5, -.75, .5, -.75, 1.05, -.3, .95, .5, .4, .85, -.4, .85, -.95, .5), '#f7c6ce'), (both(el, .62, -.1, .1), K), ('M-.45 .3 C-.2 .5 .2 .5 .45 .3', '#a8455c', .07)]
def armadillo(): return [(so(-.6, .4, .6, -.4, 1.8, .4, 2.4, 2.0, 2.2, 3.6, -.8, 3.6, -1.0, 1.6), '#9c8a78'), (' '.join('M%s C%s' % (f(x, y), f(x - .5, y + .8, x - .5, y + 1.6, x - .2, y + 2.4)) for x, y in ((.3, .2), (.8, .1), (1.3, .3), (1.8, .8))), '#6f6153', .1), (both(lambda x, y, a, b, t: el(x - .7, y, a, b, t), .25, -.75, .14, .38, .2), '#b59f8b'), (so(-1.0, -.5, -.4, -.5, -.2, .2, -.7, .8, -1.6, 1.4, -1.8, 1.25, -1.35, .4), '#b7a48f'), (el(-.95, .05, .08) + ' ' + el(-1.68, 1.3, .08), K)]
def sloth(): return [chest('#8a7357', 1.1), (el(0, 0, .95, .85), '#8a7357'), (el(0, .08, .72, .62), '#e6d5b4'), (both(el, .4, .02, .3, .17, .35), '#5a4633')] + eyes(.36, .0, .09) + snout(.24, K, .17)
def monkey(): return [chest('#c08a3a', .8), (both(el, .82, .0, .24), WH), (el(0, -.1, .85, .85), '#3d3a34'), (both(el, .3, .0, .38, .45) + ' ' + el(0, .4, .4, .3), WH), (el(0, .48, .3, .22), '#33302c')] + eyes(.3, .0, .12) + [(el(0, .36, .08, .05), '#8a6a5a')]

SKY, ICE, WOOD, SAND = '#dfe8f0>#0a6fc2', '#e8eff5>#0f6f93', '#cfe0c0>#2f7a4a', '#f0dfc2>#3f86c4'
COUGAR = ('#c08b54', '#f0dfc6', '#7a4f2a'); JAG = ('#d99a3c', '#f4e3c4', '#2f2118', True); LYNX = ('#a38f78', '#efe7da', '#4e4236', True, True)
FOX, GRAY, RED, COY = ('#d5652a', WH), ('#8b8f94', '#e9e7e2'), ('#9a6244', '#ead9c4'), ('#a88c6a', '#ecdfca')
LOOKS = {  # code: (sky, portrait, 'tail Name' ... or the plane's number and name)
 'BRN': (SKY, bear('#6b4529', '#b08a62', '#3f2818'), '211 Grizwald the Grizzly Bear|227 Grizwald the Bear|335 Jo Jo the Grizzly Bear|391 Grizwald the Bear|714 Cubby the Bear'),
 'POL': (ICE, bear('#f2efe6', '#e2dccd', '#a9a294'), '206 Alberta & Clipper the Polar Bears|353 Blanco the Polar Bear|366 Kit the Kermode Bear|711 Powder the Polar Bear'),
 'BLK': (WOOD, bear('#2a2826', '#a5835f', '#151413'), '654 Carmen the Black Bear'),
 'COU': (SAND, cat(*COUGAR), '208 Charlie the Cougar|352 Rio the Jaguarundi|385 Percy the Florida Panther|702 Courtney the Cougar|718 Cali the Mountain Lion'),
 'JAG': (WOOD, cat(*JAG), '381 Monte the Margay Cat|613 Sombra the Jaguar|626 Grace the Oncilla|712 Spot the Jaguar'),
 'LYN': (ICE, cat(*LYNX), '330 Junior the Lynx|337 Hunter the Bobcat|377 Odell the Lynx|706 Max the Lynx'),
 'FOX': (SKY, dog(*FOX), '229 Peachy the Fox|329 Trixie the Fox|376 Cruz the Island Fox|387 Joaquin the Kit Fox|393 Nevada the Red Fox|674 Peachy the Fox'),
 'WLF': (ICE, dog(*GRAY), '369 Chinook the Gray Wolf|652 Lobo the Gray Wolf|704 Virginia the Wolf|717 Luna & Lilly the Wolves|719 Midnight the Wolf'),
 'COY': (SAND, dog(*COY), '214 Carl the Coyote|383 Manteo the Red Wolf|715 Cactus the Coyote|721 Cody & Dakota the Coyotes'),
 'DER': (WOOD, deer('#a9744a', WH, 'antlers'), '301 Wilbur the Whitetail|372 Watson the Key Deer'),
 'FWN': (WOOD, deer('#b9783f', WH, spots=True), '348 Clover the Deer Fawn'),
 'ELK': (SKY, deer('#9a7650', '#d8c3a0', 'big', neck='#5a3f2a'), '201 Yukon the Caribou|213 Montana the Elk|360 Ruby the Reindeer|370 Elrey the Elk|649 Yukon the Caribou'),
 'PRG': (SAND, deer('#b57c46', WH, 'prongs'), '209 Andre the Pronghorn Antelope|233 Buck the Pronghorn|655 Buck the Pronghorn'),
 'RAM': (SKY, ram('#8d6c4e', '#efe6d8', '#c7a877'), '202 Colorado the Bighorn Sheep|323 Colorado the Bighorn Sheep|616 Sierra the Bighorn Sheep'),
 'GOT': (SKY, goat(), '216 Cliff the Mountain Goat|305 Cliff the Mountain Goat|722 Xavier the Mountain Goat'),
 'RAC': (WOOD, masked('#85827c', WH, '#24221f'), '351 Joey the Opossum|361 Wylie the Coati|362 Wellington the Black-Footed Ferret|365 Marshall the Ring-Tailed Cat|720 Crockett the Raccoon'),
 'BDG': (SAND, badger(), '671 Honey the Badger|708 Jim Bob the Badger|713 Mitch the Wolverine'),
 'OTR': (SKY, small('#6a4a33', '#c9ab88'), '235 Pike the Otter|328 Scout the Pine Marten|336 Rosie the River Otter|363 Ward the Beaver|437 Rosie the River Otter|612 Kari the Fisher'),
 'PRD': (SAND, small('#c0925c', '#ecd6b2'), '236 Marty the Marmot|303 Poppy the Prairie Dog|331 Choo the Pika|436 Choo the Pika|622 Buttercup the Utah Prairie Dog'),
 'CHP': (WOOD, small('#b0703a', '#f1dfc0', stripe='#33241a'), '232 Sammy the Squirrel|332 Hazel the Chipmunk'),
 'ERM': (ICE, small(WH, '#ffffff'), '339 Eccles the Ermine'),
 'RAB': (SAND, rabbit('#a68a6a', WH), '219 Jack the Rabbit|304 Jack the Rabbit|349 Hops the Rabbit|395 Sage the Pygmy Rabbit'),
 'BIS': (SAND, bison(), '207 Thunder the Bison|313 Wiley the Bison|645 Thunder the Bison'),
 'STR': (SAND, steer(), '347 Lone Star the Longhorn Steer'),
 'MOO': (SKY, moose(), '312 Chocolate the Moose'),
 'HRS': (SKY, horse(), '203 Sally the Mustang|307 Champ the Bronco|343 Meadow & West the Horses'),
 'SEA': (ICE, seal('#8c7f70', '#d9cfc0'), '338 North the Harp Seal|341 Fran the Sea Lion|665 George the Steller Sea Lion'),
 'WAL': (ICE, seal('#8a6550', '#c7a58d', True), '716 Seymour the Walrus'),
 'MAN': ('#8fd3e0>#0a6fa8', manatee(), '238 Hugh the Manatee|374 Crystal the Florida Manatee'),
 'ORC': ('#8fd3e0>#0a5fa0', fish('#14181d', WH, 'orca'), '205 Ozzy the Orca|610 Ozzy the Orca'),
 'SHK': ('#8fd3e0>#0a6fa8', fish('#6f7f8b', '#e6ebee'), '220 Finn the Tiger Shark|382 Sonny the Lemon Shark|614 Clark & Coral the Caribbean Reef Sharks|637 Finn the Oceanic Whitetip Shark|662 Martillo the Bonnethead Shark'),
 'HAM': ('#8fd3e0>#0a6fa8', fish('#7b8a80', '#e6ebee', 'hammer'), '388 Rocket the Hammerhead Shark'),
 'WHS': ('#8fd3e0>#0a6fa8', fish('#3f5f78', '#dfe6ea', 'spots'), '342 Baja the Whale Shark'),
 'DOL': ('#8fd3e0>#0a6fa8', fish('#7f93a3', '#e8edf0', 'dolphin'), '311 Mia the Dolphin'),
 'BEL': ('#8fd3e0>#0a6fa8', fish('#eef2f4', '#ffffff', 'whale'), '392 Kenai the Beluga Whale'),
 'RAY': ('#8fd3e0>#0a6fa8', ray(), '631 Pearl the Spotted Eagle Ray'),
 'TUR': ('#8fd3e0>#0a6fa8', turtle(), '210 Sheldon the Sea Turtle|316 Shelly the Sea Turtle|368 Cortez the Green Turtle|396 Ted the Sea Turtle|648 Sheldon the Sea Turtle'),
 'TOR': (SAND, turtle('#8a7450', '#6b5634', '#c9ae78'), '379 Hudson the Bog Turtle|384 Mojave the Desert Tortoise'),
 'EGL': (SKY, eagle(WH, '#3d2a1e'), '204 Freedom the Bald Eagle|603 Frederick the Bald Eagle|604 Maria the Bald Eagle|605 Edward the Bald Eagle|709 Steve the Eagle'),
 'GEG': (SKY, eagle('#8a5a2c', '#4f3520', '#e0a92a'), '634 Holly the Aplomado Falcon|710 Fallon the Falcon|723 Gordon the Golden Eagle'),
 'HRP': (WOOD, eagle('#a7adb3', '#2f3338', '#4a4a4a', '#5d646b', True), '619 Royal the Harpy Eagle|650 Morrison the Crested Caracara'),
 'CON': (SAND, eagle('#e08a54', '#17171a', '#e8dcc6'), '609 Hamber the California Condor'),
 'OWL': (WOOD, owl('#7a5f44', '#d9c6a4', '#e9dcc2'), '371 Parish & Daisy the Burrowing Owls|386 Forest the Northern Spotted Owl|389 Rocky the Saw Whet Owl|701 Otto the Owl|705 Ferndale the Pygmy Owl'),
 'BLU': (WOOD, perched('#2c6fc7', '#d9824a', '#2c6fc7'), '230 Betty the Bluebird'),
 'JAY': (WOOD, perched('#3a78c9', '#dfe5ea', '#3a78c9', crest='#3a78c9'), '326 Skye the Blue Jay|435 Skye the Blue Jay|646 Cedar the Florida Scrub Jay'),
 'CAR': (ICE, perched('#c4202c', '#d92f38', '#d92f38', '#ee7a2c', '#c4202c', K, long=.25), '228 Orville the Red Cardinal'),
 'TAN': (WOOD, perched('#d3222c', '#df3038', '#df3038', '#d8cdb8', wing=K), '354 Scarlet the Tanager'),
 'ORI': (WOOD, perched(K, '#f08a1c', K, '#6f7a85'), '359 Cookie the Oriole'),
 'BUN': (WOOD, perched('#7fae2e', '#d9303a', '#2f58b5', '#8a8f96'), '317 Georgia the Painted Bunting'),
 'WPK': (WOOD, perched(K, WH, WH, '#4a4f55', '#cf2a2a', long=.8), '309 Weston the Woodpecker|625 Pine the Red-Cockaded Woodpecker'),
 'HUM': (WOOD, perched('#2f8a4c', WH, '#2f8a4c', long=1.3, mask='#c81f5a'), '318 Flower the Hummingbird|633 Stewart the Red-Billed Streamertail'),
 'WAR': (WOOD, perched('#4f5a66', '#f4d02f', '#f4d02f'), '630 Abaco the Kirtland\'s Warbler|641 Emmitt the Golden-Cheeked Warbler'),
 'MCK': (SKY, perched('#8c9299', '#e4e6e7', '#8c9299', wing='#4b5057'), '346 Al the Roadrunner|350 Miracle the Seagull|367 Austin the Northern Mockingbird|373 Francie the Piping Plover|378 Lewis the Greater Sage-Grouse|624 Cloud the Three-Wattled Bellbird'),
 'QUE': (WOOD, perched('#1f9a63', '#d3222c', '#1f9a63', '#e8c43a', '#1f9a63'), '380 Verde the Resplendent Quetzal|656 Quin the Great Curassow'),
 'PAR': (WOOD, parrot('#3f9a3c', '#e8f0e0', '#2a63b0'), '390 Juan the Puerto Rican Parrot|635 Domingo & Andrea the Hispaniolan Parakeets'),
 'FLA': (SKY, wader('#f2788f', '#e8647c', '#f4c9c4', wing='#e2566f'), '223 Francesca the Flamingo|308 Flo the Flamingo'),
 'HER': (WOOD, wader('#8fa3b5', '#5e564c', '#d9a53a', crown=K, wing='#6d8296'), '334 Stretch the Great Blue Heron'),
 'CRA': (SAND, wader(WH, '#3a3633', '#8a8468', crown='#c22a2a', wing='#e2e6e8'), '358 Ichabod the Whooping Crane'),
 'SWN': ('#8fd3e0>#0a6fa8', swan(), '324 Summer the Swan'),
 'PEL': ('#8fd3e0>#0a6fa8', pelican(), '375 Piper the White Pelican'),
 'DUC': ('#8fd3e0>#3a7f5a', duck('#17694a', '#a39c90', '#e6b52c', WH), '356 O\'Malley the Mallard Duck'),
 'EID': (ICE, duck(WH, '#c78a4a', '#6d7a86', K), '621 Wilhelm the Steller\'s Eider'),
 'PUF': (ICE, puffin(), '218 Paxton the Puffin|322 Captain the Puffin'),
 'PEN': (ICE, penguins(), '344 Ed, Edwin & Eddie the Penguins'),
 'FRG': (WOOD, frog('#4fae3a', '#eef0c8'), '221 Bugsy the Tree Frog|611 Bori the Coqui Llanero|644 Leaf the Morelet\'s Tree Frog'),
 'TOA': (SAND, frog('#a3813f', '#e6d6a4', '#d9b13a'), '394 Rivero the Puerto Rican Crested Toad'),
 'LIZ': (SAND, lizard('#b08a55', '#7a5a34', True), '310 Sunny the Collared Lizard|405 McCall the Flat-tail Horned Lizard|651 Jaragua the Ricord\'s Rock Iguana|669 Mason the Texas Horned Lizard'),
 'GIL': (SAND, lizard('#e58a4a', '#2a2320', bands=True), '670 Kevin the Gila Monster'),
 'SAL': (WOOD, lizard('#2c3322', '#7fbf4a', bands=True), '413 Adams the Green Salamander'),
 'GAT': (WOOD, gator(), '629 Harper the American Alligator'),
 'AXO': ('#8fd3e0>#0a6fa8', axolotl(), '606 Luis the Axolotl|639 Axl the Axolotl'),
 'ARM': (SAND, armadillo(), '364 Tex the Armadillo'),
 'SLO': (WOOD, sloth(), '620 Tico the Two-Toed Sloth'),
 'MNK': (WOOD, monkey(), '615 Manuel the Squirrel Monkey'),
}
NAMES = {}
for code, (sky, who, planes) in LOOKS.items():
    at = dict(x=.1, y=-.05, k=.145) if code in ('HAM', 'DOL', 'TUR', 'TOR') else dict(x=.0, y=-.04, k=.17) if code in ('SHK', 'WHS', 'BEL', 'ORC', 'RAY') else dict(x=.08, y=-.12, k=.14) if code in ('FLA', 'HER', 'CRA', 'SWN', 'PEL', 'DUC', 'EID', 'PEN', 'GAT') else dict(x=.05, y=-.08, k=.165) if code in ('BLU', 'JAY', 'CAR', 'TAN', 'ORI', 'BUN', 'WPK', 'HUM', 'WAR', 'MCK', 'QUE', 'LIZ', 'GIL', 'SAL', 'STR', 'MOO', 'ELK', 'DER', 'HRS', 'ARM') else {}
    for p in planes.split('|'):
        n, name = p.split(' ', 1); paint('F9' + code, name, 'N%sFR' % n, 'FFT', fin=fin(sky) + put(who, **at))
