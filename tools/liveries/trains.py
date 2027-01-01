"""Trains from the side and from above, and which train usually runs where. Lines X and Y of the livery file; apps before the trains skip them.

  X name, length in meters, what the card calls it, [side], [above]       one vehicle in its paint. Tab separated, like the lines W of ships.
  Y railroad, route, numbers, vehicles, what the card says, colors        what a train USUALLY consists of. The live data doesn't name it, so the card says "usually".

Scale: 40 units to the meter for every vehicle, front to the LEFT, x from 0 to its length over the couplers. So vehicles set one after the other by
their length fit together: each draws its own half of the gap. Side: heights up from the top of the rail. Above: the middle line is 0. The steps are
those of ships.py. A vehicle that looks the other way (the rear power car, a cab car at the end) is a line of its own, `back()` turns it round and keeps its
lettering readable.
Y: railroad and route are spelled as Amtraker does (provider, routeName), * is any. Numbers: * or 40,41,91-98. The first line that fits wins, so
special ones go first. Vehicles front to back, amcoach*4 is four of them. Colors of the small marker: nose,body,stripe. ASCII only.
Everything was drawn from photos on Wikimedia Commons of 2024 to 2026, which were only looked at; lengths and heights are published figures.
"""
import json, re
from ships import P, B, S, F, G, H, R, RG, win, circle, fit, measure, n, SKY

M = 40
DARK, GLASS, STEEL, UNDER = '#1b2127', '#26323c', '#c6ccd0', '#3a4147'
NAVY7, BLUE7, RED7, GREEN7, SKY7 = '#1d2a4d', '#2b5a9a', '#d8323c', '#2f9a62', '#4f9fd6'
BLUE5, SILVER5 = '#1f5a92', '#d5d9db'

# ---------------------------------------------------------------- pieces
RIM = '#a9b8c1'
def dots(c, r, *at):
    """Round spots in one step: lines of no length with round ends. A circle as a path would be ten times as long."""
    return ['s', ' '.join('M%s %s L%s %s' % (n(x), n(SKY - u), n(x + .1), n(SKY - u)) for x, u in at), c, round(2 * r, 1)]
def panes(x0, x1, up, step, w, h, c='#31424e'):
    """Windows in a pale frame, so that they show on dark paint too."""
    return [win(x0 - 1.3, x1 + 1.3, up + 1.3, step, w + 2.6, h + 2.6, RIM), win(x0, x1, up, step, w, h, c)]
def logo(x, w, steps): return ['@', x, w, steps]                       # Stays the right way round in back(). steps(x) draws it from x on.
def arrow(x, up, k, c):
    """Amtrak's mark: three blades that meet at the top right. About 48 by 30 times k."""
    def at(x):
        p = lambda a, b, *q: (x + (a + 24) * k, up + b * k) + tuple(x + (v + 24) * k if i % 2 == 0 else up + v * k for i, v in enumerate(q))
        return [P(c, p(-24, 8), p(-2, 17, 24, 15), p(0, 11, -14, 1)), P(c, p(-11, -1), p(4, 9, 24, 13), p(7, 5, -3, -8)), P(c, p(0, -10), p(9, 3, 24, 11), p(14, 0, 9, -15))]
    return logo(x, 48 * k, at)
def amtrak(x, up, k, c='#ffffff'): return [arrow(x, up, k, c), fit(x - 1, up + 20 * k, 15 * k, 52 * k, c, 'AMTRAK')]
def via(x, up, k, c='#f2b61c', leaf=True):
    """The letters of VIA Rail, whose A has no bar, and the leaf."""
    def at(x):
        p = lambda a, b: (x + a * k, up + b * k)
        o = [P(c, p(0, 20), p(6, 20), p(10, 6), p(15, 20), p(21, 20), p(13, 0), p(7, 0)), P(c, p(23, 0), p(23, 20), p(28.5, 20), p(28.5, 0)), P(c, p(30, 0), p(38, 20), p(44, 20), p(52, 0), p(46, 0), p(41, 14), p(36, 0))]
        return o + ([P('#d8232f', p(60, 20), p(62, 15), p(66, 16), p(65, 10), p(69, 8), p(63, 4), p(60.7, 5), p(60.7, 0), p(59.3, 0), p(59.3, 5), p(57, 4), p(51, 8), p(55, 10), p(54, 16), p(58, 15))] if leaf else [])
    return logo(x, (69 if leaf else 52) * k, at)
def LEAF(x, up, k, c='#d8232f'): p = lambda a, b: (x + a * k, up + b * k); return P(c, *[p(a, b) for a, b in ((0, 20), (2, 15), (6, 16), (5, 10), (9, 8), (3, 4), (.7, 5), (.7, 0), (-.7, 0), (-.7, 5), (-3, 4), (-9, 8), (-5, 10), (-6, 16), (-2, 15))])
def truck(x, base=52, r=18, c=UNDER, axles=2):
    """Wheels and their frame, x is the middle."""
    at = [x + (i - (axles - 1) / 2) * 2 * base / (axles - 1) for i in range(axles)]
    w = [(a, r) for a in at]
    return [dots(c, r, *w), dots('#8d969c', r * .52, *w), dots('#50595f', r * .2, *w)] + [P('#2b3136', (x - base - 20, 20), (x - base - 16, 30), (x - 22, 34), (x + 22, 34), (x + base + 16, 30), (x + base + 20, 20), (x + 26, 15), (x - 26, 15)), R('#59636a', x - 14, x + 14, 17, 27)]
def joint(L, top=140, lo=34, left=True, right=True):
    """What is in the gaps between vehicles."""
    return [R('#20262b', a, b, lo, top) for a, b, on in ((0, 14, left), (L - 14, L, right)) if on] + [R('#20262b', 0, 30, 24, 32), R('#20262b', L - 30, L, 24, 32)]
def under(x0, x1, lo=14, hi=42, c='#30373c', parts=5):
    w = (x1 - x0) / parts
    return [RG('#4a5359', c, x0, x1, hi - 10, hi)] + [RG('#5b656b', '#2a3035', x0 + i * w + 4, x0 + (i + 1) * w - 4, lo + (i * 7 % 3) * 4, hi - 4) for i in range(parts)]
def flutes(x0, x1, lo, hi, step=5, c='#40566270'): return [S(c, 1, (x0, lo + i * step), (x1, lo + i * step)) for i in range(int((hi - lo) / step) + 1)]
def door(x, lo, hi, w=30, c='#dfe3e5', glass=True):
    if len(c) == 9: return [S('#70101820', 1.4, (x, lo), (x, hi), (x + w, hi), (x + w, lo))]        # Painted over like the side it is in.
    return [R('#55202a33', x - 1.5, x + w + 1.5, lo, hi + 1.5), R(c, x, x + w, lo, hi)] + ([R(GLASS, x + w * .24, x + w * .76, hi - 42, hi - 12)] if glass else [])
def grille(x0, x1, lo, hi, step=6, c='#39434b'): return [R(c, x0, x1, lo, hi), win(x0 + 2, x1 - 1, hi - 2, step, 1.4, hi - lo - 4, '#6b767e')]
def clip(q, steps): from ships import path; return [['clip', path(q)], *steps, ['unclip']]
def tone(q, hi, lo): return [G('#40ffffff', '#00ffffff', hi, hi - 26, *q), G('#00101820', '#50101820', lo + 46, lo, *q)]     # Light from above, shade below.
def stripe(c, x0, x1, lo, hi, lean): return P(c, (x0, lo), (x0 + lean, hi), (x1 + lean, hi), (x1, lo))

# ---------------------------------------------------------------- locomotives
def charger(L, base, art, roof='#b9c0c5', glass='#1a232b', mark='#ffffff', xframe='#39434b', plow='#a9b1b6', cab=False, windows=()):
    """Siemens Charger, or with cab=True the cab car of the same family. art: the paint, clipped to the body."""
    q = [(18, 40), (12, 60), (13, 88), (21, 104), (60, 160), (70, 172, 104, 174), (L - 14, 168), (L - 14, 40)] if not cab else [(18, 40), (12, 60), (13, 88), (21, 104), (60, 160), (72, 172, 110, 172), (L - 14, 172), (L - 14, 40)]
    o = joint(L, 150, left=False) + truck(168) + truck(L - (168 if not cab else 150)) + under(262, L - 262, 12, 42, parts=4 if not cab else 7)
    o += [G(base, base, 174, 40, *q), *clip(q, art + tone(q, 174, 40))]
    # Windshield, lights, coupler and plow.
    o += [P(glass, (23, 107), (59, 159), (72, 161), (62, 120), (42, 106)), P('#507f98a8', (34, 115), (60, 154), (66, 155), (54, 120)), P('#e9f2f5', (15, 84), (30, 94), (38, 92), (24, 82)), P('#fff3c4', (17, 85.5), (27, 91.5), (31, 91), (23, 84)), R('#c5242e', 10, 15, 60, 68)]
    o += [P(plow, (16, 40), (4, 10), (40, 10), (62, 40)), R('#20262b', 0, 20, 30, 40)]
    if cab: return o + [P(GLASS, (106, 118), (118, 150), (140, 150), (140, 118))], q
    o += [P(GLASS, (102, 116), (112, 148), (134, 148), (134, 116)), *door(146, 44, 156, 30, '#22ffffff', False), R(GLASS, 153, 169, 112, 144), S('#dfe5e8', 1.6, (142, 44), (142, 140)), S('#dfe5e8', 1.6, (180, 44), (180, 140))]
    o += [*grille(214, 234, 124, 158), R(xframe, 594, 660, 76, 154), S('#9aa4ab', 4, (597, 79), (657, 151)), S('#9aa4ab', 4, (597, 151), (657, 79)), *grille(680, 704, 118, 152)]
    o += [RG(roof, '#8d979e', 140, L - 20, 166, 174), win(300, L - 40, 177, 46, 34, 5, '#59646b')]
    return o, q
def nosepaint(c, edge, wide=64, low=100, top=150):
    """The band up the corner of the cab, beside the windshield."""
    return [P(edge, (0, low - 7), (28, low - 7), (66, low + 8), (top + 14, 180), (30, 180), (0, 120)), P(c, (0, low), (26, low), (60, low + 14), (top, 180), (30, 180), (0, 120))]
def alc42():
    L = 872
    art = [R(BLUE7, 470, L, 40, 180), stripe('#ffffff', 452, 470, 40, 180, 84), P(NAVY7, (440, 40), (524, 180), (400, 180), (400, 40)), *nosepaint(RED7, '#ffffff'), R('#ffffff', 0, L, 49, 52), R(RED7, 0, L, 43, 49)]
    o, q = charger(L, NAVY7, art)
    return o + amtrak(252, 92, 1.25) + [text(738, 92, 24, '#ffffff', '340'), *flag(200, 100)]
def text(x, up, size, c, s): return fit(x, up, size, 999, c, s)
def flag(x, up): return [R('#ffffff', x, x + 15, up, up + 9), win(x, x + 15, up + 9, 20, 15, 1.4, '#c8323c'), win(x, x + 15, up + 5.6, 20, 15, 1.4, '#c8323c'), win(x, x + 15, up + 2, 20, 15, 1.4, '#c8323c'), R('#2b3f78', x, x + 6, up + 4, up + 9)]
def alc42e():
    L, g = 872, '#1d4f4b'
    art = [P('#ece8e0', (330, 66), (420, 76, 470, 180), (L, 180), (L, 66)), R(g, 760, L, 120, 180), R(g, 0, L, 52, 66), R('#7a4630', 0, L, 43, 52), R('#ffffff', 0, L, 51, 53), *nosepaint('#8a5b42', '#ffffff')]
    o, q = charger(L, g, art)
    return o + [text(224, 92, 23, '#ffffff', 'CASCADES'), text(224, 114, 11, '#ffffff', 'AMTRAK')]
def midwest():
    L, b = 872, '#22396e'
    art = [H(b, '#cfd4d7', 150, 330, (100, 40), (100, 180), (340, 180), (340, 40)), R('#cfd4d7', 330, L, 40, 180), *[S('#%02x22396e' % (150 - i * 26), 5, (210 + i * 24, 40), (250 + i * 24, 180)) for i in range(5)], *nosepaint('#dfe3e6', '#ffffff'), R('#cf3340', 0, L, 43, 53)]
    o, q = charger(L, b, art)
    return o + amtrak(400, 92, 1.2, b) + [text(470, 92, 15, b, 'MIDWEST')]
def surfliner():
    L, b = 872, '#27408c'
    art = [P('#d5d9dc', (236, 60), (226, 120, 300, 168), (760, 168), (826, 130, 800, 60)), S('#ffffff', 4, (236, 60), (226, 120, 300, 168)), *nosepaint('#eef1f3', b), R('#ffffff', 0, L, 50, 54), R('#1b2c63', 0, L, 40, 48)]
    o, q = charger(L, b, art)
    return o + [arrow(300, 124, .8, b), text(300, 96, 15, b, 'PACIFIC'), text(300, 74, 23, b, 'SURFLINER')]
def california():
    L, b = 872, '#24326b'
    art = [P('#c9ced2', (250, 40), (190, 110, 250, 180), (760, 180), (700, 110, 770, 40)), S('#f0b51f', 5, (250, 40), (190, 110, 250, 180)), S('#f0b51f', 5, (770, 40), (700, 110, 760, 180)), *nosepaint('#dfe3e6', b), R('#f0b51f', 0, L, 42, 48)]
    o, q = charger(L, b, art)
    return o + [text(290, 84, 34, b, 'Caltrans'), arrow(480, 96, .9, b)]
def scv42():
    L, g, y = 872, '#3b4249', '#f2b61c'
    art = [P('#a7aeb4', (0, 40), (0, 120), (120, 120), (200, 180), (232, 180), (150, 84), (150, 40)), *nosepaint(y, '#a7aeb4'), P('#6e767d', (690, 40), (760, 180), (L, 180), (L, 40)), LEAF(806, 56, 4.2)]
    o, q = charger(L, g, art)
    return o + [via(300, 72, 3.4, y, False), text(64, 72, 17, '#eef1f2', '2202')]
def scb40():
    L, y = 896, '#f6d31c'
    q = [(40, 30), (8, 46), (2, 70), (14, 96), (84, 160), (104, 172, 140, 174), (L - 14, 170), (L - 14, 40)]
    art = [P('#1f2c42', (0, 74), (30, 60), (120, 180), (0, 180)), P('#1f2c42', (100, 180), (70, 120), (110, 104), (150, 120), (180, 180)), P('#c4cacf', (0, 20), (0, 78), (80, 60), (120, 20)), *[P(y, (16 + i * 9, 72 + i * 4), (21 + i * 9, 74 + i * 4), (24 + i * 9, 96 + i * 8)) for i in range(5)],
           stripe(y, 300, 400, 30, 180, 110), stripe(y, 440, 560, 30, 180, 110), stripe('#d9b70f', 420, 436, 30, 180, 110), R('#cfd4d8', 560, L, 30, 50), F(y, 3, (100, 102), (150, 96), (200, 106), (260, 94), (320, 102))]
    o = joint(L, 150, left=False) + truck(180) + truck(L - 168) + under(270, L - 262, 12, 40, parts=4) + [G('#f3f5f6', '#dfe3e6', 174, 30, *q), *clip(q, art + tone(q, 174, 30))]
    o += [P('#141b22', (22, 102), (80, 154), (98, 158), (78, 118), (46, 104)), P('#507f98a8', (40, 116), (80, 150), (88, 152), (66, 122)), dots('#ffffff', 6, (38, 88)), P(GLASS, (112, 116), (120, 148), (140, 148), (140, 116)), *door(152, 42, 158, 30, '#33505a66', False), R(GLASS, 159, 175, 112, 146)]
    o += [*grille(330, 352, 110, 154, 6, '#3c3a22'), R('#4a4520', 600, 664, 72, 154), S('#c9b22a', 4, (603, 75), (661, 151)), S('#c9b22a', 4, (603, 151), (661, 75)), RG('#aab2b8', '#7f8a92', 150, L - 20, 168, 176), win(300, L - 40, 179, 46, 34, 5, '#59646b')]
    return o + [text(386, 88, 42, '#1f2c42', 'brightline')]

def genesis(art, base, L=841, sides=()):
    """GE Genesis, P42DC and P32AC-DM: flat sides, a nose like a wedge."""
    q = [(14, 36), (6, 56), (8, 86), (30, 106), (78, 156), (92, 168, 120, 172), (L - 14, 172), (L - 14, 40), (40, 40)]
    o = joint(L, 150, left=False) + truck(160) + truck(L - 150) + under(260, L - 250, 10, 42, parts=3)
    o += [G(base, base, 172, 36, *q), *clip(q, art + tone(q, 172, 36))]
    o += [P('#18212a', (50, 124), (78, 154), (94, 160), (96, 146), (74, 124)), P('#507f98a8', (62, 130), (82, 152), (88, 152), (74, 130)), dots('#eef3f5', 6, (22, 88)), dots('#fff3c4', 3.6, (22, 88)), R('#20262b', 0, 16, 30, 40), P('#39434b', (12, 36), (4, 8), (44, 8), (58, 36))]
    o += [P(GLASS, (106, 128), (112, 156), (142, 156), (142, 128)), S('#dfe5e8', 1.6, (124, 128), (126, 156)), *door(158, 46, 162, 28, '#22ffffff', False), S('#dfe5e8', 1.6, (154, 44), (154, 150)), S('#dfe5e8', 1.6, (190, 44), (190, 150))]
    o += [*grille(286, 346, 134, 158), *grille(360, 420, 134, 158), *grille(560, 596, 134, 158), *grille(640, 690, 74, 104), *grille(700, 750, 74, 104), S('#70101820', 1.4, (778, 46), (778, 160), (808, 160), (808, 46)), R(GLASS, 786, 800, 122, 146)]
    return o + [RG('#8d979e', '#5f6a72', 200, L - 30, 171, 176)]
def p42five():
    L = 841
    art = [P(BLUE5, (0, 96), (40, 92), (120, 120), (220, 134, 300, 152), (420, 164), (L, 160), (L, 180), (0, 180)), R('#c93440', 0, L, 42, 47)]
    return genesis(art, SILVER5) + amtrak(214, 92, 1.3, BLUE5) + [text(560, 88, 27, BLUE5, '41')]
def p42seven():
    L = 841
    art = [R('#2c66b0', 420, L, 30, 180), stripe('#ffffff', 408, 424, 30, 180, 66), P(NAVY7, (396, 30), (468, 180), (300, 180), (300, 30)), P('#ffffff', (0, 62), (60, 66), (150, 92), (214, 180), (0, 180)), P(RED7, (0, 74), (56, 78), (136, 102), (190, 180), (0, 180)), R('#ffffff', 0, L, 47, 50), R(RED7, 0, L, 41, 47)]
    return genesis(art, NAVY7) + amtrak(226, 92, 1.25) + [text(500, 88, 27, '#ffffff', '87')]
def p32():
    L = 841
    art = [P('#1c2740', (0, 112), (60, 128), (140, 140), (L, 140), (L, 180), (0, 180)), P('#d9492f', (0, 92), (60, 98), (L, 98), (L, 112), (150, 112), (60, 112), (0, 100)), P('#ffffff', (0, 84), (60, 86), (L, 86), (L, 98), (60, 98), (0, 92)), P('#2b62b0', (0, 74), (60, 74), (L, 74), (L, 86), (60, 86), (0, 84))]
    return genesis(art, '#d9dcdd') + [text(228, 116, 21, '#1c2740', 'AMTRAK')]
def acs64():
    L = 813
    q = [(22, 40), (12, 58), (14, 86), (26, 100), (78, 146), (100, 153), (L - 100, 153), (L - 78, 146), (L - 26, 100), (L - 14, 86), (L - 12, 58), (L - 22, 40)]
    art = [P(BLUE5, (0, 92), (34, 92), (110, 160), (0, 160)), P(BLUE5, (L, 92), (L - 34, 92), (L - 110, 160), (L, 160)), P('#c93440', (0, 72), (60, 54), (L - 60, 54), (L, 72), (L, 66), (L - 60, 47), (60, 47), (0, 66))]
    o = [*joint(L, 40), *truck(162), *truck(L - 162), *under(250, L - 250, 10, 42, parts=4), G('#e4e7e9', '#d3d8db', 153, 40, *q), *clip(q, art + tone(q, 153, 40))]
    for f in (lambda x: x, lambda x: L - x):
        o += [P('#18212a', (f(30), 103), (f(76), 143), (f(92), 143), (f(72), 110), (f(50), 102)), P('#e9f2f5', (f(15), 78), (f(34), 88), (f(40), 85), (f(24), 76)), P(GLASS, (f(104), 108), (f(112), 138), (f(130), 138), (f(130), 108)), S('#70101820', 1.4, (f(140), 46), (f(140), 144), (f(166), 144), (f(166), 46)), R(GLASS, *sorted((f(146), f(160))), 108, 136), P('#9aa3a9', (f(18), 40), (f(8), 10), (f(44), 10), (f(60), 40))]
    # On the roof: insulators, and the current collector that is up, at the rear.
    o += [RG('#9aa3a9', '#6f7a81', 190, L - 190, 152, 160), win(210, L - 210, 168, 62, 30, 8, '#7d878e'), R('#a8333a', 300, 340, 160, 166), R('#a8333a', 470, 510, 160, 166), S('#a8333a', 4, (600, 162), (556, 192), (604, 216)), S('#59646b', 2.4, (586, 162), (548, 190), (600, 216)), S('#30383e', 4, (584, 218), (622, 218))]
    return o + amtrak(380, 84, 1.3, BLUE5) + [text(196, 84, 30, BLUE5, '601'), *flag(206, 124)]
def cowl(L, base, art, low='#3a4147', six=False, lamps=True):
    """EMD F40PH and F59PH: a box with a short angled nose."""
    q = [(20, 48), (20, 112), (44, 122), (54, 158), (66, 166), (150, 168), (L - 16, 164), (L - 16, 48)]
    o = joint(L, 60) + truck(150, 54, 20) + truck(L - 150, 54, 20) + under(238, L - 238, 8, 50, parts=2) + [R(low, 20, L - 16, 42, 50), G(base, base, 168, 48, *q), *clip(q, art + tone(q, 168, 48))]
    o += [P('#18212a', (49, 126), (57, 153), (64, 153), (64, 126)), R(GLASS, 84, 104, 126, 152), R(GLASS, 108, 128, 126, 152), S('#70101820', 1.4, (136, 54), (136, 158), (160, 158), (160, 54)), R('#fff3c4', 17, 21, 90, 104), S('#e3e8ea', 2, (24, 52), (24, 84), (34, 84)), P('#8b959b', (20, 48), (8, 10), (40, 10), (60, 46))]
    o += [*grille(210, 290, 126, 156), *grille(L - 250, L - 50, 128, 158, 7), RG('#6b767d', '#454f56', 176, L - 24, 164, 172), win(L - 250, L - 40, 181, 66, 50, 10, '#39434b'), win(70, 110, 176, 14, 10, 7, '#39434b')]
    return o
def f40via():
    L, t, y = 690, '#2c6f78', '#f2a51c'
    art = [P('#5a646b', (330, 40), (430, 180), (L, 180), (L, 40)), *[stripe(y, 250 + i * 26, 250 + i * 26 + 15 - i * 1.6, 40, 180, 100) for i in range(6)], R(y, 0, L, 48, 52)]
    return cowl(L, t, art) + [via(180, 76, 1.2, '#f2b61c')]
def f59nc():
    L, b = 708, '#2450a4'
    art = [P('#c5cbcf', (330, 40), (330, 110, 250, 180), (L, 180), (L, 40)), S('#f0c02a', 4, (0, 58), (L, 58)), R('#d2333c', 0, L, 48, 55)]
    return cowl(L, b, art) + [text(360, 92, 27, '#22304c', 'North Carolina'), text(172, 112, 20, '#f0c02a', '1869')]
def npcu():
    L = 685
    art = [P(BLUE5, (0, 130), (L, 130), (L, 180), (0, 180)), R('#c93440', 0, L, 50, 55)]
    return cowl(L, SILVER5, art) + [text(230, 84, 30, BLUE5, 'Downeaster'), arrow(470, 92, 1, BLUE5)]
def avelia():
    """NextGen Acela: a long nose, blue over the cab and the roof, red sill."""
    L = 880
    q = [(110, 34), (20, 40), (4, 56, 12, 76), (30, 98, 120, 116), (200, 146, 236, 158), (290, 168, 330, 168), (L - 12, 168), (L - 12, 36)]
    art = [P('#2f74a8', (84, 104), (190, 118), (262, 124), (300, 148), (L, 152), (L, 180), (84, 180)), G('#55b7d3e6', '#002f74a8', 168, 150, (240, 180), (240, 140), (L, 150), (L, 180)), P('#3b434b', (110, 20), (250, 62), (330, 58), (380, 20)), R('#d12f3a', 350, L, 36, 54), H('#00404a54', '#a0404a54', 640, 868, (640, 54), (640, 104), (L, 104), (L, 54))]
    o = joint(L, 150, left=False) + truck(300, 56, 18) + truck(L - 150, 56, 18) + under(390, L - 230, 14, 38, parts=4) + [G('#fbfcfc', '#dfe3e5', 168, 34, *q), *clip(q, art + tone(q, 168, 34))]
    o += [P('#151c23', (110, 113), (200, 144), (238, 156), (262, 152), (226, 126), (170, 114)), P('#507f98a8', (140, 122), (214, 147), (236, 151), (214, 130)), P('#1b242c', (66, 92), (104, 104), (132, 100), (96, 88)), P('#ffffff', (76, 93), (100, 101), (112, 99), (92, 91)), S('#8e989e', 1.6, (62, 98), (50, 70), (60, 38)), P(GLASS, (268, 112), (276, 138), (306, 138), (322, 112))]
    o += [*door(344, 54, 146, 28, '#f4f6f7', False), R(GLASS, 352, 364, 116, 136), win(400, 850, 166, 11, 7, 11, '#9fb8c8'), S('#b5333b', 4, (760, 168), (716, 196), (770, 218)), S('#30383e', 4, (748, 220), (792, 220)), *flag(318, 88)]
    return o + [text(500, 84, 42, '#1f3f68', 'acela'), P('#1f3f68', (606, 88), (600, 130, 640, 142), (636, 116, 620, 106), (640, 104), (632, 88, 606, 88))]

# ---------------------------------------------------------------- passenger cars
def car(L, top, base, rows, art=(), trucks=None, doors=(), roof='#9da6ac', lo=44, shape=14, r=17, fl=(), doorc='#cfd5d8', round_end=False):
    """A coach. rows: (from, to, top of the window, step, width, height[, color]). fl: (low, high) of fluted sides."""
    t = trucks or 130; w = L - 12
    q = [(12, lo), (12, top - shape), (13, top - 2, 28, top), (w - 16, top), (w - 1, top - 2, w, top - shape), (w, lo)]
    if round_end: q = q[:3] + [(w - 90, top), (w - 20, top - 3, w - 8, top - 34), (w + 2, top - 70, w - 4, lo)]
    o = joint(L, top - 14, right=not round_end) + truck(t, 50, r) + truck(L - t, 50, r) + under(t + 100, L - t - 100, 14, lo, parts=6) + [G(*base, top, lo, *q)]
    for a, b in fl: o += flutes(13, w - (26 if round_end and b > 120 else 7 if round_end else 1), a, b)
    return o + clip(q, list(art) + [RG('#88' + roof[1:], '#00' + roof[1:], 0, L, top - 16, top)]) + [w for x in rows for w in panes(*x)] + [s for d in doors for s in door(d, lo + 2, lo + 92, 30, doorc)]
INOX = ('#d9dde0', '#a3acb2')
def amtube(art, rows, extra=()):
    """Amfleet: a round tube of stainless steel, small windows."""
    return car(1040, 152, ('#cdd3d6', '#959ea5'), rows, art, 168, (26, 984), lo=46, shape=36, fl=((50, 70), (118, 146))) + list(extra)
def six(name=True):
    return [R(BLUE5, 0, 1040, 82, 110), R('#ffffff', 0, 1040, 110, 112), R('#c93440', 0, 1040, 112, 115), R('#c93440', 0, 1040, 46, 50)]
def seven(accent, where=(66, 974)):
    a, b = where
    return [R(NAVY7, 0, 1040, 80, 112), P(BLUE7, (287, 80), (307, 112), (728, 112), (708, 80)), stripe('#ffffff', 282, 290, 80, 112, 20), stripe('#ffffff', 704, 712, 80, 112, 20), P('#ffffff', (a, 80), (a, 112), (a + 46, 112), (a + 8, 80)), P(accent, (a - 6, 80), (a - 6, 112), (a + 36, 112), (a, 80)),
            P('#ffffff', (b, 80), (b, 112), (b - 46, 112), (b - 8, 80)), P(accent, (b + 6, 80), (b + 6, 112), (b - 36, 112), (b, 80)), R(RED7, 0, 1040, 46, 50)]
def amcoach(): return amtube(six(), [(130, 860, 106, 39, 28, 19)], amtrak(884, 92, .62))
SMALL = [(128, 275, 106, 39, 28, 19), (320, 700, 106, 39, 28, 19), (744, 852, 106, 39, 28, 19)]     # Between the white bars.
def ambiz(): return amtube(seven(SKY7), SMALL, amtrak(880, 92, .62))
def am2coach(): return amtube(seven(GREEN7), [(132, 268, 107, 47, 36, 21), (322, 700, 107, 47, 36, 21), (746, 850, 107, 47, 36, 21)], amtrak(880, 92, .62))
def amcafe(): return amtube(seven(SKY7), [SMALL[0], (320, 430, 106, 39, 28, 19), (594, 700, 106, 39, 28, 19), SMALL[2]], [fit(478, 90, 15, 170, '#ffffff', 'Cafe')] + amtrak(880, 92, .62))
def metroliner():
    """The old Metroliner at the end of a Keystone train, now a cab car; looks left here."""
    q = [(14, 46), (12, 120), (20, 148), (46, 153), (70, 152), (70, 46)]
    o = amtube(seven(SKY7, (150, 974)), [(200, 275, 106, 39, 28, 19), *SMALL[1:]], amtrak(880, 92, .62))
    return o + [G('#dfe3e5', '#b9c1c6', 153, 46, *q), P(RED7, (12, 84), (12, 120), (18, 142), (40, 142), (40, 84)), P(NAVY7, (13, 52), (12, 84), (40, 84), (40, 52)), P('#18212a', (20, 108), (24, 136), (38, 136), (38, 108)), R(GLASS, 48, 64, 108, 134), dots('#fff3c4', 5, (18, 74)), P('#8b959b', (14, 46), (6, 12), (40, 12), (54, 46))]
def viewliner(rows, label=None, art=None):
    """Viewliner II in the three stripes of Phase III."""
    three = [R('#d2333c', 0, 1040, 108, 119), R('#ffffff', 0, 1040, 97, 108), R('#2456a6', 0, 1040, 84, 97), R('#d2333c', 0, 1040, 48, 52)]
    return car(1040, 170, ('#dfe3e5', '#a8b1b7'), rows, art or three, 140, (26, 984), lo=46, shape=16, fl=((54, 78),)) + ([text(60 + 30, 124, 12, '#22304c', label)] if label else [])
def vsleep(): return viewliner([(110, 930, 152, 74, 52, 16), (110, 930, 112, 74, 52, 24)])
def vdine(): return viewliner([(110, 480, 112, 82, 62, 26), (110, 480, 152, 82, 62, 14), (700, 930, 112, 82, 50, 24)])
def vbag():
    art = [R(NAVY7, 0, 1040, 80, 124), R(BLUE7, 330, 720, 80, 124), stripe('#ffffff', 312, 322, 80, 124, 24), stripe('#ffffff', 708, 718, 80, 124, 24), R(RED7, 0, 1040, 46, 50)]
    o = car(1040, 170, ('#dfe3e5', '#a8b1b7'), [], art, 140, (26, 984), lo=46, shape=16, fl=((54, 76), (130, 155)))
    return o + [s for x in (240, 740) for s in (*door(x, 48, 146, 68, '#8e989f', False), R(GLASS, x + 20, x + 48, 110, 132))] + amtrak(480, 92, 1)
def superliner(up, down, stripes=None, label=None, extra=()):
    """Two floors. The lower one lies between the trucks."""
    art = stripes or [R(BLUE5, 0, 1036, 106, 116), R('#ffffff', 0, 1036, 116, 118), R('#c93440', 0, 1036, 118, 121), R('#c93440', 0, 1036, 124, 126), R('#c93440', 0, 1036, 46, 49)]
    o = joint(1036, 180) + truck(134, 52, 18) + truck(902, 52, 18)
    q = [(12, 46), (12, 182), (14, 196, 32, 197), (1004, 197), (1022, 196, 1024, 182), (1024, 46), (806, 46), (800, 16), (236, 16), (230, 46)]
    o += [G('#dfe3e5', '#a2abb1', 197, 16, *q)] + flutes(13, 1023, 50, 98, 6) + flutes(238, 798, 20, 44, 6) + clip(q, art + [RG('#889da6ac', '#009da6ac', 0, 1036, 182, 197)])
    o += [v for a, b, s, w in up for v in panes(a, b, 170, s, w, 26)] + [v for a, b, s, w in down for v in panes(a, b, 78, s, w, 24)]
    return o + [*door(504, 20, 92, 30, '#cfd5d8'), *grille(150, 196, 56, 96, 7, '#7c868d'), *extra, text(40, 84, 13, BLUE5, label or 'Superliner')] + amtrak(880, 76, .7, BLUE5)
def slcoach(): return superliner([(60, 980, 58, 44)], [(262, 480, 54, 36), (560, 780, 54, 36)])
def slsleep(): return superliner([(60, 980, 66, 42)], [(262, 480, 54, 30), (560, 780, 54, 30)])
def sldine(): return superliner([(60, 980, 74, 62)], [(262, 480, 110, 30)])
def sllounge():
    o = superliner([], [(262, 480, 74, 60), (560, 780, 74, 60)], label='Sightseer Lounge')
    return o + [win(70, 970, 176, 75, 66, 34, GLASS), win(70, 970, 196, 75, 66, 15, '#5d7482'), win(76, 970, 174, 75, 20, 30, '#4f7c93')]
def surfcar(cab=False, cal=False):
    """Surfliner cars, and with cal=True the older California cars; the cab car looks left."""
    L = 1036; b, d = '#27408c', '#22315f'
    art = [R(b, 0, L, 104, 182), S('#dfe5ee', 1.6, (0, 176), (L, 176)), S('#dfe5ee', 1.6, (0, 108), (L, 108)), R('#ffffff', 0, L, 46, 49)] if not cal else [R('#2b3238', 0, L, 140, 174), R('#26408a', 0, L, 64, 96), R('#f0a51f', 0, L, 96, 103), *[P('#ef6a35', (x, 64), (x + 34, 96), (x + 64, 96), (x + 64, 64)) for x in (270, 690)], *[P('#ef6a35', (x, 64), (x, 96), (x + 40, 96), (x + 70, 64)) for x in (370, 790 - 64)]]
    q = [(12, 46), (12, 182), (14, 194, 32, 196), (1004, 196), (1022, 194, 1024, 182), (1024, 46), (806, 46), (800, 18), (236, 18), (230, 46)]
    o = joint(L, 180, left=not cab) + truck(134, 52, 18) + truck(902, 52, 18) + [G('#dfe3e5', '#a2abb1', 196, 18, *q)] + (flutes(13, 1023, 106, 138, 6) if cal else flutes(13, 1023, 50, 100, 6)) + clip(q, art + [RG('#889da6ac', '#009da6ac', 0, L, 182, 196)])
    o += [*panes(60 + 50 * cab, 980, 168, 54, 42, 24), *panes(262, 320, 88, 54, 36, 22), *panes(440, 660, 88, 54, 38, 22), *door(334, 22, 92, 34, '#cfd5d8'), *door(700, 22, 92, 34, '#cfd5d8')]
    o += [text(420, 122, 20, '#e6ebf2', 'SURFLINER')] if not cal else [text(880, 73, 18, '#ffffff', 'California')]
    if cab: o += [R('#c3cace', 10, 30, 46, 184), *[P('#1f2a36' if not cal else '#1f2226', (10, 50 + i * 12), (30, 58 + i * 12), (30, 64 + i * 12), (10, 56 + i * 12)) for i in range(3)], R('#18212a', 9, 26, 138, 166), R(GLASS, 42, 74, 140, 166), dots('#fff3c4', 5, (13, 100)), P('#8b959b', (12, 46), (4, 10), (40, 10), (60, 46)), R('#39434b', 26, 52, 190, 201)]
    return o
def venture(art, base, rows=((120, 920, 128, 74, 58, 26),), doorc='#cfd5d8', cab=None, extra=()):
    """Siemens Venture coaches; cab: how the nose is painted, then it is the cab car and looks left."""
    L = 1040
    if cab is None: return car(L, 172, base, rows, art, 140, (30, 980), lo=42, shape=22, doorc=doorc, roof='#8d979e') + list(extra)
    o, q = charger(L, base[0], list(art) + cab, cab=True)
    return o + [*panes(330, 950, 128, 74, 58, 26), *door(276, 44, 136, 30, doorc), *door(980, 44, 136, 30, doorc), *extra]
MW = [R('#22396e', 0, 1040, 90, 138), *[S('#%02x22396e' % (130 - i * 40), 4, (0, 88 - i * 6), (1040, 88 - i * 6)) for i in range(3)], R('#cf3340', 0, 1040, 42, 62)]
def mwcoach(): return venture(MW, ('#dfe3e5', '#c0c7cb'), extra=amtrak(440, 152, .5, '#22396e'))
def grcoach():
    art = [R('#2b3f9a', 0, 1040, 92, 138), R('#7b57a8', 0, 1040, 64, 74), P('#2d7fd0', (60, 42), (260, 74), (1040, 74), (1040, 66), (420, 54), (300, 42)), P('#f5b81c', (0, 42), (0, 80), (60, 80), (250, 42)), P('#f5b81c', (1040, 42), (1040, 80), (980, 80), (790, 42))]
    return venture(art, ('#d6dadd', '#aab2b8'), doorc='#f5b81c', extra=[text(400, 148, 17, '#22304c', 'GOLD RUNNER')])
GR, BR = '#1d4f4b', '#7a4630'
AI = [R(GR, 0, 1040, 92, 180), R('#ece8e0', 0, 1040, 62, 94), R(BR, 0, 1040, 44, 54), R('#ffffff', 0, 1040, 54, 57)]
def aicoach(): return venture(AI, (GR, GR), doorc='#2a625d', extra=[text(440, 148, 15, '#ffffff', 'AMTRAK CASCADES')])
def aicab(): return venture([R(GR, 0, 1040, 62, 180), P('#ece8e0', (300, 62), (276, 74, 276, 94), (310, 94), (1040, 94), (1040, 62)), R(BR, 0, 1040, 44, 54), R('#ffffff', 0, 1040, 54, 57)], (GR, GR), doorc='#2a625d', cab=nosepaint('#8a5b42', '#ffffff'), extra=[text(152, 94, 19, '#ffffff', 'CASCADES'), text(152, 112, 9, '#ffffff', 'AMTRAK')])
YV = '#f2b61c'
def vvcoach(): return venture([R('#3b4249', 0, 1040, 94, 138), R(YV, 0, 1040, 138, 156), P(YV, (0, 42), (0, 94), (90, 94), (40, 42)), stripe('#7b848b', 700, 860, 42, 94, 60)], ('#c9ced2', '#a7aeb4'), doorc=YV, extra=[via(470, 66, 1, '#e0a10e')])
def vvcab(): return venture([R('#3b4249', 0, 1040, 94, 138), R(YV, 300, 1040, 138, 156), P('#3b4249', (100, 180), (190, 180), (300, 94), (130, 94)), stripe('#7b848b', 700, 860, 42, 94, 60)], ('#a7aeb4', '#a7aeb4'), doorc=YV, cab=nosepaint(YV, '#a7aeb4'), extra=[via(470, 66, 1, '#e0a10e'), text(70, 70, 17, '#2c3338', '2301')])
def blcoach():
    c, d = '#2f8fd3', '#1f6bb0'
    return venture([R('#e9edef', 0, 1040, 42, 180), stripe(c, 60, 210, 42, 180, 130), stripe(d, 230, 260, 42, 180, 130), stripe(c, 560, 760, 42, 180, 130), stripe('#f6d31c', 780, 812, 42, 180, 130), R('#1f2c42', 0, 1040, 92, 138), R('#c4cacf', 0, 1040, 42, 50)], ('#eef1f3', '#cfd4d8'), doorc='#e9edef', extra=[text(440, 66, 24, '#1f2c42', 'brightline')])
def budd(rows, dome=False, end=False, doors=(30, 980), label='Canada', extra=()):
    """VIA's stainless steel cars of 1954: fluted sides, a blue band over the windows."""
    o = car(1036, 160, ('#dde1e4', '#9ba4aa'), rows, [R('#2b72b8', 0, 1036, 128, 142), R('#8d979e', 0, 1036, 142, 145)], 150, doors, lo=46, shape=18, fl=((50, 92), (147, 155)), round_end=end)
    if dome: x = dome; o += [G('#9db4c0', '#3c525f', 188, 158, (x, 158), (x + 26, 186), (x + 60, 190), (x + 270, 190), (x + 306, 186), (x + 336, 158)), win(x + 36, x + 310, 189, 34, 2.4, 30, '#dde1e4'), S('#dde1e4', 3, (x + 24, 187), (x + 306, 187))]
    return o + ([text(690, 62, 30, '#ffffff', label)] if label else []) + list(extra)
def cbag(): return budd([(700, 930, 122, 60, 44, 24)], label=None, extra=[s for x in (180, 480) for s in (*door(x, 48, 124, 80, '#8e989f', False), *flutes(x + 2, x + 78, 54, 118, 8))] + [text(300, 62, 30, '#ffffff', 'Canada')])
def ccoach(): return budd([(90, 940, 122, 66, 52, 26)])
def csleep(): return budd([(90, 560, 122, 84, 60, 26), (600, 940, 122, 56, 34, 24)])
def cdine(): return budd([(300, 940, 122, 92, 74, 28)], doors=(980,))
def skyline(): return budd([(90, 340, 122, 70, 54, 24), (700, 940, 122, 80, 62, 26)], dome=350)
def park():
    """The round end of the Canadian; stands at the back of the train."""
    return budd([(90, 420, 122, 84, 60, 26), (800, 975, 122, 62, 52, 26)], dome=430, doors=(30,), end=True, extra=[P(GLASS, (988, 96), (988, 122), (1012, 122), (1019, 96)), dots('#d8232f', 5, (1016, 82))])
def rencar():
    return car(920, 150, ('#3c8088', '#245a62'), [(110, 800, 120, 78, 56, 26)], [R('#1f4a52', 0, 920, 88, 126), R('#f2b61c', 0, 920, 80, 84)], 128, (30, 858), lo=42, shape=22, doorc='#2f6a72') + [via(440, 54, .9)]
def rdc():
    """Budd's rail diesel car: a coach with its own engines, and a hump on the roof."""
    o = car(1036, 156, ('#dde1e4', '#9ba4aa'), [(190, 880, 122, 62, 48, 24)], [R('#2b72b8', 0, 1036, 128, 138), R('#f2a51c', 0, 1036, 46, 53)], 150, (60, 946), lo=46, shape=20, fl=((56, 92),))
    return o + [G('#c3cace', '#8d979e', 182, 154, (360, 154), (380, 180), (660, 180), (680, 154)), P('#18212a', (12, 104), (12, 128), (30, 128), (30, 104)), dots('#fff3c4', 5, (17, 146)), via(96, 98, .9), P('#8b959b', (14, 46), (6, 12), (36, 12), (50, 46))]
def nccoach(): return car(1036, 160, ('#d9dde0', '#a3acb2'), [(110, 930, 122, 66, 50, 26)], [R('#2450a4', 0, 1036, 88, 130), R('#d2333c', 0, 1036, 82, 86)], 150, (30, 976), lo=46, shape=18, fl=((50, 78),)) + [text(430, 60, 20, '#22304c', 'PIEDMONT')]
def accoach(art=None):
    """A car of the NextGen Acela. Its wheels are shared with the next car, so each end shows one."""
    L = 750; q = [(6, 40), (6, 150), (8, 162, 22, 164), (L - 22, 164), (L - 8, 162, L - 6, 150), (L - 6, 40)]
    o = [R('#20262b', 0, 8, 36, 150), R('#20262b', L - 8, L, 36, 150)] + [dots(UNDER, 18, (56, 18), (L - 56, 18)), dots('#8d969c', 9, (56, 18), (L - 56, 18))] + [R('#2b3136', 0, 86, 20, 34), R('#2b3136', L - 86, L, 20, 34)] + under(130, L - 130, 14, 42, parts=5)
    return o + [G('#fbfcfc', '#dfe3e5', 164, 40, *q), *clip(q, [R('#2f74a8', 0, L, 146, 170), G('#244a78', '#1d3a61', 90, 54, (0, 54), (0, 90), (L, 90), (L, 54)), R('#d12f3a', 0, L, 36, 54)]), *panes(110, 640, 130, 66, 50, 30), *door(36, 46, 140, 32, '#f4f6f7'), *door(L - 68, 46, 140, 32, '#f4f6f7')]
def autorack():
    L = 1090; q = [(12, 44), (12, 212), (24, 224), (L - 24, 224), (L - 12, 212), (L - 12, 44)]
    o = joint(L, 60) + truck(120, 50, 18) + truck(L - 120, 50, 18) + [RG('#39434b', '#20262b', 180, L - 180, 26, 46), G('#eef1f2', '#b7c0c5', 224, 44, *q)]
    return o + [win(40, L - 30, 206, 34, 2.4, 152, '#aab3b9')] + [S('#aab3b9', 1.4, (14, u), (L - 14, u)) for u in (96, 150)] + [R(BLUE5, 14, L - 14, 54, 64)] + amtrak(520, 116, 1.5, BLUE5)
def anyloco():
    L = 840
    return genesis([R('#7e8a93', 0, L, 120, 180), R('#e2b23a', 0, L, 42, 48)], '#b4bdc3')
def anycoach(): return car(1036, 160, ('#dde1e4', '#a8b1b7'), [(100, 940, 122, 66, 50, 26)], [R('#7e8a93', 0, 1036, 90, 130)], 150, (30, 976), lo=46, shape=18)

# ---------------------------------------------------------------- from above
def roofed(L, w, c, side, nose=0, tail=0, x0=12, x1=12):
    """A roof, round across: the sides darker, a shine along the middle. nose: how far the front is rounded."""
    def end(x, k, s): return [(x, 0)] if not k else [(x, -w * .5 * s), (x, w * .5 * s)]
    q = [(x0 + nose, w), (L - x1 - tail, w), *([(L - x1, w, L - x1, w * .5), (L - x1, -w * .5), (L - x1, -w, L - x1 - tail, -w)] if tail else [(L - x1, -w)]), (x0 + nose, -w), *([(x0 + nose * .2, -w * .9, x0, -w * .45), (x0, w * .45), (x0 + nose * .2, w * .9, x0 + nose, w)] if nose else [])]
    return q, [P('#40101c26', *[(a + 5 if i % 2 == 0 else a - 7 for i, a in enumerate(p)) if False else tuple(v + 5 if i % 2 == 0 else v - 7 for i, v in enumerate(p)) for p in q]), R('#20262b', 0, L, -14, 14), P(side, *q), R(c, x0 + max(8, nose * .75), L - x1 - max(3, tail * .75), -w * .74, w * .74), R('#38ffffff', x0 + max(8, nose), L - x1 - 8, -w * .1, w * .36)]
def locotop(L, c, side, nose, shield=True, parts='#4a545b', accent=None, fans=3, w=61, mid=None, long=70):
    q, o = roofed(L, w, c, side, 46)
    o += clip(q, [P(nose, (0, 80), (long, 80), (long + 34, 0), (long, -80), (0, -80))] + ([P(accent, (long, 80), (long + 12, 80), (long + 46, 0), (long + 12, -80), (long, -80), (long + 34, 0))] if accent else []) + (mid or []))
    if shield: o += [P('#18212a', (34, 46), (64, 50), (78, 0), (64, -50), (34, -46), (26, 0)), P('#507f98a8', (40, 34), (56, 38), (64, 6), (40, 6))]
    o += [R('#55101c26', 180, L - 60, -36, 36)] + [dots(c, k, *[(L - 130 - i * 84, 0) for i in range(fans)]) for c, k in ((parts, 30), ('#8d979e', 9)) if fans]
    return o + [win(200, L - 160 - fans * 84, 28, 42, 30, 56, parts)]
def cartop(L, c='#c9cfd3', side='#8f999f', w=60, ac=2, trim=None, gear='#8d979e', x=12):
    q, o = roofed(L, w, c, side, x0=x, x1=x)
    if trim: o += [R(trim, x, L - x, w - 9, w - 3), R(trim, x, L - x, 3 - w, 9 - w)]
    return o + [win(60, L - 40, 44, 130, 1.6, 88, '#60707c85')] + ([R(gear, 110, 220, -26, 26), R(gear, L - 220, L - 110, -26, 26), win(116, 216, 20, 14, 2, 40, '#59646b'), win(L - 214, L - 114, 20, 14, 2, 40, '#59646b')] if ac == 2 else [])
def cabtop(L, c, side, nose, accent=None, w=61): return locotop(L, c, side, nose, accent=accent, fans=0, w=w, parts='#8d979e')[:-2] + [R('#8d979e', 220, 330, -26, 26), R('#8d979e', L - 220, L - 110, -26, 26)]
def domed(o, x): return o + [P('#55101c26', (x + 6, 40), (x + 336, 40), (x + 336, -54), (x + 6, -54)), G('#5f7b8a', '#33485a', 46, -46, (x, 30), (x + 30, 46), (x + 306, 46), (x + 336, 30), (x + 336, -30), (x + 306, -46), (x + 30, -46), (x, -30)), win(x + 34, x + 310, 46, 34, 3, 92, '#c9d2d6'), R('#c9d2d6', x + 10, x + 326, -4, 4)]

def back(L, steps):
    """The same vehicle looking the other way, with its lettering still to be read from left to right."""
    def turn(d): return re.sub(r'(-?[\d.]+) (-?[\d.]+)', lambda m: n(L - float(m[1])) + ' ' + m[2], d)
    o = []
    for s in steps:
        s = list(s); k = s[0]
        if k == '@': s[1] = L - s[1] - s[2]
        elif k in 'psgh' or k == 'clip': s[1] = turn(s[1])
        elif k == 't': s[1] = round(L - s[1] - measure(s[5]) * s[3], 1)
        elif k == 'win':
            span = int((s[2] + .01 - s[1] - s[5]) / s[4]) * s[4] + s[5]; x = s[1]; s[1] = round(L - x - span, 1); s[2] = round(L - x, 1)
        if k == 'h': s[4], s[5] = round(L - s[4], 1), round(L - s[5], 1)
        o.append(s)
    return o
def flat(steps):
    """Logos worked out, colors without needless digits."""
    o = []
    for s in steps: o += flat(s[3](s[1])) if s[0] == '@' else [s]
    return o

# name: length in units, what the card calls it, side, above, looks back too
CH = 'Siemens %s Charger'
V = {
 'alc42': (872, CH % 'ALC-42', alc42, lambda: locotop(872, '#aab2b8', NAVY7, RED7, accent='#ffffff'), 0),
 'p42': (841, 'GE P42DC Genesis', p42five, lambda: locotop(841, '#7f9fbc', BLUE5, BLUE5), 0),
 'p42red': (841, 'GE P42DC Genesis', p42seven, lambda: locotop(841, '#5a7ba6', NAVY7, RED7, accent='#ffffff'), 0),
 'p32': (841, 'GE P32AC-DM Genesis', p32, lambda: locotop(841, '#4a5670', '#1c2740', '#1c2740'), 0),
 'acs64': (813, 'Siemens ACS-64', acs64, lambda: locotop(813, '#c3cacf', '#9aa4ab', BLUE5, fans=0, mid=[P(BLUE5, (813, 80), (743, 80), (709, 0), (743, -80), (813, -80))]) + [R('#a8333a', 300, 340, -20, 20), R('#a8333a', 470, 510, -20, 20), S('#a8333a', 5, (600, 26), (556, 8)), S('#a8333a', 5, (600, -26), (556, -8)), S('#30383e', 7, (602, -42), (602, 42))], 0),
 'sc44mw': (872, CH % 'SC-44', midwest, lambda: locotop(872, '#c3cacf', '#9aa4ab', '#22396e', accent='#dfe3e6'), 1),
 'sc44ps': (872, CH % 'SC-44', surfliner, lambda: locotop(872, '#c3cacf', '#27408c', '#27408c', accent='#eef1f3'), 0),
 'sc44ca': (872, CH % 'SC-44', california, lambda: locotop(872, '#b9c0c5', '#24326b', '#24326b', accent='#f0b51f'), 1),
 'alc42e': (872, CH % 'ALC-42E', alc42e, lambda: locotop(872, '#9db0ac', GR, GR, accent='#8a5b42'), 0),
 'scv42': (872, CH % 'SCV-42', scv42, lambda: locotop(872, '#8f989e', '#3b4249', '#3b4249', accent=YV), 0),
 'scb40': (896, CH % 'SCB-40', scb40, lambda: locotop(896, '#c9cfd3', '#dfe3e6', '#1f2c42', accent='#f6d31c', mid=[stripe('#f6d31c', 330, 430, -80, 80, 0)]), 1),
 'f40via': (690, 'GM F40PH-2D', f40via, lambda: locotop(690, '#5f7f86', '#2c6f78', '#2c6f78', accent='#f2a51c', fans=3, long=50), 0),
 'f59nc': (708, 'GM F59PH', f59nc, lambda: locotop(708, '#8d979e', '#2450a4', '#2450a4', fans=3, long=50), 1),
 'npcu': (685, 'Cab car rebuilt from an F40PH', npcu, lambda: locotop(685, '#9fb2c2', BLUE5, BLUE5, fans=2, long=50), 1),
 'acela': (880, 'Alstom Avelia Liberty', avelia, lambda: avtop(), 1),
 'accoach': (750, 'Alstom Avelia Liberty', accoach, lambda: cartop(750, '#4f8bb8', '#dfe3e5', gear='#3f7096', x=5), 0),
 'amcoach': (1040, 'Amfleet coach', amcoach, lambda: cartop(1040, trim=BLUE5), 0),
 'ambiz': (1040, 'Amfleet business class', ambiz, lambda: cartop(1040, trim=SKY7), 0),
 'am2coach': (1040, 'Amfleet II coach', am2coach, lambda: cartop(1040, trim=GREEN7), 0),
 'amcafe': (1040, 'Amfleet cafe', amcafe, lambda: cartop(1040, trim=NAVY7), 0),
 'cabmet': (1040, 'Metroliner cab car', metroliner, lambda: cabtop(1040, '#c9cfd3', '#8f999f', RED7), 1),
 'vsleep': (1040, 'Viewliner sleeper', vsleep, lambda: cartop(1040, '#d3d8db', '#97a1a7', trim='#2456a6'), 0),
 'vdine': (1040, 'Viewliner dining car', vdine, lambda: cartop(1040, '#d3d8db', '#97a1a7', trim='#2456a6', ac=0) + [win(300, 700, 20, 60, 34, 40, '#8d979e')], 0),
 'vbag': (1040, 'Viewliner baggage car', vbag, lambda: cartop(1040, '#d3d8db', '#97a1a7', trim=NAVY7, ac=0), 0),
 'slcoach': (1036, 'Superliner coach', slcoach, lambda: cartop(1036, '#cdd3d6', '#929ca2', 62), 0),
 'slsleep': (1036, 'Superliner sleeper', slsleep, lambda: cartop(1036, '#cdd3d6', '#929ca2', 62), 0),
 'sldine': (1036, 'Superliner dining car', sldine, lambda: cartop(1036, '#cdd3d6', '#929ca2', 62, ac=0) + [win(300, 700, 20, 60, 34, 40, '#8d979e')], 0),
 'sllounge': (1036, 'Superliner Sightseer Lounge', sllounge, lambda: cartop(1036, '#cdd3d6', '#929ca2', 62, ac=0) + [win(70, 970, 60, 75, 66, 20, '#4b6472'), win(70, 970, -40, 75, 66, 20, '#4b6472')], 0),
 'pscoach': (1036, 'Surfliner coach', surfcar, lambda: cartop(1036, '#c3cacf', '#27408c', 62), 0),
 'pscab': (1036, 'Surfliner cab car', lambda: surfcar(True), lambda: cartop(1036, '#c3cacf', '#27408c', 62) + [R('#39434b', 14, 40, -30, 30)], 1),
 'cacoach': (1036, 'California Car', lambda: surfcar(cal=True), lambda: cartop(1036, '#c9cfd3', '#8f999f', 62, trim='#f0a51f'), 0),
 'cacab': (1036, 'California Car cab car', lambda: surfcar(True, True), lambda: cartop(1036, '#c9cfd3', '#8f999f', 62, trim='#f0a51f') + [R('#39434b', 14, 40, -30, 30)], 1),
 'mwcoach': (1040, 'Siemens Venture coach', mwcoach, lambda: cartop(1040, '#cfd5d8', '#22396e'), 0),
 'grcoach': (1040, 'Siemens Venture coach', grcoach, lambda: cartop(1040, '#c3cacf', '#2b3f9a', trim='#f5b81c'), 0),
 'aicoach': (1040, 'Siemens Airo coach', aicoach, lambda: cartop(1040, '#5f8480', GR, gear='#4a6a67'), 0),
 'aicab': (1040, 'Siemens Airo cab car', aicab, lambda: cabtop(1040, '#5f8480', GR, GR, '#8a5b42'), 1),
 'vvcoach': (1040, 'Siemens Venture coach', vvcoach, lambda: cartop(1040, '#b3babf', '#6e767d', trim=YV), 0),
 'vvcab': (1040, 'Siemens Venture cab car', vvcab, lambda: cabtop(1040, '#b3babf', '#6e767d', '#3b4249', YV), 1),
 'blcoach': (1040, 'Siemens Venture coach', blcoach, lambda: cartop(1040, '#dfe3e6', '#2f8fd3'), 0),
 'cbag': (1036, 'Budd baggage car', cbag, lambda: cartop(1036, trim='#2b72b8', ac=0), 0),
 'ccoach': (1036, 'Budd coach', ccoach, lambda: cartop(1036, trim='#2b72b8'), 0),
 'csleep': (1036, 'Budd sleeping car', csleep, lambda: cartop(1036, trim='#2b72b8'), 0),
 'cdine': (1036, 'Budd dining car', cdine, lambda: cartop(1036, trim='#2b72b8', ac=0) + [win(120, 300, 20, 60, 34, 40, '#8d979e')], 0),
 'skyline': (1036, 'Budd Skyline dome car', skyline, lambda: domed(cartop(1036, trim='#2b72b8', ac=0), 350), 0),
 'park': (1036, 'Budd Park dome car', park, lambda: domed(parktop(), 430), 0),
 'rencar': (920, 'Renaissance car', rencar, lambda: cartop(920, '#5f8f95', '#245a62', 56), 0),
 'rdc': (1036, 'Budd rail diesel car', rdc, lambda: cartop(1036, trim='#2b72b8', ac=0) + [R('#55101c26', 374, 676, -36, 24), R('#aab3b9', 366, 670, -30, 30), win(380, 660, 24, 40, 28, 48, '#6b767d')], 0),
 'nccoach': (1036, 'Piedmont coach', nccoach, lambda: cartop(1036, trim='#2450a4'), 0),
 'autorack': (1090, 'Autorack, carries the cars', autorack, lambda: cartop(1090, '#dfe3e5', '#b7c0c5', 62, ac=0) + [win(40, 1060, 44, 34, 2, 88, '#b7c0c5')], 0),
 'anyloco': (840, 'Locomotive', anyloco, lambda: locotop(840, '#9fa9b0', '#7e8a93', '#7e8a93', accent='#e2b23a'), 0),
 'anycoach': (1036, 'Passenger car', anycoach, lambda: cartop(1036), 0),
}
def avtop():
    L, w = 880, 58; q = [(12, 0), (14, 26, 60, 40), (150, 54, 260, w), (L - 12, w), (L - 12, -w), (260, -w), (150, -54, 60, -40), (14, -26, 12, 0)]
    return [P('#40101c26', *[tuple(v + 5 if i % 2 == 0 else v - 7 for i, v in enumerate(p)) for p in q]), R('#20262b', L - 30, L, -14, 14), G('#ffffff', '#cfd5d8', w, -w, *q), P('#2f74a8', (84, 0), (130, 40), (270, 48), (L - 12, 50), (L - 12, -50), (270, -48), (130, -40)), P('#18212a', (104, 0), (126, 30), (214, 36), (232, 0), (214, -36), (126, -30)), P('#507f98a8', (126, 8), (136, 24), (206, 28), (216, 8)), P('#1b242c', (62, 34), (104, 46), (120, 44), (84, 32)), P('#1b242c', (62, -34), (104, -46), (120, -44), (84, -32)),
            win(400, 850, 34, 11, 7, 68, '#7fa9c6'), S('#b5333b', 5, (760, 24), (716, 8)), S('#b5333b', 5, (760, -24), (716, -8)), S('#30383e', 7, (768, -42), (768, 42))]
def parktop(): q, o = roofed(1036, 60, '#c9cfd3', '#8f999f', tail=60, x1=14); return o + [R('#2b72b8', 12, 950, 51, 57), R('#2b72b8', 12, 950, -57, -51)]

# ---------------------------------------------------------------- which train runs where
VL = 'am2coach*3 amcafe vdine vsleep*3 vbag'
A7, M5 = '#d8323c,#1d2a4d,#ffffff', '#1f5a92,#c9cfd3,#c93440'
CAS, MWC, PSC, CAC, GRC, KEY = '#1d4f4b,#ece8e0,#8a5b42', '#22396e,#cfd4d7,#cf3340', '#27408c,#d5d9dc,#ffffff', '#24326b,#c9ced2,#f0b51f', '#24326b,#c9ced2,#f5b81c', '#1f5a92,#d3d8db,#c93440'
HEP = '#2c6f78,#c9cfd3,#2b72b8'
def runs(rail, routes, train, says, colors, numbers='*'): return ['\t'.join((rail, r, numbers, train, says, colors)) for r in routes.split('|')]
Y = (
 runs('Amtrak', 'Acela', 'acela accoach*9 acela.r', 'NextGen Acela, a few trains are still the first Acela', '#2f74a8,#eef1f3,#d12f3a')
 + runs('Amtrak', 'Northeast Regional', 'acs64 ambiz amcoach*3 amcafe amcoach*3', 'Siemens ACS-64 with Amfleet cars', KEY)
 + runs('Amtrak', 'Keystone', 'acs64 amcoach*4 cabmet.r', 'Siemens ACS-64 with Amfleet cars', KEY)
 + runs('Amtrak', 'Empire Service|Maple Leaf|Ethan Allen Express|Adirondack', 'p32 ambiz amcafe amcoach*4', 'GE Genesis with Amfleet cars', '#1c2740,#d9dcdd,#d9492f')
 + runs('Amtrak', 'Vermonter|Carolinian|Palmetto|Pennsylvanian', 'p42red ambiz amcafe amcoach*4', 'GE Genesis, electric locomotive on the Northeast Corridor, with Amfleet cars', A7)
 + runs('Amtrak', 'Downeaster', 'p42red ambiz amcoach*4 npcu.r', 'GE Genesis with Amfleet cars', A7)
 + runs('Amtrak', 'Mardi Gras Service', 'p42red ambiz amcoach*2 p42', 'GE Genesis with Amfleet cars', A7)
 + runs('Amtrak', 'Silver Meteor|Silver Star|Floridian|Capitol Limited|Lake Shore Limited|Crescent', 'alc42 alc42 ' + VL, 'ALC-42 Charger with Viewliner and Amfleet cars', A7)
 + runs('Amtrak', 'Cardinal', 'alc42 am2coach*3 amcafe vsleep vbag', 'ALC-42 Charger with Viewliner and Amfleet cars', A7)
 + runs('Amtrak', 'Empire Builder|California Zephyr|Southwest Chief|Coast Starlight', 'alc42 alc42 vbag slsleep*3 sldine sllounge slcoach*3', 'ALC-42 Chargers with two-story Superliner cars', A7)
 + runs('Amtrak', 'Sunset Limited|City of New Orleans|Texas Eagle', 'alc42 vbag slsleep*2 sldine sllounge slcoach*2', 'ALC-42 Charger with two-story Superliner cars', A7)
 + runs('Amtrak', 'Auto Train', 'p42 p42 slsleep*6 sldine*2 sllounge slcoach*4 autorack*30', 'GE Genesis, two-story Superliner cars and carriers for the cars', M5)
 + runs('Amtrak', 'Borealis|Winter Park Express', 'alc42 slcoach*4', 'ALC-42 Charger with two-story Superliner cars', A7)
 + runs('Amtrak', 'Heartland Flyer', 'p42red slcoach*3 p42', 'GE Genesis with two-story Superliner cars', A7)
 + runs('Amtrak', 'Wolverine', 'sc44mw mwcoach*6 sc44mw.r', 'SC-44 Chargers with Venture cars', MWC)
 + runs('Amtrak', 'Hiawatha|Blue Water|Pere Marquette|Lincoln Service|Lincoln River Runner|Missouri River Runner|Illini|Saluki|Carl Sandburg|Illinois Zephyr', 'sc44mw mwcoach*5', 'SC-44 Charger with Venture cars', MWC)
 + runs('Amtrak', 'Pacific Surfliner', 'sc44ps pscoach*5 pscab.r', 'SC-44 Charger with two-story Surfliner cars', PSC)
 + runs('Amtrak', 'Capitol Corridor', 'sc44ca cacoach*4 cacab.r', 'SC-44 Charger with two-story California Cars', CAC)
 + runs('Amtrak', 'San Joaquins|Gold Runner', 'sc44ca grcoach*6 sc44ca.r', 'SC-44 Charger with Venture cars, some trains with two-story cars', GRC)
 + runs('Amtrak', 'Amtrak Cascades', 'alc42e aicoach*5 aicab.r', 'Siemens Airo, other trains still have older cars', CAS)
 + runs('Amtrak', 'Piedmont', 'f59nc nccoach*4 f59nc.r', 'GM F59PH at both ends', '#2450a4,#c5cbcf,#d2333c')
 + runs('Amtrak', '*', 'p42 amcoach*5', 'GE Genesis with Amfleet cars', M5)
 + runs('Via', 'Canadian', 'f40via f40via cbag ccoach*2 skyline cdine csleep*5 skyline cdine csleep*4 park', 'GM F40PH with stainless steel cars of 1954', HEP)
 + runs('Via', 'Ocean', 'f40via f40via cbag ccoach*2 rencar*9', 'GM F40PH with Renaissance cars', '#2c6f78,#3c8088,#f2b61c')
 + runs('Via', 'Skeena', 'f40via cbag ccoach skyline park', 'GM F40PH with stainless steel cars of 1954', HEP)
 + runs('Via', 'Hudson Bay', 'f40via f40via cbag ccoach*2 cdine csleep', 'GM F40PH with stainless steel cars of 1954', HEP)
 + runs('Via', 'Abitibi|Saguenay', 'f40via cbag ccoach*2', 'GM F40PH with stainless steel cars', HEP)
 + runs('Via', 'Sudbury-White River|Sudbury - White River|White River', 'rdc rdc', 'Budd rail diesel cars', '#c9cfd3,#c9cfd3,#2b72b8')
 + runs('Via', '*', 'scv42 vvcoach*4 vvcab.r', 'Siemens Charger with Venture cars', '#3b4249,#c9ced2,#f2b61c')
 + runs('Brightline', '*', 'scb40 blcoach*6 scb40.r', 'Siemens Charger at both ends, with Venture cars', '#1f2c42,#eef1f3,#f6d31c')
 + runs('*', '*', 'anyloco anycoach*5', '', '#7e8a93,#c9cfd3,#e2b23a'))

# Routes that the world tour stops at: by day for what can be seen from them, and at any time for the train itself. As Amtraker spells them.
SCENIC = ["California Zephyr", "Empire Builder", "Coast Starlight", "Southwest Chief", "Sunset Limited", "Texas Eagle", "Canadian",
          "Ocean", "Adirondack", "Cardinal", "Lake Shore Limited", "Crescent", "City of New Orleans", "Vermonter", "Ethan Allen Express",
          "Amtrak Cascades", "Pacific Surfliner", "Floridian", "Maple Leaf"]
FAST = ["Acela", "Brightline"]

def lines():
    out, used = [], {re.sub(r'\*\d+$', '', v) for l in Y for v in l.split('\t')[3].split()}
    for name, (L, label, side, top, both) in V.items():
        for tail, turn in (('', lambda s: s), ('.r', lambda s: back(L, s))):
            if name + tail not in used: continue
            a, b = flat(turn(side())), flat(turn(top()))
            out.append('X' + '\t'.join((name + tail, '%g' % (L / M), label, *(json.dumps(x, separators=(',', ':')) for x in (a, b)))))
    have = {l[1:l.index('\t')] for l in out}
    assert used <= have, used - have
    out.append('ZV\t%s\t%s' % (';'.join(SCENIC), ';'.join(FAST)))
    return out + ['Y' + l for l in Y]
if __name__ == '__main__':
    for l in lines(): l.encode('ascii'); print(len(l), l[:70].replace('\t', ' | '))
