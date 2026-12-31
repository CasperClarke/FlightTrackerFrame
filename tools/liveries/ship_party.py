"""The party of the lost ships, at 0, 0 on the map (from app 1.19.0 on). Ships that nobody has heard for days, and that nobody can place any
more, lie at its docks until they are heard again. It isn't a port: no line D, so no version sends a ship there or finds it in a search.

  Q party   name, latitude, longitude, berths        berths as in line D: lines:latitude,longitude,where the bow points
  Iparty    what stands behind the ships there, on their cards
  Wpartypier, Wpartyfloor    the docks from above, 1 and 1.75 km long. The app draws one pier to each side of the floor, and the lamps.
"""
import math
from ship_kit import *

NAME, LAT, LON = "No man's land", 0, 0
KM = 1 / 111.2

def berths():
    """Four piers with room for four ships each, then two rings of ships at anchor that point to the party."""
    at = []
    for along in (.37, .87):
        for i in range(4):
            a = i * 90
            for side in (-1, 1): at.append((along * math.cos(math.radians(a)) - side * .04 * math.sin(math.radians(a)), along * math.sin(math.radians(a)) + side * .04 * math.cos(math.radians(a)), (a + 180) % 360))
    for r, n_ in ((1.5, 20), (2.05, 28)):
        for i in range(n_):
            a = (i + .5) * 360 / n_; at.append((r * math.cos(math.radians(a)), r * math.sin(math.radians(a)), (a + 180) % 360))
    return ';'.join('*:%.5f,%.5f,%d' % (LAT + north * KM, LON + east * KM, round(c) % 360) for north, east, c in at)

def lines(): return [(NAME, LAT, LON, berths())]

BRIGHT = ['#ff5a7a', '#ffc93c', '#4fd18b', '#4db8ff', '#c78bff']
WOOD, DARKER, EDGE = '#c9975a', '#9c6f3e', '#6f4c28'

def nothing(): return [R_('#c9975a', 0, 1000, 0, 6)]
R_ = R
def pier_top():
    """20 m wide. Rubber rings hang along both sides, and at its end stands a parasol bar."""
    o = [R_(EDGE, 0, 1000, -14, 14), R_(WOOD, 0, 1000, -12, 12)] + [S(DARKER, 1.2, (x, -12), (x, 12)) for x in range(8, 1000, 9)] + [S('#e3bd86', 1.2, (0, u), (1000, u)) for u in (-11, 11)]
    for i, x in enumerate(range(60, 960, 100)):
        for u in (-15, 15): o += [P('#2b343c', *circle(x, u, 3.4)), P(WOOD, *circle(x, u, 1.3))]
        o += [P('#ffffff', *circle(x + 50, 0, 6)), *[P(BRIGHT[(i + k) % 5], (x + 50, 0), (x + 50 + 6 * math.cos(k * math.pi / 2), 6 * math.sin(k * math.pi / 2)), (x + 50 + 6 * math.cos(k * math.pi / 2 + .8), 6 * math.sin(k * math.pi / 2 + .8))) for k in range(4)]]
    return o

def floor_top():
    """A round raft of 150 m radius: boards, a floor for dancing, a stage, bars and palms in tubs."""
    ring = lambda r, c: P(c, *circle(500, 0, r)); spot = lambda a, r: (500 + r * math.cos(math.radians(a)), r * math.sin(math.radians(a)))
    o = [ring(79, EDGE), ring(77, WOOD), *[['s', path(circle(500, 0, r)), DARKER, .8] for r in range(58, 77, 4)], ring(57, '#3a2c55'), ring(54, '#241a3a')]
    for i in range(24): o += [P(BRIGHT[i % 5], *circle(*spot(i * 15, 77), 1.9))]
    for a in (45, 225): x, u = spot(a, 66); o += [P('#ffffff', *circle(x, u, 9)), *[P(BRIGHT[(k + a) % 5], (x, u), (x + 9 * math.cos(k * math.pi / 3), u + 9 * math.sin(k * math.pi / 3)), (x + 9 * math.cos(k * math.pi / 3 + .52), u + 9 * math.sin(k * math.pi / 3 + .52))) for k in range(6)]]
    for a in (135, 315):
        x, u = spot(a, 66); o += [P('#7a5230', *circle(x, u, 5))] + [S(('#2f8f50', '#4aa862')[k % 2], 2.6, (x, u), (x + 9 * math.cos(k * math.pi / 4), u + 9 * math.sin(k * math.pi / 4))) for k in range(8)]
    return o

def shore():
    """A sandbank with a stage under a mirror ball, palms, and a sign for whoever turns up."""
    from ship_more import palm
    from ship_shores import sand, ferris, centered, hut, umbrella
    o = sand(16)
    for i, a in enumerate((-300, -190, 190, 300)): o += [P('#3d' + BRIGHT[i][1:], (500, 210), (500 + a - 34, 325), (500 + a + 34, 325))]
    for x in (28, 92, 262, 905, 968): o += palm(x, 14, 150 + x * 7 % 60, 12 if x < 500 else -12)
    o += ferris(170, 92, 14, tuple(BRIGHT))
    # The stage.
    o += [RG('#4b3a6b', '#2c2145', 330, 670, 12, 118), R_('#6b5694', 322, 678, 112, 122), *[S('#c3ced5', 5, (x, 118), (x, 268)) for x in (336, 664)], *[S('#c3ced5', 1.6, (x - 6, 124 + k * 18), (x + 6, 142 + k * 18)) for x in (336, 664) for k in range(7)], R_('#c3ced5', 326, 674, 262, 272)]
    o += [w for i, x in enumerate(range(352, 660, 42)) for w in (P('#38444e', (x - 6, 262), (x + 6, 262), (x + 4, 250), (x - 4, 250)), P(BRIGHT[i % 5], *circle(x, 249, 5)))]
    o += [S('#9fadb7', 1.6, (500, 262), (500, 236)), G('#ffffff', '#8fa3b5', 238, 186, *circle(500, 212, 26)), *[S('#7788a0b5', 1, (500 - 26 * math.cos(k), 212 + 26 * math.sin(k)), (500 + 26 * math.cos(k), 212 + 26 * math.sin(k))) for k in (-.9, -.55, -.2, .15, .5, .85)], *[P('#ffffff', *circle(x, u, 2.4)) for x, u in ((490, 222), (508, 214), (497, 200))]]
    for x in (352, 604): o += [RG('#2b343c', '#1a2229', x, x + 44, 122, 196), *[P('#59656e', *circle(x + 22, u, 14)) for u in (142, 176)], *[P('#1a2229', *circle(x + 22, u, 6)) for u in (142, 176)]]
    # The sign.
    o += [S('#7a5a38', 7, (736, 10), (736, 236)), S('#7a5a38', 7, (884, 10), (884, 236)), G('#c9975a', '#a87a42', 240, 136, (712, 136), (706, 236), (908, 242), (912, 140)), centered(810, 200, 34, 180, '#ffffff', 'LOST SHIPS'), centered(810, 160, 34, 180, '#ffe27a', 'WELCOME')]
    for i, (x, u) in enumerate(((708, 262), (728, 276), (748, 262), (872, 264), (892, 280), (912, 264))): o += [S('#ffffff', 1, (x, u - 14), (736 if x < 800 else 884, 236)), P(BRIGHT[i % 5], *circle(x, u, 11, 14))]
    return o

PARTS = {'partypier': (nothing, pier_top, 6, 1), 'partyfloor': (nothing, floor_top, 6, 1)}
