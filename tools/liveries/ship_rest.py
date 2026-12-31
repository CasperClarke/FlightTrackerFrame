"""The ships that completed the big companies' fleets: Disney Adventure, Mein Schiff Relax, P&O's Aurora, Arcadia, Azura and Ventura, Costa
Diadema, Seven Seas Navigator, Hapag-Lloyd's five, and the small ships of Seabourn, Silversea and Celebrity for the ice and for Galapagos."""
from ship_kit import *
from ship_ncl import flow
from ship_fine import glass, opening
from ship_lux import fin, nose
from ship_small import stem, flat_mast, INK
from ship_more import redfunnel, mouse, NAVY_, GOLD
from ship_euro import TUI, sun, jack, inside, shape
import ship_lines as l, ship_carnival as c, ship_euro as e
from ships import SKY

RAFT = '#e8622a'
def band(lo, hi, x0, x1, dark=('#33444f', '#131c24'), lip=4, step=12, over=8):
    """One deck of dark glass under a white edge that stands out."""
    return [G(*dark, hi, lo, (x0 + 4, lo), (x0 + 14, hi - lip + .6), (x1 - 10, hi - lip + .6), (x1, lo)), win(x0 + 22, x1 - 14, hi - lip, step, 1, hi - lo - lip, '#6f8290'),
            G('#ffffff', '#cbd5db', hi, hi - lip, (x0 - over, hi - 1), (x0 + 8, hi), (x1 + 4, hi), (x1 + 12, hi - lip), (x0, hi - lip))]

# ---------------------------------------------------------------- Disney Adventure
def adventure():
    """Built as Global Dream and finished by Disney: longer decks than the others, a roller coaster round the aft funnel, white horns between."""
    q = [(0, 60), (30, 24, 72, 0), (990, 0), (998, 8, 1000, 24), (996, 40), (330, 42), (170, 45, 0, 60)]; look = dict(wall='#e9edf0', room='#4f6576', rl='#8fa9ba')
    h = [G(*NAVY_, 60, 0, *q), H('#22ffffff', '#00ffffff', 0, 110, *q), H('#00000000', '#55000000', 900, 1000, *q), S(GOLD, 1.6, (6, 55), (170, 41), (330, 37.6), (994, 36)), P('#ffffff', (0, 60), (170, 46), (330, 41), (996, 40), (996, 42), (330, 44), (170, 50), (0, 63))]
    f, a = [(52, 50), (112, 62), (128, 84), (150, 106), (176, 126)], [(996, 40), (978, 60), (962, 84), (948, 106), (936, 126)]
    o = [G('#ffffff', '#cfd8dd', 66, 36, (40, 56), (112, 66), (978, 66), (994, 36), (200, 38))]
    o += decks(f, a, [(62 + i * 9, 71 + i * 9, 'b', 214 + i * 3, 850 + min(i, 4) * 16) for i in range(7)], cell=7.2, **look)
    # White wings of decks at the stern, one above the other.
    for i in range(4): o += [G('#ffffff', '#cfd8dd', 60 + i * 11, 53 + i * 11, (838 + i * 14, 57 + i * 11), (862 + i * 14, 60 + i * 11), (984 - i * 5, 60 + i * 11), (988 - i * 5, 53 + i * 11), (870 + i * 14, 53 + i * 11))]
    for x in (408, 640): o += [R('#f4f6f6', x, x + 5, 62, 126)]
    o += bridge(140, 250, 98, 9, 12) + [R('#ffffff', 172, 940, 124.6, 128)] + house(188, 330, 127, 138, 16, 8, '#33475a') + house(330, 480, 127, 135, 4, 10, 'win') + house(560, 800, 127, 135, 6, 14, 'win') + rail(486, 556, 128, 4) + rail(806, 930, 128, 4)
    o += dome(206, 137, 8) + dome(262, 138, 5) + tower(300, 138, 46, 26) + dome(926, 127, 9)
    horn = lambda x, w, u: [H('#ffffff', '#b9c6cf', x, x + w + 12, (x, 128), (x + 9, u - 3), (x + 11, u), (x + w + 8, u - 2), (x + w + 4, 128))]
    o += horn(520, 12, 172) + horn(838, 10, 170) + horn(858, 10, 164)
    # The coaster on its posts: up behind the horn, round the funnel and down in hills.
    y = 135; hills = ((566, 6), (584, 14), (604, 18), (626, 10), (650, 6), (676, 12), (706, 15), (730, 9), (752, 14), (778, 20), (802, 12), (822, 5))
    o += [S('#dfe5e8', 1.1, (x, 127), (x, y + u)) for x, u in hills] + [F('#e9eef0', 3.6, *[(x, y + u) for x, u in hills]), F('#3a4a57', 1.2, *[(x, y + u + 1) for x, u in hills]), F('#e9eef0', 3, (566, y + 6), (574, y + 24), (590, y + 26), (600, y + 14), (618, y + 8)), F('#3a4a57', 1, (566, y + 7), (574, y + 25), (590, y + 27), (600, y + 15), (618, y + 9))]
    o += redfunnel(328, 132, 58, 54) + redfunnel(652, 134, 60, 58)
    o += recess(322, 846, 43, 59, [350, 407, 466, 523, 581, 638, 695, 752, 812], 52, '#f0b02a')
    o += h + [PAINT, R('#c5283a', 70, 992, 0, 6), S('#ffffff', 1.2, (68, 6.6), (993, 6.6))] + [w for u, a_, b in ((29, 322, 960), (19, 190, 950)) for w in ports(a_, b, u, 9, 2.4, '#8fa0b4')]
    s = lambda x, u, r, t=1: F(GOLD, 1.3, *[(x + r * (1 - i / 9) * t * [1, .7, 0, -.7, -1, -.7, 0, .7][i % 8], u + r * (1 - i / 9) * [0, .7, 1, .7, 0, -.7, -1, -.7][i % 8]) for i in range(8)])
    for i in range(6): x = 26 + i * 17; u = 46 - i * 2.3; o += [s(x, u, 5.2 - i * .4, 1 if i % 2 else -1), F(GOLD, 1.2, (x - 9, u - 4), (x, u - 7), (x + 11, u - 3))]
    return o + [OWN]
def adventure_top():
    b = 68; o = base(b, [350, 407, 466, 523, 581, 638, 695, 752, 812], 52, '#f0c02a', 160) + roof(194, 330, -44, 44, '#f2f4f4', '#c7d0d6', 12, 16) + globe(210, 0, 8) + globe(262, 26, 5)
    o += roof(330, 398, -36, 36) + stack(360, 0, 28, 19, '#d8283a', '#8e141f', 5) + lido(408, 552, b - 9, 1) + roof(562, 646, -30, 30, bars=10) + roof(646, 726, -36, 36) + stack(684, 0, 28, 19, '#d8283a', '#8e141f', 5)
    ride = [(566, 46), (640, 54), (760, 50), (820, 34), (832, 0), (820, -34), (760, -50), (640, -54), (566, -46), (550, 0)]; o += [['s', flow(ride, True, 1), '#f4f7f8', 5], ['s', flow(ride, True, 1), '#3a4a57', 1.6]]
    return o + [slab(x, x + 14, y - 5, y + 5, '#ffffff', 3) for x in (524, 840, 860) for y in (40, -40)] + court(742, 804, 26) + globe(926, 0, 9) + aftpool(874, b - 10, x1=976)
def adventure_name(a): return [SPLIT, fit(150, 27, 11.6, 124, GOLD, a, 1)] + mouse(880, 14, 3.4, GOLD)

# ---------------------------------------------------------------- Mein Schiff Relax and Flow
def relax():
    """Longer than the others and built in Italy: eight even decks, a glass dome in the middle, a dark funnel, and glass set into the hull."""
    q = [(0, 60), (30, 24, 62, 0), (990, 0), (1000, 6), (1000, 40), (300, 41), (170, 44, 0, 60)]; look = dict(wall='#eceeed', room='#3f5160', rl='#93a5b0')
    h = [G(*TUI, 60, 0, *q), H('#33101820', '#00101820', 0, 90, *q), H('#00101820', '#44101820', 920, 1000, *q), S('#c3ced5', 1, (4, 58), (170, 43.4), (300, 40.4), (999, 39.4))]
    f, a = [(62, 48), (88, 62), (112, 84), (146, 116), (178, 134)], [(998, 40), (986, 62), (974, 84), (956, 116), (944, 134)]
    o = [G('#ffffff', '#d5dcdf', 60, 36, (70, 48), (90, 60), (984, 60), (996, 36), (200, 38))]
    o += decks(f, a, [(52, 62, 'w', 160, 330)] + [(62 + i * 9.4, 71.4 + i * 9.4, 'b', 182 + i * 4, 958 - i * 5) for i in range(7)] + [(127.8, 137, 'g', 208, 932)], cell=7.2, **look)
    o += bridge(112, 214, 97, 9, 9) + [R('#ffffff', 176, 946, 136, 138.6)]
    # Forward: glass lounges in two steps, then a rounded glass roof over the pool.
    o += glass(204, 390, 138, 149, 16, 6, ('#5f8790', '#2f4a55')) + house(222, 330, 149, 158, 10, 8, 'win') + tower(236, 157, 40, 24) + dome(284, 157, 7) + dome(308, 157, 6)
    o += [G('#a9cdd2', '#5f8b94', 166, 138, (386, 138), (392, 160, 430, 166), (468, 160, 476, 138)), *[S('#e6f2f4', .9, (398 + i * 13, 138), (406 + i * 10, 161)) for i in range(6)]] + [H('#e6dcc4', '#a89c80', x, x + 11, (x, 138), (x + 1.4, 180), (x + 9.6, 180), (x + 11, 138)) for x in (358, 376)] + [R('#3a434b', x + 1, x + 10, 179, 182) for x in (358, 376)]
    o += rail(482, 586, 138.6, 4) + dome(520, 138, 6) + house(590, 710, 138, 150, 6, 8, 'win') + dome(584, 138, 7)
    o += [G('#f2f4f5', '#b9c6cf', 166, 149, (606, 149), (616, 166), (690, 166), (698, 149)), G('#4a4f56', '#1a1f25', 190, 160, (614, 160), (624, 190), (686, 190), (694, 160)), *[S('#8d949b', 1, (617 + i * 1.6, 164 + i * 5), (692 - i * 1.4, 164 + i * 5)) for i in range(5)], *pipes(632, 189, 5, 10, 8, 6, ('#59656e', '#161c22')), F('#d8302a', 3.4, (634, 176), (638, 168), (654, 165), (668, 168), (674, 178)), S('#d8302a', 3, (630, 177), (639, 177)), P('#d8302a', *circle(660, 178, 2.4))]
    o += [G('#8fb4bc', '#4a6c76', 157, 138, (724, 138), (728, 157), (804, 157), (808, 138)), *[S('#dcebee', .8, (734 + i * 11, 138), (735 + i * 11, 156)) for i in range(7)], S('#ffffff', 1.8, (724, 157.6), (808, 157.6))] + dome(824, 138, 8) + house(836, 922, 138, 146, 6, 10, 'win') + [P('#eef2f4', (858, 146), (842, 178), (852, 182), (880, 146)), S('#aab6be', 1, (850, 178), (872, 147))]
    b = [344, 410, 630, 706, 768, 828, 892]
    o_ = [RG('#22303b', '#7e8e99', 330, 452, 41, 56), RG('#22303b', '#7e8e99', 600, 930, 41, 56), *[win(x0, x1, 56, 30, 1.4, 15, '#dfe5e8') for x0, x1 in ((336, 450), (606, 928))], *boats([366, 420], 54, 48, '#d8402c'), *boats([636, 696, 756, 816, 876], 54, 48, '#d8402c'), R('#ffffff', 322, 940, 55.4, 57.4)]
    # The glass that reaches down into the hull.
    cut = [G('#7fa3ae', '#33505c', 58, 18, (462, 58), (470, 34), (496, 20), (572, 20), (586, 34), (590, 58)), *[S('#cfe0e5', .8, (476 + i * 13, 57), (476 + i * 13, max(21, 34 - i * 7) if i < 7 else 24)) for i in range(9)], S('#cfe0e5', .8, (468, 40), (587, 40)), ['s', path([(462, 58), (470, 34), (496, 20), (572, 20), (586, 34), (590, 58)], False), '#eef2f4', 1.8]]
    return o + h + o_ + cut + [PAINT] + l.pale(188, 290, 33, 11, 3.4, '#c3d3e6') + l.pale(604, 850, 31, 11, 3.4, '#c3d3e6') + l.pale(612, 850, 19, 13, 2.6, '#8fa6c4') + [S('#dfe6ec', 1, (300, 7), (560, 9), (760, 5))] + boot('#0f2748', 62, 990, 2.2) + [OWN]
def relax_name(a): return [SPLIT, fit(72, 40.6, 7.4, 72, '#ffffff', a, 1), text(300, 11, 29, '#ffffff', 'Mein Schiff', 1), F('#d8302a', 2.8, (880, 24), (884, 17), (894, 15), (904, 17), (909, 25)), S('#d8302a', 2.4, (877, 25), (885, 25)), P('#d8302a', *circle(898, 25, 2)), text(916, 16, 11, '#d8302a', 'TUI', 1)]
def relax_top():
    o = base(63, [366, 420, 636, 696, 756, 816, 876], 48, '#d8402c', 130, '#5f7fae', '#dfe6ee', '#a9bccf') + roof(204, 352, -48, 48, '#8fb4bc', '#4a6c76', 12) + roof(222, 330, -30, 30) + globe(284, 14, 7) + globe(308, -14, 6)
    o += [slab(362, 372, y, y + 10, '#e6dcc4', 4) for y in (14, -24)] + [G('#bcdadf', '#6f9aa4', 48, -48, *slabpts(384, 478, -48, 48, 16)), *[S('#eef7f8', 1.2, (398 + i * 13, 48), (398 + i * 13, -48)) for i in range(6)], *water(410, 452, -18, 18, 9)]
    return o + lido(486, 582, 54, 1) + roof(590, 710, -40, 40) + stack(654, 0, 36, 19, '#4a4f56', '#1a1f25', 5, '#8d949b') + [G('#a9cdd2', '#5f8b94', 48, -48, *slabpts(722, 808, -48, 48, 10)), *water(744, 788, -16, 16, 8)] + globe(824, 24, 8) + roof(836, 880, -38, 38) + aftpool(888, 54, x1=976)

# ---------------------------------------------------------------- P&O's older two
def bluefunnel(x0, x1, base_, top, lean=8):
    """P&O's: a tall blue tower that leans back a little, with a golden sun and black pipes."""
    w = x1 - x0
    return [H('#33549a', '#14265a', x0, x1 + lean, (x0, base_), (x0 + lean, top), (x1 + lean * .4, top + 2), (x1 + 2, base_)), *[S('#0d1a40', 1, (x0 + lean * .8 + i * .4, top - 16 + i * 4), (x1 + lean * .1, top - 15 + i * 4)) for i in range(4)], *pipes(x0 + lean + 3, top, 4, (w - 8) / 4, 8, (w - 8) / 6, ('#59656e', '#1a2026'))] + sun(x0 + w * .56, base_ + (top - base_) * .52, w * .16)
PNAVY = ('#2c4a78', '#13233f')
def aurora():
    """Aurora: smaller, with terraces that step down at the stern, blue glass on top and her blue funnel far aft."""
    q = [(0, 70), (40, 36, 92, 0), (976, 0), (992, 10, 986, 30), (1000, 56), (300, 54), (170, 56, 0, 70)]
    h = stem(q, 70, '#ffffff', '#cfd9e0', (2, 69.5), (170, 55.6, 300, 53.6), (998, 55.6)); look = dict(wall='#eceff0', room='#44566a', rl='#93a7b8')
    f, a = [(110, 58), (132, 76), (150, 94), (182, 118)], [(998, 54), (980, 66), (952, 80), (920, 94), (892, 110), (866, 122)]
    o = [G('#ffffff', '#cfd8dd', 68, 44, (110, 52), (128, 68), (978, 68), (996, 50))] + decks(f, a, [(56, 66, 'w', 180, 440), (66, 76, 'w', 180, 940), (76, 86, 'b', 194, 926), (86, 96, 'b', 200, 900), (96, 106, 'b', 212, 880)], cell=8, **look)
    o += glass(176, 868, 106, 116, 10, 14, PNAVY) + bridge(140, 246, 96, 8, 9) + [R('#ffffff', 180, 872, 115, 118)]
    o += glass(196, 400, 118, 127, 14, 10, PNAVY) + house(222, 340, 127, 135, 8, 8, 'win') + tower(300, 135, 46, 26) + dome(330, 134, 6) + rail(404, 470, 118, 4) + dome(490, 118, 10) + [G('#a9c6d6', '#6f93a8', 126, 118, (520, 118), (526, 126), (606, 126), (612, 118))] + house(628, 770, 118, 128, 8, 14, 'win') + dome(752, 128, 7) + bluefunnel(668, 712, 127, 184) + rail(776, 860, 118, 4)
    p = opening(462, 856, 53, 66, [494 + i * 43 for i in range(4)] + [682 + i * 43 for i in range(4)], 37, RAFT, 43)
    return o + h + p + [PAINT] + l.dots(300, 960, (42,), 10, 4.4, '#46586a') + l.dots(430, 690, (30,), 10, 4, '#5b6c7a') + l.dots(850, 960, (30,), 10, 4, '#5b6c7a') + l.dots(390, 680, (18,), 13, 2.8, '#8b9ba6') + bowports(176, 260, 46, 12, 3.6) + boot('#b3202c', 92, 978, 4) + [OWN]
AURORAHULL = [(0, 70), (40, 36, 92, 0), (976, 0), (992, 10, 986, 30), (1000, 56), (300, 54), (170, 56, 0, 70)]
def arcadia():
    """Arcadia: built like Holland America's Vista class, with blue glass over the whole upper half, a dark lift tower and a glass screen aft."""
    q, h = hull(60, 43, 42, 84, 260, foot=980, stern=998); look = dict(wall='#dfe5ea', room='#2f4764', rl='#7f9ab5')
    o = [G('#ffffff', '#cfd8dd', 60, 36, (92, 44), (104, 60), (986, 60), (996, 38)), *tiers(6, 9.4, 58, (114, 176), (996, 978), (214, 240), (984, 960), 1.1, 7.6, holes=1, **look)]
    o += bridge(134, 254, 86, 8, 11) + glass(170, 966, 114.4, 124, 8, 14, PNAVY) + [R('#ffffff', 172, 966, 123.4, 126)] + glass(188, 390, 126, 135, 12, 10, PNAVY) + house(206, 350, 135, 142, 10, 10, 'win') + tower(262, 142, 42, 28) + dome(312, 142, 6)
    o += rail(396, 440, 126, 4) + house(444, 540, 126, 134, 6, 6, 'win') + dome(470, 134, 8) + dome(500, 134, 6) + [G('#3a5a8c', '#14264a', 146, 42, (550, 42), (550, 146), (574, 146), (574, 42)), *[S('#86a3c8', .8, (550 + i * 6, 42), (550 + i * 6, 145)) for i in range(1, 4)], *[S('#86a3c8', .7, (550, 54 + i * 11), (574, 54 + i * 11)) for i in range(9)], R('#ffffff', 546, 578, 145, 148)]
    o += house(584, 736, 126, 138, 8, 12, 'win') + bluefunnel(664, 710, 137, 190) + [G('#8fd0b8', '#5fa58d', 137, 126, (744, 126), (746, 137), (830, 137), (832, 126)), *[S('#dcf2ea', .9, (752 + i * 10, 126), (752 + i * 10, 137)) for i in range(8)]] + rail(838, 950, 126, 4) + dome(846, 126, 6)
    p = opening(358, 546, 42, 58, [382 + i * 45 for i in range(4)], 39, RAFT, 45) + opening(580, 776, 42, 58, [606 + i * 45 for i in range(4)], 39, RAFT, 45) + [RG(DARK, '#7e8d98', 800, 960, 45, 56), win(808, 956, 56, 24, 1.8, 11, '#dbe2e6')]
    return o + h + p + [PAINT] + l.dots(290, 960, (34,), 9.4, 4, '#46586a') + l.dots(430, 760, (24,), 10, 3.2, '#5b6c7a') + l.dots(330, 740, (14,), 13, 2.6, '#8b9ba6') + bowports(190, 270, 40, 11, 3.4) + boot('#b3202c', 84, 980, 3) + [OWN]
def pando_name(a): return inside(AURORAHULL if a == 'Aurora' else hull(60, 43, 42, 84, 260, foot=980, stern=998)[0], jack(1, 420) if a == 'Aurora' else jack(.88, 420)) + [SPLIT, *((fit(292, 9, 9, 60, '#1f2f6a', 'AURORA', 1), fit(706, 22, 19, 122, '#1f2f6a', 'P&O CRUISES', 1)) if a == 'Aurora' else (fit(274, 7, 9, 60, '#1f2f6a', 'ARCADIA', 1), fit(800, 14, 18, 118, '#1f2f6a', 'P&O CRUISES', 1)))]
def pando_top(kind):
    if kind == 'aurora': return base(60, [494 + i * 43 for i in range(4)] + [682 + i * 43 for i in range(4)], 37, RAFT, 146) + roof(196, 400, -40, 40, *PNAVY, 12, 16) + roof(222, 340, -26, 26) + globe(330, 14, 6) + lido(410, 618, 50, 2) + globe(490, 38, 9) + roof(628, 770, -36, 36) + stack(692, 0, 28, 18, '#33549a', '#14265a', 4, '#0d1a40') + globe(752, 18, 7) + aftpool(782, 48, x1=862) + aftpool(872, 48, x1=976)
    return base(57, [382 + i * 45 for i in range(4)] + [606 + i * 45 for i in range(4)], 39, RAFT, 140) + roof(190, 390, -38, 38, *PNAVY, 12, 14) + roof(206, 350, -24, 24) + globe(312, 12, 6) + lido(396, 540, 48, 2) + [slab(550, 574, y, y + 12, '#1f3560', 3) for y in (44, -56)] + roof(584, 736, -34, 34) + stack(690, 0, 28, 18, '#33549a', '#14265a', 4, '#0d1a40') + lido(744, 832, 48, 1) + aftpool(866, 46, x1=974)

# ---------------------------------------------------------------- P&O's Azura and Ventura, Costa Diadema
def azura(kind='azura'):
    """Princess's Grand class with a wide blue tower where the arch would be."""
    o = l.grandp(kind)[:-1]
    return o + bluefunnel(694, 758, 137, 188, 12) + [OWN]
def azura_name(a): return inside(l.GRANDP, jack(.9, 420)) + [SPLIT, fit(282, 5, 8, 52, '#1f2f6a', a.upper(), 1), fit(712, 15, 15, 78, '#1f2f6a', 'P&O CRUISES', 1)]
def azura_top(kind='azura'):
    b = 62
    return base(b, [292 + i * 42 for i in range(13)], 34, RAFT, 122) + roof(194, 384, -38, 38, '#f2f4f4', '#c7d0d6', 12, 24) + globe(356, 20, 8) + ([G('#bcdadf', '#6f9aa4', 46, -46, *slabpts(466, 556, -46, 46, 12)), *[S('#eef7f8', 1.2, (480 + i * 13, 46), (480 + i * 13, -46)) for i in range(6)], *water(490, 532, -16, 16, 8)] + lido(394, 456, b - 10, 1) if kind == 'ventura' else lido(394, 548, b - 10, 1)) + roof(566, 850, -36, 36, bars=14) + stack(730, 0, 34, 20, '#33549a', '#14265a', 4, '#0d1a40') + globe(886, 0, 9) + aftpool(906, b - 12, x1=964)
def diadema(): return c.dream('diadema')[:-1] + e.funnelc(668, 156, 48, 44, .32) + [OWN]
def diadema_name(a): return [SPLIT, fit(80, 40, 11, 92, '#1f3f7f', a, 1), *e.swoosh(96, 30, 1), fit(846, 13, 13, 110, '#1f3f7f', a, 1)]

# ---------------------------------------------------------------- Seven Seas Navigator
def navigator():
    """Tall in front and low aft: seven decks of balconies under the bridge, then two, and a cream funnel with blue bands far aft."""
    q = [(0, 76), (26, 38, 64, 0), (990, 0), (1000, 10, 1000, 34), (996, 58), (300, 52), (150, 58, 0, 76)]
    h = stem(q, 76, '#f7f6f2', '#cdd0cf', (2, 75.4), (150, 57.6, 300, 51.6), (996, 57.6)); look = dict(wall='#eef0ee', room='#46565f', rl='#a3b2ba')
    o = [G('#ffffff', '#cfd8dd', 74, 44, (100, 56), (118, 74), (984, 74), (996, 50))]
    # Aft: two decks with balconies, a white wall over them, terraces at the stern.
    o += decks([(420, 50), (420, 146)], [(992, 58), (982, 82), (958, 104), (930, 124), (900, 146)], [(70, 88, 'w', 440, 940), (88, 103, 'b', 440, 920), (103, 118, 'b', 440, 896), (118, 132, 'w', 700, 880), (132, 146, 'w', 740, 860)], cell=9.6, **look)
    # Forward: the tall block.
    o += decks([(112, 56), (136, 84), (160, 116), (188, 146), (214, 172)], [(566, 50), (566, 172)], [(56, 72, 'b', 200, 410), (72, 88, 'b', 206, 410), (88, 104, 'b', 212, 410), (104, 120, 'b', 218, 410), (120, 136, 'b', 224, 410), (136, 152, 'b', 232, 410), (152, 167, 'b', 240, 410)], cell=9.6, **look)
    o += [G('#fbfbf9', '#d3dadc', 172, 60, (414, 60), (414, 172), (566, 172), (584, 146), (584, 60)), win(436, 560, 160, 15, 9, 7, '#56666f'), win(436, 560, 143, 15, 9, 7, '#56666f'), *l.dots(430, 570, (124, 108, 92, 78), 13, 6, '#56666f')]
    o += bridge(150, 262, 142, 12, 8) + [G('#ffffff', '#cbd5db', 180, 170, (220, 170), (230, 180), (560, 180), (572, 170))]
    o += [G('#ffffff', '#c3ced5', 204, 179, (272, 179), (286, 204), (308, 204), (322, 179)), S('#eef2f4', 3, (296, 200), (304, 226)), S('#dfe5e8', 2, (282, 208), (322, 206)), S('#dfe5e8', 1.8, (288, 217), (318, 215))] + dome(394, 179, 9) + dome(452, 179, 11) + rail(476, 556, 180, 4)
    o += rail(588, 660, 146, 5) + house(640, 880, 146, 160, 14, 30, 'win') + [G('#fbf7ea', '#cfc7ae', 212, 158, (650, 158), (706, 176), (738, 210), (786, 214), (800, 186), (820, 158)), *[G('#33549a', '#1f3568', 216, 196, (734 + i * 13, 203), (738 + i * 13, 211), (745 + i * 13, 212), (742 + i * 13, 203)) for i in range(4)], *pipes(744, 211, 4, 10, 11, 6, ('#33549a', '#14265a'), -3)] + rail(884, 926, 132, 4)
    p = opening(466, 740, 58, 80, [502, 570, 638, 706], 52, RAFT, 68)
    return o + h + p + [PAINT] + l.dots(250, 460, (40,), 13, 5, '#46586a') + l.dots(470, 730, (40,), 13, 5, '#46586a') + l.dots(750, 970, (44,), 14, 5.4, '#46586a') + l.dots(260, 860, (22,), 17, 3, '#8b9ba6') + bowports(170, 230, 42, 14, 3.6) + boot('#22426b', 64, 990, 3) + [OWN]
def navigator_name(a): return [SPLIT, fit(738, 180, 13, 52, '#22426b', 'Regent', 1), fit(46, 52, 7.4, 88, '#22426b', a.upper(), 1), fit(886, 30, 7, 88, '#22426b', a.upper(), 1)]

# ---------------------------------------------------------------- Hapag-Lloyd: Europa, Europa 2 and three for the ice
HLB, HLO = '#1c2f6e', '#ea6a1e'
def hapagfunnel(x0, x1, base_, top, lean=.2):
    """Dark blue with an orange field on the side and the two letters, H and L, leaning in it."""
    w, h = x1 - x0, top - base_; p = lambda a, b: (x0 + w * a, base_ + h * b); u = lambda a, b: p(.5 + a, .42 + b)
    return [H('#33509c', '#131f4e', x0, x1, p(0, 0), p(lean, 1), p(.86, 1), p(1, 0)), *[S('#0d1638', 1, p(lean * (.72 + i * .08) + .02, .72 + i * .08), p(.9 - i * .012, .72 + i * .08)) for i in range(4)], P(HLO, p(.26, 0), p(.38, .7), p(.8, .7), p(.92, 0)),
            S(HLB, w * .05, u(-.03, -.2), u(.02, .16)), S(HLB, w * .05, u(.09, -.2), u(.14, .16)), S(HLB, w * .045, u(0, -.02), u(.115, -.02)), S(HLB, w * .05, u(.19, .16), u(.14, -.2), u(.24, -.2)), *pipes(p(lean + .04, 1)[0], top, 5, w * .11, h * .14, w * .07, ('#59656e', '#161c22'), 3)]
def europa(two=False):
    """Europa and the newer Europa 2: white, a thin blue and orange line, the funnel far aft over three boats. Drawn with real heights, then pressed under the sky."""
    q = [(0, 106), (40, 50, 92, 0), (986, 0), (998, 6, 996, 26), (974, 76), (300, 78), (160, 84, 0, 106)]
    h = stem(q, 106, '#ffffff', '#cbd5dc', (2, 105.4), (160, 83.6, 300, 77.6)); look = dict(wall='#eef1f2', room='#46586a', rl='#a5b5bf')
    top = 182 if two else 164; r_ = [(80 + i * (17 if two else 16.8), 80 + (i + 1) * (17 if two else 16.8)) for i in range(6 if two else 5)]
    f = [(108, 80), (124, 100), (142, 120), (160, 140), (176, top)]; a = [(980, 66), (962, 104), (940, 130), (914, 160), (904, top)] if two else [(980, 66), (962, 100), (940, 128), (916, 164)]
    o = [G('#ffffff', '#cfd8dd', 88, 60, (96, 78), (112, 88), (966, 88), (984, 60))]
    ends = (690, 690, 690, 690, 690, 720) if two else (500, 690, 690, 690, 690)
    o += decks(f, a, [(lo, hi, 'b' if i else 'b' if two else 'w', (300 if two else 330) - i * 6, ends[i]) for i, (lo, hi) in enumerate(r_)], cell=8.4, **look)
    o += [t for i, (lo, hi) in enumerate(r_) for t in ports(210 + i * 6, 290, (lo + hi) / 2, 13, 5, '#46586a')] + [win(700, 940, r_[0][1] - 5, 13, 8, 7, '#46586a')] + ([win(908, 944, r_[1][1] - 5, 13, 8, 7, '#46586a')] if two else [])
    if two: o += [G('#8fa9b5', '#3f5866', 150, 80, (584, 80), (584, 150), (622, 150), (622, 80)), *[S('#dfe9ed', .9, (590 + i * 8, 80), (590 + i * 8, 150)) for i in range(4)], *[S('#dfe9ed', .9, (584, 90 + i * 12), (622, 90 + i * 12)) for i in range(5)]]
    else: o += [G('#fbfbfa', '#d3dbe0', top + 6, 80, (500, 80), (500, top + 6), (572, top + 6), (590, 80)), *l.dots(512, 566, (92, 109, 126), 13, 6, '#56666f')]
    m = 330 if two else 440
    o += bridge(162, 286, top - 22 if two else top - 4, 14, 10) + [R('#ffffff', 176, 910, top - .6, top + 2)]
    if not two: o += [G('#ffffff', '#cbd5db', top + 24, top + 10, (186, top + 10), (200, top + 24), (470, top + 24), (490, top + 10)), win(300, 470, top + 20, 11, 7, 7, '#56666f')]; top_ = top + 24
    else: o += glass(196, 300, top, top + 16, 16, 8, ('#5a7e92', '#2a4454')); top_ = top + 12; o += house(290, 560, top, top_, 6, 12, 'win')
    o += [G('#ffffff', '#c3ced5', top_ + 34, top_, (m - 34, top_), (m - 10, top_ + 34), (m + 14, top_ + 34), (m + 26, top_)), S('#f2f5f6', 5, (m, top_ + 30), (m + 16, top_ + 68)), S('#dfe5e8', 3, (m - 18, top_ + 44), (m + 34, top_ + 42)), S('#dfe5e8', 2.4, (m - 6, top_ + 56), (m + 30, top_ + 55))]
    if two: o += dome(426, top_, 12) + dome(506, top_, 9) + rail(566, 660, top, 5) + dome(584, top, 11) + house(620, 900, top, top + 12, 8, 60, 'win') + hapagfunnel(678, 794, top + 10, 250)
    else: o += rail(480, 600, top, 5) + glass(608, 706, top, top + 22, 8, 6, ('#7f9aa6', '#3f5866'), 12) + dome(624, top + 21, 11) + dome(690, top + 21, 8) + house(708, 920, top, top + 14, 8, 60, 'win') + hapagfunnel(712, 800, top + 12, 236)
    b = opening(744, 896, 106, 132, [772, 820, 868], 44, RAFT, 48)
    # The line stops for the name.
    line = [t for c_, d in ((HLB, 0), (HLO, 3)) for t in (F(c_, 2.6, (12, 84 - d), (70, 75 - d), (130, 70 - d)), S(c_, 2.6, (212, 67.4 - d), (300, 66 - d), (984, 65 - d)))]
    return l.tall(o + h + b + line + [PAINT] + [win(330, 930, 53, 15, 6, 9, '#3d4e5b')] + l.dots(330, 850, (28,), 19, 3.4, '#8b9ba6') + bowports(230, 300, 50, 14, 4) + boot(HLB, 92, 986, 4), .8 if two else .84) + [OWN]
def europa_name(a): return [SPLIT, fit(135, 51.6 if a == 'Europa' else 50, 11, 72, HLB, a.upper(), 1), fit(880, 27, 8, 66, HLB, a.upper(), 1)]
def hanseatic():
    """Hanseatic Nature, Inspiration and Spirit: short and high, a dark blue bow whose color runs out along the water, a boat in a bay aft."""
    q = [(0, 108), (30, 50, 66, 0), (990, 0), (1000, 8, 996, 24), (960, 52), (560, 54), (420, 62), (300, 80), (140, 92, 0, 108)]
    h = stem(q, 108, '#ffffff', '#cbd5dc', (2, 107.4), (140, 91.6, 300, 79.6)); look = dict(wall='#eef1f2', room='#40525f', rl='#9fb0bb')
    o = [G('#ffffff', '#cfd8dd', 84, 44, (90, 82), (110, 92), (400, 86), (944, 72), (964, 46))]
    o += decks([(100, 80), (120, 102), (150, 122), (178, 146)], [(962, 50), (936, 74), (912, 98), (886, 122), (850, 146)], [(54, 74, 'w', 440, 930), (74, 98, 'b', 210, 640), (98, 122, 'b', 214, 640), (122, 146, 'b', 230, 640)], cell=10.4, **look) + [win(660 if i < 2 else 790, 910 - i * 24, 92 + i * 24, 17, 12, 12, '#40525f') for i in range(3)]
    o += bridge(168, 330, 124, 15, 10) + [R('#ffffff', 176, 856, 145, 149)] + house(230, 520, 148, 160, 16, 12, '#6f8a98') + [G('#ffffff', '#c3ced5', 190, 159, (330, 159), (352, 190), (400, 190), (420, 159)), S('#f2f5f6', 4, (380, 188), (388, 224)), S('#dfe5e8', 2.6, (360, 202), (412, 200)), S('#dfe5e8', 2, (370, 213), (406, 212))]
    o += rail(526, 640, 148, 5) + house(560, 840, 148, 164, 16, 40) + dome(583, 163, 12) + dome(614, 163, 8) + hapagfunnel(636, 730, 163, 214) + rail(826, 850, 148, 5) + rail(862, 884, 122, 5) + rail(888, 910, 98, 5)
    b = [RG('#33424e', '#7f8f9a', 620, 800, 76, 118), win(628, 798, 118, 56, 2.4, 42, '#dfe5e8'), *boats([706], 104, 84, RAFT), R('#ffffff', 612, 808, 117, 120)]
    # A white field with the line's sign, between the balconies.
    b += [G('#fbfbfa', '#dfe5e8', 146, 82, (366, 82), (366, 146), (420, 146), (420, 78)), S(HLB, 4, (380, 112), (386, 134)), S(HLB, 4, (392, 112), (398, 134)), S(HLB, 3.4, (383, 123), (395, 123)), S(HLB, 4, (404, 134), (398, 112), (407, 112)), fit(371, 97, 6.4, 44, HLB, 'HAPAG-LLOYD', 1)]
    blue = inside(q, [G('#2b4076', '#131f47', 90, 0, (-4, 92), (120, 80), (260, 71), (330, 62), (380, 40), (460, 14), (620, 8), (1000, 7), (1000, 0), (-4, 0)), F(HLO, 3, (-4, 95), (120, 83), (262, 73.6), (350, 65), (430, 57), (500, 52), (580, 49.6), (960, 48))])
    return l.tall(o + h + b + blue + [PAINT] + [win(480, 930, 38, 19, 8, 7, '#3d4e5b')] + framed(win(250, 330, 48, 18, 7, 6, '#0c1219'), '#9fb0c0', .5) + bowports(130, 190, 46, 16, 4.4) + boot('#131f47', 66, 990, 4), .96) + [OWN]
def hanseatic_name(a): return [SPLIT, fit(76, 66, 8.6, 96, '#ffffff', a.upper(), 1), G('#fbfbfa', '#e6ebed', 146, 121, (622, 121), (622, 146), (782, 146), (782, 121)), fit(630, 128, 12, 144, HLB, a.upper(), 1), fit(884, 18, 7, 92, HLB, a.upper(), 1)]

# ---------------------------------------------------------------- Seabourn Venture and Pursuit
GREEN_ = ('#23514a', '#0f2b28')
def venture():
    """A dark green hull for the ice, thin white lines round dark decks, and a white sail with the crest under black pipes."""
    q = [(0, 80), (8, 30, 20, 0), (984, 0), (1000, 14), (936, 40), (730, 42), (700, 46, 690, 74), (300, 74), (140, 75, 0, 80)]
    h = stem(q, 80, *GREEN_, (1, 79.5), (140, 74.6, 300, 73.6), (690, 73.6)); D_ = ('#2f3f48', '#141c22'); look = dict(wall='#26333b', room='#12191f', rl='#5d6f7a')
    o = [G('#26333b', '#141c22', 74, 30, (640, 30), (640, 74), (760, 74), (930, 46), (930, 34)), G('#ffffff', '#cfd8dd', 82, 66, (92, 72), (112, 82), (680, 82), (680, 66))]
    for lo, hi, x0, b0, b1, x1 in ((74, 90, 116, 208, 660, 920), (90, 106, 140, 208, 660, 902), (106, 122, 166, 214, 660, 880), (122, 138, 206, 232, 640, 854)):
        o += [G(*D_, hi, lo, (x0, lo), (x0 + 16, hi), (x1 - 10, hi), (x1, lo)), bal(b0, b1, hi - 2.4, 1, hi - lo - 3, 9, *look.values()), win(x1 - 150, x1 - 24, hi - 5, 14, 9, 6, '#7f95a3')]
        o += [G('#ffffff', '#d0d9de', hi + 1, hi - 3, (x0 + 4, hi - 1.6), (x0 + 14, hi + 1), (x1 + 6, hi + 1), (x1 + 16, hi - 3), (x0 + 10, hi - 3))]
    o += rail(730, 936, 41, 5)
    o += [G('#ffffff', '#cdd6dc', 58, 40, (730, 53), (738, 58), (930, 58), (938, 53)), G(*D_, 73, 57, (740, 58), (740, 73), (924, 73), (930, 58))]
    # The front in white steps, the bridge, and the white line that drops from the top deck to the hull.
    o += [G('#ffffff', '#cbd5db', 122, 74, (100, 74), (112, 82, 150, 100), (178, 122), (206, 122), (206, 74)), *[RG('#2f3f48', '#60727d', 142 + i * 14, 200, 82 + i * 15, 89 + i * 15) for i in range(2)]] + bridge(138, 262, 117, 12, 8)
    o += [G('#8fbcc0', '#3f6f76', 138, 76, (x, 76), (x, 138), (x + 22, 138), (x + 22, 76)) for x in (316, 566)] + [S('#dcebee', .8, (x + 11, 76), (x + 11, 138)) for x in (316, 566)]
    o += [P('#ffffff', (654, 128), (662, 133), (694, 126), (716, 106), (740, 62), (746, 48), (730, 48), (722, 62), (704, 100), (688, 116))]
    o += house(220, 440, 138, 152, 16, 12, '#4a5f6b') + house(246, 330, 152, 163, 10, 8, 'win') + tower(290, 162, 48, 22) + dome(364, 152, 14) + dome(396, 152, 14) + rail(446, 560, 138, 5) + house(470, 560, 138, 146, 4, 4)
    # Glass that slopes down from the sail toward the bow.
    o += [G('#8fa7b2', '#3d525e', 180, 138, (566, 138), (668, 180), (690, 180), (690, 138)), *[S('#dfe9ed', .9, (582 + i * 18, 138), (600 + i * 15, 151 + i * 6)) for i in range(6)], S('#ffffff', 3, (560, 137), (670, 181)), G('#ffffff', '#c3ced5', 186, 128, (662, 178), (668, 186), (712, 186), (722, 170, 762, 128), (700, 128, 676, 150))]
    o += [G('#2a3138', '#0f1418', 214, 184, (664, 184), (672, 212), (706, 214), (708, 184)), *[S('#e8622a', 1.8, (667 + i * 2, 190 + i * 7), (708, 190 + i * 7)) for i in range(3)], *pipes(674, 212, 5, 6.6, 13, 4, ('#3a444c', '#0f1418'), -6), P('#c9a24a', (694, 170), (702, 170), (702, 160), (698, 154), (694, 160))]
    o += house(770, 850, 138, 149, 6, 10) + dome(796, 148, 13)
    a = [G('#0c1417', '#3c4c50', 82, 52, (494, 82), (494, 58), (502, 52), (622, 52), (632, 60), (632, 82)), *boats([530, 592], 76, 54, '#e8622a'), S('#aab6be', 1.4, (561, 54), (561, 82))]
    return l.tall(o + h + a + [PAINT] + [win(690, 760, 32, 12, 7, 6, '#0c1a1a'), win(640, 700, 62, 10, 5, 8, '#8fb0b0')] + l.pale(420, 640, 40, 16, 3.4, '#9fbdb6') + l.pale(190, 480, 52, 15, 3.4, '#9fbdb6') + l.pale(210, 860, 26, 17, 2.8, '#7f9f98') + bowports(60, 120, 66, 15, 3.4) + [R('#0b1514', 16, 988, 0, 5), S('#e8622a', 1.8, (17, 6.4), (990, 6.4))], .98) + [OWN]
def venture_name(a): return [SPLIT, fit(66, 48, 7.6, 98, '#ffffff', a.upper(), 1), P('#c9a24a', (52, 58), (60, 58), (60, 50), (56, 45), (52, 50))]
def venture_top():
    b = 72; D_ = ('#2f3f48', '#141c22')
    o = base(b, [530, 592], 54, RAFT, 172, '#c9b48e', '#2f6058', '#163a35', blunt=.9) + roof(222, 440, -44, 44, bars=14) + roof(246, 330, -24, 24) + [P('#dfe5e8', *circle(80, 0, 24)), F('#8fa0aa', 1.4, *circle_pts(80, 0, 18))] + globe(364, 24, 13) + globe(396, -24, 13) + lido(452, 560, 58, 1)
    o += [G('#a9bec7', '#4f6672', 44, -44, *slabpts(566, 690, -44, 44, 8)), *[S('#e6eef1', 1.1, (584 + i * 18, 44), (584 + i * 18, -44)) for i in range(6)]]
    return o + [t for y in (32, -32) for t in stack(690, y, 24, 8, '#2a3138', '#0f1418', 4, '#8d9aa3')] + roof(726, 850, -40, 40) + globe(796, 0, 13) + aftpool(866, 58, x1=976)

# ---------------------------------------------------------------- Silversea's ships for the ice
SAND = ('#efe8dd', '#bfb4a4')
def endeavour():
    """Silver Endeavour, built as Crystal Endeavor: a sand colored hull, blue glass decks, yellow boats, and domes round a white funnel house."""
    q = [(0, 76), (22, 30, 48, 0), (990, 0), (1000, 8, 984, 38), (740, 42), (720, 46, 710, 60), (300, 68), (160, 71, 0, 76)]
    h = stem(q, 76, *SAND, (1, 75.5), (160, 70.6, 300, 67.6), (710, 59.6)); look = dict(wall='#eef1f2', room='#3f6188', rl='#a9c4d8'); D_ = ('#5b84ad', '#26405e')
    o = [G('#ffffff', '#cfd8dd', 78, 34, (130, 66), (160, 78), (940, 60), (976, 36), (700, 36))]
    o += decks([(140, 66), (170, 84), (196, 108), (232, 136), (262, 162)], [(976, 36), (948, 60), (918, 84), (884, 104), (846, 118), (760, 136), (730, 162)], [(64, 80, 'b', 240, 880), (80, 95, 'b', 236, 880), (95, 110, 'b', 240, 850), (110, 124, 'b', 256, 800), (124, 138, 'g', 330, 740)], cell=10, **look)
    o += [G('#ffffff', '#cfd8dd', 60, 36, (780, 40), (780, 60), (944, 60), (972, 38)), win(790, 930, 55, 13, 9, 8, '#3f5f80')] + bridge(212, 330, 124, 11, 8) + glass(256, 520, 138, 150, 18, 8, D_) + [R('#ffffff', 256, 730, 149, 152)] + house(524, 730, 138, 150, 4, 12, 'win')
    o += rail(276, 440, 152, 4) + dome(446, 151, 11) + dome(486, 151, 11) + dome(642, 151, 11) + [G('#ffffff', '#c3ced5', 190, 150, (510, 150), (532, 176), (548, 190), (604, 190), (612, 176), (622, 150))] + pipes(566, 188, 5, 7.6, 18, 5, ('#3a444c', '#0f1418'), 3) + [P('#5f86b0', (586, 176), (594, 168), (586, 160), (578, 168))]
    o += tower(530, 176, 48, 26) + rail(850, 880, 111, 4) + rail(890, 916, 96, 4)
    a = [G('#33424e', '#7f8f9a', 82, 54, (496, 82), (496, 60), (504, 54), (724, 54), (724, 82)), win(504, 722, 82, 40, 1.8, 27, '#dfe5e8'), *boats([552], 78, 66, '#f2c21f'), *boats([650], 78, 84, '#f2c21f')]
    return o + h + a + [PAINT] + [win(210, 900, 32, 19, 9, 6, '#4a5b69')] + l.dots(250, 480, (50,), 14, 5, '#5b6c7a') + l.dots(240, 890, (17,), 17, 3, '#94897b') + bowports(110, 190, 48, 14, 3.6) + boot('#22303b', 46, 990, 4) + [OWN]
def endeavour_name(a): return [SPLIT, fit(78, 58, 9, 124, '#2b3340', a.upper(), 1)]
def cloud(wind=False):
    """Silver Cloud and Silver Wind: white and rounded, terraces aft, the boats high up beside a small funnel. Cloud's hull is dark blue, Wind's light gray."""
    c1, c2 = ('#f1f2f0', '#b9bfc0') if wind else ('#2b3a5e', '#121a32')
    q = [(0, 88), (46, 44, 104, 0), (962, 0), (990, 12, 1000, 34), (984, 54), (300, 56), (170, 60, 0, 88)]
    h = stem(q, 88, c1, c2, (2, 87.4), (170, 59.6, 300, 55.6), (984, 53.6)); look = dict(wall='#eef1f2', room='#394955', rl='#94a4af')
    o = [G('#ffffff', '#cfd8dd', 72, 44, (112, 58), (136, 72), (966, 72), (990, 46))]
    o += decks([(116, 58), (150, 82), (180, 104), (214, 128), (262, 150)], [(990, 54), (970, 76), (948, 96), (900, 116), (850, 136)], [(56, 72, 'w', 180, 950), (72, 88, 'b', 214, 720), (88, 104, 'b', 226, 720), (104, 120, 'b', 240, 700)], cell=9, **look) + [win(730, 930, 84, 14, 9, 7, '#46586a'), win(730, 900, 100, 14, 9, 7, '#46586a')]
    o += bridge(176, 292, 118, 11, 8) + glass(234, 520, 120, 134, 20, 6, ('#5a6f7e', '#2a3842')) + [R('#ffffff', 236, 850, 133, 136)] + house(292, 440, 135, 147, 14, 12, 'win') + tower(398, 147, 66, 30) + dome(276, 134, 8) + dome(454, 134, 10) + rail(470, 600, 136, 4) + dome(626, 135, 11) + dome(662, 135, 11)
    o += [G('#ffffff', '#c3ced5', 200, 134, (680, 134), (708, 160), (734, 200), (778, 200), (800, 160), (838, 134)), P('#22303b', (732, 197), (736, 206), (780, 206), (778, 197)), *pipes(742, 205, 4, 9, 7, 6, ('#59656e', '#161c22'))] + [P(INK, (752, 184), (764, 174), (752, 164), (740, 174)), S('#ffffff', 1.4, (745, 175), (759, 173))]
    o += rail(852, 896, 118, 4) + rail(908, 944, 98, 4) + rail(954, 978, 78, 4)
    a = opening(690, 850, 104, 126, [728, 800], 58, '#e8622a', 54)
    d = '#46586a' if wind else None
    p = [win(240, 850, 44, 15, 8, 6, d)] + l.dots(250, 850, (29,), 15, 4.4, '#5b6c7a') + l.dots(300, 860, (16,), 17, 3, '#8b9ba6') if wind else framed(win(240, 850, 44, 15, 8, 6, '#0c1219'), '#9fb0c0', .5) + l.pale(250, 850, 29, 15, 3.6, '#9fb0c0') + l.pale(300, 860, 16, 17, 2.6, '#7f90a8')
    return o + h + a + [PAINT] + p + bowports(150, 210, 47, 14, 4) + boot('#1f3f7f' if wind else '#b3202c', 104, 962, 4) + [OWN]
def cloud_name(a): c_ = '#ffffff' if a == 'Silver Cloud' else INK; return [SPLIT, fit(74, 57, 8.6, 66, c_, a.upper(), 1), fit(880, 31, 7, 92, c_, a.upper(), 1)]

# ---------------------------------------------------------------- Galapagos: Celebrity Flora and Silver Origin
def flora():
    """Celebrity Flora: a straight bow, a dark blue band that runs to a point, bands of dark glass and two raked masts."""
    q = [(0, 94), (6, 0), (980, 0), (1000, 6), (996, 16), (944, 26), (930, 48), (560, 50), (420, 54), (300, 78), (140, 88, 0, 94)]
    h = [G('#ffffff', '#cbd6dd', 94, 0, *q), H('#40304a60', '#00304a60', 0, 90, *q), H('#00304a60', '#38304a60', 930, 1000, *q)]
    o = [G('#ffffff', '#cfd8dd', 60, 40, (400, 40), (400, 60), (930, 60), (940, 42))] + band(48, 74, 380, 930) + band(74, 104, 300, 902) + band(104, 134, 236, 876)
    o += [G('#ffffff', '#cbd5db', 106, 70, (150, 84), (176, 104), (330, 106), (380, 74), (300, 74)), win(206, 330, 96, 15, 9, 8, '#33424e')] + bridge(170, 320, 106, 13, 8) + [G('#ffffff', '#cbd5db', 136, 118, (176, 119), (190, 134), (330, 136), (336, 118))]
    o += house(196, 350, 134, 156, 24, 26, '#33424e') + [G('#ffffff', '#cbd5db', 164, 154, (214, 155), (240, 163), (330, 163), (350, 155))] + rail(358, 500, 134, 5) + dome(506, 134, 14) + rail(700, 870, 134, 5) + [S('#8fa0ab', 2, (x, 134), (x, 148)) for x in (724, 790)] + [S('#c3ced5', 2.4, (720, 148), (800, 148))]
    # The masts lean toward the stern like fins cut into strips.
    fins = lambda x, u, k: [t for i in range(4) for t in (P('#ffffff', (x + i * 9 * k, u), (x - 26 * k + i * 11 * k + 60 * k, u + (76 - i * 9) * k), (x - 20 * k + i * 11 * k + 60 * k, u + (72 - i * 9) * k), (x + 6 * k + i * 9 * k, u)),)]
    o += [G('#ffffff', '#c3ced5', 200, 162, (244, 162), (262, 192), (282, 226), (292, 226), (286, 192), (300, 162)), S('#e3e9ec', 3, (252, 190), (296, 196)), S('#e3e9ec', 2.4, (262, 206), (300, 212)), S('#8fa0ab', 1.2, (268, 200), (268, 214))]
    o += house(560, 690, 134, 156, 12, 20, '#33424e') + [G('#ffffff', '#c3ced5', 180, 154, (556, 154), (574, 166), (596, 180), (650, 180), (668, 166), (704, 154))]
    o += [P('#26498f' if i % 2 else '#eef2f4', (600 + i * 12, 180), (626 + i * 12, 226 - i * 7), (634 + i * 12, 226 - i * 7), (611 + i * 12, 180)) for i in range(4)] + l.cross(626, 160, 14, '#26498f') + dome(714, 134, 11)
    o += boats([600], 128, 70, '#e6ebee') + [S('#c3ced5', 1.6, (570, 126), (570, 136)), S('#c3ced5', 1.6, (630, 126), (630, 136))]
    # Open decks behind.
    o += rail(880, 900, 104, 5) + rail(906, 928, 74, 5) + [G('#8b9ba6', '#5b6c7a', 30, 24, (930, 24), (930, 30), (992, 22), (994, 17))]
    b_ = [P('#1f2f66', (962, 12), (950, 22), (904, 40), (690, 42), (430, 38), (360, 30), (430, 14)), P('#ffffff', (962, 9), (430, 11), (430, 13.4), (962, 12))]
    return l.tall(o + h + b_ + [PAINT] + bowports(120, 200, 52, 15, 4) + l.dots(240, 340, (52,), 15, 4, '#46586a') + l.dots(110, 340, (30,), 18, 3, '#8b9ba6') + boot('#1f2f66', 6, 984, 5), .96) + [OWN]
def flora_name(a): return [SPLIT, fit(160, 67, 9, 46, '#7f8f9a', 'Celebrity'), fit(206, 67, 9.6, 46, '#1f2f66', 'FLORA'), text(606, 17, 13, '#ffffff', 'Celebrity'), *l.cross(690, 15, 20), text(714, 17, 13, '#ffffff', 'Cruises')]
def origin():
    """Silver Origin: a sharp white bow, four bands of tall windows, and a white arch with the line's name on top."""
    q = [(0, 98), (34, 44, 60, 0), (972, 0), (1000, 6), (992, 18), (936, 30), (916, 52), (420, 56), (260, 74), (130, 84, 0, 98)]
    h = [G('#ffffff', '#cbd6dd', 98, 0, *q), H('#40304a60', '#00304a60', 0, 90, *q), H('#00304a60', '#38304a60', 930, 1000, *q), S('#ffffff', 1, (2, 97), (130, 83.6), (260, 73.6))]; D_ = ('#6b8790', '#2a3f48')
    o = [G('#ffffff', '#cfd8dd', 62, 40, (340, 44), (340, 62), (914, 62), (926, 44))]
    for lo, hi, x0, x1 in ((52, 76, 300, 912), (76, 101, 206, 894), (101, 126, 170, 876), (126, 150, 214, 850)): o += band(lo, hi, x0, x1, D_, 6, 17, 14) + [win(x0 + 60, x1 - 60, hi - 6, 68, 5, hi - lo - 6, '#f2f4f4')]
    o += [G('#ffffff', '#cbd5db', 104, 70, (130, 82), (168, 104), (300, 104), (330, 72))] + bridge(158, 330, 104, 14, 8) + [G('#ffffff', '#cbd5db', 152, 118, (170, 122), (204, 142), (250, 152), (300, 152), (290, 134, 330, 120))]
    o += [G('#ffffff', '#c3ced5', 214, 150, (222, 150), (232, 184), (222, 212), (232, 214), (252, 188), (262, 150)), S('#e3e9ec', 3, (214, 190), (262, 194)), S('#e3e9ec', 2.4, (218, 204), (256, 208)), S('#e3e9ec', 1.4, (240, 196), (240, 226))] + rail(300, 400, 150, 5)
    # The arch: a long white wing that rises over glass and comes down far aft.
    o += [G(*D_, 172, 149, (430, 150), (450, 171), (640, 171), (690, 150)), win(452, 660, 170, 16, 1, 20, '#b7c9d0'), G('#ffffff', '#c3ced5', 196, 150, (384, 150), (410, 172), (450, 190), (520, 196), (600, 192), (700, 168), (770, 150), (730, 150), (640, 172), (560, 178), (470, 176), (430, 150))]
    o += dome(392, 164, 11) + dome(432, 180, 13) + dome(612, 186, 11) + pipes(520, 194, 4, 9, 16, 6, ('#59656e', '#161c22'), 3) + tower(574, 192, 32, 18) + rail(776, 846, 150, 5) + boats([560], 145, 64, '#e8622a')
    o += [S('#ffffff', 3, (x, u), (x, u + 24)) for x, u in ((888, 52), (870, 76), (850, 101))] + [G('#8b9ba6', '#5b6c7a', 34, 26, (924, 27), (924, 34), (986, 24), (990, 18))]
    return l.tall(o + h + [PAINT] + [win(330, 880, 36, 26, 14, 7, '#46586a')] + l.dots(200, 330, (50,), 17, 5, '#46586a') + l.dots(170, 860, (19,), 20, 3.4, '#8b9ba6') + bowports(120, 180, 60, 16, 4) + boot('#2f86c4', 60, 974, 6), .98) + [OWN]
def origin_name(a): return [SPLIT, fit(56, 74, 9, 70, INK, a.upper(), 1), fit(462, 179, 9, 90, INK, 'SILVERSEA', 1)]

def rest_top(kind):
    if kind == 'navigator': return base(73, [502, 570, 638, 706], 52, RAFT, 160) + roof(214, 566, -46, 46, bars=16) + globe(296, 0, 10) + globe(394, 24, 9) + globe(452, -24, 11) + lido(588, 646, 58, 1) + roof(652, 876, -40, 40) + stack(756, 0, 30, 17, '#f3ecd6', '#c9bf9f', 4, '#33549a') + aftpool(892, 58, x1=978)
    if kind in ('europa', 'europa2'):
        t = kind == 'europa2'; b = 59 if t else 60; m = 330 if t else 440
        return base(b, [772, 820, 868], 44, RAFT, 170) + roof(186, 560 if t else 490, -42, 42, bars=16) + globe(m, 0, 9) + (globe(426, 22, 11) + globe(506, -22, 9) + lido(568, 640, b - 10, 1) + globe(560, -36, 9) + roof(650, 890, -36, 36) if t else lido(500, 600, b - 10, 1) + roof(608, 706, -40, 40, '#a9bec7', '#4f6672', 8) + globe(624, 22, 10) + globe(690, -22, 8) + roof(712, 896, -36, 36)) + stack(740 if t else 760, 0, 36, 17, HLO, HLB, 5) + aftpool(904, b - 12, x1=978)
    if kind == 'hanseatic': return base(79, [706], 84, RAFT, 210, '#c9b48e', blunt=.85) + [P('#dfe5e8', *circle(84, 0, 26)), F('#8fa0aa', 1.4, *circle_pts(84, 0, 19))] + roof(232, 520, -52, 52, bars=16) + globe(376, 0, 12) + [slab(530, 562, -62, 62, TEAK, 8)] + roof(566, 836, -46, 46) + globe(583, 26, 12) + globe(614, -26, 9) + stack(684, 0, 36, 19, HLO, HLB, 5) + aftpool(856, 62, x1=976)
    if kind == 'endeavour': return base(70, [552, 650], 74, '#f2c21f', 236, '#c9b48e', '#f3eee5', '#c9bfb1') + [P('#dfe5e8', *circle(96, 0, 24)), F('#8fa0aa', 1.4, *circle_pts(96, 0, 18))] + roof(262, 440, -46, 46, bars=14) + roof(446, 724, -44, 44) + [P('#e6ebee', *circle(568, 0, 50, 24))] + stack(586, 0, 24, 14, '#3a444c', '#0f1418', 5, '#8d9aa3') + globe(446, 26, 11) + globe(486, -26, 11) + globe(642, 24, 11) + [slab(520, 540, -9, 9, '#ffffff', 4)] + lido(738, 840, 54, 1) + aftpool(858, 54, x1=976)
    if kind in ('cloud', 'wind'): return base(68, [728, 800], 58, RAFT, 196, *(('#c9b48e', '#f4f5f4', '#c9cfd2') if kind == 'wind' else ('#c9b48e', '#3a4a70', '#1f2a4a'))) + roof(236, 520, -48, 48, bars=16) + roof(292, 440, -28, 28) + globe(276, 0, 8) + globe(454, 24, 10) + lido(528, 614, 54, 1) + globe(626, 34, 10) + globe(662, -34, 10) + roof(684, 846, -40, 40) + stack(758, 0, 26, 15, '#ffffff', '#b9c5cd', 4) + aftpool(858, 54, x1=976)
    fl = kind == 'flora'; b = 80
    o = base(b, [600] if fl else [560], 70, '#e6ebee' if fl else RAFT, 196, '#c9b48e', blunt=.85) + roof(214, 354, -b * .6, b * .6, bars=0)
    if fl: return o + lido(364, 548, b - 14, 1, '#2f55a8') + globe(506, 40, 13) + roof(556, 704, -b * .55, b * .55) + [slab(606 + i * 14, 612 + i * 14, y, y + 16, '#26498f', 2) for i in range(4) for y in (16, -32)] + globe(714, -34, 11) + lido(724, 868, b - 14, 1, '#2f55a8') + [slab(884, 984, 16 - b, b - 16, '#c9ab7c', 12)]
    return o + lido(304, 384, b - 16, 1) + roof(390, 768, -b * .5, b * .5, bars=0, r=20) + [G('#8fa7b0', '#4a626c', 30, -30, *slabpts(450, 690, -30, 30, 10)), P('#ffffff', *circle(552, 0, 60, 20))] + globe(392, 34, 11) + globe(432, -34, 13) + globe(612, 0, 11) + stack(536, 0, 20, 9, '#59656e', '#161c22', 4) + [slab(778, 846, 18 - b, b - 18, TEAK, 10), *tub(812, 0, 12), slab(880, 984, 20 - b, b - 20, '#c9ab7c', 12)]
