"""Subway cars and streetcars from the side, and the tunnels and stations behind them. Part of assets/liveries.txt.

  python tools/liveries/metros.py      only checks them and says how long each line is; make_liveries.py writes the file

How to add a car, a paint or a whole city: docs/drawings/metros.md. Tab separated, one thing a line, ASCII only:

  mV  name  metres  who built it and when  [side]           one car in its paint. Its front is on the left; name.r is the same one looking back
  mF  line  from  to  name  turn                            cars with these numbers are of that kind. turn: every second one looks back
  mD  line  many  name  turn  under way  standing           what it usually runs, for trains whose cars nobody names. Then the two backgrounds,
                                                            and for a city that says which stations are below ground two more for there
  mB  letter  what it is  share  [far]  [near]  signs  sky  a background. share: how fast the far part goes by, near is 1. signs: x,y,width of places for the station's name, or nothing. sky: 1 in the open

line is what the id of a route begins with: Green for Green-B to Green-E, den:10 for Denver's light rail. The first that fits wins. The m is small because all large letters are taken.

Cars have the scale and the pieces of trains.py: 40 units to the meter, heights up from the top of the rail. #### in a lettering is the car's own number.
Backgrounds are those of landscapes.py: 1000 wide, 330 high, the rail is 300 down, and both go on at the right edge where they begin at the left one.
No logos: the MBTA's license for its data doesn't give its marks.
#LINE as a color is the line's own. Everything was drawn from photos on Wikimedia Commons, which were only looked at; lengths are published figures.
"""
import json, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
sys.dont_write_bytecode = True
from ships import P, S, F, G, H, R, RG, win, fit
from trains import back, flat, truck, dots, clip, tone, under, GLASS
import landscapes as land

NUMBER = '####'
RUBBER, INSIDE = '#1a2024', '#WIN'

# ---------------------------------------------------------------- pieces of cars
def gap(L): return [R('#171c20', 0, 12, 36, 128), R('#171c20', L - 12, L, 36, 128), R('#20262b', 0, 30, 20, 29), R('#20262b', L - 30, L, 20, 29)]
def pane(x, w, lo, hi):
    """One window in black rubber. The app makes #WIN dark by day, and lit at night and below ground."""
    return [win(x - 2, x + w + 2, hi + 2, 999, w + 4, hi - lo + 4, RUBBER), win(x, x + w, hi, 999, w, hi - lo, INSIDE), P('#28ffffff', (x + w * .2, lo), (x + w * .45, hi), (x + w * .62, hi), (x + w * .37, lo))]
def doors(x, w, lo, hi, c, edge='#50101820', glass=True):
    """Two leaves that slide apart. x is the middle."""
    o = [R('#70101418', x - w / 2 - 2, x + w / 2 + 2, lo, hi + 2), R(c, x - w / 2, x + w / 2, lo, hi), S('#a0101418', 1.6, (x, lo), (x, hi)), S(edge, 1, (x - w / 2, lo), (x - w / 2, hi)), S(edge, 1, (x + w / 2, lo), (x + w / 2, hi))]
    if glass:
        g = w / 2 - 12
        for a in (x - w / 2 + 6, x + 6): o += [win(a, a + g, hi - 8, 999, g, (hi - lo) * .5, INSIDE)]
    return o
def number(x, up, size, c, before=''): return [fit(x, up, size, 999, c, before + NUMBER)]
def body(L, top, base, lo=40, shape=16, nose=()):
    """The outline of a car, front first. nose: its points from the floor to the roof when the front isn't flat."""
    q = [*(nose or [(10, lo), (8, 70), (10, top - shape)]), (12 if not nose else nose[-1][0] + 16, top, 34 if not nose else nose[-1][0] + 40, top), (L - 30, top), (L - 12, top, L - 10, top - shape), (L - 10, lo)]
    return q, G(*base, top, lo, *q)
def frame(L, base, top, art, lo=40, t=118, shape=16, nose=(), parts=6, r=16):
    q, side = body(L, top, base, lo, shape, nose)
    return gap(L) + truck(t, 44, r) + truck(L - t, 44, r) + under(t + 84, L - t - 84, 14, lo, parts=parts) + [side, *clip(q, art + tone(q, top, lo))]

# ---------------------------------------------------------------- Red, Orange and Blue Line
STEEL = ('#d6dadc', '#9ba3a8')
def painted(extra):
    """Red Line No. 1 and 2, aluminium under white paint with red below."""
    L = 847
    art = [R('#c4262e', 0, L, 30, 84), R('#8f1a22', 0, L, 82, 84), R('#c9cdca', 0, L, 134, 150), S('#b4bab8', 1, (0, 133), (L, 133))]
    o = frame(L, ('#f4f4f0', '#d8dad6'), 148, art)
    for x in (168, 424, 680): o += doors(x, 62, 42, 126, '#eceeea', edge='#70787c80') + [R('#c4262e', x - 31, x - 1, 42, 78), R('#c4262e', x + 1, x + 31, 42, 78)]
    for x, w in extra: o += pane(x, w, 90, 124)
    return o + pane(20, 24, 88, 126) + [dots('#fff3c4', 4, (11, 70)), dots('#e03030', 2.6, (11, 82)), R('#7f878b', 2, 10, 44, 62)]
def red1(): return painted([(66, 54), (212, 76), (306, 76), (466, 76), (560, 76), (724, 90)]) + [R('#dfe2df', 64, 124, 129, 143)] + number(70, 131, 13, '#1b2024', '0')
def red2(): return painted([(70, 44), (214, 44), (272, 44), (330, 44), (470, 44), (528, 44), (586, 44), (728, 44), (784, 40)]) + number(66, 130, 13, '#1b2024', '0')
def red3():
    """Red Line No. 3, bare steel with one red band."""
    L = 847; red = '#b3303a'
    nose = [(14, 40), (8, 60), (8, 92), (18, 132)]
    o = frame(L, STEEL, 148, [R('#40586068', 0, L, 40, 52), R(red, 0, L, 54, 84), R('#8c97a09c', 0, L, 138, 150), *[S('#30485058', 1, (0, u), (L, u)) for u in (44, 48, 130, 134)]], nose=nose)
    for x in (136, 326, 520, 712): o += doors(x, 72, 42, 128, '#a7aeb2') + [R(red, x - 36, x - 1, 54, 84), R(red, x + 1, x + 36, 54, 84)]
    for x, w in ((186, 46), (240, 46), (376, 46), (430, 50), (570, 46), (624, 46), (762, 62)): o += pane(x, w, 90, 125)
    return o + pane(40, 42, 90, 125) + [P(GLASS, (12, 94), (20, 130), (30, 130), (28, 94)), dots('#fff3c4', 4, (12, 66), (18, 66)), R('#f0b030', 24, 30, 134, 142)] + number(50, 60, 17, '#ffffff', '0')
def crrc(L, color, places, windows):
    """Red Line No. 4 and Orange Line No. 14, both by CRRC: silver, the color below and up around a black face."""
    nose = [(16, 38), (6, 56), (8, 90), (22, 134)]
    art = [R(color, 0, L, 30, 66), P(color, (0, 30), (0, 160), (64, 160), (46, 120), (38, 66)), P('#11161a', (0, 44), (0, 160), (40, 160), (24, 118), (22, 44)), R('#2b3238', 64, L, 138, 150), S('#70ffffff', 1.4, (40, 67), (L, 67)), *[S('#28404850', 1, (60, u), (L, u)) for u in (74, 79, 132)]]
    o = frame(L, ('#e2e6e8', '#aab2b7'), 149, art, lo=38, nose=nose)
    for x in places: o += doors(x, 72, 42, 129, '#cfd5d8') + [R(color, x - 36, x - 1, 42, 62), R(color, x + 1, x + 36, 42, 62)]
    for x, w in windows: o += pane(x, w, 86, 127)
    return o + [dots('#eaf4ff', 4, (12, 62)), dots('#ff5040', 3.4, (18, 126)), dots('#ff5040', 2.6, (14, 74)), R('#ff9a2a', 30, 36, 138, 145)]
def red4(): return crrc(851, '#cf2030', (142, 332, 526, 718), [(62, 36), (190, 98), (380, 102), (574, 100), (766, 62)]) + number(62, 45, 15, '#ffffff')
def orange(): return crrc(793, '#e87722', (168, 396, 626), [(66, 56), (222, 58), (290, 58), (450, 58), (518, 58), (680, 88)]) + number(66, 45, 15, '#ffffff')
def blue():
    """Blue Line No. 5. Only these have both a shoe for the third rail and an arm for the wire."""
    L = 595; c = '#1e7fc8'
    nose = [(14, 40), (8, 58), (8, 94), (20, 134)]
    art = [R(c, 0, L, 52, 84), S('#ffffff', 2, (0, 85), (L, 85)), S('#ffffff', 2, (0, 51), (L, 51)), P('#eef1f2', (0, 86), (0, 160), (58, 160), (44, 86)), *[S('#30485058', 1, (50, u), (L, u)) for u in (44, 130, 135)]]
    o = frame(L, STEEL, 146, art, t=104, nose=nose, parts=3)
    for x in (178, 416): o += doors(x, 72, 42, 127, '#bfc6ca') + [R(c, x - 36, x - 1, 52, 84), R(c, x + 1, x + 36, 52, 84)]
    for x, w in ((72, 60), (226, 66), (302, 66), (464, 50), (524, 50)): o += pane(x, w, 91, 125)
    o += [P(GLASS, (13, 94), (22, 131), (40, 131), (36, 94)), dots('#fff3c4', 4, (12, 66)), dots('#e03030', 2.4, (16, 138)), RG('#a8b0b5', '#7b848a', 70, 320, 146, 152)]
    o += [S('#3c454b', 3, (420, 148), (456, 158), (404, 164)), S('#3c454b', 4, (392, 165), (418, 165))]                                # Folded: the tunnel has the third rail.
    return o + number(27, 137, 12, '#20282e')

# ---------------------------------------------------------------- Green Line and Mattapan
def bellows(x, lo, hi): return [R('#22282c', x - 13, x + 13, lo, hi), win(x - 11, x + 12, hi - 2, 5, 2, hi - lo - 4, '#4a5358')]
def arm(x, top=150, up=188):
    """A raised pantograph."""
    return [R('#4b555b', x - 34, x + 34, top, top + 5), S('#30383e', 3, (x - 20, top + 5), (x + 26, (top + up) / 2 + 4), (x - 6, up)), S('#30383e', 4, (x - 24, up), (x + 12, up))]
def both(L, steps):
    """A car with a cab at either end: what is drawn of the left end comes again at the right one."""
    return steps + back(L, steps)
def type7():
    L = 878; g = '#14703c'
    q = [(18, 30), (8, 46), (8, 78), (26, 124), (38, 136), (70, 142), (L - 70, 142), (L - 38, 136), (L - 26, 124), (L - 8, 78), (L - 8, 46), (L - 18, 30)]
    o = [R('#20262b', 0, 30, 18, 27), R('#20262b', L - 30, L, 18, 27)] + truck(140, 38, 14) + truck(L / 2, 38, 14) + truck(L - 140, 38, 14) + under(200, 370, 12, 32, parts=3) + under(508, 678, 12, 32, parts=3)
    o += [G('#f6f7f4', '#dfe3df', 142, 30, *q), *clip(q, [R(g, 0, L, 20, 80), R('#0d5a2e', 0, L, 78, 80), R('#cfd5d3', 0, L, 133, 150), R(g, 0, L, 129, 133)] + tone(q, 142, 30))]
    o += bellows(L / 2, 30, 141)
    for x in (126, 322, 556, 752): o += doors(x, 56, 34, 126, '#e9ece9', edge='#70607068') + [R(g, x - 28, x - 1, 34, 78), R(g, x + 1, x + 28, 34, 78)]
    for x, w in ((164, 58), (232, 58), (356, 58), (464, 58), (588, 58), (656, 58)): o += pane(x, w, 86, 126)
    o += both(L, [P(GLASS, (16, 88), (30, 124), (42, 130), (58, 130), (54, 86)), P('#407f98a8', (26, 92), (38, 122), (46, 124), (36, 92)), *pane(64, 28, 86, 126), dots('#fff3c4', 5, (13, 62)), dots('#d83030', 3, (14, 74)), R('#1d2428', 40, 74, 136, 148), R('#f2a93b', 44, 62, 139, 145)])
    o += [RG('#b4bcc0', '#8a949a', 120, 380, 141, 151), RG('#b4bcc0', '#8a949a', 660, 760, 141, 151), *arm(560, 142)]
    return o + number(54, 54, 15, '#ffffff') + number(L - 90, 54, 15, '#ffffff')
def type8():
    L = 902; t, g = '#1aa184', '#8d9496'
    q = [(14, 26), (8, 40), (8, 76), (34, 138), (46, 146), (L - 46, 146), (L - 34, 138), (L - 8, 76), (L - 8, 40), (L - 14, 26)]
    o = [R('#20262b', 0, 30, 18, 27), R('#20262b', L - 30, L, 18, 27)] + truck(126, 38, 14) + truck(L / 2, 30, 14) + truck(L - 126, 38, 14)
    art = [R(t, 0, L, 16, 50), R('#e7ebea', 0, L, 50, 53), R('#50585c60', 0, L, 82, 84), P(t, (0, 20), (0, 84), (34, 84), (62, 50), (62, 20)), P(t, (L, 20), (L, 84), (L - 34, 84), (L - 62, 50), (L - 62, 20))]
    o += [G('#a3a9ab', g, 146, 26, *q), *clip(q, art + tone(q, 146, 26))] + bellows(372, 24, 145) + bellows(L - 372, 24, 145)
    for x, lo in ((140, 42), (308, 22), (L - 308, 22), (L - 140, 42)): o += doors(x, 60, lo, 128, '#787f82') + [S('#c8322e', 4, (x - 31, lo), (x - 31, 129)), S('#c8322e', 4, (x + 31, lo), (x + 31, 129))]
    for x, w in ((178, 92), (396, 110), (632, 92)): o += pane(x, w, 84, 128)
    o += both(L, [P(GLASS, (14, 84), (36, 134), (64, 138), (64, 84)), P('#407f98a8', (26, 90), (44, 132), (52, 132), (40, 90)), *pane(72, 30, 84, 128), dots('#fff3c4', 4.4, (14, 66), (24, 66)), dots('#d83030', 3, (16, 54)), R('#1d2428', 42, 80, 139, 149), R('#f2a93b', 46, 66, 141, 147)])
    o += [RG('#9aa2a5', '#767f83', 110, 330, 146, 160), RG('#9aa2a5', '#767f83', 570, 790, 146, 160), win(120, 326, 157, 14, 8, 8, '#5d666b'), win(580, 786, 157, 14, 8, 8, '#5d666b'), *arm(480, 146, 192)]
    return o + number(64, 58, 16, '#ffffff') + number(L - 104, 58, 16, '#ffffff')
def type9():
    L = 902; g = '#178a45'
    q = [(14, 26), (8, 42), (8, 80), (24, 132), (40, 146), (L - 40, 146), (L - 24, 132), (L - 8, 80), (L - 8, 42), (L - 14, 26)]
    o = [R('#20262b', 0, 30, 18, 27), R('#20262b', L - 30, L, 18, 27)] + truck(126, 38, 14) + truck(L / 2, 30, 14) + truck(L - 126, 38, 14)
    face = lambda a, b: P('#12181b', (a(0), 16), (a(0), 160), (a(62), 160), (a(56), 84), (a(40), 16))
    art = [R(g, 0, L, 80, 133), R('#ffffff', 0, L, 77, 80), R('#ffffff', 0, L, 133, 135), R('#59636a', 0, L, 16, 34), face(lambda v: v, 0), face(lambda v: L - v, 0), P(g, (0, 46), (0, 78), (36, 78), (30, 46)), P(g, (L, 46), (L, 78), (L - 36, 78), (L - 30, 46))]
    o += [G('#dfe3e5', '#a9b1b6', 146, 26, *q), *clip(q, art + tone(q, 146, 26))] + bellows(372, 24, 145) + bellows(L - 372, 24, 145)
    for x, lo in ((160, 42), (308, 22), (L - 308, 22), (L - 160, 42)): o += doors(x, 62, lo, 128, g)
    for x, w in ((200, 70), (396, 110), (632, 70)): o += pane(x, w, 86, 128)
    o += both(L, [P(GLASS, (13, 86), (28, 130), (42, 138), (58, 138), (54, 86)), P('#407f98a8', (24, 92), (38, 132), (46, 132), (36, 92)), *pane(74, 46, 86, 128), dots('#f4fbff', 4.4, (12, 40), (22, 40)), R('#1d2428', 42, 84, 138, 149), R('#ff9a2a', 46, 70, 141, 147)])
    o += [RG('#aab2b6', '#868f94', 110, 330, 146, 158), RG('#aab2b6', '#868f94', 570, 790, 146, 158), *arm(480, 146, 192)]
    return o + number(66, 58, 16, '#1c2428') + number(L - 106, 58, 16, '#1c2428')
def pcc():
    """A streetcar of 1945. Its doors are on the other side: it goes to the left, and they are on the right."""
    L = 567; o_, cream = '#e8792a', '#f3e7bf'
    q = [(26, 26), (10, 40), (6, 66), (12, 92), (34, 122), (50, 136, 84, 140), (L - 84, 140), (L - 44, 138, L - 26, 116), (L - 8, 88), (L - 6, 60), (L - 16, 34), (L - 30, 26)]
    art = [R(o_, 0, L, 16, 78), R('#8c3b12', 0, L, 78, 81), R('#c9ced0', 0, L, 122, 160), S('#8c3b12', 1.4, (0, 122), (L, 122)), P(o_, (0, 16), (0, 84), (40, 84), (70, 60), (70, 16)), R('#6b2c0e', 0, L, 26, 31)]
    o = truck(128, 38, 13) + truck(L - 140, 38, 13) + [G(cream, '#e4d6a6', 140, 26, *q), *clip(q, art + tone(q, 140, 26))]
    for x in range(108, 470, 46): o += pane(x, 36, 86, 117)
    o += [P(GLASS, (15, 88), (36, 118), (62, 118), (62, 88)), S(cream, 2.4, (40, 88), (44, 118)), *pane(70, 28, 86, 117), P(GLASS, (478, 86), (478, 117), (526, 117), (546, 92), (540, 86)), dots('#fff3c4', 6, (11, 60)), dots('#8d969c', 7.2, (11, 60)), dots('#fff3c4', 5.4, (11, 60)), dots('#c82020', 4, (L - 10, 62))]
    o += [RG('#dfe3e4', '#a5adb1', 120, 360, 139, 150), RG('#dfe3e4', '#a5adb1', 90, 180, 150, 156), R('#1d2428', 44, 78, 122, 132), R('#f0eee4', 47, 75, 124, 130), S('#353d42', 3, (330, 150), (520, 196)), S('#353d42', 2, (90, 82), (480, 82))]
    return o + number(L - 104, 54, 17, '#1c2024')

# ---------------------------------------------------------------- Denver
def rtd():
    """Denver's light rail: white, a blue, red and orange band below the windows, and a blue field at each cab. Two halves, four doors with steps."""
    L = 992; blue, red, orange_ = '#1f4c9c', '#d8402c', '#ee7a2e'
    q = [(20, 30), (12, 46), (10, 88), (20, 138), (30, 147), (L - 30, 147), (L - 20, 138), (L - 10, 88), (L - 12, 46), (L - 20, 30)]
    o = [R('#20262b', 0, 34, 20, 29), R('#20262b', L - 34, L, 20, 29)] + truck(150, 42, 15) + truck(L / 2, 42, 15) + truck(L - 150, 42, 15) + under(214, 420, 13, 34, parts=3) + under(572, 778, 13, 34, parts=3)
    art = [R(blue, 110, L - 110, 75, 82), R(red, 110, L - 110, 70, 75), R(orange_, 110, L - 110, 66, 70), R('#c9cdcc', 0, L, 26, 36), S('#40505860', 1, (0, 50), (L, 50))]
    o += [G('#fbfbf8', '#dcdfdc', 147, 30, *q), *clip(q, art + tone(q, 147, 30))] + bellows(L / 2, 32, 146)
    for x in (82, 334, 658, 910): o += doors(x, 58, 28, 134, '#f2f3f0', edge='#80707880')
    for x, w in ((120, 54), (184, 54), (248, 54), (374, 60), (558, 60), (690, 54), (754, 54), (818, 54)): o += pane(x, w, 86, 126)
    for a, b in ((441, 462), (530, 551)): o.append(P('#2a5cae' if a < 500 else orange_, (a, 66), (a + 10, 82), (b, 66)))
    o += both(L, [P(GLASS, (13, 88), (21, 132), (30, 136), (36, 136), (36, 86)), P('#407f98a8', (20, 92), (26, 128), (31, 128), (26, 92)), R(blue, 16, 52, 64, 82), dots('#fff3c4', 4, (17, 56)), dots('#e88a2a', 3, (17, 48)), R('#1d2428', 30, 50, 138, 145), R('#ff9a2a', 33, 47, 140, 143.5)])
    o += [RG('#e3e6e6', '#a9b1b5', 76, 300, 146, 157), RG('#e3e6e6', '#a9b1b5', 700, 916, 146, 157), R('#8d969b', 306, 372, 146, 162), R('#8d969b', 620, 690, 146, 162), win(312, 368, 159, 9, 5, 10, '#5d666b'), win(626, 686, 159, 9, 5, 10, '#5d666b'), *arm(440, 146, 192)]
    return o + number(54, 138, 11, '#20282e')
def emu():
    """Denver's commuter trains: bare steel, a blue band with a thin red line, doors at the thirds, a long box on the roof."""
    L = 1036; blue = '#2b4fa0'
    nose = [(14, 46), (10, 60), (10, 138)]
    art = [R(blue, 84, L, 84, 93), R('#c8402f', 84, L, 79, 81.5), *[S('#38485058', 1.2, (30, u), (L, u)) for u in (52, 57, 62, 67, 72, 136, 141)]]
    o = frame(L, STEEL, 158, art, lo=46, t=150, shape=18, nose=nose, r=17)
    for x in (300, 736): o += doors(x, 62, 50, 138, '#b4bbbf') + [R(blue, x - 31, x - 1, 84, 93), R(blue, x + 1, x + 31, 84, 93)]
    for x, w in ((56, 24), (100, 46), (156, 46), (212, 46), (350, 62), (432, 62), (514, 62), (596, 62), (790, 58), (866, 58), (942, 46)): o += pane(x, w, 97, 131)
    o += [P(GLASS, (11, 98), (11, 134), (26, 134), (26, 98)), dots('#fff3c4', 4, (13, 74)), dots('#e03030', 3, (13, 148)), R('#1d2428', 30, 50, 141, 149), R('#ff9a2a', 33, 47, 143, 147), dots('#dfe5e8', 5, (34, 164), (46, 164))]
    o += [RG('#c8ced1', '#8b959a', 130, 700, 157, 172), win(150, 690, 169, 36, 28, 8, '#6d777c'), *arm(880, 158, 196)]
    return o + number(58, 144, 12, '#20282e')

# ---------------------------------------------------------------- Pittsburgh
def prt(base, roof, checks, band='#8a9196', line='#2b3135'):
    """Both kinds of Pittsburgh's cars: two halves, three wide doors and a narrow one at the street by the cab. Measured from the builder's drawing."""
    L = 1030
    q = [(22, 30), (18, 40), (20, 70), (28, 126), (36, 137), (L - 36, 137), (L - 28, 126), (L - 20, 70), (L - 18, 40), (L - 22, 30)]
    o = [R('#20262b', 0, 36, 16, 25), R('#20262b', L - 36, L, 16, 25)] + truck(160, 42, 14) + truck(519, 42, 14) + truck(880, 42, 14) + under(226, 450, 12, 34, parts=3) + under(586, 814, 12, 34, parts=3)
    art = [R(band, 0, L, 121, 140), R(line, 0, L, 36, 39), S('#40485058', 1, (0, 120.5), (L, 120.5))]
    for k, (hi, a) in enumerate(((66, 'c0'), (61, 'd0'), (56, 'b0'), (51, 'a0'), (46, '70'))) if checks else ():
        for lo, up in ((168, 500), (540, 615), (690, 876)): art.append(win(lo + 5 * (k % 2), up, hi, 10, 5, 4.6, '#' + a + checks))
    o += [G(*base, 137, 30, *q), *clip(q, art + tone(q, 137, 30))] + bellows(519, 30, 136)
    for x, w in ((128, 64), (650, 62), (911, 62)): o += doors(x, w, 40, 120, base[0], edge='#90303840')
    o += doors(970, 26, 24, 118, base[0], edge='#90303840')
    for x, w in ((169, 54), (232, 54), (295, 54), (358, 54), (421, 54), (554, 54), (689, 54), (752, 54), (815, 54)): o += pane(x, w, 75, 117)
    o += [P(GLASS, (21, 76), (28, 122), (34, 122), (34, 74)), *pane(42, 42, 75, 117), P(GLASS, (L - 21, 76), (L - 28, 122), (L - 34, 122), (L - 34, 74)), dots('#fff3c4', 4, (22, 50)), dots('#d83030', 3, (L - 22, 50), (22, 60)), R('#1d2428', 30, 50, 126, 134), R('#ff9a2a', 33, 47, 128, 132), R('#7b5f45', 44, 84, 20, 31)]
    return o + [RG(*roof, 150, 480, 136, 148), RG(*roof, 660, 880, 136, 148), *arm(566, 137, 186)]
def sd400(): return prt(('#e6e9e7', '#c2c8c6'), ('#eef0ef', '#a5adb0'), '7d868b', '#7c848a') + number(40, 58, 14, '#20282e')
def caf(): return prt(('#f3f5f3', '#d2d7d5'), ('#f6f7f6', '#b4bbbd'), '9aa2a6', '#e4e7e5') + number(40, 58, 14, '#20282e')
def newer():
    """The paint of 2026, seen on 4312: slate blue with yellow arcs that touch."""
    o = prt(('#44707f', '#335866'), ('#517c8a', '#35545f'), '', '#3d6674', '#1d2a30'); y = '#f6b61c'
    bow = lambda x, k: [(x + k * 22 * (1 - ((u - 78) / 42) ** 2), u) for u in range(38, 136, 8)]
    lines_ = [S(y, 6, *bow(x, k)) for x, k in ((108, -1), (196, 1), (250, -1), (316, 1), (370, -1), (436, 1), (600, -1), (696, 1), (750, -1), (822, 1))]
    return o + lines_ + number(212, 124, 13, '#ffffff')

# ---------------------------------------------------------------- what is behind them
def bed(ground='#2a2c2c'):
    """What goes by right under the train: slab, sleepers, the running rail and the covered third rail behind it."""
    return [land.R(ground, 0, 1000, -30, 10), land.R('#3a3c3b', 0, 1000, -15, -3), land.win(0, 1000, -4, 20, 11, 5, '#4d4740'), land.R('#8a9197', 0, 1000, -3, 0), land.R('#c9d0d4', 0, 1000, -1, 0), land.R('#7c6d3c', 0, 1000, 9, 12), land.win(10, 1000, 9, 100, 5, 9, '#5d5230')]
def lamp(x, u):
    """A caged lamp and the light it throws on the wall. Flat rings: the app has no soft edges."""
    o = [['p', land.d([(x - w, u), (x - w, u + h, x, u + h), (x + w, u + h, x + w, u), (x + w, u - h * 1.7, x, u - h * 1.7), (x - w, u - h * 1.7, x - w, u)]), c] for w, h, c in ((92, 40, '#0effe2a0'), (66, 30, '#16ffe2a0'), (42, 21, '#22ffe6b0'), (22, 12, '#40ffedc0'))]
    return o + [land.R('#3b3f40', x - 15, x + 15, u + 3, u + 7), land.R('#fff6d8', x - 12, x + 12, u - 3, u + 3)]
def tunnel():
    """A tube seen from inside: brightest where its wall is straight ahead, dark where it bends over the train and down to the track."""
    wall = [land.G('#0a0c0e', '#33393b', 300, 205, *land.box(0, 1000, 205, 300)), land.G('#33393b', '#4a5152', 205, 130, *land.box(0, 1000, 130, 206)), land.G('#4a5152', '#1d2123', 130, 0, *land.box(0, 1000, -30, 131))]
    # Rings of cast iron, each of plates with a rim. They get lower toward the top and the bottom: that is what makes it round.
    rows = ((297, 288, '#14181a'), (283, 265, '#20262a'), (259, 231, '#2f3639'), (224, 184, '#434b4d'), (176, 122, '#565f60'), (114, 72, '#4a5253'), (65, 34, '#363d3f'))
    plates = [s for hi, lo, c in rows for s in (land.win(9, 1000, hi + 1, 125, 110, hi - lo + 2, '#50090b0c'), land.win(11, 1000, hi, 125, 106, hi - lo, c), land.win(16, 1000, hi - 1, 125, 96, 1.6, '#22ffffff'))]
    bolts = [land.win(a, 1000, u, 125, 3, 3, '#80101416') for u in (229.5, 181.5, 119.5) for a in (3, 40, 84)]
    pipes = [land.S(c, w, [(0, u), (1000, u)]) for c, w, u in (('#1c2022', 7, 158), ('#6d7476', 1.4, 160.6), ('#23282a', 4, 148), ('#4a2f2a', 5, 140), ('#8a5a50', 1, 142), ('#1c2022', 3, 133))] + [land.win(56, 1000, 164, 125, 6, 36, '#31383a')]
    far = wall + plates + bolts + pipes + land.each(lambda x: lamp(x, 196), 125, 375, 625, 875, room=130)
    far += [land.R('#1e5fb0', 498, 508, 108, 122), land.R('#9fd0ff', 500, 506, 116, 121), land.R('#e8e9e4', 740, 764, 106, 118), land.R('#1f2426', 745, 759, 110, 114)]                     # An emergency telephone under its blue light, and a marker.
    near = [land.R('#3c4142', 0, 1000, 10, 26), land.R('#70797a', 0, 1000, 25, 28), land.S('#b9a23a', 2, [(0, 27), (1000, 27)]), land.win(0, 1000, 62, 62.5, 2.4, 36, '#8b9496'), land.S('#9aa3a5', 2.4, [(0, 62), (1000, 62)]), land.S('#7c8587', 1.6, [(0, 46), (1000, 46)])]
    return far, near + bed()
def station():
    """White tiles, a band in the line's color with the name in it, and a vault with a row of lights."""
    far = [land.G('#1b1f21', '#4d5254', 300, 246, *land.box(0, 1000, 246, 300)), land.R('#2c3133', 0, 1000, 240, 248), land.R('#fdfbee', 0, 1000, 262, 267), land.R('#30fff8dc', 0, 1000, 254, 275), land.win(0, 1000, 268, 250, 6, 8, '#2c3133')]
    far += [land.G('#e9ebe6', '#c4c8c4', 240, 24, *land.box(0, 1000, 20, 240)), *[land.win(a, 1000 + 16, u, 32, 1, 13, '#38687070') for a, us in ((0, range(226, 30, -28)), (16, range(212, 30, -28))) for u in us], land.S('#38687070', 1, *[[(0, u), (1000, u)] for u in range(44, 240, 14)])]
    far += [land.R('#LINE', 0, 1000, 176, 214), land.R('#ffffff', 0, 1000, 173, 176), land.R('#ffffff', 0, 1000, 214, 217), land.R('#LINE', 0, 1000, 222, 227)]
    def poster(x, a, b, c): return [land.R('#3a4144', x - 27, x + 27, 92, 160), land.R(a, x - 24, x + 24, 95, 157), land.R(b, x - 24, x + 24, 95, 118), land.P(c, (x - 20, 104), (x - 6, 140), (x + 4, 122), (x + 12, 134), (x + 22, 104))]
    far += poster(80, '#f0c64a', '#c8472c', '#2c3f58') + poster(440, '#8fc4d8', '#24506e', '#f2f2ea') + poster(580, '#e6dfd0', '#54754a', '#c8472c') + poster(930, '#d8d0e6', '#4a3c70', '#f0c64a')
    def person(x, coat, legs, tall=1.0):
        u, k = 24, 40 * tall / 1.0
        return [land.P(legs, (x - 6, u), (x - 6, u + k * .85), (x + 6, u + k * .85), (x + 6, u), (x + 1, u), (x, u + k * .6), (x - 1, u)), land.P(coat, (x - 9, u + k * .75), (x - 8, u + k * 1.45, x - 3, u + k * 1.5), (x + 3, u + k * 1.5), (x + 8, u + k * 1.45, x + 9, u + k * .75)), land.spots('#d8a888', 5, (x, u + k * 1.68)), land.S('#3a2a22', 3, [(x - 4, u + k * 1.77), (x, u + k * 1.85), (x + 4, u + k * 1.77)])]
    near = [land.G('#8d9089', '#b2b4ac', 24, 8, *land.box(0, 1000, 10, 24)), land.R('#e3b92e', 0, 1000, 20, 26), land.win(3, 1000, 25, 8, 3, 3, '#b8901c'), land.R('#4a4d4b', 0, 1000, 8, 20)]
    for x, coat, legs, k in ((300, '#3d5a80', '#23282e', 1), (322, '#a83a3a', '#2e3540', .94), (700, '#4d6b4a', '#2b2b33', 1.03), (792, '#6a5476', '#20252a', .97)): near += person(x, coat, legs, k)
    near += land.each(lambda x: [land.R('#LINE', x - 11, x + 11, 22, 246), land.R('#30ffffff', x - 11, x - 6, 22, 246), land.R('#38000000', x + 5, x + 11, 22, 246), land.R('#3a4042', x - 16, x + 16, 238, 250)], 0, 500, room=40)
    return far, near + bed()
def outside():
    """Woods beside the line, for the one that never goes below ground."""
    far, near = land.L['w'][1]()
    return far, near

def wire(c='#4a555b', *xs):
    """Masts with an arm each, and the wire the trains take their current from."""
    return [land.R(c, x - 3, x + 3, 0, 262) for x in xs] + [land.S(c, 3, *[[(x, 236), (x - 46, 226)] for x in xs]), land.S('#70303a40', 1.4, [(0, 222), (1000, 222)], [(0, 250), (1000, 250)])]
def block(x, w, h, c, lit='#50f6e3ae', base=0):
    """A plain building with rows of windows."""
    return [land.R(c, x, x + w, base, h), land.R('#20000000', x + w * .72, x + w, base, h)] + [land.win(x + 7, x + w - 5, u, 13, 7, 6, lit) for u in range(int(h) - 8, max(base, 120), -14)]
def prairie():
    """Denver: the Front Range with snow on it, far behind low buildings and cottonwoods."""
    def peak(x, h, w): return [land.P('#93a6ba', (x - w, 150), (x - w * .45, h - 24), (x - w * .3, h - 20), (x, h), (x + w * .36, h - 19), (x + w * .5, h - 24), (x + w, 150)), land.P('#7c91a8', (x, h), (x + w * .1, h - 16), (x - w * .02, h - 34), (x + w * .2, 150), (x + w, 150), (x + w * .5, h - 24), (x + w * .36, h - 19)),
                                land.P('#f1f5f8', (x - w * .26, h - 17), (x, h), (x + w * .3, h - 16), (x + w * .2, h - 19), (x + w * .1, h - 14), (x, h - 22), (x - w * .12, h - 14))]
    far = [land.hills('#a3b4c4', 206, (10, 3, .1), (5, 7, .3))]
    for x, h, w in ((80, 236, 150), (250, 222, 120), (420, 242, 160), (600, 226, 130), (780, 238, 150), (930, 220, 120)): far += land.each(lambda z: peak(z, h, w), x, room=170)
    far += [land.hills('#7d8f92', 186, (9, 3, .5), (5, 7, .2)), land.hills('#94987a', 166, (4, 2, .3), (2, 6, .1), shade='#a8a684')]
    far += block(640, 26, 214, '#7c8b99') + block(670, 30, 236, '#8b98a3') + block(704, 24, 204, '#75838f') + block(732, 34, 222, '#93a0a9') + block(770, 24, 196, '#7c8b99')
    near = [s for x, w, h, c in ((60, 150, 176, '#b58a66'), (420, 190, 168, '#c9c0ae'), (760, 120, 180, '#9a5a48')) for s in block(x, w, h, c, '#60303c46')]
    near += [land.trees('#6d8050', (255, 150, 24), (300, 152, 20), (655, 150, 26), (930, 150, 22)), land.R('#8f8a6a', 0, 1000, 0, 40), land.win(0, 1000, 64, 40, 3, 50, '#808a8f'), land.S('#808a8f', 2, [(0, 62), (1000, 62)])]
    return far, near + wire('#56616a', 230, 730) + land.track('#a39a78')
def steep():
    """Pittsburgh: wooded slopes with houses one above the other."""
    far = [land.hills('#7f947f', 224, (18, 1, .2), (9, 3, .6), shade='#8fa38a'), land.treeline('#64805f', 196, ((12, 2, .4), (6, 5, .1)), 20, 18)]
    def house(x, u, c, top, w=30): return [land.R(c, x - w / 2, x + w / 2, u - 50, u + 22), land.P(top, (x - w / 2 - 4, u + 21), (x, u + 40), (x + w / 2 + 4, u + 21)), land.win(x - w / 2 + 5, x + w / 2 - 3, u + 14, 13, 7, 10, '#f0e6b8')]
    for x, u, c, top in ((70, 196, '#a4553f', '#4b4643'), (112, 190, '#d8cfbc', '#6b4a3f'), (156, 184, '#8c4636', '#3f4448'), (330, 182, '#c7b48e', '#54463e'), (374, 188, '#9a4d3b', '#45484b'), (560, 194, '#dcd6c8', '#59504b'), (604, 198, '#a65a42', '#3f4448'), (648, 194, '#b9a27c', '#5b443a'), (850, 180, '#8c4636', '#4b4643'), (894, 184, '#d2c8b2', '#3f4448')): far += house(x, u, c, top)
    far.append(land.treeline('#4d6b46', 156, ((8, 2, .7), (5, 3, .3)), 26, 22))
    near = [land.R('#7d7a70', 0, 1000, 0, 70), land.win(0, 1000, 70, 50, 1.4, 70, '#605d55'), land.S('#a8a498', 4, [(0, 71), (1000, 71)])]
    near += block(440, 120, 184, '#8a4a39', '#70e8dcae')
    return far, near + wire('#5b4a3e', 250, 750) + land.track('#77725f')
def stop(behind):
    """The same place at a station: a platform with a roof, and a board in the line's color with the name on it."""
    def made():
        far, near = behind()
        far = far + [s for x in (250, 750) for s in (land.R('#3c464c', x - 92, x - 87, 30, 186), land.R('#3c464c', x + 87, x + 92, 30, 186), land.R('#LINE', x - 118, x + 118, 180, 212), land.R('#ffffff', x - 118, x + 118, 178, 180.5), land.R('#ffffff', x - 118, x + 118, 211.5, 214))]
        deck = [land.R('#b3b0a6', 0, 1000, 10, 40), land.R('#e3b92e', 0, 1000, 36, 41), land.R('#8c8a82', 0, 1000, 8, 14)]
        roof = [s for x in (0, 500, 1000) for s in (land.P('#4f5c63', (x - 74, 236), (x - 60, 250), (x + 60, 250), (x + 74, 236)), land.R('#3f4a50', x - 4, x + 4, 40, 238), land.R('#3f4a50', x - 46, x - 42, 40, 238), land.R('#3f4a50', x + 42, x + 46, 40, 238))]
        return far, deck + roof + land.track('#9a968a')
    return made

# ---------------------------------------------------------------- what there is
V = {  # name: length in units, what the card says of it, side
 'red1': (847, 'Built by Pullman, 1969 to 1970', red1),
 'red2': (847, 'Built by UTDC, 1987 to 1989', red2),
 'red3': (847, 'Built by Bombardier, 1993 to 1994', red3),
 'red4': (851, 'Built by CRRC, since 2019', red4),
 'orange': (793, 'Built by CRRC, since 2018', orange),
 'blue': (595, 'Built by Siemens, 2007 to 2009', blue),
 'type7': (878, 'Type 7, built by Kinki Sharyo', type7),
 'type8': (902, 'Type 8, built by Breda', type8),
 'type9': (902, 'Type 9, built by CAF', type9),
 'pcc': (567, 'PCC streetcar, built by Pullman, 1945 to 1946', pcc),
 'rtd': (992, 'SD-160, built by Siemens, since 2006', rtd),
 'emu': (1036, 'Silverliner V, built by Hyundai Rotem, since 2016', emu),
 'sd400': (1030, 'SD-400, built by Siemens, 1985 to 1987', sd400),
 'caf': (1030, 'Built by CAF, 2003 to 2004', caf),
 'cafnew': (1030, 'Built by CAF, 2003 to 2004', newer),
}
TURNS = ('red1', 'red2', 'red3', 'red4', 'orange', 'blue', 'emu')                # Married pairs: each car has one cab, and every second one looks back.
FLEETS = [  # line, from, to, kind
 ('Red', 1500, 1699, 'red1'), ('Red', 1700, 1799, 'red2'), ('Red', 1800, 1899, 'red3'), ('Red', 1900, 2199, 'red4'),
 ('Orange', 1400, 1599, 'orange'), ('Blue', 700, 799, 'blue'),
 ('Green', 3600, 3799, 'type7'), ('Green', 3800, 3899, 'type8'), ('Green', 3900, 3999, 'type9'), ('Mattapan', 3000, 3299, 'pcc'),
 ('pit:', 4312, 4312, 'cafnew'), ('pit:', 4201, 4255, 'sd400'), ('pit:', 4301, 4328, 'caf'),
]
USUAL = [  # line, how many, kind, behind it under way and while it stands, and the same where its next station is below ground. Counted on January 1, 2027, see metros.md.
 ('Red', 6, 'red3', 't', 's'), ('Orange', 6, 'orange', 't', 's'), ('Blue', 6, 'blue', 't', 's'), ('Green', 2, 'type7', 't', 's'), ('Mattapan', 1, 'pcc', 'o', 'o'),
 ('den:10', 2, 'rtd', 'd', 'e'), ('den:', 2, 'emu', 'd', 'e'), ('pit:', 1, 'sd400', 'h', 'i', 't', 's'),
]
BACK = {'t': ('tunnel', .8, tunnel, '', 0), 's': ('station', .9, station, '250,195,420;750,195,420', 0), 'o': ('woods', .08, outside, '', 1),
 'd': ('Denver, the mountains far behind', .1, prairie, '', 1), 'e': ('a station in Denver', .1, stop(prairie), '250,196,220;750,196,220', 1),
 'h': ('Pittsburgh, houses on a slope', .2, steep, '', 1), 'i': ('a station in Pittsburgh', .2, stop(steep), '250,196,220;750,196,220', 1)}  # signs: middle, heights up, widest

def lines():
    pack = lambda steps: json.dumps(flat(steps), separators=(',', ':'))
    o = []
    for name, (L, label, f) in V.items():
        side = f()
        o.append('mV\t%s\t%s\t%s\t%s' % (name, round(L / 40, 2), label, pack(side)))
        if name in TURNS: o.append('mV\t%s.r\t%s\t%s\t%s' % (name, round(L / 40, 2), label, pack(back(L, side))))
    o += ['mF\t%s\t%d\t%d\t%s\t%d' % (*f, f[3] in TURNS) for f in FLEETS]
    o += ['mD\t%s\t%d\t%s\t%d\t%s' % (r, many, k, k in TURNS, '\t'.join(behind)) for r, many, k, *behind in USUAL]
    for k, (label, share, f, signs, sky) in BACK.items():
        far, near = f()
        o.append('mB\t%s\t%s\t%s\t%s\t%s\t%s\t%d' % (k, label, share, pack(far), pack(near), signs, sky))
    assert all(l.isascii() for l in o)
    assert all(f[3] in V for f in FLEETS) and all(u[2] in V and all(b in BACK for b in u[3:]) for u in USUAL)
    return o

if __name__ == '__main__':
    for l in lines(): print(len(l), l[:70].replace('\t', ' | '))
