"""Cunard, Viking, Oceania, Azamara and Regent Seven Seas."""
from ship_kit import *
from ship_ncl import flow
import ship_lines as l
from ships import SKY

BLUEGLASS, DEEPGLASS = '#2d5580', '#17304f'
def glass(x0, x1, lo, hi, sf=6, sa=6, c=(BLUEGLASS, DEEPGLASS), step=9): return [G(*c, hi, lo, (x0, lo), (x0 + sf, hi), (x1 - sa, hi), (x1, lo)), win(x0 + sf + 3, x1 - sa - 2, hi - .8, step, .8, hi - lo - 1.6, '#9db9d1'), S('#ffffff', 1.5, (x0 + sf - 2, hi), (x1 - sa + 2, hi))]
def opening(x0, x1, lo, hi, at, w, c, posts=36): return [RG(DARK, '#7e8d98', x0, x1, lo, hi), win(x0 + 8, x1 - 2, hi, posts, 1.6, hi - lo, '#dbe2e6'), *boats(at, hi - 2, w, c), R('#f6f7f6', x0 - 6, x1 + 6, hi - .4, hi + 1.8)]
def sheet(bow, base_, x=92): return [G('#ffffff', '#cfd8dd', base_ + 6, base_ - 14, (x - 14, base_ - 12), (x, base_ + 6), (984, base_ + 6), (996, base_ - 14))]

# ---------------------------------------------------------------- Cunard
CUN1, CUN2, CUNRED = '#30384c', '#12151f', '#cf2a26'
CU = dict(wall='#eceff1', room='#33465a', rl='#8296a8')
def cunardfunnel(x, base_, h, w, name=None, lean=.12):
    """Red with thin black rings and a black top, leaning back."""
    p = lambda a, b: (x + w * a + h * b * lean, base_ + h * b)
    o = [H('#e23a2f', '#a01a18', n1(x), n1(x + w), p(0, 0), p(.12, .7), p(.94, .7), p(1, 0)), *[S('#3a1012', 1, p(.02 + v * .16, v), p(.99 - v * .06, v)) for v in (.2, .36, .52)], P('#17191e', p(.12, .7), p(.15, .92), p(.92, .92), p(.94, .7)), *pipes(p(.2, .92)[0], p(0, .92)[1], 5, w * .14, h * .1, w * .09, ('#4a525a', '#14171b'))]
    return o + ([P('#ffffff', (x - w * .3, base_ - 9), (x - w * .22, base_ + 3), (x + w * 1.24, base_ + 3), (x + w * 1.3, base_ - 9)), fit(x - w * .14, base_ - 5.6, 7, w * 1.3, '#2a2f3c', name, 1)] if name else [])
def qm2():
    """Queen Mary 2, a real ocean liner: a long high bow, balconies as holes in the dark hull, boats high up, one red funnel."""
    q, h = hull(58, 54, 50, 88, 300, CUN1, CUN2, foot=966)
    o = [G('#ffffff', '#cfd8dd', 62, 44, (80, 50), (106, 62), (984, 62), (992, 44))]
    # Terraces at the stern, the wall over the boats and the long slope in front.
    o += decks([(116, 50), (128, 66), (150, 84), (176, 102), (204, 120), (230, 136)], [(984, 50), (930, 68), (888, 82), (846, 100), (800, 120), (788, 136)], [(50, 66, 'w', 140, 960), (66, 82, 'p'), (82, 91, 'b', 206, 838), (91, 100, 'b', 212, 830), (100, 109, 'b', 218, 812), (109, 118, 'b', 224, 798), (118, 127, 'w', 236, 780)], **{'wall': CU['wall'], 'room': CU['room'], 'rl': CU['rl']})
    o += [R('#eef1f3', 128, 246, 68, 80), *l.dots(222, 246, (77, 71), 9, 3.4)] + opening(254, 690, 66, 82, [282 + i * 48 for i in range(9)], 40, '#e8622a', 48)
    o += bridge(196, 300, 118, 8, 12) + house(230, 330, 127, 136, 8, 10, 'win') + [G('#ffffff', '#c3ced5', 158, 136, (262, 136), (272, 158), (290, 158), (300, 136))] + tower(280, 156, 34, 26) + dome(314, 136, 8)
    o += [R('#ffffff', 236, 790, 126.6, 129)] + rail(336, 560, 129, 4) + house(360, 470, 129, 136, 6, 6, 'win') + dome(446, 136, 8) + dome(424, 136, 6) + house(500, 580, 129, 137, 6, 6, 'win') + house(580, 690, 129, 138, 6, 14, '#46586a')
    o += cunardfunnel(596, 141, 46, 50, None, .1) + [G('#ffffff', '#c9d2d9', 146, 128, (574, 128), (586, 146), (658, 146), (676, 128)), fit(594, 133, 9, 66, '#2a2f3c', 'Queen Mary 2', 1)] + house(700, 780, 129, 135, 6, 8, 'win')
    o += [G('#ffffff', '#c3ced5', 156, 129, (742, 129), (756, 156), (766, 156), (772, 129))] + tower(760, 155, 18, 14) + dome(790, 119, 7)
    o += h + [PAINT] + l.dots(330, 780, (38, 27), 13, 7, '#8fa3b5') + l.dots(300, 950, (17,), 12, 2.8, '#8a9ab0') + bowports(140, 316, 44, 10, 3) + bowports(140, 316, 31, 10, 3) + boot('#a82420', 88, 966, 5)
    return o + [fit(152, 71, 10, 62, CUNRED, 'CUNARD', 1), fit(800, 70.6, 10, 62, CUNRED, 'CUNARD', 1), OWN]
def queen():
    """Queen Elizabeth and Queen Victoria: blue glass on top, a steep stern, the funnel far aft."""
    q, h = hull(52, 35, 34, 78, 250, CUN1, CUN2, foot=992)
    o = [G('#ffffff', '#cfd8dd', 56, 30, (92, 34), (104, 52), (988, 52), (998, 30)), *tiers(5, 9.4, 51, (116, 168), (998, 984), (212, 236), (984, 962), 1.1, 7.6, holes=1, **CU)]
    o += bridge(132, 250, 80, 7, 10) + [R('#ffffff', 166, 984, 97.6, 100)] + glass(150, 980, 100, 108, 8, 16) + glass(172, 400, 108, 117, 12, 10) + house(192, 330, 117, 124, 8, 10, 'win') + tower(250, 124, 38, 28) + dome(292, 124, 6)
    o += rail(404, 560, 109, 4) + house(560, 680, 108, 117, 8, 6, '#2d5580') + glass(576, 668, 117, 123, 8, 8) + dome(612, 123, 8) + house(680, 860, 108, 114, 4, 20, 'win') + dome(822, 114, 7)
    o += cunardfunnel(694, 124, 50, 52, None, .14) + rail(864, 970, 109, 4)
    o += opening(300, 806, 34, 49, [340, 384, 428, 472, 672, 714, 756], 36, '#e8622a', 40)
    return o + h + [PAINT] + bowports(140, 300, 30, 9.4, 3) + l.pale(310, 980, 26, 9, 3.4, '#b9c5d1') + l.pale(240, 970, 15, 11, 2.6, '#8a9ab0') + boot('#a82420', 78, h=3) + [fit(214, 38.6, 8.6, 46, CUNRED, 'CUNARD', 1), OWN]
def anne():
    """Queen Anne: a longer sister of the Pinnacle class with one great red funnel."""
    q, h = hull(49, 37, 37, 70, 230, CUN1, CUN2, foot=996)
    o = [G('#ffffff', '#cfd8dd', 56, 32, (74, 38), (90, 52), (986, 52), (998, 32)), *tiers(6, 8.6, 50, (104, 160), (998, 972), (186, 214), (984, 950), 1.1, 7.2, holes=1, **CU)]
    o += bridge(118, 236, 84, 7, 10) + [R('#ffffff', 160, 972, 101, 103)] + glass(164, 940, 103, 110, 8, 40) + glass(158, 352, 110, 119, 10, 6) + house(176, 346, 119, 127, 8, 8, '#2d5580') + house(196, 300, 127, 133, 6, 6, 'win') + tower(224, 133, 34, 28) + dome(270, 133, 6)
    o += [R('#ffffff', 352, 392, 103, 112), R('#ffffff', 640, 690, 103, 111)] + rail(394, 520, 111, 4) + house(520, 610, 110, 116, 6, 6, 'win') + [G('#ffffff', '#c3ced5', 140, 116, (548, 116), (554, 140), (562, 140), (568, 116))] + dome(532, 116, 7) + dome(586, 116, 7)
    o += house(660, 850, 110, 116, 6, 20, 'win') + cunardfunnel(684, 124, 52, 56, None, .1) + dome(790, 116, 8) + dome(816, 116, 6) + rail(856, 896, 111, 4)
    o += opening(246, 836, 37, 50, [264 + i * 39 for i in range(8)] + [690, 732, 774], 34, '#e8622a', 39)
    return o + h + [PAINT] + bowports(212, 290, 32, 9, 3) + l.pale(300, 980, 28, 9, 3.2, '#b9c5d1') + l.pale(240, 970, 16, 11, 2.6, '#8a9ab0') + boot('#a82420', 70, h=3) + [OWN]
def cunard(name, kind):
    if kind == 'qm2': return [SPLIT, fit(66, 47, 6, 42, '#ffffff', name, 1)]
    x, u, w = (686, 114.8, 66) if kind == 'queen' else (680, 115, 70)
    o = [SPLIT, P('#ffffff', (x - 8, u - .8), (x - 4, u + 11), (x + w + 4, u + 11), (x + w + 10, u - .8)), fit(x, u + 2.4, 8, w, '#2a2f3c', name, 1), fit(68 if kind == 'queen' else 60, 32 if kind == 'queen' else 30, 6.4, 46, '#ffffff', name, 1)]
    return o + ([] if kind == 'queen' else [fit(140, 26, 10, 54, '#ffffff', 'CUNARD', 1)])

# ---------------------------------------------------------------- Viking
VI = dict(wall='#dfe6ea', room='#24425f', rl='#5f86a8')
def vikingfunnel(x, base_, h, w):
    """Black louvers in front and behind, and between them a white wall with the red longship."""
    p = lambda a, b: (x + w * a, base_ + h * b)
    o = [G('#3a4148', '#14181c', base_ + h, base_, p(0, 0), p(.2, .82), p(.84, .82), p(1, 0)), *[S('#6a747c', .7, p(.02 + v * .22, v), p(.98 - v * .18, v)) for v in (.1, .2, .3, .4, .5, .6, .7)], P('#ffffff', p(.14, 0), p(.26, .7), p(.8, .7), p(.88, 0)), *pipes(p(.28, 0)[0], base_ + h * .82, 5, w * .1, h * .2, w * .06, ('#4a525a', '#14171b'))]
    # A square sail in stripes over a hull that curls up at both ends.
    o += [F('#c8202f', 2.6, p(.4 + i * .06, .36), p(.345 + i * .066, .48), p(.4 + i * .06, .63)) for i in range(5)] + [F('#c8202f', 2.8, p(.27, .46), p(.32, .31), p(.5, .27), p(.7, .3), p(.76, .44))]
    return o + [fit(p(.3, 0)[0], base_ + h * .06, 7, w * .44, '#2b3238', 'VIKING', 1)]
def viking():
    """Viking's ocean ships are all alike: balconies for everybody, blue glass on top and few boats."""
    q, h = hull(58, 36, 36, 84, 220, foot=984)
    o = sheet(58, 40, 100) + tiers(5, 10.4, 46, (118, 176), (976, 930), (216, 236), (958, 906), 1.1, 9.4, holes=1, **VI)
    o += [RG('#22384e', '#5b7288', 214, 970, 37, 45), win(222, 966, 45, 9.4, .9, 8, '#c3d0da'), R('#ffffff', 150, 976, 45, 46.8)] + bridge(140, 262, 80, 8, 10)
    o += [R('#ffffff', 170, 930, 97.6, 100)] + glass(168, 900, 100, 109, 10, 30) + glass(182, 430, 109, 119, 14, 8) + house(200, 380, 119, 127, 10, 8, 'win') + tower(262, 127, 38, 30) + dome(312, 127, 7) + dome(342, 127, 9)
    o += rail(436, 596, 110, 4) + house(598, 850, 109, 118, 8, 24, '#2d5580') + rail(604, 640, 118, 4) + vikingfunnel(664, 118, 50, 92) + dome(810, 118, 8) + rail(854, 926, 101, 4)
    o += opening(488, 730, 37, 55, [530, 604, 678], 62, '#e8622a', 74)
    return o + h + [PAINT] + l.dots(250, 790, (27,), 12, 5.4, '#33485c') + l.dots(270, 940, (14,), 13, 3, '#5b6c7a') + bowports(150, 240, 34, 10, 3) + [S('#a9b6be', .8, (x, 6), (x, 24)) for x in (820, 846, 862)] + boot('#23374d', 84, 984, 2.6) + [OWN]
def viking_name(a): return [SPLIT, fit(82, 33, 8, 60, '#2b3f55', a.upper(), 1), fit(904, 29, 6, 50, '#2b3f55', a.upper(), 1)]

# ---------------------------------------------------------------- Oceania
OC = dict(wall='#e6ebee', room='#2c4a62', rl='#6f92ab'); TEAL = ('#2f7f95', '#175062')
def ring(x, up, r, c='#2f5f9f'):
    """Oceania's round O, open at the top, with a wave through it."""
    return [F(c, r * .26, *circle_pts(x, up, r)), F('#4f9fcf', r * .2, (x - r * .9, up - r * .1), (x - r * .3, up + r * .24), (x + r * .3, up - r * .2), (x + r * .95, up + r * .16))]
def oceania_body(front, boatsat, houses, glasses=TEAL, bow=54):
    q, h = hull(bow, 38, 38, 84, 230, foot=984)
    o = sheet(bow, 42, 100) + tiers(6, 9.4, 50, (112, 180), (992, 960), (214, 240), (968, 932), 1.1, 7.8, holes=1, **OC)
    o += bridge(134, 262, 88, 8, 10) + [R('#ffffff', 176, 958, 106, 108.4)] + glass(176, 940, 108.4, 116, 10, 30, glasses)
    return q, h, o
def ovista():
    """Vista and Allura: a tall funnel with silver louvers, and a glass house in front."""
    q, h, o = oceania_body(0, 0, 0)
    o += glass(196, 470, 116, 126, 14, 8, TEAL) + house(214, 452, 126, 135, 10, 8, '#2f7f95') + tower(318, 135, 36, 30) + dome(374, 135, 8) + dome(280, 135, 6) + rail(474, 600, 117, 4)
    o += house(606, 850, 116, 125, 8, 24, 'win') + [G('#f2f5f6', '#aab7c0', 176, 125, (640, 125), (650, 160, 668, 174), (728, 176), (738, 150, 760, 125)), *[S('#7f909c', 1.1, (654 + i * 2.6, 132 + i * 6), (752 - i * 4, 132 + i * 6)) for i in range(7)], P('#ffffff', (672, 134), (676, 164), (716, 164), (722, 134)), *pipes(676, 175, 5, 10, 9, 6, ('#8d99a3', '#2b343c'))] + ring(697, 149, 10) + dome(808, 125, 9) + dome(834, 125, 6)
    o += opening(384, 830, 38, 50, [418, 486, 560, 612, 664, 716, 784][:7], 44, '#e8622a', 46)
    return o + h + [PAINT] + l.dots(250, 372, (31,), 10, 4, '#3b5168') + l.dots(400, 866, (29,), 10, 4, '#3b5168') + l.dots(300, 866, (16,), 13, 3, '#5b6c7a') + bowports(150, 240, 36, 10, 3) + boot('#1f4f8f', 84, 984, 2.6) + [OWN]
def omarina():
    """Marina and Riviera: a broad white funnel that slopes down forward, and a white swoosh on the glass in front."""
    q, h, o = oceania_body(0, 0, 0, (BLUEGLASS, DEEPGLASS))
    o += glass(186, 500, 116, 126, 14, 12) + glass(204, 452, 126, 136, 14, 18) + [F('#ffffff', 5, (330, 118), (356, 120), (380, 127), (400, 135)), F('#ffffff', 3.4, (384, 127), (412, 129), (440, 128))] + tower(286, 136, 34, 28) + dome(356, 136, 8) + dome(322, 136, 6) + rail(504, 566, 117, 4)
    o += house(566, 850, 116, 124, 10, 24, 'win') + [G('#ffffff', '#c3ced5', 180, 124, (572, 124), (626, 146, 652, 176), (716, 180), (722, 150, 748, 124)), P('#1d2733', (650, 173), (654, 180), (718, 184), (717, 176)), *pipes(660, 181, 5, 10, 8, 6, ('#59656e', '#161c22')), *[S('#a9b6be', .9, (726 - i * 1.6, 134 + i * 7), (714, 134 + i * 7)) for i in range(5)]] + ring(682, 150, 11) + dome(790, 124, 9) + dome(822, 124, 6)
    o += opening(384, 830, 38, 50, [414, 520, 580, 640, 700, 776], 44, '#e8622a', 46)
    return o + h + [PAINT] + l.dots(250, 372, (31,), 10, 4, '#3b5168') + l.dots(400, 866, (29,), 10, 4, '#3b5168') + l.dots(300, 866, (16,), 13, 3, '#5b6c7a') + bowports(150, 240, 36, 10, 3) + boot('#1f4f8f', 84, 984, 2.6) + [OWN]
def oceania_name(a, kind):
    if kind == 'regatta': return [SPLIT, *ring(684, 157, 10), fit(84, 47, 9, 48, '#1f3f6f', a, 1)]
    return [SPLIT, fit(88, 34, 9, 50, '#1f3f6f', a, 1), fit(880, 20, 9, 90, '#1f3f6f', 'OCEANIA CRUISES', 1)]
def regatta(): return l.rclass(True)
def azamara(): return l.rclass(badge=False)
def azamara_name(a):
    return [SPLIT, F('#3f9fd0', 2.6, *circle_pts(684, 162, 7)), F('#ffffff', 1.6, (679, 158), (685, 162), (690, 167)), fit(662, 148, 7, 46, '#1f3f6f', 'AZAMARA', 1), fit(82, 45, 7, 60, '#ffffff', a.upper(), 1), fit(748, 64, 11, 92, '#1f3f6f', 'AZAMARA', 1)]

# ---------------------------------------------------------------- Regent Seven Seas
RG_ = dict(wall='#e9edef', room='#2f475c', rl='#7f98ab')
def regent():
    """Explorer, Splendor and Grandeur: two pairs of boats far apart, a stern in long steps, and a funnel like a curved fin."""
    q, h = hull(57, 38, 38, 74, 220, foot=988)
    o = sheet(57, 42, 90) + tiers(7, 9.2, 48, (100, 174), (994, 862), (206, 240), (978, 838), 1.1, 8.8, holes=1, **RG_)
    o += bridge(126, 254, 85, 8, 10) + [R('#ffffff', 174, 866, 112, 114.4)] + glass(180, 440, 114.4, 124, 12, 8) + house(196, 420, 124, 132, 10, 8, '#2d5580') + tower(314, 132, 36, 30) + dome(384, 132, 8) + dome(268, 132, 6)
    o += rail(444, 560, 115, 4) + house(560, 850, 114.4, 122, 10, 24, 'win') + [['g', flow([(536, 122), (586, 132), (630, 152), (654, 176), (690, 178), (712, 160), (730, 122)], False, .8) + ' Z', '#ffffff', '#bcc8d0', n1(SKY - 178), n1(SKY - 122)], P('#46535f', (652, 172), (656, 181), (694, 182), (700, 172)), *pipes(660, 180, 4, 9, 7, 6, ('#59656e', '#161c22')), F('#9aa8b2', 1, (560, 123), (610, 135), (650, 160)), F('#9aa8b2', 1, (590, 123), (632, 134), (668, 160))]
    o += [fit(652, 141, 13, 60, '#5a4a2e', 'Regent', 1), fit(654, 134, 4.6, 56, '#5a4a2e', 'SEVEN SEAS CRUISES', 1)] + dome(766, 122, 8) + dome(794, 122, 6) + cage(744, 830, 122, 0.1)[:0]
    o += opening(296, 426, 38, 51, [330, 390], 52, '#e8a12a', 60) + opening(596, 736, 38, 51, [632, 698], 58, '#e8a12a', 66)
    return o + h + [PAINT] + l.dots(250, 750, (28,), 11, 4, '#3b5168') + l.dots(880, 936, (28,), 11, 4, '#3b5168') + l.dots(280, 750, (15,), 13, 3, '#5b6c7a') + l.dots(880, 960, (15,), 13, 3, '#5b6c7a') + bowports(158, 236, 36, 10, 3) + [G('#30414f', '#53636f', 39, 31, (940, 31), (944, 38), (990, 38), (994, 31))] + boot('#22426b', 74, 988, 2.6) + [OWN]
def regent_name(a): return [SPLIT, fit(80, 36, 7, 66, '#22426b', a.upper(), 1), fit(764, 20, 8, 104, '#22426b', a.upper(), 1)]

# ---------------------------------------------------------------- From above
def fine_top(kind):
    if kind == 'qm2':
        o = base(57, [282 + i * 48 for i in range(9)], 40, '#e8622a', 186, '#7f8b98', fine=1) + roof(236, 330, -32, 32, bars=12) + globe(314, 18, 7) + roof(362, 470, -28, 28) + globe(440, 14, 7) + lido(480, 572, 42, 1) + roof(580, 700, -32, 32) + stack(628, 0, 27, 19, '#e23a2f', '#a01a18', 5)
        return o + roof(706, 780, -30, 30) + [slab(746, 772, -8, 8, '#eef2f4', 3)] + aftpool(800, 46, x1=876) + aftpool(884, 44, x1=966)
    if kind in ('queen', 'anne'):
        at = [340, 384, 428, 472, 672, 714, 756] if kind == 'queen' else [264 + i * 39 for i in range(8)] + [690, 732, 774]
        o = base(56, at, 35, '#e8622a', 136, '#5f6b78') + roof(180, 396, -36, 36, '#2d5580', '#17304f', 11, 14) + roof(204, 326, -24, 24) + globe(290, 14, 6) + lido(406, 550, 46, 2 if kind == 'queen' else 1) + roof(560, 670, -32, 32) + globe(604, 14, 8)
        return o + roof(676, 780, -30, 30) + stack(724, 0, 29, 20, '#e23a2f', '#a01a18', 5) + court(790, 842, 32) + globe(858, 18, 7) + aftpool(868, 44, x1=968)
    if kind == 'viking':
        return base(66, [530, 604, 678], 62, '#e8622a', 146) + roof(188, 426, -42, 42, '#2d5580', '#17304f', 11, 16) + roof(206, 378, -28, 28) + globe(312, 16, 7) + globe(342, -14, 9) + lido(440, 590, 54, 1) + roof(600, 840, -40, 40) + stack(710, 0, 42, 20, '#2b3238', '#14181c', 5) + globe(812, 18, 8) + aftpool(852, 52, x1=958)
    if kind == 'regent':
        return base(63, [330, 390, 632, 698], 54, '#e8a12a', 136) + roof(190, 432, -40, 40, '#2d5580', '#17304f', 11, 16) + roof(202, 416, -26, 26) + globe(384, 14, 8) + lido(446, 556, 50, 1) + roof(562, 840, -36, 36) + stack(674, 0, 26, 15, '#ffffff', '#bcc8d0', 4) + globe(768, 18, 8) + aftpool(852, 50, x1=966)
    at = [418, 486, 560, 612, 664, 716, 784] if kind == 'ovista' else [414, 520, 580, 640, 700, 776]
    return base(64, at, 44, '#e8622a', 140) + roof(196, 466, -40, 40, *(TEAL if kind == 'ovista' else (BLUEGLASS, DEEPGLASS)), 11, 16) + roof(214, 440, -26, 26) + globe(362, 14, 8) + lido(478, 562, 50, 1) + roof(570, 846, -38, 38) + stack(694, 0, 38, 20, '#ffffff', '#aab7c0', 5) + globe(808, 18, 9) + court(752, 790, 24) + aftpool(856, 50, x1=962)
