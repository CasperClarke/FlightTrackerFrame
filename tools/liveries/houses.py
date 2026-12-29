"""Paint for private and corporate aircraft: the maker's own style when nothing better is known, the big fleets, and single
aircraft copied from photos. Same frames as airlines.py; b also works on a fin, so a stripe can run from the body up it."""
from airlines import W, f, fin, disc, all_, A, air

def curve(pts):
    """A smooth line through the points, as Bezier pieces."""
    o = ''
    for i in range(len(pts) - 1):
        a, b, c, d = pts[max(0, i - 1)], pts[i], pts[i + 1], pts[min(len(pts) - 1, i + 2)]
        k = (c[0] - b[0]) / 3; m = lambda p, q: (q[1] - p[1]) / (q[0] - p[0]) if q[0] != p[0] else 0
        o += ' ' + f('C', b[0] + k, b[1] + k * m(a, c), c[0] - k, c[1] - k * m(b, d), c[0], c[1])
    return o
def ribbon(cs, *nodes):
    """Bands of color side by side along the body. nodes: x along the body, y of the top edge (0 the roof, 1 the belly), width of all together."""
    o, n = [], len(cs)
    for i, c in enumerate(cs):
        if c is None: continue
        up = [(x, y + w * i / n) for x, y, w in nodes]; down = [(x, y + w * (i + 1) / n) for x, y, w in reversed(nodes)]
        o.append(['b', f('M', *up[0]) + curve(up) + ' ' + f('L', *down[0]) + curve(down) + ' Z', c])
    return o
def under(c, *nodes): return [['b', f('M', *nodes[0]) + curve(list(nodes)) + ' L1.2 3 L-.2 3 L-.2 ' + '%.3f' % nodes[0][1] + ' Z', c]]
def bolt(c, y=.42, h=.09): return [['b', f("M.0", y, "L.5", y - .02, "L.44", y + h * .9, "L 1", y - .06, "L1", y - .02, "L.40", y + h * 1.9, "L.46", y + h, "L0", y + h, "Z"), c]]

def house(code, name, body, up=None, base=W):
    """A maker's own style, for any aircraft it built, so without a tail number. up: what continues on the fin; the same as on the body unless given."""
    air(code, '', name, None, body, body if up is None else up, base, None, base=base)
def own(code, name, body, ink, at, up=None, wl=None, base=W, **k):
    """Real paint. at: where the tail number goes: body, eng or fin."""
    air(code, '', name, None, body, body if up is None else up, base, wl, base=base, reg=[ink, at] + ([base] if at == 'body' else []), **k)

NAVY, SILVER, GOLD = '#14284b', '#aab4bf', '#a88f5c'
FLOW = [(-.02, .84, .05), (.12, .74, .08), (.3, .67, .09), (.6, .64, .1), (.8, .5, .16), (.93, .2, .3), (1.05, -.2, .5)]
def flow(k=1.0, dy=0): return [(x, y + dy, w * k) for x, y, w in FLOW]

house('GULF', 'Gulfstream', ribbon([NAVY, None, SILVER], *flow()))
house('BOMB', 'Bombardier', ribbon(['#2b3036', '#b3202c'], *flow(.8, .06)))
house('DASS', 'Dassault', ribbon(['#1d3f7a', None, GOLD], *flow(.7, .02)))
house('CITA', 'Cessna Citation', ribbon(['#1c3557', None, '#7e8a96'], *flow(.8)))
house('EMBR', 'Embraer', ribbon(['#0f3d6b', '#8f9ba7'], *flow(.8, .05)))
house('LEAR', 'Learjet', ribbon(['#23272c', None, '#a81f2b'], *flow(.7)))
SWOOP = [(-.02, .5, .1), (.2, .55, .12), (.45, .62, .13), (.7, .5, .16), (.9, .2, .22), (1.05, -.25, .4)]
house('CESS', 'Cessna', under('#1f3f73', (-.02, .66), (.2, .72), (.45, .8), (.7, .62), (.86, .36), (1.05, -.1)) + ribbon(['#9aa7b4'], *[(x, y + .02, w * .55) for x, y, w in SWOOP]), up=[])
A['CESS']['fin'] = A['CESS']['body']
house('PIPE', 'Piper', under('#8e1f2b', (-.02, .7), (.25, .76), (.5, .8), (.72, .6), (.88, .34), (1.05, 0)) + ribbon(['#c9a24a'], *[(x, y + .07, w * .3) for x, y, w in SWOOP]))
house('CIRR', 'Cirrus', ribbon(['#3a4149', '#b7222d'], (-.02, .62, .1), (.25, .72, .14), (.5, .76, .16), (.75, .5, .2), (.92, .1, .34), (1.05, -.5, .6)))
house('BEEC', 'Beechcraft', ribbon(['#1c2f57', None, GOLD], (-.02, .5, .12), (.3, .56, .16), (.6, .56, .18), (.8, .4, .22), (1.02, 0, .34)))
house('KING', 'King Air', under('#1b2f55', (-.02, .62), (.2, .74), (.5, .82), (.75, .66), (.9, .36), (1.05, -.1)) + ribbon([GOLD], (-.02, .57, .03), (.2, .69, .035), (.5, .77, .035), (.75, .6, .045), (.9, .29, .06), (1.05, -.2, .09)))
house('MOON', 'Mooney', ribbon(['#16456e', None, '#5f91ba'], (-.02, .48, .14), (.4, .52, .2), (.7, .42, .22), (1.02, .1, .3)))
house('PILA', 'Pilatus', ribbon(['#7d1d27', None, '#8f9aa5'], (-.02, .7, .08), (.2, .66, .12), (.55, .66, .13), (.78, .48, .2), (.92, .12, .32), (1.05, -.4, .5)))
house('DAHE', 'Daher', ribbon(['#22384f', '#a7b1bb'], (-.02, .72, .08), (.25, .68, .12), (.55, .68, .13), (.8, .46, .2), (1.03, -.2, .5)))
house('CUBY', 'Piper Cub', bolt('#17191c'), up=[], base='#f4b41a')
A['CUBY']['top'] = dict(hull=['#f4b41a'], fin='#f4b41a', wing='#f4b41a')  # Its black stripe is only on the side.
house('ROBI', 'Robinson', ribbon(['#d9dee3'], (0, .66, .07), (.4, .68, .07), (.6, .56, .07), (1, .38, .07)), base='#9c1f28')
house('BELL', 'Bell', under('#1d3a6b', (0, .72), (.3, .72), (.5, .5), (.7, .3), (1, .34)) + ribbon(['#b9222d'], (0, .66, .05), (.3, .66, .05), (.5, .44, .05), (.7, .24, .05), (1, .28, .05)))
house('AIRH', 'Airbus Helicopters', under('#23415f', (0, .74), (.3, .76), (.5, .56), (.7, .3), (1, .3)) + ribbon(['#9fb0bf'], (0, .67, .05), (.3, .69, .05), (.5, .48, .05), (.7, .22, .05), (1, .22, .05)))

# ---- fleets
own('EJA', 'NetJets', ribbon(['#25272c', None, '#7c1f2c', None, '#25272c'], (-.02, .72, .08), (.12, .68, .09), (.3, .62, .1), (.6, .56, .11), (.76, .5, .16), (.9, .24, .32), (1.05, -.35, .6)), '#25272c', at='eng')
# Which paint for which type, when nothing better is known. The first that fits wins.
MAKERS = [('GULF', 'GLF.|GA[4-8]C|G280|G150|GALX|ASTR|G159'), ('BOMB', 'CL30|CL35|CL60|GL[5-8]T|GLEX'), ('DASS', 'FA.*|F900|F2TH'), ('EMBR', 'E50P|E55P|E545|E550'), ('LEAR', 'LJ..'),
 ('CITA', 'C25.|C5[0-6].|C6[58].|C700|C750'), ('CUBY', 'J3|CUB'), ('PIPE', 'P.*'), ('CIRR', 'SR2.|S22T|SF50'), ('KING', 'BE20|BE30|B350|BE9.|BE10|B190'), ('BEEC', 'BE..|B36T|T34.'), ('MOON', 'M20.'), ('CESS', 'C[1-4]..|C72R|C82.|C77R|T206|T210'),
 ('PILA', 'PC..'), ('DAHE', 'TBM.|TOBA|TB20'), ('ROBI', 'R[24]4|R22|R66'), ('BELL', 'B0.*|B[24]..|B505'), ('AIRH', 'EC..|AS..|H1[3-6].|H125|H500')]
MAKERS.insert(0, ('PILA', 'PC12|PC24'))
# Callsigns and owners of the fleets above.
FLEETS = {'EJA': 'EJA'}; FLEET_NAMES = {'netjets': 'EJA'}
# ---- single aircraft, from photos
def on_g280(d):
    """A path in the photo's points (see private.level), in the body's frame."""
    from private import level
    o, have = [], []
    for w in d.split():
        if w[0].isalpha(): o.append(w[0]); w = w[1:]
        if not w: continue
        have.append(float(w))
        if len(have) == 2: x, y = level(*have); o.append('%.4f %.4f' % ((x - 12) / 1631, (y - 440) / 225)); have = []
    return ' '.join(o)
MAROON, TAN, GREEN = '#33161c', '#b08a5a', '#1b5a31'
AB = [['b', on_g280(d), c] for d, c in (
    ('M104 623 C180 606 280 594 365 588 C600 574 900 554 1170 537 C1320 526 1440 502 1520 462 C1570 440 1610 416 1650 386 L1650 428 C1600 446 1560 464 1508 486 C1420 518 1300 540 1170 545.5 C900 562 600 581 365 593.5 C280 599 180 611 104 625 Z', MAROON),
    ('M96 627 C180 610 280 599.5 365 594.5 C600 582 900 563.5 1170 547 C1300 541.5 1420 520 1508 488 C1560 467 1604 449 1650 436 L1650 462 C1590 484 1540 504 1480 520 C1400 540 1300 550 1170 554.5 C900 569.5 600 587 365 599 C280 604 180 614 96 629 Z', TAN),
    ('M90 631 C180 614 280 605 365 600 C600 588.5 900 571.5 1170 556.5 C1300 552 1400 542 1480 522 C1540 507 1590 487 1650 465 L1650 480 C1590 502 1540 520 1480 535 C1400 551 1300 560 1170 564 C900 578 600 594 365 605 C280 609.5 180 618 90 633 Z', GREEN),
    ('M362 492 Q362 477 376 477 L436 476 Q449 476 449 490 L453 634 Q453 646 440 647 L380 651 Q368 651 368 638 Z M367 492 L374 638 Q374 645 380 645 L440 641 Q447 641 447 634 L444 490 Q444 482 436 482 L376 483 Q367 483 367 492 Z', TAN))]
own('N565AB', 'N565AB', AB, '#1f6b3a', at='fin', base='#f8f6f1', wl='#dfe6ea',
      tip=[['b', on_g280('M1280 516 L1480 511 L1480 521 L1280 527 Z'), MAROON], ['b', on_g280('M1280 529 L1480 523 L1480 535 L1280 541 Z'), TAN], ['b', on_g280('M1280 543 L1480 537 L1480 546 L1280 552 Z'), GREEN]])

# The Dreamlifter, from a photo of N718BA.
air('LCF', '', 'Dreamlifter', dict(s='DREAM  LIFTER', c='#2f4a7d', big=1, size=.3, x=.1, sp=.09), [['t', "M1.21 .2 C1.42 .27 1.45 .6 1.18 .72 C1.33 .58 1.35 .36 1.21 .2 Z", '#1c4fae']], fin('#1746a8>#0f3590'), '#1a4cb0', W)

MAKERS[:0] = [('LCF', 'BLCF'), ('BELUG', 'A3ST'), ('BELXL', 'A337')]
TAILS = {'N565AB': 'N565AB', **{t: 'LCF' for t in ('N249BA', 'N718BA', 'N747BC', 'N780BA')},
         'N862GT': ('GTIKN', 'Kuehne+Nagel'), 'N864GT': 'GTIW', 'N865GT': 'GTIW'}  # Tail number to paint.
