"""Paint for private and corporate aircraft: the maker's own style when nothing better is known, the big fleets, and single
aircraft copied from photos. Same frames as airlines.py; b also works on a fin, so a stripe can run from the body up it."""
from airlines import W, f, fin, disc, all_, circle, A, air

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
def word(s, c, size, x, y, slant=.12, bold=.06, turn=0): return [['c', '=' + s, c, size, x, y, bold, slant, turn]]
def rear(c, x=.62, lean=.2, low=None):
    """Everything behind a slanting edge, down over the fin; low: how far forward it runs along the belly."""
    return [['b', f('M', x + lean, '-3 C', x + lean * .7, .2, x + lean * .3, .7, low if low is not None else x - lean * .4, '1.3 L1.4 1.3 L1.4 -3 Z'), c]]
_dk = '#23262b'
own('LXJ', 'Flexjet', ribbon([_dk, '#b58a3c', None, '#8f1d2a'], (-.02, .7, .07), (.15, .7, .07), (.45, .66, .08), (.7, .54, .1), (.88, .3, .16), (1.05, -.1, .3)), W, at='eng', up=fin(_dk) + [['f', 'M-3 .06 L3 .06 L3 .1 L-3 .1 Z', '#b58a3c']], base='#f3f1ec', wl=_dk)
A['LXJ'].update(eng=_dk)
_ab, _ar = '#1c3f8f', '#c8202f'
own('CXK', 'ATP', ribbon([_ab, None, _ar], (-.02, .66, .13), (.3, .7, .13), (.6, .62, .15), (.85, .42, .2), (1.05, .1, .3)), _ab, at='body', up=fin(_ab) + [['f', 'M-3 .02 L3 .02 L3 .09 L-3 .09 Z', _ar]] + word('ATP', W, .34, .0, .1))
_ub = '#1467c8'
own('WUP', 'Wheels Up', rear('#0f2f6b', .66, .24, .3) + rear(_ub, .72, .24, .4), '#0f2f6b', at='eng', up=fin(_ub) + word('UP', W, .42, .0, .12))
_pn, _pb = '#132c5c', '#1f7fd0'
own('CNS', 'PlaneSense', under(_pb, (-.02, .56), (.2, .66), (.5, .7), (.75, .56), (.9, .3), (1.05, -.1)) + under(W, (-.02, .66), (.2, .75), (.5, .78), (.75, .66), (.9, .42), (1.05, .06)) + under(_pn, (-.02, .69), (.2, .78), (.5, .81), (.75, .69), (.9, .46), (1.05, .1)),
    _pn, at='body', up=[['c', 'M.02 -3 L3 -3 L3 3 L.02 3 Z', _pb], ['c', 'M.1 -3 L3 -3 L3 3 L.1 3 Z', _pn]])
_ug = '#0b5a3c'
own('NDU', 'University of North Dakota', under(_ug, (-.02, .72), (.3, .8), (.55, .78), (.8, .62), (1.05, .38)) + ribbon(['#d9802e'], (-.02, .66, .035), (.3, .74, .035), (.55, .72, .035), (.8, .56, .035), (1.05, .32, .035)), '#1a1d20', at='body', up=fin(_ug) + word('UND', W, .27, .02, .1, 0, .05, -1.1))
_cn, _cr = '#1b2f66', '#c2202c'
own('CAP', 'Civil Air Patrol', under(_cn, (-.02, .6), (.3, .66), (.6, .62), (.85, .44), (1.05, .2)) + ribbon([_cr], (-.02, .53, .06), (.3, .59, .06), (.6, .55, .06), (.85, .37, .06), (1.05, .13, .06)), _cn, at='body',
    up=fin(_cr) + [['c', circle(.2, .02, .0), W], ['c', 'M.02 -.17 L.17 .09 L-.13 .09 Z', _cn], ['c', circle(.045, .02, .01), _cr]])
_eb, _eg = '#1d4c9f', '#c9a13b'
own('ERAU', 'Embry-Riddle', under(_eb, (-.02, .56), (.2, .74), (.45, .8), (.65, .68), (.82, .46), (1.05, .0)) + ribbon([_eg], (-.02, .5, .035), (.2, .68, .035), (.45, .74, .035), (.65, .62, .035), (.82, .4, .035), (1.05, -.06, .035)), _eb, at='body',
    up=fin(_eb) + [['c', 'M-.24 .16 C-.1 .14 -.04 .02 .0 -.3 C.06 -.2 .1 -.16 .24 -.24 C.2 -.02 .12 .08 .02 .14 L.12 .2 L-.04 .22 Z', W]])
_oc, _on = '#1f86d6', '#14316e'
own('OXF', 'CAE', rear(_oc, .58, .2) + rear(_on, .74, .2), W, at='body', up=fin(_on) + word('CAE', W, .27, .02, .06), wl='#f7f9fb')
A['OXF']['reg'][2] = _oc
own('VJT', 'VistaJet', ribbon(['#c8202f'], (-.02, .62, .035), (.2, .6, .035), (.55, .56, .04), (.75, .46, .05), (.92, .18, .08), (1.05, -.1, .12)), '#3a4047', at='eng', base='#cfd3d7',
    up=[['c', 'M-.26 .08 L.02 -.02 L.24 -.24 L.12 .02 L.2 .12 L.02 .08 Z', '#c8202f']], also='VJA')
_vn, _vr = '#16244f', '#c4202e'
own('EVAC', 'Air Evac Lifeteam', [['b', 'M-.2 -3 L1.3 -3 L1.3 2 L.72 2 C.6 .75 .4 .5 -.2 .46 Z', _vn], ['b', 'M-.2 .46 C.4 .5 .6 .75 .74 2 L.69 2 C.56 .9 .36 .64 -.2 .6 Z', W], ['b', 'M-.2 .6 C.36 .64 .56 .9 .69 2 L.6 2 C.5 1 .3 .8 -.2 .78 Z', _vr]]
    + [['b', circle(.008, x, y), W] for x, y in ((.42, .1), (.46, .24), (.5, .12), (.54, .26), (.58, .14), (.62, .3), (.66, .2))], None, at='body', up=fin(_vn), base=W)
_mn = '#1a3570'
own('AMTH', 'Air Methods', rear('#c4202e', .42, .12) + rear(_mn, .435, .12) + [['b', 'M.505 .2 L.52 .2 L.52 .38 L.548 .3 L.555 .36 L.53 .45 L.555 .54 L.548 .6 L.52 .52 L.52 .7 L.505 .7 L.505 .52 L.477 .6 L.47 .54 L.495 .45 L.47 .36 L.477 .3 L.505 .38 Z', W]], None, at='body', up=fin(_mn))
_fp = '#4d148c'
own('FDXF', 'FedEx feeder', rear(_fp, .84, .1), None, at='body', up=fin(_fp) + [['c', '=Fed', W, .2, -.12, .12, .03, 0, 0], ['c', '=Ex', '#ff6200', .2, .12, .12, .03, 0, 0]])
A['FDXF']['text'] = dict(s='FedEx', parts=[['Fed', _fp], ['Ex', '#ff6200']], size=.5, big=1, x=-.02)
A['AMTH']['top'] = dict(hull=[W] * 5 + ['#c4202e'] + [_mn] * 6, fin=_mn)
for _k in ('FDXF', 'EVAC', 'AMTH'): del A[_k]['reg']
# Air ambulances, border patrol and flight schools, from photos.
_STAR = 'M-.03 -.17 L.03 -.17 L.03 -.052 L.132 -.111 L.162 -.059 L.06 0 L.162 .059 L.132 .111 L.03 .052 L.03 .17 L-.03 .17 L-.03 .052 L-.132 .111 L-.162 .059 L-.06 0 L-.162 -.059 L-.132 -.111 L-.03 -.052 Z'
def star_of_life(c, x=.0, y=.0, k=1.0): return [['c', _moved(_STAR, x, y, k), c]]
def _moved(d, x, y, k):
    r, n = [], 0
    for w in d.replace('L', ' L ').replace('M', ' M ').replace('Z', ' Z').split():
        if w in 'MLZ': r.append(w); continue
        r.append('%.3f' % (float(w) * k + (y if n % 2 else x))); n += 1
    return ' '.join(r)
_py, _pk = '#f6b41a', '#17191d'
own('PHIH', 'PHI', [['b', 'M.5 -3 L1.4 -3 L1.4 3 L.62 3 C.62 1 .6 .5 .5 -3 Z', _pk]] + ribbon([_pk], (-.02, .5, .05), (.16, .7, .07), (.36, .8, .08), (.56, .66, .2)) + [['b', 'M.93 -3 L1.4 -3 L1.4 3 L.95 3 Z', _py]], None, at='body', up=fin(_pk) + [['f', 'M-3 -3 L3 -3 L3 .3 L-3 .3 Z', _py]], base=_py)
_lb, _lr = '#17479e', '#d3222f'
own('LIFN', 'Life Flight Network', under('#0e2c66', (-.02, .6), (.25, .74), (.5, .66), (.7, .42), (1.05, .4)) + ribbon([_lr, W], (-.02, .56, .06), (.25, .7, .07), (.5, .6, .08), (.7, .36, .1), (1.05, .34, .1)), None, at='body', up=fin(_lb) + [['f', 'M-3 .3 L3 .3 L3 .42 L-3 .42 Z', W], ['f', 'M-3 .46 L3 .46 L3 .58 L-3 .58 Z', _lr]], base=_lb)
A['LIFN']['text'] = dict(s='LIFE FLIGHT', c=W, size=.17, big=1, x=1.1, y=.5)
_rr = '#bb1420'
own('RCHM', 'REACH', under('#8f0e18', (-.02, .8), (.3, .86), (.5, .7), (.7, .5), (1.05, .5)), None, at='body', up=fin(_rr) + star_of_life(W), base=_rr)
A['RCHM']['text'] = dict(s='REACH', c=W, size=.24, big=1, x=-.33, i=1, y=1.12)
_cb, _cg = '#12449c', '#d9a62e'
own('CBPA', 'Customs and Border Protection', [], None, at='body', up=fin(W) + [['f', 'M-3 .3 L3 .3 L3 .36 L-3 .36 Z', _cg], ['f', 'M-3 .36 L3 .36 L3 .7 L-3 .7 Z', _cb]])
A['CBPA']['body'] = [['b', 'M.49 -3 L.66 -3 L.61 3 L.42 3 Z', _cb], ['b', 'M.66 -3 L.672 -3 L.622 3 L.61 3 Z', _cg], ['b', 'M.678 -3 L.684 -3 L.634 3 L.628 3 Z', '#c4202e']]
_gn, _gr = '#15234b', '#c4202e'
own('GDNF', 'Guardian Flight', rear(_gn, .78, .2, .5) + ribbon([_gr, None, _gr, None, _gr], (.3, 1.0, .1), (.45, .82, .2), (.62, .5, .34), (.8, .02, .5), (.95, -.6, .8)), None, at='body', up=fin(_gn) + star_of_life(W, -.02, -.06, .8))
_sk = '#1b1e24'
own('SKYB', 'Skyborne', [['b', 'M-.2 .42 L.16 .44 L.14 .56 L-.2 .58 Z M.4 .42 L.62 .4 L.6 .52 L.42 .54 Z', _sk], ['b', 'M.62 .4 L1.05 .22 L1.05 .27 L.61 .46 Z', _sk]], _sk, at='body', up=[['c', 'M.12 -.22 C-.02 -.28 -.18 -.18 -.12 -.06 C-.06 .04 .06 .02 .05 .1 C.03 .18 -.1 .16 -.16 .1 C-.12 .26 .14 .28 .16 .1 C.18 -.04 -.02 -.04 -.02 -.12 C-.01 -.2 .08 -.2 .12 -.22 Z', _sk], ['c', 'M.24 -3 L3 -3 L3 3 L.24 3 Z', _sk]])
_hb2 = '#1f3f80'
own('HILL', 'Hillsboro Aero Academy', [['b', 'M.42 .76 L.76 .58 L.79 .3 L.825 .48 L.85 .36 L.89 .5 L1.05 .4 L1.05 .46 L.88 .6 L.42 .84 Z', _hb2], ['b', 'M.79 .3 L.797 .42 L.81 .4 Z M.85 .36 L.855 .45 L.868 .43 Z', W], ['b', 'M.3 .88 L.78 .7 L1.05 .5 L1.05 .53 L.78 .74 L.3 .93 Z', '#6fa3d8']], _hb2, at='body', up=[])
A['HILL']['fin'] = [['f', 'M-3 .62 L3 .5 L3 .56 L-3 .7 Z', _hb2]]
A['CBPA']['top'] = dict(hull=[W] * 5 + [_cb] * 2 + [W] * 3, fin=W)
A['PHIH']['top'] = dict(hull=[_py] * 5 + [_pk] * 4 + [_py], fin=_pk)
A['GDNF']['top'] = dict(hull=[W] * 6 + [_gr, _gn, _gn, _gn], fin=_gn)
_ck, _cy = '#16181c', '#c9983a'
own('CBPH', 'Customs and Border Protection', ribbon([_cy], (-.02, .7, .05), (.3, .72, .07), (.6, .6, .07), (1.05, .34, .07)), None, at='body', up=fin(_ck) + [['f', 'M-3 .1 L3 .1 L3 .3 L-3 .3 Z', _cy]], base=_ck)
for _k in ('CBPH', 'PHIH', 'LIFN', 'RCHM', 'CBPA', 'GDNF'): del A[_k]['reg']
# Which paint for which type, when nothing better is known. The first that fits wins.
MAKERS = [('GULF', 'GLF.|GA[4-8]C|G280|G150|GALX|ASTR|G159'), ('BOMB', 'CL30|CL35|CL60|GL[5-8]T|GLEX'), ('DASS', 'FA.*|F900|F2TH'), ('EMBR', 'E50P|E55P|E545|E550'), ('LEAR', 'LJ..'),
 ('CITA', 'C25.|C5[0-6].|C6[58].|C700|C750'), ('CUBY', 'J3|CUB'), ('PIPE', 'P.*'), ('CIRR', 'SR2.|S22T|SF50'), ('KING', 'BE20|BE30|B350|BE9.|BE10|B190'), ('BEEC', 'BE..|B36T|T34.|BT36|T36T|B58T|HA4T|H25.'), ('MOON', 'M20.'), ('CESS', 'C[1-4]..|C72R|C82.|C77R|T206|T210'),
 ('PILA', 'PC..'), ('DAHE', 'TBM.|TOBA|TB20'), ('ROBI', 'R[24]4|R22|R66'), ('BELL', 'B0.*|B[24]..|B505'), ('AIRH', 'EC..|AS..|H1[3-6].|H125|H500')]
MAKERS.insert(0, ('PILA', 'PC12|PC24'))
# Callsigns and owners of the fleets above.
house('DIAM', 'Diamond', ribbon(['#1f4f8f', None, '#9aa6b2'], (-.02, .5, .1), (.3, .6, .14), (.6, .56, .18), (.85, .3, .3), (1.05, .0, .4)))
_hb = '#1f4fa8'
house('HOND', 'HondaJet', [['b', 'M-.2 -3 L.62 -3 C.55 .1 .4 .3 .26 .42 C.14 .52 .04 .6 -.2 .76 Z', _hb], ['b', 'M-.2 .76 C.04 .6 .14 .52 .26 .42 C.4 .3 .55 .1 .62 -3 L.66 -3 C.6 .14 .44 .36 .28 .48 C.15 .58 .04 .66 -.2 .82 Z', '#aeb7c1']],
      [['f', 'M-3 .62 L3 .4 L3 3 L-3 3 Z', _hb], ['f', 'M-3 .56 L3 .34 L3 .4 L-3 .62 Z', '#aeb7c1']])
_tn = 'C.3 .52 .5 .62 .7 .56 C.85 .48 .95 .34 1.05 .14 L1.05'
house('TECN', 'Tecnam', [['b', 'M-.05 .92 ' + _tn + ' 1.3 L-.05 1.3 Z', '#b3a27a'], ['b', 'M.02 .84 ' + _tn + ' .3 C.95 .5 .85 .6 .7 .66 C.5 .7 .3 .6 .02 .84 Z', '#1c1e22'], ['b', 'M.3 .6 C.5 .6 .6 .58 .7 .52 C.85 .43 .95 .28 1.05 .06 L1.05 .14 C.95 .34 .85 .48 .7 .56 C.5 .63 .4 .6 .3 .6 Z', '#e87a1e']],
      [['f', 'M-3 .94 L3 .5 L3 .64 L-3 1.04 Z', '#e87a1e'], ['f', 'M-3 .98 L3 .62 L3 3 L-3 3 Z', '#b3a27a']])
MAKERS.insert(0, ('TECN', 'P06T'))
_sy, _sb = '#f3b321', '#1f56a8'
house('STEA', 'Stearman', [], up=fin(_sy) + [['c', 'M.06 -3 L3 -3 L3 3 L.06 3 Z', W]] + [['c', f('M.06', y, 'L3', y, 'L3', y + .07, 'L.06', y + .07, 'Z'), '#c4202e'] for y in (-.46, -.32, -.18, -.04, .1, .24, .38)], base=_sb)
A['STEA'].update(wl=_sy, top=dict(hull=[_sb], fin=_sy, wing=_sy))
_ay = '#f6bf1e'
house('AGTR', 'Air Tractor', under('#17458f', (-.02, .8), (.25, .82), (.5, .84), (.75, .66), (1.05, .5)) + ribbon(['#17458f'], (-.02, .52, .07), (.3, .52, .08), (.6, .5, .08), (.85, .36, .08), (1.05, .24, .08)), up=fin(_ay) + [['c', 'M.1 -3 L3 -3 L3 3 L.1 3 Z', '#17458f']], base=_ay)
A['AGTR'].update(wl=_ay, top=dict(hull=[_ay], fin=_ay, wing=_ay))
_pr = '#c5202b'
house('PITT', 'Pitts', [['b', 'M-.1 .42 C.2 .5 .5 .62 .75 .5 C.9 .4 1 .3 1.1 .1 L1.1 .5 C.95 .7 .8 .76 .6 .8 C.4 .8 .2 .74 -.1 .7 Z', W]], up=fin(_pr) + [['f', 'M-3 .5 L3 .2 L3 .4 L-3 .7 Z', W]], base=_pr)
A['PITT'].update(wl=_pr, top=dict(hull=[_pr], fin=_pr, wing=_pr))
house('EXTR', 'Extra', under('#17356e', (-.02, .5), (.2, .56), (.5, .7), (.75, .62), (1.05, .3)) + ribbon(['#cf2030'], (-.02, .4, .08), (.2, .46, .09), (.5, .6, .09), (.75, .5, .1), (1.05, .16, .12)), up=fin(W) + [['f', 'M-3 .34 L3 .1 L3 .3 L-3 .54 Z', '#cf2030'], ['f', 'M-3 .54 L3 .3 L3 3 L-3 3 Z', '#17356e'], ['f', 'M-3 -3 L3 -3 L3 -.16 L-3 .02 Z', '#17356e']])
_es = '#c4cbd2'
house('ERCP', 'Ercoupe', ribbon(['#c4202e'], (-.02, .42, .06), (.4, .44, .08), (.8, .4, .08), (1.05, .36, .08)), up=fin(_es) + [['c', 'M.02 -3 L3 -3 L3 3 L.02 3 Z', '#c4202e']], base=_es)
A['ERCP'].update(wl='#b3bbc4', top=dict(hull=[_es], fin='#c4202e', wing=_es))
house('ICON', 'Icon', [['b', 'M-.02 .5 L.3 .56 L.62 .62 L1.05 .6 L1.05 .66 L.62 .7 L.3 .64 L-.02 .56 Z', '#c4202e']], up=fin(W) + [['f', 'M-3 .84 L3 .84 L3 1.6 L-3 1.6 Z', '#c4202e'], ['c', 'M-.02 -.1 L.04 -.1 L.05 .06 L.16 .16 L.12 .2 L.01 .12 L-.1 .2 L-.14 .16 L-.03 .06 Z', '#c4202e']])
A['ICON']['top'] = dict(hull=[W], fin='#c4202e')
house('LAKE', 'Lake', ribbon(['#1f4fa8', '#1f4fa8'], (-.02, .42, .1), (.3, .5, .12), (.6, .46, .12), (.85, .34, .14), (1.05, .24, .16)), up=fin(W) + [['f', 'M-3 .2 L3 .5 L3 .8 L-3 .5 Z', '#1f4fa8'], ['f', 'M-3 .58 L3 .88 L3 1.0 L-3 .7 Z', '#1f4fa8']])
A['LAKE']['top'] = dict(hull=[W], fin='#1f4fa8')
house('GYRO', 'Gyrocopter', [], up=fin('#d9482b'), base='#d9482b')
house('BELH', 'Bell', under('#1f3f73', (-.02, .5), (.3, .62), (.55, .62), (.8, .45), (1.05, .3)) + ribbon(['#d98f2b'], (-.02, .44, .05), (.3, .56, .05), (.55, .56, .05), (.8, .39, .05), (1.05, .24, .05)), up=fin('#1f3f73'))
house('CHNK', 'Chinook', [], up=fin('#565b43'), base='#565b43')
A['CHNK'].update(eng='#565b43', win='#22261c', top=dict(hull=['#565b43'], fin='#565b43'))
_pg, _pk = '#c1a05a', '#17181b'
own('PURD', 'Purdue University', ribbon([_pk, _pg], (-.02, .62, .05), (.3, .66, .06), (.55, .64, .07), (.8, .5, .09), (1.05, .3, .12)), _pg, at='body', up=fin(W) + [['f', 'M-3 -.6 L3 -.6 L3 .16 L-3 .3 Z', _pk], ['f', 'M-3 .3 L3 .16 L3 .24 L-3 .38 Z', _pg]])
A['PURD']['top'] = dict(hull=[W], fin=W)
house('GRUM', 'Grumman', under('#1f3f73', (-.02, .62), (.3, .72), (.55, .7), (.8, .5), (1.05, .3)) + ribbon(['#1f3f73'], (-.02, .5, .05), (.3, .6, .05), (.55, .58, .05), (.8, .38, .05), (1.05, .18, .05)), up=fin('#1f3f73'))
_ay, _au = '#f2b81f', '#24529c'
house('TRNR', 'Army trainer', [], up=fin(_ay) + [['c', 'M.1 -3 L3 -3 L3 3 L.1 3 Z', W]] + [['c', f('M.1', y, 'L3', y, 'L3', y + .07, 'L.1', y + .07, 'Z'), '#c4202e'] for y in (-.46, -.32, -.18, -.04, .1, .24, .38)], base=_au)
A['TRNR'].update(wl=_ay, top=dict(hull=[_au], fin=_ay, wing=_ay))
_al = '#1f8fb5'
own('ALPA', 'Alpine Air', ribbon(['#14284b'], (-.02, .5, .07), (.3, .56, .07), (.6, .56, .07), (.85, .42, .07), (1.05, .28, .08)), '#14284b', at='body', up=fin('#14507f') + [['c', f('M-3', y, 'L3', y + .1, 'L3', y + .1 + h, 'L-3', y + h, 'Z'), c] for y, h, c in ((-.34, .05, '#8fd6ea'), (-.2, .06, '#5cbcdc'), (-.05, .08, '#3aa6cf'), (.12, .1, _al), (.3, .14, '#1c78a4'))])
_kp = '#4b2a86'
own('KSTA', 'Kansas State University', [['b', 'M.2 .4 C.34 .56 .5 .58 .66 .52 C.72 .5 .78 .44 .84 .36 C.78 .54 .72 .6 .64 .63 C.48 .68 .32 .62 .2 .4 Z', _kp], ['b', 'M.5 .7 C.6 .72 .7 .68 .78 .56 C.72 .76 .62 .8 .5 .7 Z', '#a9afb8']], _kp, at='body',
    up=[['c', 'M-.2 -.12 C-.1 -.28 .12 -.28 .2 -.12 C.12 -.14 .08 -.1 .1 -.04 C.2 -.04 .24 .04 .2 .14 C.16 .06 .08 .04 .02 .08 C.06 .14 .04 .22 -.04 .26 C-.04 .18 -.08 .14 -.14 .14 C-.24 .1 -.26 -.02 -.2 -.12 Z', _kp], ['c', 'M-.1 -.08 C-.02 -.14 .06 -.12 .06 -.06 C.0 -.08 -.04 -.04 -.08 .0 Z', W]])
_an, _ao = '#14284b', '#dd6a1f'
own('AUBU', 'Auburn University', ribbon([_an, None, _ao, None, _an], (.1, .5, .1), (.4, .6, .16), (.6, .56, .2), (.8, .4, .24), (1.0, .2, .3)), '#17191c', at='body', up=word('AU', _an, .3, .0, .0, 0, .1) + [['c', 'M-.3 .34 C-.1 .1 .1 .08 .3 .12 C.1 .16 -.06 .22 -.2 .36 Z', '#2f6fb5']])
_ln, _lr = '#1c3f94', '#c4202e'
own('LIBU', 'Liberty University', under(_ln, (-.02, .6), (.3, .66), (.55, .66), (.8, .5), (1.05, .3)) + ribbon([_lr], (-.02, .54, .04), (.3, .6, .04), (.55, .6, .04), (.8, .44, .04), (1.05, .24, .04)), _ln, at='body', up=word('LU', _ln, .32, .0, .06, 0, .1) + [['f', 'M-3 .86 L3 .86 L3 1.6 L-3 1.6 Z', _ln]])
A['LIBU']['top'] = dict(hull=[W], fin=_ln)
own('CHIP', 'California Highway Patrol', [['b', 'M.44 -3 C.42 .2 .46 .7 .4 1.3 L1.4 1.3 L1.4 -3 Z', '#17233f'], ['b', 'M.44 -3 C.42 .2 .46 .7 .4 1.3 L.37 1.3 C.43 .7 .39 .2 .41 -3 Z', '#c9a13b']], '#c9a13b', at='body', up=fin('#17233f') + [['f', 'M-3 .3 L3 .3 L3 .36 L-3 .36 Z', '#c9a13b']])
A['CHIP']['top'] = dict(hull=[W] * 5 + ['#17233f'] * 5, fin='#17233f')
_bb, _br = '#233f8f', '#c4202e'
own('BRIS', 'Bristow', [['b', 'M.1 -3 L1.4 -3 L1.4 1.3 L.98 1.3 C.86 .72 .74 .52 .56 .5 L.24 .5 C.18 .46 .14 .3 .1 -3 Z', _bb], ['b', 'M.3 .92 C.4 .7 .46 .66 .56 .62 L.8 .62 C.7 .7 .6 .72 .54 .8 C.46 .84 .38 .86 .3 .92 Z', _br]], W, at='body', up=fin(_bb))
A['BRIS']['top'] = dict(hull=[_bb], fin=_bb)
A['CHIP']['reg'][2:], A['BRIS']['reg'][2:] = ['#17233f'], [_bb]
MAKERS[:0] = [('GRUM', 'G21T?|G44|G73T?'), ('TRNR', 'PT19|FA62|PT22|PT26|RYST'), ('BELH', 'B429|B427|B222|B230|B430'), ('CUBY', 'CC11|J2'), ('ICON', 'A5|SREY|RC3|AVTR'), ('LAKE', 'LA4|LA25'), ('GYRO', 'A002|A205|AC10|ADEL|BR54|CDUS|CHSY|CLD2|CLON|CMD1|CMDE|CMDT|DEAG|ELA7|GOBU|GYRO|HA2|HAW3|HW4P|HW4T|J4B2|JE2|MM14|MM16|MM19|MM21|MM22|MM24|MMAX|MT|OKHO|PAV4|PCA2|PHIX|RAF2|REV6|RPUP|SCII|SNAD|SPGY|SPHA|SSC|TSTR|UFHT|UM18|XNON'), ('BELH', 'UH1Y?|B205|B212|B214|B412'), ('CHNK', 'H4[67]'), ('PLAIN', 'TL20|T33|A4|MRF1|PIAT|PIVI')]
house('DOUG', 'Douglas', [['b', 'M-.02 .4 L1.05 .4 L1.05 .52 L-.02 .52 Z', '#1f3f73'], ['b', 'M-.02 .55 L1.05 .55 L1.05 .58 L-.02 .58 Z', '#1f3f73']], up=fin('#c9d0d6') + [['f', 'M-3 .3 L3 .1 L3 .3 L-3 .5 Z', '#1f3f73']], base='#c9d0d6')
_mg = '#c3cad0'
house('MUST', 'Mustang', [['b', 'M-.1 -.2 L.1 -.2 L.1 1.3 L-.1 1.3 Z', '#c4202e'], ['b', 'M.1 -.2 L.39 -.2 L.39 .06 L.1 .24 Z', '#3b4338'], ['b', 'M.655 .1 L.735 .1 L.72 1.2 L.64 1.2 Z', '#f2b81f']], up=fin('#f2b81f'), base=_mg)
house('TEXN', 'Texan', [['b', 'M.12 -.4 L.26 -.4 L.26 .0 L.12 .05 Z', '#2c3238'], ['b', 'M.68 -.3 L.74 -.3 L.74 1.2 L.68 1.2 Z', '#c4202e']], up=fin('#f2b81f'), base='#f2b81f')
A['TEXN'].update(top=dict(hull=['#f2b81f'], fin='#f2b81f', wing='#f2b81f'))
house('ALBA', 'Aero', under('#16233f', (-.02, .45), (.2, .62), (.5, .66), (.8, .5), (1.05, .2)) + ribbon(['#c4202e'], (-.02, .38, .06), (.2, .55, .07), (.5, .59, .07), (.8, .43, .07), (1.05, .13, .07)), up=fin('#16233f') + [['f', 'M-3 .7 L3 .7 L3 1.4 L-3 1.4 Z', '#c4202e']], base='#e9edf0')
house('MITS', 'Mitsubishi', ribbon(['#1f3f73', None, '#c4202e'], (-.02, .56, .12), (.3, .6, .16), (.6, .6, .16), (.85, .44, .2), (1.05, .2, .3)))
house('PIAG', 'Piaggio', ribbon(['#c4202e', '#2a63b8'], (-.02, .52, .12), (.25, .58, .14), (.55, .6, .16), (.75, .52, .2), (.9, .3, .24), (1.05, .0, .3)))
house('RUTN', 'Rutan', [['b', 'M-.2 -.2 L.12 -.2 C.3 .4 .6 .55 1.05 .5 L1.05 .62 C.6 .7 .26 .6 -.2 .72 Z', '#26236e'], ['b', 'M-.2 .72 C.26 .6 .6 .7 1.05 .62 L1.05 .68 C.6 .76 .26 .67 -.2 .79 Z', '#d1303a']], up=fin('#26236e'))
A['RUTN']['top'] = dict(hull=[W], fin='#26236e')
_bz = lambda y, c: ['b', 'M-.02 %.3f ' % y + ' '.join('L%.3f %.3f' % ((i + .5) / 8, y + (.1 if i % 2 == 0 else 0)) for i in range(8)) + ' L1.02 %.3f L1.02 2 L-.02 2 Z' % y, c]
house('BALN', 'Balloon', [_bz(.14, '#e8622a'), _bz(.28, '#f3b321'), _bz(.42, '#2f9a5a'), _bz(.56, '#2a63b8'), _bz(.7, '#5b3a96')], up=[], base='#c4202e')
MAKERS[:0] = [('DOUG', 'DC3[ST]?|C47|LI2'), ('MUST', 'P51'), ('TEXN', 'T6|HARV|BT7|BT13'), ('ALBA', 'L39|L159|L59|L29'), ('MITS', 'MU2'), ('PIAG', 'P180'), ('RUTN', 'LGEZ|VEZE|COZY|VELO'), ('BALN', 'BALL'), ('PLAIN', 'P40|P47|P68.?')]
MAKERS[:0] = [('STEA', 'ST75|N3N'), ('AGTR', 'AT[34568][TP]|SS2[TP]|G164|PA25|PA36|M18T?'), ('PITT', 'PTS[12]'), ('EXTR', 'E300|E200|E230|E330'), ('ERCP', 'ERCO')]
MAKERS[:0] = [('HOND', 'HDJT'), ('DIAM', 'DA[0-9]+|DV20')]
FLEETS = {k: k for k in ('EJA', 'LXJ', 'CXK', 'WUP', 'CNS', 'NDU', 'CAP', 'ERAU', 'OXF', 'VJT', 'EVAC', 'AMTH', 'FDX', 'PHIH', 'LIFN', 'RCHM', 'CBPA', 'GDNF', 'SKYB', 'HILL', 'PURD', 'ALPA', 'KSTA', 'AUBU', 'LIBU', 'CHIP', 'BRIS')}
# Ultralights and powered parachutes: bright cloth, as they are mostly sold.
def _cloth(xs, cs): return [['c', 'M%s -3 L%s -3 L%s 3 L%s 3 Z' % (a, b, b, a), c] for a, b, c in zip(xs, xs[1:], cs)]
house('ULTR', 'Ultralight', [], up=_cloth([-6, -2.6, -1.4, 1.2, 6], ['#c4202e', '#f2b81f', W, '#1f55a5']), base='#1f55a5')
house('JOBY', 'Joby Aviation', [['b', 'M-.2 .5 C.1 .6 .4 .74 .7 .6 C.85 .5 .95 .3 1.1 .2 L1.1 2 L-.2 2 Z', '#17191c']], up=fin('#eef1f4') + [['f', 'M-3 -1 L3 -1 L3 .16 L-3 .16 Z', '#17191c']], base='#eef1f4')
house('BLMP', 'Airship', [['b', 'M-.05 .5 C.2 .6 .6 .62 1.05 .5 L1.05 .53 C.6 .66 .2 .64 -.05 .54 Z', '#5f7fa6']], up=[], base='#f1f3f5')
MAKERS[:0] = [('BLMP', 'SHIP')]
house('DRNE', 'Drone', [], base='#e6eaee')
MAKERS[:0] = [('JOBY', 'JAS4'), ('DRNE', 'DRON'), ('PIPE', 'M[67]00')]
house('CANO', 'Powered parachute', [], up=_cloth([-6, -1.63, -.46, .75, 1.9, 6], ['#c4202e', '#f08a1d', '#f2d21f', '#2f9e4f', '#1f55a5']), base='#c4202e')
A['ULTR'].update(top=dict(hull=['#1f55a5'], fin='#c4202e', wing='#c4202e')); A['CANO'].update(top=dict(hull=['#c4202e'], fin='#f08a1d', wing='#f08a1d'))
def _star(x, y, r=.13):
    """The white star on blue with bars, in the frame of a long body: x is squeezed."""
    import math
    q = .19; at = lambda k, t: '%.4f %.4f' % (x + q * k * math.sin(t), y - k * math.cos(t))
    disc = 'M' + ' L'.join(at(r, i * math.pi / 8) for i in range(16)) + ' Z'; star = 'M' + ' L'.join(at(r * (.94 if i % 2 == 0 else .37), i * math.pi / 5) for i in range(10)) + ' Z'
    w = 2.1 * r * q; b = 'M%.4f %.4f L%.4f %.4f L%.4f %.4f L%.4f %.4f Z'
    return [['b', b % (x - w * 1.08, y - r * .4, x + w * 1.08, y - r * .4, x + w * 1.08, y + r * .4, x - w * 1.08, y + r * .4), '#1b2a4e'], ['b', b % (x - w, y - r * .26, x + w, y - r * .26, x + w, y + r * .26, x - w, y + r * .26), W], ['b', disc, '#1b2a4e'], ['b', star, W]]
# A wartime B-25: olive above, grey below, the star behind the wing.
house('MITC', 'B-25', [['b', 'M-.1 .74 C.3 .7 .7 .76 1.1 .6 L1.1 1.3 L-.1 1.3 Z', '#8d969c'], *_star(.745, .42)], up=[], base='#5a5f3f')
A['MITC'].update(wl='#5a5f3f', top=dict(hull=['#5a5f3f'], fin='#5a5f3f', wing='#5a5f3f', eng='#5a5f3f'))
MAKERS[:0] = [('ULTR', 'ULAC|TRIK'), ('CANO', 'PARA'), ('MITC', 'B25'), ('GREY', 'H64|A129|TIGR|V22|A10|B52|PC21|E314|C295|CN35|C27J|AN32|AN26'), ('TECN', 'TWEN|P212|GOLF|ASTO'), ('EXTR', 'EXNG'), ('DIAM', 'DIMO'), ('PLAIN', 'C212|PNR[23]|P149|PC6T|P750|PZ04|PELI|PTMS|B72[12]|B46[123]|RJ[178][0H]|RJ85')]
FLEET_NAMES = {'alpine aviation inc': 'ALPA', 'alpine air express': 'ALPA', 'kansas state univ': 'KSTA', 'auburn univ': 'AUBU', 'liberty university': 'LIBU', 'california highway patrol': 'CHIP', 'department of california highway': 'CHIP', 'dept of california highway': 'CHIP', 'state of california highway': 'CHIP', '=bristow': 'BRIS', 'bristow llc': 'BRIS', 'bristow us': 'BRIS', 'bristow u s': 'BRIS', 'bristow u.s.': 'BRIS', 'bristow group': 'BRIS', 'bristow helicopters': 'BRIS', 'bristow norway': 'BRIS', 'bristow alaska': 'BRIS', 'trustees of purdue': 'PURD', 'purdue university': 'PURD', 'purdue aviation': 'PURD', 'netjets': 'EJA', 'flexjet': 'LXJ', 'wheels up partners': 'WUP', 'wheels up llc': 'WUP', 'atp aircraft': 'CXK', 'atp taa': 'CXK', 'career track': 'CXK', 'airline transport professionals': 'CXK', 'planesense': 'CNS', 'und aerospace': 'NDU', 'university of north dakota': 'NDU',
               'civil air patrol': 'CAP', 'embry-riddle': 'ERAU', 'embry riddle': 'ERAU', 'cae aviation academy phoenix': 'OXF', 'cae oxford aviation academy phoenix': 'OXF', 'air evac ems': 'EVAC', 'air methods': 'AMTH',
               'phi health': 'PHIH', 'phi air medical': 'PHIH', 'phi aviation': 'PHIH', 'life flight network': 'LIFN', 'reach air medical': 'RCHM', 'guardian flight': 'GDNF', 'skyborne': 'SKYB', 'hillsboro aero': 'HILL', 'hyannis air service': 'KAP',
               **{k: 'CBPA' for k in ('department of homeland security', 'us department of homeland security', 'u s department of homeland security', 'u s dept of homeland security', 'dept of homeland security', 'us customs', 'customs and border protection', 'united states customs')}}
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
# FedEx's Caravans and SkyCouriers, flown for it by others: by registered owner, December 2026.
FEEDERS = '''N408FE N700FX N701FX N702FX N703FX N705FX N707FX N708FX N709FX N710FX N711FX N712FX N713FX N714FX N715FX N716FX N717FX N718FX N719FX N720FX N721FX N722FX N723FX N724FX N725FX N726FX N727FX N728FX
N729FX N730FX N731FX N734FX N738FX N740FX N741FX N743FX N744FX N745FX N746FX N747FE N747FX N748FE N748FX N749FE N749FX N750FX N751FE N751FX N752FE N752FX N753FX N754FX N755FX N756FX N757FX N758FX
N759FX N760FX N761FE N761FX N762FE N762FX N763FE N763FX N764FE N764FX N765FE N765FX N766FX N767FE N767FX N768FE N768FX N769FX N770FE N770FX N771FE N771FX N772FE N772FX N773FE N773FX N774FE N774FX
N775FE N775FX N776FX N778FE N778FX N779FE N779FX N780FE N780FX N781FE N781FX N782FE N782FX N783FE N783FX N784FE N784FX N785FE N785FX N786FE N786FX N787FE N787FX N788FE N789FE N790FE N792FE N794FE
N795FE N797FE N798FE N804FE N820FE N828FE N831FE N841FE N843FE N844FE N845FE N846FE N847FE N848FE N849FE N850FE N851FE N853FE N856FE N857FE N858FE N859FE N861FE N862FE N863FE N864FE N865FE N866FE
N867FE N869FE N870FE N871FE N872FE N873FE N874FE N875FE N876FE N877FE N878FE N879FE N880FE N881FE N882FE N883FE N884FE N885FE N886FE N887FE N888FE N889FE N890FE N891FE N892FE N894FE N895FE N896FE
N897FE N899FE N900FE N902FE N903FE N904FE N905FE N906FE N907FE N908FE N909FE N910FE N911FE N912FE N914FE N916FE N918FE N919FE N920FE N921FE N922FE N923FE N925FE N926FE N927FE N928FE N929FE N930FE
N931FE N933FE N934FE N935FE N936FE N937FE N939FE N940FE N943FE N946FE N947FE N950FE N952FE N953FE N954FE N955FE N956FE N957FE N958FE N959FE N960FE N961FE N962FE N963FE N964FE N965FE N966FE N967FE
N968FE N969FE N970FE N971FE N972FE N973FE N975FE N976FE N977FE N979FE N980FE N980FX N983FE N984FE N985FE N985FX N986FE N986FX N987FE N987FX N988FX N989FE N989FX N990FE N990FX N991FE N991FX N992FE
N992FX N993FE N993FX N994FE N994FX N995FE N996FE N997FE N998FE N999FE'''.split()
TAILS = {'N565AB': 'N565AB', **{t: 'LCF' for t in ('N249BA', 'N718BA', 'N747BC', 'N780BA')},
         **{t: 'FDXF' for t in FEEDERS},
         # The Black Hawks of Customs and Border Protection are black, by registered owner, December 2026.
         **{t: 'CBPH' for t in '''N13006 N22367 N233SK N23423 N24548 N703JP N704JP N72271 N72760 N72761 N72764 N7923 N79232 N813KB N814KB N815KB N816KB N817KB N818KB N819KB N820KB N823KB N829KB N830KB N833KB N838KB N86245 N87246'''.split()},
         'N862GT': ('GTIKN', 'Kuehne+Nagel'), 'N864GT': 'GTIW', 'N865GT': 'GTIW'}  # Tail number to paint.
