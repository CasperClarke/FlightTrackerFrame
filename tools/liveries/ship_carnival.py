"""Carnival's ships that are older than the Excel class."""
from ship_kit import *
WHITE = dict(wall='#e9ebea', room='#66747e', rl='#b4c1c8')
BLACK = dict(wall='#eef0ef', room='#3a4650', rl='#66757f')

def bluebow(rake, bow, mid, c=BLUE, lines=('#b3202c', '#ffffff'), reach=470):
    """The blue bow: it keeps to the top of the hull, then sweeps down and aft, with a red and a white line along it."""
    edge = [(0, bow - 1.5), (50, bow - 6), (120, mid - 1), (reach * .42, mid * .76), (reach * .62, mid * .42), (reach * .84, mid * .1), (reach, 0)]
    def bow_(k, d): return ['p', flow([(x + d * (.1 + .9 * min(1, x / 160)), u + d * .1) for x, u in edge[:-1]] + [(reach + d, 0)], False, 1) + ' L%d %d Q%s %s 0 %d Z' % (rake, SKY, n(rake * .4), n(SKY - bow * .42), SKY - bow + 1), k]
    return [bow_(lines[0], 14), bow_(lines[1], 9), bow_(c, 0), H('#77091a45', '#00091a45', 0, 130, (0, bow - 2), (rake * .4, bow * .42, rake, 0), (rake + 130, 0), (rake + 120, mid * .6), (60, mid))]
def label(a, x=48, up=33, c='#ffffff', size=8.6, room=92): return [fit(x, up, size, room, c, a.upper())]
def sidename(a, x, up, size=9): return [text(x, up, size, '#22325c', a, 1)]

def terraces(x0, x1, lo, gap, n_, step, c='#33444f'):
    """Decks that step in toward the stern."""
    return [t for i in range(n_) for t in (RG(c, '#84939d', x0 - i * step * .3, x1 - i * step - 3, lo + i * gap + .8, lo + (i + 1) * gap - .8), S('#ffffff', 1.5, (x0 - 10, lo + (i + 1) * gap), (x1 - i * step, lo + (i + 1) * gap)))]

def fantasy():
    q, h = hull(82, 66, 62, 66, 200)
    o = [G('#f9f9f6', '#cdd5da', 128, 60, (92, 62), (96, 90), (104, 108), (240, 124), (960, 112), (976, 100), (984, 62))]
    o += ports(330, 960, 80, 9, 4) + ports(330, 950, 92, 9, 4) + ports(240, 420, 104, 12, 4.4) + [RG('#33444f', '#6d7d88', 530, 860, 86, 91), RG('#33444f', '#6d7d88', 640, 760, 96, 102), win(534, 858, 91, 9, 1, 5, '#cfd8dd')]
    o += bridge(94, 330, 104, 7, 5) + [G('#fbfbf9', '#cbd4d9', 146, 112, (100, 113), (112, 146), (330, 146), (460, 132), (460, 113)), win(124, 300, 136, 6.4, 3, 9, '#33444f'), win(320, 440, 128, 9, 5, 5, '#4a5b69'), *rail(116, 330, 146)]
    o += [RG('#33444f', '#7e8d98', 460, 900, 113, 134), win(464, 898, 134, 20, 1.6, 21, '#e3e8ea'), S('#ffffff', 1.6, (440, 118), (930, 118))] + boats([486, 526, 566, 690, 730, 770, 810, 850], 133, 37, ORANGE) + [G('#ffffff', '#d3dbe0', 139, 133, (440, 133), (440, 139), (904, 139), (904, 133))] + rail(470, 900, 139, 4)
    o += house(600, 660, 118, 139, 3, 3, 'win') + tower(196, 146, 50, 22) + dome(300, 146, 8) + dome(276, 146, 6) + house(880, 960, 113, 122, 4, 6, 'win') + slidetower(812, 139, 32, ('#f0b51f', '#2f7fc4'), 1.05, 1)
    o += tail(672, 134, 82, .94) + h + [PAINT] + ports(210, 950, 53, 8, 3) + ports(200, 950, 42, 8.4, 3) + ports(230, 840, 30, 9, 2.6) + ports(260, 830, 18, 14, 2) + [win(40, 130, 66, 16, 7, 3, '#4a5b69')]
    return o + boot('#1f3f8f', 66) + [OWN] + carnivallogo(862, 8, .8)
def fantasy_top():
    b = 60
    o = base(b, [486, 526, 566, 690, 730, 770, 810, 850], 37, '#de5528', 100, blunt=.6) + roof(134, 336, -40, 40, '#f2f4f4', '#c7d0d6', 12, 8) + globe(296, 18, 7) + globe(280, -14, 5)
    return o + court(356, 412, 32) + lido(424, 600, b - 9, 1) + roof(606, 690, -26, 26) + tailtop(676, 1) + lido(738, 806, b - 10) + slidestop(852, 1.05, ('#f0b51f', '#2f7fc4', '#e4572e')) + [slab(910, 984, -b + 9, b - 9, '#cfd7da', 9), *chairs(916, 980, 40), *chairs(916, 980, -34), *tub(946, 0, 6)]

def conquest(kind='conquest'):
    """Conquest, Splendor, and Sunshine, which is a little shorter; traced from Carnival Sunrise."""
    short, big, plain_ = kind in ('sunshine', 'fortuna'), kind == 'splendor', kind == 'fortuna'  # Fortuna sails for Margaritaville: no tail.
    q, h = hull(68, 47, 44, 84, 250); fx = 0 if short else 40                       # The funnel of the longer ones stands further aft.
    front = [(40, 60), (66, 80), (92, 96), (104, 118), (128, 134), (190, 150), (240, 164), (262, 172)]; aft = [(996, 44), (978, 72), (960, 98), (952, 122), (950, 128)]
    o = terraces(890, 996, 50, 9, 2, 6)
    o += [G('#f4f6f6', '#c6d0d6', 68, 44, (30, 52), (46, 68), (260, 68), (260, 44)), G('#f4f6f6', '#c6d0d6', 68, 42, (840, 42), (840, 68), (976, 68), (992, 42))]
    o += decks(front, aft, [(62, 73, 'p'), (73, 82, 'w', 520, 940), (82, 91.5, 'b', 176, 948), (91.5, 101, 'b', 182, 946), (101, 110.5, 'b', 190, 945), (110.5, 120, 'b', 200, 944)], **BLACK)
    # The forward house, with its long slope down to the pools.
    o += decks(front, [(560, 120), (520, 130), (470, 140), (446, 152)], [(120, 130, 'b', 226, 500), (130, 139.5, 'b', 232, 470), (139.5, 148, 'g', 300, 448)], **BLACK)
    o += [G('#ffffff', '#d2dade', 176, 146, (200, 147), (232, 160), (262, 170), (300, 174), (330, 166), (400, 158), (446, 154), (452, 147)), S('#c9d3d9', .9, (210, 152), (250, 163)), G('#ffffff', '#d5dce0', 150, 118, (440, 150), (470, 146), (640, 122), (640, 118), (450, 118))]
    o += ([] if not short else [RG('#2c3a45', '#667784', 474, 640, 121, 126)]) + rail(330, 440, 158, 4)
    o += tower(318, 166, 48, 20) + dome(352, 160, 4) + dome(396, 157, 8) + dome(424, 155, 6.4) + bridge(104, 214, 111, 8, 7)
    if not plain_: o += slidetower(470, 141, 24, ('#e4572e', '#f0b51f') if short else ('#f0b51f', '#2f7fc4'), .8, 1)
    # Aft: the deck with the funnel.
    a0, a1 = 598 + fx, 868 + fx * .5; o += [R('#f4f6f6', 590, 950, 119, 123)] + house(a0, a1, 123, 136, 4, 16, 'win') + rail(a1, 946, 123, 4) + cage(a1 - 92, a1 - 34, 136, 13) + house(a0 + 92 + fx * .4, a1 - 96, 136, 146, 4, 6, 'win')
    if big: o += [G('#e6eff3', '#9fb6c3', 142, 123, (548, 123), (556, 138), (610, 142), (636, 123)), *[S('#ffffff', 1, (556 + i * 13, 123), (560 + i * 12, 139)) for i in range(6)]]
    o += dome(a0 + 40, 136, 6) + (tail(712 + fx, 145, 56, 1.16) if kind == 'newtail' else tail(706 + fx, 145, 80, .96) if fx else [] if plain_ else tail(706, 145, 70, .92)) + (dome(702 + fx, 136, 6) if short else dome(a1 - 14, 135, 5))
    # Boats under their deck, the hull.
    o += [RG('#22303b', '#7e8e99', 243, 900, 46, 62), win(250, 898, 62, 41, 2.4, 16, '#f1f4f4')] + boats([270 + i * 50 for i in range(13)] if not short else [276 + i * 51 for i in range(12)], 60, 41, ORANGE if not plain_ else '#f0b51f') + [R('#f6f7f6', 226, 960, 61, 63.6)]
    o += h + [PAINT] + (ports(300, 965, 34, 8, 3) + ports(420, 780, 25, 9, 2.6) + ports(520, 780, 15, 14, 2) if not plain_ else bowports(262, 420, 34, 8, 3) + bowports(262, 420, 25, 9, 2.6) + bowports(262, 420, 15, 14, 2.2) + bowports(870, 965, 34, 8, 3) + ports(424, 868, 34, 8, 3) + ports(424, 495, 25, 9, 2.6) + ports(690, 780, 25, 9, 2.6) + ports(424, 495, 15, 14, 2) + ports(690, 780, 15, 14, 2)) + [win(910, 984, 56, 12, 7, 5, '#33444f'), P('#3d4a55', (620, 10), (620, 21), (628, 21), (628, 10))]
    return o + boot('#8e1622' if not plain_ else '#1d5f9f', 84, h=2) + [OWN] + ([] if plain_ else carnivallogo(808, 6, .72))
def conquest_top(kind='conquest'):
    short = kind in ('sunshine', 'fortuna'); b = 65 if short else 62; fx = 0 if short else 40
    o = base(b, [270 + i * 50 for i in range(13)] if fx else [276 + i * 51 for i in range(12)], 39, '#de5528' if kind != 'fortuna' else '#f0b51f', 128, blunt=.6)
    o += roof(196, 440, -36, 36, '#f2f4f4', '#c7d0d6', 12, 14) + globe(396, 14, 7) + globe(424, -14, 6) + slidestop(488, .8, ('#f0b51f', '#2f7fc4', '#e4572e')) + lido(522, 636, b - 9, 1)
    if kind == 'splendor': o += [G('#c7dde6', '#88a8b8', 40, -40, *slabpts(540, 628, -40, 40, 6)), *[S('#f4f8fa', 1.2, (540 + i * 15, 40), (540 + i * 15, -40)) for i in range(1, 6)]]
    return o + roof(642 + fx, 772 + fx, -30, 30) + court(782 + fx, 838 + fx, 28) + (tailtop(708 + fx, 1) if kind != 'fortuna' else stack(706, 0, 20, 20, '#4fb3b8', '#1f7f8a', 5)) + aftpool(886, b - 9, x1=984)

def spirit(costa=False, isle=False, deli=False):
    """Spirit's class, and Luminosa, which Costa built from the same plan. isle: Costa Atlantica, now with Margaritaville. deli: Costa Deliziosa, still with Costa, her yellow funnel further aft."""
    q, h = hull(64, 48, 46, 66, 250); look = dict(wall='#ece9dd', room='#5a6f79', rl='#8fb3bd') if costa else BLACK
    front = [(58, 60), (82, 76), (98, 96), (106, 118), (134, 136), (152, 146)]; aft = [(996, 44), (984, 70), (974, 96), (962, 120), (950, 142)]
    o = terraces(944, 994, 46, 8.6, 2, 6) + [G('#f4f6f6', '#c6d0d6', 66, 44, (36, 52), (50, 66), (280, 66), (280, 44)), G('#f4f6f6', '#c6d0d6', 66, 42, (850, 42), (850, 66), (980, 66), (990, 42))]
    o += decks(front, aft, [(64, 74, 'b', 176), (74, 84, 'b', 190), (84, 94, 'b', 200), (94, 104, 'b', 206), (104, 114, 'b', 224), (114, 123.5, 'w' if costa else 'b', 236), (123.5, 133, 'g', 240)] + ([(133, 142, 'g', 200, 900)] if costa else []), **look)
    for x in (520, 768): o += [G('#ffffff', '#c3ced5', 133, 64, (x, 64), (x, 133), (x + 14, 133), (x + 14, 64)), RG('#24323d', '#53636f', x + 3, x + 11, 68, 129), S('#c3ced5', .9, (x + 7, 68), (x + 7, 129))]
    o += bridge(94, 236, 103, 9, 8)
    d = 142 if costa else 133
    o += rail(190, 940, d, 4) + house(196, 330, d, d + 11, 14, 12, 'win') + tower(236, d + 11, 46, 24) + [S('#dfe5e8', 1, (x, d + 4), (x, d + 24)) for x in (184, 344)]
    if isle:
        o += dome(424, d, 8) + dome(442, d, 8) + house(556, 850, d, d + 9, 6, 14, 'win') + house(620, 760, d + 9, d + 18, 8, 6, 'win') + dome(578, d + 9, 7) + dome(790, d + 9, 7)
    elif deli:
        o += dome(548, d, 8) + dome(568, d, 8) + house(600, 812, d, d + 9, 6, 10, 'win') + house(650, 770, d + 9, d + 17, 6, 6, 'win') + house(330, 480, d, d + 8, 10, 10)
        o += [G('#33404b', '#0f1418', d + 60, d + 48, (668, d + 48), (666, d + 60), (729, d + 60), (727, d + 48)), H('#f6c93f', '#c08f12', 670, 725, (670, d + 9), (671, d + 50), (724, d + 50), (725, d + 9)), R('#1a3a6b', 666, 729, d + 50, d + 53), *pipes(676, d + 60, 6, 8, 6, 5), text(684, d + 19, 32, '#1f3f8f', 'C', 0)]
        o += [H('#f6c93f', '#c08f12', 834, 844, (834, d), (835, d + 24), (843, d + 24), (844, d)), G('#f6c93f', '#c08f12', d + 12, d, (878, d), (890, d + 5, 893, d + 12), (896, d + 5, 910, d))]
    elif costa:
        # Like Costa Deliziosa, her sister, but the round funnel is in Carnival's colors under a black crown.
        o += dome(548, d, 8) + dome(568, d, 8) + house(600, 812, d, d + 9, 6, 10, 'win') + house(650, 770, d + 9, d + 17, 6, 6, 'win') + house(330, 480, d, d + 8, 10, 10)
        o += [H('#d13b46', '#a51d29', 670, 702, (670, d + 9), (671, d + 50), (704, d + 50), (699, d + 30, 702, d + 9)), P('#ffffff', (702, d + 9), (699, d + 30, 704, d + 50), (710, d + 50), (706, d + 30, 710, d + 9)), H('#2f56ab', '#152d69', 710, 725, (710, d + 9), (706, d + 30, 710, d + 50), (724, d + 50), (725, d + 9)), G('#33404b', '#0f1418', d + 60, d + 48, (668, d + 48), (666, d + 60), (729, d + 60), (727, d + 48)), *pipes(676, d + 60, 6, 8, 6, 5)]
        o += [H('#d13b46', '#a51d29', 834, 844, (834, d), (835, d + 24), (843, d + 24), (844, d)), R('#1c2126', 834, 844, d + 22, d + 25), G('#4f7fc4', '#1f3f7f', d + 12, d, (878, d), (890, d + 5, 893, d + 12), (896, d + 5, 910, d))]
    else:
        # The red glass house in front of the funnel, over the atrium.
        o += dome(424, d, 8) + dome(442, d, 8) + dome(530, d, 7) + house(556, 850, d, d + 9, 6, 14, 'win') + dome(578, d + 9, 7) + dome(593, d + 9, 7)
        o += [G('#cf3442', '#8e1622', d + 50, d + 9, (612, d + 9), (650, d + 24), (674, d + 48), (690, d + 48), (690, d + 9)), *[S('#e8949c', .8, (626 + i * 12, d + 10), (626 + i * 12, d + 12 + i * 5)) for i in range(5)], S('#ffffff', .9, (612, d + 9), (650, d + 24))]
        o += tail(696, d + 9, 66, .92)
    o += [RG('#22303b', '#7e8e99', 262, 852, 47, 64), win(270, 850, 64, 39, 2.4, 17, '#eef2f3')] + (boats([328, 364, 400, 436], 61, 33, '#e6ebee') + boats([474, 511, 548, 750, 787, 824], 61, 35, ORANGE) if isle else boats([296 + i * 41 for i in range(6)], 61, 37, '#f0b51f' if deli else '#f0b45a' if costa else ORANGE) + boats([700 + i * 44 for i in range(3)], 61, 39, '#f0b51f' if deli else '#e6ebee' if costa else ORANGE)) + [R('#f6f7f6', 254, 900, 63.2, 65.4)]
    o += h + [PAINT] + (ports(330, 780, 27, 8, 3) if not isle else bowports(330, 420, 27, 8, 3) + ports(424, 780, 27, 8, 3) + bowports(330, 420, 16, 12, 2.4)) + [w for x in ((420, 520, 640, 770, 850) if not isle else (330, 420, 520, 640, 770, 850)) for w in ports(x, x + 60, 39, 9, 5.4)] + ports(480, 780, 16, 12, 2.2) + (ports(152, 250, 47, 14, 4.4) if not isle else [])
    return o + boot('#8e1622' if not isle else '#1f4f9f', 66, h=2) + [OWN] + ([] if isle or deli else carnivallogo(800, 5, .72))
def spirit_top(costa=False, isle=False, deli=False):
    b = 55
    o = base(b, [296 + i * 41 for i in range(6)] + [700 + i * 44 for i in range(3)], 37, '#e9a94c' if costa else '#de5528', 130) + roof(196, 326, -32, 32, '#f2f4f4', '#c7d0d6', 12, 14) + globe(392, 18, 7) + globe(420, -14, 7) + lido(440, 502, b - 9, 1)
    if isle: return o + roof(556, 760, -30, 30) + stack(690, 0, 19, 19, '#4fb3b8', '#1f7f8a', 5) + lido(772, 850, b - 9, 1) + aftpool(884, b - 9, x1=970)
    if deli: return base(b, [296 + i * 41 for i in range(6)] + [700 + i * 44 for i in range(3)], 37, '#f0b51f', 130) + roof(196, 326, -32, 32, '#f2f4f4', '#c7d0d6', 12, 14) + roof(334, 480, -34, 34, bars=8) + lido(488, 592, b - 9, 1) + globe(548, 34, 7) + globe(568, -34, 7) + roof(600, 812, -34, 34, bars=12) + stack(698, 0, 29, 20, '#f3c53c', '#b98a14', 6) + stack(839, 0, 6, 6, '#f3c53c', '#b98a14', 1) + [P('#e0aa24', *circle(888, 0, 13))] + aftpool(910, b - 9, x1=975)
    if costa: return base(b, [296 + i * 41 for i in range(6)] + [700 + i * 44 for i in range(3)], 37, '#e9a94c', 130) + roof(196, 326, -32, 32, '#f2f4f4', '#c7d0d6', 12, 14) + roof(334, 480, -34, 34, bars=8) + lido(488, 592, b - 9, 1) + globe(548, 34, 7) + globe(568, -34, 7) + roof(600, 812, -34, 34, bars=12) + stack(698, 0, 29, 20, '#c33a48', '#7e1522', 6) + stack(839, 0, 6, 6, '#c33a48', '#7e1522', 1) + [P('#2f56ab', *circle(888, 0, 13))] + aftpool(910, b - 9, x1=975)
    return o + [G('#c7dde6', '#88a8b8', 40, -40, *slabpts(446, 498, -45, 45, 6)), *[S('#f4f8fa', 1.2, (446 + i * 13, 45), (446 + i * 13, -45)) for i in range(1, 4)]] + roof(556, 700, -30, 30) + roof(612, 690, -20, 20, '#c5333f', '#7e1522', 8) + tailtop(698, .92) + lido(738, 800, b - 9, 1) + slidestop(840, .85, ('#58a83c', '#8cc152', '#f0b51f')) + aftpool(884, b - 9, x1=970)

def dream(kind='dream'):
    """Dream, Vista and the Venice class; traced from Carnival Horizon."""
    vista, costa = kind != 'dream', kind in ('venezia', 'firenze', 'diadema')
    q, h = hull(62, 47, 45, 70, 250); look = dict(wall='#e6ebee', room='#46697e', rl='#7ea1b4') if costa else BLACK
    front = [(44, 60), (66, 78), (118, 98), (134, 124), (166, 146), (196, 160), (222, 171)]; aft = [(996, 44), (962, 66), (948, 80), (914, 100), (880, 122), (868, 132)] if vista else [(996, 44), (980, 66), (972, 88), (962, 112), (950, 124), (944, 134)]
    o = terraces(940, 996, 47, 9.6, 2, 8)
    o += [G('#f4f6f6', '#c6d0d6', 68, 44, (30, 52), (46, 68), (260, 68), (260, 44)), G('#f4f6f6', '#c6d0d6', 68, 42, (840, 42), (840, 68), (978, 68), (992, 42))]
    o += decks(front, aft, [(66, 76, 'b', 170), (76, 86, 'b', 190), (86, 96, 'b', 210), (96, 106, 'b', 216), (106, 116, 'b', 222), (116, 126, 'b', 226), (126, 134, 'b', 230, 862 if vista else 936)], **look)
    house_ = 392 if not vista else 378
    o += decks(front, [(house_ + 26, 134), (house_ + 8, 146), (house_, 172)], [(134, 144, 'b', 238), (144, 153, 'g', 250), (153, 161, 'g', 262)], **look)
    o += [G('#ffffff', '#d2dade', 174, 160, (190, 161), (222, 171), (330, 173), (house_ - 6, 170), (house_ + 6, 161)), *rail(226, house_ - 10, 171, 4)]
    o += bridge(112, 250, 97, 9, 9) + tower(282, 171, 42, 26) + [S('#dfe5e8', 1, (x, 171), (x, 186)) for x in (236, 330, 346)]
    # The open middle, a long dark window in it, and the house with the funnel.
    o += [R('#f4f6f6', house_, 872 if vista else 948, 133, 137), RG('#1f2c37', '#475863', 520, 640, 125, 134), R('#f4f6f6', 506, 520, 124, 136), R('#f4f6f6', 640, 656, 124, 136), *rail(house_ + 12, 500, 137, 4)]
    if kind == 'diadema': o += dome(486, 137, 8) + house(520, 846, 137, 150, 5, 10, 'win') + house(610, 770, 150, 158, 6, 8) + dome(566, 150, 7) + dome(590, 150, 7) + dome(816, 150, 9)
    elif costa:
        o += house(520, 826, 137, 150, 5, 10, 'win') + dome(560, 150, 7) + dome(806, 148, 6) + cage(740, 796, 150, 14)
        o += slidetower(house_ + 22, 137, 40, ('#f0b51f', '#3f9f8f', '#2f7fc4'), .9, 1)
    elif vista:
        o += house(494, 828, 137, 152, 5, 10, 'win') + dome(532, 152, 6.6) + dome(552, 152, 6.6) + dome(800, 152, 6.6)
        # The sky ride: a track on posts all round the sports deck.
        o += [S('#dfe5e8', 1.1, (x, 152), (x, u)) for x, u in ((502, 164), (570, 170), (604, 165), (740, 166), (772, 171), (816, 164))] + [F('#eef2f4', 3.6, (500, 163), (534, 168), (572, 170), (606, 165), (644, 162)), F('#2f7fc4', 1.2, (500, 164.4), (534, 169.4), (572, 171.4), (606, 166.4), (644, 163.4)), F('#eef2f4', 3.6, (712, 162), (742, 166), (774, 171), (818, 163)), F('#2f7fc4', 1.2, (712, 163.4), (742, 167.4), (774, 172.4), (818, 164.4))]
        o += tail(672, 151, 62, 1.12) + slidetower(house_ + 22, 137, 40, ('#f0b51f', '#2f7fc4', '#e4572e'), .9, 1)
    else:
        o += house(566, 838, 137, 149, 5, 10, 'win') + dome(548, 137, 8) + dome(838, 137, 6) + cage(752, 822, 149, 17) + tail(694, 148, 64, 1.12)
        # One yellow tube that winds out over the side behind the mast, round the big dome.
        o += dome(house_ - 26, 171, 9) + [G('#f7f8f8', '#c2ccd2', 194, 137, (house_ - 6, 137), (house_ - 6, 194), (house_ + 4, 194), (house_ + 4, 137)), *[S('#8b9ba6', .9, (house_ - 6, 164 + k * 9), (house_ + 4, 170 + k * 9)) for k in range(3)], S('#f0b51f', 2, (house_ - 8, 195), (house_ + 6, 195)), S('#dfe5e8', 1.2, (house_ + 22, 137), (house_ + 22, 176)), S('#dfe5e8', 1.2, (house_ + 44, 137), (house_ + 44, 156)), F('#f0b51f', 4.4, (house_ - 2, 192), (house_ + 24, 190), (house_ + 38, 181), (house_ + 22, 174), (house_ + 4, 178), (house_ + 8, 187), (house_ + 34, 184), (house_ + 50, 170), (house_ + 42, 158), (house_ + 20, 154), (house_ + 18, 146), (house_ + 40, 141), (house_ + 62, 139))]
    bx = [222 + i * 45 for i in range(4)] + [420 + i * 47 for i in range(9)] if kind == 'dream' else [230, 275, 320, 402, 452, 502, 552, 602, 652, 702, 752]
    o += [RG('#22303b', '#7e8e99', 190, 850, 45, 62), win(210, 846, 62, 45, 2.2, 6, '#e6eaec')] + boats(bx, 59, 41, '#e9a94c' if costa else ORANGE) + [RG('#2b3a45', '#65757f', 200, 846, 61.5, 66), win(204, 844, 66, 9, 1, 4.4, '#dfe5e8'), R('#f6f7f6', 190, 962, 60, 61.6)]
    o += h + [PAINT] + ports(290, 960, 38, 6.4, 3.6) + ports(380, 770, 28, 8, 2.8) + ports(480, 770, 18, 12, 2.2) + [win(870, 940, 57, 11, 7, 5, '#33444f')]
    if kind == 'dream': o += [R('#ffffff', 700, 800, 126.6, 133.6)]
    return o + boot('#8e1622' if not costa else BLUE, 70, h=2) + [OWN] + ([] if costa else carnivallogo(808, 5, .72))
def dream_top(kind='dream'):
    vista, costa = kind != 'dream', kind in ('venezia', 'firenze', 'diadema'); b = 59; m = 392 if not vista else 378
    bx = [222 + i * 45 for i in range(4)] + [420 + i * 47 for i in range(9)] if not vista else [230, 275, 320, 402, 452, 502, 552, 602, 652, 702, 752]
    o = base(b, bx, 41, '#e9a94c' if costa else '#de5528', 128, blunt=.6)
    o += roof(206, m, -40, 40, '#f2f4f4', '#c7d0d6', 12, 16) + [slab(224, 300, -26, 26, TEAK, 10), *water(240, 268, -10, 10), *chairs(228, 296, 24)] + globe(m - 26, 12, 8 if not vista else 5)
    o += (slidestop(m + 38, .85) if kind != 'diadema' else []) + lido(m + 78, 560, b - 9, 1)
    if costa: o += roof(572, 820, -32, 32, '#f2f4f4', '#c7d0d6', 14) + stack(696, 0, 24, 18, *(('#f0c23a', '#b98a14') if kind != 'venezia' else ('#c33a48', '#7e1522')), 5) + court(748, 804, 24)
    else: o += roof(566 if not vista else 520, 826, -30, 30, bars=14) + court(746, 812, 26) + tailtop(696 if not vista else 672, 1.02)
    if vista and not costa: ride = [(508, 40), (600, 48), (740, 48), (820, 38), (832, 0), (820, -38), (740, -48), (600, -48), (508, -40), (494, 0)]; o += [['s', flow(ride, True, 1), '#dfe5e8', 5], ['s', flow(ride, True, 1), '#2f7fc4', 2.2]]
    return o + aftpool(850, b - 9, x1=940)

def grand():
    """Built for Princess: a bridge far out over the bow, and a lounge that hangs over the stern."""
    q, h = hull(70, 54, 50, 88, 300)
    front = [(96, 62), (112, 82), (124, 102), (134, 126), (150, 130)]; aft = [(966, 50), (964, 90), (962, 132)]
    o = [G('#ffffff', '#ccd5da', 74, 50, (14, 66), (60, 74), (250, 74), (290, 66), (300, 50), (60, 50)), G('#f4f6f6', '#c6d0d6', 72, 48, (920, 48), (920, 72), (966, 72), (966, 48))]
    o += decks(front, aft, [(72, 82, 'w', 140, 270), (72, 82, 'c', 290), (82, 92, 'w', 150, 280), (92, 102, 'w', 156, 288), (102, 112, 'p')], **BLACK)
    for i in range(5): o += [bal(292 + i * 4, 958, 92 + i * 10, 1, 10, 7.6, '#e4e8ea', '#33424d', '#5f7f98')] + [S('#ffffff', 1.6, (288, 92 + i * 10), (962, 92 + i * 10))]
    o += [RG('#2c3a45', '#667784', 560, 940, 123, 131), win(564, 938, 131, 10, .9, 8, '#aebac2'), R('#f4f6f6', 300, 964, 131.6, 134.4)]
    # The bridge with its long wings, each on a strut.
    o += [S('#eef2f4', 3.4, (104, 118), (150, 78)), S('#eef2f4', 3.4, (300, 118), (270, 80)), P('#f7f8f8', (82, 114), (78, 118), (80, 130), (330, 132), (330, 114)), P('#1f2d38', (80, 118.6), (82, 128), (322, 128), (322, 118.6)), win(88, 320, 128, 7, .9, 9.2, '#b7c4cc'), R('#f7f8f8', 78, 336, 128.6, 132)]
    o += [G('#fbfbf9', '#d0d8dc', 142, 131, (150, 131), (158, 141), (330, 141), (344, 131)), RG('#2c3a45', '#667784', 166, 326, 133, 139), G('#ffffff', '#ccd5da', 153, 141, (164, 141), (190, 150), (240, 153), (290, 150), (316, 141))] + rail(344, 940, 134.4, 4)
    o += tower(262, 151, 44, 40) + dome(368, 134, 9) + dome(424, 134, 9)
    # The racing slides on their two white gantries, and the blue house round the funnel.
    o += [w for x in (486, 566) for w in (S('#f4f6f6', 3, (x, 134), (x, 176)), S('#f4f6f6', 3, (x + 20, 134), (x + 20, 176)), S('#f4f6f6', 2.4, (x - 4, 176), (x + 24, 176)), S('#e3e9ec', 1.4, (x, 150), (x + 20, 164)), S('#e3e9ec', 1.4, (x, 164), (x + 20, 150)))]
    o += [F('#2f7fc4', 4, (586, 172), (560, 174), (530, 168), (500, 160), (474, 150), (456, 138)), F('#f0b51f', 4, (590, 166), (560, 168), (530, 161), (502, 153), (480, 144), (466, 137)), G('#ffffff', '#c3ced5', 146, 134, (500, 134), (520, 145), (610, 146), (640, 134))]
    o += [G('#2f56ab', '#142a62', 176, 134, (604, 134), (640, 150), (668, 172), (700, 176), (752, 174), (764, 150), (800, 134)), S('#6f8fd0', 1, (642, 151), (762, 151)), *[S('#6f8fd0', .8, (650 + i * 8, 156 + i * 5), (690, 156 + i * 5)) for i in range(4)], text(678, 156, 17, '#ffffff', 'Carnival', 1), *pipes(706, 175, 5, 8, 9, 6)]
    # The lounge across the stern stands on a tall white leg on each side.
    o += [G('#ffffff', '#c6d0d6', 150, 50, (934, 50), (934, 140), (946, 150), (984, 150), (984, 50)), S('#d3dbe0', 1, (946, 52), (946, 146)), G('#ffffff', '#c3ced5', 164, 146, (850, 150), (860, 162), (980, 164), (996, 160), (998, 150), (984, 146), (860, 146)), RG('#24333f', '#4c5f6d', 868, 990, 151, 159), win(872, 988, 159, 9, 1, 8, '#c3ced5'), P('#eef2f4', (852, 134), (856, 148), (868, 148), (872, 134))] + dome(812, 134, 8)
    o += [RG('#22303b', '#7e8e99', 300, 920, 52, 72), win(308, 918, 72, 44, 2.4, 20, '#e6eaec')] + boats([400 + i * 46 for i in range(4)] + [600 + i * 46 for i in range(3)] + [760 + i * 46 for i in range(3)], 69, 42, ORANGE) + [R('#f6f7f6', 290, 936, 71.4, 73.6)]
    o += h + [PAINT] + ports(420, 560, 39, 8, 3.4) + ports(580, 640, 39, 8, 6) + ports(660, 730, 39, 8, 6) + ports(880, 950, 39, 7, 5) + ports(300, 600, 28, 8, 3) + ports(610, 730, 28, 8, 5.4) + ports(420, 780, 17, 14, 2) + ports(170, 260, 54, 12, 2.6)
    return o + boot('#2f8f9f', 88, h=2.4) + [OWN]
def grand_top():
    b = 62
    o = base(b, [400 + i * 46 for i in range(4)] + [600 + i * 46 for i in range(3)] + [760 + i * 46 for i in range(3)], 42, '#de5528', 104) + roof(150, 340, -38, 38, '#f2f4f4', '#c7d0d6', 12, 30) + globe(368, 18, 8) + globe(424, -20, 8) + lido(440, 480, b - 9, 1)
    o += [slab(486, 596, -40, 40, '#8fcbd0', 6), F('#2f7fc4', 5, (592, 22), (540, 24), (492, 16)), F('#f0b51f', 5, (592, 8), (540, 10), (492, 4)), *[slab(x, x + 22, -34, 34, '#f4f6f6', 3) for x in (500, 566)]] + roof(610, 800, -38, 38, '#2f56ab', '#142a62', 10, 14) + stack(730, 0, 24, 14, '#d6dadd', '#7f919d', 5) + aftpool(810, b - 10, x1=872)
    return o + roof(880, 990, -b - 2, b + 2, '#f6f7f7', '#c3ced4', 10, 14)
def crest(x=104, up=20, star=False):
    """The round crest on the bow. Jubilee carries the star of Texas."""
    c = '#e9eef6'
    if star: import math; return [F(c, 1, *circle_pts(x, up, 10)), P(c, *[(x + (8.6 if i % 2 == 0 else 3.4) * math.sin(i * math.pi / 5), up + (8.6 if i % 2 == 0 else 3.4) * math.cos(i * math.pi / 5)) for i in range(10)])]
    return [F(c, 1, *circle_pts(x, up, 10)), F(c, .7, *circle_pts(x, up, 7.8)), P(c, (x - 3, up), (x - 1, up + 4), (x + 5, up + 5), (x + 3, up)), *[F(c, .8, (x - 6, up - 2 - i * 1.8), (x - 2, up - 1 - i * 1.8), (x + 2, up - 2.4 - i * 1.8), (x + 6, up - 1.2 - i * 1.8)) for i in range(3)]]
def costafunnel(old):
    """Straight, as Costa built it: yellow and blue on Firenze; on Venezia Carnival's colors since October 2026."""
    if old: return [H('#f3c53c', '#b98a14', 668, 724, (668, 149), (672, 182), (720, 182), (724, 149)), R('#16243f', 669, 723, 180, 194), *pipes(676, 194, 5, 8.6, 7, 6), text(685, 156, 24, '#1f3f8f', 'C')]
    return [H('#d13b46', '#a51d29', 668, 700, (668, 149), (671, 194), (694, 194), (690, 170, 698, 149)), P('#ffffff', (698, 149), (690, 170, 694, 194), (702, 194), (699, 170, 706, 149)), H('#2f56ab', '#152d69', 700, 724, (706, 149), (699, 170, 702, 194), (721, 194), (724, 149)), *pipes(676, 194, 5, 8.6, 7, 6)]
