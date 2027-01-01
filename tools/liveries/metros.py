"""Subway cars and streetcars from the side, and the tunnels and stations behind them. Makes assets/metros.txt: python tools/liveries/metros.py

How to add a car, a paint or a whole city: docs/drawings/metros.md. Tab separated, one thing a line, ASCII only:

  V  name  metres  who built it and when  [side]           one car in its paint. Its front is on the left; name.r is the same one looking back
  F  line  from  to  name  turn                            cars with these numbers are of that kind. turn: every second one looks back
  D  line  many  name  turn  under way  standing           what it usually runs, for trains whose cars nobody names. Then the two backgrounds
  B  letter  what it is  share  [far]  [near]  signs       a background. share: how fast the far part goes by, near is 1. signs: x,y,width of places for the station's name, or nothing

line is what the id of a route begins with: Green for Green-B to Green-E. The first F that fits wins.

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
}
TURNS = ('red1', 'red2', 'red3', 'red4', 'orange', 'blue')                # Married pairs: each car has one cab, and every second one looks back.
FLEETS = [  # line, from, to, kind
 ('Red', 1500, 1699, 'red1'), ('Red', 1700, 1799, 'red2'), ('Red', 1800, 1899, 'red3'), ('Red', 1900, 2199, 'red4'),
 ('Orange', 1400, 1599, 'orange'), ('Blue', 700, 799, 'blue'),
 ('Green', 3600, 3799, 'type7'), ('Green', 3800, 3899, 'type8'), ('Green', 3900, 3999, 'type9'), ('Mattapan', 3000, 3299, 'pcc'),
]
USUAL = [  # line, how many, kind, behind it under way and while it stands. Counted on January 1, 2027, see metros.md.
 ('Red', 6, 'red3', 't', 's'), ('Orange', 6, 'orange', 't', 's'), ('Blue', 6, 'blue', 't', 's'), ('Green', 2, 'type7', 't', 's'), ('Mattapan', 1, 'pcc', 'o', 'o'),
]
BACK = {'t': ('tunnel', .8, tunnel, ''), 's': ('station', .9, station, '250,195,420;750,195,420'), 'o': ('woods', .08, outside, '')}  # signs: middle, heights up, widest

def lines():
    pack = lambda steps: json.dumps(flat(steps), separators=(',', ':'))
    o = ['# Subway cars and what is behind them. Made by tools/liveries/metros.py']
    for name, (L, label, f) in V.items():
        side = f()
        o.append('V\t%s\t%s\t%s\t%s' % (name, round(L / 40, 2), label, pack(side)))
        if name in TURNS: o.append('V\t%s.r\t%s\t%s\t%s' % (name, round(L / 40, 2), label, pack(back(L, side))))
    o += ['F\t%s\t%d\t%d\t%s\t%d' % (*f, f[3] in TURNS) for f in FLEETS]
    o += ['D\t%s\t%d\t%s\t%d\t%s\t%s' % (r, many, k, k in TURNS, way, still) for r, many, k, way, still in USUAL]
    for k, (label, share, f, signs) in BACK.items():
        far, near = f()
        o.append('B\t%s\t%s\t%s\t%s\t%s\t%s' % (k, label, share, pack(far), pack(near), signs))
    assert all(l.isascii() for l in o)
    assert all(f[3] in V for f in FLEETS) and all(u[2] in V and u[3] in BACK and u[4] in BACK for u in USUAL)
    return o

if __name__ == '__main__':
    out = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', 'assets', 'metros.txt')
    with open(out, 'w', encoding='ascii', newline='\n') as f: f.write('\n'.join(lines()) + '\n')
    for l in lines(): print(len(l), l[:70].replace('\t', ' | '))
